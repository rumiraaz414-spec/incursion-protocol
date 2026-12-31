package net.incursion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.incursion.Beast;
import net.incursion.BeastKind;
import net.incursion.IncursionMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** Body plans and renderers for the Beast creatures, with full-bright glow layers. */
final class Creatures {
    static final ModelLayerLocation QUADRUPED = new ModelLayerLocation(IncursionMod.id("quadruped"), "main");
    static final ModelLayerLocation FLOATER = new ModelLayerLocation(IncursionMod.id("floater"), "main");
    static final ModelLayerLocation GOLEM = new ModelLayerLocation(IncursionMod.id("golem"), "main");

    private Creatures() {}

    private static ResourceLocation skin(BeastKind k, String suffix) {
        return IncursionMod.id("textures/entity/" + k.id() + suffix + ".png");
    }

    static final class Glow<T extends Entity, M extends EntityModel<T>> extends EyesLayer<T, M> {
        private final RenderType type;

        Glow(RenderLayerParent<T, M> parent, ResourceLocation texture) {
            super(parent);
            type = RenderType.eyes(texture);
        }

        @Override
        public RenderType renderType() {
            return type;
        }
    }

    static final class Upright extends HumanoidMobRenderer<Beast, HumanoidModel<Beast>> {
        private final BeastKind kind;

