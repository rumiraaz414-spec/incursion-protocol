package net.incursion.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** A horned storm head with a working jaw and eight trailing smoke tendrils. */
public class MawModel extends EntityModel<LivingEntityRenderState> {
    private static final int TENDRILS = 8;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart[] tendrils = new ModelPart[TENDRILS];

    public MawModel(ModelPart root) {
        super(root);
        head = root.getChild("head");
        jaw = head.getChild("jaw");
        for (int i = 0; i < TENDRILS; i++) {
            tendrils[i] = root.getChild("tendril" + i);
        }
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-12, -12, -10, 24, 14, 20)
                        .texOffs(0, 40).addBox(-9, -16, -6, 18, 4, 14),
                PartPose.offset(0, 0, 0));
        head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 62).addBox(-10, 0, -18, 20, 5, 20),
                PartPose.offset(0, 3, 8));
        for (int side = -1; side <= 1; side += 2) {
            head.addOrReplaceChild("horn" + side, CubeListBuilder.create().texOffs(96, 40).addBox(-2, -12, -2, 4, 12, 4),
                    PartPose.offsetAndRotation(side * 10, -11, 0, 0, 0, side * 0.6f));
        }
        for (int i = 0; i < TENDRILS; i++) {
            double a = i * Math.PI * 2 / TENDRILS;
            root.addOrReplaceChild("tendril" + i, CubeListBuilder.create().texOffs(96, 62).addBox(-2, 0, -2, 4, 22, 4),
                    PartPose.offset((float) Math.cos(a) * 9, 2, (float) Math.sin(a) * 9 + 4));
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        float t = state.ageInTicks * 0.1f;
        jaw.xRot = 0.25f + 0.25f * (float) Math.sin(t * 1.7f);
        head.y += (float) Math.sin(t) * 2f;
        for (int i = 0; i < TENDRILS; i++) {
            tendrils[i].xRot = 0.7f + 0.35f * (float) Math.sin(t + i);
            tendrils[i].zRot = 0.35f * (float) Math.cos(t * 1.3f + i * 0.8f);
        }
    }
}
