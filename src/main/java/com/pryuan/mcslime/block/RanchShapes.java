package com.pryuan.mcslime.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

/**
 * What one can bump into and click on of the ranch's machines, in px of the block it belongs to: it follows the models of
 * docs/art_spec_v7/facilities/build_ranch_machines.py. What a model has outside its own blocks (the collector's second body, half of
 * what stands behind a slab) is only to be seen.
 */
final class RanchShapes {
    private RanchShapes() {}

    /** A round body of radius r px in the middle of its block, as three boxes crossing each other: at most 8 % of r off the model's outline. */
    static VoxelShape round(double r, double y0, double y1) {
        double a = 0.41 * r, b = 0.75 * r;
        return Shapes.or(Block.box(8 - r, y0, 8 - a, 8 + r, y1, 8 + a), Block.box(8 - a, y0, 8 - r, 8 + a, y1, 8 + r),
                Block.box(8 - b, y0, 8 - b, 8 + b, y1, 8 + b));
    }

    /** A box as it stands in a model whose front looks to the south, turned to the north: that is how {@link Shapes#rotateHorizontal} wants it. */
    private static VoxelShape south(double x0, double y0, double z0, double x1, double y1, double z1) {
        return Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
    }

    /** One drum with its dome, 21.6 px high (plort_intake). */
    static final VoxelShape INTAKE = Shapes.or(round(9, 0, 16), round(7.3, 16, 19), Block.box(4, 19, 4, 12, 21.6, 12));
    /** The same body on a plinth that reaches up to the rail's raised edge (garden_dome). */
    static final VoxelShape GARDEN_DOME = Shapes.or(round(7, 0, 5), round(9, 5, 21), round(7.3, 21, 24), Block.box(4, 24, 4, 12, 26.6, 12));
    /** The same again, with a sprout on top; its screen stands on the side of FACING, its mouth looks the other way (harvester). */
    static final Map<Direction, VoxelShape> HARVESTER = Shapes.rotateHorizontal(Shapes.or(GARDEN_DOME, Block.box(6, 26.6, 6, 10, 30, 10), Block.box(1, 9, -1.9, 15, 23, 3)));
    /** A foot like a plate, a stem, the body like an egg and its two chimneys (refinery_link). */
    static final VoxelShape REFINERY_LINK = Shapes.or(round(9.4, 0, 3), round(5.2, 3, 6), round(6.4, 6, 20), Block.box(3.5, 20, 3.5, 12.5, 22.9, 12.5));

    // The feeder and the collector: a body in the lowest block, over it, behind the body's dome, the slab with the screen. Turned by 45 degrees they
    // fill the whole block, as the lowest one always does.

    static final Map<Direction, VoxelShape> SLAB_MIDDLE = Shapes.rotateHorizontal(Shapes.or(
            south(0, 0, 3.5, 16, 16, 8.5), south(2.5, 0, 0, 13.5, 16, 3.5), south(1.5, 0, 8.5, 14.5, 4, 13.5)));
    static final Map<Direction, VoxelShape> SLAB_TOP = Shapes.rotateHorizontal(south(0, 0, 3.5, 16, 8, 8.5));
    static final VoxelShape SLAB_TOP_DIAGONAL = Block.box(0, 0, 0, 16, 8, 16);

    // The music box: two strips of light from the ground up, before their middle the board with the speakers.

    private static final VoxelShape STRIPS = south(0.5, 0, 0, 15.5, 16, 4.5);
    static final Map<Direction, VoxelShape> MUSIC_LOW = Shapes.rotateHorizontal(STRIPS);
    static final Map<Direction, VoxelShape> MUSIC_MIDDLE = Shapes.rotateHorizontal(Shapes.or(STRIPS, south(3, 5, 4.5, 13, 16, 11)));
    static final Map<Direction, VoxelShape> MUSIC_TOP = Shapes.rotateHorizontal(Shapes.or(south(0.5, 0, 0, 15.5, 1.5, 4.5), south(3, 0, 4.5, 13, 6.5, 9)));
    static final VoxelShape MUSIC_TOP_DIAGONAL = Block.box(1, 0, 1, 15, 6.5, 15);

    /** The slab's upper part alone (plort_price_sign). */
    static final Map<Direction, VoxelShape> PRICE_SIGN = Shapes.rotateHorizontal(south(0, 0, 0, 16, 16, 3));
}
