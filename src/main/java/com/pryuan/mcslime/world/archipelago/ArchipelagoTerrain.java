package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import com.pryuan.mcslime.world.terrain.Mat;
import com.pryuan.mcslime.world.terrain.Sculpt;
import com.pryuan.mcslime.world.terrain.TerrainKitBuilder;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import com.pryuan.mcslime.world.terrain.TerrainKits.Zone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Puts the SR2 zone terrain fields ({@link TerrainKits}) inside the 2,400-block archipelago.
 *
 * <p>{@link ArchipelagoTopology} still decides where every island, strait, coast and story anchor is.
 * Inside each island the zone's own field takes over: Rainbow Fields' domes, slabs and terraced coves,
 * Ember Valley's canyons and lava-crack plains, Starlight Strand's marsh and cliff islands split
 * pink / blue along the archipelago's biome line, Powderfall's glacier walls and ice caves. Near
 * coasts, the Conservatory plaza, the story-structure anchors and the core edge the field is blended
 * back into the topology's own height, so straits, structures and the vanilla rim stay as they were.
 *
 * <p>Fields are continuous and evaluated per chunk window, so terrain lines up across chunk borders.
 */
public final class ArchipelagoTerrain {
    /** World y of the kits' local y 0: puts the kits' sea level (local {@link TerrainKits#BASE}) on world sea level. */
    public static final int BASE_Y = ArchipelagoTopology.SEA_LEVEL - TerrainKits.BASE;

    /** Chunk coordinates of the story structures, which need the topology's own ground around them. */
    private static final int[][] ANCHORS = {
            {-14, -12}, {14, 14}, {-16, 16}, {-112, -44}, {0, -108},
            // the Starlight Gordos' own caves (Honey, Angler, Hunter): each template raises its own knoll on the ground
            {94, 56}, {50, 78}, {69, 91},
            // the blue side's Flutter door crag (ss_flutter_ledge), away from the Flutter Gordo's rift
            {63, 108}
            // (-46, -24) ev_rock_cavern and (-82, -52) ev_batty_lava_cave are gone too: the Ember kit raises a massif
            // over each and hollows it into a big natural cavern (withGrotto), their rooms at a fixed height
            // (-64, -76) ev_waterfall_vault is gone from this list: the Ember kit raises its cliff itself (withVault);
            // so is (96, 98) ss_labyrinth_rift: the Starlight kit opens the giant wall around it (withRift)
            // and (58, 54) ss_gordo_caves: the Ringtail's terrace stands on a level pad of its own (RINGTAIL_PAD)
    };

    /**
     * The plort doors out in the open ({@code datagen.StoryDoorSites}): {chunk x, chunk z, the ground's top block y}. Each
     * stands on a level pad of its own, the same height in every world, that runs out into the zone's ground; its building
     * turns about the chunk's corner (the pad's middle) and its start_height is three under the pad. Order: Batty and
     * Angler in Ember; Honey, Pink, Angler, the Flutter wall, Hunter and Rock (by the beach) in Starlight.
     */
    static final int[][] DOOR_PADS = {{-46, -30, 72}, {-59, -17, 73}, {57, 45, 64}, {71, 62, 64}, {56, 65, 64}, {85, 86, 64}, {75, 81, 64}, {39, 51, 64}};
    /** The Ringtail's terrace ({@code datagen.RingtailTerrace}): the block x, z of its template's middle and its ground's y. */
    static final int[] RINGTAIL_PAD = {942, 876, 64};
    /**
     * The Powderfall summit's level middle ({@code pb_saber_return}: the arrival cave; its Saber Gordo moved to {@link #FALLS_X}): block x, z, the
     * ground's y. Unlike the pads it only flattens the topology's own ground, which rolls up into snow hills round it.
     */
    static final int[] SUMMIT_PAD = {8, -1720, 108};
    /** The middle of the Steamy Falls table in Powderfall's hot-spring basin (the kit's SteamyFalls holds its shape). */
    static final int FALLS_X = -88, FALLS_Z = -1435;
    /** Powderfall's map node, south-east of the springs as in SR2 (pb_map_node). */
    static final int NODE_X = 95, NODE_Z = -1391;
    /** Every level pad: block x, z, the ground's y. */
    private static final int[][] PADS = java.util.stream.Stream.concat(java.util.Arrays.stream(DOOR_PADS).map(p -> new int[]{p[0] * 16, p[1] * 16, p[2]}),
            java.util.stream.Stream.of(RINGTAIL_PAD)).toArray(int[][]::new);
    /** A pad is level this far from its middle (a building reaches 38), and the zone's own ground again this far out. */
    static final int PAD_LEVEL = 40, PAD_END = 68;
    /** Trees keep this much further from a pad's middle than from a portal ring's: no crown reaches the building's corners. */
    static final int PAD_TREES = 40;

    /** The door pad this column lies on or beside, or null. */
    private static int @org.jspecify.annotations.Nullable [] doorPad(int x, int z) {
        for (int[] p : PADS) if (Math.abs(x - p[0]) < PAD_END && Math.abs(z - p[1]) < PAD_END && Math.hypot(x - p[0], z - p[1]) < PAD_END) return p;
        return null;
    }

    /**
     * ev_waterfall_vault: its corner (the jigsaw pivot, chunk -64, -76's minimum) and its floor block's world y. The
     * structure's start_height is one higher (97): jigsaw places a single-element piece one below its start y.
     */
    public static final int VAULT_PIVOT_X = -64 * 16, VAULT_PIVOT_Z = -76 * 16, VAULT_FLOOR_Y = 96;

    /**
     * ev_rock_cavern and ev_batty_lava_cave (Ember reshape): their corners (chunk minimums) and floor blocks' world y.
     * Their start_height is one higher (73, 79), for the same jigsaw reason as the vault's.
     */
    public static final int ROCK_CAVERN_PIVOT_X = -46 * 16, ROCK_CAVERN_PIVOT_Z = -24 * 16, ROCK_CAVERN_FLOOR_Y = 72;
    public static final int LAVA_CAVE_PIVOT_X = -82 * 16, LAVA_CAVE_PIVOT_Z = -52 * 16, LAVA_CAVE_FLOOR_Y = 78;

