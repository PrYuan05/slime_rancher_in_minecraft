package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.PlortStatuePartBlock;
import com.pryuan.mcslime.datagen.StoryStructureBuilder.TemplateGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

/**
 * SR2's plort doors out in the open that Ember Valley and Starlight Strand still lacked, each a site of its own with one
 * statue as big as SR2's, a 5 x 5 door and a small closed room with a treasure pod behind it (scene files zoneGorge_Area1
 * and 2, zoneStrand, zoneStrand_Area2 and 4):
 * <ul>
 *   <li>Batty (Ember): a door at the foot of a crag, its statue in a hollow of the cliff ten blocks over it, a band of
 *       rock climbing slantwise across the face to it;</li>
 *   <li>Angler (Ember): a pale brick ruin wall and a great arch leaping off it, the door up on a narrow terrace, the statue before the arch;</li>
 *   <li>Honey (Starlight): a fat round boulder with the door in its side, the statue out on a brow over it;</li>
 *   <li>Pink (Starlight): a low rock terrace, the statue on a plinth of old stone beside the door;</li>
 *   <li>Angler (Starlight): the door at the back of a cove between two arms of rock, the statue on a plinth beside it;</li>
 *   <li>Flutter (Starlight): a piece of the giant wall, framed blocks eight across, the door on a ledge half way up and the
 *       statue on the crown, a stair up the back;</li>
 *   <li>Hunter (Starlight): another piece of that wall, the door at its foot under a great round hole, the statue high on
 *       its shoulder, a stair up the back;</li>
 *   <li>Rock (Starlight's beach): the door in an old frame under the brow of a smooth round rock, the statue out before it
 *       on fallen blocks.</li>
 * </ul>
 * All are 33 x 33 with the ground at {@link #BASE}, their fronts toward template z- (the jigsaw turns them any way), on the
 * level pads {@code ArchipelagoTerrain.DOOR_PADS} lays for them.
 */
final class StoryDoorSites {
    static final int N = 33, BASE = 4;
    private static final String AIR = "minecraft:cave_air";
    private static final GordoHomes.Skin EMBER = new GordoHomes.Skin("mcslime:ember_grass", "minecraft:coarse_dirt", "mcslime:ember_boulder_rock",
            "mcslime:ember_boulder_rock_dark", "mcslime:ember_ash_rock", "mcslime:ev_amber_glow");
    private static final GordoHomes.Skin BLUE = new GordoHomes.Skin("mcslime:starlight_blue_grass", "mcslime:ss_blue_sand", "mcslime:ss_blue_rock",
            "mcslime:ss_cyan_rock", "mcslime:ss_blue_sand", "mcslime:ss_star_glow");
    private static final GordoHomes.Skin WHITE = new GordoHomes.Skin("mcslime:starlight_blue_grass", "mcslime:ss_blue_sand", "mcslime:ss_white_rock",
            "mcslime:ss_blue_rock", "mcslime:ss_blue_sand", "mcslime:ss_star_glow");
    private static final GordoHomes.Skin BEACH = new GordoHomes.Skin("mcslime:ss_blue_sand", "mcslime:ss_blue_sand", "mcslime:ss_blue_rock",
            "mcslime:ss_cyan_rock", "mcslime:ss_blue_sand", "mcslime:ss_star_glow");
    private static final String PALE = "mcslime:ss_ruin_stone_pale", STONE = "mcslime:ss_ruin_stone", ROSE = "mcslime:ss_ruin_stone_rose";
    private static final String CREAM = "mcslime:labyrinth_ember_brick", TRIM = "mcslime:labyrinth_rose_brick";

    private StoryDoorSites() {}

    static TemplateGrid build(String id, int layout) {
        return mirrored(plan(id, layout));
    }

    /**
     * The sites are written down as one draws them from the front, x+ to the right. Seen from outside, a template's front
     * (toward z-) has x+ on its left, so each is turned over left for right: SR2's statues then stand on their own side.
     */
    private static TemplateGrid mirrored(TemplateGrid g) {
        TemplateGrid out = new TemplateGrid(g.sx(), g.sy(), g.sz());
        for (int[] c : g.cellsOf("")) {
            String id = g.idAt(c[0], c[1], c[2]);
            if (id.startsWith("mcslime:plort_statue_part[x=")) {
                int at = "mcslime:plort_statue_part[x=".length();
                id = id.substring(0, at) + (2 - (id.charAt(at) - '0')) + id.substring(at + 1);
            } else if (id.contains("facing=east")) id = id.replace("facing=east", "facing=west");
            else if (id.contains("facing=west")) id = id.replace("facing=west", "facing=east");
            out.set(g.sx() - 1 - c[0], c[1], c[2], id, g.nbtAt(c[0], c[1], c[2]));
        }
        return out;
    }

    private static TemplateGrid plan(String id, int layout) {
        return switch (id) {
            case "ev_batty_door" -> battyCliff(layout);
            case "ev_angler_door" -> anglerRuin(layout);
            case "ss_honey_door" -> honeyBoulder(layout);
            case "ss_pink_door" -> pinkTerrace(layout);
            case "ss_angler_door" -> anglerCove(layout);
            case "ss_flutter_wall" -> flutterWall(layout);
            case "ss_hunter_door" -> hunterWall(layout);
            case "ss_rock_door" -> rockBrow(layout);
            default -> throw new IllegalArgumentException(id);
        };
    }

    // ------------------------------------------------------------------ the six sites

