package net.incursion.client;

import net.incursion.Net;
import net.minecraft.client.Minecraft;

/** What the client knows about the incursion and any screen effects in progress. */
public final class ClientState {
    static Net.Sync sync;
    static long flashStart;
    static int flashColor;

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

    static float severity() {
        if (sync == null || sync.earth() < 0 || sync.total() <= 0) return -1;
        return Math.max(0, Math.min(1, 1f - (float) sync.ticksLeft() / sync.total()));
    }
}
