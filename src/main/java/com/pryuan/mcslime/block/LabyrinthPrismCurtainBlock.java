package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The prism curtain that fills a Grey Labyrinth entry portal (SR2 footage 9:10:07 to 9:10:13, the iridescent teal
 * panel with magenta and lime swirls inside the stepped portal frame). One thin, always-lit, see-through sheet per cell
 * of the opening; {@link #AXIS} is the axis the sheet spans, like a nether portal's. The texture is one picture over an
 * 8 x 8 block patch of the plane, and {@link #COL} / {@link #ROW} pick the cell's tile of it, with exactly the meaning
 * they have on {@link RainbowArchVeilBlock} (so a gateway can swap a veil cell for a curtain cell keeping its state);
 * left at 0 every cell shows the same tile, which still reads as the curtain. It is scenery: nothing collides
 * with it (the story portal pads under it do the travelling), it drops nothing and only creative players can break it.
 */
public class LabyrinthPrismCurtainBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** The cell's tile column: floorMod(-x, 8) on an X sheet, floorMod(-z, 8) on a Z sheet (as the veil's). */
    public static final IntegerProperty COL = RainbowArchVeilBlock.COL;
    /** The cell's tile row: floorMod(height above the opening's foot - 1, 8) (as the veil's). */
    public static final IntegerProperty ROW = RainbowArchVeilBlock.ROW;
    private static final VoxelShape ALONG_X = Block.box(0, 0, 7, 16, 16, 9);
    private static final VoxelShape ALONG_Z = Block.box(7, 0, 0, 9, 16, 16);

    public LabyrinthPrismCurtainBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(COL, 0).setValue(ROW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, COL, ROW);
    }

    /**
     * Placed by hand, the sheet faces the player (looking north or south it spans x, east or west it spans z) and
     * takes its tile from its position, so hand-built curtains also show the whole picture (height counted from y 1).
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos p = ctx.getClickedPos();
        boolean alongX = ctx.getHorizontalDirection().getAxis() == Direction.Axis.Z;
        return defaultBlockState().setValue(AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z)
                .setValue(COL, Math.floorMod(-(alongX ? p.getX() : p.getZ()), 8))
                .setValue(ROW, Math.floorMod(p.getY() - 1, 8));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    /**
     * A quarter turn (a jigsaw-placed gateway template) swaps the axis, as for the nether portal; where the turn runs
     * the cells backward along the world axis the tile columns run back too, so the picture stays whole (as the veil).
     */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        if (RainbowArchVeilBlock.flipsColumns(state.getValue(AXIS) == Direction.Axis.X, rotation)) {
            state = state.setValue(COL, 7 - state.getValue(COL));
        }
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS,
                    state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return RainbowArchVeilBlock.flipsColumns(state.getValue(AXIS) == Direction.Axis.X, mirror)
                ? state.setValue(COL, 7 - state.getValue(COL)) : state;
    }

    /** Two neighbouring sheets in the same plane hide the face between them (none is drawn there anyway). */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction dir) {
        return adjacent.is(this) && adjacent.getValue(AXIS) == state.getValue(AXIS) || super.skipRendering(state, adjacent, dir);
    }

    /** A slow shimmer: now and then a pale mote drifts off either face of the sheet (client only). */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() > 0.08F) return;
        boolean alongX = state.getValue(AXIS) == Direction.Axis.X;
        double side = 0.5 + (random.nextBoolean() ? 1 : -1) * (0.15 + 0.2 * random.nextDouble()), across = random.nextDouble();
        level.addParticle(ParticleTypes.END_ROD, pos.getX() + (alongX ? across : side), pos.getY() + random.nextDouble(),
                pos.getZ() + (alongX ? side : across), 0, 0.01, 0);
    }
}
