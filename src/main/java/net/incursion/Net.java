package net.incursion;

import net.incursion.client.ClientState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class Net {
    private static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(IncursionMod.id("main"), () -> "1", "1"::equals, "1"::equals);

    public record Sync(int earth, int ticksLeft, int total, boolean primeLost) {}
    public record Flash(int color) {}
    public record OpenPad(int allowed) {}
    public record Travel(int destination) {}
    public record ShipKeys(int keys) {}

    private Net() {}

    public static void register() {
        CH.registerMessage(0, Sync.class, (m, b) -> {
            b.writeInt(m.earth);
            b.writeInt(m.ticksLeft);
            b.writeInt(m.total);
            b.writeBoolean(m.primeLost);
        }, b -> new Sync(b.readInt(), b.readInt(), b.readInt(), b.readBoolean()),
                (m, c) -> client(c, () -> ClientState.sync(m)));
        CH.registerMessage(1, Flash.class, (m, b) -> b.writeInt(m.color), b -> new Flash(b.readInt()),
                (m, c) -> client(c, () -> ClientState.flash(m.color)));
        CH.registerMessage(2, OpenPad.class, (m, b) -> b.writeInt(m.allowed), b -> new OpenPad(b.readInt()),
                (m, c) -> client(c, () -> ClientState.openPad(m.allowed)));
        CH.registerMessage(3, Travel.class, (m, b) -> b.writeInt(m.destination), b -> new Travel(b.readInt()), (m, c) -> {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> {
                if (p != null) Gadgets.TemPad.open(p, m.destination);
            });
            c.get().setPacketHandled(true);
        });
        CH.registerMessage(4, ShipKeys.class, (m, b) -> b.writeInt(m.keys), b -> new ShipKeys(b.readInt()), (m, c) -> {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> {
                if (p != null && p.getVehicle() instanceof ShipEntity ship) ship.keys = m.keys;
            });
            c.get().setPacketHandled(true);
        });
    }

    private static void client(Supplier<NetworkEvent.Context> context, Runnable work) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> work));
        context.get().setPacketHandled(true);
    }

    public static void to(ServerPlayer player, Object message) {
        CH.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void toServer(Object message) {
        CH.sendToServer(message);
    }
}
