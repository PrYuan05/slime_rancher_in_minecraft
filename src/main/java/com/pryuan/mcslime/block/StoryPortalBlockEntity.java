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
    /**
     * The game tick this pad came up out of its dais (client copy only, never saved): the beam grows up out of the
     * pad over the next second ({@code StoryPortalRenderer}). Long.MIN_VALUE for a pad that was always there.
     */
    private long risenAt = Long.MIN_VALUE;
    /**
     * L6 routes A2: a pad drawn without its light shaft (NBT {@code NoBeam}): the Grey Labyrinth gateways' pads stand in
     * the prism curtain, which SR2 shows with no shaft (7:40:36, 9:10:14; user: 傳送門中間那道白光柱要拿掉). Set only by
     * their templates; every other portal keeps its beam.
     */
    private boolean noBeam = false;

    public StoryPortalBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.STORY_PORTAL.get(), pos, state);
    }

    public String getLinkId() { return linkId; }
    public String getUnlockFlag() { return unlockFlag; }
    public String getTargetLinkId() { return targetLinkId; }
    public String getTargetDimension() { return targetDimension; }
    public BlockPos getFallbackTargetPos() { return new BlockPos(targetX, targetY, targetZ); }
    public boolean isHidden() { return hidden; }
    public long risenAt() { return risenAt; }
    public boolean noBeam() { return noBeam; }
    public void setHidden(boolean hidden) { this.hidden = hidden; setChanged(); }

    /**
     * Raises this hidden pad at once: it swaps places with the block over it (the dais stone the Gordo sat on), so the
     * portal comes up exactly where the Gordo was and the stone goes under it. Used where someone is about to arrive
     * on it ({@link StoryPortalBlock#findPad}); a Gordo bursting nearby gets the animated {@link #beginRise} instead.
     * Returns where the pad is now.
     */
    public BlockPos rise(ServerLevel sl, BlockPos pos) {
        BlockState cover = daisCover(sl, pos);
        String l = linkId, f = unlockFlag, t = targetLinkId, d = targetDimension;
        BlockPos fb = getFallbackTargetPos();
        BlockState pad = lit();
        sl.setBlock(pos, cover, Block.UPDATE_ALL);
        BlockPos up = pos.above();
        placeRisen(sl, up, pad, l, f, t, d, fb);
        return up;
    }

    /** This pad as it stands once it is open. */
    private BlockState lit() {
        return getBlockState().setValue(StoryPortalBlock.ACTIVE, true).setValue(StoryPortalBlock.STONE, StoryPortalBlock.Stone.of(linkId));
    }

    /** The stone over a hidden pad, which goes under it when it rises (plain stone bricks if there is none). */
    private BlockState daisCover(ServerLevel sl, BlockPos pos) {
        BlockState cover = sl.getBlockState(pos.above());
        if (cover.isAir() || cover.is(com.pryuan.mcslime.registry.McSlimeBlocks.GORDO_BARRIER.get()) || cover.is(getBlockState().getBlock())
                || cover.is(com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL_RISING.get())) {
            cover = net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState();
        }
        return cover;
    }

    /**
     * The risen pad: the hidden pad's own state, lit, at {@code up}, with its link settings; the arrival chime on the
     * beam cell. The end of both the instant {@link #rise} and the animated rise ({@link StoryPortalRisingBlockEntity}).
     */
    static void placeRisen(ServerLevel sl, BlockPos up, BlockState pad, String l, String f, String t, String d, BlockPos fb) {
        sl.setBlock(up, pad, Block.UPDATE_ALL);
        if (sl.getBlockEntity(up) instanceof StoryPortalBlockEntity raised) {
            raised.configure(l, f, t, d, fb);
            raised.risenAt = sl.getGameTime();
            sl.sendBlockUpdated(up, pad, pad, Block.UPDATE_CLIENTS);   // the client's beam needs RisenAt
        }
        if (pad.getValue(StoryPortalBlock.PART).beam()) {   // one small sparkle as it lights (no lingering motes)
            sl.sendParticles(ParticleTypes.END_ROD, up.getX() + 0.5, up.getY() + 1.0, up.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.02);
        }
        if (pad.getValue(StoryPortalBlock.PART).beam()) {   // the lighting-up chime, once, from the beam cell
            sl.playSound(null, up, com.pryuan.mcslime.registry.McSlimeSounds.PORTAL_GLOW.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    /**
     * Starts the whole hidden 3 x 3 this pad belongs to rising, all nine on this tick (SR2: the pad comes up out of
     * the dais as one piece): each dais stone goes under at once (as with {@link #rise}) and the cell over it holds a
     * {@link StoryPortalRisingBlock} for {@link StoryPortalRisingBlockEntity#RISE_TICKS}, which then places exactly
     * the lit pad {@link #rise} would have. Stone grinding, the dust burst and the glow are sounded and sent here.
     */
    public void beginRise(ServerLevel sl, BlockPos pos) {
        java.util.List<BlockPos> group = new java.util.ArrayList<>();
        java.util.ArrayDeque<BlockPos> todo = new java.util.ArrayDeque<>(java.util.List.of(pos));
        java.util.Set<BlockPos> seen = new java.util.HashSet<>(java.util.List.of(pos));
        while (!todo.isEmpty() && group.size() < 25) {
            BlockPos p = todo.poll();
            if (!(sl.getBlockEntity(p) instanceof StoryPortalBlockEntity be) || !be.hidden || !be.unlockFlag.equals(unlockFlag)) continue;
            group.add(p);
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                BlockPos n = p.relative(dir);
                if (seen.add(n)) todo.add(n);
            }
        }
        double mx = 0, mz = 0;
        for (BlockPos p : group) { mx += p.getX(); mz += p.getZ(); }
        int cx = (int) Math.round(mx / group.size()), cz = (int) Math.round(mz / group.size());
        long now = sl.getGameTime();
        // read all nine first: turning one cell to stone changes its neighbours' part in the 3 x 3
        record Cell(BlockPos p, BlockState cover, BlockState pad, String l, String f, String t, String d, BlockPos fb) {}
        java.util.List<Cell> cells = new java.util.ArrayList<>();
        for (BlockPos p : group) {
            StoryPortalBlockEntity be = (StoryPortalBlockEntity) sl.getBlockEntity(p);
            cells.add(new Cell(p, be.daisCover(sl, p), be.lit(),
                    be.linkId, be.unlockFlag, be.targetLinkId, be.targetDimension, be.getFallbackTargetPos()));
        }
        for (Cell c : cells) {
            sl.setBlock(c.p(), c.cover(), Block.UPDATE_ALL);
            BlockPos up = c.p().above();
            sl.setBlock(up, com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL_RISING.get().defaultBlockState(), Block.UPDATE_ALL);
            if (sl.getBlockEntity(up) instanceof StoryPortalRisingBlockEntity rising) {
                rising.setup(c.pad(), c.cover(), c.l(), c.f(), c.t(), c.d(), c.fb(), now,
                        Integer.signum(c.p().getX() - cx), Integer.signum(c.p().getZ() - cz));
                BlockState rs = rising.getBlockState();
                sl.sendBlockUpdated(up, rs, rs, Block.UPDATE_CLIENTS);   // the client draws from these
            }
        }
        double ox = cx + 0.5, oy = pos.getY() + 1.1, oz = cz + 0.5;
        BlockState cover = sl.getBlockState(new BlockPos(cx, pos.getY(), cz));
        // the dais cracks: a small ring of its own stone and gravel thrown out, a low puff of dust (kept light: the
        // Gordo's own burst is going off at the same moment; reviewer #82 wanted a third of the first cut)
        sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, cover), ox, oy, oz, 12, 1.1, 0.1, 1.1, 0.2);
        sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState()),
                ox, oy, oz, 5, 1.3, 0.1, 1.3, 0.15);
        sl.sendParticles(ParticleTypes.POOF, ox, oy, oz, 5, 1.4, 0.05, 1.4, 0.03);
        sl.playSound(null, cx, oy, cz, com.pryuan.mcslime.registry.McSlimeSounds.PORTAL_RISE.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.2F, 1.0F);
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
            if ((sl.getGameTime() + pos.asLong()) % 10L == 0L && be.isPortalUnlocked(sl)) be.beginRise(sl, pos);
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
        if (state.hasProperty(StoryPortalBlock.STONE) && !be.linkId.isEmpty()) want = want.setValue(StoryPortalBlock.STONE, StoryPortalBlock.Stone.of(be.linkId));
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
        // a copy: sending a player to another dimension takes them out of this level's list mid-loop
        for (net.minecraft.server.level.ServerPlayer sp : java.util.List.copyOf(sl.players())) {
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
        if (noBeam) out.putBoolean("NoBeam", true);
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
        noBeam = in.getBooleanOr("NoBeam", false);
        risenAt = in.getLongOr("RisenAt", Long.MIN_VALUE);
        registeredAnchor = false;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        if (risenAt != Long.MIN_VALUE) tag.putLong("RisenAt", risenAt);   // for the client's growing beam; not saved
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
