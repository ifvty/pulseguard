package com.pulseguard.check;

import com.pulseguard.model.CheckResult;
import com.pulseguard.util.Format;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * RAM in use, based on "available" memory (the number that really matters on Linux,
 * because page cache is reclaimable). Reads /proc/meminfo, falling back to the JVM's OS bean.
 */
public final class MemoryCheck implements Check {

    private static final Path MEMINFO = Path.of("/proc/meminfo");

    private final Thresholds thresholds;
    private final Path meminfo;

    public MemoryCheck(Thresholds thresholds) {
        this(thresholds, MEMINFO);
    }

    /** Reads memory info from a custom file (used by tests). */
    public static MemoryCheck forFile(Thresholds thresholds, Path meminfo) {
        return new MemoryCheck(thresholds, meminfo);
    }

    private MemoryCheck(Thresholds thresholds, Path meminfo) {
        this.thresholds = thresholds;
        this.meminfo = meminfo;
    }

    @Override
    public String id() {
        return "memory";
    }

    @Override
    public CheckResult run() throws IOException {
        long[] totalAndAvailable = null;
        if (Files.isReadable(meminfo)) {
            totalAndAvailable = parseMeminfo(Files.readAllLines(meminfo));
            if (totalAndAvailable != null) {
                // /proc/meminfo is in kB
                totalAndAvailable[0] *= 1024;
                totalAndAvailable[1] *= 1024;
            }
        }
        if (totalAndAvailable == null) {
            totalAndAvailable = fromOsBean();
        }
        if (totalAndAvailable == null) {
            return CheckResult.warn(id(), "memory information is not available on this system");
        }
        long total = totalAndAvailable[0];
        long available = totalAndAvailable[1];
        double used = (total - available) * 100.0 / total;
        String msg = String.format(Locale.ROOT, "memory is %.1f%% used (%s available of %s)",
                used, Format.bytes(available), Format.bytes(total));
        return new CheckResult(id(), thresholds.evaluate(used), msg);
    }

    /** Returns {totalKb, availableKb} or null when MemTotal is missing. */
    static long[] parseMeminfo(List<String> lines) {
        long total = -1;
        long available = -1;
        long free = 0;
        long buffers = 0;
        long cached = 0;
        for (String line : lines) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length < 2) {
                continue;
            }
            try {
                switch (parts[0]) {
                    case "MemTotal:" -> total = Long.parseLong(parts[1]);
                    case "MemAvailable:" -> available = Long.parseLong(parts[1]);
                    case "MemFree:" -> free = Long.parseLong(parts[1]);
                    case "Buffers:" -> buffers = Long.parseLong(parts[1]);
                    case "Cached:" -> cached = Long.parseLong(parts[1]);
                    default -> { }
                }
            } catch (NumberFormatException ignored) {
                // skip malformed line
            }
        }
        if (total <= 0) {
            return null;
        }
        if (available < 0) {
            available = free + buffers + cached; // kernels older than 3.14
        }
        return new long[] {total, available};
    }

    private static long[] fromOsBean() {
        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        if (os instanceof com.sun.management.OperatingSystemMXBean sun) {
            long total = sun.getTotalMemorySize();
            if (total > 0) {
                return new long[] {total, sun.getFreeMemorySize()};
            }
        }
        return null;
    }
}