    private static TemplateGrid battyCliff(int layout) {
        TemplateGrid g = new TemplateGrid(N, 32, N);
        final int dx = 16, wz = 13, fy = BASE + 1;
        Crag c = new Crag(0xBA77L, EMBER, dx, wz, 12.5, 21, 9, 5, 5, 3);
        ground(g, EMBER, dx, wz);
        c.lay(g);
        boulder(g, EMBER, 0xBA71L, 5, wz + 6, 5.5, 13);
        boulder(g, EMBER, 0xBA72L, 28, wz + 9, 5, 15);
        boulder(g, EMBER, 0xBA73L, 4, wz - 2, 3.2, 4);
        // the door two deep in the rock, under the statue
        room(g, dx, fy, wz + 2, EMBER.floor(), EMBER.light());
        for (int a = -2; a <= 2; a++) for (int j = -1; j <= 4; j++) for (int z = wz; z < wz + 2; z++) g.set(dx + a, fy + j, z, j < 0 ? EMBER.floor() : AIR);
        StoryStructureBuilder.doorway(g, dx, fy, wz + 2, true, "gate:ev_batty_door", AIR);
        // the hollow in the cliff, round-roofed, its floor a lip of rock, and the band of rock climbing to it
        int sx = dx + new int[]{0, -1, 1}[layout], ny = fy + 10;
        for (int x = sx - 3; x <= sx + 3; x++) for (int z = wz - 2; z <= wz + 3; z++) {
            double r = Math.hypot((x - sx) / 3.4, (z - wz - 1) / 3.2);
            if (r <= 1.12) for (int y = ny - 3; y < ny; y++) if (r <= 1.12 - 0.22 * (ny - 1 - y)) g.set(x, y, z, EMBER.rock());
            for (int y = ny; y <= ny + 4; y++) if (Math.hypot((x - sx) / 2.9, Math.max(0, y - ny - 1.6) / 2.7) <= 1 && z <= wz + 2) g.set(x, y, z, AIR);
        }
        band(g, c, sx + 3, ny - 1, 1, EMBER.band(), EMBER.rock());
        statue(g, sx, ny, wz + 1, "batty", "gate:ev_batty_door", 15);
        slabs(g, dx, wz, 0xBA78L, TRIM);
        plants(g, 0xBA79L, dx, wz, "mcslime:ev_sun_daisy", "mcslime:ev_amber_tuft", "mcslime:ev_amber_tuft");
        return g;
    }

    private static TemplateGrid anglerRuin(int layout) {
        TemplateGrid g = new TemplateGrid(N, 34, N);
        final int dx = 22, wz = 15, fy = BASE + 7;
        ground(g, EMBER, 16, wz);
        // the hill the wall stands against, over the room behind the door
        new Crag(0xA471L, EMBER, dx + 1, wz + 3, 9, 17, 9, 7, 2, 3).lay(g);
        // the wall, four thick, in two stretches, its crown broken off toward the end in whole steps
        for (int x = 15; x <= 31; x++) {
            int top = BASE + (x <= 27 ? 21 : 13);
            for (int z = wz; z <= wz + 3; z++) for (int y = BASE - 3; y <= top; y++) g.set(x, y, z, y == top || y == fy - 1 ? TRIM : CREAM);
        }
        // its end by the arch runs back into the hill, lower and lower
        for (int z = wz + 4; z <= wz + 12; z++) for (int x = 15; x <= 16; x++) {
            int top = BASE + 18 - 3 * ((z - wz - 4) / 3);
            for (int y = BASE - 3; y <= top; y++) g.set(x, y, z, y == top || y == fy - 1 ? TRIM : CREAM);
        }
        // pillars standing one proud of it at the stretches' ends, a pale foot and head on each
        for (int px : new int[]{16, 29}) for (int x = px - 1; x <= px + 1; x++) {
            int top = BASE + (px == 16 ? 23 : 18);
            for (int z = wz - 1; z <= wz + 3; z++) for (int y = BASE - 3; y <= top; y++) if (z < wz || y > BASE + 12) g.set(x, y, z, y == top || y == top - 1 || y <= BASE + 1 ? TRIM : CREAM);
        }
        // blind windows over the door, one deep
        for (int x : new int[]{18, 19, 21, 22, 23, 25, 26}) {
            for (int y = BASE + 14; y < BASE + (Math.abs(x - dx) <= 1 ? 19 : 18); y++) g.set(x, y, wz, AIR);
            g.set(x, BASE + 13, wz, TRIM);
        }
        greatArch(g, wz);
        // the stumps of the colonnade that stood before it
        for (int[] q : new int[][]{{13, 3, 5}, {20, 2, 3}, {30, 4, 7}}) for (int x = q[0] - 1; x <= q[0] + 1; x++) for (int z = q[1] - 1; z <= q[1] + 1; z++)
            for (int y = BASE - 1; y <= BASE + q[2]; y++) g.set(x, y, z, y == BASE + 1 || y == BASE + q[2] && q[2] > 5 ? TRIM : CREAM);
        // the terrace before the door and its stair down to the front
        for (int x = 18; x <= 27; x++) for (int z = wz - 5; z < wz; z++) for (int y = BASE - 3; y < fy; y++) {
            if (y == fy - 1 && z == wz - 5 && x < 20) continue;     // a corner broken off
            g.set(x, y, z, y == fy - 1 ? TRIM : CREAM);
        }
        for (int k = 0; k < fy - 1 - BASE; k++) for (int x = 24; x <= 26; x++) {
            int z = wz - 6 - k, y = fy - 1 - k;
            for (int q = BASE - 3; q < y; q++) g.set(x, q, z, CREAM);
            g.set(x, y, z, "mcslime:labyrinth_ember_brick_stairs[facing=south]");
            for (int q = y + 1; q <= y + 3; q++) g.set(x, q, z, AIR);
        }
        // the doorway through the wall, framed in pale brick, and the room in the hill
        for (int a = -3; a <= 3; a++) for (int j = 0; j <= 5; j++) if (Math.abs(a) == 3 || j == 5) g.set(dx + a, fy + j, wz - 1, TRIM);
        for (int z = wz + 1; z <= wz + 3; z++) for (int a = -2; a <= 2; a++) for (int j = 0; j <= 4; j++) g.set(dx + a, fy + j, z, AIR);
        room(g, dx, fy, wz + 3, CREAM, EMBER.light());
        plainDoor(g, dx, fy, wz, "gate:ev_angler_door");
        int[] s = new int[][]{{8, 11}, {8, 9}, {7, 7}}[layout];
        plinth(g, s[0], BASE + 1, s[1], TRIM);
        statue(g, s[0], BASE + 2, s[1], "angler", "gate:ev_angler_door", 0);
        slabs(g, dx, wz - 5, 0xA472L, TRIM);
        plants(g, 0xA473L, dx, wz - 5, "mcslime:ev_teal_bell", "mcslime:ev_amber_tuft", "mcslime:ev_amber_tuft");
        return g;
    }

