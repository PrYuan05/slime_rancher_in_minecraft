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
 * What changes on the ranch's zone machines, drawn onto the models of docs/art_spec_v7/facilities/build_ranch_machines.py:
 * the feeder's and the collector's screens (icon and count, a grey X when empty), the harvester's four cells and the music box's beating speakers.
 */
public class DynamicZoneDeviceRenderer implements BlockEntityRenderer<DynamicZoneBlockEntity, DynamicZoneDeviceRenderer.RenderState> {
    /** 16×16: SR2's grey X in the middle of the upper left 8×8, for an empty slot; the dark icon square under it is the model's. */
    private static final Identifier SCREEN_ICONS = com.pryuan.mcslime.McSlimeMod.id("textures/block/device_screen_icons.png");
    /** 16×16: the music box's big speaker cone, 5 px round, at (0, 0), its tweeter's, 3 px, at (8, 0); the same as on the model behind them. */
    private static final Identifier SPEAKER_CONES = com.pryuan.mcslime.McSlimeMod.id("textures/block/music_box_speaker.png");
    /** Where the slab behind the round body has its screen, in blocks from the machine's middle: the glass, and over the ground the icon and the count. */
    private static final float SCREEN_Z = 7.5F / 16.0F - 0.5F + 0.004F, ICON_Y = 30.0F / 16.0F, FEEDER_COUNT_Y = 25.5F / 16.0F, COLLECTOR_COUNT_Y = 25.0F / 16.0F;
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
            // one screen in the slab behind the round body; the row of bars under it is painted (lit bars = tier)
            float scaleBoost = 1.0F + pulse * 0.22F;
            drawCollectorScreen(poseStack, collector, dirToYRot(state.facing) + state.diagDeg, 0.0F, SCREEN_Z, 0.0F, FEEDER_COUNT_Y,
                    state.slots.isEmpty() ? List.of() : List.of(state.slots.getFirst()), light, scaleBoost);
        } else if (state.kind == DynamicZoneBlockEntity.DeviceKind.HARVESTER) {
            // Crop Harvester (model harvester.json): its slime mouth faces the garden; the screen faces out (FACING,
            // model -z, front 7.9 px out from the centre) with 2x2 cream cells like an inventory: each shows one kind of
            // crop it has collected and how many (user 2026-12-10: "a place that shows the crops it got and how many").
            float scaleBoost = 1.0F + Mth.sin(pulse * (float) Math.PI) * 0.15F;
            drawHarvesterGrid(poseStack, collector, dirToYRot(state.facing), state.slots, scaleBoost);
        } else {
            // SR2's Plort Collector round a corral's corner (an L): body A faces the device's facing, its glass at model
            // (8, z 7.5); body B faces the right-hand side, its glass at model (x 23.5, z -8).
            // Screen A shows plort type 0, screen B type 1; an empty screen shows SR2's grey X and "x0".
            float rot = dirToYRot(state.facing);
            float scaleBoost = 1.0F + Mth.sin(pulse * (float) Math.PI) * 0.25F;
            for (int screen = 0; screen < 2; screen++) {
                List<SlotVisual> shown = screen < state.slots.size() ? List.of(state.slots.get(screen)) : List.of();
                if (state.twin) {   // where no corner fits: the two bodies side by side, round model x -1 and 17
                    drawCollectorScreen(poseStack, collector, rot, screen == 0 ? -0.5625F : 0.5625F, SCREEN_Z, 0.0F, COLLECTOR_COUNT_Y, shown, light, scaleBoost);
                } else if (screen == 0) {
                    drawCollectorScreen(poseStack, collector, rot, 0.0F, SCREEN_Z, 0.0F, COLLECTOR_COUNT_Y, shown, light, scaleBoost);
                } else {
                    drawCollectorScreen(poseStack, collector, rot, SCREEN_Z + 1.0F, -1.0F, 90.0F, COLLECTOR_COUNT_Y, shown, light, scaleBoost);
                }
            }
        }
    }

    /**
     * For an item on a screen: its front gets the light of a side that looks up. Else the entity shader darkens it by the way the machine looks, by
     * half towards the east and the west.
     */
    static void faceUp(PoseStack poseStack) {
        poseStack.last().normal().rotateX(-Mth.HALF_PI);
    }

    /** The harvester's 2x2 crop grid: cell centres x -2.5 / +2.5 px from the middle, y 16.5 (top) / 11.5 px. */
    private void drawHarvesterGrid(PoseStack poseStack, SubmitNodeCollector collector, float yRotDeg, List<SlotVisual> slots, float scaleBoost) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, yRotDeg);
        poseStack.translate(0.0, 0.0, 7.9 / 16.0 + 0.004);
        for (int i = 0; i < Math.min(4, slots.size()); i++) {
            float x = (i % 2 == 0 ? -2.5F : 2.5F) / 16.0F, y = (i < 2 ? 16.5F : 11.5F) / 16.0F;
            SlotVisual sv = slots.get(i);
            poseStack.pushPose();
            poseStack.translate(x - 0.35F / 16.0F, y + 0.5F / 16.0F, 0.004);
            float sc = 0.125F * scaleBoost;
            poseStack.scale(sc, sc, 0.02F);
            faceUp(poseStack);
            sv.icon.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);   // the screen is lit
            poseStack.popPose();
            poseStack.pushPose();   // count, bottom-right of the cell like an inventory slot
            poseStack.translate(x + 1.4F / 16.0F, y - 0.5F / 16.0F, 0.008);
            float s = 1.0F / 128.0F;
            poseStack.scale(s, -s, s);
            FormattedCharSequence seq = Component.literal(String.valueOf(sv.count)).getVisualOrderText();
            collector.submitText(poseStack, -font.width(seq), 0.0F, seq, false, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, 0xFF2B2E40, 0, 0);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /**
     * A body's screen card. In the device's frame (rotated to its facing, origin at its block centre) the screen's
     * front is at (offX, offZ), turned {@code turnDeg} more (90 = facing the device's right-hand side).
     * The icon square's middle lies {@link #ICON_Y} over the base block's floor, the count's middle {@code countY}.
     */
    private void drawCollectorScreen(PoseStack poseStack, SubmitNodeCollector collector, float yRotDeg, float offX, float offZ,
                                     float turnDeg, float countY, List<SlotVisual> shown, int light, float scaleBoost) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, yRotDeg);
        poseStack.translate(offX, 0.0, offZ);
        poseStack.rotateDegrees(Axis.YP, turnDeg);
        if (shown.isEmpty()) {
            drawCross(poseStack, collector, ICON_Y, shade(yRotDeg + turnDeg), light);
            drawLabel(poseStack, collector, "x0", 0.0F, countY, 1.0F / 64.0F, 0xFF2B2E40, light);
        } else {
            int n = shown.size();
            float size = n == 1 ? 0.30F : 0.17F;
            for (int i = 0; i < n; i++) {
                float x = n == 1 ? 0.0F : (i == 0 ? -0.09F : 0.09F);
                SlotVisual sv = shown.get(i);
                poseStack.pushPose();
                poseStack.translate(x, ICON_Y, 0.004);
                float sc = size * scaleBoost;
                poseStack.scale(sc, sc, 0.04F);
                faceUp(poseStack);
                sv.icon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
                drawLabel(poseStack, collector, "x" + sv.count, x, countY, n == 1 ? 1.0F / 64.0F : 1.0F / 96.0F, 0xFF2B2E40, light);
            }
        }
        poseStack.popPose();
    }

    /**
     * The Music Box's two speaker cones, pumping on the song's own drum hits (MusicBoxBeats: the big speaker on the
     * kicks, the tweeter on the lighter hits), timed from the tick the server started the song; still when it is silent. The model has
     * the same cones, their fronts at (8, y 31, z 11) and (8, y 24.4, z 10.6); these lie just in front of them and bulge out up to 1 px
     * on each beat, the big one growing 14 %, the small one 28 % (so its 3 px visibly pump too).
     */
    private static void drawSpeakers(PoseStack poseStack, SubmitNodeCollector collector, RenderState state) {
        float t = state.animTime;
        float kick = MusicBoxBeats.pump(MusicBoxBeats.KICK, t);
        float off = MusicBoxBeats.pump(MusicBoxBeats.HAT, t);
        float yRot = dirToYRot(state.facing) + state.diagDeg;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, yRot);
        drawCone(poseStack, collector, 31.0F / 16.0F, 11.0F / 16.0F - 0.5F, kick, 0.14F, 5, 0, shade(yRot), state.lightCoords);
        drawCone(poseStack, collector, 24.4F / 16.0F, 10.6F / 16.0F - 0.5F, off, 0.28F, 3, 8, shade(yRot), state.lightCoords);
        poseStack.popPose();
    }

    /** One cone of SPEAKER_CONES, {@code px} wide from texel ({@code u}, 0), its middle at height y, front plane z. */
    private static void drawCone(PoseStack poseStack, SubmitNodeCollector collector, float y, float z, float beat, float grow,
                                 int px, int u, float shade, int light) {
        float h = px / 32.0F * (1.0F + grow * beat);
        float zz = z + 0.004F + beat * (1.0F / 16.0F);   // just in front of the model's own at rest
        litSquare(poseStack, collector, SPEAKER_CONES, y, h, zz, u / 16.0F, (u + px) / 16.0F, px / 16.0F, shade, light);
    }

    /**
     * How bright the game draws a block's side that looks {@code yRotDeg} round from the south. The entity shader would shade a sideways square
     * otherwise than the block faces around it: these squares get an upward normal (fully lit) and this shade in their colour instead.
     */
    private static float shade(float yRotDeg) {
        float s = Mth.sin(yRotDeg * Mth.DEG_TO_RAD);
        return 0.8F - 0.2F * s * s;
    }

    /** An upright square of half width h round (0, y) at depth z, showing u0..u1 and the picture's first rows down to v1. */
    private static void litSquare(PoseStack poseStack, SubmitNodeCollector collector, Identifier picture, float y, float h, float z,
                                  float u0, float u1, float v1, float shade, int light) {
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(picture), (pose, vc) -> {
            litVertex(pose, vc, -h, y - h, z, u0, v1, shade, light);
            litVertex(pose, vc, h, y - h, z, u1, v1, shade, light);
            litVertex(pose, vc, h, y + h, z, u1, 0.0F, shade, light);
            litVertex(pose, vc, -h, y + h, z, u0, 0.0F, shade, light);
        });
    }

    private static void litVertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, float shade, int light) {
        vc.addVertex(pose, x, y, z).setColor(shade, shade, shade, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** SR2's grey X on the model's dark icon square. */
    private static void drawCross(PoseStack poseStack, SubmitNodeCollector collector, float iconY, float shade, int light) {
        litSquare(poseStack, collector, SCREEN_ICONS, iconY, 0.25F, 0.002F, 0.0F, 0.5F, 0.5F, shade, light);
    }

    /** A line of text whose digits have their middle at (x, y): they are 7 of the font's 9 px high. */
    private void drawLabel(PoseStack poseStack, SubmitNodeCollector collector, String label, float x, float y, float scale, int color, int light) {
        poseStack.pushPose();
        poseStack.translate(x, y + 3.5F * scale, 0.006);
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
