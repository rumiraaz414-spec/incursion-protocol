package net.incursion;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** Countdown, both ways to win, and defeat. */
public final class IncursionManager {
    private static final int MINUTE = 1200;
    private static final ServerBossEvent BAR = new ServerBossEvent(Component.literal("Incursion"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

    private IncursionManager() {}

    public static boolean start(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth >= 0 || s.primeLost) return false;
        List<Integer> alive = new ArrayList<>();
        for (int i = 0; i < Realms.EARTHS.size(); i++) {
            if (!s.isDestroyed(i)) alive.add(i);
        }
        if (alive.isEmpty()) return false;
        s.earth = alive.get(server.overworld().random.nextInt(alive.size()));
        s.ticksLeft = Config.countdownMinutes * MINUTE;
        s.idleTicks = 0;
        s.setDirty();
        announce(server, "INCURSION", Realms.EARTH_NAMES[s.earth] + " is on a collision course");
        everywhere(server, IncursionMod.ALARM.get(), 1f);
        sync(server, s);
        Story.cinematic(server, "INCURSION", Realms.EARTH_NAMES[s.earth] + " is on a collision course", 0xFF2448);
        return true;
    }

    public static void skip(MinecraftServer server, int minutes) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) return;
        s.ticksLeft = Math.max(20, s.ticksLeft - minutes * MINUTE);
        s.ticksLeft -= s.ticksLeft % 20;
        s.setDirty();
    }

    public static String status(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) return s.primeLost ? "Earth Prime was lost" : "No incursion";
        return Realms.EARTH_NAMES[s.earth] + " collides in " + clock(s.ticksLeft);
    }

    public static void tick(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) {
            BAR.removeAllPlayers();
            int auto = s.heartless ? 10 : Config.autoStartMinutes;
            if (auto > 0 && !s.primeLost && server.getPlayerCount() > 0) {
                s.setDirty();
                if (++s.idleTicks >= auto * MINUTE) start(server);
            }
            if (server.getTickCount() % 20 == 0) sync(server, s);
            return;
        }
        s.setDirty();
        if (--s.ticksLeft <= 0) {
            collapse(server, s);
            return;
        }
        if (s.ticksLeft % 20 != 0) return;
        int total = Config.countdownMinutes * MINUTE;
        float severity = Math.max(0f, Math.min(1f, 1f - (float) s.ticksLeft / total));
        BAR.setName(Component.literal("Incursion: " + Realms.EARTH_NAMES[s.earth] + "  " + clock(s.ticksLeft)));
        BAR.setProgress(1f - severity);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            BAR.addPlayer(p);
            if (p.level().dimension().equals(Level.OVERWORLD) || p.level().dimension().equals(Realms.EARTHS.get(s.earth))) {
                Fx.rift(p, severity);
            }
        }
        if (s.ticksLeft % (severity > 0.83f ? 200 : 1200) == 0) {
            everywhere(server, IncursionMod.RUMBLE.get(), 0.8f + severity * 0.4f);
        }
        if (s.ticksLeft == (Config.countdownMinutes - Config.cannonReadyAfterMinutes) * MINUTE) {
            announce(server, "CANNON WINDOW OPEN", "World Cannons can now fire");
            everywhere(server, IncursionMod.ALARM.get(), 1.3f);
        }
        sync(server, s);
    }

    public static boolean cannonReady(IncursionState s) {
        return s.earth >= 0 && s.ticksLeft <= (Config.countdownMinutes - Config.cannonReadyAfterMinutes) * MINUTE;
    }

    public static void repel(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) return;
        String title = Realms.EARTH_NAMES[s.earth];
        end(server, s);
        announce(server, "INCURSION REPELLED", title + " has been pushed clear");
        Story.award(server, "repelled");
    }

    public static void annihilate(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0) return;
        int earth = s.earth;
        ServerLevel level = server.getLevel(Realms.EARTHS.get(earth));
        if (level != null) {
            for (ServerPlayer p : new ArrayList<>(level.players())) Realms.send(p, Level.OVERWORLD);
        }
        s.destroyed |= 1 << earth;
        end(server, s);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Fx.cataclysm(p.serverLevel(), p.getX(), p.getY() + 30, p.getZ());
        }
        announce(server, "UNIVERSE DESTROYED", Realms.EARTH_NAMES[earth] + " is gone. Earth Prime stands.");
        Story.award(server, "destroyer");
    }

    private static void collapse(MinecraftServer server, IncursionState s) {
        int earth = s.earth;
        s.destroyed |= 1 << earth;
        s.primeLost = true;
        end(server, s);
        announce(server, "TOTAL COLLISION", "Both universes are lost");
        // Earth Prime is gone. Whoever was caught in it wakes adrift and has to wander the other universes.
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            ServerLevel level = p.serverLevel();
            if (level.dimension().equals(Level.OVERWORLD) || level.dimension().equals(Realms.EARTHS.get(earth))) {
                Fx.cataclysm(level, p.getX(), p.getY(), p.getZ());
                if (!p.isCreative() && !p.isSpectator()) Realms.send(p, Realms.HOLLOW);
            }
        }
        Story.cinematic(server, "TOTAL COLLISION", "You are adrift between universes", 0xFFFFFF);
    }

    /** Two universes crushed into one that survives both. */
    public static boolean patchwork(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.earth < 0 && Integer.bitCount(s.destroyed) < 2 && !s.primeLost) return false;
        if (s.earth >= 0) s.destroyed |= 1 << s.earth;
        s.patchwork = true;
        end(server, s);
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) Realms.send(p, Realms.PATCHWORK);
        Story.cinematic(server, "PATCHWORK WORLD", "What was left of two universes, made one", 0xF0C75E);
        Story.award(server, "patchwork");
        return true;
    }

    /** Brings one lost universe back. */
    public static boolean restore(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        if (s.primeLost) s.primeLost = false;
        else if (s.destroyed != 0) s.destroyed &= s.destroyed - 1;
        else return false;
        s.setDirty();
        sync(server, s);
        Story.cinematic(server, "A UNIVERSE RETURNS", "The World Heart remembers it", 0x3FE0C5);
        return true;
    }

    public static void reset(MinecraftServer server) {
        IncursionState s = IncursionState.get(server);
        s.destroyed = 0;
        s.primeLost = false;
        s.patchwork = false;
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
        Net.Sync msg = new Net.Sync(s.earth, s.ticksLeft, Config.countdownMinutes * MINUTE, s.primeLost);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.to(p, msg);
    }

    public static String clock(int ticks) {
        return String.format("%d:%02d", ticks / 20 / 60, ticks / 20 % 60);
    }

    private static void announce(MinecraftServer server, String title, String subtitle) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
        }
    }

    private static void everywhere(MinecraftServer server, SoundEvent sound, float pitch) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Fx.sound(p.serverLevel(), p.getX(), p.getY(), p.getZ(), sound, 1f, pitch);
        }
    }
}
