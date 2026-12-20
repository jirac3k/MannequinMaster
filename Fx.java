package dev.mannequinmaster;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Pose;

/**
 * The little things that make a teleported mannequin feel like a walking player:
 * footstep sounds that match the block underfoot, a landing thud, and sprint dust.
 */
final class Fx {
    private Fx() {}

    static void walk(MannequinMasterPlugin plugin, Bot b) {
        boolean steps = plugin.getConfig().getBoolean("fx.footsteps", true);
        boolean dust = plugin.getConfig().getBoolean("fx.sprint-particles", true);
        if (!steps && !dust) return;
        if (!b.fxInit) { b.fxX = b.x; b.fxZ = b.z; b.fxInit = true; return; }

        double d = Math.hypot(b.x - b.fxX, b.z - b.fxZ);
        b.fxX = b.x; b.fxZ = b.z;
        if (d > 6) return;                                  // teleported, not walked

        Block below = b.world().getBlockAt((int) Math.floor(b.x), (int) Math.floor(b.y - 0.2), (int) Math.floor(b.z));
        if (below.isEmpty() || below.isLiquid()) return;
        BlockData data = below.getBlockData();

        if (b.landed && steps) play(b, data, 0.45f);        // thud when touching down

        if (!b.ground || b.pose == Pose.CROUCHING || b.pose == Pose.FALL_FLYING) return;
        b.walked += d;
        if (steps && b.walked >= 1.7) { b.walked = 0; play(b, data, 0.18f); }

        if (dust && d > 0.2) {                              // sprinting kicks up block dust
            b.world().spawnParticle(Particle.BLOCK, new Location(b.world(), b.x, b.y + 0.1, b.z), 2, 0.1, 0.02, 0.1, 0.03, data);
        }
    }

    private static void play(Bot b, BlockData data, float volume) {
        Sound s = data.getSoundGroup().getStepSound();
        float pitch = 0.9f + (float) Util.RND.nextDouble() * 0.25f;
        b.world().playSound(b.loc(), s, SoundCategory.PLAYERS, volume, pitch);
    }
}
