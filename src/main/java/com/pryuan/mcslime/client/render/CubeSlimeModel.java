package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.slime.FashionAccessory;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Cube Slimes-inspired 3D model with clean zero-overlap 64x64 UV layout:
 * - Outer glossy translucent cube shell (0,0 -> 48x24)
 * - Inner opaque jelly core (0,24 -> 36x18)
 * - 3D Honeycomb Crown (0,42 -> 32x11)
 * - 3D Wearable Fashion Accessories (Mini Crown 0,53; Bow 36,24; Shades 36,28; Top Hat 32,42; Hydro Bubble)
 * - Dedicated 16x16 Face Overlay Model for dynamic Slime Rancher 2 expressions!
 */
public class CubeSlimeModel extends EntityModel<CubeSlimeRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(McSlimeMod.id("cube_slime"), "main");
    public static final ModelLayerLocation FACE_LAYER_LOCATION =
            new ModelLayerLocation(McSlimeMod.id("cube_slime_face"), "main");

    private final ModelPart outerBody;
    private final ModelPart innerCore;
    private final ModelPart honeycombCrown;
    private final ModelPart accessoryBow;
    private final ModelPart accessoryCrown;
    private final ModelPart accessoryTopHat;
    private final ModelPart accessoryShades;
    private final ModelPart accessoryBubble;

    public CubeSlimeModel(ModelPart root) {
        super(root);
        this.outerBody = root.getChild("outer_body");
        this.innerCore = root.getChild("inner_core");
        this.honeycombCrown = root.getChild("honeycomb_crown");
        this.accessoryBow = root.getChild("acc_bow");
        this.accessoryCrown = root.getChild("acc_crown");
        this.accessoryTopHat = root.getChild("acc_top_hat");
        this.accessoryShades = root.getChild("acc_shades");
        this.accessoryBubble = root.getChild("acc_bubble");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Outer translucent jelly cube: 12x12x12 -> UV (0..47, 0..23)
        root.addOrReplaceChild("outer_body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, 12.0F, -6.0F, 12.0F, 12.0F, 12.0F),
                PartPose.ZERO);

        // Inner solid jelly core: 9x9x9 -> UV (0..35, 24..41)
        root.addOrReplaceChild("inner_core",
                CubeListBuilder.create().texOffs(0, 24).addBox(-4.5F, 13.5F, -4.5F, 9.0F, 9.0F, 9.0F),
                PartPose.ZERO);

        // 3D Honeycomb crown: 8x3x8 -> UV (0..31, 42..52)
        root.addOrReplaceChild("honeycomb_crown",
                CubeListBuilder.create().texOffs(0, 42).addBox(-4.0F, 9.0F, -4.0F, 8.0F, 3.0F, 8.0F),
                PartPose.ZERO);

        // Wearable 3D Fashion Accessories (non-overlapping 64x64 regions)
        root.addOrReplaceChild("acc_bow",
                CubeListBuilder.create()
                        .texOffs(36, 24).addBox(-5.0F, 9.8F, -1.5F, 4.0F, 2.0F, 2.0F)
                        .texOffs(36, 24).addBox(1.0F, 9.8F, -1.5F, 4.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("acc_crown",
                CubeListBuilder.create().texOffs(0, 53).addBox(-3.0F, 9.0F, -3.0F, 6.0F, 3.0F, 6.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("acc_top_hat",
                CubeListBuilder.create()
                        .texOffs(32, 42).addBox(-4.0F, 11.0F, -4.0F, 8.0F, 1.0F, 8.0F)
                        .texOffs(32, 51).addBox(-3.0F, 7.0F, -3.0F, 6.0F, 4.0F, 6.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("acc_shades",
                CubeListBuilder.create()
                        .texOffs(36, 28).addBox(-5.0F, 15.0F, -6.5F, 4.0F, 2.0F, 1.0F)
                        .texOffs(36, 28).addBox(1.0F, 15.0F, -6.5F, 4.0F, 2.0F, 1.0F)
                        .texOffs(36, 31).addBox(-1.0F, 15.5F, -6.5F, 2.0F, 1.0F, 1.0F),
                PartPose.ZERO);

        // Hydro Bubble dome protecting Puddle Slimes on dry land (inflated outer shell)
        root.addOrReplaceChild("acc_bubble",
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, 12.0F, -6.0F, 12.0F, 12.0F, 12.0F, new CubeDeformation(1.6F)),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createFaceLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Maps the central 12x12 region (u=2..14, v=2..14) of each 16x16 face_<key>.png onto the front (-Z) cube face!
        root.addOrReplaceChild("face_quad",
                CubeListBuilder.create().texOffs(2, 2).addBox(-6.0F, 12.0F, -6.06F, 12.0F, 12.0F, 0.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    public static class FaceModel extends EntityModel<CubeSlimeRenderState> {
        public FaceModel(ModelPart root) {
            super(root);
        }
    }

    @Override
    public void setupAnim(CubeSlimeRenderState state) {
        super.setupAnim(state);
        boolean hasHoneycomb = state.species == SlimeSpecies.HONEY || state.secondarySpecies == SlimeSpecies.HONEY;
        this.honeycombCrown.visible = hasHoneycomb && !state.isTarr;

        FashionAccessory acc = state.accessory;
        this.accessoryBow.visible = (acc == FashionAccessory.RIBBON_BOW || acc == FashionAccessory.FLOWER_CROWN);
        this.accessoryCrown.visible = (acc == FashionAccessory.MINI_CROWN);
        this.accessoryTopHat.visible = (acc == FashionAccessory.TOP_HAT);
        this.accessoryShades.visible = (acc == FashionAccessory.SUNGLASSES);
        this.accessoryBubble.visible = (acc == FashionAccessory.HYDRO_BUBBLE);
    }
}
