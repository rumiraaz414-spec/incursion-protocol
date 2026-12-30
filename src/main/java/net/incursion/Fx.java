package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Server-driven particle and sound effects, so everyone nearby sees the same thing. */
public final class Fx {
    private static final DustParticleOptions CRIMSON = new DustParticleOptions(0xFF2448, 2.5f);
    private static final DustParticleOptions VIOLET = new DustParticleOptions(0x9B4DFF, 2.0f);
    private static final DustParticleOptions CYAN = new DustParticleOptions(0x45F0FF, 3.0f);

    private Fx() {}

    private static void spawn(ServerLevel level, ParticleOptions type, double x, double y, double z,
                              int count, double spread, double speed) {
        if (Config.particles) {
            level.sendParticles(type, true, false, x, y, z, count, spread, spread, spread, speed);
        }
    }

    public static void sound(ServerLevel level, double x, double y, double z, SoundEvent sound,
                             float volume, float pitch) {
        level.playSound(null, x, y, z, sound, SoundSource.AMBIENT, volume, pitch);
    }

    public static void jump(ServerLevel level, double x, double y, double z) {
        for (int i = 0; i < 48 && Config.particles; i++) {
            double a = i * Math.PI / 12;
            spawn(level, i % 2 == 0 ? CYAN : VIOLET, x + Math.cos(a), y + i / 20.0, z + Math.sin(a), 1, 0, 0);
        }
        spawn(level, ParticleTypes.REVERSE_PORTAL, x, y + 1, z, 60, 0.4, 0.1);
        sound(level, x, y, z, IncursionMod.JUMP_SOUND, 1f, 1f);
    }

    /** A jagged tear in the air near a player. Called once a second; severity goes 0 to 1. */
    public static void rift(ServerPlayer player, float severity) {
        ServerLevel level = player.level();
        RandomSource r = level.getRandom();
        int rifts = 1 + (int) (severity * 4);
        for (int n = 0; n < rifts; n++) {
            double x = player.getX() + r.nextInt(41) - 20;
            double y = player.getY() + 6 + r.nextInt(14);
            double z = player.getZ() + r.nextInt(41) - 20;
            for (int i = 0; i < 14; i++) {
                x += r.nextGaussian() * 0.45;
                y -= 0.5;
                z += r.nextGaussian() * 0.45;
                spawn(level, i % 3 == 0 ? VIOLET : CRIMSON, x, y, z, 2, 0.08, 0);
            }
            spawn(level, ParticleTypes.END_ROD, x, y + 3.5, z, 6, 0.3, 0.05);
        }
    }

    public static void beam(ServerLevel level, BlockPos from) {
        double x = from.getX() + 0.5;
        double z = from.getZ() + 0.5;
        for (double h = 2; h < 90; h += 0.7) {
            double y = from.getY() + h;
            spawn(level, CYAN, x, y, z, 2, 0.15, 0);
            double a = h * 0.8;
            spawn(level, VIOLET, x + Math.cos(a) * 1.6, y, z + Math.sin(a) * 1.6, 1, 0, 0);
        }
        spawn(level, ParticleTypes.END_ROD, x, from.getY() + 3, z, 120, 0.5, 0.6);
    }

    public static void cataclysm(ServerLevel level, double x, double y, double z) {
        RandomSource r = level.getRandom();
        for (int i = 0; i < 14; i++) {
            spawn(level, ParticleTypes.EXPLOSION_EMITTER,
                    x + r.nextInt(31) - 15, y + r.nextInt(12), z + r.nextInt(31) - 15, 1, 0, 0);
        }
        for (int i = 0; i < 200 && Config.particles; i++) {
            double a = i * Math.PI / 100;
            spawn(level, CRIMSON, x + Math.cos(a) * 14, y + 1, z + Math.sin(a) * 14, 1, 0.1, 0);
        }
        sound(level, x, y, z, IncursionMod.COLLAPSE_SOUND, 4f, 1f);
    }
}
