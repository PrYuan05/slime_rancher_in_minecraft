package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * Controller of a {@link PlortDoorBlock}: tracks the {@link ProgressionSavedData} gate flag, keeps the slab's
 * {@link PlortDoorPartBlock} cells in place and in step, and (client side) runs the opening animation that
 * {@code PlortDoorRenderer} draws. A round stone door moves as {@link GemDoorMove} says; the Strand's copper gate and the
 * 1 x 1 doors of old saves go straight down over about four seconds. Dust puffs out along the foot meanwhile. Row by row
 * the way is free once the slab's top has gone below it ({@link PlortDoorBlock#MOVING}: the lowest row still waits).
 */
public class PlortDoorBlockEntity extends BlockEntity {
    /** Ticks of a gate that goes straight down: flare and start of the sink, end of the sink, end of the settle (animation done). */
    public static final int FLARE_END = 8, SINK_END = 90, ANIM_END = 110;
    /** Story caves use 5 x 5 (SR2's door is 4.8 m square); the labyrinth's beam-room doors are 3 x 3. */
    public static final int STORY_SIZE = 5, LABYRINTH_SIZE = 3;

    /** What grows, is dug with a shovel or was a tree sounds like this under the feet. */
    private static final Set<SoundType> SOFT = Set.of(SoundType.GRASS, SoundType.WET_GRASS, SoundType.GRAVEL, SoundType.ROOTED_DIRT, SoundType.MUD, SoundType.MOSS, SoundType.SAND,
            SoundType.SNOW, SoundType.SOUL_SAND, SoundType.SOUL_SOIL, SoundType.WOOD, SoundType.CHERRY_WOOD, SoundType.BAMBOO_WOOD, SoundType.NETHER_WOOD, SoundType.WOOL);

    /** Whether a door takes its colour from this beside it: stone, but not the grass, soil, moss and wood that lie between the stones of a hillside. */
    public static boolean isRock(BlockState state) {
        return state.canOcclude() && !SOFT.contains(state.getSoundType());
    }

    private String gateId = "gate:default";
    /** Slab size in blocks; 1 x 1 for doors saved before the slab grew (no Width / Height tag). */
    private int width = 1, height = 1;
    /** The Strand entrance's door: SR2's barred copper gate and the crystal in the seal over it ({@link StrandBeamDoorBlock}) instead of the stone slab. */
    private boolean bronze;

    /** Client animation clock, 0 (shut) .. {@link #animEnd} (sunk); {@code -1} until the first client tick. */
    public int anim = -1, prevAnim = -1;
    /** Client: the stone turns to the right as seen from the side the player stood on when it began (+z / +x if true). */
    public boolean seenFromFront = true;
    /** Server: when the slab began to move. Not saved: a world left meanwhile finds it all down. */
    private long began = -1000L;
    /** Its round hole stays when it is open. Doors that older versions opened left a bare opening, and keep it. */
    private boolean hole;
    /** Client: the stone's tint from the rock round the doorway (PlortDoorRenderer / DoorRockTint), worked out when loaded. */
    public float @Nullable [] rockTint;

