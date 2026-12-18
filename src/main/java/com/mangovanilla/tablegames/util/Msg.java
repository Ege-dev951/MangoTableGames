package com.mangovanilla.tablegames.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;

/** Small helper for MiniMessage formatted text. All text in this plugin is English. */
public final class Msg {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final String PREFIX = "<gold><bold>TABLES</bold></gold> <dark_gray>»</dark_gray> ";

    private Msg() {
    }

    public static Component mm(String text) {
        return MM.deserialize(text);
    }

    /** Same as mm() but without the default italic used for item names and lore. */
    public static Component plain(String text) {
        return MM.deserialize("<!italic>" + text);
    }

    public static void info(CommandSender to, String text) {
        to.sendMessage(mm(PREFIX + "<gray>" + text));
    }

    public static void error(CommandSender to, String text) {
        to.sendMessage(mm(PREFIX + "<red>" + text));
    }
}