package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.slime.FashionAccessory;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Cube Slimes-inspired 3D model:
 * - Inner opaque jelly core + outer glossy cube shell
 * - Optional 3D Honeycomb Crown (Honey & Honey Largos)
 * - Optional 3D Wearable Fashion Accessories (Ribbon Bow, Sunglasses, Mini Crown, Top Hat, Hydro Bubble!)
 */
public class CubeSlimeModel extends EntityModel<CubeSlimeRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(McSlimeMod.id("cube_slime"), "main");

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

        // Outer translucent jelly cube (12x12x12 centered)
        root.addOrReplaceChild("outer_body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, 12.0F, -6.0F, 12.0F, 12.0F, 12.0F),
                PartPose.ZERO);

        // Inner solid jelly core (9x9x9)
        root.addOrReplaceChild("inner_core",
                CubeListBuilder.create().texOffs(32, 0).addBox(-4.5F, 13.5F, -4.5F, 9.0F, 9.0F, 9.0F),
                PartPose.ZERO);

        // 3D Honeycomb crown for Honey Slimes & Honey Largos
        root.addOrReplaceChild("honeycomb_crown",
                CubeListBuilder.create().texOffs(0, 32).addBox(-4.0F, 9.0F, -4.0F, 8.0F, 3.0F, 8.0F),
                PartPose.ZERO);

        // Wearable 3D Fashion Accessories
        root.addOrReplaceChild("acc_bow",
                CubeListBuilder.create()
                        .texOffs(32, 32).addBox(-5.0F, 9.5F, -1.5F, 4.0F, 2.5F, 2.0F)
                        .texOffs(32, 32).addBox(1.0F, 9.5F, -1.5F, 4.0F, 2.5F, 2.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("acc_crown",
                CubeListBuilder.create().texOffs(0, 32).addBox(-3.5F, 8.5F, -3.5F, 7.0F, 3.5F, 7.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("acc_top_hat",
                CubeListBuilder.create()
                        .texOffs(32, 32).addBox(-5.0F, 10.5F, -5.0F, 10.0F, 1.5F, 10.0F)
                        .texOffs(32, 32).addBox(-3.5F, 5.5F, -3.5F, 7.0F, 5.0F, 7.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("acc_shades",
                CubeListBuilder.create()
                        .texOffs(32, 32).addBox(-5.0F, 15.0F, -6.6F, 4.0F, 2.5F, 1.0F)
                        .texOffs(32, 32).addBox(1.0F, 15.0F, -6.6F, 4.0F, 2.5F, 1.0F)
                        .texOffs(32, 32).addBox(-1.0F, 15.5F, -6.6F, 2.0F, 1.0F, 1.0F),
                PartPose.ZERO);

        // Hydro Bubble dome protecting Puddle Slimes on dry land!
        root.addOrReplaceChild("acc_bubble",
                CubeListBuilder.create().texOffs(0, 0).addBox(-7.5F, 10.5F, -7.5F, 15.0F, 14.5F, 15.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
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
