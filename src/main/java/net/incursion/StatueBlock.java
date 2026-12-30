package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** What is left of the Keeper. The World Heart wakes him and restores everything. */
public class StatueBlock extends Block {
    public StatueBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(IncursionMod.WORLD_HEART)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level instanceof ServerLevel server) {
            stack.consume(1, player);
            server.removeBlock(pos, false);
            KeeperEntity keeper = IncursionMod.KEEPER.create(server, EntitySpawnReason.EVENT);
            if (keeper != null) {
                keeper.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                server.addFreshEntity(keeper);
            }
            IncursionState s = IncursionState.get(server.getServer());
            s.heartless = false;
            IncursionManager.reset(server.getServer());
            Fx.cataclysm(server, pos.getX(), pos.getY(), pos.getZ());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("The Keeper wakes. Every timeline is restored, and he trusts you."), false);
        }
        return InteractionResult.SUCCESS;
    }
}