    public PlortDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PLORT_DOOR.get(), pos, state);
    }

    public String getGateId() { return gateId; }

    public void setGateId(String gateId) {
        this.gateId = gateId == null ? "gate:default" : gateId;
        setChanged();
    }

    public int width() { return width; }

    public int height() { return height; }

    public boolean bronze() { return bronze; }

    /** One of SR2's round stone doors, which turn before they go down and leave a round hole. */
    public boolean round() { return !bronze && GemDoorMove.round(width, height); }

    /** Whether the round hole's frame stands: always while shut, and once open if it was opened with one. */
    public boolean framed() { return round() && (hole || !getBlockState().getValue(PlortDoorBlock.OPEN)); }

    /** The rows of blocks from this one up that the sinking slab has left, {@code t} ticks after it began. */
    private int freeFrom(float t) {
        if (round()) return GemDoorMove.freeFrom(height, t);
        float k = Mth.clamp((t - FLARE_END) / (SINK_END - FLARE_END), 0.0F, 1.0F);
        return t >= SINK_END ? 0 : Mth.ceil(height * (1.0F - k * k * (3.0F - 2.0F * k)));
    }

    /** Ticks until the slab is all down, and until its light is out. */
    public int downAt() { return round() ? GemDoorMove.DOWN : SINK_END; }

    public int animEnd() { return round() ? GemDoorMove.DARK : ANIM_END; }

    /** Width should be odd (the controller is the bottom-centre cell). */
    public void setSize(int width, int height) {
        this.width = Mth.clamp(width, 1, 9);
        this.height = Mth.clamp(height, 1, 9);
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ------------------------------------------------------------------ slab cells

    /** Every cell of the slab, controller included. */
    public static Iterable<BlockPos> cells(BlockPos origin, Direction.Axis axis, int width, int height) {
        int half = (width - 1) / 2;
        Direction along = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        java.util.List<BlockPos> out = new java.util.ArrayList<>(width * height);
        for (int j = 0; j < height; j++) {
            for (int i = -half; i <= width - 1 - half; i++) out.add(origin.relative(along, i).above(j));
        }
        return out;
    }

    /** Puts a part in every free cell of the slab and sets them all open / shut like the controller. */
    void syncParts(ServerLevel level, BlockState state) {
        BlockState plain = McSlimeBlocks.PLORT_DOOR_PART.get().defaultBlockState().setValue(PlortDoorPartBlock.AXIS, state.getValue(PlortDoorBlock.AXIS));
        int free = !state.getValue(PlortDoorBlock.OPEN) ? height : PlortDoorBlock.free(state) ? 0 : freeFrom(level.getGameTime() - began);
        int n = 0;
        for (BlockPos p : cells(worldPosition, state.getValue(PlortDoorBlock.AXIS), width, height)) {
            int i = n % width - (width - 1) / 2, j = n++ / width;
            if (p.equals(worldPosition)) continue;
            BlockState cur = level.getBlockState(p), part = plain.setValue(PlortDoorPartBlock.OPEN, j >= free)
                    .setValue(PlortDoorPartBlock.FRAME, framed() ? PlortDoorPartBlock.frame(width, i, j) : 0);
            if (cur.getBlock() instanceof PlortDoorPartBlock) {
                if (cur != part) level.setBlock(p, part, 3);
            } else if (cur.isAir() || cur.canBeReplaced()) {
                level.setBlock(p, part, 3);
            }
        }
    }

    /** Clears the parts when the controller goes away. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel sl) || !state.hasProperty(PlortDoorBlock.AXIS)) return;
        for (BlockPos p : cells(pos, state.getValue(PlortDoorBlock.AXIS), width, height)) {
            if (!p.equals(pos) && sl.getBlockState(p).getBlock() instanceof PlortDoorPartBlock) {
                sl.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    // ------------------------------------------------------------------ ticking

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlortDoorBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!state.hasProperty(PlortDoorBlock.OPEN)) return;
        if (state.getValue(PlortDoorBlock.MOVING)) {
            if (be.freeFrom(sl.getGameTime() - be.began) == 0) {
                state = state.setValue(PlortDoorBlock.MOVING, false);
                sl.setBlock(pos, state, 3);
            }
            be.syncParts(sl, state);
        }
        if ((sl.getGameTime() + pos.asLong()) % 5L != 0L) return;

        boolean unlocked = ProgressionSavedData.get(sl).isFlagUnlocked(be.gateId);
        if (state.getValue(PlortDoorBlock.OPEN) != unlocked) {
            state = state.setValue(PlortDoorBlock.OPEN, unlocked).setValue(PlortDoorBlock.MOVING, unlocked);
            be.began = sl.getGameTime();
            be.hole = unlocked && be.round();
            be.setChanged();
            sl.setBlock(pos, state, 3);
            if (unlocked) {
                sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.PLORT_DOOR_OPEN.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
            }
        }
        be.syncParts(sl, state);
    }

    public void clientTick() {
        if (level == null) return;
        BlockState state = getBlockState();
        if (!state.hasProperty(PlortDoorBlock.OPEN)) return;
        boolean open = state.getValue(PlortDoorBlock.OPEN);
        int end = animEnd();
        if (anim < 0) {   // just loaded: no replay of an opening that happened while we were away
            anim = prevAnim = open ? end : 0;
            return;
        }
        if (open && anim == 0) {
            var near = level.getNearestPlayer(worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, 64.0, false);
            seenFromFront = near == null || (state.getValue(PlortDoorBlock.AXIS) == Direction.Axis.X ? near.getZ() - worldPosition.getZ() : near.getX() - worldPosition.getX()) > 0.5;
        }
        prevAnim = anim;
        if (open && anim < end) anim++;
        else if (!open && anim > 0) anim = Math.max(0, anim - 3);   // re-locked: rises back up quickly
        if (open && anim > (round() ? GemDoorMove.SINKS : FLARE_END) && anim < downAt()) dust(state);
    }

    /** Stone dust along the slab's foot while it grinds down. */
    private void dust(BlockState state) {
        RandomSource r = level.getRandom();
        boolean alongX = state.getValue(PlortDoorBlock.AXIS) == Direction.Axis.X;
        float half = width * 0.5F;
        BlockState stone = (bronze ? McSlimeBlocks.LABYRINTH_BRONZE.get() : Blocks.TUFF).defaultBlockState();
        for (int k = 0; k < 3; k++) {
            double a = (r.nextDouble() * 2.0 - 1.0) * half;
            double side = r.nextBoolean() ? 0.95 : 0.05;
            double x = worldPosition.getX() + (alongX ? 0.5 + a : side);
            double z = worldPosition.getZ() + (alongX ? side : 0.5 + a);
            double y = worldPosition.getY() + 0.05;
            double out = (side > 0.5 ? 1 : -1) * 0.04;
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, stone), x, y + r.nextDouble() * 0.3, z,
                    alongX ? 0 : out, 0.05, alongX ? out : 0);
        }
        if (r.nextInt(3) == 0) {
            double a = (r.nextDouble() * 2.0 - 1.0) * half;
            level.addParticle(ParticleTypes.POOF,
                    worldPosition.getX() + (alongX ? 0.5 + a : 0.5), worldPosition.getY() + 0.1,
                    worldPosition.getZ() + (alongX ? 0.5 : 0.5 + a), 0, 0.02, 0);
        }
    }

    // ------------------------------------------------------------------ save / sync

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
        out.putInt("Width", width);
        out.putInt("Height", height);
        if (bronze) out.putBoolean("Bronze", true);
        if (hole) out.putBoolean("Hole", true);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "gate:default");
        width = Mth.clamp(in.getIntOr("Width", 1), 1, 9);
        height = Mth.clamp(in.getIntOr("Height", 1), 1, 9);
        bronze = in.getBooleanOr("Bronze", false);
        hole = in.getBooleanOr("Hole", false);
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
