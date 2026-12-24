package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a whole {@link PlortDoorBlock} from its bottom-centre controller. The stone doors of 5 x 5 and 3 x 3 blocks are
 * SR2's round ones ({@link #round}): a round stone with two grooves and a cut gem in a round hole, whose edge takes the
 * colour of the rock round it and stays when the stone has turned and gone down ({@link GemDoorMove}). The wall between
 * the edge and the doorway's corners is blocks' own ({@code GemDoorWallModel}).
 * <p>
 * Other sizes (1 x 1 in very old saves) keep the flat one: a 0.75-block-thick stone slab with
 * SR2's round seal and plort diamond on both faces (textures/block/plort_door_slab.png, 16 px per block, painted by
 * docs/art_spec_v7/story/paint_plort_door.py) and the diamond's crystal core glowing on an unlit layer.
 * <p>
 * Opening (timed to SR2's door_plortgate_01): the crystal flares, the slab shudders and grinds straight down into the
 * floor, clipped at floor level so it never pokes out below whatever it stands on, then the glow fades. A re-locked door
 * rises back up.
 */
public class PlortDoorRenderer implements BlockEntityRenderer<PlortDoorBlockEntity, PlortDoorRenderer.RenderState> {
    public static final Identifier TEX = McSlimeMod.id("textures/block/plort_door_slab.png");
    public static final Identifier GLOW = McSlimeMod.id("textures/block/plort_door_slab_glow.png");
    private static final float TEX_SIZE = 128.0F;
    private static final float HALF_T = 0.375F;   // 12 px thick

    public PlortDoorRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean alongX = true, hidden;
        public int w = 1, h = 1;
        public float sink, shakeX, shakeY, glow;
        /** The stone's tint from the rock round the doorway ({@link DoorRockTint}); the glow is never tinted. */
        public float tr = 1, tg = 1, tb = 1;
        /** The same for a round door, whose two sides may stand in different rock ({@link DoorRockTint#round}). */
        public final float[] sides = new float[DoorRockTint.ROUND];
        /** The Strand entrance's copper gate instead of the slab, how bright the crystal over it is, and the light the gate gets low and high up. */
        public boolean bronze;
        public float lit;
        public final int[] light = new int[2];
        public CardinalLighting shade = CardinalLighting.DEFAULT;
        /** A round door: how far its stone has turned to the right as seen from +z / +x, and the light on that side and on the other. */
        public boolean round, framed;
        public float turn;
        public final GemDoorDraw.@Nullable WallLight[] sideLight = new GemDoorDraw.WallLight[2];
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public AABB getRenderBoundingBox(PlortDoorBlockEntity be) {
        var p = be.getBlockPos();
        double r = be.width() * 0.5 + (be.bronze() ? 1.0 : 0.5);
        return new AABB(p.getX() + 0.5 - r, p.getY(), p.getZ() + 0.5 - r, p.getX() + 0.5 + r, p.getY() + be.height() + 0.5, p.getZ() + 0.5 + r);
    }

    @Override
    public int getViewDistance() { return 96; }

    @Override
    public void extractRenderState(PlortDoorBlockEntity be, RenderState s, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, crumblingOverlay);
        var bs = be.getBlockState();
        s.alongX = !bs.hasProperty(PlortDoorBlock.AXIS) || bs.getValue(PlortDoorBlock.AXIS) == Direction.Axis.X;
        s.w = be.width();
        s.h = be.height();
        s.bronze = be.bronze();
        s.round = be.round();
        s.framed = be.framed() || be.anim >= 0 && be.anim < be.animEnd();
        if (s.bronze && be.getLevel() != null) {
            s.light[0] = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above());
            s.light[1] = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above(3));
            if (be.getLevel() instanceof ClientLevel level) s.shade = level.cardinalLighting();
        }
        if (be.rockTint == null || s.round != (be.rockTint.length == DoorRockTint.ROUND) || be.getLevel() != null && (be.getLevel().getGameTime() + be.getBlockPos().asLong()) % 200L == 0L) {
            be.rockTint = s.round ? DoorRockTint.round(be) : DoorRockTint.of(be);   // when loaded, then now and then (the rock round it may change)
        }
        s.tr = be.rockTint[0];
        s.tg = be.rockTint[1];
        s.tb = be.rockTint[2];
        if (s.round) System.arraycopy(be.rockTint, 0, s.sides, 0, DoorRockTint.ROUND);
        boolean open = bs.hasProperty(PlortDoorBlock.OPEN) && bs.getValue(PlortDoorBlock.OPEN);
        float t = be.anim < 0 ? (open ? be.animEnd() : 0)
                : Mth.lerp(partialTick, be.prevAnim, be.anim);
        long gt = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float time = (gt % 24000L) + partialTick;
        if (s.round) {
            Direction front = s.alongX ? Direction.SOUTH : Direction.EAST;
            for (int side = 0; side < 2 && be.getLevel() != null; side++) {
                s.sideLight[side] = GemDoorDraw.WallLight.before(be.getLevel(), be.getBlockPos(), side == 0 ? front : front.getOpposite(), s.h);
            }
            s.turn = GemDoorMove.turn(t) * (be.seenFromFront ? 1.0F : -1.0F);
            s.sink = GemDoorMove.way(s.h) * GemDoorMove.down(t);
            s.hidden = t >= GemDoorMove.DOWN;
            s.glow = GemDoorMove.glow(t, 0.30F + 0.10F * Mth.sin(time * 0.08F));
            boolean grinds = t > GemDoorMove.SINKS && t < GemDoorMove.DOWN || t > GemDoorMove.TURNS && t < GemDoorMove.TURNED;
            s.shakeX = grinds ? 0.012F * Mth.sin(t * 2.9F) : 0.0F;
            s.shakeY = grinds ? 0.006F * Mth.sin(t * 3.7F + 1.0F) : 0.0F;
            return;
        }

        int flare = PlortDoorBlockEntity.FLARE_END, sinkEnd = PlortDoorBlockEntity.SINK_END, end = PlortDoorBlockEntity.ANIM_END;
        float k = Mth.clamp((t - flare) / (sinkEnd - flare), 0.0F, 1.0F);
        s.sink = s.h * k * k * (3.0F - 2.0F * k);
        s.hidden = t >= sinkEnd - 0.01F;
        if (t > 1.0F && t < sinkEnd) {
            float amp = 0.028F * (t < flare ? t / flare : 1.0F - 0.6F * k);
            s.shakeX = amp * Mth.sin(t * 2.9F);
            s.shakeY = amp * 0.5F * Mth.sin(t * 3.7F + 1.0F);
        } else {
            s.shakeX = s.shakeY = 0.0F;
        }
        float idle = 0.30F + 0.10F * Mth.sin(time * 0.08F);   // locked: the crystal breathes
        if (t <= 0.0F) s.glow = idle;
        else if (t < flare) s.glow = Mth.lerp(t / flare, idle, 1.0F);
        else if (t < sinkEnd) s.glow = 1.0F;
        else s.glow = Math.max(0.0F, 1.0F - (t - sinkEnd) / (end - sinkEnd));
        s.lit = t < flare ? s.glow : 1.0F;      // SR2's indicator stays lit once its beam has come
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.bronze) {
            bronze(s, poseStack, collector);
            return;
        }
        if (s.round) {
            round(s, poseStack, collector);
            return;
        }
        if (s.hidden) return;
        float vis = s.h - s.sink;
        if (vis <= 0.001F) return;
        int light = s.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        if (!s.alongX) poseStack.rotateDegrees(Axis.YP, 90.0F);
        poseStack.translate(s.shakeX, s.shakeY, 0.0F);
        float tr = s.tr, tg = s.tg, tb = s.tb;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX), (pose, vc) -> slab(pose, vc, s.w, s.h, vis, light, false, 1.0F, tr, tg, tb));
        if (s.glow > 0.01F) {
            float g = s.glow;
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(GLOW), (pose, vc) -> slab(pose, vc, s.w, s.h, vis, light, true, g, 1, 1, 1));
        }
        poseStack.popPose();
    }

    private static final Identifier BIG = PixelBoxes.blockTexture("plort_door_5"), SMALL = PixelBoxes.blockTexture("plort_door_3");

    /** SR2's round door: its front half is drawn once for either side. */
    private static void round(RenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
        String name = "plort_door_" + s.h;
        Identifier picture = s.h == 5 ? BIG : SMALL;
        PartModel frame = PartModel.large(name + "_frame"), stone = PartModel.large(name + "_stone"), gem = PartModel.large(name + "_gem");
        float wall = s.alongX ? 1.0F : 0.75F, face = s.alongX ? 1.0F : 0.85F;
        int size = s.h, shine = 7 + Math.round(8.0F * s.glow);
        float turn = s.turn, down = s.sink;
        boolean there = !s.hidden, framed = s.framed;
        for (int side = 0; side < 2; side++) {
            GemDoorDraw.WallLight lit = s.sideLight[side];
            if (lit == null) continue;
            float right = side == 0 ? turn : -turn;
            float[] own = java.util.Arrays.copyOfRange(s.sides, 6 * side, 6 * side + 6);
            int rock = ARGB.colorFromFloat(1.0F, wall * own[0], wall * own[1], wall * own[2]), grey = ARGB.colorFromFloat(1.0F, face * own[3], face * own[4], face * own[5]);
            poseStack.pushPose();
            poseStack.translate(0.5, 0.0, 0.5);
            poseStack.rotateDegrees(Axis.YP, (s.alongX ? 0.0F : 90.0F) + 180.0F * side);
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            if (framed) collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(picture), (pose, vc) -> GemDoorDraw.part(frame, pose, vc, size, 0.0F, 0.0F, rock, lit, 0));
            if (there) {
                poseStack.translate(side == 0 ? s.shakeX : -s.shakeX, 0.0F, 0.0F);
                float into = down - 16.0F * s.shakeY;
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(picture), (pose, vc) -> {
                    GemDoorDraw.part(stone, pose, vc, size, right, into, grey, lit, 0);
                    GemDoorDraw.part(gem, pose, vc, size, right, into, -1, lit, shine);
                });
            }
            poseStack.popPose();
        }
    }

    /** Copper gate and crystal, a quarter of their size in their models (docs/art_spec_v7/strand_gate/build_beam_door.py). */
    private static final Identifier GATE = PixelBoxes.blockTexture("strand_beam_gate"), LIGHT = PixelBoxes.blockTexture("strand_beam_light");
    private static final float SIZE = 4.0F, WALL = 1.5F;      // WALL: from the door's middle to the wall's face, which the frame hangs on

    /** SR2's labyDoorEnergyBeam_bronze: the gate sinks into the floor, the crystal in the seal on either side stays where it is. */
    private static void bronze(RenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        if (!s.alongX) poseStack.rotateDegrees(Axis.YP, 90.0F);
        if (!s.hidden) {
            PartModel gate = PartModel.get("strand_beam_gate");
            float down = s.sink;
            poseStack.pushPose();
            poseStack.translate(s.shakeX - 0.5F * SIZE, s.shakeY - down, -0.5F * SIZE);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(GATE),
                    (pose, vc) -> LabyrinthCopperGateRenderer.above(gate, pose, vc, s.light, s.shade, SIZE, 16.0F * down / SIZE));
            poseStack.popPose();
        }
        PartModel crystal = PartModel.get("strand_beam_light");
        float dim = Mth.clamp(s.lit, 0.0F, 1.0F);
        int colour = ARGB.colorFromFloat(1.0F, Mth.lerp(dim, 0.30F, 1.0F), Mth.lerp(dim, 0.28F, 1.0F), Mth.lerp(dim, 0.42F, 1.0F));
        for (int side = 0; side < 2; side++) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, 180.0F * side);
            poseStack.translate(-0.5F * SIZE, 0.0F, WALL - 0.5F * SIZE);
            poseStack.scale(SIZE, SIZE, SIZE);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(LIGHT), (pose, vc) -> crystal.render(pose, vc, LightCoordsUtil.FULL_BRIGHT, colour));
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /**
     * The slab in local space: x across (-w/2 .. w/2), y up from the floor, z through (-0.375 .. 0.375). Only the part
     * above the floor is drawn: the face texture slides down with the slab (its top stays at the slab's top edge).
     */
    static void slab(PoseStack.Pose pose, VertexConsumer vc, int w, int h, float vis, int light, boolean glowOnly, float tint) {
        slab(pose, vc, w, h, vis, light, glowOnly, tint, 1, 1, 1);
    }

    /** As above, the stone multiplied by (r, g, b): the colour of the rock round the doorway. */
    static void slab(PoseStack.Pose pose, VertexConsumer vc, int w, int h, float vis, int light, boolean glowOnly, float tint, float tr, float tg, float tb) {
        float[] rgb = {tr, tg, tb};
        float x0 = -w * 0.5F, x1 = w * 0.5F;
        // face region: a painted 5 x 5 or 3 x 3 seal, else the 1 x 1 face repeated per block
        int[] region = w == 5 && h == 5 ? new int[]{0, 0, 80} : w == 3 && h == 3 ? new int[]{80, 0, 48} : null;
        if (region != null) {
            float u0 = region[0] / TEX_SIZE, u1 = (region[0] + region[2]) / TEX_SIZE;
            float vTop = region[1] / TEX_SIZE, vBot = (region[1] + region[2] * vis / h) / TEX_SIZE;
            face(pose, vc, x0, x1, 0, vis, u0, u1, vBot, vTop, light, tint * (glowOnly ? 1.0F : 0.86F), rgb);
        } else {
            for (int i = 0; i < w; i++) {
                for (int j = 0; j < h; j++) {
                    float lo = j - (h - vis), hi = lo + 1.0F;   // this cell's span once the slab has sunk
                    if (hi <= 0.0F) continue;
                    float cut = Math.max(0.0F, -lo);
                    float v0 = 48 / TEX_SIZE, v1 = (48 + 16 * (1.0F - cut)) / TEX_SIZE;
                    face(pose, vc, x0 + i, x0 + i + 1, Math.max(0.0F, lo), hi, 96 / TEX_SIZE, 112 / TEX_SIZE, v1, v0, light,
                            tint * (glowOnly ? 1.0F : 0.86F), rgb);
                }
            }
        }
        if (glowOnly) return;
        // edges: polished stone, 16 px per block
        float eu0 = 80 / TEX_SIZE, ev0 = 48 / TEX_SIZE, eT = 12 / TEX_SIZE;
        for (float y = 0.0F; y < vis - 1e-4F; y += 1.0F) {
            float y1 = Math.min(vis, y + 1.0F), dv = (y1 - y) * 16 / TEX_SIZE;
            quad(pose, vc, x0, y, HALF_T, x0, y, -HALF_T, x0, y1, -HALF_T, x0, y1, HALF_T, eu0, ev0 + dv, eu0 + eT, ev0, 0.62F, light, rgb);
            quad(pose, vc, x1, y, -HALF_T, x1, y, HALF_T, x1, y1, HALF_T, x1, y1, -HALF_T, eu0, ev0 + dv, eu0 + eT, ev0, 0.62F, light, rgb);
        }
        for (int i = 0; i < w; i++) {
            float a = x0 + i, b = a + 1.0F;
            quad(pose, vc, a, vis, HALF_T, b, vis, HALF_T, b, vis, -HALF_T, a, vis, -HALF_T, eu0, ev0 + eT, eu0 + 16 / TEX_SIZE, ev0, 1.0F, light, rgb);
        }
    }

    /** Both broad faces (south +z and north -z); u runs left to right as seen from each side. */
    private static void face(PoseStack.Pose pose, VertexConsumer vc, float x0, float x1, float y0, float y1,
                             float u0, float u1, float vBot, float vTop, int light, float shade, float[] rgb) {
        quad(pose, vc, x0, y0, HALF_T, x1, y0, HALF_T, x1, y1, HALF_T, x0, y1, HALF_T, u0, vBot, u1, vTop, shade, light, rgb);
        quad(pose, vc, x1, y0, -HALF_T, x0, y0, -HALF_T, x0, y1, -HALF_T, x1, y1, -HALF_T, u0, vBot, u1, vTop, shade, light, rgb);
    }

    /** p0..p3 = bottom-left, bottom-right, top-right, top-left (counter-clockwise seen from the front). */
    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float ua, float vb, float ub, float vt, float shade, int light, float[] rgb) {
        float r = shade * rgb[0], gr = shade * rgb[1], b = shade * rgb[2];
        // normal straight up: the face shade is baked into the colour, like the block renderer does
        vc.addVertex(pose, x0, y0, z0).setColor(r, gr, b, 1.0F).setUv(ua, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, gr, b, 1.0F).setUv(ub, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(r, gr, b, 1.0F).setUv(ub, vt).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(r, gr, b, 1.0F).setUv(ua, vt).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
