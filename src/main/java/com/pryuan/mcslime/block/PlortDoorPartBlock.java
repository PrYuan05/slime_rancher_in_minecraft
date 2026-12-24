package com.pryuan.mcslime.block;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of a big {@link PlortDoorBlock} slab other than the controller. The controller's renderer draws the slab; round a
 * round door's hole the cell shows the wall, as the stone beside it looks ({@link GemDoorWall}). It is solid until the door's stone is down, then only as solid as the round hole's frame in it. The
 * controller places, opens and clears these cells; on their own they do nothing and drop nothing.
 */
public class PlortDoorPartBlock extends Block {
    public static final BooleanProperty OPEN = PlortDoorBlock.OPEN;
    public static final EnumProperty<Direction.Axis> AXIS = PlortDoorBlock.AXIS;
    /** Which cell of a round door it is ({@link GemDoorMove#number}); 0: of none, or of a gate that leaves nothing. */
    public static final IntegerProperty FRAME = IntegerProperty.create("frame", 0, 34);
    /** What stays solid of each when the door is open, along x and along z. */
    private static final VoxelShape[][] LEFT = new VoxelShape[2][35];

    static {
        for (int n = 0; n < 35; n++) {
            LEFT[0][n] = LEFT[1][n] = Shapes.empty();
            if (n == 0) continue;
            int[] cell = GemDoorMove.cell(n);
            for (double[] b : GemDoorMove.frame(cell[0], cell[1], cell[2])) {
                LEFT[0][n] = Shapes.or(LEFT[0][n], Block.box(b[0], b[1], 0, b[2], b[3], 16));
                LEFT[1][n] = Shapes.or(LEFT[1][n], Block.box(0, b[1], b[0], 16, b[3], b[2]));
            }
        }
    }

    public PlortDoorPartBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.DEEPSLATE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.DEEPSLATE_BRICKS)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE));
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(AXIS, Direction.Axis.X).setValue(FRAME, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, AXIS, FRAME);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FRAME) == 0 ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    private static VoxelShape solid(BlockState state) {
        return state.getValue(OPEN) ? LEFT[state.getValue(AXIS) == Direction.Axis.X ? 0 : 1][state.getValue(FRAME)] : Shapes.block();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return solid(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return solid(state);
    }
}
