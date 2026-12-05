package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 只為了讓 CrystalSpikeRenderer 能畫出立體晶簇；沒有額外資料（形狀由座標決定）。 */
public class CrystalSpikeBlockEntity extends BlockEntity {
    public CrystalSpikeBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.CRYSTAL_SPIKE.get(), pos, state);
    }
}
