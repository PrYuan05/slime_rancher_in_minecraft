package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 和諧鐘的方塊實體：只記住最後一次被敲的時間，讓 {@code HarmonizerRenderer} 的 C 形環多轉一圈半。
 * 伺服器在 {@link HarmonizerBlock#ring} 送方塊事件，用戶端在這裡收到。
 */
public class HarmonizerBlockEntity extends BlockEntity {
    public static final int EVENT_RING = 1;
    /** 最後一次被敲的遊戲時間（只在用戶端有意義；-1＝還沒被敲過）。 */
    public long ringTime = -1L;

    public HarmonizerBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.HARMONIZER.get(), pos, state);
    }

    /** A bell that had been rung in an older world lights its conduits when its chunk is loaded ({@link HarmonizerBlock#tick}). */
    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel sl)) return;
        LabyrinthBells.loaded(sl, worldPosition);
        sl.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel sl) LabyrinthBells.gone(sl, worldPosition);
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
