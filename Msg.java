package dev.mannequinmaster;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

final class Msg {
    private Msg() {}
    static void ok(CommandSender s, String t) { s.sendMessage(Component.text("[mm] ", NamedTextColor.GOLD).append(Component.text(t, NamedTextColor.WHITE))); }
    static void err(CommandSender s, String t) { s.sendMessage(Component.text("[mm] ", NamedTextColor.GOLD).append(Component.text(t, NamedTextColor.RED))); }
}
