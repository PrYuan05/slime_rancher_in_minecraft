package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.PortalSwitchBlock.Lift;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 開關台的方塊實體：client 端的動畫起點（{@code active} 由 false 變 true 的那一刻），和這次升降從什麼時候開始。
 * 一載入就已經是啟動狀態的開關沒有起點，renderer 直接畫啟動後的樣子；升降到一半存檔，讀回來會從同一個地方繼續。
 */
public class PortalSwitchBlockEntity extends BlockEntity {
    /** Ticks: the lids slide, the head comes up after them; it goes down before them; a pressed one stands lit for a while first. */
    public static final int LIDS = 10, RISE = 30, SINK = 24, LIT = 20;
    /** px: how high the head stands over the floor, and how far down it goes. */
    public static final float TOP = 32.0F, DEPTH = 33.0F;
    private static final long NOT_YET = -1L;
    /** Ticks the renderer goes on drawing what has come to rest: the chunk's own mesh follows the block a moment later, and nothing may blink. */
    private static final int SETTLES = 5;

    /** Game time the client saw the switch turn on, or -1. */
    private long activatedAt = NOT_YET;
    /** Game time the client saw a movement end, or -1. */
    private long restedAt = NOT_YET;
    /** Game time the head began to move, or one that will sink was pressed. */
    private long since = NOT_YET;
    /** A progression flag that brings a hidden switch up, or nothing. */
    private String riseOn = "";

    public PortalSwitchBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PORTAL_SWITCH.get(), pos, state);
    }

    /** How far down the head is {@code ticks} after it began to move, in px. */
    public static float down(Lift lift, float ticks) {
        return switch (lift) {
            case UP -> 0.0F;
            case DOWN -> DEPTH;
            case RISING -> {
                float left = 1.0F - Mth.clamp((ticks - LIDS) / RISE, 0.0F, 1.0F);
                yield DEPTH * left * left;
            }
            case SINKING -> DEPTH * smooth(ticks / SINK);
        };
    }

    /** How far the lids are open, from 0 to 1. */
    public static float open(Lift lift, float ticks) {
        return switch (lift) {
            case UP -> 1.0F;
            case DOWN -> 0.0F;
            case RISING -> smooth(ticks / LIDS);
            case SINKING -> 1.0F - smooth((ticks - SINK) / LIDS);
        };
    }

    private static float smooth(float t) {
        float k = Mth.clamp(t, 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    static int lasts(Lift lift) {
        return lift == Lift.RISING ? LIDS + RISE : lift == Lift.SINKING ? SINK + LIDS : 0;
    }

    /** Ticks since the head began to move. */
    public float ticks(float partialTick) {
        return level == null || since == NOT_YET ? 0.0F : level.getGameTime() - since + partialTick;
    }

    void begin(ServerLevel level, Lift way) {
        since = level.getGameTime();
        setChanged();
        // SR2's own sounds for it are not among the mod's yet: until then the copper gate's stone and metal
        level.playSound(null, worldPosition, McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 0.8F, 1.35F);
        level.setBlock(worldPosition, getBlockState().setValue(PortalSwitchBlock.LIFT, way), Block.UPDATE_ALL);
    }

    /** One that sinks was pressed: it stands lit for {@link #LIT} ticks and goes. */
    void pressed(ServerLevel level) {
        since = level.getGameTime();
        setChanged();
    }

    void serverTick(ServerLevel level) {
        long now = level.getGameTime();
        BlockState state = getBlockState();
        Lift lift = state.getValue(PortalSwitchBlock.LIFT);
        if (lift.moves()) {
            if (lift == Lift.RISING) liftWhoStandsThere();
            if (since != NOT_YET && now - since < lasts(lift)) return;
            since = NOT_YET;
            setChanged();
            level.setBlock(worldPosition, state.setValue(PortalSwitchBlock.LIFT, lift == Lift.RISING ? Lift.UP : Lift.DOWN), Block.UPDATE_ALL);
        } else if (lift == Lift.UP && since != NOT_YET) {
            if (now - since >= LIT) begin(level, Lift.SINKING);
        } else if (now % 40L == (worldPosition.asLong() & 31L)) {
            if (lift == Lift.UP) PortalSwitchTopBlock.ensure(level, worldPosition);
            else if (!riseOn.isEmpty() && ProgressionSavedData.get(level).isFlagUnlocked(riseOn)) PortalSwitchBlock.rise(level, worldPosition);
        }
    }

    /** Takes who stands over the hole up with the head. On both sides, as a shulker box's lid does it: a player moves on their own client. */
    void liftWhoStandsThere() {
        if (level == null || since == NOT_YET) return;
        float top = (TOP - down(Lift.RISING, ticks(1.0F))) / 16.0F;
        if (top <= 0.0F) return;
        AABB head = AABB.encapsulatingFullBlocks(worldPosition, worldPosition).setMaxY(worldPosition.getY() + top);
        for (Entity e : level.getEntities(null, head)) {
            double up = head.maxY + 0.01 - e.getY();
            if (up > 0.0 && e.getPistonPushReaction() != PushReaction.IGNORE_ENTITY) e.move(MoverType.SHULKER_BOX, new Vec3(0.0, up, 0.0));
        }
    }

    /** Which progression flag brings this switch up when it is hidden ("" for none). */
    public void setRiseOn(String flag) {
        riseOn = flag;
        setChanged();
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
        if (level != null && level.isClientSide() && state.hasProperty(PortalSwitchBlock.LIFT) && old.hasProperty(PortalSwitchBlock.LIFT)
                && old.getValue(PortalSwitchBlock.LIFT).moves() && !state.getValue(PortalSwitchBlock.LIFT).moves()) {
            restedAt = level.getGameTime();
        }
    }

    /** Client: whether the head came to rest only just now. */
    public boolean settles() {
        return level != null && restedAt != NOT_YET && level.getGameTime() - restedAt < SETTLES;
    }

    public long activatedAt() {
        return activatedAt;
    }

    /** Dev captures: replays the switch-on animation from now. */
    public void replay() {
        if (level != null) activatedAt = level.getGameTime();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (since != NOT_YET) out.putLong("Since", since);
        if (!riseOn.isEmpty()) out.putString("RiseOn", riseOn);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        since = in.getLongOr("Since", NOT_YET);
        riseOn = in.getStringOr("RiseOn", "");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
