package dev.mannequinmaster;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;

/** Records a player's movement every tick (position, look, pose, arm swings) and replays it on the army. */
final class Recorder implements Listener {
    record Frame(double x, double y, double z, float yaw, float pitch, Pose pose, boolean swing) {}

    private static final class Active { final List<Frame> frames = new ArrayList<>(); boolean swing; }

    private final MannequinMasterPlugin plugin;
    private final Map<UUID, Active> active = new HashMap<>();
    private final Map<UUID, List<Frame>> tapes = new HashMap<>();

    Recorder(MannequinMasterPlugin plugin) { this.plugin = plugin; }

    boolean isRecording(Player p) { return active.containsKey(p.getUniqueId()); }
    List<Frame> tape(Player p) { return tapes.getOrDefault(p.getUniqueId(), List.of()); }

    void start(Player p) { active.put(p.getUniqueId(), new Active()); }

    int stop(Player p) {
        Active a = active.remove(p.getUniqueId());
        if (a == null) return 0;
        tapes.put(p.getUniqueId(), a.frames);
        return a.frames.size();
    }

    void tick() {
        if (active.isEmpty()) return;
        for (Map.Entry<UUID, Active> en : active.entrySet()) {
            Player p = plugin.getServer().getPlayer(en.getKey());
            if (p == null) continue;
            Active a = en.getValue();
            Pose pose = p.isGliding() ? Pose.FALL_FLYING : p.isSwimming() ? Pose.SWIMMING : p.isSneaking() ? Pose.CROUCHING : Pose.STANDING;
            a.frames.add(new Frame(p.getX(), p.getY(), p.getZ(), p.getLocation().getYaw(), p.getLocation().getPitch(), pose, a.swing));
            a.swing = false;
            if (a.frames.size() > 20 * 60 * 10) { stop(p); p.sendMessage("Recording stopped (10 minute limit)."); }
        }
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent e) {
        Active a = active.get(e.getPlayer().getUniqueId());
        if (a != null) a.swing = true;
        // army swings along with its owner
        if (plugin.getConfig().getBoolean("follow.mimic-swing", true))
            for (Bot b : plugin.bots().of(e.getPlayer().getUniqueId(), "army"))
                if (b.ai instanceof Behaviors.Follow) b.e.swingMainHand();
    }

    // ---------- files ----------
    private Path dir() { return plugin.getDataFolder().toPath().resolve("recordings"); }

    void save(Player p, String name) {
        List<Frame> t = tape(p);
        if (t.isEmpty()) throw new IllegalArgumentException("nothing recorded yet");
        if (!name.matches("[A-Za-z0-9_\\-]{1,32}")) throw new IllegalArgumentException("bad name");
        List<String> lines = new ArrayList<>();
        for (Frame f : t)
            lines.add(String.format(Locale.ROOT, "%.4f %.4f %.4f %.2f %.2f %s %d", f.x(), f.y(), f.z(), f.yaw(), f.pitch(), f.pose().name(), f.swing() ? 1 : 0));
        try { Files.createDirectories(dir()); Files.write(dir().resolve(name + ".txt"), lines); }
        catch (IOException e) { throw new IllegalArgumentException("couldn't save: " + e.getMessage()); }
    }

    int load(Player p, String name) {
        if (!name.matches("[A-Za-z0-9_\\-]{1,32}")) throw new IllegalArgumentException("bad name");
        List<Frame> out = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(dir().resolve(name + ".txt"))) {
                String[] s = line.trim().split("\\s+");
                if (s.length < 7) continue;
                out.add(new Frame(Double.parseDouble(s[0]), Double.parseDouble(s[1]), Double.parseDouble(s[2]),
                    Float.parseFloat(s[3]), Float.parseFloat(s[4]), Pose.valueOf(s[5]), s[6].equals("1")));
            }
        } catch (IOException e) { throw new IllegalArgumentException("no recording called '" + name + "'"); }
        tapes.put(p.getUniqueId(), out);
        return out.size();
    }
}