    private static TemplateGrid honeyBoulder(int layout) {
        TemplateGrid g = new TemplateGrid(N, 28, N);
        final int dx = 16, wz = 13, fy = BASE + 1;
        Crag c = new Crag(0x40E7L, WHITE, dx, wz, 12.5, 18, -1, 4, 9, 1);
        ground(g, WHITE, dx, wz);
        c.lay(g);
        boulder(g, WHITE, 0x40E1L, 6, wz + 8, 6, 11);
        boulder(g, WHITE, 0x40E2L, 28, wz + 11, 4.8, 8);
        boulder(g, WHITE, 0x40E3L, 5, wz - 3, 3.4, 4);
        room(g, dx, fy, wz, WHITE.floor(), WHITE.light());
        StoryStructureBuilder.doorway(g, dx, fy, wz, true, "gate:ss_honey_door", AIR);
        // the brow over the door: a tongue of rock four out, thin at its lip; the statue looks out from it
        int sx = dx + new int[]{0, 1, -1}[layout], ny = fy + 8;
        for (int x = sx - 5; x <= sx + 5; x++) for (int z = wz - 5; z <= wz + 3; z++) {
            double r = Math.hypot((x - sx) / 4.3, Math.min(0, z - wz) / 5.0);
            for (int y = ny - 3; y < ny; y++) if (r <= 1 - 0.24 * (ny - 1 - y) && y > fy + 4) g.set(x, y, z, y == ny - 1 ? WHITE.top() : WHITE.rock());
            if (r <= 1 && z < wz + 1) for (int y = ny; y <= ny + 3; y++) g.set(x, y, z, AIR);
        }
        band(g, c, sx + 4, ny - 1, 1, WHITE.band(), WHITE.rock());
        statue(g, sx, ny, wz - 2, "honey", "gate:ss_honey_door", 15);
        slabs(g, dx, wz, 0x40E8L, PALE);
        plants(g, 0x40E9L, dx, wz, "mcslime:starlight_glow_shroom_blue", "mcslime:ss_blue_tuft", "mcslime:ss_blue_tuft");
        return g;
    }

    private static TemplateGrid pinkTerrace(int layout) {
        TemplateGrid g = new TemplateGrid(N, 34, N);
        final int dx = 14, wz = 16, fy = BASE + 3;
        ground(g, BLUE, dx + 2, wz);
        new Crag(0x9148L, BLUE, dx + 1, wz, 12, 17, 8, 5, 5, 3).lay(g);
        boulder(g, BLUE, 0x9141L, 27, wz + 6, 5, 9);
        boulder(g, BLUE, 0x9142L, 5, wz + 9, 4.5, 12);
        // the terrace: two low steps of rock, grass on top, wide enough for the door and the statue side by side
        for (int x = 1; x < N - 1; x++) for (int z = 4; z <= wz + 5; z++) {
            double e = Math.hypot((x - dx - 3) / 12.5, Math.min(0, z - wz + 2) / 8.5) + 0.05 * GordoHomes.noise(0x9149L, x / 3.0, 0.5, z / 3.0);
            int top = BASE + (e <= 0.8 ? 2 : e <= 1 ? 1 : 0);
            if (top == BASE || g.idAt(x, BASE + 3, z) != null && !g.idAt(x, BASE + 3, z).equals(GordoHomes.AIR)) continue;
            for (int y = BASE - 1; y <= top; y++) g.set(x, y, z, y == top ? BLUE.top() : BLUE.rock());
        }
        room(g, dx, fy, wz, BLUE.floor(), BLUE.light());
        StoryStructureBuilder.doorway(g, dx, fy, wz, true, "gate:ss_pink_door", AIR);
        slabs(g, dx, wz, 0x914AL, PALE, fy - 1);
        int[] s = new int[][]{{dx + 7, wz - 4}, {dx + 7, wz - 6}, {dx + 8, wz - 5}}[layout];
        plinth(g, s[0], fy, s[1], PALE);
        statue(g, s[0], fy + 1, s[1], "pink", "gate:ss_pink_door", 0);
        // the giant dead tree: a trunk broken off behind the rock, and a log of it bending down past the statue into the ground
        log(g, 0x914CL, BLUE.top(), new double[][]{{6, BASE - 2, 24, 4.6}, {6.5, BASE + 8, 24, 3.8}, {7.5, BASE + 18, 24.5, 3.3}, {8, BASE + 24, 25, 3.0}});
        log(g, 0x914DL, BLUE.top(), new double[][]{{22, BASE + 6, 29, 3.0}, {25, BASE + 10.5, 23, 3.0}, {27.5, BASE + 10, 15, 2.8}, {28, BASE + 5, 8, 2.5}, {28, BASE - 3, 4.5, 2.4}});
        plants(g, 0x914BL, dx, wz, "mcslime:starlight_glow_shroom_pink", "mcslime:ss_blue_tuft", "mcslime:ss_blue_tuft");
        return g;
    }

