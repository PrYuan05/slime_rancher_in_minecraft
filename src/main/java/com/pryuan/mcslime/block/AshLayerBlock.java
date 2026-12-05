package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A layer of Ash, 1 to 16 pixels high like snow (place more on top to thicken it; it never melts).
 * Each side where the neighbour is not ash also grows a feathered fringe of ash specks that fades out over the next
 * block (the north/east/south/west properties say "ash is next to me", the model draws the fringe when it is false).
 * A Fire slime that snuffs out leaves some behind, and Fire slimes count ash on the ground as part of their habitat.
 */
public class AshLayerBlock extends Block {
    public static final int MAX_HEIGHT = 16;
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, MAX_HEIGHT);
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    private static final VoxelShape[] SHAPES = new VoxelShape[MAX_HEIGHT + 1];
    static { for (int i = 0; i <= MAX_HEIGHT; i++) SHAPES[i] = Block.box(0, 0, 0, 16, i, 16); }

    public AshLayerBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 1)
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LAYERS, NORTH, EAST, SOUTH, WEST);
    }

    private static BooleanProperty side(Direction d) {
        return switch (d) { case NORTH -> NORTH; case EAST -> EAST; case SOUTH -> SOUTH; default -> WEST; };
    }

    private BlockState withNeighbours(BlockState st, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) st = st.setValue(side(d), level.getBlockState(pos.relative(d)).is(this));
        return st;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(LAYERS)];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[Math.max(0, state.getValue(LAYERS) - 1)];   // a thin layer can be walked over, like snow
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SHAPES[state.getValue(LAYERS)];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.is(BlockTags.CANNOT_SUPPORT_SNOW_LAYER)) return false;
        if (below.is(BlockTags.SUPPORT_OVERRIDE_SNOW_LAYER)) return true;
        return Block.isFaceFull(below.getCollisionShape(level, pos.below()), Direction.UP)
                || (below.is(this) && below.getValue(LAYERS) == MAX_HEIGHT);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (!state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
        if (dir.getAxis().isHorizontal()) return state.setValue(side(dir), neighbour.is(this));
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbour, random);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext ctx) {
        int n = state.getValue(LAYERS);
        if (!ctx.getItemInHand().is(this.asItem()) || n >= MAX_HEIGHT) return n == 1;
        return ctx.replacingClickedOnBlock() ? ctx.getClickedFace() == Direction.UP : true;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState here = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (here.is(this)) return here.setValue(LAYERS, Math.min(MAX_HEIGHT, here.getValue(LAYERS) + 1));
        return withNeighbours(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // ash does not melt
    }

    /** Drops one ash layer on the ground at pos (thickening a layer already there); false if nothing could go there. */
    public static boolean addLayer(ServerLevel level, BlockPos pos, Block layer) {
        BlockState here = level.getBlockState(pos);
        if (here.is(layer)) {
            int n = here.getValue(LAYERS);
            if (n >= MAX_HEIGHT) return false;
            level.setBlock(pos, here.setValue(LAYERS, n + 1), Block.UPDATE_ALL);
            return true;
        }
        if (!here.canBeReplaced() || !here.getFluidState().isEmpty()) return false;
        BlockState put = ((AshLayerBlock) layer).withNeighbours(layer.defaultBlockState(), level, pos);
        if (!put.canSurvive(level, pos)) return false;
        level.setBlock(pos, put, Block.UPDATE_ALL);
        return true;
    }
}
