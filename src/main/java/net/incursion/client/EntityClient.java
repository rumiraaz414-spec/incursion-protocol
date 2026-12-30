package net.incursion.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.incursion.Earths;
import net.incursion.IncursionMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

import java.util.function.Supplier;

public final class EntityClient {
    private static final ModelLayerLocation MAW = new ModelLayerLocation(IncursionMod.id("null_maw"), "main");
    private static final ModelLayerLocation SHIP = new ModelLayerLocation(IncursionMod.id("ship"), "main");

    private EntityClient() {}

    public static void register() {
        EntityModelLayerRegistry.registerModelLayer(MAW, MawModel::create);
        EntityModelLayerRegistry.registerModelLayer(SHIP, ShipModel::create);
        EntityRendererRegistry.register(IncursionMod.AGENT, c -> new Person<>(c, () -> "agent"));
        EntityRendererRegistry.register(IncursionMod.KEEPER, c -> new Person<>(c, () -> "keeper"));
        EntityRendererRegistry.register(IncursionMod.VARIANT, c -> new Person<>(c, EntityClient::variantSkin));
        EntityRendererRegistry.register(IncursionMod.MAW,
                c -> new Creature<>(c, new MawModel(c.bakeLayer(MAW)), 2f, "null_maw"));
        EntityRendererRegistry.register(IncursionMod.SHIP,
                c -> new Creature<>(c, new ShipModel(c.bakeLayer(SHIP)), 1.5f, "ship"));
    }

    private static String variantSkin() {
        var level = Minecraft.getInstance().level;
        for (Earths.Earth earth : Earths.ALL) {
            if (level != null && level.dimension().equals(earth.key())) return "variant_" + earth.id();
        }
        return "variant_verdant_204";
    }

    private static Identifier skin(String name) {
        return IncursionMod.id("textures/entity/" + name + ".png");
    }

    private static final class Person<T extends Mob>
            extends HumanoidMobRenderer<T, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {
        private final Supplier<String> texture;

        Person(EntityRendererProvider.Context context, Supplier<String> texture) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
            this.texture = texture;
        }

        @Override
        public HumanoidRenderState createRenderState() {
            return new HumanoidRenderState();
        }

        @Override
        public Identifier getTextureLocation(HumanoidRenderState state) {
            return skin(texture.get());
        }
    }

    private static final class Creature<T extends Mob, M extends EntityModel<LivingEntityRenderState>>
            extends MobRenderer<T, LivingEntityRenderState, M> {
        private final String texture;

        Creature(EntityRendererProvider.Context context, M model, float shadow, String texture) {
            super(context, model, shadow);
            this.texture = texture;
        }

        @Override
        public LivingEntityRenderState createRenderState() {
            return new LivingEntityRenderState();
        }

        @Override
        public Identifier getTextureLocation(LivingEntityRenderState state) {
            return skin(texture);
        }
    }
}
