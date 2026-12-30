package net.incursion.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.incursion.Earths;
import net.incursion.IncursionMod;
import net.incursion.SyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/**
 * The sky overlay: the other Earth looming overhead, a red pulse at the screen
 * edges, reality cracks near the end, and a white flash when it is over.
 */
public class IncursionClient implements ClientModInitializer {
    private static final Identifier CRACKS = IncursionMod.id("textures/gui/cracks.png");
    private static SyncPayload state;
    private static long flashStart;

    @Override
    public void onInitializeClient() {
        EntityClient.register();
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE, (payload, context) -> {
            if (state != null && state.earth() >= 0 && payload.earth() < 0) {
                flashStart = System.currentTimeMillis();
            }
            state = payload;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            state = null;
            flashStart = 0;
        });
        HudElementRegistry.addFirst(IncursionMod.id("sky"), IncursionClient::draw);
    }

    private static void draw(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (state == null || mc.player == null || mc.level == null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();

        long since = System.currentTimeMillis() - flashStart;
        if (since < 1500) {
            int alpha = (int) (255 * (1f - since / 1500f));
            g.fill(0, 0, w, h, (alpha << 24) | 0xFFFFFF);
        }
        if (state.primeLost()) {
            g.fill(0, 0, w, h, 0x40500010);
        }
        if (state.earth() < 0 || state.earth() >= Earths.ALL.size() || state.total() <= 0) {
            return;
        }

        float severity = Mth.clamp(1f - (float) state.ticksLeft() / state.total(), 0f, 1f);
        if (mc.level.canSeeSky(mc.player.blockPosition())) {
            planet(g, mc, delta.getGameTimeDeltaPartialTick(true), severity, w, h);
        }

        float pulse = 0.6f + 0.4f * Mth.sin((System.currentTimeMillis() % 100000) / (400f - 250f * severity));
        int edge = (int) ((40 + 110 * severity) * pulse);
        int color = (edge << 24) | 0xC0102A;
        int band = h / 4;
        g.fillGradient(0, 0, w, band, color, 0x00C0102A);
        g.fillGradient(0, h - band, w, h, 0x00C0102A, color);

        if (severity > 0.75f) {
            int alpha = (int) (200 * (severity - 0.75f) * 4);
            g.blit(RenderPipelines.GUI_TEXTURED, CRACKS, 0, 0, 0f, 0f, w, h, 256, 256, 256, 256,
                    (Math.min(255, alpha) << 24) | 0xFFFFFF);
        }
    }

    /** Pins the planet to a fixed direction in the sky (south, 40 degrees up). */
    private static void planet(GuiGraphics g, Minecraft mc, float partial, float severity, int w, int h) {
        boolean onPrime = mc.level.dimension().equals(Level.OVERWORLD);
        float yaw = Mth.wrapDegrees(0f - mc.player.getViewYRot(partial));
        float pitch = -40f - mc.player.getViewXRot(partial);
        if (Math.abs(yaw) > 80f || Math.abs(pitch) > 80f) {
            return;
        }
        double focal = (h / 2.0) / Math.tan(Math.toRadians(mc.options.fov().get()) / 2.0);
        int cx = (int) (w / 2.0 + Math.tan(Math.toRadians(yaw)) * focal);
        int cy = (int) (h / 2.0 + Math.tan(Math.toRadians(pitch)) * focal);
        int size = (int) (focal * (0.15f + severity * severity * 1.1f));
        String name = onPrime ? Earths.ALL.get(state.earth()).id() : "prime";
        Identifier texture = IncursionMod.id("textures/gui/planet_" + name + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, texture, cx - size / 2, cy - size / 2, 0f, 0f,
                size, size, 256, 256, 256, 256, 0xE6FFFFFF);
    }
}
