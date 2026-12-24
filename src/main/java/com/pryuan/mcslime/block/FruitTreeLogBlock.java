package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Slender 6px-wide fruit tree trunk matching Partner's SR2 fruit tree design (paint_foods.py).
 * <p>
 * {@link #ROOT}: a root at the foot of the trunk (user 2026-12-18: 「所有果樹的樹根沒有連著」, then 「根加長加粗」「不用這麼十字」: a lying log there was a bar
 * floating mid-block, a gap from the thin trunk). A root starts inside the trunk's foot, flares on the ground and slopes
 * away (a 22.5 degree element, skill G-2) into the soil; the value is the way it points from the trunk.
 */
public class FruitTreeLogBlock extends RotatedPillarBlock {
    /**
     * A root's heading: NONE, or H0..H15. Heading k lies in the cell on side k / 4 of the trunk (south, west, north,
     * east) and points k % 4 x 22.5 degrees - 22.5 round from straight out (16 ways in all), so a tree's roots need not
     * make a cross.
     */
    public enum Root implements net.minecraft.util.StringRepresentable {
        NONE, H0, H1, H2, H3, H4, H5, H6, H7, H8, H9, H10, H11, H12, H13, H14, H15;

        @Override
        public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Root heading(int k) { return values()[1 + Math.floorMod(k, 16)]; }

        /** The side of the trunk the root's cell is on. */
        public Direction side() {
            return switch ((ordinal() - 1) / 4) {
                case 0 -> Direction.SOUTH;
                case 1 -> Direction.WEST;
                case 2 -> Direction.NORTH;
                default -> Direction.EAST;
            };
        }

        /** Which of 16 ways round (22.5 degrees apart) the root points, in the world. */
        public int compass() {
            double[] a = along();
            return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(a[0], a[1])) / 22.5), 16);
        }

        /** Unit vector (x, z) the root points along, in the world. */
        public double[] along() {
            double yaw = Math.toRadians(-22.5 + 22.5 * ((ordinal() - 1) % 4));
            double x = Math.sin(yaw), z = Math.cos(yaw);   // the model's yaw: south turned toward east
            for (int q = 0; q < (ordinal() - 1) / 4; q++) { double t = x; x = -z; z = t; }   // blockstate y: south -> west -> north -> east
            return new double[]{x, z};
        }
    }

    public static final EnumProperty<Root> ROOT = EnumProperty.create("root", Root.class);
    /** A long root (about 2 blocks out from the trunk) or a short one (about 1.3). */
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty LONG =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("long");
    private static final VoxelShape SHAPE_ROOT = Block.box(0.0, 0.0, 0.0, 16.0, 5.0, 16.0);
    private static final VoxelShape SHAPE_Y = Block.box(5.0, 0.0, 5.0, 11.0, 16.0, 11.0);
    private static final VoxelShape SHAPE_X = Block.box(0.0, 5.0, 5.0, 16.0, 11.0, 11.0);
    private static final VoxelShape SHAPE_Z = Block.box(5.0, 5.0, 0.0, 11.0, 11.0, 16.0);

    public FruitTreeLogBlock(Properties properties) {
        super(properties.strength(2.0F).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(ROOT, Root.NONE).setValue(LONG, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROOT, LONG);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        LeafFall.fruitWoodGone(level, pos, this);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(ROOT) != Root.NONE) return SHAPE_ROOT;
        return switch (state.getValue(AXIS)) {
            case X -> SHAPE_X;
            case Z -> SHAPE_Z;
            case Y -> SHAPE_Y;
        };
    }
}
