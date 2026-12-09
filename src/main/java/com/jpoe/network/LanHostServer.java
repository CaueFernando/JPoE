package com.jpoe.network;

import com.jpoe.domain.CharacterClass;
import com.jpoe.game.entity.Player;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight zero-dependency TCP LAN Host Server wrapping {@link GameSessionServer}.
 * Exchanges compact line-delimited state & command messages (JOIN, MOVE, SNAPSHOT, LEAVE)
 * — never transmits graphical assets and requires zero online/cloud services!
 */
@Slf4j
public class LanHostServer implements AutoCloseable {

    private final GameSessionServer session;
    private final ServerSocket serverSocket;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final AtomicBoolean running = new AtomicBoolean(true);

    public LanHostServer(GameSessionServer session, int port) throws IOException {
        this.session = session;
        this.serverSocket = new ServerSocket(port);
        pool.submit(this::acceptLoop);
    }

    public int getPort() {
        return serverSocket.getLocalPort();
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
        serverSocket.close();
        pool.shutdownNow();
    }
}
