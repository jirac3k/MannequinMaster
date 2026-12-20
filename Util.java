package dev.mannequinmaster;

import java.util.Locale;
import java.util.Random;

final class Util {
    static final Random RND = new Random();
    private Util() {}

    static float wrap(double d) { d %= 360; if (d > 180) d -= 360; if (d < -180) d += 360; return (float) d; }

    static float turn(float cur, double want, double max) {
        float diff = wrap(want - cur);
        diff = Math.max(-(float) max, Math.min((float) max, diff));
        return cur + diff;
    }

    /** Minecraft yaw that faces (dx, dz). */
    static double yawTo(double dx, double dz) { return Math.toDegrees(Math.atan2(-dx, dz)); }

    /** Minecraft pitch (positive = looking down) to look dy up/down over a horizontal distance. */
    static double pitchTo(double dy, double horiz) { return Math.toDegrees(Math.atan2(-dy, Math.max(0.01, horiz))); }

    static double sq(double v) { return v * v; }
    static String f(double d) { return String.format(Locale.ROOT, "%.2f", d); }
    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
    static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
}
