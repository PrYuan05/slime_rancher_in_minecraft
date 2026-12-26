package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A {@link LabyrinthCopperGateBlock}'s first cell: when the gate began to sink, and its cells' way open as it goes. */
public class LabyrinthCopperGateBlockEntity extends BlockEntity {
    /** How long it takes to sink, in ticks. */
    public static final int SINK = 68;
    private static final long NOT_YET = -1L;
    private long start = NOT_YET;

    public LabyrinthCopperGateBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_COPPER_GATE.get(), pos, state);
    }

    /** How far down it is {@code ticks} after it began, in blocks: it gathers speed, runs on evenly and comes to rest. */
    public static float depth(float ticks) {
        float t = Math.clamp(ticks / SINK, 0.0F, 1.0F), soft = 0.15F;
        float way = t < soft ? t * t / (2 * soft) : t <= 1 - soft ? t - soft / 2 : 1 - soft - (1 - t) * (1 - t) / (2 * soft);
        return LabyrinthCopperGateBlock.HEIGHT * way / (1 - soft);
    }

    /** Whether the gate's top is under the row {@code up} blocks above its foot when it is {@code depth} blocks down. */
    public static boolean clearOf(int up, float depth) {
        return LabyrinthCopperGateBlock.HEIGHT - depth <= up + 1e-3F;
    }

    /** How far down it is now, in blocks. */
    public float depthNow(float partialTick) {
        return level == null || start == NOT_YET ? 0.0F : depth(level.getGameTime() - start + partialTick);
    }

    void sink(ServerLevel level) {
        if (start == level.getGameTime()) return;            // its cells' neighbours ask again while they change
        start = level.getGameTime();
        setChanged();
        Vec3 middle = middle();                              // once, for the whole gate: its second thud falls where it comes to rest
        level.playSound(null, middle.x, middle.y, middle.z, McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
        set(level, 0, LabyrinthCopperGateBlock.HEIGHT, LabyrinthCopperGateBlock.Gate.SINKING);
    }

    /** The middle of the whole gate as it stands shut. */
    public Vec3 middle() {
        return LabyrinthCopperGateBlock.middle(worldPosition, getBlockState().getValue(LabyrinthCopperGateBlock.TURN));
    }

    void serverTick(ServerLevel level) {
        float d = depthNow(0.0F);
        int up = LabyrinthCopperGateBlock.HEIGHT;
        while (up > 0 && clearOf(up - 1, d)) up--;
        set(level, up, LabyrinthCopperGateBlock.HEIGHT, LabyrinthCopperGateBlock.Gate.OPEN);
    }

    /** Sets the cells of the rows {@code from} to {@code to} - 1. This cell comes last: open, it ticks no more. */
    private void set(ServerLevel level, int from, int to, LabyrinthCopperGateBlock.Gate gate) {
        if (!(getBlockState().getBlock() instanceof LabyrinthCopperGateBlock block)) return;
        List<BlockPos> cells = new ArrayList<>();
        block.cells(worldPosition, getBlockState().getValue(LabyrinthCopperGateBlock.TURN), true).forEach((p, shut) -> {
            int up = p.getY() - worldPosition.getY();
            if (up >= from && up < to && LabyrinthCopperGateBlock.sameCell(level.getBlockState(p), shut)) cells.add(p);
        });
        for (BlockPos p : cells.reversed()) {
            BlockState s = level.getBlockState(p);
            if (s.getValue(LabyrinthCopperGateBlock.GATE) != gate) level.setBlock(p, s.setValue(LabyrinthCopperGateBlock.GATE, gate), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (start != NOT_YET) out.putLong("Start", start);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        start = in.getLongOr("Start", NOT_YET);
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
