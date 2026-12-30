package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/** The Hollow: rolling dunes littered with broken towers and wrecked ships. */
public class RuinFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<LootTable> WRECK =
            ResourceKey.create(Registries.LOOT_TABLE, IncursionMod.id("chests/wreck"));

    public RuinFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    private static int dune(int x, int z) {
        double h = 7 + 4 * Math.sin(x * 0.047) + 3 * Math.cos(z * 0.061) + 2 * Math.sin((x + z) * 0.11);
        return (int) h;
    }

    private static void set(WorldGenLevel level, int x, int y, int z, Block block) {
        level.setBlock(new BlockPos(x, y, z), block.defaultBlockState(), 2);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        int ox = context.origin().getX();
        int oz = context.origin().getZ();
        int base = level.getMinY() + 4;
        for (int x = ox; x < ox + 16; x++) {
            for (int z = oz; z < oz + 16; z++) {
                int top = dune(x, z);
                for (int h = 0; h < top; h++) {
                    Block block = h < top - 3 ? Blocks.COARSE_DIRT
                            : random.nextInt(9) == 0 ? Blocks.GRAVEL : Blocks.SMOOTH_SANDSTONE;
                    set(level, x, base + h, z, block);
                }
            }
        }
        int y = base + dune(ox + 8, oz + 8);
        int roll = random.nextInt(20);
        if (roll < 3) {
            tower(level, random, ox + 4, y - 2, oz + 4);
        } else if (roll < 5) {
            wreck(level, random, ox + 1, y - 1, oz + 8);
        }
        if (random.nextInt(90) == 0) {
            MawEntity maw = IncursionMod.MAW.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (maw != null) {
                maw.setPos(ox + 8, y + 10, oz + 8);
                maw.setPersistenceRequired();
                level.addFreshEntity(maw);
            }
        }
        return true;
    }

    private static void tower(WorldGenLevel level, RandomSource random, int x0, int y0, int z0) {
        int height = 8 + random.nextInt(18);
        for (int h = 0; h < height; h++) {
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
                    boolean floor = h % 5 == 0;
                    boolean broken = random.nextInt(height) < h - height / 3;
                    if ((wall || floor) && !broken) {
                        boolean window = wall && !floor && h % 5 > 1 && (x + z) % 3 == 0;
                        set(level, x0 + x, y0 + h, z0 + z, window ? Blocks.AIR
                                : random.nextInt(5) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS);
                    }
                }
            }
        }
    }

    /** A crashed hull, nose in the sand, with a salvage chest inside. */
    private static void wreck(WorldGenLevel level, RandomSource random, int x0, int y0, int zc) {
        for (int i = 0; i < 14; i++) {
            int radius = i < 3 ? i + 1 : i > 10 ? 2 : 4;
            int lift = i / 4;
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int d = dy * dy + dz * dz;
                    boolean skin = d <= radius * radius && d > (radius - 1) * (radius - 1);
                    if (skin && random.nextInt(11) != 0) {
                        Block block = i % 4 == 0 ? Blocks.WEATHERED_CUT_COPPER
                                : dy == 0 && i % 2 == 0 ? Blocks.TINTED_GLASS : Blocks.IRON_BLOCK;
                        set(level, x0 + i, y0 + lift + dy + 2, zc + dz, block);
                    }
                }
            }
        }
        BlockPos pos = new BlockPos(x0 + 7, y0 + 1, zc);
        set(level, x0 + 7, y0, zc, Blocks.IRON_BLOCK);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 2);
        if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(WRECK, random.nextLong());
        }
    }
}
