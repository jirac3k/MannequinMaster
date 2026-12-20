package dev.mannequinmaster;

import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

/**
 * PvP AI that behaves like a real player. Each tick it steers a simulated body (gravity, jumps, strafing,
 * limited turn speed, aim error, attack cooldowns) and lands hits with real damage + knockback.
 * Cart/crystal blasts are fake (particles, sound, damage): they never break blocks.
 */
final class Fighter implements Behavior {
    enum Kind {
        SWORD, AXE, MACE, ELYMACE, CART, CRYSTAL, BOW;
        static Kind parse(String s) {
            String l = s.toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
            if (l.equals("ely") || l.equals("elytramace")) return ELYMACE;
            if (l.equals("cartpvp")) return CART;
            if (l.equals("archer")) return BOW;
            try { return valueOf(l.toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("kind must be sword, axe, mace, elymace, cart, crystal or bow"); }
        }
    }
    private enum St { CHASE, WINDUP, AIR, RECOVER, TAKEOFF, CLIMB, DIVE, PLACE, RETREAT, FUSE }

    static final String[] SKILLS = {"noob", "average", "good", "pro", "god"};
    static int skill(String s) {
        String l = s.toLowerCase(Locale.ROOT);
        for (int i = 0; i < SKILLS.length; i++) if (SKILLS[i].equals(l)) return i;
        throw new IllegalArgumentException("skill must be noob, average, good, pro or god");
    }

    // ---- tuning tables, index = skill ----
    static final int[] PROT = {0, 1, 2, 4, 4}, UNB = {0, 0, 2, 3, 3}, ENCH = {0, 1, 3, 5, 5};
    private static final double[] MAXV = {0.17, 0.20, 0.23, 0.26, 0.28};      // blocks/tick (sprint)
    private static final double[] TURN = {5, 8, 12, 18, 26};                   // degrees/tick
    private static final double[] AIM = {12, 8, 4, 1.5, 0.5};                  // aim noise, degrees
    private static final double[] MISS = {0.45, 0.30, 0.15, 0.06, 0.02};
    private static final double[] REACH = {2.7, 3.0, 3.2, 3.4, 3.6};
    private static final double[] SWORD_DMG = {6, 7, 8, 10, 12}, AXE_DMG = {8, 9, 11, 13, 16};
    private static final int[] SWORD_CD = {18, 14, 12, 10, 9}, AXE_CD = {32, 26, 22, 18, 16};
    private static final int[] WIND = {16, 12, 9, 6, 4}, MACE_CD = {130, 100, 80, 62, 48};
    private static final double[] FS = {0.8, 1.0, 1.2, 1.4, 1.6}, FTURN = {2.5, 3.5, 5, 7, 9}, CLIMB_H = {8, 11, 15, 19, 24};
    private static final int[] PLACE_T = {12, 9, 6, 4, 3}, RET_T = {15, 13, 11, 9, 8}, FUSE_T = {40, 30, 22, 14, 10}, CART_CD = {140, 110, 85, 65, 50};
    private static final double[] CART_DMG = {8, 11, 14, 18, 22}, CRYSTAL_DMG = {8, 11, 14, 18, 22};
    private static final int[] CRYSTAL_FUSE = {16, 12, 9, 6, 4}, CRYSTAL_CD = {100, 80, 60, 46, 34}, LEAD = {0, 2, 5, 8, 12};
    private static final int[] BOW_CD = {50, 38, 28, 20, 14};
    private static final double[] BOW_DMG = {5, 6, 7, 8, 9};

    final Kind kind;
    private final int k;
    private final UUID targetId;
    private St st = St.CHASE;
    private int cd = 30, timer, strafeTimer, strafeDir = 1, ticks;
    private double tvx, tvz, lastX, lastZ; private boolean haveLast;
    private Entity prop;
    private double cx, cy, cz;

    Fighter(Kind kind, int skill, UUID target) { this.kind = kind; this.k = skill; this.targetId = target; }

