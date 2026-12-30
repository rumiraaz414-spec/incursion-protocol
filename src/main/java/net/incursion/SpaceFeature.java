package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Space: real block planets to fly to, and a scatter of stars. */
public class SpaceFeature extends Feature<NoneFeatureConfiguration> {
    public static final int HEIGHT = 100;
    public static final int RADIUS = 26;
    /** x and z of Earth Prime, then each entry of Earths.ALL. */
    public static final int[][] PLANETS = {{0, 0}, {260, 40}, {-60, 280}, {-250, -90}};

    public SpaceFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        Block[][] skins = {
                {Blocks.BLUE_CONCRETE, Blocks.GREEN_CONCRETE},
                {Blocks.WARPED_WART_BLOCK, Blocks.LIME_CONCRETE},
                {Blocks.ORANGE_TERRACOTTA, Blocks.BLACKSTONE},
                {Blocks.PACKED_ICE, Blocks.SNOW_BLOCK}};
        for (int x = origin.getX(); x < origin.getX() + 16; x++) {
            for (int z = origin.getZ(); z < origin.getZ() + 16; z++) {
                for (int i = 0; i < PLANETS.length; i++) {
                    int dx = x - PLANETS[i][0];
                    int dz = z - PLANETS[i][1];
                    for (int dy = -RADIUS; dy <= RADIUS; dy++) {
                        int d = dx * dx + dy * dy + dz * dz;
                        if (d <= RADIUS * RADIUS && d > (RADIUS - 2) * (RADIUS - 2)) {
                            boolean land = Math.sin(dx * 0.23) + Math.cos(dz * 0.19) + Math.sin(dy * 0.31) > 0.35;
                            level.setBlock(new BlockPos(x, HEIGHT + dy, z), skins[i][land ? 1 : 0].defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
        if (context.random().nextInt(3) == 0) {
            level.setBlock(origin.offset(context.random().nextInt(16), 0, context.random().nextInt(16))
                    .atY(30 + context.random().nextInt(220)), Blocks.SEA_LANTERN.defaultBlockState(), 2);
        }
        return true;
    }
}
