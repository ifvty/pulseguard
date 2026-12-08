package com.pulseguard.check;

import com.pulseguard.model.CheckResult;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.util.Locale;

/** 1-minute load average divided by the number of CPU cores. */
public final class LoadCheck implements Check {

    private final Thresholds perCore;

    public LoadCheck(Thresholds perCore) {
        this.perCore = perCore;
    }

    @Override
    public String id() {
        return "load";
    }

    @Override
    public CheckResult run() {
        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        double load = os.getSystemLoadAverage();
        int cores = Math.max(1, os.getAvailableProcessors());
        if (load < 0) {
            return CheckResult.ok(id(), "load average is not available on this OS");
        }
        double ratio = load / cores;
        String msg = String.format(Locale.ROOT, "load average %.2f on %d core(s) (%.2f per core)", load, cores, ratio);
        return new CheckResult(id(), perCore.evaluate(ratio), msg);
    }
}
