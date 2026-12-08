package com.pulseguard.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Minimal console logger (journald/systemd captures stdout and stderr). */
public final class Log {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private Log() { }

    public static void info(String msg)  { System.out.println(TIME.format(Instant.now()) + " INFO  " + msg); }
    public static void warn(String msg)  { System.out.println(TIME.format(Instant.now()) + " WARN  " + msg); }
    public static void error(String msg) { System.err.println(TIME.format(Instant.now()) + " ERROR " + msg); }
}
