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
import net.minecraft.world.level.block.state.properties.EnumProperty;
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
    /** What lies beside one side: more ash (no fringe), or where the fringe goes: flat on the ground, down a step, up a wall. */
    public enum Edge implements net.minecraft.util.StringRepresentable {
        ASH("ash"), FLAT("flat"), DOWN("down"), WALL("wall");
        private final String n;
        Edge(String n) { this.n = n; }
        @Override public String getSerializedName() { return n; }
    }
    public static final EnumProperty<Edge> NORTH = EnumProperty.create("north", Edge.class);
    public static final EnumProperty<Edge> EAST = EnumProperty.create("east", Edge.class);
    public static final EnumProperty<Edge> SOUTH = EnumProperty.create("south", Edge.class);
    public static final EnumProperty<Edge> WEST = EnumProperty.create("west", Edge.class);
    /** Corner fringes (both sides flat, nothing diagonal). */
    public static final BooleanProperty NW = BooleanProperty.create("nw");
    public static final BooleanProperty NE = BooleanProperty.create("ne");
    public static final BooleanProperty SE = BooleanProperty.create("se");
    public static final BooleanProperty SW = BooleanProperty.create("sw");
    private static final VoxelShape[] SHAPES = new VoxelShape[MAX_HEIGHT + 1];
    static { for (int i = 0; i <= MAX_HEIGHT; i++) SHAPES[i] = Block.box(0, 0, 0, 16, i, 16); }

    public AshLayerBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 1)
                .setValue(NORTH, Edge.FLAT).setValue(EAST, Edge.FLAT).setValue(SOUTH, Edge.FLAT).setValue(WEST, Edge.FLAT)
                .setValue(NW, false).setValue(NE, false).setValue(SE, false).setValue(SW, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LAYERS, NORTH, EAST, SOUTH, WEST, NW, NE, SE, SW);
    }

    private static EnumProperty<Edge> side(Direction d) {
        return switch (d) { case NORTH -> NORTH; case EAST -> EAST; case SOUTH -> SOUTH; default -> WEST; };
    }

    private Edge edgeAt(BlockGetter level, BlockPos pos, Direction d) {
        BlockPos np = pos.relative(d);
        BlockState nb = level.getBlockState(np);
        if (nb.is(this)) return Edge.ASH;
        if (Block.isFaceFull(nb.getCollisionShape(level, np), d.getOpposite())) return Edge.WALL;
        BlockPos bp = np.below();
        if (!Block.isFaceFull(level.getBlockState(bp).getCollisionShape(level, bp), Direction.UP)) {
            BlockPos bb = bp.below();
            if (Block.isFaceFull(level.getBlockState(bb).getCollisionShape(level, bb), Direction.UP)
                    && level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) return Edge.DOWN;
        }
        return Edge.FLAT;
    }

    /** Recomputes the fringe sides and corners from what stands around pos. */
    public BlockState withNeighbours(BlockState st, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) st = st.setValue(side(d), edgeAt(level, pos, d));
        st = st.setValue(NW, corner(st, level, pos, NORTH, WEST, Direction.NORTH, Direction.WEST));
        st = st.setValue(NE, corner(st, level, pos, NORTH, EAST, Direction.NORTH, Direction.EAST));
        st = st.setValue(SE, corner(st, level, pos, SOUTH, EAST, Direction.SOUTH, Direction.EAST));
        return st.setValue(SW, corner(st, level, pos, SOUTH, WEST, Direction.SOUTH, Direction.WEST));
    }

    private boolean corner(BlockState st, BlockGetter level, BlockPos pos, EnumProperty<Edge> a, EnumProperty<Edge> b, Direction da, Direction db) {
        return st.getValue(a) == Edge.FLAT && st.getValue(b) == Edge.FLAT && !level.getBlockState(pos.relative(da).relative(db)).is(this);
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
        if (dir.getAxis().isHorizontal() || dir == Direction.DOWN) return withNeighbours(state, level, pos);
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
    public BlockState playerWillDestroy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.player.Player player) {
        if (level instanceof ServerLevel sl && !player.isCreative())
            com.pryuan.mcslime.ranch.IncineratorSpace.onAshMined(sl, pos, state.getValue(LAYERS));
        return super.playerWillDestroy(level, pos, state, player);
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
