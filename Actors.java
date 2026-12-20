package dev.mannequinmaster;

import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/** Player-like behaviour for single named mannequins: chat, join/leave, advancements, deaths, team colours. */
final class Actors {
    static final Map<String, String> DEATHS = Map.of(
        "slain", "death.attack.player", "arrow", "death.attack.arrow", "fell", "death.fell.accident.generic",
        "void", "death.attack.outOfWorld", "fire", "death.attack.onFire", "explode", "death.attack.explosion.player",
        "lava", "death.attack.lava", "drown", "death.attack.drown");

    private final MannequinMasterPlugin plugin;
    Actors(MannequinMasterPlugin plugin) { this.plugin = plugin; }

    private Scoreboard board() { return Bukkit.getScoreboardManager().getMainScoreboard(); }

    /** Name as it would look on a player: team prefix and colour included. */
    Component nameOf(UUID owner, String name) {
        Bot b = plugin.bots().actor(owner, name);
        if (b == null) return Component.text(name);
        return nameOf(b);
    }

    Component nameOf(Bot b) {
        String label = b.name != null ? b.name : "Soldier";
        Team t = board().getEntryTeam(b.e.getUniqueId().toString());
        if (t == null) return Component.text(label);
        Component c = Component.text(label);
        if (t.hasColor()) c = c.color(t.color());
        return t.prefix().append(c);
    }

    void join(UUID owner, String name) {
        Bukkit.broadcast(Component.translatable("multiplayer.player.joined", NamedTextColor.YELLOW, nameOf(owner, name)));
    }

    void leave(UUID owner, String name) {
        Bukkit.broadcast(Component.translatable("multiplayer.player.left", NamedTextColor.YELLOW, nameOf(owner, name)));
    }

    void chat(UUID owner, String name, String msg) {
        Bukkit.broadcast(Component.translatable("chat.type.text", nameOf(owner, name), Component.text(msg)));
    }

    void advancement(UUID owner, String name, String kind, String title) {
        TextColor c = kind.equals("challenge") ? NamedTextColor.DARK_PURPLE : NamedTextColor.GREEN;
        Bukkit.broadcast(Component.translatable("chat.type.advancement." + kind, nameOf(owner, name), Component.text("[" + title + "]", c)));
    }

    void death(UUID owner, String victim, String kind, String killer) {
        String key = DEATHS.get(kind);
        if (key == null) throw new IllegalArgumentException("kinds: " + DEATHS.keySet());
        boolean withKiller = key.equals("death.attack.player") || key.equals("death.attack.arrow") || key.equals("death.attack.explosion.player");
        if (withKiller && killer == null) throw new IllegalArgumentException("that death type needs a killer name");
        Component v = nameOf(owner, victim);
        Bukkit.broadcast(withKiller ? Component.translatable(key, v, nameOf(owner, killer)) : Component.translatable(key, v));
    }

    /** Puts bots on a scoreboard team so their name tag / glow takes a colour and optional prefix. */
    void color(Bot b, String colour, String prefix) {
        NamedTextColor c = NamedTextColor.NAMES.value(colour.toLowerCase());
        if (c == null) throw new IllegalArgumentException("unknown colour '" + colour + "'");
        String tn = prefix == null ? "mm_" + colour : "mm_r_" + Integer.toHexString((colour + prefix).hashCode());
        Scoreboard sb = board();
        Team t = sb.getTeam(tn);
        if (t == null) {
            t = sb.registerNewTeam(tn);
            t.color(c);
            if (prefix != null) t.prefix(Component.text(prefix + " ", c));
        }
        String entry = b.e.getUniqueId().toString();
        Team old = sb.getEntryTeam(entry);
        if (old != null && old != t) old.removeEntry(entry);
        t.addEntry(entry);
    }

    void dropFromTeams(Bot b) {
        Team t = board().getEntryTeam(b.e.getUniqueId().toString());
        if (t != null && t.getName().startsWith("mm_")) t.removeEntry(b.e.getUniqueId().toString());
    }
}
