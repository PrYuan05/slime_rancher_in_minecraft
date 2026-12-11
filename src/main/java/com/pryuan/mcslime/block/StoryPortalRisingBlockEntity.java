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
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A rising return-portal cell ({@link StoryPortalRisingBlock}): what it turns into (the pad state and the portal's
 * link settings, exactly as the hidden pad had them), the dais stone that sank under it (for the renderer to slide
 * aside), where it sits in the 3 x 3 and the tick the rise began. After {@link #RISE_TICKS} it becomes the portal.
 */
public class StoryPortalRisingBlockEntity extends BlockEntity {
    /** One grain of grit: the client sets a small, short-lived one (McSlimeClient); vanilla block dust otherwise. */
    @FunctionalInterface
    public interface Grit {
        void spawn(Level level, double x, double y, double z, double xd, double yd, double zd, BlockState state);
    }

    public static Grit grit = (level, x, y, z, xd, yd, zd, state) ->
            level.addParticle(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, state), x, y, z, xd, yd, zd);

    /** How long the portal takes to come up: SR2's Saber pad stands about 1.6 s after the burst (video RPOdy1XP2WI, 5:00:25). */
    public static final int RISE_TICKS = 30;

    private BlockState pad = Blocks.AIR.defaultBlockState();
    private BlockState cover = Blocks.STONE_BRICKS.defaultBlockState();
    private String linkId = "", unlockFlag = "", targetLinkId = "", targetDimension = "minecraft:overworld";
    private BlockPos fallback = BlockPos.ZERO;
    private long start;
    /** This cell's offset from the middle of its 3 x 3 (-1..1 each way). */
    private int dx, dz;

    public StoryPortalRisingBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.STORY_PORTAL_RISING.get(), pos, state);
    }

    public void setup(BlockState pad, BlockState cover, String linkId, String unlockFlag, String targetLinkId,
                      String targetDimension, BlockPos fallback, long start, int dx, int dz) {
        this.pad = pad;
        this.cover = cover;
        this.linkId = linkId;
        this.unlockFlag = unlockFlag;
        this.targetLinkId = targetLinkId;
        this.targetDimension = targetDimension;
        this.fallback = fallback;
        this.start = start;
        this.dx = dx;
        this.dz = dz;
        setChanged();
    }

    public BlockState pad() { return pad; }
    public BlockState cover() { return cover; }
    public long start() { return start; }
    public int dx() { return dx; }
    public int dz() { return dz; }
    public String linkId() { return linkId; }

    /**
     * Ends the rise of this cell's whole 3 x 3 now (someone is being sent onto it): every rising cell of the same
     * portal round it becomes its pad at once, as it would have at the end of the animation.
     */
    public void finishNow(ServerLevel sl) {
        BlockPos at = getBlockPos();
        String link = linkId;
        long s0 = start;
        for (int i = -2; i <= 2; i++) for (int k = -2; k <= 2; k++) {
            BlockPos p = at.offset(i, 0, k);
            if (sl.getBlockEntity(p) instanceof StoryPortalRisingBlockEntity r && r.linkId.equals(link) && r.start == s0) r.place(sl, p);
        }
    }

    private void place(ServerLevel sl, BlockPos pos) {
        if (!pad.is(com.pryuan.mcslime.registry.McSlimeBlocks.STORY_PORTAL.get())) {   // nothing to become (bad data): leave stone
            sl.setBlock(pos, cover, net.minecraft.world.level.block.Block.UPDATE_ALL);
            return;
        }
        StoryPortalBlockEntity.placeRisen(sl, pos, pad, linkId, unlockFlag, targetLinkId, targetDimension, fallback);
    }

    /** 0 at the start, 1 when the portal is up. */
    public float progress(float partialTick) {
        if (level == null) return 0;
        return Mth.clamp((level.getGameTime() - start + partialTick) / RISE_TICKS, 0.0F, 1.0F);
    }

    static void serverTick(Level level, BlockPos pos, StoryPortalRisingBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (sl.getGameTime() < be.start + RISE_TICKS) return;
        be.place(sl, pos);
    }

    /**
     * Grit thrown out round the rim while the dais parts: small, few (a third of the first cut, reviewer #82) and
     * short-lived, all of it settled within about a second of the burst. Client only: the server sends the opening
     * burst and the sounds; the dust here is made directly so its size and life can be set.
     */
    static void clientTick(Level level, BlockPos pos, StoryPortalRisingBlockEntity be) {
        float t = be.progress(0);
        if (t >= 0.25F || (be.dx == 0 && be.dz == 0)) return;
        var rnd = level.getRandom();
        if (rnd.nextFloat() > 0.6F) return;
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.05, cz = pos.getZ() + 0.5;
        // outward from the middle along this cell's side: edge cells throw straight out, corners diagonally
        double ox = be.dx, oz = be.dz, n = Math.sqrt(ox * ox + oz * oz);
        ox /= n; oz /= n;
        double ex = cx + ox * 0.5 + (rnd.nextDouble() - 0.5) * (be.dx == 0 ? 1.0 : 0.6);
        double ez = cz + oz * 0.5 + (rnd.nextDouble() - 0.5) * (be.dz == 0 ? 1.0 : 0.6);
        double sp = 0.07 + rnd.nextDouble() * 0.1;
        BlockState stone = rnd.nextFloat() < 0.35F ? Blocks.GRAVEL.defaultBlockState() : be.cover;
        grit.spawn(level, ex, cy + rnd.nextDouble() * 0.25, ez, ox * sp, 0.1 + rnd.nextDouble() * 0.15, oz * sp, stone);
        if (rnd.nextFloat() < 0.25F) {
            level.addParticle(ParticleTypes.POOF, ex, cy + 0.1, ez, ox * sp * 0.4, 0.015, oz * sp * 0.4);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("Pad", BlockState.CODEC, pad);
        out.store("Cover", BlockState.CODEC, cover);
        out.putString("LinkId", linkId);
        out.putString("UnlockFlag", unlockFlag);
        out.putString("TargetLinkId", targetLinkId);
        out.putString("TargetDimension", targetDimension);
        out.putInt("FallbackX", fallback.getX());
        out.putInt("FallbackY", fallback.getY());
        out.putInt("FallbackZ", fallback.getZ());
        out.putLong("Start", start);
        out.putInt("Dx", dx);
        out.putInt("Dz", dz);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        pad = in.read("Pad", BlockState.CODEC).orElse(Blocks.AIR.defaultBlockState());
        cover = in.read("Cover", BlockState.CODEC).orElse(Blocks.STONE_BRICKS.defaultBlockState());
        linkId = in.getStringOr("LinkId", "");
        unlockFlag = in.getStringOr("UnlockFlag", "");
        targetLinkId = in.getStringOr("TargetLinkId", "");
        targetDimension = in.getStringOr("TargetDimension", "minecraft:overworld");
        fallback = new BlockPos(in.getIntOr("FallbackX", 0), in.getIntOr("FallbackY", 73), in.getIntOr("FallbackZ", 18));
        start = in.getLongOr("Start", 0L);
        dx = in.getIntOr("Dx", 0);
        dz = in.getIntOr("Dz", 0);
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
