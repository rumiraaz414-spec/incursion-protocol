package net.incursion;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Every handheld gadget added on top of the core equipment. */
public class Device extends Item {
    public enum Kind {
        CHRONO_DIAL(false, 400, "Slows everything around you"),
        HOLO_MONITOR(false, 10, "Opens the branching timeline display"),
        VARIANT_DETECTOR(false, 100, "Reveals variants and anomalies through walls"),
        BRANCH_PRUNER(false, 100, "Prunes nexus branches within 32 blocks"),
        RIFT_COMPASS(false, 20, "Points to the nearest nexus branch"),
        STASIS_GRENADE(true, 30, "Freezes creatures where they stand"),
        PRUNE_GRENADE(true, 40, "Sends what it catches to the Hollow"),
        GRAVITY_GRENADE(true, 40, "Drags everything into one point"),
        TIME_COLLAR(true, 20, "Use on a creature to lock it in time"),
        LOOP_BAND(false, 40, "Use to mark a moment, use again to return to it"),
        TIMELINE_ANCHOR(false, 100, "Sneak-use to drop an anchor, use to return"),
        DOOR_REMOTE(false, 200, "Calls a door to agency headquarters"),
        PHASE_CLOAK(false, 900, "Phase out of sight for 30 seconds"),
        CHRONO_GRAPPLE(false, 30, "Pulls you to what you look at"),
        BLINK_SHARD(false, 40, "Step eight blocks through space"),
        MED_INJECTOR(true, 40, "Heals you immediately"),
        REWIND_WATCH(false, 600, "Returns you to where and how you were ten seconds ago"),
        SHIELD_EMITTER(false, 600, "Projects a protective field"),
        INCURSION_BEACON(true, 20, "Calls down an incursion"),
        MATTER_DEVICE(true, 20, "With a World Heart in your other hand, forges a Patchwork World"),
        NEXUS_CAPACITOR(true, 100, "Forces a new branch from this moment");

        final boolean consumed;
        final int cooldown;
        final String help;

        Kind(boolean consumed, int cooldown, String help) {
            this.consumed = consumed;
            this.cooldown = cooldown;
            this.help = help;
        }
    }

    public final Kind kind;

