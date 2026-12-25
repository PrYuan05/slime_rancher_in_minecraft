package com.pryuan.mcslime.block;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of the great ring lying round an overworld story portal, as in SR2 (user 2026-12-25: 「就像那些傳送去各生態域的
 * 傳送門要長怎麼樣」「最好是比例也像一下」). The cell knows how far it is from the ring's middle, so a structure turned round
 * or mirrored still puts a whole ring together; {@link PortalRingShape} says what is in it. Looks only: the 3 x 3
 * {@link StoryPortalBlock} in the middle does the travelling.
 */
public class PortalRingBlock extends Block {
    private static final int MIDDLE = PortalRingShape.REACH, SIDE = 2 * MIDDLE + 1;
    /** Blocks from the ring's western and northern edge; {@link PortalRingShape#REACH} is the middle. */
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2 * MIDDLE), Z = IntegerProperty.create("z", 0, 2 * MIDDLE);
    /** The three-quarter ring under the Saber Gordo. */
    public static final BooleanProperty SMALL = BooleanProperty.create("small");
    private static final VoxelShape[] SHAPES = new VoxelShape[2 * SIDE * SIDE];

    public PortalRingBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(X, 0).setValue(Z, MIDDLE).setValue(SMALL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X, Z, SMALL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean small = state.getValue(SMALL);
        int x = state.getValue(X), z = state.getValue(Z), at = ((small ? SIDE : 0) + z) * SIDE + x;
        VoxelShape known = SHAPES[at];
        return known != null ? known : (SHAPES[at] = shape(small, x - MIDDLE, z - MIDDLE));
    }

    /** Quarter by quarter as high as the stone or bronze there; nothing where a stone is missing. */
    private static VoxelShape shape(boolean small, int dx, int dz) {
        VoxelShape all = Shapes.empty();
        float[] before = new float[4];
        int from = 0;
        for (int k = 0; k <= 4; k++) {
            float[] row = new float[4];
            for (int i = 0; i < 4 && k < 4; i++) row[i] = PortalRingShape.high(small, dx, dz, i, k);
            if (k > 0 && (k == 4 || !Arrays.equals(row, before))) {
                for (int i = 0, n; i < 4; i = n) {
                    n = i + 1;
                    while (n < 4 && before[n] == before[i]) n++;
                    if (before[i] > 0) all = Shapes.or(all, Shapes.box(i / 4.0, 0, from / 4.0, n / 4.0, before[i], k / 4.0));
                }
                from = k;
            }
            before = row;
        }
        return all;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int x = state.getValue(X), z = state.getValue(Z), far = 2 * MIDDLE;
        return switch (rotation) {
            case NONE -> state;
            case CLOCKWISE_90 -> state.setValue(X, far - z).setValue(Z, x);
            case CLOCKWISE_180 -> state.setValue(X, far - x).setValue(Z, far - z);
            case COUNTERCLOCKWISE_90 -> state.setValue(X, z).setValue(Z, far - x);
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case NONE -> state;
            case LEFT_RIGHT -> state.setValue(Z, 2 * MIDDLE - state.getValue(Z));
            case FRONT_BACK -> state.setValue(X, 2 * MIDDLE - state.getValue(X));
        };
    }

    /** How big the ring round the 3 x 3 pad with its middle at {@code pad} is: 1, 0.75 for the small one, 0 for a pad without one. */
    public static float around(BlockGetter level, BlockPos pad) {
        BlockState s = level.getBlockState(pad.offset(4, 1, 0));   // a cell of the bronze in either size
        return !(s.getBlock() instanceof PortalRingBlock) ? 0 : s.getValue(SMALL) ? 0.75F : 1;
    }
}