    UUID target() { return targetId; }

    void cleanup() { if (prop != null && prop.isValid()) prop.remove(); prop = null; }

    /** Called when the bot is removed or reset so it does not stay in a glide/shield pose. */
    void release(Bot b) { b.e.setGliding(false); if (b.e.isHandRaised()) b.e.clearActiveItem(); b.setPose(Pose.STANDING); }

    // =========================================================== main tick
    @Override public void tick(Bot b) {
        Player t = targetOf(b);
        if (t == null) { Body.idle(b); return; }
        if (haveLast) { tvx = tvx * 0.6 + (t.getX() - lastX) * 0.4; tvz = tvz * 0.6 + (t.getZ() - lastZ) * 0.4; }
        lastX = t.getX(); lastZ = t.getZ(); haveLast = true;
        if (cd > 0) cd--;
        ticks++;
        strafeTimer--;
        if (strafeTimer <= 0) { strafeDir = Util.RND.nextBoolean() ? 1 : -1; strafeTimer = 12 + Util.RND.nextInt(30); }
        switch (kind) {
            case SWORD, AXE -> melee(b, t);
            case MACE -> mace(b, t);
            case ELYMACE -> ely(b, t);
            case CART, CRYSTAL -> bomber(b, t);
            case BOW -> bow(b, t);
        }
    }

    private Player targetOf(Bot b) {
        Player t = Bukkit.getPlayer(targetId);
        if (t == null || !t.isOnline() || t.isDead() || !t.getWorld().equals(b.world())) return null;
        if (t.hasPermission("mannequinmaster.immune") || t.getGameMode() == GameMode.SPECTATOR) return null;
        return t;
    }

    // =========================================================== helpers
    private double dist(Bot b, Player t) { return Math.hypot(t.getX() - b.x, t.getZ() - b.z); }
    private double toward(Bot b, Player t) { return Util.yawTo(t.getX() - b.x, t.getZ() - b.z); }

    private void face(Bot b, Player t, boolean pitchToo) {
        double dx = t.getX() - b.x, dz = t.getZ() - b.z;
        b.yaw = Util.turn(b.yaw, Util.yawTo(dx, dz) + Util.RND.nextGaussian() * AIM[k] * 0.2, TURN[k]);
        if (pitchToo) b.pitch = Util.turn(b.pitch, Util.pitchTo((t.getY() + 1.2) - (b.y + 1.6), Math.hypot(dx, dz)), TURN[k]);
    }

    private void hurt(Bot b, Player t, double amount, DamageType type) {
        double mult = MannequinMasterPlugin.get().getConfig().getDouble("hunters.damage-multiplier", 1.0);
        DamageSource src = DamageSource.builder(type).withCausingEntity(b.e).withDirectEntity(b.e).build();
        t.damage(amount * mult, src);
    }

    private void sound(Bot b, String id, float vol, float pitch) { b.world().playSound(b.loc(), id, SoundCategory.PLAYERS, vol, pitch); }
    private void hold(Bot b, Material m) { b.e.getEquipment().setItemInMainHand(new ItemStack(m)); }

