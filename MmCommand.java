package dev.mannequinmaster;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.text.Component;

/** The /mm command: every feature is reachable from here (the GUI and scripts call this too). */
final class MmCommand implements BasicCommand {
    static final List<String> SUBS = List.of("help", "gui", "army", "dismiss", "follow", "stay", "stare", "crowd", "form", "formation",
        "path", "rec", "play", "attack", "hunters", "join", "spawn", "leave", "say", "randsay", "advancement", "death", "die", "hurt",
        "glow", "invuln", "effect", "sound", "jump", "color", "rank", "pose", "skin", "name", "scale", "kit", "item", "tp", "look",
        "remove", "clear", "list", "run", "scripts", "reload");
    private static final List<String> COLORS = List.of("white", "yellow", "gold", "red", "dark_red", "light_purple", "dark_purple",
        "blue", "dark_blue", "aqua", "dark_aqua", "green", "dark_green", "gray", "dark_gray", "black");
    private static final List<String> SLOTS = List.of("head", "chest", "legs", "feet", "main", "off");
    private static final List<String> POSES = List.of("standing", "crouching", "swimming", "fall_flying", "sleeping");

    private final MannequinMasterPlugin plugin;
    MmCommand(MannequinMasterPlugin plugin) { this.plugin = plugin; }

    @Override public String permission() { return "mannequinmaster.use"; }
    @Override public void execute(CommandSourceStack src, String[] args) { run(src.getSender(), args); }

    void run(CommandSender s, String[] a) {
        if (a.length == 0) a = new String[]{"help"};
        try { dispatch(s, a); }
        catch (IllegalArgumentException ex) { Msg.err(s, ex.getMessage() == null ? "error" : ex.getMessage()); }
    }

