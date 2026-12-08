package com.pulseguard.model;

/** Outcome of running one check once. */
public record CheckResult(String id, Status status, String message) {

    public static CheckResult ok(String id, String message)       { return new CheckResult(id, Status.OK, message); }
    public static CheckResult warn(String id, String message)     { return new CheckResult(id, Status.WARN, message); }
    public static CheckResult critical(String id, String message) { return new CheckResult(id, Status.CRITICAL, message); }
}
