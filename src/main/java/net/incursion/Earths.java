package net.incursion;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;
import java.util.Set;

/** The alternate Earths. The Overworld is Earth Prime. */
public final class Earths {
    public record Earth(String id, String title, int color) {
        public ResourceKey<Level> key() {
            return ResourceKey.create(Registries.DIMENSION, IncursionMod.id(id));
        }
    }

    public static final List<Earth> ALL = List.of(
            new Earth("verdant_204", "Verdant-204", 0xFF4CD964),
            new Earth("ashen_731", "Ashen-731", 0xFFFF7A2F),
            new Earth("frost_958", "Frost-958", 0xFF6FD6FF));

    private Earths() {}

    /** Moves a player to safe ground at the same x/z in another world. */
    public static void send(ServerPlayer player, ServerLevel target) {
        int x = player.getBlockX();
        int z = player.getBlockZ();
        target.getChunk(x >> 4, z >> 4);
        int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        if (y <= target.getMinY() + 1) {
            y = 100;
        }
        Fx.jump(player.level(), player.getX(), player.getY(), player.getZ());
        player.teleportTo(target, x + 0.5, y + 1, z + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
        player.fallDistance = 0;
        Fx.jump(target, x + 0.5, y + 1, z + 0.5);
    }
}
