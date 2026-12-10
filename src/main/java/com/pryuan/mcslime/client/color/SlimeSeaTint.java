package com.pryuan.mcslime.client.color;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.fluid.FluidTintSource;

/**
 * Colour of the Slime Sea by depth (使用者 2026-12-10：「順便改一下slime sea的材質」; SR2's sea runs from a light teal-green
 * near the shore to a deeper pink-purple out at sea). The textures (docs/art_spec_v7/terrain/paint_slime_sea.py) are near-grey
 * soft caustics; this tint gives them their colour: the depth of sea under the surface block, counted down to
 * {@link #DEEP} blocks, blends {@link #SHALLOW} into {@link #DEEP_COLOUR} through a lavender middle.
 */
public final class SlimeSeaTint {
    /** Depth (blocks of sea under the surface, the surface block included) at which the sea is fully deep-coloured. */
    private static final int DEEP = 9;
    private static final int SHALLOW = 0x7FD8C4;       // light teal-green over sand
    private static final int MIDDLE = 0x9AA8D8;        // lavender blue
    private static final int DEEP_COLOUR = 0xA58CCB;   // SR2's sea purple (envSeaTop03_purple 93,80,115, lifted for the grey texture)
    private static final int ITEM = MIDDLE;

    private SlimeSeaTint() {}

    public static FluidTintSource source() {
        return new FluidTintSource() {
            @Override
            public int color(FluidState state) {
                return 0xFF000000 | ITEM;
            }

            @Override
            public int colorInWorld(FluidState fluidState, BlockState blockState, BlockAndTintGetter level, BlockPos pos) {
                return 0xFF000000 | at(level, pos);
            }
        };
    }

    /**
     * The colour for the sea block at {@code pos}: the sea depth averaged over this column and its 8 neighbours (a column
     * with no sea counts as 0), so the colour blends across blocks instead of stepping, then shallow → middle → deep.
     */
    static int at(BlockAndTintGetter level, BlockPos pos) {
        int sum = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                m.set(pos.getX() + dx, pos.getY(), pos.getZ() + dz);
                int depth = 0;
                while (depth < DEEP && !level.getFluidState(m).isEmpty()) {
                    depth++;
                    m.move(0, -1, 0);
                }
                sum += depth;
            }
        }
        double t = Math.max(0, sum / 9.0 - 1) / (DEEP - 1);
        return t < 0.5 ? lerp(SHALLOW, MIDDLE, t * 2) : lerp(MIDDLE, DEEP_COLOUR, Math.min(1, (t - 0.5) * 2));
    }

    private static int lerp(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
