package net.incursion.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Open-cockpit courier ship: hull, pointed nose, swept wings, twin engines and a tail fin. */
public class ShipModel extends EntityModel<LivingEntityRenderState> {
    public ShipModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hull", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-10, 16, -18, 20, 6, 36)
                .texOffs(0, 44).addBox(-10, 10, -10, 2, 6, 22)
                .texOffs(0, 44).addBox(8, 10, -10, 2, 6, 22)
                .texOffs(50, 44).addBox(-8, 9, -12, 16, 7, 2)
                .texOffs(88, 44).addBox(-8, 8, 12, 16, 8, 6), PartPose.ZERO);
        root.addOrReplaceChild("nose", CubeListBuilder.create()
                .texOffs(50, 56).addBox(-7, 17, -28, 14, 4, 10)
                .texOffs(100, 60).addBox(-3, 18, -36, 6, 2, 8), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2) {
            root.addOrReplaceChild("wing" + side, CubeListBuilder.create()
                            .texOffs(0, 74).addBox(side < 0 ? -20 : 0, -1, -6, 20, 2, 16),
                    PartPose.offsetAndRotation(side * 10, 19, 4, 0, side * -0.35f, side * -0.12f));
            root.addOrReplaceChild("engine" + side, CubeListBuilder.create()
                    .texOffs(76, 74).addBox(side * 16 - 4, 14, 4, 8, 8, 18), PartPose.ZERO);
        }
        root.addOrReplaceChild("fin", CubeListBuilder.create().texOffs(72, 100).addBox(-1, -4, 8, 2, 12, 10), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }
}
