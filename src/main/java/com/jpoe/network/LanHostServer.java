package com.jpoe.network;

import com.jpoe.domain.CharacterClass;
import com.jpoe.game.entity.Player;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight zero-dependency TCP LAN Host Server + UDP LAN Discovery Broadcaster wrapping {@link GameSessionServer}.
 * Exchanges compact line-delimited state, chat & command messages (PING, INFO, CHAT, CHATLOG, SNAPSHOT, QUIT)
 * — never transmits graphical assets and requires zero online/cloud services!
 */
@Slf4j
public class LanHostServer implements AutoCloseable {

    private static final int MAX_CHAT_HISTORY = 40;

    private final GameSessionServer session;
    private final ServerSocket serverSocket;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final List<String> chatHistory = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService beaconScheduler;
    private DatagramSocket beaconSocket;

    public LanHostServer(GameSessionServer session, int port) throws IOException {
        this.session = session;
        this.serverSocket = new ServerSocket(port);
        pool.submit(this::acceptLoop);
    }

    public int getPort() {
        return serverSocket.getLocalPort();
    }

    public GameSessionServer getSession() {
        return session;
    }

    /** Starts periodic UDP LAN broadcast announcements so other players on the same LAN discover this room. */
    public void startUdpBeacon(int discoveryPort) {
        if (beaconScheduler != null) return;
        try {
            beaconSocket = new DatagramSocket();
            beaconSocket.setBroadcast(true);
            beaconScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "jpoe-lan-beacon");
                t.setDaemon(true);
                return t;
            });
            beaconScheduler.scheduleAtFixedRate(() -> broadcastBeacon(discoveryPort), 0, 1500, TimeUnit.MILLISECONDS);
        } catch (IOException e) {
            log.warn("Could not start LAN UDP beacon on port {}: {}", discoveryPort, e.getMessage());
        }
    }

    private void broadcastBeacon(int discoveryPort) {
        if (!running.get() || beaconSocket == null || beaconSocket.isClosed()) return;
        byte[] data = session.formatLanDiscoveryAnnouncement(getPort()).getBytes(StandardCharsets.UTF_8);
        String[] targets = {"255.255.255.255", "127.0.0.1"};
        for (String target : targets) {
            try {
                DatagramPacket pkt = new DatagramPacket(data, data.length, InetAddress.getByName(target), discoveryPort);
                beaconSocket.send(pkt);
            } catch (IOException ignored) {
                // Some interfaces disallow 255.255.255.255; loopback fallback still works cleanly
            }
        }
    }

    public void postChatMessage(String sender, String text) {
        if (text == null || text.isBlank()) return;
        String cleanSender = (sender == null || sender.isBlank()) ? "Exile" : sender.replace("|", "").trim();
        String cleanText = text.replace("|", "").replace("\n", " ").trim();
        if (cleanText.isEmpty()) return;
        chatHistory.add(cleanSender + ": " + cleanText);
        while (chatHistory.size() > MAX_CHAT_HISTORY) {
            chatHistory.remove(0);
        }
    }

    public List<String> getChatHistory() {
        return Collections.unmodifiableList(new ArrayList<>(chatHistory));
    }

    private void acceptLoop() {
        while (running.get() && !serverSocket.isClosed()) {
            try {
                Socket client = serverSocket.accept();
                pool.submit(() -> handleClient(client));
            } catch (IOException e) {
                if (running.get()) {
                    log.debug("LAN accept stopped: {}", e.getMessage());
                }
                break;
            }
        }
    }

    private void handleClient(Socket socket) {
        try (socket;
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8)) {
            String line;
            while ((line = in.readLine()) != null) {
                String response = processCommand(line.trim());
                out.println(response);
                if (line.startsWith("QUIT")) break;
            }
        } catch (IOException ignored) {
            // Client disconnected cleanly
        }
    }

    private String processCommand(String cmd) {
        if (cmd.startsWith("PING")) {
            return "PONG|" + session.formatLanDiscoveryAnnouncement(getPort());
        }
        if (cmd.startsWith("INFO")) {
            StringBuilder sb = new StringBuilder("INFO|")
                    .append(session.getSessionName().replace("|", "_")).append("|")
                    .append(session.getCurrentAreaId()).append("|")
                    .append(session.getConnectedPlayerCount()).append("|")
                    .append(session.getMaxPlayers()).append("|")
                    .append(session.getLootAllocationMode().name());
            for (var m : session.getMembers()) {
                if (!m.connected()) continue;
                sb.append("|").append(m.characterName().replace("|", "_"))
                        .append(":").append(m.characterClass().getDisplayName())
                        .append(":").append(m.player().getLevel());
            }
            return sb.toString();
        }
        if (cmd.startsWith("CHAT|")) {
            String[] parts = cmd.split("\\|", 3);
            if (parts.length == 3) {
                postChatMessage(parts[1], parts[2]);
            }
            return "OK";
        }
        if (cmd.startsWith("CHATLOG")) {
            StringBuilder sb = new StringBuilder("CHATLOG|").append(chatHistory.size());
            for (String msg : chatHistory) {
                sb.append("|").append(msg.replace("|", ""));
            }
            return sb.toString();
        }
        if (cmd.startsWith("SNAPSHOT")) {
            List<PlayerSnapshot> snaps = session.buildSnapshots();
            StringBuilder sb = new StringBuilder("SNAPSHOTS|").append(session.getCurrentAreaId()).append("|").append(snaps.size());
            for (PlayerSnapshot s : snaps) {
                sb.append("|").append(s.playerId()).append(":").append(s.characterName())
                        .append(":").append(Math.round(s.x())).append(",").append(Math.round(s.y()))
                        .append(":").append(Math.round(s.life())).append("/").append(Math.round(s.maxLife()));
            }
            return sb.toString();
        }
        if (cmd.startsWith("QUIT")) {
            return "BYE";
        }
        return "OK";
    }

    /** Direct-IP LAN client helper to query host beacon or snapshot cleanly. */
    public static String sendSingleCommand(String hostIp, int port, String command, int timeoutMs) throws IOException {
        try (Socket socket = new Socket(hostIp, port)) {
            socket.setSoTimeout(timeoutMs);
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out.println(command);
            return in.readLine();
        }
    }

    @Override
    public void close() throws IOException {
        running.set(false);
        if (beaconScheduler != null) {
            beaconScheduler.shutdownNow();
        }
        if (beaconSocket != null && !beaconSocket.isClosed()) {
            beaconSocket.close();
        }
        serverSocket.close();
        pool.shutdownNow();
    }
}