        Upright(EntityRendererProvider.Context c, BeastKind kind) {
            super(c, new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER)), 0.5f * kind.scale);
            this.kind = kind;
            addLayer(new Glow<>(this, skin(kind, "_glow")));
        }

        @Override
        protected void scale(Beast e, PoseStack pose, float partial) {
            pose.scale(kind.scale, kind.scale, kind.scale);
        }

        @Override
        public ResourceLocation getTextureLocation(Beast e) {
            return skin(kind, "");
        }
    }

    static final class Other<M extends EntityModel<Beast>> extends MobRenderer<Beast, M> {
        private final BeastKind kind;

        Other(EntityRendererProvider.Context c, M model, BeastKind kind) {
            super(c, model, kind.width * 0.5f);
            this.kind = kind;
            addLayer(new Glow<>(this, skin(kind, "_glow")));
        }

        @Override
        protected void scale(Beast e, PoseStack pose, float partial) {
            pose.scale(kind.scale, kind.scale, kind.scale);
        }

        @Override
        public ResourceLocation getTextureLocation(Beast e) {
            return skin(kind, "");
        }
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    static final class Quadruped extends HierarchicalModel<Beast> {
        private final ModelPart root;

        Quadruped(ModelPart root) {
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", box(0, 0, -5, -5, -9, 10, 10, 18), PartPose.offset(0, 13, 0));
            for (int i = 0; i < 5; i++) {
                body.addOrReplaceChild("spine" + i, box(56, 0, -0.5f, -4, -1, 1, 4, 3), PartPose.offsetAndRotation(0, -4, -7 + i * 3.5f, -0.5f, 0, 0));
            }
            PartDefinition head = root.addOrReplaceChild("head", box(0, 28, -4, -4, -7, 8, 7, 8), PartPose.offset(0, 9, -9));
            head.addOrReplaceChild("snout", box(32, 28, -2.5f, -1, -13, 5, 3, 6), PartPose.ZERO);
            head.addOrReplaceChild("jaw", box(32, 38, -2.5f, 0, -12, 5, 2, 8), PartPose.offset(0, 2, 0));
            head.addOrReplaceChild("horn_l", box(56, 8, -1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(3, -3, -2, -0.6f, 0, 0.4f));
            head.addOrReplaceChild("horn_r", box(56, 8, -1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(-3, -3, -2, -0.6f, 0, -0.4f));
            for (int i = 0; i < 4; i++) {
                root.addOrReplaceChild("leg" + i, box(0, 44, -2, 0, -2, 4, 11, 4),
                        PartPose.offset(i % 2 == 0 ? -3.5f : 3.5f, 13, i < 2 ? -6 : 6));
            }
            PartDefinition tail = root.addOrReplaceChild("tail", box(16, 44, -2, -2, 0, 4, 4, 9), PartPose.offset(0, 11, 8));
            tail.addOrReplaceChild("tip", box(42, 50, -1, -1, 0, 2, 2, 8), PartPose.offset(0, 0, 8));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Beast e, float limb, float amount, float age, float yaw, float pitch) {
            for (int i = 0; i < 4; i++) {
                float phase = i == 0 || i == 3 ? 0 : (float) Math.PI;
                root.getChild("leg" + i).xRot = (float) Math.cos(limb * 0.66f + phase) * 1.2f * amount;
            }
            ModelPart head = root.getChild("head");
            head.yRot = yaw * ((float) Math.PI / 180);
            head.xRot = pitch * ((float) Math.PI / 180);
            head.getChild("jaw").xRot = 0.15f + 0.15f * (float) Math.sin(age * 0.15f) + (e.isAggressive() ? 0.35f : 0);
            ModelPart tail = root.getChild("tail");
            tail.yRot = 0.3f * (float) Math.sin(age * 0.09f);
            tail.getChild("tip").yRot = 0.4f * (float) Math.sin(age * 0.09f + 1);
        }
    }

    /** A hovering core with a ring of orbiting shards. */
    static final class Floater extends HierarchicalModel<Beast> {
        private final ModelPart root;

        Floater(ModelPart root) {
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition core = root.addOrReplaceChild("core", box(0, 0, -5, -5, -5, 10, 10, 10), PartPose.offset(0, 10, 0));
            core.addOrReplaceChild("eye", box(40, 0, -2, -2, -6.5f, 4, 4, 2), PartPose.ZERO);
            PartDefinition ring = root.addOrReplaceChild("ring", CubeListBuilder.create(), PartPose.offset(0, 10, 0));
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3;
                ring.addOrReplaceChild("shard" + i, box(0, 20, -1, -4, -1, 2, 8, 2),
                        PartPose.offsetAndRotation((float) Math.cos(a) * 10, 0, (float) Math.sin(a) * 10, 0, (float) -a, 0.35f));
            }
            PartDefinition tail = root.addOrReplaceChild("tail", box(8, 20, -3, 0, -3, 6, 6, 6), PartPose.offset(0, 15, 0));
            tail.addOrReplaceChild("end", box(32, 20, -1.5f, 0, -1.5f, 3, 7, 3), PartPose.offset(0, 6, 0));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Beast e, float limb, float amount, float age, float yaw, float pitch) {
            float bob = (float) Math.sin(age * 0.12f) * 1.5f;
            root.getChild("core").y = 10 + bob;
            root.getChild("core").yRot = yaw * ((float) Math.PI / 180);
            ModelPart ring = root.getChild("ring");
            ring.y = 10 + bob;
            ring.yRot = age * 0.09f;
            ring.xRot = 0.25f * (float) Math.sin(age * 0.05f);
            ModelPart tail = root.getChild("tail");
            tail.y = 15 + bob;
            tail.xRot = 0.3f * (float) Math.sin(age * 0.1f);
            tail.getChild("end").xRot = 0.4f * (float) Math.sin(age * 0.1f + 1);
        }
    }

    static final class Golem extends HierarchicalModel<Beast> {
        private final ModelPart root;

        Golem(ModelPart root) {
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", box(0, 0, -11, -14, -6, 22, 16, 12), PartPose.offset(0, 2, 0));
            body.addOrReplaceChild("waist", box(0, 28, -6, 2, -4, 12, 8, 8), PartPose.ZERO);
            body.addOrReplaceChild("heart", box(68, 0, -3, -10, -7.5f, 6, 6, 2), PartPose.ZERO);
            body.addOrReplaceChild("spike_l", box(84, 0, -3, -8, -3, 6, 8, 6), PartPose.offsetAndRotation(9, -13, 0, 0, 0, 0.35f));
            body.addOrReplaceChild("spike_r", box(84, 0, -3, -8, -3, 6, 8, 6), PartPose.offsetAndRotation(-9, -13, 0, 0, 0, -0.35f));
            root.addOrReplaceChild("head", box(40, 28, -5, -9, -6, 10, 9, 10), PartPose.offset(0, -12, -1));
            root.addOrReplaceChild("arm_l", box(0, 48, 0, -3, -4, 7, 24, 8), PartPose.offset(11, -8, 0));
            root.addOrReplaceChild("arm_r", box(30, 48, -7, -3, -4, 7, 24, 8), PartPose.offset(-11, -8, 0));
            root.addOrReplaceChild("leg_l", box(60, 48, -3, 0, -3, 7, 12, 7), PartPose.offset(5, 12, 0));
            root.addOrReplaceChild("leg_r", box(88, 48, -4, 0, -3, 7, 12, 7), PartPose.offset(-5, 12, 0));
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Beast e, float limb, float amount, float age, float yaw, float pitch) {
            float swing = (float) Math.cos(limb * 0.45f) * amount;
            root.getChild("leg_l").xRot = swing;
            root.getChild("leg_r").xRot = -swing;
            float raise = e.isAggressive() ? -1.1f + 0.3f * (float) Math.sin(age * 0.3f) : 0;
            root.getChild("arm_l").xRot = -swing * 0.8f + raise;
            root.getChild("arm_r").xRot = swing * 0.8f + raise;
            root.getChild("head").yRot = yaw * ((float) Math.PI / 180);
        }
    }
}
