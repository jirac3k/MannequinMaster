package dev.mannequinmaster;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;

/** Non-combat behaviours: follow in formation, stare, wander, patrol. */
final class Behaviors {
    private Behaviors() {}

    private static Player owner(Bot b) {
        Player p = Bukkit.getPlayer(b.owner);
        return (p != null && p.isOnline() && p.getWorld().equals(b.world())) ? p : null;
    }

    private static Pose poseOf(Player p) {
        if (p.isGliding()) return Pose.FALL_FLYING;
        if (p.isSwimming()) return Pose.SWIMMING;
        if (p.isSneaking()) return Pose.CROUCHING;
        return Pose.STANDING;
    }

    /** Walks to its slot in the formation around you, like a real follower (jogs when far, teleports when very far). */
    static final class Follow implements Behavior {
        @Override public void tick(Bot b) {
            Player p = owner(b);
            if (p == null) { Body.idle(b); return; }
            double[] s = b.formation.slot(b.slot, b.slots, b.spacing);
            double yr = Math.toRadians(p.getLocation().getYaw());
            double tx = p.getX() + Math.cos(yr) * s[0] - Math.sin(yr) * s[1];
            double tz = p.getZ() + Math.sin(yr) * s[0] + Math.cos(yr) * s[1];
            double dx = tx - b.x, dz = tz - b.z, d = Math.hypot(dx, dz);
            double tpDist = MannequinMasterPlugin.get().getConfig().getDouble("follow.teleport-distance", 48);
            if (d > tpDist || Math.abs(p.getY() - b.y) > 24) {
                b.world().spawnParticle(Particle.PORTAL, b.loc(), 20, 0.3, 0.8, 0.3, 0.2);
                b.warp(tx, p.getY(), tz);
                b.world().playSound(b.loc(), "minecraft:entity.enderman.teleport", SoundCategory.PLAYERS, 0.6f, 1f);
            } else if (d > 0.45) {
                double speed = Util.clamp(0.03 + d * 0.05, 0.05, p.isSprinting() ? 0.30 : 0.23);
                if (p.isSneaking()) speed = Math.min(speed, 0.07);
                Body.step(b, dx / d * speed, dz / d * speed, 0.05);
                if (d > 1.2) b.yaw = Util.turn(b.yaw, Util.yawTo(dx, dz), 22);
                else b.yaw = Util.turn(b.yaw, p.getLocation().getYaw(), 14);
            } else {
                Body.idle(b);
                b.yaw = Util.turn(b.yaw, p.getLocation().getYaw(), 14);
            }
            b.pitch = Util.turn(b.pitch, p.getLocation().getPitch(), 20);
            if (MannequinMasterPlugin.get().getConfig().getBoolean("follow.mimic-pose", true)) b.setPose(poseOf(p));
        }
    }

    /** Stand still and keep looking at you. */
    static final class Stare implements Behavior {
        @Override public void tick(Bot b) {
            Body.idle(b);
            Player p = owner(b);
            if (p == null) return;
            double dx = p.getX() - b.x, dz = p.getZ() - b.z, dy = (p.getY() + 1.6) - (b.y + 1.6);
            b.yaw = Util.turn(b.yaw, Util.yawTo(dx, dz), 20);
            b.pitch = Util.turn(b.pitch, Util.pitchTo(dy, Math.hypot(dx, dz)), 20);
        }
    }

    /** Idle crowd: wander to random spots near an anchor, pause, look around, hop now and then. */
    static final class Crowd implements Behavior {
        private final double ax, az, radius;
        private double gx, gz; private boolean hasGoal; private int pause;
        Crowd(double ax, double az, double radius) { this.ax = ax; this.az = az; this.radius = radius; }

        @Override public void tick(Bot b) {
            if (pause > 0) {
                pause--;
                Body.idle(b);
                if (Util.RND.nextInt(60) == 0) b.yaw += (float) (Util.RND.nextGaussian() * 40);
                if (Util.RND.nextInt(400) == 0) Body.jump(b);
                return;
            }
            if (!hasGoal) {
                double a = Util.RND.nextDouble() * Math.PI * 2, r = Math.sqrt(Util.RND.nextDouble()) * radius;
                gx = ax + Math.sin(a) * r; gz = az + Math.cos(a) * r; hasGoal = true;
            }
            double dx = gx - b.x, dz = gz - b.z, d = Math.hypot(dx, dz);
            if (d < 0.8) { hasGoal = false; pause = 20 + Util.RND.nextInt(120); return; }
            Body.step(b, dx / d * 0.11, dz / d * 0.11, 0.05);
            b.yaw = Util.turn(b.yaw, Util.yawTo(dx, dz), 12);
        }
    }

    /** Walks a list of waypoints with a small personal offset so the group doesn't stack. */
    static final class Patrol implements Behavior {
        private final List<double[]> path; private final boolean loop; private final double speed;
        private int idx; private final double off;
        Patrol(List<double[]> path, boolean loop, double speed, double off) { this.path = path; this.loop = loop; this.speed = speed; this.off = off; }

        @Override public void tick(Bot b) {
            if (path.isEmpty() || idx >= path.size()) { Body.idle(b); return; }
            double[] w = path.get(idx);
            double dx = w[0] + off - b.x, dz = w[2] - b.z, d = Math.hypot(dx, dz);
            if (d < 1.0) { idx++; if (idx >= path.size() && loop) idx = 0; return; }
            Body.step(b, dx / d * speed, dz / d * speed, 0.05);
            b.yaw = Util.turn(b.yaw, Util.yawTo(dx, dz), 18);
        }
    }

    /** Plays a recording as relative movement, so the bot keeps its own position in the formation. */
    static final class Playback implements Behavior {
        private final List<Recorder.Frame> frames; private final boolean loop; private final Behavior after;
        private int idx;
        Playback(List<Recorder.Frame> frames, boolean loop, Behavior after) { this.frames = frames; this.loop = loop; this.after = after; }

        @Override public void tick(Bot b) {
            if (frames.isEmpty()) { b.ai = after; return; }
            if (idx >= frames.size()) {
                if (loop) idx = 0;
                else { b.setPose(Pose.STANDING); b.ai = after; return; }
            }
            Recorder.Frame f = frames.get(idx);
            Recorder.Frame prev = idx > 0 ? frames.get(idx - 1) : f;
            idx++;
            b.x += f.x() - prev.x(); b.y += f.y() - prev.y(); b.z += f.z() - prev.z();
            Body.unstick(b);
            b.vx = 0; b.vy = 0; b.vz = 0; b.ground = true; b.peakY = b.y;
            b.yaw = f.yaw(); b.pitch = f.pitch();
            b.setPose(f.pose());
            if (f.swing()) b.e.swingMainHand();
        }
    }
}
