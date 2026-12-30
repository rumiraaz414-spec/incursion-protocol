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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/** Each Earth's own civilization, plus giant bones in the primordial age. */
public class OutpostFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<LootTable> LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, IncursionMod.id("chests/outpost"));

    public OutpostFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        var world = level.getLevel().dimension();
        int earth = -1;
        for (int i = 0; i < Earths.ALL.size(); i++) {
            if (world.equals(Earths.ALL.get(i).key())) earth = i;
        }
        boolean past = world.equals(Realms.PRIMORDIAL);
        if ((earth < 0 && !past) || random.nextInt(14) != 0) return false;

        int x = context.origin().getX() + 8;
        int z = context.origin().getZ() + 8;
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        BlockPos base = new BlockPos(x, y, z);
        if (past) {
            skeleton(level, base);
            return true;
        }
        Block wall = new Block[]{Blocks.MOSSY_STONE_BRICKS, Blocks.CUT_RED_SANDSTONE, Blocks.QUARTZ_BRICKS}[earth];
        Block trim = new Block[]{Blocks.OCHRE_FROGLIGHT, Blocks.WAXED_CUT_COPPER, Blocks.SEA_LANTERN}[earth];
        int height = earth == 1 ? 18 : 10;
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d = Math.hypot(dx, dz);
                for (int h = -3; h <= height; h++) {
                    // round garden domes, stepped towers, or crystal spires
                    double radius = earth == 0 ? Math.sqrt(Math.max(0, 36 - h * h * 0.4))
                            : earth == 1 ? 5.5 - (h / 6) : 5.5 - h * 0.35;
                    if (d > radius) continue;
                    boolean shell = d > radius - 1.2;
                    Block block = h <= 0 ? wall : shell ? (h % 5 == 0 ? trim : wall) : h % 5 == 0 ? wall : Blocks.AIR;
                    if (shell && dx == 0 && dz < 0 && h > 0 && h < 3) block = Blocks.AIR;
                    level.setBlock(base.offset(dx, h, dz), block.defaultBlockState(), 2);
                }
            }
        }
        level.setBlock(base.offset(0, height + 1, 0), trim.defaultBlockState(), 2);
        BlockPos chestPos = base.offset(0, 1, 2);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 2);
        if (level.getBlockEntity(chestPos) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(LOOT, random.nextLong());
        }
        VariantEntity variant = IncursionMod.VARIANT.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (variant != null) {
            variant.setPos(x + 0.5, y + 1, z + 0.5);
            variant.setPersistenceRequired();
            level.addFreshEntity(variant);
        }
        return true;
    }

    /** The ribcage of something enormous. */
    private static void skeleton(WorldGenLevel level, BlockPos base) {
        for (int i = -6; i <= 6; i++) {
            level.setBlock(base.offset(0, 4, i), Blocks.BONE_BLOCK.defaultBlockState(), 2);
            if (i % 3 != 0) continue;
            for (int a = 0; a <= 12; a++) {
                double r = a * Math.PI / 12;
                level.setBlock(base.offset((int) Math.round(Math.cos(r) * 5), (int) Math.round(Math.sin(r) * 4), i),
                        Blocks.BONE_BLOCK.defaultBlockState(), 2);
            }
        }
    }
}
