package com.pulseguard.check;

import com.pulseguard.config.Config;
import com.pulseguard.model.Status;

/** Warn / critical limits for a numeric metric. */
public final class Thresholds {

    private final double warn;
    private final double critical;

    public Thresholds(double warn, double critical) {
        if (warn >= critical) {
            throw new IllegalArgumentException(
                    "warn threshold (" + warn + ") must be lower than critical threshold (" + critical + ")");
        }
        this.warn = warn;
        this.critical = critical;
    }

    public static Thresholds from(Config config, String prefix, double defaultWarn, double defaultCritical) {
        return new Thresholds(
                config.getDouble(prefix + ".warn", defaultWarn),
                config.getDouble(prefix + ".critical", defaultCritical));
    }

    public Status evaluate(double value) {
        if (value >= critical) {
            return Status.CRITICAL;
        }
        if (value >= warn) {
            return Status.WARN;
        }
        return Status.OK;
    }
}
