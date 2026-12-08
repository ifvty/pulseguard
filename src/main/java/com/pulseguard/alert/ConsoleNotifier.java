package com.pulseguard.alert;

import com.pulseguard.util.Log;

/** Prints alerts to the log. Used when no other notifier is configured. */
public final class ConsoleNotifier implements Notifier {

    @Override
    public String name() {
        return "console";
    }

    @Override
    public void send(String subject, String body) {
        Log.warn("ALERT: " + subject + System.lineSeparator() + body);
    }
}
