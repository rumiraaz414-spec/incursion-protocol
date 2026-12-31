package net.incursion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.incursion.IncursionMod;
import net.incursion.Net;
import net.incursion.Realms;
import net.incursion.ShipEntity;
import net.incursion.VariantEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class ClientEvents {
    private ClientEvents() {}

    @Mod.EventBusSubscriber(modid = IncursionMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
            e.registerLayerDefinition(Renderers.MAW, Models.Maw::create);
            e.registerLayerDefinition(Renderers.SHIP, Models.Ship::create);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(IncursionMod.AGENT.get(), c -> new Renderers.Person<>(c, a -> "agent"));
            e.registerEntityRenderer(IncursionMod.KEEPER.get(), c -> new Renderers.Person<>(c, a -> "keeper"));
            e.registerEntityRenderer(IncursionMod.VARIANT.get(), c -> new Renderers.Person<VariantEntity>(c, v -> {
                int i = Realms.EARTHS.indexOf(v.level().dimension());
                return "variant_" + new String[]{"verdant_204", "ashen_731", "frost_958"}[Math.max(0, i)];
            }));
            e.registerEntityRenderer(IncursionMod.MAW.get(), c -> new Renderers.Creature<>(c, new Models.Maw(c.bakeLayer(Renderers.MAW)), 2f, "null_maw"));
            e.registerEntityRenderer(IncursionMod.SHIP.get(), c -> new Renderers.Creature<>(c, new Models.Ship(c.bakeLayer(Renderers.SHIP)), 1.5f, "ship"));
            e.registerEntityRenderer(IncursionMod.PORTAL.get(), Renderers.Portal::new);
            e.registerEntityRenderer(IncursionMod.BEAM.get(), Renderers.Beam::new);
        }

        @SubscribeEvent
        public static void overlay(RegisterGuiOverlaysEvent e) {
            e.registerAboveAll("incursion", (gui, g, partial, w, h) -> hud(g, w, h));
        }
    }

    @Mod.EventBusSubscriber(modid = IncursionMod.ID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void sky(RenderLevelStageEvent e) {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                SkyRenderer.draw(e.getPoseStack(), e.getRenderTick() + e.getPartialTick());
            }
        }

        @SubscribeEvent
        public static void shake(ViewportEvent.ComputeCameraAngles e) {
            float severity = ClientState.severity();
            if (severity > 0.7f) {
                float power = (severity - 0.7f) * 2.5f;
                double t = System.currentTimeMillis() / 37.0;
                e.setRoll(e.getRoll() + (float) Math.sin(t) * power);
                e.setPitch(e.getPitch() + (float) Math.cos(t * 1.7) * power * 0.4f);
            }
        }

        @SubscribeEvent
        public static void pilot(TickEvent.ClientTickEvent e) {
            Minecraft mc = Minecraft.getInstance();
            if (e.phase != TickEvent.Phase.END || mc.player == null || !(mc.player.getVehicle() instanceof ShipEntity)) return;
            var o = mc.options;
            boolean[] down = {o.keyUp.isDown(), o.keyDown.isDown(), o.keyLeft.isDown(), o.keyRight.isDown(), o.keyJump.isDown(), o.keySprint.isDown()};
            int keys = 0;
            for (int i = 0; i < down.length; i++) {
                if (down[i]) keys |= 1 << i;
            }
            Net.toServer(new Net.ShipKeys(keys));
        }

        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
            ClientState.sync = null;
        }
    }

    private static void full(GuiGraphics g, String texture, int w, int h, float alpha) {
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, Mth.clamp(alpha, 0, 1));
        g.blit(IncursionMod.id("textures/gui/" + texture + ".png"), 0, 0, w, h, 0, 0, 512, 512, 512, 512);
        g.setColor(1, 1, 1, 1);
    }

    private static void hud(GuiGraphics g, int w, int h) {
        long since = System.currentTimeMillis() - ClientState.flashStart;
        if (since < 1200) {
            int alpha = (int) (230 * (1f - since / 1200f));
            g.fill(0, 0, w, h, alpha << 24 | ClientState.flashColor);
        }
        if (ClientState.sync != null && ClientState.sync.primeLost()) g.fill(0, 0, w, h, 0x40500010);
        float severity = ClientState.severity();
        if (severity < 0) return;
        float pulse = 0.6f + 0.4f * Mth.sin((System.currentTimeMillis() % 100000) / (400f - 250f * severity));
        full(g, "vignette", w, h, (0.25f + 0.6f * severity) * pulse);
        if (severity > 0.75f) full(g, "cracks", w, h, (severity - 0.75f) * 3.5f);
    }
}
