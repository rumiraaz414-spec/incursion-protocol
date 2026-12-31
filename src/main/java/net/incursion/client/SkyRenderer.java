package net.incursion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.incursion.IncursionMod;
import net.incursion.Realms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** A real, textured, rotating sphere in the sky that swells as the collision nears. */
final class SkyRenderer {
    private static final String[] MAPS = {"verdant_204", "ashen_731", "frost_958"};

    private SkyRenderer() {}

    static void draw(PoseStack pose, float time) {
        nebula(pose, time);
        float severity = ClientState.severity();
        var level = Minecraft.getInstance().level;
        if (severity < 0 || level == null) return;
        int earth = ClientState.sync.earth();
        boolean onPrime = level.dimension().equals(Level.OVERWORLD);
        if (!onPrime && !level.dimension().equals(Realms.EARTHS.get(earth))) return;

        float radius = 8 + 55 * severity * severity;
        Vector3f center = new Vector3f(0, 0.62f, 0.78f).mul(130);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, IncursionMod.id("textures/sky/" + (onPrime ? MAPS[earth] : "prime") + ".png"));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1, 1, 1, 0.95f);
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        pose.mulPose(Axis.ZP.rotationDegrees(20));
        pose.mulPose(Axis.YP.rotationDegrees(time * 0.15f));
        Matrix4f m = pose.last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        int lat = 40, lon = 64;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                // keep only faces turned toward the viewer
                Vector3f mid = point(i + 0.5f, j + 0.5f, lat, lon);
                Vector3f p = m.transformPosition(new Vector3f(mid).mul(radius));
                Vector3f c = m.transformPosition(new Vector3f());
                if (new Vector3f(p).sub(c).dot(p) >= 0) continue;
                int[][] quad = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] q : quad) {
                    Vector3f v = point(q[0], q[1], lat, lon).mul(radius);
                    b.vertex(m, v.x, v.y, v.z).uv((float) q[1] / lon, (float) q[0] / lat).endVertex();
                }
            }
        }
        Tesselator.getInstance().end();
        pose.popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    /** Painted skies for the worlds that have no ordinary one. */
    private static void nebula(PoseStack pose, float time) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var dim = level.dimension();
        String sky = dim.equals(Realms.SPACE) ? "space" : dim.equals(Realms.TIMES_END) ? "times_end"
                : dim.equals(Realms.HOLLOW) ? "hollow" : dim.equals(Realms.BRANCH) ? "branch"
                : dim.equals(Realms.PATCHWORK) ? "patchwork" : null;
        if (sky == null) return;
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, IncursionMod.id("textures/sky/" + sky + ".png"));
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(12));
        pose.mulPose(Axis.YP.rotationDegrees(time * 0.01f));
        Matrix4f m = pose.last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        int lat = 24, lon = 48;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                for (int[] q : new int[][]{{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}}) {
                    Vector3f v = point(q[0], q[1], lat, lon).mul(100);
                    b.vertex(m, v.x, v.y, v.z).uv((float) q[1] / lon, (float) q[0] / lat).endVertex();
                }
            }
        }
        Tesselator.getInstance().end();
        pose.popPose();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static Vector3f point(float i, float j, int lat, int lon) {
        double theta = Math.PI * i / lat;
        double phi = Math.PI * 2 * j / lon;
        return new Vector3f((float) (Math.sin(theta) * Math.cos(phi)), (float) Math.cos(theta), (float) (Math.sin(theta) * Math.sin(phi)));
    }
}
