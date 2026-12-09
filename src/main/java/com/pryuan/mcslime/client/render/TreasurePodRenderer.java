package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.TreasurePodBlock;
import com.pryuan.mcslime.block.TreasurePodBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Treasure Pod opening animation, drawn from the pod's own block model (no extra model files), timed to SR2's open
 * sound: a squash-and-bounce as the latch clicks, a short settle, a wobble that grows while the mechanism whirs, then a
 * quick swell into the burst at {@link TreasurePodBlockEntity#BURST_TICK}. Only drawn while the pod is opening; the rest
 * of the time the chunk renders the static model.
 */
public class TreasurePodRenderer implements BlockEntityRenderer<TreasurePodBlockEntity, TreasurePodRenderer.RenderState> {
    public TreasurePodRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public final MovingBlockRenderState pod = new MovingBlockRenderState();
        public float t = -1.0F;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public AABB getRenderBoundingBox(TreasurePodBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 0.5, p.getY(), p.getZ() - 0.5, p.getX() + 1.5, p.getY() + 2.2, p.getZ() + 1.5);
    }

    @Override
    public void extractRenderState(TreasurePodBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        var bs = be.getBlockState();
        state.t = bs.getValue(TreasurePodBlock.OPENING) && be.openTicks >= 0 ? be.openTicks + partialTick : -1.0F;
        state.pod.blockState = bs.setValue(TreasurePodBlock.OPENING, false);   // the visible model
        state.pod.blockPos = be.getBlockPos();
        state.pod.randomSeedPos = be.getBlockPos();
        if (be.getLevel() instanceof ClientLevel level) {
            state.pod.biome = level.getBiome(be.getBlockPos());
            state.pod.cardinalLighting = level.cardinalLighting();
            state.pod.lightEngine = level.getLightEngine();
        }
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.t < 0.0F) return;
        float t = s.t;
        float sx = 1.0F, sy = 1.0F, tilt = 0.0F, roll = 0.0F;
        if (t < 10.0F) {   // latch click: squash, then spring back past rest
            float k = t / 10.0F;
            sy = 1.0F - 0.10F * Mth.sin(k * Mth.PI) + 0.05F * Mth.sin(k * Mth.PI * 2.0F) * (1.0F - k);
            sx = 1.0F + 0.06F * Mth.sin(k * Mth.PI);
        }
        int rumble = TreasurePodBlockEntity.RUMBLE_TICK, burst = TreasurePodBlockEntity.BURST_TICK;
        if (t >= rumble) {   // whir: a wobble that keeps growing
            float k = Math.min(1.0F, (t - rumble) / (burst - rumble));
            float amp = 2.0F + 7.0F * k * k;
            tilt = amp * Mth.sin(t * 1.9F);
            roll = amp * 0.7F * Mth.cos(t * 2.3F);
            sy = 1.0F + 0.05F * k;
        }
        if (t >= burst - 8) {   // swell into the burst
            float k = Math.min(1.0F, (t - (burst - 8)) / 8.0F);
            float swell = 1.0F + 0.28F * k * k;
            sx *= swell;
            sy *= swell;
        }
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.XP, tilt);
        poseStack.rotateDegrees(Axis.ZP, roll);
        poseStack.scale(sx, sy, sx);
        poseStack.translate(-0.5, 0.0, -0.5);
        collector.submitMovingBlock(poseStack, s.pod, 0);
        poseStack.popPose();
    }
}