    // =========================================================== sword / axe
    private void melee(Bot b, Player t) {
        double d = dist(b, t), tw = toward(b, t), sp = MAXV[k];
        face(b, t, true);
        double moveYaw, speed;
        if (d > 4.0) { moveYaw = tw; speed = sp; if (k >= 2 && d > 7 && Util.RND.nextInt(25) == 0) Body.jump(b); }
        else if (d > 2.0) { moveYaw = tw + strafeDir * (30 + k * 10); speed = sp * 0.9; }
        else { moveYaw = d < 1.4 ? tw + 180 : tw + strafeDir * 90; speed = sp * 0.6; }
        Body.walk(b, moveYaw, speed, 0.05);

        // players with a shield raise it between swings and drop it to attack
        if (k >= 2) {
            boolean up = cd > 5 && d < 4.5;
            if (up && !b.e.isHandRaised()) b.e.startUsingItem(EquipmentSlot.OFF_HAND);
            else if (!up && b.e.isHandRaised()) b.e.clearActiveItem();
        }

        double reach = REACH[k];
        if (cd <= 0 && d <= reach + 0.2) {
            if (k >= 3 && b.ground && Util.RND.nextInt(3) == 0) Body.jump(b);               // pros jump first for crits
            else if (b.ground || b.vy < 0) {
                boolean crit = !b.ground && b.vy < 0;
                b.e.swingMainHand();
                if (Util.RND.nextDouble() >= MISS[k]) {
                    double base = kind == Kind.AXE ? AXE_DMG[k] : SWORD_DMG[k];
                    hurt(b, t, base * (crit ? 1.5 : 1.0), DamageType.PLAYER_ATTACK);
                    if (crit) b.world().spawnParticle(Particle.CRIT, t.getLocation().add(0, 1.2, 0), 10, 0.3, 0.3, 0.3, 0.2);
                    if (kind == Kind.AXE && t.isBlocking()) {                                 // axes disable shields
                        t.setCooldown(Material.SHIELD, 100);
                        sound(b, "minecraft:item.shield.break", 1f, 1f);
                    }
                }
                cd = (kind == Kind.AXE ? AXE_CD[k] : SWORD_CD[k]) + Util.RND.nextInt(3);
            }
        }
    }

    // =========================================================== mace (wind-charge launch)
    private void mace(Bot b, Player t) {
        double d = dist(b, t), tw = toward(b, t), sp = MAXV[k];
        switch (st) {
            case CHASE -> {
                face(b, t, true);
                double moveYaw, speed;
                if (d > 9.5) { moveYaw = tw; speed = sp; }
                else if (d < 4.5) { moveYaw = tw + 180 + strafeDir * 30; speed = sp * 0.85; }   // keep spacing while the mace recharges
                else { moveYaw = tw + strafeDir * 90; speed = sp * 0.7; }
                Body.walk(b, moveYaw, speed, 0.05);
                if (cd <= 0 && d >= 4 && d <= 10.5) { st = St.WINDUP; timer = WIND[k]; }
            }
            case WINDUP -> {
                face(b, t, true);
                Body.walk(b, tw + strafeDir * 90, sp * 0.5, 0.05);
                if (--timer <= 0) {
                    b.vy = 1.25; b.ground = false; b.peakY = b.y;
                    double ang = Math.toRadians(tw);
                    b.vx = -Math.sin(ang) * 0.22; b.vz = Math.cos(ang) * 0.22;
                    sound(b, "minecraft:entity.wind_charge.wind_burst", 1f, 1f);
                    b.world().spawnParticle(Particle.GUST, b.loc(), 1);
                    st = St.AIR;
                }
            }
            case AIR -> {
                face(b, t, true);
                double px = t.getX() + tvx * 6, pz = t.getZ() + tvz * 6;
                double dd = Math.hypot(px - b.x, pz - b.z);
                Body.walk(b, Util.yawTo(px - b.x, pz - b.z), Math.min(0.34, 0.06 + dd * 0.09), 0.14);
                if (b.vy < 0 && dist(b, t) <= 2.4 && b.y - t.getY() < 3.4 && b.y - t.getY() > -1.0) {
                    smash(b, t, b.peakY - b.y);
                    st = St.RECOVER; timer = 6; cd = MACE_CD[k];
                } else if (b.ground) { st = St.RECOVER; timer = 4; cd = MACE_CD[k] / 2; }     // missed: landed
            }
            case RECOVER -> {
                face(b, t, true);
                Body.walk(b, tw + strafeDir * 90, sp * 0.6, 0.05);
                if (--timer <= 0) st = St.CHASE;
            }
            default -> st = St.CHASE;
        }
    }