    private static TemplateGrid anglerCove(int layout) {
        TemplateGrid g = new TemplateGrid(N, 30, N);
        final int dx = 16, wz = 17, fy = BASE + 1;
        ground(g, BLUE, dx, wz);
        Crag c = new Crag(0xA47CL, BLUE, dx, wz, 15, 20, 9, 9, 2, 3);
        c.lay(g);
        // the two arms of rock reaching out either side of the cove, lower toward their ends
        for (int x = 1; x < N - 1; x++) for (int z = 5; z < N - 4; z++) for (int side = -1; side <= 1; side += 2) {
            double across = (x - dx - side * (12.2 + 0.5 * GordoHomes.noise(0xA47DL, z / 3.0, side, 0.5))) / 3.4, along = (wz - z) / 11.0;
            double e = across * across + Math.pow(Math.max(0, along), 3);
            if (e > 1 || z > wz + 3) continue;
            int top = BASE + (int) Math.round((side < 0 ? 13 : 10) * Math.sqrt(1 - e) + 0.9 * GordoHomes.noise(0xA47EL, x / 3.0, 1.5, z / 3.0));
            for (int y = BASE - 3; y <= top; y++) if (g.idAt(x, y, z) == null || !g.idAt(x, y, z).startsWith("mcslime:ss_") || y <= BASE) g.set(x, y, z, y == top ? BLUE.top() : GordoHomes.rockAt(0xA47CL, BLUE, x, y, z));
        }
        room(g, dx, fy, wz, BLUE.floor(), BLUE.light());
        StoryStructureBuilder.doorway(g, dx, fy, wz, true, "gate:ss_angler_door", AIR);
        slabs(g, dx, wz, 0xA47FL, PALE);
        int[] s = new int[][]{{dx + 6, wz - 5}, {dx - 6, wz - 5}, {dx + 6, wz - 7}}[layout];
        plinth(g, s[0], fy, s[1], PALE);
        statue(g, s[0], fy + 1, s[1], "angler", "gate:ss_angler_door", 0);
        plants(g, 0xA470L, dx, wz, "mcslime:starlight_glow_shroom_blue", "mcslime:ss_blue_tuft", "mcslime:ss_blue_tuft");
        return g;
    }

    /** The Flutter wall's blocks: eight across, their height in blocks and how far the front of each stands out (bottom up). */
    private static final int[][] WALL_OUT = {{1, 0}, {4, 0, 1}, {2, 0, 2}, {0, 2, 3}};

    private static TemplateGrid flutterWall(int layout) {
        TemplateGrid g = new TemplateGrid(N, 36, N);
        final int z0 = 14, back = 22, dx = 12, fy = BASE + 9;
        ground(g, BLUE, 16, z0);
        for (int c = 0; c < 4; c++) for (int r = 0; r < WALL_OUT[c].length; r++) {
            String fill = (c * 5 + r * 3) % 4 == 0 ? ROSE : STONE;
            int x0 = c * 8, y0 = BASE + r * 8, front = z0 - WALL_OUT[c][r];
            for (int x = x0; x <= x0 + 8; x++) for (int y = r == 0 ? BASE - 3 : y0; y <= y0 + 8; y++) for (int z = front; z <= back; z++) {
                int edges = (x == x0 || x == x0 + 8 ? 1 : 0) + (y == y0 || y == y0 + 8 ? 1 : 0) + (z == front || z == back ? 1 : 0);
                boolean top = y == y0 + 8 && r == WALL_OUT[c].length - 1;
                if (edges < 2 && PALE.equals(g.idAt(x, y, z))) continue;     // a neighbour's frame
                g.set(x, y, z, edges >= 2 ? PALE : top ? BLUE.top() : fill);
            }
        }
        // the steps up to the door's ledge, along the foot of the first block, and the long stair up the back
        for (int k = 0; k < 8; k++) for (int z = z0 - 4; z <= z0 - 2; z++) step(g, 7 - k, BASE + 7 - k, z);
        for (int k = 0; k < 24; k++) for (int z = back + 1; z <= back + 2; z++) step(g, 1 + k, BASE + 1 + k, z);
        room(g, dx, fy, z0, PALE, BLUE.light());
        for (int x = dx - 3; x <= dx + 3; x++) for (int z = z0 - 4; z < z0; z++) for (int y = fy; y <= fy + 4; y++) g.set(x, y, z, AIR);
        plainDoor(g, dx, fy, z0, "gate:ss_flutter_wall");
        int[] s = new int[][]{{28, z0 - 1}, {27, z0 - 1}, {20, z0 - 1}}[layout];
        statue(g, s[0], BASE + 25, s[1], "flutter", "gate:ss_flutter_wall", 0);
        // two blocks fallen from the crown, half sunk in the grass
        fallen(g, 25, 5, 5, ROSE);
        fallen(g, 19, 2, 3, STONE);
        plants(g, 0xF1A9L, dx, z0 - 5, "mcslime:starlight_glow_shroom_pink", "mcslime:ss_blue_tuft", "mcslime:ss_blue_tuft");
        return g;
    }

