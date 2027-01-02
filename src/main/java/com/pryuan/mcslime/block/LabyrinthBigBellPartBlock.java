package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of a {@link LabyrinthBigBellBlock} other than its main one: solid where the bell is, and nothing to see, as the bell's renderer
 * draws it whole. {@link #X}, {@link #Y} and {@link #Z} say which, from the bell's low north-west corner. Taken away, it takes the bell along.
 */
public class LabyrinthBigBellPartBlock extends Block {
    public static final IntegerProperty X = IntegerProperty.create("x", 0, LabyrinthBigBellBlock.WIDE - 1);
    public static final IntegerProperty Y = IntegerProperty.create("y", 0, LabyrinthBigBellBlock.HIGH - 1);
    public static final IntegerProperty Z = IntegerProperty.create("z", 0, LabyrinthBigBellBlock.WIDE - 1);
    private static final net.minecraft.world.level.block.state.properties.BooleanProperty WATERLOGGED = LabyrinthBigBellBlock.WATERLOGGED;

    public LabyrinthBigBellPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(X, 0).setValue(Y, 0).setValue(Z, 0).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X, Y, Z, WATERLOGGED);
    }

    @Override
    protected net.minecraft.world.level.material.FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? net.minecraft.world.level.material.Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    static BlockState at(int x, int y, int z) {
        return McSlimeBlocks.LABYRINTH_BIG_BELL_PART.get().defaultBlockState().setValue(X, x).setValue(Y, y).setValue(Z, z);
    }

    static BlockPos mainOf(BlockState state, BlockPos pos) {
        return pos.offset(1 - state.getValue(X), -state.getValue(Y), 1 - state.getValue(Z));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockPos to = new BlockPos(state.getValue(X) - 1, 0, state.getValue(Z) - 1).rotate(rotation);
        return state.setValue(X, to.getX() + 1).setValue(Z, to.getZ() + 1);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case NONE -> state;
            case LEFT_RIGHT -> state.setValue(Z, 2 - state.getValue(Z));
            case FRONT_BACK -> state.setValue(X, 2 - state.getValue(X));
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LabyrinthBigBellBlock.shape(state.getValue(X), state.getValue(Y), state.getValue(Z));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos main = LabyrinthBigBellBlock.mainAt(level, pos);
        return main == null ? InteractionResult.PASS : LabyrinthBigBellBlock.use(level, main, player);
    }

    /** Only the cell over the main block is ever scheduled, for the bell's second tone. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos main = LabyrinthBigBellBlock.mainAt(level, pos);
        if (main != null) LabyrinthBigBellBlock.secondTone(level, main);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        BlockPos main = mainOf(state, pos);
        if (level.getBlockState(main).getBlock() instanceof LabyrinthBigBellBlock) level.removeBlock(main, false);
    }

    /** Picked, it is the bell; the part itself has no item. */
    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        BlockPos main = LabyrinthBigBellBlock.mainAt(level, pos);
        return main != null ? level.getBlockState(main).getCloneItemStack(level, main, includeData) : ItemStack.EMPTY;
    }
}
