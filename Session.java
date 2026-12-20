package dev.mannequinmaster;

import java.util.*;
import org.bukkit.entity.Player;

/** Per-player settings (GUI choices, waypoints, hunter loadout). Lives in memory only. */
final class Session {
    private static final Map<UUID, Session> ALL = new HashMap<>();

    int count = 8;
    Formation formation = Formation.WEDGE;
    double spacing = 2.0;
    int kit = 6;                          // index into Kits.MATS (6 = netherite)
    int skinMode = 0;                     // 0 none, 1 @random, 2 @online, 3 @seen
    final List<double[]> path = new ArrayList<>();
    Fighter.Kind[] kinds = {Fighter.Kind.MACE, Fighter.Kind.CART, Fighter.Kind.SWORD};
    int[] skills = {3, 3, 3};            // pro
    UUID target;
    boolean trim = true;

    static Session of(Player p) { return ALL.computeIfAbsent(p.getUniqueId(), k -> new Session()); }
    static void forget(UUID id) { ALL.remove(id); }

    String skinSpec() {
        return switch (skinMode) { case 1 -> "@random"; case 2 -> "@online"; case 3 -> "@seen"; default -> ""; };
    }
}
