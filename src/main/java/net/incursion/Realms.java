package net.incursion;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/** Every world the mod knows about and how to get there. */
public final class Realms {
    public static final ResourceKey<Level> VERDANT = key("verdant_204");
    public static final ResourceKey<Level> ASHEN = key("ashen_731");
    public static final ResourceKey<Level> FROST = key("frost_958");
    public static final ResourceKey<Level> HQ = key("headquarters");
    public static final ResourceKey<Level> HOLLOW = key("hollow");
    public static final ResourceKey<Level> SPACE = key("space");
    public static final ResourceKey<Level> TIMES_END = key("times_end");
    public static final ResourceKey<Level> PRIMORDIAL = key("primordial");

    public static final ResourceKey<Level> BRANCH = key("branch");
    public static final ResourceKey<Level> PATCHWORK = key("patchwork");

    /** The alternate Earths that can collide with Earth Prime. */
    public static final List<ResourceKey<Level>> EARTHS = List.of(VERDANT, ASHEN, FROST);
    public static final String[] EARTH_NAMES = {"Verdant-204", "Ashen-731", "Frost-958"};

    /** TemPad destinations, in the order the screen lists them. */
    public static final List<ResourceKey<Level>> DESTINATIONS = List.of(Level.OVERWORLD, VERDANT, ASHEN, FROST, PRIMORDIAL, HQ, TIMES_END, PATCHWORK);
    public static final String[] DESTINATION_NAMES = {"Earth Prime", "Verdant-204", "Ashen-731", "Frost-958",
            "The Primordial Age", "Agency Headquarters", "The End of Time", "Patchwork World"};

    private Realms() {}

    private static ResourceKey<Level> key(String name) {
        return ResourceKey.create(Registries.DIMENSION, IncursionMod.id(name));
    }

    public static void travel(ServerPlayer player, ResourceKey<Level> world, double x, double y, double z) {
        ServerLevel target = player.server.getLevel(world);
        if (target == null) return;
        target.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        Fx.jump(player.serverLevel(), player.getX(), player.getY(), player.getZ());
        player.teleportTo(target, x, y, z, player.getYRot(), player.getXRot());
        player.fallDistance = 0;
        Fx.jump(target, x, y, z);
        Net.to(player, new Net.Flash(0xFFB040));
    }

    /** Arrive somewhere safe in the given world. */
    public static void send(ServerPlayer player, ResourceKey<Level> world) {
        if (world.equals(HQ)) {
            travel(player, world, 8.5, HqFeature.BASE_Y + 1, 12.5);
        } else if (world.equals(TIMES_END)) {
            travel(player, world, 0.5, 81, 18.5);
        } else {
            ServerLevel target = player.server.getLevel(world);
            if (target == null) return;
            int x = player.getBlockX();
            int z = player.getBlockZ();
            target.getChunk(x >> 4, z >> 4);
            int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            travel(player, world, x + 0.5, y <= target.getMinBuildHeight() + 1 ? 120 : y + 1, z + 0.5);
        }
    }
}
