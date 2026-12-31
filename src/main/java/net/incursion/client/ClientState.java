package net.incursion.client;

import net.incursion.Net;
import net.minecraft.client.Minecraft;

import java.util.List;

/** What the client knows about the incursion, the branches and any screen effects in progress. */
public final class ClientState {
    static Net.Sync sync;
    static long flashStart;
    static int flashColor;
    static Net.Branches branches;
    static Net.Cine cine;
    static long cineStart;

    private ClientState() {}

    public static void sync(Net.Sync next) {
        if (sync != null && sync.earth() >= 0 && next.earth() < 0) flash(0xFFFFFF);
        sync = next;
    }

    public static void flash(int color) {
        flashColor = color;
        flashStart = System.currentTimeMillis();
    }

    public static void openPad(int allowed) {
        Minecraft.getInstance().setScreen(new TemPadScreen(allowed));
    }

    public static void branches(Net.Branches next) {
        branches = next;
        if (next.open() && !(Minecraft.getInstance().screen instanceof TimelineScreen)) {
            Minecraft.getInstance().setScreen(new TimelineScreen());
        }
    }

    public static void cinematic(Net.Cine next) {
        cine = next;
        cineStart = System.currentTimeMillis();
    }

    static List<Net.Line> lines() {
        return branches == null ? List.of() : branches.lines();
    }

    static int pruned() {
        return branches == null ? 0 : branches.pruned();
    }

    static float severity() {
        if (sync == null || sync.earth() < 0 || sync.total() <= 0) return -1;
        return Math.max(0, Math.min(1, 1f - (float) sync.ticksLeft() / sync.total()));
    }
}
