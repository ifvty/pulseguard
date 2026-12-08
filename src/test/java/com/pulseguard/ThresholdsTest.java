package com.pulseguard;

import com.pulseguard.check.Thresholds;
import com.pulseguard.model.Status;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ThresholdsTest {

    @Test
    void evaluatesAgainstWarnAndCritical() {
        Thresholds t = new Thresholds(80, 90);
        assertEquals(Status.OK, t.evaluate(79.9));
        assertEquals(Status.WARN, t.evaluate(80));
        assertEquals(Status.WARN, t.evaluate(89.9));
        assertEquals(Status.CRITICAL, t.evaluate(90));
        assertEquals(Status.CRITICAL, t.evaluate(100));
    }

    @Test
    void rejectsWarnAboveCritical() {
        assertThrows(IllegalArgumentException.class, () -> new Thresholds(90, 80));
        assertThrows(IllegalArgumentException.class, () -> new Thresholds(80, 80));
    }
}
