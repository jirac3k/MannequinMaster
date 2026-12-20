package dev.mannequinmaster;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** Registry of every mannequin the plugin controls; also the per-tick driver. */
final class Bots {
    private final MannequinMasterPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, Bot> bots = new LinkedHashMap<>();

    Bots(MannequinMasterPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "bot");
    }

    Bot spawn(Player owner, String group, String name, String skin, Location loc, boolean showName) {
        int max = plugin.getConfig().getInt("limits.max-bots-per-player", 60);
        if (count(owner.getUniqueId()) >= max) throw new IllegalArgumentException("bot limit reached (" + max + ")");
        Mannequin m = loc.getWorld().spawn(loc, Mannequin.class, e -> {
            e.setImmovable(true);
            e.setDescription(null);
            e.setPersistent(false);
            e.setRemoveWhenFarAway(false);
            e.setCanPickupItems(false);
            e.getPersistentDataContainer().set(key, PersistentDataType.STRING, group);
            if (skin != null) e.setProfile(ResolvableProfile.resolvableProfile().name(skin).build());
            if (name != null && showName) { e.customName(Component.text(name)); e.setCustomNameVisible(true); }
        });
        Bot b = new Bot(m, owner.getUniqueId(), group, name);
        b.yaw = loc.getYaw();
        bots.put(m.getUniqueId(), b);
        return b;
    }

    // ---------- lookups ----------
    int count(UUID owner) { int n = 0; for (Bot b : bots.values()) if (b.owner.equals(owner)) n++; return n; }

    List<Bot> of(UUID owner, String group) {
        List<Bot> l = new ArrayList<>();
        for (Bot b : bots.values()) if (b.owner.equals(owner) && b.group.equals(group)) l.add(b);
        return l;
    }

    List<Bot> all(UUID owner) {
        List<Bot> l = new ArrayList<>();
        for (Bot b : bots.values()) if (b.owner.equals(owner)) l.add(b);
        return l;
    }

    Bot actor(UUID owner, String name) {
        for (Bot b : bots.values()) if (b.owner.equals(owner) && b.group.equals("actor") && b.name != null && b.name.equalsIgnoreCase(name)) return b;
        return null;
    }

    Bot find(Entity e) { return bots.get(e.getUniqueId()); }

    List<String> actorNames(UUID owner) {
        List<String> l = new ArrayList<>();
        for (Bot b : bots.values()) if (b.owner.equals(owner) && b.group.equals("actor") && b.name != null) l.add(b.name);
        return l;
    }

    // ---------- removal ----------
    void remove(Bot b) {
        bots.remove(b.e.getUniqueId());
        if (b.ai instanceof Fighter f) f.cleanup();
        if (b.e.isValid()) b.e.remove();
    }

    /** Unregister without touching the entity (used when it already died). */
    void forget(Bot b) { bots.remove(b.e.getUniqueId()); if (b.ai instanceof Fighter f) f.cleanup(); }

    void removeGroup(UUID owner, String group) { for (Bot b : of(owner, group)) remove(b); }
    void removeAll(UUID owner) { for (Bot b : all(owner)) remove(b); }
    void removeEverything() { for (Bot b : new ArrayList<>(bots.values())) remove(b); bots.clear(); }

    /** Removes mannequins left behind by a crash (they carry our tag). */
    void sweepOrphans() {
        for (World w : plugin.getServer().getWorlds())
            for (Mannequin m : w.getEntitiesByClass(Mannequin.class))
                if (m.getPersistentDataContainer().has(key, PersistentDataType.STRING) && !bots.containsKey(m.getUniqueId())) m.remove();
    }

    // ---------- tick ----------
    void tick() {
        for (Bot b : new ArrayList<>(bots.values())) {
            if (!b.valid()) { bots.remove(b.e.getUniqueId()); if (b.ai instanceof Fighter f) f.cleanup(); continue; }
            try {
                b.ai.tick(b);
                Fx.walk(plugin, b);
                b.sync();
            } catch (RuntimeException ex) {
                plugin.getLogger().warning("Bot error (" + b.group + "): " + ex);
                b.ai = Behavior.IDLE;
            }
        }
    }
}
