package net.incursion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.incursion.Content;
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
            e.registerLayerDefinition(Creatures.QUADRUPED, Creatures.Quadruped::create);
            e.registerLayerDefinition(Creatures.FLOATER, Creatures.Floater::create);
            e.registerLayerDefinition(Creatures.GOLEM, Creatures.Golem::create);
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
            e.registerEntityRenderer(Content.THROWN.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
            Content.BEASTS.forEach((kind, type) -> e.registerEntityRenderer(type.get(), c -> switch (kind.body) {
                case HUMANOID -> new Creatures.Upright(c, kind);
                case QUADRUPED -> new Creatures.Other<>(c, new Creatures.Quadruped(c.bakeLayer(Creatures.QUADRUPED)), kind);
                case FLOATER -> new Creatures.Other<>(c, new Creatures.Floater(c.bakeLayer(Creatures.FLOATER)), kind);
                case GOLEM -> new Creatures.Other<>(c, new Creatures.Golem(c.bakeLayer(Creatures.GOLEM)), kind);
            }));
        }

        @SubscribeEvent
        public static void particles(net.minecraftforge.client.event.RegisterParticleProvidersEvent e) {
            for (String name : Content.PARTICLE_NAMES) {
                e.registerSpriteSet(Content.particle(name), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                        new Particles(name, sprites, level, x, y, z, dx, dy, dz));
            }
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
        public static void music(TickEvent.ClientTickEvent e) {
            if (e.phase == TickEvent.Phase.END) Music.tick();
        }

        /** Vanilla music steps aside where the mod has its own score. */
        @SubscribeEvent
        public static void hush(net.minecraftforge.client.event.sound.PlaySoundEvent e) {
            var sound = e.getSound();
            if (sound != null && sound.getSource() == net.minecraft.sounds.SoundSource.MUSIC
                    && sound.getLocation().getNamespace().equals("minecraft") && Music.wanted() != null) {
                e.setSound(null);
            }
        }

        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
            ClientState.sync = null;
            ClientState.branches = null;
            ClientState.cine = null;
        }
    }

    private static void full(GuiGraphics g, String texture, int w, int h, float alpha) {
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, Mth.clamp(alpha, 0, 1));
        g.blit(IncursionMod.id("textures/gui/" + texture + ".png"), 0, 0, w, h, 0, 0, 512, 512, 512, 512);
        g.setColor(1, 1, 1, 1);
    }

    private static void branchWidget(GuiGraphics g) {
        var lines = ClientState.lines();
        if (lines.isEmpty() || Minecraft.getInstance().options.renderDebug) return;
        var font = Minecraft.getInstance().font;
        g.fill(4, 4, 120, 18 + lines.size() * 6, 0x90080612);
        g.drawString(font, "BRANCHES " + lines.size(), 8, 7, 0xFFF0C75E);
        int y = 18;
        for (var line : lines) {
            int color = line.state() == 0 ? 0xFF45F0FF : line.state() == 1 ? 0xFFFF9A30 : 0xFFFF2448;
            int length = Math.min(108, 8 + line.age() / 120);
            g.fill(8, y, 8 + length, y + 3, color);
            y += 6;
        }
    }

    /** Letterbox bars and a large title that slides in. */
    private static void cinematic(GuiGraphics g, int w, int h) {
        var cine = ClientState.cine;
        if (cine == null) return;
        float t = (System.currentTimeMillis() - ClientState.cineStart) / 1000f;
        if (t > 4.5f) {
            ClientState.cine = null;
            return;
        }
        float in = Mth.clamp(Math.min(t * 3, (4.5f - t) * 2), 0, 1);
        int bar = (int) (h * 0.11f * in);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        int alpha = Math.max(8, (int) (255 * in)) << 24;
        var font = Minecraft.getInstance().font;
        int line = (int) (w * 0.35f * in);
        g.fill(w / 2 - line, h / 4 + 26, w / 2 + line, h / 4 + 27, alpha | cine.color());
        g.pose().pushPose();
        g.pose().translate(w / 2f, h / 4f, 0);
        g.pose().scale(3, 3, 1);
        g.drawCenteredString(font, cine.title(), 0, 0, alpha | cine.color());
        g.pose().popPose();
        g.drawCenteredString(font, cine.subtitle(), w / 2, h / 4 + 32, alpha | 0xFFFFFF);
    }

    private static void hud(GuiGraphics g, int w, int h) {
        long since = System.currentTimeMillis() - ClientState.flashStart;
        if (since < 1200) {
            int alpha = (int) (230 * (1f - since / 1200f));
            g.fill(0, 0, w, h, alpha << 24 | ClientState.flashColor);
        }
        if (ClientState.sync != null && ClientState.sync.primeLost()) g.fill(0, 0, w, h, 0x40500010);
        branchWidget(g);
        cinematic(g, w, h);
        float severity = ClientState.severity();
        if (severity < 0) return;
        float pulse = 0.6f + 0.4f * Mth.sin((System.currentTimeMillis() % 100000) / (400f - 250f * severity));
        full(g, "vignette", w, h, (0.25f + 0.6f * severity) * pulse);
        if (severity > 0.75f) full(g, "cracks", w, h, (severity - 0.75f) * 3.5f);
    }
}
