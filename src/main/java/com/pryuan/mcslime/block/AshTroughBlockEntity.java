package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeDiet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

public class AshTroughBlockEntity extends BlockEntity {
    public static final int CAPACITY = 64;
    private int ash = 0;

    public AshTroughBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.ASH_TROUGH.get(), pos, state);
    }

    public int getAsh() { return ash; }

    /** Adds up to {@code amount} ash; returns how much fit. */
    public int addAsh(int amount) {
        int n = Math.max(0, Math.min(amount, CAPACITY - ash));
        if (n > 0) { ash += n; changed(); }
        return n;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            BlockState st = getBlockState();
            boolean filled = ash > 0;
            if (st.hasProperty(AshTroughBlock.FILLED) && st.getValue(AshTroughBlock.FILLED) != filled) {
                level.setBlock(worldPosition, st.setValue(AshTroughBlock.FILLED, filled), 3);
            }
        }
    }

    /** The area Fire slimes can eat from (and live in). */
    public AABB feedingArea() {
        return new AABB(worldPosition).inflate(2.5D, 1.5D, 2.5D);
    }

    void serverTick(ServerLevel level) {
        if ((level.getGameTime() + worldPosition.asLong()) % 20 != 0) return;
        feedFireSlimes(level);
    }

    /** Hungry Fire slimes around the trough each eat one ash. */
    public void feedFireSlimes(ServerLevel level) {
        if (ash <= 0) return;
        for (BaseSlimeEntity s : level.getEntitiesOfClass(BaseSlimeEntity.class, feedingArea(),
                s -> s.getSpecies().getDiet() == SlimeDiet.ASH && s.isHungry())) {
            if (s.feedItem(new ItemStack(McSlimeItems.ASH.get()), null)) {
                ash--;
                changed();
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.ASH, s.getX(), s.getY() + 0.3, s.getZ(), 8, 0.3, 0.1, 0.3, 0.0);
                if (ash <= 0) return;
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("Ash", ash);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        ash = in.getIntOr("Ash", 0);
    }
}
