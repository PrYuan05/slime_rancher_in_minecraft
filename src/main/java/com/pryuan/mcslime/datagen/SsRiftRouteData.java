package com.pryuan.mcslime.datagen;

/**
 * SR2's way from the Flutter Gordo down to the Grey Labyrinth's gate, as blocks: zoneStrand_Area4's cellUnderBreach
 * and zoneStrandLabyrinthGate's cellEntryDoor (SR2 scene files) joined, turned (SR2 -z is template +x) and scaled
 * (0.35 across, 0.5 up), the open cave found by casting rays down each column (a surface facing up opens the cell
 * above it, one facing down closes it), then the way made walkable: a ramp out of the pit, a short corridor on into
 * the beam hall (sunk, with daises for the puzzle), one wall of rock across the hall at the beam door, the fallen wall
 * slabs over the deep pit straight into the gate; de-noised, then dressed after SR2 (lamps, pillars, fallen blocks,
 * vines, mushrooms, floating stones). Generated
 * by the strand-route voxelizer (shared notes: strand_route_voxel_2026-12-20.md); do not edit by hand.
 */
final class SsRiftRouteData {
    private SsRiftRouteData() {}

    static final int SX = 124, SY = 36, SZ = 50;
    /** Palette: index 0 leaves the cell unset (the terrain stays). */
    static final String[] PALETTE = {"", "minecraft:cave_air", "mcslime:ss_cave_rock", "mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone_pale", "mcslime:labyrinth_dusk_brick", "mcslime:ss_pink_sand", "minecraft:water", "mcslime:ss_blue_sand", "mcslime:starlight_blue_leaves", "mcslime:starlight_pink_leaves", "mcslime:labyrinth_stone_brick", "mcslime:labyrinth_lilac_brick", "mcslime:labyrinth_indigo_brick", "mcslime:ss_ruin_seam", "mcslime:ss_ruin_carving", "mcslime:ss_star_glow", "mcslime:labyrinth_lamp_bloom", "minecraft:amethyst_cluster[facing=up,waterlogged=false]", "minecraft:mushroom_stem", "mcslime:starlight_violet_leaves", "mcslime:rf_glow_vine[top=true]", "mcslime:rf_glow_vine[top=false]", "mcslime:ss_ruin_stone_rose", "mcslime:labyrinth_capsule_lamp[facing=north]", "mcslime:labyrinth_capsule_lamp[facing=south]", "mcslime:labyrinth_capsule_lamp[facing=east]", "mcslime:labyrinth_capsule_lamp[facing=west]"};
    /** (palette, run) byte pairs, x then z then y, deflated, base64. */
    static final String DATA = String.join("",
            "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",
            "ZePkrBD/O80jh3DOvQb0VOTDxDsbyKg8fCM/hju5sfz/4kTSzF1MET6R5EKO5CAtBvIuYo9BHsQS0XxtPq2hv52F9ouKxp/Tl87W",
            "q9zFQ2hsPtr7Z974Ammmor2m6mp3nusge3H73IAZoNf9b3WAy92vVR6SnWfF97q5Fofd+nfgn7fVlSEcEL/RNLrJc6hWJq/aq3tt",
            "zqTlTF/ZHjV3cs7jHqJqRhgpuD7rg0bT/eeT9KJvfQOfH3W78XjaX52iZXW3i9smFtE6tRvSUFaqVfvkfX34R0QfSxHr2yzF3398",
            "qfl7LZL2yvoLyLWqZqMfA+2JXRBinTrzKurWlBn7apctbLVkmf+ZWs3cfb6SCfqaHkT7IlCrnlULP8nqxLp9f4TZ7D7zrAVHt39P",
            "a7Rf/Xp7XkJrf1xp21nF/ystz9Iemro1/x1bw/ntKSqmPr/WthekQomJhNg4WZlKewiUdYuvlZff1XZxa1ldul099QdV968PfyuV",
            "vFELcLXSq0Ie5ssPlIUe+mHqn5aylnRgS7wFazttr0GcXLtzbf73n+lbv596+A/p73fhaX3Hz/3P/j+yQMDf");

    /** Decodes the cells: [x][y][z] palette indices. */
    static byte[][][] cells() {
        byte[] z;
        try {
            java.util.zip.Inflater inf = new java.util.zip.Inflater();
            inf.setInput(java.util.Base64.getDecoder().decode(DATA));
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            while (!inf.finished()) o.write(buf, 0, inf.inflate(buf));
            z = o.toByteArray();
        } catch (java.util.zip.DataFormatException e) {
            throw new IllegalStateException(e);
        }
        byte[][][] c = new byte[SX][SY][SZ];
        int i = 0;
        for (int p = 0; p < z.length; p += 2) for (int r = 0; r < (z[p + 1] & 0xFF); r++, i++) {
            int x = i / (SZ * SY), zz = (i / SY) % SZ, y = i % SY;
            c[x][y][zz] = z[p];
        }
        return c;
    }
}