    private static TemplateGrid hunterWall(int layout) {
        TemplateGrid g = new TemplateGrid(N, 40, N);
        final int z0 = 14, back = 21, dx = 12, fy = BASE + 1, hx = 16, hy = BASE + 24;
        ground(g, BLUE, 16, z0);
        // the framed blocks: {x0, y0, x1, y1, how far the front stands out, rose}; the middle one is sixteen across with the hole in it
        for (int[] b : new int[][]{{0, -8, 8, 8, 1, 0}, {0, 8, 8, 16, 0, 1}, {8, -8, 16, 8, 0, 0}, {16, -8, 24, 8, 0, 0}, {8, 8, 16, 16, 0, 0}, {16, 8, 24, 16, 0, 1},
                {24, -8, 32, 8, 2, 1}, {24, 8, 32, 16, 3, 0}, {8, 16, 24, 32, 0, 0}}) {
            int y0 = BASE + b[1], y1 = BASE + b[3], front = z0 - b[4];
            boolean top = b[3] == 32 || b[3] == 16 && (b[0] == 0 || b[0] == 24);
            for (int x = b[0]; x <= b[2]; x++) for (int y = Math.max(BASE - 3, y0); y <= y1; y++) for (int z = front; z <= back; z++) {
                int edges = (x == b[0] || x == b[2] ? 1 : 0) + (y == y0 || y == y1 ? 1 : 0) + (z == front || z == back ? 1 : 0);
                if (edges < 2 && PALE.equals(g.idAt(x, y, z))) continue;     // a neighbour's frame
                double hole = b[3] == 32 ? Math.hypot(x - hx, y - hy) : 99;
                if (hole < 5.4) {
                    g.set(x, y, z, AIR);
                    continue;
                }
                // SR2's quarter circles let into the block beside the hole's foot
                double arc = b[0] == 8 && b[1] == 8 && z == front ? Math.hypot(x - 8, y - y1) : 99;
                g.set(x, y, z, edges >= 2 || hole < 6.5 && edges == 1 || arc < 2.6 || Math.abs(arc - 5) < 0.72 ? PALE : top && y == y1 ? BLUE.top() : b[5] == 1 ? ROSE : STONE);
            }
        }
        // a half-round pillar up the front between the hole and the statue's block
        for (int x = 18; x <= 24; x++) for (int z = z0 - 4; z < z0; z++) {
            double r = Math.hypot(x - 21, z - z0);
            if (r > 3.5) continue;
            for (int y = BASE - 3; y <= BASE + 20; y++) g.set(x, y, z, y == BASE + 20 ? BLUE.top() : Math.floorMod(y - BASE, 8) == 0 || y == BASE + 19 ? PALE : STONE);
        }
        room(g, dx, fy, z0, PALE, BLUE.light());
        plainDoor(g, dx, fy, z0, "gate:ss_hunter_door");
        // the long stair up the back to the statue's block
        for (int k = 0; k < 19; k++) for (int z = back + 1; z <= back + 2; z++) step(g, 9 + k, BASE + Math.min(16, 1 + k), z);
        int sx = new int[]{28, 27, 29}[layout];
        statue(g, sx, BASE + 17, z0 - 1, "hunter", "gate:ss_hunter_door", 0);
        fallen(g, 3, 4, 4, STONE);
        boulder(g, BLUE, 0x4A7EL, 27.5, 6.5, 3.4, 4);
        boulder(g, BLUE, 0x4A7FL, 23.5, 3.5, 2.2, 2);
        slabs(g, dx, z0, 0x4A80L, PALE);
        plants(g, 0x4A81L, dx, z0, "mcslime:starlight_glow_shroom_pink", "mcslime:ss_blue_tuft", "mcslime:ss_blue_tuft");
        return g;
    }

    private static TemplateGrid rockBrow(int layout) {
        TemplateGrid g = new TemplateGrid(N, 26, N);
        final int dx = 16, wz = 16, fy = BASE + 1;
        ground(g, BEACH, dx, wz);
        new Crag(0x40CCL, BLUE, dx, wz, 12.5, 15, -1, 5, 6, 1).lay(g);
        boulder(g, BLUE, 0x40CDL, 27.5, wz + 1, 5, 10);
        boulder(g, WHITE, 0x40CEL, 4.5, wz + 2, 4.6, 8);
        boulder(g, BLUE, 0x40CFL, 3.5, wz - 5, 2.6, 3);
        // the brow: a smooth lens of rock leaning out over the door
        for (int x = 0; x < N; x++) for (int y = fy + 5; y < 26; y++) for (int z = wz - 8; z <= wz + 4; z++) {
            double e = sq((x - dx) / 10.5) + sq((z - wz - 2) / 8.0) + sq((y - fy - 9.5) / 4.6);
            if (e > 1) continue;
            boolean top = sq((x - dx) / 10.5) + sq((z - wz - 2) / 8.0) + sq((y + 1 - fy - 9.5) / 4.6) > 1 && y > fy + 9;
            String was = g.idAt(x, y, z);
            if (was == null || StoryStructureBuilder.isOpen(was)) g.set(x, y, z, top ? BLUE.top() : GordoHomes.rockAt(0x40D0L, BLUE, x, y, z));
        }
        // the old frame round the door: two posts and a lintel, a broken block at either foot
        room(g, dx, fy, wz, PALE, BLUE.light());
        for (int a = -3; a <= 3; a++) for (int j = 0; j <= 5; j++) for (int z = wz - 1; z <= wz; z++) if (Math.abs(a) == 3 || j == 5) g.set(dx + a, fy + j, z, j == 5 ? PALE : STONE);
        g.set(dx - 4, fy, wz - 1, PALE);
        g.set(dx + 4, fy, wz - 1, PALE);
        g.set(dx + 4, fy + 1, wz - 1, STONE);
        plainDoor(g, dx, fy, wz, "gate:ss_rock_door");
        // the statue out before it on two fallen blocks, the lower one the way up
        int[] s = new int[][]{{24, 7}, {25, 8}, {8, 7}}[layout];
        int side = s[0] > dx ? -1 : 1;
        block(g, s[0] + side * 4, s[1], 1, 1, ROSE);
        block(g, s[0], s[1], 2, 2, STONE);
        statue(g, s[0], BASE + 3, s[1], "rock", "gate:ss_rock_door", 0);
        slabs(g, dx, wz, 0x40D1L, PALE);
        return g;
    }

