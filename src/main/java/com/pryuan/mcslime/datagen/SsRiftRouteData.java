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
            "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");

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
