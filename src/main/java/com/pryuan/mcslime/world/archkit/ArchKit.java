package com.pryuan.mcslime.world.archkit;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * SR2 architecture kit (docs/sr2_archkit): reusable building parts that follow the architectural spec.
 * <ul>
 *   <li>3-layer depth: an outer frame (piers, ribs, archivolts, cornices) stands proud of a main wall set back one block,
 *       which in turn holds a recessed detail layer (glow grooves, stained windows, inlays).</li>
 *   <li>No raw rectangles: arches, vaults and ramps go through {@link #cut}, which turns a continuous 2-D section into
 *       full blocks, slabs and stairs so curves read smooth; plinths are round or octagonal with stepped edges.</li>
 *   <li>Vertical gradient dark -> mid -> light, with gilded accents on capitals, keystones and guide lines.</li>
 *   <li>Overworld ruins sink a foundation skirt 6+ blocks into the ground and weather (cracks, moss, vines, lost blocks);
 *       the labyrinth stays crisp.</li>
 * </ul>
 * Coordinates: a {@link Frame} gives local a (to the viewer's right), y (up) and d (away from the viewer, into the part).
 */
public final class ArchKit {
    private ArchKit() {}

    // ================================================================== palettes

    /** One brightness tier of a material family. */
    public record Tier(BlockState full, BlockState stairs, BlockState slab, BlockState wall, BlockState[] alts) {
        static Tier of(Block full, Block stairs, Block slab, Block wall, Block... alts) {
            BlockState[] a = new BlockState[alts.length];
            for (int i = 0; i < alts.length; i++) a[i] = alts[i].defaultBlockState();
            return new Tier(full.defaultBlockState(), stairs.defaultBlockState(), slab.defaultBlockState(), wall.defaultBlockState(), a);
        }
    }

    /**
     * @param weathered ruins: cracked and mossy alternates, broken corners, fallen stones (the labyrinth stays crisp)
     * @param overgrown weathered ruins in green country also carry vines, glow berries and moss carpets
     * @param channel   a water or glow channel set into corridor floors, or null
     */
    public record Palette(String name, Tier dark, Tier mid, Tier light, BlockState gold, BlockState energy, BlockState glow,
                          BlockState glass, BlockState window, BlockState accentMetal, boolean weathered, boolean overgrown,
                          BlockState channel) {
        /** Vertical value gradient: dark up to {@code darkTop}, mid up to {@code midTop}, light above. */
        public Tier at(int y, int darkTop, int midTop) { return y <= darkTop ? dark : y <= midTop ? mid : light; }
    }

    private static Tier tuff() {
        return Tier.of(Blocks.TUFF_BRICKS, Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_SLAB, Blocks.TUFF_BRICK_WALL, Blocks.POLISHED_TUFF);
    }

    private static Tier stoneBrick() {
        return Tier.of(Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_WALL,
                Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
    }

    private static Tier labDark() {
        return Tier.of(McSlimeBlocks.LABYRINTH_DARK_BRICK.get(), McSlimeBlocks.LABYRINTH_DARK_BRICK_STAIRS.get(),
                McSlimeBlocks.LABYRINTH_DARK_BRICK_SLAB.get(), McSlimeBlocks.LABYRINTH_DARK_BRICK_WALL.get());
    }

    private static Tier labStone() {
        return Tier.of(McSlimeBlocks.LABYRINTH_STONE_BRICK.get(), McSlimeBlocks.LABYRINTH_STONE_BRICK_STAIRS.get(),
                McSlimeBlocks.LABYRINTH_STONE_BRICK_SLAB.get(), McSlimeBlocks.LABYRINTH_STONE_BRICK_WALL.get());
    }

    private static Tier labPale() {
        return Tier.of(McSlimeBlocks.LABYRINTH_PALE_BRICK.get(), McSlimeBlocks.LABYRINTH_PALE_BRICK_STAIRS.get(),
                McSlimeBlocks.LABYRINTH_PALE_BRICK_SLAB.get(), McSlimeBlocks.LABYRINTH_PALE_BRICK_WALL.get());
    }

    /** Sun-baked mud brick: the Ember ruins' upper courses (the labyrinth's pale brick belongs to the labyrinth). */
    private static Tier mudBrick() {
        return Tier.of(Blocks.MUD_BRICKS, Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB, Blocks.MUD_BRICK_WALL);
    }

    private static BlockState gilded() { return McSlimeBlocks.GILDED_LABYRINTH_BRICK.get().defaultBlockState(); }

    private static BlockState bronze() { return McSlimeBlocks.LABYRINTH_BRONZE.get().defaultBlockState(); }

    // ---- genealogy 1: overworld weathered ancient ruins

    /** Overworld ancient ruins: pale stone over weathered courses, warm gold and sea-blue energy inlays, overgrown. */
    public static Palette ruin() {
        return new Palette("ruin", tuff(), stoneBrick(), labPale(), gilded(), Blocks.SEA_LANTERN.defaultBlockState(),
                Blocks.SEA_LANTERN.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.STAINED_GLASS.lightBlue().defaultBlockState(), bronze(), true, true, null);
    }

    /** Ember Valley ruins: blackstone footings scorched dark, sun-baked mud brick above, no greenery, ember-orange inlays. */
    public static Palette ruinEmber() {
        return new Palette("ruin_ember",
                Tier.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB,
                        Blocks.POLISHED_BLACKSTONE_BRICK_WALL, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS),
                stoneBrick(), mudBrick(), gilded(), Blocks.SHROOMLIGHT.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(),
                Blocks.GLASS.defaultBlockState(), Blocks.STAINED_GLASS.orange().defaultBlockState(), bronze(), true, false, null);
    }

    /** Powderfall ruins: weathered but bare (snow settles on them), icy blue inlays. */
    public static Palette ruinFrost() {
        return new Palette("ruin_frost", tuff(), stoneBrick(), labPale(), gilded(), Blocks.SEA_LANTERN.defaultBlockState(),
                Blocks.SEA_LANTERN.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.STAINED_GLASS.lightBlue().defaultBlockState(), bronze(), true, false, null);
    }

    // ---- genealogy 3: Impossible Sky and the Prisma Core, the grand gilded temple

    /** Grey Labyrinth temple: crisp dark/stone/pale brick, gilded guide lines, pearlescent glow behind violet glass. */
    public static Palette labyrinth() {
        return new Palette("labyrinth", labDark(), labStone(), labPale(), gilded(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.STAINED_GLASS.purple().defaultBlockState(), bronze(), false, false, null);
    }

    /**
     * Grey Labyrinth L1: two tones only. Pale lilac-grey brick is the body; the stone brick one step darker takes the
     * plinths, arch rings and metal accents; the glow is the pink pearlescent light, the windows plain glass.
     */
    public static Palette labyrinthTwoTone() {
        BlockState second = McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
        return new Palette("labyrinth_two_tone", labStone(), labPale(), labPale(), second, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.GLASS.defaultBlockState(), second, false, false, null);
    }

    private static Tier l3(String c) {
        return switch (c) {
            case "wine" -> Tier.of(McSlimeBlocks.LABYRINTH_WINE_BRICK.get(), McSlimeBlocks.LABYRINTH_WINE_BRICK_STAIRS.get(),
                    McSlimeBlocks.LABYRINTH_WINE_BRICK_SLAB.get(), McSlimeBlocks.LABYRINTH_WINE_BRICK_WALL.get());
            case "indigo" -> Tier.of(McSlimeBlocks.LABYRINTH_INDIGO_BRICK.get(), McSlimeBlocks.LABYRINTH_INDIGO_BRICK_STAIRS.get(),
                    McSlimeBlocks.LABYRINTH_INDIGO_BRICK_SLAB.get(), McSlimeBlocks.LABYRINTH_INDIGO_BRICK_WALL.get());
            case "cream" -> Tier.of(McSlimeBlocks.LABYRINTH_CREAM_BRICK.get(), McSlimeBlocks.LABYRINTH_CREAM_BRICK_STAIRS.get(),
                    McSlimeBlocks.LABYRINTH_CREAM_BRICK_SLAB.get(), McSlimeBlocks.LABYRINTH_CREAM_BRICK_WALL.get());
            default -> Tier.of(McSlimeBlocks.LABYRINTH_LILAC_BRICK.get(), McSlimeBlocks.LABYRINTH_LILAC_BRICK_STAIRS.get(),
                    McSlimeBlocks.LABYRINTH_LILAC_BRICK_SLAB.get(), McSlimeBlocks.LABYRINTH_LILAC_BRICK_WALL.get());
        };
    }

    /**
     * {@link #labyrinthTwoTone()} in a zone's L3 brick family, so the temple gates and pillars match the halls around
     * them: the Lava Depths wine, the Waterworks indigo with lilac trims, the Impossible Sky cream, Dream Land lilac with
     * indigo trims. Any other zone (the Prisma Core, the Terrarium) keeps the lilac-grey two-tone.
     */
    public static Palette labyrinthZoned(String zone) {
        String main, second;
        switch (zone) {
            case "lava" -> { main = "wine"; second = "wine"; }
            case "water" -> { main = "indigo"; second = "lilac"; }
            case "sky" -> { main = "cream"; second = "cream"; }
            case "dream" -> { main = "lilac"; second = "indigo"; }
            default -> { return labyrinthTwoTone(); }
        }
        Tier m = l3(main), s = l3(second);
        return new Palette("labyrinth_" + zone, s, m, m, s.full(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.GLASS.defaultBlockState(), s.full(), false, false, null);
    }

    // ---- genealogy 2: Waterworks and Lava Depths, industrial facilities

    /** Waterworks: steel-and-bronze facility, sea-lantern glow behind blue glass, a water channel along each walkway. */
    public static Palette waterworks() {
        return new Palette("waterworks", labDark(), labStone(), labPale(), gilded(), Blocks.SEA_LANTERN.defaultBlockState(),
                Blocks.SEA_LANTERN.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.STAINED_GLASS.blue().defaultBlockState(), McSlimeBlocks.LABYRINTH_STEEL.get().defaultBlockState(), false, false,
                Blocks.WATER.defaultBlockState());
    }

    /** Lava Depths: furnace-lit facility, shroomlight behind orange glass, ember inlays. */
    public static Palette lavaworks() {
        return new Palette("lavaworks", labDark(), labStone(), labPale(), gilded(), Blocks.SHROOMLIGHT.defaultBlockState(),
                Blocks.SHROOMLIGHT.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.STAINED_GLASS.orange().defaultBlockState(), McSlimeBlocks.LABYRINTH_STEEL.get().defaultBlockState(), false, false, null);
    }

    // ---- genealogy 4: Terrarium and Dream Land, eco-domes and pastel

    /** Terrarium: green-lit eco architecture, verdant glow behind lime glass, clear glass domes. */
    public static Palette terrarium() {
        return new Palette("terrarium", labDark(), labStone(), labPale(), gilded(), Blocks.VERDANT_FROGLIGHT.defaultBlockState(),
                Blocks.VERDANT_FROGLIGHT.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.STAINED_GLASS.lime().defaultBlockState(), bronze(), false, false, null);
    }

    /** Dream Land: pastel, pearlescent glow behind pink glass, pale pink-tinted domes. */
    public static Palette dreamland() {
        return new Palette("dreamland", labDark(), labStone(), labPale(), gilded(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), Blocks.STAINED_GLASS.pink().defaultBlockState(),
                Blocks.STAINED_GLASS.pink().defaultBlockState(), bronze(), false, false, null);
    }

    // ================================================================== frame & helpers

    /** Local frame of a part: a to the viewer's right, d away from the viewer (into the part), y up from {@code oy}. */
    public static final class Frame {
        public final ArchSink s;
        final int ox, oy, oz;
        final Direction right, back;

        /** @param front the direction the part's main face looks toward (where the viewer stands) */
        public Frame(ArchSink s, int ox, int oy, int oz, Direction front) {
            this.s = s; this.ox = ox; this.oy = oy; this.oz = oz;
            this.back = front.getOpposite();
            this.right = back.getClockWise();
        }

        public int x(int a, int d) { return ox + right.getStepX() * a + back.getStepX() * d; }
        public int z(int a, int d) { return oz + right.getStepZ() * a + back.getStepZ() * d; }
        public int y(int y) { return oy + y; }
        public void set(int a, int y, int d, BlockState st) { if (st != null) s.set(x(a, d), oy + y, z(a, d), st); }
        public BlockState get(int a, int y, int d) { return s.get(x(a, d), oy + y, z(a, d)); }
        public Direction dirA(int sign) { return sign >= 0 ? right : right.getOpposite(); }
        public Direction dirD(int sign) { return sign >= 0 ? back : back.getOpposite(); }
    }

    public static double hash(int x, int y, int z, long salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ salt * 0xD6E8FEB86659FD93L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }

    public static BlockState stair(Tier t, Direction facing, Half half) {
        return t.stairs().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
    }

    public static BlockState slab(Tier t, SlabType type) { return t.slab().setValue(SlabBlock.TYPE, type); }

    /** Weathered variant of a full block (ruins only): cracked / mossy alternates by hash. */
    public static BlockState weather(Palette p, Tier t, BlockState st, int x, int y, int z, long salt) {
        if (!p.weathered() || st != t.full() || t.alts().length == 0) return st;
        double h = hash(x, y, z, salt + 17);
        if (h < 0.32) return t.alts()[(int) (h * 100) % t.alts().length];
        return st;
    }

    static boolean solidGround(BlockState st) { return !st.isAir() && st.getFluidState().isEmpty() && !st.canBeReplaced(); }

    /**
     * Foundation skirt: continue a footing down at least {@code min} blocks and on until natural ground. Only the
     * course right under the footing and the part sunk into the ground are masonry: where the land falls away (a
     * slope's downhill side) the rest stands in the open, so it is built of the land's own soil (the block under the
     * column's surface), which reads as the ruin set into the hillside instead of a square brick plinth.
     */
    public static void skirt(ArchSink s, int x, int yTop, int z, BlockState st, int min, int max) {
        if (s.floating()) return;
        int ground = Integer.MIN_VALUE;
        for (int k = 1; k <= max; k++) {
            if (solidGround(s.get(x, yTop - k, z))) { ground = yTop - k; break; }
        }
        BlockState soil = st;
        if (ground != Integer.MIN_VALUE) {
            BlockState under = s.get(x, ground - 1, z);
            soil = solidGround(under) ? under : s.get(x, ground, z);
        }
        for (int k = 1; k <= max; k++) {
            int y = yTop - k;
            if (k > min && y <= ground) return;
            boolean open = ground != Integer.MIN_VALUE && y > ground;
            s.set(x, y, z, open && k > 1 ? soil : st);
        }
    }

    /**
     * Open ground at a ruin's foot (a passage, an apron): no foundation, the natural ground is only built up to the
     * footing level where it falls away, from the local soil with the local surface block on top. About one cell in
     * five keeps a sunken paving stone flush with the ground, the last trace of a floor.
     */
    public static void apron(ArchSink s, int x, int yTop, int z, BlockState paving, int max, long salt) {
        if (s.floating()) return;
        int ground = Integer.MIN_VALUE;
        for (int k = 1; k <= max; k++) {
            if (solidGround(s.get(x, yTop - k, z))) { ground = yTop - k; break; }
        }
        if (ground == Integer.MIN_VALUE) return;
        BlockState surface = s.get(x, ground, z), under = s.get(x, ground - 1, z);
        BlockState soil = solidGround(under) ? under : surface;
        for (int y = ground + 1; y <= yTop - 1; y++) s.set(x, y, z, y == yTop - 1 ? surface : soil);
        if (hash(x, yTop, z, salt + 11) < 0.2) s.set(x, yTop - 1, z, paving);
    }

    // ================================================================== section -> stairs / slabs

    public interface Section { boolean solid(double a, double y); }

    public interface TierAt { Tier at(int a, int y); }

    public enum Cut { NONE, FULL, SLAB_B, SLAB_T, STAIR_B_NEG, STAIR_B_POS, STAIR_T_NEG, STAIR_T_POS }

    /** Shape for the unit cell a in [a-0.5, a+0.5), y in [y, y+1): quadrant coverage picks full / slab / stair / nothing. */
    public static Cut cut(Section sec, int a, int y) {
        double[] q = new double[4];   // 0 low-neg, 1 low-pos, 2 high-neg, 3 high-pos
        for (int qi = 0; qi < 4; qi++) {
            double qa = a - 0.5 + (qi % 2) * 0.5, qy = y + (qi / 2) * 0.5;
            int c = 0;
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) if (sec.solid(qa + (i + 0.5) / 6.0, qy + (j + 0.5) / 6.0)) c++;
            q[qi] = c / 9.0;
        }
        boolean bl = q[0] >= 0.5, br = q[1] >= 0.5, tl = q[2] >= 0.5, tr = q[3] >= 0.5;
        int k = (bl ? 1 : 0) + (br ? 1 : 0) + (tl ? 1 : 0) + (tr ? 1 : 0);
        double tot = (q[0] + q[1] + q[2] + q[3]) / 4;
        if (k == 4) return Cut.FULL;
        if (k == 3) {
            if (tl && tr) return bl ? Cut.STAIR_T_NEG : Cut.STAIR_T_POS;
            return tl ? Cut.STAIR_B_NEG : Cut.STAIR_B_POS;
        }
        if (k == 2) {
            if (tl && tr) return Cut.SLAB_T;
            if (bl && br) return Cut.SLAB_B;
            return Cut.FULL;
        }
        return k == 1 && tot >= 0.33 ? Cut.FULL : Cut.NONE;
    }

    public static BlockState shaped(Tier t, Cut c, Frame f) {
        return switch (c) {
            case NONE -> null;
            case FULL -> t.full();
            case SLAB_B -> slab(t, SlabType.BOTTOM);
            case SLAB_T -> slab(t, SlabType.TOP);
            case STAIR_B_NEG -> stair(t, f.dirA(-1), Half.BOTTOM);
            case STAIR_B_POS -> stair(t, f.dirA(1), Half.BOTTOM);
            case STAIR_T_NEG -> stair(t, f.dirA(-1), Half.TOP);
            case STAIR_T_POS -> stair(t, f.dirA(1), Half.TOP);
        };
    }

    /** Extrudes a section (a-y plane) through layers d0..d1. */
    public static void extrude(Frame f, Palette p, int a0, int a1, int y0, int y1, int d0, int d1, Section sec, TierAt tier, long salt) {
        for (int d = d0; d <= d1; d++)
            for (int a = a0; a <= a1; a++)
                for (int y = y0; y <= y1; y++) {
                    Cut c = cut(sec, a, y);
                    if (c == Cut.NONE) continue;
                    Tier t = tier.at(a, y);
                    if (t == null) continue;
                    BlockState st = shaped(t, c, f);
                    f.set(a, y, d, weather(p, t, st, f.x(a, d), f.y(y), f.z(a, d), salt));
                }
    }

    static Direction inward(int dx, int dz) {
        if (Math.abs(dx) >= Math.abs(dz)) return dx > 0 ? Direction.WEST : Direction.EAST;
        return dz > 0 ? Direction.NORTH : Direction.SOUTH;
    }

    /** Hangs a strand of cave vines (glow berries every few) down from under a solid block at (x, yTop, z). */
    public static void caveVine(ArchSink s, int x, int yTop, int z, int len, long salt) {
        for (int k = 1; k <= len; k++) {
            if (!s.get(x, yTop - k, z).isAir()) return;
            boolean tip = k == len;
            BlockState st = (tip ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT).defaultBlockState()
                    .setValue(CaveVines.BERRIES, hash(x, yTop - k, z, salt) < 0.3);
            s.set(x, yTop - k, z, st);
        }
    }

    /** Vine strand on the face of a wall: hangs at (x, y, z) attached to the block on side {@code toWall}. */
    public static void wallVine(ArchSink s, int x, int y, int z, Direction toWall, int len) {
        for (int k = 0; k < len; k++) {
            if (!s.get(x, y - k, z).isAir()) return;
            if (!solidGround(s.get(x + toWall.getStepX(), y - k, z + toWall.getStepZ()))) return;
            s.set(x, y - k, z, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(toWall), true));
        }
    }

    // ================================================================== pillar_cluster

    /**
     * Ancient pillar after SR2's ruinPillar01: stepped 5x5 plinth, octagonal 3x3 shaft (walls round the corners),
     * gold band, flared capital. Broken pillars stop at a jagged height and drop a fallen drum beside the plinth.
     */
    public static void pillar(ArchSink s, int x, int y0, int z, int h, Palette p, boolean broken, long salt) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) skirt(s, x + dx, y0, z + dz, p.dark().full(), 6, 12);
        int top = broken ? Math.max(4, h - 3 - (int) (hash(x, 0, z, salt) * 4)) : h;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                int m = Math.max(Math.abs(dx), Math.abs(dz));
                BlockState st;
                if (m == 2) st = Math.abs(dx) == 2 && Math.abs(dz) == 2 ? slab(p.dark(), SlabType.BOTTOM) : stair(p.dark(), inward(dx, dz), Half.BOTTOM);
                else st = p.dark().full();
                s.set(x + dx, y0, z + dz, weather(p, p.dark(), st, x + dx, y0, z + dz, salt));
            }
        for (int y = 1; y <= top; y++) {
            boolean capital = !broken && y >= top - 1;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    boolean corner = dx != 0 && dz != 0;
                    Tier t = y <= 2 ? p.dark() : y <= h * 0.55 ? p.mid() : p.light();
                    BlockState st = corner && y >= 2 && !capital ? t.wall() : t.full();
                    if (y == 1) st = p.dark().full();
                    if (!corner && y == h / 2 && (dx == 0 || dz == 0) && !(dx == 0 && dz == 0)) st = p.gold();
                    // the broken top crumbles, and nothing stays on a stone that fell away beneath it
                    if (broken && y >= top - 1 && (hash(x + dx, y, z + dz, salt) < (y == top ? 0.55 : 0.25)
                            || y == top && hash(x + dx, top - 1, z + dz, salt) < 0.25)) continue;
                    s.set(x + dx, y0 + y, z + dz, weather(p, t, st, x + dx, y0 + y, z + dz, salt));
                }
        }
        if (!broken) {
            // flared capital: a ring of upside-down stairs one block out, then a slab abacus
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                    BlockState st = Math.abs(dx) == 2 && Math.abs(dz) == 2 ? slab(p.light(), SlabType.TOP)
                            : stair(p.light(), inward(dx, dz), Half.TOP);
                    s.set(x + dx, y0 + h, z + dz, st);
                }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                s.set(x + dx, y0 + h + 1, z + dz, dx == 0 && dz == 0 ? p.gold() : slab(p.light(), SlabType.BOTTOM));
        } else {
            // fallen drum lying beside the plinth
            Direction fall = Direction.from2DDataValue((int) (hash(x, 1, z, salt) * 4));
            int fx = x + fall.getStepX() * 4, fz = z + fall.getStepZ() * 4;
            Direction side = fall.getClockWise();
            for (int k = -1; k <= 1; k++) {
                int bx = fx + side.getStepX() * k, bz = fz + side.getStepZ() * k;
                s.set(bx, y0, bz, weather(p, p.mid(), p.mid().full(), bx, y0, bz, salt + 3));
                if (k == 0) s.set(bx, y0 + 1, bz, slab(p.mid(), SlabType.BOTTOM));
            }
            if (p.overgrown()) s.set(fx + fall.getStepX(), y0, fz + fall.getStepZ(), Blocks.MOSS_CARPET.defaultBlockState());
        }
    }

    // ================================================================== arch_gate

    /**
     * Thick freestanding round arch after SR2's ruinDoorFrame01: 5 deep. Layers d=0/4 are the outer frame (3-wide piers
     * with plinths, a 2-thick archivolt with a gilded keystone, the cornice), d=1/3 the main wall set back behind it, and
     * d=2 the core whose soffit and jambs carry a recessed glow groove. Ruins weather the crest and cornice.
     */
    public static void archGate(Frame f, Palette p, long salt) {
        final int halfW = 8, spring = 6, corn = 13;
        final double R = 4.5;
        // stepped reveals: the outer order (layers 0/4) opens one block wider than the main wall (1/3) behind it
        Section outerOpen = (a, y) -> (Math.abs(a) < R + 1 && y < spring) || (a * a + (y - spring) * (y - spring) < (R + 1) * (R + 1));
        Section mainOpen = (a, y) -> (Math.abs(a) < R && y < spring) || (a * a + (y - spring) * (y - spring) < R * R);
        Section frame = (a, y) -> {
            if (outerOpen.solid(a, y)) return false;
            double r = Math.sqrt(a * a + (y - spring) * (y - spring));
            boolean pier = Math.abs(a) < halfW + 0.5 && y < corn && Math.abs(a) >= R + 1;
            boolean ring = y >= spring && r < R + 2.5;
            boolean cornice = y >= corn && y < corn + 1 && Math.abs(a) < halfW + 0.5;
            boolean crest = y >= corn + 1 && y < corn + 2 && Math.abs(a) < halfW - 1.5;
            boolean cap = y >= corn + 2 && y < corn + 3 && Math.abs(a) < 1.5;
            return (pier && (y < spring || Math.abs(a) >= halfW - 2.5 || ring)) || ring || cornice || crest || cap;
        };
        Section wall = (a, y) -> !mainOpen.solid(a, y) && Math.abs(a) < halfW + 0.5 && y < corn + 1;
        TierAt grad = (a, y) -> {
            double r = Math.sqrt(a * a + (y + 0.5 - spring) * (y + 0.5 - spring));
            if (y + 0.5 >= spring && r < R + 2.5 && Math.abs(a) < R + 2) return p.light();
            return p.at(y, 2, 8);
        };
        // piers and plinths stand on a masonry skirt; the passage between them and the aprons in front and behind
        // keep the local ground (only a few sunken paving stones), so no slab of bricks reads as the gate's floor
        for (int a = -halfW - 1; a <= halfW + 1; a++) for (int d = -1; d <= 5; d++) {
            boolean footing = Math.abs(a) >= R + 0.5 && (d >= 0 && d <= 4 || Math.abs(a) >= halfW - 2);
            if (footing) skirt(f.s, f.x(a, d), f.y(0), f.z(a, d), p.dark().full(), 6, 12);
            else apron(f.s, f.x(a, d), f.y(0), f.z(a, d), p.dark().full(), 12, salt);
        }
        for (int d : new int[]{0, 4}) extrude(f, p, -halfW, halfW, 0, corn + 2, d, d, frame, grad, salt);
        for (int d : new int[]{1, 3}) extrude(f, p, -halfW, halfW, 0, corn, d, d, wall, grad, salt);
        // core layer: soffit and jambs grooved one block deep, the energy inlay at the groove's floor
        for (int a = -halfW; a <= halfW; a++)
            for (int y = 0; y <= corn; y++) {
                if (!wall.solid(a, y + 0.5)) continue;
                double r = Math.sqrt(a * a + (y + 0.5 - spring) * (y + 0.5 - spring));
                boolean jambGroove = y >= 1 && y < spring && Math.abs(a) >= R && Math.abs(a) < R + 1;
                boolean jambLine = y >= 1 && y < spring && Math.abs(a) >= R + 1 && Math.abs(a) < R + 2;
                boolean soffitGroove = y + 0.5 >= spring && r >= R && r < R + 1;
                boolean soffitLine = y + 0.5 >= spring && r >= R + 1 && r < R + 1.8;
                if (jambGroove || soffitGroove) continue;
                f.set(a, y, 2, (jambLine || soffitLine) ? p.energy() : grad.at(a, y).full());
            }
        // keystones (outer and inner order), impost corbels
        for (int d : new int[]{0, 4}) {
            f.set(0, (int) Math.floor(spring + R + 2), d, p.gold());
            for (int sgn : new int[]{-1, 1}) f.set(sgn * (int) (R + 0.5), spring - 1, d, p.gold());
        }
        for (int d : new int[]{1, 3}) f.set(0, (int) Math.floor(spring + R + 0.5), d, p.gold());
        // plinth steps and cornice overhang one block proud of both faces
        for (int dd : new int[]{-1, 5}) {
            Direction toward = f.dirD(dd < 0 ? 1 : -1);
            for (int a = -halfW; a <= halfW; a++) {
                if (Math.abs(a) >= halfW - 2) f.set(a, 0, dd, stair(p.dark(), toward, Half.BOTTOM));
                f.set(a, corn, dd, stair(p.light(), toward, Half.TOP));
            }
        }
        if (p.weathered()) {
            // one broken corner: the upper right falls away along a ragged diagonal, its stones lie at the foot
            // a stone stays only if the one under it stayed, and the cornice lip only if the face it juts from stayed
            // (the noise used to leave single stairs and walls hanging over the break)
            for (int a = 2; a <= halfW + 1; a++)
                for (int d = -1; d <= 5; d++)
                    for (int y = corn - 4; y <= corn + 2; y++)
                        if (gateCrumbles(a, y, d, corn, salt)) f.set(a, y, d, Blocks.AIR.defaultBlockState());
            for (int k = 0; k < 6; k++) {
                int a = halfW + 1 + (int) (hash(k, 0, 0, salt + 6) * 3), d = -2 + (int) (hash(k, 1, 0, salt + 6) * 8);
                f.set(a, 0, d, k % 3 == 0 ? slab(p.mid(), SlabType.BOTTOM) : weather(p, p.mid(), p.mid().full(), f.x(a, d), f.y(0), f.z(a, d), salt + 7));
            }
            if (p.overgrown()) overgrowGate(f, p, halfW, corn, spring, R, salt);
        }
        if (f.s.floating()) {
            // pier corbels: brackets under the piers step back in toward the deck they stand beside
            for (int sgn : new int[]{-1, 1})
                for (int u = 5; u <= halfW; u++)
                    for (int d = -1; d <= 5; d++) {
                        int depth = halfW + 1 - u;
                        for (int k = 1; k <= depth; k++)
                            f.set(sgn * u, -k, d, k == depth ? stair(p.dark(), f.dirA(-sgn), Half.TOP) : p.dark().full());
                    }
        }
    }

    /** Whether the arch gate's broken corner loses the stone at (a, y, d): its own ragged diagonal, or its support. */
    static boolean gateCrumbles(int a, int y, int d, int corn, long salt) {
        double e = (a - 1.5) * 0.55 + (y - corn) * 0.9 + hash(a, y, d, salt + 5) * 1.2;
        if (e > 3.3) return true;
        if (y > corn - 4 && gateCrumbles(a, y - 1, d, corn, salt)) return true;
        return d == -1 && gateCrumbles(a, y, 0, corn, salt) || d == 5 && gateCrumbles(a, y, 4, corn, salt);
    }

    private static void overgrowGate(Frame f, Palette p, int halfW, int corn, int spring, double R, long salt) {
        {
            for (int a = -halfW; a <= halfW; a++)
                if (hash(a, 0, 0, salt + 9) < 0.4) wallVine(f.s, f.x(a, 5), f.y(corn - 1), f.z(a, 5), f.dirD(-1), 2 + (int) (hash(a, 1, 0, salt) * 5));
            for (int a = -halfW; a <= halfW; a++)
                if (hash(a, 4, 0, salt + 10) < 0.3) wallVine(f.s, f.x(a, -1), f.y(corn - 1), f.z(a, -1), f.dirD(1), 1 + (int) (hash(a, 5, 0, salt) * 4));
            for (int a = -4; a <= 4; a += 2)
                if (hash(a, 2, 0, salt + 11) < 0.6) caveVine(f.s, f.x(a, 2), f.y((int) Math.ceil(spring + Math.sqrt(Math.max(0, R * R - a * a)))), f.z(a, 2), 1 + (int) (hash(a, 3, 0, salt) * 3), salt);
        }
    }

    // ================================================================== portal_plinth

    /**
     * Ancient circular portal seat after SR2's labyPortal set: a segmented paving ring flush with the ground, three round
     * stepped tiers, a ring of risen stones (gaps on the axes are the ways in), a chamfered drum with a gold band and a
     * glowing heart, gold ring and energy spokes inlaid in the top. {@code y0} is the first air layer above the ground.
     */
    public static void portalPlinth(ArchSink s, int cx, int y0, int cz, Palette p, long salt) {
        final int R = 13;
        for (int dx = -R; dx <= R; dx++)
            for (int dz = -R; dz <= R; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r >= R) continue;
                int x = cx + dx, z = cz + dz;
                double ang = (Math.toDegrees(Math.atan2(dz, dx)) + 360) % 360;
                Direction in = inward(dx, dz);
                if (r < 10.2) skirt(s, x, y0, z, p.dark().full(), 6, 12);
                // segmented paving ring
                if (r >= 10 && r < 12.6) {
                    double seg = ang % 30;
                    if (seg > 2.5 && seg < 27.5 && !(p.weathered() && hash(x, 0, z, salt) < 0.12)) {
                        Tier t = r >= 11.6 ? p.mid() : p.light();
                        s.set(x, y0 - 1, z, weather(p, t, t.full(), x, y0 - 1, z, salt));
                    }
                }
                if (r < 10) s.set(x, y0, z, weather(p, p.dark(), r >= 9 ? stair(p.dark(), in, Half.BOTTOM) : p.dark().full(), x, y0, z, salt));
                if (r < 8.5) s.set(x, y0 + 1, z, weather(p, p.mid(), r >= 7.5 ? stair(p.mid(), in, Half.BOTTOM) : p.mid().full(), x, y0 + 1, z, salt));
                if (r < 7) {
                    BlockState top = r >= 6 ? stair(p.light(), in, Half.BOTTOM) : p.light().full();
                    if (r >= 4.6 && r < 5.5) top = p.gold();
                    else if (r >= 2.6 && r < 4.6 && Math.abs(r * Math.sin(Math.toRadians((ang + 22.5) % 45 - 22.5))) < 0.55) top = p.energy();
                    s.set(x, y0 + 2, z, top);
                }
                // risen stones: 12 segments on tier two, gaps every 30 degrees
                if (r >= 7 && r < 8.5) {
                    int segI = (int) (ang / 30);
                    double within = ang % 30;
                    if (within > 5 && within < 25) {
                        int hgt = 1 + (int) (hash(segI, 0, 0, salt) * 3);
                        for (int k = 0; k < hgt; k++) {
                            Tier t = k == 0 ? p.dark() : p.mid();
                            BlockState st = t.full();
                            if (k == hgt - 1 && hash(x, k, z, salt + 2) < 0.4) st = slab(t, SlabType.BOTTOM);
                            if (k == hgt - 1 && (within < 8 || within > 22)) st = slab(t, SlabType.BOTTOM);
                            s.set(x, y0 + 2 + k, z, weather(p, t, st, x, y0 + 2 + k, z, salt + 4));
                        }
                    }
                }
                // the drum
                if (r < 3.4 && r >= 2.6) s.set(x, y0 + 3, z, stair(p.dark(), in, Half.BOTTOM));
                if (r < 2.6) {
                    for (int k = 3; k <= 6; k++) {
                        BlockState st = k <= 4 ? p.dark().full() : p.mid().full();
                        if (k == 5 && r >= 1.5) st = p.gold();
                        if (k == 6) st = r >= 1.5 ? stair(p.mid(), in, Half.BOTTOM) : (dx == 0 && dz == 0 ? p.glow() : p.gold());
                        s.set(x, y0 + k, z, st);
                    }
                }
            }
        if (p.overgrown()) {
            for (int k = 0; k < 10; k++) {
                double a = hash(k, 0, 0, salt + 21) * Math.PI * 2, rr = 7 + hash(k, 1, 0, salt + 21) * 5;
                int x = cx + (int) Math.round(Math.cos(a) * rr), z = cz + (int) Math.round(Math.sin(a) * rr);
                for (int y = y0 + 4; y >= y0 - 1; y--)
                    if (s.get(x, y, z).isAir() && solidGround(s.get(x, y - 1, z))) { s.set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState()); break; }
            }
        }
    }

    // ================================================================== ruin_bridge_span

    /**
     * Weathered two-span stone arch bridge along a, centred on a ravine |a| <= 10 cut down to y = -9. Semicircular spans
     * spring from a cutwater pier and two abutments that skirt deep into the banks; ramps step down at the ends.
     * Layers: arch rings, cornice and cutwaters stand 1 proud (|d| = 4) of the spandrel walls (|d| <= 3); a sea-blue
     * inlay runs the deck. Half of the far span has fallen into the water.
     */
    /** Humped deck line: crest at the middle, ramps from |a| = 13 down to the ground at the ends. */
    static double bridgeDeck(double u) { return u <= 13 ? 4 - u * u / 90.0 : 4 - 169 / 90.0 - (u - 13) * 0.6; }

    public static void ruinBridge(Frame f, Palette p, long salt) {
        final int spring = -4, end = 18;
        final double span = 7, R = 5.5;
        Section open = (a, y) -> {
            double u = Math.abs(a);
            if (u < 1.6 && Math.sqrt(u * u + (y - 0.6) * (y - 0.6)) < 1.25) return true;     // flood oculus over the pier
            if (u < 1.5 || u > 12.5) return false;
            double r = Math.sqrt((u - span) * (u - span) + (y - spring) * (y - spring));
            return y < spring || r < R;
        };
        Section body = (a, y) -> {
            double u = Math.abs(a);
            if (u > end + 0.5 || open.solid(a, y)) return false;
            return y < bridgeDeck(u) && y >= (u <= 12.5 ? -9 : -1);
        };
        Section ring = (a, y) -> {
            double u = Math.abs(a);
            if (u < 1.5 || u > 12.5 || y < spring) return false;
            double r = Math.sqrt((u - span) * (u - span) + (y - spring) * (y - spring));
            return r >= R && r < R + 1.4 && y < bridgeDeck(u) - 0.5;
        };
        TierAt grad = (a, y) -> p.at(y, -5, 1);
        for (int a = -end; a <= end; a++)
            for (int d = -4; d <= 4; d++) {
                int u = Math.abs(a);
                if (u <= 1) skirt(f.s, f.x(a, d), f.y(-9), f.z(a, d), p.dark().full(), 6, 10);
                if (u >= 13) skirt(f.s, f.x(a, d), f.y(-1), f.z(a, d), p.dark().full(), 6, 12);
            }
        extrude(f, p, -end, end, -9, 4, -3, 3, body, grad, salt);
        for (int d : new int[]{-4, 4}) {
            extrude(f, p, -end, end, spring, 4, d, d, ring, (a, y) -> p.light(), salt);
            Direction toAxis = f.dirD(d < 0 ? 1 : -1);
            for (int a = -end; a <= end; a++) {
                int yc = (int) Math.ceil(bridgeDeck(Math.abs(a))) - 1;
                if (body.solid(a, yc + 0.5) && f.get(a, yc, d).isAir()) f.set(a, yc, d, stair(p.light(), toAxis, Half.TOP));
            }
        }
        // cutwater pier: pointed noses both sides from the water up to the springing
        for (int y = -9; y <= spring; y++)
            for (int sgn : new int[]{-1, 1}) {
                for (int a = -1; a <= 1; a++) f.set(a, y, sgn * 4, p.dark().full());
                f.set(0, y, sgn * 5, y == spring ? stair(p.dark(), f.dirD(-sgn), Half.BOTTOM) : p.dark().full());
                f.set(-1, y, sgn * 5, stair(p.dark(), f.dirA(1), Half.BOTTOM));
                f.set(1, y, sgn * 5, stair(p.dark(), f.dirA(-1), Half.BOTTOM));
            }
        // parapets (weathered gaps), gold keystones, sea-blue deck inlay
        for (int a = -16; a <= 16; a++)
            for (int sgn : new int[]{-1, 1}) {
                if (hash(a, sgn, 0, salt + 31) < 0.28) continue;
                f.set(a, (int) Math.ceil(bridgeDeck(Math.abs(a))), sgn * 3, p.light().wall());
            }
        for (int sgn : new int[]{-1, 1}) for (int d : new int[]{-4, 4}) f.set((int) (sgn * span), (int) Math.floor(spring + R + 0.3), d, p.gold());
        for (int a = -12; a <= 12; a += 4) f.set(a, (int) Math.ceil(bridgeDeck(Math.abs(a))) - 1, 0, p.energy());
        // collapse: a bite out of the far span, rubble in the water below
        for (int a = 7; a <= 12; a++)
            for (int d = 0; d <= 4; d++)
                for (int y = -4; y <= 5; y++) {
                    double e = (a - 9.5) * (a - 9.5) / 7.0 + (d - 2.8) * (d - 2.8) / 5.0 + (y - 2) * (y - 2) / 16.0;
                    if (e < 1.0 + hash(a, y, d, salt) * 0.5) f.set(a, y, d, Blocks.AIR.defaultBlockState());
                }
        for (int k = 0; k < 10; k++) {
            int a = 6 + (int) (hash(k, 0, 1, salt) * 7), d = (int) (hash(k, 1, 1, salt) * 7) - 1;
            int y = -9;
            while (!f.get(a, y, d).isAir() && y < -6) y++;
            f.set(a, y, d, weather(p, p.mid(), p.mid().full(), f.x(a, d), f.y(y), f.z(a, d), salt + 7));
        }
        // vines from the soffits and spandrels, moss on the deck
        if (!p.overgrown()) return;
        for (int a = -12; a <= 12; a++)
            for (int d = -3; d <= 3; d++) {
                if (hash(a, d, 2, salt + 13) > 0.22) continue;
                for (int y = 3; y >= -8; y--)
                    if (f.get(a, y, d).isAir() && !f.get(a, y + 1, d).isAir()) {
                        caveVine(f.s, f.x(a, d), f.y(y + 1), f.z(a, d), 2 + (int) (hash(a, d, 3, salt) * 4), salt);
                        break;
                    }
            }
        for (int a = -16; a <= 16; a++)
            for (int sgn : new int[]{-1, 1})
                if (hash(a, sgn, 4, salt + 15) < 0.35)
                    wallVine(f.s, f.x(a, sgn * 5), f.y((int) Math.ceil(bridgeDeck(Math.abs(a))) - 1), f.z(a, sgn * 5), f.dirD(-sgn), 2 + (int) (hash(a, sgn, 5, salt) * 5));
        for (int a = -16; a <= 16; a++)
            for (int d = -2; d <= 2; d++)
                if (hash(a, d, 6, salt + 19) < 0.16) {
                    int top = (int) Math.ceil(bridgeDeck(Math.abs(a)));
                    if (f.get(a, top, d).isAir() && !f.get(a, top - 1, d).isAir()) f.set(a, top, d, Blocks.MOSS_CARPET.defaultBlockState());
                }
    }

    // ================================================================== labyrinth_corridor_module

    /**
     * Tall gilded arcade, 3-layer walls: pilasters (2 long, every 8) stand at |a| = 5 into the 9-wide nave with plinth,
     * gold band and capital, and carry transverse ribs one block proud of the barrel vault (crown 18); between them the
     * main wall sits at |a| = 6 with an arched niche whose violet glass (|a| = 7) glows from behind (|a| = 8) over an
     * energy groove; round clerestory windows above. Gold guide line down the floor. {@code bays} bays of 8 along d.
     */
    public static void corridor(Frame f, Palette p, int bays, long salt) {
        corridor(f, p, bays * 8 + 1, true, salt);
    }

    /**
     * Clears a cell of the nave: anything solid the part was laid over (an older, plainer corridor) goes, but plants,
     * carpets, petals, water and the labyrinth's cloud puffs on the floor stay.
     */
    static void carve(Frame f, int a, int y, int d) {
        BlockState st = f.get(a, y, d);
        if (st.isAir() || st.canBeReplaced() || !st.getFluidState().isEmpty() || st.is(McSlimeBlocks.LABYRINTH_CLOUD.get())) return;
        f.set(a, y, d, Blocks.AIR.defaultBlockState());
    }

    /**
     * {@link #corridor(Frame, Palette, int, long)} of any length (slices d = 0..len): the nave is carved clear first,
     * so the module can be laid over an existing passage; {@code endFacade} closes the far end with a sealed door.
     * Floating corridors (labyrinth sky) close their underside with a stepped keel instead of a foundation skirt.
     */
    public static void corridor(Frame f, Palette p, int len, boolean endFacade, long salt) {
        final int springY = 12;
        Section vault = (a, y) -> {
            double r = Math.sqrt(a * a + (y - springY) * (y - springY));
            return (y >= springY && r >= 6 && r < 7.6) || (y < springY && Math.abs(a) >= 5.5 && Math.abs(a) < 8.5);
        };
        Section rib = (a, y) -> {
            double r = Math.sqrt(a * a + (y - springY) * (y - springY));
            return (y >= springY && r >= 5 && r < 7.6) || (y < springY && Math.abs(a) >= 4.5 && Math.abs(a) < 8.5);
        };
        for (int d = 0; d <= len; d++) {
            int q = Math.floorMod(d, 8);
            boolean pil = q <= 1;
            // nave: carved clear (pilaster slices keep their rib, bays open up to the main wall)
            for (int a = -5; a <= 5; a++)
                for (int y = 1; y <= 19; y++) {
                    double r = Math.sqrt(a * a + (y + 0.5 - springY) * (y + 0.5 - springY));
                    boolean open = y < springY ? Math.abs(a) <= (pil ? 4 : 5) && !(y == 11 && Math.abs(a) == 5) : r < (pil ? 5 : 6);
                    if (open) carve(f, a, y, d);
                }
            if (f.s.floating()) {
                // stepped keel under the floating corridor, a glow at the bottom of every rib
                int w0 = pil ? 12 : 11;
                for (int k = 1; k <= w0; k++) {
                    int w = w0 - k;
                    if (w < 1) break;
                    for (int a = -w; a <= w; a++) {
                        BlockState st = Math.abs(a) == w ? stair(p.dark(), f.dirA(a > 0 ? -1 : 1), Half.TOP) : p.dark().full();
                        if (w == 1 && a == 0 && q == 0) st = p.glow();
                        f.set(a, -k, d, st);
                    }
                }
            } else {
                for (int a = -11; a <= 11; a++) skirt(f.s, f.x(a, d), f.y(0), f.z(a, d), p.dark().full(), 6, 10);
            }
            // floor
            for (int a = -8; a <= 8; a++) {
                BlockState st = p.dark().full();
                if (Math.abs(a) == 4) st = p.light().full();
                if (q == 4 && Math.abs(a) <= 3) st = p.mid().full();
                if (a == 0) st = p.gold();
                if (Math.abs(a) == 3 && p.channel() != null) st = p.channel();
                f.set(a, 0, d, st);
            }
            // vault shell and (in pilaster slices) the ribs, above the springing; walls below are placed by hand
            final boolean ribSlice = pil;
            for (int a = -8; a <= 8; a++)
                for (int y = springY; y <= 20; y++) {
                    Cut c = cut(ribSlice ? rib : vault, a, y);
                    if (c == Cut.NONE) continue;
                    double r = Math.sqrt(a * a + (y + 0.5 - springY) * (y + 0.5 - springY));
                    BlockState st = shaped(p.light(), c, f);
                    if (ribSlice && Math.abs(a) <= 0 && r < 6.5) st = p.gold();
                    f.set(a, y, d, st);
                }
            for (int sgn : new int[]{-1, 1}) {
                Direction out = f.dirA(sgn);
                for (int y = 1; y < springY; y++) {
                    Tier t = p.at(y, 4, 10);
                    // outer shell and main wall
                    f.set(sgn * 8, y, d, t.full());
                    if (pil) {
                        f.set(sgn * 6, y, d, t.full());
                        f.set(sgn * 7, y, d, t.full());
                        BlockState face = y == 1 ? stair(p.dark(), out, Half.BOTTOM) : y == 10 ? p.gold() : y == 11 ? stair(p.light(), out, Half.TOP) : t.full();
                        f.set(sgn * 5, y, d, face);
                    } else {
                        double dd = q - 4.5;
                        boolean niche = y >= 2 && Math.abs(dd) <= 1.5 && (y <= 6 || dd * dd + (y + 0.5 - 6) * (y + 0.5 - 6) < 4.0);
                        if (y == 11) f.set(sgn * 5, y, d, stair(p.light(), out, Half.TOP));
                        if (y == 1) {
                            // window foot: a stepped sill under the niche glass, a light jamb foot beside it
                            boolean under = Math.abs(dd) <= 1.5;
                            f.set(sgn * 6, y, d, under ? stair(p.light(), out, Half.BOTTOM) : Math.abs(dd) <= 2.5 ? p.light().full() : t.full());
                            f.set(sgn * 7, y, d, t.full());
                        } else if (y == 7 && Math.abs(dd) == 1.5) {
                            f.set(sgn * 6, y, d, stair(p.light(), f.dirD(dd > 0 ? 1 : -1), Half.TOP));
                            f.set(sgn * 7, y, d, p.window());
                            f.set(sgn * 8, y, d, p.glow());
                        } else if (niche) {
                            f.set(sgn * 6, y, d, Blocks.AIR.defaultBlockState());
                            f.set(sgn * 7, y, d, p.window());
                            f.set(sgn * 8, y, d, p.glow());
                        } else {
                            boolean frame = Math.abs(dd) <= 2.5 && (y <= 7 ? Math.abs(dd) > 1.5 : dd * dd + (y + 0.5 - 6) * (y + 0.5 - 6) < 7.3);
                            f.set(sgn * 6, y, d, frame ? p.light().full() : t.full());
                            f.set(sgn * 7, y, d, t.full());
                        }
                    }
                }
                // lunette in each bay: a glowing panel set into the vault's inner skin (the shell stays closed outside)
                if (!pil && (q == 4 || q == 5))
                    for (int y = 13; y <= 14; y++) f.set(sgn * 6, y, d, p.glow());
                // outer wall courses between the buttresses: plinth, string course and cornice cast shadow lines
                f.set(sgn * 9, 0, d, p.dark().full());
                f.set(sgn * 10, 0, d, p.dark().full());
                if (!pil) {
                    Direction in = f.dirA(-sgn);
                    f.set(sgn * 10, 1, d, stair(p.dark(), in, Half.BOTTOM));
                    f.set(sgn * 10, 6, d, slab(p.mid(), SlabType.TOP));
                    f.set(sgn * 10, 11, d, stair(p.light(), in, Half.TOP));
                } else {
                    f.set(sgn * 11, 0, d, p.dark().full());
                }
                // outer shell keeps the niche glow inside; buttresses stand out beyond it at the pilasters
                for (int y = 1; y <= 11; y++) f.set(sgn * 9, y, d, p.at(y, 4, 10).full());
                f.set(sgn * 9, 12, d, stair(p.light(), f.dirA(-sgn), Half.BOTTOM));
                f.set(sgn * 8, 12, d, p.light().full());
                if (pil)
                    for (int y = 1; y <= 12; y++) {
                        f.set(sgn * 10, y, d, y == 12 ? stair(p.mid(), f.dirA(-sgn), Half.BOTTOM) : y == 9 ? p.gold() : p.at(y, 4, 10).full());
                        if (y <= 6) f.set(sgn * 11, y, d, y == 6 ? stair(p.dark(), f.dirA(-sgn), Half.BOTTOM) : p.dark().full());
                    }
            }
            // hanging lamp under every other rib crown
            if (q == 0 && Math.floorMod(d, 16) == 8) {
                f.set(0, 16, d, Blocks.IRON_CHAIN.defaultBlockState());
                f.set(0, 15, d, Blocks.IRON_CHAIN.defaultBlockState());
                f.set(0, 14, d, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
        if (!endFacade) return;
        // far end: a closed facade with a sealed, glowing arched doorway
        int e = len + 1;
        for (int a = -9; a <= 9; a++)
            for (int y = 0; y <= 20; y++) {
                double r = Math.sqrt(a * a + (y + 0.5 - springY) * (y + 0.5 - springY));
                if (y >= springY && r >= 7.6) continue;
                if (Math.abs(a) > 8) continue;
                double dr = Math.sqrt(a * a + (y + 0.5 - 5) * (y + 0.5 - 5));
                boolean door = y >= 1 && Math.abs(a) <= 2 && (y <= 5 || dr < 2.6);
                boolean doorFrame = !door && y >= 1 && Math.abs(a) <= 3 && (y <= 5 || dr < 3.6);
                f.set(a, y, e, door ? p.glow() : doorFrame ? p.gold() : p.at(y, 4, 10).full());
            }
    }

    // ================================================================== ecodome_shell

    /**
     * Mini terrarium after SR2's Terrarium dome: a 3-deep stone base ring (stepped plinth, wall, inner planter lip) with
     * an arched entrance, a bronze collar, then a clear glass hemisphere braced by stone meridian ribs, two latitude rings
     * and an oculus. Inside: grass, a pale path, a flowering tree, a pond and glow-berry vines hanging from the ribs.
     */
    public static void ecodome(ArchSink s, int cx, int y0, int cz, Palette p, long salt) {
        final double R = 11;
        final int cy = y0 + 3;
        if (s.floating()) islet(s, cx, y0 - 1, cz, 14.5, p, salt);
        for (int dx = -14; dx <= 14; dx++)
            for (int dz = -14; dz <= 14; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                int x = cx + dx, z = cz + dz;
                Direction in = inward(dx, dz);
                boolean entrance = dz > 0 && Math.abs(dx) <= 1;
                if (r < 13.5) skirt(s, x, y0, z, p.dark().full(), 6, 10);
                // base ring: plinth step (outer), wall (middle), planter lip (inner)
                if (r >= 12.5 && r < 13.5 && !entrance) s.set(x, y0, z, stair(p.dark(), in, Half.BOTTOM));
                if (r >= 10.5 && r < 12.5) {
                    for (int y = 0; y <= 2; y++) {
                        boolean door = entrance && (y <= 2);
                        if (door) continue;
                        BlockState st = r < 11.5 ? (y == 2 ? slab(p.light(), SlabType.BOTTOM) : p.mid().full()) : (y == 2 ? p.light().full() : p.at(y, 0, 1).full());
                        s.set(x, y0 + y, z, st);
                    }
                    if (!entrance) s.set(x, y0 + 3, z, r < 11.5 ? Blocks.AIR.defaultBlockState() : p.accentMetal());
                }
                // entrance frame: a gilded arch through the ring
                if (dz > 0 && r >= 10.5 && r < 13.5 && Math.abs(dx) == 2) for (int y = 0; y <= 3; y++) s.set(x, y0 + y, z, p.light().full());
                if (dz > 0 && r >= 10.5 && r < 13.5 && Math.abs(dx) <= 2) s.set(x, y0 + 4, z, Math.abs(dx) == 0 ? p.gold() : p.light().full());
                if (dz > 0 && r >= 10.5 && r < 13.5 && Math.abs(dx) <= 1) s.set(x, y0 + 3, z, Math.abs(dx) == 0 ? Blocks.AIR.defaultBlockState() : stair(p.light(), dx < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
                // interior floor
                if (r < 10.5) {
                    s.set(x, y0 - 1, z, Blocks.GRASS_BLOCK.defaultBlockState());
                    if (Math.abs(dx) <= 1 && dz > 2) s.set(x, y0 - 1, z, p.light().full());
                }
                if (entrance && r >= 10.5 && r < 13.6) s.set(x, y0 - 1, z, p.light().full());
            }
        // glass shell with ribs
        for (int dx = -12; dx <= 12; dx++)
            for (int dz = -12; dz <= 12; dz++)
                for (int y = cy; y <= cy + 12; y++) {
                    double ey = y + 0.5 - cy, dist = Math.sqrt(dx * dx + dz * dz + ey * ey);
                    if (Math.abs(dist - R) > 0.55) continue;
                    int x = cx + dx, z = cz + dz;
                    double rh = Math.sqrt(dx * dx + dz * dz);
                    double phi = Math.atan2(dz, dx), slot = Math.round(phi / (Math.PI / 4)) * (Math.PI / 4);
                    boolean meridian = Math.abs(rh * Math.sin(phi - slot)) < 0.6 && rh >= 2.4;
                    double elev = Math.asin(Math.min(1, ey / dist));
                    boolean ring1 = Math.abs(elev - Math.toRadians(28)) * R < 0.55;
                    boolean ring2 = Math.abs(elev - Math.toRadians(55)) * R < 0.55;
                    boolean oculus = rh >= 1.5 && rh < 2.9 && ey > R - 2.5;
                    boolean collar = y == cy;
                    BlockState st = p.glass();
                    if (collar) st = p.accentMetal();
                    else if (oculus) st = p.light().full();
                    else if (meridian || ring1 || ring2) st = (meridian && (ring1 || ring2)) ? p.gold() : p.light().full();
                    if (dz > 0 && Math.abs(dx) <= 1 && y <= cy + 1) st = Blocks.AIR.defaultBlockState();
                    s.set(x, y, z, st);
                }
        s.set(cx, cy + 11, cz, p.glow());
        // garden: tree, pond, flowers
        for (int y = 0; y <= 5; y++) s.set(cx, y0 + y, cz, Blocks.OAK_LOG.defaultBlockState());
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++)
                for (int dy = -2; dy <= 3; dy++) {
                    double e = dx * dx + dz * dz + dy * dy * 1.6;
                    if (e > 9.5 || (dx == 0 && dz == 0 && dy <= 0)) continue;
                    if (hash(dx, dy, dz, salt) < 0.08) continue;
                    Block leaf = hash(dx, dy, dz, salt + 1) < 0.4 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES;
                    s.set(cx + dx, y0 + 6 + dy, cz + dz, leaf.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                }
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++) {
                double e = Math.sqrt(dx * dx + dz * dz * 1.4);
                if (e > 2.8) continue;
                int x = cx + 5 + dx, z = cz + 3 + dz;
                s.set(x, y0 - 2, z, Blocks.CLAY.defaultBlockState());
                s.set(x, y0 - 1, z, Blocks.WATER.defaultBlockState());
                if (hash(dx, 0, dz, salt + 3) < 0.15) s.set(x, y0, z, Blocks.LILY_PAD.defaultBlockState());
            }
        for (int dx = -10; dx <= 10; dx++)
            for (int dz = -10; dz <= 10; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                int x = cx + dx, z = cz + dz;
                if (r >= 10 || !s.get(x, y0 - 1, z).is(Blocks.GRASS_BLOCK) || !s.get(x, y0, z).isAir()) continue;
                double h = hash(dx, 7, dz, salt + 5);
                Block plant = h < 0.12 ? Blocks.FERN : h < 0.2 ? Blocks.ALLIUM : h < 0.28 ? Blocks.AZURE_BLUET : h < 0.4 ? Blocks.SHORT_GRASS : h < 0.46 ? Blocks.MOSS_CARPET : null;
                if (plant != null) s.set(x, y0, z, plant.defaultBlockState());
            }
        // glow-berry vines from the upper latitude ring
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8 + 0.2;
            double ey = R * Math.sin(Math.toRadians(55)) - 1, rh = Math.sqrt(R * R - (ey + 1) * (ey + 1)) - 0.6;
            int x = cx + (int) Math.round(Math.cos(a) * rh), z = cz + (int) Math.round(Math.sin(a) * rh), y = cy + (int) Math.floor(ey) + 1;
            for (int yy = y + 2; yy >= y - 2; yy--)
                if (s.get(x, yy, z).isAir() && !s.get(x, yy + 1, z).isAir()) { caveVine(s, x, yy + 1, z, 2 + (int) (hash(k, 0, 0, salt) * 4), salt); break; }
        }
    }

    // ================================================================== islet & pillar_cluster

    /**
     * A floating islet for parts set out in the labyrinth's sky: a disc of dressed stone with a moss rim on top at
     * {@code yTop}, tapering underneath like the labyrinth's fragments to a glowing point.
     */
    public static void islet(ArchSink s, int cx, int yTop, int cz, double R, Palette p, long salt) {
        int ri = (int) Math.ceil(R);
        for (int dx = -ri; dx <= ri; dx++)
            for (int dz = -ri; dz <= ri; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r >= R) continue;
                int x = cx + dx, z = cz + dz;
                double depth = 1 + (R - r) * 1.15 + hash(x, 0, z, salt + 41) * 1.6;
                for (int k = 0; k < depth; k++) {
                    BlockState st = k == 0 ? (r >= R - 1.2 ? Blocks.MOSS_BLOCK.defaultBlockState() : p.mid().full())
                            : k <= 2 ? p.mid().full() : p.dark().full();
                    if (k + 1 >= depth && r < 1.2) st = p.glow();
                    s.set(x, yTop - k, z, st);
                }
            }
    }

    /**
     * pillar_cluster: {@code n} pillars standing on a circle (a colonnade fragment), each with its own height; on
     * weathered palettes some are broken off with their drums fallen beside them.
     */
    public static void pillarCluster(ArchSink s, int cx, int y0, int cz, int n, double radius, Palette p, long salt) {
        double start = hash(cx, 3, cz, salt) * Math.PI * 2;
        for (int i = 0; i < n; i++) {
            double a = start + i * Math.PI * 2 / n;
            int x = cx + (int) Math.round(Math.cos(a) * radius), z = cz + (int) Math.round(Math.sin(a) * radius);
            int h = 10 + (int) (hash(i, 1, 0, salt) * 5);
            boolean broken = p.weathered() && hash(i, 2, 0, salt) < 0.55;
            pillar(s, x, y0, z, h, p, broken, salt + i * 101L);
        }
    }
}
