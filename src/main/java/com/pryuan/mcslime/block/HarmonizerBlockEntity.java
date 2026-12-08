package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 和諧鐘的方塊實體：只記住最後一次被敲的時間，讓 {@code HarmonizerRenderer} 像原版鐘一樣擺動。
 * 伺服器在 {@link HarmonizerBlock#ring} 送方塊事件，用戶端在這裡收到。
 */
public class HarmonizerBlockEntity extends BlockEntity {
    public static final int EVENT_RING = 1;
    /** 最後一次被敲的遊戲時間（只在用戶端有意義；-1＝還沒被敲過）。 */
    public long ringTime = -1L;

    public HarmonizerBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.HARMONIZER.get(), pos, state);
    }

    @Override
    public boolean triggerEvent(int b0, int b1) {
        if (b0 == EVENT_RING) {
            ringTime = level != null ? level.getGameTime() : 0L;
            return true;
        }
        return super.triggerEvent(b0, b1);
    }
}
