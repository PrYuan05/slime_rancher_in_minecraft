package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A Tarr growth of the Prisma Core's last battle ({@code CoreFight}): 3 x 2 x 3 blocks, of which {@link #SIZE} says how much it fills by now.
 * {@link #PART} counts x, then z, then up; {@link #MAIN}, in the middle at the bottom, is where it stands and where it is drawn whole (client/render/CoreFightRenderer).
 * {@link #RED} for a moment when water hits it.
 */
public class CoreTarrGrowthBlock extends Block implements EntityBlock {
    public static final int WIDE = 3, HIGH = 2, MAIN = 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, WIDE * WIDE * HIGH - 1);
    public static final BooleanProperty RED = BooleanProperty.create("red");
    public static final int GROWN = 2;
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, GROWN);

    /** Width and height by size; the balls on its head and the oil at its feet are in nobody's way. */
    private static final double[][] BODY = {{1.15D, 0.8D}, {1.9D, 1.3D}, {2.7D, 1.85D}};
    private static final VoxelShape[][] SHAPES = new VoxelShape[GROWN + 1][WIDE * WIDE * HIGH];

    static {
        for (int size = 0; size <= GROWN; size++) for (int part = 0; part < SHAPES[size].length; part++)
            SHAPES[size][part] = Shapes.join(Shapes.create(body(size).move(1 - part % WIDE, -(part / (WIDE * WIDE)), 1 - part / WIDE % WIDE)), Shapes.block(), BooleanOp.AND);
    }

    public CoreTarrGrowthBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, MAIN).setValue(RED, false).setValue(SIZE, GROWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, RED, SIZE);
    }

    /** What is in the way of a growth of this size, seen from the corner of its main block. */
    public static AABB body(int size) {
        double half = BODY[size][0] / 2;
        return new AABB(0.5D - half, 0, 0.5D - half, 0.5D + half, BODY[size][1], 0.5D + half);
    }

    /** All its blocks, with the main one at this spot. */
    public Map<BlockPos, BlockState> cells(BlockPos main, int size, boolean red) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        BlockState st = defaultBlockState().setValue(SIZE, size).setValue(RED, red);
        for (int part = 0; part < WIDE * WIDE * HIGH; part++)
            out.put(main.offset(part % WIDE - 1, part / (WIDE * WIDE), part / WIDE % WIDE - 1), st.setValue(PART, part));
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SIZE)][state.getValue(PART)];
    }

    /** What is drawn whole, the renderer draws from the main block. */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(PART) == MAIN ? new CoreFightPropBlockEntity(pos, state) : null; }
}
