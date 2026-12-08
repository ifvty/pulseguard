package com.pulseguard.check;

import com.pulseguard.model.CheckResult;
import com.pulseguard.model.Status;
import com.pulseguard.util.Format;

import java.io.File;
import java.util.Locale;

/** Percentage of a filesystem that is used. */
public final class DiskCheck implements Check {

    private final String path;
    private final Thresholds thresholds;

    public DiskCheck(String path, Thresholds thresholds) {
        this.path = path;
        this.thresholds = thresholds;
    }

    @Override
    public String id() {
        return "disk:" + path;
    }

    @Override
    public CheckResult run() {
        File f = new File(path);
        long total = f.getTotalSpace();
        if (total <= 0) {
            return CheckResult.critical(id(), "path " + path + " not found or not readable");
        }
        long free = f.getUsableSpace();
        double used = (total - free) * 100.0 / total;
        Status status = thresholds.evaluate(used);
        String msg = String.format(Locale.ROOT, "%s is %.1f%% used (%s free of %s)",
                path, used, Format.bytes(free), Format.bytes(total));
        return new CheckResult(id(), status, msg);
    }
}
