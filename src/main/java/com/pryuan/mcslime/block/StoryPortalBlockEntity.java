package com.pryuan.mcslime.block;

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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Persistent configuration for a {@link StoryPortalBlock}: its own anchor link id,
 * optional {@link ProgressionSavedData} unlock flag, target link id, and fallback target coordinates.
 */
public class StoryPortalBlockEntity extends BlockEntity {
    private String linkId = "";
    private String unlockFlag = "";
    private String targetLinkId = "";
    private String targetDimension = "minecraft:overworld";
    private int targetX = 0;
    private int targetY = 73;
    private int targetZ = 18;
    private boolean registeredAnchor = false;

    public StoryPortalBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.STORY_PORTAL.get(), pos, state);
    }

    public String getLinkId() { return linkId; }
    public String getUnlockFlag() { return unlockFlag; }
    public String getTargetLinkId() { return targetLinkId; }
    public String getTargetDimension() { return targetDimension; }
    public BlockPos getFallbackTargetPos() { return new BlockPos(targetX, targetY, targetZ); }

    public void configure(String linkId, String unlockFlag, String targetLinkId, String targetDimension, BlockPos fallbackPos) {
        this.linkId = linkId == null ? "" : linkId;
        this.unlockFlag = unlockFlag == null ? "" : unlockFlag;
        this.targetLinkId = targetLinkId == null ? "" : targetLinkId;
        this.targetDimension = (targetDimension == null || targetDimension.isEmpty()) ? "minecraft:overworld" : targetDimension;
        if (fallbackPos != null) {
            this.targetX = fallbackPos.getX();
            this.targetY = fallbackPos.getY();
            this.targetZ = fallbackPos.getZ();
        }
        this.registeredAnchor = false;
        setChanged();
    }

    public boolean isPortalUnlocked(ServerLevel level) {
        if (unlockFlag.isEmpty()) return true;
        return ProgressionSavedData.get(level).isFlagUnlocked(unlockFlag);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StoryPortalBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!be.registeredAnchor && !be.linkId.isEmpty()) {
            ProgressionSavedData.get(sl).recordAnchor(be.linkId, net.minecraft.core.GlobalPos.of(sl.dimension(), pos.above()));
            be.registeredAnchor = true;
        }
        if ((sl.getGameTime() + pos.asLong()) % 10L != 0L) return;

        boolean shouldBeActive = be.isPortalUnlocked(sl);
        if (state.hasProperty(StoryPortalBlock.ACTIVE) && state.getValue(StoryPortalBlock.ACTIVE) != shouldBeActive) {
            sl.setBlock(pos, state.setValue(StoryPortalBlock.ACTIVE, shouldBeActive), 3);
        }
        if (shouldBeActive) {
            sl.sendParticles(ParticleTypes.PORTAL,
                    pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                    3, 0.35, 0.45, 0.35, 0.02);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("LinkId", linkId);
        out.putString("UnlockFlag", unlockFlag);
        out.putString("TargetLinkId", targetLinkId);
        out.putString("TargetDimension", targetDimension);
        out.putInt("TargetX", targetX);
        out.putInt("TargetY", targetY);
        out.putInt("TargetZ", targetZ);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        linkId = in.getStringOr("LinkId", "");
        unlockFlag = in.getStringOr("UnlockFlag", "");
        targetLinkId = in.getStringOr("TargetLinkId", "");
        targetDimension = in.getStringOr("TargetDimension", "minecraft:overworld");
        targetX = in.getIntOr("TargetX", 0);
        targetY = in.getIntOr("TargetY", 73);
        targetZ = in.getIntOr("TargetZ", 18);
        registeredAnchor = false;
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
