package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;

/** Keeps each world inhabited by its own creatures. */
public final class Spawner {
    private static final int CAP = 8;
    private static final Map<ResourceKey<Level>, BeastKind[]> LIFE = Map.of(
            Realms.HQ, new BeastKind[]{BeastKind.CLERK, BeastKind.CLERK, BeastKind.HUNTER, BeastKind.ENFORCER, BeastKind.SURVEILLANCE_DRONE},
            Realms.HOLLOW, new BeastKind[]{BeastKind.SCAVENGER, BeastKind.SCAVENGER, BeastKind.VOID_WRAITH, BeastKind.RIFT_STALKER},
            Realms.PRIMORDIAL, new BeastKind[]{BeastKind.PRIMAL_RAPTOR, BeastKind.PRIMAL_RAPTOR, BeastKind.BRONTOTH},
            Realms.VERDANT, new BeastKind[]{BeastKind.TEMPORAL_HOUND, BeastKind.BRONTOTH, BeastKind.REVENANT},
            Realms.ASHEN, new BeastKind[]{BeastKind.SCAVENGER, BeastKind.REVENANT, BeastKind.CHRONO_GOLEM},
            Realms.FROST, new BeastKind[]{BeastKind.VOID_WRAITH, BeastKind.REVENANT, BeastKind.CHRONO_GOLEM},
            Realms.TIMES_END, new BeastKind[]{BeastKind.VOID_WRAITH},
            Realms.BRANCH, new BeastKind[]{BeastKind.ANOMALY, BeastKind.REVENANT, BeastKind.RIFT_STALKER},
            Realms.PATCHWORK, new BeastKind[]{BeastKind.PRIMAL_RAPTOR, BeastKind.SCAVENGER, BeastKind.ANOMALY, BeastKind.BRONTOTH});

    private Spawner() {}

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 200 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerLevel level = p.serverLevel();
            BeastKind[] life = LIFE.get(level.dimension());
            if (life == null || level.getEntitiesOfClass(Beast.class, p.getBoundingBox().inflate(64)).size() >= CAP) continue;
            BeastKind kind = life[level.random.nextInt(life.length)];
            int x = p.getBlockX() + (level.random.nextBoolean() ? 1 : -1) * (16 + level.random.nextInt(20));
            int z = p.getBlockZ() + (level.random.nextBoolean() ? 1 : -1) * (16 + level.random.nextInt(20));
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.dimension().equals(Realms.HQ) || level.dimension().equals(Realms.TIMES_END)
                    ? p.getBlockY() : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, kind.flies ? y + 3 : y, z);
            if (level.getBlockState(at).isAir()) Content.BEASTS.get(kind).get().spawn(level, at, MobSpawnType.NATURAL);
        }
    }
}
