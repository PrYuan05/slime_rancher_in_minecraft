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

/**
 * BlockEntity backing PlortMarketBoardBlock & PlortPriceSignBlock.
 * Stores the pinned SlimeSpecies and synced live market price / trend / village bonus
 * so PlortMarketDisplayRenderer can draw crisp icons and prices directly onto the board/sign face!
 */
public class PlortMarketDisplayBlockEntity extends BlockEntity {
    private String speciesId = "pink";
    private int displayPrice = 2;
    private int trend = 0; // -1 = down, 0 = flat, +1 = up

    public PlortMarketDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PLORT_MARKET_DISPLAY.get(), pos, state);
    }

    public String getSpeciesId() {
        return speciesId;
    }

    public int getDisplayPrice() {
        return displayPrice;
    }

    public int getTrend() {
        return trend;
    }

    public void setPinnedSpecies(SlimeSpecies species, @Nullable ServerLevel serverLevel) {
        if (species == null) return;
        this.speciesId = species.getId();
        if (serverLevel != null) {
            refreshFromMarket(serverLevel);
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

    public void refreshFromMarket(ServerLevel serverLevel) {
        SlimeSpecies sp = SlimeSpecies.byId(speciesId);
        if (sp == null) sp = SlimeSpecies.PINK;
        PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
        market.tickDayCheck(serverLevel);
        PlortMarketCalculator.MarketEntry entry = market.getCalculator().getEntry(sp);
        int bonus = PlortIntakeBlock.computeVillageBonusPercent(serverLevel, worldPosition, sp);
        this.displayPrice = Math.max(1, Math.round(entry.currentPrice * (100 + bonus) / 100.0F));
        this.trend = Integer.compare(entry.currentPrice, entry.previousPrice);
        setChanged();
        serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("SpeciesId", speciesId);
        out.putInt("DisplayPrice", displayPrice);
        out.putInt("Trend", trend);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        this.speciesId = in.getStringOr("SpeciesId", "pink");
        this.displayPrice = in.getIntOr("DisplayPrice", 2);
        this.trend = in.getIntOr("Trend", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putString("SpeciesId", speciesId);
        tag.putInt("DisplayPrice", displayPrice);
        tag.putInt("Trend", trend);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
