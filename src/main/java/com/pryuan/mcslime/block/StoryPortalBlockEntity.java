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
    /**
     * A type B return pad still under its Gordo's dais (portal flow, docs/collab/portal_flow.md): no anchor, no beam,
     * no travel. Once its flag unlocks (the Gordo burst) it {@link #rise rises} into the dais over it.
     */
    private boolean hidden = false;

    public StoryPortalBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.STORY_PORTAL.get(), pos, state);
    }

    public String getLinkId() { return linkId; }
    public String getUnlockFlag() { return unlockFlag; }
    public String getTargetLinkId() { return targetLinkId; }
    public String getTargetDimension() { return targetDimension; }
    public BlockPos getFallbackTargetPos() { return new BlockPos(targetX, targetY, targetZ); }
    public boolean isHidden() { return hidden; }
    public void setHidden(boolean hidden) { this.hidden = hidden; setChanged(); }

    /**
     * Raises this hidden pad: it swaps places with the block over it (the dais stone the Gordo sat on), so the portal
     * comes up exactly where the Gordo was and the stone goes under it. The nine pads of a portal each rise on their
     * own tick within half a second. Returns where the pad is now.
     */
    public BlockPos rise(ServerLevel sl, BlockPos pos) {
        BlockState cover = sl.getBlockState(pos.above());
        if (cover.isAir() || cover.is(com.pryuan.mcslime.registry.McSlimeBlocks.GORDO_BARRIER.get()) || cover.is(getBlockState().getBlock())) {
            cover = net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState();
        }
        String l = linkId, f = unlockFlag, t = targetLinkId, d = targetDimension;
        BlockPos fb = getFallbackTargetPos();
        BlockState pad = getBlockState().setValue(StoryPortalBlock.ACTIVE, true);
        sl.setBlock(pos, cover, Block.UPDATE_ALL);
        BlockPos up = pos.above();
        sl.setBlock(up, pad, Block.UPDATE_ALL);
        if (sl.getBlockEntity(up) instanceof StoryPortalBlockEntity raised) raised.configure(l, f, t, d, fb);
        sl.sendParticles(ParticleTypes.END_ROD, up.getX() + 0.5, up.getY() + 1.0, up.getZ() + 0.5, 6, 0.3, 0.4, 0.3, 0.05);
        if (StoryPortalBlock.partAt(sl, up).beam()) {
            sl.playSound(null, up, com.pryuan.mcslime.registry.McSlimeSounds.PORTAL_ARRIVE.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.8F);
        }
        return up;
    }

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
        if (be.hidden) {   // under its Gordo's dais: nothing until the Gordo bursts, then up it comes
            if ((sl.getGameTime() + pos.asLong()) % 10L == 0L && be.isPortalUnlocked(sl)) be.rise(sl, pos);
            return;
        }
        // a 3 x 3 portal's nine blocks share one link: only the middle one is where travellers arrive. Not a lone
        // (SINGLE) pad: while a hidden portal rises cell by cell, a corner up before its neighbours is alone for a tick
        // and would move the anchor off the middle (a lone pad is found by findPad instead)
        if (!be.registeredAnchor && !be.linkId.isEmpty() && StoryPortalBlock.partAt(sl, pos) == StoryPortalBlock.Part.CENTER) {
            ProgressionSavedData.get(sl).recordAnchor(be.linkId, net.minecraft.core.GlobalPos.of(sl.dimension(), pos.above()));
            be.registeredAnchor = true;
        }
        if (state.hasProperty(StoryPortalBlock.ACTIVE) && state.getValue(StoryPortalBlock.ACTIVE)) be.dwellTick(sl, pos);
        if ((sl.getGameTime() + pos.asLong()) % 10L != 0L) return;

        // worldgen's snow pass runs after the structures and lays snow on the pads (Powderfall): a portal is never buried
        BlockState over = sl.getBlockState(pos.above());
        if (over.is(net.minecraft.world.level.block.Blocks.SNOW) || over.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)
                || over.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW)) {
            sl.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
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
        if (hidden) out.putBoolean("Hidden", true);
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
        hidden = in.getBooleanOr("Hidden", false);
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
