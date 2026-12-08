package com.pulseguard.alert;

import com.pulseguard.util.Format;

import java.io.IOException;

/** Sends alerts to a Slack channel through an incoming webhook URL. */
public final class SlackNotifier implements Notifier {

    private final String webhookUrl;

    public SlackNotifier(String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    @Override
    public String name() {
        return "slack";
    }

    @Override
    public void send(String subject, String body) throws IOException, InterruptedException {
        String text = HttpPoster.truncate("*" + subject + "*\n" + body, 3500);
        HttpPoster.postJson(webhookUrl, "{\"text\":\"" + Format.jsonEscape(text) + "\"}");
    }
}
