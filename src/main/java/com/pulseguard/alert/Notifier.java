package com.pulseguard.alert;

/** A destination for alerts (Telegram, Discord, Slack, console, ...). */
public interface Notifier {

    String name();

    void send(String subject, String body) throws Exception;
}
