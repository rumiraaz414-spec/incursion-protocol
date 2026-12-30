package net.incursion.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.incursion.AgentEntity;
import net.incursion.IncursionMod;
import net.incursion.MawEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public final class EntityClient {
    private static final ModelLayerLocation MAW = new ModelLayerLocation(IncursionMod.id("null_maw"), "main");

    private EntityClient() {}

    public static void register() {
        EntityModelLayerRegistry.registerModelLayer(MAW, MawModel::create);
        EntityRendererRegistry.register(IncursionMod.AGENT, AgentRenderer::new);
        EntityRendererRegistry.register(IncursionMod.MAW, MawRenderer::new);
    }

    private static final class AgentRenderer
            extends HumanoidMobRenderer<AgentEntity, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
        AgentRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        }

        @Override
        public HumanoidRenderState createRenderState() {
            return new HumanoidRenderState();
        }

        @Override
        public Identifier getTextureLocation(HumanoidRenderState state) {
            return IncursionMod.id("textures/entity/agent.png");
        }
    }

    private static final class MawRenderer extends MobRenderer<MawEntity, LivingEntityRenderState, MawModel> {
        MawRenderer(EntityRendererProvider.Context context) {
            super(context, new MawModel(context.bakeLayer(MAW)), 2f);
        }

        @Override
        public LivingEntityRenderState createRenderState() {
            return new LivingEntityRenderState();
        }

        @Override
        public Identifier getTextureLocation(LivingEntityRenderState state) {
            return IncursionMod.id("textures/entity/null_maw.png");
        }
    }
}
