package com.pulseguard.monitor;

import com.pulseguard.alert.AlertManager;
import com.pulseguard.alert.HttpPoster;
import com.pulseguard.check.Check;
import com.pulseguard.model.CheckResult;
import com.pulseguard.model.Status;
import com.pulseguard.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Runs all checks on a schedule, feeds the alert manager and pings the optional heartbeat URL. */
public final class HealthMonitor {

    private final List<Check> checks;
    private final AlertManager alerts;
    private final String heartbeatUrl;

    public HealthMonitor(List<Check> checks, AlertManager alerts, String heartbeatUrl) {
        this.checks = checks;
        this.alerts = alerts;
        this.heartbeatUrl = heartbeatUrl;
    }

    /** Runs every check once. A check that throws is reported as CRITICAL instead of stopping the cycle. */
    public List<CheckResult> runOnce() {
        List<CheckResult> results = new ArrayList<>();
        for (Check check : checks) {
            try {
                results.add(check.run());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                results.add(CheckResult.critical(check.id(), "check was interrupted"));
                break;
            } catch (Exception e) {
                results.add(CheckResult.critical(check.id(), "check failed to run: " + e));
            }
        }
        return results;
    }

    public void start(int intervalSeconds) {
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "pulseguard-monitor");
            t.setDaemon(false);
            return t;
        });
        scheduler.scheduleWithFixedDelay(this::cycle, 0, intervalSeconds, TimeUnit.SECONDS);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            scheduler.shutdownNow();
            Log.info("PulseGuard stopped.");
        }, "pulseguard-shutdown"));
    }

    /** One scheduled cycle. Must never throw: an exception would silently cancel the schedule. */
    private void cycle() {
        try {
            List<CheckResult> results = runOnce();
            int ok = 0;
            int warn = 0;
            int critical = 0;
            for (CheckResult r : results) {
                switch (r.status()) {
                    case OK -> ok++;
                    case WARN -> warn++;
                    case CRITICAL -> critical++;
                }
                if (r.status() != Status.OK) {
                    Log.warn(r.status().label() + " " + r.id() + " - " + r.message());
                }
            }
            Log.info("Cycle finished: OK=" + ok + " WARN=" + warn + " CRITICAL=" + critical);
            alerts.process(results);
        } catch (Throwable t) {
            Log.error("Monitoring cycle crashed: " + t);
        }

        if (heartbeatUrl != null) {
            try {
                HttpPoster.get(heartbeatUrl);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                Log.error("Heartbeat ping failed: " + e.getMessage());
            }
        }
    }
}
