package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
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
    private String place = "";

    public GigiProjectorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GIGI_PROJECTOR.get(), pos, state);
    }

    /** Which of {@link com.pryuan.mcslime.mechanic.gigi.GigiPlaces} it stands in, by which she knows what to say; empty for none. */
    public String place() { return place; }

    public void setPlace(String place) {
        this.place = place;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!place.isEmpty()) out.putString("place", place);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        place = in.getStringOr("place", "");
    }

    void tick(ServerLevel level) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), LOOK_EVERY) != 0) return;
        shine(level, watched(level.players()));
    }

    private Vec3 lens() {
        return GigiProjectorBlock.lens(worldPosition, getBlockState().getValue(GigiProjectorBlock.FACING));
    }

    /** Whether one of them is near enough to see her; ghosts do not count. */
    public boolean watched(Iterable<? extends Player> players) {
        double reach = getBlockState().getValue(GigiProjectorBlock.LIT) ? FAR : NEAR;
        for (Player p : players) if (!p.isSpectator() && p.position().distanceToSqr(lens()) < reach * reach) return true;
        return false;
    }

    /** Lights up or goes out. {@code somebody}: whether anyone is there to see it. */
    public void shine(ServerLevel level, boolean somebody) {
        BlockPos above = worldPosition.above();
        boolean on = somebody && level.getBlockState(above).getCollisionShape(level, above).isEmpty();
        if (on != getBlockState().getValue(GigiProjectorBlock.LIT)) level.setBlock(worldPosition, getBlockState().setValue(GigiProjectorBlock.LIT, on), Block.UPDATE_ALL);
        if (gigi != null && gigi.isRemoved()) gigi = null;
        if (!on && gigi != null) gigi.fade();
        else if (on && gigi == null) gigi = GigiEntity.over(level, worldPosition, lens());
    }

    /** The Gigi that stands over it now, if she is not going out. */
    public @Nullable GigiEntity shown() {
        return gigi == null || gigi.isRemoved() || gigi.isFading() ? null : gigi;
    }
}
