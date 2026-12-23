package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthLampData.Lamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SR2's labyrinth lamps for the sky buildings (labyLamp02 to 04, labyLampWall01 and 03, labyLampHanging01 and 02): crystals with a light
 * of their own, one to five blocks high. {@link #ROTATION} turns them by 22.5 degrees at a time, as it does a sign: 0 faces south.
 * Their part counts the blocks from the lowest. docs/art_spec_v7/labyrinth/build_sky_lamps.py writes the models, the block states and
 * {@link LabyrinthLampData}.
 *
 * <p>A lamp for a wall goes into the cells before it. A slanted wall is a flight of steps: there the lamp comes out of its cell's back
 * as far as the steps do, and the turned models' frames are deep enough to close them.
 */
public class LabyrinthLampBlock extends Block {
    public static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;

    /** Where a lamp goes when it is put down by hand: at a wall's foot, up on a wall, on a floor, under a ceiling. */
    private enum Spot { FOOT, WALL, FLOOR, CEILING }

    public enum Kind {
        ARCH(LabyrinthLampData.ARCH_LAMP, Spot.FOOT), NICHE(LabyrinthLampData.NICHE_LAMP, Spot.FOOT), WALL(LabyrinthLampData.WALL_LAMP, Spot.WALL),
        STAFFS(LabyrinthLampData.STAFF_LAMP, Spot.FLOOR), STAFF(LabyrinthLampData.STAFF_LAMP_SINGLE, Spot.FLOOR), HANGING(LabyrinthLampData.HANGING_LAMP, Spot.CEILING),
        RING(LabyrinthLampData.RING_LAMP, Spot.CEILING), CEILING(LabyrinthLampData.CEILING_LAMP, Spot.CEILING);

        private final Lamp lamp;
        private final Spot spot;
        /** Which of its blocks a cell is, from the lowest; null for a lamp of one block. */
        private final @Nullable IntegerProperty part;

        Kind(Lamp lamp, Spot spot) {
            this.lamp = lamp;
            this.spot = spot;
            this.part = lamp.cells() > 1 ? IntegerProperty.create("part", 0, lamp.cells() - 1) : null;
        }

        public int cells() {
            return this.lamp.cells();
        }

        int part(BlockState state) {
            return this.part == null ? 0 : state.getValue(this.part);
        }
    }

    private final Kind kind;
    /** By rotation, then by part. */
    private final VoxelShape[][] shapes;

    public LabyrinthLampBlock(Kind kind, Properties properties) {
        this.kind = kind;                                        // before super(), which asks for the block states
        this.shapes = shapes(kind.lamp);
        super(properties.lightLevel(state -> (kind.lamp.lit() >> kind.part(state) & 1) * 15));
        registerDefaultState(stateOf(0, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ROTATION);
        if (this.kind.part != null) builder.add(this.kind.part);
    }

    public Kind kind() {
        return this.kind;
    }

    private BlockState stateOf(int rotation, int part) {
        BlockState state = this.stateDefinition.any().setValue(ROTATION, rotation);
        return this.kind.part == null ? state : state.setValue(this.kind.part, part);
    }

    // --- its cells

    /** The lowest cell of the lamp that has {@code state} at {@code pos}. */
    public BlockPos baseOf(BlockState state, BlockPos pos) {
        return pos.below(this.kind.part(state));
    }

    /** All the cells of a lamp that stands on {@code base}, from the lowest. */
    public Map<BlockPos, BlockState> cells(BlockPos base, int rotation) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < this.kind.cells(); part++) out.put(base.above(part), stateOf(rotation, part));
        return out;
    }

    /** Puts a whole lamp into a world or a structure, over whatever is there. */
    public void place(LevelAccessor level, BlockPos base, int rotation) {
        cells(base, rotation).forEach((p, state) -> level.setBlock(p, state, Block.UPDATE_CLIENTS));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ROTATION, rotation.rotate(state.getValue(ROTATION), 16));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ROTATION, mirror.mirror(state.getValue(ROTATION), 16));
    }

    // --- shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes[state.getValue(ROTATION)][this.kind.part(state)];
    }

    private static VoxelShape[][] shapes(Lamp lamp) {
        VoxelShape[][] out = new VoxelShape[16][lamp.cells()];
        for (int turn = 0; turn < 4; turn++) {
            for (int part = 0; part < lamp.cells(); part++) {
                Map<Direction, VoxelShape> quarters = Shapes.rotateHorizontal(shape(lamp, turn, part));
                for (int q = 0; q < 4; q++) out[4 * q + turn][part] = quarters.get(Direction.from2DDataValue(Direction.NORTH.get2DDataValue() + q));
            }
        }
        return out;
    }

    /**
     * What is solid in one cell of a lamp turned {@code turn} times 22.5 degrees clockwise. A slanted box becomes rows 2 px deep. The game
     * looks for shapes one block past their own cell, but not past its corners, so nothing goes there.
     */
    private static VoxelShape shape(Lamp lamp, int turn, int part) {
        double cos = Math.cos(Math.toRadians(22.5 * turn)), sin = Math.sin(Math.toRadians(22.5 * turn)), out = lamp.shift()[-turn & 3] - 8;
        VoxelShape all = Shapes.empty();
        for (double[] b : lamp.solids()) {
            double y0 = Math.max(0, b[2] - 16 * part), y1 = Math.min(16, b[3] - 16 * part);
            if (y1 <= y0) continue;
            if (turn == 0) {
                all = Shapes.joinUnoptimized(all, Block.box(Math.max(-16, b[0]), y0, b[4], Math.min(32, b[1]), y1, b[5]), BooleanOp.OR);
                continue;
            }
            for (int z = -16; z < 32; z += 2) {
                // where the row's middle runs through the box: x cos + z sin between its sides, z cos - x sin between its back and front
                double w = z + 1 - 8, side = w * sin, deep = w * cos;
                double x0 = Math.max((b[0] - 8 - side) / cos, (deep - b[5] - out) / sin) + 8, x1 = Math.min((b[1] - 8 - side) / cos, (deep - b[4] - out) / sin) + 8;
                boolean beside = z < 0 || z >= 16;
                x0 = Math.max(beside ? 0 : -16, 2 * Math.round(x0 / 2));
                x1 = Math.min(beside ? 16 : 32, 2 * Math.round(x1 / 2));
                if (x1 > x0) all = Shapes.joinUnoptimized(all, Block.box(x0, y0, z, x1, y1, z + 2), BooleanOp.OR);
            }
        }
        return all.optimize();
    }

    // --- by hand: all of it or nothing

    /** Where it would go: facing out of the wall that was clicked, aslant between two walls, else towards the player; down to the floor or up to the ceiling. */
    private Map<BlockPos, BlockState> planned(BlockPlaceContext ctx) {
        BlockPos at = ctx.getClickedPos();
        int n = this.kind.cells(), rotation = RotationSegment.convertToSegment(ctx.getRotation() + 180.0F), below = 0;
        if (this.kind.spot == Spot.FOOT || this.kind.spot == Spot.WALL) {
            Direction front = ctx.getClickedFace().getAxis().isHorizontal() ? ctx.getClickedFace() : ctx.getHorizontalDirection().getOpposite();
            boolean left = wall(ctx, front.getCounterClockWise()), right = wall(ctx, front.getClockWise());
            rotation = 4 * front.get2DDataValue() + (left == right ? 0 : left ? 2 : -2) & 15;
        }
        switch (this.kind.spot) {
            case CEILING -> {
                int above = 0;
                while (above < n && free(ctx, at.above(above + 1))) above++;
                below = n - 1 - (above < n ? above : 0);
            }
            case WALL -> {
                int above = 0;
                while (below < n / 2 && free(ctx, at.below(below + 1))) below++;
                while (below + above < n - 1 && free(ctx, at.above(above + 1))) above++;
                while (below + above < n - 1 && free(ctx, at.below(below + 1))) below++;
            }
            default -> {
                while (below < n && free(ctx, at.below(below + 1))) below++;
                if (below == n) below = 0;                       // no floor within its height
            }
        }
        return cells(at.below(below), rotation);
    }

    private static boolean free(BlockPlaceContext ctx, BlockPos pos) {
        return ctx.getLevel().getBlockState(pos).canBeReplaced(ctx);
    }

    private static boolean wall(BlockPlaceContext ctx, Direction side) {
        BlockPos p = ctx.getClickedPos().relative(side);
        return ctx.getLevel().getBlockState(p).isFaceSturdy(ctx.getLevel(), p, side.getOpposite());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return HandPlacement.stateIfFits(context, planned(context));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(baseOf(state, pos), state.getValue(ROTATION)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(baseOf(state, pos), state.getValue(ROTATION)).forEach((p, whole) -> {
            if (level.getBlockState(p) == whole) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
