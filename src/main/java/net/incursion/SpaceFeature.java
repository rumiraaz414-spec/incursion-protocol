package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Space: open void with a few beacons. The planets themselves are drawn by the sky renderer. */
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
        if (context.random().nextInt(3) == 0) {
            level.setBlock(origin.offset(context.random().nextInt(16), 0, context.random().nextInt(16))
                    .atY(30 + context.random().nextInt(220)), Blocks.SEA_LANTERN.defaultBlockState(), 2);
        }
        return true;
    }
}
