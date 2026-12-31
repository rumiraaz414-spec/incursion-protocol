package net.incursion;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public final class Arms {
    private Arms() {}

    private static InteractionResultHolder<ItemStack> shoot(Item self, Level level, Player player, InteractionHand hand,
                                                            String ammo, float speed, int cooldown, float pitch) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            GrenadeEntity.lob(server, player, new ItemStack(Content.get(ammo)), speed);
            Fx.sound(server, player.getX(), player.getY(), player.getZ(), IncursionMod.FIRE.get(), 0.4f, pitch);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            player.getCooldowns().addCooldown(self, cooldown);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Fires heavy bolts of woven timeline. */
    public static class Staff extends Item {
        public Staff(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return shoot(this, level, player, hand, "timeline_thread", 2.2f, 20, 1.6f);
        }
    }

    public static class Carbine extends Item {
        public Carbine(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return shoot(this, level, player, hand, "pulse_bolt", 3f, 6, 2f);
        }
    }

    public static class VoidBlade extends SwordItem {
        public VoidBlade(Tier tier, Properties p) {
            super(tier, 5, -2.4f, p);
        }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
            attacker.heal(1);
            if (target.level() instanceof ServerLevel level) {
                Effects.burst(level, target.position().add(0, 1, 0), "void_smoke", 12);
            }
            return super.hurtEnemy(stack, target, attacker);
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.literal("Withers its target and feeds you").withStyle(ChatFormatting.DARK_PURPLE));
        }
    }

    /** The World Heart in hand: godlike, with a long memory between uses. */
    public static class Heart extends Item {
        private static final String[] POWERS = {"Smite", "Stop Time", "Ascend", "Restore a Universe"};

        public Heart(Properties p) {
            super(p);
        }

        @Override
        public boolean isFoil(ItemStack stack) {
            return true;
        }

        @Override
        public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.literal("Sneak-use to change power").withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal("Return it to the statue to save every timeline").withStyle(ChatFormatting.GOLD));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
            int power = stack.getOrCreateTag().getInt("power");
            if (player.isShiftKeyDown()) {
                power = (power + 1) % POWERS.length;
                stack.getOrCreateTag().putInt("power", power);
                player.displayClientMessage(Component.literal("World Heart: " + POWERS[power]), true);
                return InteractionResultHolder.success(stack);
            }
            switch (power) {
                case 0 -> {
                    var hit = player.pick(64, 0, false).getLocation();
                    var bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(server);
                    if (bolt != null) {
                        bolt.moveTo(hit);
                        server.addFreshEntity(bolt);
                    }
                    BeamEntity.spawn(server, hit.x, hit.y, hit.z, BeamEntity.SHOCKWAVE);
                }
                case 1 -> {
                    server.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(32))
                            .forEach(m -> Effects.freeze(m, 200));
                    Effects.ring(server, player.position().add(0, 0.5, 0), 16, "heart_glow");
                }
                case 2 -> {
                    player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 4));
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600));
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 3));
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 3));
                }
                default -> {
                    if (!IncursionManager.restore(server.getServer())) {
                        player.displayClientMessage(Component.literal("Every universe still stands"), true);
                        return InteractionResultHolder.success(stack);
                    }
                }
            }
            Effects.burst(server, player.position().add(0, 1, 0), "heart_glow", 60);
            Fx.sound(server, player.getX(), player.getY(), player.getZ(), IncursionMod.CHARGE.get(), 1.5f, 1.2f);
            player.getCooldowns().addCooldown(this, power == 3 ? 6000 : 200);
            return InteractionResultHolder.success(stack);
        }
    }
}