    /**
     * ss_labyrinth_rift (route A M3): its corner (chunk 96, 98's minimum) and floor block's world y, the height of the
     * south platform's top step. Its start_height is 87 for the same jigsaw reason as the vault's.
     */
    public static final int RIFT_PIVOT_X = 96 * 16, RIFT_PIVOT_Z = 98 * 16, RIFT_FLOOR_Y = 86;

    /**
     * ss_gordo_caves as it was, a cave in a knoll (TerrainKits.StarlightStrand.withGordoCaves; no world makes it any more, see
     * RINGTAIL_PAD): its corner (chunk 58, 54's minimum) and floor block's world y, one over the marsh's
     * water, level with the causeway the routes leave on. Its start_height is one higher (64), as for the vault.
     */
    public static final int GORDO_CAVES_PIVOT_X = 58 * 16, GORDO_CAVES_PIVOT_Z = 54 * 16, GORDO_CAVES_FLOOR_Y = 63;

    /** The giant wall's centre line (world radius): it runs through the rift room, 2208 from the world centre. */
    public static final int STARLIGHT_WALL_R = 2200;

    private static volatile Bound bound;

    private record Bound(long seed, TerrainKits.Field[] fields) {}

    /** Ember Valley's buildings: {x, z, radius} the rock mountains and bowls keep clear of (arrival, Tabby plateau, Labyrinth gate). */
    private static final double[][] EMBER_KEEP = {{-824, -472, 58}, {-856, -1048, 46}, {-1784, -696, 130}};

    /**
     * SR2's rock mountains (zoneGorge_Area2, 3 and 4 seen from above: three of them with low country between), as
     * {x, z, foot radius, height over the plateau}. The first two stand either side of the way north from the arrival.
     */
    private static final double[][] EMBER_MOUNTAINS = {{-980, -760, 134, 62}, {-685, -800, 96, 50}, {-1090, -410, 122, 58},
            {-1050, -90, 104, 48}, {-735, -1290, 92, 44}, {-1130, -1450, 104, 44},
            // charred rock on the volcanic side
            {-1520, -420, 110, 50}, {-1800, -260, 96, 44}, {-1880, -1130, 90, 46}};

    /** Curved ridges round a glade (zoneGorge_Area2's long arc): {x, z, radius, from, to, half width, height}. */
    private static final double[][] EMBER_RIDGES = {{-824, -472, 82, 2.5, 4.6, 12, 24}, {-856, -1048, 74, -1.1, 1.3, 11, 22}, {-860, -180, 70, 3.4, 5.6, 11, 20}};

    /** Starlight Strand's buildings: {x, z, radius} the rock country keeps clear of (arrival, Honey, Angler, Hunter, Flutter). */
    private static final double[][] STRAND_KEEP = {{840, 808, 60}, {1512, 904, 46}, {808, 1256, 46}, {1112, 1464, 46}, {1016, 1736, 50}};

    /**
     * SR2's rock clusters in the Strand (zoneStrand seen from above: groups of round-topped rocks with low marsh between),
     * as {x, z, foot radius, height over the marsh}; each group is a high one with one or two lower ones grown into it.
     */
    private static final double[][] STRAND_MOUNTAINS = {
            {1140, 720, 84, 42}, {1215, 690, 60, 28}, {1085, 665, 52, 20}, {1400, 690, 80, 38}, {1460, 745, 58, 25}, {1345, 635, 50, 18},
            {1620, 1120, 92, 46}, {1565, 1180, 60, 28}, {1655, 1035, 58, 30}, {740, 1020, 76, 36}, {695, 1090, 56, 24}, {795, 955, 44, 15},
            {1000, 1210, 84, 42}, {1065, 1155, 58, 27}, {940, 1160, 48, 19}, {850, 1530, 80, 40}, {915, 1575, 56, 26}, {775, 1475, 60, 23},
            {1290, 1530, 80, 32}, {1240, 1595, 50, 19}, {800, 610, 64, 30}, {740, 565, 48, 17}, {1700, 760, 70, 36}, {1750, 695, 52, 22}};

    /** Curved ridges round the great tree's glade and the Honey cave: {x, z, radius, from, to, half width, height}. */
    private static final double[][] STRAND_RIDGES = {{1240, 1020, 128, -1.0, 0.75, 12, 20}, {1512, 904, 76, -0.6, 1.5, 11, 18}, {840, 808, 84, 2.4, 4.3, 11, 18}};

    /** The Rainbow Fields' buildings (cotton cave, phosphor rift, pink geyser ledge) whose ground stays as it is: {x, z, radius}. */
    private static final double[][] FIELDS_KEEP = {{232, 232, 44}, {-248, 264, 56}, {-216, -184, 46}};

    /** SR2's rocky hills in the fields (zoneFields from above: a few high ones far from the middle), {x, z, foot radius, height over the meadow}. */
    private static final double[][] FIELDS_MOUNTAINS = {
            {262, -268, 80, 32}, {200, -322, 52, 17}, {322, -205, 54, 20}, {345, 90, 60, 26}, {385, 30, 44, 15}, {325, 172, 46, 16},
            {186, 296, 54, 28}, {128, 318, 46, 17}, {78, 345, 40, 13}, {80, -325, 58, 22}, {140, -362, 44, 14}, {-345, 130, 50, 18}};

    /** Its chains of round hills between the ponds: {x, z, radius, from, to, half width, height}. */
    private static final double[][] FIELDS_RIDGES = {{205, -60, 128, -2.5, -0.9, 12, 13}, {205, -60, 135, 0.15, 1.15, 12, 12},
            {60, -200, 80, 2.4, 4.4, 11, 11}, {110, 230, 62, 0.7, 2.6, 11, 11}, {-60, 230, 70, -2.6, -1.2, 10, 9}};

