package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The lowest middle cell of a {@link LabyrinthTowerGemDoorBlock}'s front. It asks for its gate (GateId, as the statues name it), lights the
 * gem of every statue that is fed, and once all are lets the stone turn and go down, each row of blocks free when the stone has left it.
 */
public class LabyrinthTowerGemDoorBlockEntity extends BlockEntity {
    private static final long NOT_YET = -1L;
    private String gateId = "gate:default";
    /** The game time when the stone began to move. */
    private long start = NOT_YET;

    public LabyrinthTowerGemDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_TOWER_GEM_DOOR.get(), pos, state);
    }

    public String getGateId() {
        return gateId;
    }

    public void setGateId(String gateId) {
        this.gateId = gateId;
        setChanged();
    }

    /** Ticks since the stone began to move; 0 while that is not known. */
    public float ticks(float partialTick) {
        return level == null || start == NOT_YET ? 0.0F : level.getGameTime() - start + partialTick;
    }

    /** The front's middle cell, the door's place. */
    public BlockPos middle() {
        return LabyrinthRoundDoorBlock.middleOf(getBlockState(), worldPosition);
    }

    void serverTick(ServerLevel level) {
        if (getBlockState().getValue(LabyrinthRoundDoorBlock.GATE) == Gate.SINKING)
            set(level, start == NOT_YET ? 0 : GemDoorMove.freeFrom(LabyrinthRoundDoorBlock.SIZE, ticks(0.0F)), Gate.OPEN);
        if ((level.getGameTime() + worldPosition.asLong()) % 5L != 0L) return;
        ProgressionSavedData data = ProgressionSavedData.get(level);
        boolean fed = data.isFlagUnlocked(gateId), shut = getBlockState().getValue(LabyrinthRoundDoorBlock.GATE) == Gate.SHUT;
        light(level, fed, data.getGateParts(gateId));
        if (fed != shut) return;
        start = fed ? level.getGameTime() : NOT_YET;                      // fed: it opens; no longer (a labyrinth begun anew): it is shut again
        setChanged();
        if (fed) level.playSound(null, middle(), McSlimeSounds.PLORT_DOOR_OPEN.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
        set(level, 0, fed ? Gate.SINKING : Gate.SHUT);
    }

    /** Each gem over the door burns while its statue is fed, all of them while the door is open. */
    private void light(ServerLevel level, boolean open, Set<String> fed) {
        for (LabyrinthTowerGemBlock.Kind kind : LabyrinthTowerGemBlock.Kind.values()) {
            BlockPos at = kind.at(middle(), getBlockState().getValue(LabyrinthRoundDoorBlock.FACING));
            if (!level.isLoaded(at) || !(level.getBlockState(at).getBlock() instanceof LabyrinthTowerGemBlock gem) || gem.kind != kind) continue;
            BlockState now = level.getBlockState(at), then = now.setValue(LabyrinthTowerGemBlock.LIT, open || fed.contains(kind.part()));
            if (now != then) level.setBlock(at, then, Block.UPDATE_ALL);
        }
    }

    /** Sets the cells of the row {@code from} (counted from the floor) and of all over it. This cell comes last. */
    private void set(ServerLevel level, int from, Gate gate) {
        if (!(getBlockState().getBlock() instanceof LabyrinthTowerGemDoorBlock block)) return;
        List<BlockPos> cells = new ArrayList<>();
        block.cells(middle(), getBlockState().getValue(LabyrinthRoundDoorBlock.FACING)).forEach((p, shut) -> {
            BlockState now = level.getBlockState(p);
            if (LabyrinthTowerGemDoorBlock.row(shut.getValue(LabyrinthRoundDoorBlock.PART)) >= from && LabyrinthRoundDoorBlock.sameCell(now, shut)
                    && now.getValue(LabyrinthRoundDoorBlock.GATE) != gate) cells.add(p);
        });
        if (cells.remove(worldPosition)) cells.add(worldPosition);
        for (BlockPos p : cells) level.setBlock(p, level.getBlockState(p).setValue(LabyrinthRoundDoorBlock.GATE, gate), Block.UPDATE_ALL);
    }

    /** Client: stone dust along the foot, before and behind, while the stone grinds down. */
    void dust() {
        float t = ticks(0.0F);
        if (level == null || t < GemDoorMove.SINKS || t >= GemDoorMove.DOWN) return;
        RandomSource random = level.getRandom();
        Direction facing = getBlockState().getValue(LabyrinthRoundDoorBlock.FACING);
        Vec3 out = Vec3.atLowerCornerOf(facing.getUnitVec3i()), across = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
        for (int i = 0; i < 3; i++) {
            double side = random.nextBoolean() ? 1.0 : -1.0;
            Vec3 at = Vec3.atBottomCenterOf(worldPosition).add(across.scale(random.nextDouble() * 2.4 - 1.2)).add(out.scale(0.36 * side));
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState()), at.x, at.y + 0.05 + random.nextDouble() * 0.3, at.z,
                    0.04 * side * out.x, 0.05, 0.04 * side * out.z);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
        if (start != NOT_YET) out.putLong("Start", start);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "gate:default");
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
