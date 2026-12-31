package net.incursion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One class, many creatures: BeastKind decides the body and behaviour. */
public class Beast extends Monster {
    private ServerBossEvent bar;

    public Beast(EntityType<? extends Beast> type, Level level) {
        super(type, level);
        if (kind().flies) setNoGravity(true);
        if (kind().boss) {
            setPersistenceRequired();
            bar = new ServerBossEvent(type.getDescription(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        }
    }

    public BeastKind kind() {
        for (var e : Content.BEASTS.entrySet()) {
            if (e.getValue().get() == getType()) return e.getKey();
        }
        return BeastKind.HUNTER;
    }

    public static AttributeSupplier.Builder attributes(BeastKind k) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, k.health)
                .add(Attributes.MOVEMENT_SPEED, k.speed)
                .add(Attributes.ATTACK_DAMAGE, k.damage)
                .add(Attributes.ARMOR, k.armor)
                .add(Attributes.KNOCKBACK_RESISTANCE, k.health > 100 ? 0.8 : 0)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        BeastKind k = kind();
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10f));
        if (!k.flies) goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        if (k.passive) {
            goalSelector.addGoal(3, new PanicGoal(this, 1.2));
            return;
        }
        if (!k.flies) goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Agency staff only hunt people with an open nexus record.
        boolean agency = k == BeastKind.HUNTER || k == BeastKind.ENFORCER || k == BeastKind.JUDGE
                || k == BeastKind.SURVEILLANCE_DRONE || k == BeastKind.TEMPORAL_HOUND;
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> !agency || target instanceof ServerPlayer p && Nexus.isWanted(p)));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !kind().passive && !kind().boss;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return !kind().passive;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return !kind().flies && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) return;
        BeastKind k = kind();
        LivingEntity target = getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (bar != null) {
            bar.setProgress(getHealth() / getMaxHealth());
        }
        if (isNoAi()) return;
        if (k.flies) fly(target);
        if (target != null) {
            double d = distanceTo(target);
            if (k.ranged && tickCount % (k.boss ? 30 : 50) == 0 && d > 3 && hasLineOfSight(target)) shoot(level, target);
            if (k.blinks && tickCount % 90 == 0 && d > 5) blink(level, target);
            if (k == BeastKind.CHRONO_GOLEM || k == BeastKind.CITADEL_WARDEN) {
                if (tickCount % 140 == 0 && d < 9) slam(level);
            }
            if (k == BeastKind.CITADEL_WARDEN && getHealth() < getMaxHealth() / 2 && tickCount % 300 == 0) {
                Content.BEASTS.get(BeastKind.SURVEILLANCE_DRONE).get().spawn(level, blockPosition().above(3), MobSpawnType.MOB_SUMMONED);
            }
        }
        if (tickCount % 6 == 0) {
            String particle = switch (k) {
                case VOID_WRAITH, REVENANT -> "void_smoke";
                case ANOMALY, RIFT_STALKER -> "rift_shard";
                case JUDGE, CITADEL_WARDEN -> "heart_glow";
                case CHRONO_GOLEM, TEMPORAL_HOUND -> "chrono_spark";
                default -> null;
            };
            if (particle != null) {
                level.sendParticles(Content.particle(particle), getX(), getY() + getBbHeight() * 0.5, getZ(), 2,
                        getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.01);
            }
        }
    }

    private void fly(LivingEntity target) {
        Vec3 goal = target != null
                ? target.position().add(0, kind().ranged ? 4 : 1, 0)
                : position().add(Math.sin((tickCount + getId() * 20) * 0.02) * 4, Math.sin(tickCount * 0.05), Math.cos(tickCount * 0.023) * 4);
        Vec3 to = goal.subtract(position());
        double keep = kind().ranged && target != null ? 5 : 0.3;
        Vec3 push = to.length() > keep ? to.normalize().scale(kind().speed * 0.12) : Vec3.ZERO;
        setDeltaMovement(getDeltaMovement().scale(0.9).add(push));
        if (target != null) {
            getLookControl().setLookAt(target);
            setYRot((float) (Math.atan2(-to.x, to.z) * 180 / Math.PI));
            yBodyRot = getYRot();
            if (!kind().ranged && distanceTo(target) < 2 && tickCount % 20 == 0) doHurtTarget(target);
        }
        move(MoverType.SELF, Vec3.ZERO);
    }

    private void shoot(ServerLevel level, LivingEntity target) {
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(position().add(0, getEyeHeight(), 0));
        GrenadeEntity bolt = Content.THROWN.get().create(level);
        if (bolt == null) return;
        bolt.setOwner(this);
        bolt.setItem(new ItemStack(Content.get("pulse_bolt")));
        bolt.setPos(getX(), getEyeY() - 0.1, getZ());
        bolt.shoot(to.x, to.y, to.z, 1.4f, 3f);
        level.addFreshEntity(bolt);
        Fx.sound(level, getX(), getY(), getZ(), IncursionMod.FIRE.get(), 0.3f, 1.9f);
    }

    private void blink(ServerLevel level, LivingEntity target) {
        double x = target.getX() + random.nextInt(7) - 3;
        double z = target.getZ() + random.nextInt(7) - 3;
        Effects.burst(level, position().add(0, 1, 0), "rift_shard", 24);
        if (randomTeleport(x, target.getY(), z, false)) {
            Effects.burst(level, position().add(0, 1, 0), "rift_shard", 24);
            Fx.sound(level, x, getY(), z, IncursionMod.JUMP.get(), 0.6f, 1.5f);
        }
    }

    private void slam(ServerLevel level) {
        Effects.ring(level, position().add(0, 0.2, 0), 3, "chrono_spark");
        Effects.ring(level, position().add(0, 0.2, 0), 6, "chrono_spark");
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6), e -> e != this)) {
            Vec3 away = e.position().subtract(position()).normalize();
            e.hurt(damageSources().mobAttack(this), (float) kind().damage * 0.6f);
            e.setDeltaMovement(away.x, 0.8, away.z);
            e.hurtMarked = true;
        }
        Fx.sound(level, getX(), getY(), getZ(), IncursionMod.RUMBLE.get(), 2f, 1.3f);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (bar != null) bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bar != null) bar.removePlayer(player);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (kind() != BeastKind.CLERK) return super.mobInteract(player, hand);
        ItemStack stack = player.getItemInHand(hand);
        if (!level().isClientSide) {
            if (stack.is(Content.get("agent_insignia"))) {
                stack.shrink(1);
                String[] stock = {"temporal_circuit", "flux_coil", "med_injector", "ration_pack", "stabilizer_core", "rewind_watch"};
                spawnAtLocation(new ItemStack(Content.get(stock[random.nextInt(stock.length)])));
                Effects.burst((ServerLevel) level(), position().add(0, 2, 0), "chrono_spark", 20);
            } else {
                player.displayClientMessage(Component.literal("\"Insignias for requisitions. Forms in triplicate.\""), true);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
