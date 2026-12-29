package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 迷宮噴泉的中心格：決定現在噴不噴（使用者 2026-12-22：「讓他有人在或是定期才噴上去」），記著水柱升到多高給
 * {@code LabyrinthGeyserRenderer} 畫。只管看得到的水柱；踩上格柵一定會被噴起來，那時人就在旁邊，水柱也一定開著。
 *
 * <p>也記著這一座把人推多高（{@code Lift}，從格柵頂面算的格數）。沒有寫就是 0，和 {@link GordoGeyserBlock} 一樣約 22 格；
 * 只有寫了的那一座不同（塔 D 的陽台高 28 格）。寫了的那一座在很深的井底，所以從井口跳下來的人也由它的水氣接住，落地不扣血
 * （{@link #catches}）；照一般高度的噴泉沒有這一項。
 */
public class LabyrinthGeyserBlockEntity extends BlockEntity implements GeyserSounds.Source {
    /** 沒有人的時候，每隔多久噴一次、一次噴多久（刻）。 */
    public static final int PERIOD = 240, BURST = 70;
    /** 人離中心多近就開始噴（格）：噴泉半徑 2.5，走到格柵邊之前水柱已經升起來。 */
    public static final double NEAR = 6.0;
    private static final float RISE = 1 / 6.0F, SINK = 1 / 14.0F;
    /** 最高可以推幾格。 */
    public static final int MAX_LIFT = 64;
    /** 有寫 {@code Lift} 的噴泉接得住離中心多近的人（格）：開關房的井半徑 6.8，塔 D 的 7.4，兩座的噴泉都不在正中央。 */
    public static final double CATCH = 9.0;
    private static final String LIFT = "Lift", ASLEEP = "Asleep";
    private float height, heightO;
    private int lift;
    private boolean asleep;
    private double speed = GordoGeyserBlock.LAUNCH_VELOCITY_Y;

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
        height = Mth.clamp(height + (!asleep && spouting(level, getBlockPos()) ? RISE : -SINK), 0.0F, 1.0F);
    }

    /** 用戶端的聲音（{@link GeyserSounds}）：水柱看得到的時候才有噴水聲。 */
    @Override
    public boolean spouting() {
        return !isRemoved() && height(1.0F) > 0.3F;
    }

    /** 水柱現在的高度，0 到 1。不在中心格的（{@link LabyrinthGeyserBlock#isMiddle}）沒有水柱。 */
    public float height(float partialTick) {
        return getBlockState().getBlock() instanceof LabyrinthGeyserBlock geyser && !geyser.isMiddle(getBlockState()) ? 0 : Mth.lerp(partialTick, heightO, height);
    }

    // --- 睡著：不噴水也不推人，只是一塊地板。會降下來的圓台上的小噴泉，降到定位才醒（RisingRoute.Sink） ---

    public boolean asleep() {
        return asleep;
    }

    public void setAsleep(boolean asleep) {
        if (this.asleep == asleep) return;
        this.asleep = asleep;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // --- 推多高 ---

    /** 這一座推幾格；0 是照一般的噴泉。 */
    public int lift() {
        return lift;
    }

    /** 0 是照一般的噴泉。 */
    public void setLift(int blocks) {
        take(blocks);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void take(int blocks) {
        lift = Mth.clamp(blocks, 0, MAX_LIFT);
        speed = speedFor(lift);
    }

    /**
     * 這個人正從這座噴泉推得到的高度裡掉下來，就讓他這一次落地不扣血（和被噴起來的一樣，原版風彈的免摔傷）。只有寫了 {@code Lift} 的噴泉會接。
     *
     * @return 接住了沒有
     */
    public boolean catches(Player p) {
        double x = p.getX() - worldPosition.getX() - 0.5, y = p.getY() - worldPosition.getY(), z = p.getZ() - worldPosition.getZ() - 0.5;
        if (lift == 0 || p.isSpectator() || p.fallDistance <= 2 || x * x + z * z > CATCH * CATCH || y < -1 || y > lift + 4) return false;
        p.setIgnoreFallDamageFromCurrentImpulse(true, new Vec3(p.getX(), p.level().getMinY() - 1, p.getZ()));
        return true;
    }

    /** 往上噴的初速，格／刻。 */
    double speed() {
        return speed;
    }

    /** 要升 {@code blocks} 格的初速；0 是一般噴泉的。 */
    public static double speedFor(int blocks) {
        if (blocks <= 0) return GordoGeyserBlock.LAUNCH_VELOCITY_Y;
        double low = 0, high = 8;
        for (int i = 0; i < 40; i++) {
            double mid = (low + high) / 2;
            if (rise(mid) < blocks) low = mid;
            else high = mid;
        }
        return high;
    }

    /** 初速 {@code speed} 能升幾格：每刻先移動，再扣重力 0.08、乘上空氣阻力 0.98（原版）。 */
    public static double rise(double speed) {
        double y = 0;
        for (double v = speed; v > 0; v = (v - 0.08) * 0.98) y += v;
        return y;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (lift > 0) out.putInt(LIFT, lift);
        if (asleep) out.putBoolean(ASLEEP, true);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        take(in.getIntOr(LIFT, 0));
        asleep = in.getBooleanOr(ASLEEP, false);
    }

    /** 玩家自己的飛行由客戶端算，所以客戶端也要知道。 */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