    private static double sq(double v) {
        return v * v;
    }

    /** A framed block sunk in the ground: {@code half} blocks each way from (cx, cz), its top {@code high} over the ground. */
    private static void block(TemplateGrid g, int cx, int cz, int half, int high, String fill) {
        for (int x = cx - half; x <= cx + half; x++) for (int z = cz - half; z <= cz + half; z++) for (int y = BASE - 1; y <= BASE + high; y++) {
            int edges = (Math.abs(x - cx) == half ? 1 : 0) + (Math.abs(z - cz) == half ? 1 : 0) + (y == BASE + high ? 1 : 0);
            g.set(x, y, z, edges >= 2 ? PALE : fill);
        }
    }

    // ------------------------------------------------------------------ parts

    private static void step(TemplateGrid g, int x, int y, int z) {
        for (int q = BASE - 1; q < y; q++) g.set(x, q, z, STONE);
        g.set(x, y, z, PALE);
        for (int q = y + 1; q <= y + 3; q++) if (g.idAt(x, q, z) != null) g.set(x, q, z, AIR);
    }

    private static void fallen(TemplateGrid g, int x0, int z0, int size, String fill) {
        for (int x = 0; x < size; x++) for (int y = 0; y < size; y++) for (int z = 0; z < size; z++) {
            int edges = (x % (size - 1) == 0 ? 1 : 0) + (y % (size - 1) == 0 ? 1 : 0) + (z % (size - 1) == 0 ? 1 : 0);
            g.set(x0 + x, BASE - 1 + y, z0 + z, edges >= 2 ? PALE : fill);
        }
    }

    /** The grass before the rock: a level apron, room to walk over it. */
    private static void ground(TemplateGrid g, GordoHomes.Skin skin, int dx, int wz) {
        for (int x = 1; x < N - 1; x++) for (int z = 0; z <= wz + 1; z++) {
            if (Math.hypot((x - dx) / 14.0, (z - wz) / 12.0) + 0.12 * GordoHomes.noise(0x6A5L + dx, x / 3.0, 0.5, z / 3.0) > 1) continue;
            g.set(x, BASE, z, skin.top());
            for (int y = BASE - 2; y < BASE; y++) g.set(x, y, z, skin.sub());
            for (int y = BASE + 1; y <= BASE + 4; y++) g.set(x, y, z, GordoHomes.AIR);
        }
    }

    /**
     * A rounded rock with a sheer front at z {@code wz}, flat for {@code flat} blocks either side of the door and curving
     * back beyond by up to {@code round}. {@code drop} is how much lower its edges are than its middle; -1 a round dome. Its
     * top lies in shelves {@code step} high (1: smooth), the higher side toward x-.
     */
    private record Crag(long seed, GordoHomes.Skin skin, int dx, int wz, double half, int high, int drop, int flat, double round, int step) {
        int face(int x) {
            int a = Math.abs(x - dx);
            if (a <= flat) return wz;
            double t = (a - flat) / (half - flat);
            return wz + (int) Math.round(round * t * t + 0.8 * GordoHomes.noise(seed, x / 3.0, 0.5, 0.5));
        }

        int top(int x, int z) {
            double e = Math.hypot(Math.abs(x - dx) / half, Math.max(0, (z - wz) / (double) (N - 2 - wz) - 0.35) / 0.65) + 0.09 * GordoHomes.noise(seed + 2, x / 3.5, 3.5, z / 3.5);
            if (e > 1) return -1;
            double h = drop < 0 ? high * Math.sqrt(Math.max(0, 1 - e * e)) : high - drop * e * e;
            if (step == 1) return BASE + (int) Math.round(h + 1.1 * GordoHomes.noise(seed, x / 4.0, 1.5, z / 4.0));
            // its back runs down into the ground instead of ending in a wall
            double back = Math.max(0, z - wz - 8) / (double) (N - 10 - wz);
            h += 3.0 * GordoHomes.noise(seed, x / 7.0, 1.5, z / 7.0) - 1.5 * (x - dx) / half - (high - drop - 1) * back * back;
            return BASE + Math.max(1, step * (int) Math.round(h / step) + (GordoHomes.noise(seed + 1, x / 4.0, 2.5, z / 4.0) > 0.45 ? 1 : 0));
        }

        /** The middle one of the tops round this column. */
        private int settled(int x, int z) {
            int[] near = new int[25];
            for (int k = 0; k < 25; k++) near[k] = Math.max(BASE, top(x + k % 5 - 2, Math.max(face(x), z + k / 5 - 2)));
            java.util.Arrays.sort(near);
            return near[12];
        }

