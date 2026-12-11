package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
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
 * One cell of a return portal while it rises out of its Gordo's dais (portal flow type B, docs/collab/portal_flow.md):
 * it holds the cell for the second or so the animation runs, solid underfoot but drawn only by its renderer (the dais
 * stone sliding aside, the pad coming up), then turns into the very {@link StoryPortalBlock} state the old instant swap
 * put there ({@link StoryPortalRisingBlockEntity}).
 */
public class StoryPortalRisingBlock extends Block implements EntityBlock {
    public StoryPortalRisingBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isSuffocating((s, l, p) -> false)
                .isRedstoneConductor((s, l, p) -> false));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    /** No outline while it moves: the pad drawn by the renderer is not where a fixed box would be. */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    /** Solid, so whoever stands on the dais keeps standing while the portal comes up under them. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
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
        return new StoryPortalRisingBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != McSlimeBlockEntities.STORY_PORTAL_RISING.get()) return null;
        return level.isClientSide()
                ? (l, p, s, be) -> StoryPortalRisingBlockEntity.clientTick(l, p, (StoryPortalRisingBlockEntity) be)
                : (l, p, s, be) -> StoryPortalRisingBlockEntity.serverTick(l, p, (StoryPortalRisingBlockEntity) be);
    }
}
