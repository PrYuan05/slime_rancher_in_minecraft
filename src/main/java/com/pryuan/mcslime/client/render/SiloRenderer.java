package com.pryuan.mcslime.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.block.SiloBlock;
import com.pryuan.mcslime.block.SiloBlockEntity;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Silo port panels (SR2 style, see SiloBlock): each row of a port's screen shows the item of one of its 3 slots and how many,
 * like an inventory slot. The bright green frame (textures/misc/silo_select.png, a half-pixel line in the gaps between the rows) stays round the
 * middle row, where the port's chosen slot is; choosing another one moves the rows.
 */
public class SiloRenderer implements BlockEntityRenderer<SiloBlockEntity, SiloRenderer.RenderState> {
    private static final Identifier SELECT = Identifier.fromNamespaceAndPath("mcslime", "textures/misc/silo_select.png");
    private final Font font;
    private final ItemModelResolver itemModelResolver;

    public SiloRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class Slot {
        public final ItemStackRenderState icon = new ItemStackRenderState();
        public boolean hasItem;
        public int count;
    }

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public int ports = 1;
        /** What the rows show, three for each port, from the top. */
        public final Slot[] slot = new Slot[SiloBlockEntity.MAX_PORTS * SiloBlockEntity.SLOTS_PER_PORT];
        { for (int i = 0; i < slot.length; i++) slot[i] = new Slot(); }
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(SiloBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        var bs = be.getBlockState();
        state.facing = bs.hasProperty(SiloBlock.FACING) ? bs.getValue(SiloBlock.FACING) : Direction.NORTH;
        state.ports = SiloBlock.big(bs) ? 0 : be.ports();   // the full-size silo's screens are drawn once its models are in
        for (int i = 0; i < state.slot.length; i++) {
            Slot sl = state.slot[i];
            int from = be.slotInRow(i / SiloBlockEntity.SLOTS_PER_PORT, i % SiloBlockEntity.SLOTS_PER_PORT);
            sl.hasItem = i < be.slotCount() && be.countAt(from) > 0;
            if (!sl.hasItem) continue;
            sl.count = be.countAt(from);
            itemModelResolver.updateForTopItem(sl.icon, new ItemStack(be.itemAt(from)), ItemDisplayContext.GUI, be.getLevel(), null, (int) be.getBlockPos().asLong() + from);
        }
    }

    @Override
    public AABB getRenderBoundingBox(SiloBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return new AABB(p.getX() - 0.1, p.getY(), p.getZ() - 0.1, p.getX() + 1.1, p.getY() + 2.0, p.getZ() + 1.1);
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        Direction face = state.facing;
        for (int p = 0; p < state.ports; p++, face = face.getClockWise()) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.5, 0.5);
            float yRot = switch (face) {
                case SOUTH -> 0.0F;
                case WEST -> -90.0F;
                case NORTH -> 180.0F;
                case EAST -> 90.0F;
                default -> 0.0F;
            };
            poseStack.mulPose(new Matrix4f().rotateY((float) Math.toRadians(yRot)));
            poseStack.translate(0.0, 0.0, 0.5 + 0.5 / 16.0);   // the panel's front stands half a px out of the block
            for (int b = 0; b < SiloBlockEntity.SLOTS_PER_PORT; b++) {
                int idx = p * SiloBlockEntity.SLOTS_PER_PORT + b;
                float by = (SiloBlock.BUTTON_Y[b] - 0.2F * (p % 2)) / 16.0F - 0.5F;   // bottom of the 2 px button; every other panel stands 0.2 px lower
                boolean chosen = b == 1;
                if (chosen) {
                    float x0 = -3.0F / 16.0F, x1 = 3.0F / 16.0F, y0 = by - 0.5F / 16.0F, y1 = by + 2.5F / 16.0F, z = 0.003F;
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(SELECT), (pose, vc) -> {
                        glowVertex(pose, vc, x0, y0, z, 0.0F, 1.0F);
                        glowVertex(pose, vc, x1, y0, z, 1.0F, 1.0F);
                        glowVertex(pose, vc, x1, y1, z, 1.0F, 0.0F);
                        glowVertex(pose, vc, x0, y1, z, 0.0F, 0.0F);
                    });
                }
                Slot sl = state.slot[idx];
                if (!sl.hasItem) continue;
                poseStack.pushPose();
                poseStack.translate(-1.4F / 16.0F, by + 1.0F / 16.0F, 0.006);
                poseStack.scale(0.15F, 0.15F, 0.01F);
                DynamicZoneDeviceRenderer.faceUp(poseStack);
                sl.icon.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);   // the screen is lit
                poseStack.popPose();
                poseStack.pushPose();   // count, bottom-right of the button like an inventory slot
                poseStack.translate(2.5F / 16.0F, by + 1.2F / 16.0F, 0.009);
                float s = 1.0F / 112.0F;
                poseStack.scale(s, -s, s);
                FormattedCharSequence seq = Component.literal(String.valueOf(sl.count)).getVisualOrderText();
                collector.submitText(poseStack, -font.width(seq), 0.0F, seq, false, Font.DisplayMode.POLYGON_OFFSET,
                        0xF000F0, chosen ? 0xFFE4FFB0 : 0xFFE8F4FF, 0, 0);
                poseStack.popPose();
            }
            poseStack.popPose();
        }
    }

    /** Full-bright, upward normal: the frame round the chosen slot is lit the same on every side. */
    private static void glowVertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x, y, z).setColor(1.0F, 1.0F, 1.0F, 1.0F).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0).setNormal(pose, 0, 1, 0);
    }
}
