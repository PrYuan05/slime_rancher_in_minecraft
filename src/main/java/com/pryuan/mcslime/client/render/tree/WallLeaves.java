package com.pryuan.mcslime.client.render.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.IntPredicate;

/**
 * The leaves on the Grey Labyrinth's walls and floors, which belong to no tree: the block stays the cube it is, and small leaves stick out of
 * its open sides, each with its root inside the block. On a wall they hang, on the ground they stand off lower, on top lies a tuft. A hedge
 * (the dream's maze) is bushy on top as in SR2: two leaves a block stand up from it, and one more hangs over each edge.
 */
final class WallLeaves {
    private WallLeaves() {}

    /** How many of the open sides, in {@link LeafShape#OUT}'s order, have a leaf. */
    private static final double[] SHARE = {.72, .72, .72, .72, .60, .50};
    /** The lower row of a crown picture (docs/art_spec_v7/overworld_trees/wild_leaves.py): four short leaves, 32 apart. */
    private static final int ROW = 110, APART = 32;
    private static final double ROOT = .34;
    private static final int UP = 4;

    /** One leaf and the side of the block (as in {@link LeafShape#OUT}) that it comes out of. */
    record Leaf(LeafShape.Face face, int side) {}

    /**
     * The leaves of the block at {@code x, y, z}.
     *
     * @param open   whether there is air on a side
     * @param ground whether the block stands on something that is not leaves
     * @param hedge  whether it is bushy on top
     */
    static List<Leaf> of(int x, int y, int z, long seed, IntPredicate open, boolean ground, boolean hedge) {
        List<Leaf> out = new ArrayList<>();
        Random random = new Random(seed * 0x9E3779B97F4A7C15L ^ seed >>> 29);
        for (int side = 0; side < 6; side++) {
            // the same number of draws for each side, so that a leaf stays as it is when something is put beside another side
            double keep = random.nextDouble(), turn = random.nextDouble(), lean = random.nextDouble(), up = random.nextDouble();
            int card = random.nextInt(4), shift = random.nextInt(2);
            if (side == UP && hedge || keep > SHARE[side] || !open.test(side)) continue;
            int[] n = LeafShape.OUT[side];
            boolean wall = side < UP;
            double yaw = wall ? Math.atan2(n[2], n[0]) + (turn - .5) * .9 : turn * 2 * Math.PI;
            double ox = Math.cos(yaw), oz = Math.sin(yaw);
            double angle = Math.toRadians(wall ? ground ? 46 + 16 * lean : 28 + 28 * lean : 12 + 26 * lean);
            // from the wall: away from it and down; on top: nearly flat; below: nearly straight down
            double flat = wall || side != UP ? Math.sin(angle) : Math.cos(angle), rise = side == UP ? Math.sin(angle) : -Math.cos(angle);
            double[] go = {ox * flat, rise, oz * flat}, across = {-oz, 0, ox};
            double[] root = wall ? new double[] {x + .5 + n[0] * ROOT, y + .6 + .26 * up, z + .5 + n[2] * ROOT}
                    : new double[] {x + .5 - ox * .3, y + .5 + n[1] * ROOT, z + .5 - oz * .3};
            int high = ground || !wall ? 14 : 18, wide = high == 14 ? 17 : 23, u = card * APART + shift * (high == 14 ? 9 : 7);
            out.add(leaf(side, root, across, go, wide, high, u, 0));
        }
        if (hedge && open.test(UP)) bushy(out, x, y, z, new Random(seed * 0x9E3779B97F4A7C15L ^ 0x2545F491L), open);
        return out;
    }

    /** The top of a hedge: leaves that stand up from its middle, and over each open edge one that hides the line between the top and the side. */
    private static void bushy(List<Leaf> out, int x, int y, int z, Random random, IntPredicate open) {
        double first = random.nextDouble() * 2 * Math.PI;
        for (int i = 0; i < 6; i++) {
            double turn = random.nextDouble(), lean = random.nextDouble();
            int u = random.nextInt(4) * APART + random.nextInt(2) * 9;
            boolean edge = i < UP;
            if (edge && !open.test(i)) continue;
            double yaw = edge ? Math.atan2(LeafShape.OUT[i][2], LeafShape.OUT[i][0]) + (turn - .5) : first + (i - UP) * Math.PI + (turn - .5) * 1.4;
            double ox = Math.cos(yaw), oz = Math.sin(yaw), angle = Math.toRadians(edge ? 4 + 20 * lean : 30 + 30 * lean), back = edge ? -.12 : .24;
            out.add(leaf(UP, new double[] {x + .5 - ox * back, y + .5 + ROOT, z + .5 - oz * back}, new double[] {-oz, 0, ox},
                    new double[] {ox * Math.cos(angle), Math.sin(angle), oz * Math.cos(angle)}, 17, 14, u, .9));
        }
    }

    /** @param lift how far its light is turned to that of the block's top */
    private static Leaf leaf(int side, double[] root, double[] across, double[] go, int wide, int high, int u, double lift) {
        float[] at = new float[12], normal = new float[12];
        // across x go, turned so that it looks up: a leaf is lit like the side it shows to the sky
        double[] look = {across[1] * go[2] - across[2] * go[1], across[2] * go[0] - across[0] * go[2], across[0] * go[1] - across[1] * go[0]};
        double way = look[1] < 0 ? -1 : 1, size = Math.sqrt(look[0] * look[0] + look[2] * look[2] + (look[1] * way + lift) * (look[1] * way + lift));
        for (int v = 0; v < 4; v++) {
            double a = (v == 0 || v == 3 ? -.5 : .5) * wide / 16, b = v < 2 ? 0 : high / 16.0;
            for (int i = 0; i < 3; i++) {
                at[v * 3 + i] = (float) (root[i] + across[i] * a + go[i] * b);
                normal[v * 3 + i] = (float) ((look[i] * way + (i == 1 ? lift : 0)) / size);
            }
        }
        float[] uv = {u, ROW, u + wide, ROW, u + wide, ROW + high - .01F, u, ROW + high - .01F};
        return new Leaf(new LeafShape.Face(at, uv, normal, new float[] {.86F, .86F, 1, 1}, true, false), side);
    }
}
