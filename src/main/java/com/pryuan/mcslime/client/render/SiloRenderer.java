package com.pryuan.mcslime.client.render;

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

/** Silo ports: each port window shows the item it holds (selected slot first) and how many, like the SR2 port screens. */
public class SiloRenderer implements BlockEntityRenderer<SiloBlockEntity, SiloRenderer.RenderState> {
    private final Font font;
    private final ItemModelResolver itemModelResolver;

    public SiloRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class Port {
        public final ItemStackRenderState icon = new ItemStackRenderState();
        public boolean hasItem;
        public int count;
        public int slot;
        public boolean selected;
    }

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public int ports = 1;
        public final Port[] port = {new Port(), new Port(), new Port(), new Port()};
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(SiloBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumbling);
        var bs = be.getBlockState();
        state.facing = bs.hasProperty(SiloBlock.FACING) ? bs.getValue(SiloBlock.FACING) : Direction.NORTH;
        state.ports = be.ports();
        int sel = be.selected();
        for (int p = 0; p < 4; p++) {
            Port port = state.port[p];
            port.hasItem = false;
            if (p >= state.ports) continue;
            int base = p * SiloBlockEntity.SLOTS_PER_PORT;
            int show = -1;
            if (sel / SiloBlockEntity.SLOTS_PER_PORT == p && be.countAt(sel) > 0) show = sel;
            for (int k = 0; k < SiloBlockEntity.SLOTS_PER_PORT && show < 0; k++) if (be.countAt(base + k) > 0) show = base + k;
            port.selected = sel / SiloBlockEntity.SLOTS_PER_PORT == p;
            port.slot = show < 0 ? (port.selected ? sel : base) : show;
            if (show < 0) continue;
            port.hasItem = true;
            port.count = be.countAt(show);
            itemModelResolver.updateForTopItem(port.icon, new ItemStack(be.itemAt(show)), ItemDisplayContext.GUI, be.getLevel(), null, (int) be.getBlockPos().asLong() + p);
        }
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        for (int p = 0; p < state.ports; p++) {
            Direction face = state.facing;
            for (int k = 0; k < p; k++) face = face.getClockWise();
            Port port = state.port[p];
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
            poseStack.translate(0.0, 0.0, 7.0 / 16.0 + 0.012);   // port window sits on the 14 px wide body
            if (port.hasItem) {
                poseStack.pushPose();
                poseStack.translate(0.0, 0.12, 0.0);
                poseStack.scale(0.34F, 0.34F, 0.02F);
                port.icon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
            }
            poseStack.pushPose();
            poseStack.translate(0.0, -0.13, 0.004);
            float s = 1.0F / 64.0F;
            poseStack.scale(s, -s, s);
            String txt = port.hasItem ? String.valueOf(port.count) : "-";
            FormattedCharSequence seq = Component.literal(txt).getVisualOrderText();
            collector.submitText(poseStack, -font.width(seq) / 2.0F, 0.0F, seq, false, Font.DisplayMode.POLYGON_OFFSET,
                    light, port.selected ? 0xFFFFE27A : 0xFFE8F4FF, 0, 0);
            String slotTxt = (port.slot % SiloBlockEntity.SLOTS_PER_PORT + 1) + "/" + SiloBlockEntity.SLOTS_PER_PORT;
            FormattedCharSequence seq2 = Component.literal(slotTxt).getVisualOrderText();
            poseStack.translate(0, 10, 0);
            poseStack.scale(0.7F, 0.7F, 0.7F);
            collector.submitText(poseStack, -font.width(seq2) / 2.0F, 0.0F, seq2, false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFF9FC4E8, 0, 0);
            poseStack.popPose();
            poseStack.popPose();
        }
    }
}
