package net.incursion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.Comparator;

/** Smaller tools: ship kit, chrono dial, officer badge, reset charge and scanner. */
public final class Gadgets {
    private Gadgets() {}

    private static void say(Player player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    public static class ShipKit extends Item {
        public ShipKit(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (context.getLevel() instanceof ServerLevel level) {
                ShipEntity ship = IncursionMod.SHIP.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
                if (ship != null) {
                    var pos = context.getClickedPos();
                    ship.setPos(pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
                    level.addFreshEntity(ship);
                    context.getItemInHand().consume(1, context.getPlayer());
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** To the age of giants and back. */
    public static class ChronoDial extends Item {
        public ChronoDial(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player user, InteractionHand hand) {
            if (user instanceof ServerPlayer player) {
                if (level.dimension().equals(Nexus.HOLLOW)) {
                    say(player, "Time does not move here");
                    return InteractionResult.SUCCESS;
                }
                boolean past = level.dimension().equals(Realms.PRIMORDIAL);
                player.getCooldowns().addCooldown(player.getItemInHand(hand), 200);
                if (past) {
                    Earths.send(player, player.level().getServer().overworld());
                } else {
                    Realms.travel(player, Realms.PRIMORDIAL, player.getX(), 180, player.getZ());
                    player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.SLOW_FALLING, 600));
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Enlist, then hand in variant tokens held in the other hand to rise in rank. */
    public static class Badge extends Item {
        public Badge(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player user, InteractionHand hand) {
            if (user instanceof ServerPlayer player) {
                ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND
                        ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                boolean report = other.is(IncursionMod.VARIANT_TOKEN);
                if (report) other.consume(1, player);
                say(player, Nexus.serve(player, report));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Erases every ordinary creature close by. */
    public static class ResetCharge extends Item {
        public ResetCharge(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12),
                        e -> !(e instanceof Player) && !(e instanceof KeeperEntity) && !(e instanceof ShipEntity)
                                && !(e instanceof MawEntity) && e.getMaxHealth() <= 100)) {
                    e.discard();
                }
                for (int r = 2; r <= 12; r += 2) {
                    for (int i = 0; i < 40; i++) {
                        double a = i * Math.PI / 20;
                        server.sendParticles(new DustParticleOptions(0xFF9A1F, 2f), player.getX() + Math.cos(a) * r,
                                player.getY() + 0.5, player.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
                    }
                }
                Fx.sound(server, player.getX(), player.getY(), player.getZ(), IncursionMod.CHARGE_SOUND, 2f, 0.5f);
                player.getItemInHand(hand).consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static class Scanner extends Item {
        public Scanner(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                IncursionState s = IncursionState.get(server.getServer());
                String threat = s.earth < 0 ? "No incursion"
                        : Earths.ALL.get(s.earth).title() + " in " + IncursionManager.clock(s.ticksLeft);
                String found = server.getEntitiesOfClass(VariantEntity.class, player.getBoundingBox().inflate(96)).stream()
                        .min(Comparator.comparingDouble(player::distanceToSqr))
                        .map(v -> "variant " + (int) player.distanceTo(v) + "m at " + v.getBlockX() + " " + v.getBlockZ())
                        .orElse("no variants near");
                say(player, threat + " | " + found);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