        void lay(TemplateGrid g) {
            for (int x = 1; x < N - 1; x++) for (int z = face(x); z < N - 1; z++) {
                if (top(x, z) < 0) continue;
                int top = top(x, z), deep = z - face(x);
                if (step > 1) {     // nothing narrower than three blocks stands up over its shelf
                    top = BASE;
                    for (int k = -2; k <= 0; k++) top = Math.max(top, Math.min(settled(x + k, z), Math.min(settled(x + k + 1, z), settled(x + k + 2, z))));
                }
                for (int y = BASE - 3; y <= top; y++) {
                    // over the door the face is worn into shallow layers, up to two deep
                    if (step > 1 && deep < 2 && y > BASE + 8 && deep < Math.round(1.0 + 1.9 * GordoHomes.noise(seed + 5, x / 5.0, y / 2.6, 0.5))) continue;
                    g.set(x, y, z, y == top ? skin.top() : GordoHomes.rockAt(seed, skin, x, y, z));
                }
            }
        }
    }

    /** A rounded rock leaning on a site's crag: {@code r} across the middle, {@code high} over the ground. It only adds to what stands there. */
    private static void boulder(TemplateGrid g, GordoHomes.Skin skin, long seed, double cx, double cz, double r, int high) {
        for (int x = 0; x < N; x++) for (int z = 0; z < N; z++) {
            double e = Math.hypot(x - cx, z - cz) / r + 0.10 * GordoHomes.noise(seed, x / 2.5, 0.5, z / 2.5);
            if (e >= 1) continue;
            int top = BASE + (int) Math.round(high * Math.pow(1 - Math.pow(e, 3), 0.7));
            for (int y = BASE - 2; y <= top; y++) {
                String was = g.idAt(x, y, z);
                if (y <= BASE || was == null || StoryStructureBuilder.isOpen(was) || was.equals(skin.top()))
                    g.set(x, y, z, y == top && high > 5 ? skin.top() : GordoHomes.rockAt(seed, skin, x, y, z));
            }
        }
    }

    /** A few plants on the open ground before a site, clear of the way to its door and of the statue's view. */
    private static void plants(TemplateGrid g, long seed, int dx, int wz, String... kinds) {
        for (int x = 1; x < N - 1; x++) for (int z = 1; z < wz; z++) {
            String under = g.idAt(x, BASE, z), at = g.idAt(x, BASE + 1, z);
            if (Math.abs(x - dx) <= 3 || under == null || !under.contains("grass") || at != null && !at.equals(GordoHomes.AIR)) continue;
            double h = GordoHomes.hash(seed, x, 0, z);
            if (h < 0.16) g.set(x, BASE + 1, z, kinds[(int) (h / 0.16 * kinds.length)]);
        }
    }

    /** A band of rock two wide climbing slantwise across the crag's face, from the ground up to (x, y), one down for each block out. */
    private static void band(TemplateGrid g, Crag c, int x0, int y0, int dir, String top, String under) {
        for (int x = x0, y = y0 - 1; y > BASE && x > 0 && x < N - 1; x += dir, y--) {
            int a = Math.min(c.face(x), c.face(x - dir)) - 2, b = Math.max(c.face(x), c.face(x - dir)) + 2;
            for (int z = a; z <= b; z++) {
                for (int q = Math.max(BASE, y - 3); q <= y; q++) g.set(x, q, z, q == y ? top : under);
                if (z < c.face(x)) for (int q = y + 1; q <= y + 3; q++) g.set(x, q, z, AIR);
            }
        }
    }

    /** The closed room behind a door whose slab is at z {@code wz}: 7 x 4 x 5, two lights, a treasure pod. */
    private static void room(TemplateGrid g, int dx, int fy, int wz, String floor, String light) {
        for (int x = dx - 3; x <= dx + 3; x++) for (int z = wz + 1; z <= wz + 4; z++) {
            g.set(x, fy - 1, z, floor);
            for (int y = fy; y <= fy + 4; y++) g.set(x, y, z, AIR);
        }
        g.set(dx - 3, fy + 4, wz + 4, light);
        g.set(dx + 3, fy + 4, wz + 4, light);
        g.set(dx, fy, wz + 3, "mcslime:treasure_pod");
    }

    /**
     * SR2's great arch leaping off the wall on the statue's side, its crown twelve over the ground and a road seven thick on
     * it, as there; half as wide (twelve inside, x 3-14) so that it fits the box. The road breaks off past its far pier.
     */
    private static void greatArch(TemplateGrid g, int wz) {
        final double cx = 9, in = 6;
        final int spring = 6, road = 19;
        for (int x = 0; x <= 14; x++) for (int up = -3; up <= road; up++) {
            double run = Math.abs(x + 0.5 - cx), h = up - 0.5 - spring, r = up <= spring ? run : Math.hypot(run, h);
            boolean ring = r >= in && r < in + 1.5, top = up == road, foot = x < 3 && (up == spring || up == 1);
            if (up > road - (x == 0 ? 4 : x == 1 ? 2 : 0) || r < in && up < 1) continue;    // the road's broken end, in steps
            String cell = top || ring && up > spring || foot ? TRIM : CREAM;
            if (r < in) cell = r < in - 0.6 || up <= spring || run > 5.2 ? AIR : run < 3 ? "mcslime:labyrinth_ember_brick_slab[type=top]"
                    : "mcslime:labyrinth_ember_brick_stairs[facing=" + (x < cx ? "west" : "east") + ",half=top]";
            for (int z = wz; z <= wz + 3; z++) g.set(x, BASE + up, z, cell);
            if (r >= in && (top || ring && up > spring || foot)) g.set(x, BASE + up, wz - 1, TRIM);
        }
        for (int x = 3; x <= 14; x++) for (int z : new int[]{wz - 1, wz + 3}) g.set(x, BASE + road + 1, z, TRIM);
    }

