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
import net.minecraft.world.level.block.Block;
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
        if (unlockFlag.startsWith("player:")) return true;   // per-player gate, checked when someone stands on the pad
        return ProgressionSavedData.get(level).isFlagUnlocked(unlockFlag);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StoryPortalBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        // a 3 x 3 portal's nine blocks share one link: only the middle one is where travellers arrive
        if (!be.registeredAnchor && !be.linkId.isEmpty() && StoryPortalBlock.partAt(sl, pos).beam()) {
            ProgressionSavedData.get(sl).recordAnchor(be.linkId, net.minecraft.core.GlobalPos.of(sl.dimension(), pos.above()));
            be.registeredAnchor = true;
        }
        if (state.hasProperty(StoryPortalBlock.ACTIVE) && state.getValue(StoryPortalBlock.ACTIVE)) be.dwellTick(sl, pos);
        if ((sl.getGameTime() + pos.asLong()) % 10L != 0L) return;

        boolean shouldBeActive = be.isPortalUnlocked(sl);
        BlockState want = state;
        if (state.hasProperty(StoryPortalBlock.ACTIVE)) want = want.setValue(StoryPortalBlock.ACTIVE, shouldBeActive);
        // the 3 x 3 part: also right for pads that were placed without neighbour updates (structure templates)
        if (state.hasProperty(StoryPortalBlock.PART)) want = want.setValue(StoryPortalBlock.PART, StoryPortalBlock.partAt(sl, pos));
        if (want != state) {
            sl.setBlock(pos, want, Block.UPDATE_ALL);
        }
        if (shouldBeActive) {
            sl.sendParticles(ParticleTypes.PORTAL,
                    pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                    3, 0.35, 0.45, 0.35, 0.02);
        }
    }

    /** Route A dwell: players standing on this pad for 1.5 s are sent; the particles thicken as the time runs. */
    private void dwellTick(ServerLevel sl, BlockPos pos) {
        long now = sl.getGameTime();
        for (net.minecraft.server.level.ServerPlayer sp : sl.players()) {
            if (sp.isSpectator() || sp.getBlockX() != pos.getX() || sp.getBlockZ() != pos.getZ()
                    || Math.abs(sp.getY() - (pos.getY() + 1)) > 0.6) continue;
            if (!com.pryuan.mcslime.world.archipelago.PortalNetwork.unlockedFor(sp, unlockFlag, true)) {
                if (now % 40L == 0L && sp.connection != null && !sp.isFakePlayer()) {
                    sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.story_portal_locked_jetpack"));
                }
                continue;
            }
            String key = linkId.isEmpty() ? pos.toShortString() : linkId;
            int t = com.pryuan.mcslime.world.archipelago.PortalNetwork.step(sp, key, now);
            if (t <= 0) continue;
            if (t >= com.pryuan.mcslime.world.archipelago.PortalNetwork.DWELL_TICKS) {
                StoryPortalBlock.send(sl, pos, this, sp);
                continue;
            }
            if (t == com.pryuan.mcslime.world.archipelago.PortalNetwork.DWELL_TICKS - com.pryuan.mcslime.world.archipelago.PortalNetwork.FADE_TICKS
                    && sp.connection != null && !sp.isFakePlayer()) {   // the last half second: the screen fades to white
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.pryuan.mcslime.network.PortalFadePayload(StoryPortalBlock.destZone(sl, this)));
            }
            if (now % 2L == 0L) {
                sl.sendParticles(ParticleTypes.PORTAL, sp.getX(), sp.getY() + 0.9, sp.getZ(), 2 + t / 2, 0.45, 0.8, 0.45, 0.25);
            }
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
