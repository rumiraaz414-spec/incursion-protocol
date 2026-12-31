package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Comparator;
import java.util.Set;

/** All the handheld equipment. */
public final class Gadgets {
    private Gadgets() {}

    private static void say(Player p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    private static InteractionResultHolder<ItemStack> done(Player p, InteractionHand hand) {
        return InteractionResultHolder.success(p.getItemInHand(hand));
    }

    public enum Uniform implements ArmorMaterial {
        INSTANCE;

        public int getDurabilityForType(ArmorItem.Type type) { return 320; }
        public int getDefenseForType(ArmorItem.Type type) {
            return type == ArmorItem.Type.CHESTPLATE ? 7 : type == ArmorItem.Type.LEGGINGS ? 5 : 2;
        }
        public int getEnchantmentValue() { return 15; }
        public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
        public Ingredient getRepairIngredient() { return Ingredient.of(IncursionMod.EMBER_IRON.get()); }
        public String getName() { return "incursion:variance"; }
        public float getToughness() { return 1f; }
        public float getKnockbackResistance() { return 0.05f; }
    }

    public static class Detonator extends Item {
        public Detonator(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            if (!state.is(IncursionMod.BOMB.get())) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) {
                CompoundTag tag = context.getItemInHand().getOrCreateTag();
                tag.putLong("bomb", pos.asLong());
                tag.putString("world", level.dimension().location().toString());
                level.setBlock(pos, state.setValue(Machines.Bomb.ARMED, true), 3);
                Fx.sound(server, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.CHARGE.get(), 1f, 1.6f);
                if (context.getPlayer() != null) say(context.getPlayer(), "Bomb linked and armed");
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (!(level instanceof ServerLevel here)) return done(player, hand);
            CompoundTag tag = player.getItemInHand(hand).getOrCreateTag();
            IncursionState s = IncursionState.get(here.getServer());
            if (!tag.contains("world")) {
                say(player, "Link a bomb first");
            } else if (s.earth < 0 || !tag.getString("world").equals(Realms.EARTHS.get(s.earth).location().toString())) {
                say(player, "The bomb must be on the incoming Earth");
            } else {
                ServerLevel target = here.getServer().getLevel(Realms.EARTHS.get(s.earth));
                BlockPos pos = BlockPos.of(tag.getLong("bomb"));
                if (target != null && target.getBlockState(pos).is(IncursionMod.BOMB.get())) {
                    target.removeBlock(pos, false);
                    target.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12f, Level.ExplosionInteraction.TNT);
                    Fx.cataclysm(target, pos.getX(), pos.getY(), pos.getZ());
                    IncursionManager.annihilate(here.getServer());
                } else {
                    say(player, "Signal lost: the bomb is gone");
                }
                tag.remove("world");
            }
            return done(player, hand);
        }
    }

    /** Opens the hologram screen; choosing a destination tears open a time portal. */
    public static class TemPad extends Item {
        private final boolean salvage;

        public TemPad(Properties p, boolean salvage) {
            super(p);
            this.salvage = salvage;
        }

        private static int allowed(ServerPlayer p, boolean salvage) {
            if (p.level().dimension().equals(Realms.HOLLOW) && !salvage && Nexus.rank(p) < 2) return 0;
            IncursionState s = IncursionState.get(p.server);
            int mask = 0;
            for (int i = 0; i < Realms.DESTINATIONS.size(); i++) {
                boolean ok = !Realms.DESTINATIONS.get(i).equals(p.level().dimension());
                if (i >= 1 && i <= 3) ok &= !s.isDestroyed(i - 1);
                if (Realms.DESTINATIONS.get(i).equals(Realms.TIMES_END)) ok &= p.isCreative() || Nexus.rank(p) >= 1;
                if (ok) mask |= 1 << i;
            }
            return mask;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) {
                int mask = allowed(p, salvage);
                if (mask == 0) say(p, "No signal out here");
                else Net.to(p, new Net.OpenPad(mask));
            }
            return done(player, hand);
        }

