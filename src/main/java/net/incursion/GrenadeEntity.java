package net.incursion;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Grenades and energy bolts: the carried item decides what happens on impact. */
public class GrenadeEntity extends ThrowableItemProjectile {
    private int fuse = -1;

    public GrenadeEntity(EntityType<? extends GrenadeEntity> type, Level level) {
        super(type, level);
    }

    public static void lob(ServerLevel level, LivingEntity owner, ItemStack stack, float speed) {
        GrenadeEntity e = Content.THROWN.get().create(level);
        if (e == null) return;
        e.setOwner(owner);
        e.setItem(stack);
        e.setPos(owner.getX(), owner.getEyeY() - 0.15, owner.getZ());
        e.shootFromRotation(owner, owner.getXRot(), owner.getYRot(), 0, speed, 0.5f);
        level.addFreshEntity(e);
    }

    @Override
    protected Item getDefaultItem() {
        return Content.get("pulse_bolt");
    }

    private boolean bolt() {
        return getItem().is(Content.get("pulse_bolt")) || getItem().is(Content.get("timeline_thread"));
    }

    @Override
    protected float getGravity() {
        return bolt() ? 0.002f : 0.035f;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (bolt()) {
            level.sendParticles(Content.particle(getItem().is(Content.get("pulse_bolt")) ? "chrono_spark" : "timeline_thread"),
                    getX(), getY(), getZ(), 3, 0.05, 0.05, 0.05, 0);
            if (tickCount > 60) discard();
        } else if (fuse >= 0) {
            setDeltaMovement(Vec3.ZERO);
            pull(level);
            if (--fuse < 0) discard();
        }
    }

    private void pull(ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(9), x -> x != getOwner())) {
            Vec3 to = position().subtract(e.position());
            e.setDeltaMovement(e.getDeltaMovement().scale(0.6).add(to.normalize().scale(0.22)));
            e.hurtMarked = true;
        }
        Effects.ring(level, position(), 0.5 + fuse % 20 / 4.0, "void_smoke");
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level) || fuse >= 0) return;
        ItemStack item = getItem();
        LivingEntity owner = getOwner() instanceof LivingEntity l ? l : null;
        if (bolt()) {
            if (hit instanceof EntityHitResult e && e.getEntity() != owner) {
                float damage = item.is(Content.get("pulse_bolt")) ? 8 : 12;
                e.getEntity().hurt(damageSources().thrown(this, owner), damage);
            }
            Effects.burst(level, position(), "chrono_spark", 16);
            discard();
        } else if (item.is(Content.get("gravity_grenade"))) {
            fuse = 60;
            setNoGravity(true);
            setDeltaMovement(Vec3.ZERO);
            Fx.sound(level, getX(), getY(), getZ(), IncursionMod.RUMBLE.get(), 1f, 1.8f);
        } else {
            boolean prune = item.is(Content.get("prune_grenade"));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5), x -> x != owner)) {
                if (prune) Effects.prune(e);
                else if (e instanceof Mob mob) Effects.freeze(mob, 160);
            }
            Effects.ring(level, position(), 5, prune ? "prune_ember" : "chrono_spark");
            Effects.burst(level, position(), prune ? "prune_ember" : "chrono_spark", 80);
            Fx.sound(level, getX(), getY(), getZ(), IncursionMod.CHARGE.get(), 1.5f, prune ? 1.7f : 0.8f);
            discard();
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
