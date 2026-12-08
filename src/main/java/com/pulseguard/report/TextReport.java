package com.pulseguard.report;

import com.pulseguard.model.CheckResult;
import com.pulseguard.model.Status;

import java.time.Instant;
import java.util.List;

/** Plain-text table printed by {@code --once}. */
public final class TextReport {

    private TextReport() { }

    public static String format(String host, List<CheckResult> results) {
        int width = results.stream().mapToInt(r -> r.id().length()).max().orElse(10);
        StringBuilder sb = new StringBuilder();
        sb.append(System.lineSeparator())
                .append("=== PulseGuard report: ").append(host).append(" @ ").append(Instant.now()).append(" ===")
                .append(System.lineSeparator());
        for (CheckResult r : results) {
            sb.append(String.format("  [%-4s] %-" + width + "s  %s%n", tag(r.status()), r.id(), r.message()));
        }
        sb.append(System.lineSeparator()).append("Overall: ").append(worst(results).label()).append(System.lineSeparator());
        return sb.toString();
    }

    public static Status worst(List<CheckResult> results) {
        Status worst = Status.OK;
        for (CheckResult r : results) {
            if (r.status().ordinal() > worst.ordinal()) {
                worst = r.status();
            }
        }
        return worst;
    }

    private static String tag(Status s) {
        return switch (s) {
            case OK -> "OK";
            case WARN -> "WARN";
            case CRITICAL -> "CRIT";
        };
    }
}
