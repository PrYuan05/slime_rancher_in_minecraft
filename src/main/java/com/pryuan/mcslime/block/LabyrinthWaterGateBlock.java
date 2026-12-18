package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The anchor of a Grey Labyrinth water gate, drawn whole by {@code LabyrinthWaterGateRenderer}; the block itself shows
 * nothing. FACING is the way the gate's face looks (its back on the wall behind the anchor).
 * <ul>
 *   <li>{@code labyrinth_water_gate} (SR2 labyWater_gate01): the rectangular carved brass and teal glass gate, about
 *       11.6 x 16.5 blocks, the anchor at the middle of its foot. Its two pieces part along their arc: the upper
 *       rises, the lower sinks (SR2 has a floor recess for it), then they close again, slowly.
 *       {@link #FLIP} turns it upside down (SR2's Main_B has one so).</li>
 *   <li>{@code labyrinth_water_disc} (ours, not in SR2): a round carved brass and glass gate 15 blocks across, the
 *       anchor at its centre, turning once in 40 s.</li>
 * </ul>
 */
public class LabyrinthWaterGateBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FLIP = BooleanProperty.create("flip");

    private final boolean disc;
    /** A thin plate on the back face, so the anchor can be aimed at; it has no collision. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 14, 16, 16, 16));

    public LabyrinthWaterGateBlock(BlockBehaviour.Properties properties, boolean disc) {
        super(properties);
        this.disc = disc;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FLIP, false));
    }

    /** True for the round gate (ours), false for SR2's rectangular one. */
    public boolean isDisc() { return disc; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FLIP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthWaterGateBlockEntity(pos, state);
    }
}