    private void smash(Bot b, Player t, double fall) {
        fall = Math.max(0, fall);
        double bonus = 4 * Math.min(fall, 3) + 2 * Math.min(Math.max(fall - 3, 0), 5) + Math.max(fall - 8, 0);
        double dmg = Math.min(36, 6 + bonus + ENCH[k] * 0.5 * fall);
        b.e.swingMainHand();
        if (Util.RND.nextDouble() < MISS[k] * 0.5) return;
        hurt(b, t, dmg, DamageType.PLAYER_ATTACK);
        b.world().spawnParticle(Particle.EXPLOSION, b.loc(), 6, 0.4, 0.1, 0.4, 0);
        sound(b, fall > 5 ? "minecraft:item.mace.smash_ground_heavy" : "minecraft:item.mace.smash_ground", 1f, 1f);
    }

    // =========================================================== elytra mace
    private void ely(Bot b, Player t) {
        double d = dist(b, t), tw = toward(b, t), sp = MAXV[k];
        switch (st) {
            case CHASE -> {
                face(b, t, true);
                Body.walk(b, tw, sp, 0.05);
                if (cd <= 0 && d <= 70) { Body.jump(b); st = St.TAKEOFF; timer = 3; }
            }
            case TAKEOFF -> {
                face(b, t, false);
                Body.walk(b, tw, sp, 0.05);
                if (--timer <= 0 && b.vy < 0.12) {              // top of the jump: open the elytra, light a rocket
                    b.setPose(Pose.FALL_FLYING);
                    b.e.setGliding(true);
                    sound(b, "minecraft:entity.firework_rocket.launch", 1f, 1f);
                    b.pitch = -30; b.vx = 0; b.vy = 0; b.vz = 0; b.ground = false; st = St.CLIMB; timer = 0;
                }
            }
            case CLIMB -> {
                timer++;
                double alt = t.getY() + CLIMB_H[k];
                b.yaw = Util.turn(b.yaw, tw + Util.RND.nextGaussian() * AIM[k] * 0.2, FTURN[k]);
                b.pitch = Util.turn(b.pitch, b.y < alt ? -38 : -5, FTURN[k]);
                if (ticks % 3 == 0) b.world().spawnParticle(Particle.FIREWORK, b.loc(), 3, 0.05, 0.05, 0.05, 0.02);
                fly(b);
                if (st == St.CLIMB && cd <= 0 && (b.y >= alt * 0.97 || timer > 100 || (b.y > t.getY() + 6 && d < 6))) {
                    st = St.DIVE; timer = 0; b.peakY = b.y;
                    sound(b, "minecraft:entity.firework_rocket.launch", 1f, 1.3f);
                }
            }
            case DIVE -> {
                timer++;
                double d3 = Math.sqrt(Util.sq(t.getX() - b.x) + Util.sq(t.getY() + 1.0 - b.y) + Util.sq(t.getZ() - b.z));
                double lead = Math.min(10, d3 / FS[k]);
                double px = t.getX() + tvx * lead, pz = t.getZ() + tvz * lead, py = t.getY() + 1.0;
                double dx = px - b.x, dy = py - b.y, dz = pz - b.z, hd = Math.max(0.1, Math.hypot(dx, dz));
                b.yaw = Util.turn(b.yaw, Util.yawTo(dx, dz) + Util.RND.nextGaussian() * AIM[k] * 0.2, FTURN[k] * 1.2);
                b.pitch = Util.turn(b.pitch, Util.clamp(Util.pitchTo(dy, hd), -60, 85), FTURN[k] * 1.2);
                fly(b);
                if (st != St.DIVE) return;
                if (d3 <= 2.7) { smash(b, t, b.peakY - t.getY()); b.pitch = -25; st = St.CLIMB; timer = 0; cd = MACE_CD[k]; }
                else if (timer > 90) { b.pitch = -25; st = St.CLIMB; timer = 0; cd = 20; }    // missed the pass: go round again
            }
            default -> st = St.CHASE;
        }
    }

