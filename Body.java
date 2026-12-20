package dev.mannequinmaster;

import org.bukkit.Location;

/**
 * Tiny physics engine for mannequins: gravity, jumping, auto step-up, wall sliding and landing,
 * using the entity's real collision box via {@code collidesAt}. All numbers are blocks per tick.
 */
final class Body {
    private Body() {}

    static boolean blocked(Bot b, double x, double y, double z) {
        return b.e.collidesAt(new Location(b.world(), x, y, z));
    }

    /** Walk in a heading (degrees) at a speed; airCtl is how much control the bot has in the air. */
    static void walk(Bot b, double yawDeg, double speed, double airCtl) {
        double r = Math.toRadians(yawDeg);
        step(b, -Math.sin(r) * speed, Math.cos(r) * speed, airCtl);
    }

    static void idle(Bot b) { step(b, 0, 0, 0.02); }

    static void jump(Bot b) { if (b.ground) { b.vy = 0.42; b.ground = false; } }

    static void step(Bot b, double wishX, double wishZ, double airCtl) {
        b.landed = false;
        double a = b.ground ? 0.30 : airCtl;
        b.vx += (wishX - b.vx) * a;
        b.vz += (wishZ - b.vz) * a;
        moveH(b, b.vx, b.vz);
        moveV(b);
    }

    private static void moveH(Bot b, double dx, double dz) {
        if (Math.abs(dx) + Math.abs(dz) < 1e-6) return;
        double nx = b.x + dx, nz = b.z + dz;
        if (!blocked(b, nx, b.y, nz)) { b.x = nx; b.z = nz; return; }
        if (b.ground && !blocked(b, nx, b.y + 0.6, nz)) { b.x = nx; b.z = nz; b.y += 0.6; return; }       // stairs / slabs
        if (b.ground && !blocked(b, nx, b.y + 1.1, nz)) { b.vy = 0.42; b.ground = false; return; }      // full block: hop
        if (!blocked(b, nx, b.y, b.z)) { b.x = nx; b.vz = 0; return; }                                   // slide along walls
        if (!blocked(b, b.x, b.y, nz)) { b.z = nz; b.vx = 0; return; }
        b.vx = 0; b.vz = 0;
    }

    private static void moveV(Bot b) {
        if (b.ground && b.vy <= 0) {
            if (!blocked(b, b.x, b.y - 0.05, b.z)) b.ground = false;       // walked off an edge
            else { b.vy = 0; b.peakY = b.y; return; }
        }
        b.vy = (b.vy - 0.08) * 0.98;
        double ny = b.y + b.vy;
        if (!blocked(b, b.x, ny, b.z)) {
            b.y = ny;
            b.ground = false;
            if (b.y > b.peakY) b.peakY = b.y;
        } else if (b.vy < 0) {                                               // touched down: settle exactly on the surface
            double yy = b.y;
            while (yy > ny && !blocked(b, b.x, yy - 0.05, b.z)) yy -= 0.05;
            b.y = yy; b.ground = true; b.landed = true; b.vy = 0;
        } else {
            b.vy = 0;                                                        // bumped head
        }
        if (b.y < b.world().getMinHeight() - 16) { b.y = b.world().getMinHeight() + 64; b.vy = 0; }   // fell out of the world
    }

    /** If the bot ended up inside blocks (e.g. after a playback offset), lift it out. */
    static void unstick(Bot b) {
        for (int i = 0; i < 6 && blocked(b, b.x, b.y, b.z); i++) b.y += 0.5;
    }
}
