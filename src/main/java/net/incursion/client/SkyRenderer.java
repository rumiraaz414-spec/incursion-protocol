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
import net.incursion.SpaceFeature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.Comparator;

/** A real, textured, rotating sphere in the sky that swells as the collision nears. */
final class SkyRenderer {
    private static final String[] MAPS = {"verdant_204", "ashen_731", "frost_958"};

    private SkyRenderer() {}

    static void draw(PoseStack pose, float time) {
        nebula(pose, time);
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (level.dimension().equals(Realms.SPACE)) {
            solarSystem(pose, time);
            return;
        }
        float severity = ClientState.severity();
        if (severity < 0) return;
        int earth = ClientState.sync.earth();
        boolean onPrime = level.dimension().equals(Level.OVERWORLD);
        if (!onPrime && !level.dimension().equals(Realms.EARTHS.get(earth))) return;
        float radius = 8 + 55 * severity * severity;
        planet(pose, onPrime ? MAPS[earth] : "prime", new Vector3f(0, 0.62f, 0.78f).mul(130), radius, time * 0.15f);
    }

    /** The planets of open space, sized and placed by where you are flying. */
    private static void solarSystem(PoseStack pose, float time) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Integer[] order = {0, 1, 2, 3};
        Arrays.sort(order, Comparator.comparingDouble((Integer i) -> -offset(i, eye).lengthSqr()));
        for (int i : order) {
            Vec3 to = offset(i, eye);
            double distance = Math.max(to.length(), SpaceFeature.RADIUS + 2);
            Vec3 at = to.normalize().scale(80);
            float radius = (float) (80 * SpaceFeature.RADIUS / distance);
            planet(pose, i == 0 ? "prime" : MAPS[i - 1], new Vector3f((float) at.x, (float) at.y, (float) at.z), radius, time * 0.08f + i * 70);
        }
    }

    private static Vec3 offset(int i, Vec3 eye) {
        return new Vec3(SpaceFeature.PLANETS[i][0], SpaceFeature.HEIGHT, SpaceFeature.PLANETS[i][1]).subtract(eye);
    }

    /** A textured globe lit from one side, so it has a day and a night. */
    private static void planet(PoseStack pose, String map, Vector3f center, float radius, float spin) {
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, IncursionMod.id("textures/sky/" + map + ".png"));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        pose.pushPose();
        pose.translate(center.x, center.y, center.z);
        pose.mulPose(Axis.ZP.rotationDegrees(20));
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        Matrix4f m = pose.last().pose();
        Vector3f origin = m.transformPosition(new Vector3f());
        Vector3f sun = new Vector3f(-0.7f, 0.45f, 0.55f).normalize();
        Matrix4f camera = new Matrix4f(m);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        int lat = 40, lon = 64;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                // keep only faces turned toward the viewer
                Vector3f p = camera.transformPosition(point(i + 0.5f, j + 0.5f, lat, lon).mul(radius));
                if (new Vector3f(p).sub(origin).dot(p) >= 0) continue;
                for (int[] q : new int[][]{{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}}) {
                    Vector3f n = point(q[0], q[1], lat, lon);
                    Vector3f world = camera.transformDirection(new Vector3f(n)).normalize();
                    float light = Math.max(0.12f, Math.min(1f, 0.45f + world.dot(sun) * 0.75f));
                    Vector3f v = new Vector3f(n).mul(radius);
                    b.vertex(m, v.x, v.y, v.z).color(light, light, light, 1f).uv((float) q[1] / lon, (float) q[0] / lat).endVertex();
                }
            }
        }
        Tesselator.getInstance().end();
        pose.popPose();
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
