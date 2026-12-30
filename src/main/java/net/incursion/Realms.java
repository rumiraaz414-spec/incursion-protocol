package net.incursion;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.Set;

/** The extra worlds and how to get into them. */
public final class Realms {
    public static final ResourceKey<Level> SPACE = key("space");
    public static final ResourceKey<Level> TIMES_END = key("times_end");
    public static final ResourceKey<Level> PRIMORDIAL = key("primordial");

    private Realms() {}

    private static ResourceKey<Level> key(String name) {
        return ResourceKey.create(Registries.DIMENSION, IncursionMod.id(name));
    }

    public static void travel(ServerPlayer player, ResourceKey<Level> world, double x, double y, double z) {
        ServerLevel target = player.level().getServer().getLevel(world);
        if (target == null) {
            return;
        }
        target.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        Fx.jump(player.level(), player.getX(), player.getY(), player.getZ());
        player.teleportTo(target, x, y, z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.fallDistance = 0;
        Fx.jump(target, x, y, z);
    }
}
