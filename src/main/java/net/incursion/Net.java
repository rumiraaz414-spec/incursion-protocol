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

    public record Line(int id, String cause, String who, String where, int age, int state) {}
    public record Branches(java.util.List<Line> lines, int pruned, boolean open) {}
    public record Act(int id, int action) {}
    public record Cine(String title, String subtitle, int color) {}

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
        CH.registerMessage(5, Branches.class, (m, b) -> {
            b.writeCollection(m.lines, (buf, l) -> {
                buf.writeVarInt(l.id);
                buf.writeUtf(l.cause);
                buf.writeUtf(l.who);
                buf.writeUtf(l.where);
                buf.writeVarInt(l.age);
                buf.writeVarInt(l.state);
            });
            b.writeVarInt(m.pruned);
            b.writeBoolean(m.open);
        }, b -> new Branches(b.readList(buf -> new Line(buf.readVarInt(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
                buf.readVarInt(), buf.readVarInt())), b.readVarInt(), b.readBoolean()),
                (m, c) -> client(c, () -> ClientState.branches(m)));
        CH.registerMessage(6, Act.class, (m, b) -> {
            b.writeInt(m.id);
            b.writeInt(m.action);
        }, b -> new Act(b.readInt(), b.readInt()), (m, c) -> {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> {
                if (p != null) Timelines.act(p, m.id, m.action);
            });
            c.get().setPacketHandled(true);
        });
        CH.registerMessage(7, Cine.class, (m, b) -> {
            b.writeUtf(m.title);
            b.writeUtf(m.subtitle);
            b.writeInt(m.color);
        }, b -> new Cine(b.readUtf(), b.readUtf(), b.readInt()), (m, c) -> client(c, () -> ClientState.cinematic(m)));
    }

    private static void client(Supplier<NetworkEvent.Context> context, Runnable work) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> work));
        context.get().setPacketHandled(true);
    }

    public static void to(ServerPlayer player, Object message) {
        if (player instanceof net.minecraftforge.common.util.FakePlayer) return;
        CH.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void toServer(Object message) {
        CH.sendToServer(message);
    }
}
