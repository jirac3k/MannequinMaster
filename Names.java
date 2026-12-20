package dev.mannequinmaster;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * Turns skin text into a list of usernames.
 * Tokens: a username, @online (players online now), @seen (everyone who has ever joined this server),
 * @file (plugins/MannequinMaster/usernames.txt), @random (online + seen + file, or a tiny built-in list).
 */
final class Names {
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final String[] BUILTIN = {"Notch", "jeb_", "Dinnerbone", "Grumm", "Searge"};
    private Names() {}

    static List<String> resolve(String raw) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isBlank() || raw.trim().equals("-")) return out;
        for (String tok : raw.split(",")) {
            tok = tok.trim();
            if (tok.isEmpty()) continue;
            switch (tok.toLowerCase(Locale.ROOT)) {
                case "@online" -> out.addAll(shuffled(online()));
                case "@seen" -> out.addAll(shuffled(seen()));
                case "@file" -> out.addAll(shuffled(fromFile()));
                case "@random" -> {
                    Set<String> pool = new LinkedHashSet<>(online());
                    pool.addAll(seen());
                    pool.addAll(fromFile());
                    if (pool.isEmpty()) pool.addAll(Arrays.asList(BUILTIN));
                    out.addAll(shuffled(new ArrayList<>(pool)));
                }
                default -> {
                    if (!VALID.matcher(tok).matches()) throw new IllegalArgumentException("bad skin name '" + tok + "'");
                    out.add(tok);
                }
            }
        }
        return out;
    }

    static boolean valid(String s) { return s != null && VALID.matcher(s).matches(); }

    private static List<String> shuffled(List<String> l) { List<String> c = new ArrayList<>(l); Collections.shuffle(c); return c; }

    private static List<String> online() {
        List<String> n = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (valid(p.getName())) n.add(p.getName());
        return n;
    }

    private static List<String> seen() {
        List<String> n = new ArrayList<>();
        for (OfflinePlayer p : Bukkit.getOfflinePlayers()) if (p.getName() != null && valid(p.getName())) n.add(p.getName());
        return n;
    }

    private static List<String> fromFile() {
        List<String> n = new ArrayList<>();
        Path f = MannequinMasterPlugin.get().getDataFolder().toPath().resolve("usernames.txt");
        try { for (String l : Files.readAllLines(f)) if (valid(l.trim())) n.add(l.trim()); } catch (IOException ignored) {}
        return n;
    }
}
