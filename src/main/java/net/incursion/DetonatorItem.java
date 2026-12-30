package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Right-click a bomb to link it, then right-click the air from anywhere to set it off. */
public class DetonatorItem extends Item {
    public DetonatorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(IncursionMod.BOMB)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            context.getItemInHand().set(IncursionMod.LINK, GlobalPos.of(level.dimension(), pos.immutable()));
            level.setBlock(pos, state.setValue(BombBlock.ARMED, true), 3);
            if (level instanceof ServerLevel server) {
                Fx.sound(server, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.CHARGE_SOUND, 1f, 1.6f);
            }
            say(context.getPlayer(), "Bomb linked and armed");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel here)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        GlobalPos link = stack.get(IncursionMod.LINK);
        if (link == null) {
            say(player, "Link a bomb first");
            return InteractionResult.SUCCESS;
        }
        IncursionState s = IncursionState.get(here.getServer());
        if (s.earth < 0 || !link.dimension().equals(Earths.ALL.get(s.earth).key())) {
            say(player, "The bomb must be on the incoming Earth");
            return InteractionResult.SUCCESS;
        }
        ServerLevel target = here.getServer().getLevel(link.dimension());
        BlockPos pos = link.pos();
        if (target == null || !target.getBlockState(pos).is(IncursionMod.BOMB)) {
            stack.remove(IncursionMod.LINK);
            say(player, "Signal lost: the bomb is gone");
            return InteractionResult.SUCCESS;
        }
        target.removeBlock(pos, false);
        target.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12f, Level.ExplosionInteraction.TNT);
        Fx.cataclysm(target, pos.getX(), pos.getY(), pos.getZ());
        stack.remove(IncursionMod.LINK);
        IncursionManager.annihilate(here.getServer());
        return InteractionResult.SUCCESS;
    }

    private static void say(Player player, String text) {
        if (player != null) {
            player.displayClientMessage(Component.literal(text), true);
        }
    }
}
