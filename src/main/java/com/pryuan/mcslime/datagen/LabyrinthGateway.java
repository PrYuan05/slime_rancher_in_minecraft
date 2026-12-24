package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.world.gateway.RainbowArch;
import net.minecraft.nbt.CompoundTag;

import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_DRESSED;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_ROCK;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_WEATHERED;

/**
 * SR2's two ways into the Grey Labyrinth (behind the Boom Gordo in Ember Valley, behind the Flutter Gordo in Starlight
 * Strand): a beam puzzle whose receiver opens a beam door, and behind the door, in a rough rock chamber, the rainbow
 * arch with the 3 x 3 portal in front of it. The door, the arch's rainbow and the portal all share the receiver's flag.
 * All stone here is the ruin markers, so each zone's {@code LocalStoneProcessor} dresses it in its own rock.
 */
final class LabyrinthGateway {
    /** The beam door's slab: 3 x 3, the size of the labyrinth's own beam doors. */
    static final int DOOR = PlortDoorBlockEntity.LABYRINTH_SIZE;

    private LabyrinthGateway() {}

    /**
     * The beam door: a 3 x 3 slab with its controller at the bottom centre ({@code x, y, z}) spanning x
     * ({@code alongX}) or z, a frame of dressed stone with a weathered lintel round it, the wall past its ends, and the
     * way through cleared two blocks either side.
     */
    static void beamDoor(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, boolean alongX, String gate) {
        beamDoor(g, x, y, z, alongX, gate, DOOR);
    }

    /** The same with a slab {@code size} x {@code size} (odd). */
    static void beamDoor(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, boolean alongX, String gate, int size) {
        int ax = alongX ? 1 : 0, az = alongX ? 0 : 1, nx = az, nz = ax, half = size / 2;
        for (int s : new int[]{-2, -1, 1, 2}) for (int a = -half; a <= half; a++) for (int h = 0; h < size; h++)
            g.set(x + s * nx + a * ax, y + h, z + s * nz + a * az, "minecraft:cave_air");
        for (int a = -half - 2; a <= half + 2; a++) for (int h = -1; h <= size + 1; h++) {
            int cx = x + a * ax, cz = z + a * az;
            if (Math.abs(a) <= half && h >= 0 && h < size) continue;
            String b = h == -1 ? RUIN_DRESSED : Math.abs(a) == half + 2 ? RUIN_ROCK
                    : h == size ? (a == 0 ? RUIN_WEATHERED : RUIN_DRESSED) : Math.abs(a) == half + 1 && h <= size ? RUIN_DRESSED : RUIN_ROCK;
            g.set(cx, y + h, cz, b);
        }
        for (int a = -half; a <= half; a++) for (int h = 0; h < size; h++) g.set(x + a * ax, y + h, z + a * az, "minecraft:cave_air");
        CompoundTag t = new CompoundTag();
        t.putString("id", "mcslime:plort_door");
        t.putString("GateId", gate);
        t.putInt("Width", size);
        t.putInt("Height", size);
        g.set(x, y, z, "mcslime:plort_door[axis=" + (alongX ? "x" : "z") + "]", t);
    }

    /** Which cells an annex may touch (template x, y, z): to keep it inside a wall, say. */
    interface Clip {
        boolean allows(int x, int y, int z);
    }

