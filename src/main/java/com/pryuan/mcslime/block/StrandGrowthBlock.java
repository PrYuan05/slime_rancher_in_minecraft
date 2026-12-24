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
 * 星光海岸迷宮入口長的東西（SR2 zoneStrandLabyrinthGate 的 70%）：鐘形大菇叢、平頂大菇、傘樹的樹幹、垂下來的粗根。每一種都是一個多格方塊，
 * {@link #PART} 是 {@link StrandGatePartsData} 裡的第幾格；較小的多出來的編號用最後一格的模型。菇柄、菇傘和樹幹擋人，枝條和根可以穿過去。
 * 拆掉一格整株消失。模型由 {@code docs/art_spec_v7/strand_gate/build_gate_parts.py} 產生。
 */
public class StrandGrowthBlock extends Block {
    /** 哪一種：它的各格、哪幾格擋人。 */
    public enum Kind {
        BELL(StrandGatePartsData.BELL), SHELF(StrandGatePartsData.SHELF), TREE(StrandGatePartsData.TREE), ROOTS(StrandGatePartsData.ROOTS);

        final int[][] cells;

        Kind(int[][] cells) {
            this.cells = cells;
        }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, most() - 1);
    private static final VoxelShape STEM = Block.box(3, 0, 3, 13, 16, 13), CAP = Block.box(0, 3, 0, 16, 15, 16), TWIG = Block.box(4, 4, 4, 12, 12, 12);
    private final Kind kind;

    public StrandGrowthBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    private static int most() {
        int most = 0;
        for (Kind k : Kind.values()) most = Math.max(most, k.cells.length);
        return most;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    /** 從第一格到第幾格。 */
    private BlockPos offset(int part, Direction facing) {
        int[] c = kind.cells[Math.min(part, kind.cells.length - 1)];
        return new BlockPos(c[0], c[1], c[2]).rotate(switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        });
    }

    /** 整株的每一格，第一格在 {@code root}。 */
    public Map<BlockPos, BlockState> cells(BlockPos root, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int i = 0; i < kind.cells.length; i++) out.put(root.offset(offset(i, facing)), defaultBlockState().setValue(FACING, facing).setValue(PART, i));
        return out;
    }

    private BlockPos root(BlockState state, BlockPos pos) {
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

    private VoxelShape shape(BlockState state, VoxelShape rest) {
        int[] c = kind.cells[Math.min(state.getValue(PART), kind.cells.length - 1)];
        return switch (kind) {
            case SHELF -> c[1] == 2 ? CAP : STEM;
            case BELL -> STEM;
            case TREE -> c[0] == 0 && c[2] == 0 ? STEM : rest;
            case ROOTS -> rest;
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state, TWIG);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state, Shapes.empty());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    /** 左右不對稱，鏡射時只轉方向；結構都照原樣放，不會用到。 */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
