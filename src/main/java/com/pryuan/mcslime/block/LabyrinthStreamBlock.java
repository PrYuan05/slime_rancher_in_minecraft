package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/**
 * 水工廠細細往下流的沙或水（SR2 {@code Sand Stream}、{@code Waterfall_Thin_Long}）：一片微彎的薄片，寬約 1.3 格（{@link #THIN} 是 0.7 格），一格接一格往下疊。
 * 只是外觀：沒有碰撞，不會流開，也不會變成真的沙或水。模型和貼圖由 {@code scripts/sr2/ww_stream.py} 產生。
 */
public class LabyrinthStreamBlock extends Block {
    public enum Part implements StringRepresentable {
        /** 中間。 */
        FALL,
        /** 最下面：薄片再往下伸，沙 14 px（落在半格高的台階上），水 2 px（碰到水面）。 */
        FOOT,
        /** 從天花板的裂縫出來：薄片再往上伸 14 px，蓋住圓拱下面的空隙。 */
        CRACK,
        /** 從後面約 1.3 格的管口彎出來。 */
        LIP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final BooleanProperty THIN = BooleanProperty.create("thin");
    private static final VoxelShape ALONG_X = box(0, 0, 5, 16, 16, 11), ALONG_Z = box(5, 0, 0, 11, 16, 16);

    private final boolean water;

    public LabyrinthStreamBlock(Properties properties, boolean water) {
        super(properties);
        this.water = water;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, Part.FALL).setValue(THIN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, THIN);
    }

    /** 手放：接在同一種下面就是中間；點牆面是從管口彎出來；上面頂著方塊是從裂縫出來。蹲著放是細的。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos above = context.getClickedPos().above();
        BlockState over = context.getLevel().getBlockState(above);
        if (over.is(this)) return over.setValue(PART, Part.FOOT);
        BlockState mine = defaultBlockState().setValue(THIN, context.isSecondaryUseActive());
        if (face.getAxis().isHorizontal()) return mine.setValue(FACING, face).setValue(PART, Part.LIP);
        return mine.setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(PART, over.isFaceSturdy(context.getLevel(), above, Direction.DOWN) ? Part.CRACK : Part.FALL);
    }

    /** 手放時下面又接了一格，就不是最下面了。結構檔放的時候最下面本來就沒有同一種，不會變。 */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        return direction == Direction.DOWN && neighbor.is(this) && state.getValue(PART) == Part.FOOT ? state.setValue(PART, Part.FALL)
                : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
    }

    /** 最下面一格：揚起的沙，或濺起的水。 */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos.below()).is(this)) return;
        ParticleOptions what = water ? ParticleTypes.SPLASH : new BlockParticleOption(ParticleTypes.BLOCK, com.pryuan.mcslime.registry.McSlimeBlocks.SR2_SAND.get().defaultBlockState());
        double wide = state.getValue(THIN) ? .7 : 1.3;
        for (int i = 0; i < 3; i++)
            level.addParticle(what, pos.getX() + .5 + (random.nextDouble() - .5) * wide, pos.getY() + .1, pos.getZ() + .5 + (random.nextDouble() - .5) * wide, 0, .1, 0);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
