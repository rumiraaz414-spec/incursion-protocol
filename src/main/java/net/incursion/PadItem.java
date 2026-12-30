package net.incursion;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Variance Pad: opens the way to headquarters and home again. The salvage
 * version is built from wreck parts and is the only thing that works in the Hollow.
 */
public class PadItem extends Item {
    private final boolean salvage;

    public PadItem(Properties properties, boolean salvage) {
        super(properties);
        this.salvage = salvage;
    }

    @Override
    public InteractionResult use(Level level, Player user, InteractionHand hand) {
        if (!(level instanceof ServerLevel here) || !(user instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        if (level.dimension().equals(Nexus.HOLLOW) && !salvage && Nexus.rank(player) < 2) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("No signal out here"), true);
            return InteractionResult.SUCCESS;
        }
        if (level.dimension().equals(Nexus.HQ) && player.isShiftKeyDown()) {
            if (Nexus.rank(player) < 1) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "The door to the end of time needs the rank of Field Agent"), true);
            } else {
                Realms.travel(player, Realms.TIMES_END, 0.5, 81, 18.5);
            }
            return InteractionResult.SUCCESS;
        }
        ServerLevel target = level.dimension().equals(Level.OVERWORLD)
                ? here.getServer().getLevel(Nexus.HQ) : here.getServer().overworld();
        if (target != null) {
            player.getCooldowns().addCooldown(player.getItemInHand(hand), 100);
            Earths.send(player, target);
        }
        return InteractionResult.SUCCESS;
    }
}
