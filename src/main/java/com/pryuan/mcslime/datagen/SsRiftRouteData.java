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
            "eNrVXeuqLEtS7rzVtS9r9ep122cf5zj+Fh3mr4j/fIJhEEQd8CVGFETwKUTmAqK+hYiIj+EfdRjHyxtsMyK+iMysrl691t77nEEO",
            "61RmVnVVxhf3yKzamw+br+e/r/y0ebf4+8KPm/d+2OzzMTXHKR/T5sbP+ejydX7za/lIf13+e5//ku83j1ePfhN82Dgf0R7ycVe1",
            "5TqZ4U/yU5/9dvO0+HvOs9jlmcV8fuvT6PLMArdnHN3o83m64y63A7fr2Qc7xvy0h3yka+7t6PI93dW2z22XnyftLR9Dfob0Q/7r",
            "cU/qd/k5NXW/B+oy7W7K9D9cOW7zU73nW21mH/MhcX/I/Qnj7mLfDY7vQiMpz2nmkRkjhKAglXI3bDyjNeZx4gtR4bnt+dhtTujT",
            "b/t8vLvap6e9ZiQ/3WW8XGxGBuvtyvjo8/8He1rMPbrPCYgTx1vEbxeIE1Vb/sX6cfYzHzN6Y74LozXys0cf+Q756Xk0rLa3mPeI",
            "eYcG99RgHowPXR4bcj8yLcc8lvWFeXn7Ee3ohevUPlw4BsZxxNOu4/iLV6JYo5e1jNuKnlwxAAvFTHsjX+mbdkYqzypAkvcsIRFo",
            "7vN1hOYWd4iOtG1r2AoftozrdZwidGfZznPPHLyMa8FR7t6iSvx1r0J2ZLvC6LK1uTc8Sf/cJlp/Ym04x/fR0Hyy1jFT6+2Ke0Ny",
            "ZHQielvWvgRc829IQnPr4B3L5mzoB+vNwHfmeUTDdV7gXWOWrW+DceDnluti1Zdzbf8c5RXMGb1z1JeWeB317FcM6Yl/Fdn6KeKO",
            "/zq346uJdrFV0e11JPcfDPHbBv+joXcS5NiSiR7M4JC2tpD8GZwQK6H8EjsxNbozvYETtYS/ZFES83z9XIS9XvKALXzFhYB7nMyP",
            "0rEHNygqCGcc2WU+JOMK48x+L1TyDq/kZr5GsFBubPGsIqvZtoLDwrORKfDZn9ScvDXrQhza9TIaIQH5TK8eyL0wJnNJPOIYp6Hi",
            "a+0RqNfDc6vnmCobKD4oGO+Ip4eP9ArrbeZQxkC9as0/z+2u4l3MsdUDR3+d8WyfOdOBb9vMV7r3BJ54tp0OfBvY5ydwbBS5YT4G",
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
