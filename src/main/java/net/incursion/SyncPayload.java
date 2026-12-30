package net.incursion;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: what the sky overlay needs to draw. */
public record SyncPayload(int earth, int ticksLeft, int total, boolean primeLost) implements CustomPacketPayload {
    public static final Type<SyncPayload> TYPE = new Type<>(IncursionMod.id("sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, SyncPayload::earth,
            ByteBufCodecs.INT, SyncPayload::ticksLeft,
            ByteBufCodecs.INT, SyncPayload::total,
            ByteBufCodecs.BOOL, SyncPayload::primeLost,
            SyncPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
