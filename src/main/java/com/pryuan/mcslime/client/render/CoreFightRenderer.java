package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.CoreFightPropBlockEntity;
import com.pryuan.mcslime.block.CorePlortGaugeBlock;
import com.pryuan.mcslime.block.CorePlortIntakeBlock;
import com.pryuan.mcslime.block.CoreSprinklerBlock;
import com.pryuan.mcslime.block.CoreTarrGrowthBlock;
import com.pryuan.mcslime.block.CoreWaterStandBlock;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * What of the last battle moves ({@link CoreFightPropBlockEntity}): the Tarr growths, the ball of water over each stand, the sprinkler with its water
 * and, under it, the barrier round the core (使用者 2026-12-24「都可以」: sheets 77c and 79). The pictures and the sprinkler's shape are made by
 * docs/art_spec_v7/labyrinth/build_core_fight.py.
 */
public class CoreFightRenderer implements BlockEntityRenderer<CoreFightPropBlockEntity, CoreFightRenderer.State> {
    private static final Identifier TAR_RED = McSlimeMod.id("textures/entity/slime/core_tar_red.png"), BARRIER = McSlimeMod.id("textures/entity/slime/core_barrier.png"),
            BARRIER_RED = McSlimeMod.id("textures/entity/slime/core_barrier_red.png"), BALL = McSlimeMod.id("textures/effect/core_water_ball.png"),
            RIBBON = McSlimeMod.id("textures/effect/core_water_ribbon.png"), STREAM = McSlimeMod.id("textures/effect/core_water_stream.png"),
            SPRINKLER = McSlimeMod.id("textures/effect/core_sprinkler.png");

    /** No frame round what one aims at: each of these is one thing over many blocks, and the game would frame only the block that is hit, a box askew on the model. */
    public static void onOutline(ExtractBlockOutlineRenderStateEvent event) {
        Block b = event.getBlockState().getBlock();
        if (b instanceof CoreTarrGrowthBlock || b instanceof CorePlortIntakeBlock || b instanceof CorePlortGaugeBlock || b instanceof CoreWaterStandBlock || b instanceof CoreSprinklerBlock)
            event.setCanceled(true);
    }

    // ---- the growths: a Tarr sunk a little into the floor, SR2's other lumps round it, and oil at its foot

    /** How large it is by its block's size, and how long it takes to get so (ticks). */
    private static final float[] SIZES = {0.42F, 0.7F, 1};
    private static final int GROWS = 20;
    /** At full size: blocks to a px of the Tarr's body, and how deep that stands in the floor. */
    static final float PX = 2.74F / 13.4F, SUNK = 0.40F;
    /** SR2's TarrGrowth: middle and size of its lumps, in metres from its foot, and which place of the Tarr's picture lies on each. (One more would lie on the face.) */
    private static final float[][] LUMPS = {{-1.11F, 0.31F, 0.24F, 1.03F, 1.05F, 1.03F, 0.14F}, {1.17F, 1.86F, 0.4F, 0.89F, 0.97F, 0.89F, 0.03F}, {-0.76F, 1.06F, -0.56F, 2.22F, 2.4F, 2.22F, 0.86F},
            {0.12F, 2.03F, -0.49F, 1.71F, 1.68F, 1.81F, 0.77F}, {-0.41F, 0.97F, 0.63F, 1.34F, 1.42F, 1.39F, 0.26F}, {0.36F, 0.33F, 0.58F, 1.3F, 1.29F, 1.42F, 0.95F},
            {-1.24F, 1.68F, 0.16F, 1.37F, 1.41F, 1.3F, 0.45F}};
    /** The oil, in blocks: middle and how wide, and the picture's place. */
    private static final float[][] OIL = {{-1.45F, 0.1F, 0.75F, 0.42F, 0.45F}, {1.5F, 0.08F, 0.5F, 0.46F, 0.79F}, {1.15F, 0.05F, 1.25F, 0.34F, 0.13F}, {-0.75F, 0.04F, 1.55F, 0.3F, 0.27F},
            {-1.75F, 0.05F, -0.35F, 0.5F, 0.2F}, {1.7F, 0.05F, -0.55F, 0.38F, 0.02F}, {0.35F, 0.02F, 1.75F, 0.24F, 0.96F}};

    /** The lumps and the oil of a growth, near and far, black and red. */
    record Tar(CoreTarMesh lumps, CoreTarMesh oil) {
        static final Tar[] BLACK = {of(false, 0), of(false, 2)}, RED = {of(true, 0), of(true, 2)};

        static Tar of(boolean red, boolean far) { return (red ? RED : BLACK)[far ? 1 : 0]; }

