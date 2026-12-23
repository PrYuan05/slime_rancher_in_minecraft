package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * The Nullifier's block entity. It keeps nothing: it gives the ring a renderer that turns it while a wall is held open, and
 * remembers on the client when it saw that begin, so that the ring starts from rest.
 */
public class NullifierBlockEntity extends BlockEntity {
    /** Ticks for one turn (SR2's takes about 4 seconds), and how long it takes to get up to that. */
    private static final double TURN = 80.0, START = 14.0;
    /** Client, game time: when it was seen to begin; -1 when it was at it before anyone looked. */
    private long since = -1;

    public NullifierBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.NULLIFIER.get(), pos, state);
    }

    @Override
    public void setBlockState(BlockState state) {
        if (level != null && level.isClientSide() && state.getValue(NullifierBlock.LIT) && !getBlockState().getValue(NullifierBlock.LIT)) since = level.getGameTime();
        super.setBlockState(state);
    }

    /** How far the ring has turned, in degrees from 0 to 360. */
    public float turned(float partialTick) {
        return (float) (turned(running(partialTick), since >= 0) % 360.0);
    }

    /** How far the wave has risen, 0 to 1. */
    public float risen(float partialTick) {
        return since < 0 ? 1.0F : (float) (1.0 - Math.exp(-running(partialTick) / START));
    }

    private double running(float partialTick) {
        return level == null ? 0.0 : level.getGameTime() - Math.max(since, 0) + partialTick;
    }

    /** Degrees after so many ticks: from rest it gathers speed, else it has always turned at full speed. */
    static double turned(double ticks, boolean fromRest) {
        return 360.0 / TURN * (fromRest ? ticks - START * (1.0 - Math.exp(-ticks / START)) : ticks);
    }

    /** Sent when a Nullifier from an older world gets its block entity, for the clients that see it. */
    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
