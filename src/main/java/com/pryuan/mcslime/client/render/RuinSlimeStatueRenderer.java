package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.RuinSlimeStatueBlock;
import com.pryuan.mcslime.block.RuinSlimeStatueBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Draws a {@link RuinSlimeStatueBlock}: the carved body of {@link RuinStatueMesh} in the ruins' own stone, 16 texels a block at any size. */
public class RuinSlimeStatueRenderer implements BlockEntityRenderer<RuinSlimeStatueBlockEntity, RuinSlimeStatueRenderer.RenderState> {
    /** The ruins' stone laid out over STONE_BLOCKS x STONE_BLOCKS blocks (scripts/sr2/ruin_statue_texture.py). */
    private static final Identifier STONE = McSlimeMod.id("textures/entity/ruin_slime_statue.png");
    private static final Identifier GOLD = McSlimeMod.id("textures/entity/ruin_slime_statue_gold.png");
    private static final float STONE_BLOCKS = 4.0F;

    public RuinSlimeStatueRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public RuinSlimeStatueBlock.Face face = RuinSlimeStatueBlock.Face.SMILING;
        public RuinSlimeStatueBlock.Pose pose = RuinSlimeStatueBlock.Pose.FLOOR;
        public float yaw, tilt, roll, scale = 1.0F;
        public int detail = 1;
        public boolean gold;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(RuinSlimeStatueBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        if (!(be.getBlockState().getBlock() instanceof RuinSlimeStatueBlock block)) return;
        state.face = block.face();
        state.pose = be.getBlockState().getValue(RuinSlimeStatueBlock.POSE);
        state.yaw = be.getBlockState().getValue(RuinSlimeStatueBlock.ROTATION) * 22.5F;
        state.tilt = be.getTilt();
        state.roll = be.getRoll();
        state.scale = be.getScale();
        state.gold = be.isGold();
        state.detail = cameraPos.distanceTo(Vec3.atCenterOf(be.getBlockPos())) < 12 + 6 * state.scale ? 1 : 0;
        if (be.getLevel() == null) return;
        // a big statue's own block may sit in a wall: take the brightest of the air over it and before its face
        double a = Math.toRadians(state.yaw), out = 0.5 * state.scale + 0.7, mid = RuinStatueMesh.MIDDLE * state.scale;
        BlockPos p = be.getBlockPos();
        int light = LightCoordsUtil.getLightCoords(be.getLevel(), p.above());
        for (double y : new double[]{0.2, mid, state.scale}) {
            BlockPos at = BlockPos.containing(p.getX() + 0.5 - Math.sin(a) * out, p.getY() + y, p.getZ() + 0.5 + Math.cos(a) * out);
            if (be.getLevel().getFluidState(at).is(net.minecraft.tags.FluidTags.LAVA)) continue;     // lava's own cell is 15: nearly white
            light = LightCoordsUtil.max(light, LightCoordsUtil.getLightCoords(be.getLevel(), at));
        }
        state.lightCoords = light;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        double a = Math.toRadians(s.yaw);
        float mid = RuinStatueMesh.MIDDLE * s.scale;
        switch (s.pose) {
            case FLOOR -> {
                poseStack.translate(0.5, 0.0, 0.5);
                submitStatue(poseStack, collector, s.face, s.yaw, s.tilt, s.roll, s.scale, s.detail, s.lightCoords, s.gold);
            }
            case SUNK -> {     // SR2's lean 11..30 degrees: 18 back, a quarter of it in the ground
                poseStack.translate(0.5, -0.24 * s.scale, 0.5);
                submitStatue(poseStack, collector, s.face, s.yaw, s.tilt - 18, s.roll, s.scale, s.detail, s.lightCoords, s.gold);
            }
            case WALL -> {     // Tower E's look 30..53 degrees down; the middle just out of the wall's face behind the block
                double back = 0.5 - 0.08 * s.scale;
                poseStack.translate(0.5 + Math.sin(a) * back, 0.5 - mid, 0.5 - Math.cos(a) * back);
                submitStatue(poseStack, collector, s.face, s.yaw, s.tilt + 35, s.roll, s.scale, s.detail, s.lightCoords, s.gold);
            }
            case CEILING -> {  // half a turn round the way it looks: still looking there, its foot on the ceiling
                poseStack.translate(0.5, 1.0, 0.5);
                poseStack.rotateDegrees(Axis.YP, -s.yaw);
                poseStack.rotateDegrees(Axis.ZP, 180);
                submitStatue(poseStack, collector, s.face, 0, s.tilt, s.roll, s.scale, s.detail, s.lightCoords, s.gold);
            }
        }
        poseStack.popPose();
    }

    /** The statue standing on the origin, {@code scale} blocks wide, looking along {@code yaw} (0 south), leaning {@code tilt} forward and {@code roll} sideways round its middle. */
    public static void submitStatue(PoseStack poseStack, SubmitNodeCollector collector, RuinSlimeStatueBlock.Face face, float yaw, float tilt, float roll,
                                    float scale, int detail, int light, boolean gold) {
        RuinStatueMesh m = RuinStatueMesh.of(face, detail);
        poseStack.pushPose();
        poseStack.translate(0.0, RuinStatueMesh.MIDDLE * scale, 0.0);
        poseStack.rotateDegrees(Axis.YP, -yaw);
        poseStack.rotateDegrees(Axis.XP, tilt);
        poseStack.rotateDegrees(Axis.ZP, roll);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0, -RuinStatueMesh.MIDDLE, 0.0);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(gold ? GOLD : STONE), (pose, vc) -> {
            for (int r = 0; r < m.rows - 1; r++) for (int c = 0; c < m.cols - 1; c++) {
                int a = r * m.cols + c;
                for (int i : new int[]{a, a + 1, a + m.cols + 1, a + m.cols}) {
                    float g = m.shade[i];
                    vc.addVertex(pose, m.pos[i * 3], m.pos[i * 3 + 1], m.pos[i * 3 + 2]).setColor(Math.min(1, g), Math.min(1, g), Math.min(1, g), 1.0F)
                            .setUv(m.u(i, m.side[a]) * scale / STONE_BLOCKS, m.v(i, m.side[a]) * scale / STONE_BLOCKS).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                            .setNormal(pose, m.nrm[i * 3], m.nrm[i * 3 + 1], m.nrm[i * 3 + 2]);
                }
            }
        });
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(RuinSlimeStatueBlockEntity be) {
        // whichever way it is set, its middle is within half its size and a block of the block's own middle
        double r = 1.25 * be.getScale() + 1;
        return AABB.ofSize(Vec3.atCenterOf(be.getBlockPos()), 2 * r, 2 * r, 2 * r);
    }

    @Override
    public int getViewDistance() { return 128; }
}
