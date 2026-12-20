package dev.mannequinmaster;

import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;

/** One mannequin plus the simulated body state the plugin drives it with. */
final class Bot {
    final Mannequin e;
    final UUID owner;
    final String group;      // "army", "hunter" or "actor"
    String name;             // actor name / label

    double x, y, z, vx, vy, vz, peakY;
    float yaw, pitch;
    boolean ground = true, landed, silentDeath;
    Pose pose = Pose.STANDING;
    Behavior ai = Behavior.IDLE;

    // army formation slot
    Formation formation = Formation.WEDGE;
    int slot, slots = 1;
    double spacing = 2;

    double fxX, fxZ, walked;
    boolean fxInit;

    private double sx, sy, sz;
    private float syaw, spitch;
    private boolean synced;

    Bot(Mannequin e, UUID owner, String group, String name) {
        this.e = e; this.owner = owner; this.group = group; this.name = name;
        Location l = e.getLocation();
        x = l.getX(); y = l.getY(); z = l.getZ(); yaw = l.getYaw(); pitch = l.getPitch(); peakY = y;
    }

    World world() { return e.getWorld(); }
    boolean valid() { return e.isValid() && !e.isDead(); }
    Location loc() { return new Location(world(), x, y, z, yaw, pitch); }

    void setPose(Pose p) {
        if (p == pose) return;
        pose = p;
        e.setPose(p, true);
    }

    /** Pushes the simulated state onto the real entity (only when something changed). */
    void sync() {
        if (synced && Math.abs(x - sx) < 1e-4 && Math.abs(y - sy) < 1e-4 && Math.abs(z - sz) < 1e-4
            && Math.abs(yaw - syaw) < 0.01f && Math.abs(pitch - spitch) < 0.01f) return;
        e.teleport(loc());
        e.setBodyYaw(yaw);
        sx = x; sy = y; sz = z; syaw = yaw; spitch = pitch; synced = true;
    }

    /** Teleport the simulation (and entity) to a spot instantly. */
    void warp(double nx, double ny, double nz) {
        x = nx; y = ny; z = nz; vx = 0; vy = 0; vz = 0; peakY = ny; ground = false;
    }
}
