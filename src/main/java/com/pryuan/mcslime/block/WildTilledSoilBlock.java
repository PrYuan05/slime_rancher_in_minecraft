package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Set;

/**
 * 野生耕地：野生菜田下面的鬆土（SR2 patchCarrot01 那種一條條平行的土壟）。不是原版耕地：沒有濕度、不會乾掉，
 * 踩、跳上去都不會變回泥土（不覆寫 fallOn 的踩壞，也沒有 randomTick）。在 {@code minecraft:dirt} 標籤裡，作物、花草都長得了。
 *
 * <p>{@link #AXIS} 是土壟的方向；{@link #NORTH} 等四個屬性是「這一邊是田的外緣」（隔壁不是耕地），模型在外緣加一圈
 * 1 px 高的土唇。田的外形不規則（2026-12-19 起，見 {@code FieldShape}）：內角兩邊的土唇只在角上點接觸；外角由順時針那一邊的
 * 土唇占角，另一邊用短一格的 {@code wild_tilled_soil_lip_short}，兩條土唇不重疊。世界生成不會觸發鄰格更新，要用
 * {@link #layField} 一次算好外緣。
 */
public class WildTilledSoilBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    public WildTilledSoilBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X)
                .setValue(NORTH, true).setValue(EAST, true).setValue(SOUTH, true).setValue(WEST, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, NORTH, EAST, SOUTH, WEST);
    }

    public static BooleanProperty edge(Direction d) {
        return switch (d) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            default -> WEST;
        };
    }

    private BlockState withEdges(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL)
            state = state.setValue(edge(d), !level.getBlockState(pos.relative(d)).is(this));
        return state;
    }

    /** 放下時土壟順著玩家看的方向。 */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return withEdges(defaultBlockState().setValue(AXIS, ctx.getHorizontalDirection().getAxis()), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (dir.getAxis().isHorizontal()) state = state.setValue(edge(dir), !neighbourState.is(this));
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
    }

    /**
     * 世界生成：把 {@code ground} 裡的每一格換成耕地，土壟沿 {@code axis}，外緣算好（隔壁不在這塊田裡就是外緣）。
     * 只放方塊、不更新鄰格（flag 2）。
     */
    public void layField(LevelAccessor level, Collection<BlockPos> ground, Direction.Axis axis) {
        Set<BlockPos> field = Set.copyOf(ground);
        for (BlockPos p : field) {
            BlockState st = defaultBlockState().setValue(AXIS, axis);
            for (Direction d : Direction.Plane.HORIZONTAL)
                st = st.setValue(edge(d), !field.contains(p.relative(d)));
            level.setBlock(p, st, Block.UPDATE_CLIENTS);
        }
    }
}