    public Device(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal(kind.help).withStyle(ChatFormatting.AQUA));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return kind == Kind.MATTER_DEVICE || kind == Kind.INCURSION_BEACON;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p && level instanceof ServerLevel server) {
            if (activate(server, p, stack, hand)) {
                p.getCooldowns().addCooldown(this, kind.cooldown);
                if (kind.consumed && !p.getAbilities().instabuild) stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (kind != Kind.TIME_COLLAR || !(target instanceof Mob mob) || mob.getMaxHealth() > 150) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        if (!player.level().isClientSide) {
            Effects.freeze(mob, 1200);
            stack.shrink(1);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    private boolean activate(ServerLevel level, ServerPlayer p, ItemStack stack, InteractionHand hand) {
        switch (kind) {
            case CHRONO_DIAL -> {
                for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(16))) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 4));
                }
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                Effects.ring(level, p.position().add(0, 0.2, 0), 8, "chrono_spark");
                Fx.sound(level, p.getX(), p.getY(), p.getZ(), IncursionMod.CHARGE.get(), 1f, 0.6f);
            }
            case HOLO_MONITOR -> Timelines.open(p);
            case VARIANT_DETECTOR -> {
                var found = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(96),
                        e -> e instanceof VariantEntity || e instanceof Beast b && b.kind().variant);
                found.forEach(e -> e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200)));
                say(p, found.size() + " variant signature(s) marked");
            }
            case BRANCH_PRUNER -> {
                int n = Timelines.prune(level, p.blockPosition(), 32, p);
                say(p, n > 0 ? "Pruned " + n + " branch(es)" : "No branch within 32 blocks");
                Effects.ring(level, p.position().add(0, 1, 0), 6, "prune_ember");
            }
            case RIFT_COMPASS -> say(p, Timelines.nearest(p));
            case STASIS_GRENADE, PRUNE_GRENADE, GRAVITY_GRENADE -> GrenadeEntity.lob(level, p, stack.copyWithCount(1), 1.2f);
            case TIME_COLLAR -> {
                say(p, "Use it on a creature");
                return false;
            }
            case LOOP_BAND -> {
                CompoundTag tag = stack.getOrCreateTag();
                if (!tag.contains("mark")) {
                    remember(tag, "mark", p);
                    say(p, "Moment marked");
                } else {
                    boolean done = restore(tag.getCompound("mark"), level, p);
                    tag.remove("mark");
                    return done;
                }
            }
            case TIMELINE_ANCHOR -> {
                CompoundTag tag = stack.getOrCreateTag();
                if (p.isShiftKeyDown()) {
                    remember(tag, "anchor", p);
                    say(p, "Anchor set");
                } else if (tag.contains("anchor")) {
                    return restore(tag.getCompound("anchor"), level, p);
                } else {
                    say(p, "Sneak and use to set an anchor first");
                    return false;
                }
            }
            case DOOR_REMOTE -> {
                PortalEntity portal = IncursionMod.PORTAL.get().create(level);
                if (portal == null) return false;
                Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5);
                portal.moveTo(p.getX() + look.x, p.getY(), p.getZ() + look.z, p.getYRot(), 0);
                portal.destination = level.dimension().equals(Realms.HQ) ? 0 : Realms.DESTINATIONS.indexOf(Realms.HQ);
                level.addFreshEntity(portal);
                Fx.sound(level, p.getX(), p.getY(), p.getZ(), IncursionMod.CHARGE.get(), 1f, 1.4f);
            }
            case PHASE_CLOAK -> {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 600));
                level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(48)).forEach(m -> {
                    if (m.getTarget() == p) m.setTarget(null);
                });
                Effects.burst(level, p.position().add(0, 1, 0), "void_smoke", 60);
            }
            case CHRONO_GRAPPLE -> {
                HitResult hit = look(p, 48);
                if (hit.getType() == HitResult.Type.MISS) {
                    say(p, "Nothing in range");
                    return false;
                }
                Vec3 to = hit.getLocation().subtract(p.getEyePosition());
                p.setDeltaMovement(to.normalize().scale(Math.min(3, 0.6 + to.length() / 12)).add(0, 0.25, 0));
                p.hurtMarked = true;
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80));
                Effects.line(level, p.getEyePosition(), hit.getLocation(), "timeline_thread");
            }
            case BLINK_SHARD -> {
                Vec3 end = look(p, 8).getLocation().subtract(p.getLookAngle().scale(0.6));
                BlockPos at = BlockPos.containing(end);
                if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return false;
                Effects.burst(level, p.position().add(0, 1, 0), "rift_shard", 30);
                p.teleportTo(end.x, end.y, end.z);
                p.fallDistance = 0;
                Effects.burst(level, end.add(0, 1, 0), "rift_shard", 30);
                Fx.sound(level, end.x, end.y, end.z, IncursionMod.JUMP.get(), 0.6f, 1.7f);
            }
            case MED_INJECTOR -> {
                p.heal(12);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            }
            case REWIND_WATCH -> {
                CompoundTag past = Effects.past(p);
                if (past == null) {
                    say(p, "No history yet");
                    return false;
                }
                p.setHealth(Math.max(p.getHealth(), past.getFloat("health")));
                return restore(past, level, p);
            }
            case SHIELD_EMITTER -> {
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 3));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1));
                Effects.ring(level, p.position().add(0, 1, 0), 2, "chrono_spark");
            }
            case INCURSION_BEACON -> {
                if (!IncursionManager.start(level.getServer())) {
                    say(p, "Nothing answers");
                    return false;
                }
                BeamEntity.spawn(level, p.getX(), p.getY(), p.getZ(), BeamEntity.CANNON);
            }
            case MATTER_DEVICE -> {
                ItemStack other = p.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                if (!other.is(IncursionMod.WORLD_HEART.get())) {
                    say(p, "Hold the World Heart in your other hand");
                    return false;
                }
                if (!IncursionManager.patchwork(level.getServer())) {
                    say(p, "It needs two universes in collision, or two already lost");
                    return false;
                }
                if (!p.getAbilities().instabuild) other.shrink(1);
            }
            case NEXUS_CAPACITOR -> {
                if (!Timelines.create(level, p.blockPosition(), "Forced divergence", p)) {
                    say(p, "The timeline resists. Try again shortly");
                    return false;
                }
            }
        }
        return true;
    }

    private static HitResult look(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    }

    private static void remember(CompoundTag tag, String key, ServerPlayer p) {
        tag.put(key, Effects.snapshot(p));
    }

    private static boolean restore(CompoundTag mark, ServerLevel here, ServerPlayer p) {
        ResourceKey<Level> world = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(mark.getString("dim")));
        ServerLevel target = here.getServer().getLevel(world);
        if (target == null) return false;
        Effects.burst(here, p.position().add(0, 1, 0), "chrono_spark", 50);
        p.teleportTo(target, mark.getDouble("x"), mark.getDouble("y"), mark.getDouble("z"), p.getYRot(), p.getXRot());
        p.fallDistance = 0;
        Effects.burst(target, p.position().add(0, 1, 0), "chrono_spark", 50);
        Fx.sound(target, p.getX(), p.getY(), p.getZ(), IncursionMod.JUMP.get(), 0.8f, 0.6f);
        return true;
    }
}
