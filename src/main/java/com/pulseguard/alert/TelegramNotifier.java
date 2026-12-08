package com.pulseguard.alert;

import com.pulseguard.util.Format;

import java.io.IOException;

/** Sends alerts through a Telegram bot (create one with @BotFather). */
public final class TelegramNotifier implements Notifier {

    private final String token;
    private final String chatId;

    public TelegramNotifier(String token, String chatId) {
        this.token = token;
        this.chatId = chatId;
    }

    @Override
    public String name() {
        return "telegram";
    }

    @Override
    public void send(String subject, String body) throws IOException, InterruptedException {
        String text = HttpPoster.truncate(subject + "\n" + body, 4000);
        String json = "{\"chat_id\":\"" + Format.jsonEscape(chatId) + "\",\"text\":\"" + Format.jsonEscape(text) + "\"}";
        HttpPoster.postJson("https://api.telegram.org/bot" + token + "/sendMessage", json);
    }
}
