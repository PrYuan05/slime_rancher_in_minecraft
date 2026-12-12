package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Keeps a rainbow arch veil cell lit exactly while its gate is open (the beam receiver's flag, the same flag as the
 * door in front and the portal under the arch). Checks twice a second; when it lights, its foot cell chimes and
 * sparkles once for the whole arch.
 */
public class RainbowArchVeilBlockEntity extends BlockEntity {
    private String gateId = "";

    public RainbowArchVeilBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.RAINBOW_ARCH_VEIL.get(), pos, state);
    }

    public String getGateId() { return gateId; }

    public void setGateId(String gateId) {
        this.gateId = gateId == null ? "" : gateId;
        setChanged();
    }

    public static void serverTick(ServerLevel sl, BlockPos pos, BlockState state, RainbowArchVeilBlockEntity be) {
        if ((sl.getGameTime() + pos.asLong()) % 10L != 0L) return;
        boolean open = !be.gateId.isEmpty() && ProgressionSavedData.get(sl).isFlagUnlocked(be.gateId);
        if (state.getValue(RainbowArchVeilBlock.LIT) == open) return;
        sl.setBlock(pos, state.setValue(RainbowArchVeilBlock.LIT, open), Block.UPDATE_CLIENTS);
        if (open) {
            sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.4, 0.3, 0.02);
            if (state.hasProperty(RainbowArchVeilBlock.SIDE) && !state.getValue(RainbowArchVeilBlock.SIDE) && state.getValue(RainbowArchVeilBlock.ROW) == 0) {
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.2F);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "");
    }
}
