package dev.mannequinmaster;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

/** Chest menus: army control, hunter loadout, target picker. Every button just runs a /mm command. */
final class Gui implements Listener {
    enum Page { MAIN, HUNT, TARGET }

    private static final class Holder implements InventoryHolder {
        final Page page; Inventory inv;
        Holder(Page page) { this.page = page; }
        @Override public Inventory getInventory() { return inv; }
    }

    private final MannequinMasterPlugin plugin;
    Gui(MannequinMasterPlugin plugin) { this.plugin = plugin; }

    private static Component txt(String s, NamedTextColor c) { return Component.text(s, c).decoration(TextDecoration.ITALIC, false); }

    private static ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(txt(name, NamedTextColor.WHITE));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(txt(s, NamedTextColor.GRAY));
        meta.lore(l);
        it.setItemMeta(meta);
        return it;
    }

    void open(Player p, Page page) {
        Session s = Session.of(p);
        Holder h = new Holder(page);
        int size = page == Page.TARGET ? 54 : 36;
        Inventory inv = Bukkit.createInventory(h, size, Component.text(switch (page) {
            case MAIN -> "Mannequin Master"; case HUNT -> "Pro hunters"; case TARGET -> "Pick a target"; }));
        h.inv = inv;
        switch (page) {
            case MAIN -> {
                inv.setItem(10, item(Material.ARMOR_STAND, "Army size: " + s.count, "Left +1, right -1", "Shift: 5 at a time"));
                inv.setItem(11, item(Material.COMPASS, "Formation: " + s.formation.name().toLowerCase(Locale.ROOT), "Click to cycle"));
                inv.setItem(12, item(Material.NETHERITE_CHESTPLATE, "Armor: " + Kits.MATS[s.kit], "Click to cycle"));
                inv.setItem(13, item(Material.STRING, "Spacing: " + Util.f(s.spacing), "Left +0.5, right -0.5"));
                inv.setItem(14, item(Material.PLAYER_HEAD, "Skins: " + (s.skinSpec().isEmpty() ? "default" : s.skinSpec()), "Click to cycle:", "default / @random / @online / @seen"));
                inv.setItem(15, item(Material.LIME_CONCRETE, "SUMMON ARMY"));
                inv.setItem(16, item(Material.RED_CONCRETE, "Dismiss army"));
                inv.setItem(19, item(Material.SADDLE, "Follow me", "Left: on, right: off"));
                inv.setItem(20, item(Material.BARRIER, "Hold position"));
                inv.setItem(21, item(Material.CAMPFIRE, "Crowd mode", "Wander around here like idle players"));
                inv.setItem(22, item(Material.ENDER_EYE, "Stare at me"));
                inv.setItem(23, item(Material.TARGET, "Re-form around me"));
                inv.setItem(24, item(plugin.recorder().isRecording(p) ? Material.REDSTONE_BLOCK : Material.REDSTONE_TORCH,
                    plugin.recorder().isRecording(p) ? "Recording... click to stop" : "Record my movement", "Moves, looks, sneaks and arm swings"));
                inv.setItem(25, item(Material.NOTE_BLOCK, "Play recording on army (" + plugin.recorder().tape(p).size() + " ticks)", "Left: once, right: loop"));
                inv.setItem(28, item(Material.NETHERITE_SWORD, "Pro hunters >", "Mace / cart / sword / elytra mace"));
                inv.setItem(29, item(Material.RAIL, "Add waypoint here", "Waypoints: " + s.path.size()));
                inv.setItem(30, item(Material.POWERED_RAIL, "Patrol the waypoints", "Left: once, right: loop"));
                inv.setItem(31, item(Material.GLASS, "Clear waypoints"));
                inv.setItem(33, item(Material.TNT, "Remove ALL my mannequins"));
                inv.setItem(34, item(Material.OAK_DOOR, "Close"));
            }
            case HUNT -> {
                int[] slots = {10, 19, 28};
                for (int i = 0; i < 3; i++) {
                    inv.setItem(slots[i], item(kindIcon(s.kinds[i]), "Hunter " + (i + 1) + ": " + s.kinds[i].name().toLowerCase(Locale.ROOT), "Click to cycle type"));
                    inv.setItem(slots[i] + 1, item(Material.EXPERIENCE_BOTTLE, "Skill: " + Fighter.SKILLS[s.skills[i]], "Click to cycle"));
                }
                String tn = s.target == null ? "none" : nameOf(s.target);
                inv.setItem(13, headOf(s.target, "Target: " + tn, "Click to pick a player"));
                inv.setItem(14, item(s.trim ? Material.NETHERITE_INGOT : Material.IRON_INGOT, "Netherite + silence trim: " + (s.trim ? "ON" : "OFF"), "Click to toggle"));
                inv.setItem(15, item(Material.LIME_CONCRETE, "SEND HUNTERS"));
                inv.setItem(16, item(Material.YELLOW_CONCRETE, "Halt hunters"));
                inv.setItem(17, item(Material.RED_CONCRETE, "Remove hunters"));
                inv.setItem(31, item(Material.ARROW, "< Back"));
            }
            case TARGET -> {
                int i = 0;
                for (Player o : Bukkit.getOnlinePlayers()) {
                    if (i >= 45) break;
                    inv.setItem(i++, headOf(o.getUniqueId(), o.getName(), "Click to hunt this player"));
                }
                inv.setItem(49, item(Material.ARROW, "< Back"));
            }
        }
        p.openInventory(inv);
    }

    private static String nameOf(java.util.UUID id) {
        Player p = Bukkit.getPlayer(id);
        return p != null ? p.getName() : "(offline)";
    }

    private static ItemStack headOf(java.util.UUID id, String name, String lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = it.getItemMeta();
        if (id != null && meta instanceof SkullMeta sm) sm.setOwningPlayer(Bukkit.getOfflinePlayer(id));
        meta.displayName(txt(name, NamedTextColor.WHITE));
        meta.lore(List.of(txt(lore, NamedTextColor.GRAY)));
        it.setItemMeta(meta);
        return it;
    }

    private static Material kindIcon(Fighter.Kind k) {
        return switch (k) {
            case SWORD -> Material.NETHERITE_SWORD; case AXE -> Material.NETHERITE_AXE; case MACE -> Material.MACE;
            case ELYMACE -> Material.ELYTRA; case CART -> Material.TNT_MINECART; case CRYSTAL -> Material.END_CRYSTAL; case BOW -> Material.BOW;
        };
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        int slot = e.getSlot();
        boolean right = e.isRightClick(), shift = e.isShiftClick();
        Session s = Session.of(p);
        MmCommand cmd = plugin.command();
        try {
            switch (h.page) {
                case MAIN -> main(p, s, cmd, slot, right, shift);
                case HUNT -> hunt(p, s, cmd, slot);
                case TARGET -> {
                    if (slot == 49) { open(p, Page.HUNT); return; }
                    ItemStack it = e.getCurrentItem();
                    if (it != null && it.getType() == Material.PLAYER_HEAD && slot < 45) {
                        for (Player o : Bukkit.getOnlinePlayers()) if (o.getName().equals(plainName(it))) { s.target = o.getUniqueId(); break; }
                        open(p, Page.HUNT);
                    }
                }
            }
        } catch (IllegalArgumentException ex) { Msg.err(p, String.valueOf(ex.getMessage())); }
    }

    private static String plainName(ItemStack it) {
        Component c = it.getItemMeta().displayName();
        return c == null ? "" : net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(c);
    }

    private void main(Player p, Session s, MmCommand cmd, int slot, boolean right, boolean shift) {
        switch (slot) {
            case 10 -> { s.count = Util.clamp(s.count + (right ? -1 : 1) * (shift ? 5 : 1), 1, 100); open(p, Page.MAIN); }
            case 11 -> { s.formation = s.formation.next(); open(p, Page.MAIN); }
            case 12 -> { s.kit = (s.kit + 1) % Kits.MATS.length; open(p, Page.MAIN); }
            case 13 -> { s.spacing = Util.clamp(s.spacing + (right ? -0.5 : 0.5), 0.8, 8); open(p, Page.MAIN); }
            case 14 -> { s.skinMode = (s.skinMode + 1) % 4; open(p, Page.MAIN); }
            case 15 -> { cmd.run(p, new String[]{"army", String.valueOf(s.count), s.formation.name(), String.valueOf(s.spacing), Kits.MATS[s.kit], "-", s.skinSpec().isEmpty() ? "-" : s.skinSpec()}); }
            case 16 -> cmd.run(p, new String[]{"dismiss"});
            case 19 -> cmd.run(p, new String[]{"follow", right ? "off" : "on"});
            case 20 -> cmd.run(p, new String[]{"stay"});
            case 21 -> cmd.run(p, new String[]{"crowd", "on"});
            case 22 -> cmd.run(p, new String[]{"stare", "on"});
            case 23 -> cmd.run(p, new String[]{"form", s.formation.name()});
            case 24 -> { cmd.run(p, new String[]{"rec", plugin.recorder().isRecording(p) ? "stop" : "start"}); open(p, Page.MAIN); }
            case 25 -> cmd.run(p, right ? new String[]{"play", "loop"} : new String[]{"play"});
            case 28 -> open(p, Page.HUNT);
            case 29 -> { cmd.run(p, new String[]{"path", "add"}); open(p, Page.MAIN); }
            case 30 -> cmd.run(p, right ? new String[]{"path", "go", "4", "loop"} : new String[]{"path", "go"});
            case 31 -> { cmd.run(p, new String[]{"path", "clear"}); open(p, Page.MAIN); }
            case 33 -> cmd.run(p, new String[]{"clear"});
            case 34 -> p.closeInventory();
            default -> {}
        }
    }

    private void hunt(Player p, Session s, MmCommand cmd, int slot) {
        switch (slot) {
            case 10, 19, 28 -> { int i = slot == 10 ? 0 : slot == 19 ? 1 : 2; s.kinds[i] = Fighter.Kind.values()[(s.kinds[i].ordinal() + 1) % Fighter.Kind.values().length]; open(p, Page.HUNT); }
            case 11, 20, 29 -> { int i = slot == 11 ? 0 : slot == 20 ? 1 : 2; s.skills[i] = (s.skills[i] + 1) % Fighter.SKILLS.length; open(p, Page.HUNT); }
            case 13 -> open(p, Page.TARGET);
            case 14 -> { s.trim = !s.trim; open(p, Page.HUNT); }
            case 15 -> {
                if (s.target == null) throw new IllegalArgumentException("pick a target first (click the head)");
                String t = nameOf(s.target);
                cmd.run(p, new String[]{"hunters", "trim", s.trim ? "on" : "off"});
                List<String> a = new ArrayList<>(List.of("hunters", t));
                for (int i = 0; i < 3; i++) a.add(s.kinds[i].name().toLowerCase(Locale.ROOT) + ":" + Fighter.SKILLS[s.skills[i]]);
                cmd.run(p, a.toArray(new String[0]));
            }
            case 16 -> cmd.run(p, new String[]{"hunters", "stop"});
            case 17 -> cmd.run(p, new String[]{"hunters", "clear"});
            case 31 -> open(p, Page.MAIN);
            default -> {}
        }
    }
}