    /**
     * A length of giant dead tree along a smooth line through {@code path} {x, y, z, radius}: bark, with the strand's grass
     * grown over its back where that is not too steep. An upright one is broken off at the top, higher on one side. Only open cells are taken.
     */
    private static void log(TemplateGrid g, long seed, String grass, double[][] path) {
        java.util.Map<Long, String> bark = new java.util.LinkedHashMap<>();
        java.util.Set<Long> back = new java.util.HashSet<>();
        double[] first = path[0], last = path[path.length - 1];
        boolean upright = last[1] - first[1] > 15;
        for (int i = 0; i + 1 < path.length; i++) for (int k = 0; k < 40; k++) {
            double[] at = curve(path, i, k / 40.0), next = curve(path, i, k / 40.0 + 0.02);
            double tx = next[0] - at[0], ty = next[1] - at[1], tz = next[2] - at[2], len = Math.sqrt(tx * tx + ty * ty + tz * tz);
            String axis = Math.abs(ty) >= Math.max(Math.abs(tx), Math.abs(tz)) ? "y" : Math.abs(tx) > Math.abs(tz) ? "x" : "z";
            int reach = (int) Math.ceil(at[3]) + 1;
            for (int x = (int) at[0] - reach; x <= at[0] + reach; x++) for (int y = (int) at[1] - reach; y <= at[1] + reach; y++) for (int z = (int) at[2] - reach; z <= at[2] + reach; z++) {
                if (x < 0 || y < 1 || z < 0 || x >= N || z >= N || y >= 34) continue;
                double a = x - at[0], b = y - at[1], c = z - at[2], along = (a * tx + b * ty + c * tz) / len;
                if (Math.abs(along) > 0.8 || upright && y > last[1] - 1 - 0.45 * (x - last[0])) continue;
                double off = Math.sqrt(Math.max(0, a * a + b * b + c * c - along * along));
                if (off > at[3] + 0.35 * GordoHomes.noise(seed, x / 2.5, y / 5.0, z / 2.5)) continue;
                bark.putIfAbsent(BlockPos.asLong(x, y, z), axis);
                if (Math.abs(ty) / len < 0.6) back.add(BlockPos.asLong(x, y, z));
            }
        }
        bark.forEach((key, axis) -> {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            String was = g.idAt(x, y, z);
            if (was != null && !StoryStructureBuilder.isOpen(was) && !was.equals(grass)) return;
            boolean over = back.contains(key) && !bark.containsKey(BlockPos.asLong(x, y + 1, z));
            g.set(x, y, z, over ? grass : "mcslime:ss_mangrove_wood[axis=" + axis + "]");
        });
    }

    /** The point at {@code t} (0-1) of stretch {@code i}, on a curve through all of them (Catmull-Rom). */
    private static double[] curve(double[][] p, int i, double t) {
        double[] a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(p.length - 1, i + 2)], out = new double[4];
        for (int k = 0; k < 4; k++) out[k] = 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
        return out;
    }

    /** A 5 x 5 door in a dressed wall: no rock round it (see {@code StoryStructureBuilder.doorway}). */
    private static void plainDoor(TemplateGrid g, int x, int y, int z, String gate) {
        for (int a = -2; a <= 2; a++) for (int j = 0; j <= 4; j++) g.set(x + a, y + j, z, AIR);
        g.set(x, y, z, "mcslime:plort_door[axis=x]", StoryStructureBuilder.doorNbt(gate));
    }

    /** The SR2-sized statue whose own block stands at (x, y, z), facing the site's front. */
    private static void statue(TemplateGrid g, int x, int y, int z, String species, String gate, int tilt) {
        CompoundTag nbt = StoryStructureBuilder.statueNbt(species, gate, species, species);
        nbt.putFloat("Scale", PlortStatuePartBlock.SCALE);
        if (tilt != 0) nbt.putFloat("Tilt", tilt);
        g.set(x, y, z, "mcslime:plort_statue[facing=north]", nbt);
        StoryStructureBuilder.statueBody(g, x, y, z, "north", null);
    }

    /** A plinth five across and one high under a statue, standing on the ground. */
    private static void plinth(TemplateGrid g, int x, int y, int z, String block) {
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
            if (Math.abs(a) == 2 && Math.abs(b) == 2) continue;
            for (int q = BASE - 1; q <= y; q++) if (q == y || g.idAt(x + a, q, z + b) == null || StoryStructureBuilder.isOpen(g.idAt(x + a, q, z + b))) g.set(x + a, q, z + b, block);
        }
    }

    private static void slabs(TemplateGrid g, int dx, int wz, long seed, String block) {
        slabs(g, dx, wz, seed, block, BASE);
    }

    /** Broken old paving let into the ground before a door, whole near it and thinning out: slabs two across. */
    private static void slabs(TemplateGrid g, int dx, int wz, long seed, String block, int y) {
        for (int x = dx - 3; x <= dx + 3; x++) for (int z = wz - 6; z < wz; z++) {
            double keep = 1.05 - 0.15 * (wz - 1 - z);
            if (GordoHomes.hash(seed, Math.floorDiv(x, 2), 0, Math.floorDiv(z, 2)) < keep && g.idAt(x, y, z) != null && !StoryStructureBuilder.isOpen(g.idAt(x, y, z))) g.set(x, y, z, block);
        }
    }
}