        private static Tar of(boolean red, int fewer) {
            float[] p = new TarrMesh.Frame().compute(SlimeBodyMesh.Params.REST, 0).place();
            float high = 0;
            for (int i = 1; i < p.length; i += 3) high = Math.max(high, p[i] * PX);
            float middle = high / 2 - SUNK;
            CoreTarMesh.Skin skin = red ? new CoreTarMesh.Skin(16, 64, 64) : new CoreTarMesh.Skin(44, 512, 256);
            CoreTarMesh lumps = new CoreTarMesh(), oil = new CoreTarMesh();
            for (float[] m : LUMPS) lumps.add(new CoreTarMesh.Lump(m[0] * 0.7F, m[1] * 0.7F, m[2] * 0.7F, m[3] * 0.35F, m[4] * 0.35F, m[5] * 0.35F, (m[3] > 2 ? 5 : 4) - fewer), skin,
                    red ? null : new CoreTarMesh.Laid(new Vector3f(m[0] * 0.7F, m[1] * 0.7F - middle, m[2] * 0.7F).normalize(), m[6]), q -> q[1] < -0.02F || within(p, middle, q, false));
            for (float[] m : OIL) oil.add(new CoreTarMesh.Lump(m[0] * 0.93F, m[1], m[2] * 0.93F, m[3] * 1.55F, m[3] * 0.72F, m[3] * 1.4F, 4 - fewer), skin,
                    red ? null : new CoreTarMesh.Laid(new Vector3f(0, 1, 0), m[4]), q -> q[1] < -0.02F || within(p, middle, q, true));
            return new Tar(lumps, oil);
        }

        /** Whether {@code q} lies well within the body: nearer to its middle than the skin is in about that direction or, when the body turns in it, at that height on any side. */
        private static boolean within(float[] body, float middle, float[] q, boolean turns) {
            float up = q[1] - middle, out = Mth.sqrt(q[0] * q[0] + q[2] * q[2]), l = Mth.sqrt(out * out + up * up), least = Float.MAX_VALUE;
            for (int i = 0; i < body.length; i += 3) {
                float x = -body[i] * PX, y = body[i + 1] * PX - SUNK - middle, z = -body[i + 2] * PX, r = Mth.sqrt(x * x + y * y + z * z);      // its front is to the north, the lumps' to the south
                float same = y * up + (turns ? Mth.sqrt(x * x + z * z) * out : x * q[0] + z * q[2]);
                if (same >= 0.955F * r * l) least = Math.min(least, r);
            }
            return l < 0.92F * least;
        }
    }

    // ---- the water

    private static final CoreTarMesh WATER = new CoreTarMesh().add(new CoreTarMesh.Lump(0, 0, 0, 0.35F, 0.35F, 0.35F, 3), new CoreTarMesh.Skin(16, 32, 32), q -> false);
    /** Of the sprinkler: how many streams, where they come out (blocks over its own block's foot), how far they fall and how fast (blocks, blocks a second). */
    private static final int STREAMS = 46;
    static final float NOZZLE = -5.5F, FALL = 12, SPEED = 11;

    // ----

    /** What one of them was like when it was last drawn. */
    static final class Look {
        /** How large it is or, of the barrier, how far it is out of the core; and from what to what that goes since when. */
        float size, from, to;
        private double since = Double.NaN, last = Double.NaN, runs = Double.NaN;
        float red, yaw = Float.NaN;
        private TarrMesh.@Nullable Frame body;
        private @Nullable CoreBarrierMesh skin;
    }

    private static final Map<CoreFightPropBlockEntity, Look> LOOKS = new WeakHashMap<>();

    enum Kind {GROWTH, WATER, SPRINKLER}

    public static class State extends BlockEntityRenderState {
        @Nullable Kind kind;
        /** Of a growth: water has just hit it. */
        boolean red;
        Look look;
        float t;
        /** Seconds since the sprinkler's water runs, or 0. */
        float runs;
    }

    public CoreFightRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public int getViewDistance() { return 128; }

    /** The barrier is seen where its sprinkler is not. */
    @Override
    public boolean shouldRenderOffScreen() { return true; }

    @Override
    public AABB getRenderBoundingBox(CoreFightPropBlockEntity be) {
        AABB cell = new AABB(be.getBlockPos());
        return switch (be.getBlockState().getBlock()) {
            case CoreSprinklerBlock b -> cell.move(0, -CoreSprinklerBlock.CORE, 0).inflate(CoreBarrierMesh.REACH).minmax(cell);
            case CoreTarrGrowthBlock b -> cell.inflate(2, 0, 2).expandTowards(0, 2, 0);
            default -> cell.inflate(0.5, 0, 0.5).expandTowards(0, 2, 0);
        };
    }

