package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.disruption.PrismaStabilizing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SR2's stabilizing gate (labyStabilizerPrisma), the machine one walks through: a bronze ring that turns in a stone cradle, with a turning
 * roller to step up on at either side. Unstable Plorts thrown or carried through the ring become Prisma Plorts ({@link PrismaStabilizing}).
 * Its look: comparison sheet 63, approved by the user on 2026-12-24. The thin {@link StabilizingGateBlock} that locks the vaults is another thing.
 *
 * <p>It stands on flat ground, 9 cells wide, 5 deep and 6 high. {@link Size#part} counts its cells, the empty ones of the way through too, so that
 * nothing can be built into it. {@link #FACING} is its front: seen from there the ring turns against the clock. {@link Size#middle}, in the middle
 * of the lowest cells, is the gate's place; it holds the block entity, whose renderer draws all that turns and shines.
 *
 * <p>{@link Small} is the same machine for places whose ceiling is four blocks high: 7 cells wide, 5 deep and 4 high (sheet 100).
 */
public class LabyrinthStabilizingGateBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    /**
     * What stands in the large gate's way, in px from the middle of the floor under it: from and to how far on the right, how high from and to, how far
     * to the front. It is the same on the left and at the back. The way over a roller goes up in steps that need no jump.
     */
    private static final int[][] SOLID = {
            {0, 17, 0, 8, 36}, {0, 17, 0, 13, 31}, {0, 17, 0, 16, 26},                                                          // the roller
            {17, 22, 0, 12, 37}, {17, 22, 0, 17, 31}, {22, 28, 0, 12, 30},                                                      // the stone that holds it
            {17, 22, 0, 19, 18}, {22, 28, 0, 24, 18}, {28, 32, 0, 30, 18}, {32, 36, 0, 37, 18}, {36, 55, 0, 42, 18},            // the cradle, along the ring
            {28, 58, 0, 6, 22}, {55, 61, 0, 25, 16}, {43, 53, 42, 55, 7}};                                                      // its foot, the slab beside it, the block on it
    /** The large gate's ring: its hole and its outside round a middle so high over the floor, half its depth; in px. */
    private static final double HOLE = 28.4, RING = 45, OVER_FLOOR = 46.5, RING_DEEP = 10;
    /** How large a thing is, in px, that has to touch a cell of the hole on its way through: a plort. */
    private static final int THROWN = 4;

    static final Size LARGE = new Size(1, 4, new int[][] {{4, 4, 3, 3, 2, 2}, {4, 3, 3}, {2}});
    static final Size SMALL = new Size(0.698, 3, new int[][] {{3, 3, 2, 2}, {3, 2}, {1}});

    /** All that depends on how large a gate is. */
    public static final class Size {
        /** How large it is against the large one. */
        public final float scale;
        /** Its cells by their part's number, as one sees them from the front: x to the right, y up, z towards one. */
        final List<Vec3i> cells;
        public final IntegerProperty part;
        public final int middle;
        /** The cell in the ring's middle: the gate's light comes from there. */
        private final int lamp;
        /** How far before its middle its lowest cells reach. */
        private final int deep;
        private final List<Map<Direction, VoxelShape>> shapes;

        /**
         * @param column how wide the columns are, in px, that the ring is made of for those who walk into it
         * @param wide how many cells it reaches to either side of its middle: by how far before or behind that, and how high. The models' generator has the same table
         */
        private Size(double scale, int column, int[][] wide) {
            this.scale = (float) scale;
            List<Vec3i> all = new ArrayList<>();
            for (int y = 0; y < wide[0].length; y++) for (int z = 1 - wide.length; z < wide.length; z++) {
                int to = y < wide[Math.abs(z)].length ? wide[Math.abs(z)][y] : -1;
                for (int x = -to; x <= to; x++) all.add(new Vec3i(x, y, z));
            }
            cells = List.copyOf(all);
            part = IntegerProperty.create("part", 0, cells.size() - 1);
            middle = cells.indexOf(Vec3i.ZERO);
            lamp = cells.indexOf(new Vec3i(0, 2, 0));
            deep = wide.length - 1;
            shapes = shapes(scale, column);
        }

        private List<Map<Direction, VoxelShape>> shapes(double scale, int column) {
            List<int[]> solid = new ArrayList<>();
            for (int[] b : SOLID) solid.add(Arrays.stream(b).map(px -> (int) Math.round(px * scale)).toArray());
            int deep = (int) Math.round(RING_DEEP * scale);
            for (int x = 0; x + column <= RING * scale; x += column) {
                double middle = x + column / 2.0, hole = Math.sqrt(Math.max(HOLE * HOLE * scale * scale - middle * middle, 0));
                int top = (int) Math.round(OVER_FLOOR * scale + Math.sqrt(RING * RING * scale * scale - middle * middle));
                solid.add(new int[] {x, x + column, 0, (int) Math.round(OVER_FLOOR * scale - hole), deep});
                solid.add(new int[] {x, x + column, (int) Math.round(OVER_FLOOR * scale + hole), top, deep});
            }
            List<Map<Direction, VoxelShape>> out = new ArrayList<>();
            for (Vec3i c : cells) {                                       // of a gate that faces north: its right is at -x, its front at -z
                VoxelShape s = Shapes.empty();
                for (int[] b : solid) for (int side = -1; side <= 1; side += 2) {
                    int x = 8 + 16 * c.getX(), y = 16 * c.getY(), z = 8 + 16 * c.getZ();
                    int x0 = Math.max(x + Math.min(side * b[0], side * b[1]), 0), x1 = Math.min(x + Math.max(side * b[0], side * b[1]), 16);
                    int y0 = Math.max(b[2] - y, 0), y1 = Math.min(b[3] - y, 16), z0 = Math.max(z - b[4], 0), z1 = Math.min(z + b[4], 16);
                    if (x0 < x1 && y0 < y1 && z0 < z1) s = Shapes.or(s, Block.box(x0, y0, z0, x1, y1, z1));
                }
                out.add(Shapes.rotateHorizontal(s.optimize()));
            }
            return out;
        }

        /** Where a part of the gate lies whose middle is {@code middle}. */
        BlockPos cell(BlockPos middle, Direction facing, int part) {
            Vec3i c = cells.get(part);
            return middle.relative(facing.getCounterClockWise(), c.getX()).above(c.getY()).relative(facing, c.getZ());
        }

        VoxelShape shape(int part, Direction facing) {
            return shapes.get(part).get(facing);
        }

        /** Whether a cell lies in the ring's hole: whoever is in it is on the way through. */
        boolean inRing(Vec3i c) {
            double beside = Math.max(16 * Math.abs(c.getX()) - 8, 0), under = 16 * c.getY() - OVER_FLOOR * scale;
            return c.getZ() == 0 && Math.hypot(beside, Math.max(Math.max(under, -under - 16), 0)) < HOLE * scale - THROWN;
        }
    }

    /** The same machine, 0.698 times as large. */
    public static final class Small extends LabyrinthStabilizingGateBlock {
        /** Its ring is thinner than a cell. Who only touches it from before is not in it: that takes the plane in its middle. */
        private static final Map<Direction, VoxelShape> PLANE = Shapes.rotateHorizontal(Block.box(0, 0, 4, 16, 16, 12));

        public Small(Properties properties) {
            super(properties);
        }

        @Override
        public Size size() {
            return SMALL;
        }

        @Override
        protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
            return PLANE.get(state.getValue(FACING));
        }
    }

    public LabyrinthStabilizingGateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(size().part, size().middle).setValue(FACING, Direction.SOUTH));
    }

    /** Which of the two it is; already asked for while the block is made. */
    public Size size() {
        return LARGE;
    }

    public static Size size(BlockState state) {
        return ((LabyrinthStabilizingGateBlock) state.getBlock()).size();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(size().part, FACING);
    }

    // --- its cells

    /** The middle of the gate that has {@code state} at {@code pos}. */
    public static BlockPos middleOf(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        Vec3i c = size(state).cells.get(state.getValue(size(state).part));
        return pos.relative(facing.getCounterClockWise(), -c.getX()).below(c.getY()).relative(facing, -c.getZ());
    }

    /** All cells of a gate whose middle is {@code middle}. */
    public Map<BlockPos, BlockState> cells(BlockPos middle, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < size().cells.size(); part++) out.put(size().cell(middle, facing, part), defaultBlockState().setValue(size().part, part).setValue(FACING, facing));
        return out;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int part = state.getValue(size().part);
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(size().part, part - 2 * size().cells.get(part).getX());
    }

    // --- shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return size().shape(state.getValue(size().part), state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** No bucket is emptied into a cell of the way through: it holds nothing one could bump into, so it would give way, and the ring would miss it. */
    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    public static int light(BlockState state) {
        return state.getValue(size(state).part) == size(state).lamp ? 15 : 0;
    }

    // --- what passes through the ring

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean intersects) {
        super.entityInside(state, level, pos, entity, applier, intersects);
        if (!(level instanceof ServerLevel sl) || !size().inRing(size().cells.get(state.getValue(size().part)))) return;
        if (entity instanceof ItemEntity drop) PrismaStabilizing.stabilize(sl, drop, 0.0F);
        else if (entity instanceof Player player && !player.isSpectator()) PrismaStabilizing.stabilize(sl, player, 0.0F);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(size().part) == size().middle ? new LabyrinthStabilizingGateBlockEntity(pos, state) : null;
    }

    // --- by hand: the whole gate or nothing. The player clicks where its front step is to be; from there it goes away from them

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction away = context.getHorizontalDirection();
        return HandPlacement.stateIfFits(context, cells(context.getClickedPos().relative(away, size().deep), away.getOpposite()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(middleOf(state, pos), state.getValue(FACING)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(middleOf(state, pos), state.getValue(FACING)).forEach((p, is) -> {
            if (level.getBlockState(p) == is) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
