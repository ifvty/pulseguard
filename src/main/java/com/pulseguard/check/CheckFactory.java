package com.pulseguard.check;

import com.pulseguard.config.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Turns the configuration file into the list of checks to run. */
public final class CheckFactory {

    private CheckFactory() { }

    public static List<Check> fromConfig(Config c) {
        List<Check> checks = new ArrayList<>();

        Thresholds disk = Thresholds.from(c, "disk", 80, 90);
        for (String path : c.getList("disk.paths", "/")) {
            checks.add(new DiskCheck(path, disk));
        }

        if (c.getBoolean("memory.enabled", true)) {
            checks.add(new MemoryCheck(Thresholds.from(c, "memory", 80, 90)));
        }

        if (c.getBoolean("load.enabled", true)) {
            checks.add(new LoadCheck(Thresholds.from(c, "load", 1.5, 3.0)));
        }

        for (String unit : c.getList("systemd.services", null)) {
            checks.add(new SystemdCheck(unit));
        }

        int tcpTimeout = c.getInt("tcp.timeout.seconds", 5) * 1000;
        for (Map.Entry<String, String> e : c.getNamed("tcp.checks").entrySet()) {
            checks.add(TcpCheck.of(e.getKey(), e.getValue(), tcpTimeout));
        }

        Duration httpTimeout = Duration.ofSeconds(c.getInt("http.timeout.seconds", 10));
        long slowMs = c.getInt("http.slow.ms", 3000);
        for (Map.Entry<String, String> e : c.getNamed("http.checks").entrySet()) {
            checks.add(new HttpCheck(e.getKey(), e.getValue(), httpTimeout, slowMs));
        }

        return checks;
    }
}