    /**
     * A rough rock chamber (SR2's caves: no flat walls): an ellipsoid round ({@code cx, cz}), floor on level
     * {@code floor}, its walls and roof warped by noise, lined with {@code lining} a block or two thick wherever it is
     * not already rock (so it is closed even where it pokes out of a hill), the shell's sky-facing top in
     * {@code top}. Cells already open (the room next door, the passage) are left alone.
     */
    static void annex(StoryStructureBuilder.TemplateGrid g, double cx, int floor, double cz, double rx, double high, double rz,
                      long seed, String lining, String top, String floorBlock, Clip clip) {
        int x0 = (int) Math.floor(cx - rx * 1.6), x1 = (int) Math.ceil(cx + rx * 1.6);
        int z0 = (int) Math.floor(cz - rz * 1.6), z1 = (int) Math.ceil(cz + rz * 1.6);
        int y1 = floor + (int) Math.ceil(high * 1.5) + 1;
        double cy = floor + 0.5;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = floor - 1; y <= y1; y++) {
            if (!clip.allows(x, y, z)) continue;
            double e = shape(seed, x, y, z, cx, cy, cz, rx, high, rz);
            if (y >= floor + 1 && e < 1) {
                g.set(x, y, z, "minecraft:cave_air");
            } else if (y == floor && e < 1.05) {
                g.set(x, y, z, floorBlock);
            } else if (e < 1.55 && !StoryStructureBuilder.isOpen(g.idAt(x, y, z))) {
                boolean sky = shape(seed, x, y + 1, z, cx, cy, cz, rx, high, rz) >= 1.55 && g.idAt(x, y + 1, z) == null;
                g.set(x, y, z, sky ? top : lining);
            }
        }
    }

    private static double shape(long seed, int x, int y, int z, double cx, double cy, double cz, double rx, double high, double rz) {
        double dx = (x + 0.5 - cx) / rx, dy = Math.max(0, y + 0.5 - cy) / high, dz = (z + 0.5 - cz) / rz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz) + 0.16 * GordoHomes.rough(seed, x, y, z, 3.5);
    }

    /**
     * SR2's hall floor (along z, the gate at {@code gateZ} facing z+, the beam door's line at {@code doorZ}): a raised
     * stone walkway 5 wide from the door to the gate's plinth, the plinth's square round the gate, and the rest of the
     * chamber's floor sunk 2 below them, so the way in stands up out of the dark. The walkway is dressed ruin stone
     * (the zone's own), standing on its own footing down to the sunk floor; anything round a sunk cell that is not
     * already rock gets {@code rock}, so the pit stays closed.
     */
    static void walkway(StoryStructureBuilder.TemplateGrid g, int cx, int floor, int gateZ, int doorZ, int x0, int x1,
                        String floorBlock, String rock, RainbowArch.Style style) {
        int plinthNear = gateZ - RainbowArch.REACH_D, plinthFar = gateZ + RainbowArch.REACH_D + 1;
        java.util.List<int[]> sunk = new java.util.ArrayList<>();
        for (int z = 0; z < doorZ; z++) for (int x = x0; x <= x1; x++) {
            if (!floorBlock.equals(g.idAt(x, floor, z)) || !"minecraft:cave_air".equals(g.idAt(x, floor + 1, z))) continue;
            int off = Math.abs(x - cx);
            boolean plinth = off <= style.plinthA && z >= plinthNear && z <= plinthFar;
            boolean way = off <= 2 && z > plinthFar;
            if (plinth || way) {
                if (way) g.set(x, floor, z, off == 2 ? RUIN_WEATHERED : RUIN_DRESSED);
                for (int dy = 1; dy <= 2; dy++) g.set(x, floor - dy, z, RUIN_DRESSED);
                continue;
            }
            g.set(x, floor, z, "minecraft:cave_air");
            g.set(x, floor - 1, z, "minecraft:cave_air");
            g.set(x, floor - 2, z, floorBlock);
            sunk.add(new int[]{x, z});
        }
        for (int[] c : sunk) {
            String under = g.idAt(c[0], floor - 3, c[1]);
            if (under == null || StoryStructureBuilder.isOpen(under)) g.set(c[0], floor - 3, c[1], rock);
            for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int dy = 0; dy <= 2; dy++) {
                String id = g.idAt(c[0] + n[0], floor - dy, c[1] + n[1]);
                if (id == null) g.set(c[0] + n[0], floor - dy, c[1] + n[1], rock);
            }
        }
    }

    /** The gateway's stone: labyrinth brick, one main colour (pale), the lintel a touch darker, a carved keystone. */
    static final String MAIN = "mcslime:labyrinth_pale_brick", RING = "mcslime:labyrinth_stone_brick",
            KEY = "mcslime:chiseled_labyrinth_brick";

    /**
     * The portal frame ({@link RainbowArch}) with its foot centre at ({@code x, y, z}) facing ({@code fx, fz}), the
     * pads on level {@code y} in its opening carrying {@code pad}, the curtain lit by {@code gate}, {@code lamp} (a
     * lantern block id: warm in Ember, cool in Starlight; SR2's capsule lamps, until that block lands) hung on chains
     * under the lintel; behind it, the {@link #halo}.
     */
    /** A lamp block that mounts on a wall (FACING out of it) rather than standing or hanging, like #122's capsule lamp. */
    static boolean isWallLamp(String lamp) {
        return lamp.contains("capsule_lamp");
    }

    private static String wallLamp(String lamp, int ox, int oz) {
        return lamp + "[facing=" + (ox > 0 ? "east" : ox < 0 ? "west" : oz > 0 ? "south" : "north") + "]";
    }

    private static boolean openOrNull(String id) {
        return id == null || StoryStructureBuilder.isOpen(id);
    }

    /** What fills a gateway's opening: #128's prism curtain, lit by its gate's flag (it took the rainbow veil's place). */
    static final String CURTAIN = "mcslime:labyrinth_prism_curtain";

    static void arch(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, int fx, int fz, String gate, CompoundTag pad, String lamp,
                     RainbowArch.Style style) {
        String axis = RainbowArch.veilAxis(fx, fz);
        // a wall lamp (#122's capsule lamp) cannot hang: each lamp goes on the nearest wall instead, facing out of it
        boolean wall = isWallLamp(lamp);
        java.util.List<int[]> hung = new java.util.ArrayList<>();
        for (RainbowArch.Cell c : RainbowArch.cells(style)) {
            int[] o = RainbowArch.offset(c, fx, fz);
            int px = x + o[0], py = y + o[1], pz = z + o[2];
            // the outer lamps past the pillars hang only where the hall is open: not in its rock wall
            if ((c.part() == RainbowArch.Part.HANG || c.part() == RainbowArch.Part.CHAIN) && Math.abs(c.a()) > style.jambA
                    && g.idAt(px, py, pz) != null && !StoryStructureBuilder.isOpen(g.idAt(px, py, pz))) continue;
            switch (c.part()) {
                case CLEAR -> g.set(px, py, pz, "minecraft:cave_air");
                case MAIN -> g.set(px, py, pz, MAIN);
                case RING -> g.set(px, py, pz, RING);
                case KEY -> g.set(px, py, pz, KEY);
                case RING_STAIR -> {   // a stair still, the rainbow filling the part of its cell it leaves empty
                    CompoundTag v = new CompoundTag();
                    v.putString("id", "mcslime:rainbow_arch_veil");
                    v.putString("GateId", gate);
                    g.set(px, py, pz, "mcslime:rainbow_labyrinth_stone_brick_stairs[facing=" + RainbowArch.stairFacing(c.n(), fx, fz)
                            + ",col=" + veilCol(axis, px, pz) + ",half=top,lit=false,shape=straight,waterlogged=false]", v);
                }
                case CAP_SLAB -> g.set(px, py, pz, MAIN + "_slab[type=bottom,waterlogged=false]");
                case PAVE -> g.set(px, py, pz, MAIN);
                case PAVE_EDGE -> g.set(px, py, pz, RING);
                case LAMP -> g.set(px, py, pz, lamp + "[hanging=false,waterlogged=false]");
                case HANG -> {
                    if (wall) hung.add(new int[]{px, py, pz, Integer.signum(c.d()) * fx, Integer.signum(c.d()) * fz});
                    else g.set(px, py, pz, lamp + "[hanging=true,waterlogged=false]");
                }
                case CHAIN -> { if (!wall) g.set(px, py, pz, "minecraft:iron_chain[axis=y,waterlogged=false]"); }
                case CORBEL -> g.set(px, py, pz, RING + "_stairs[facing=" + RainbowArch.stairFacing(c.n(), fx, fz)
                        + ",half=top,shape=straight,waterlogged=false]");
                case VEIL -> {   // #128's prism curtain, cell for cell (user: 光束打中才亮, SR2 9:09:58 to 9:10:07)
                    CompoundTag v = new CompoundTag();
                    v.putString("id", "mcslime:rainbow_arch_veil");   // the veil's block entity keeps it lit from the gate's flag
                    v.putString("GateId", gate);
                    g.set(px, py, pz, CURTAIN + "[axis=" + axis + ",col=" + veilCol(axis, px, pz) + ",lit=false,row=" + veilRow(c.h())
                            + ",side=" + !RainbowArch.walkThrough(c.a(), c.h()) + "]", v);
                }
                case PAD -> {   // no light shaft out of these pads: SR2's curtain has none (user: 白光柱要拿掉)
                    CompoundTag p = pad.copy();
                    p.putBoolean("NoBeam", true);
                    g.set(px, py, pz, "mcslime:story_portal", p);
                }
            }
        }
        // (the old arch's rainbow ran on past its frame across the hall: SR2's prism curtain fills only the frame's
        // opening, 7:40:36 and 9:10:14, so {@link #curtain} is no longer laid)
        halo(g, x, y, z, fx, fz);
        // the frame's lamps on its jambs' faces, under the lintel where the chains hung: from the hanging place in
        // toward the frame until a frame block is behind
        for (int[] h : hung)
            for (int k = 0; k <= 2; k++) {
                int lx = h[0] - k * h[3], lz = h[2] - k * h[4];
                if (!openOrNull(g.idAt(lx, h[1], lz))) break;
                if (!openOrNull(g.idAt(lx - h[3], h[1], lz - h[4]))) {
                    g.set(lx, h[1], lz, wallLamp(lamp, h[3], h[4]));
                    break;
                }
            }
        // two more lamps hung from the room's ceiling, 4 out either side, so the room and the way out are lit
        for (int side : new int[]{-2, 2}) {
            int ax = -fz * side + 4 * fx, az = fx * side + 4 * fz;
            if (wall) {   // on the hall's side wall instead, out from there across the hall, 3 up
                int sx = -fz * Integer.signum(side), sz = fx * Integer.signum(side);
                for (int out = 1; out <= 20; out++) {
                    int lx = x + ax + sx * out, lz = z + az + sz * out;
                    String here = g.idAt(lx, y + 3, lz), next = g.idAt(lx + sx, y + 3, lz + sz);
                    if (!openOrNull(here)) break;
                    if (next != null && !StoryStructureBuilder.isOpen(next) && !next.contains("lichen") && !next.contains("vine")) {
                        g.set(lx, y + 3, lz, wallLamp(lamp, -sx, -sz));
                        break;
                    }
                }
                continue;
            }
            for (int h = 5; h <= 14; h++) {
                String above = g.idAt(x + ax, y + h, z + az);
                if (above == null || StoryStructureBuilder.isOpen(above) || above.contains("lichen")) continue;
                if ("minecraft:cave_air".equals(g.idAt(x + ax, y + h - 1, z + az)) || String.valueOf(g.idAt(x + ax, y + h - 1, z + az)).contains("lichen"))
                    g.set(x + ax, y + h - 1, z + az, lamp + "[hanging=true,waterlogged=false]");
                break;
            }
        }
        // and one either side of the beam door, on the arch's side of it, so the way back out is lit
        for (int[] d : g.cellsOf("mcslime:plort_door[")) {
            boolean acrossX = g.idAt(d[0], d[1], d[2]).contains("axis=x");
            int toward = Integer.signum(acrossX ? z - d[2] : x - d[0]);
            if (toward == 0) continue;
            for (int s : new int[]{-1, 1}) {
                if (wall) {   // on the door's wall beside it, 2 up, facing the arch
                    int tx = acrossX ? 0 : toward, tz = acrossX ? toward : 0;
                    wallSearch:
                    for (int a = 2; a <= 4; a++) for (int h = 2; h >= 1; h--) for (int out = 1; out <= 2; out++) {
                        int lx = d[0] + (acrossX ? s * a : out * tx), lz = d[2] + (acrossX ? out * tz : s * a), ly = d[1] + h;
                        String here = g.idAt(lx, ly, lz), behind = g.idAt(lx - tx, ly, lz - tz);   // a lamp takes a lichen's place
                        if (!(openOrNull(here) || here.contains("glow_lichen")) || behind == null || StoryStructureBuilder.isOpen(behind)
                                || behind.contains("plort_door") || behind.contains("lichen") || behind.contains("vine")) continue;
                        g.set(lx, ly, lz, wallLamp(lamp, tx, tz));
                        break wallSearch;
                    }
                    continue;
                }
                search:
                for (int out = 1; out <= 3; out++) for (int a = 2; a <= 3; a++) for (int h = 0; h <= 1; h++) {
                    int lx = d[0] + (acrossX ? s * a : toward * out), lz = d[2] + (acrossX ? toward * out : s * a), ly = d[1] + h;
                    String below = g.idAt(lx, ly - 1, lz);
                    if (!"minecraft:cave_air".equals(g.idAt(lx, ly, lz)) || below == null || StoryStructureBuilder.isOpen(below)
                            || below.contains("lantern") || below.contains("lichen")) continue;
                    g.set(lx, ly, lz, lamp + "[hanging=false,waterlogged=false]");
                    break search;
                }
            }
        }
    }

    /**
     * The veil's texture is one picture for an 8 x 8 block patch of the gate's plane: a cell's tile column counts back
     * along the axis the sheet spans (its models map u = 16 - x, so the picture runs toward -x), mod 8.
     */
    static int veilCol(String axis, int px, int pz) {
        return Math.floorMod(-("x".equals(axis) ? px : pz), 8);
    }

    /** And its tile row: the height above the opening's foot ({@code h}, the pads' level is 0), less one, mod 8. */
    static int veilRow(int h) {
        return Math.floorMod(h - 1, 8);
    }

    /**
     * The rainbow carried on past the frame: in the gate's plane, either side of its pillars and out to the hall's
     * walls, every open cell up to the opening's top becomes a side panel of the curtain (the same 8 x 8 picture, so the bands
     * run on across the pillars), down into the sunk floor beside the plinth too, so the whole plane is one rainbow
     * with the frame standing in it. The side panels are a thin wall: the opening stays the only way through.
     */
    static void curtain(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, int fx, int fz, String gate) {
        int ax = -fz, az = fx;
        String axis = RainbowArch.veilAxis(fx, fz);
        for (int s : new int[]{-1, 1}) {
            for (int a = RainbowArch.PILLAR_A + 1; a <= RainbowArch.PILLAR_A + 24; a++) {
                int px = x + s * a * ax, pz = z + s * a * az;
                boolean any = false;
                for (int h = RainbowArch.OPEN_H; h >= -4; h--) {
                    String id = g.idAt(px, y + h, pz);
                    boolean open = "minecraft:cave_air".equals(id) || (id != null && id.contains("glow_lichen"));
                    if (!open) {
                        if (h <= 0) break;   // down to the floor (or the sunk floor) under it
                        continue;
                    }
                    if (h >= 1) any = true;
                    CompoundTag v = new CompoundTag();
                    v.putString("id", "mcslime:rainbow_arch_veil");
                    v.putString("GateId", gate);
                    g.set(px, y + h, pz, CURTAIN + "[axis=" + axis + ",col=" + veilCol(axis, px, pz) + ",lit=false,row=" + veilRow(h) + ",side=true]", v);
                }
                if (!any) break;   // the hall's wall
            }
        }
    }

    /**
     * The glow behind the gate (SR2: a great rainbow light stands up behind it): on the hall's back wall, in a round
     * patch centred on the gate's opening, amethyst clusters grow out of the rock toward the gate, and hidden lights
     * fill the space between, so the gate stands against a purple shine. Only on open cells with rock behind them.
     */
    static void halo(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, int fx, int fz) {
        int ax = -fz, az = fx;
        String facing = fx > 0 ? "east" : fx < 0 ? "west" : fz > 0 ? "south" : "north";
        int mid = RainbowArch.OPEN_H / 2 + 1;
        for (int d = -RainbowArch.REACH_D - 1; d >= -RainbowArch.REACH_D - 8; d--) for (int a = -7; a <= 7; a++) for (int h = 0; h <= 12; h++) {
            double r = Math.hypot(a, (h - mid) * 0.9);
            if (r > 7.5) continue;
            int px = x + a * ax + d * fx, py = y + h, pz = z + a * az + d * fz;
            if (!"minecraft:cave_air".equals(g.idAt(px, py, pz))) continue;
            String back = g.idAt(px - fx, py, pz - fz);
            if (back == null || StoryStructureBuilder.isOpen(back) || back.contains("amethyst")) {
                if (back != null && StoryStructureBuilder.isOpen(back) && (Math.floorMod(a * 3 + h * 5 + d, 11) == 0) && r < 6)
                    g.set(px, py, pz, "minecraft:light[level=12,waterlogged=false]");   // the shine hangs in the air too
                continue;
            }
            long k = (px * 73856093L) ^ (py * 19349663L) ^ (pz * 83492791L);
            double roll = ((k >>> 7) & 0xFFFF) / 65535.0;
            if (roll < 0.45 - r * 0.03)
                g.set(px, py, pz, (roll < 0.2 ? "minecraft:amethyst_cluster" : roll < 0.32 ? "minecraft:large_amethyst_bud" : "minecraft:medium_amethyst_bud")
                        + "[facing=" + facing + ",waterlogged=false]");
        }
    }

    /**
     * Glow lichen here and there on a chamber's ceiling and walls, so it is never pitch dark: an open cell in the box
     * under rock gets a patch on the rock over it with chance {@code chance}; one beside rock, on that rock, with
     * {@code chance} / 2 (low on the walls too, so the way through stays lit).
     */
    static void lichen(StoryStructureBuilder.TemplateGrid g, int x0, int y0, int z0, int x1, int y1, int z1, long seed, double chance) {
        String[] side = {"north", "south", "west", "east"};
        int[][] off = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        // the way through a door stays bare: its 3 x 3 opening (the door is one controller at its foot centre, across
        // its axis) and 2 either side of it; the walls round it may glow
        java.util.List<int[]> doors = g.cellsOf("mcslime:plort_door[");
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) {
            if (!"minecraft:cave_air".equals(g.idAt(x, y, z))) continue;
            boolean passage = false;
            for (int[] d : doors) {
                boolean acrossX = g.idAt(d[0], d[1], d[2]).contains("axis=x");
                int across = acrossX ? x - d[0] : z - d[2], along = acrossX ? z - d[2] : x - d[0];
                passage |= Math.abs(across) <= 1 && Math.abs(along) <= 2 && y >= d[1] - 1 && y <= d[1] + DOOR - 1;
            }
            if (passage) continue;
            double r = GordoHomes.hash(seed, x, y, z);
            String face = null;
            String up = g.idAt(x, y + 1, z);
            if (up != null && !StoryStructureBuilder.isOpen(up) && solid(up) && r < chance) face = "up";
            else for (int k = 0; k < 4 && face == null; k++) {
                String n = g.idAt(x + off[k][0], y, z + off[k][1]);
                if (n != null && !StoryStructureBuilder.isOpen(n) && solid(n) && r < chance
                        && GordoHomes.hash(seed + 1 + k, x, y, z) < 0.5) face = side[k];
            }
            if (face == null) continue;
            StringBuilder st = new StringBuilder("minecraft:glow_lichen[");
            for (String f : new String[]{"down", "east", "north", "south", "up", "west"}) st.append(f).append('=').append(f.equals(face)).append(',');
            g.set(x, y, z, st.append("waterlogged=false]").toString());
        }
    }

    private static boolean solid(String id) {
        return !id.contains("stairs") && !id.contains("slab") && !id.contains("lantern") && !id.contains("veil")
                && !id.contains("portal") && !id.contains("door") && !id.contains("lichen") && !id.contains("orb")
                && !id.contains("light") && !id.contains("projector");
    }
}