        /** Server side check of the choice made on screen. */
        public static void open(ServerPlayer p, int destination) {
            boolean main = p.getMainHandItem().getItem() instanceof TemPad;
            Item held = (main ? p.getMainHandItem() : p.getOffhandItem()).getItem();
            if (!(held instanceof TemPad pad) || destination < 0 || destination >= Realms.DESTINATIONS.size()
                    || (allowed(p, pad.salvage) & 1 << destination) == 0 || p.getCooldowns().isOnCooldown(pad)) return;
            p.getCooldowns().addCooldown(pad, 100);
            PortalEntity portal = IncursionMod.PORTAL.get().create(p.serverLevel());
            if (portal != null) {
                var look = p.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5);
                portal.moveTo(p.getX() + look.x, p.getY(), p.getZ() + look.z, p.getYRot(), 0);
                portal.destination = destination;
                p.serverLevel().addFreshEntity(portal);
                Fx.sound(p.serverLevel(), p.getX(), p.getY(), p.getZ(), IncursionMod.CHARGE.get(), 1f, 1.4f);
            }
        }
    }

    /** Pruned things are not destroyed: they end up in the Hollow. */
    public static class Baton extends Item {
        public Baton(Properties p) {
            super(p);
        }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (!(target.level() instanceof ServerLevel level) || target.getMaxHealth() > 100) return true;
            ServerLevel hollow = level.getServer().getLevel(Realms.HOLLOW);
            if (hollow == null || level == hollow) return true;
            Fx.spawn(level, Fx.dust(0xFF9A1F, 1.6f), target.getX(), target.getY() + 1, target.getZ(), 120, 0.4, 0);
            Fx.sound(level, target.getX(), target.getY(), target.getZ(), IncursionMod.JUMP.get(), 1f, 1.8f);
            hollow.getChunk(target.getBlockX() >> 4, target.getBlockZ() >> 4);
            double y = hollow.getHeight(Heightmap.Types.MOTION_BLOCKING, target.getBlockX(), target.getBlockZ()) + 1;
            if (target instanceof ServerPlayer p) {
                Realms.travel(p, Realms.HOLLOW, p.getX(), y, p.getZ());
            } else {
                target.teleportTo(hollow, target.getX(), y, target.getZ(), Set.of(), target.getYRot(), 0);
            }
            stack.hurtAndBreak(1, attacker, a -> a.broadcastBreakEvent(InteractionHand.MAIN_HAND));
            return true;
        }
    }

    public static class ShipKit extends Item {
        public ShipKit(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            if (context.getLevel() instanceof ServerLevel level) {
                ShipEntity ship = IncursionMod.SHIP.get().create(level);
                if (ship != null) {
                    BlockPos pos = context.getClickedPos();
                    ship.setPos(pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
                    level.addFreshEntity(ship);
                    context.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static class Badge extends Item {
        public Badge(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer p) {
                ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                boolean report = other.is(IncursionMod.VARIANT_TOKEN.get());
                if (report) other.shrink(1);
                say(p, Nexus.serve(p, report));
            }
            return done(player, hand);
        }
    }

    public static class ResetCharge extends Item {
        public ResetCharge(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12),
                        e -> !(e instanceof Player) && e.getMaxHealth() <= 40)) {
                    e.discard();
                }
                BeamEntity.spawn(server, player.getX(), player.getY() + 0.5, player.getZ(), BeamEntity.RESET);
                Fx.sound(server, player.getX(), player.getY(), player.getZ(), IncursionMod.CHARGE.get(), 2f, 0.5f);
                player.getItemInHand(hand).shrink(1);
            }
            return done(player, hand);
        }
    }

    public static class Scanner extends Item {
        public Scanner(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                String found = server.getEntitiesOfClass(VariantEntity.class, player.getBoundingBox().inflate(96)).stream()
                        .min(Comparator.comparingDouble(player::distanceToSqr))
                        .map(v -> "variant " + (int) player.distanceTo(v) + "m at " + v.getBlockX() + " " + v.getBlockZ())
                        .orElse("no variants near");
                say(player, IncursionManager.status(server.getServer()) + " | " + found);
            }
            return done(player, hand);
        }
    }
}
