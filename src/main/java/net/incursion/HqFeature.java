package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.resources.ResourceLocation;

/**
 * Agency headquarters, one 16x16 module per chunk on four floors, so it goes on
 * as far as you walk and only loads where you are.
 */
public class HqFeature extends Feature<NoneFeatureConfiguration> {
    public static final int BASE_Y = 64;
    private static final int FLOOR_HEIGHT = 7;
    private static final int FLOORS = 4;
    private static final ResourceLocation ARMORY =
            IncursionMod.id("chests/armory");

    public HqFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    private WorldGenLevel level;
    private BlockPos origin;

    private void set(int x, int y, int z, BlockState state) {
        // Every run of bars or panes here goes east to west; join them so there are no gaps.
        if (state.is(Blocks.IRON_BARS) || state.is(Blocks.ORANGE_STAINED_GLASS_PANE)) {
            state = state.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true);
        }
        level.setBlock(new BlockPos(origin.getX() + x, y, origin.getZ() + z), state, 2);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    set(x, y, z, block.defaultBlockState());
                }
            }
        }
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        // Worldgen runs on several threads, so each call works on its own copy.
        HqFeature builder = new HqFeature();
        builder.level = context.level();
        builder.origin = context.origin();
        builder.build(context.random());
        return true;
    }

    private void build(RandomSource random) {
        int cx = origin.getX() >> 4;
        int cz = origin.getZ() >> 4;
        boolean atrium = Math.floorMod(cx, 5) == 2 && Math.floorMod(cz, 5) == 2;
        for (int f = 0; f < FLOORS; f++) {
            int y = BASE_Y + f * FLOOR_HEIGHT;
            shell(y, atrium && f > 0);
            if (atrium) {
                atrium(y, f);
                continue;
            }
            int kind = (cx == 0 && cz == 0 && f == 0) ? 0 : random.nextInt(12);
            switch (kind) {
                case 0 -> cells(y);
                case 1 -> offices(y, random);
                case 2 -> archive(y, random);
                case 3 -> monitors(y);
                case 4 -> armory(y, random);
                case 5 -> doorChamber(y);
                case 6 -> checkpoint(y);
                case 7 -> interrogation(y);
                case 8 -> maintenance(y, random);
                case 9 -> control(y);
                case 10 -> transit(y);
                default -> lounge(y);
            }
        }
        // Cut stairs after every floor exists, or the next floor would cover the opening.
        if (!atrium && Math.floorMod(cx + cz, 3) == 0) {
            for (int f = 0; f < FLOORS - 1; f++) {
                stairs(BASE_Y + f * FLOOR_HEIGHT);
            }
        }
        fill(0, BASE_Y + FLOORS * FLOOR_HEIGHT, 0, 15, BASE_Y + FLOORS * FLOOR_HEIGHT, 15, IncursionMod.HQ_TRIM.get());
    }

    /** Floor, two walls with doorways, corner pillars and ceiling lamps. */
    private void shell(int y, boolean openFloor) {
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                boolean border = x < 2 || z < 2 || x > 13 || z > 13;
                if (!openFloor || border) {
                    set(x, y, z, (border ? IncursionMod.HQ_TRIM.get() : IncursionMod.HQ_FLOOR.get()).defaultBlockState());
                }
            }
        }
        for (int i = 0; i < 16; i++) {
            for (int h = 1; h < FLOOR_HEIGHT; h++) {
                boolean door = i >= 6 && i <= 9 && h <= 4;
                if (!door) {
                    Block wall = h == 1 || h == FLOOR_HEIGHT - 1 ? IncursionMod.HQ_TRIM.get() : IncursionMod.HQ_PANEL.get();
                    set(i, y + h, 0, wall.defaultBlockState());
                    set(0, y + h, i, wall.defaultBlockState());
                }
            }
        }
        for (int[] p : new int[][]{{1, 1}, {1, 14}, {14, 1}, {14, 14}}) {
            fill(p[0], y + 1, p[1], p[0], y + 6, p[1], IncursionMod.HQ_TRIM.get());
            set(p[0], y + 4, p[1], IncursionMod.HQ_LAMP.get().defaultBlockState());
        }
        for (int[] p : new int[][]{{4, 4}, {11, 4}, {4, 11}, {11, 11}, {7, 7}}) {
            set(p[0], y + FLOOR_HEIGHT - 1, p[1], IncursionMod.HQ_LAMP.get().defaultBlockState());
        }
    }

    private void cells(int y) {
        for (int x = 2; x <= 10; x += 4) {
            fill(x, y + 1, 2, x, y + 4, 6, IncursionMod.HQ_PANEL.get());
            fill(x + 1, y + 1, 6, x + 3, y + 3, 6, Blocks.IRON_BARS);
            set(x + 3, y + 1, 2, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
        }
        fill(14, y + 1, 2, 14, y + 4, 6, IncursionMod.HQ_PANEL.get());
        fill(5, y + 1, 10, 10, y + 1, 10, Blocks.DARK_OAK_SLAB);
    }

    private void offices(int y, RandomSource random) {
        for (int x = 3; x <= 11; x += 4) {
            for (int z = 3; z <= 11; z += 4) {
                set(x, y + 1, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                set(x + 1, y + 1, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                set(x, y + 2, z, (random.nextBoolean() ? IncursionMod.MONITOR.get() : Blocks.LANTERN).defaultBlockState());
                set(x, y + 1, z + 1, Blocks.DARK_OAK_SLAB.defaultBlockState());
            }
        }
    }

    private void archive(int y, RandomSource random) {
        for (int x = 3; x <= 12; x += 3) {
            fill(x, y + 1, 3, x, y + 4, 5, Blocks.BOOKSHELF);
            fill(x, y + 1, 10, x, y + 4, 12, Blocks.BOOKSHELF);
            if (random.nextBoolean()) {
                set(x, y + 2, 4, IncursionMod.HQ_LAMP.get().defaultBlockState());
            }
        }
    }

    private void monitors(int y) {
        fill(3, y + 1, 2, 12, y + 1, 2, IncursionMod.HQ_TRIM.get());
        fill(3, y + 2, 2, 12, y + 5, 2, IncursionMod.MONITOR.get());
        for (int x = 3; x <= 12; x += 3) {
            set(x, y + 1, 6, IncursionMod.HQ_TRIM.get().defaultBlockState());
            set(x, y + 2, 6, IncursionMod.MONITOR.get().defaultBlockState());
        }
    }

    private void armory(int y, RandomSource random) {
        fill(3, y + 1, 3, 12, y + 3, 3, Blocks.IRON_BARS);
        fill(7, y + 1, 3, 8, y + 3, 3, Blocks.AIR);
        for (int x = 4; x <= 11; x += 7) {
            BlockPos pos = new BlockPos(origin.getX() + x, y + 1, origin.getZ() + 2);
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 2);
            if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
                chest.setLootTable(ARMORY, random.nextLong());
            }
        }
    }

    /** A ring-shaped portal frame on a raised dais. */
    private void doorChamber(int y) {
        fill(4, y + 1, 5, 11, y + 1, 10, IncursionMod.HQ_TRIM.get());
        for (int x = 5; x <= 10; x++) {
            for (int h = 2; h <= 6; h++) {
                boolean frame = x == 5 || x == 10 || h == 6;
                set(x, y + h, 7, (frame ? IncursionMod.HQ_LAMP.get() : Blocks.ORANGE_STAINED_GLASS_PANE).defaultBlockState());
            }
        }
    }

    private void checkpoint(int y) {
        fill(2, y + 1, 8, 13, y + 4, 8, Blocks.IRON_BARS);
        fill(7, y + 1, 8, 8, y + 3, 8, Blocks.AIR);
        for (int x = 6; x <= 9; x += 3) fill(x, y + 1, 8, x, y + 4, 8, IncursionMod.HQ_TRIM.get());
        set(5, y + 1, 10, IncursionMod.TERMINAL.get().defaultBlockState());
        set(5, y + 5, 8, Blocks.REDSTONE_LAMP.defaultBlockState());
        set(7, y + 1, 8, Content.block("checkpoint_gate").defaultBlockState());
        set(8, y + 1, 8, Content.block("checkpoint_gate").defaultBlockState());
    }

    private void interrogation(int y) {
        fill(4, y + 1, 4, 11, y + 4, 11, IncursionMod.HQ_PANEL.get());
        fill(5, y + 1, 5, 10, y + 4, 10, Blocks.AIR);
        fill(7, y + 1, 4, 8, y + 3, 4, Blocks.AIR);
        fill(4, y + 2, 6, 4, y + 3, 9, Blocks.TINTED_GLASS);
        fill(7, y + 1, 7, 8, y + 1, 7, Blocks.SMOOTH_STONE_SLAB);
        set(7, y + 1, 9, Content.block("interrogation_chair").defaultBlockState());
        set(8, y + 4, 8, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
    }

    private void maintenance(int y, RandomSource random) {
        for (int x = 3; x <= 12; x += 3) {
            fill(x, y + 1, 3, x, y + 5, 3, IncursionMod.PIPE.get());
            fill(x, y + 5, 3, x, y + 5, 12, IncursionMod.PIPE.get());
            set(x, y + 1, 11, (random.nextBoolean() ? Blocks.BARREL : Blocks.BLAST_FURNACE).defaultBlockState());
        }
    }

    private void control(int y) {
        fill(4, y + 1, 7, 11, y + 1, 7, IncursionMod.HQ_TRIM.get());
        for (int x = 4; x <= 11; x += 2) set(x, y + 2, 7, IncursionMod.TERMINAL.get().defaultBlockState());
        fill(4, y + 2, 2, 11, y + 4, 2, IncursionMod.MONITOR.get());
        set(7, y + 1, 10, Content.block("timeline_console").defaultBlockState());
    }

    private void transit(int y) {
        fill(6, y, 2, 9, y, 13, IncursionMod.HQ_TRIM.get());
        set(7, y, 7, IncursionMod.TRANSIT.get().defaultBlockState());
        set(8, y, 8, IncursionMod.TRANSIT.get().defaultBlockState());
    }

    private void lounge(int y) {
        fill(5, y + 1, 5, 10, y + 1, 5, Blocks.DARK_OAK_SLAB);
        fill(5, y + 1, 10, 10, y + 1, 10, Blocks.DARK_OAK_SLAB);
        fill(7, y + 1, 7, 8, y + 1, 8, IncursionMod.HQ_TRIM.get());
        set(7, y + 2, 7, Blocks.LANTERN.defaultBlockState());
    }

    private void atrium(int y, int floor) {
        if (floor > 0) {
            fill(2, y + 1, 2, 13, y + 1, 2, Blocks.IRON_BARS);
            fill(2, y + 1, 13, 13, y + 1, 13, Blocks.IRON_BARS);
        }
        fill(7, y + (floor == 0 ? 1 : 0), 7, 8, y + 6, 8, IncursionMod.HQ_LAMP.get());
    }

    /** A flight along the east side with a matching hole in the floor above. */
    private void stairs(int y) {
        for (int i = 1; i <= FLOOR_HEIGHT; i++) {
            fill(12, y + i, 3 + i, 13, y + i, 3 + i, IncursionMod.HQ_TRIM.get());
            if (i < FLOOR_HEIGHT) {
                fill(12, y + FLOOR_HEIGHT, 3 + i, 13, y + FLOOR_HEIGHT, 3 + i, Blocks.AIR);
            }
        }
    }
}
