package net.incursion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.joml.Vector3f;

/** Server-driven effects, so everyone sees the same thing. */
public final class Fx {
    private Fx() {}

    public static DustParticleOptions dust(int rgb, float size) {
        return new DustParticleOptions(new Vector3f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f), size);
    }

    public static void spawn(ServerLevel level, ParticleOptions type, double x, double y, double z, int count, double spread, double speed) {
        level.sendParticles(type, x, y, z, count, spread, spread, spread, speed);
    }

    public static void sound(ServerLevel level, double x, double y, double z, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, x, y, z, sound, SoundSource.AMBIENT, volume, pitch);
    }

    public static void jump(ServerLevel level, double x, double y, double z) {
        for (int i = 0; i < 64; i++) {
            double a = i * Math.PI / 12;
            spawn(level, dust(i % 2 == 0 ? 0x45F0FF : 0xFFB040, 1.8f), x + Math.cos(a), y + i / 28.0, z + Math.sin(a), 1, 0, 0);
        }
        spawn(level, ParticleTypes.REVERSE_PORTAL, x, y + 1, z, 60, 0.4, 0.1);
        sound(level, x, y, z, IncursionMod.JUMP.get(), 1f, 1f);
    }

    /** Jagged tears in the air around a player; severity runs 0 to 1. */
    public static void rift(ServerPlayer player, float severity) {
        ServerLevel level = player.serverLevel();
        var r = level.random;
        for (int n = 0; n < 1 + (int) (severity * 5); n++) {
            double x = player.getX() + r.nextInt(41) - 20;
            double y = player.getY() + 6 + r.nextInt(14);
            double z = player.getZ() + r.nextInt(41) - 20;
            for (int i = 0; i < 18; i++) {
                x += r.nextGaussian() * 0.45;
                y -= 0.45;
                z += r.nextGaussian() * 0.45;
                spawn(level, dust(i % 3 == 0 ? 0x9B4DFF : 0xFF2448, 2.5f), x, y, z, 2, 0.08, 0);
            }
            spawn(level, ParticleTypes.END_ROD, x, y + 4, z, 8, 0.3, 0.06);
        }
    }

    public static void cataclysm(ServerLevel level, double x, double y, double z) {
        for (int i = 0; i < 16; i++) {
            spawn(level, ParticleTypes.EXPLOSION_EMITTER, x + level.random.nextInt(31) - 15,
                    y + level.random.nextInt(12), z + level.random.nextInt(31) - 15, 1, 0, 0);
        }
        BeamEntity.spawn(level, x, y, z, BeamEntity.SHOCKWAVE);
        sound(level, x, y, z, IncursionMod.COLLAPSE.get(), 4f, 1f);
    }
}