    // ------------------------------------------------------------------ dispatch
    private void dispatch(CommandSender s, String[] a) {
        String sub = a[0].toLowerCase(Locale.ROOT);
        Bots bots = plugin.bots();
        switch (sub) {
            case "help" -> help(s);
            case "gui" -> plugin.gui().open(pl(s), Gui.Page.MAIN);
            case "list" -> {
                Player p = pl(s);
                Msg.ok(s, "army " + bots.of(p.getUniqueId(), "army").size() + ", hunters " + bots.of(p.getUniqueId(), "hunter").size()
                    + ", actors " + bots.actorNames(p.getUniqueId()));
            }
            case "reload" -> { plugin.reloadConfig(); Msg.ok(s, "Config reloaded."); }
            case "scripts" -> Msg.ok(s, "Scripts: " + plugin.scripts().list());
            case "run" -> { need(a, 2, "run <script>"); plugin.scripts().run(s, a[1]); }
            case "clear" -> { bots.removeAll(pl(s).getUniqueId()); Msg.ok(s, "Removed all your mannequins."); }

            // ---------------- army ----------------
            case "army" -> { // army <count> [formation] [spacing] [kit] [weapon|-] [skins]
                need(a, 2, "army <count> [formation] [spacing] [kit] [weapon|-] [skin1,skin2|@random|@online|@seen|-]");
                Player p = pl(s);
                int n = Util.clamp(Integer.parseInt(a[1]), 1, 100);
                Formation f = a.length > 2 ? Formation.parse(a[2]) : Formation.WEDGE;
                double sp = a.length > 3 ? Double.parseDouble(a[3]) : 2.0;
                String kit = a.length > 4 ? a[4].toLowerCase(Locale.ROOT) : "none";
                if (!Arrays.asList(Kits.MATS).contains(kit)) throw new IllegalArgumentException("kit must be one of " + Arrays.toString(Kits.MATS));
                plugin.squads().summonArmy(p, n, f, Math.max(0.8, sp), kit, a.length > 5 ? a[5] : "-", Names.resolve(a.length > 6 ? a[6] : "-"));
                Msg.ok(s, "Army of " + n + " summoned (" + f.name().toLowerCase(Locale.ROOT) + "). Try /mm follow on");
            }
            case "dismiss" -> { bots.removeGroup(pl(s).getUniqueId(), "army"); Msg.ok(s, "Army dismissed."); }
            case "follow" -> {
                need(a, 2, "follow <on|off>");
                boolean on = a[1].equalsIgnoreCase("on");
                plugin.squads().command(pl(s), b -> on ? new Behaviors.Follow() : Behavior.IDLE);
                Msg.ok(s, on ? "Army is following you." : "Army stopped following.");
            }
            case "stay" -> { plugin.squads().command(pl(s), b -> Behavior.IDLE); Msg.ok(s, "Army is holding position."); }
            case "stare" -> {
                need(a, 2, "stare <on|off>");
                boolean on = a[1].equalsIgnoreCase("on");
                plugin.squads().command(pl(s), b -> on ? new Behaviors.Stare() : Behavior.IDLE);
                Msg.ok(s, "Stare " + (on ? "ON" : "OFF"));
            }
            case "crowd" -> {
                need(a, 2, "crowd <on [radius]|off>");
                Player p = pl(s);
                if (a[1].equalsIgnoreCase("off")) { plugin.squads().command(p, b -> Behavior.IDLE); Msg.ok(s, "Crowd off."); }
                else {
                    double r = Util.clamp(a.length > 2 ? Double.parseDouble(a[2]) : 8, 2, 80);
                    double ax = p.getX(), az = p.getZ();
                    plugin.squads().command(p, b -> new Behaviors.Crowd(ax, az, r));
                    Msg.ok(s, "Crowd mode: wandering within " + (int) r + " blocks of here.");
                }
            }
            case "form", "formation" -> {
                Player p = pl(s);
                Formation f = a.length > 1 ? Formation.parse(a[1]) : Formation.WEDGE;
                plugin.squads().reform(p, f);
                Msg.ok(s, "Re-formed into a " + f.name().toLowerCase(Locale.ROOT) + ".");
            }
            case "path" -> {
                need(a, 2, "path <add|clear|go [blocksPerSecond] [loop]>");
                Player p = pl(s);
                List<double[]> path = Session.of(p).path;
                switch (a[1].toLowerCase(Locale.ROOT)) {
                    case "add" -> { if (path.size() >= 60) throw new IllegalArgumentException("max 60 waypoints"); path.add(new double[]{p.getX(), p.getY(), p.getZ()}); Msg.ok(s, "Waypoint " + path.size() + " added."); }
                    case "clear" -> { path.clear(); Msg.ok(s, "Waypoints cleared."); }
                    case "go" -> {
                        if (path.size() < 2) throw new IllegalArgumentException("add at least 2 waypoints with /mm path add");
                        double speed = 4.0; boolean loop = false;
                        for (int i = 2; i < a.length; i++) { if (a[i].equalsIgnoreCase("loop")) loop = true; else speed = Double.parseDouble(a[i]); }
                        final double perTick = Util.clamp(speed, 0.5, 8) / 20.0; final boolean lp = loop;
                        List<double[]> copy = new ArrayList<>(path);
                        plugin.squads().command(p, b -> new Behaviors.Patrol(copy, lp, perTick, (b.slot - b.slots / 2.0) * 0.6));
                        Msg.ok(s, "Army is patrolling " + copy.size() + " waypoints.");
                    }
                    default -> throw new IllegalArgumentException("path add|clear|go");
                }
            }
            case "rec" -> {
                need(a, 2, "rec <start|stop|save <name>|load <name>>");
                Player p = pl(s);
                switch (a[1].toLowerCase(Locale.ROOT)) {
                    case "start" -> { plugin.recorder().start(p); Msg.ok(s, "Recording... move, jump, swing. Then /mm rec stop."); }
                    case "stop" -> Msg.ok(s, "Recorded " + plugin.recorder().stop(p) + " ticks (~" + plugin.recorder().tape(p).size() / 20 + "s).");
                    case "save" -> { need(a, 3, "rec save <name>"); plugin.recorder().save(p, a[2]); Msg.ok(s, "Saved '" + a[2] + "'."); }
                    case "load" -> { need(a, 3, "rec load <name>"); Msg.ok(s, "Loaded " + plugin.recorder().load(p, a[2]) + " ticks."); }
                    default -> throw new IllegalArgumentException("rec start|stop|save|load");
                }
            }
            case "play" -> {
                Player p = pl(s);
                List<Recorder.Frame> tape = plugin.recorder().tape(p);
                if (tape.isEmpty()) throw new IllegalArgumentException("nothing recorded or loaded yet");
                plugin.recorder().stop(p);
                boolean loop = a.length > 1 && a[1].equalsIgnoreCase("loop");
                plugin.squads().command(p, b -> new Behaviors.Playback(tape, loop, Behavior.IDLE));
                Msg.ok(s, "Playing your recording on the army" + (loop ? " (looping)." : "."));
            }
            case "attack" -> { // attack <player|off> [skill]
                need(a, 2, "attack <player|off> [skill]");
                Player p = pl(s);
                if (a[1].equalsIgnoreCase("off")) { plugin.squads().command(p, b -> Behavior.IDLE); Msg.ok(s, "Army stood down."); return; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) throw new IllegalArgumentException(a[1] + " is not online");
                if (t.hasPermission("mannequinmaster.immune")) throw new IllegalArgumentException(t.getName() + " is immune");
                int skill = a.length > 2 ? Fighter.skill(a[2]) : 2;
                plugin.squads().command(p, b -> {
                    EntityEquipment eq = b.e.getEquipment();
                    if (eq.getItemInMainHand().getType() == Material.AIR) eq.setItemInMainHand(new ItemStack(Material.NETHERITE_SWORD));
                    return new Fighter(Fighter.Kind.SWORD, skill, t.getUniqueId());
                });
                Msg.ok(s, "Army attacking " + t.getName() + " (" + Fighter.SKILLS[skill] + ").");
            }

            // ---------------- hunters ----------------
            case "hunters" -> {
                need(a, 2, "hunters <player> [mace:pro elymace:god cart:pro sword:3:good bow:pro ...] | stop | clear | trim <on|off> | skins <list>");
                Player p = pl(s);
                Session ses = Session.of(p);
                switch (a[1].toLowerCase(Locale.ROOT)) {
                    case "stop" -> { for (Bot b : bots.of(p.getUniqueId(), "hunter")) { if (b.ai instanceof Fighter f) f.release(b); b.ai = Behavior.IDLE; } Msg.ok(s, "Hunters stopped."); }
                    case "clear" -> { bots.removeGroup(p.getUniqueId(), "hunter"); Msg.ok(s, "Hunters removed."); }
                    case "trim" -> { need(a, 3, "hunters trim <on|off>"); ses.trim = a[2].equalsIgnoreCase("on"); Msg.ok(s, "Silence trim " + (ses.trim ? "on" : "off") + " (next send)."); }
                    case "skins" -> { need(a, 3, "hunters skins <names|@random|->"); huntSkins.put(p.getUniqueId(), a[2].equals("-") ? "" : a[2]); Msg.ok(s, "Hunter names/skins: " + a[2]); }
                    default -> {
                        Player t = Bukkit.getPlayerExact(a[1]);
                        if (t == null) throw new IllegalArgumentException(a[1] + " is not online");
                        List<Squads.Spec> specs = new ArrayList<>();
                        if (a.length > 2) for (int i = 2; i < a.length; i++) specs.add(Squads.parseSpec(a[i]));
                        else { specs.add(Squads.parseSpec("mace:pro")); specs.add(Squads.parseSpec("cart:pro")); specs.add(Squads.parseSpec("sword:pro")); }
                        plugin.squads().launchHunters(p, t, specs, huntSkins.getOrDefault(p.getUniqueId(), ""), ses.trim);
                        Msg.ok(s, "Hunters sent after " + t.getName() + ".");
                    }
                }
            }

            // ---------------- actors (single named mannequins) ----------------
            case "join", "spawn" -> { // join <name> [skin|-]
                need(a, 2, sub + " <name> [skin|-]");
                Player p = pl(s);
                String n = a[1];
                if (!Names.valid(n)) throw new IllegalArgumentException("name must be 1-16 letters, numbers or _");
                if (bots.actor(p.getUniqueId(), n) != null) throw new IllegalArgumentException(n + " already exists");
                String skin = a.length > 2 ? (a[2].equals("-") ? null : Names.resolve(a[2]).stream().findFirst().orElse(null)) : n;
                Location l = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(2));
                Bot b = bots.spawn(p, "actor", n, skin, l, true);
                b.yaw = p.getLocation().getYaw() + 180;
                Body.unstick(b);
                if (sub.equals("join")) plugin.actors().join(p.getUniqueId(), n);
            }
            case "leave" -> {
                need(a, 2, "leave <name>");
                Player p = pl(s);
                Bot b = actorOrFail(p, a[1]);
                plugin.actors().leave(p.getUniqueId(), b.name);
                plugin.actors().dropFromTeams(b);
                bots.remove(b);
            }
            case "say", "chat" -> { need(a, 3, "say <name> <message>"); plugin.actors().chat(pl(s).getUniqueId(), a[1], rest(a, 2)); }
            case "randsay" -> {
                need(a, 3, "randsay <name> <msg1> | <msg2> | ...");
                String[] opts = rest(a, 2).split("\\|");
                plugin.actors().chat(pl(s).getUniqueId(), a[1], opts[Util.RND.nextInt(opts.length)].strip());
            }
            case "advancement" -> {
                need(a, 4, "advancement <name> <task|goal|challenge> <title>");
                String kind = a[2].toLowerCase(Locale.ROOT);
                if (!List.of("task", "goal", "challenge").contains(kind)) throw new IllegalArgumentException("kind must be task, goal or challenge");
                plugin.actors().advancement(pl(s).getUniqueId(), a[1], kind, rest(a, 3));
            }
            case "death" -> {
                need(a, 3, "death <victim> <slain|arrow|fell|void|fire|explode|lava|drown> [killer]");
                Player p = pl(s);
                plugin.actors().death(p.getUniqueId(), a[1], a[2].toLowerCase(Locale.ROOT), a.length > 3 ? a[3] : null);
                Bot b = bots.actor(p.getUniqueId(), a[1]);
                if (b != null) { b.silentDeath = true; b.e.setHealth(0); }
            }
            case "die" -> { need(a, 2, "die <name|army|hunters>"); for (Bot b : targets(pl(s), a[1])) { b.silentDeath = true; b.e.setHealth(0); } }
            case "hurt" -> { need(a, 2, "hurt <name|army|hunters>"); for (Bot b : targets(pl(s), a[1])) { b.e.playHurtAnimation(0f); b.world().playSound(b.loc(), "minecraft:entity.player.hurt", SoundCategory.PLAYERS, 1f, 1f); } }
            case "glow" -> { need(a, 3, "glow <t> <on|off>"); for (Bot b : targets(pl(s), a[1])) b.e.setGlowing(a[2].equalsIgnoreCase("on")); }
            case "invuln" -> { need(a, 3, "invuln <t> <on|off>"); for (Bot b : targets(pl(s), a[1])) b.e.setInvulnerable(a[2].equalsIgnoreCase("on")); }
            case "effect" -> {
                need(a, 3, "effect <t> <effect> [seconds] [amplifier]");
                PotionEffectType type = Registry.POTION_EFFECT_TYPE.get(NamespacedKey.minecraft(a[2].toLowerCase(Locale.ROOT)));
                if (type == null) throw new IllegalArgumentException("unknown effect '" + a[2] + "'");
                int sec = a.length > 3 ? Integer.parseInt(a[3]) : 30, amp = a.length > 4 ? Integer.parseInt(a[4]) : 0;
                for (Bot b : targets(pl(s), a[1])) b.e.addPotionEffect(new PotionEffect(type, sec * 20, amp));
            }
            case "sound" -> {
                need(a, 3, "sound <t> <soundId> [volume] [pitch]");
                float vol = a.length > 3 ? Float.parseFloat(a[3]) : 1f, pit = a.length > 4 ? Float.parseFloat(a[4]) : 1f;
                for (Bot b : targets(pl(s), a[1])) b.world().playSound(b.loc(), a[2], SoundCategory.PLAYERS, vol, pit);
            }
            case "jump" -> { need(a, 2, "jump <name|army|hunters>"); for (Bot b : targets(pl(s), a[1])) Body.jump(b); }
            case "color" -> {
                need(a, 3, "color <t> <" + String.join("|", COLORS) + ">");
                for (Bot b : targets(pl(s), a[1])) plugin.actors().color(b, a[2], null);
            }
            case "rank" -> {
                need(a, 4, "rank <t> <colour> <prefix text, e.g. [VIP]>");
                String prefix = rest(a, 3);
                for (Bot b : targets(pl(s), a[1])) plugin.actors().color(b, a[2], prefix);
            }
            case "pose" -> {
                need(a, 3, "pose <t> <" + String.join("|", POSES) + ">");
                String p = a[2].toLowerCase(Locale.ROOT);
                if (!POSES.contains(p)) throw new IllegalArgumentException("pose must be one of " + POSES);
                for (Bot b : targets(pl(s), a[1])) b.setPose(Pose.valueOf(p.toUpperCase(Locale.ROOT)));
            }
            case "skin" -> {
                need(a, 3, "skin <t> <playerName>");
                if (!Names.valid(a[2])) throw new IllegalArgumentException("not a valid username");
                for (Bot b : targets(pl(s), a[1])) b.e.setProfile(ResolvableProfile.resolvableProfile().name(a[2]).build());
            }
            case "name" -> {
                need(a, 3, "name <t> <display text>");
                for (Bot b : targets(pl(s), a[1])) { b.e.customName(Component.text(rest(a, 2))); b.e.setCustomNameVisible(true); }
            }
            case "scale" -> {
                need(a, 3, "scale <t> <number>");
                double v = Util.clamp(Double.parseDouble(a[2]), 0.0625, 16);
                for (Bot b : targets(pl(s), a[1])) { var at = b.e.getAttribute(Attribute.SCALE); if (at != null) at.setBaseValue(v); }
            }
            case "kit" -> { // kit <t> <material|none> [trim]
                need(a, 3, "kit <name|army|hunters> <leather|chainmail|iron|gold|diamond|netherite|none> [trim]");
                String mat = a[2].toLowerCase(Locale.ROOT);
                if (!Arrays.asList(Kits.MATS).contains(mat)) throw new IllegalArgumentException("kit must be one of " + Arrays.toString(Kits.MATS));
                boolean trim = a.length > 3 && a[3].equalsIgnoreCase("trim");
                for (Bot b : targets(pl(s), a[1])) Kits.armor(b.e, mat, trim, trim ? 4 : 0, trim ? 3 : 0, 0);
            }
            case "item" -> { // item <t> <slot> <material|none>
                need(a, 4, "item <t> <head|chest|legs|feet|main|off> <material|none>");
                String slot = a[2].toLowerCase(Locale.ROOT);
                ItemStack it = a[3].equalsIgnoreCase("none") ? null : new ItemStack(Kits.material(a[3]));
                for (Bot b : targets(pl(s), a[1])) {
                    EntityEquipment eq = b.e.getEquipment();
                    switch (slot) {
                        case "head" -> eq.setHelmet(it);
                        case "chest" -> eq.setChestplate(it);
                        case "legs" -> eq.setLeggings(it);
                        case "feet" -> eq.setBoots(it);
                        case "main", "hand" -> eq.setItemInMainHand(it);
                        case "off" -> eq.setItemInOffHand(it);
                        default -> throw new IllegalArgumentException("slot must be " + SLOTS);
                    }
                    Kits.noDrops(b.e);
                }
            }
            case "tp" -> { // tp <t> here | x y z
                need(a, 3, "tp <t> here | <x y z>");
                Player p = pl(s);
                for (Bot b : targets(p, a[1])) {
                    if (a[2].equalsIgnoreCase("here")) b.warp(p.getX(), p.getY(), p.getZ());
                    else { need(a, 5, "tp <t> <x y z>"); b.warp(Double.parseDouble(a[2]), Double.parseDouble(a[3]), Double.parseDouble(a[4])); }
                    Body.unstick(b);
                }
            }
            case "look" -> { // look <t> [yaw pitch]
                need(a, 2, "look <t> [yaw pitch]");
                Player p = pl(s);
                for (Bot b : targets(p, a[1])) {
                    if (a.length >= 4) { b.yaw = Float.parseFloat(a[2]); b.pitch = Float.parseFloat(a[3]); }
                    else { b.yaw = (float) Util.yawTo(p.getX() - b.x, p.getZ() - b.z); b.pitch = (float) Util.pitchTo(p.getEyeLocation().getY() - (b.y + 1.6), Math.hypot(p.getX() - b.x, p.getZ() - b.z)); }
                }
            }
            case "remove" -> {
                need(a, 2, "remove <name>");
                Player p = pl(s);
                Bot b = actorOrFail(p, a[1]);
                plugin.actors().dropFromTeams(b);
                bots.remove(b);
            }
            case "wait", "rwait", "repeat", "end" -> throw new IllegalArgumentException("'" + sub + "' only works inside script files (/mm run <script>)");
            default -> throw new IllegalArgumentException("unknown subcommand '" + sub + "'. Try /mm help");
        }
    }

    private final Map<UUID, String> huntSkins = new HashMap<>();

    // ------------------------------------------------------------------ helpers
    private Player pl(CommandSender s) {
        if (s instanceof Player p) return p;
        throw new IllegalArgumentException("this command must be run by a player");
    }

    private void need(String[] a, int n, String usage) {
        if (a.length < n) throw new IllegalArgumentException("usage: /mm " + usage);
    }

    private String rest(String[] a, int from) { return String.join(" ", Arrays.copyOfRange(a, from, a.length)); }

    private Bot actorOrFail(Player p, String name) {
        Bot b = plugin.bots().actor(p.getUniqueId(), name);
        if (b == null) throw new IllegalArgumentException("you have no actor called '" + name + "' (use /mm join " + name + ")");
        return b;
    }

    /** "army", "hunters", "all", or the name of one actor. */
    private List<Bot> targets(Player p, String key) {
        switch (key.toLowerCase(Locale.ROOT)) {
            case "army": return plugin.bots().of(p.getUniqueId(), "army");
            case "hunters": return plugin.bots().of(p.getUniqueId(), "hunter");
            case "all": return plugin.bots().all(p.getUniqueId());
            default: return List.of(actorOrFail(p, key));
        }
    }

    private void help(CommandSender s) {
        Msg.ok(s, "GUI: /mm gui   (everything below also works as a command or in scripts)");
        Msg.ok(s, "Army: army <n> [formation] [spacing] [kit] [weapon] [skins] | dismiss | follow on/off | stay | stare | crowd | form | path | rec | play | attack");
        Msg.ok(s, "Hunters: hunters <player> mace:pro elymace:god cart:pro sword:3:good bow:pro crystal:pro axe:pro");
        Msg.ok(s, "Actors: join leave say randsay advancement death die hurt glow color rank pose skin name scale kit item tp look jump effect sound");
        Msg.ok(s, "Targets can be an actor name, 'army', 'hunters' or 'all'. Scripts: /mm run <name>, /mm scripts");
    }

    // ------------------------------------------------------------------ tab completion
    @Override public Collection<String> suggest(CommandSourceStack src, String[] args) {
        if (args.length <= 1) return filter(SUBS, args.length == 0 ? "" : args[0]);
        String sub = args[0].toLowerCase(Locale.ROOT);
        String cur = args[args.length - 1];
        int idx = args.length - 1;                           // index of the argument being typed
        Player p = src.getSender() instanceof Player pp ? pp : null;
        List<String> targetNames = new ArrayList<>(List.of("army", "hunters", "all"));
        if (p != null) targetNames.addAll(plugin.bots().actorNames(p.getUniqueId()));
        List<String> players = new ArrayList<>();
        for (Player o : Bukkit.getOnlinePlayers()) players.add(o.getName());
        List<String> onoff = List.of("on", "off");
        List<String> specs = new ArrayList<>();
        for (Fighter.Kind k : Fighter.Kind.values()) for (String sk : Fighter.SKILLS) specs.add(k.name().toLowerCase(Locale.ROOT) + ":" + sk);

        switch (sub) {
            case "army":
                if (idx == 2) return filter(formations(), cur);
                if (idx == 4) return filter(Arrays.asList(Kits.MATS), cur);
                if (idx == 6) return filter(List.of("@random", "@online", "@seen", "@file", "-"), cur);
                return List.of();
            case "follow": case "stare": return idx == 1 ? filter(onoff, cur) : List.of();
            case "crowd": return idx == 1 ? filter(onoff, cur) : List.of();
            case "form": case "formation": return idx == 1 ? filter(formations(), cur) : List.of();
            case "path": return idx == 1 ? filter(List.of("add", "clear", "go"), cur) : filter(List.of("loop"), cur);
            case "rec": return idx == 1 ? filter(List.of("start", "stop", "save", "load"), cur) : List.of();
            case "play": return idx == 1 ? filter(List.of("loop"), cur) : List.of();
            case "attack": return idx == 1 ? filter(concat(players, List.of("off")), cur) : idx == 2 ? filter(Arrays.asList(Fighter.SKILLS), cur) : List.of();
            case "hunters":
                if (idx == 1) return filter(concat(players, List.of("stop", "clear", "trim", "skins")), cur);
                if (args[1].equalsIgnoreCase("trim")) return filter(onoff, cur);
                if (args[1].equalsIgnoreCase("skins")) return filter(List.of("@random", "@online", "@seen", "@file", "-"), cur);
                return filter(specs, cur);
            case "run": return idx == 1 ? filter(plugin.scripts().list(), cur) : List.of();
            case "join": case "spawn": return idx == 2 ? filter(List.of("-", "@random", "@online", "@seen"), cur) : List.of();
            case "advancement": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(List.of("task", "goal", "challenge"), cur) : List.of();
            case "death": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(new ArrayList<>(Actors.DEATHS.keySet()), cur) : filter(targetNames, cur);
            case "color": case "rank": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(COLORS, cur) : List.of();
            case "pose": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(POSES, cur) : List.of();
            case "kit": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(Arrays.asList(Kits.MATS), cur) : idx == 3 ? filter(List.of("trim"), cur) : List.of();
            case "item": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(SLOTS, cur) : List.of();
            case "glow": case "invuln": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(onoff, cur) : List.of();
            case "tp": return idx == 1 ? filter(targetNames, cur) : idx == 2 ? filter(List.of("here"), cur) : List.of();
            case "say": case "chat": case "randsay": case "leave": case "remove": case "die": case "hurt": case "jump":
            case "skin": case "name": case "scale": case "effect": case "sound": case "look": case "death2":
                return idx == 1 ? filter(targetNames, cur) : List.of();
            default: return List.of();
        }
    }

    private static List<String> formations() {
        List<String> l = new ArrayList<>();
        for (Formation f : Formation.values()) l.add(f.name().toLowerCase(Locale.ROOT));
        return l;
    }

    private static List<String> concat(List<String> a, List<String> b) { List<String> l = new ArrayList<>(a); l.addAll(b); return l; }

    private static List<String> filter(Collection<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.toLowerCase(Locale.ROOT).startsWith(p)) out.add(o);
        return out;
    }
}
