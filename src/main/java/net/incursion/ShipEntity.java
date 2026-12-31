package net.incursion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Flyable ship. The pilot looks to steer: W thrust, S brake and reverse, A and D strafe,
 * space rises, sprint descends, sneak leaves. Above height 400 it breaks into space.
 */
public class ShipEntity extends PathfinderMob {
    private static final int SPACE_HEIGHT = 400;
    private Vec3 velocity = Vec3.ZERO;
    /** Bit set sent by the pilot: forward, back, left, right, up, down. */
    public int keys;

    public ShipEntity(EntityType<? extends ShipEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && getFirstPassenger() == null) {
            player.startRiding(this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public net.minecraft.world.entity.LivingEntity getControllingPassenger() {
        return null;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void travel(Vec3 input) {
        // movement is handled in tick()
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (getFirstPassenger() instanceof ServerPlayer pilot) {
            fly(level, pilot);
        } else {
            velocity = velocity.scale(0.8).add(0, onGround() ? 0 : -0.02, 0);
        }
        move(MoverType.SELF, velocity);
    }

    private void fly(ServerLevel level, ServerPlayer pilot) {
        setYRot(pilot.getYRot());
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        double yaw = Math.toRadians(getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 left = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3 thrust = Vec3.ZERO;
        if ((keys & 1) != 0) thrust = thrust.add(forward.scale(0.09));
        if ((keys & 2) != 0) thrust = thrust.add(forward.scale(-0.06));
        if ((keys & 4) != 0) thrust = thrust.add(left.scale(0.05));
        if ((keys & 8) != 0) thrust = thrust.add(left.scale(-0.05));
        if ((keys & 16) != 0) thrust = thrust.add(0, 0.07, 0);
        if ((keys & 32) != 0) thrust = thrust.add(0, -0.07, 0);
        velocity = velocity.scale(0.94).add(thrust);
        pilot.fallDistance = 0;

        if (velocity.lengthSqr() > 0.01) {
            Vec3 tail = position().subtract(forward.scale(2)).add(0, 0.6, 0);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, tail.x, tail.y, tail.z, 12, 0.3, 0.1, 0.3, 0.02);
        }
        if (tickCount % 10 == 0) {
            pilot.displayClientMessage(Component.literal(String.format("SPD %.0f  ALT %d  X %d  Z %d",
                    velocity.length() * 20, getBlockY(), getBlockX(), getBlockZ())), true);
        }
        if (level.dimension().equals(Realms.SPACE)) {
            approachPlanet(level, pilot);
        } else if (getY() > SPACE_HEIGHT) {
            int planet = 0;
            for (int i = 0; i < Realms.EARTHS.size(); i++) {
                if (level.dimension().equals(Realms.EARTHS.get(i))) planet = i + 1;
            }
            int[] p = SpaceFeature.PLANETS[planet];
            relocate(pilot, Realms.SPACE, p[0], 140, p[1] - 70);
        }
    }

    private void approachPlanet(ServerLevel level, ServerPlayer pilot) {
        for (int i = 0; i < SpaceFeature.PLANETS.length; i++) {
            int[] p = SpaceFeature.PLANETS[i];
            if (position().distanceTo(new Vec3(p[0], SpaceFeature.HEIGHT, p[1])) > SpaceFeature.RADIUS + 4) {
                continue;
            }
            ResourceKey<Level> world = i == 0 ? Level.OVERWORLD : Realms.EARTHS.get(i - 1);
            if (i > 0 && IncursionState.get(level.getServer()).isDestroyed(i - 1)) {
                velocity = velocity.scale(-1);
                pilot.displayClientMessage(Component.literal("Only debris remains of that world"), true);
            } else {
                relocate(pilot, world, 0, 340, 0);
            }
            return;
        }
    }

    /** Ships do not cross worlds on their own: rebuild it on the far side and reseat the pilot. */
    private void relocate(ServerPlayer pilot, ResourceKey<Level> world, double x, double y, double z) {
        pilot.stopRiding();
        discard();
        Realms.travel(pilot, world, x, y, z);
        ShipEntity ship = IncursionMod.SHIP.get().create(pilot.level());
        if (ship != null) {
            ship.setPos(x, y, z);
            pilot.level().addFreshEntity(ship);
            pilot.startRiding(ship);
        }
    }
}
