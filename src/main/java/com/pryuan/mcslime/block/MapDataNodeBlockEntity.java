package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Stores the exploration node id (e.g. {@code node:rainbow_fields}) and drives the 3-second
 * rainbow beacon particle burst when activated.
 */
public class MapDataNodeBlockEntity extends BlockEntity {
    /** What a beacon placed by hand switches on. */
    public static final String DEFAULT_NODE = "node:rainbow_fields";
    /** The default until 2026-12-24, a beacon that no building ever held: old blocks placed by hand still carry it. */
    private static final String REMOVED_NODE = "node:rainbow_hub";

    private String nodeId = DEFAULT_NODE;
    private int beaconTicksRemaining = 0;

    public MapDataNodeBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.MAP_DATA_NODE.get(), pos, state);
    }

    public String getNodeId() { return nodeId; }

    static String known(@Nullable String nodeId) {
        return nodeId == null || nodeId.isEmpty() || nodeId.equals(REMOVED_NODE) ? DEFAULT_NODE : nodeId;
    }

    public void setNodeId(String nodeId) {
        this.nodeId = known(nodeId);
        setChanged();
    }

    public void triggerBeaconBurst() {
        this.beaconTicksRemaining = 60; // 3 seconds
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MapDataNodeBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (be.beaconTicksRemaining > 0) {
            be.beaconTicksRemaining--;
            double progress = (60 - be.beaconTicksRemaining) * 0.25;
            sl.sendParticles(ParticleTypes.END_ROD,
                    pos.getX() + 0.5, pos.getY() + 1.2 + progress, pos.getZ() + 0.5,
                    4, 0.22, 0.35, 0.22, 0.03);
            sl.sendParticles(ParticleTypes.GLOW,
                    pos.getX() + 0.5, pos.getY() + 1.5 + progress * 0.8, pos.getZ() + 0.5,
                    3, 0.3, 0.2, 0.3, 0.02);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("NodeId", nodeId);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        nodeId = known(in.getStringOr("NodeId", DEFAULT_NODE));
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
