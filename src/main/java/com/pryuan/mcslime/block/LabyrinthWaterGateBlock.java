package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * The anchor of a Grey Labyrinth water gate, drawn whole by {@code LabyrinthWaterGateRenderer}; the block itself shows
 * nothing. FACING is the way the gate's face looks (its back on the wall behind the anchor).
 * <ul>
 *   <li>{@code labyrinth_water_gate} (SR2 labyWater_gate01): the rectangular carved brass and teal glass gate, about
 *       11.6 x 16.5 blocks, the anchor at the middle of its foot. Its two pieces part along their arc: the upper
 *       rises, the lower sinks (SR2 has a floor recess for it), then they close again, slowly.
 *       {@link #FLIP} turns it upside down (SR2's Main_B has one so). It stands in a passage (the user chose SR2's
 *       way: 「照 SR2 放在真正的通道上」): the invisible wall in its face follows its pieces, so you walk through
 *       where they have parted ({@link LabyrinthWaterGateBlockEntity#serverTick}).</li>
 *   <li>{@code labyrinth_water_disc} (ours, not in SR2): a round carved brass and glass gate 15 blocks across, the
 *       anchor at its centre, turning once in 40 s.</li>
 * </ul>
 */
public class LabyrinthWaterGateBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FLIP = BooleanProperty.create("flip");

    /**
     * The rectangular gate's cycle in ticks: shut {@link #SHUT} (14 s), parting {@link #MOVE} (10 s), open
     * {@link #OPEN} (24 s), closing 10 s. Shut for less time than open, so a way it stands in is never held long; the
     * way through opens as the pieces part (LabyrinthWaterGateBlockEntity), well before they stop.
     */
    public static final int SHUT = 280, MOVE = 200, OPEN = 480, CYCLE = SHUT + MOVE + OPEN + MOVE;

    /** Where in its cycle the gate at {@code pos} starts: each gate its own. */
    public static long phase(BlockPos pos) {
        return Math.floorMod(pos.asLong() * 2654435761L, (long) CYCLE);
    }

    /** How far open the rectangular gate is (0 shut, 1 open) at tick {@code t} of its cycle, eased. */
    public static float openness(float t) {
        float f;
        if (t < SHUT) f = 0;
        else if (t < SHUT + MOVE) f = (t - SHUT) / (float) MOVE;
        else if (t < SHUT + MOVE + OPEN) f = 1;
        else f = 1 - (t - SHUT - MOVE - OPEN) / (float) MOVE;
        return Math.max(0.0F, Math.min(1.0F, f * f * (3 - 2 * f)));
    }

    /** How far open the gate at {@code pos} is at game time {@code now}. */
    public static float openness(BlockPos pos, long now) {
        return openness((now + phase(pos)) % CYCLE);
    }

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
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || disc) return null;
        return type == McSlimeBlockEntities.LABYRINTH_WATER_GATE.get()
                ? (l, p, st, be) -> LabyrinthWaterGateBlockEntity.serverTick((ServerLevel) l, p, st, (LabyrinthWaterGateBlockEntity) be)
                : null;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthWaterGateBlockEntity(pos, state);
    }
}