    /** One tick of elytra flight along the current heading; pulls out of dives or lands when it hits something. */
    private void fly(Bot b) {
        double yr = Math.toRadians(b.yaw), pr = Math.toRadians(b.pitch), sp = FS[k];
        double nx = b.x - Math.sin(yr) * Math.cos(pr) * sp, ny = b.y - Math.sin(pr) * sp, nz = b.z + Math.cos(yr) * Math.cos(pr) * sp;
        b.vx = 0; b.vy = 0; b.vz = 0;
        if (!Body.blocked(b, nx, ny, nz)) { b.x = nx; b.y = ny; b.z = nz; b.ground = false; return; }
        if (b.pitch > 25) { b.pitch = -25; st = St.CLIMB; timer = 0; return; }              // pull out of the dive
        b.pitch = 0; b.ground = true; b.peakY = b.y;                                         // skim into a landing
        b.e.setGliding(false);
        b.setPose(Pose.STANDING);
        st = St.CHASE; cd = Math.max(cd, 20);
    }

    // =========================================================== cart / crystal
    private void bomber(Bot b, Player t) {
        boolean cart = kind == Kind.CART;
        double d = dist(b, t), tw = toward(b, t), sp = MAXV[k];
        switch (st) {
            case CHASE -> {
                face(b, t, true);
                double moveYaw, speed;
                if (d > (cart ? 8 : 5)) { moveYaw = tw; speed = sp; if (k >= 2 && d > 12 && Util.RND.nextInt(25) == 0) Body.jump(b); }
                else { moveYaw = tw + strafeDir * 90; speed = sp * 0.7; }
                Body.walk(b, moveYaw, speed, 0.05);
                if (cd <= 0 && d <= (cart ? 9 : 6)) { st = St.PLACE; timer = PLACE_T[k]; hold(b, cart ? Material.RAIL : Material.END_CRYSTAL); }
            }
            case PLACE -> {
                face(b, t, true);
                Body.walk(b, tw, d > 4.5 ? sp * 0.8 : 0, 0.05);
                if (--timer <= 0) {
                    placeProp(b, t, cart);
                    b.e.swingMainHand();
                    if (cart) { hold(b, Material.TNT_MINECART); st = St.RETREAT; timer = RET_T[k]; }
                    else { st = St.FUSE; timer = CRYSTAL_FUSE[k]; }
                }
            }
            case RETREAT -> {
                b.yaw = Util.turn(b.yaw, tw, TURN[k]);
                double away = Util.yawTo(b.x - cx, b.z - cz) + strafeDir * 20;
                Body.walk(b, away, sp, 0.05);
                if (k >= 2 && b.ground && Util.RND.nextInt(10) == 0) Body.jump(b);
                double dc = Math.hypot(cx - b.x, cz - b.z);
                if (--timer <= 0 || dc >= 10) {
                    hold(b, Material.FLINT_AND_STEEL);
                    b.world().playSound(new Location(b.world(), cx, cy, cz), "minecraft:item.flintandsteel.use", SoundCategory.PLAYERS, 1f, 1f);
                    b.world().spawnParticle(Particle.FLAME, new Location(b.world(), cx, cy + 0.5, cz), 6, 0.1, 0.1, 0.1, 0.02);
                    st = St.FUSE; timer = FUSE_T[k];
                }
            }
            case FUSE -> {
                face(b, t, true);
                Body.walk(b, tw + strafeDir * 90, sp * 0.5, 0.05);
                if (cart) b.world().spawnParticle(Particle.SMOKE, new Location(b.world(), cx, cy + 1, cz), 3, 0.15, 0.1, 0.15, 0.01);
                if (--timer <= 0) {
                    explode(b, t, cart);
                    st = St.CHASE; cd = cart ? CART_CD[k] : CRYSTAL_CD[k];
                    hold(b, cart ? Material.FLINT_AND_STEEL : Material.END_CRYSTAL);
                }
            }
            default -> st = St.CHASE;
        }
    }

