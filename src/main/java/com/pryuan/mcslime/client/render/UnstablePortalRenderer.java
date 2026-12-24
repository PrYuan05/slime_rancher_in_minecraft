package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.UnstablePortalBlockEntity;
import it.unimi.dsi.fastutil.HashCommon;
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
import org.joml.Vector3f;

/**
 * The unstable portal's ball of golden light, bright at its rim and clear in the middle: a picture that always faces the viewer, so it is a ring from
 * every side, with the light round it and a few sparks. The pictures come from docs/art_spec_v7/labyrinth/paint_unstable_portal.py, 16 px a block.
 */
public class UnstablePortalRenderer implements BlockEntityRenderer<UnstablePortalBlockEntity, UnstablePortalRenderer.RenderState> {
    private static final Identifier BALL = McSlimeMod.id("textures/effect/golden_ball.png"), HALO = McSlimeMod.id("textures/effect/golden_halo.png");
    /** The ball's picture: px of a cell, cells in a row, how many moments, ticks a moment; after them the spark's four sizes and the crumb's two. */
    static final int CELL = 42, COLUMNS = 12, MOMENTS = 64, TICKS = 3, SPARK = MOMENTS, CRUMB = MOMENTS + 4;
    private static final float SHEET_WIDE = 512.0F, SHEET_HIGH = 256.0F;
    /** How high over the floor its middle is, and half the ball's width, in blocks. */
    private static final float MIDDLE = 1.42F, RADIUS = 1.15F;
    /** Half the width of the light's picture, in blocks. */
    private static final float GLOW = 2.0F;
    /** From where to where the light goes out with the distance: added to fog it would be a bright spot. */
    private static final float FADES = 24.0F, GONE = 48.0F;
    private static final float GROWS = 10.0F;
    private static final int SPARKS = 11, LIFE = 44;

    public UnstablePortalRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean lower;
        public float time, size;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(UnstablePortalBlockEntity be) {
        return AABB.ofSize(Vec3.atBottomCenterOf(be.getBlockPos()).add(0, MIDDLE, 0), 2 * GLOW, 2 * GLOW, 2 * GLOW);
    }

    @Override
    public void extractRenderState(UnstablePortalBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.lower = be.getLevel() != null && !be.getLevel().getBlockState(be.getBlockPos().below()).is(be.getBlockState().getBlock());
        if (!state.lower) return;
        long now = be.getLevel().getGameTime();
        if (be.seen < 0) be.seen = now;
        float left = 1.0F - Math.clamp((now - be.seen + partialTick) / GROWS, 0.0F, 1.0F);
        state.size = 1.0F - left * left * left;
        state.time = now % (long) (MOMENTS * TICKS * LIFE) + partialTick;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.lower) return;
        Vector3f middle = new Vector3f(0.5F, MIDDLE, 0.5F), out = camera.pos.subtract(Vec3.atLowerCornerOf(s.blockPos)).toVector3f().sub(middle);
        float far = out.length();
        if (far < 0.05F) return;
        out.div(far);
        Vector3f right = new Vector3f(0, 1, 0).cross(out);
        if (right.lengthSquared() < 1.0E-6F) right.set(1, 0, 0);
        right.normalize();
        Vector3f up = new Vector3f(out).cross(right);
        int light = Math.clamp((int) (255 * (GONE - far) / (GONE - FADES)), 0, 255);
        if (light > 0) collector.submitCustomGeometry(poseStack, GlowRenderTypes.added(HALO), (pose, vc) ->
                facing(pose, vc, middle, out, right, up, far, Math.min(far * 0.4F, GLOW), s.size * GLOW, 0, 0, 1, 1, light));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(BALL), (pose, vc) -> {
            cell(pose, vc, middle, out, right, up, far, Math.min(far * 0.4F, RADIUS), s.size, (int) (s.time / TICKS) % MOMENTS, CELL);
            for (int k = 0; k < SPARKS; k++) spark(pose, vc, middle, out, right, up, k, s);
        });
    }

    /** One that comes, stands or climbs for a while and goes, now here and now there round the ball. */
    private static void spark(PoseStack.Pose pose, VertexConsumer vc, Vector3f middle, Vector3f out, Vector3f right, Vector3f up, int k, RenderState s) {
        float age = s.time + k * LIFE * 0.37F;
        int life = (int) (age / LIFE), seed = (int) s.blockPos.asLong() * 31 + life * 97 + k * 7919;
        float q = age / LIFE - life;
        boolean crumb = k % 3 == 0;
        float grown = 1.0F - Math.abs(2.0F * q - 1.0F);                                                 // 0 at both ends of its life, 1 in the middle
        int size = crumb ? grown < 0.3F ? 0 : 1 : (int) Math.min(grown * 4.0F, k % 2 == 0 ? 3 : 2);
        double turn = random(seed) * 2.0 * Math.PI;
        float beside = 0.75F + 0.8F * random(seed + 1), over = -1.1F + 2.35F * random(seed + 2) + (crumb ? q * 0.5F : 0.0F);
        Vector3f at = new Vector3f((float) Math.cos(turn) * beside, over, (float) Math.sin(turn) * beside).mul(s.size).add(middle);
        cell(pose, vc, at, out, right, up, 1.0F, 0.0F, 1.0F, (crumb ? CRUMB : SPARK) + size, 10);
    }

    private static float random(int seed) {
        return (HashCommon.murmurHash3(seed) >>> 8) / (float) (1 << 24);
    }

    /** The middle {@code px} x {@code px} of a cell of the ball's picture. */
    private static void cell(PoseStack.Pose pose, VertexConsumer vc, Vector3f at, Vector3f out, Vector3f right, Vector3f up, float far, float nearer, float size, int cell, int px) {
        float u = cell % COLUMNS * CELL + (CELL - px) / 2.0F, v = cell / COLUMNS * CELL + (CELL - px) / 2.0F;
        facing(pose, vc, at, out, right, up, far, nearer, size * px / 32.0F, u / SHEET_WIDE, v / SHEET_HIGH, (u + px) / SHEET_WIDE, (v + px) / SHEET_HIGH, 255);
    }

    /**
     * A square turned to the viewer, who is {@code far} from its middle. It is drawn {@code nearer} to them and as much smaller, so that it looks the
     * same while the floor and the walls beside it cut off less of it.
     */
    private static void facing(PoseStack.Pose pose, VertexConsumer vc, Vector3f at, Vector3f out, Vector3f right, Vector3f up, float far, float nearer, float half,
                               float u0, float v0, float u1, float v1, int alpha) {
        float h = half * (far - nearer) / far;
        for (int i = 0; i < 4; i++) {
            float x = i == 1 || i == 2 ? h : -h, y = i > 1 ? h : -h;
            vc.addVertex(pose, at.x + out.x * nearer + right.x * x + up.x * y, at.y + out.y * nearer + right.y * x + up.y * y, at.z + out.z * nearer + right.z * x + up.z * y)
                    .setColor(255, 255, 255, alpha).setUv(x > 0 ? u1 : u0, y > 0 ? v0 : v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }
}
