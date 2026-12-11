package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.StoryPortalRisingBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A return portal rising out of its Gordo's dais (portal flow type B). Each of the nine cells draws, over
 * {@link StoryPortalRisingBlockEntity#RISE_TICKS}:
 * <ol>
 *   <li>its dais stone shuddering as it cracks (the first fifth),</li>
 *   <li>the stone sinking into the ground, the rim stones tipping outward as they go, so the 3 x 3 parts like a
 *       hatch; it ends exactly on the real stone the server already put under it,</li>
 *   <li>then the pad itself coming up out of the ground, overshooting a little and settling where the real pad lands.</li>
 * </ol>
 * The stone is down before the pad starts, so the two never pass through each other. The beam then grows out of the
 * pad ({@link StoryPortalRenderer}).
 */
public class PortalRiseRenderer implements BlockEntityRenderer<StoryPortalRisingBlockEntity, PortalRiseRenderer.RenderState> {
    /** Fractions of the rise: shudder until CRACK, the stone sinks SINK_A..SINK_B, the pad rises RISE_A..1. */
    static final float CRACK = 0.15F, SINK_A = 0.08F, SINK_B = 0.36F, RISE_A = 0.34F;

    public PortalRiseRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float u;
        public int dx, dz;
        public float seed;
        public @Nullable MovingBlockRenderState pad, cover;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(StoryPortalRisingBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 1, p.getY() - 2, p.getZ() - 1, p.getX() + 2, p.getY() + 2, p.getZ() + 2);
    }

    @Override
    public void extractRenderState(StoryPortalRisingBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.u = be.progress(partialTick);
        state.dx = be.dx();
        state.dz = be.dz();
        BlockPos pos = be.getBlockPos();
        state.seed = (pos.getX() * 31 + pos.getZ() * 17) * 0.37F;
        state.pad = null;
        state.cover = null;
        if (!(be.getLevel() instanceof ClientLevel level)) return;
        var biome = level.getBiome(pos);
        if (!be.pad().isAir()) state.pad = moving(pos, be.pad(), biome, level);
        if (!be.cover().isAir()) state.cover = moving(pos, be.cover(), biome, level);
    }

    private static MovingBlockRenderState moving(BlockPos pos, net.minecraft.world.level.block.state.BlockState st,
                                                 net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome, ClientLevel level) {
        MovingBlockRenderState m = new MovingBlockRenderState();
        m.randomSeedPos = pos;
        m.blockPos = pos;
        m.blockState = st;
        m.biome = biome;
        m.cardinalLighting = level.cardinalLighting();
        m.lightEngine = level.getLightEngine();
        return m;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float u = s.u;
        // 1-2: the dais stone, until it is down
        if (s.cover != null && u < SINK_B) {
            float k = smooth((u - SINK_A) / (SINK_B - SINK_A));
            float shake = u < CRACK ? 0.025F * (1.0F - u / CRACK) : 0.0F;
            float jx = shake * Mth.sin(u * 220.0F + s.seed), jz = shake * Mth.cos(u * 190.0F + s.seed * 1.7F);
            float out = 0.22F * Mth.sin(k * Mth.PI);                         // out and back in as it goes down
            poseStack.pushPose();
            poseStack.translate(jx + s.dx * out, -k, jz + s.dz * out);
            if (s.dx != 0 || s.dz != 0) {
                // tip over the outer edge: the axis runs along the cell's outer side, through its bottom
                float tilt = 14.0F * Mth.sin(k * Mth.PI);
                poseStack.translate(0.5 + s.dx * 0.5, 0.0, 0.5 + s.dz * 0.5);
                if (s.dz != 0) poseStack.rotateDegrees(Axis.XP, s.dz * tilt);
                if (s.dx != 0) poseStack.rotateDegrees(Axis.ZP, -s.dx * tilt);
                poseStack.translate(-0.5 - s.dx * 0.5, 0.0, -0.5 - s.dz * 0.5);
            }
            collector.submitMovingBlock(poseStack, s.cover, 0);
            poseStack.popPose();
        }
        // 3: the pad coming up from the ground, a small overshoot, then settled
        if (s.pad != null && u > RISE_A) {
            float k = (u - RISE_A) / (1.0F - RISE_A);
            float y = -1.0F + lift(k);
            poseStack.pushPose();
            poseStack.translate(0.0, y, 0.0);
            collector.submitMovingBlock(poseStack, s.pad, 0);
            poseStack.popPose();
        }
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /**
     * The pad's climb: slow out of the ground, steady, a touch past the top (6 % of the travel) by 85 %, then it
     * settles at 1, so it is still visibly moving until the beam lights.
     */
    static float lift(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x < 0.85F ? smooth(x / 0.85F) * 1.06F : 1.06F - 0.06F * smooth((x - 0.85F) / 0.15F);
    }
}