    /** SR2's snow terraces on Powderfall's empty snowfields, east and west of the hot springs and round the summit: {x, z, foot radius, height over the snow}. */
    private static final double[][] BLUFFS_MOUNTAINS = {
            {-396, -1552, 88, 34}, {-404, -1352, 74, 26}, {372, -1552, 90, 32}, {398, -1348, 74, 28}, {-384, -1900, 74, 26}, {172, -1930, 62, 24},
            {412, -1880, 66, 22}, {-176, -1650, 52, 18}, {186, -1655, 54, 20}, {-190, -1290, 46, 15}, {196, -1284, 46, 15}, {-330, -1650, 50, 16}};

    /** Curved snow ridges between them: {x, z, radius, from, to, half width, height}. */
    private static final double[][] BLUFFS_RIDGES = {{-400, -1450, 74, 2.0, 4.3, 11, 13}, {392, -1450, 74, -1.1, 1.0, 11, 13}, {-300, -1900, 66, -1.2, 0.9, 10, 11}, {300, -1880, 60, 1.8, 3.9, 10, 11}};

    private ArchipelagoTerrain() {}

    /** Binds the fields to the world seed; call when the overworld loads, before chunks generate. */
    public static void bind(long seed) {
        Bound b = bound;
        if (b != null && b.seed == seed) return;
        TerrainKits.Field[] fields = new TerrainKits.Field[Zone.values().length];
        for (Zone z : Zone.values()) fields[z.ordinal()] = z.field(seed ^ (0x5DEECE66DL * (z.ordinal() + 1)));
        // Rainbow Fields: limestone highland north-west past the geyser ledge, ravine + arch bridge west, hills south-east
        // the Conservatory is gone: the kit owns the centre too and lays the empty spawn plateau (top block at
        // CONSERVATORY_PLATEAU_Y) with its boulder rim, two gaps and three portal niches
        ((TerrainKits.RainbowFields) fields[Zone.RAINBOW_FIELDS.ordinal()]).withLayout()
                .withSpawnPlateau(ArchipelagoTopology.PLATEAU_X, ArchipelagoTopology.PLATEAU_Z, ArchipelagoTopology.CONSERVATORY_PLATEAU_Y - BASE_Y + 1.0)
                .withCrags(FIELDS_KEEP, FIELDS_MOUNTAINS, FIELDS_RIDGES, share(Zone.RAINBOW_FIELDS));
        // Ember Valley: amber creek valley east, teal waterfall country north (around ev_waterfall_vault), volcanic
        // highland west of the biome split with a volcano cone between the lava cave and the labyrinth gate
        ((TerrainKits.EmberValley) fields[Zone.EMBER_VALLEY.ordinal()])
                .withLayout(ArchipelagoTopology::emberVolcanoT, -950, -1150, -1560, -1060, 150)
                // route A: the waterfall cliff of the three-statue vault (story_ev_waterfall_vault sits at a fixed y)
                .withVault(VAULT_PIVOT_X, VAULT_PIVOT_Z, VAULT_FLOOR_Y - BASE_Y)
                // the big caves: a geyser cavern under a boulder massif (Rock Gordo) and a lava cave in the highland
                .withGrotto(ROCK_CAVERN_PIVOT_X, ROCK_CAVERN_PIVOT_Z, ROCK_CAVERN_FLOOR_Y - BASE_Y,
                        TerrainKits.StarlightStrand.jigsawRotation(seed, ROCK_CAVERN_PIVOT_X >> 4, ROCK_CAVERN_PIVOT_Z >> 4), 0)
                .withGrotto(LAVA_CAVE_PIVOT_X, LAVA_CAVE_PIVOT_Z, LAVA_CAVE_FLOOR_Y - BASE_Y,
                        TerrainKits.StarlightStrand.jigsawRotation(seed, LAVA_CAVE_PIVOT_X >> 4, LAVA_CAVE_PIVOT_Z >> 4), 1)
                // The Donut, the amber valley's hollow stone ring
                .withDonut(-860, -180, 0.6)
                .withCrags(EMBER_KEEP, EMBER_MOUNTAINS, EMBER_RIDGES, share(Zone.EMBER_VALLEY));
        // Starlight's great tree stands at the strand's centre; blue west / pink east, the seam runs through its trunk
        TerrainKits.StarlightStrand strand = (TerrainKits.StarlightStrand) fields[Zone.STARLIGHT_STRAND.ordinal()];
        strand.withSide((x, z) -> ArchipelagoTopology.starlightSide(x + gateShift(strand, x, z), z), 1, 0)
                .withHeart(ArchipelagoTopology.STARLIGHT_TREE_X, ArchipelagoTopology.STARLIGHT_TREE_Z)
                // golden heights along the north shore (z ~ 220); the Labyrinth's giant wall on the outer rim, broken
                // open by a cleft around the ss_labyrinth_rift gate room (chunk 96, 98), whose turn is predicted
                .withLayout(220, STARLIGHT_WALL_R, RIFT_PIVOT_X + 9, RIFT_PIVOT_Z + 9)
                .withRift(RIFT_PIVOT_X, RIFT_PIVOT_Z, RIFT_FLOOR_Y - BASE_Y,
                        TerrainKits.StarlightStrand.jigsawRotation(seed, RIFT_PIVOT_X >> 4, RIFT_PIVOT_Z >> 4))
                // (the Ringtail sits out in the open now, on a terrace of its own over RINGTAIL_PAD: no knoll with a cave here)
                .withCrags(STRAND_KEEP, STRAND_MOUNTAINS, STRAND_RIDGES, share(Zone.STARLIGHT_STRAND));
        // Powderfall: snow slope at the southern landing (z ~ -1220), sunken hot-spring oasis, high glaciers north
        // toward the pb_saber_return anchor (8, -1720) and beyond
        ((TerrainKits.PowderfallBluffs) fields[Zone.POWDERFALL_BLUFFS.ordinal()])
                .withLayout(-1220, -2180, 0, -1450, 230, 120)
                // the pb_saber_return shelf: a cliff-walled glacier summit, flush with the topology's y=108 shelf,
                // reached at night by aurora bridges
                .withSummit(8, -1720, 108 - BASE_Y, 92)
                // SR2's Steamy Falls: the table west of the hot springs with the Saber Gordo on it (pb_saber_spring)
                .withFalls(FALLS_X, FALLS_Z).withMapNode(NODE_X, NODE_Z)
                // the skyline around the oasis basin: wave arch west, hooked fang and rib arch east, monolith peaks north
                .withSkyline()
                .withCrags(BLUFFS_MOUNTAINS, BLUFFS_RIDGES, share(Zone.POWDERFALL_BLUFFS));
        int[][] rings = java.util.stream.Stream.concat(java.util.Arrays.stream(portalRings(seed)),
                java.util.Arrays.stream(PADS).map(p -> new int[]{p[0], p[1], PAD_TREES})).toArray(int[][]::new);
        for (TerrainKits.Field f : fields) if (f != null) f.withPortalRings(rings);
        bound = new Bound(seed, fields);
    }

