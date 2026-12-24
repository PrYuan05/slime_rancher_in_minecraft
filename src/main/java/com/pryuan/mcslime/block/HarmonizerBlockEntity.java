package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 小共鳴器的方塊實體：不存任何東西，只在用戶端記住還在讓鐘擺動的那幾下（{@link HarmonizerSwing}），給 {@code HarmonizerRenderer} 畫。
 * 伺服器在 {@link HarmonizerBlock#ring} 送方塊事件，用戶端在這裡收到。
 */
public class HarmonizerBlockEntity extends BlockEntity {
    /** Its number: 1 if the bell goes to its front first, having been rung from behind, else 0. */
    public static final int EVENT_RING = 1;

    private record Ring(long time, int way) {}

    private final Deque<Ring> rings = new ArrayDeque<>();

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
        if (b0 != EVENT_RING) return super.triggerEvent(b0, b1);
        if (level != null && level.isClientSide()) rings.addLast(new Ring(level.getGameTime(), b1 == 1 ? 1 : -1));
        return true;
    }

    /** How far its body {@code part}, 0 the bell to 2 the plate under it, leans to its front, in degrees. */
    public double lean(int part, float partialTick) {
        if (level == null || rings.isEmpty()) return 0;
        double now = level.getGameTime() + partialTick;
        rings.removeIf(r -> now - r.time > HarmonizerSwing.TICKS + 10);
        return HarmonizerSwing.lean(part, rings.stream().map(r -> new double[]{now - r.time, r.way}).toList());
    }
}
