package net.incursion.client;

import net.incursion.MawEntity;
import net.incursion.ShipEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public final class Models {
    private Models() {}

    /** Horned storm head, working jaw and twelve jointed smoke tendrils. */
    static class Maw extends HierarchicalModel<MawEntity> {
        private static final int TENDRILS = 12;
        private final ModelPart root;

        Maw(ModelPart root) {
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-12, -12, -10, 24, 14, 20)
                    .texOffs(0, 40).addBox(-9, -16, -6, 18, 4, 14), PartPose.ZERO);
            head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 62).addBox(-10, 0, -18, 20, 5, 20), PartPose.offset(0, 3, 8));
            for (int side = -1; side <= 1; side += 2) {
                head.addOrReplaceChild("horn" + side, CubeListBuilder.create().texOffs(96, 40).addBox(-2, -12, -2, 4, 12, 4),
                        PartPose.offsetAndRotation(side * 10, -11, 0, 0, 0, side * 0.6f));
            }
            for (int i = 0; i < TENDRILS; i++) {
                double a = i * Math.PI * 2 / TENDRILS;
                PartDefinition upper = root.addOrReplaceChild("tendril" + i, CubeListBuilder.create().texOffs(96, 62).addBox(-2, 0, -2, 4, 14, 4),
                        PartPose.offset((float) Math.cos(a) * 10, 2, (float) Math.sin(a) * 9 + 3));
                upper.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(112, 62).addBox(-1, 0, -1, 2, 14, 2), PartPose.offset(0, 13, 0));
            }
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(MawEntity e, float limb, float amount, float age, float yaw, float pitch) {
            float t = age * 0.1f;
            root.getChild("head").y = (float) Math.sin(t) * 2f;
            root.getChild("head").getChild("jaw").xRot = 0.25f + 0.25f * (float) Math.sin(t * 1.7f);
            for (int i = 0; i < TENDRILS; i++) {
                ModelPart arm = root.getChild("tendril" + i);
                arm.xRot = 0.6f + 0.35f * (float) Math.sin(t + i);
                arm.zRot = 0.35f * (float) Math.cos(t * 1.3f + i * 0.8f);
                arm.getChild("tip").xRot = 0.5f * (float) Math.sin(t * 1.4f + i);
            }
        }
    }

    /** Open-cockpit courier: hull, nose, swept wings, twin engines and fin. */
    static class Ship extends HierarchicalModel<ShipEntity> {
        private final ModelPart root;

        Ship(ModelPart root) {
            this.root = root;
        }

        static LayerDefinition create() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("hull", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-10, 16, -18, 20, 6, 36)
                    .texOffs(0, 44).addBox(-10, 10, -10, 2, 6, 22)
                    .texOffs(0, 44).addBox(8, 10, -10, 2, 6, 22)
                    .texOffs(50, 44).addBox(-8, 9, -12, 16, 7, 2)
                    .texOffs(88, 44).addBox(-8, 8, 12, 16, 8, 6)
                    .texOffs(50, 56).addBox(-7, 17, -28, 14, 4, 10)
                    .texOffs(100, 60).addBox(-3, 18, -36, 6, 2, 8)
                    .texOffs(72, 100).addBox(-1, 4, 8, 2, 12, 10), PartPose.ZERO);
            for (int side = -1; side <= 1; side += 2) {
                root.addOrReplaceChild("wing" + side, CubeListBuilder.create().texOffs(0, 74).addBox(side < 0 ? -20 : 0, -1, -6, 20, 2, 16),
                        PartPose.offsetAndRotation(side * 10, 19, 4, 0, side * -0.35f, side * -0.12f));
                root.addOrReplaceChild("engine" + side, CubeListBuilder.create().texOffs(76, 74).addBox(side * 16 - 4, 14, 4, 8, 8, 18), PartPose.ZERO);
            }
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(ShipEntity e, float limb, float amount, float age, float yaw, float pitch) {}
    }
}