    private void placeProp(Bot b, Player t, boolean cart) {
        cleanup();
        double px = t.getX() + tvx * LEAD[k], pz = t.getZ() + tvz * LEAD[k];
        double err = MISS[k] * 1.5;                                  // worse players place it a little off
        px += (Util.RND.nextDouble() - 0.5) * 2 * err + (cart ? 0 : (Util.RND.nextBoolean() ? 1.2 : -1.2));
        pz += (Util.RND.nextDouble() - 0.5) * 2 * err;
        cx = px; cy = t.getY(); cz = pz;
        Location at = new Location(b.world(), cx, cy, cz);
        if (cart) prop = b.world().spawn(at, ExplosiveMinecart.class, m -> { m.setInvulnerable(true); m.setGravity(false); m.setSilent(true); });
        else prop = b.world().spawn(at, EnderCrystal.class, c -> { c.setShowingBottom(false); c.setInvulnerable(true); c.setGravity(false); });
        b.world().playSound(at, "minecraft:block.metal.place", SoundCategory.PLAYERS, 1f, 1f);
    }

    private void explode(Bot b, Player t, boolean cart) {
        Location c = new Location(b.world(), cx, cy, cz);
        b.world().spawnParticle(Particle.EXPLOSION_EMITTER, c, 1);
        b.world().playSound(c, "minecraft:entity.generic.explode", SoundCategory.PLAYERS, 3f, 1f);
        double d = t.getLocation().add(0, 0.9, 0).distance(c);
        double dmg = cart ? CART_DMG[k] : CRYSTAL_DMG[k];
        double factor = cart ? (d <= 3 ? 1 : d <= 5.5 ? 0.5 : 0) : (d <= 2.5 ? 1 : d <= 4.5 ? 0.6 : d <= 6 ? 0.3 : 0);
        if (factor > 0) {
            hurt(b, t, dmg * factor, DamageType.EXPLOSION);
            Vector away = t.getLocation().toVector().subtract(c.toVector()).setY(0);
            if (away.lengthSquared() > 0.001) t.setVelocity(t.getVelocity().add(away.normalize().multiply(0.6 * factor).setY(0.35 * factor)));
        }
        cleanup();
    }

    // =========================================================== bow
    private void bow(Bot b, Player t) {
        double d = dist(b, t), tw = toward(b, t), sp = MAXV[k];
        face(b, t, true);
        double moveYaw, speed;
        if (d > 16) { moveYaw = tw; speed = sp; }
        else if (d < 8) { moveYaw = tw + 180 + strafeDir * 25; speed = sp; }
        else { moveYaw = tw + strafeDir * 90; speed = sp * 0.7; }
        Body.walk(b, moveYaw, speed, 0.05);
        if (cd <= 0 && d <= 40 && b.e.hasLineOfSight(t)) {
            double lead = d / 2.6;
            Vector from = b.loc().add(0, 1.6, 0).toVector();
            Vector to = new Vector(t.getX() + tvx * lead, t.getY() + 1.1, t.getZ() + tvz * lead);
            Vector dir = to.subtract(from);
            dir.setY(dir.getY() + dir.length() * 0.035);            // arrow drop
            dir.normalize();
            double err = Math.toRadians(AIM[k]) * 0.6;
            dir.add(new Vector(Util.RND.nextGaussian() * err, Util.RND.nextGaussian() * err, Util.RND.nextGaussian() * err)).normalize();
            b.e.swingMainHand();
            Arrow a = b.e.launchProjectile(Arrow.class, dir.multiply(2.9));
            a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            a.setDamage(BOW_DMG[k] / 3.0 * MannequinMasterPlugin.get().getConfig().getDouble("hunters.damage-multiplier", 1.0));
            a.setCritical(k >= 2);
            sound(b, "minecraft:entity.arrow.shoot", 1f, 1f);
            cd = BOW_CD[k] + Util.RND.nextInt(6);
        }
    }
}
