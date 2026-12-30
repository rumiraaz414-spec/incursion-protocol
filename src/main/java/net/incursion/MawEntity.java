package net.incursion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Null Maw: a living storm that drifts through the Hollow and swallows what it finds. */
public class MawEntity extends Monster {
    private static final DustParticleOptions SMOKE = new DustParticleOptions(0x6A1FB0, 4f);
    private static final DustParticleOptions SPARK = new DustParticleOptions(0xE08CFF, 1.5f);

    public MawEntity(EntityType<? extends MawEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 400)
                .add(Attributes.ATTACK_DAMAGE, 8)
                .add(Attributes.FOLLOW_RANGE, 64)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Player prey = level.getNearestPlayer(getX(), getY(), getZ(), 64,
                e -> e instanceof Player p && !p.isCreative() && !p.isSpectator());
        Vec3 motion = Vec3.ZERO;
        if (prey != null) {
            Vec3 to = prey.position().subtract(position().add(0, 2, 0));
            motion = to.normalize().scale(0.13);
            setYRot((float) (Math.atan2(-to.x, to.z) * 180 / Math.PI));
            yBodyRot = getYRot();
            if (to.length() < 4 && prey.isSprinting() && prey instanceof net.minecraft.server.level.ServerPlayer runner) {
                // charge straight into it and you come out the other side
                Realms.travel(runner, Realms.TIMES_END, 0.5, 81, 18.5);
                return;
            }
            if (to.length() < 5 && tickCount % 20 == 0) {
                prey.hurtServer(level, level.damageSources().mobAttack(this), 8f);
                prey.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80));
            }
            if (tickCount % 120 == 0) {
                Fx.sound(level, getX(), getY(), getZ(), IncursionMod.RUMBLE_SOUND, 3f, 0.6f);
            }
        }
        setDeltaMovement(motion);
        move(MoverType.SELF, motion);
        if (Config.particles && tickCount % 3 == 0) {
            level.sendParticles(SMOKE, getX(), getY() + 2, getZ(), 14, 2.2, 1.6, 2.2, 0);
            level.sendParticles(SPARK, getX(), getY() + 2, getZ(), 6, 3, 2, 3, 0);
        }
    }
}
