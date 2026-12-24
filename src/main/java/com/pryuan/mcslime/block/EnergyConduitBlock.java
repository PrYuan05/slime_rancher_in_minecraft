package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Unmineable color-coded energy conduit running from the 5 Harmonizers into the Prisma Core sanctum.
 * A line of them is lit while the bell it starts at has been rung ({@link ConduitLines}).
 * 6×6 的管子，像柵欄一樣自動連到相鄰的導管、和諧鐘與 Prisma 核心主控台（六個方向）。
 */
public class EnergyConduitBlock extends Block {
    public static final BooleanProperty POWERED = BooleanProperty.create("powered");
    public static final Map<Direction, BooleanProperty> CONNECT = new EnumMap<>(Map.of(
            Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST,
            Direction.UP, BlockStateProperties.UP, Direction.DOWN, BlockStateProperties.DOWN));

    private static final VoxelShape CORE = Block.box(4, 4, 4, 12, 12, 12);
    private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Map.of(
            Direction.NORTH, Block.box(5, 5, 0, 11, 11, 4), Direction.SOUTH, Block.box(5, 5, 12, 11, 11, 16),
            Direction.WEST, Block.box(0, 5, 5, 4, 11, 11), Direction.EAST, Block.box(12, 5, 5, 16, 11, 11),
            Direction.UP, Block.box(5, 12, 5, 11, 16, 11), Direction.DOWN, Block.box(5, 0, 5, 11, 4, 11)));
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public EnergyConduitBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> s.getValue(POWERED) ? 13 : 2));
        BlockState def = stateDefinition.any().setValue(POWERED, false);
        for (BooleanProperty p : CONNECT.values()) def = def.setValue(p, false);
        registerDefaultState(def);
        for (BlockState s : stateDefinition.getPossibleStates()) {
            VoxelShape shape = CORE;
            for (var e : CONNECT.entrySet()) {
                if (s.getValue(e.getValue())) shape = Shapes.or(shape, ARM.get(e.getKey()));
            }
            shapes.put(s, shape.optimize());
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
        CONNECT.values().forEach(builder::add);
    }

    /** 會接上的方塊：導管本身、和諧鐘、Prisma 核心主控台。 */
    public static boolean connectsTo(BlockState other) {
        Block b = other.getBlock();
        return b instanceof EnergyConduitBlock || b instanceof HarmonizerBlock || b instanceof PrismaCoreConsoleBlock;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState();
        for (var e : CONNECT.entrySet()) {
            BlockState n = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(e.getKey()));
            state = state.setValue(e.getValue(), connectsTo(n));
        }
        return state;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this) && level instanceof ServerLevel sl) ConduitLines.refreshConduit(sl, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        ConduitLines.refreshConduit(level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return state.setValue(CONNECT.get(dir), connectsTo(neighbor));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return shapes.getOrDefault(state, CORE);
    }
}
