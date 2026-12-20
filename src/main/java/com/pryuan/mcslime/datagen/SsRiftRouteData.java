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
    static final String[] PALETTE = {"", "minecraft:cave_air", "mcslime:ss_cave_rock", "mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone_pale", "mcslime:labyrinth_dusk_brick", "mcslime:ss_pink_sand", "minecraft:water", "mcslime:ss_blue_sand", "mcslime:starlight_blue_leaves", "mcslime:starlight_pink_leaves", "mcslime:labyrinth_stone_brick", "mcslime:labyrinth_lilac_brick", "mcslime:labyrinth_indigo_brick"};
    /** (palette, run) byte pairs, x then z then y, deflated, base64. */
    static final String DATA = String.join("",
            "eNrlXemqJUtWPhlTTpF7n2mfoapuD/pbtOm/Iv3PJ2iaBlEbfAlFQQSfQqTtBlHfQhoRH8M/atO2wxtcI9YUKyIz99mn6tS9DVIU",
            "J3fkFLHWF2uOyKsvrz7Pv2/N09W75v/7ebz6MA9Xh/TXV3+n9NdfXc9z+tul68zVr6e/+X9I/z+k/37urx5f/Guu7GyvutnR8ZD+",
            "LuoYr8Me/iS99XnurEstT+lvviL/NbONXeoNHo/016XrOri+m63NvVzSudRmh3QcZxe7sUv35Wu79DZuH5rf3WhifoKj1m4O6Und",
            "aOkNFuiAdyEt8jX1ce7xQxqnhbeFq9MMb4bfffqbfo+v/Z3f1wEVOugHtlno9Yn6F0p7+m/4On43jAyekHqnKf1DoHTM9HddNy0d",
            "XvGq45iobeD3CL/nzCV4owGa4LkBzk3quu6y9oHfg+0+HZv0jtw+q/ZuyaO1zLHUYuBKg1zDK4AafaaM/DZy7K/uVTs+tYfju/32",
            "4e3ac39zm03/3Ub7oNqW+vyY/w7NO+zAz79HRI52EwM3GxhACkW6++XjeZ7kOPFs9In3CYeOeTRCrzJ/jbxjKDzUbW67LVZUGAsV",
            "1piw+JZMA4d4yMjIlK3xkji+zD21G+HGLXKBno2YvPksbU7GiL+PFxxb4vao+no5t3+JkjX6JJtey++Wxy7LGWkRDkvLDn+ZR0KL",
            "kXm+aluIJ4bkwIFmhiVeH+ge5HRU/O9o/nuQ6xZlkeLCQJKr/wRuuWV1xaplJHRewvGas6ofG9wGFL+K493cgybZ4/oMsjJrMN2W",
            "+78ojnfWNxx/VHx9Use3xBujrj0pXo50fgB+YlukNgv8nPk56Z4Fjo8yb2fBQ7o22wV69gt/Z0LpmqPzLudbDvlNHlvVU32n22jn",
            "t9gz5/Z5voODYRsHSuOncW9jYYjdCgkx0VRzfoInONKOBQHdjLaUk9ZMY9JCNsvQA7emtgfF+5sNPNxWvLtXdw509aTaTuo4imTA",
            "38eFZkYas1FoKlJ9qqTRWDANltGnIGQ961+rE/wrUOHEOrgMGUXv3Rfbcsx2bkFHtsutlhbZniSULAkZfq54kRCQuYb6XcsCs4g2",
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
