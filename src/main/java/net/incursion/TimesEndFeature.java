package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** The end of time: a citadel, a long bridge, and the World Tree with the Keeper inside. */
public class TimesEndFeature extends Feature<NoneFeatureConfiguration> {
    private static final int FLOOR = 80;
    private static final int TREE_Z = 160;

    public TimesEndFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    private static void set(WorldGenLevel level, BlockPos origin, int x, int y, int z, Block block) {
        int dx = x - origin.getX();
        int dz = z - origin.getZ();
        if (dx >= 0 && dx < 16 && dz >= 0 && dz < 16) {
            level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 2);
        }
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos o = context.origin();
        for (int x = o.getX(); x < o.getX() + 16; x++) {
            for (int z = o.getZ(); z < o.getZ() + 16; z++) {
                citadel(level, o, x, z);
                if (Math.abs(x) <= 2 && z > 30 && z < TREE_Z - 6) {
                    set(level, o, x, FLOOR, z, Math.abs(x) == 2 ? IncursionMod.HQ_TRIM.get() : Blocks.PURPUR_BLOCK);
                    if (Math.abs(x) == 2 && z % 8 == 0) set(level, o, x, FLOOR + 1, z, IncursionMod.HQ_LAMP.get());
                }
                trunk(level, o, x, z);
            }
        }
        branches(level, o);
        if (o.getX() == 0 && o.getZ() == TREE_Z) {
            Entity keeper = IncursionMod.KEEPER.get().create(level.getLevel());
            if (keeper != null) {
                keeper.setPos(0.5, FLOOR + 1, TREE_Z + 0.5);
                level.addFreshEntity(keeper);
            }
        }
        // the Citadel Warden guards the walk between the citadel and the tree
        if (o.getX() == 0 && o.getZ() == 32) {
            Entity warden = Content.BEASTS.get(BeastKind.CITADEL_WARDEN).get().create(level.getLevel());
            if (warden != null) {
                warden.setPos(0.5, FLOOR + 1, 38.5);
                level.addFreshEntity(warden);
            }
        }
        return true;
    }

    /** 61 by 61, four storeys, rooms on a 12 block grid, spires at the corners. */
    private static void citadel(WorldGenLevel level, BlockPos o, int x, int z) {
        int ax = Math.abs(x);
        int az = Math.abs(z);
        if (ax > 30 || az > 30) return;
        boolean tower = ax >= 24 && az >= 24;
        boolean outer = ax == 30 || az == 30;
        boolean inner = Math.floorMod(x + 6, 12) == 0 || Math.floorMod(z + 6, 12) == 0;
        boolean door = Math.floorMod(x, 12) <= 1 || Math.floorMod(x, 12) >= 11
                || Math.floorMod(z, 12) <= 1 || Math.floorMod(z, 12) >= 11;
        for (int h = 0; h <= (tower ? 48 : 32); h++) {
            int storey = h % 8;
            Block block = null;
            if (storey == 0) {
                block = outer || inner ? IncursionMod.HQ_TRIM.get() : Blocks.POLISHED_BLACKSTONE;
            } else if (outer) {
                block = storey >= 3 && storey <= 5 && Math.floorMod(x + z, 6) < 2
                        ? Blocks.PURPLE_STAINED_GLASS : Blocks.POLISHED_BLACKSTONE_BRICKS;
                if (z == 30 && ax <= 2 && h < 5) block = null;
            } else if (inner && !(door && storey <= 4)) {
                block = Blocks.DEEPSLATE_TILES;
            } else if (Math.floorMod(x, 12) == 0 && Math.floorMod(z, 12) == 0) {
                // furnish the middle of each room by floor: lab, control, archive, chamber
                if (storey == 1) block = new Block[]{Blocks.BREWING_STAND, IncursionMod.MONITOR.get(), Blocks.BOOKSHELF,
                        Blocks.AMETHYST_BLOCK, IncursionMod.HQ_LAMP.get(), IncursionMod.HQ_LAMP.get(), IncursionMod.HQ_LAMP.get()}[h / 8];
                if (storey == 7) block = IncursionMod.HQ_LAMP.get();
            }
            if (block != null) set(level, o, x, FLOOR + h, z, block);
        }
        // a stair well in one room
        for (int i = 0; i < 32; i++) {
            if (x >= 20 && x <= 21 && z == -16 + i % 8) {
                set(level, o, x, FLOOR + i + 1, z, IncursionMod.HQ_TRIM.get());
                for (int up = 2; up <= 4; up++) set(level, o, x, FLOOR + i + up, z, Blocks.AIR);
            }
        }
    }

    private static void trunk(WorldGenLevel level, BlockPos o, int x, int z) {
        double d = Math.hypot(x, z - TREE_Z);
        for (int y = 30; y <= 170; y++) {
            double radius = 9 + Math.max(0, 70 - y) * 0.25 + Math.sin(y * 0.3 + x) * 0.8;
            if (d > radius) continue;
            boolean chamber = y > FLOOR && y < FLOOR + 8 && (d < 6 || (Math.abs(x) <= 2 && z < TREE_Z));
            if (chamber) continue;
            boolean vein = Math.floorMod(x * 3 + z * 5 + y, 11) == 0;
            set(level, o, x, y, z, y == FLOOR || vein ? IncursionMod.BOUGH.get() : Blocks.STRIPPED_DARK_OAK_WOOD);
        }
    }

    private static void branches(WorldGenLevel level, BlockPos o) {
        for (int b = 0; b < 18; b++) {
            double angle = b * 2.39996;
            double length = 45 + (b * 17) % 40;
            int start = 100 + (b * 29) % 70;
            for (double t = 0; t <= 1; t += 0.01) {
                double x = Math.cos(angle) * length * t + Math.sin(t * 9 + b) * 4;
                double z = TREE_Z + Math.sin(angle) * length * t + Math.cos(t * 7 + b) * 4;
                double y = start + t * 35 + Math.sin(t * 5) * 6;
                int r = (int) Math.round(3 * (1 - t));
                if (x + r < o.getX() || x - r > o.getX() + 15 || z + r < o.getZ() || z - r > o.getZ() + 15) continue;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dy = -r; dy <= r; dy++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (dx * dx + dy * dy + dz * dz <= r * r) {
                                set(level, o, (int) x + dx, (int) y + dy, (int) z + dz,
                                        t > 0.4 ? IncursionMod.BOUGH.get() : Blocks.STRIPPED_DARK_OAK_WOOD);
                            }
                        }
                    }
                }
            }
        }
    }
}
