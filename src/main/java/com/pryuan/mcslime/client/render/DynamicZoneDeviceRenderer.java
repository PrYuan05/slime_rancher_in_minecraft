package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.DynamicZoneBlock;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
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
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Live 3D BlockEntityRenderer for Auto-Feeder & Plort Collector towers:
 * - Renders stored food/plort 3D icons and counts directly on the dark-blue screen panels (#port_ring):
 *   - AUTO_FEEDER: 1 dark-blue screen panel on FACING (y=1.0625, z=+0.485).
 *   - PLORT_COLLECTOR: dark-blue screen panel(s) matching tier (Lv.1: front; Lv.2: front + opposite; Lv.3: all 4 sides, y=1.125, z=+0.485).
 * - Also renders a rotating 3D preview above the top chute/dome with dispense/suction pulse animations.
 */
public class DynamicZoneDeviceRenderer implements BlockEntityRenderer<DynamicZoneBlockEntity, DynamicZoneDeviceRenderer.RenderState> {
    private final Font font;
    private final ItemModelResolver itemModelResolver;

    public DynamicZoneDeviceRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class SlotVisual {
        public final ItemStackRenderState icon = new ItemStackRenderState();
        public int count;
    }

    public static class RenderState extends BlockEntityRenderState {
        public DynamicZoneBlockEntity.DeviceKind kind = DynamicZoneBlockEntity.DeviceKind.SPRINKLER;
        public Direction facing = Direction.SOUTH;
        public int tierLevel = 1;
        public int maxPlortTypes = 1;
        public float animTime = 0.0F;
        public float actionPulse = 0.0F;
        public int actionKind = DynamicZoneBlockEntity.ACTION_NONE;
        public final List<SlotVisual> slots = new ArrayList<>();
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(DynamicZoneBlockEntity be) {
        return new AABB(
                be.getBlockPos().getX() - 0.5, be.getBlockPos().getY(), be.getBlockPos().getZ() - 0.5,
                be.getBlockPos().getX() + 1.5, be.getBlockPos().getY() + 3.6, be.getBlockPos().getZ() + 1.5
        );
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public void extractRenderState(
            DynamicZoneBlockEntity be,
            RenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay
    ) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.kind = be.getDeviceKind();
        state.facing = be.getBlockState().hasProperty(DynamicZoneBlock.FACING)
                ? be.getBlockState().getValue(DynamicZoneBlock.FACING) : Direction.SOUTH;
        state.tierLevel = be.getTier().getLevel();
        state.maxPlortTypes = be.getMaxPlortTypes();
        state.slots.clear();

        if (state.kind != DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER
                && state.kind != DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR
                && state.kind != DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            return;
        }

        long gt = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.animTime = (gt % 24000L) + partialTick;
        long elapsed = gt - be.getLastActionTick();
        if (elapsed >= 0 && elapsed < 16) {
            state.actionPulse = Math.max(0.0F, 1.0F - (elapsed + partialTick) / 16.0F);
            state.actionKind = be.getLastActionKind();
        } else {
            state.actionPulse = 0.0F;
            state.actionKind = DynamicZoneBlockEntity.ACTION_NONE;
        }

        var entries = be.getDisplayEntries();
        int seed = (int) be.getBlockPos().asLong();
        int maxShow = switch (state.kind) {
            case PLORT_COLLECTOR -> state.maxPlortTypes;
            case HARVESTER -> Math.min(3, state.tierLevel + 1);
            default -> 1;
        };
        for (int i = 0; i < Math.min(entries.size(), maxShow); i++) {
            var e = entries.get(i);
            SlotVisual sv = new SlotVisual();
            sv.count = e.count();
            itemModelResolver.updateForTopItem(sv.icon, e.icon(), ItemDisplayContext.GUI, be.getLevel(), null, seed + i * 17);
            state.slots.add(sv);
        }
    }

    private static float dirToYRot(Direction dir) {
        return switch (dir) {
            case SOUTH -> 0.0F;
            case EAST -> 90.0F;
            case NORTH -> 180.0F;
            case WEST -> -90.0F;
            default -> 0.0F;
        };
    }

    /** Returns the ordered horizontal faces that actually have dark-blue screen panels for a given tier. */
    public static Direction[] panelFacesFor(Direction front, int tierLevel) {
        if (tierLevel >= 3) {
            return new Direction[]{front, front.getClockWise(), front.getOpposite(), front.getCounterClockWise()};
        }
        if (tierLevel == 2) {
            return new Direction[]{front, front.getOpposite()};
        }
        return new Direction[]{front};
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.kind != DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER
                && state.kind != DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR
                && state.kind != DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            return;
        }

        int light = state.lightCoords;
        float pulse = state.actionPulse;
        float t = state.animTime;

        if (state.kind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER) {
            // Auto-Feeder has 1 dark-blue framed screen panel on FACING (y ∈ [0.8125, 1.3125], center y = 1.0625, z = 0.46875)
            float frontRot = dirToYRot(state.facing);
            if (state.slots.isEmpty()) {
                drawScreenPanel(poseStack, collector, frontRot, 1.0625F, null, "0", 0xFF8FA4BA, light, 0.0F, 1.0F, 0.30F);
                return;
            }
            SlotVisual food = state.slots.getFirst();
            float hop = pulse > 0.0F ? Mth.sin(pulse * (float) Math.PI) * 0.12F : 0.0F;
            float scaleBoost = 1.0F + pulse * 0.22F;

            drawScreenPanel(poseStack, collector, frontRot, 1.0625F, food.icon, "x" + food.count, 0xFFFFF5D0, light, hop * 0.25F, scaleBoost, 0.28F);
        } else if (state.kind == DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            // 1-block Crop Harvester: show crop icon & count on the 3 non-nozzle faces (opposite, left, right)
            Direction[] sides = new Direction[]{state.facing.getOpposite(), state.facing.getClockWise(), state.facing.getCounterClockWise()};
            float scaleBoost = 1.0F + Mth.sin(pulse * (float) Math.PI) * 0.22F;
            for (int i = 0; i < sides.length; i++) {
                float rot = dirToYRot(sides[i]);
                if (i < state.slots.size()) {
                    SlotVisual sv = state.slots.get(i);
                    drawScreenPanel(poseStack, collector, rot, 0.48F, 0.365F, sv.icon, "x" + sv.count, 0xFF9EFFC8, light, 0.0F, scaleBoost, 0.28F);
                } else if (i == 0) {
                    drawScreenPanel(poseStack, collector, rot, 0.48F, 0.365F, null, "0", 0xFF7D93A8, light, 0.0F, 1.0F, 0.28F);
                }
            }
        } else {
            // Plort Collector: Lv.1 = 1 panel (front), Lv.2 = 2 panels (front + opposite), Lv.3 = 4 panels (all 4 sides)
            // Dark-blue screen panel: y ∈ [0.8125, 1.4375], center y = 1.125, z = 0.46875
            Direction[] activeFaces = panelFacesFor(state.facing, state.tierLevel);
            float scaleBoost = 1.0F + Mth.sin(pulse * (float) Math.PI) * 0.25F;

            for (int i = 0; i < activeFaces.length; i++) {
                float rot = dirToYRot(activeFaces[i]);
                if (i < state.slots.size()) {
                    SlotVisual sv = state.slots.get(i);
                    drawScreenPanel(poseStack, collector, rot, 1.125F, sv.icon, "x" + sv.count, 0xFF8EEBFF, light, 0.0F, scaleBoost, 0.34F);
                } else {
                    drawScreenPanel(poseStack, collector, rot, 1.125F, null, "0", 0xFF7D93A8, light, 0.0F, 1.0F, 0.34F);
                }
            }
        }
    }

    /** Renders the item icon & count directly on the dark-blue screen panel (#port_ring, front face at z = +0.46875). */
    private void drawScreenPanel(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            float yRotDeg,
            float panelCenterY,
            @Nullable ItemStackRenderState icon,
            String label,
            int textColor,
            int light,
            float yHop,
            float scaleBoost,
            float iconSize
    ) {
        drawScreenPanel(poseStack, collector, yRotDeg, panelCenterY, 0.482F, icon, label, textColor, light, yHop, scaleBoost, iconSize);
    }

    private void drawScreenPanel(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            float yRotDeg,
            float panelCenterY,
            float panelZ,
            @Nullable ItemStackRenderState icon,
            String label,
            int textColor,
            int light,
            float yHop,
            float scaleBoost,
            float iconSize
    ) {
        poseStack.pushPose();
        poseStack.translate(0.5, panelCenterY, 0.5);
        poseStack.rotateDegrees(Axis.YP, yRotDeg);
        poseStack.translate(0.0, 0.0, panelZ);

        if (icon != null) {
            poseStack.pushPose();
            poseStack.translate(0.0, 0.055 + yHop, 0.008);
            float sc = iconSize * scaleBoost;
            poseStack.scale(sc, sc, 0.04F);
            icon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }

        poseStack.pushPose();
        poseStack.translate(0.0, icon != null ? -0.135 : 0.035, 0.015);
        float textScale = 1.0F / 56.0F;
        poseStack.scale(textScale, -textScale, textScale);
        FormattedCharSequence seq = Component.literal(label).getVisualOrderText();
        float x = -font.width(seq) / 2.0F;
        collector.submitText(poseStack, x, 0.0F, seq, true, Font.DisplayMode.POLYGON_OFFSET, light, textColor, 0, 0);
        poseStack.popPose();

        poseStack.popPose();
    }
}
