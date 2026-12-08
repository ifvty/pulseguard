package com.pulseguard.alert;

import com.pulseguard.util.Format;

import java.io.IOException;

/** Sends alerts to a Discord channel through an incoming webhook URL. */
public final class DiscordNotifier implements Notifier {

    private final String webhookUrl;

    public DiscordNotifier(String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    @Override
    public String name() {
        return "discord";
    }

    @Override
    public void send(String subject, String body) throws IOException, InterruptedException {
        String text = HttpPoster.truncate("**" + subject + "**\n" + body, 1900);
        HttpPoster.postJson(webhookUrl, "{\"content\":\"" + Format.jsonEscape(text) + "\"}");
    }
}
