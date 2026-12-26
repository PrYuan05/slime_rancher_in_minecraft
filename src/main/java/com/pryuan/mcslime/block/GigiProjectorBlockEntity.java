package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What makes a {@link GigiProjectorBlock} shine: somebody near it. While it shines it shows one {@link GigiEntity}, who belongs to it: she is
 * never saved and goes out with it, when nobody is left, when something solid is put over the lens, or when the lamp is gone.
 */
public class GigiProjectorBlockEntity extends BlockEntity {
    /** How near a player has to come, and how far to go again. How near SR2 wants one is not known. */
    public static final double NEAR = 8, FAR = 11;
    private static final int LOOK_EVERY = 10;

    private @Nullable GigiEntity gigi;

    public GigiProjectorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GIGI_PROJECTOR.get(), pos, state);
    }

    void tick(ServerLevel level) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), LOOK_EVERY) != 0) return;
        Vec3 lens = GigiProjectorBlock.lens(worldPosition, getBlockState());
        shine(level, level.getNearestPlayer(lens.x, lens.y, lens.z, getBlockState().getValue(GigiProjectorBlock.LIT) ? FAR : NEAR, EntitySelector.NO_SPECTATORS) != null);
    }

    /** Lights up or goes out. {@code somebody}: whether anyone is there to see it. */
    public void shine(ServerLevel level, boolean somebody) {
        BlockPos above = worldPosition.above();
        boolean on = somebody && level.getBlockState(above).getCollisionShape(level, above).isEmpty();
        if (on != getBlockState().getValue(GigiProjectorBlock.LIT)) level.setBlock(worldPosition, getBlockState().setValue(GigiProjectorBlock.LIT, on), Block.UPDATE_ALL);
        if (gigi != null && gigi.isRemoved()) gigi = null;
        if (!on && gigi != null) gigi.fade();
        else if (on && gigi == null) gigi = GigiEntity.over(level, worldPosition, GigiProjectorBlock.lens(worldPosition, getBlockState()));
    }

    /** The Gigi that stands over it now, if she is not going out. */
    public @Nullable GigiEntity shown() {
        return gigi == null || gigi.isRemoved() || gigi.isFading() ? null : gigi;
    }
}
