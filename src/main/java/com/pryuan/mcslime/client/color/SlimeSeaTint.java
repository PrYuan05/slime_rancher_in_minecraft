package com.pryuan.mcslime.client.color;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.fluid.CustomFluidRenderer;
import net.neoforged.neoforge.client.fluid.FluidTintSource;

/**
 * Colour of the Slime Sea by depth (使用者 2026-12-10：「順便改一下slime sea的材質」; SR2's sea runs from a light teal-green
 * near the shore to a deeper pink-purple out at sea). The textures (docs/art_spec_v7/terrain/paint_slime_sea.py) are near-grey
 * soft caustics; this class gives them their colour: the depth of sea under the surface, counted down to {@link #DEEP} blocks,
 * blends {@link #SHALLOW} into {@link #DEEP_COLOUR} through a lavender middle.
 *
 * <p>2026-12-11 (審查員，使用者核准：「越深越暗的變化是一塊一塊的方形硬邊。請改成平滑漸層」): vanilla tints a fluid with one
 * colour per block, so any depth colour steps at every block edge. {@link #renderer()} colours each vertex instead: a corner's
 * colour comes from the depths of the 4×4 columns around it (tent weights 1-3-3-1), and the corners are shared by the
 * neighbouring blocks, so the colour runs on smoothly across the block edges. {@link #source()} gives white in the world so the
 * vertex colour only carries vanilla's face shading.
 */
public final class SlimeSeaTint {
    /** Depth (blocks of sea under the surface, the surface block included) at which the sea is fully deep-coloured. */
    private static final int DEEP = 9;
    private static final int SHALLOW = 0x7FD8C4;       // light teal-green over sand
    private static final int MIDDLE = 0x9AA8D8;        // lavender blue
    private static final int DEEP_COLOUR = 0xA58CCB;   // SR2's sea purple (envSeaTop03_purple 93,80,115, lifted for the grey texture)
    private static final int ITEM = MIDDLE;
    /** Tent weights over the four columns on each axis around a corner; they sum to 8, so 64 over the 4×4. */
    private static final int[] W = {1, 3, 3, 1};

    private SlimeSeaTint() {}

    public static FluidTintSource source() {
        return new FluidTintSource() {
            @Override
            public int color(FluidState state) {
                return 0xFF000000 | ITEM;
            }

            @Override
            public int colorInWorld(FluidState fluidState, BlockState blockState, BlockAndTintGetter level, BlockPos pos) {
                return 0xFFFFFFFF;   // the colour is put on each vertex by renderer()
            }
        };
    }

    /** Runs vanilla's fluid meshing, with each vertex's colour multiplied by the depth colour at its corner. */
    public static CustomFluidRenderer renderer() {
        return (fluidRenderer, fluidState, level, pos, output, blockState) -> {
            Corners corners = new Corners(level, pos);
            fluidRenderer.tesselate(level, pos, layer -> corners.wrap(output.getBuilder(layer)), blockState, fluidState);
            return true;
        };
    }

    /** The depth colour for a mean depth (blocks), shallow → middle → deep. */
    static int forDepth(double depth) {
        double t = Math.max(0, depth - 1) / (DEEP - 1);
        return t < 0.5 ? lerp(SHALLOW, MIDDLE, t * 2) : lerp(MIDDLE, DEEP_COLOUR, Math.min(1, (t - 0.5) * 2));
    }

