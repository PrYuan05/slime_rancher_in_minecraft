package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 沒有葉子的焦黑枯樹（SR2 {@code magmaTree02} 的 70%），約 5 格寬、11 格高，整棵是一個多格方塊：{@link #PART} 是
 * {@link EmberGatePartsData#TREE} 裡的第幾格。只有樹幹擋人，枝條可以穿過去。拆掉一格整棵消失。
 * 模型由 {@code docs/art_spec_v7/ember_gate/build_gate_parts.py} 產生。
 */
public class EmberDeadTreeBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, EmberGatePartsData.TREE.length - 1);
    private static final VoxelShape TRUNK = Block.box(4, 0, 4, 12, 16, 12), TWIG = Block.box(4, 4, 4, 12, 12, 12);

    public EmberDeadTreeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** 從樹根到第幾格。 */
    public static BlockPos offset(int part, Direction facing) {
        int[] c = EmberGatePartsData.TREE[part];
        return new BlockPos(c[0], c[1], c[2]).rotate(switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        });
    }

    /** 整棵樹的每一格，樹根在 {@code root}。 */
    public Map<BlockPos, BlockState> cells(BlockPos root, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int i = 0; i < EmberGatePartsData.TREE.length; i++) out.put(root.offset(offset(i, facing)), defaultBlockState().setValue(FACING, facing).setValue(PART, i));
        return out;
    }

    private static BlockPos root(BlockState state, BlockPos pos) {
        return pos.subtract(offset(state.getValue(PART), state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return HandPlacement.stateIfFits(context, cells(context.getClickedPos(), context.getHorizontalDirection()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(root(state, pos), state.getValue(FACING)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(root(state, pos), state.getValue(FACING)).forEach((p, whole) -> {
            if (level.getBlockState(p) == whole) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static boolean trunk(BlockState state) {
        int[] c = EmberGatePartsData.TREE[state.getValue(PART)];
        return c[0] == 0 && c[2] == 0;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return trunk(state) ? TRUNK : TWIG;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return trunk(state) ? TRUNK : Shapes.empty();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** 枯樹左右不對稱，鏡射時只轉方向；結構都照原樣放，不會用到。 */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
