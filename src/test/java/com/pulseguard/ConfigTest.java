package com.pulseguard;

import com.pulseguard.config.Config;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConfigTest {

    @Test
    void parsesListsAndNamedEntries() {
        Config c = Config.of(Map.of(
                "systemd.services", " nginx , mysql,, ssh ",
                "http.checks", "site@https://example.com/a@b,api@https://api.example.com"));
        assertEquals(List.of("nginx", "mysql", "ssh"), c.getList("systemd.services", null));
        assertEquals("https://example.com/a@b", c.getNamed("http.checks").get("site"));
        assertEquals("https://api.example.com", c.getNamed("http.checks").get("api"));
    }

    @Test
    void usesDefaultsForMissingOrBlankValues() {
        Config c = Config.of(Map.of("blank", "   "));
        assertEquals(60, c.getInt("interval.seconds", 60));
        assertEquals("fallback", c.get("blank", "fallback"));
        assertEquals(List.of("/"), c.getList("disk.paths", "/"));
    }

    @Test
    void rejectsNonNumericNumbers() {
        Config c = Config.of(Map.of("interval.seconds", "abc"));
        assertThrows(IllegalArgumentException.class, () -> c.getInt("interval.seconds", 60));
    }
}
