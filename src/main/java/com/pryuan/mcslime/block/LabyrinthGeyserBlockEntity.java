package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 迷宮噴泉的中心格：決定現在噴不噴（使用者 2026-12-22：「讓他有人在或是定期才噴上去」），記著水柱升到多高給
 * {@code LabyrinthGeyserRenderer} 畫。只管看得到的水柱；踩上格柵一定會被噴起來，那時人就在旁邊，水柱也一定開著。
 */
public class LabyrinthGeyserBlockEntity extends BlockEntity implements GeyserSounds.Source {
    /** 沒有人的時候，每隔多久噴一次、一次噴多久（刻）。 */
    public static final int PERIOD = 240, BURST = 70;
    /** 人離中心多近就開始噴（格）：噴泉半徑 2.5，走到格柵邊之前水柱已經升起來。 */
    public static final double NEAR = 6.0;
    private static final float RISE = 1 / 6.0F, SINK = 1 / 14.0F;
    private float height, heightO;

    public LabyrinthGeyserBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_GEYSER.get(), pos, state);
    }

    /** 定期的那一次是不是正在噴。每座錯開，不會同時噴。 */
    public static boolean burst(long time, BlockPos pos) {
        return Math.floorMod(time + Mth.getSeed(pos), (long) PERIOD) < BURST;
    }

    /** 有人在旁邊，或在上面的水柱裡（旁觀者不算）。 */
    public static boolean someoneNear(Level level, BlockPos pos) {
        for (Player p : level.players()) if (near(p, pos)) return true;
        return false;
    }

    public static boolean near(Player p, BlockPos pos) {
        double x = p.getX() - pos.getX() - 0.5, y = p.getY() - pos.getY(), z = p.getZ() - pos.getZ() - 0.5;
        return !p.isSpectator() && p.isAlive() && x * x + z * z < NEAR * NEAR && y > -3 && y < 10;
    }

    public static boolean spouting(Level level, BlockPos pos) {
        return burst(level.getGameTime(), pos) || someoneNear(level, pos);
    }

    /** 用戶端每刻：水柱升得快、落得慢。 */
    void tickJet(Level level) {
        heightO = height;
        height = Mth.clamp(height + (spouting(level, getBlockPos()) ? RISE : -SINK), 0.0F, 1.0F);
    }

    /** 用戶端的聲音（{@link GeyserSounds}）：水柱看得到的時候才有噴水聲。 */
    @Override
    public boolean spouting() {
        return !isRemoved() && height > 0.3F;
    }

    /** 水柱現在的高度，0 到 1。 */
    public float height(float partialTick) {
        return Mth.lerp(partialTick, heightO, height);
    }
}
