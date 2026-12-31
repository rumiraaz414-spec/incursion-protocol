package net.incursion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/** A purely visual effect: cannon beam, shockwave ring or reset pulse. */
public class BeamEntity extends Entity {
    public static final int CANNON = 0, SHOCKWAVE = 1, RESET = 2;
    public static final int LIFETIME = 80;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(BeamEntity.class, EntityDataSerializers.INT);

    public BeamEntity(EntityType<? extends BeamEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    public static void spawn(ServerLevel level, double x, double y, double z, int kind) {
        BeamEntity beam = IncursionMod.BEAM.get().create(level);
        if (beam != null) {
            beam.setPos(x, y, z);
            beam.entityData.set(KIND, kind);
            level.addFreshEntity(beam);
        }
    }

    public int kind() {
        return entityData.get(KIND);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount > LIFETIME) discard();
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(64, 256, 64); }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 512 * 512; }
    @Override protected void defineSynchedData() { entityData.define(KIND, 0); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
