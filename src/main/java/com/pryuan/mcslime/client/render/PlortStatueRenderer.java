package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.slime.SlimeSpecies;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The plort statue's slime, as in SR2: a grey stone likeness of the slime whose plort opens it ({@link PlortStatueMesh}),
 * with two lit eyes and a wide round mouth holding a diamond frame, standing on the ground and facing the way the statue
 * faces. Fed, it stays stone: its plort sits in the frame, softly lit, and its eyes burn brighter. Slimes SR2 has no
 * statue of get SR2's plain body with their own trait meshes on it, in the same stone.
 */
public class PlortStatueRenderer implements BlockEntityRenderer<PlortStatueBlockEntity, PlortStatueRenderer.RenderState> {
    private static final Identifier STONE = Identifier.fromNamespaceAndPath("mcslime", "textures/entity/plort_statue_stone.png");
    /** The stone texture is 64 texels, 16 to a block. */
    private static final float UV = 16.0F / 64.0F;
    /** The size of a living slime's trait meshes on the statue's body. */
    private static final float TRAITS = 1.15F;
    /** The plort item's own cube is 0.45 across as an item in a frame: this stands it corner to corner in the diamond. */
    private static final float PLORT_SCALE = 1.35F, PLORT_DEPTH = 0.66F;

    /**
     * A slime's statue: which mesh, the stone's tint, the paint worn into it and how strong, the eyes, and how brightly
     * they are lit (0 as the stone around them .. 15). Twin's second stone and eye are in {@code stoneB} .. {@code eyeB}.
     */
    private record Look(PlortStatueMesh.Kind kind, int stone, int paint, float strength, int eye, int lit, int stoneB, int paintB, int eyeB) {
        Look(PlortStatueMesh.Kind kind, int stone, int paint, float strength, int eye) { this(kind, stone, paint, strength, eye, 15, stone, paint, eye); }
    }

    private static final int GREY = 0xFAF2F7, GLOW = 0xFF4D29;
    private static final Map<SlimeSpecies, Look> LOOKS = new EnumMap<>(SlimeSpecies.class);

    /** The looks SR2 has a statue for; seen in SR2 or from its stones, but for the eyes of Rock and Tabby to Ringtail. */
    private static Look look(SlimeSpecies sp) {
        return LOOKS.computeIfAbsent(sp, s -> switch (s) {
            case TWIN -> new Look(PlortStatueMesh.Kind.TWIN, 0xFCF0F7, 0xFFB8D6, 0.45F, 0xFF8CA8, 15, 0xE6F2FF, 0x99DBFF, 0x29E6FF);
            case SHADOW -> new Look(PlortStatueMesh.Kind.SHADOW, 0xF0EBF2, 0x2B4075, 0.95F, 0x2E4A44, 0, 0xF0EBF2, 0x2B4075, 0x2E4A44);
            case SLOOMBER -> new Look(PlortStatueMesh.Kind.SLOOMBER, 0x6B5E8A, 0x4D3D75, 0.60F, 0xCCB3FF);
            case ROCK -> new Look(PlortStatueMesh.Kind.ROCK, 0xE6F0FF, 0x80A8EB, 0.45F, 0x73C7FF);
            case BOOM -> new Look(PlortStatueMesh.Kind.BOOM, 0xF5EBF0, 0xFF7361, 0.24F, 0xFF4524);
            case ANGLER -> new Look(PlortStatueMesh.Kind.ANGLER, GREY, 0xB88FF2, 0.28F, 0xE080FF);
            case BATTY -> new Look(PlortStatueMesh.Kind.BATTY, 0xF0EBF7, 0x8566BD, 0.28F, 0xFF40EB);
            case HUNTER -> new Look(PlortStatueMesh.Kind.HUNTER, 0xFFF0E6, 0xDBA899, 0.30F, 0xD65C4F, 9, 0xFFF0E6, 0xDBA899, 0xD65C4F);
            case TABBY -> new Look(PlortStatueMesh.Kind.TABBY, 0xFAF2EB, 0xBDA894, 0.45F, 0xFFB873);
            case PINK -> new Look(PlortStatueMesh.Kind.PLAIN, GREY, 0xFFA8CC, 0.45F, 0xFF85B8);
            case HONEY -> new Look(PlortStatueMesh.Kind.HONEY, 0xFFF2E6, 0xFFAD4D, 0.45F, 0xFFB32E);
            case FLUTTER -> new Look(PlortStatueMesh.Kind.FLUTTER, GREY, 0xB88FF2, 0.45F, 0xFF9EDB);
            case PHOSPHOR -> new Look(PlortStatueMesh.Kind.PHOSPHOR, GREY, 0x9E80EB, 0.45F, 0x9E99FF);
            case COTTON -> new Look(PlortStatueMesh.Kind.COTTON, 0xFFFAFA, 0xD1EBFF, 0.45F, 0x9EDBFF);
            case RINGTAIL -> new Look(PlortStatueMesh.Kind.RINGTAIL, 0xFAF0E6, 0xB38F75, 0.45F, 0xFFB866);
            default -> new Look(s == SlimeSpecies.SABER ? PlortStatueMesh.Kind.SABER : PlortStatueMesh.Kind.PLAIN, GREY, s.getOuterColor(), 0.35F, pale(s.getOuterColor()));
        });
    }

