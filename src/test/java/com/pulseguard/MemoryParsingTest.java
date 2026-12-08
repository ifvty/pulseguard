package com.pulseguard;

import com.pulseguard.check.MemoryCheck;
import com.pulseguard.check.Thresholds;
import com.pulseguard.model.CheckResult;
import com.pulseguard.model.Status;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MemoryParsingTest {

    private static Path meminfo(List<String> lines) throws IOException {
        Path p = Files.createTempFile("meminfo", ".txt");
        Files.write(p, lines);
        p.toFile().deleteOnExit();
        return p;
    }

    @Test
    void usesMemAvailableNotMemFree() throws Exception {
        Path p = meminfo(List.of(
                "MemTotal:       10000000 kB",
                "MemFree:          500000 kB",
                "MemAvailable:    7000000 kB",
                "Buffers:          100000 kB",
                "Cached:          3000000 kB"));
        CheckResult r = MemoryCheck.forFile(new Thresholds(80, 90), p).run();
        assertEquals(Status.OK, r.status());          // 30% used, not 95%
        assertTrue(r.message().contains("30.0%"));
    }

    @Test
    void flagsCriticalWhenAlmostNothingIsAvailable() throws Exception {
        Path p = meminfo(List.of(
                "MemTotal:       10000000 kB",
                "MemAvailable:     400000 kB"));
        CheckResult r = MemoryCheck.forFile(new Thresholds(80, 90), p).run();
        assertEquals(Status.CRITICAL, r.status());
    }

    @Test
    void fallsBackForOldKernelsWithoutMemAvailable() throws Exception {
        Path p = meminfo(List.of(
                "MemTotal:       10000000 kB",
                "MemFree:         1000000 kB",
                "Buffers:          500000 kB",
                "Cached:          1500000 kB"));
        CheckResult r = MemoryCheck.forFile(new Thresholds(80, 90), p).run();
        assertTrue(r.message().contains("70.0%"));
        assertEquals(Status.OK, r.status());
    }
}
