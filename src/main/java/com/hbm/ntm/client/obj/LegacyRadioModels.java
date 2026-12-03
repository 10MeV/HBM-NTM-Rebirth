package com.hbm.ntm.client.obj;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Source ModelBroadcaster/ModelRadio cuboids, shared by world and item paths. */
public final class LegacyRadioModels {
    public static final LegacyStaticModelPart BROADCASTER = broadcaster();
    public static final LegacyStaticModelPart RADIO_BODY = radioBody();
    public static final LegacyStaticModelPart RADIO_LEVER = radioLever();

    private LegacyRadioModels() {
    }

    private static LegacyStaticModelPart broadcaster() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        cube(root, "body", 0, 0, 14, 10, 8, -7, 14, -4);
        cube(root, "knob", 4, 21, 2, 3, 2, -5, 11, -1);
        cube(root, "antenna", 0, 18, 1, 11, 1, -4.5F, 0, -0.5F);
        cube(root, "dial", 4, 18, 3, 2, 1, 2, 12, -0.5F);
        return LegacyStaticModelPart.bake(LayerDefinition.create(mesh, 64, 32).bakeRoot());
    }

    private static LegacyStaticModelPart radioBody() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        cube(root, "box", 0, 0, 8, 14, 4, -4, 9, -12);
        cube(root, "plate", 0, 18, 7, 13, 1, -3.5F, 9.5F, -12.5F);
        return LegacyStaticModelPart.bake(LayerDefinition.create(mesh, 32, 32).bakeRoot());
    }

    private static LegacyStaticModelPart radioLever() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("lever", CubeListBuilder.create().texOffs(16, 18)
                .addBox(0, -1, -1, 2, 8, 2), PartPose.ZERO);
        return LegacyStaticModelPart.bake(LayerDefinition.create(mesh, 32, 32).bakeRoot());
    }

    private static void cube(PartDefinition root, String name, int u, int v, float width, float height,
            float depth, float x, float y, float z) {
        // Legacy sets ModelRenderer.mirror after addBox: it does not mirror that existing ModelBox.
        root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v)
                .addBox(0, 0, 0, width, height, depth), PartPose.offset(x, y, z));
    }
}
