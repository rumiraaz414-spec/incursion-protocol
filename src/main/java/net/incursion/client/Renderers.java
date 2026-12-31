package net.incursion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.incursion.*;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.function.Function;

public final class Renderers {
    static final ModelLayerLocation MAW = new ModelLayerLocation(IncursionMod.id("null_maw"), "main");
    static final ModelLayerLocation SHIP = new ModelLayerLocation(IncursionMod.id("ship"), "main");

    private Renderers() {}

    private static ResourceLocation skin(String name) {
        return IncursionMod.id("textures/entity/" + name + ".png");
    }

    static class Person<T extends Mob> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
        private final Function<T, String> texture;

        Person(EntityRendererProvider.Context c, Function<T, String> texture) {
            super(c, new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                    new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), c.getModelManager()));
            this.texture = texture;
        }

        @Override
        public ResourceLocation getTextureLocation(T e) {
            return skin(texture.apply(e));
        }
    }

    static class Creature<T extends Mob, M extends EntityModel<T>> extends MobRenderer<T, M> {
        private final String texture;

        Creature(EntityRendererProvider.Context c, M model, float shadow, String texture) {
            super(c, model, shadow);
            this.texture = texture;
        }

        @Override
        public ResourceLocation getTextureLocation(T e) {
            return skin(texture);
        }
    }

    /** Layered, counter-rotating doorway that grows open and folds shut. */
    static class Portal extends EntityRenderer<PortalEntity> {
        private static final ResourceLocation TEXTURE = skin("portal");

        Portal(EntityRendererProvider.Context c) {
            super(c);
        }

        @Override
        public ResourceLocation getTextureLocation(PortalEntity e) {
            return TEXTURE;
        }

        @Override
        public void render(PortalEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = e.tickCount + partial;
            float open = Math.max(0, Math.min(1, Math.min(age / 15f, (PortalEntity.LIFETIME - age) / 15f)));
            pose.pushPose();
            pose.translate(0, 1.4, 0);
            pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
            VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
            for (int layer = 0; layer < 3; layer++) {
                pose.pushPose();
                pose.translate(0, 0, layer * 0.04 - 0.04);
                pose.scale(open * (1f - layer * 0.18f), open * (1.6f - layer * 0.25f), 1);
                pose.mulPose(Axis.ZP.rotationDegrees(age * (3 + layer * 3) * (layer % 2 == 0 ? 1 : -1)));
                Matrix4f m = pose.last().pose();
                Matrix3f n = pose.last().normal();
                float[][] corners = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
                for (float[] c : corners) {
                    v.vertex(m, c[0], c[1], 0).color(255, 255, 255, 230 - layer * 40).uv(c[2], c[3])
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0, 0, 1).endVertex();
                }
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** Additive light: a tall twin-helix cannon beam, or an expanding ring. */
    static class Beam extends EntityRenderer<BeamEntity> {
        Beam(EntityRendererProvider.Context c) {
            super(c);
        }

        @Override
        public ResourceLocation getTextureLocation(BeamEntity e) {
            return skin("portal");
        }

        private static void quad(VertexConsumer v, Matrix4f m, float[] p, int r, int g, int b, int a) {
            for (int i = 0; i < 12; i += 3) v.vertex(m, p[i], p[i + 1], p[i + 2]).color(r, g, b, a).endVertex();
            for (int i = 9; i >= 0; i -= 3) v.vertex(m, p[i], p[i + 1], p[i + 2]).color(r, g, b, a).endVertex();
        }

        @Override
        public void render(BeamEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = e.tickCount + partial;
            float fade = Math.max(0, 1 - age / BeamEntity.LIFETIME);
            VertexConsumer v = buffers.getBuffer(RenderType.lightning());
            Matrix4f m = pose.last().pose();
            if (e.kind() == BeamEntity.CANNON) {
                for (int layer = 0; layer < 4; layer++) {
                    float r = (0.25f + layer * 0.45f) * Math.min(1, age / 8f) * (0.9f + 0.1f * (float) Math.sin(age));
                    for (int s = 0; s < 12; s++) {
                        float a = s * 0.5236f + age * 0.1f;
                        float b = a + 0.5236f;
                        quad(v, m, new float[]{r * (float) Math.cos(a), 0, r * (float) Math.sin(a), r * (float) Math.cos(b), 0, r * (float) Math.sin(b),
                                r * (float) Math.cos(b), 250, r * (float) Math.sin(b), r * (float) Math.cos(a), 250, r * (float) Math.sin(a)},
                                layer == 0 ? 255 : 80, layer == 0 ? 255 : 200, 255, (int) (fade * (150 - layer * 30)));
                    }
                }
                for (int i = 0; i < 160; i++) {
                    float a = i * 0.45f - age * 0.4f;
                    float x = 3 * (float) Math.cos(a), z = 3 * (float) Math.sin(a);
                    quad(v, m, new float[]{x, i, z, x * 1.25f, i, z * 1.25f, x * 1.25f, i + 0.7f, z * 1.25f, x, i + 0.7f, z},
                            170, 90, 255, (int) (fade * 200));
                }
            } else {
                boolean reset = e.kind() == BeamEntity.RESET;
                float radius = age * (reset ? 0.4f : 1.2f);
                for (int s = 0; s < 64; s++) {
                    float a = s * (float) Math.PI / 32, b = a + (float) Math.PI / 32;
                    float ax = (float) Math.cos(a), az = (float) Math.sin(a), bx = (float) Math.cos(b), bz = (float) Math.sin(b);
                    quad(v, m, new float[]{ax * radius, 0, az * radius, bx * radius, 0, bz * radius,
                            bx * radius, 3 * fade, bz * radius, ax * radius, 3 * fade, az * radius},
                            255, reset ? 160 : 60, reset ? 40 : 110, (int) (fade * 200));
                }
            }
        }
    }
}
