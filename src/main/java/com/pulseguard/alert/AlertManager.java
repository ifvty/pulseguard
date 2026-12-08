package com.pulseguard.alert;

import com.pulseguard.model.CheckResult;
import com.pulseguard.model.Status;
import com.pulseguard.util.Format;
import com.pulseguard.util.Log;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides WHEN to bother a human.
 * <ul>
 *   <li>A problem must fail {@code failuresBefore} cycles in a row before the first alert (no flapping noise).</li>
 *   <li>Going from WARN to CRITICAL (or back) sends an update.</li>
 *   <li>A problem that stays broken sends a reminder every {@code reminder} period.</li>
 *   <li>When it is healthy again a RECOVERED message is sent.</li>
 *   <li>All events of one cycle are bundled into a single message.</li>
 * </ul>
 */
public final class AlertManager {

    private static final class State {
        Status confirmed = Status.OK;
        int streak;
        Instant since;
        Instant lastNotified;
    }

    private final Map<String, State> states = new HashMap<>();
    private final List<Notifier> notifiers;
    private final String hostName;
    private final int failuresBefore;
    private final Duration reminder;
    private final Clock clock;

    public AlertManager(List<Notifier> notifiers, String hostName, int failuresBefore, Duration reminder, Clock clock) {
        this.notifiers = notifiers;
        this.hostName = hostName;
        this.failuresBefore = Math.max(1, failuresBefore);
        this.reminder = reminder;
        this.clock = clock;
    }

    /** Processes one monitoring cycle and returns the lines that were sent (empty if nothing to report). */
    public synchronized List<String> process(List<CheckResult> results) {
        Instant now = clock.instant();
        List<String> lines = new ArrayList<>();
        boolean anyProblem = false;

        for (CheckResult r : results) {
            State s = states.computeIfAbsent(r.id(), k -> new State());

            if (r.status() == Status.OK) {
                s.streak = 0;
                if (s.confirmed != Status.OK) {
                    String downFor = s.since == null ? "" : " (was down " + Format.duration(Duration.between(s.since, now)) + ")";
                    lines.add("✅ RECOVERED  " + r.id() + " - " + r.message() + downFor);
                    s.confirmed = Status.OK;
                    s.since = null;
                    s.lastNotified = null;
                }
                continue;
            }

            s.streak++;
            if (s.streak < failuresBefore) {
                continue;
            }

            if (s.confirmed == Status.OK) {
                s.confirmed = r.status();
                s.since = now;
                s.lastNotified = now;
                lines.add(r.status().emoji() + " " + r.status().label() + "  " + r.id() + " - " + r.message());
                anyProblem = true;
            } else if (r.status() != s.confirmed) {
                s.confirmed = r.status();
                s.lastNotified = now;
                lines.add(r.status().emoji() + " NOW " + r.status().label() + "  " + r.id() + " - " + r.message());
                anyProblem = true;
            } else if (!reminder.isZero() && Duration.between(s.lastNotified, now).compareTo(reminder) >= 0) {
                s.lastNotified = now;
                lines.add("🔁 STILL " + r.status().label() + "  " + r.id() + " - " + r.message()
                        + " (for " + Format.duration(Duration.between(s.since, now)) + ")");
                anyProblem = true;
            }
        }

        if (!lines.isEmpty()) {
            String subject = anyProblem
                    ? "🚨 PulseGuard - " + hostName + " needs attention"
                    : "✅ PulseGuard - " + hostName + " recovered";
            dispatch(subject, String.join("\n", lines));
        }
        return lines;
    }

    /** Sends a message to every notifier; one failing notifier never blocks the others. */
    public void dispatch(String subject, String body) {
        for (Notifier n : notifiers) {
            try {
                n.send(subject, body);
            } catch (Exception e) {
                Log.error("Notifier '" + n.name() + "' failed: " + e.getMessage());
            }
        }
    }
}
