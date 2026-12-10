package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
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
    /** How long the door takes to sink into the ground once unlocked (the renderer animates it). */
    public static final int SINK_TICKS = 40;
    /** The game time the door was unlocked, or -1: synced so the client can play the sinking door. */
    private long openedAt = -1L;

    public PlortDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PLORT_DOOR.get(), pos, state);
    }

    public String getGateId() { return gateId; }
    public long getOpenedAt() { return openedAt; }

    public void setGateId(String gateId) {
        this.gateId = gateId == null ? "gate:default" : gateId;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlortDoorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        // while it sinks, the door grinds up dust and grit along its foot
        long age = sl.getGameTime() - be.openedAt;
        if (be.openedAt >= 0L && age < SINK_TICKS && age % 3L == 0L) {
            boolean alongX = !state.hasProperty(PlortDoorBlock.AXIS) || state.getValue(PlortDoorBlock.AXIS) == net.minecraft.core.Direction.Axis.X;
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE_BRICKS.defaultBlockState()),
                    pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 6, alongX ? 0.3 : 0.45, 0.05, alongX ? 0.45 : 0.3, 0.05);
            if (age % 9L == 0L) {
                sl.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.01);
            }
        }
        if ((sl.getGameTime() + pos.asLong()) % 5L != 0L) return;
        if (!state.hasProperty(PlortDoorBlock.OPEN)) return;

        boolean unlocked = ProgressionSavedData.get(sl).isFlagUnlocked(be.gateId);
        if (state.getValue(PlortDoorBlock.OPEN) != unlocked) {
            be.openedAt = unlocked ? sl.getGameTime() : -1L;
            be.setChanged();
            sl.setBlock(pos, state.setValue(PlortDoorBlock.OPEN, unlocked), 3);
            if (unlocked) {
                sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.PLORT_DOOR_OPEN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
        out.putLong("OpenedAt", openedAt);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "gate:default");
        openedAt = in.getLongOr("OpenedAt", -1L);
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
