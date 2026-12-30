package net.incursion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Rift Jumper: sneak to pick an Earth, use to jump there, use again to come home. */
public class JumperItem extends Item {
    public JumperItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player user, InteractionHand hand) {
        if (!(level instanceof ServerLevel here) || !(user instanceof ServerPlayer player)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (level.dimension().equals(Nexus.HOLLOW)) {
            player.displayClientMessage(Component.literal("No signal out here"), true);
            return InteractionResult.SUCCESS;
        }
        int selected = Math.floorMod(stack.getOrDefault(IncursionMod.TARGET, 0), Earths.ALL.size());
        IncursionState s = IncursionState.get(here.getServer());
        if (player.isShiftKeyDown()) {
            selected = (selected + 1) % Earths.ALL.size();
            stack.set(IncursionMod.TARGET, selected);
            Earths.Earth e = Earths.ALL.get(selected);
            String note = s.destroyed.contains(e.id()) ? " (destroyed)" : s.earth == selected ? " (INCOMING)" : "";
            player.displayClientMessage(Component.literal("Destination: " + e.title() + note), true);
            return InteractionResult.SUCCESS;
        }
        ServerLevel target;
        if (!level.dimension().equals(Level.OVERWORLD)) {
            target = here.getServer().overworld();
        } else {
            Earths.Earth e = Earths.ALL.get(selected);
            if (s.destroyed.contains(e.id())) {
                player.displayClientMessage(Component.literal(e.title() + " no longer exists"), true);
                return InteractionResult.SUCCESS;
            }
            target = here.getServer().getLevel(e.key());
        }
        if (target != null) {
            player.getCooldowns().addCooldown(stack, 100);
            Earths.send(player, target);
        }
        return InteractionResult.SUCCESS;
    }
}
