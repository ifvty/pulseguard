package com.pulseguard;

import com.pulseguard.alert.AlertManager;
import com.pulseguard.alert.Notifier;
import com.pulseguard.model.CheckResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertManagerTest {

    private final List<String> sent = new ArrayList<>();
    private final MutableClock clock = new MutableClock();

    private final Notifier recorder = new Notifier() {
        @Override public String name() { return "test"; }
        @Override public void send(String subject, String body) { sent.add(subject + "|" + body); }
    };

    private AlertManager manager(int failuresBefore) {
        return new AlertManager(List.of(recorder), "vps", failuresBefore, Duration.ofMinutes(60), clock);
    }

    private static List<CheckResult> one(CheckResult r) {
        return List.of(r);
    }

    @Test
    void doesNotAlertUntilFailureStreakIsReached() {
        AlertManager m = manager(2);
        m.process(one(CheckResult.critical("service:nginx", "nginx is inactive")));
        assertEquals(0, sent.size());
        m.process(one(CheckResult.critical("service:nginx", "nginx is inactive")));
        assertEquals(1, sent.size());
        assertTrue(sent.get(0).contains("service:nginx"));
        assertTrue(sent.get(0).contains("CRITICAL"));
    }

    @Test
    void singleBlipNeverAlerts() {
        AlertManager m = manager(2);
        m.process(one(CheckResult.critical("tcp:mysql", "down")));
        m.process(one(CheckResult.ok("tcp:mysql", "up")));
        m.process(one(CheckResult.critical("tcp:mysql", "down")));
        assertEquals(0, sent.size());
    }

    @Test
    void sendsRecoveryOnlyAfterARealAlert() {
        AlertManager m = manager(1);
        m.process(one(CheckResult.critical("disk:/", "95% used")));
        clock.advance(Duration.ofMinutes(5));
        m.process(one(CheckResult.ok("disk:/", "40% used")));
        assertEquals(2, sent.size());
        assertTrue(sent.get(1).contains("RECOVERED"));
        assertTrue(sent.get(1).contains("5m"));

        // a healthy check that never alerted produces no recovery message
        m.process(one(CheckResult.ok("memory", "fine")));
        assertEquals(2, sent.size());
    }

    @Test
    void doesNotRepeatTheSameAlertEveryCycle() {
        AlertManager m = manager(1);
        for (int i = 0; i < 5; i++) {
            m.process(one(CheckResult.critical("memory", "95% used")));
            clock.advance(Duration.ofMinutes(1));
        }
        assertEquals(1, sent.size());
    }

    @Test
    void sendsReminderAfterTheReminderPeriod() {
        AlertManager m = manager(1);
        m.process(one(CheckResult.critical("memory", "95% used")));
        clock.advance(Duration.ofMinutes(61));
        m.process(one(CheckResult.critical("memory", "95% used")));
        assertEquals(2, sent.size());
        assertTrue(sent.get(1).contains("STILL"));
    }

    @Test
    void escalationFromWarnToCriticalSendsAnUpdate() {
        AlertManager m = manager(1);
        m.process(one(CheckResult.warn("disk:/", "82% used")));
        m.process(one(CheckResult.critical("disk:/", "93% used")));
        assertEquals(2, sent.size());
        assertTrue(sent.get(1).contains("NOW CRITICAL"));
    }

    @Test
    void bundlesAllEventsOfOneCycleIntoOneMessage() {
        AlertManager m = manager(1);
        m.process(List.of(
                CheckResult.critical("service:nginx", "down"),
                CheckResult.critical("disk:/", "97% used"),
                CheckResult.ok("memory", "fine")));
        assertEquals(1, sent.size());
        assertTrue(sent.get(0).contains("service:nginx"));
        assertTrue(sent.get(0).contains("disk:/"));
    }
}
