package com.pryuan.mcslime.block;

/** Where the parts of the Ember gate's arch and dead tree stand, written by docs/art_spec_v7/ember_gate/build_gate_parts.py with their models: change them there. */
public final class EmberGatePartsData {
    /** The arch's nine bars from its middle at the height it springs from: along its span, up, along its depth (it is 2 deep). */
    public static final int[][] ARCH = {{-5, 0, 0}, {-5, 2, 0}, {-4, 3, 0}, {-2, 5, 0}, {0, 5, 0}, {2, 5, 0}, {4, 3, 0}, {5, 2, 0}, {6, 0, 0}};
    /** The wall's rims by size, each one's bars from the cell in the middle of its circle: along the wall, up. */
    public static final int[][][] RINGS = {
            {{-5, 0}, {-5, 1}, {-5, 3}, {-4, 4}, {-3, 5}, {-1, 5}, {0, 5}, {1, 5}, {3, 5}, {4, 4}, {5, 3}, {5, 1}, {5, 0}},
            {{-8, 0}, {-8, 2}, {-8, 3}, {-7, 5}, {-6, 6}, {-5, 7}, {-3, 8}, {-2, 8}, {0, 8}, {2, 8}, {3, 8}, {5, 7}, {6, 6}, {7, 5}, {8, 3}, {8, 2}, {8, 0}},
            {{-11, 0}, {-11, 2}, {-10, 3}, {-10, 5}, {-9, 6}, {-8, 8}, {-6, 9}, {-5, 10}, {-3, 10}, {-2, 11}, {0, 11}, {2, 11}, {3, 10}, {5, 10}, {6, 9}, {8, 8}, {9, 6}, {10, 5}, {10, 3}, {11, 2}, {11, 0}},
            {{-3, 0}, {-3, 1}, {-2, 2}, {-1, 3}, {0, 3}, {1, 3}, {2, 2}, {3, 1}, {3, 0}}};
    /** The dead tree's cells from its foot, facing north: east, up, south. */
    public static final int[][] TREE = {{0, 0, 0}, {0, 1, 0}, {0, 2, 0}, {0, 3, 0}, {2, 3, 0}, {0, 4, 0}, {2, 4, 0}, {0, 5, 0}, {-2, 5, 0}, {2, 5, 1}, {0, 6, 0}, {-2, 6, 0}, {0, 6, 2}, {0, 7, 0}, {0, 7, -1}, {0, 8, 0}, {0, 8, -2}, {0, 8, 2}, {0, 9, 0}};

    private EmberGatePartsData() {}
}
