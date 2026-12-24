package com.pryuan.mcslime.block;

/** Where the parts of the Strand gate's arches and growths stand, written by docs/art_spec_v7/strand_gate/build_gate_parts.py with their models: change them there. */
public final class StrandGatePartsData {
    /** The great arch's bars from the cell at the middle of its circle (which lies half a block up in it, on its north side): along z, up. */
    public static final int[][] ARCH = {{-11, 0}, {-11, 1}, {-11, 2}, {-11, 3}, {-10, 5}, {-9, 6}, {-9, 7}, {-8, 8}, {-7, 9}, {-6, 9}, {-5, 10}, {-4, 10}, {-3, 10}, {-2, 11}, {-1, 11}, {1, 11}, {2, 10}, {3, 10}, {4, 10}, {5, 9}, {6, 9}, {7, 8}, {8, 7}, {9, 5}, {9, 4}, {10, 3}, {10, 2}, {10, 1}, {10, 0}};
    /** strand_bell_shrooms: its cells from the first, facing north: east, up, south. */
    public static final int[][] BELL = {{0, 0, 0}, {-1, 0, 0}, {0, 0, -1}, {1, 0, 0}, {0, 1, 0}, {1, 1, 0}, {0, 2, 0}};
    /** strand_shelf_shroom: its cells from the first, facing north: east, up, south. */
    public static final int[][] SHELF = {{0, 0, 0}, {0, 1, 0}, {0, 2, 0}, {-1, 2, 0}, {0, 2, -1}, {1, 2, 0}, {-1, 2, -1}, {1, 2, -1}};
    /** strand_tree: its cells from the first, facing north: east, up, south. */
    public static final int[][] TREE = {{0, 0, 0}, {0, 1, 0}, {0, 2, 0}, {0, 3, 0}, {0, 4, 0}, {-1, 4, 0}, {-1, 5, 0}, {0, 5, -1}, {0, 5, 1}, {1, 5, 0}, {0, 6, -2}, {0, 6, 2}, {2, 6, 0}, {-2, 6, -1}, {-2, 6, 1}, {2, 6, 1}};
    /** strand_roots: its cells from the first, facing north: east, up, south. */
    public static final int[][] ROOTS = {{0, 0, 0}, {0, 0, -1}, {0, -1, -1}, {0, -2, -2}, {0, -3, -2}, {0, -4, -2}, {1, -4, -2}, {0, -5, -2}, {1, -5, -1}, {0, -6, -2}, {2, -6, -1}, {0, -7, -2}, {1, -7, -1}, {0, -8, -2}, {1, -8, -1}, {0, -9, -2}, {0, -10, -2}};

    private StrandGatePartsData() {}
}
