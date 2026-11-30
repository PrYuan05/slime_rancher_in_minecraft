package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PlortMarketBoardBlock;
import com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity;
import com.pryuan.mcslime.block.PlortPriceSignBlock;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Live BlockEntityRenderer for PlortMarketBoardBlock & PlortPriceSignBlock (per Partner's machines_plan.md §2).
 * Renders crisp flat plort & emerald item icons plus vanilla-font price & trend arrows directly on the board/sign face!
 */
public class PlortMarketDisplayRenderer implements BlockEntityRenderer<PlortMarketDisplayBlockEntity, PlortMarketDisplayRenderer.RenderState> {
    private final Font font;
    private final ItemModelResolver itemModelResolver;

    public PlortMarketDisplayRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.SOUTH;
        public boolean isSign = false;
        public int price = 2;
        public int trend = 0;
        public final ItemStackRenderState plortIcon = new ItemStackRenderState();
        public final ItemStackRenderState emeraldIcon = new ItemStackRenderState();
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public void extractRenderState(
            PlortMarketDisplayBlockEntity be,
            RenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        if (bs.getBlock() instanceof PlortPriceSignBlock) {
            state.isSign = true;
            state.facing = bs.getValue(PlortPriceSignBlock.FACING);
        } else if (bs.getBlock() instanceof PlortMarketBoardBlock) {
            state.isSign = false;
            state.facing = bs.getValue(PlortMarketBoardBlock.FACING);
        }
        state.price = be.getDisplayPrice();
        state.trend = be.getTrend();

        Item plortItem = BuiltInRegistries.ITEM.getValue(McSlimeMod.id(be.getSpeciesId() + "_plort"));
        ItemStack plortStack = (plortItem != null && plortItem != Items.AIR)
                ? new ItemStack(plortItem)
                : new ItemStack(Items.SLIME_BALL);
        int seed = (int) be.getBlockPos().asLong();
        itemModelResolver.updateForTopItem(state.plortIcon, plortStack, ItemDisplayContext.GUI, be.getLevel(), null, seed);
        itemModelResolver.updateForTopItem(state.emeraldIcon, new ItemStack(Items.EMERALD), ItemDisplayContext.GUI, be.getLevel(), null, seed + 1);
    }

    @Override
    public int getViewDistance() {
        return 24;
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // Move to block center and rotate to face outward along state.facing
        poseStack.translate(0.5, 0.5, 0.5);
        float yRot = switch (state.facing) {
            case SOUTH -> 0.0F;
            case WEST -> -90.0F;
            case NORTH -> 180.0F;
            case EAST -> 90.0F;
            default -> 0.0F;
        };
        poseStack.mulPose(new org.joml.Matrix4f().rotateY((float) Math.toRadians(yRot)));

        // Front face sits at z = -0.5 + thickness (1/16 for board, 2/16 for sign) + tiny offset
        float zFront = -0.5F + (state.isSign ? 2.15F / 16.0F : 1.15F / 16.0F);
        poseStack.translate(0.0, 0.0, zFront);

        int light = state.lightCoords;
        String priceStr = state.price > 99 ? "99+" : String.valueOf(state.price);

        if (state.isSign) {
            // Price Sign: Top row = [Plort] -> [Emerald], Bottom = dark ink large price (1/32 scale)
            poseStack.pushPose();
            poseStack.translate(-0.22, 0.14, 0.008);
            poseStack.scale(0.32F, 0.32F, 0.02F);
            state.plortIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(0.22, 0.14, 0.008);
            poseStack.scale(0.30F, 0.30F, 0.02F);
            state.emeraldIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(0.0, -0.14, 0.01);
            float scale = 1.0F / 32.0F;
            poseStack.scale(scale, -scale, scale);
            FormattedCharSequence text = Component.literal(priceStr).getVisualOrderText();
            float xOff = -font.width(text) / 2.0F;
            collector.submitText(poseStack, xOff, 0.0F, text, false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFF2B1E14, 0, 0);
            poseStack.popPose();
        } else {
            // Price Board (single-item mode): Top = large Plort icon, Bottom = Emerald + chalk price + trend arrow (1/48 scale)
            poseStack.pushPose();
            poseStack.translate(0.0, 0.13, 0.008);
            poseStack.scale(0.42F, 0.42F, 0.02F);
            state.plortIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(-0.22, -0.22, 0.008);
            poseStack.scale(0.20F, 0.20F, 0.02F);
            state.emeraldIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(0.06, -0.16, 0.01);
            float scale = 1.0F / 44.0F;
            poseStack.scale(scale, -scale, scale);
            String arrow = state.trend > 0 ? " ▲" : (state.trend < 0 ? " ▼" : " -");
            int color = state.trend > 0 ? 0xFF7CF27C : (state.trend < 0 ? 0xFFFF6E6E : 0xFFE8EFE8);
            FormattedCharSequence text = Component.literal(priceStr + arrow).getVisualOrderText();
            float xOff = -font.width(text) / 2.0F;
            collector.submitText(poseStack, xOff, 0.0F, text, false, Font.DisplayMode.POLYGON_OFFSET, light, color, 0, 0);
            poseStack.popPose();
        }

        poseStack.popPose();
    }
}
