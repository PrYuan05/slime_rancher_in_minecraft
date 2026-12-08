package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Tracks the {@link ProgressionSavedData} gate flag controlling a {@link PlortDoorBlock}.
 */
public class PlortDoorBlockEntity extends BlockEntity {
    private String gateId = "gate:default";

    public PlortDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PLORT_DOOR.get(), pos, state);
    }

    public String getGateId() { return gateId; }

    public void setGateId(String gateId) {
        this.gateId = gateId == null ? "gate:default" : gateId;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlortDoorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if ((sl.getGameTime() + pos.asLong()) % 5L != 0L) return;
        if (!state.hasProperty(PlortDoorBlock.OPEN)) return;

        boolean unlocked = ProgressionSavedData.get(sl).isFlagUnlocked(be.gateId);
        if (state.getValue(PlortDoorBlock.OPEN) != unlocked) {
            sl.setBlock(pos, state.setValue(PlortDoorBlock.OPEN, unlocked), 3);
            if (unlocked) {
                sl.playSound(null, pos, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.75F);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "gate:default");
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
