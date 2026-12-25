package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The body of an overworld plort statue as big as SR2's (3.2 blocks wide, 2.8 high; user 2026-12-25), round its {@link PlortStatueBlock},
 * which draws all of it: 26 unseen cells, each as solid as the stone slime is there. A click on any of them is a click on the statue,
 * and a statue that has them takes plorts from all round them ({@link PlortStatueBlockEntity}). Labyrinth statues have none.
 */
public class PlortStatuePartBlock extends Block {
    /** The scale (PlortStatueBlockEntity's) at which the statue is as big as SR2's. */
    public static final float SCALE = 3.3F;
    /** How far the cells reach sideways from the statue's own, and up. */
    public static final int SIDE = 1, UP = 2;
    /** Which cell of the body it is: {@code dx + 1}, how far up, {@code dz + 1}. */
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2 * SIDE), Y = IntegerProperty.create("y", 0, UP), Z = IntegerProperty.create("z", 0, 2 * SIDE);
    /** The stone slime: a dome this wide, its widest this high over the floor, its top over that. */
    private static final double ROUND = 1.6, WIDEST = 0.9, DOME = 1.87;
    private static final VoxelShape[] SHAPES = new VoxelShape[27];

    public PlortStatuePartBlock(BlockBehaviour.Properties properties) {
        super(properties.mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).sound(SoundType.STONE).noOcclusion().noLootTable().pushReaction(PushReaction.IMMOVEABLE));
        registerDefaultState(stateDefinition.any().setValue(X, SIDE).setValue(Y, 1).setValue(Z, SIDE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X, Y, Z);
    }

    /** The statue whose body the cell at {@code pos} is; null when there is none any more. */
    public static @Nullable BlockPos statue(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos at = pos.offset(SIDE - state.getValue(X), -state.getValue(Y), SIDE - state.getValue(Z));
        return level.getBlockState(at).getBlock() instanceof PlortStatueBlock ? at : null;
    }

    /** Whether the statue at {@code statue} has a body of these cells. */
    public static boolean around(BlockGetter level, BlockPos statue) {
        BlockState over = level.getBlockState(statue.above());
        return over.getBlock() instanceof PlortStatuePartBlock && statue.equals(statue(level, statue.above(), over));
    }

    /** Takes a statue's cells away with it. */
    static void clear(Level level, BlockPos statue) {
        for (BlockPos p : BlockPos.betweenClosed(statue.offset(-SIDE, 0, -SIDE), statue.offset(SIDE, UP, SIDE))) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof PlortStatuePartBlock && p.offset(SIDE - s.getValue(X), -s.getValue(Y), SIDE - s.getValue(Z)).equals(statue))
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** How high the stone stands in quarter column ({@code i}, {@code k}) of the cell {@code dx}, {@code dy}, {@code dz} from the statue's, 0..1. */
    public static float high(int dx, int dy, int dz, int i, int k) {
        double d = Math.hypot(dx - 0.375 + 0.25 * i, dz - 0.375 + 0.25 * k) / ROUND;
        double top = d >= 1 ? 0 : WIDEST + DOME * Math.sqrt(1 - d * d) - dy;
        return (float) (Math.round(Math.clamp(top, 0, 1) * 16) / 16.0);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int x = state.getValue(X), y = state.getValue(Y), z = state.getValue(Z), at = (y * 3 + z) * 3 + x;
        if (SHAPES[at] == null) {
            VoxelShape all = Shapes.empty();
            for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) {
                float h = high(x - SIDE, y, z - SIDE, i, k);
                if (h > 0) all = Shapes.or(all, Shapes.box(i / 4.0, 0, k / 4.0, (i + 1) / 4.0, h, (k + 1) / 4.0));
            }
            SHAPES[at] = all.optimize();
        }
        return SHAPES[at];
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
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos at = statue(level, pos, state);
        return at == null ? InteractionResult.PASS : level.getBlockState(at).useItemOn(stack, level, player, hand, hit.withPosition(at));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos at = statue(level, pos, state);
        if (at != null && level instanceof net.minecraft.server.level.ServerLevel) {   // a creative builder's: the whole statue goes
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            clear(level, at);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int x = state.getValue(X), z = state.getValue(Z), far = 2 * SIDE;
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
            case LEFT_RIGHT -> state.setValue(Z, 2 * SIDE - state.getValue(Z));
            case FRONT_BACK -> state.setValue(X, 2 * SIDE - state.getValue(X));
        };
    }
}
