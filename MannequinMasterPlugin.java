package dev.mannequinmaster;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Team;

public final class MannequinMasterPlugin extends JavaPlugin implements Listener {
    private static MannequinMasterPlugin instance;
    private Bots bots;
    private Squads squads;
    private Actors actors;
    private Recorder recorder;
    private Scripts scripts;
    private MmCommand command;
    private Gui gui;

    static MannequinMasterPlugin get() { return instance; }
    Bots bots() { return bots; }
    Squads squads() { return squads; }
    Actors actors() { return actors; }
    Recorder recorder() { return recorder; }
    Scripts scripts() { return scripts; }
    MmCommand command() { return command; }
    Gui gui() { return gui; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        for (String s : new String[]{"example-smp", "hunter-ambush"}) {
            if (!new File(getDataFolder(), "scripts/" + s + ".txt").exists()) saveResource("scripts/" + s + ".txt", false);
        }

        bots = new Bots(this);
        squads = new Squads(this);
        actors = new Actors(this);
        recorder = new Recorder(this);
        scripts = new Scripts(this);
        command = new MmCommand(this);
        gui = new Gui(this);
        bots.sweepOrphans();

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(recorder, this);
        getServer().getPluginManager().registerEvents(gui, this);

        // one tick loop drives every bot and the recorder
        getServer().getScheduler().runTaskTimer(this, () -> { recorder.tick(); bots.tick(); }, 1L, 1L);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
            event.registrar().register("mm", "MannequinMaster: armies, pro hunters, recordings and actors", List.of("mannequin"), command));
        getLogger().info("MannequinMaster ready. Use /mm help or /mm gui.");
    }

    @Override
    public void onDisable() {
        if (bots != null) bots.removeEverything();
        try {
            for (Team t : new ArrayList<>(Bukkit.getScoreboardManager().getMainScoreboard().getTeams()))
                if (t.getName().startsWith("mm_")) t.unregister();
        } catch (RuntimeException ignored) {}
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Session.forget(e.getPlayer().getUniqueId());
        if (getConfig().getBoolean("bots.remove-on-owner-quit", true)) bots.removeAll(e.getPlayer().getUniqueId());
    }

    /** You can't accidentally hurt your own army. */
    @EventHandler(ignoreCancelled = true)
    public void onFriendlyFire(EntityDamageByEntityEvent e) {
        Bot b = bots.find(e.getEntity());
        if (b != null && b.group.equals("army") && e.getDamager().getUniqueId().equals(b.owner)) e.setCancelled(true);
    }

    /** Bots are immovable, so knockback is applied to the simulated body instead (looks like a real player being hit). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBotHurt(EntityDamageByEntityEvent e) {
        if (!getConfig().getBoolean("fx.knockback", true)) return;
        Bot b = bots.find(e.getEntity());
        if (b == null) return;
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
        double dx = b.x - d.getX(), dz = b.z - d.getZ(), len = Math.hypot(dx, dz);
        if (len < 0.01) { dx = 0; dz = 1; len = 1; }
        b.vx += dx / len * 0.42; b.vz += dz / len * 0.42;
        b.vy = Math.max(b.vy, 0.36);
        b.ground = false;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent e) {
        Bot b = bots.find(e.getEntity());
        if (b == null) return;
        if (!getConfig().getBoolean("bots.drop-items", false)) { e.getDrops().clear(); e.setDroppedExp(0); }
        if (getConfig().getBoolean("bots.broadcast-deaths", true) && !b.silentDeath) {
            Component victim = actors.nameOf(b);
            Player killer = e.getEntity().getKiller();
            Bukkit.broadcast(killer != null
                ? Component.translatable("death.attack.player", victim, killer.name())
                : Component.translatable("death.attack.generic", victim));
        }
        actors.dropFromTeams(b);
        bots.forget(b);
    }
}