    private static int lerp(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /** Each chunk-meshing thread's column depths for the section it is building (a block shares 24 of its 25 columns). */
    private static final ThreadLocal<DepthCache> DEPTHS = ThreadLocal.withInitial(DepthCache::new);

    /** Column depths keyed by the column's top position, kept while the same level snapshot is being meshed. */
    private static final class DepthCache {
        private java.lang.ref.WeakReference<BlockAndTintGetter> level = new java.lang.ref.WeakReference<>(null);
        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap depths = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        private final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

        void use(BlockAndTintGetter now) {
            if (level.get() == now) return;
            level = new java.lang.ref.WeakReference<>(now);   // a new section snapshot: the old depths may be stale
            depths.clear();
        }

        int depth(BlockAndTintGetter now, int x, int y, int z) {
            long key = BlockPos.asLong(x, y, z);
            int d = depths.getOrDefault(key, -1);
            if (d >= 0) return d;
            m.set(x, y, z);
            d = 0;
            while (d < DEEP && !now.getFluidState(m).isEmpty()) {
                d++;
                m.move(0, -1, 0);
            }
            depths.put(key, d);
            return d;
        }
    }

    /** The depth colours at the four corners of one sea block, worked out on the first vertex that needs them. */
    private static final class Corners {
        private final BlockAndTintGetter level;
        private final BlockPos pos;
        private final int sectionX, sectionZ;
        private int[] colour;   // [cx * 2 + cz], cx/cz = 0 for the block's west/north edge, 1 for its east/south edge

        Corners(BlockAndTintGetter level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
            this.sectionX = pos.getX() & ~15;   // FluidRenderer writes positions relative to the chunk section
            this.sectionZ = pos.getZ() & ~15;
        }

        private void compute() {
            // the sea depth of the 5×5 columns centred on this one (a column with no sea at this height counts 0)
            DepthCache cache = DEPTHS.get();
            cache.use(level);
            int[][] depth = new int[5][5];
            for (int i = 0; i < 5; i++) {
                for (int j = 0; j < 5; j++) depth[i][j] = cache.depth(level, pos.getX() + i - 2, pos.getY(), pos.getZ() + j - 2);
            }
            colour = new int[4];
            for (int cx = 0; cx < 2; cx++) {
                for (int cz = 0; cz < 2; cz++) {
                    // corner (cx, cz) lies between columns cx-1 and cx: its 4×4 neighbourhood is depth[cx..cx+3][cz..cz+3]
                    int sum = 0;
                    for (int a = 0; a < 4; a++) {
                        for (int b = 0; b < 4; b++) sum += W[a] * W[b] * depth[cx + a][cz + b];
                    }
                    colour[cx * 2 + cz] = forDepth(sum / 64.0);
                }
            }
        }

        int at(float localX, float localZ) {
            if (colour == null) compute();
            int cx = Math.clamp(Math.round(sectionX + localX) - pos.getX(), 0, 1);
            int cz = Math.clamp(Math.round(sectionZ + localZ) - pos.getZ(), 0, 1);
            return colour[cx * 2 + cz];
        }

        VertexConsumer wrap(VertexConsumer out) {
            return new VertexConsumer() {
                @Override
                public void addVertex(float x, float y, float z, int color, float u, float v, int overlayCoords, int lightCoords,
                                      float nx, float ny, float nz) {
                    // vanilla's colour here is white × the face shade (the same in r, g and b)
                    int c = at(x, z);
                    float shade = ((color >> 16) & 0xFF) / 255.0F;
                    int r = Math.round(((c >> 16) & 0xFF) * shade);
                    int g = Math.round(((c >> 8) & 0xFF) * shade);
                    int b = Math.round((c & 0xFF) * shade);
                    out.addVertex(x, y, z, (color & 0xFF000000) | (r << 16) | (g << 8) | b, u, v, overlayCoords, lightCoords, nx, ny, nz);
                }

                @Override
                public VertexConsumer addVertex(float x, float y, float z) {
                    out.addVertex(x, y, z);
                    return this;
                }

                @Override
                public VertexConsumer setColor(int r, int g, int b, int a) {
                    out.setColor(r, g, b, a);
                    return this;
                }

                @Override
                public VertexConsumer setColor(int color) {
                    out.setColor(color);
                    return this;
                }

                @Override
                public VertexConsumer setUv(float u, float v) {
                    out.setUv(u, v);
                    return this;
                }

                @Override
                public VertexConsumer setUv1(int u, int v) {
                    out.setUv1(u, v);
                    return this;
                }

                @Override
                public VertexConsumer setUv2(int u, int v) {
                    out.setUv2(u, v);
                    return this;
                }

                @Override
                public VertexConsumer setUv3(float u, float v) {
                    out.setUv3(u, v);
                    return this;
                }

                @Override
                public VertexConsumer setNormal(float x, float y, float z) {
                    out.setNormal(x, y, z);
                    return this;
                }

                @Override
                public VertexConsumer setLineWidth(float width) {
                    out.setLineWidth(width);
                    return this;
                }
            };
        }
    }
}
