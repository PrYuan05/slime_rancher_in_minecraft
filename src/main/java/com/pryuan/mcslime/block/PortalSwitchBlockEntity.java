package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 開關台的方塊實體：只記 client 端的動畫起點（{@code active} 由 false 變 true 的那一刻），不存任何邏輯資料。
 * 一載入就已經是啟動狀態的開關沒有起點，renderer 直接畫啟動後的樣子。
 */
public class PortalSwitchBlockEntity extends BlockEntity {
    /** Game time the client saw the switch turn on, or -1. */
    private long activatedAt = -1L;

    public PortalSwitchBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PORTAL_SWITCH.get(), pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        BlockState old = getBlockState();
        super.setBlockState(state);
        if (level != null && level.isClientSide() && state.hasProperty(PortalSwitchBlock.ACTIVE)
                && state.getValue(PortalSwitchBlock.ACTIVE) && !(old.hasProperty(PortalSwitchBlock.ACTIVE) && old.getValue(PortalSwitchBlock.ACTIVE))) {
            activatedAt = level.getGameTime();
        }
    }

    public long activatedAt() {
        return activatedAt;
    }

    /** Dev captures: replays the switch-on animation from now. */
    public void replay() {
        if (level != null) activatedAt = level.getGameTime();
    }
}
