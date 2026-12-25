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

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Live 3D BlockEntityRenderer for Auto-Feeder & Plort Collector towers:
 * - Renders stored food/plort 3D icons and counts directly on the dark-blue screen panels (#port_ring):
 *   - AUTO_FEEDER: 1 dark-blue screen panel on FACING (y=1.0625, z=+0.485).
 *   - PLORT_COLLECTOR: the two capsule screens of the corner (L-shaped) SR2 collector (plort icon + count, or a grey X when empty).
 * - Also renders a rotating 3D preview above the top chute/dome with dispense/suction pulse animations.
 */
public class DynamicZoneDeviceRenderer implements BlockEntityRenderer<DynamicZoneBlockEntity, DynamicZoneDeviceRenderer.RenderState> {
    /** 16×8: left 8×8 = SR2's grey X on the dark icon square (empty slot), right = the plain square (under a plort icon). */
    private static final Identifier SCREEN_ICONS = com.pryuan.mcslime.McSlimeMod.id("textures/block/device_screen_icons.png");
    /** 16×8: left 8×8 = the Music Box's big speaker cone (6 px round), right = its tweeter cone (4 px round). */
    private static final Identifier SPEAKER_CONES = com.pryuan.mcslime.McSlimeMod.id("textures/block/music_box_speaker.png");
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
        /** Extra turn for a device hung diagonally on a corner (DynamicZoneBlock.DIAG): 45, else 0. */
        public float diagDeg;
        public int tierLevel = 1;
        public boolean twin;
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
                be.getBlockPos().getX() - 1.5, be.getBlockPos().getY(), be.getBlockPos().getZ() - 1.5,
                be.getBlockPos().getX() + 2.5, be.getBlockPos().getY() + 3.6, be.getBlockPos().getZ() + 2.5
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
        if (be.getBlockState().getBlock() instanceof DynamicZoneBlock zone && zone.isThreeBlockTower()
                && be.getBlockState().getValue(DynamicZoneBlock.PART) == DynamicZoneBlock.TowerPart.SINGLE) {
            state.kind = null;   // a tower one block high (old saves only) has no slab, so nothing to draw a screen on
            state.slots.clear();
            return;
        }
        state.diagDeg = be.getBlockState().hasProperty(DynamicZoneBlock.DIAG) && be.getBlockState().getValue(DynamicZoneBlock.DIAG) ? 45.0F : 0.0F;
        state.facing = be.getBlockState().hasProperty(DynamicZoneBlock.FACING)
                ? be.getBlockState().getValue(DynamicZoneBlock.FACING) : Direction.SOUTH;
        state.tierLevel = be.getTier().getLevel();
        state.twin = be.getBlockState().hasProperty(DynamicZoneBlock.TWIN) && be.getBlockState().getValue(DynamicZoneBlock.TWIN);
        state.maxPlortTypes = be.getMaxPlortTypes();
        state.slots.clear();
        if (state.kind == DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX) {
            long gt = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
            long start = be.getMusicStartTick();
            state.animTime = start == DynamicZoneBlockEntity.NO_MUSIC || gt < start
                    ? -1.0F : ((gt - start) + partialTick) / 20.0F;   // seconds into the song, -1 = silent
            return;
        }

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
            case HARVESTER -> 4;   // the 2x2 grid on its screen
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
        if (state.kind == DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX) {
            drawSpeakers(poseStack, collector, state);
            return;
        }
        if (state.kind != DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER
                && state.kind != DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR
                && state.kind != DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            return;
        }

        int light = state.lightCoords;
        float pulse = state.actionPulse;
        float t = state.animTime;

        if (state.kind == DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER) {
            // SR2-style Auto-Feeder: one screen in the slab behind the round body (model x 3..13, front z = 6 px): icon square centre y = 1.8125,
            // count row y = 1.625 above the base block; the speed pill under it is painted (lit bars = tier).
            float scaleBoost = 1.0F + pulse * 0.22F;
            drawCollectorScreen(poseStack, collector, dirToYRot(state.facing) + state.diagDeg, 0.0F, -0.121F, 0.0F, 1.8125F, 1.6250F,
                    state.slots.isEmpty() ? List.of() : List.of(state.slots.getFirst()), light, scaleBoost);
        } else if (state.kind == DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            // Crop Harvester (model harvester.json): its slime mouth faces the garden; the screen faces out (FACING,
            // model -z, front 6 px out from the centre) with 2x2 cream cells like an inventory: each shows one kind of
            // crop it has collected and how many (user 2026-12-10: "a place that shows the crops it got and how many").
            float scaleBoost = 1.0F + Mth.sin(pulse * (float) Math.PI) * 0.15F;
            drawHarvesterGrid(poseStack, collector, dirToYRot(state.facing), state.slots, scaleBoost);
        } else {
            // SR2 Plort Collector wrapped around a corral corner (an L): capsule A faces the device's facing, its screen
            // front at model (8, z 6); capsule B faces the right-hand side, its screen front at model (x 22, z -8).
            // Screen A shows plort type 0, screen B type 1; an empty screen shows SR2's grey X and "x0".
            float rot = dirToYRot(state.facing);
            float scaleBoost = 1.0F + Mth.sin(pulse * (float) Math.PI) * 0.25F;
            for (int screen = 0; screen < 2; screen++) {
                List<SlotVisual> shown = screen < state.slots.size() ? List.of(state.slots.get(screen)) : List.of();
                if (state.twin) {   // fallback: the two capsules side by side (model x -6..4 and 12..22, front z = 6 px)
                    drawCollectorScreen(poseStack, collector, rot, screen == 0 ? -0.5625F : 0.5625F, -0.121F, 0.0F, 1.75F, 1.40F, shown, light, scaleBoost);
                } else if (screen == 0) {
                    drawCollectorScreen(poseStack, collector, rot, 0.0F, -0.121F, 0.0F, 1.75F, 1.40F, shown, light, scaleBoost);
                } else {
                    drawCollectorScreen(poseStack, collector, rot, 0.879F, -1.0F, 90.0F, 1.75F, 1.40F, shown, light, scaleBoost);
                }
            }
        }
    }

    /** The harvester's 2x2 crop grid: cell centres x -2.5 / +2.5 px from the middle, y 11.5 (top) / 6.5 px. */
    private void drawHarvesterGrid(PoseStack poseStack, SubmitNodeCollector collector, float yRotDeg, List<SlotVisual> slots, float scaleBoost) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, yRotDeg);
        poseStack.translate(0.0, 0.0, 0.379);
        for (int i = 0; i < Math.min(4, slots.size()); i++) {
            float x = (i % 2 == 0 ? -2.5F : 2.5F) / 16.0F, y = (i < 2 ? 11.5F : 6.5F) / 16.0F;
            SlotVisual sv = slots.get(i);
            poseStack.pushPose();
            poseStack.translate(x - 0.3F / 16.0F, y + 0.2F / 16.0F, 0.004);
            float sc = 0.15F * scaleBoost;
            poseStack.scale(sc, sc, 0.02F);
            sv.icon.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);   // the screen is lit
            poseStack.popPose();
            poseStack.pushPose();   // count, bottom-right of the cell like an inventory slot
            poseStack.translate(x + 1.4F / 16.0F, y - 0.35F / 16.0F, 0.008);
            float s = 1.0F / 128.0F;
            poseStack.scale(s, -s, s);
            FormattedCharSequence seq = Component.literal(String.valueOf(sv.count)).getVisualOrderText();
            collector.submitText(poseStack, -font.width(seq), 0.0F, seq, false, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, 0xFF2B2E40, 0, 0);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /**
     * A capsule's screen card. In the device's frame (rotated to its facing, origin at its block centre) the screen's
     * front is at (offX, offZ), turned {@code turnDeg} more (90 = facing the device's right-hand side).
     * Icon square centre {@code iconY} above the base block, count row {@code textY}.
     */
    private void drawCollectorScreen(PoseStack poseStack, SubmitNodeCollector collector, float yRotDeg, float offX, float offZ,
                                     float turnDeg, float iconY, float textY, List<SlotVisual> shown, int light, float scaleBoost) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, yRotDeg);
        poseStack.translate(offX, 0.0, offZ);
        poseStack.rotateDegrees(Axis.YP, turnDeg);
        drawIconSquare(poseStack, collector, iconY, shown.isEmpty(), light);
        if (shown.isEmpty()) {
            drawLabel(poseStack, collector, "x0", 0.0F, textY - 0.05F, 1.0F / 64.0F, 0xFF2B2E40, light);
        } else {
            int n = shown.size();
            float size = n == 1 ? 0.30F : 0.17F;
            for (int i = 0; i < n; i++) {
                float x = n == 1 ? 0.0F : (i == 0 ? -0.09F : 0.09F);
                SlotVisual sv = shown.get(i);
                poseStack.pushPose();
                poseStack.translate(x, iconY, 0.004);
                float sc = size * scaleBoost;
                poseStack.scale(sc, sc, 0.04F);
                sv.icon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
                drawLabel(poseStack, collector, "x" + sv.count, x, textY - 0.05F, n == 1 ? 1.0F / 64.0F : 1.0F / 96.0F, 0xFF2B2E40, light);
            }
        }
        poseStack.popPose();
    }

    /**
     * The Music Box's two speaker cones, pumping on the song's own drum hits (MusicBoxBeats: the big speaker on the
     * kicks, the tweeter on the lighter hits), timed from the tick the server started the song; still when it is silent. Static model: speaker rings with dark holes at model (8, y 21, front z 11) and (8, y 11, front z 10);
     * the cones sit just in front of the holes and bulge out up to 1 px on each beat, the big one growing 14 %,
     * the small one 28 % (so its 4 px cone visibly pumps too).
     */
    private static void drawSpeakers(PoseStack poseStack, SubmitNodeCollector collector, RenderState state) {
        float t = state.animTime;
        float kick = MusicBoxBeats.pump(MusicBoxBeats.KICK, t);
        float off = MusicBoxBeats.pump(MusicBoxBeats.HAT, t);
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, dirToYRot(state.facing) + state.diagDeg);
        drawCone(poseStack, collector, 1.0F + 21.0F / 16.0F, 11.0F / 16.0F - 0.5F, kick, 0.14F, 0.0F, state.lightCoords);
        drawCone(poseStack, collector, 1.0F + 11.0F / 16.0F, 10.0F / 16.0F - 0.5F, off, 0.28F, 0.5F, state.lightCoords);
        poseStack.popPose();
    }

    /** One 8×8 px cell of SPEAKER_CONES (0.5 blocks), centred at height y, front plane z, starting at texture u {@code u0}. */
    private static void drawCone(PoseStack poseStack, SubmitNodeCollector collector, float y, float z, float beat, float grow,
                                 float u0, int light) {
        float h = 0.25F * (1.0F + grow * beat);
        float zz = z + 0.004F + beat * (1.0F / 16.0F);   // just in front of the dark hole at rest
        float u1 = u0 + 0.5F;
        // the entity shader would shade a sideways quad darker than the block faces around it: give it an upward
        // normal (fully lit) and bake in the block renderer's 0.8 shade for a north/south face instead
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(SPEAKER_CONES), (pose, vc) -> {
            litVertex(pose, vc, -h, y - h, zz, u0, 1.0F, light);
            litVertex(pose, vc, h, y - h, zz, u1, 1.0F, light);
            litVertex(pose, vc, h, y + h, zz, u1, 0.0F, light);
            litVertex(pose, vc, -h, y + h, zz, u0, 0.0F, light);
        });
    }

    private static void litVertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, int light) {
        vc.addVertex(pose, x, y, z).setColor(0.8F, 0.8F, 0.8F, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** The 6×6 px dark icon square (8×8 tile with a clear 1 px rim = 0.5 blocks), drawn just in front of the painted one. */
    private static void drawIconSquare(PoseStack poseStack, SubmitNodeCollector collector, float iconY, boolean empty, int light) {
        float h = 0.25F, z = 0.002F;
        float u0 = empty ? 0.0F : 0.5F, u1 = u0 + 0.5F;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(SCREEN_ICONS), (pose, vc) -> {
            vertex(pose, vc, -h, iconY - h, z, u0, 1.0F, light);
            vertex(pose, vc, h, iconY - h, z, u1, 1.0F, light);
            vertex(pose, vc, h, iconY + h, z, u1, 0.0F, light);
            vertex(pose, vc, -h, iconY + h, z, u0, 0.0F, light);
        });
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, int light) {
        vc.addVertex(pose, x, y, z).setColor(1.0F, 1.0F, 1.0F, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 0, 1);
    }

    private void drawLabel(PoseStack poseStack, SubmitNodeCollector collector, String label, float x, float y, float scale, int color, int light) {
        poseStack.pushPose();
        poseStack.translate(x, y + 8 * scale / 2, 0.006);
        poseStack.scale(scale, -scale, scale);
        FormattedCharSequence seq = Component.literal(label).getVisualOrderText();
        collector.submitText(poseStack, -font.width(seq) / 2.0F, 0.0F, seq, false, Font.DisplayMode.POLYGON_OFFSET, light, color, 0, 0);
        poseStack.popPose();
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