    @Override
    public void extractRenderState(CoreFightPropBlockEntity be, State s, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, crumblingOverlay);
        Level level = be.getLevel();
        double now = level == null ? 0 : level.getGameTime() + partialTick;
        Look l = LOOKS.computeIfAbsent(be, k -> new Look());
        if (now < l.last && now > l.last - 5) now = l.last;         // the server may put the client's clock back a tick: what grows then waits, instead of twitching
        float gone = Double.isNaN(l.last) ? 0 : (float) Mth.clamp((now - l.last) / 20, 0, 0.25);
        l.last = now;
        BlockState st = be.getBlockState();
        s.kind = switch (st.getBlock()) {
            case CoreTarrGrowthBlock b -> Kind.GROWTH;
            case CoreWaterStandBlock b -> Kind.WATER;
            case CoreSprinklerBlock b -> Kind.SPRINKLER;
            default -> null;
        };
        s.look = l;
        s.red = s.kind == Kind.GROWTH && st.getValue(CoreTarrGrowthBlock.RED);
        s.t = (float) (now % 72000 / 20) + Math.floorMod(be.getBlockPos().hashCode(), 40);      // not all of them at once
        boolean runs = s.kind == Kind.SPRINKLER && st.getValue(CoreSprinklerBlock.ON);
        float to = s.kind == Kind.GROWTH ? SIZES[st.getValue(CoreTarrGrowthBlock.SIZE)] : s.kind == Kind.SPRINKLER && st.getValue(CoreSprinklerBlock.BARRIER) ? 1 : 0;
        if (Double.isNaN(l.since) || to != l.to) {
            l.from = l.size;
            l.to = to;
            l.since = now;
        }
        l.size = Math.max(0, Mth.lerp(settle((float) Mth.clamp((now - l.since) / GROWS, 0, 1)), l.from, l.to));
        if (!runs) l.runs = Double.NaN;
        else if (Double.isNaN(l.runs)) l.runs = now;
        s.runs = runs ? (float) ((now - l.runs) / 20) : 0;
        l.red = Mth.approach(l.red, runs ? 1 : 0, gone * 1.6F);
        if (s.kind == Kind.GROWTH && level != null) {
            // it looks at whoever is nearest
            BlockPos at = be.getBlockPos();
            Player near = level.getNearestPlayer(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 64, false);
            float yaw = near == null ? Float.isNaN(l.yaw) ? 0 : l.yaw : (float) Math.toDegrees(Math.atan2(at.getX() + 0.5 - near.getX(), near.getZ() - at.getZ() - 0.5));
            l.yaw = Float.isNaN(l.yaw) ? yaw : Mth.approachDegrees(l.yaw, yaw, 100 * gone);
        }
    }

    /** From 0 to 1, a little past it and back, as jelly does. */
    static float settle(float x) {
        float y = x - 1;
        return 1 + 2.3F * y * y * y + 1.3F * y * y;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.kind == null) return;
        poseStack.pushPose();
        switch (s.kind) {
            case GROWTH -> growth(s, poseStack, collector, camera);
            case WATER -> ball(s, poseStack, collector);
            case SPRINKLER -> {
                if (s.look.size > 0.02F) barrier(s, poseStack, collector);
                sprinkler(s, poseStack, collector, camera);
            }
        }
        poseStack.popPose();
    }

    private static void growth(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Look l = s.look;
        float size = Math.max(0.02F, l.size);
        boolean red = s.red;
        double dist = Math.sqrt(camera.pos.distanceToSqr(Vec3.atBottomCenterOf(s.blockPos).add(0, size, 0)));
        if (l.body == null) l.body = new TarrMesh.Frame();
        TarrMesh.Frame body = l.body;
        body.detail = TarrMesh.detail(dist * TarrMesh.SCALE / (16 * PX * size), body.detail);
        SlimeBodyMesh.Params rest = SlimeBodyMesh.Params.REST;
        body.compute(new SlimeBodyMesh.Params(rest.sag() + (red ? 0.10F : 0), 0, 1, s.t, rest.wobble() * (red ? 2.2F : 1)), 0);
        TarrMesh.Face face = new TarrMesh.Face(body);
        Tar tar = Tar.of(red, body.detail > 2);
        int light = red ? LightCoordsUtil.FULL_BRIGHT : s.lightCoords, none = OverlayTexture.NO_OVERLAY;
        Identifier skin = red ? TAR_RED : TarrMesh.SKINS[0];
        float t = s.t;
        SlimeBodyRenderer.View view = new SlimeBodyRenderer.View(true, dist > 2.5 * size + 0.5, false);
        poseStack.translate(0.5F, 0, 0.5F);
        poseStack.pushPose();
        poseStack.scale(size, size, size);
        collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(skin), (pose, vc) -> tar.oil.emit(pose, vc, t, light, none, 0xFFFFFFFF, red));
        poseStack.rotateDegrees(Axis.YP, -l.yaw);
        collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(skin), (pose, vc) -> tar.lumps.emit(pose, vc, t, light, none, 0xFFFFFFFF, red));
        poseStack.translate(0, -SUNK, 0);
        poseStack.rotateDegrees(Axis.YP, 180);
        poseStack.scale(PX, PX, PX);
        view.layer(collector.order(0), poseStack, RenderTypes.entityCutoutCull(red ? TAR_RED : body.skin()), (pose, vc) -> TarrMesh.emitBody(pose, vc, body, light, none, red ? 3 : 1, red ? 1.5F : 1, red));
        view.layer(collector.order(1), poseStack, RenderTypes.eyes(SlimeBodyMesh.WHITE), face::emitGlow);
        view.layer(collector.order(2), poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), face::emitSolid);
        poseStack.popPose();
    }

    /** The ball of water that the Vacpack fills its tank from, and a ribbon of water round its foot. */
    private static void ball(State s, PoseStack poseStack, SubmitNodeCollector collector) {
        float t = s.t;
        poseStack.translate(0.5F, 1.9F + 0.05F * Mth.sin(t * 1.7), 0.5F);
        poseStack.rotateDegrees(Axis.YP, t * 24 % 360);
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(BALL), (pose, vc) -> WATER.emit(pose, vc, t, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, true));
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(RIBBON), (pose, vc) -> {
            for (int k = 0; k < 16; k++) {
                float u = k * 0.25F;
                ribbon(pose, vc, k, 0.06F, u, 0);
                ribbon(pose, vc, k, -0.06F, u, 0.125F);
                ribbon(pose, vc, k + 1, -0.06F, u + 0.25F, 0.125F);
                ribbon(pose, vc, k + 1, 0.06F, u + 0.25F, 0);
            }
        });
    }

    private static void ribbon(PoseStack.Pose pose, VertexConsumer vc, int k, float up, float u, float v) {
        float a = k * Mth.PI / 8;
        corner(pose, vc, Mth.cos(a) * 0.54F, up - 0.57F + 0.09F * Mth.sin(2 * a), Mth.sin(a) * 0.54F, u, v, 0xFFFFFFFF);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, int argb) {
        vc.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** It hangs from its block's top. */
    private static void sprinkler(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0, 1, 0);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(SPRINKLER), (pose, vc) -> PartModel.large("core_sprinkler").render(pose, vc, light, 0xFFFFFFFF));
        poseStack.popPose();
        if (s.runs == 0) return;
        float t = s.t, fallen = Math.min(FALL, 14 * s.runs * s.runs);
        float ex = (float) (camera.pos.x - s.blockPos.getX() - 0.5), ez = (float) (camera.pos.z - s.blockPos.getZ() - 0.5);
        poseStack.translate(0.5F, 0, 0.5F);
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(STREAM), (pose, vc) -> streams(pose, vc, t, fallen, ex, ez));
    }

    /** Threads of water from the sprinkler's holes, a little wider apart farther down; each turns its flat side to the eye at (ex, ez). */
    static void streams(PoseStack.Pose pose, VertexConsumer vc, float t, float fallen, float ex, float ez) {
        for (int i = 0; i < STREAMS; i++) {
            float a = i * 2.4F, r = 0.25F + 1.3F * Mth.sqrt((i + 0.5F) / STREAMS), x = r * Mth.cos(a), z = r * Mth.sin(a);
            float tx = ex - x, tz = ez - z, l = Math.max(1.0E-4F, Mth.sqrt(tx * tx + tz * tz)), rx = tz / l, rz = -tx / l;
            float u = (i % 8) / 8F, drift = (i * 0.37F - t * SPEED / 4) % 1;                // the picture is four blocks long
            for (int part = 0; part < 3; part++) {
                float from = fallen * part / 3, to = fallen * (part + 1) / 3;
                for (int c = 0; c < 4; c++) {
                    float down = c == 0 || c == 3 ? from : to, side = c < 2 ? -1 : 1, apart = 1 + 0.02F * down, half = (0.05F + 0.004F * down) * side;
                    int alpha = Math.round(255 * Mth.clamp((FALL - down) / 3, 0, 1));
                    corner(pose, vc, x * apart + rx * half, NOZZLE - down, z * apart + rz * half, u + (side > 0 ? 0.125F : 0), down / 4 + drift, alpha << 24 | 0xFFFFFF);
                }
            }
        }
    }

    private static void barrier(State s, PoseStack poseStack, SubmitNodeCollector collector) {
        Look l = s.look;
        if (l.skin == null) l.skin = new CoreBarrierMesh();
        CoreBarrierMesh skin = l.skin.compute(l.red, l.size, s.t);
        boolean red = l.red > 0.5F;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F - CoreSprinklerBlock.CORE, 0.5F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(red ? BARRIER_RED : BARRIER), (pose, vc) -> skin.emit(pose, vc, red));
        poseStack.popPose();
    }
}