    /**
     * The seam ends in the middle of the Labyrinth gate's garden, and in half of all worlds the garden lies 31 blocks further
     * west (its old jigsaw turn, {@link com.pryuan.mcslime.world.FixedTemplateStructure}): the ground's colours follow it there.
     */
    private static double gateShift(TerrainKits.StarlightStrand strand, double x, double z) {
        double[] corner = strand.riftWorld(0, 0);
        double middle = corner[0] + 16, off = ArchipelagoTopology.STARLIGHT_SEAM_END_X - middle;
        if (off == 0) return 0;
        double t = Math.clamp((180 - Math.hypot(x - middle, z - corner[1] - 16)) / 120, 0, 1);
        return off * t * t * (3 - 2 * t);
    }

    /** The bound Rainbow Fields kit (arch-kit ruin sites), or null before the world binds. */
    public static TerrainKits.RainbowFields rainbow() {
        Bound b = bound;
        return b == null ? null : (TerrainKits.RainbowFields) b.fields[Zone.RAINBOW_FIELDS.ordinal()];
    }

    /** The planned wild fruit trees of a chunk ({@link com.pryuan.mcslime.world.terrain.TreePlan}): only where the zone's kit paints the ground. */
    public static void fruitTrees(int chunkX, int chunkZ, java.util.function.Consumer<com.pryuan.mcslime.world.terrain.TreePlan.Site> out) {
        Bound b = bound;
        if (b == null) return;
        int x0 = chunkX << 4, z0 = chunkZ << 4;
        for (Zone zone : Zone.values()) {
            b.fields[zone.ordinal()].fruitTrees(x0, z0, x0 + 15, z0 + 15, t -> {
                if (kitZone(t.x(), t.z()) == zone) out.accept(t);
            });
        }
    }

    /** A zone's kit over one window of the bound world, trees and plants included: what its chunks are made from (tests look at it). */
    static com.pryuan.mcslime.world.terrain.Sculpt window(Zone zone, int x0, int z0, int x1, int z1) {
        return bound.fields[zone.ordinal()].sculpt(x0, z0, x1, z1, feather(zone));
    }

    /** The zone kit that paints a column, or null (sea, core edge, unbound). */
    public static Zone kitZone(int x, int z) {
        if (bound == null) return null;
        Zone zone = ownerZone(x, z);
        return owns(x, z, zone) ? zone : null;
    }

    /**
     * World y of the top solid block of a kit column's raw terrain (no trees or plants), or {@link Integer#MIN_VALUE}
     * when no kit paints the column or water / lava lies on top. Deterministic per seed, so every chunk agrees on it.
     */
    public static int kitGround(int x, int z) {
        Bound b = bound;
        if (b == null) return Integer.MIN_VALUE;
        Zone zone = ownerZone(x, z);
        if (!owns(x, z, zone)) return Integer.MIN_VALUE;
        Mat[] col = new Mat[TerrainKits.HEIGHT];
        b.fields[zone.ordinal()].column(x, z, feather(zone), col);
        for (int ly = col.length - 1; ly >= 0; ly--) {
            Mat m = col[ly];
            if (m == null || m == Mat.AIR) continue;
            if (m.fluid()) return Integer.MIN_VALUE;
            if (!m.solid()) continue;
            return BASE_Y + ly;
        }
        return Integer.MIN_VALUE;
    }

    /** The fluid on top of a kit column ({@link Mat#WATER} or {@link Mat#LAVA}), or null: read-only, for the region map. */
    public static Mat kitTopFluid(int x, int z) {
        Bound b = bound;
        if (b == null) return null;
        Zone zone = ownerZone(x, z);
        if (!owns(x, z, zone)) return null;
        Mat[] col = new Mat[TerrainKits.HEIGHT];
        b.fields[zone.ordinal()].column(x, z, feather(zone), col);
        for (int ly = col.length - 1; ly >= 0; ly--) {
            Mat m = col[ly];
            if (m == null || m == Mat.AIR) continue;
            if (m.fluid()) return m;
            if (m.solid()) return null;
        }
        return null;
    }

    /**
     * The great portal rings lying on the ground: their building's chunk and the ring's middle in its template
     * (PortalRingSitesTest holds the same places against the templates). A fifth number: the building is never turned.
     */
    static final int[][] PORTAL_RINGS = {
            {-14, -12, 22, 49}, {14, 14, 24, 57}, {-52, -30, 12, 12}, {52, 50, 12, 12}, {-54, -66, 15, 15}, {0, -108, 8, 2, 1}, {-7, -91, 5, 11, 1}
    };

    /** Where those rings' middles (x, z) are in the world of this seed: each building turns about its chunk's corner. */
    static int[][] portalRings(long seed) {
        int[][] out = new int[PORTAL_RINGS.length][];
        for (int i = 0; i < out.length; i++) {
            int[] p = PORTAL_RINGS[i];
            int x = p[2], z = p[3];
            for (int k = p.length > 4 ? 0 : TerrainKits.StarlightStrand.jigsawRotation(seed, p[0], p[1]); k > 0; k--) {
                int t = x;
                x = -z;
                z = t;
            }
            out[i] = new int[]{p[0] * 16 + x, p[1] * 16 + z};
        }
        return out;
    }

