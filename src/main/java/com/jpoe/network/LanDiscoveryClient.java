package com.jpoe.network;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight zero-dependency UDP LAN room discovery listener & direct-IP TCP prober.
 * Automatically discovers J-Path Of Ednaldo hosts broadcasting on the local network (LAN).
 */
@Slf4j
public class LanDiscoveryClient implements AutoCloseable {

    public static final long ROOM_EXPIRY_MS = 6_500L;

    public record DiscoveredRoom(
            String key,
            GameSessionServer.LanBeacon beacon,
            int pingMs,
            long lastSeenMillis,
            boolean localSelfHost,
            String statusText
    ) {}

    private final int discoveryPort;
    private final Map<String, DiscoveredRoom> rooms = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private DatagramSocket socket;
    private ExecutorService executor;

    public LanDiscoveryClient(int discoveryPort) {
        this.discoveryPort = discoveryPort;
    }

    public void start() {
        if (!running.compareAndSet(false, true)) return;
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "jpoe-lan-discovery");
            t.setDaemon(true);
            return t;
        });
        executor.submit(this::listenLoop);
    }

    private void listenLoop() {
        try {
            socket = new DatagramSocket(null);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(discoveryPort));
            socket.setSoTimeout(800);
            byte[] buf = new byte[512];
            while (running.get() && !socket.isClosed()) {
                try {
                    DatagramPacket pkt = new DatagramPacket(buf, buf.length);
                    socket.receive(pkt);
                    String msg = new String(pkt.getData(), 0, pkt.getLength(), StandardCharsets.UTF_8).trim();
                    String senderIp = pkt.getAddress() != null ? pkt.getAddress().getHostAddress() : "127.0.0.1";
                    Optional<GameSessionServer.LanBeacon> parsed =
                            GameSessionServer.parseLanDiscoveryAnnouncement(msg, senderIp);
                    parsed.ifPresent(beacon -> registerBeacon(beacon, 1, false, "Em Lobby / Área"));
                } catch (SocketTimeoutException ignored) {
                    pruneExpired();
                } catch (IOException e) {
                    if (running.get()) {
                        log.debug("LAN discovery receive notice: {}", e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            log.info("LAN UDP discovery port {} unavailable ({}); Direct IP & local host remain available.",
                    discoveryPort, e.getMessage());
        }
    }

    public void registerBeacon(GameSessionServer.LanBeacon beacon, int pingMs, boolean selfHost, String status) {
        if (beacon == null) return;
        String key = beacon.hostAddress() + ":" + beacon.tcpPort();
        rooms.put(key, new DiscoveredRoom(key, beacon, Math.max(1, pingMs), System.currentTimeMillis(), selfHost, status));
    }

    /** Probes a specific host IP:port via TCP PING, measures real RTT in ms, and adds it if reachable. */
    public Optional<DiscoveredRoom> probeDirectIp(String hostIp, int port, int timeoutMs) {
        String cleanIp = (hostIp == null || hostIp.isBlank()) ? "127.0.0.1" : hostIp.trim();
        long startNs = System.nanoTime();
        try {
            String resp = LanHostServer.sendSingleCommand(cleanIp, port, "PING", timeoutMs);
            int pingMs = Math.max(1, (int) ((System.nanoTime() - startNs) / 1_000_000L));
            if (resp != null && resp.startsWith("PONG|")) {
                String payload = resp.substring("PONG|".length());
                Optional<GameSessionServer.LanBeacon> parsed =
                        GameSessionServer.parseLanDiscoveryAnnouncement(payload, cleanIp);
                if (parsed.isPresent()) {
                    DiscoveredRoom room = new DiscoveredRoom(
                            cleanIp + ":" + port, parsed.get(), pingMs, System.currentTimeMillis(), false, "Conectável (IP)");
                    rooms.put(room.key(), room);
                    return Optional.of(room);
                }
            }
        } catch (IOException e) {
            log.debug("Direct IP probe {}:{} failed: {}", cleanIp, port, e.getMessage());
        }
        return Optional.empty();
    }

    public List<DiscoveredRoom> getActiveRooms() {
        pruneExpired();
        List<DiscoveredRoom> list = new ArrayList<>(rooms.values());
        list.sort(Comparator.comparing(DiscoveredRoom::localSelfHost).reversed()
                .thenComparingInt(DiscoveredRoom::pingMs));
        return list;
    }

    public void pruneExpired() {
        long now = System.currentTimeMillis();
        rooms.entrySet().removeIf(e -> !e.getValue().localSelfHost() && (now - e.getValue().lastSeenMillis()) > ROOM_EXPIRY_MS);
    }

    public void clearSelfHosts() {
        rooms.entrySet().removeIf(e -> e.getValue().localSelfHost());
    }

    @Override
    public void close() {
        running.set(false);
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
