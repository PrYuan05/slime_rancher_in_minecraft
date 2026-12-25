package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The vault's floor seal (SR2: the statue chamber's floor opens once the statues are fed). The seal is a round disc of
 * {@link VaultSealBlock} stones {@link #top} blocks above this core, radius {@link #radius}. Once {@link #gateId} is
 * unlocked the disc grinds down one block every {@link #STEP_TICKS} ticks (dust, the door's opening sound), riding
 * whoever stands on it down into the chamber below, until it rests on the core as a dais; then a geyser opens in its
 * middle, the way back up.
 */
public class VaultSealBlockEntity extends BlockEntity {
    public static final int STEP_TICKS = 14;
    private String gateId = "gate:default";
    private int top = 7;
    private double radius = 2.5;
    /** Blocks the disc has sunk so far; it is done at {@code top - 1}. */
    private int sunk = 0;
    private int clock = 0;

    public VaultSealBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.VAULT_SEAL.get(), pos, state);
    }

    public String getGateId() { return gateId; }

    public int top() { return top; }

    public int sunk() { return sunk; }

    public double radius() { return radius; }

    public void configure(String gateId, int top, double radius) {
        this.gateId = gateId == null ? "gate:default" : gateId;
        this.top = Mth.clamp(top, 2, 20);
        this.radius = Mth.clamp(radius, 0.5, 6.5);
        setChanged();
    }

    public boolean done() {
        return sunk >= top - 1;
    }

    /** The disc's cells (x, z offsets from the core). */
    public static java.util.List<int[]> discCells(double radius) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        int r = (int) Math.ceil(radius);
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (dx * dx + dz * dz <= radius * radius) out.add(new int[]{dx, dz});
        return out;
    }

    static void serverTick(ServerLevel sl, BlockPos pos, VaultSealBlockEntity be) {
        if (be.done()) return;
        if (be.clock == 0) {   // waiting: look at the gate now and then
            if ((sl.getGameTime() + pos.asLong()) % 10L != 0L) return;
            if (!ProgressionSavedData.get(sl).isFlagUnlocked(be.gateId)) return;
            sl.playSound(null, pos.above(be.top), com.pryuan.mcslime.registry.McSlimeSounds.PLORT_DOOR_OPEN.get(), SoundSource.BLOCKS, 1.8F, 0.85F);
        }
        be.clock++;
        if (be.clock % STEP_TICKS != 0) {
            if (be.clock % 3 == 0) be.dust(sl, pos.getY() + be.top - be.sunk);
            return;
        }
        be.step(sl, pos);
        be.setChanged();
    }

    /** Lowers the disc one block. */
    private void step(ServerLevel sl, BlockPos pos) {
        int y = pos.getY() + top - sunk;
        BlockState plain = McSlimeBlocks.VAULT_SEAL.get().defaultBlockState();
        for (int[] c : discCells(radius)) {
            BlockPos at = new BlockPos(pos.getX() + c[0], y, pos.getZ() + c[1]);
            BlockState s = sl.getBlockState(at);
            BlockState moved = s.getBlock() instanceof VaultSealBlock ? s
                    : plain.setValue(VaultSealBlock.RING, c[0] * c[0] + c[1] * c[1] > (radius - 1) * (radius - 1));
            sl.setBlock(at.below(), moved, Block.UPDATE_ALL);
            sl.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        sunk++;
        sl.playSound(null, pos.getX() + 0.5, y, pos.getZ() + 0.5, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.2F, 0.55F);
        if (done()) {   // resting on the core: the geyser in its middle is the way back up
            // the plain geyser throws about 9.8 blocks up; a deeper seal needs the strong one (about 22)
            sl.setBlock(pos.above(), (top > 8 ? McSlimeBlocks.GORDO_GEYSER.get() : McSlimeBlocks.GEYSER.get()).defaultBlockState(), Block.UPDATE_ALL);
            sl.playSound(null, pos.above(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.8F);
        }
    }

    /** Stone dust round the rim, and a glint off the ring, while it grinds down. */
    private void dust(ServerLevel sl, int y) {
        BlockParticleOption stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TUFF.defaultBlockState());
        for (int k = 0; k < 4; k++) {
            double a = sl.getRandom().nextDouble() * Math.PI * 2;
            double x = worldPosition.getX() + 0.5 + Math.cos(a) * (radius + 0.4), z = worldPosition.getZ() + 0.5 + Math.sin(a) * (radius + 0.4);
            sl.sendParticles(stone, x, y + 1.05, z, 2, 0.1, 0.05, 0.1, 0.02);
        }
        sl.sendParticles(ParticleTypes.END_ROD, worldPosition.getX() + 0.5, y + 1.3, worldPosition.getZ() + 0.5, 2, radius * 0.5, 0.1, radius * 0.5, 0.01);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
        out.putInt("Top", top);
        out.putInt("Radius10", (int) Math.round(radius * 10));
        out.putInt("Sunk", sunk);
        out.putInt("Clock", clock);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "gate:default");
        top = Mth.clamp(in.getIntOr("Top", 7), 2, 20);
        radius = Mth.clamp(in.getIntOr("Radius10", 25) / 10.0, 0.5, 6.5);
        sunk = in.getIntOr("Sunk", 0);
        clock = in.getIntOr("Clock", 0);
    }
}
