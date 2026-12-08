package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Receiver orb for {@link com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork}.
 * Accumulates charge up to 20 ticks and permanently unlocks its {@code gateId} in {@link ProgressionSavedData}.
 */
public class LightOrbBlockEntity extends BlockEntity {
    public static final int REQUIRED_CHARGE_TICKS = 20;

    private String gateId = "gate:radiant_default";
    private int chargeTicks = 0;

    public LightOrbBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LIGHT_ORB.get(), pos, state);
    }

    public String getGateId() { return gateId; }
    public int getChargeTicks() { return chargeTicks; }

    public void setGateId(String gateId) {
        this.gateId = (gateId == null || gateId.isEmpty()) ? "gate:radiant_default" : gateId;
        setChanged();
    }

    public void addCharge(ServerLevel level, int ticks) {
        if (ProgressionSavedData.get(level).isFlagUnlocked(gateId)) {
            ensureActivatedState(level);
            return;
        }
        chargeTicks = Math.min(REQUIRED_CHARGE_TICKS, chargeTicks + Math.max(1, ticks));
        level.sendParticles(ParticleTypes.END_ROD,
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.6, worldPosition.getZ() + 0.5,
                4, 0.2, 0.2, 0.2, 0.03);
        if (chargeTicks >= REQUIRED_CHARGE_TICKS) {
            LinkNodeManager.unlock(level, gateId);
            ensureActivatedState(level);
            level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.3F);
            level.sendParticles(ParticleTypes.GLOW,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.7, worldPosition.getZ() + 0.5,
                    20, 0.35, 0.35, 0.35, 0.05);
        }
        setChanged();
    }

    private void ensureActivatedState(ServerLevel level) {
        BlockState st = getBlockState();
        if (st.hasProperty(LightOrbBlock.ACTIVATED) && !st.getValue(LightOrbBlock.ACTIVATED)) {
            level.setBlock(worldPosition, st.setValue(LightOrbBlock.ACTIVATED, true), 3);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
        out.putInt("ChargeTicks", chargeTicks);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "gate:radiant_default");
        chargeTicks = in.getIntOr("ChargeTicks", 0);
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
