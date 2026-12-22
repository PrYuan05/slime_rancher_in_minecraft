package com.pryuan.mcslime.block;

/** The sky lamps' sizes, written by docs/art_spec_v7/labyrinth/build_sky_lamps.py with their models: change them there. */
final class LabyrinthLampData {
    /**
     * One lamp.
     *
     * @param cells  how many blocks high
     * @param lit    the cells that a crystal is in, as bits
     * @param shift  px it comes out of its cell's back at rotations 0, 3, 2 and 1 past a quarter turn
     * @param solids what stops a player: boxes x0 x1 y0 y1 z0 z1 in px, its front to +z
     */
    record Lamp(int cells, int lit, double[] shift, double[][] solids) {}

    static final Lamp ARCH_LAMP = new Lamp(4, 0b1110, new double[]{0, 4.5, 8, 4.5}, new double[][]{
            {-8, 24, 0, 50, 0, 5}, {-5.9, 21.9, 50, 58, 0, 5}, {-1.9, 17.9, 58, 62.8, 0, 5}, {2.4, 13.6, 62.8, 66, 0, 5},
            {-3, 19, 0, 16, 5, 15}, {1, 15, 0, 16, 15, 19}, {-2, 18, 16, 29, 5, 14}, {2, 14, 16, 29, 14, 18},
            {0, 16, 29, 50, 5, 15}, {3, 13, 50, 59, 5, 13}});
    static final Lamp NICHE_LAMP = new Lamp(3, 0b110, new double[]{0, 4.5, 8, 4.5}, new double[][]{
            {1, 15, 0, 38, 0, 4}, {1.9, 14.1, 38, 41.5, 0, 4}, {3.7, 12.3, 41.5, 43.6, 0, 4}, {5.6, 10.4, 43.6, 45, 0, 4},
            {0, 16, 0, 4, 4, 7}, {3, 13, 0, 4, 7, 10.5}, {3, 13, 4, 20, 4, 8}, {5, 11, 20, 40, 4, 7}});
    static final Lamp WALL_LAMP = new Lamp(5, 0b11011, new double[]{0, 4.5, 8, 4.5}, new double[][]{
            {-2, 18, 10, 70, 0, 4}, {-0.7, 16.7, 70, 75, 0, 4}, {1.8, 14.2, 75, 78, 0, 4}, {4.5, 11.5, 78, 80, 0, 4},
            {-0.7, 16.7, 5, 10, 0, 4}, {1.8, 14.2, 2, 5, 0, 4}, {4.5, 11.5, 0, 2, 0, 4}, {2, 14, 28, 51, 4, 9},
            {5, 11, 6, 73, 4, 6}});
    static final Lamp STAFF_LAMP = new Lamp(2, 0b10, new double[]{0, 0, 0, 0}, new double[][]{
            {3, 8, 0, 3, 5.5, 10.5}, {8.5, 13.5, 0, 2, 6.5, 11.5}, {3, 7, 3, 20, 6.5, 10.5}, {0, 4, 20, 41, 8, 12},
            {10, 14, 2, 10, 7, 11}, {13, 17, 10, 18, 8, 12}, {16, 20, 18, 25, 9, 13}, {19, 24, 25, 30, 10, 14}});
    static final Lamp STAFF_LAMP_SINGLE = new Lamp(2, 0b10, new double[]{0, 0, 0, 0}, new double[][]{
            {5, 11, 0, 3, 5, 11}, {6, 11, 3, 33, 6, 11}});
    static final Lamp HANGING_LAMP = new Lamp(2, 0b1, new double[]{0, 0, 0, 0}, new double[][]{
            {4, 12, 26, 32, 4, 12}, {6, 10, 4, 26, 6, 10}});
    static final Lamp RING_LAMP = new Lamp(2, 0b11, new double[]{0, 0, 0, 0}, new double[][]{
            {1, 15, 4, 26, 6, 10}, {4, 12, 26, 32, 4, 12}});
    static final Lamp CEILING_LAMP = new Lamp(1, 0b1, new double[]{0, 0, 0, 0}, new double[][]{
            {-8, 24, 10, 16, 1, 15}, {1, 15, 10, 16, -8, 24}, {-4, 20, 10, 16, -4, 20}, {0, 16, 6.5, 10, 0, 16}});

    private LabyrinthLampData() {}
}
