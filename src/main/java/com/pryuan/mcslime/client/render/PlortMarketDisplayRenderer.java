package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PlortMarketBoardBlock;
import com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity;
import com.pryuan.mcslime.block.PlortPriceSignBlock;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Live BlockEntityRenderer for PlortMarketBoardBlock & PlortPriceSignBlock (Partner's machines_plan.md §2):
 * - Price Sign (1×1): [Plort] ▸ [Emerald] + ink price.
 * - Single Board (1×1): large Plort icon + Emerald + chalk price + trend arrow.
 * - Connected Board (W×H, e.g. 3×1 stall or 3×2 full market): seamless header "[Emerald] Plort Prices 1/2"
 *   + W columns × floor((16H-4)/3.5)-1 rows displaying ALL 24 plort prices with auto/manual paging!
 */
public class PlortMarketDisplayRenderer implements BlockEntityRenderer<PlortMarketDisplayBlockEntity, PlortMarketDisplayRenderer.RenderState> {
    private final Font font;
    private final ItemModelResolver itemModelResolver;

    public PlortMarketDisplayRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.itemModelResolver = context.itemModelResolver();
    }

    public static class RowEntry {
        public final ItemStackRenderState icon = new ItemStackRenderState();
        public int price;
        public int trend;
    }

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.SOUTH;
        public boolean isSign = false;
        public boolean controller = true;
        public int boardW = 1;
        public int boardH = 1;
        public int pageNum = 1;
        public int totalPages = 1;
        public int price = 2;
        public int trend = 0;
        public final ItemStackRenderState plortIcon = new ItemStackRenderState();
        public final ItemStackRenderState emeraldIcon = new ItemStackRenderState();
        public final List<RowEntry> visibleRows = new ArrayList<>();
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(PlortMarketDisplayBlockEntity be) {
        return AABB.ofSize(Vec3.atCenterOf(be.getBlockPos()), 8.0, 8.0, 8.0);
    }

    @Override
    public void extractRenderState(
            PlortMarketDisplayBlockEntity be,
            RenderState state,
            float partialTick,
            Vec3 cameraPos,
            @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        if (bs.getBlock() instanceof PlortPriceSignBlock) {
            state.isSign = true;
            state.facing = bs.getValue(PlortPriceSignBlock.FACING);
            state.controller = true;
            state.boardW = 1;
            state.boardH = 1;
        } else if (bs.getBlock() instanceof PlortMarketBoardBlock) {
            state.isSign = false;
            state.facing = bs.getValue(PlortMarketBoardBlock.FACING);
            state.controller = be.isController();
            state.boardW = be.getBoardWidth();
            state.boardH = be.getBoardHeight();
        }
        state.price = be.getDisplayPrice();
        state.trend = be.getTrend();
        state.visibleRows.clear();

        if (!state.controller) return;

        int seed = (int) be.getBlockPos().asLong();
        itemModelResolver.updateForTopItem(state.emeraldIcon, new ItemStack(Items.EMERALD), ItemDisplayContext.GUI, be.getLevel(), null, seed + 1);

        if (state.isSign || state.boardW * state.boardH == 1) {
            Item plortItem = BuiltInRegistries.ITEM.getValue(McSlimeMod.id(be.getSpeciesId() + "_plort"));
            ItemStack plortStack = (plortItem != null && plortItem != Items.AIR)
                    ? new ItemStack(plortItem) : new ItemStack(Items.SLIME_BALL);
            itemModelResolver.updateForTopItem(state.plortIcon, plortStack, ItemDisplayContext.GUI, be.getLevel(), null, seed);
            return;
        }

        // Connected W×H list mode: per machines_plan.md §2 -> rowsPerCol = floor((16H - 4) / 3.5) - 1
        int rowsPerCol = Math.max(1, (int) Math.floor((16.0 * state.boardH - 4.0) / 3.5) - 1);
        int perPage = state.boardW * rowsPerCol;
        List<PlortMarketDisplayBlockEntity.PriceRow> all = be.getPriceRows();
        state.totalPages = Math.max(1, (all.size() + perPage - 1) / perPage);
        int autoPage = (int) ((System.currentTimeMillis() / 5000L) % state.totalPages);
        int pageIdx = (be.getPageOffset() + autoPage) % state.totalPages;
        state.pageNum = pageIdx + 1;

        int start = pageIdx * perPage;
        int end = Math.min(all.size(), start + perPage);
        for (int i = start; i < end; i++) {
            var pr = all.get(i);
            RowEntry re = new RowEntry();
            re.price = pr.price();
            re.trend = pr.trend();
            Item item = BuiltInRegistries.ITEM.getValue(McSlimeMod.id(pr.speciesId() + "_plort"));
            ItemStack st = (item != null && item != Items.AIR) ? new ItemStack(item) : new ItemStack(Items.SLIME_BALL);
            itemModelResolver.updateForTopItem(re.icon, st, ItemDisplayContext.GUI, be.getLevel(), null, seed + 10 + i);
            state.visibleRows.add(re);
        }
    }

    @Override
    public int getViewDistance() {
        return 24;
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.controller) return;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        float yRot = switch (state.facing) {
            case SOUTH -> 0.0F;
            case WEST -> -90.0F;
            case NORTH -> 180.0F;
            case EAST -> 90.0F;
            default -> 0.0F;
        };
        poseStack.mulPose(new Matrix4f().rotateY((float) Math.toRadians(yRot)));

        float zFront = -0.5F + (state.isSign ? 2.15F / 16.0F : 1.18F / 16.0F);
        poseStack.translate(0.0, 0.0, zFront);

        int light = state.lightCoords;

        if (state.isSign) {
            String priceStr = state.price > 99 ? "99+" : String.valueOf(state.price);
            // 使用者：「plort 太接近邊框且沒寫多少錢」→ 粉晶置中、縮小離開白框；下面一行「綠寶石＋價格」並排，讀成「3 顆綠寶石」
            poseStack.pushPose();
            poseStack.translate(0.0, 0.13, 0.008);
            poseStack.scale(0.28F, 0.28F, 0.02F);
            DynamicZoneDeviceRenderer.faceUp(poseStack);
            state.plortIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            float scale = 1.0F / 36.0F;
            FormattedCharSequence text = Component.literal(priceStr).getVisualOrderText();
            float coin = 0.22F, gap = 0.01F, textW = (font.width(text) - 1) * scale;
            float startX = -(coin + gap + textW) / 2.0F;
            poseStack.pushPose();
            poseStack.translate(startX + coin / 2.0F, -0.185, 0.008);
            poseStack.scale(coin, coin, 0.02F);
            DynamicZoneDeviceRenderer.faceUp(poseStack);
            state.emeraldIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(startX + coin + gap, -0.09, 0.01);
            poseStack.scale(scale, -scale, scale);
            collector.submitText(poseStack, 0.0F, 0.0F, text, false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFFF6E8CC, 0, 0);   // 奶油色字：價格牌改成深藍螢幕（牧場白藍配色）
            poseStack.popPose();
        } else if (state.boardW * state.boardH == 1) {
            String priceStr = state.price > 99 ? "99+" : String.valueOf(state.price);
            poseStack.pushPose();
            poseStack.translate(0.0, 0.13, 0.008);
            poseStack.scale(0.42F, 0.42F, 0.02F);
            state.plortIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(-0.22, -0.22, 0.008);
            poseStack.scale(0.20F, 0.20F, 0.02F);
            state.emeraldIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(0.06, -0.16, 0.01);
            float scale = 1.0F / 44.0F;
            poseStack.scale(scale, -scale, scale);
            String arrow = state.trend > 0 ? " ▲" : (state.trend < 0 ? " ▼" : " -");
            int color = state.trend > 0 ? 0xFF7CF27C : (state.trend < 0 ? 0xFFFF6E6E : 0xFFE8EFE8);
            FormattedCharSequence text = Component.literal(priceStr + arrow).getVisualOrderText();
            collector.submitText(poseStack, -font.width(text) / 2.0F, 0.0F, text, false, Font.DisplayMode.POLYGON_OFFSET, light, color, 0, 0);
            poseStack.popPose();
        } else {
            // Connected W×H Multi-Column List Mode (matches board_3x1_stall.png & board_3x2_list.png!)
            // Controller block occupies x ∈ [-0.5, +0.5], y ∈ [-0.5, +0.5]; full W×H board occupies:
            // x ∈ [-0.5, -0.5 + W], y ∈ [0.5 - H, 0.5]
            float W = state.boardW;
            float H = state.boardH;
            float centerX = -0.5F + W * 0.5F;
            float topY = 0.5F - 2.2F / 16.0F; // just below 2px top frame
            float textScale = 1.0F / 48.0F;

            // Header row: [Emerald] Plort Prices (1/2)
            String header = state.totalPages > 1
                    ? "Plort Prices " + state.pageNum + "/" + state.totalPages
                    : "Plort Prices";
            FormattedCharSequence hdrSeq = Component.literal(header).getVisualOrderText();
            float hdrHalfW = font.width(hdrSeq) * textScale * 0.5F;

            poseStack.pushPose();
            poseStack.translate(centerX - hdrHalfW - 0.13F, topY - 0.08F, 0.008);
            poseStack.scale(0.18F, 0.18F, 0.02F);
            state.emeraldIcon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(centerX + 0.05F, topY, 0.01);
            poseStack.scale(textScale, -textScale, textScale);
            collector.submitText(poseStack, -font.width(hdrSeq) / 2.0F, 0.0F, hdrSeq, false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFFF2F6EE, 0, 0);
            poseStack.popPose();

            // Multi-column rows: 1 column per block width, 3.5/16 block row height
            int rowsPerCol = Math.max(1, (int) Math.floor((16.0 * H - 4.0) / 3.5) - 1);
            float rowStep = 3.5F / 16.0F;
            float firstRowY = topY - rowStep;
            float innerLeft = -0.5F + 2.5F / 16.0F;
            float colWidth = (W - 5.0F / 16.0F) / W;

            for (int idx = 0; idx < state.visibleRows.size(); idx++) {
                int col = idx / rowsPerCol;
                int row = idx % rowsPerCol;
                if (col >= state.boardW) break;

                RowEntry re = state.visibleRows.get(idx);
                float cellX = innerLeft + col * colWidth;
                float cellY = firstRowY - row * rowStep;

                // Plort icon
                poseStack.pushPose();
                poseStack.translate(cellX + 0.11F, cellY - 0.08F, 0.008);
                poseStack.scale(0.18F, 0.18F, 0.02F);
                re.icon.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();

                // Price + colored trend arrow
                String pStr = re.price > 99 ? "99+" : String.valueOf(re.price);
                String arrow = re.trend > 0 ? " ▲" : (re.trend < 0 ? " ▼" : " -");
                int arrowCol = re.trend > 0 ? 0xFF7CF27C : (re.trend < 0 ? 0xFFFF6E6E : 0xFFAAB8AA);

                poseStack.pushPose();
                poseStack.translate(cellX + 0.25F, cellY, 0.01);
                poseStack.scale(textScale, -textScale, textScale);
                FormattedCharSequence pSeq = Component.literal(pStr).getVisualOrderText();
                collector.submitText(poseStack, 0.0F, 0.0F, pSeq, false, Font.DisplayMode.POLYGON_OFFSET, light, 0xFFF2F6EE, 0, 0);
                FormattedCharSequence aSeq = Component.literal(arrow).getVisualOrderText();
                collector.submitText(poseStack, font.width(pSeq), 0.0F, aSeq, false, Font.DisplayMode.POLYGON_OFFSET, light, arrowCol, 0, 0);
                poseStack.popPose();
            }
        }

        poseStack.popPose();
    }
}
