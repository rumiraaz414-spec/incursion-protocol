package net.incursion;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** Runs the incursion: start, countdown, both ways to win, and defeat. */
public final class IncursionManager {
    private static final int MINUTE = 20 * 60;
    private static final ServerBossEvent BAR = new ServerBossEvent(
            Component.literal("Incursion"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    private IncursionManager() {}

    public static boolean start(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth >= 0 || s.primeLost) {
            return false;
        }
        List<Integer> alive = new ArrayList<>();
        for (int i = 0; i < Earths.ALL.size(); i++) {
            if (!s.destroyed.contains(Earths.ALL.get(i).id())) {
                alive.add(i);
            }
        }
        if (alive.isEmpty()) {
            return false;
        }
        s.earth = alive.get(server.overworld().getRandom().nextInt(alive.size()));
        s.ticksLeft = Config.countdownMinutes * MINUTE;
        s.idleTicks = 0;
        s.setDirty();
        announce(server, "INCURSION", Earths.ALL.get(s.earth).title() + " is on a collision course");
        everywhere(server, IncursionMod.ALARM_SOUND, 1f);
        return true;
    }

    public static void tick(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) {
            BAR.removeAllPlayers();
            int auto = s.heartless ? 10 : Config.autoStartMinutes;
            if (auto > 0 && !s.primeLost && !server.getPlayerList().getPlayers().isEmpty()) {
                s.idleTicks++;
                s.setDirty();
                if (s.idleTicks >= auto * MINUTE) {
                    start(server);
                }
            }
            if (server.getTickCount() % 20 == 0) {
                sync(server, s);
            }
            return;
        }

        s.ticksLeft--;
        s.setDirty();
        if (s.ticksLeft <= 0) {
            collapse(server, s);
            return;
        }
        if (s.ticksLeft % 20 != 0) {
            return;
        }

        int total = Config.countdownMinutes * MINUTE;
        float severity = Math.max(0f, Math.min(1f, 1f - (float) s.ticksLeft / total));
        Earths.Earth other = Earths.ALL.get(s.earth);
        BAR.setName(Component.literal("Incursion: " + other.title() + "  " + clock(s.ticksLeft)));
        BAR.setProgress(Math.max(0f, Math.min(1f, (float) s.ticksLeft / total)));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            BAR.addPlayer(p);
            if (p.level().dimension().equals(Level.OVERWORLD) || p.level().dimension().equals(other.key())) {
                Fx.rift(p, severity);
            }
        }
        if (s.ticksLeft % (20 * (severity > 0.83f ? 10 : 60)) == 0) {
            everywhere(server, IncursionMod.RUMBLE_SOUND, 0.8f + severity * 0.4f);
        }
        if (s.ticksLeft == (Config.countdownMinutes - Config.cannonReadyAfterMinutes) * MINUTE) {
            announce(server, "CANNON WINDOW OPEN", "World Cannons can now fire");
            everywhere(server, IncursionMod.ALARM_SOUND, 1.3f);
        }
        sync(server, s);
    }

    public static boolean cannonReady(IncursionState s) {
        return s.earth >= 0 && s.ticksLeft <= (Config.countdownMinutes - Config.cannonReadyAfterMinutes) * MINUTE;
    }

    /** Method B: the cannon shoves the other Earth away. Both survive. */
    public static void repel(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) {
            return;
        }
        String title = Earths.ALL.get(s.earth).title();
        end(server, s);
        announce(server, "INCURSION REPELLED", title + " has been pushed clear");
    }

    /** Method A: the bomb destroys the other universe. */
    public static void annihilate(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) {
            return;
        }
        Earths.Earth other = Earths.ALL.get(s.earth);
        ServerLevel level = server.getLevel(other.key());
        if (level != null) {
            for (ServerPlayer p : new ArrayList<>(level.players())) {
                Earths.send(p, server.overworld());
            }
        }
        s.destroyed.add(other.id());
        end(server, s);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Fx.cataclysm(p.level(), p.getX(), p.getY() + 30, p.getZ());
        }
        announce(server, "UNIVERSE DESTROYED", other.title() + " is gone. Earth Prime stands.");
    }

    /** Defeat. The save file is never deleted; /incursion reset undoes it. */
    private static void collapse(MinecraftServer server, IncursionState s) {
        Earths.Earth other = Earths.ALL.get(s.earth);
        s.destroyed.add(other.id());
        s.primeLost = true;
        end(server, s);
        announce(server, "TOTAL COLLISION", "Both universes are lost");
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            ServerLevel level = p.level();
            if (level.dimension().equals(Level.OVERWORLD) || level.dimension().equals(other.key())) {
                Fx.cataclysm(level, p.getX(), p.getY(), p.getZ());
                if (!p.isCreative() && !p.isSpectator()) {
                    p.hurtServer(level, level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                }
            }
        }
    }

    public static void reset(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        s.destroyed.clear();
        s.primeLost = false;
        s.idleTicks = 0;
        end(server, s);
    }

    private static void end(MinecraftServer server, IncursionState s) {
        s.earth = -1;
        s.ticksLeft = 0;
        s.idleTicks = 0;
        s.setDirty();
        BAR.removeAllPlayers();
        sync(server, s);
    }

    private static void sync(MinecraftServer server, IncursionState s) {
        SyncPayload payload = new SyncPayload(s.earth, s.ticksLeft, Config.countdownMinutes * MINUTE, s.primeLost);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, SyncPayload.TYPE)) {
                ServerPlayNetworking.send(p, payload);
            }
        }
    }

    public static String clock(int ticks) {
        int seconds = ticks / 20;
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private static void announce(MinecraftServer server, String title, String subtitle) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
        }
    }

    private static void everywhere(MinecraftServer server, net.minecraft.sounds.SoundEvent sound, float pitch) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Fx.sound(p.level(), p.getX(), p.getY(), p.getZ(), sound, 1f, pitch);
        }
    }
}
