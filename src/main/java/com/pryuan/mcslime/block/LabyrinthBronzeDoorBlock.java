package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * SR2's solid bronze door (labyDoorSolid_bronze) in its stone arch, the way out at the foot of the switch room's well. It fills the same hole
 * as the round door, 5 wide, 5 high and 2 deep, has the same cells and states and opens the same way, once and for good. One walks through it
 * over a low sill that lies 8 px before the wall on either side.
 *
 * <p>The arch does not fill the hole's upper corners: there the stone beside the hole runs on ({@code DoorInWallModel}).
 */
public class LabyrinthBronzeDoorBlock extends LabyrinthRoundDoorBlock {
    /** In px over the hole's foot: the sill's top and the middle of the arch's round part; and how far that is from the arch inside. */
    private static final int SILL = 6, ARCH = 37;
    private static final float RADIUS = 28.4F;
    /** What of the wall is seen over the arch: {from, low, to, high} in px from the door's middle and from the hole's foot. It ends behind the arch. */
    private static final double[][] CORNERS = {{-40, 46, -30.8, 64}, {30.8, 46, 40, 64}, {-40, 64, -15.4, 75}, {15.4, 64, 40, 75}, {-40, 75, 40, 80}};

    public LabyrinthBronzeDoorBlock(Properties properties) {
        super(properties);
    }

    // --- shape

    private static final List<Map<Direction, VoxelShape>> OPEN = shapes(false), SHUT = shapes(true);

    /** What stands in the way in each part: the arch, in steps 4 px wide, and the sill; shut, the leaf as well. */
    private static List<Map<Direction, VoxelShape>> shapes(boolean shut) {
        List<Map<Direction, VoxelShape>> out = new ArrayList<>();
        for (int part : PART.getPossibleValues()) {                       // of a door that faces north: seen from the front, x runs to the left
            boolean front = behind(part) == 0;
            VoxelShape s = shut && front ? Block.box(0, 0, 1, 16, 16, 9) : Shapes.empty();
            int foot = 16 * (up(part) + SIZE / 2);                        // the cell's, over the hole's
            if (foot == 0) s = Shapes.or(s, Block.box(0, 0, front ? -8 : 0, 16, SILL, front ? 16 : 24));
            for (int x = 0; x < 16; x += 4) {
                int across = Math.abs(16 * right(part) - 6 + x);
                int over = across > RADIUS ? 0 : Math.max(ARCH + Math.round(Mth.sqrt(RADIUS * RADIUS - across * across)) - foot, 0);
                if (over < 16) s = Shapes.or(s, Block.box(12 - x, over, 0, 16 - x, 16, 16));
            }
            out.add(Shapes.rotateHorizontal(s.optimize()));
        }
        return out;
    }

    static VoxelShape shape(boolean shut, int part, Direction facing) {
        return (shut ? SHUT : OPEN).get(part).get(facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(GATE) != Gate.OPEN, state.getValue(PART), state.getValue(FACING));
    }

    // --- the wall round the arch

    /** Where a cell lies in the wall: the side it is seen from, how many blocks east or south of the door's middle column, and how many over its lowest row. */
    public record Place(Direction face, int along, int row) {
        public static Place of(BlockState state) {
            return of(state.getValue(FACING), state.getValue(PART));
        }

        static Place of(Direction facing, int part) {
            return new Place(behind(part) == 0 ? facing : facing.getOpposite(), right(part) * facing.getCounterClockWise().getAxisDirection().getStep(), up(part) + SIZE / 2);
        }

        /** What of the wall is seen in the cell: boxes {from, low, to, high} in px, along east or south and up. */
        public List<double[]> wall() {
            List<double[]> out = new ArrayList<>();
            double left = 16 * along - 8, foot = 16 * row;
            for (double[] c : CORNERS) {
                double[] box = {Math.max(c[0] - left, 0), Math.max(c[1] - foot, 0), Math.min(c[2] - left, 16), Math.min(c[3] - foot, 16)};
                if (box[0] < box[2] && box[1] < box[3]) out.add(box);
            }
            return out;
        }
    }

    // --- opening

    @Override
    protected float top() {
        return 27.0F / 16.0F;
    }

    /** Until the leaf's top lies under the sill's. */
    @Override
    protected float drop() {
        return 62.0F / 16.0F;
    }
}
