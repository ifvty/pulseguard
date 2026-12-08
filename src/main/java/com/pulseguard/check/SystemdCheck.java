package com.pulseguard.check;

import com.pulseguard.model.CheckResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Asks systemd whether a unit is active ({@code systemctl is-active <unit>}). */
public final class SystemdCheck implements Check {

    private static final Pattern SAFE_UNIT = Pattern.compile("[A-Za-z0-9@._:\\-]+");

    private static final Set<String> KNOWN_STATES =
            Set.of("active", "inactive", "failed", "activating", "deactivating", "reloading", "maintenance", "unknown");

    private final String unit;

    public SystemdCheck(String unit) {
        if (!SAFE_UNIT.matcher(unit).matches()) {
            throw new IllegalArgumentException("Invalid systemd unit name: " + unit);
        }
        this.unit = unit;
    }

    @Override
    public String id() {
        return "service:" + unit;
    }

    @Override
    public CheckResult run() throws InterruptedException {
        try {
            Process p = new ProcessBuilder("systemctl", "is-active", unit)
                    .redirectErrorStream(true)
                    .start();
            if (!p.waitFor(10, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return CheckResult.critical(id(), "systemctl timed out while checking " + unit);
            }
            String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            String state = output.isEmpty() ? "unknown" : output.lines().findFirst().orElse("unknown").trim();
            if (!KNOWN_STATES.contains(state)) {
                return CheckResult.critical(id(), "cannot query systemd for " + unit + ": " + state);
            }
            return switch (state) {
                case "active" -> CheckResult.ok(id(), unit + " is active");
                case "activating", "reloading" -> CheckResult.warn(id(), unit + " is " + state);
                default -> CheckResult.critical(id(), unit + " is " + state);
            };
        } catch (IOException e) {
            return CheckResult.critical(id(), "cannot run systemctl (is this a systemd host?): " + e.getMessage());
        }
    }
}
