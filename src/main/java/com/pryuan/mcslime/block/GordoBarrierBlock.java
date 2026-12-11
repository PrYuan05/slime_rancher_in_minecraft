package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The Gordo's bulk, as far as walking goes: players pass through a Gordo entity, so the story templates fill the
 * passage a Gordo blocks (round it, over it) with these invisible, solid, unmineable blocks. Each knows its Gordo's
 * link id and is gone once that Gordo has burst ({@link GordoBarrierBlockEntity}). Nothing to see or aim at: the
 * outline is empty so the Gordo inside can still be fed and clicked.
 */
public class GordoBarrierBlock extends Block implements EntityBlock {
    public GordoBarrierBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isSuffocating((s, l, p) -> false)   // the Gordo sits inside its own barrier
                .isRedstoneConductor((s, l, p) -> false));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    /** No outline: clicks and plorts go through to the Gordo. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    /**
     * Solid to players and other walkers; not to the Gordo it stands for (it sits inside), nor to thrown food, plorts
     * and other items or projectiles, which have to reach the Gordo through it.
     */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (ctx instanceof net.minecraft.world.phys.shapes.EntityCollisionContext ec && ec.getEntity() != null) {
            var e = ec.getEntity();
            if (!(e instanceof net.minecraft.world.entity.LivingEntity) || e instanceof com.pryuan.mcslime.entity.slime.GordoSlimeEntity) return Shapes.empty();
        }
        return Shapes.block();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GordoBarrierBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.GORDO_BARRIER.get()
                ? (l, p, s, be) -> GordoBarrierBlockEntity.serverTick((ServerLevel) l, p, (GordoBarrierBlockEntity) be)
                : null;
    }
}
