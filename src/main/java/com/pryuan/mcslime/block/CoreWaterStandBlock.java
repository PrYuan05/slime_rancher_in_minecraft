package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A round stand of 3 x 3 blocks with a ball of water over it, in the Prisma Core hall: the Vacpack fills its tank there as from a water source
 * ({@code VacpackItem}). It is low enough to walk onto, and the ball is in nobody's way. {@link #PART} counts x, then z; {@link #MAIN} is the middle.
 */
public class CoreWaterStandBlock extends Block implements EntityBlock {
    public static final int WIDE = 3, MAIN = 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, WIDE * WIDE - 1);
    private static final VoxelShape SEAT = Block.box(0, 0, 0, 16, 8, 16);
    /** The middle of the ball over the bottom of the stand, and how near to it one has to aim. */
    private static final double BALL = 1.9D, BALL_REACH = 0.5D;

    public CoreWaterStandBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, MAIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    /** All its blocks, with the main one at this spot. */
    public Map<BlockPos, BlockState> cells(BlockPos main) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < WIDE * WIDE; part++) out.put(main.offset(part % WIDE - 1, 0, part / WIDE - 1), defaultBlockState().setValue(PART, part));
        return out;
    }

    /** Whether someone who looks from here to there looks at a stand's ball of water, which is over the stand's own blocks. */
    public static boolean ballBetween(BlockGetter level, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(way.length() / 0.25D));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = from.add(way.scale(i / (double) steps));
            for (int down = 1; down <= 2; down++) {
                BlockPos under = BlockPos.containing(p).below(down);
                BlockState st = level.getBlockState(under);
                if (st.getBlock() instanceof CoreWaterStandBlock && st.getValue(PART) == MAIN && p.distanceTo(Vec3.atBottomCenterOf(under).add(0, BALL, 0)) <= BALL_REACH) return true;
            }
        }
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SEAT; }

    /** Its ball of water is drawn from the main block (client/render/CoreFightRenderer). */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(PART) == MAIN ? new CoreFightPropBlockEntity(pos, state) : null; }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockPos to = new BlockPos(state.getValue(PART) % WIDE - 1, 0, state.getValue(PART) / WIDE - 1).rotate(rotation);
        return state.setValue(PART, to.getX() + 1 + WIDE * (to.getZ() + 1));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        int x = state.getValue(PART) % WIDE, z = state.getValue(PART) / WIDE;
        return switch (mirror) {
            case NONE -> state;
            case LEFT_RIGHT -> state.setValue(PART, x + WIDE * (2 - z));
            case FRONT_BACK -> state.setValue(PART, 2 - x + WIDE * z);
        };
    }
}
