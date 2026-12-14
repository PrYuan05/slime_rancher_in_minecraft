package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import org.jspecify.annotations.Nullable;

/**
 * The prism curtain that fills a Grey Labyrinth entry portal (SR2 footage 9:10:07 to 9:10:13, the iridescent teal
 * panel with magenta and lime swirls inside the stepped portal frame). One thin, always-lit, see-through sheet per cell
 * of the opening; {@link #AXIS} is the axis the sheet spans, like a nether portal's. The texture is one picture over an
 * 8 x 8 block patch of the plane, and {@link #COL} / {@link #ROW} pick the cell's tile of it, with exactly the meaning
 * they have on {@link RainbowArchVeilBlock} (so a gateway can swap a veil cell for a curtain cell keeping its state);
 * left at 0 every cell shows the same tile, which still reads as the curtain. It is scenery: nothing collides
 * with it (the story portal pads under it do the travelling), it drops nothing and only creative players can break it.
 * <p>
 * In a gateway it lights only once the beam opens its gate (user, as SR2 9:09:58 to 9:10:07: first the beam reaches
 * the receiver, then the curtain shows): {@link #LIT} is kept by the veil's {@link RainbowArchVeilBlockEntity} from
 * the gate's flag, the same flag the 3 x 3 pad under it waits for. Unlit, the opening shows nothing; {@link #SIDE}
 * (the opening's outer columns) is a thin wall either way, as on the veil. One placed by hand has no gate: it is lit
 * and stays lit.
 */
public class LabyrinthPrismCurtainBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** The cell's tile column: floorMod(-x, 8) on an X sheet, floorMod(-z, 8) on a Z sheet (as the veil's). */
    public static final IntegerProperty COL = RainbowArchVeilBlock.COL;
    /** The cell's tile row: floorMod(height above the opening's foot - 1, 8) (as the veil's). */
    public static final IntegerProperty ROW = RainbowArchVeilBlock.ROW;
    /** Shown and glowing: its gate is open (the veil's property, so the veil's block entity keeps it). */
    public static final BooleanProperty LIT = RainbowArchVeilBlock.LIT;
    /** A side cell of the opening: a thin wall, so only the pads let you through (the veil's property). */
    public static final BooleanProperty SIDE = RainbowArchVeilBlock.SIDE;
    private static final VoxelShape ALONG_X = Block.box(0, 0, 7, 16, 16, 9);
    private static final VoxelShape ALONG_Z = Block.box(7, 0, 0, 9, 16, 16);

    public LabyrinthPrismCurtainBlock(BlockBehaviour.Properties properties) {
        super(properties.lightLevel(s -> s.getValue(LIT) ? 15 : 0));   // dark while its gate is shut
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(COL, 0).setValue(ROW, 0)
                .setValue(LIT, false).setValue(SIDE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, COL, ROW, LIT, SIDE);
    }

    /**
     * Placed by hand, the sheet faces the player (looking north or south it spans x, east or west it spans z) and
     * takes its tile from its position, so hand-built curtains also show the whole picture (height counted from y 1).
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos p = ctx.getClickedPos();
        boolean alongX = ctx.getHorizontalDirection().getAxis() == Direction.Axis.Z;
        return defaultBlockState().setValue(LIT, true).setValue(AXIS, alongX ? Direction.Axis.X : Direction.Axis.Z)
                .setValue(COL, Math.floorMod(-(alongX ? p.getX() : p.getZ()), 8))
                .setValue(ROW, Math.floorMod(p.getY() - 1, 8));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(LIT)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(SIDE)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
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
        if (!state.getValue(LIT) || random.nextFloat() > 0.08F) return;
        boolean alongX = state.getValue(AXIS) == Direction.Axis.X;
        double side = 0.5 + (random.nextBoolean() ? 1 : -1) * (0.15 + 0.2 * random.nextDouble()), across = random.nextDouble();
        level.addParticle(ParticleTypes.END_ROD, pos.getX() + (alongX ? across : side), pos.getY() + random.nextDouble(),
                pos.getZ() + (alongX ? side : across), 0, 0.01, 0);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RainbowArchVeilBlockEntity(pos, state);
    }

    /** Only a gateway's cell (one with a gate) follows a flag: a hand-placed curtain keeps its light. */
    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.RAINBOW_ARCH_VEIL.get()
                ? (l, p, s, be) -> {
                    RainbowArchVeilBlockEntity veil = (RainbowArchVeilBlockEntity) be;
                    if (!veil.getGateId().isEmpty()) RainbowArchVeilBlockEntity.serverTick((ServerLevel) l, p, s, veil);
                }
                : null;
    }
}
