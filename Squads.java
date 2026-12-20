package dev.mannequinmaster;

import java.util.*;
import java.util.function.Function;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;

/** Spawning and commanding groups: the army (formations) and hunter squads. */
final class Squads {
    record Spec(Fighter.Kind kind, int count, int skill) {}

    private final MannequinMasterPlugin plugin;
    Squads(MannequinMasterPlugin plugin) { this.plugin = plugin; }

    // ---------------------------------------------------------------- army
    void summonArmy(Player p, int n, Formation f, double spacing, String kit, String weapon, List<String> skins) {
        Bots bots = plugin.bots();
        bots.removeGroup(p.getUniqueId(), "army");
        boolean names = plugin.getConfig().getBoolean("bots.show-army-names", false);
        double yr = Math.toRadians(p.getLocation().getYaw());
        for (int i = 0; i < n; i++) {
            double[] s = f.slot(i, n, spacing);
            double x = p.getX() + Math.cos(yr) * s[0] - Math.sin(yr) * s[1];
            double z = p.getZ() + Math.sin(yr) * s[0] + Math.cos(yr) * s[1];
            Location loc = new Location(p.getWorld(), x, p.getY(), z, p.getLocation().getYaw(), 0);
            String skin = skins.isEmpty() ? null : skins.get(i % skins.size());
            Bot b = bots.spawn(p, "army", skin != null ? skin : "Soldier " + (i + 1), skin, loc, names);
            b.formation = f; b.slot = i; b.slots = n; b.spacing = spacing;
            Body.unstick(b);
            if (!kit.equals("none")) Kits.armor(b.e, kit, false, 0, 0, 0);
            if (weapon != null && !weapon.isBlank() && !weapon.equals("-")) {
                b.e.getEquipment().setItemInMainHand(new ItemStack(Kits.material(weapon)));
                Kits.noDrops(b.e);
            }
        }
    }

    void command(Player p, Function<Bot, Behavior> ai) {
        List<Bot> army = plugin.bots().of(p.getUniqueId(), "army");
        if (army.isEmpty()) throw new IllegalArgumentException("you have no army (use /mm army <count>)");
        for (Bot b : army) { if (b.ai instanceof Fighter f) f.release(b); b.ai = ai.apply(b); }
    }

    void reform(Player p, Formation f) {
        List<Bot> army = plugin.bots().of(p.getUniqueId(), "army");
        if (army.isEmpty()) throw new IllegalArgumentException("you have no army");
        double yr = Math.toRadians(p.getLocation().getYaw());
        for (Bot b : army) {
            b.formation = f;
            double[] s = f.slot(b.slot, b.slots, b.spacing);
            b.warp(p.getX() + Math.cos(yr) * s[0] - Math.sin(yr) * s[1], p.getY(), p.getZ() + Math.sin(yr) * s[0] + Math.cos(yr) * s[1]);
            Body.unstick(b);
        }
    }

    // ---------------------------------------------------------------- hunters
    void launchHunters(Player owner, Player target, List<Spec> specs, String skins, boolean trim) {
        if (target.hasPermission("mannequinmaster.immune")) throw new IllegalArgumentException(target.getName() + " is immune to hunters");
        Bots bots = plugin.bots();
        bots.removeGroup(owner.getUniqueId(), "hunter");
        List<String> names = Names.resolve(skins);
        int total = 0;
        for (Spec s : specs) total += s.count();
        if (total <= 0) throw new IllegalArgumentException("no hunters requested");
        double base = Util.RND.nextDouble() * Math.PI * 2;
        int idx = 0;
        for (Spec spec : specs) {
            for (int c = 0; c < spec.count(); c++, idx++) {
                double a = base + 2 * Math.PI * idx / total + Util.RND.nextDouble() * 0.4, r = 16 + 3 * (idx % 4);
                double x = target.getX() + Math.sin(a) * r, z = target.getZ() + Math.cos(a) * r;
                int hy = target.getWorld().getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z)) + 1;
                double y = hy <= target.getY() + 3 ? hy : target.getY();
                String skin = names.isEmpty() ? null : names.get(idx % names.size());
                String label = skin != null ? skin : spec.kind().name().charAt(0) + spec.kind().name().substring(1).toLowerCase(Locale.ROOT) + " " + Fighter.SKILLS[spec.skill()];
                Bot b = bots.spawn(owner, "hunter", label, skin, new Location(target.getWorld(), x, y, z), true);
                b.yaw = (float) Util.yawTo(target.getX() - x, target.getZ() - z);
                Body.unstick(b);
                equipHunter(b.e, spec.kind(), spec.skill(), trim);
                b.ai = new Fighter(spec.kind(), spec.skill(), target.getUniqueId());
            }
        }
    }

    private void equipHunter(Mannequin e, Fighter.Kind kind, int k, boolean trim) {
        int unb = Fighter.UNB[k], en = Fighter.ENCH[k];
        Kits.armor(e, "netherite", trim, Fighter.PROT[k], unb, k >= 3 ? 4 : 0);
        EntityEquipment eq = e.getEquipment();
        switch (kind) {
            case SWORD -> eq.setItemInMainHand(Kits.enchanted(Material.NETHERITE_SWORD, Enchantment.SHARPNESS, en, unb));
            case AXE -> eq.setItemInMainHand(Kits.enchanted(Material.NETHERITE_AXE, Enchantment.SHARPNESS, en, unb));
            case MACE -> eq.setItemInMainHand(Kits.enchanted(Material.MACE, Enchantment.DENSITY, en, unb));
            case ELYMACE -> {
                eq.setItemInMainHand(Kits.enchanted(Material.MACE, Enchantment.DENSITY, en, unb));
                eq.setChestplate(Kits.enchanted(Material.ELYTRA, null, 0, unb));
            }
            case CART -> eq.setItemInMainHand(new ItemStack(Material.FLINT_AND_STEEL));
            case CRYSTAL -> eq.setItemInMainHand(new ItemStack(Material.END_CRYSTAL));
            case BOW -> eq.setItemInMainHand(Kits.enchanted(Material.BOW, Enchantment.POWER, en, unb));
        }
        boolean melee = kind == Fighter.Kind.SWORD || kind == Fighter.Kind.AXE;
        if (melee) eq.setItemInOffHand(k >= 2 ? new ItemStack(Material.SHIELD) : null);
        else eq.setItemInOffHand(new ItemStack(Material.TOTEM_OF_UNDYING));
        Kits.noDrops(e);
    }

    /** "mace:pro", "mace:3:pro", "elymace:god" ... */
    static Spec parseSpec(String s) {
        String[] p = s.split(":");
        if (p.length == 2) return new Spec(Fighter.Kind.parse(p[0]), 1, Fighter.skill(p[1]));
        if (p.length == 3) return new Spec(Fighter.Kind.parse(p[0]), Util.clamp(Integer.parseInt(p[1]), 1, 20), Fighter.skill(p[2]));
        throw new IllegalArgumentException("squad format is kind:skill or kind:count:skill, e.g. mace:pro or sword:4:good");
    }
}
