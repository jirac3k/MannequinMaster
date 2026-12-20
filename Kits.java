package dev.mannequinmaster;

import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Mannequin;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;

final class Kits {
    static final String[] MATS = {"none", "leather", "chainmail", "iron", "gold", "diamond", "netherite"};
    private Kits() {}

    static Material material(String s) {
        String n = s.toLowerCase(Locale.ROOT).replace("minecraft:", "").trim();
        Material m = Material.matchMaterial(n);
        if (m == null) throw new IllegalArgumentException("unknown item '" + s + "'");
        return m;
    }

    static ItemStack piece(String mat, String part, boolean trim, int prot, int unb, int ff) {
        String prefix = mat.equals("gold") ? "GOLDEN" : mat.toUpperCase(Locale.ROOT);
        ItemStack it = new ItemStack(Material.valueOf(prefix + "_" + part));
        ItemMeta meta = it.getItemMeta();
        if (trim && meta instanceof ArmorMeta am) am.setTrim(new ArmorTrim(TrimMaterial.NETHERITE, TrimPattern.SILENCE));
        if (prot > 0) meta.addEnchant(Enchantment.PROTECTION, prot, true);
        if (unb > 0) meta.addEnchant(Enchantment.UNBREAKING, unb, true);
        if (ff > 0) meta.addEnchant(Enchantment.FEATHER_FALLING, ff, true);
        it.setItemMeta(meta);
        return it;
    }

    static void armor(Mannequin e, String mat, boolean trim, int prot, int unb, int ff) {
        EntityEquipment eq = e.getEquipment();
        if (mat.equals("none")) {
            eq.setHelmet(null); eq.setChestplate(null); eq.setLeggings(null); eq.setBoots(null);
            return;
        }
        eq.setHelmet(piece(mat, "HELMET", trim, prot, unb, 0));
        eq.setChestplate(piece(mat, "CHESTPLATE", trim, prot, unb, 0));
        eq.setLeggings(piece(mat, "LEGGINGS", trim, prot, unb, 0));
        eq.setBoots(piece(mat, "BOOTS", trim, prot, unb, ff));
        noDrops(e);
    }

    static ItemStack enchanted(Material m, Enchantment en, int level, int unb) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (level > 0 && en != null) meta.addEnchant(en, level, true);
        if (unb > 0) meta.addEnchant(Enchantment.UNBREAKING, unb, true);
        it.setItemMeta(meta);
        return it;
    }

    static void noDrops(Mannequin e) {
        EntityEquipment eq = e.getEquipment();
        for (EquipmentSlot s : EquipmentSlot.values()) {
            try { eq.setDropChance(s, 0f); } catch (RuntimeException ignored) {}
        }
    }
}
