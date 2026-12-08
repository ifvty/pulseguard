package com.pulseguard.alert;

import com.pulseguard.config.Config;

import java.util.ArrayList;
import java.util.List;

/** Builds the notifiers that are configured. */
public final class Notifiers {

    private Notifiers() { }

    public static List<Notifier> fromConfig(Config c) {
        List<Notifier> list = new ArrayList<>();

        String token = c.get("notify.telegram.token");
        String chatId = c.get("notify.telegram.chatId");
        if (token != null && chatId != null) {
            list.add(new TelegramNotifier(token, chatId));
        }
        String discord = c.get("notify.discord.webhook");
        if (discord != null) {
            list.add(new DiscordNotifier(discord));
        }
        String slack = c.get("notify.slack.webhook");
        if (slack != null) {
            list.add(new SlackNotifier(slack));
        }
        return list;
    }
}