    /**
     * True within {@code dist} of a story structure, a route A set piece (vault, rift, Gordo caves, the Starlight
     * tree, the Saber summit, Powderfall's skyline landmarks) or the spawn plateau: arch-kit ruins keep away from them.
     */
    public static boolean nearSetPiece(int x, int z, double dist) {
        for (int[] a : ANCHORS) if (Math.hypot(x - (a[0] * 16 + 8), z - (a[1] * 16 + 8)) < dist) return true;
        for (int[] p : PADS) if (Math.hypot(x - p[0], z - p[1]) < dist) return true;
        if (emberGateDist(x, z) < dist) return true;
        int[][] more = {{VAULT_PIVOT_X + 8, VAULT_PIVOT_Z + 8}, {RIFT_PIVOT_X + 8, RIFT_PIVOT_Z + 8},
                {ROCK_CAVERN_PIVOT_X + 8, ROCK_CAVERN_PIVOT_Z + 8}, {LAVA_CAVE_PIVOT_X + 8, LAVA_CAVE_PIVOT_Z + 8}, {-860, -180},
                {GORDO_CAVES_PIVOT_X + 8, GORDO_CAVES_PIVOT_Z + 8},
                {ArchipelagoTopology.STARLIGHT_TREE_X, ArchipelagoTopology.STARLIGHT_TREE_Z}, {8, -1720},
                {FALLS_X - 30, FALLS_Z}, {FALLS_X, FALLS_Z}, {FALLS_X + 30, FALLS_Z}, {NODE_X, NODE_Z}};
        for (int[] a : more) if (Math.hypot(x - a[0], z - a[1]) < dist + 20) return true;
        for (com.pryuan.mcslime.world.terrain.IceSculpture s : glacierSkyline()) {
            if (s.name().startsWith("block_")) continue;   // the small snowfield blocks do not push ruins away
            if (x > s.minX - dist && x < s.maxX + dist && z > s.minZ - dist && z < s.maxZ + dist) return true;
        }
        return Math.hypot(x, z) < 150 + dist;
    }

    /** World positions of every aurora bridge cell (Powderfall), or none before the world binds. */
    public static java.util.List<net.minecraft.core.BlockPos> auroraBridgeCells() {
        Bound b = bound;
        if (b == null) return java.util.List.of();
        java.util.List<net.minecraft.core.BlockPos> out = new java.util.ArrayList<>();
        for (int[] c : ((TerrainKits.PowderfallBluffs) b.fields[Zone.POWDERFALL_BLUFFS.ordinal()]).auroraBridgeCells())
            out.add(new net.minecraft.core.BlockPos(c[0], BASE_Y + c[1], c[2]));
        return out;
    }

    /** Powderfall's skyline landmarks (placed by {@link GlacierSkyline}), or none before the world binds. */
    public static java.util.List<com.pryuan.mcslime.world.terrain.IceSculpture> glacierSkyline() {
        Bound b = bound;
        return b == null ? java.util.List.of() : ((TerrainKits.PowderfallBluffs) b.fields[Zone.POWDERFALL_BLUFFS.ordinal()]).skyline();
    }

    /** The bound Starlight Strand kit (route A M3 capture and checks), or null before the world binds. */
    public static TerrainKits.StarlightStrand starlight() {
        Bound b = bound;
        return b == null ? null : (TerrainKits.StarlightStrand) b.fields[Zone.STARLIGHT_STRAND.ordinal()];
    }

