package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** World Cannon: load four Antimatter Cells, then fire during the window. */
public class CannonBlock extends Block {
    public static final int FULL = 4;
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, FULL);

    public CannonBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHARGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGE);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        int charge = state.getValue(CHARGE);
        if (!stack.is(IncursionMod.ANTIMATTER_CELL) || charge >= FULL) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server) {
            server.setBlock(pos, state.setValue(CHARGE, charge + 1), Block.UPDATE_ALL);
            stack.consume(1, player);
            Fx.sound(server, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.CHARGE_SOUND, 2f, 0.7f + charge * 0.2f);
            player.displayClientMessage(Component.literal("Cannon charge " + (charge + 1) + "/" + FULL), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        IncursionState s = IncursionState.get(server.getServer());
        String problem = null;
        if (!level.dimension().equals(Level.OVERWORLD)) {
            problem = "World Cannons only work on Earth Prime";
        } else if (state.getValue(CHARGE) < FULL) {
            problem = "Needs " + (FULL - state.getValue(CHARGE)) + " more Antimatter Cells";
        } else if (!server.canSeeSky(pos.above())) {
            problem = "The barrel needs open sky";
        } else if (s.earth < 0) {
            problem = "No incursion to repel";
        } else if (!IncursionManager.cannonReady(s)) {
            problem = "Too far to hit. Wait for the cannon window";
        }
        if (problem != null) {
            player.displayClientMessage(Component.literal(problem), true);
            return InteractionResult.SUCCESS;
        }
        server.setBlock(pos, state.setValue(CHARGE, 0), Block.UPDATE_ALL);
        Fx.beam(server, pos);
        Fx.sound(server, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.FIRE_SOUND, 8f, 1f);
        IncursionManager.repel(server.getServer());
        return InteractionResult.SUCCESS;
    }
}
