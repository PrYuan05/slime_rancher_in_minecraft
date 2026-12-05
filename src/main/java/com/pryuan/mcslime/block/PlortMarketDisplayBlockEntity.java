package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * BlockEntity backing PlortMarketBoardBlock (single-item OR connected W×H multi-plort list!) & PlortPriceSignBlock.
 * Stores pinned species, connected board dimensions (controller at top-left), page index, and synced live prices/trends
 * for ALL SlimeSpecies so PlortMarketDisplayRenderer can draw Partner's exact board_3x1_stall / board_3x2_list layouts!
 */
public class PlortMarketDisplayBlockEntity extends BlockEntity {
    public record PriceRow(String speciesId, int price, int trend) {}

    private String speciesId = "pink";
    private int displayPrice = 2;
    private int trend = 0; // -1 = down, 0 = flat, +1 = up

    // Connected multi-panel board state (W×H, rendered by top-left controller)
    private boolean controller = true;
    private int boardWidth = 1;
    private int boardHeight = 1;
    private int pageOffset = 0;
    private String encodedList = "";

    public PlortMarketDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PLORT_MARKET_DISPLAY.get(), pos, state);
    }

    public String getSpeciesId() { return speciesId; }
    public int getDisplayPrice() { return displayPrice; }
    public int getTrend() { return trend; }
    public boolean isController() { return controller; }
    public int getBoardWidth() { return boardWidth; }
    public int getBoardHeight() { return boardHeight; }
    public int getPageOffset() { return pageOffset; }

    public List<PriceRow> getPriceRows() {
        if (encodedList == null || encodedList.isEmpty()) {
            // Default live fallback containing all 24 species at base prices
            List<PriceRow> fallback = new ArrayList<>();
            for (SlimeSpecies sp : SlimeSpecies.sellable()) {
                fallback.add(new PriceRow(sp.getId(), Math.max(1, sp.getBaseEmeraldPrice()), 0));
            }
            return fallback;
        }
        List<PriceRow> rows = new ArrayList<>();
        for (String tok : encodedList.split(";")) {
            String[] p = tok.split(":");
            if (p.length == 3) {
                try {
                    rows.add(new PriceRow(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2])));
                } catch (NumberFormatException ignored) {}
            }
        }
        return rows;
    }

    public void setBoardLayout(boolean controller, int width, int height, @Nullable ServerLevel serverLevel) {
        this.controller = controller;
        this.boardWidth = Math.max(1, width);
        this.boardHeight = Math.max(1, height);
        if (serverLevel != null) {
            refreshAllPrices(serverLevel);
        } else {
            setChanged();
        }
    }

    public void nextPage(@Nullable ServerLevel serverLevel) {
        this.pageOffset++;
        setChanged();
        if (serverLevel != null) {
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void setPinnedSpecies(SlimeSpecies species, @Nullable ServerLevel serverLevel) {
        if (species == null) return;
        this.speciesId = species.getId();
        if (serverLevel != null) {
            refreshAllPrices(serverLevel);
        } else {
            this.displayPrice = Math.max(1, species.getBaseEmeraldPrice());
            this.trend = 0;
            setChanged();
        }
    }

    public void setDisplaySnapshot(String speciesId, int price, int trend) {
        this.speciesId = speciesId;
        this.displayPrice = price;
        this.trend = trend;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void refreshAllPrices(ServerLevel serverLevel) {
        PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
        market.tickDayCheck(serverLevel);

        SlimeSpecies pinned = SlimeSpecies.byId(speciesId);
        if (pinned == null) pinned = SlimeSpecies.PINK;
        PlortMarketCalculator.MarketEntry pEntry = market.getCalculator().getEntry(pinned);
        int pBonus = PlortIntakeBlock.computeVillageBonusPercent(serverLevel, worldPosition, pinned);
        this.displayPrice = Math.max(1, Math.round(pEntry.currentPrice * (100 + pBonus) / 100.0F));
        this.trend = Integer.compare(pEntry.currentPrice, pEntry.previousPrice);

        // Build full 24-species synced list (pinned species first!)
        StringBuilder sb = new StringBuilder();
        List<SlimeSpecies> ordered = new ArrayList<>();
        ordered.add(pinned);
        for (SlimeSpecies sp : SlimeSpecies.sellable()) {
            if (sp != pinned) ordered.add(sp);
        }
        for (SlimeSpecies sp : ordered) {
            PlortMarketCalculator.MarketEntry e = market.getCalculator().getEntry(sp);
            int bonus = PlortIntakeBlock.computeVillageBonusPercent(serverLevel, worldPosition, sp);
            int price = Math.max(1, Math.round(e.currentPrice * (100 + bonus) / 100.0F));
            int tr = Integer.compare(e.currentPrice, e.previousPrice);
            if (!sb.isEmpty()) sb.append(';');
            sb.append(sp.getId()).append(':').append(price).append(':').append(tr);
        }
        this.encodedList = sb.toString();
        setChanged();
        serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("SpeciesId", speciesId);
        out.putInt("DisplayPrice", displayPrice);
        out.putInt("Trend", trend);
        out.putBoolean("Controller", controller);
        out.putInt("BoardW", boardWidth);
        out.putInt("BoardH", boardHeight);
        out.putInt("PageOffset", pageOffset);
        out.putString("EncodedList", encodedList);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        this.speciesId = in.getStringOr("SpeciesId", "pink");
        this.displayPrice = in.getIntOr("DisplayPrice", 2);
        this.trend = in.getIntOr("Trend", 0);
        this.controller = in.getBooleanOr("Controller", true);
        this.boardWidth = Math.max(1, in.getIntOr("BoardW", 1));
        this.boardHeight = Math.max(1, in.getIntOr("BoardH", 1));
        this.pageOffset = in.getIntOr("PageOffset", 0);
        this.encodedList = in.getStringOr("EncodedList", "");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putString("SpeciesId", speciesId);
        tag.putInt("DisplayPrice", displayPrice);
        tag.putInt("Trend", trend);
        tag.putBoolean("Controller", controller);
        tag.putInt("BoardW", boardWidth);
        tag.putInt("BoardH", boardHeight);
        tag.putInt("PageOffset", pageOffset);
        tag.putString("EncodedList", encodedList);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
