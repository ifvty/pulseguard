package com.pulseguard.model;

/** Health of a single check. Ordered from best to worst. */
public enum Status {
    OK("OK", "✅"),
    WARN("WARN", "🟡"),
    CRITICAL("CRITICAL", "🔴");

    private final String label;
    private final String emoji;

    Status(String label, String emoji) {
        this.label = label;
        this.emoji = emoji;
    }

    public String label() { return label; }
    public String emoji() { return emoji; }
}