    /**
     * A roomy spot on a Powderfall ice cave's floor (kit x, y, z) and the open direction (dx, dz) to look along, for
     * the cave rock capture; null before the world binds or when no ice cave is found.
     */
    public static double[] powderfallIceCave() {
        Bound b = bound;
        if (b == null) return null;
        TerrainKits.PowderfallBluffs pb = (TerrainKits.PowderfallBluffs) b.fields[Zone.POWDERFALL_BLUFFS.ordinal()];
        for (int r = 0; r <= 4000; r += 24) {
            for (int x = -r; x <= r; x += 24) {
                for (int z = -r; z <= r; z += 24) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != r || ownerZone(x, z) != Zone.POWDERFALL_BLUFFS) continue;
                    double[] spot = pb.iceCaveSpot(x, z);
                    if (spot != null) return spot;
                }
            }
        }
        return null;
    }

    /** The bound Powderfall Bluffs kit (night audit checks), or null before the world binds. */
    public static TerrainKits.PowderfallBluffs powderfall() {
        Bound b = bound;
        return b == null ? null : (TerrainKits.PowderfallBluffs) b.fields[Zone.POWDERFALL_BLUFFS.ordinal()];
    }

    /** The bound Ember Valley kit (reshape capture), or null before the world binds. */
    public static TerrainKits.EmberValley ember() {
        Bound b = bound;
        return b == null ? null : (TerrainKits.EmberValley) b.fields[Zone.EMBER_VALLEY.ordinal()];
    }

    public static void clear() {
        bound = null;
    }

    public static boolean isBound() {
        return bound != null;
    }

    /**
     * True where Rainbow Fields' terrain kit paints the column (route A): the kit draws that land's arches, fruit
     * groves, grass sea and flowers itself, so the older Rainbow biome landmark features step aside there.
     */
    public static boolean rainbowKitPaints(int x, int z) {
        if (!isBound()) return false;
        Zone zone = ownerZone(x, z);
        return zone == Zone.RAINBOW_FIELDS && owns(x, z, zone);
    }

    /**
     * True where Ember Valley's or Powderfall's terrain kit paints the column (route A M2): their kits draw the
     * boulders, ice cubes and glaciers themselves, so the older tower / gate / terrace / ice-spire landmark features
     * (blueprint 7-f) step aside there.
     */
    public static boolean m2KitPaints(int x, int z) {
        if (!isBound()) return false;
        Zone zone = ownerZone(x, z);
        return (zone == Zone.EMBER_VALLEY || zone == Zone.POWDERFALL_BLUFFS) && owns(x, z, zone);
    }

    /**
     * True where Starlight Strand's terrain kit paints the column (route A M3): the kit grows the great tree, the
     * Midday Trees, puffball trees and mangroves itself, so the older stripped-birch great / zone trees and amethyst
     * spires (which floated half their crowns over the kit's cliffs and repainted its pink / blue split) step aside.
     */
    public static boolean starlightKitPaints(int x, int z) {
        if (!isBound()) return false;
        Zone zone = ownerZone(x, z);
        return zone == Zone.STARLIGHT_STRAND && owns(x, z, zone);
    }

    /** The zone whose field shapes this biome's land, or null for sea / unknown. */
    static Zone zoneOf(ResourceKey<Biome> biome) {
        if (biome == RainbowIslandBiomes.RAINBOW_FIELDS) return Zone.RAINBOW_FIELDS;
        if (biome == RainbowIslandBiomes.EMBER_VALLEY_BASIN || biome == RainbowIslandBiomes.EMBER_VALLEY_VOLCANO) return Zone.EMBER_VALLEY;
        if (biome == RainbowIslandBiomes.STARLIGHT_STRAND_BLUE || biome == RainbowIslandBiomes.STARLIGHT_STRAND_PINK) return Zone.STARLIGHT_STRAND;
        if (biome == RainbowIslandBiomes.POWDERFALL_BLUFFS) return Zone.POWDERFALL_BLUFFS;
        return null;
    }

    static Zone zoneAt(int x, int z) {
        Optional<ResourceKey<Biome>> b = ArchipelagoTopology.biomeAt(x, z, McSlimeConfig.isInfiniteSlimeSeaOutside());
        return b.map(ArchipelagoTerrain::zoneOf).orElse(null);
    }

    /**
     * The zone that paints a column: its own zone, or for island fringe land past the biome line (beaches and
     * coast slopes in the slime-sea biome) the zone of the nearest island biome within 48 blocks. Without this
     * those fringe columns kept the topology's vanilla stone, andesite and ore surface.
     */
    static Zone ownerZone(int x, int z) {
        Zone zone = zoneAt(x, z);
        if (zone != null) return zone;
        if (topologyY(x, z) < ArchipelagoTopology.SEA_LEVEL - 6) return null;
        for (int d = 12; d <= 48; d += 12) {
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                Zone near = zoneAt(x + (int) Math.round(Math.cos(a) * d), z + (int) Math.round(Math.sin(a) * d));
                if (near != null) return near;
            }
        }
        return null;
    }

    private static double smoothstep(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    /** Topology surface y (top solid block) at a column. */
    private static int topologyY(int x, int z) {
        OptionalInt y = ArchipelagoTopology.targetSurfaceY(x, z, McSlimeConfig.isInfiniteSlimeSeaOutside());
        return y.isPresent() ? y.getAsInt() : ArchipelagoTopology.SEA_LEVEL - 10;
    }

    /** Pivots (block x, z) of the story rooms whose caves the zone kits carve: Rock, Batty, the vault. */
    private static final int[][] KIT_CAVES = {{ROCK_CAVERN_PIVOT_X, ROCK_CAVERN_PIVOT_Z},
            {LAVA_CAVE_PIVOT_X, LAVA_CAVE_PIVOT_Z}, {VAULT_PIVOT_X, VAULT_PIVOT_Z}};

    /**
     * How much of a column belongs to the zone field (1) rather than the topology height (0): fades out
     * at coasts, around the Conservatory and story anchors, and toward the core edge.
     */
    static double weight(int x, int z, Zone zone) {
        if (zone == null || zoneAt(x, z) != zone) return 0;
        int ty = topologyY(x, z);
        double w = smoothstep(ArchipelagoTopology.SEA_LEVEL + 1, ArchipelagoTopology.SEA_LEVEL + 8, ty);
        // the kit-carved Gordo caves keep full weight over their whole cave even where the topology dips toward a
        // coast: the kit carves only at full weight, so a column left at the topology height stood as a rock pillar
        // in the cave (in some worlds right on the Ringtail Gordo, under its skylight)
        // (wider than the caves alone: their back-door passages run out through the massif or knoll to its foot)
        for (int[] p : KIT_CAVES) {
            double d = Math.hypot(x - (p[0] + 8), z - (p[1] + 8));
            if (d < 70) w = Math.max(w, 1 - smoothstep(52, 70, d));
        }
        if (w <= 0) return 0;
        double r = Math.hypot(x, z);
        // (no Conservatory fade any more: Rainbow Fields' kit lays the spawn plateau itself)
        // Starlight's giant wall stands right at the rim (route A M3): its kit keeps full weight until the last 20 blocks
        double fade = zone == Zone.STARLIGHT_STRAND ? 20 : 150;
        w *= 1 - smoothstep(ArchipelagoTopology.CORE_BLEND_START - fade, ArchipelagoTopology.CORE_BLEND_START, r);
        for (int[] a : ANCHORS) {
            double d = Math.hypot(x - (a[0] * 16 + 8), z - (a[1] * 16 + 8));
            if (d < 100) w *= smoothstep(44, 100, d);
        }
        int[] pad = doorPad(x, z);
        if (pad != null) w *= smoothstep(PAD_LEVEL, PAD_END, Math.hypot(x - pad[0], z - pad[1]));
        // the Ember gate's cave runs far past its anchor: its whole length lies under the topology's own hill, which is
        // the same in every world (the kit's plateau and lava canyons there change with the seed and cut into it). No
        // wider than the cave needs, so the lava canyons round it stay
        double gate = emberGateDist(x, z);
        if (gate < 76) w *= smoothstep(34, 76, gate);
        return w;
    }

    /**
     * ev_labyrinth_gate: the world x of its cave's middle line and the z it runs over, from just in front of the arched
     * wall (north, z -736) to the portal (south, z -630).
     */
    public static final int EMBER_GATE_X = -1800, EMBER_GATE_Z0 = -740, EMBER_GATE_Z1 = -628;

    /** How far (x, z) is from the Ember gate's cave's middle line. */
    static double emberGateDist(int x, int z) {
        return Math.hypot(x - EMBER_GATE_X, z - Math.clamp(z, EMBER_GATE_Z0, EMBER_GATE_Z1));
    }

    /**
     * True when the zone kit paints this column. That is every island column down into the shallows, not
     * only where the field shapes the height ({@link #weight} > 0): where the weight is 0 the kit just
     * follows the topology height with its own materials. Otherwise the topology's stone and surface rules
     * show through at beaches and around anchors, and alternate with kit columns block by block.
     */
    static boolean owns(int x, int z, Zone zone) {
        if (zone == null) return false;
        double r = Math.hypot(x, z);
        if (r >= ArchipelagoTopology.CORE_BLEND_START) return false;
        for (int[] p : KIT_CAVES) if (Math.hypot(x - (p[0] + 8), z - (p[1] + 8)) < 50) return true;   // (see weight)
        return topologyY(x, z) >= ArchipelagoTopology.SEA_LEVEL - 6;
    }

    /** {@link #weight} for the rock mountains: they keep off the ground that is levelled toward a building or the coast. */
    private static java.util.function.DoubleBinaryOperator share(Zone zone) {
        return (x, z) -> weight((int) Math.floor(x), (int) Math.floor(z), zone);
    }

    private static Sculpt.Feather feather(Zone zone) {
        return new Sculpt.Feather() {
            @Override
            public double weight(int x, int z) {
                return ArchipelagoTerrain.weight(x, z, zone);
            }

            @Override
            public double worldHeight(int x, int z) {
                int[] pad = doorPad(x, z);
                if (pad != null) return pad[2] - BASE_Y + 1.0;
                double y = topologyY(x, z), d = Math.hypot(x - SUMMIT_PAD[0], z - SUMMIT_PAD[1]);
                if (d < PAD_END) y = SUMMIT_PAD[2] + (y - SUMMIT_PAD[2]) * smoothstep(PAD_LEVEL, PAD_END, d);
                return y - BASE_Y + 1.0;
            }

            @Override
            public double worldWater(int x, int z) {
                // the sea lies flat at sea level wherever the ground dips under it, not only where the topology's own
                // column was sea: per-column on/off left dry pits and steps in the beach water (user: 海灘有水面沒填平)
                return ArchipelagoTopology.SEA_LEVEL - BASE_Y;
            }
        };
    }

    // ------------------------------------------------------------------ chunk generation

    /**
     * Replaces the topology fill with zone terrain in every column of the chunk that a zone field owns.
     * Runs after the surface and carver steps: in 26.3 the surface material system repaints every
     * non-air block, plants included, so running before it turned kit grass tufts into grass blocks one
     * block up (random 1-block steps) and capped tree crowns with grass.
     */
    public static void sculptChunk(ChunkAccess chunk) {
        Bound b = bound;
        if (b == null) return;
        int cx0 = chunk.getPos().getMinBlockX(), cz0 = chunk.getPos().getMinBlockZ();
        Zone[] owner = new Zone[256];
        boolean any = false;
        for (int i = 0; i < 256; i++) {
            int x = cx0 + (i & 15), z = cz0 + (i >> 4);
            Zone zone = ownerZone(x, z);
            if (owns(x, z, zone)) {
                owner[i] = zone;
                any = true;
            }
        }
        if (!any) return;
        sculptOwned(chunk, b, owner, cx0, cz0);
    }

    private static void sculptOwned(ChunkAccess chunk, Bound b, Zone[] owner, int cx0, int cz0) {
        Map<Mat, BlockState> pal = TerrainKitBuilder.palette();
        BlockState sea = ArchipelagoHeightShaper.getSeaBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockPos.MutableBlockPos pp = new BlockPos.MutableBlockPos();
        int top = Math.min(chunk.getMaxY(), BASE_Y + TerrainKits.HEIGHT - 1);
        for (Zone zone : Zone.values()) {
            boolean present = false;
            for (Zone z : owner) {
                if (z == zone) {
                    present = true;
                    break;
                }
            }
            if (!present) continue;
            Sculpt s = b.fields[zone.ordinal()].sculpt(cx0, cz0, cx0 + 15, cz0 + 15, feather(zone));
            java.util.Set<Long> drained = perchedLeaks(b, zone, s, cx0, cz0);
            for (int i = 0; i < 256; i++) {
                if (owner[i] != zone) continue;
                int lx = i & 15, lz = i >> 4, x = cx0 + lx, z = cz0 + lz;
                // clear anything the topology fill left above the kit box
                for (int y = worldSurface.getFirstAvailable(lx, lz); y > top; y--) set(chunk, lx, y, lz, air, oceanFloor, worldSurface);
                for (int y = top; y >= BASE_Y; y--) {
                    Mat m = s.get(x, y - BASE_Y, z);
                    BlockState st = m == Mat.WATER && y <= ArchipelagoTopology.SEA_LEVEL ? sea
                            : m.fluid() && drained.contains(BlockPos.asLong(x, y, z)) ? air
                            : TerrainKitBuilder.stateAt(s, pal, x, y - BASE_Y, z);
                    set(chunk, lx, y, lz, st, oceanFloor, worldSurface);
                    if (!st.getFluidState().isEmpty()) {
                        pp.set(x, y, z);
                        chunk.markPosForPostProcessing(pp);
                    }
                }
            }
        }
    }

    /** The bound world's field of a zone, for the tests. */
    static TerrainKits.Field field(Zone zone) {
        return bound.fields[zone.ordinal()];
    }

    /** The water {@link #perchedLeaks} drains in one chunk of the bound world (corner cx0, cz0), for the tests. */
    static java.util.Set<Long> drainedWater(Zone zone, int cx0, int cz0) {
        Bound b = bound;
        return perchedLeaks(b, zone, b.fields[zone.ordinal()].sculpt(cx0, cz0, cx0 + 15, cz0 + 15, feather(zone)), cx0, cz0);
    }

    /** How far round the chunk {@link #perchedLeaks} looks, so a pool or channel crossing the border drains the same in both chunks. */
    private static final int LEAK_MARGIN = 12;

    /**
     * Fluid above sea level that cannot stay put: over air, or beside open air, it would run down the hill or off the
     * island as a falling sheet (user: 懸浮的原版水環會流動的問題(他只會直接流到底部)). Leaking cells are drained, and
     * the cells next to them re-checked, until what is left is held on every side. Worked on a window
     * {@link #LEAK_MARGIN} wider than the chunk (windows agree where they overlap), so neighbouring chunks drain alike.
     * A waterfall's own spring ({@link TerrainKits.Field#feedsFall}: the Ember vault's curtain) is left to run.
     * Returns the drained cells of the chunk as world block positions.
     */
    private static java.util.Set<Long> perchedLeaks(Bound b, Zone zone, Sculpt chunkWindow, int cx0, int cz0) {
        int sea = ArchipelagoTopology.SEA_LEVEL - BASE_Y;
        boolean any = false;
        for (int x = cx0; x <= cx0 + 15 && !any; x++)
            for (int z = cz0; z <= cz0 + 15 && !any; z++)
                for (int y = sea + 1; y < chunkWindow.height; y++)
                    if (chunkWindow.get(x, y, z).fluid()) { any = true; break; }
        if (!any) return java.util.Set.of();
        int m = LEAK_MARGIN;
        Sculpt w = b.fields[zone.ordinal()].sculpt(cx0 - m, cz0 - m, cx0 + 15 + m, cz0 + 15 + m, feather(zone));
        java.util.Set<Long> gone = new java.util.HashSet<>();
        java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
        for (int x = w.x0; x <= w.x1; x++)
            for (int z = w.z0; z <= w.z1; z++)
                for (int y = sea + 1; y < w.height; y++)
                    if (w.get(x, y, z).fluid()) todo.add(new int[]{x, y, z});
        int[][] around = {{0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!todo.isEmpty()) {
            int[] c = todo.poll();
            long key = BlockPos.asLong(c[0], c[1], c[2]);
            if (gone.contains(key) || !w.get(c[0], c[1], c[2]).fluid() || b.fields[zone.ordinal()].feedsFall(c[0], c[1], c[2])) continue;
            boolean leaks = false;
            for (int[] d : around) {
                int nx = c[0] + d[0], ny = c[1] + d[1], nz = c[2] + d[2];
                if (!w.inside(nx, ny, nz)) continue;   // past the window: assumed held (the next window decides)
                Mat n = w.get(nx, ny, nz);
                boolean open = gone.contains(BlockPos.asLong(nx, ny, nz)) || n == Mat.AIR;   // plants on a bank count as held
                if (open) { leaks = true; break; }
            }
            if (!leaks) continue;
            gone.add(key);
            for (int[] d : around) todo.add(new int[]{c[0] - d[0], c[1] - d[1], c[2] - d[2]});   // whoever leaned on it
            todo.add(new int[]{c[0], c[1] + 1, c[2]});
        }
        java.util.Set<Long> out = new java.util.HashSet<>();
        for (long k : gone) {
            int x = BlockPos.getX(k), z = BlockPos.getZ(k);
            if (x >= cx0 && x <= cx0 + 15 && z >= cz0 && z <= cz0 + 15) out.add(BlockPos.asLong(x, BlockPos.getY(k) + BASE_Y, z));
        }
        return out;
    }

    private static void set(ChunkAccess chunk, int lx, int y, int lz, BlockState st, Heightmap a, Heightmap b) {
        if (y < chunk.getMinY() || y > chunk.getMaxY()) return;
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        int sy = SectionPos.sectionRelative(y);
        if (section.getBlockState(lx, sy, lz) != st) section.setBlockState(lx, sy, lz, st, false);
        a.update(lx, y, lz, st);
        b.update(lx, y, lz, st);
    }

    // ------------------------------------------------------------------ height queries

    /** True inside Powderfall's thawed hot-spring oasis (used to keep snow and ice out of it). */
    public static boolean isWarmOasis(int x, int z) {
        Bound b = bound;
        if (b == null) return false;
        return ((TerrainKits.PowderfallBluffs) b.fields[Zone.POWDERFALL_BLUFFS.ordinal()]).inWarmOasis(x, z);
    }

    /** Curtain wall / plateau landform on a column the zone terrain owns, or null (used by the dev capture). */
    public static com.pryuan.mcslime.world.terrain.Landforms.Kind landformAt(int x, int z) {
        Bound b = bound;
        if (b == null) return null;
        Zone zone = ownerZone(x, z);
        if (!owns(x, z, zone)) return null;
        return b.fields[zone.ordinal()].landform(x, z);
    }

    /**
     * Fills {@code out} (indexed from {@code minY}) with the zone terrain of one column and returns true,
     * or returns false when the topology alone shapes this column.
     */
    public static boolean column(int x, int z, int minY, BlockState defaultSolid, BlockState[] out) {
        Bound b = bound;
        if (b == null) return false;
        Zone zone = ownerZone(x, z);
        if (!owns(x, z, zone)) return false;
        Mat[] col = new Mat[TerrainKits.HEIGHT];
        b.fields[zone.ordinal()].column(x, z, feather(zone), col);
        Map<Mat, BlockState> pal = TerrainKitBuilder.palette();
        BlockState sea = ArchipelagoHeightShaper.getSeaBlockState();
        for (int i = 0; i < out.length; i++) {
            int y = minY + i;
            int ly = y - BASE_Y;
            if (ly < 0) out[i] = defaultSolid;
            else if (ly >= TerrainKits.HEIGHT) out[i] = Blocks.AIR.defaultBlockState();
            else out[i] = col[ly] == Mat.WATER && y <= ArchipelagoTopology.SEA_LEVEL ? sea : pal.get(col[ly]);
        }
        return true;
    }
}
