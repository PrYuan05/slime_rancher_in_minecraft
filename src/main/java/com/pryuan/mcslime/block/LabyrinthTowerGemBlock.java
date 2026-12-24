package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;
import java.util.Map;

/**
 * One of the three glass balls over the {@link LabyrinthTowerGemDoorBlock}, in its brass mount on the wall: dull until the statue of its
 * slime is fed. The door lights them, each from its own place ({@link Kind}); the model reaches out of the block.
 */
public class LabyrinthTowerGemBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** Which statue it stands for, where it hangs, and the ball's middle in its block, in px (docs/art_spec_v7/labyrinth/build_gem_doors.py). */
    public enum Kind {
        TWIN(-3, 3, 10, 0, 11), SLOOMBER(0, 4, 8, 8, 16), SHADOW(3, 3, 6, 0, 11);

        /** Blocks right of the door's middle as one sees it from the front, and over it; it hangs one block before the door's front. */
        final int right, up;
        private final int x, y, deep;

        Kind(int right, int up, int x, int y, int deep) {
            this.right = right;
            this.up = up;
            this.x = x;
            this.y = y;
            this.deep = deep;
        }

        /** The statue's PartId, and the end of the block's name. */
        public String part() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Where it hangs over a door whose front's middle is {@code middle}. */
        public BlockPos at(BlockPos middle, Direction facing) {
            return middle.relative(facing.getCounterClockWise(), right).above(up).relative(facing);
        }
    }

    public final Kind kind;
    private final Map<Direction, VoxelShape> shapes;

    public LabyrinthTowerGemBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        int x = 16 - kind.x;                                              // of one that faces north: seen from the front, x runs to the left
        shapes = Shapes.rotateHorizontal(Block.box(Math.max(0, x - 12), Math.max(0, kind.y - 12), 16 - kind.deep, Math.min(16, x + 12), Math.min(16, kind.y + 12), 16));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /** On the wall that is clicked, else with its face to the player. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction side = context.getClickedFace();
        return defaultBlockState().setValue(FACING, side.getAxis().isHorizontal() ? side : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }
}
