package net.incursion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Particle shapes, pruning, stasis and the short memory behind the rewind watch. */
public final class Effects {
    private static final Map<UUID, Deque<CompoundTag>> HISTORY = new HashMap<>();
    private static final String STASIS = "incursionStasis";

    private Effects() {}

    public static void burst(ServerLevel level, Vec3 at, String particle, int count) {
        level.sendParticles(Content.particle(particle), at.x, at.y, at.z, count, 0.5, 0.7, 0.5, 0.08);
    }

    public static void ring(ServerLevel level, Vec3 at, double radius, String particle) {
        int points = (int) (radius * 12);
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            level.sendParticles(Content.particle(particle), at.x + Math.cos(a) * radius, at.y, at.z + Math.sin(a) * radius,
                    1, 0, 0.2, 0, 0.01);
        }
    }

    public static void line(ServerLevel level, Vec3 from, Vec3 to, String particle) {
        int steps = (int) (from.distanceTo(to) * 3);
        for (int i = 1; i < steps; i++) {
            Vec3 v = from.lerp(to, i / (double) steps);
            level.sendParticles(Content.particle(particle), v.x, v.y, v.z, 1, 0.02, 0.02, 0.02, 0);
        }
    }

    /** Burns a creature out of its world; it wakes up in the Hollow. */
    public static boolean prune(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level) || target.getMaxHealth() > 100) return false;
        ServerLevel hollow = level.getServer().getLevel(Realms.HOLLOW);
        if (hollow == null || level == hollow) return false;
        int bands = 10;
        for (int i = 0; i <= bands; i++) {
            level.sendParticles(Content.particle("prune_ember"), target.getX(), target.getY() + target.getBbHeight() * i / bands,
                    target.getZ(), 14, target.getBbWidth() * 0.4, 0.04, target.getBbWidth() * 0.4, 0.02);
        }
        level.sendParticles(ParticleTypes.FLASH, target.getX(), target.getY() + 1, target.getZ(), 1, 0, 0, 0, 0);
        Fx.sound(level, target.getX(), target.getY(), target.getZ(), IncursionMod.JUMP.get(), 1f, 1.8f);
        hollow.getChunk(target.getBlockX() >> 4, target.getBlockZ() >> 4);
        double y = hollow.getHeight(Heightmap.Types.MOTION_BLOCKING, target.getBlockX(), target.getBlockZ()) + 1;
        if (target instanceof ServerPlayer p) {
            Realms.travel(p, Realms.HOLLOW, p.getX(), y, p.getZ());
        } else {
            target.teleportTo(hollow, target.getX(), y, target.getZ(), Set.of(), target.getYRot(), 0);
        }
        return true;
    }

    public static void freeze(Mob mob, int ticks) {
        mob.getPersistentData().putInt(STASIS, ticks);
        mob.setNoAi(true);
    }

    static void stasisTick(LivingEntity e) {
        CompoundTag data = e.getPersistentData();
        if (!(e instanceof Mob mob) || !data.contains(STASIS) || !(e.level() instanceof ServerLevel level)) return;
        int left = data.getInt(STASIS) - 1;
        if (left <= 0) {
            data.remove(STASIS);
            mob.setNoAi(false);
            return;
        }
        data.putInt(STASIS, left);
        if (left % 5 == 0) {
            level.sendParticles(Content.particle("chrono_spark"), e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(),
                    3, e.getBbWidth() * 0.6, e.getBbHeight() * 0.4, e.getBbWidth() * 0.6, 0);
        }
    }

    public static CompoundTag snapshot(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", p.level().dimension().location().toString());
        t.putDouble("x", p.getX());
        t.putDouble("y", p.getY());
        t.putDouble("z", p.getZ());
        t.putFloat("health", p.getHealth());
        return t;
    }

    static void record(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Deque<CompoundTag> past = HISTORY.computeIfAbsent(p.getUUID(), id -> new ArrayDeque<>());
            past.addLast(snapshot(p));
            while (past.size() > 10) past.removeFirst();
        }
    }

    static CompoundTag past(ServerPlayer p) {
        Deque<CompoundTag> past = HISTORY.get(p.getUUID());
        return past == null ? null : past.peekFirst();
    }
}