    private static int pale(int rgb) {
        return ((rgb >> 16 & 255) + 255) / 2 << 16 | ((rgb >> 8 & 255) + 255) / 2 << 8 | ((rgb & 255) + 255) / 2;
    }

    public PlortStatueRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public @Nullable SlimeSpecies species;
        public boolean active;
        public float yaw;
        public float scale = 1.0F;
        /** Close enough for the finely cut mesh. */
        public boolean near = true;
        public float shiftX, shiftZ, tilt;
        public final net.minecraft.client.renderer.item.ItemStackRenderState plort = new net.minecraft.client.renderer.item.ItemStackRenderState();
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(PlortStatueBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        try {
            state.species = SlimeSpecies.valueOf(be.getRequiredSpecies().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            state.species = null;
        }
        var bs = be.getBlockState();
        state.active = bs.hasProperty(PlortStatueBlock.ACTIVATED) && bs.getValue(PlortStatueBlock.ACTIVATED);
        Direction facing = bs.hasProperty(PlortStatueBlock.FACING) ? bs.getValue(PlortStatueBlock.FACING) : Direction.NORTH;
        state.yaw = facing.toYRot();
        state.scale = be.getScale();
        double far = 24.0 * Math.max(1.0F, state.scale);
        state.near = cameraPos.distanceToSqr(Vec3.atCenterOf(be.getBlockPos())) < far * far;
        state.tilt = be.getTilt();
        state.shiftX = facing.getStepX() * be.getShift();
        state.shiftZ = facing.getStepZ() * be.getShift();
        state.plort.clear();
        if (state.active && state.species != null && be.getLevel() != null) {
            net.minecraft.world.item.Item item = com.pryuan.mcslime.registry.McSlimeItems.getPlortItem(state.species);
            if (item != null) net.minecraft.client.Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.plort,
                    new net.minecraft.world.item.ItemStack(item), net.minecraft.world.item.ItemDisplayContext.FIXED, be.getLevel(), null, 0);
        }
        // the block is solid, so its own cell is dark: light the slime with the air it sits in
        if (be.getLevel() != null) {
            state.lightCoords = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above());
            // a leaning one may be set in a wall, with stone over it: the air before its mouth lights it then
            if (state.tilt != 0.0F) state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(be.getLevel(),
                    net.minecraft.core.BlockPos.containing(be.mouth().add(facing.getStepX() * 0.7, 0.0, facing.getStepZ() * 0.7))));
        }
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.species == null) return;
        poseStack.pushPose();
        if (s.shiftX != 0.0F || s.shiftZ != 0.0F) poseStack.translate(s.shiftX, 0.0, s.shiftZ);
        if (s.scale != 1.0F) {
            // a bigger statue (L6's avenue) grows from the middle of its block's floor
            poseStack.translate(0.5, 0.0, 0.5);
            poseStack.scale(s.scale, s.scale, s.scale);
            poseStack.translate(-0.5, 0.0, -0.5);
        }
        submitStatue(poseStack, collector, s.species, s.yaw, s.active, s.plort.isEmpty() ? null : s.plort, s.lightCoords, s.scale, s.tilt, s.near ? 1 : 0);
        poseStack.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(PlortStatueBlockEntity be) {
        var p = be.getBlockPos();
        if (be.getTilt() != 0.0F) {     // leaning, any part of it may come round to any side of its middle
            double k = Math.max(1.0, be.getScale()), d = k * 1.45 + Math.abs(be.getShift()), y = p.getY() + PlortStatueBlockEntity.MIDDLE * be.getScale();
            return new net.minecraft.world.phys.AABB(p.getX() + 0.5 - d, y - d, p.getZ() + 0.5 - d, p.getX() + 0.5 + d, y + d, p.getZ() + 0.5 + d);
        }
        double r = Math.max(1.0, be.getScale()) * 1.3 + Math.abs(be.getShift());     // Hunter's tail reaches 1.28 back
        return new net.minecraft.world.phys.AABB(p.getX() + 0.5 - r, p.getY(), p.getZ() + 0.5 - r,
                p.getX() + 0.5 + r, p.getY() + 1.6 * Math.max(1.0, be.getScale()), p.getZ() + 0.5 + r);
    }

    /**
     * The statue in block space (0..1, standing on y 0, centred in x and z) facing {@code yaw}; shared by the block
     * and its inventory icon ({@link PlortStatueSpecialRenderer}). {@code plort}, when given, sits in the frame.
     * {@code scale} is what the pose already carries, so the stone stays at 16 texels to a block. It leans {@code tilt}
     * degrees forward round its middle, plort, eyes and all.
     */
    public static void submitStatue(PoseStack poseStack, SubmitNodeCollector collector, SlimeSpecies sp, float yaw, boolean fed,
                                    net.minecraft.client.renderer.item.@Nullable ItemStackRenderState plort, int light, float scale, float tilt, int detail) {
        final Look look = look(sp);
        final PlortStatueMesh mesh = PlortStatueMesh.of(look.kind(), detail);
        final int overlay = OverlayTexture.NO_OVERLAY;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, 180.0F - yaw);
        if (tilt != 0.0F) {
            poseStack.translate(0.0F, PlortStatueBlockEntity.MIDDLE, 0.0F);
            poseStack.rotateDegrees(Axis.XP, -tilt);     // still looking along -z here
            poseStack.translate(0.0F, -PlortStatueBlockEntity.MIDDLE, 0.0F);
        }

        if (look.kind() == PlortStatueMesh.Kind.PLAIN && sp != SlimeSpecies.PINK) {
            // SR2 has no statue of it: its ears, horns, crystals ... from the slime's own trait meshes, in the same stone
            poseStack.pushPose();
            if (sp == SlimeSpecies.DERVISH) {       // the statue's mouth is lower than the slime's: its ring dips a little more in front, under the plort
                poseStack.translate(0.0F, 0.43F, 0.0F);
                poseStack.rotateDegrees(Axis.XP, -9.0F);
                poseStack.translate(0.0F, -0.43F, 0.0F);
            }
            float xz = TRAITS * SlimeTraitMeshes.speciesScaleXZ(sp), y = TRAITS * SlimeTraitMeshes.speciesScaleY(sp);
            poseStack.scale(xz / 16.0F, y / 16.0F, xz / 16.0F);
            SlimeTraitMeshes.nextStatue = 1.0F;
            SlimeTraitMeshes.submitAll(collector, poseStack, sp, null, false, false, SlimeBodyMesh.Params.REST, 0.0F, 0.0F, light, overlay, null);
            poseStack.popPose();
        }

        // the meshes look along -z and are 16 to a block; the statue's looks along +z, in SR2's metres
        poseStack.rotateDegrees(Axis.YP, 180.0F);
        poseStack.scale(PlortStatueMesh.BLOCKS, PlortStatueMesh.BLOCKS, PlortStatueMesh.BLOCKS);
        final float uv = PlortStatueMesh.BLOCKS * scale * UV;
        collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(STONE), (pose, vc) -> {
            stone(pose, vc, mesh.quads(PlortStatueMesh.Slot.STONE), look.stone(), look.paint(), look.strength(), uv, light);
            stone(pose, vc, mesh.quads(PlortStatueMesh.Slot.STONE_B), look.stoneB(), look.paintB(), look.strength(), uv, light);
        });
        final int lit = LightCoordsUtil.lightCoordsWithEmission(light, fed ? Math.min(15, look.lit() + 6) : look.lit());
        final float white = (fed ? 0.45F : 0.12F) * look.lit() / 15.0F;     // eyes of stone (Hunter, Shadow) stay stone
        // culled: the cracks stand off the stone, and those on its far side would peep past its outline
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
            glow(pose, vc, mesh.quads(PlortStatueMesh.Slot.EYE), look.eye(), white, lit, tilt);
            glow(pose, vc, mesh.quads(PlortStatueMesh.Slot.EYE_B), look.eyeB(), white, lit, tilt);
            glow(pose, vc, mesh.quads(PlortStatueMesh.Slot.GLOW), GLOW, 0.0F, lit, tilt);
        });

        // fed: the plort sits in the frame, softly lit
        if (plort != null) {
            poseStack.pushPose();
            poseStack.translate(0.0F, PlortStatueMesh.PLORT_Y, PlortStatueMesh.PLORT_Z);
            poseStack.scale(PLORT_SCALE, PLORT_SCALE, PLORT_DEPTH);
            poseStack.rotateDegrees(Axis.YP, 180.0F);
            poseStack.rotateDegrees(Axis.ZP, 45.0F);   // the plort turned point-down, like the diamond frame
            PlortOutlineSpecialRenderer.hidden = true;
            try {
                plort.submit(poseStack, collector, LightCoordsUtil.lightCoordsWithEmission(light, 10), overlay, 0);
            } finally {
                PlortOutlineSpecialRenderer.hidden = false;
            }
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /** The stone, its texture laid flat from the side each quad looks to. */
    private static void stone(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, float[] q, int stone, int paint, float strength, float uv, int light) {
        final float r = (stone >> 16 & 255) / 255.0F, g = (stone >> 8 & 255) / 255.0F, b = (stone & 255) / 255.0F;
        final float pr = (paint >> 16 & 255) / 255.0F - r, pg = (paint >> 8 & 255) / 255.0F - g, pb = (paint & 255) / 255.0F - b;
        for (int i = 0; i < q.length; i += PlortStatueMesh.STRIDE) {
            float x = q[i], y = q[i + 1], z = q[i + 2], shade = q[i + 6], k = q[i + 8] * strength;
            int side = (int) q[i + 7];
            vc.addVertex(pose, x, y, z)
                    .setColor(Math.min(1.0F, (r + pr * k) * shade), Math.min(1.0F, (g + pg * k) * shade), Math.min(1.0F, (b + pb * k) * shade), 1.0F)
                    .setUv((side == 0 ? z : x) * uv, (side == 1 ? z : -y) * uv)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, q[i + 3], q[i + 4], q[i + 5]);
        }
    }

    /** Eyes and cracks: one colour, whiter by {@code white} in the middle; lit evenly, so their normals all point up, however the statue leans. */
    private static void glow(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, float[] q, int rgb, float white, int light, float tilt) {
        final float r = (rgb >> 16 & 255) / 255.0F, g = (rgb >> 8 & 255) / 255.0F, b = (rgb & 255) / 255.0F;
        final float ny = (float) Math.cos(Math.toRadians(tilt)), nz = (float) -Math.sin(Math.toRadians(tilt));
        for (int i = 0; i < q.length; i += PlortStatueMesh.STRIDE) {
            float shade = 0.45F + 0.55F * q[i + 6], w = white * Math.max(0.0F, 2.0F * q[i + 6] - 1.0F);
            vc.addVertex(pose, q[i], q[i + 1], q[i + 2])
                    .setColor((r + (1 - r) * w) * shade, (g + (1 - g) * w) * shade, (b + (1 - b) * w) * shade, 1.0F).setUv(0.5F, 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, ny, nz);
        }
    }
}
