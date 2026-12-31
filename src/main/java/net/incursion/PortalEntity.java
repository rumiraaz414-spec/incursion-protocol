package net.incursion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** A short-lived doorway between worlds. Walk in to travel. */
public class PortalEntity extends Entity {
    public static final int LIFETIME = 200;
    public int destination;

    public PortalEntity(EntityType<? extends PortalEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount > LIFETIME) {
            discard();
            return;
        }
        if (tickCount % 3 == 0) {
            Fx.spawn(level, Fx.dust(0xFFB040, 1.2f), getX(), getY() + 1.4, getZ(), 6, 0.6, 0);
        }
        if (tickCount < 15) return;
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().deflate(0.2))) {
            Realms.send(p, Realms.DESTINATIONS.get(destination));
        }
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) { destination = tag.getInt("destination"); tickCount = tag.getInt("age"); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { tag.putInt("destination", destination); tag.putInt("age", tickCount); }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
