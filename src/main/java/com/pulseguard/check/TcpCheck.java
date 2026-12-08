package com.pulseguard.check;

import com.pulseguard.model.CheckResult;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Tries to open a TCP connection to host:port (database, SSH, Redis, ...). */
public final class TcpCheck implements Check {

    private final String name;
    private final String host;
    private final int port;
    private final int timeoutMs;

    public TcpCheck(String name, String host, int port, int timeoutMs) {
        this.name = name;
        this.host = host;
        this.port = port;
        this.timeoutMs = timeoutMs;
    }

    /** Builds a check from {@code host:port}. */
    public static TcpCheck of(String name, String target, int timeoutMs) {
        int colon = target.lastIndexOf(':');
        if (colon <= 0 || colon == target.length() - 1) {
            throw new IllegalArgumentException("TCP check '" + name + "' must look like host:port, got: " + target);
        }
        try {
            int port = Integer.parseInt(target.substring(colon + 1));
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
            return new TcpCheck(name, target.substring(0, colon), port, timeoutMs);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("TCP check '" + name + "' has an invalid port: " + target);
        }
    }

    @Override
    public String id() {
        return "tcp:" + name;
    }

    @Override
    public CheckResult run() {
        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            long ms = (System.nanoTime() - start) / 1_000_000;
            return CheckResult.ok(id(), name + " reachable on " + host + ":" + port + " (" + ms + " ms)");
        } catch (IOException e) {
            return CheckResult.critical(id(), name + " NOT reachable on " + host + ":" + port + " (" + e.getMessage() + ")");
        }
    }
}
