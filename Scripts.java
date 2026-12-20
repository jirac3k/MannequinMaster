package dev.mannequinmaster;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.bukkit.command.CommandSender;
import org.bukkit.scheduler.BukkitRunnable;

/** Runs scripts: one /mm command per line, with `wait 2s`, `rwait 20 60` and `repeat N ... end`. */
final class Scripts {
    private final MannequinMasterPlugin plugin;
    Scripts(MannequinMasterPlugin plugin) { this.plugin = plugin; }

    List<String> list() {
        List<String> n = new ArrayList<>();
        Path d = plugin.getDataFolder().toPath().resolve("scripts");
        try (var s = Files.list(d)) { s.forEach(f -> { String fn = f.getFileName().toString(); if (fn.endsWith(".txt")) n.add(fn.substring(0, fn.length() - 4)); }); }
        catch (IOException ignored) {}
        Collections.sort(n);
        return n;
    }

    void run(CommandSender sender, String name) {
        if (!name.matches("[A-Za-z0-9_\\-]{1,32}")) throw new IllegalArgumentException("bad script name");
        Path f = plugin.getDataFolder().toPath().resolve("scripts").resolve(name + ".txt");
        List<String> lines;
        try { lines = Files.readAllLines(f); }
        catch (IOException e) { throw new IllegalArgumentException("no script called '" + name + "' in plugins/MannequinMaster/scripts"); }
        List<String> flat = new ArrayList<>();
        expand(lines, flat);
        Msg.ok(sender, "Running script '" + name + "' (" + flat.size() + " steps).");
        step(sender, flat, 0);
    }

    private void expand(List<String> lines, List<String> out) {
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).strip();
            String low = line.toLowerCase(Locale.ROOT);
            if (low.startsWith("repeat ")) {
                int count = Util.clamp(Integer.parseInt(line.substring(7).strip()), 0, 1000);
                List<String> body = new ArrayList<>();
                int nest = 1, j = i + 1;
                for (; j < lines.size(); j++) {
                    String l = lines.get(j).strip().toLowerCase(Locale.ROOT);
                    if (l.startsWith("repeat ")) nest++;
                    else if (l.equals("end") && --nest == 0) break;
                    body.add(lines.get(j));
                }
                for (int k = 0; k < count && out.size() < 20000; k++) expand(body, out);
                i = j;
            } else if (!line.isEmpty() && !line.startsWith("#")) {
                out.add(line);
            }
        }
    }

    private void step(CommandSender sender, List<String> flat, int start) {
        int i = start;
        while (i < flat.size()) {
            String line = flat.get(i++);
            String[] t = line.split("\\s+");
            String c = t[0].toLowerCase(Locale.ROOT);
            if (c.equals("wait") || c.equals("rwait")) {
                int ticks;
                try {
                    int a = ticks(t[1]);
                    ticks = c.equals("wait") ? a : a + Util.RND.nextInt(Math.max(1, ticks(t[2]) - a + 1));
                } catch (RuntimeException ex) { Msg.err(sender, "bad wait line: " + line); ticks = 1; }
                final int next = i;
                new BukkitRunnable() { @Override public void run() { step(sender, flat, next); } }.runTaskLater(plugin, Math.max(1, ticks));
                return;
            }
            plugin.command().run(sender, line.startsWith("/") ? line.substring(1).split("\\s+") : t);
        }
    }

    static int ticks(String s) {
        s = s.toLowerCase(Locale.ROOT);
        return s.endsWith("s") ? (int) Math.round(Double.parseDouble(s.substring(0, s.length() - 1)) * 20) : Integer.parseInt(s);
    }
}
