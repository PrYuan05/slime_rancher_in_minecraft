package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Stores and syncs the planted crop/fruit icon & counts displayed on the front panel of {@link GardenDomeBlock}.
 */
public class GardenDomeBlockEntity extends BlockEntity {
    private String plantedItemId = "";
    private int plantedCount = 0;
    private int totalSoil = 49;

    public GardenDomeBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GARDEN_DOME.get(), pos, state);
    }

    public ItemStack getPlantedIcon() {
        if (plantedItemId.isEmpty()) return ItemStack.EMPTY;
        Identifier id = Identifier.tryParse(plantedItemId);
        if (id == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return (item != null && item != Items.AIR) ? new ItemStack(item) : ItemStack.EMPTY;
    }

    public int getPlantedCount() { return plantedCount; }
    public int getTotalSoil() { return totalSoil; }

    public void updateDisplay(ItemStack iconStack, int planted, int total) {
        this.plantedItemId = iconStack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(iconStack.getItem()).toString();
        this.plantedCount = planted;
        this.totalSoil = Math.max(1, total);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("PlantedItem", plantedItemId);
        out.putInt("PlantedCount", plantedCount);
        out.putInt("TotalSoil", totalSoil);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        this.plantedItemId = in.getStringOr("PlantedItem", "");
        this.plantedCount = in.getIntOr("PlantedCount", 0);
        this.totalSoil = Math.max(1, in.getIntOr("TotalSoil", 49));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
