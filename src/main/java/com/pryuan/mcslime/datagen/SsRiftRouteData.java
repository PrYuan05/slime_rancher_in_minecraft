package com.pryuan.mcslime.datagen;

/**
 * SR2's way from the Flutter Gordo down to the Grey Labyrinth's gate, as blocks: zoneStrand_Area4's cellUnderBreach
 * and zoneStrandLabyrinthGate's cellEntryDoor (SR2 scene files) joined, turned (SR2 -z is template +x) and scaled
 * (0.35 across, 0.5 up), the open cave found by casting rays down each column (a surface facing up opens the cell
 * above it, one facing down closes it), then the way made walkable: a ramp out of the pit, a short corridor on into
 * the beam hall, one wall of rock across the hall at the beam door, the fallen wall slabs over the deep pit. Generated
 * by the strand-route voxelizer (shared notes: strand_route_voxel_2026-12-20.md); do not edit by hand.
 */
final class SsRiftRouteData {
    private SsRiftRouteData() {}

    static final int SX = 124, SY = 36, SZ = 50;
    /** Palette: index 0 leaves the cell unset (the terrain stays). */
    static final String[] PALETTE = {"", "minecraft:cave_air", "mcslime:ss_cave_rock", "mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone_pale", "mcslime:ss_ruin_seam", "minecraft:sand", "minecraft:water", "mcslime:ss_blue_sand", "mcslime:starlight_blue_leaves", "mcslime:starlight_pink_leaves"};
    /** (palette, run) byte pairs, x then z then y, deflated, base64. */
    static final String DATA = String.join("",
            "eNrVXemKLUtW3jHluIeqXbumc8+1r+1v0ab/ivjPJ2gaQdQGX6JFQQSfQqQHEPUtRER8DP+oTdsOb3CM9a0hInLnrl11zrm3kUvd",
            "jIjMnRnrW/OKyDybD5uv57+v/LR5t/j7wo+b937Y7PMxNccpH9Pmxs/56PJ1fvNr+Uh/Xf57n/+S7zePV49+E3zYOB+lPeTjrmrz",
            "dTzDn+SnPvvt5mnx95xnscszi/n81qfR5ZkFtGc5utHn83THXW4HtOvZBzvG/LSHfKRr7u3o8j3d1bbPbZefx+0tjiE/g/sh//Vy",
            "T+p3+Tk1db8n1GXa3ZTpf7hy3Oaneo9bbWYf8yGhP+T+JOPuYt8NDnehkZTnNGNklhFCkJFKuRs2HmiNeZz4QlR4tD2O3eYkffpt",
            "n493V/v0tNeM5Ke7jJeLzchgvV0ZH33+/2BPi7lH9zkJ4sTxFvHbBeJE1Ra/WD/OfsYxozfmuwCtEc8efcQd8tPzaFhtb2Xeo8w7",
            "NLinBvNgfOjy2JD7EbQc81jWF/Dy9iPa0TPXqX24cAzAcZSnXcfxF69EsUYvaxnaih5fMQgWipn2Rlzpm3ZGKs8qiCTvISFR0Nzn",
            "6wjNrdwhOtK2rWHLfNgC1+s4RdGdZTvPPXPwMq4FR757iyrx170K2RF2BejC2twbnqR/bhOtP0EbzvF9NDSfrHXM1Hq74t6QHIFO",
            "lN4W2pcE1/wbktDcOngH2ZwN/WC9WfCdMY9ouM4LvGvMsvVtMA54brkuVn0+1/bPUV7BHOido760xOuoZ79iSE/4VYT1U8Qd/jq3",
            "w9VEO9uq6PY6kvsPhvhtg//R0DsxcrBkrAezcEhbW5H8WTjBVkL5xXZianRnegMnagl/yaIk8Hz9XBR7veQBLHzFhSD3OJkfpWMv",
            "3KCoIJxxZJf5kIwrwBl+L1TyLl7JzbiGsVBubOVZRVazbRUOM89GUOCzP6k5eWvWhTi063k0igTkM716IPfCGM8lYcQBp6Hia+0R",
            "qNeL51bPMVU2kH1QMN4RTw8f6RXW2+BQxkC9as0/j3ZX8S7m2OoB0V9nPNtnznTCt23mK917Ep542E4nfBvg85NwbGS5AR8DrGy0",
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
