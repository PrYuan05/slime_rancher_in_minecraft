package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.GordoSnareBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The food someone put into a Gordo snare, on the lamp in the middle of its plate: the very model that lies on the ground when it is dropped, in the
 * same size, so whatever goes in is what one sees. The snare itself is its block model (docs/art_spec_v7/facilities/build_small_gadgets.py).
 */
public class GordoSnareRenderer implements BlockEntityRenderer<GordoSnareBlockEntity, GordoSnareRenderer.State> {
    /** The lamp is a low dome, 4.77 px high in the middle and 4.47 at its rim: a food with a flat foot touches it all round, and the middle is inside it. */
    private static final float LAMP = 4.5F / 16.0F;
    /** Ash has no solid model. Its picture is drawn as wide as the lamp, twice, crossed: one never sees only its thin edge. */
    private static final float PICTURE = 0.72F;
    /** The empty row of pixels under such a picture, at the half size things have on the ground. */
    private static final float EMPTY_ROW = 0.5F / 16.0F;

    private final ItemModelResolver items;

    public GordoSnareRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        final ItemStackRenderState food = new ItemStackRenderState();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GordoSnareBlockEntity snare, State state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(snare, state, partialTick, cameraPos, crumblingOverlay);
        if (snare.baitItem() == null) return;
        items.updateForTopItem(state.food, new ItemStack(snare.baitItem()), ItemDisplayContext.GROUND, snare.getLevel(), null, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.food.isEmpty()) return;
        AABB size = state.food.getModelBoundingBox();
        boolean picture = size.getZsize() < 0.05;
        poseStack.pushPose();
        if (picture) {
            poseStack.translate(0.5F, LAMP - PICTURE * ((float) size.minY + EMPTY_ROW), 0.5F);
            poseStack.scale(PICTURE, PICTURE, PICTURE);
            poseStack.rotateDegrees(Axis.YP, 45.0F);
            state.food.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.rotateDegrees(Axis.YP, 90.0F);
        } else {
            poseStack.translate(0.5F, LAMP - (float) size.minY, 0.5F);
        }
        state.food.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
