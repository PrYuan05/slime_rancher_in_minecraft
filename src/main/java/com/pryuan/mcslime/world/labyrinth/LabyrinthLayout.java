package com.pryuan.mcslime.world.labyrinth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure, deterministic geometry of the Grey Labyrinth dimension. No Minecraft classes, so the whole place can be
 * unit-tested: the generator only maps {@link Mat} to block states and places {@link Mech}s.
 *
 * <p>L1 skeleton of docs/collab/grey_labyrinth/GREY_LABYRINTH_SPEC.md (layout.png): the six {@link LabyrinthZone}s in
 * their SR2 places, built from room modules (zone x module): {@link #hall halls}, {@link #corridor corridors},
 * {@link #bridge bridges}, {@link #island islands}, {@link #landing landings}, {@link #gateWall gate walls}, vault
 * rooms and beam puzzles. Every module takes its materials from the zone's {@link ZonePalette}. The modules register
 * {@link Mech}s (puzzle blocks, doors, statues, pods) and {@link SpawnAnchor}s (where L2 spawns slimes).
 *
 * <p>Routes (block coordinates; floor = block the player stands on):
 * <ul>
 *   <li>1 Ember gate -> Lava arrival hall (300, 71, 240) -> corridor north down to the Lava hub (300, 61, 40) ->
 *       Rock / Boom statue door -> corridor west up to Y80 -> 3: bridge west to the Sky plaza.</li>
 *   <li>2 Starlight rift -> Waterworks arrival hall (-140, 79, 450) -> corridor north to the Waterworks hub
 *       (-140, 75, 265) -> Rock / Boom / Angler / Batty statue door -> corridor east, junction, corridor north to the
 *       gatehouse (-10, 79, 175) -> 4: bridge north to the Sky plaza.</li>
 *   <li>Impossible Sky: the plaza island (0, 80, 20). 7: bridge north down to the Prisma Core terrace (core at
 *       (0, 59, -215)). 5: bridge west to the Dream gate landing (2-projector beam door) and Dream Land's central
 *       island; 4-projector doors to the north and west islands. 6: from the west island a bridge and a corridor
 *       behind a Shadow plort door back to the Waterworks hub. 8: a branch off bridge 3 to the four-pipe building
 *       (3-projector door) and on to the Terrarium dome.</li>
 *   <li>Cloud sea: collision-free cloud blocks Y26-30 everywhere.</li>
 * </ul>
 */
public final class LabyrinthLayout {
    /** Prisma Core centre (the round hall, moved north to its SR2 place). */
    public static final int CX = 0, CZ = -215;
    public static final int HEIGHT = 256;
    /**
     * The map's number. Raise it by one when a change moves ways, doors or Gordos: worlds laid with a lower number then get their labyrinth
     * laid again when they are opened, the old one set aside as a backup ({@link LabyrinthMapUpdate}); what players built in it goes along.
     * So raise it once for a whole batch of finished buildings, not for each one: every step resets the labyrinth of every world.
     * 1: SR2's Impossible Sky (#224). Worlds from before the number count as 0.
     */
    public static final int MAP_VERSION = 1;
    public static final int CLOUD_Y = 28;
    public static final int CLOUD_MIN = 26, CLOUD_MAX = 30;
    public static final int CORE_FLOOR = 59;
    public static final int CORE_R = 24;
    public static final int CORE_WALL_TOP = 95;
    public static final int CORE_DOME = 14;
    public static final int TERRACE_R = 35;
    public static final int ROOM_V = 35;
    /** Entry and core positions, mirrored from {@code LabyrinthDimension} (checked by a GameTest). */
    public static final int[] LAVA_ENTRY = {300, 72, 240};
    public static final int[] WATER_ENTRY = {-140, 80, 450};
    public static final int[] PRISMACORE = {CX, 60, CZ};
    /** The Sky plaza island at the middle of everything. */
    public static final int[] SKY_PLAZA = {0, 82, 20};   // 2026-12-21: on SR2's plaza floor (81)
    /** Niche angles (degrees, x = cos, z = sin) and the Harmonizer colour each one holds. */
    public static final int[] NICHE_ANGLES = {0, 72, 144, 216, 288};
    public static final String[] NICHE_COLORS = {"violet", "blue", "red", "gold", "emerald"};
    /** 5: the 2-projector beam door between the Impossible Sky and Dream Land's central island. */
    public static final String SKY_BEAM_GATE = "labyrinth:sky_beam_gate";
    /** L6: the deck chain's beam puzzle, which opens the wheel window into the garden behind the south wall. */
    public static final String SKY_WHEEL_GATE = "labyrinth:sky_wheel_door";
    /** 8: the 3-projector beam door of the four-pipe building on the way to the Terrarium. */
    public static final String TERRARIUM_BEAM_GATE = "labyrinth:terrarium_beam_gate";
    /** Dream Land's 4-projector doors to its north and west sub-zones. */
    public static final String DREAM_NORTH_GATE = "labyrinth:dream_north_gate";
    public static final String DREAM_WEST_GATE = "labyrinth:dream_west_gate";
    /** 3 and 4: the statue doors that open the zones' shortcuts to the Impossible Sky. */
    public static final String LAVA_STATUE_GATE = "labyrinth:lava_sky_shortcut";
    public static final String WATER_STATUE_GATE = "labyrinth:water_sky_shortcut";
    /** 6: the Shadow plort door on Dream Land west's shortcut back to the Waterworks. */
    public static final String DREAM_SUNDIAL = "labyrinth:dream_sundial";
    public static final int DREAM_SUNDIAL_COUNT = 30;
    /** L6: the Impossible Sky's sun-and-moon Shadow plort door (8:14), on bridge 5's branch to a treasure island. */
    public static final String SKY_SUNDIAL = "labyrinth:sky_sundial";
    public static final int SKY_SUNDIAL_COUNT = 30;
    /** The Sky's other three Shadow doors (spec 3: four in the Sky), each on a branch to a small treasure landing. */
    public static final String SKY_SUNDIAL_EAST = "labyrinth:sky_sundial_east";
    public static final String SKY_SUNDIAL_SOUTH = "labyrinth:sky_sundial_south";
    public static final String SKY_SUNDIAL_WEST = "labyrinth:sky_sundial_west";
    /** All four of the Impossible Sky's Shadow doors. */
    public static final List<String> SKY_SUNDIALS = List.of(SKY_SUNDIAL, SKY_SUNDIAL_EAST, SKY_SUNDIAL_SOUTH, SKY_SUNDIAL_WEST);
    /**
     * The Strand court's four Shadow doors (user: feed Shadow plorts to open the temple's door, the gem door, and the
     * plaza tower's door, and inside the tower a second door to a passage on): each opens on a small room with treasure.
     */
    public static final String STRAND_TEMPLE_SUNDIAL = "labyrinth:strand_temple_sundial";
    public static final int STRAND_TEMPLE_SUNDIAL_COUNT = 10;
    public static final String STRAND_GEM_SUNDIAL = "labyrinth:strand_gem_sundial";
    public static final int STRAND_GEM_SUNDIAL_COUNT = 15;
    public static final String STRAND_TOWER_SUNDIAL = "labyrinth:strand_tower_sundial";
    public static final int STRAND_TOWER_SUNDIAL_COUNT = 10;
    public static final String STRAND_TOWER_TOP_SUNDIAL = "labyrinth:strand_tower_top_sundial";
    public static final int STRAND_TOWER_TOP_SUNDIAL_COUNT = 20;
    /** All four of the Strand court's Shadow doors (the court lies in a Sky box: with these the Sky has eight). */
    public static final List<String> STRAND_SUNDIALS = List.of(STRAND_TEMPLE_SUNDIAL, STRAND_GEM_SUNDIAL, STRAND_TOWER_SUNDIAL, STRAND_TOWER_TOP_SUNDIAL);
    /** Story Gordo flags for Dream Land's Sloomber Gordo and the Terrarium's Hyper Gordo. */
    public static final String SLOOMBER_GORDO_FLAG = "flag:sloomber_gordo_burst";
    public static final String HYPER_GORDO_FLAG = "flag:hyper_gordo_burst";
    /**
     * SR2 (skelhammer's guide ch. 10, user 「照 SR2 搬」): the Sloomber Gordo sits in Dream Land's north sub-zone and,
     * burst, opens a portal home to the Conservatory. The floor block at the middle of its hidden 3 x 3 return pad.
     */
    public static final int[] SLOOMBER_PAD = {-312, 105, -197};   // SR2: GardenWing_WindFarm_Offshoot (dream_ground.bin "sloomber")
    /** The Sloomber return pad's own link id; like the Twin's it sends you home to the Conservatory plateau. */
    public static final String SLOOMBER_RETURN_PAD = "portal:labyrinth_sloomber_return";
    /** 10 (L6): the Twin Gordo's round island off bridge 3; the floor block at the middle of its hidden 3 x 3 return pad. */
    public static final int[] TWIN_PAD = {28, 115, -15};   // 2026-12-21: by SR2's gordotwin, past the ramp up to it (the Sky's top 115)
    /** The Twin Gordo's link, set when it bursts: its pad rises out of the dais and the region map shows it. */
    public static final String TWIN_RETURN_FLAG = "link:labyrinth_twin_return";
    /** The Twin return pad's own link id; it sends you home to the spawn plateau in Rainbow Fields (#79's B pads). */
    public static final String TWIN_RETURN_PAD = "portal:labyrinth_twin_return";
    /** L6: the platform beside bridge 4 where the player-built Grey Labyrinth Portal lands (centre floor block). */
    public static final int[] PORTAL_LANDING = {-7, 81, 10};   // 2026-12-21: by SR2's first stabilizer, level with the plaza

    public enum Dir {
        NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);
        public final int dx, dz;
        Dir(int dx, int dz) { this.dx = dx; this.dz = dz; }
        public static Dir of(int dx, int dz) {
            for (Dir d : values()) if (d.dx == dx && d.dz == dz) return d;
            throw new IllegalArgumentException(dx + "," + dz);
        }
        public Dir opposite() { return of(-dx, -dz); }
        public Dir clockwise() { return of(-dz, dx); }
    }

    /** Palette. Directional stairs are listed N, E, S, W so {@link #stair} can index them. New entries go at the end. */
    public enum Mat {
        AIR, BRICK, DARK, PALE, GILDED, CRACK, BRONZE, STEEL, CLOUD,
        GLASS, GLASS_YELLOW, GLASS_BLUE, GLASS_RED, GLASS_PURPLE, GLASS_LIME,
        LIGHT, LIGHT_WARM, LIGHT_GREEN,
        WATER, FALL_WATER, LAVA, FALL_LAVA,
        MOSS, MOSS_CARPET, RAINBOW_GRASS, SHORT_GRASS, FERN, LEAVES, FLOWER_LEAVES, CHERRY, PETALS,
        AMETHYST, AMETHYST_CLUSTER, EMBER_ROCK, EMBER_DARK, BASALT, LOG,
        CHAIN, LANTERN, LANTERN_HANG, BARS_X, BARS_Z,
        STAIR_N, STAIR_E, STAIR_S, STAIR_W, STAIR_TN, STAIR_TE, STAIR_TS, STAIR_TW,
        PSTAIR_N, PSTAIR_E, PSTAIR_S, PSTAIR_W, PSTAIR_TN, PSTAIR_TE, PSTAIR_TS, PSTAIR_TW,
        SLAB, SLAB_TOP, PSLAB, PSLAB_TOP,
        // L1 zone palettes (vanilla stand-ins until L3's labyrinth bricks)
        NETHER_BRICK, MAGMA, PURPUR, CALCITE, QUARTZ, MOSSY_BRICK, PRISMARINE, DARK_PRISMARINE, SEA_LANTERN,
        // L1 vegetation (vanilla / existing stand-ins until L3's labyrinth plants; see ZonePalette.Flora).
        // VINE_N hangs on the block to its north, and so on.
        VINE_N, VINE_E, VINE_S, VINE_W, FLAME_GRASS, BLACK_CRYSTAL, CORAL_PINK, CORAL_FAN_PINK, ANEMONE,
        LILY_0, LILY_1, LILY_2, LILY_3, BLUE_FLOWER, PURPLE_FLOWER, CYPRESS,
        // arrival caves (environment rock, not architecture): one mid grey-purple rock and its lighter shade,
        // glow lichen on the floor (GLOW_F) and under the cave roof (GLOW_C)
        CAVE_ROCK, CAVE_ROCK_LIGHT, GLOW_F, GLOW_C,
        // L6: set gold spilt over the floors and arches round the Sky's Shadow doors (8:14), and its brighter pools
        GOLD_FLOW, GOLD_GLOW,
        // L6: the ring wall's copper bands and tower rings (LOOK_SPEC 0)
        COPPER,
        // L6 round 4 (NIGHT_PLAN A): the ring wall's pink-cream ashlar and its smooth trim (stand-ins until the
        // material session's ashlar family lands), the towers' green copper roofs, light sky glass behind the upper
        // arcade, the cloud sea's dark slate pillars and their capitals, mossy cobble for the path boulders, and the
        // set gold's pale flecks
        ASHLAR, ASHLAR_TRIM, COPPER_ROOF, GLASS_SKY, SLATE_PILLAR, SLATE_CAP, MOSSY_COBBLE, GOLD_PALE,
        // L6 round 5: the material session's sky stone (#98): the wall's fine-coursed plinth, smooth panels in the
        // arches, the cornice moulding and the smooth slab over it, the pilasters, and the arch rings' voussoirs (laid
        // upright up an arch's sides, along the wall over its crown) and keystones
        SKY_COURSING, SKY_SMOOTH, SKY_CORNICE, SKY_SLAB_TOP, SKY_PILASTER, VOUSSOIR_Y, VOUSSOIR_X, VOUSSOIR_Z, KEYSTONE,
        // round 6: the cloud sea pillars' second slate (some shafts greener, most bluer)
        SLATE_TEAL,
        // round 6: the 材質 session's curved arch stones (labyrinth_sky_arch), by part and facing (into the opening)
        ARCH_R1_E, ARCH_R1_W, ARCH_R1_S, ARCH_R1_N, ARCH_R2S_E, ARCH_R2S_W, ARCH_R2S_S, ARCH_R2S_N, ARCH_R2T_E, ARCH_R2T_W, ARCH_R2T_S, ARCH_R2T_N,
        // round 7: the Sky paths' low walls in a cool grey stone (SR2 92), not the cream of the paving
        PATH_STONE, PATH_CAP,
        // round 8: the paths' boulders as rounded clusters of stone and mossy cobble, its slabs and stairs at their edges
        BOULDER_STONE, BOULDER_SLAB, BOULDER_STAIR_N, BOULDER_STAIR_E, BOULDER_STAIR_S, BOULDER_STAIR_W,
        // 2026-12-21: SR2's soft rock stepped down its slopes' edges (user: 坡面邊緣自動換半磚/樓梯); a stair's back faces the high side
        ROCK_SLAB, ROCK_STAIR_N, ROCK_STAIR_E, ROCK_STAIR_S, ROCK_STAIR_W,
        // round 9: the Sky's decks in grey-blue paving (two tones), teal sprouts and roots in its edges and joints
        PAVE, PAVE_ALT, TEAL_SPROUT, TEAL_ROOTS, PAVE_STAIR_N, PAVE_STAIR_E, PAVE_STAIR_S, PAVE_STAIR_W,
        // L3: Dream Land's wisteria hanging under its tree crowns (TOP is the strand's first piece, under the crown),
        // the Waterworks' 3x3 giant lily pad (GLILY_n is part n: row * 3 + column, rows run south), the Lava Depths'
        // potted lava plant and the Terrarium's display cases
        WISTERIA, WISTERIA_TOP, GLILY_0, GLILY_1, GLILY_2, GLILY_3, GLILY_4, GLILY_5, GLILY_6, GLILY_7, GLILY_8,
        POTTED_LAVA, DISPLAY,
        // Dream Land's soil under its grass; the interactive bounce bloom (flings you up to a terrace), lamp bloom
        // (opens and lights up as a player nears) and warp pad (links sub-zones)
        SOIL, BOUNCE, LAMP, WARP,
        // the warp portal's upright gate (#91 round 5): its bricks (columns, door frame, lintel, crown) and the door of
        // light filling its doorway (no collision, you walk into it)
        WARP_STONE, WARP_LIGHT,
        // #93 round 8 (L1 audit, lusher zones): the Waterworks' coral out of the water on the hall floors, the
        // Terrarium's yellow and white flowers, and round azalea bushes (green and flowering) for its beds and the Lava
        // Depths' planters
        CORAL_LAND, CORAL_FAN_LAND, ANEMONE_LAND, FLOWER_YELLOW, FLOWER_WHITE, AZALEA, AZALEA_FLOWERING,
        // #93 round 9 (zone dressing): glowing blocks set into walls and floors, the Lava Depths' warm light stone by the
        // lava and its red ember shrubs, Dream Land's glowing mushrooms and glow vines, the Waterworks' sand floors
        SHROOMLIGHT, WARM_STONE, WARM_STONE_Y, EMBER_SHRUB, GLOW_SHROOM_PINK, GLOW_SHROOM_BLUE, GLOW_VINE, SAND,
        EMBER_FUNGUS, CORAL_STEM, HANG_LANTERN,
        // #103 (SR2 footage review): the Lava Depths' only foliage is warm (nether wart stands in for leaves there)
        WART,
        // #110 zone plants: the Terrarium court's cobalt grass ground and the blue leaves of its trees (SR2 #479BE6)
        COBALT_GRASS, COBALT_LEAVES,
        // L1 Lava plants in the mod's own blocks (user: 改成多用模組內的方塊): the lava plant (brightest), Ember Valley's
        // amber tuft, and the ember grass laid under a clump
        LAVA_PLANT, AMBER_TUFT, EMBER_TURF,
        // L6 Strand court: the red-brown planter by the plaza (SR2 2064; Ember Valley's red clay)
        CLAY_RED,
        // L6 Strand court: the 材質 session's shared brass (#136) for the round door frames
        BRASS,
        // the open half-pipe the spouts', sluices' and statue's fluid runs in (labyrinth_pipe_trough), by part and the
        // way to the pipe's centre line (N, E, S, W): the 2-wide channel's side, corner and bottom, the 1-wide one's
        TROUGH_SIDE_N, TROUGH_SIDE_E, TROUGH_SIDE_S, TROUGH_SIDE_W, TROUGH_CORNER_N, TROUGH_CORNER_E, TROUGH_CORNER_S, TROUGH_CORNER_W,
        TROUGH_BOTTOM_N, TROUGH_BOTTOM_E, TROUGH_BOTTOM_S, TROUGH_BOTTOM_W, TROUGH_NSIDE_N, TROUGH_NSIDE_E, TROUGH_NSIDE_S, TROUGH_NSIDE_W,
        TROUGH_NCORNER_N, TROUGH_NCORNER_E, TROUGH_NCORNER_S, TROUGH_NCORNER_W, TROUGH_NBOTTOM_N, TROUGH_NBOTTOM_E, TROUGH_NBOTTOM_S, TROUGH_NBOTTOM_W,
        // the 材質 session's Waterworks decor (#121, #124, #126), laid by {@link #waterDecor}: shelf fungus and the swirl
        // medallion on a wall (the suffix is the way to the wall, as VINE_*), hanging kelp strands (KELP_TIP the lowest)
        SHELF_FUNGUS_N, SHELF_FUNGUS_E, SHELF_FUNGUS_S, SHELF_FUNGUS_W, MEDALLION_N, MEDALLION_E, MEDALLION_S, MEDALLION_W,
        KELP, KELP_TIP,
        // the open half-pipe turned upside down (labyrinth_pipe_trough upper=true): over a half-pipe it closes a round
        // pipe, the sluices' 4 x 4 great pipes round their 2 x 2 water (user: 「可以容下2*2的water的水管」)
        TROUGH_USIDE_N, TROUGH_USIDE_E, TROUGH_USIDE_S, TROUGH_USIDE_W, TROUGH_UCORNER_N, TROUGH_UCORNER_E, TROUGH_UCORNER_S, TROUGH_UCORNER_W,
        TROUGH_UBOTTOM_N, TROUGH_UBOTTOM_E, TROUGH_UBOTTOM_S, TROUGH_UBOTTOM_W,
        // a wall nobody sees (a barrier): it holds the lava statue's lava in where stone would show in its open mouth
        UNSEEN,
        // Strand court: the wooden door of tower A and the wooden arch of tower B (user 2026-12-29: planks, not bronze)
        WOOD_DARK;

        /** Soft vegetation: no collision to speak of, nothing to stand on. */
        public boolean plant() {
            return switch (this) {
                case VINE_N, VINE_E, VINE_S, VINE_W, FLAME_GRASS, CORAL_PINK, CORAL_FAN_PINK, ANEMONE,
                     LILY_0, LILY_1, LILY_2, LILY_3, BLUE_FLOWER, PURPLE_FLOWER, GLOW_F, GLOW_C,
                     WISTERIA, WISTERIA_TOP, GLILY_0, GLILY_1, GLILY_2, GLILY_3, GLILY_4, GLILY_5, GLILY_6, GLILY_7, GLILY_8,
                     POTTED_LAVA, BOUNCE, LAMP, WARP_LIGHT, CORAL_LAND, CORAL_FAN_LAND, ANEMONE_LAND, FLOWER_YELLOW,
                     FLOWER_WHITE, GLOW_SHROOM_PINK, GLOW_SHROOM_BLUE, GLOW_VINE, EMBER_SHRUB, EMBER_FUNGUS, LAVA_PLANT, AMBER_TUFT,
                     SHELF_FUNGUS_N, SHELF_FUNGUS_E, SHELF_FUNGUS_S, SHELF_FUNGUS_W, KELP, KELP_TIP -> true;
                default -> false;
            };
        }

        /** Something you can stand on (full block, stair, slab, top of a glass pane). */
        public boolean supports() {
            return switch (this) {
                case AIR, CLOUD, WATER, FALL_WATER, LAVA, FALL_LAVA, MOSS_CARPET, SHORT_GRASS, FERN, PETALS,
                     AMETHYST_CLUSTER, CHAIN, LANTERN, LANTERN_HANG, MEDALLION_N, MEDALLION_E, MEDALLION_S, MEDALLION_W -> false;
                default -> !plant();
            };
        }

        /** A player can stand inside it (air, plants, carpets, water, clouds). */
        public boolean passable() {
            return switch (this) {
                case AIR, CLOUD, WATER, FALL_WATER, MOSS_CARPET, SHORT_GRASS, FERN, PETALS -> true;
                default -> plant();
            };
        }

        /** Stops a radiant beam (mirrors {@code isSolidRender}): every full opaque block. */
        public boolean stopsBeam() {
            return supports() && !name().contains("STAIR") && !name().contains("SLAB") && !name().startsWith("GLASS")
                    && this != GLASS && this != LEAVES && this != FLOWER_LEAVES && this != CHERRY && this != BARS_X && this != BARS_Z
                    && this != BLACK_CRYSTAL && this != CYPRESS && this != DISPLAY && this != AZALEA && this != AZALEA_FLOWERING
                    && this != EMBER_SHRUB && this != COBALT_LEAVES && this != UNSEEN && !name().startsWith("TROUGH_");
        }
    }

    /** Round 9: a bottom stair of the Sky's grey-blue paving facing {@code facing} (its decks' climbs). */
    /**
     * Round 9 (user: 不可能天空牆面或是拱門還在用舊的材質): the Mats the Impossible Sky builds its walls, arches, decks
     * and their trims from. Each maps, in the Sky, to the Sky's own stone (#98's labyrinth_sky_* blocks, #100's paving
     * and grey-blue to pink gradient bricks), never to vanilla stone or an older Labyrinth brick.
     */
    public static boolean skyStone(Mat m) {
        String n = m.name();
        return n.startsWith("STAIR_") || n.startsWith("PSTAIR_") || n.startsWith("VOUSSOIR_") || n.startsWith("ARCH_")
                || n.startsWith("PAVE") || n.startsWith("SKY_") || switch (m) {
            case PALE, BRICK, SLAB, SLAB_TOP, PSLAB, PSLAB_TOP, MOSSY_BRICK, PATH_STONE, PATH_CAP, CALCITE, QUARTZ, ASHLAR,
                 ASHLAR_TRIM, KEYSTONE, COPPER -> true;
            default -> false;
        };
    }

    /**
     * The rest of what the Sky places, none of it wall or arch stone: clouds, plants, moss and the boulders, lights,
     * glass, water, the Shadow doors' gold and rock, the cloud-sea pillars, the towers' copper domes, #93's warps.
     */
    public static boolean skyNotStone(Mat m) {
        String n = m.name();
        return n.startsWith("LIGHT") || n.startsWith("LANTERN") || n.startsWith("VINE_") || n.startsWith("BOULDER_")
                || n.startsWith("GOLD_") || n.startsWith("SLATE_") || n.startsWith("TEAL_") || n.startsWith("WARP") || n.startsWith("ROCK_") || switch (m) {
            case AIR, CLOUD, GLASS, GLASS_SKY, CHAIN, WATER, LAVA, MOSS, MOSS_CARPET, SHORT_GRASS, FERN, PETALS, LEAVES, BRASS,
                 FLOWER_LEAVES, LOG, CYPRESS, BLUE_FLOWER, PURPLE_FLOWER, MOSSY_COBBLE, CAVE_ROCK, COPPER_ROOF, BOUNCE,
                 BRONZE,   // L6: the metal of the deck chain's curbs, the wheel window's rim and the garden's plate
                 // v4 (#224): SR2 Hub materials (gold set, damaged wall, steel, field rock, garden soil, sand) and its plants
                 GILDED, CRACK, STEEL, CAVE_ROCK_LIGHT, SOIL, SAND, CHERRY, COBALT_LEAVES, FLOWER_WHITE, FLOWER_YELLOW,
                 AZALEA, AZALEA_FLOWERING,
                 SEA_LANTERN, CORAL_FAN_LAND -> true;   // 2026-12-21: the lamps of the platforms that stand on SR2's floors now
            default -> false;
        };
    }

    public static Mat paveStair(Dir facing) { return Mat.values()[Mat.PAVE_STAIR_N.ordinal() + facing.ordinal()]; }

    /** Half-pipe parts, in the order of LabyrinthPipeTroughBlock.Part: side, corner, bottom, then the narrow three. */
    static final int TROUGH_SIDE = 0, TROUGH_CORNER = 1, TROUGH_BOTTOM = 2, TROUGH_NARROW = 3;

    /** A piece of the open half-pipe: {@code part} (TROUGH_*, + TROUGH_NARROW for the 1-wide pipe), {@code toCentre} the way to its centre line. */
    public static Mat trough(int part, Dir toCentre) { return Mat.values()[Mat.TROUGH_SIDE_N.ordinal() + 4 * part + toCentre.ordinal()]; }
    /** The same piece of a 2-wide half-pipe upside down (TROUGH_SIDE, _CORNER or _BOTTOM): the upper half of a round pipe. */
    public static Mat troughUp(int part, Dir toCentre) { return Mat.values()[Mat.TROUGH_USIDE_N.ordinal() + 4 * part + toCentre.ordinal()]; }

    /**
     * Round 10 (SR2's pierced balustrade, user-approved from the footage review): a low stone rail two high, pierced
     * with small round arches, along a line where {@code a} counts along it toward {@code plus}. Every third block a
     * post; between two posts a 2-wide opening at the foot, and over it the rail of upside-down stairs, each leaning
     * on its post so the opening's top curves like an arch. Pale stone: in the Sky it takes the stone's tones by height.
     */
    static Mat balustrade(int a, int h, Dir plus) {
        int k = Math.floorMod(a, 3);
        if (h == 1) return k == 0 ? Mat.PALE : Mat.AIR;
        if (h == 2) return k == 0 ? Mat.PALE : stair(true, k == 1 ? plus.opposite() : plus, true);
        return null;
    }

    public static Mat stair(boolean pale, Dir facing, boolean top) {
        int base = (pale ? Mat.PSTAIR_N : Mat.STAIR_N).ordinal();
        return Mat.values()[base + (top ? 4 : 0) + facing.ordinal()];
    }

    public enum MechKind {
        LIGHT_SOURCE, PROJECTOR, ORB, PLORT_DOOR, SUNDIAL_DOOR, UNSTABLE_WALL, STABILIZING_GATE,
        TREASURE_POD, HARMONIZER, CONDUIT, CONSOLE, PLORT_STATUE,
        // L6: one cell of a Gordo's hidden 3 x 3 story portal (data "dx,dz|linkId", id its unlock flag), and the
        // Gordo itself (data its species, id its link), spawned with its chunk
        RETURN_PAD, GORDO,
        // L6: one cell of the Sky's wheel window door (data "glass" for a pane, else bronze), id its gate flag
        WHEEL_DOOR,
        // Prisma Core holographic guardian NPC (spawned with her chunk beside the console dais)
        GIGI,
        // SR2's Shadow Plort collector, the middle block of its 3 x 3 x 3 (id its claim flag, count the plorts it
        // takes, data its reward "item:<id>*<n>")
        SHADOW_COLLECTOR
    }

    /**
     * A functional block placed after terrain. {@code facing}: devices, statues and pods; for a plort door its axis is
     * {@code facing}'s axis. {@code solution}: for projectors, the facing that solves the puzzle. {@code data}: for a
     * statue, {@code species|part|part1,part2,...} (the parts every statue of its door needs).
     */
    public record Mech(int x, int y, int z, MechKind kind, Dir facing, String id, int count, Dir solution, String data) {
        public Mech(int x, int y, int z, MechKind kind, Dir facing, String id, int count, Dir solution) {
            this(x, y, z, kind, facing, id, count, solution, "");
        }
        Mech(int x, int y, int z, MechKind kind, Dir facing, String id) { this(x, y, z, kind, facing, id, 0, null, ""); }
    }

    public enum RoomKind { TREASURE, BEAM, UNSTABLE_VAULT, GATE_VAULT, SUNDIAL_VAULT }

    /** A mechanism room: centre, door front (where the player stands before the door) and kind. */
    public record Room(LabyrinthZone zone, RoomKind kind, int[] center, int[] doorFront) {}

    /** A named module and its box (inclusive), for tests, previews and the dev capture. */
    public record Module(String name, LabyrinthZone zone, String kind, int x0, int y0, int z0, int x1, int y1, int z1) {
        public int cx() { return (x0 + x1) / 2; }
        public int cz() { return (z0 + z1) / 2; }
    }

    /** Where an arch-kit temple gate stands over a bridge: deck top y, centre, and the way it faces. */
    public record BridgeGate(int x, int y, int z, Dir front, long salt) {}

    /** Local frame: u runs outward along {@code d}, v to its right-hand side ({@code (-dz, dx)}). */
    public static final class Frame {
        final int ox, oz, dx, dz, px, pz;
        public Frame(int ox, int oz, Dir d) { this.ox = ox; this.oz = oz; dx = d.dx; dz = d.dz; px = -dz; pz = dx; }
        public int x(int u, int v) { return ox + u * dx + v * px; }
        public int z(int u, int v) { return oz + u * dz + v * pz; }
        int u(int x, int z) { return (x - ox) * dx + (z - oz) * dz; }
        int v(int x, int z) { return (x - ox) * px + (z - oz) * pz; }
        public Dir alongU(int sign) { return Dir.of(dx * sign, dz * sign); }
        public Dir alongV(int sign) { return Dir.of(px * sign, pz * sign); }
        Mat barsU() { return dx != 0 ? Mat.BARS_X : Mat.BARS_Z; }
    }

    interface Shape { Mat at(int x, int y, int z); }
    interface LShape { Mat at(int u, int v, int y); }

    record Piece(int x0, int y0, int z0, int x1, int y1, int z1, Shape s) {}

    private final List<Piece> pieces = new ArrayList<>();
    /** Vegetation laid over the finished pieces (by chunk, then {x, y, z, mat}), see {@link #vegetation}. */
    private final Map<Long, List<int[]>> overlay = new HashMap<>();
    private final Map<Long, Mat> overlayAt = new HashMap<>();
    /** The last word on a cell, laid after every piece and overlay (later entries win): the zones' finishing rules. */
    private final Map<Long, List<int[]>> forced = new HashMap<>();
    private static final Mat[] ALL_MATS = Mat.values();

    /**
     * A straight run of the Waterworks' 2x2 labyrinth pipe (L3), drawn by the chunk generator into air only: its
     * cross-section's low corner at (x, y, z), running {@code len} blocks along {@code axis} (0 x, 1 y, 2 z), a ring
     * every 8 blocks. Kept out of the block grid so walkways and tests see the halls as before.
     */
    public record PipeRun(int x, int y, int z, int axis, int len, int mouth, boolean core) {
        public PipeRun(int x, int y, int z, int axis, int len) { this(x, y, z, axis, len, -1, false); }
        public PipeRun(int x, int y, int z, int axis, int len, int mouth) { this(x, y, z, axis, len, mouth, false); }
        /**
         * The run as a great pipe: its 2 x 2 is water and a 4 x 4 shell of half-pipes rounds it, both laid in the block
         * grid by the piece that owns it (the Waterworks' sluices), so the generator draws nothing for it.
         */
        public PipeRun cored() { return new PipeRun(x, y, z, axis, len, mouth, true); }
        /** Whether block {@code i} along the run is a ring: every 8th, and the run's open mouth if it has one. */
        public boolean ring(int i) { return Math.floorMod(i, 8) == 4 || i == mouth; }
        /** Block {@code i} along the run, at ({@code a}, {@code b}) on the two cross axes (x, y, z order, run axis skipped). */
        public int[] at(int i, int a, int b) {
            int[] o = new int[3];
            o[axis] = i;
            o[axis == 0 ? 1 : 0] = a;
            o[axis == 2 ? 1 : 2] = b;
            return new int[]{x + o[0], y + o[1], z + o[2]};
        }
    }

    /** A 2x2x2 labyrinth_pipe_bend joint (low corner) where pipe runs meet: an elbow, a T or a crossing. */
    public record PipeJoint(int x, int y, int z) {}

    private final List<PipeRun> pipes = new ArrayList<>();
    private final List<PipeJoint> pipeJoints = new ArrayList<>();

    public List<PipeJoint> pipeJoints() { return pipeJoints; }
    public List<PipeRun> pipes() { return pipes; }

    /** Cells {x, y, z} whose pipe shell piece wears its brass collar (the sluices' slice at the wall): the generator sets it. */
    private final List<int[]> pipeCollars = new ArrayList<>();
    public List<int[]> pipeCollars() { return Collections.unmodifiableList(pipeCollars); }

    /**
     * The brass fittings on the 2 x 2 pipes (SR2's three commonest round pipe fittings in the labyrinth's scenes, counted
     * from sr2_resource zoneLab*: labyPipeDecoCap_01 324, labyPipeGrate_01/02 138, labyPipeConnectorWall_01/02 143;
     * user: 「加入更多裝飾性方塊 ... 古銅圓水閘這類的裝飾」): a domed cap on a pipe's blind end, a round grate on its
     * open mouth, and a round flange on the wall where it goes in.
     */
    public enum FittingKind { CAP, GRATE, FLANGE }

    /**
     * One block of a pipe fitting at (x, y, z): the pipe runs along {@code axis} (0 x, 1 y, 2 z) and the fitting stands
     * on the plane between this block and its neighbour on the far side of {@code positive} (it reaches into this block
     * from that plane, toward + if {@code positive}). {@code part} is the block's place in the fitting's grid round the
     * pipe's centre line: a + 4 * b with a, b in 0..3 the block's cross-axis offsets from one below the pipe's low corner
     * (so the pipe's own 2 x 2 is a, b in 1..2).
     */
    public record PipeFitting(int x, int y, int z, FittingKind kind, int axis, boolean positive, int part) {}

    private volatile List<PipeFitting> pipeFittings;

    /** The pipe fittings, worked out from the finished layout the first time they are asked for. */
    public List<PipeFitting> pipeFittings() {
        List<PipeFitting> f = pipeFittings;
        if (f == null) synchronized (this) {
            if (pipeFittings == null) pipeFittings = Collections.unmodifiableList(clearOfForage(buildPipeFittings(new Sampler(this))));
            f = pipeFittings;
        }
        return f;
    }

    /**
     * The fittings less any whose blocks a forage spot's footprint (LabyrinthForage: nodes, trees, crops) covers, the
     * whole fitting at once: the forage is planned from the same layout and does not know the fittings.
     */
    private static List<PipeFitting> clearOfForage(List<PipeFitting> all) {
        java.util.Set<Long> foot = new java.util.HashSet<>();
        for (LabyrinthForage.Spot sp : LabyrinthForage.get()) {
            int r = sp.kind().r, top = sp.kind() == LabyrinthForage.Kind.TREE ? 8 : 3;
            for (int x = sp.x() - r; x <= sp.x() + r; x++) for (int z = sp.z() - r; z <= sp.z() + r; z++)
                for (int y = sp.y() - 1; y <= sp.y() + top; y++) foot.add(posKey(x, y, z));
        }
        // a fitting is the run of its blocks with one kind, axis and plane: group them by that and the pipe's centre
        Map<String, List<PipeFitting>> groups = new java.util.LinkedHashMap<>();
        for (PipeFitting f : all) {
            int a = f.part() % 4, b = f.part() / 4;
            int[] c = {f.x(), f.y(), f.z()};
            int[] cross = f.axis() == 0 ? new int[]{1, 2} : f.axis() == 1 ? new int[]{0, 2} : new int[]{0, 1};
            c[cross[0]] -= a - 1;
            c[cross[1]] -= b - 1;
            groups.computeIfAbsent(f.kind() + ":" + f.axis() + ":" + f.positive() + ":" + c[0] + "," + c[1] + "," + c[2],
                    k -> new ArrayList<>()).add(f);
        }
        List<PipeFitting> out = new ArrayList<>();
        for (List<PipeFitting> g : groups.values())
            if (g.stream().noneMatch(f -> foot.contains(posKey(f.x(), f.y(), f.z())))) out.addAll(g);
        return out;
    }

    private List<PipeFitting> buildPipeFittings(Sampler s) {
        java.util.Set<Long> taken = new java.util.HashSet<>();
        for (PipeRun r : pipes) {
            if (r.core()) continue;
            for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] c = r.at(i, a, b);
                taken.add(posKey(c[0], c[1], c[2]));
            }
        }
        for (PipeJoint j : pipeJoints)
            for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++)
                taken.add(posKey(j.x() + dx, j.y() + dy, j.z() + dz));
        List<PipeFitting> out = new ArrayList<>();
        for (PipeRun r : pipes) {
            if (r.core()) continue;
            // the ends: a cap on a blind end standing in the open, a grate on an open mouth
            for (int e = 0; e < 2; e++) {
                int end = e == 0 ? 0 : r.len() - 1, beyond = e == 0 ? -1 : r.len();
                if (pipeOpen(s, r, end) < 2) continue;
                // every block before a showing part of the pipe's end is open (a half-sunk pipe's cap is half sunk too)
                boolean clear = true;
                for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                    if (!pipeCellOpen(s, r, end, a, b)) continue;
                    int[] c = r.at(beyond, a, b);
                    Mat m = s.at(c[0], c[1], c[2]);
                    if ((m != null && m != Mat.AIR) || taken.contains(posKey(c[0], c[1], c[2]))) clear = false;
                }
                if (!clear) continue;
                // an open mouth, or a level pipe's end over water (an outlet, as SR2's grated pipe ends over the
                // Waterworks' channels), takes a grate; any other blind end a cap
                FittingKind k = r.mouth() == end || (r.axis() != 1 && overWater(s, r.at(beyond, 0, 0), GRATE_DROP))
                        ? FittingKind.GRATE : FittingKind.CAP;
                for (int a = 1; a <= 2; a++) for (int b = 1; b <= 2; b++) {
                    int[] c = r.at(beyond, a - 1, b - 1);
                    if (!pipeCellOpen(s, r, end, a - 1, b - 1)) continue;   // the half of a half-sunk pipe that shows
                    out.add(new PipeFitting(c[0], c[1], c[2], k, r.axis(), e == 1, a + 4 * b));
                    taken.add(posKey(c[0], c[1], c[2]));
                }
            }
            // the walls it goes into: a flange on the wall's face round it, its sleeve taking the pipe's last slice there
            // (its ends included: most runs end on a wall's face)
            for (int i = -1; i < r.len(); i++) {
                for (int e = 0; e < 2; e++) {
                    int open = e == 0 ? i : i + 1, wall = e == 0 ? i + 1 : i;
                    if (open < 0 || open >= r.len()) continue;
                    if (pipeOpen(s, r, open) < 2 || !sliceSolid(s, r, wall)) continue;
                    if (!flangeFits(s, r, open, wall, taken)) continue;
                    for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) {
                        if (flangeCorner(a, b)) continue;   // the round flange (R 25) only grazes the 4 x 4's corners: no block there
                        int[] c = r.at(open, a - 1, b - 1);
                        boolean sleeve = a >= 1 && a <= 2 && b >= 1 && b <= 2;
                        if (sleeve && !pipeCellOpen(s, r, open, a - 1, b - 1)) continue;
                        if (!sleeve && !flangeCell(s, r, open, wall, a, b, taken)) continue;   // half sunk in a wall beside it
                        out.add(new PipeFitting(c[0], c[1], c[2], FittingKind.FLANGE, r.axis(), e == 0 ? false : true, a + 4 * b));
                        taken.add(posKey(c[0], c[1], c[2]));
                    }
                }
            }
        }
        return out;
    }

    /** Every block of the run's slice {@code i} over cross offsets lo..hi (from one below the low corner) is open air and not taken. */
    private static boolean sliceOpen(Sampler s, PipeRun r, int i, int lo, int hi, java.util.Set<Long> taken) {
        for (int a = lo; a <= hi; a++) for (int b = lo; b <= hi; b++) {
            int[] c = r.at(i, a - 1, b - 1);
            Mat m = s.at(c[0], c[1], c[2]);
            if (m != null && m != Mat.AIR) return false;
            if (taken != null && taken.contains(posKey(c[0], c[1], c[2]))) return false;
        }
        return true;
    }

    static final int GRATE_DROP = 12;

    /** Water within {@code drop} blocks straight under {@code c} (2 x 2 from it), with only air between. */
    private static boolean overWater(Sampler s, int[] c, int drop) {
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
            for (int y = c[1] - 1; y >= c[1] - drop; y--) {
                Mat m = s.at(c[0] + dx, y, c[2] + dz);
                if (m == null || m == Mat.AIR) continue;
                if (m == Mat.WATER || m == Mat.FALL_WATER) return true;
                break;
            }
        return false;
    }

    /** Whether the pipe's own block (a, b in 0..1) in slice {@code i} is open air, so the pipe shows there. */
    private static boolean pipeCellOpen(Sampler s, PipeRun r, int i, int a, int b) {
        int[] c = r.at(i, a, b);
        Mat m = s.at(c[0], c[1], c[2]);
        return m == null || m == Mat.AIR;
    }

    /** How many of the pipe's own four blocks in slice {@code i} show (a pipe hugging a wall is half sunk in it). */
    private static int pipeOpen(Sampler s, PipeRun r, int i) {
        int n = 0;
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) if (pipeCellOpen(s, r, i, a, b)) n++;
        return n;
    }

    /** The pipe's own 2 x 2 in slice {@code i} is all wall. */
    private static boolean sliceSolid(Sampler s, PipeRun r, int i) {
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int[] c = r.at(i, a, b);
            Mat m = s.at(c[0], c[1], c[2]);
            if (m == null || !m.supports()) return false;
        }
        return true;
    }

    /** One of a flange's twelve blocks round the pipe can be laid: open and free, the wall behind it solid. */
    private static boolean flangeCell(Sampler s, PipeRun r, int open, int wall, int a, int b, java.util.Set<Long> taken) {
        int[] c = r.at(open, a - 1, b - 1), w = r.at(wall, a - 1, b - 1);
        Mat m = s.at(c[0], c[1], c[2]), mw = s.at(w[0], w[1], w[2]);
        return (m == null || m == Mat.AIR) && !taken.contains(posKey(c[0], c[1], c[2])) && mw != null && mw.supports();
    }

    /**
     * A flange fits: at least {@link #FLANGE_MIN} of its twelve blocks round the pipe can be laid (a pipe that hugs a
     * wall or a floor has its flange half sunk in it, as SR2's are where a pipe runs into a corner).
     */
    private static boolean flangeFits(Sampler s, PipeRun r, int open, int wall, java.util.Set<Long> taken) {
        int n = 0;
        for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) {
            if (a >= 1 && a <= 2 && b >= 1 && b <= 2 || flangeCorner(a, b)) continue;
            if (flangeCell(s, r, open, wall, a, b, taken)) n++;
        }
        return n >= FLANGE_MIN;
    }

    /** A corner of the flange's 4 x 4: the 16-gon disc (round16, apothem 25 px) reaches 1.7 px into it, drawn from the cells beside. */
    static boolean flangeCorner(int a, int b) { return (a == 0 || a == 3) && (b == 0 || b == 3); }

    static final int FLANGE_MIN = 4;

    /**
     * A column of live fluid {x, z, yLo, yHi}: a spout's source in its pipe's mouth (or a statue's mouth) and the sheet
     * it pours, with what it pours into. The chunk generator schedules a fluid tick on every fluid cell in it, so the
     * fluid really flows once the chunk loads (user: 「讓岩漿與水真的會從雕像與水管出來」).
     */
    private final List<int[]> liveFluids = new ArrayList<>();
    public List<int[]> liveFluids() { return liveFluids; }
    private void liveColumn(Frame f, int u, int v, int yLo, int yHi) { liveFluids.add(new int[]{f.x(u, v), f.z(u, v), yLo, yHi}); }
    /** Whether (x, y, z) is in a live fluid column: dressing (coral, plants) keeps off it. */
    private boolean live(int x, int y, int z) {
        for (int[] c : liveFluids) if (c[0] == x && c[1] == z && y >= c[2] && y <= c[3]) return true;
        return false;
    }
    /**
     * Boxes {x0, y0, z0, x1, y1, z1} round each spout's trough and the statue's stair that no dressing touches (coordinator
     * after the curbed-outlet shots): the half-pipes stay clean metal (no magma, no warm stone) and nothing grows on
     * or beside them, so nothing reads as fluid spreading sideways.
     */
    private final List<int[]> channelGuards = new ArrayList<>();
    private void channelGuard(Frame f, int u0, int u1, int v0, int v1, int y0, int y1) {
        int xa = f.x(u0, v0), xb = f.x(u1, v1), za = f.z(u0, v0), zb = f.z(u1, v1);
        channelGuards.add(new int[]{Math.min(xa, xb), y0, Math.min(za, zb), Math.max(xa, xb), y1, Math.max(za, zb)});
    }
    /** World rectangles {x0, z0, x1, z1} that dressed lava and water falls keep 8 away from (the statue's stair). */
    private final List<int[]> fallKeepOff = new ArrayList<>();
    private boolean nearKeepOff(int x, int z, int d) {
        for (int[] r : fallKeepOff) if (Math.max(Math.max(r[0] - x, x - r[2]), Math.max(r[1] - z, z - r[3])) <= d) return true;
        return false;
    }
    /** What catches fire: plants, wood, leaves, moss (coordinator: none of it within 4 of live lava). */
    static boolean burns(Mat m) {
        String n = m.name();
        return switch (m) {
            case LOG, WOOD_DARK, LEAVES, FLOWER_LEAVES, WISTERIA, WISTERIA_TOP, AZALEA_FLOWERING, SHORT_GRASS, FERN, MOSS, MOSS_CARPET,
                 FLAME_GRASS, EMBER_FUNGUS, WART, RAINBOW_GRASS -> true;
            default -> n.startsWith("VINE_") || n.endsWith("_FLOWER") || n.startsWith("FLOWER_") || n.startsWith("SHELF_FUNGUS");
        };
    }
    /** Whether (x, y, z) is within {@code d} of a live lava column (the Lava Depths' spouts, sheets and the statue's mouth). */
    private boolean nearLiveLava(int x, int y, int z, int d) {
        for (int[] c : liveFluids)
            if (Math.abs(c[0] - x) <= d && Math.abs(c[1] - z) <= d && y >= c[2] - d && y <= c[3] + d
                    && LabyrinthZone.at(c[0], c[1]) == LabyrinthZone.LAVA) return true;
        return false;
    }
    private boolean guarded(int x, int y, int z) {
        for (int[] g : channelGuards) if (x >= g[0] && x <= g[3] && y >= g[1] && y <= g[4] && z >= g[2] && z <= g[5]) return true;
        return false;
    }
    private final List<Mech> mechs = new ArrayList<>();
    private final List<Room> rooms = new ArrayList<>();
    private final List<int[]> fragments = new ArrayList<>();
    private final List<Module> modules = new ArrayList<>();
    private final List<BridgeGate> bridgeGates = new ArrayList<>();
    /** The Impossible Sky's bridges, for the walls, grass and boulders laid along them once everything stands. */
    record SkyRun(String name, Frame f, int len, int f0, int f1) {}
    final List<SkyRun> skyRuns = new ArrayList<>();
    private final List<SpawnAnchor> anchors = new ArrayList<>();
    /** Anchor candidates: {x, floorY, z, search radius} with their module name; resolved once every piece is in. */
    private final List<Object[]> anchorCandidates = new ArrayList<>();

    private static volatile LabyrinthLayout instance;

    public static LabyrinthLayout get() {
        LabyrinthLayout l = instance;
        if (l == null) {
            synchronized (LabyrinthLayout.class) {
                if (instance == null) instance = new LabyrinthLayout();
                l = instance;
            }
        }
        return l;
    }

    public List<Mech> mechs() { return Collections.unmodifiableList(mechs); }

    /** The blocks of one kind by the doorway they fill: those that touch, side to side, are one (as a Nullifier opens an unstable wall). */
    public List<List<Mech>> doorways(MechKind kind) {
        Map<List<Integer>, Mech> left = new java.util.LinkedHashMap<>();
        for (Mech m : mechs) if (m.kind() == kind) left.put(List.of(m.x(), m.y(), m.z()), m);
        List<List<Mech>> out = new ArrayList<>();
        while (!left.isEmpty()) {
            List<Mech> one = new ArrayList<>(List.of(left.remove(left.keySet().iterator().next())));
            for (int i = 0; i < one.size(); i++) {
                Mech m = one.get(i);
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    Mech next = left.remove(List.of(m.x() + d[0], m.y() + d[1], m.z() + d[2]));
                    if (next != null) one.add(next);
                }
            }
            out.add(one);
        }
        return out;
    }
    public List<Room> rooms() { return Collections.unmodifiableList(rooms); }
    public List<int[]> fragments() { return Collections.unmodifiableList(fragments); }
    public List<Module> modules() { return Collections.unmodifiableList(modules); }
    /** Where the Sky's windmill blades turn: one hub per tower, for the windmill hub block and its renderer. */
    public List<WindmillHub> windmillHubs() { return Collections.unmodifiableList(windmillHubs); }
    public List<BridgeGate> bridgeGates() { return Collections.unmodifiableList(bridgeGates); }

    // ------------------------------------------------------------------ spawn anchor API (L2)

    /** Every slime spawn anchor (spec 5.2). */
    public List<SpawnAnchor> spawnAnchors() { return Collections.unmodifiableList(anchors); }

    public List<SpawnAnchor> spawnAnchors(LabyrinthZone zone) {
        return anchors.stream().filter(a -> a.zone() == zone).toList();
    }

    /** Anchors between {@code minDist} and {@code maxDist} blocks of a point (e.g. 16-48 around a player). */
    public List<SpawnAnchor> spawnAnchorsNear(double x, double y, double z, double minDist, double maxDist) {
        double lo = minDist * minDist, hi = maxDist * maxDist;
        return anchors.stream().filter(a -> { double d = a.distanceSq(x, y, z); return d >= lo && d <= hi; }).toList();
    }

    // ------------------------------------------------------------------ queries

    /** Every block of chunk (cx, cz): index {@code lx + 16 * (lz + 16 * y)}, {@code null} = air. */
    public Mat[] fillChunk(int cx, int cz) {
        Mat[] out = new Mat[16 * 16 * HEIGHT];
        int bx = cx << 4, bz = cz << 4;
        for (Piece p : pieces) {
            if (p.x1 < bx || p.x0 > bx + 15 || p.z1 < bz || p.z0 > bz + 15) continue;
            int xa = Math.max(p.x0, bx), xb = Math.min(p.x1, bx + 15);
            int za = Math.max(p.z0, bz), zb = Math.min(p.z1, bz + 15);
            int ya = Math.max(p.y0, 0), yb = Math.min(p.y1, HEIGHT - 1);
            for (int y = ya; y <= yb; y++) {
                for (int z = za; z <= zb; z++) {
                    int row = 16 * ((z - bz) + 16 * y);
                    for (int x = xa; x <= xb; x++) {
                        Mat m = p.s.at(x, y, z);
                        if (m != null) out[row + (x - bx)] = m;
                    }
                }
            }
        }
        for (int i = 0; i < out.length; i++) if (out[i] == Mat.AIR) out[i] = null;
        List<int[]> ov = overlay.get(chunkKey(cx, cz));
        if (ov != null) for (int[] e : ov) out[(e[0] - bx) + 16 * ((e[2] - bz) + 16 * e[1])] = ALL_MATS[e[3]];
        List<int[]> fo = forced.get(chunkKey(cx, cz));
        if (fo != null) for (int[] e : fo) {
            Mat m = ALL_MATS[e[3]];
            out[(e[0] - bx) + 16 * ((e[2] - bz) + 16 * e[1])] = m == Mat.AIR ? null : m;
        }
        return out;
    }

    /** One column of the layout ({@code null} = air), for base-height queries. */
    public Mat[] column(int x, int z) {
        Mat[] col = new Mat[HEIGHT];
        for (Piece p : pieces) {
            if (x < p.x0 || x > p.x1 || z < p.z0 || z > p.z1) continue;
            for (int y = Math.max(p.y0, 0); y <= Math.min(p.y1, HEIGHT - 1); y++) {
                Mat m = p.s.at(x, y, z);
                if (m != null) col[y] = m;
            }
        }
        for (int i = 0; i < col.length; i++) if (col[i] == Mat.AIR) col[i] = null;
        List<int[]> ov = overlay.get(chunkKey(x >> 4, z >> 4));
        if (ov != null) for (int[] e : ov) if (e[0] == x && e[2] == z) col[e[1]] = ALL_MATS[e[3]];
        return col;
    }

    /** One block ({@code null} = air). Slow (walks every piece): for the few look-ups the layout itself needs. */
    Mat sample(int x, int y, int z) {
        Mat out = null;
        for (Piece p : pieces) {
            if (x < p.x0 || x > p.x1 || z < p.z0 || z > p.z1 || y < p.y0 || y > p.y1) continue;
            Mat m = p.s.at(x, y, z);
            if (m != null) out = m;
        }
        Mat o = overlayAt.get(posKey(x, y, z));
        if (o != null) return o;
        return out == Mat.AIR ? null : out;
    }

    /** Cached random access, for tests and tools (stores one unsigned byte per block, so at most 255 Mats). */
    public static final class Sampler {
        private static final Mat[] MATS = Mat.values();
        private final LabyrinthLayout layout;
        private final Map<Long, byte[]> cache = new HashMap<>();
        public Sampler(LabyrinthLayout layout) { this.layout = layout; }
        public Mat at(int x, int y, int z) {
            if (y < 0 || y >= HEIGHT) return null;
            long key = ((long) (x >> 4) << 32) ^ ((z >> 4) & 0xffffffffL);
            byte[] c = cache.computeIfAbsent(key, k -> {
                Mat[] full = layout.fillChunk(x >> 4, z >> 4);
                byte[] packed = new byte[full.length];
                for (int i = 0; i < full.length; i++) packed[i] = (byte) (full[i] == null ? -1 : full[i].ordinal());
                return packed;
            });
            int v = c[(x & 15) + 16 * ((z & 15) + 16 * y)] & 0xFF;   // unsigned: up to 255 Mats, 255 is empty
            return v == 0xFF ? null : MATS[v];
        }
        public void clear() { cache.clear(); }
    }

    // ------------------------------------------------------------------ helpers

    private void add(int x0, int y0, int z0, int x1, int y1, int z1, Shape s) {
        pieces.add(new Piece(Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1), Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1), s));
    }

    private void local(Frame f, int u0, int u1, int v0, int v1, int y0, int y1, LShape s) {
        add(f.x(u0, v0), y0, f.z(u0, v0), f.x(u1, v1), y1, f.z(u1, v1), (x, y, z) -> s.at(f.u(x, z), f.v(x, z), y));
    }

    private void block(int x, int y, int z, Mat m) {
        add(x, y, z, x, y, z, (a, b, c) -> m);
    }

    private void module(String name, LabyrinthZone zone, String kind, Frame f, int u0, int u1, int v0, int v1, int y0, int y1) {
        int xa = f.x(u0, v0), xb = f.x(u1, v1), za = f.z(u0, v0), zb = f.z(u1, v1);
        modules.add(new Module(name, zone, kind, Math.min(xa, xb), y0, Math.min(za, zb), Math.max(xa, xb), y1, Math.max(za, zb)));
    }

    static double hash(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L + y * 0xC2B2AE3D27D4EB4FL + z * 0x165667B19E3779F9L;
        h ^= h >>> 31; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 29; h *= 0x94D049BB133111EBL; h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    static double noise2(double x, double z, int seed) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        double fx = x - xi, fz = z - zi;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = hash(xi, seed, zi), b = hash(xi + 1, seed, zi), c = hash(xi, seed, zi + 1), d = hash(xi + 1, seed, zi + 1);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fz;
    }

    /** Angle in degrees [0, 360) of (dx, dz). */
    static double angle(double dx, double dz) {
        double a = Math.toDegrees(Math.atan2(dz, dx));
        return a < 0 ? a + 360 : a;
    }

    /** Signed difference a - b folded into (-180, 180]. */
    static double angDiff(double a, double b) {
        double d = (a - b) % 360;
        if (d > 180) d -= 360;
        if (d <= -180) d += 360;
        return d;
    }

    /** Lateral distance (blocks) of a point at radius r and angle a from the ray at angle slot. */
    static double lateral(double r, double a, double slot) {
        return Math.abs(r * Math.sin(Math.toRadians(angDiff(a, slot))));
    }

    /** Nearest slot of a fan {@code start + k * step}. */
    static double nearestSlot(double a, double start, double step) {
        return start + Math.round((a - start) / step) * step;
    }

    private void mech(int x, int y, int z, MechKind k, Dir facing, String id) { mechs.add(new Mech(x, y, z, k, facing, id)); }

    private void anchor(String room, int x, int floorY, int z, int search) {
        anchorCandidates.add(new Object[]{room, x, floorY, z, search});
    }

    // ------------------------------------------------------------------ SR2's Shadow Plort collectors

    /**
     * One of SR2's Shadow Plort collectors (sr2_resource SceneHierarchyObject/zoneLab*.glb: 25 ShadowPlortDial, 3 on
     * the big Shadow doors and 22 on objLabyShadowPlortCollector_steel/bronze-<reward>). {@code sr2}: its scene and
     * reward name there; {@code (x, floor, z)}: the floor block under its middle, {@code facing} the way its dial
     * looks, {@code count} the Shadow Plorts it takes (SR2's numbers are not in the scene files: ours), {@code reward}
     * what it gives ("item:<id>*<n>"). Only the ones whose reward the mod already has are placed; the rest wait in
     * docs/collab/OPEN_ITEMS.md. {@code door} -1 / 1: SR2's unnamed collectors open a secret gate instead (SecretGateA
     * in zoneLabStrandEntrance): a 3 x 3 plort door in the same wall 4 to that side (left / right as you face the
     * dial... seen from the wall: {@link #doorLateral}), a small room cut into the rock behind it with a treasure pod.
     * {@code annex}: there is no rock behind (the Terrarium's floating hill: its rim walk over the void), so the room
     * is a stone annex built out over the edge on a stepped keel, which is also the collector's back wall.
     * {@code stele}: it stands out on an open floor, so it gets its own back wall, a 5-wide stone stele
     * ({@link #collectorStele}).
     */
    public record ShadowCollector(String name, String sr2, int x, int floor, int z, Dir facing, int count, String reward, int door,
                                  boolean annex, boolean stele) {
        public ShadowCollector(String name, String sr2, int x, int floor, int z, Dir facing, int count, String reward, int door,
                               boolean annex) {
            this(name, sr2, x, floor, z, facing, count, reward, door, annex, false);
        }
        public ShadowCollector(String name, String sr2, int x, int floor, int z, Dir facing, int count, String reward, int door) {
            this(name, sr2, x, floor, z, facing, count, reward, door, false, false);
        }
        public ShadowCollector(String name, String sr2, int x, int floor, int z, Dir facing, int count, String reward) {
            this(name, sr2, x, floor, z, facing, count, reward, 0, false, false);
        }
        public String id() { return "labyrinth:collector_" + name; }
        /** The way along the wall to its secret door. */
        public Dir doorLateral() { return Dir.of(-facing.dz * door, facing.dx * door); }
    }

    public static final List<ShadowCollector> SHADOW_COLLECTORS = List.of(
            // Lava Depths (SR2 zoneLabValleyEntrance_B, PottedLavaPlants): in the treasure room's forecourt, back to its wall
            new ShadowCollector("lava_potted_lava_plants", "ValleyEntrance_B / PottedLavaPlants", 301, 69, 60, Dir.WEST, 15,
                    "item:mcslime:potted_lava_plant*1"),
            // Waterworks (SR2 zoneLabyrinthHub_C, GoldTeleporter; SR2's Hub is the Waterworks' middle, under Dreamland_B):
            // our teleporters come as a linked pair (the Refinery's recipe gives two)
            new ShadowCollector("water_gold_teleporter", "Hub_C / GoldTeleporter", -139, 91, 290, Dir.SOUTH, 20,
                    "item:mcslime:teleporter*2"),
            // Waterworks (SR2 zoneLabyrinthHub_C, GreyLabyrinthPortal): the portal's blueprint (learnt by using it)
            new ShadowCollector("water_grey_labyrinth_portal", "Hub_C / GreyLabyrinthPortal", -115, 91, 264, Dir.EAST, 25,
                    "item:mcslime:grey_labyrinth_portal_blueprint*1"),
            // SR2's unnamed collectors under Constructs, which open a secret gate: Lava Depths (zoneLabValleyEntrance) and
            // the Terrarium (zoneLabyrinthTerrarium_FoyerGazebo)
            new ShadowCollector("lava_secret_gate", "ValleyEntrance / (unnamed)", 309, 56, 65, Dir.EAST, 15, "", -1),
            new ShadowCollector("terrarium_secret_gate", "Terrarium_FoyerGazebo / (unnamed)", 201, 91, -230, Dir.SOUTH, 15, "", -1),
            // the Terrarium's other three (SR2: FoyerGazebo's second, JungleGlacier's two): on the hill's rim walk, their
            // rooms annexes out over the edge
            new ShadowCollector("terrarium_secret_gate_2", "Terrarium_FoyerGazebo / (unnamed)", 173, 86, -184, Dir.EAST, 15, "", 1, true),
            new ShadowCollector("terrarium_secret_gate_3", "Terrarium_JungleGlacier / (unnamed)", 196, 86, -156, Dir.EAST, 20, "", 1, true),
            new ShadowCollector("terrarium_secret_gate_4", "Terrarium_JungleGlacier / (unnamed)", 200, 86, -132, Dir.NORTH, 20, "", 1, true),
            // SR2's upgrade parts (RefineryBlueprints): each a blueprint for one tier, on an open floor before its own stele.
            // StrandEntrance's Storage Cell (Tank Booster V): the Waterworks' arrival cave, where the Strand comes in
            new ShadowCollector("water_tank_booster", "StrandEntrance / TankBooster", -148, 79, 433, Dir.EAST, 20,
                    "item:mcslime:tank_booster_2_blueprint*1", 0, false, true),
            // ValleyEntrance_B's Storage Cell (Tank Booster VI): the Lava Depths' hub, below the potted lava plants' room
            new ShadowCollector("lava_tank_booster", "ValleyEntrance_B / TankBooster", 314, 61, 24, Dir.WEST, 25,
                    "item:mcslime:tank_booster_3_blueprint*1", 0, false, true),
            // ValleyEntrance's Heart Cell (Heart Module IV; SR2 wiki: "in an underground lava cave"): the Lava Depths'
            // arrival cave by its lava
            new ShadowCollector("lava_heart_module", "ValleyEntrance / HeartModule", 304, 71, 210, Dir.WEST, 25,
                    "item:mcslime:heart_module_4_blueprint*1", 0, false, true),
            // Dreamland_C's Regen Module (Regenerator I): SR2 has it in cellGardenWing_WindFarm_Temple, (-102, 201, -552),
            // ours (-392, 135, -180) over the wind farm's high ground; on that ground's nearest level spot, facing the way
            // in (user 2026-12-20: it stood alone off the ground at the old north end)
            new ShadowCollector("dream_regenerator", "Dreamland_C / Regenerator", -378, 125, -165, Dir.EAST, 30,
                    "item:mcslime:regenerator_1_blueprint*1", 0, false, true));

    /**
     * SR2's other two big Shadow doors (labyDoorShadow_bronze; the third is Dreamland_B's, our {@link #DREAM_SUNDIAL}):
     * a sundial door {@code count} plorts big in a gilded gate in the wall at (x, floor, z)'s back ({@code facing} the
     * way out of it), through {@code wall} blocks of the wall that is there, into a vault built out behind it: a stone
     * room 9 wide, 9 deep and 7 high on a stepped keel, a lamp in its ceiling and two treasure pods at its far end.
     */
    public record ShadowVault(String name, String sr2, int x, int floor, int z, Dir facing, int wall, int count) {
        public String gate() { return "labyrinth:shadow_vault_" + name; }
    }

    public static final List<ShadowVault> SHADOW_VAULTS = List.of(
            // SR2's Hub (under Dreamland_B, the Waterworks' middle): the hub hall's blind west wall, through its pilaster
            new ShadowVault("water_hub", "Hub / labyDoorShadow_bronze", -160, 75, 265, Dir.EAST, 2, 30),
            // SR2's Terrarium_JungleGlacier door: the hill's east rim
            new ShadowVault("terrarium", "Terrarium_JungleGlacier / labyDoorShadow_bronze", 258, 86, -167, Dir.WEST, 0, 30));

    /** The collectors: each the middle block of a 3 x 3 x 3 standing on its floor, its dial facing out of its wall. */
    private void shadowCollectorMechs() {
        for (ShadowCollector c : SHADOW_COLLECTORS) {
            mechs.add(new Mech(c.x(), c.floor() + 2, c.z(), MechKind.SHADOW_COLLECTOR, c.facing(), c.id(), c.count(), null, c.reward()));
            if (c.door() != 0) secretGateMechs(c);
            if (c.annex()) collectorAnnex(c);
            if (c.stele()) collectorStele(c);
            collectorSeat(c);
        }
        for (ShadowVault v : SHADOW_VAULTS) shadowVaultAnnex(v);
    }

    /**
     * The back wall of a collector out on an open floor (SR2's stand in front of a labyrinth wall): 5 wide in the row
     * behind it (row -2), a plinth course, pilasters at its ends under a band, a band over the middle with a stepped
     * crown, and a plinth of stairs leaning on its back.
     */
    private void collectorStele(ShadowCollector c) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.at(c.x(), c.z()));
        int fx = c.facing().dx, fz = c.facing().dz, lx = -fz, lz = fx, F = c.floor();
        for (int lat = -2; lat <= 2; lat++) {
            int al = Math.abs(lat), x = c.x() - 2 * fx + lat * lx, z = c.z() - 2 * fz + lat * lz;
            for (int h = 1; h <= 7; h++) {
                Mat m;
                if (h == 1) m = p.wallBack();
                else if (al == 2) m = h <= 5 ? p.trim() : h == 6 ? p.band() : null;
                else if (h <= 5) m = p.wall();
                else m = h == 6 ? p.band() : null;   // flat top: the arch is the collector's own hood (2026-12-18)
                if (m != null) block(x, F + h, z, m);
            }
            int bx = x - fx, bz = z - fz;
            if (solidAt(sample(bx, F, bz)) && sample(bx, F + 1, bz) == null) block(bx, F + 1, bz, stair(false, c.facing(), false));
        }
    }

    /**
     * The collector's seat and niche (2026-12-18, user: blend it into the building behind it): the floor under its
     * 3 x 3 turns to the zone's band brick and the ring round that (but not behind) to its trim, flush with the floor
     * (only where there is floor with air over it); a trim pilaster 4 high under a band cap stands one out from the wall
     * at each side of the hood (row -1, lateral +-2), where that is open and there is wall behind it, so the hood sits in
     * a niche with no gap at its sides.
     */
    private void collectorSeat(ShadowCollector c) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.at(c.x(), c.z()));
        int fx = c.facing().dx, fz = c.facing().dz, lx = -fz, lz = fx, F = c.floor();
        // the block the wall behind is built of (the seat and the pilasters use it: no mixed bricks, user 2026-12-18)
        Mat behind = sample(c.x() - 2 * fx, F + 1, c.z() - 2 * fz);
        Mat brick = solidAt(behind) ? behind : p.wall();
        // the room the machine stands in stays clear of later plants and vines (a Dream Land vine hung into it)
        channelGuards.add(new int[]{c.x() - 1, F + 1, c.z() - 1, c.x() + 1, F + 4, c.z() + 1});
        for (int row = -1; row <= 2; row++) {
            for (int lat = -2; lat <= 2; lat++) {
                int x = c.x() + row * fx + lat * lx, z = c.z() + row * fz + lat * lz;
                if (Math.abs(lat) <= 1 && row <= 1) {
                    // under the machine: always a solid block, and the one below it too where that is open
                    // (user 2026-12-18: a gap under the collector where the ground was dug or not a full block)
                    block(x, F, z, brick);
                    if (!solidAt(sample(x, F - 1, z))) block(x, F - 1, z, brick);
                    continue;
                }
                if (!solidAt(sample(x, F, z)) || sample(x, F + 1, z) != null) continue;
                block(x, F, z, brick);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            int x = c.x() - fx + 2 * side * lx, z = c.z() - fz + 2 * side * lz;
            int bx = x - fx, bz = z - fz;
            boolean open = true, backed = true;
            for (int h = 1; h <= 5; h++) {
                if (sample(x, F + h, z) != null) open = false;
                if (h <= 4 && !solidAt(sample(bx, F + h, bz))) backed = false;
            }
            if (!open || !backed) continue;
            for (int h = 1; h <= 5; h++) {
                Mat w = sample(bx, F + h, bz);
                block(x, F + h, z, solidAt(w) ? w : brick);   // course for course the wall's own block
            }
        }
    }

    /**
     * A rim collector's annex, still solid (its room is cut once everything stands): lateral -1..7 and rows -2..-8 of
     * the collector (row -2 its back wall), dressed like the halls outside ({@link #annexShell}).
     */
    private void collectorAnnex(ShadowCollector c) {
        int fx = c.facing().dx, fz = c.facing().dz, lx = c.doorLateral().dx, lz = c.doorLateral().dz;
        Frame g = new Frame(c.x() - 2 * fx + 3 * lx, c.z() - 2 * fz + 3 * lz, c.facing().opposite());   // u: rows in; v: along
        annexShell(g, 0, 6, 4, c.floor(), 5, ZonePalette.of(LabyrinthZone.at(c.x(), c.z())), false);
    }

    /**
     * A stone annex over the void, dressed in the halls' outside idiom: the box u0..u1 x -w..w on frame {@code g}
     * (u0 its front, against the walk, left plain), walls {@code H} high banded at the foot and head; round it, one
     * out, pilasters every 4 on a plinth of stairs with a cornice of upside-down stairs over them and a corbel course
     * under the floor; a two-step roof; a keel stepping in under it 5 deep with a band; {@code room}: the inside open,
     * barred windows in the side walls between the pilasters; else solid.
     */
    private void annexShell(Frame g, int u0, int u1, int w, int F, int H, ZonePalette p, boolean room) {
        local(g, u0, u1 + 1, -w - 1, w + 1, F - 6, F + H + 2, (u, v, y) -> {
            int h = y - F, av = Math.abs(v);
            int ou = Math.max(0, u - u1), ov = Math.max(0, av - w);
            boolean in = ou == 0 && ov == 0;
            int inset = Math.min(Math.min(u - u0, u1 - u), w - av);
            if (in) {
                if (h < 0) {
                    int step = -h - 1;
                    if (inset < step) return null;
                    return h == -2 && inset == step ? p.band() : inset == step ? p.wall() : p.wallBack();
                }
                if (h == H + 2) return inset >= 1 ? p.band() : null;
                if (h == H + 1) return p.trim();
                if (inset >= 1) return h == 0 ? (room ? p.floor() : p.wall()) : room ? Mat.AIR : p.wall();
                if (h <= 1 || h == H) return h == H ? p.band() : p.trim();
                boolean side = av == w && u > u0 && u < u1;
                if (room && side && Math.floorMod(u - u0, 4) == 2 && (h == 3 || h == 4)) return g.barsU();
                return p.wall();
            }
            // the ring one out: not in front (u < u0 is the walk) nor past the corners on the front's line
            if (ou + ov != 1 && !(ou == 1 && ov == 1)) return null;
            if (u <= u0 && ov > 0) return null;
            Dir out = ou > 0 && ov == 0 ? g.alongU(1) : g.alongV(v > 0 ? 1 : -1);
            boolean corner = ou == 1 && ov == 1;
            int lat = ou > 0 ? v : u - u0;
            if (h == -1) return corner ? p.trim() : stair(true, out.opposite(), true);
            if (h == 0) return p.trim();
            if (h == H + 1) return corner ? p.band() : stair(true, out.opposite(), true);
            boolean pil = corner || Math.floorMod(lat, 4) == 0;
            if (pil && h >= 1 && h <= H) return h == H ? p.band() : h == 1 ? p.wallBack() : p.trim();
            if (h == 1) return stair(false, out.opposite(), false);
            return null;
        });
    }

    /** A Shadow vault: its keel, floor, walls and roof, the doorway through the old wall, the gate and the pods. */
    private void shadowVaultAnnex(ShadowVault sv) {
        LabyrinthZone zn = LabyrinthZone.at(sv.x(), sv.z());
        ZonePalette p = ZonePalette.of(zn);
        int F = sv.floor(), a0 = 3 + sv.wall(), a1 = a0 + 10;
        Frame g = new Frame(sv.x(), sv.z(), sv.facing().opposite());   // u = 1 the gate's face, growing into the vault
        // the shell: u a0..a1, v -5..5, floor h0, room h1..7, roof h8, dressed like the halls outside
        annexShell(g, a0, a1, 5, F, 7, p, true);
        // the floor under the gate and doorway, and the doorway through the old wall and the vault's front
        local(g, 1, a0, -4, 4, F - 1, F, (u, v, y) -> y == F ? p.floor() : u <= 2 && sv.wall() == 0 ? p.wallBack() : null);
        local(g, 3, a0, -1, 1, F + 1, F + 5, (u, v, y) -> y == F + 5 && v != 0 ? null : Mat.AIR);
        block(g.x(a0 + 5, 0), F + 8, g.z(a0 + 5, 0), p.light());
        gateWall(sv.name() + "_shadow_door", zn, g, 1, F, false, 5, null, sv.gate(), sv.count());
        // the door itself (user: 「門不好看 要畫就要做整面牆的方塊」): one picture over the whole 5 x 6 round-topped arch,
        // every block its own cell of it, as the Sky's door; hung in the gate wall a block back so the arch of
        // voussoirs in front is a reveal round it, the door set into the wall rather than laid on its face
        local(g, 1, 1, -2, 2, F + 1, F + 6, (u, v, y) -> {
            int h = y - F;
            return (h <= 4 ? Math.abs(v) : Math.hypot(v, h - 4)) <= 2.5 ? Mat.AIR : null;
        });
        Dir doorAxis = g.alongV(1);
        boolean forward = doorAxis == Dir.EAST || doorAxis == Dir.SOUTH;
        for (int v = -2; v <= 2; v++) for (int h = 1; h <= 6; h++) {
            if ((h <= 4 ? Math.abs(v) : Math.hypot(v, h - 4)) > 2.5) continue;
            int part = (6 - h) * 5 + (forward ? v + 2 : 2 - v) + 1;
            mechs.add(new Mech(g.x(1, v), F + h, g.z(1, v), MechKind.SUNDIAL_DOOR, doorAxis, sv.gate(), sv.count(), null, "vault:" + part));
        }
        // the picture's top corners are cut away to its round top (user: 「上角改透明」): behind the cells they
        // leave open, the reveal's stone, so the round head reads against stone, not against the vault beyond
        local(g, 2, 2, -2, 2, F + 4, F + 6, (u, v, y) -> {
            int h = y - F, av = Math.abs(v);
            return (h == 6 && av <= 1) || (h <= 5 && av == 2) ? p.trim() : null;
        });
        // in front of the gate, as the halls' gallery openings: a pilaster each side on a plinth, a round arch of
        // voussoirs over the doorway springing from them with a keystone, a cornice of upside-down stairs across the
        // top and a stepped crown over the keystone
        Dir out = sv.facing();
        local(g, 0, 0, -4, 4, F + 1, F + 12, (u, v, y) -> {
            int h = y - F, av = Math.abs(v);
            Dir side = g.alongV(v > 0 ? 1 : -1);
            if (av == 4 && h <= 8) return h == 1 ? p.wallBack() : h == 8 ? p.band() : p.trim();
            if (av == 3 && h == 1) return stair(false, side, false);
            if (av == 3 && h <= 3) return p.trim();   // the reveal's jambs, up to the arch's springing
            double r = Math.hypot(v, h - 4);
            // the arch's shoulders slope (user: 「多用斜的」): the voussoirs at the turn are stairs hung upside down,
            // cut away on the door's side, and stairs over them slope the arch's back down to the pilasters
            if ((av == 2 && h == 6) || (av == 1 && h == 7) || (av == 3 && h == 5)) return stair(false, side, true);
            if ((av == 3 && h == 6) || (av == 2 && h == 7)) return stair(false, side.opposite(), false);
            if (h >= 4 && h <= 8 && r >= 2.5 && r < 3.6) return v == 0 ? p.band() : p.trim();
            if (h == 9) return stair(true, out.opposite(), true);
            if (h == 10 && av <= 2) return av == 2 ? stair(false, side.opposite(), false) : p.trim();
            if (h == 11 && av == 0) return p.band();
            if (av <= 2 && (h <= 4 ? av : Math.hypot(v, h - 4)) <= 2.5) return Mat.AIR;   // the door's cells, free of ivy
            return null;
        });
        for (int v : new int[]{-3, 3}) pod(g.x(a1 - 1, v), F + 1, g.z(a1 - 1, v), sv.facing());
    }

    /** Once everything stands: each collector's 3 x 3 x 3 cleared of plants, and its secret room cut. */
    private void shadowCollectors() {
        for (ShadowCollector c : SHADOW_COLLECTORS) {
            add(c.x() - 1, c.floor() + 1, c.z() - 1, c.x() + 1, c.floor() + 3, c.z() + 1, (x, y, z) -> Mat.AIR);
            if (c.door() != 0) secretGate(c);
        }
        // the vaults' doorways, gate to room, kept clear of the plants grown over everything
        for (ShadowVault v : SHADOW_VAULTS) {
            Frame g = new Frame(v.x(), v.z(), v.facing().opposite());
            for (int u = 2; u <= 3 + v.wall(); u++) for (int w = -1; w <= 1; w++) for (int h = 1; h <= 5; h++)
                if (h < 5 || w == 0) force(g.x(u, w), v.floor() + h, g.z(u, w), Mat.AIR);
        }
        // and the plants grown into the doors' cells before the doors were hung
        java.util.Set<Long> doorCells = new java.util.HashSet<>();
        for (Mech m : mechs) if (m.kind() == MechKind.SUNDIAL_DOOR && m.data() != null && m.data().startsWith("vault:"))
            doorCells.add(posKey(m.x(), m.y(), m.z()));
        for (List<int[]> list : overlay.values()) list.removeIf(e -> {
            boolean gone = doorCells.contains(posKey(e[0], e[1], e[2]));
            if (gone) overlayAt.remove(posKey(e[0], e[1], e[2]));
            return gone;
        });
        for (ShadowVault v : SHADOW_VAULTS) shadowVaultDecor(v);
    }

    /**
     * SR2's dressing round its big Shadow doors (zoneLabyrinthHub, Terrarium_JungleGlacier, Dreamland_B: labyPillar on
     * stacked labyPillar_Base tiers either side, labyHangingChain with labyHanging rings, ruinBlockPile rubble and
     * decoFieldsVines): a free-standing pillar each side of the gate on a stepped base under a capital and a lamp, a
     * lantern on a chain from a corbel either side of the doorway, a heap of fallen stones past each pillar and vines
     * down the vault's sides and the gate's pilasters. Laid last, and only into air over a floor, so the hall it stands
     * in keeps everything it already has.
     */
    private void shadowVaultDecor(ShadowVault sv) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.at(sv.x(), sv.z()));
        int F = sv.floor(), a0 = 3 + sv.wall(), a1 = a0 + 10;
        Frame g = new Frame(sv.x(), sv.z(), sv.facing().opposite());
        Dir in = g.alongU(1);
        for (int s : new int[]{-1, 1}) {
            Dir toMid = g.alongV(-s), outV = g.alongV(s);
            // the pillar at (-1, 6s) on its floor, its base and capital stairs leaning on it wherever there is floor
            // (over the void, as on the Terrarium's rim: the shaft goes on down into a short keel, as the vault's)
            boolean onFloor = vaultFloorAt(g, -1, 6 * s, F);
            if ((onFloor || vaultClearAt(g, -1, 6 * s, F - 3, F)) && vaultClearAt(g, -1, 6 * s, F + 1, F + 9)) {
                for (int h = 1; h <= 8; h++) vaultPut(g, -1, 6 * s, F + h, h == 1 ? p.wallBack() : h == 8 ? p.band() : p.trim());
                if (!onFloor) {
                    vaultPut(g, -1, 6 * s, F, p.wallBack());
                    vaultPut(g, -1, 6 * s, F - 1, p.band());
                    vaultPut(g, -1, 6 * s, F - 2, p.trim());
                    vaultPut(g, -1, 6 * s, F - 3, stair(false, in, true));
                }
                vaultPut(g, -1, 6 * s, F + 9, Mat.LANTERN);
                int[][] ring = {{-2, 6 * s}, {-1, 7 * s}, {-1, 5 * s}};
                Dir[] lean = {in, toMid, outV};
                for (int i = 0; i < ring.length; i++) {
                    int u = ring[i][0], v = ring[i][1];
                    if (vaultFloorAt(g, u, v, F) && vaultClearAt(g, u, v, F + 1, F + 1)) vaultPut(g, u, v, F + 1, stair(false, lean[i], false));
                    if (vaultClearAt(g, u, v, F + 7, F + 7)) vaultPut(g, u, v, F + 7, stair(false, lean[i], true));
                }
            }
            // SR2's round barred windows (laby_grateLava01) in the wall past the pillars: a ring of trim with upright
            // bars in it, centred 10 out and 4 up, set on the face of the wall it stands against, only where all of it
            // has that wall behind it and air in front
            boolean grate = true;
            for (int v = 6; v <= 14 && grate; v++) for (int h = 1; h <= 8 && grate; h++) {
                double r = Math.hypot(v - 10, h - 4.5);
                if (r >= 3.6) continue;
                grate = solidAt(sample(g.x(1, v * s), F + h, g.z(1, v * s))) && vaultClearAt(g, 0, v * s, F + h, F + h);
            }
            if (grate) for (int v = 6; v <= 14; v++) for (int h = 1; h <= 8; h++) {
                double r = Math.hypot(v - 10, h - 4.5);
                if (r < 2.5) vaultPut(g, 0, v * s, F + h, g.dx != 0 ? Mat.BARS_Z : Mat.BARS_X);
                else if (r < 3.6) vaultPut(g, 0, v * s, F + h, h == 8 && v == 10 ? p.band() : p.trim());
            }
            // a lantern on two links of chain under a corbel off the cornice, over the gate's plinth stair
            if (vaultClearAt(g, -1, 3 * s, F + 6, F + 9)) {
                vaultPut(g, -1, 3 * s, F + 9, stair(false, in, true));
                vaultPut(g, -1, 3 * s, F + 8, Mat.CHAIN);
                vaultPut(g, -1, 3 * s, F + 7, Mat.CHAIN);
                vaultPut(g, -1, 3 * s, F + 6, Mat.LANTERN_HANG);
            }
            // fallen stones past the pillar: a block with a stair on it, a stair at its foot and one beside it
            if (vaultFloorAt(g, -1, 9 * s, F) && vaultClearAt(g, -1, 9 * s, F + 1, F + 2)) {
                vaultPut(g, -1, 9 * s, F + 1, p.wallBack());
                vaultPut(g, -1, 9 * s, F + 2, stair(false, outV, false));
                if (vaultFloorAt(g, -2, 9 * s, F) && vaultClearAt(g, -2, 9 * s, F + 1, F + 1)) vaultPut(g, -2, 9 * s, F + 1, stair(false, in, false));
                if (vaultFloorAt(g, -1, 10 * s, F) && vaultClearAt(g, -1, 10 * s, F + 1, F + 1)) vaultPut(g, -1, 10 * s, F + 1, stair(false, toMid, false));
            }
            // vines: down the gate's pilaster faces and the vault's sides between its pilasters, lengths by a hash
            int len = 2 + Math.floorMod(sv.x() * 7 + s * 3, 3);
            for (int h = 8; h > 8 - len; h--) if (vaultClearAt(g, -1, 4 * s, F + h, F + h)) vaultPut(g, -1, 4 * s, F + h, vine(in));
            for (int u = a0 + 1; u < a1; u++) {
                if (Math.floorMod(u - a0, 4) == 0) continue;
                int n = Math.floorMod(u * 31 + s * 17 + sv.z(), 5);
                for (int h = 7; h > 7 - n; h--) if (vaultClearAt(g, u, 6 * s, F + h, F + h)) vaultPut(g, u, 6 * s, F + h, vine(toMid));
            }
        }
    }

    /** Air, or a plant the dressing may take the place of (not water). */
    private boolean vaultClearAt(Frame g, int u, int v, int y0, int y1) {
        for (int y = y0; y <= y1; y++) {
            Mat m = sample(g.x(u, v), y, g.z(u, v));
            if (m != null && (!m.passable() || m == Mat.WATER || m == Mat.FALL_WATER || m == Mat.CLOUD)) return false;
        }
        return true;
    }

    private boolean vaultFloorAt(Frame g, int u, int v, int F) {
        return solidAt(sample(g.x(u, v), F, g.z(u, v)));
    }

    /** Forced, so it also takes the place of a plant the vegetation grew there. */
    private void vaultPut(Frame g, int u, int v, int y, Mat m) {
        force(g.x(u, v), y, g.z(u, v), m);
    }

    /**
     * A collector's secret gate: a 3 x 3 plort door (opened by the collector's flag) in the wall it backs onto, its
     * middle 4 along the wall, and behind it a room 5 wide, 5 deep and 4 high cut into the rock, a lamp in its ceiling
     * and a treasure pod at its far wall facing the door.
     */
    private void secretGate(ShadowCollector c) {
        int fx = c.facing().dx, fz = c.facing().dz, lx = c.doorLateral().dx, lz = c.doorLateral().dz, F = c.floor();
        ZonePalette p = ZonePalette.of(LabyrinthZone.at(c.x(), c.z()));
        // (lateral, row) -> world: row 0 the collector's middle, -2 the wall's face, more negative into the rock
        java.util.function.BiFunction<Integer, Integer, int[]> at = (lat, row) -> new int[]{c.x() + lat * lx + row * fx, c.z() + lat * lz + row * fz};
        int[] d0 = at.apply(3, -2), d1 = at.apply(5, -2), r0 = at.apply(2, -3), r1 = at.apply(6, -7);
        add(d0[0], F + 1, d0[1], d1[0], F + 3, d1[1], (x, y, z) -> Mat.AIR);
        add(r0[0], F + 1, r0[1], r1[0], F + 4, r1[1], (x, y, z) -> Mat.AIR);
        int[] lamp = at.apply(4, -5);
        block(lamp[0], F + 5, lamp[1], p.light());
    }

    /** A secret gate's plort door and its room's treasure pod (shadowCollectorMechs). */
    private void secretGateMechs(ShadowCollector c) {
        int fx = c.facing().dx, fz = c.facing().dz, lx = c.doorLateral().dx, lz = c.doorLateral().dz, F = c.floor();
        mechs.add(new Mech(c.x() + 4 * lx - 2 * fx, F + 1, c.z() + 4 * lz - 2 * fz, MechKind.PLORT_DOOR, c.doorLateral(), c.id(), 0, null));
        pod(c.x() + 4 * lx - 7 * fx, F + 1, c.z() + 4 * lz - 7 * fz, c.facing());
    }


    // ------------------------------------------------------------------ the plan

    private LabyrinthLayout() {
        cloudSea();
        core();
        sky();
        skyLandmarks();
        lava();
        water();
        dream();
        terrarium();
        placeWarps();
        // skyLayers() (P0's discs, giant arches and ruin walls) retired 2026-12-21: SR2's own Hub layers stand there now
        // skyHopChain(), skyFragments(), skyWall() and skyWheelWindow() retired 2026-12-21 (user: 舊的天空
        // 模組全拆，照 SR2 重排): SR2's Hub (sr2Area) is the Sky now
        // skyHopChain();   // L6 routes: the jetpack deck chain off bridge 4 (before the wall, so its pillars keep clear)
        strandCourt();   // L6: the Strand court west of the Waterworks arrival cave (video ALl5YeG1MZw 2026-2160)
        shadowCollectorMechs();   // before the dressing, which keeps its decor clear of every mechanism
        dress();
        vegetation();
        mossGarden();   // every zone's moss patches but the Sky's (#103)
        sr2Show();   // the SR2 area models, clear of everything above
        finishZones();
        shadowCollectors();
        gapAnchors();
        resolveAnchors();
    }

    // ------------------------------------------------------------------ cloud sea

    /** Round 9 (L6): the highest the cloud sea's puffy mounds reach, and its thin upper banks' band. */
    public static final int CLOUD_MOUND_MAX = 35, CLOUD_BANK_MIN = 39, CLOUD_BANK_MAX = 45;

    private void cloudSea() {
        add(-4096, CLOUD_MIN, -4096, 4096, CLOUD_BANK_MAX, 4096, (x, y, z) -> {
            double n = noise2(x / 15.0, z / 15.0, 1) * 0.65 + noise2(x / 5.0, z / 5.0, 2) * 0.35;
            if (y <= CLOUD_MAX) {
                if (n < 0.2) return null;
                int top = n > 0.74 ? CLOUD_MAX : n > 0.56 ? CLOUD_Y + 1 : CLOUD_Y;
                int bottom = n > 0.7 ? CLOUD_MIN : n > 0.5 ? CLOUD_Y - 1 : CLOUD_Y;
                return y >= bottom && y <= top ? Mat.CLOUD : null;
            }
            // round 9 (user: 雲朵...讓她顏色會可以疊加深度): puffy mounds 1-5 over the sea where it is thick, round domes
            // from two scales of noise, so the sea is never one flat plane
            if (y <= CLOUD_MOUND_MAX) {
                if (n < 0.5) return null;
                double m = noise2(x / 17.0, z / 17.0, 5) * 0.62 + noise2(x / 6.0, z / 6.0, 6) * 0.38;
                int h = (int) Math.floor((m - 0.5) * 24 + (n - 0.5) * 6);
                return y - CLOUD_MAX <= Math.min(h, CLOUD_MOUND_MAX - CLOUD_MAX) ? Mat.CLOUD : null;
            }
            // and a second layer: banks drifting a few blocks higher (user: round them), one block thin at their edges
            // and domed up to five high in their middles (a circle's profile), small puffs bulging out of each dome so
            // no top is a flat shelf
            if (y < CLOUD_BANK_MIN) return null;
            double b = noise2(x / 24.0 + 40, z / 24.0, 7) * 0.7 + noise2(x / 8.0, z / 8.0 + 40, 8) * 0.3;
            if (b < 0.62) return null;
            double t = Math.min(1.0, (b - 0.62) / 0.3);
            double dome = 1 - (1 - t) * (1 - t);
            double puff = (noise2(x / 5.0, z / 5.0, 9) - 0.5) * 3.4 * Math.sqrt(t) + (noise2(x / 2.5, z / 2.5, 10) - 0.5) * 1.4 * t;
            int top = Math.min(CLOUD_BANK_MAX, 40 + (int) Math.floor(dome * 4.6 + puff));
            int bottom = t > 0.45 ? CLOUD_BANK_MIN : CLOUD_BANK_MIN + 1;
            return y >= bottom && y <= top ? Mat.CLOUD : null;
        });
    }

    // ------------------------------------------------------------------ Prisma Core (unchanged hall, new place)

    
    private void core() {
        int R = CORE_R;
        add(CX - 38, 20, CZ - 38, CX + 38, CORE_WALL_TOP + 20, CZ + 38, (x, y, z) -> {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (r > 36.5) return null;
            double a = angle(dx, dz);
            double niche = nearestSlot(a, 0, 72), door = nearestSlot(a, 36, 72), pil = nearestSlot(a, 18, 36);
            double tN = lateral(r, a, niche), tD = lateral(r, a, door), tP = lateral(r, a, pil);
            boolean frontN = Math.abs(angDiff(a, niche)) < 90, frontD = Math.abs(angDiff(a, door)) < 90;
            if (y < CORE_FLOOR) {
                // inverted bowl foundation with ribs, a bronze band and a glowing keel spike
                if (r < 3.2 && y < 33 && r <= (y - 21) / 12.0 * 3.2) return y < 24 ? Mat.LIGHT : Mat.PALE;
                if (r > 35.5) return null;
                double yb = CORE_FLOOR - 1 - 0.75 * Math.sqrt(Math.max(0, 36 * 36 - r * r));
                if (y < yb) return null;
                if (y - yb < 1.6) {
                    if (lateral(r, a, nearestSlot(a, 0, 30)) < 0.8) return Mat.PALE;
                    if (y == 46 || y == 47) return Mat.BRICK;
                    return Mat.PALE;
                }
                return Mat.PALE;
            }
            if (y == CORE_FLOOR) {
                if (r > 35.5) return null;
                if (r > 27.5) {                    // terrace
                    if (r >= 34.5) return Mat.PALE;
                    return lateral(r, a, nearestSlot(a, 0, 15)) < 0.5 ? Mat.PALE : Mat.PALE;
                }
                if (r >= 23 && tD <= 3.5 && frontD) return Mat.BRICK;   // door thresholds
                if (r < 1.5) return Mat.BRICK;
                if (r >= 11 && r < 12.2) return Mat.BRICK;
                if (r >= 5.6 && r < 6.6) return Mat.PALE;
                if (r < 11 && tN < 0.6 && frontN) return Mat.PALE;
                if (r >= 12.2 && r < 24 && lateral(r, a, nearestSlot(a, 0, 36)) < 0.6) return Mat.PALE;
                if (r >= 18 && r < 18.9) return Mat.PALE;
                return Mat.PALE;
            }
            int h = y - CORE_FLOOR;
            // terrace parapet and lamp posts
            if (r >= 34.5 && r < 35.5 && h <= 5) {
                boolean gap = Math.abs(dz) <= 4.5 || Math.abs(dx) <= 4.5;
                if (gap) return null;
                boolean post = lateral(r, a, nearestSlot(a, 22.5, 45)) < 0.6;
                if (post) return h <= 3 ? Mat.BRICK : h == 4 ? Mat.LANTERN : null;
                return h == 1 ? Mat.PALE : h == 2 ? Mat.PSLAB : null;
            }
            // exterior buttresses at the pilaster angles, tapering upward
            if (r >= 27.0 && tP <= 1.0 && y <= 90) {
                double depth = 3.2 - (y - 60) / 14.0;
                if (r < 27.0 + depth) return y == 90 || y == 61 ? Mat.BRICK : Mat.PALE;
            }
            if (y <= CORE_WALL_TOP) {
                // inside: pilasters and niche/door frames stand proud of the wall
                if (r >= 22.8 && r < 24.5 && tP <= 1.0) {
                    if (y == 91) return Mat.LIGHT;
                    return y >= 92 ? Mat.BRICK : Mat.PALE;
                }
                if (r >= 23.0 && r < 24.5 && frontN && tN <= 4.4) {
                    if (tN > 3.0 && y <= 65) return y == 65 ? Mat.BRICK : Mat.PALE;
                    double in = 65 + Math.sqrt(Math.max(0, 9 - tN * tN)) * 1.4, out = 65 + Math.sqrt(Math.max(0, 19.4 - tN * tN)) * 1.4;
                    if (y >= in && y <= out && y > 65) return tN < 0.6 && y >= out - 1 ? Mat.BRICK : Mat.PALE;
                }
                if (((r >= 23.0 && r < 24.5) || (r >= 27.0 && r < 28.5)) && frontD && tD <= 4.6) {
                    if (tD > 3.5 && y <= 66) return y == 66 ? Mat.BRICK : Mat.BRICK;
                    double in = 66 + Math.sqrt(Math.max(0, 12.25 - tD * tD)) * 1.3, out = 66 + Math.sqrt(Math.max(0, 21.2 - tD * tD)) * 1.3;
                    if (y >= in && y <= out && y > 66) return tD < 0.6 && y >= out - 1 ? Mat.BRICK : Mat.BRICK;
                }
                if (r < 24) return null;
                if (r >= 27.5) return null;
                // openings
                if (frontD && tD <= 3.5 && y <= 66 + Math.sqrt(Math.max(0, 12.25 - tD * tD)) * 1.3) return Mat.AIR;
                if (frontN && tN <= 3.0 && r < 26.0 && y <= 65 + Math.sqrt(Math.max(0, 9 - tN * tN)) * 1.4) return Mat.AIR;
                if (frontN && tN <= 1.5 && y >= 62 && y <= 66) {
                    int k = (int) Math.round(niche / 72) % 5;
                    if (r < 26.9) return switch (NICHE_COLORS[k]) {
                        case "violet" -> Mat.GLASS_PURPLE;
                        case "blue" -> Mat.GLASS_BLUE;
                        case "red" -> Mat.GLASS_RED;
                        case "gold" -> Mat.GLASS_YELLOW;
                        default -> Mat.GLASS_LIME;
                    };
                    return Mat.LIGHT;
                }
                // round windows above every door and niche
                double slot = nearestSlot(a, 0, 36);
                double tW = lateral(r, a, slot), dW = Math.sqrt(tW * tW + (y - 82) * (y - 82));
                if (Math.abs(angDiff(a, slot)) < 90 && dW < 2.6) return Mat.AIR;
                if (Math.abs(angDiff(a, slot)) < 90 && dW < 3.6) return Mat.BRICK;
                if (r < 25) return y == 60 ? Mat.PALE : (y == 72 || y == 88) ? Mat.BRICK : Mat.PALE;
                if (r < 26.5) return Mat.PALE;
                if (y <= 61) return Mat.PALE;
                if (y == 78) return Mat.BRICK;
                if (y == CORE_WALL_TOP) return Mat.BRICK;
                return Mat.PALE;
            }
            // dome
            if (r >= 27.5) return null;
            double hin = r < R ? CORE_WALL_TOP + CORE_DOME * Math.sqrt(1 - (r / R) * (r / R)) : CORE_WALL_TOP;
            double hout = CORE_WALL_TOP + (CORE_DOME + 3) * Math.sqrt(Math.max(0, 1 - (r / 27.5) * (r / 27.5)));
            boolean rib = lateral(r, a, nearestSlot(a, 0, 36)) < 0.9;
            if (y < hin) {
                if (rib && y >= hin - 1.2 && r > 3.5) return Mat.PALE;
                // chandelier: chain, a bronze ring with four lanterns, a light at the hub
                if (dx == 0 && dz == 0 && y >= 92) return y == 92 ? Mat.LIGHT : Mat.CHAIN;
                return null;
            }
            if (y < hout) {
                if (r < 3.5) return Mat.LIGHT;
                if (rib) return Mat.PALE;
                return y >= hout - 1.2 ? Mat.PALE : Mat.PALE;
            }
            return null;
        });
        // layered terrain (SR2 footage review P0) without touching the arena floor (conduits, niches, console): a ring
        // gallery 14 up carried by a dense colonnade, kept off the door and niche lines; a band of blue glass clerestory
        // between the pilasters under the windows
        add(CX - 28, CORE_FLOOR + 1, CZ - 28, CX + 28, 78, CZ + 28, (x, y, z) -> {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (r < 20.4 || r > 27.5) return null;
            double a = angle(dx, dz);
            double tS = lateral(r, a, nearestSlot(a, 0, 36)), tP = lateral(r, a, nearestSlot(a, 18, 36));
            int h = y - CORE_FLOOR;
            if (r < 24) {
                if (h == 14) return r < 21.3 ? Mat.BRICK : Mat.PALE;
                if (h == 15 && r < 21.3) return Mat.PSLAB;
                if (h < 14 && r < 21.6 && tS > 4.5 && lateral(r, a, nearestSlot(a, 5, 10)) < 0.7)
                    return h == 1 || h == 13 ? Mat.BRICK : Mat.PALE;
                return null;
            }
            if (y >= 74 && y <= 77 && tP > 1.6 && tS > 4.8 && r < 27.5) return r < 25 || r >= 26.5 ? Mat.GLASS_BLUE : Mat.GLASS;
            return null;
        });
        // chandelier ring (separate so it can sit below the dome's y window)
        add(CX - 5, 88, CZ - 5, CX + 5, 91, CZ + 5, (x, y, z) -> {
            int dx = x - CX, dz = z - CZ, m = Math.max(Math.abs(dx), Math.abs(dz));
            if (y == 91) {
                if (m == 4) return Mat.BRICK;
                if (m < 4 && (dx == 0 || dz == 0)) return Mat.BRICK;
                return null;
            }
            if (y == 90 && Math.abs(dx) == 4 && Math.abs(dz) == 4) return Mat.LANTERN_HANG;
            if (y == 90 && m == 4 && (dx == 0 || dz == 0)) return Mat.CHAIN;
            if (y == 89 && m == 4 && (dx == 0 || dz == 0)) return Mat.LANTERN_HANG;
            return null;
        });
        // niches: pedestal, Harmonizer, conduit line to the arena
        for (int k = 0; k < 5; k++) {
            double t = Math.toRadians(NICHE_ANGLES[k]);
            int px = (int) Math.round(CX + 24.6 * Math.cos(t)), pz = (int) Math.round(CZ + 24.6 * Math.sin(t));
            block(px, CORE_FLOOR + 1, pz, Mat.PALE);
            mech(px, CORE_FLOOR + 2, pz, MechKind.HARMONIZER, Dir.NORTH, NICHE_COLORS[k]);
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (double r = 13; r <= 23.5; r += 0.25) {
                int qx = (int) Math.round(CX + r * Math.cos(t)), qz = (int) Math.round(CZ + r * Math.sin(t));
                if (seen.add(((long) qx << 32) ^ (qz & 0xffffffffL))) mech(qx, CORE_FLOOR, qz, MechKind.CONDUIT, Dir.NORTH, NICHE_COLORS[k]);
            }
        }
        // the console stands on a little dais at the north edge of the arena, outside the tarr spawn square
        block(CX, CORE_FLOOR + 1, CZ - 14, Mat.PALE);
        block(CX - 1, CORE_FLOOR + 1, CZ - 14, stair(true, Dir.EAST, false));
        block(CX + 1, CORE_FLOOR + 1, CZ - 14, stair(true, Dir.WEST, false));
        mech(CX, CORE_FLOOR + 2, CZ - 14, MechKind.CONSOLE, Dir.SOUTH, "");
        // Gigi hovers beside the console dais (west side, clear of conduits and the tarr spawn square)
        mech(CX - 3, CORE_FLOOR + 1, CZ - 14, MechKind.GIGI, Dir.SOUTH, "");
    }


    // ------------------------------------------------------------------ floor runs (corridors and bridges that climb)

    /** Height gained {@code t} blocks into a climb of {@code n}: 6 flat, then flights of 4 steps with 4 flat between. */
    static int climb(int t, int n) {
        if (n <= 0) return 0;
        int s = t - 6;
        if (s < 0) return 0;
        int k = s / 8, j = s % 8;
        if (4 * k >= n) return n;
        return j < 4 ? Math.min(n, 4 * k + j + 1) : Math.min(n, 4 * k + 4);
    }

    static boolean climbStair(int t, int n) {
        if (n <= 0) return false;
        int s = t - 6;
        if (s < 0) return false;
        int k = s / 8, j = s % 8;
        return j < 4 && 4 * k + j + 1 <= n;
    }

    /** Floor block height at {@code u} of a run from {@code f0} (u = 0) to {@code f1} (u = len). */
    public static int runFloor(int u, int len, int f0, int f1) {
        if (f1 >= f0) return f0 + climb(u, f1 - f0);
        return f1 + climb(len - u, f0 - f1);
    }

    static boolean runStair(int u, int len, int f0, int f1) {
        if (f1 >= f0) return climbStair(u, f1 - f0);
        return climbStair(len - u, f0 - f1);
    }

    /** Shortest run that fits a climb from f0 to f1 with flat ends. */
    public static int runMinLen(int f0, int f1) {
        int n = Math.abs(f1 - f0);
        return n == 0 ? 0 : 12 + 8 * ((n + 3) / 4);
    }

    private static boolean flatAt(int u, int len, int f0, int f1) {
        int h = runFloor(u, len, f0, f1);
        return runFloor(u - 1, len, f0, f1) == h && runFloor(u + 1, len, f0, f1) == h;
    }

    static boolean galleryOpening(int v, int h) {
        int av = Math.abs(v);
        if (av <= 4 && h >= 1 && h <= 10) return true;
        return h > 10 && Math.sqrt(v * v + (h - 10) * (h - 10)) < 4.5;
    }

    // ------------------------------------------------------------------ module: corridor

    /**
     * Vaulted corridor (9 wide, 14 high, pilasters every 6, round windows, a barrel vault) from {@code u = 0} to
     * {@code len} along the frame, its floor climbing from {@code f0} to {@code f1} in stair flights. Its walking
     * space is carved (air), so it cuts its own way through hall walls it overlaps.
     */
    private void corridor(String name, LabyrinthZone zn, Frame f, int len, int f0, int f1, boolean facadeStart, boolean facadeEnd) {
        if (len < runMinLen(f0, f1)) throw new IllegalStateException(name + " too short for its climb");
        ZonePalette p = ZonePalette.of(zn);
        ZonePalette.Flora fl = ZonePalette.flora(zn);
        Dir up = f.alongU(f1 >= f0 ? 1 : -1);
        int lo = Math.min(f0, f1), hi = Math.max(f0, f1);
        module(name, zn, "corridor", f, 0, len, -7, 7, lo - 5, hi + 17);
        local(f, 0, len, -8, 8, lo - 5, hi + 17, (u, v, y) -> {
            int H = runFloor(u, len, f0, f1);
            boolean st = runStair(u, len, f0, f1);
            int h = y - H, av = Math.abs(v), sv = v >= 0 ? 1 : -1;
            // a facade where the corridor meets a bridge
            if (((facadeStart && u <= 1) || (facadeEnd && u >= len - 1)) && h >= 0 && av <= 7 && h <= 16) {
                int face = u <= 1 ? 0 : len;
                if (galleryOpening(v, h)) {
                    double d = Math.sqrt(v * v + Math.max(0, h - 10) * Math.max(0, h - 10));
                    if (u == face && h > 0 && ((av == 4 && h <= 10) || (h > 10 && d >= 3.6))) return Mat.BRICK;
                } else {
                    if (h == 16 || av == 7) return p.wallBack();
                    if (v == 0 && h == 15) return p.band();
                    return p.trim();
                }
            }
            if (h < 0) {
                if (h < -5) return null;
                int reach = 6 + Math.min(0, h + 2);
                return av <= reach ? p.wallBack() : null;
            }
            if (h == 0) {
                if (av >= 5) return av <= 6 ? p.wallBack() : null;
                if (st) return stair(av == 4, up, false);
                boolean flat = flatAt(u, len, f0, f1);
                if (zn == LabyrinthZone.WATER && av == 3 && flat && u > 1 && u < len - 1) return p.liquid();
                if (av == 4) return p.trim();
                if (Math.floorMod(u, 6) == 0) return p.inlay();
                if (av <= 1 && Math.floorMod(u, 6) == 3) return p.trim();
                if (hash(u, 3, v + 31 * zn.ordinal()) < 0.18) return p.floorAlt();
                return p.floor();
            }
            if (av > 6) {
                if (av == 7 && h >= 1 && h <= 10 && Math.floorMod(u, 6) == 0) return h == 10 ? p.band() : p.trim();
                if (av == 7 && h == 11) return stair(true, f.alongV(-sv), true);
                return null;
            }
            boolean pilaster = Math.floorMod(u, 6) == 0;
            if (h <= 10) {
                if (av >= 5) {
                    int wo = Math.floorMod(u, 6) - 3;
                    double dw = Math.sqrt(wo * wo + (h - 6) * (h - 6));
                    if (dw < 1.6) return av == 5 ? Mat.AIR : p.trim();   // a blind round niche: no sky colour through the wall
                    if (dw < 2.3 && av == 5) return Mat.BRICK;
                    if (av == 5) return h == 1 ? p.trim() : h == 6 ? p.band() : p.wall();
                    return p.wallBack();
                }
                if (av == 4) {
                    if (pilaster) return h == 10 ? p.band() : (h == 8 && Math.floorMod(u, 12) == 0) ? p.light() : p.trim();
                    // ruinPlanter troughs in every other pilaster bay (12 apart, sides alternating) with the zone's plant;
                    // indoor-vine zones hang a short vine curtain in the corner of the bays between
                    int bay = Math.floorDiv(u, 6), bu = Math.floorMod(u, 6);
                    if (fl.soil() != null && bay >= 1 && bay * 6 + 6 <= len - 3
                            && flatAt(bay * 6 + 1, len, f0, f1) && flatAt(bay * 6 + 5, len, f0, f1)) {
                        int side = Math.floorMod(bay / 2, 2) == 0 ? 1 : -1;
                        if (bay % 2 == 0 && sv == side && bu >= 2 && bu <= 4) {
                            if (h == 1) return bu == 3 ? fl.soil() : p.trim();
                            if (h == 2 && bu == 3) return fl.potted();
                        }
                        if (fl.innerVines() && bay % 2 == 1 && sv == -side && bu == 1
                                && hash(bay, 21, len) < 0.5 && h <= 9 && h > 9 - (2 + (int) (hash(bay, 22, bu) * 3)))
                            return vine(f.alongV(sv));
                    }
                    if (h == 1 && !st && flatAt(u, len, f0, f1)) return stair(true, f.alongV(sv), false);
                    if (h == 10) return stair(true, f.alongV(sv), true);
                    return Mat.AIR;
                }
                if (av == 3 && h == 1 && flatAt(u, len, f0, f1) && !st) {
                    double r = hash(u, 7, v);
                    if (zn == LabyrinthZone.DREAM) return r < 0.45 ? Mat.PETALS : Mat.AIR;
                    if (zn == LabyrinthZone.TERRARIUM) return r < 0.7 ? Mat.MOSS_CARPET : r < 0.85 ? Mat.FERN : Mat.AIR;
                }
                return Mat.AIR;
            }
            double vd = Math.sqrt(v * v + (h - 10) * (h - 10));
            if (vd < 4.5) {
                if (pilaster && vd >= 3.6) return p.trim();
                if (zn == LabyrinthZone.TERRARIUM && vd >= 3.8 && hash(u, h, v) < 0.35) return Mat.LEAVES;
                if (Math.floorMod(u, 12) == 6 && v == 0 && h == 13) return Mat.LANTERN_HANG;
                return Mat.AIR;
            }
            if (vd < 6.6) return vd >= 5.6 ? p.wallBack() : p.wall();
            return null;
        });
        anchor(name, f.x(len / 2, 2), runFloor(len / 2, len, f0, f1), f.z(len / 2, 2), 6);
    }

    // ------------------------------------------------------------------ module: open bridge

    /**
     * Open sky bridge (deck 7 wide, a slab parapet, lamp posts, inverted arches and hanging piers underneath) from
     * {@code u = 0} to {@code len}, its deck climbing from {@code f0} to {@code f1}. Arch-kit temple gates are put over
     * its level stretches every 32 blocks except inside {@code noGate} ({u0, u1} pairs).
     */
    private void bridge(String name, LabyrinthZone zn, Frame f, int len, int f0, int f1, int... noGate) {
        if (len < runMinLen(f0, f1)) throw new IllegalStateException(name + " too short for its climb");
        ZonePalette p = ZonePalette.of(zn);
        Dir up = f.alongU(f1 >= f0 ? 1 : -1);
        int lo = Math.min(f0, f1), hi = Math.max(f0, f1);
        module(name, zn, "bridge", f, 0, len, -4, 4, lo - 15, hi + 4);
        if (zn == LabyrinthZone.SKY) skyRuns.add(new SkyRun(name, f, len, f0, f1));
        boolean[] levelSpan = new boolean[len + 1];
        for (int u = 0; u <= len; u++) {
            int u0 = u - Math.floorMod(u, 24), href = runFloor(Math.max(0, u0), len, f0, f1);
            boolean ok = u0 >= 0 && u0 + 24 <= len;   // whole spans only: a part-span at an end would be cut by the next module
            for (int k = Math.max(0, u0); k <= Math.min(len, u0 + 24) && ok; k++)
                if (runStair(k, len, f0, f1) || runFloor(k, len, f0, f1) != href) ok = false;
            levelSpan[u] = ok;
        }
        local(f, 0, len, -7, 7, lo - 16, hi + 5, (u, v, y) -> {
            int av = Math.abs(v), H = runFloor(u, len, f0, f1);
            boolean st = runStair(u, len, f0, f1);
            boolean nearStair = st || runStair(u - 1, len, f0, f1) || runStair(u + 1, len, f0, f1) || runStair(u + 2, len, f0, f1);
            if (av <= 3) {
                if (y == H) {
                    if (st) return zn == LabyrinthZone.SKY ? paveStair(up) : stair(false, up, false);
                    if (v == 0) return p.inlay();
                    return Math.floorMod(u, 8) == 0 ? p.inlay() : p.floor();
                }
                if (y == H - 1) return Mat.BRICK;
                if (y == H - 2) return p.wallBack();
                // #93 round 8: the Terrarium's bridges are overgrown along both edges, moss and leafy bushes
                if (zn == LabyrinthZone.TERRARIUM && av >= 2 && y == H + 1 && !st && u > 1 && u < len - 1) {
                    double g = hash(u, 51, v);
                    if (av == 3 && g < 0.18) return hash(u, 52, v) < 0.3 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                    // moss creeping in from the edges, thick at the rim and patchy a row in
                    if (g < (av == 3 ? 0.75 : 0.25 + 0.5 * noise2(u / 3.0, v, 53))) return Mat.MOSS_CARPET;
                }
                if (y > H && y <= H + 4) return Mat.AIR;
            }
            if (av == 4) {
                if (y == H - 1 || y == H - 2) return Mat.BRICK;
                if (y == H) return st ? stair(true, up, false) : p.trim();
                boolean lamp = Math.floorMod(u, 16) == 8 && !nearStair && u > 2 && u < len - 2;
                if (lamp && y > H && y <= H + 3) return Mat.BRICK;
                if (lamp && y == H + 4) return Mat.LANTERN;
                if (y == H + 1 && !st && u > 1 && u < len - 1) return Mat.PSLAB;
                // round 10: the Sky's big stairs (the bridges' climbs) get a pierced balustrade at each edge; its posts
                // 3 high so each arch's stair still meets its post a step up or down, and a post wherever the one an
                // arch would lean on is not on the climb
                if (st && zn == LabyrinthZone.SKY && y > H && y <= H + 3) {
                    int k = Math.floorMod(u, 3), lean = k == 1 ? u - 1 : u + 1;
                    if (k == 0 || lean < 1 || lean > len - 1 || !runStair(lean, len, f0, f1)) return Mat.PALE;
                    return y - H == 3 ? null : balustrade(u, y - H, f.alongU(1));
                }
            }
            // inverted arches hanging under the deck, with piers like stalactites at the joints
            if (av <= 2 && y < H - 2) {
                int q = Math.floorMod(u, 24) - 12;
                if (Math.abs(q) == 12) {
                    double plen = 12, k = H - 3 - y;
                    double allowed = 2.2 * (1 - k / plen);
                    if (k <= plen && av <= allowed) return k > plen - 1.5 ? p.light() : av == 0 ? p.wallBack() : p.wall();
                }
                // arches only under level spans: over a climb each column's arc would sit at its own height and fall apart
                if (u < 0 || u > len || !levelSpan[u]) return null;
                double arcY = H - 3 - Math.sqrt(Math.max(0, 144 - q * q)) * 0.85;
                if (y >= arcY - 0.5 && y < arcY + 1.4) return av == 2 ? p.trim() : p.wallBack();
                if (q == 0 && v == 0 && y >= arcY - 1.5 && y < arcY - 0.5) return Mat.LANTERN_HANG;
            }
            return null;
        });
        // temple gates over the level stretches
        for (int u = 16; u + 14 < len; u += 32) {
            boolean ok = true;
            for (int k = -3; k <= 7 && ok; k++) if (runStair(u + k, len, f0, f1) || runFloor(u + k, len, f0, f1) != runFloor(u, len, f0, f1)) ok = false;
            for (int i = 0; i + 1 < noGate.length && ok; i += 2) if (u + 7 >= noGate[i] && u - 3 <= noGate[i + 1]) ok = false;
            if (ok) bridgeGates.add(new BridgeGate(f.x(u, 0), runFloor(u, len, f0, f1) + 1, f.z(u, 0), f.alongU(-1), 400L + name.hashCode() * 37L + u));
        }
    }

    // ------------------------------------------------------------------ module: hall

    /** The low corner of the world box over frame cells du in {@code du}, v in v0..v1, y in y0..y1. */
    private static int[] framedBox(Frame f, int[] du, int v0, int v1, int y0, int y1) {
        int x = Integer.MAX_VALUE, z = Integer.MAX_VALUE;
        for (int u : du) for (int v = v0; v <= v1; v++) { x = Math.min(x, f.x(u, v)); z = Math.min(z, f.z(u, v)); }
        return new int[]{x, Math.min(y0, y1), z};
    }

    /** A 2 x 2 pipe run over frame cells du in {@code du}, v in v0..v1, y in y0..y1, running along its long world axis. */
    private static PipeRun framed(Frame f, int[] du, int v0, int v1, int y0, int y1, int localAxis) {
        int[] lo = framedBox(f, du, v0, v1, y0, y1);
        if (localAxis == 1) return new PipeRun(lo[0], lo[1], lo[2], 1, y1 - y0 + 1);
        int len = v1 - v0 + 1;
        boolean alongX = f.x(du[0], v0) != f.x(du[0], v1);
        return new PipeRun(lo[0], lo[1], lo[2], alongX ? 0 : 2, len);
    }

    enum Theme { PLAIN, LAVA_POOL, WATER_FOUNTAIN, PIPES, ENTRY_LAVA, ENTRY_WATER }

    static final int OPEN_UN = 1, OPEN_UP = 2, OPEN_VN = 4, OPEN_VP = 8;

    /**
     * Square domed hall, half-size {@code N} (outer face at {@code |u| or |v| = N}), walls {@code wallH} high with
     * pilasters, round windows and an upside-down-stair cornice, a ribbed dome, a stepped keel underneath and a gallery
     * opening (9 wide, 14 high arch) in each side named in {@code open}. The theme dresses the floor.
     */
    private void hall(String name, LabyrinthZone zn, Frame f, int N, int wallH, int F, int open, Theme theme) {
        ZonePalette p = ZonePalette.of(zn);
        double crown = Math.max(4, N * 0.42);
        int wb = wallH / 2, b1 = wb - 3, b2 = wb + 4;
        if (zn == LabyrinthZone.WATER) {
            // pipes along two walls under the cornice, joined by a third across the hall at the same height; bend joints
            // (T pieces) where the cross pipe meets the wall pipes. The walls are two thick (m = N - 1, N - 2 inside the
            // outer face): the runs hug their inner face, and the cross pipe keeps off the pilaster line (lat 0)
            int cx = f.x(0, 0), cz = f.z(0, 0), py = F + wallH - 3;
            int xa = cx - N + 3, xb = cx + N - 3, zs = cz - N + 3, zN = cz + N - 4, jx = cx + 2;
            for (int z : new int[]{zs, zN}) {
                pipes.add(new PipeRun(xa, py, z, 0, jx - xa));
                pipes.add(new PipeRun(jx + 2, py, z, 0, xb - jx - 1));
                pipeJoints.add(new PipeJoint(jx, py, z));
            }
            pipes.add(new PipeRun(jx, py, zs + 2, 2, zN - zs - 2));
            if (name.equals("water_hub") || name.equals("water_junction")) {
                // #93 round 10 (SR2 088/090): a great pipe along the closed (-u) wall into the corner, an
                // elbow, and up the corner toward the vault. du = -N + 4, -N + 5 stands just off the wall.
                int len = Math.min(12, N - 2), vEnd = N - 4, top = wallH - 6;
                // at head height over the floor's steps and channels (F + 4), so it is seen and walked under
                pipes.add(framed(f, new int[]{-N + 4, -N + 5}, vEnd - len, vEnd - 1, F + 4, F + 5, 2));
                int[] j = framedBox(f, new int[]{-N + 4, -N + 5}, vEnd, vEnd + 1, F + 4, F + 5);
                pipeJoints.add(new PipeJoint(j[0], j[1], j[2]));
                pipes.add(framed(f, new int[]{-N + 4, -N + 5}, vEnd, vEnd + 1, F + 6, F + top, 1));
            }
        }
        module(name, zn, "hall", f, -N, N, -N, N, F - 7, F + wallH + (int) crown + 3);
        local(f, -N, N, -N, N, F - 7, F + wallH + (int) crown + 3, (du, v, y) -> {
            int h = y - F, adu = Math.abs(du), av = Math.abs(v), m = Math.max(adu, av);
            if (m > N) return null;
            boolean uWall = adu >= av;
            int lat = uWall ? v : du;
            int side = uWall ? (du < 0 ? OPEN_UN : OPEN_UP) : (v < 0 ? OPEN_VN : OPEN_VP);
            boolean openHere = (open & side) != 0;
            if (openHere && m >= N - 3 && Math.abs(lat) <= 7 && galleryOpening(lat, h)) return Mat.AIR;
            Mat t = theme(theme, p, f, N, wallH, du, v, h, adu, av, m);
            if (t != null) return t;
            if (h < 0) {
                int reach = N + h;
                if (h < -6 || m > reach) return null;
                return m == reach && h == -2 ? p.band() : p.wallBack();
            }
            if (m == N) {
                if (openHere && Math.abs(lat) <= 9) return null;
                Dir out = uWall ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                if (h == 0) return p.trim();
                if (h == wallH + 1) return stair(true, out.opposite(), true);
                boolean pil = Math.floorMod(lat, 8) == 0 || (adu == N && av == N);
                if (pil && h >= 1 && h <= wallH) return h == wallH ? p.band() : h == 1 ? p.wallBack() : p.trim();
                if (h == 1) return stair(false, out.opposite(), false);
                return null;
            }
            if (h == 0) {
                if (m >= N - 3) return p.trim();
                double r = Math.sqrt(du * du + v * v);
                if (r < 1.5) return p.inlay();
                if (r < 3.5) return p.trim();
                if (Math.floorMod(du, 8) == 0 || Math.floorMod(v, 8) == 0) return p.inlay();
                if (hash(du, 1, v + 97 * zn.ordinal()) < 0.15) return p.floorAlt();
                return p.floor();
            }
            if (h <= wallH) {
                if (m >= N - 2) {
                    if (h >= wb - 2 && h <= wb + 2) {
                        int wo = Math.floorMod(lat, 8) - 4;
                        double d = Math.sqrt(wo * wo + (h - wb) * (h - wb));
                        if (d < 2.2) return m == N - 2 ? Mat.AIR : p.trim();   // blind round niche
                        if (d < 3.1 && m == N - 2) return Mat.BRICK;
                    }
                    if (m == N - 2) return h == 1 ? p.trim() : (h == b1 || h == b2) ? p.band() : p.wall();
                    if (h == b1 || h == b2) return p.band();
                    return h == wallH ? Mat.BRICK : p.wallBack();
                }
                if (m == N - 3) {
                    if ((adu == N - 3 && av == N - 3) || Math.floorMod(lat, 8) == 0) {
                        if (h == wallH - 3) return p.light();
                        return h >= wallH - 1 ? p.band() : p.trim();
                    }
                    Dir toWall = uWall ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                    if (h == 1) return stair(true, toWall, false);
                    if (h == wallH) return stair(true, toWall, true);
                    return null;
                }
                if (h >= wallH - 1 && N >= 12) {
                    if (h == wallH && m == 4) return p.band();
                    if (h == wallH && m < 4 && (du == 0 || v == 0)) return m == 0 ? p.light() : Mat.BRICK;
                    if (h == wallH - 1 && adu == 4 && av == 4) return Mat.LANTERN_HANG;
                }
                return null;
            }
            if (m >= N - 2) return h == wallH + 1 && m == N - 1 ? Mat.PSLAB : null;
            double c = wallH + crown * (1 - (m / (double) (N - 2)) * (m / (double) (N - 2)));
            boolean rib = Math.abs(adu - av) <= 0.5 || adu == 0 || av == 0;
            if (h < c) {
                if (rib && h >= c - 1 && m > 2) return p.trim();
                if (N >= 12 && du == 0 && v == 0) return Mat.CHAIN;
                return null;
            }
            if (h < c + 2.2) {
                if (m < 2.5) return p.light();
                if (rib) return p.trim();
                return h >= c + 1.2 ? p.wallBack() : p.wall();
            }
            return null;
        });
        int q = Math.max(3, N / 2);
        anchor(name, f.x(q, q), F, f.z(q, q), 5);
        if (N >= 12) {
            anchor(name, f.x(-q, -q), F, f.z(-q, -q), 5);
            anchor(name, f.x(-q, q), F, f.z(-q, q), 5);
        }
    }

    private Mat theme(Theme theme, ZonePalette p, Frame f, int N, int wallH, int du, int v, int h, int adu, int av, int m) {
        return switch (theme) {
            case PLAIN -> null;
            case LAVA_POOL -> {
                // the great lava pool: a round platform in a ring of lava, four causeways across it
                if (m > N - 4) yield null;
                double r = Math.sqrt(du * du + v * v);
                boolean causeway = adu <= 1 || av <= 1;
                if (r >= 6.5 && r < 12.5) {
                    if (causeway) {
                        if (h == 0) yield p.trim();
                        if (h == -1) yield p.wallBack();
                        yield null;
                    }
                    if (h == 0 || h == -1) yield Mat.LAVA;
                    if (h == -2) yield Mat.BRICK;
                    yield null;
                }
                if (r >= 12.5 && r < 13.5 && h == 1 && adu > 2 && av > 2) yield Mat.PSLAB;
                if (r >= 5.5 && r < 6.5 && h == 0) yield p.inlay();
                if (r < 1.0 && h >= 1 && h <= 2) yield h == 1 ? p.trim() : p.light();
                yield null;
            }
            case WATER_FOUNTAIN -> {
                // #93 round 8: both channels run on to the end walls, where water pours from a spout high in the wall
                // into them (four falls, the zone's flowing water; SR2 7:59-8:15). The fall is the two channel cells
                // off the pilaster line; its source sits in the wall behind it, under a bronze lip.
                int tvw = Math.abs(av - 9), fallTop = wallH - 5;
                boolean sheet = av >= 9 && av <= 10;
                if (adu == N - 2 && sheet && h == fallTop) yield Mat.WATER;
                if (adu == N - 3 && tvw <= 2) {
                    if (h == 0) yield p.band();
                    if (sheet && h == 1) yield Mat.WATER;
                    if (sheet && h >= 2 && h <= fallTop) yield Mat.FALL_WATER;
                    if ((sheet && h == fallTop + 1) || (!sheet && h >= fallTop - 1 && h <= fallTop + 1 && tvw == 2)) yield p.band();
                    if (h == 1) yield p.band();
                }
                if (adu >= N - 5 && adu <= N - 4 && tvw <= 2) {
                    if (h == 0) yield p.band();
                    if (h == 1) yield tvw <= 1 ? Mat.WATER : p.band();
                }
                if (m > N - 3) yield null;
                // bronze pipes along the side walls
                double dp = Math.sqrt((av - (N - 5)) * (av - (N - 5)) + (h - 12) * (h - 12));
                if (dp <= 1.5 && m <= N - 3) yield Math.floorMod(du, 6) == 0 ? Mat.BRICK : p.band();
                // two raised channels along u
                int tv = Math.abs(av - 9);
                if (adu <= N - 6) {
                    if (tv <= 1) { if (h == 1) yield Mat.WATER; if (h == 0) yield p.band(); }
                    if (tv == 2 && h == 1) yield p.band();
                }
                if (adu == N - 5 && tv <= 2 && h == 1) yield p.band();
                double rf = Math.sqrt(du * du + v * v);
                // layered terrain (SR2 footage review P0): a shallow pool sunk 5 into the floor between the channels, a pale
                // marble floor under a hand of water, tiered curved steps down to it; the fountain stands up out of it
                double e = Math.pow(du / (N - 8.5), 4) + Math.pow(v / 6.5, 4);
                if (e < 1 && h <= 0 && h >= -6 && !(rf < 4.5 && h >= -4)) {
                    int top = e < 0.55 ? -5 : e < 0.7 ? -3 : e < 0.85 ? -2 : -1;
                    if (top == -5) yield h == -4 ? Mat.WATER : h == -5 ? Mat.CALCITE : h > -4 ? Mat.AIR : p.wallBack();
                    if (h > top) yield Mat.AIR;
                    if (h == top) yield top == -3 && e >= 0.66 || top == -2 && e >= 0.82 || top == -1 && e >= 0.97 ? p.trim() : Mat.CALCITE;
                    yield p.wallBack();
                }
                if (rf < 4.5 && h >= -4 && h <= -1) yield rf >= 3.5 ? p.trim() : p.band();   // the fountain's pedestal
                // an arcade and a balcony (+7) along both long walls, a stair up to each at the closed end
                if (av >= N - 7 && av <= N - 4 && h >= 1 && h <= 8) {
                    if (du >= -18 && du <= -13) {
                        int st = du + 19;
                        if (h == st) yield stair(true, f.alongU(1), false);
                        if (h < st) yield p.wallBack();
                        yield null;
                    }
                    if (du >= -12 && du <= N - 6) {
                        if (h == 7) yield p.trim();
                        if (h == 8) yield av == N - 7 && (du & 1) == 0 ? p.band() : null;
                        if (av == N - 7 && Math.abs(du) > 7 && Math.abs(du - 18) > 3) {
                            int d = Math.abs(Math.floorMod(du, 6) - 3);
                            if (d == 3 || h == 6 || (h == 5 && d >= 2)) yield p.trim();
                        }
                        yield null;
                    }
                }
                // fountain
                if (rf < 4.5) {
                    if (rf >= 3.5) yield h == 1 ? p.trim() : null;
                    if (h == 0) yield Mat.WATER;
                    if (h == -1) yield p.band();
                    if (rf < 1.0 && h >= 1 && h <= 4) yield p.trim();
                    if (rf < 1.6 && h >= 1 && h <= 4) yield Mat.FALL_WATER;
                    if (rf < 1.6 && h == 5) yield Mat.WATER;
                    if (rf < 2.3 && h == 5) yield p.band();
                    if (rf < 1.0 && h == 6) yield p.band();
                }
                yield null;
            }
            case PIPES -> {
                // four great pipes (two of water, two of lava) from floor to vault, with glass windows
                for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
                    int cu = 5 * sx, cv = 5 * sz;
                    if (Math.abs(du - cu) > 1 || Math.abs(v - cv) > 1) continue;
                    if (h < 0 || h > wallH) continue;
                    if (h == 0 || h == wallH) yield p.band();
                    if (du == cu && v == cv) yield sx == sz ? Mat.WATER : Mat.LAVA;
                    yield Math.floorMod(h, 4) == 2 ? Mat.GLASS : Math.floorMod(h, 4) == 0 ? Mat.BRICK : p.band();
                }
                yield null;
            }
            case ENTRY_LAVA -> {
                // lava falls from bronze spouts high in both side walls into a river crossed by a stone bridge
                if (m > N - 3) {
                    if (av >= N - 2 && av <= N - 1 && adu <= 2 && h >= wallH - 5 && h <= wallH - 3) {
                        if (av == N - 2 && adu <= 1 && h == wallH - 4) yield Mat.LAVA;
                        yield p.band();
                    }
                    yield null;
                }
                if (adu <= 5 && av <= 3) {
                    if (h == 0 || h == -1) yield p.trim();
                    if (av == 3 && h == 1) yield Math.floorMod(du, 2) == 0 ? p.band() : f.barsU();
                    if (av == 3 && h == 2) yield p.band();
                    if (h == -2 && av <= 1) yield p.wallBack();
                }
                if (adu <= 1 && av == N - 3 && h >= 1 && h <= wallH - 4) yield Mat.FALL_LAVA;
                if (adu <= 4) {
                    if (h == 0) yield Mat.AIR;
                    if (h == -1 || h == -2) yield Mat.LAVA;
                    if (h == -3) yield Mat.BRICK;
                }
                if (adu == 5 && h == 0) yield p.trim();
                if (adu == 5 && h == 1 && av > 3 && av < N - 3) yield Mat.PSLAB;
                yield null;
            }
            case ENTRY_WATER -> {
                // a wide stair down to a pool at the back of the hall
                if (m > N - 4) yield null;
                if (du >= -7 && du <= -5) {
                    int top = du + 4;               // -1, -2, -3
                    if (h == top) yield stair(true, f.alongU(1), false);
                    if (h > top && h <= 0) yield Mat.AIR;
                    yield null;
                }
                if (du < -7) {
                    if (h == -3) yield Mat.WATER;
                    if (h == -4) yield p.band();
                    if (h > -3 && h <= 0) yield Mat.AIR;
                }
                yield null;
            }
        };
    }

    // ------------------------------------------------------------------ module: arrival cave

    /** Blocks from the arrival point to the cave mouth, where the entry corridor starts (its facade is the arch). */
    static final int CAVE_MOUTH = 36;
    /** The Lava arrival cave's spout: its ring mouth at frame v (east of the path), its lower row at F + this. */
    static final int ARRIVAL_SPOUT_V = 9, ARRIVAL_SPOUT_H = 7;
    /** The Waterworks arrival cave's sluice mouths' lower row, and the pipe across it: its frame u and lower row, over F. */
    static final int SLUICE_H = 7, ACROSS_U = 22, ACROSS_H = 10;   // u 22: deep in the cave, never before the portal (user: 「水管不要擋住傳送門」)

    /**
     * The first frame cell v out from the path (side {@code s}, +1 or -1) at frame u where an arrival cave's rock stands
     * at heights F + h and F + h + 1: its wall at that height (caveHalfWidth / caveRoof, as cave() draws them).
     */
    private static int caveWallV(Frame f, int u, int s, int F, int h, int seed) {
        for (int av = 1; av < 30; av++) {
            int v = s * av, x = f.x(u, v), z = f.z(u, v);
            double W = caveHalfWidth(u, x, z, seed);
            if (av >= W || F + h + 1 >= caveRoof(u, v, x, z, F, W, seed)) return av;
        }
        return 30;
    }

    /** The arrival cave's lava statue: frame cell (u, v) and its height over the cave floor F. */
    static final int STATUE_U = 14, STATUE_V = -10, STATUE_H = 7;
    /** The statue's basins' lava, over F: the upper one under its mouth, the lower one on the floor. */
    static final int BASIN_H = 4;

    /**
     * The arrival cave's statue piece, in frame cells (u, v) and height h over F, or null outside it: a plinth under
     * the statue (STATUE_*), its mouth's lava falling into an upper basin, which spills through a notch in its lip into
     * a lower, wider one on the floor. The cells round the statue's body are kept clear.
     */
    private static Mat statueBasins(Frame f, int u, int v, int h, ZonePalette p) {
        if (u < STATUE_U - 2 || u > STATUE_U + 2 || v < STATUE_V - 1 || v > STATUE_V + 8 || h < 1 || h > STATUE_H + 3) return null;
        final int B = BASIN_H;
        int du = u - STATUE_U, adu = Math.abs(du), dv = v - STATUE_V;   // dv 0 is the statue, + toward the cave
        // the statue's body (scale 2.5, ~2.9 high, its face ~1.4 out) on a plinth that lifts it clear of the basins'
        // rims; its mouth is 0.3-1.2 over its foot, so its lava starts in the cell against the face at STATUE_H, the
        // statue's own height (SR2 t=33040 / t=33094: the lava leaves the open mouth; one higher it left the forehead)
        // the cell behind the mouth's source, inside the statue's model: solid, or the lava ran back over the plinth and
        // off its sides onto the floor beside the stair (the pool in the oblique shots); unseen, as it shows in the mouth
        if (du == 0 && dv == 1 && h == STATUE_H) return Mat.UNSEEN;
        if (adu <= 1 && dv >= -1 && dv <= 1 && h >= STATUE_H) return Mat.AIR;
        if (adu <= 1 && dv >= -1 && dv <= 1 && h >= 2) return p.trim();                     // the plinth
        if (adu > 1) return null;
        // user: 「岩漿讓他只往雕像與水管前面流 不要左右流（像是階梯旁加上左右有地板門檔水這樣」, then 「一條圓弧水管」 - the lava
        // runs down a 1-wide stair from the mouth in open half-pipes (labyrinth_pipe_trough, narrow): a short one at the
        // mouth (dv 2, its arc walls on the chute's stone cheeks), the upper step's (dv 2..4, lava at B, on a stone
        // pedestal), the drop (dv 5, open) and the lower step's (dv 5..7, lava at 2, on the floor), a rim at its end
        Dir toCentre = f.alongU(du < 0 ? 1 : -1);
        Mat side = trough(TROUGH_NARROW + TROUGH_SIDE, toCentre), corner = trough(TROUGH_NARROW + TROUGH_CORNER, toCentre);
        Mat bottom = trough(TROUGH_NARROW + TROUGH_BOTTOM, f.alongU(1));
        if (dv == 2 && h > B) {
            if (du == 0) return h == STATUE_H ? Mat.LAVA : h < STATUE_H ? Mat.FALL_LAVA : Mat.AIR;
            return h == STATUE_H ? side : h < STATUE_H ? p.wall() : Mat.AIR;
        }
        if (dv >= 2 && dv <= 4) {                                                            // the upper step
            if (h == B) return du == 0 ? Mat.LAVA : side;
            if (h == B - 1) return du == 0 ? bottom : corner;
            return h < B - 1 ? p.wall() : Mat.AIR;
        }
        if (dv >= 5 && dv <= 7) {                                                            // the drop and the lower step
            if (h == 2) return du == 0 ? Mat.LAVA : side;
            if (h == 1) return du == 0 ? bottom : corner;
            return du == 0 && dv == 5 && h <= B ? Mat.FALL_LAVA : Mat.AIR;
        }
        if (h == 1) return p.wall();                                                         // the floor under the rim
        if (dv == 8) return h == 2 ? p.wall() : Mat.AIR;                                     // the lower step's front rim
        return null;
    }

    /**
     * A spout's channel (user: lava and water only run forward from a mouth, in 「一條圓弧水管」, an open half-pipe whose
     * arc walls hold it in on both sides): {@code du} is the frame u from the pipe's first column (0 and 1 the channel),
     * {@code dvm} the cells forward of the mouth (0 the mouth's lower row, 1 a trough beyond it, 2 the sheet), {@code dh}
     * the height over the mouth's lower row. The source fills the mouth and trough in the half-pipe (labyrinth_pipe_trough,
     * the pipe's own metal); it spills off the trough's end and falls {@code drop} cells. Null outside it.
     */
    /**
     * A Waterworks sluice (SR2 7:41:08-7:41:10, t=27668-27670: round dark-teal openings high in the arrival hall's
     * wall, each pouring a waterfall; user: 「可以容下2*2的water的水管讓他外面可以直接包起水」): a great pipe whose 2 x 2
     * core is water and whose 4 x 4 shell is the pipe metal's half-pipe below and the same upside down above, so the
     * shell holds the water in and it runs out only at the mouth. {@code du} across from the core's first column,
     * {@code dvm} forward of the mouth (1 the covered cell ahead of it, 0 the mouth, -1 the run, -2 its end in the wall),
     * {@code dh} over the core's lower row; 2 the 2 x 2 sheet falling {@code drop} cells. Null outside it.
     */
    static Mat sluicePipe(Frame f, int du, int dvm, int dh, int drop) {
        return greatPipe(f, du, dvm, dh, drop, 1, Mat.WATER, Mat.FALL_WATER);
    }

    /**
     * {@link #sluicePipe} for any fluid, its shell running {@code back} slices behind the mouth (dvm -1 .. -back) before
     * the rock plug: the Lava Depths' spouts are great pipes too (user: 「溶岩噴口改大水管」).
     */
    static Mat greatPipe(Frame f, int du, int dvm, int dh, int drop, int back, Mat src, Mat fall) {
        // the cell forward of the mouth is covered too (user: 「水管出水那上方也可以給他蓋起來嗎? 記得還是要維持2*2」): the
        // shell runs one more slice, and the 2 x 2 core pours off its end as a 2-wide, 2-tall sheet
        if (dvm >= 2) return dvm == 2 && (du == 0 || du == 1) && dh <= 1 && dh >= -drop ? fall : null;
        if (du < -1 || du > 2 || dh < -1 || dh > 2) return null;
        if (dvm < -back) return dvm == -back - 1 ? Mat.CAVE_ROCK : null;     // sunk in the wall: a rock plug seals its end
        boolean in = du == 0 || du == 1, low = dh <= 0;
        if (in && (dh == 0 || dh == 1)) return src;                          // the 2 x 2 core, sources all through
        Dir toCentre = f.alongU(du <= 0 ? 1 : -1);
        int part = in ? TROUGH_BOTTOM : (dh == -1 || dh == 2) ? TROUGH_CORNER : TROUGH_SIDE;
        return low ? trough(part, toCentre) : troughUp(part, toCentre);
    }

    static Mat spoutChannel(Frame f, int du, int dvm, int dh, int drop, Mat src, Mat fall) {
        boolean in = du == 0 || du == 1, side = du == -1 || du == 2;
        if (dvm == 0 || dvm == 1) {
            if (in && dh == 0) return src;
            // the open half-pipe round it (user: 「一條圓弧水管」; the arcs' centre on the fluid's top, on the channel's
            // centre line): its arc walls beside the fluid and under them, its bottom under the fluid
            Dir toCentre = f.alongU(du <= 0 ? 1 : -1);
            if (in && dh == -1) return trough(TROUGH_BOTTOM, toCentre);
            if (side && dh == 0) return trough(TROUGH_SIDE, toCentre);
            if (side && dh == -1) return trough(TROUGH_CORNER, toCentre);
            return null;
        }
        if (dvm == 2 && in && dh <= 0 && dh >= -drop) return fall;
        return null;
    }

    /**
     * An arrival cave (video 7:41): the portal drops the player into a natural cave, not a building. Rough rock walls,
     * a floor and roof that rise and fall, stalactites, a few ancient stone arches sunk into the rock, and pools: lava
     * in the Lava Depths, shallow water in the Waterworks; both caves are one grey-purple rock. It is dim;
     * the path shows by sparse glow lichen and the pools' glow. The far end narrows to the corridor's facade, which the
     * rock half buries. The frame sits on the arrival point, {@code u} toward the corridor, floor {@code F}.
     */
    private void cave(String name, LabyrinthZone zn, Frame f, int F, boolean lava) {
        ZonePalette p = ZonePalette.of(zn);
        final int U0 = -16, U1 = CAVE_MOUTH + 2, VW = 17;
        int seed = lava ? 61 : 67;
        module(name, zn, "cave", f, U0 - 3, CAVE_MOUTH - 1, -VW, VW, F - 12, F + 26);
        // ancient arches sunk into the side walls: {u, side}
        int[][] reliefs = {{6, 1}, {17, -1}, {25, 1}};   // u 6 (was 7): its frame clear of the first sluice's shell
        // the Waterworks' sluices (SR2 7:41:09 t=27669: round teal-ringed openings high in the hall's wall, each
        // pouring a waterfall): three short ring-mouthed pipes out of the east wall, {u, the first wall cell v}; and one
        // pipe across the cave from wall to wall (t=27667 / t=27669: a thick dark teal pipe across the hall)
        // 4 apart (user, of the 3-apart great pipes: 「中間得那個有縫」): each 4 x 4 shell whole, touching the next; clear of the
        // east wall's sunk arches (u 6, 25)
        final int[][] sluices = lava ? new int[0][] : new int[][]{{11, 0}, {15, 0}, {19, 0}};
        for (int[] sl : sluices) {
            sl[1] = Math.min(caveWallV(f, sl[0], 1, F, SLUICE_H, seed), caveWallV(f, sl[0] + 1, 1, F, SLUICE_H, seed));
            pipes.add(mouthRun(f, sl[0], sl[1] - 2, sl[1], F + SLUICE_H).cored());   // 2 out of the wall, 1 in; see sluicePipe
            // live from the pool to the core's upper row, which spills out of the mouth over the trough
            for (int u = sl[0]; u <= sl[0] + 1; u++) for (int dv = 0; dv <= 2; dv++) liveColumn(f, u, sl[1] - 2 - dv, F - 1, F + SLUICE_H + 1);
            channelGuard(f, sl[0] - 1, sl[0] + 2, sl[1] - 4, sl[1], F + SLUICE_H - 1, F + SLUICE_H + 2);   // no coral or decor on the pipe
            // its brass collar (user: 「環貼管的變體模型」「環要更貼管」; SR2 7:41:09): the shell's slice just out of the wall
            for (int du = -1; du <= 2; du++)
                for (int dh = -1; dh <= 2; dh++)
                    if (du < 0 || du > 1 || dh < 0 || dh > 1)
                        pipeCollars.add(new int[]{f.x(sl[0] + du, sl[1] - 1), F + SLUICE_H + dh, f.z(sl[0] + du, sl[1] - 1)});
        }
        if (!lava) {
            int a = -caveWallV(f, ACROSS_U, -1, F, ACROSS_H, seed), b = caveWallV(f, ACROSS_U, 1, F, ACROSS_H, seed);
            int[] p0 = {f.x(ACROSS_U, a), f.z(ACROSS_U, a)}, p1 = {f.x(ACROSS_U + 1, b), f.z(ACROSS_U + 1, b)};
            boolean alongX = f.x(0, 1) != f.x(0, 0);
            pipes.add(new PipeRun(Math.min(p0[0], p1[0]), F + ACROSS_H, Math.min(p0[1], p1[1]), alongX ? 0 : 2,
                    Math.abs(alongX ? p1[0] - p0[0] : p1[1] - p0[1]) + 1));
        }
        // spawn anchors in the cave, off the arrival point
        anchor(name, f.x(12, 3), F, f.z(12, 3), 6);
        anchor(name, f.x(20, -3), F, f.z(20, -3), 6);
        local(f, U0 - 3, U1, -VW, VW, F - 12, F + 26, (u, v, y) -> {
            int x = f.x(u, v), z = f.z(u, v), av = Math.abs(v), h = y - F;
            double W = caveHalfWidth(u, x, z, seed);
            // the mouth: the corridor's facade, half buried in the rock
            if (u >= CAVE_MOUTH) {
                if (galleryOpening(v, h) || h < -1 || h > 23 || av > 13) return null;
                double bury = noise2(x / 3.0, (y + z) / 3.0, seed + 5) + (h - 8) * 0.05 + (av - 4) * 0.06;
                boolean ring = (av == 5 && h <= 10) || (h > 10 && Math.sqrt(v * v + (h - 10) * (h - 10)) < 5.6);
                if (ring && bury < 0.75) return null;                                // the arch itself shows
                if (u == CAVE_MOUTH && av <= 7 && h <= 16 && bury < 0.55) return null;   // and some of its facade
                return caveRock(u, x, y, z, seed);
            }
            // pools lie at F - 1 and nothing around them is lower, so lava and water stay put
            // the spout's round pool under its sheet (see below), and the sluices' under theirs
            boolean pool = cavePool(u, v, x, z, W, lava, seed)
                    || (lava && Math.pow(u - 14.5, 2) + Math.pow(v - (ARRIVAL_SPOUT_V - 2), 2) <= 6.25);
            for (int[] sl : sluices) pool |= Math.pow(u - sl[0] - 0.5, 2) + Math.pow(v - (sl[1] - 4), 2) <= 6.25;
            // the sluices: each source in its ring mouth's lower row (the pipe is drawn only into air, so the mouth
            // stays open there, the ring's upper half a lip over it) and a trough beyond in its open half-pipe (user:
            // only forward, like a stair's side walls), the 2-wide sheet falling off the trough's end into its pool;
            // the generator ticks them (liveFluids) so the water really pours
            for (int[] sl : sluices) {
                int vm = sl[1] - 2;
                if (u < sl[0] - 1 || u > sl[0] + 2 || v > vm + 2 || v < vm - 2) continue;
                Mat sm = sluicePipe(f, u - sl[0], vm - v, y - F - SLUICE_H, SLUICE_H);
                if (sm != null) return sm;
            }
            int fl = pool ? F - 1 : Math.max(F - 1, caveFloor(u, v, x, z, F, W, seed));
            int cl = caveRoof(u, v, x, z, F, W, seed);
            // #93 round 8's lava down the east wall at u 14-15, now a short great pipe out of the wall with a round ring
            // mouth, lava spilling from it as a 2-wide sheet into a round pool (SR2 9:10:40 t=33040, right: a round
            // ring-mouthed pipe shooting lava down)
            // its source in the mouth's lower row (the ring's upper half over it) and a trough beyond in its open half-pipe,
            // the sheet falling off the trough's end
            // (user: 「溶岩噴口改大水管」) now a great pipe like the Waterworks' sluices: a 4 x 4 shell round a 2 x 2 of lava,
            // covered a cell past the mouth, a brass collar at the wall
            if (lava && u >= 13 && u <= 16 && v <= ARRIVAL_SPOUT_V + 2 && v >= ARRIVAL_SPOUT_V - 2) {
                Mat sm = greatPipe(f, u - 14, ARRIVAL_SPOUT_V - v, y - F - ARRIVAL_SPOUT_H, ARRIVAL_SPOUT_H, 1, Mat.LAVA, Mat.FALL_LAVA);
                if (sm != null) return sm;
            }
            // the slime statue across from it (t=33040, left: a round slime face, ears up, pouring lava from its open
            // mouth into a stepped stone basin): on a plinth against the west wall, its lava falling into an upper
            // basin that spills into a lower one; the statue itself is a gateless plort statue (lava())
            if (lava) {
                Mat st = statueBasins(f, u, v, y - F, p);
                if (st != null) return st;
            }
            double shell = W + 3 + 1.5 * noise2(x / 4.0, (y + 40) / 4.0, seed + 9);
            double endBack = U0 + 1.5 * noise2(v / 3.0, y / 3.0, seed + 11);
            if (av > shell || u < endBack - 3) return null;
            int bottom = F - 6 - (int) Math.round(4 * Math.max(0, 1 - av / (W + 3.0)) * noise2(x / 6.0, z / 6.0, seed + 13));
            // one rock mass over the whole cave, so no wall column is ever lower than its neighbour's roof
            if (y < bottom || y > F + 23 + (int) (3 * noise2(x / 5.0, z / 5.0, seed + 15))) return null;
            boolean inside = av < W && u > endBack && y > fl && y < cl;
            if (!inside) {
                // an old stone arch in the wall: pillars and a round head standing out, its opening a shallow recess
                for (int[] r : reliefs) {
                    int Wi = (int) Math.floor(caveHalfWidth(r[0], f.x(r[0], r[1] * 10), f.z(r[0], r[1] * 10), seed));
                    if (Integer.signum(v) != r[1] || av < Wi - 1 || av > Wi + 1) continue;
                    int du = u - r[0], adu = Math.abs(du), rh = y - (F + 1);
                    if (adu > 4 || rh < 0 || rh > 10 || (y <= fl && y != F + 1)) continue;   // never carve the floor
                    double head = Math.sqrt(du * du + Math.max(0, rh - 6) * Math.max(0, rh - 6));
                    boolean opening = adu <= 2 && (rh <= 6 || head < 2.6);
                    boolean frame = !opening && (adu <= 3 && (rh <= 6 || head < 3.8)) || (adu <= 4 && rh == 0);
                    if (opening) return y == F + 1 || y <= fl ? p.trim() : Mat.AIR;
                    if (frame && hash(x, y, z) > 0.18) return rh == 0 || (rh <= 6 && adu == 3) ? p.trim() : p.wall();
                }
                if (y == fl && pool) return lava ? Mat.LAVA : Mat.WATER;
                if (y == fl && !lava && av < W && hash(x, 3, z) < 0.08 && !pool) return Mat.MOSS;
                return caveRock(u, x, y, z, seed);
            }
            // stalactites from the roof, stalagmites at the wall feet
            double sh = hash(x, 7, z);
            if (sh < 0.07) {
                int len = 2 + (int) (hash(x, 8, z) * 5);
                if (y >= cl - len && cl - len > F + 5 && (cl - y) <= len * (1 - 0.35 * Math.abs(hash(x, 9, z) - 0.5))) return caveRock(u, x, y, z, seed);
            }
            if (av > W - 3 && sh > 0.95 && y <= fl + 1 + (int) (hash(x, 10, z) * 2)) return caveRock(u, x, y, z, seed);
            // a little light: lichen on the floor along the walls and under the roof
            double lh = hash(x, y, z + 5);
            if (y == fl + 1 && !pool && (av > W - 4 || Math.abs(u) > 4) && lh < (lava ? 0.02 : 0.05)) return Mat.GLOW_F;
            if (y == cl - 1 && lh < (lava ? 0.015 : 0.03)) return Mat.GLOW_C;
            return Mat.AIR;
        });
    }

    private static double caveHalfWidth(int u, int x, int z, int seed) {
        double w = 10.5 + 3.5 * noise2(x / 8.0, z / 8.0, seed);
        if (u < -10) w *= Math.sqrt(Math.max(0.05, 1 - (-10 - u) / 7.0));       // the round back end
        if (u > 24) w = w + (9.5 - w) * Math.min(1, (u - 24) / 8.0);            // narrowing to the mouth
        return w;
    }

    private static int caveFloor(int u, int v, int x, int z, int F, double W, int seed) {
        if (u * u + v * v <= 12 || u >= 28) return F;                          // flat at the arrival point and mouth
        double n = noise2(x / 9.0, z / 9.0, seed + 1) - 0.5;
        double rim = Math.max(0, Math.abs(v) - (W - 4)) * 0.6;                    // rubble rising to the walls
        return F + (int) Math.round(n * 3.0 + rim);
    }

    private static int caveRoof(int u, int v, int x, int z, int F, double W, int seed) {
        double top = 12 + 5 * noise2(x / 7.0, z / 7.0, seed + 2);
        if (u > 22) top = Math.max(top, 12 + (u - 22) * 0.5);                   // high enough for the facade at the mouth
        double k = Math.min(1, Math.abs(v) / Math.max(1, W));
        return F + (int) Math.round(4 + top * Math.sqrt(Math.max(0, 1 - k * k)) + 1.5 * noise2(x / 3.0, z / 3.0, seed + 3));
    }

    /** Whether (u, v) is within d (square distance) of the rectangle u0..u1, v0..v1. */
    private static boolean near(int u, int v, int u0, int u1, int v0, int v1, int d) {
        return Math.max(Math.max(u0 - u, u - u1), Math.max(v0 - v, v - v1)) <= d;
    }

    private static boolean cavePool(int u, int v, int x, int z, double W, boolean lava, int seed) {
        if (u * u + v * v <= 20 || u > 26 || Math.abs(v) > W - 2) return false;
        if (lava && Math.abs(v) < 3) return false;                                // the path stays dry by the lava
        // no cave pool within 12 of the statue's stair or 3 of the spout's trough: it would read as their lava spilling
        // sideways (from the raised oblique camera even a pool 6 off the stair looked as if it touched it)
        if (lava && (near(u, v, STATUE_U - 1, STATUE_U + 1, STATUE_V - 1, STATUE_V + 8, 12)
                || near(u, v, 13, 16, ARRIVAL_SPOUT_V - 2, ARRIVAL_SPOUT_V, 3))) return false;
        return noise2(x / 6.0, z / 6.0, seed + 4) > (lava ? 0.5 : 0.56);
    }

    /**
     * Both caves are one mid grey-purple rock with a few lighter patches; the lava's orange and the water's teal tell
     * them apart. Toward the mouth the rock lightens and old masonry shows through, so the corridor's arch grows out
     * of the cave instead of sitting on it.
     */
    /** The Waterworks arrival hall's walls (frame |v|, first cell of the wall), its height, its antechamber and arch door. */
    static final int HALL_WALL_V = 15, HALL_H = 20, HALL_U0 = 6, ANTE_U1 = 3, DOOR_U = 4;
    /** The outer radius of the Waterworks hall's sluice wall frames (their pipes 4 apart: neighbours' frames join). */
    static final double WW_RING_R = 3.6;
    /** The outer radius of a lone great pipe's wall frame: about 7 across (SR2 7:41:09). */
    static final double RING_R = 3.6;
    /** The doorway's springing height over F and its opening's radius (the brass ring 1.5 wider). */
    static final int DOOR_SPRING = 5;
    static final double DOOR_R = 4.6;
    /** The hall's sunken round pool: centre frame (u, v), radius, its bronze rim one wider. */
    static final double HALL_POOL_U = 27, HALL_POOL_V = -4, HALL_POOL_R = 4.5;
    /** The hall's pilasters (frame u, both long walls) and its niche bays between them. */
    private static final int[] HALL_PILASTERS = {8, 14, 20, 26, 32}, HALL_BAYS = {11, 17, 23, 29};

    /**
     * The Waterworks arrival (user chose option B, docs/collab/labyrinth_a1/a1_options.jpg; SR2 11:28-11:56, t=27648-27676):
     * the portal sets you down in a small rock chamber, a bronze round-headed doorway ahead (11:28); through it a built
     * hall of the labyrinth's lilac-grey stone, pilasters and two tiers of arched niches on its long walls, green diamond
     * reliefs between them, a sunken round pool with a bronze rim in the middle (11:32-11:34), the three great sluices
     * pouring from its east wall (#154, 11:39) and the thick pipe across it. Its far end is the corridor's arch. Same
     * frame and module box as the cave it replaces, so nothing around it moves; the decor pass adds the swirl medallions
     * round the sluices.
     */
    private void waterHall(String name, LabyrinthZone zn, Frame f, int F) {
        ZonePalette p = ZonePalette.of(zn);
        final int U0 = -16, VW = 17, seed = 67;
        module(name, zn, "cave", f, U0 - 3, CAVE_MOUTH - 1, -VW, VW, F - 12, F + 26);
        // the sluices on the hall's east wall (+v), each its first wall cell at HALL_WALL_V
        final int[][] sluices = {{11, HALL_WALL_V}, {15, HALL_WALL_V}, {19, HALL_WALL_V}};
        for (int[] sl : sluices) {
            pipes.add(mouthRun(f, sl[0], sl[1] - 2, sl[1], F + SLUICE_H).cored());   // 2 out of the wall, 1 in; see sluicePipe
            for (int u = sl[0]; u <= sl[0] + 1; u++) for (int dv = 0; dv <= 2; dv++) liveColumn(f, u, sl[1] - 2 - dv, F, F + SLUICE_H + 1);   // its pool is the thin water at F
            channelGuard(f, sl[0] - 1, sl[0] + 2, sl[1] - 4, sl[1], F + SLUICE_H - 1, F + SLUICE_H + 2);   // no coral or decor on the pipe
            // its brass collar (user: 「環貼管的變體模型」「環要更貼管」; SR2 7:41:09): the shell's slice just out of the wall
            for (int du = -1; du <= 2; du++)
                for (int dh = -1; dh <= 2; dh++)
                    if (du < 0 || du > 1 || dh < 0 || dh > 1)
                        pipeCollars.add(new int[]{f.x(sl[0] + du, sl[1] - 1), F + SLUICE_H + dh, f.z(sl[0] + du, sl[1] - 1)});
        }
        // the pipe across the hall, wall to wall
        int[] p0 = {f.x(ACROSS_U, -HALL_WALL_V), f.z(ACROSS_U, -HALL_WALL_V)}, p1 = {f.x(ACROSS_U + 1, HALL_WALL_V), f.z(ACROSS_U + 1, HALL_WALL_V)};
        boolean alongX = f.x(0, 1) != f.x(0, 0);
        pipes.add(new PipeRun(Math.min(p0[0], p1[0]), F + ACROSS_H, Math.min(p0[1], p1[1]), alongX ? 0 : 2,
                Math.abs(alongX ? p1[0] - p0[0] : p1[1] - p0[1]) + 1));
        // spawn anchors in the hall, clear of the pool
        anchor(name, f.x(12, 3), F, f.z(12, 3), 6);
        anchor(name, f.x(20, -3), F, f.z(20, -3), 6);
        local(f, U0 - 3, CAVE_MOUTH + 2, -VW, VW, F - 12, F + 26, (u, v, y) -> {
            int x = f.x(u, v), z = f.z(u, v), av = Math.abs(v), h = y - F;
            // the far end: the corridor's arch in a stone wall
            if (u >= CAVE_MOUTH) {
                if (galleryOpening(v, h) || h < -1 || h > 23 || av > 13) return null;
                return h == 0 ? p.floor() : p.wall();
            }
            for (int[] sl : sluices) {
                int vm = sl[1] - 2;
                if (u < sl[0] - 1 || u > sl[0] + 2 || v > vm + 2 || v < vm - 2) continue;
                Mat sm = sluicePipe(f, u - sl[0], vm - v, h - SLUICE_H, SLUICE_H - 1);   // the sheet ends on its pool's thin water at F
                if (sm != null) return sm;
            }
            // the rock everything is cut into
            if (y < F - 10 || y > F + 24) return null;
            // the antechamber: a small rough rock room round the landing and the return gate
            if (u <= ANTE_U1) {
                // room for the return gate's ring (13 wide, 11 tall, cleared 8 each side and 12 up, u -11..-3)
                double half = 9.5 + noise2(x / 3.0, y / 3.0, seed + 3), back = -14 + 1.5 * noise2(v / 3.0, y / 3.0, seed + 11);
                int roof = F + 14 + (int) Math.round(2 * noise2(x / 4.0, z / 4.0, seed + 15));
                if (u > back && av < half && y > F && y < roof) {
                    // a rough floor (user: 「地形增加一點變化」), level round the landing, the door and the gate
                    boolean kept = (u >= -12 && u <= -2 && av <= 9) || (u >= -2 && av <= 3);
                    if (y == F + 1 && !kept && noise2(x / 2.5, z / 2.5, seed + 41) > 0.68) return caveRock(u, x, y, z, seed);
                    double lh = hash(x, y, z + 5);
                    if (y == F + 1 && av > half - 2 && lh < 0.06) return Mat.GLOW_F;
                    if (y == roof - 1 && lh < 0.05) return Mat.GLOW_C;
                    return Mat.AIR;
                }
                return caveRock(u, x, y, z, seed);
            }
            // the wall between them, its round-headed doorway in a broad bright brass frame (11:28; user: 「圓框也要在大一點」,
            // brighter and rounder than the dark bronze block): 9 across, its head a half circle, the ring 1.5 thick
            if (u <= DOOR_U + 1) {
                if (av > HALL_WALL_V + 1 || h < 0 || h > HALL_H + 1) return caveRock(u, x, y, z, seed);
                if (h == 0) return p.floor();
                double r = Math.sqrt(v * v + Math.max(0, h - DOOR_SPRING) * Math.max(0, h - DOOR_SPRING));
                if (av <= 4 && (h <= DOOR_SPRING || r < DOOR_R)) return Mat.AIR;
                if ((h <= DOOR_SPRING && av <= 6) || r < DOOR_R + 1.5) return Mat.BRASS;
                return p.wall();
            }
            // the hall
            if (av > HALL_WALL_V + 1 || h < -3 || h > HALL_H + 2) return caveRock(u, x, y, z, seed);
            double pr = Math.hypot(u - HALL_POOL_U, v - HALL_POOL_V);
            if (h <= 0) {
                // the round pool, its rim a bronze ring in the floor (11:32): one thin layer of water level with the
                // floor, stone under it (user: 「一層薄水就好」, not a deep pit no one climbs out of)
                if (pr < HALL_POOL_R) return h == 0 ? Mat.WATER : p.wall();
                if (pr < HALL_POOL_R + 1) return h == 0 ? Mat.BRONZE : p.wall();
                // each sluice's own small pool under its sheet, as thin
                if (h == 0) for (int[] sl : sluices)
                    if (Math.pow(u - sl[0] - 0.5, 2) + Math.pow(v - (sl[1] - 4), 2) <= 6.25) return Mat.WATER;
                if (h < 0) return p.wall();
                if (av == HALL_WALL_V - 1) return p.floorAlt();
                // worn flagstones: patches of the darker stone and of moss (user: 「地形增加一點變化」)
                double fn = noise2(x / 5.0, z / 5.0, seed + 21);
                return fn > 0.72 || hash(x, 3, z) < 0.04 ? Mat.MOSS : fn < 0.28 ? p.floorAlt() : p.floor();
            }
            if (h >= HALL_H + 1) return p.wall();                                         // the stone ceiling
            boolean eastBay = v > 0 && u >= 9 && u <= 22;                                  // the sluices' stretch of wall
            // the rock the hall was built into pushes in at its corners and under its ceiling
            if (av >= 11 && (u <= HALL_U0 + 3 || u >= CAVE_MOUTH - 4 || h >= HALL_H - 3)
                    && noise2(u / 3.0, y / 3.0 + (v > 0 ? 50 : 0), seed + 31) + (av - 11) * 0.12 + Math.max(0, h - 14) * 0.05 > 0.95)   // grows from the wall: never loose
                return caveRock(u, x, y, z, seed);
            // a raised walk one step up along both long walls (not before the sluices' pools), its edge in trim
            if (h == 1 && av >= 11 && av <= HALL_WALL_V - 1 && !eastBay && u > HALL_U0 && u < CAVE_MOUTH - 1)
                return av == 11 ? p.trim() : p.floorAlt();
            // fallen stones here and there, never on the way through, by the pool or under the sluices
            if (h == 1 && av <= 9 && hash(x, 11, z) < 0.015 && !(av <= 5 && (u <= HALL_U0 + 3 || u >= CAVE_MOUTH - 3))
                    && pr > HALL_POOL_R + 2 && !(v > 4 && u >= 8 && u <= 23)) return p.wall();
            if (av <= HALL_WALL_V - 2) return Mat.AIR;
            if (av == HALL_WALL_V - 1) {
                // pilasters standing out of the wall, a cornice under the ceiling
                if (h == HALL_H) return p.trim();
                for (int pu : HALL_PILASTERS) if (u == pu && !(eastBay && v > 0)) return p.trim();
                return Mat.AIR;
            }
            // the wall itself (av HALL_WALL_V and HALL_WALL_V + 1): two tiers of arched niches, a diamond between them
            if (av == HALL_WALL_V + 1 && !eastBay) {
                for (int bu : HALL_BAYS) if (u == bu && (h == 5 || h == 15)) return Mat.LAMP;    // a light at each niche's back
                return p.wall();
            }
            if (av == HALL_WALL_V + 1) return p.wall();
            if (h == 12) return p.band();
            if (!eastBay) for (int bu : HALL_BAYS) {
                int du = Math.abs(u - bu);
                if (du > 2) continue;
                for (int base : new int[]{4, 14}) {   // sills 3 up (2 over the raised walk): no one steps into a niche
                    int hh = h - base;
                    if (du <= 1 && hh >= 0 && (hh <= 3 || Math.hypot(du, hh - 3) < 1.6)) return Mat.AIR;
                    if (du <= 1 && hh == -1) return p.trim();
                }
                if (du + Math.abs(h - 10) <= 1) return Mat.PRISMARINE;                    // the green diamond (11:34)
            }
            return p.wall();
        });
        // the thick round frames in the wall round the three sluices where they go in (SR2 7:41:09; user: 「加牆上大圓框」)
        wallRing(f, java.util.Arrays.stream(sluices).mapToInt(a -> a[0]).toArray(), HALL_WALL_V, F + SLUICE_H, WW_RING_R, Mat.PRISMARINE, p.trim());
    }

    private static Mat caveRock(int u, int x, int y, int z, int seed) {
        double n = noise2((x + y) / 4.0, (z - y) / 4.0, seed + 6);
        int toMouth = CAVE_MOUTH - u;
        if (toMouth <= 4) {
            double t = (5 - toMouth) / 5.0;                                       // 0.2 .. 1 at the arch
            if (hash(x, y, z) < 0.28 * t) return Mat.BRICK;
            if (n > 0.72 - 0.4 * t) return Mat.CAVE_ROCK_LIGHT;
        }
        return n > 0.72 ? Mat.CAVE_ROCK_LIGHT : Mat.CAVE_ROCK;
    }

    // ------------------------------------------------------------------ module: floating island

    /**
     * Dream Land's puff-ball trees (SR2 9:47): a trunk under a round, fluffy purple crown, wisteria hanging from the
     * crown's rim. One per 8x8 cell at most, kept off the paths; null where there is no tree.
     *
     * <p>Round, not boxy (user, #91 round 3): each crown is a main ball plus two or three side lobes, its radius 2.6-3.9
     * blocks and its surface lumpy, so the edges step irregularly. A crown may reach past its own cell, so every block
     * looks at the trees of the neighbouring cells too (judging only its own cell cut crowns off flat at the cell edge).
     */
    private static Mat dreamTree(int du, int dv, int h, int cx, int cz, int R, int[][] entries, int x, int y, int z,
                                 int[] pond, int[] terrace, int tr) {
        int gx0 = Math.floorDiv(du, 8), gz0 = Math.floorDiv(dv, 8);
        Mat hang = null;
        for (int gx = gx0 - 1; gx <= gx0 + 1; gx++) for (int gz = gz0 - 1; gz <= gz0 + 1; gz++) {
            int tx = gx * 8 + 4, tz = gz * 8 + 4;
            double trr = Math.sqrt(tx * tx + tz * tz), tpath = Double.MAX_VALUE;
            for (int[] e : entries) tpath = Math.min(tpath, segDist(cx + tx, cz + tz, cx, cz, e[0], e[1]));
            // round 9: more trees (thinner and smaller kinds stand closer to the paths)
            if (hash(gx, 13, gz + R) >= 0.72 || trr <= 9 || trr >= R - 8 || tpath <= 7.0) continue;
            // the crown reaches ~6 out: keep it off the pond and clear of the terrace and its bounce flight
            if (pond != null && Math.hypot(cx + tx - pond[0], cz + tz - pond[1]) < 9.5) continue;
            if (terrace != null && Math.hypot(cx + tx - terrace[0], cz + tz - terrace[1]) < tr + 9) continue;
            // #93 round 9 ("one wisteria type repeated"): four kinds of tree. 0 the puff-ball (most), 1 a tall slender
            // spire hung with glow vines, 2 a squat glowing mushroom tree with a flat cap, 3 a small round bush tree
            int kind = hash(gx, 41, gz + R) < 0.45 ? 0 : (int) (1 + hash(gx, 43, gz + R) * 3);
            int trunk = kind == 1 ? 7 + (int) (hash(gx, 19, gz + R) * 3) : kind == 2 ? 3 + (int) (hash(gx, 19, gz + R) * 2)
                    : kind == 3 ? 2 : 4 + (int) (hash(gx, 19, gz + R) * 3);
            double rc = kind == 1 ? 1.8 + 0.5 * hash(gx, 21, gz + R) : kind == 2 ? 3.6 + 0.8 * hash(gx, 21, gz + R)
                    : kind == 3 ? 1.9 + 0.4 * hash(gx, 21, gz + R) : 2.6 + 1.3 * hash(gx, 21, gz + R);
            double hc = trunk + rc * 0.55;
            int dx = du - tx, dz = dv - tz;
            if (gx == gx0 && gz == gz0 && dx == 0 && dz == 0 && h >= 1 && h <= trunk) return Mat.LOG;
            if (kind == 1) {
                // a spire: a narrow cone of canopy from the trunk's top half up, glow vines hanging off its rim
                double rd = Math.sqrt(dx * dx + dz * dz), ht = h - trunk / 2.0, tall = trunk * 0.9 + 3;
                if (ht >= 0 && ht <= tall && rd <= rc * (1 - ht / (tall + 0.5)) + 0.6 + 0.5 * (noise2(x / 2.0, z / 2.0, 73) - 0.5)) return Mat.CHERRY;
                if (hang == null && h >= 2 && rd >= 1.5 && rd <= rc + 1.2 && hash(x, 47, z) < 0.28) {
                    double ht1 = ht + 1;
                    if (ht1 >= 0 && ht1 <= tall && rd <= rc * (1 - ht1 / (tall + 0.5)) + 0.6 + 0.5 * (noise2(x / 2.0, z / 2.0, 73) - 0.5)) hang = Mat.GLOW_VINE;
                }
                continue;
            }
            if (kind == 2) {
                // a mushroom: a flat round cap, one or two thick, with glowing spots under it
                double rd = Math.sqrt(dx * dx + dz * dz);
                double edge = rc + 0.6 * (noise2(x / 2.0, z / 2.0, 75) - 0.5);
                if ((h == trunk + 1 && rd <= edge) || (h == trunk + 2 && rd <= edge - 1.3)) return Mat.CHERRY;
                // round 10: lanterns hanging under the cap, not glowing cubes in it
                if (h == trunk && rd > 1.2 && rd <= edge - 0.6 && hash(x, 49, z) < 0.12) return Mat.HANG_LANTERN;
                continue;
            }
            if (crown(dx, dz, h, rc, hc, gx, gz, R, x, y, z)) return Mat.CHERRY;   // the Dream zone draws CHERRY as dream_canopy
            if (hang == null && dx * dx + dz * dz >= 4 && h >= 2) {
                boolean above1 = crown(dx, dz, h + 1, rc, hc, gx, gz, R, x, y + 1, z);
                // 0.41 of the rim grows a strand: two blocks each now, about as much wisteria as the old 0.5 x 1.65
                if (above1 && hash(x, 17, z) < 0.41) hang = Mat.WISTERIA_TOP;
                // the strand's tail, always under its TOP piece: the flower racemes run on from TOP's bottom edge
                // into this block (one 16x32 drawing cut in two), so a TOP without its tail would end in cut stubs
                else if (!above1 && crown(dx, dz, h + 2, rc, hc, gx, gz, R, x, y + 2, z) && hash(x, 17, z) < 0.41)
                    hang = Mat.WISTERIA;
            }
        }
        return hang;
    }

    /** Inside the lumpy crown of radius rc centred hc above the tree's foot (offset dx, dz): a ball and side lobes. */
    private static boolean crown(int dx, int dz, int h, double rc, double hc, int gx, int gz, int R, int x, int y, int z) {
        double bump = 0.9 * (noise2((x + y * 0.7) / 2.3, (z - y * 0.5) / 2.3, 71) - 0.5);
        double dy = h - hc;
        if (Math.sqrt(dx * dx + dz * dz + dy * dy * 1.7) < rc + bump) return true;
        int lobes = 2 + (int) (hash(gx, 23, gz + R) * 2);
        for (int k = 0; k < lobes; k++) {
            double a = (hash(gx, 25 + k, gz + R) + k / (double) lobes) * Math.PI * 2;
            double lr = rc * (0.55 + 0.2 * hash(gx, 29 + k, gz + R));
            double ox = Math.cos(a) * rc * 0.75, oz = Math.sin(a) * rc * 0.75, oy = -0.6 + 1.4 * hash(gx, 31 + k, gz + R);
            double ex = dx - ox, ez = dz - oz, ey = dy - oy;
            if (Math.sqrt(ex * ex + ez * ez + ey * ey * 1.7) < lr + bump) return true;
        }
        return false;
    }

    /**
     * A raised terrace on an island, its grass top {@code top} blocks above the island floor, and the bounce bloom at its
     * foot that flings a player up to it: centre (x, z), radius r, bloom at (bx, floor + 1, bz).
     */
    public record Ledge(String island, int x, int z, int r, int floor, int top, int bx, int bz) {}

    private final List<Ledge> ledges = new ArrayList<>();

    public List<Ledge> ledges() { return Collections.unmodifiableList(ledges); }

    /** Terrace height above the island floor: within a bounce bloom's reach (about 7 blocks of rise). */
    static final int LEDGE_TOP = 5;

    /** Island spots kept flat and clear for the features: {x, z, radius}. */
    private final List<int[]> islandKeep = new ArrayList<>();

    private static double pathDist(int x, int z, int cx, int cz, int[][] entries) {
        double d = Double.MAX_VALUE;
        for (int[] e : entries) d = Math.min(d, segDist(x, z, cx, cz, e[0], e[1]));
        return d;
    }

    /**
     * A spot on the island for a feature of radius {@code r}: about {@code dist} out from the centre, {@code clear}
     * blocks off every path and every kept spot (anchors, warp pads, other features); {@code null} if none.
     */
    private int[] islandSpot(int cx, int cz, int R, int[][] entries, double dist, double r, double clear, int salt) {
        int start = (int) (hash(cx, salt, cz) * 24);
        for (int k = 0; k < 24; k++) {
            double ang = Math.toRadians((start + k) * 15 + 7);
            int x = cx + (int) Math.round(dist * Math.cos(ang)), z = cz + (int) Math.round(dist * Math.sin(ang));
            if (pathDist(x, z, cx, cz, entries) < r + clear) continue;
            boolean ok = true;
            for (int[] q : islandKeep) if (Math.hypot(x - q[0], z - q[1]) < r + q[2] + clear) { ok = false; break; }
            if (ok) return new int[]{x, z};
        }
        return null;
    }

    /**
     * A floating rock island of radius {@code R} with a grass top at {@code F}: paved paths from the centre to each
     * entry point, a ring of broken columns, shrubs and plants away from the paths, and a keel tapering to a glow.
     * Off the paths the ground is broken up: low grass mounds, broken masonry outcrops, a small pond and a raised
     * terrace with a bounce bloom at its foot; the keel's underside is lumpy, deeper in some places than others.
     * Dream Land's islands have its lilac soil under the grass.
     */
    private void island(String name, LabyrinthZone zn, int cx, int cz, int R, int F, int[][] entries) {
        ZonePalette p = ZonePalette.of(zn);
        boolean dream = zn == LabyrinthZone.DREAM;
        int D = Math.min(30, F - 40);
        int q = (int) (R * 0.5);
        int[][] anchorsAt = {{cx + q, cz - q / 2}, {cx - q, cz + q / 2}, {cx + q / 3, cz + q}};
        for (int[] a : anchorsAt) islandKeep.add(new int[]{a[0], a[1], 3});
        // the raised terrace and its bounce bloom (toward the island centre)
        int tr = R >= 36 ? 5 : 4;
        int[] t = null;
        for (double f : new double[]{0.58, 0.5, 0.66, 0.44, 0.72}) {
            t = islandSpot(cx, cz, R, entries, R * f, R >= 36 ? tr + 3 : tr + 1.5, R >= 36 ? 4 : 1.5, 91);
            if (t != null) break;
        }
        int[] bloom = null;
        if (t != null) {
            double ux = cx - t[0], uz = cz - t[1], ul = Math.max(1, Math.hypot(ux, uz));
            // the 2x2 bloom (bloom = its north-west block), its middle 2.5 out from the terrace's edge
            bloom = new int[]{(int) Math.round(t[0] + ux / ul * (tr + 2.5)) - 1, (int) Math.round(t[1] + uz / ul * (tr + 2.5)) - 1};
            islandKeep.add(new int[]{t[0], t[1], tr + 3});
            ledges.add(new Ledge(name, t[0], t[1], tr, F, LEDGE_TOP, bloom[0], bloom[1]));
        }
        int[] pond = null;
        for (double f : new double[]{0.36, 0.45, 0.3, 0.55}) {
            pond = islandSpot(cx, cz, R, entries, R * f, 3, R >= 36 ? 3 : 2, 93);
            if (pond != null) break;
        }
        if (pond != null) islandKeep.add(new int[]{pond[0], pond[1], 4});
        final int[] T = t, B = bloom, P = pond;
        modules.add(new Module(name, zn, "island", cx - R, F - D, cz - R, cx + R, F + 9, cz + R));
        add(cx - R - 3, F - (int) (D * 1.3) - 2, cz - R - 3, cx + R + 3, F + 9, cz + R + 3, (x, y, z) -> {
            int du = x - cx, dv = z - cz, h = y - F;
            double rr = Math.sqrt(du * du + dv * dv);
            double path = dream ? dreamPath(x, z, cx, cz, entries) : pathDist(x, z, cx, cz, entries);
            // round 10: a pierced balustrade round the Sky's floating islands, on the outermost ring of the rim, open
            // where a bridge comes in. It follows the rim's line (along z where the rim runs north-south, else along
            // x); an arch wherever the post it leans on is there, else a post
            if (zn == LabyrinthZone.SKY && (h == 1 || h == 2) && islandRim(x, z, cx, cz, R, entries)) {
                boolean alongZ = Math.abs(du) >= Math.abs(dv);
                int a = alongZ ? z : x, sx = alongZ ? 0 : 1, sz = alongZ ? 1 : 0, k = Math.floorMod(a, 3), lean = k == 1 ? -1 : 1;
                boolean arch = k != 0 && islandRim(x + lean * sx, z + lean * sz, cx, cz, R, entries)
                        && (Math.abs(du + lean * sx) >= Math.abs(dv + lean * sz)) == alongZ;
                return arch ? balustrade(a, h, alongZ ? Dir.SOUTH : Dir.EAST) : Mat.PALE;
            }
            // Dream Land's rim (layered terrain): half of it a raised curved planter behind a colonnade, the other half a
            // pierced balustrade looking out over the cloud sea
            boolean planterSide = dream && angle(du, dv) < 180;
            boolean nearBloom = B != null && x >= B[0] - 2 && x <= B[0] + 3 && z >= B[1] - 2 && z <= B[1] + 3;
            boolean inPond = P != null && Math.hypot(x - P[0], z - P[1]) < 2.6 + 0.9 * noise2(x / 2.0, z / 2.0, 61);
            // ground height above F off the paths: the terrace, broken masonry, low mounds
            int g = 0;
            Mat gTop = p.ground();
            boolean free = path > 5.5 && rr > 9.5 && rr < R - 7 && !nearBloom && !inPond && (P == null || Math.hypot(x - P[0], z - P[1]) > 4.5);
            if (T != null && Math.hypot(x - T[0], z - T[1]) < tr + 0.9 * (noise2(x / 2.5, z / 2.5, 59) - 0.5)) {
                g = LEDGE_TOP;
            } else if (free && hash(x >> 2, 71, z >> 2) < 0.07 && hash(x, 72, z) < 0.6) {
                g = 1 + (hash(x, 73, z) < 0.35 ? 1 : 0);   // broken masonry blocks
                gTop = hash(x, 74, z) < 0.5 ? p.wall() : p.trim();
            } else if (planterSide && rr >= R - 4.5 && rr < R - 2.5 && path > 3.5) {
                g = 2;                                          // the curved planter's bed
            } else if (free && dream) {
                // gentle flower mounds up to 4 high that the paths wind over and between
                double n = noise2(x / 9.0, z / 9.0, 51 + R);
                g = Math.max(0, Math.min(4, (int) Math.round((n - 0.46) * 9)));
            } else if (free) {
                double n = noise2(x / 8.0, z / 8.0, 51 + R);
                g = n > 0.8 ? 2 : n > 0.64 ? 1 : 0;
            }
            if (h > 0) {
                if (rr > R - 1) return null;
                if (h <= g) {
                    if (planterSide && g == 2 && rr < R - 3.9 && rr >= R - 4.5) return h == g ? p.band() : p.trim();   // its retaining curb
                    if (h == g) return gTop;
                    if (g == LEDGE_TOP && h == 1) return p.trim();
                    return dream && gTop == p.ground() && h >= g - 2 ? Mat.SOIL : p.wall();
                }
                if (B != null && (x == B[0] || x == B[0] + 1) && (z == B[1] || z == B[1] + 1) && h == 1) return Mat.BOUNCE;
                if (inPond) return null;
                int hg = h - g;   // height above this column's ground
                double a = angle(du, dv);
                if (dream && !planterSide && rr >= R - 2 && path > 3.5) {
                    // a low curb with balusters standing on it (every other block), so nothing hangs over a gap
                    if (h == 1) return p.band();
                    if (h == 2) return ((x + z) & 1) == 0 ? p.trim() : null;
                }
                if (planterSide && rr >= R - 6.2 && rr < R - 4.8 && path > 5) {
                    double cs = nearestSlot(a, 6, 12);
                    if (lateral(rr, a, cs) < 0.8 && h <= 6) return h == 1 || h == 6 ? p.band() : p.trim();
                    if (h == 7) return p.band();
                    if (h < 7) return null;
                }
                double slot = nearestSlot(a, 15, 30);
                if (rr >= R - 6.5 && rr < R - 4.5 && lateral(rr, a, slot) < 1.0) {
                    double sx = cx + (R - 5.5) * Math.cos(Math.toRadians(slot)), sz = cz + (R - 5.5) * Math.sin(Math.toRadians(slot));
                    double sp = Double.MAX_VALUE;
                    for (int[] e : entries) sp = Math.min(sp, segDist((int) Math.round(sx), (int) Math.round(sz), cx, cz, e[0], e[1]));
                    if (sp > 7) {
                        int top = 3 + (int) (hash((int) slot, 5, R) * 5);
                        if (h <= top) return h == top ? p.band() : p.trim();
                    }
                }
                if (path < 4.5 || rr < 7.5) return null;
                if (p.canopy() != null && dream) {
                    Mat tm = dreamTree(du, dv, h, cx, cz, R, entries, x, y, z, P, T, tr);
                    if (tm != null) return tm;
                } else if (p.canopy() != null) {
                    int gx = Math.floorDiv(du, 7), gz = Math.floorDiv(dv, 7);
                    double bx = gx * 7 + 3.5, bz = gz * 7 + 3.5, brr = Math.sqrt(bx * bx + bz * bz), bpath = Double.MAX_VALUE;
                    // the whole shrub stands or none of it: judged at its centre with room for its radius
                    for (int[] e : entries) bpath = Math.min(bpath, segDist((int) Math.round(cx + bx), (int) Math.round(cz + bz), cx, cz, e[0], e[1]));
                    if (hash(gx, 11, gz + R) < 0.6 && brr > 11 && brr < R - 10 && bpath > 8.5 && clearOf(du, dv, 7, cx, cz, P, T, tr)) {
                        double d = Math.sqrt((du - bx) * (du - bx) + (dv - bz) * (dv - bz) + (h - 2) * (h - 2) * 1.6);
                        if (d < 1.9) return p.canopy();
                    }
                }
                if (hg == 1 && gTop == p.ground() && p.plant() != null && !nearBloom) {
                    double ph = hash(x, 8, z);
                    if (ph < (dream ? 0.38 : 0.3)) return p.plant();
                    if (ph < (dream ? 0.45 : 0.34)) return dream ? Mat.PURPLE_FLOWER : Mat.FERN;
                }
                return null;
            }
            double depth = -h;
            // a lumpy keel: deeper in some places than others, bulges on its flanks
            double Dc = D * (1 + 0.5 * (noise2(du / 9.0, dv / 9.0, 43 + R) - 0.5));
            if (depth > Dc) return null;
            double allowed = R * Math.pow(Math.max(0, 1 - depth / Dc), 0.8) + 2.2 * (noise2(du / 6.0, dv / 6.0 + h / 5.0, 31) - 0.5)
                    + 3.0 * (noise2(du / 11.0 + 3, dv / 11.0, 37 + R) - 0.5) * Math.min(1, depth / 4.0);
            if (h == 0) allowed = Math.max(allowed, R - 0.5);
            if (rr > allowed) return null;
            if (h == 0) {
                if (rr > allowed - 1.5) return p.trim();
                if (inPond) return Mat.WATER;
                if (g > 0) return dream && gTop == p.ground() ? Mat.SOIL : p.wall();
                if (path < 2.5) return rr < 3 ? p.inlay() : p.floor();
                return hash(du, 0, dv) < 0.35 ? p.groundAlt() : p.ground();
            }
            if (depth > Dc - 3) return rr < 3 ? p.light() : p.wallBack();
            if (rr > allowed - 1.2 && Math.floorMod(h, 7) == 3) return p.band();
            if (dream && depth < 2.5 + 1.5 * noise2(x / 3.0, z / 3.0, 63)) return Mat.SOIL;
            return depth < 3 ? p.wall() : p.wallBack();
        });
        anchor(name, anchorsAt[0][0], F, anchorsAt[0][1], 7);
        anchor(name, anchorsAt[1][0], F, anchorsAt[1][1], 7);
        anchor(name, anchorsAt[2][0], F, anchorsAt[2][1], 7);
    }

    /** Round 10: whether (x, z) is on the outermost ring of a floating island's rim, away from where its bridges come in. */
    private static boolean islandRim(int x, int z, int cx, int cz, int R, int[][] entries) {
        int du = x - cx, dv = z - cz;
        double rr = Math.sqrt(du * du + dv * dv), rim = Math.max(R + 2.2 * (noise2(du / 6.0, dv / 6.0, 31) - 0.5), R - 0.5);
        return rr <= rim && rr > rim - 1.0 && pathDist(x, z, cx, cz, entries) >= 4.5;
    }

    /**
     * Distance to Dream Land's paths, which wind: the point is swayed sideways by up to 3.5 before measuring, less so
     * near the island's centre and its entries, so the paths still meet the bridges and the middle straight.
     */
    private static double dreamPath(int x, int z, int cx, int cz, int[][] entries) {
        double toEnd = Math.hypot(x - cx, z - cz);
        for (int[] e : entries) toEnd = Math.min(toEnd, Math.hypot(x - e[0], z - e[1]));
        double amp = 3.5 * smooth01((toEnd - 6) / 10.0);
        double wx = x + amp * Math.sin(z / 7.0 + 1.3), wz = z + amp * Math.sin(x / 7.0 + 0.4);
        return pathDist((int) Math.round(wx), (int) Math.round(wz), cx, cz, entries);
    }

    /**
     * Dream Land's great amethyst basin (layered terrain): sunk 6 into the central island, ringed by curved steps one
     * high, an amethyst floor with crystals growing out of it.
     */
    private void dreamBasin(int cx, int cz, int R, int F, int[][] entries) {
        int[] b = null;
        for (double f : new double[]{0.42, 0.5, 0.34, 0.58, 0.26}) {
            for (double c : new double[]{2, 0.5}) { b = islandSpot(cx, cz, R, entries, R * f, 8, c, 97); if (b != null) break; }
            if (b != null) break;
        }
        if (b == null) throw new IllegalStateException("no room for Dream Land's amethyst basin");
        final int bx = b[0], bz = b[1];
        islandKeep.add(new int[]{bx, bz, 9});
        ZonePalette p = ZonePalette.of(LabyrinthZone.DREAM);
        add(bx - 9, F - 9, bz - 9, bx + 9, F + 10, bz + 9, (x, y, z) -> {
            double r = Math.hypot(x - bx, z - bz) + 0.5 * (noise2(x / 3.0, z / 3.0, 99) - 0.5);
            if (r >= 7.8) return null;
            int h = y - F, top = r < 3 ? -6 : Math.min(0, -6 + (int) ((r - 3) / 0.8));
            if (h > top) return h == top + 1 && r < 3 && hash(x, y, z) < 0.35 ? Mat.AMETHYST_CLUSTER : Mat.AIR;
            if (h == top) return r < 3 ? Mat.AMETHYST : top == 0 ? null : Math.floorMod((int) Math.round((r - 3) / 0.8), 2) == 0 ? p.trim() : p.band();
            if (h >= top - 2) return r < 3 ? Mat.AMETHYST : p.wall();
            return null;
        });
    }

    /** Whether the tree or shrub of the {@code cell}-wide grid cell holding (du, dv) stands clear of the pond and terrace. */
    private static boolean clearOf(int du, int dv, int cell, int cx, int cz, int[] pond, int[] terrace, int tr) {
        double tx = cx + Math.floorDiv(du, cell) * cell + cell / 2.0, tz = cz + Math.floorDiv(dv, cell) * cell + cell / 2.0;
        if (pond != null && Math.hypot(tx - pond[0], tz - pond[1]) < 7.5) return false;
        return terrace == null || Math.hypot(tx - terrace[0], tz - terrace[1]) > tr + 3.5;
    }

    /** Distance from (x, z) to the segment (ax, az)-(bx, bz). */
    static double segDist(int x, int z, int ax, int az, int bx, int bz) {
        double vx = bx - ax, vz = bz - az, wx = x - ax, wz = z - az;
        double len2 = vx * vx + vz * vz;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, (wx * vx + wz * vz) / len2));
        double px = ax + t * vx - x, pz = az + t * vz - z;
        return Math.sqrt(px * px + pz * pz);
    }

    // ------------------------------------------------------------------ module: landing

    static final int SIDE_N = 1, SIDE_E = 2, SIDE_S = 4, SIDE_W = 8;

    /** A square platform, half-size {@code N}, on an inverted stepped keel; parapet gaps on the {@code open} sides. */
    private void landing(String name, LabyrinthZone zn, int cx, int cz, int N, int F, int open) {
        ZonePalette p = ZonePalette.of(zn);
        int keel = N / 2 + 3;
        modules.add(new Module(name, zn, "landing", cx - N, F - keel, cz - N, cx + N, F + 4, cz + N));
        add(cx - N, F - keel - 1, cz - N, cx + N, F + 4, cz + N, (x, y, z) -> {
            int dx = x - cx, dz = z - cz, adx = Math.abs(dx), adz = Math.abs(dz), m = Math.max(adx, adz), h = y - F;
            if (h == 0) {
                if (m == N) return p.trim();
                if (dx == 0 || dz == 0) return p.inlay();
                return Math.floorMod(dx + dz, 2) == 0 ? p.floor() : p.floorAlt();
            }
            if (h == -1) return Mat.BRICK;
            if (h < -1) {
                int reach = N + h + 1;
                if (m > reach) return null;
                if (h == -keel || reach <= 1) return p.light();
                return m == reach ? p.wall() : p.wallBack();
            }
            boolean corner = adx == N && adz == N;
            if (corner) return h <= 3 ? p.trim() : h == 4 ? Mat.LANTERN : null;
            if (zn == LabyrinthZone.SKY && m == N && (h == 1 || h == 2)) {   // round 10: a pierced balustrade
                int side = adz == N ? (dz < 0 ? SIDE_N : SIDE_S) : (dx > 0 ? SIDE_E : SIDE_W);
                if ((open & side) != 0 && (adz == N ? adx : adz) <= 4) return Mat.AIR;
                return adz == N ? balustrade(x, h, Dir.EAST) : balustrade(z, h, Dir.SOUTH);
            }
            if (m == N && h == 1) {
                int side = adz == N ? (dz < 0 ? SIDE_N : SIDE_S) : (dx > 0 ? SIDE_E : SIDE_W);
                int lat = adz == N ? adx : adz;
                if ((open & side) != 0 && lat <= 4) return Mat.AIR;
                return Mat.PSLAB;
            }
            return h <= 4 && m < N ? Mat.AIR : null;
        });
        anchor(name, cx + N / 2, F, cz - N / 2, 3);
    }

    // ------------------------------------------------------------------ module: gate wall (puzzle and shadow doors)

    /**
     * A door wall across a corridor ({@code enclosed}: fills the whole vault) or a freestanding gate across a bridge,
     * at {@code u..u+1}, its doorway 3 wide and {@code dh} high framed in gilded stone. The doorway is left empty and
     * filled by the door mechanism: one plort door slab (3 x 3) or {@code fill} blocks in every doorway cell.
     */
    private void gateWall(String name, LabyrinthZone zn, Frame f, int u, int H, boolean enclosed, int dh, MechKind fill, String gate, int count) {
        ZonePalette p = ZonePalette.of(zn);
        module(name, zn, "gate", f, u, u + 1, -4, 4, H, H + 15);
        local(f, u, u + 1, -6, 6, H + 1, H + 16, (uu, v, y) -> {
            int av = Math.abs(v), h = y - H, layer = uu - u;
            boolean door = av <= 1 && h <= dh && !(dh >= 5 && h == dh && av == 1);
            if (door) return Mat.AIR;
            boolean inside;
            if (enclosed) {
                inside = av <= 4 && (h <= 10 || Math.sqrt(v * v + (h - 10) * (h - 10)) < 4.5);
            } else {
                inside = (av <= 3 && h <= dh + 4) || (av == 4 && h <= dh + 6);
            }
            if (!inside) return null;
            if (layer == 1) return p.wallBack();
            if ((av == 2 && h <= dh + 1) || (av <= 1 && h == dh + 1)) return Mat.BRICK;
            if (v == 0 && h == dh + 2) return p.band();
            if (!enclosed && av == 4) return h == dh + 6 ? p.band() : p.trim();
            if (h == 1) return p.trim();
            if (h == dh + 4) return p.band();
            return p.wall();
        });
        Dir axis = f.alongV(1);
        if (fill == MechKind.PLORT_DOOR) {
            mechs.add(new Mech(f.x(u, 0), H + 1, f.z(u, 0), MechKind.PLORT_DOOR, axis, gate, 0, null));
        } else if (fill != null) {   // null: the opening is left clear for a door hung elsewhere (the Shadow vaults')
            for (int v = -1; v <= 1; v++) for (int h = 1; h <= dh; h++) {
                if (dh >= 5 && h == dh && v != 0) continue;
                mechs.add(new Mech(f.x(u, v), H + h, f.z(u, v), fill, axis, gate, count, null));
            }
        }
    }

    // ------------------------------------------------------------------ module: beam puzzle

    /**
     * A light source, projectors and an orb at block height {@code y}: {@code pts[0]} the source, the last the orb,
     * the rest projectors, each pair in a straight line. Projectors start turned a quarter off their solution.
     */
    private void beamPuzzle(String gate, int y, int[]... pts) {
        Dir first = toward(pts[0], pts[1]);
        mech(pts[0][0], y, pts[0][1], MechKind.LIGHT_SOURCE, first, gate);
        for (int i = 1; i < pts.length - 1; i++) {
            Dir sol = toward(pts[i], pts[i + 1]), back = toward(pts[i], pts[i - 1]);
            Dir start = sol.clockwise();
            if (start == back) start = sol.clockwise().opposite();
            mechs.add(new Mech(pts[i][0], y, pts[i][1], MechKind.PROJECTOR, start, gate, 0, sol));
        }
        int[] o = pts[pts.length - 1];
        mech(o[0], y, o[1], MechKind.ORB, Dir.NORTH, gate);
    }

    /**
     * SR2's beam courts (user 2026-12-20): each piece of the puzzle stands on a round pedestal a block over the court, so
     * the pedestals in a row show the player where a projector goes; {@code y} is the pedestals' top. Radius 1.9: a
     * 3 x 3 with its corners rounded off, pale stone with a calcite heart.
     */
    private void beamPedestals(int y, int[]... pts) {
        // spread out (user 2026-12-20: 「投射器的位置可以分開一點」): every beam 6 or more long
        for (int[] q : pts)   // forced: the ground's open air over its paving is laid after this
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                double r = Math.hypot(a, b);
                if (r <= 1.9) force(q[0] + a, y, q[1] + b, r < 0.5 ? Mat.CALCITE : Mat.PALE);
            }
    }

    static Dir toward(int[] a, int[] b) {
        int dx = Integer.signum(b[0] - a[0]), dz = Integer.signum(b[1] - a[1]);
        if (dx != 0 && dz != 0) throw new IllegalArgumentException("beam segment not straight");
        return Dir.of(dx, dz);
    }

    /**
     * Statues that open {@code gate} together; each is fed its own species (spec 3). {@code tilt}: how far each leans
     * forward, degrees, as SR2's own does (docs STATUES.md). {@code at}: x, z and, for one that sits on the rock itself
     * with no plinth, its own y and its scale in tenths.
     */
    private void statues(String gate, Dir facing, int y, String[] species, int[] tilt, int[][] at) {
        String[] parts = new String[species.length];
        for (int i = 0; i < species.length; i++) parts[i] = species[i] + "_" + (i + 1);
        String all = String.join(",", parts);
        for (int i = 0; i < species.length; i++) {
            boolean onRock = at[i].length > 2;
            if (!onRock) block(at[i][0], y - 1, at[i][1], Mat.PALE);
            mechs.add(new Mech(at[i][0], onRock ? at[i][2] : y, at[i][1], MechKind.PLORT_STATUE, facing, gate, 0, null,
                    species[i] + "|" + parts[i] + "|" + all + (onRock ? "|" + at[i][3] / 10.0F + "|||" + tilt[i]
                            : tilt[i] == 0 ? "" : "||||" + tilt[i])));
        }
    }

    private void pod(int x, int y, int z, Dir facing) { mech(x, y, z, MechKind.TREASURE_POD, facing, ""); }

    // ------------------------------------------------------------------ zones

    /** Impossible Sky: the plaza island and the five bridges out of it (3, 4, 5, 7, 8). */
    private void sky() {
        LabyrinthZone S = LabyrinthZone.SKY;
        int F = 80;
        // user 2026-12-21 「把 grey labyrinth 完整的復刻」: SR2's whole Impossible Sky (Hub, Hub_B, Hub_C, Hub_Vista) as
        // voxels first, its OcclusionTrigger on the plaza; the plaza, bridges and mechanisms below are laid over it, so
        // the ways between the zones stay where they were (scripts/sr2/sr2_area_model.py, sr2_sky_model.bin.gz)
        sr2Sky = sr2Area(S, "sky");
        // the Twin Rainbow exit gate's platform (placeWarps), on SR2's plaza floor, a step under it
        landing("sky_plaza", S, 0, 20, 7, F + 1, SIDE_N | SIDE_E | SIDE_S | SIDE_W);   // level with SR2's plaza floor
        // 2026-12-21 (user: 舊的天空模組全拆，照 SR2 重排): the plaza island, its cypress and pods retired; the ways to the
        // other zones start where they leave SR2's Hub, on the pads sr2_area_model.py lays and joins to the Hub's
        // walked network (pad_core, pad_lava, pad_dream, pad_water), each the old bridge's outer part
        // 7: down to the Prisma Core terrace
        bridge("bridge_7_core", LabyrinthZone.CORE, new Frame(0, -104, Dir.NORTH), 78, F, CORE_FLOOR);   // mostly past the Sky now
        // 3: east to the Lava Depths' shortcut (the 8 branch leaves it at x 150)
        bridge("bridge_3_lava", S, new Frame(136, 20, Dir.EAST), 36, F, F, 0, 30);
        // 5: west to Dream Land's gate landing
        bridge("bridge_5_dream", LabyrinthZone.DREAM, new Frame(-116, 20, Dir.WEST), 40, F, LabyrinthZone.DREAM.floor);   // mostly past the Sky now
        // 4: south to the Waterworks gatehouse
        bridge("bridge_4_water", LabyrinthZone.WATER, new Frame(-10, 136, Dir.SOUTH), 31, F, 79);   // mostly past the Sky now
        // 8: the branch to the four-pipe building at the Lava / Sky border
        bridge("bridge_8_pipes", S, new Frame(150, 16, Dir.NORTH), 86, F, F);
    }

    // ------------------------------------------------------------------ L6: the Impossible Sky's landmarks

    /**
     * L6 (spec 4.3, step 10), round the plaza and its five bridges: the Twin Gordo's round island south of bridge 3,
     * the Gordo sitting on its hidden 3 x 3 return pad; the three labyrinth slimes' statues on balconies along bridge 7,
     * the avenue to the Prisma Core; the sun-and-moon Shadow door on a branch of bridge 5, a treasure island behind it;
     * the Grey Labyrinth Portal's landing beside bridge 4; white towers and two big broken arches drifting between.
     */
    private void skyLandmarks() {
        // 2026-12-21 (user: 舊的天空模組全拆，照 SR2 重排): the Twin island, the vault island, the avenue's balconies and the
        // portal platform retired; each mechanism stands at its SR2 Hub point instead (report points, mod frame), on a
        // small platform of its own (sr2Show clears SR2's voxels round it)
        LabyrinthZone S = LabyrinthZone.SKY;
        // 10: the Twin Gordo at SR2's gordotwin
        int tx = TWIN_PAD[0], tz = TWIN_PAD[2], TF = TWIN_PAD[1];
        landing("sky_twin_dais", S, tx, tz, 7, TF, SIDE_N | SIDE_E | SIDE_S | SIDE_W);
        gordoDais(tx, TF, tz, TWIN_RETURN_FLAG, TWIN_RETURN_PAD, "twin");
        // Twin, Sloomber and Shadow statues by SR2's plortswitch_twin, _sloomber and _shadow: each balcony off the walked
        // floor nearest its switch, {deck x, feet y, deck z, the way out}, out over the emptiest side
        int[][] statues = {{-22, 96, 49, 1}, {42, 108, 29, 2}, {-3, 103, 17, 2}};   // way out: 0 N, 1 E, 2 S, 3 W
        Dir[] out = {Dir.NORTH, Dir.EAST, Dir.SOUTH, Dir.WEST};
        String[] species = {"twin", "sloomber", "shadow"};
        for (int i = 0; i < 3; i++) {
            int[] st = statues[i];
            Frame sf = null;
            for (Dir d : out) {
                Frame f = new Frame(st[0], st[2], d);
                if (f.alongV(1) == out[st[3]]) { sf = f; break; }
            }
            int[] a0 = {sf.x(-4, 1), sf.z(-4, 1)}, a1 = {sf.x(4, 12), sf.z(4, 12)};   // SR2 clears over it
            sr2ClearBoxes.add(new int[]{Math.min(a0[0], a1[0]), st[1] - 1, Math.min(a0[1], a1[1]), Math.max(a0[0], a1[0]), st[1] + 6, Math.max(a0[1], a1[1])});
            statueBalcony(sf, 0, 1, st[1] - 1, species[i]);
            // the floor from the walked deck to the balcony's opening
            int H = st[1] - 1;
            local(sf, -2, 2, -3, 4, H, H + 3, (u, v, y) -> y == H ? ZonePalette.of(LabyrinthZone.SKY).floor() : Mat.AIR);
        }
        // the sun-and-moon Shadow door at SR2's labydoorshadow_bronze_0, its vault landing past it
        // (SR2's door stands at 3,46 inside the Hub's floors, where its vault would be walked round: moved to the Hub's
        // south edge, the vault out over the air)
        int VF = 79, vx = -29, vz0 = 59, vlen = 26;
        Frame vb = new Frame(vx, vz0, Dir.SOUTH);
        bridge("bridge_5_vault", S, vb, vlen, VF, VF, 0, 99);
        shadowGate("sky_sundial_door", vb, 10, VF, SKY_SUNDIAL, SKY_SUNDIAL_COUNT, true);
        int vz = vz0 + vlen + 6;
        landing("sky_shadow_vault", S, vx, vz, 6, VF, SIDE_N);
        for (int[] q : new int[][]{{vx + 4, vz + 2}, {vx - 4, vz + 2}, {vx, vz + 4}}) pod(q[0], VF + 1, q[1], Dir.NORTH);
        // the Sky's other three Shadow doors, each off SR2's portal-switch buttons toward the Hub's edge
        shadowVault("sky_vault_east", 42, 63, Dir.EAST, 24, 89, SKY_SUNDIAL_EAST, 20);
        shadowVault("sky_vault_south", 15, 83, Dir.WEST, 24, 87, SKY_SUNDIAL_SOUTH, 25);
        shadowVault("sky_vault_west", -102, -15, Dir.NORTH, 24, 75, SKY_SUNDIAL_WEST, 40);
        // where the Grey Labyrinth Portal lands
        int lx = PORTAL_LANDING[0], lz = PORTAL_LANDING[2], F = PORTAL_LANDING[1];
        landing("sky_portal_landing", S, lx, lz, 5, F, SIDE_N | SIDE_E | SIDE_S | SIDE_W);
        add(lx - 2, F, lz - 2, lx + 2, F, lz + 2, (x, y, z) -> Math.max(Math.abs(x - lx), Math.abs(z - lz)) <= 1 ? Mat.QUARTZ : Mat.CALCITE);
    }

    // ------------------------------------------------------------------ L6 P0 prototype: the Twin plaza in layers

    /**
     * P0 (SR2 footage review; the user: the Labyrinth reads as buildings set on flat ground, nest the terrain and the
     * architecture in layers). A prototype round the Twin Gordo's island and its walkway to bridge 3's temple gates,
     * before the rest of the Sky: a high terrace (F + 9) west of the island and a sunken disc (F - 9) south of it, each
     * up or down a 9-wide terrace stair with a landing every 4-5 of rise; a high crossing deck (F + 9) over the Twin
     * branch between two disc platforms climbed from bridge 3; a giant arch over the Twin branch framing the island and
     * one over bridge 3 further east; a curved high ruin wall half round the island, its gateway over the stair down;
     * every pier and wall foot flared into the cloud banks in a cloud skirt, stones drifting by; rubble round the
     * island's ruins. Every new floor is on the walkable network (each disc has an anchor), pale stone throughout so
     * the Sky's height gradient tones it.
     */
    private void twinTerraces(int tx, int tz, int TR, int F) {
        LabyrinthZone S = LabyrinthZone.SKY;
        int UP = F + 9, LO = F - 9;
        int[] plan = {4, 3, 5}, down = {-4, 3, -5};
        // the floors' places: stairs 13 long (4 up, a landing 3, 5 up), each disc 6 across its half
        Frame wSt = new Frame(tx - TR + 1, tz, Dir.WEST), sSt = new Frame(tx, tz + TR - 1, Dir.SOUTH);
        Frame nwSt = new Frame(tx - 31, 24, Dir.SOUTH), neSt = new Frame(tx + 29, 24, Dir.SOUTH);
        int[] wDisc = {tx - TR + 1 - 13 - 6, tz}, sDisc = {tx, tz + TR - 1 + 13 + 6};
        int[] nwDisc = {tx - 31, 24 + 13 + 6}, neDisc = {tx + 29, 24 + 13 + 6};
        int cz = nwDisc[1], p0 = tx - 16, p1 = tx + 16;
        // the arches' and piers' feet, each in a cloud skirt (the stone below wins over it)
        int[][] feet = {{tx - 13, 30}, {tx + 13, 30}, {tx + 48, 8}, {tx + 48, 32}, {p0, cz}, {p1, cz},
                {nwSt.x(6, 0), nwSt.z(6, 0)}, {neSt.x(6, 0), neSt.z(6, 0)}, {wSt.x(6, 0), wSt.z(6, 0)}};
        for (int[] ft : feet) cloudSkirt(ft[0], ft[1], 5.5);
        // the ruin wall south of the island: off the views of it from the south-east (45-135), its ends stubs about 6
        // high, broken right down below the stair in the middle so the view south runs out over the clouds (the user)
        // round 4 (review: from the south-east it read as one tall fluted column): split into tapering legs under
        // arches below Y58, ledges at Y60 and Y70, its top stepped
        ruinRing("sky_twin_ruin_wall", tx, tz, 25, 45, 135, F + 7, 0.4, 62, 118, F - 6, NO_GATE, 62, false, 58, 70);
        giantArch("sky_twin_arch", tx, 30, true, 36, F + 12);
        giantArch("sky_bridge3_arch", tx + 48, 20, false, 36, F + 12);
        skyDisc("sky_twin_terrace_w", wDisc[0], wDisc[1], 6, UP, new int[][]{{wDisc[0] + 6, wDisc[1]}}, 180);
        skyDisc("sky_twin_disc_s", sDisc[0], sDisc[1], 6, LO, new int[][]{{sDisc[0], sDisc[1] - 6}}, 70);
        skyDisc("sky_twin_deck_nw", nwDisc[0], nwDisc[1], 6, UP, new int[][]{{nwDisc[0], nwDisc[1] - 6}, {nwDisc[0] + 6, nwDisc[1]}}, 150);
        skyDisc("sky_twin_deck_ne", neDisc[0], neDisc[1], 6, UP, new int[][]{{neDisc[0], neDisc[1] - 6}, {neDisc[0] - 6, neDisc[1]}}, 30);
        crossingDeck("sky_twin_crossing", nwDisc[0] + 6, neDisc[0] - 6, cz, UP, p0, p1);
        terraceStair("sky_twin_stair_w", wSt, F, plan);
        terraceStair("sky_twin_stair_s", sSt, F, down);
        terraceStair("sky_twin_stair_nw", nwSt, F, plan);
        terraceStair("sky_twin_stair_ne", neSt, F, plan);
        southFrame(tx, tz + TR - 3, F);
        islandRubble(tx, tz, TR, new int[][]{{tx, tz - TR}, {tx - TR, tz}, {tx, tz + TR}});
        // a few stones drifting by the feet
        Sampler sc = new Sampler(this);
        int[][] drift = {{tx - 19, 57, 25}, {tx + 53, 55, 29}, {tx - 30, 61, tz + 19}, {tx + 33, 58, tz + 21}};
        for (int i = 0; i < drift.length; i++) {
            int[] d = drift[i];
            boolean clear = true;
            for (int dx = -4; dx <= 4 && clear; dx++) for (int dz = -4; dz <= 4 && clear; dz++)
                for (int y = d[1] - 6; y <= d[1] + 3 && clear; y++) clear = sc.at(d[0] + dx, y, d[2] + dz) == null;
            if (clear) driftStone(d[0], d[1], d[2], 90 + i);
        }
        sc.clear();
    }

    /**
     * P0: two broken pillars either side of the Twin island's south entry (6 out from (cx, cz)), 2 x 2, one 9 high and
     * one 6, their tops broken, a fallen drum against each: they frame the open view south (the user: leave the player an
     * illusion that it is wide open). Each is nudged in or out a step to stand clear on the floor.
     */
    private void southFrame(int cx, int cz, int F) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        Sampler sc = new Sampler(this);
        int[][] at = new int[2][];
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? -1 : 1;
            for (int dz : new int[]{0, -1, -2, 1}) {
                int x = cx + s * 6 + (s < 0 ? -1 : 0), z = cz + dz;
                boolean ok = true;
                for (int ax = 0; ax <= 1 && ok; ax++) for (int az = 0; az <= 1 && ok; az++) {
                    Mat fl = sc.at(x + ax, F, z + az);
                    ok = fl != null && fl.supports() && fl != Mat.WATER;
                    for (int y = F + 1; y <= F + 10 && ok; y++) { Mat m = sc.at(x + ax, y, z + az); ok = m == null || m.passable() && m != Mat.WATER; }
                }
                if (ok) { at[i] = new int[]{x, z}; break; }
            }
        }
        sc.clear();
        for (int i = 0; i < 2; i++) {
            if (at[i] == null) continue;
            int X = at[i][0], Z = at[i][1], H = i == 0 ? 9 : 6, seed = 140 + i, out = i == 0 ? -1 : 1;
            add(X - 1, F + 1, Z - 1, X + 2, F + H + 1, Z + 2, (x, y, z) -> {
                int h = y - F;
                boolean core = x >= X && x <= X + 1 && z >= Z && z <= Z + 1;
                if (!core)   // the fallen drum: a block against its outer side
                    return h == 1 && z == Z + 1 && x == (out < 0 ? X - 1 : X + 2) ? Mat.PALE : null;
                int t = H - (int) (hash(x, seed, z) * 3);
                if (h > t) return null;
                if (h == 1) return p.trim();
                if (h == t) return hash(x, seed + 2, z) < 0.5 ? Mat.PSLAB : p.trim();
                return Math.floorMod(h, 4) == 0 ? p.band() : p.wall();
            });
        }
    }

    // ------------------------------------------------------------------ L6: P0's layers rolled out over the Sky

    /** What {@link #skyLayers} put where (for the debug tools and the tests). */
    final List<String> skyLayerLog = new ArrayList<>();

    /**
     * P0 rolled out over the rest of the Sky (the user approved the Twin plaza prototype): staggered floors, a disc 9 up
     * or down a terrace stair off the main bridges' parapets; a giant arch over a bridge wherever it has gone 30 blocks
     * with nothing overhead (its temple gates count), so the walks compress and release; curved high ruin walls half
     * round the big plaza and behind the Shadow vault's island, their feet in the cloud banks. Each piece goes only
     * where its whole volume is open, so nothing built so far is cut.
     */
    private void skyLayers() {
        Sampler sc = new Sampler(this);
        // {run, u, preferred side (+v), rise}: away from the Shadow-door branches, the statues' balconies and the
        // portal landing, and only where a paved walk stays walled along half its length after the stair cuts 9 of it
        Object[][] nodes = {{"bridge_7_core", 64, -1, -9}, {"bridge_4_water", 32, 1, 9},
                {"bridge_8_pipes", 32, -1, 9}, {"bridge_8_pipes", 64, -1, -9}};
        int n = 0;
        for (Object[] nd : nodes) {
            SkyRun r = skyRun((String) nd[0]);
            if (r == null) continue;
            int u = (int) nd[1], side = (int) nd[2], dy = (int) nd[3];
            String name = "sky_layer_disc_" + n;
            if (terraceNode(sc, r, u, side, dy, name) || terraceNode(sc, r, u, -side, dy, name)) { n++; sc.clear(); }
        }
        // overhead: a giant arch over a main bridge once 30 blocks have gone by since the last gate or arch
        int a = 0;
        for (String run : new String[]{"bridge_7_core", "bridge_5_dream", "bridge_4_water", "bridge_8_pipes"}) {
            SkyRun r = skyRun(run);
            if (r == null) continue;
            List<Integer> gates = new ArrayList<>();
            for (BridgeGate g : bridgeGates) {
                int gu = r.f().u(g.x(), g.z()), gv = r.f().v(g.x(), g.z());
                if (Math.abs(gv) <= 1 && gu >= 0 && gu <= r.len()) gates.add(gu);
            }
            int last = -8;
            for (int u = 14; u <= r.len() - 10; u += 2) {
                final int uu = u;
                if (gates.stream().anyMatch(g -> Math.abs(g - uu) <= 1)) { last = u; continue; }
                int next = gates.stream().filter(g -> g > uu).min(Integer::compare).orElse(r.len() + 99);
                if (u - last >= 30 && next - u >= 16 && archNode(sc, r, u, "sky_layer_arch_" + a)) { last = u; a++; sc.clear(); }
            }
        }
        // the curved ruin walls: half round the big plaza (north-east and south-west, off its bridges and the views
        // from the Twin), and behind the Shadow vault's island (north)
        // round 2 (user: they read as tall fluted towers): low, F+8, and broken deep
        ruinArc(sc, "sky_plaza_ruin_ne", 0, 20, 34, -72, -18, 88, 70);
        ruinArc(sc, "sky_plaza_ruin_sw", 0, 20, 34, 122, 168, 88, 70);
        int VF = runFloor(32, 132, 80, LabyrinthZone.DREAM.floor);
        ruinArc(sc, "sky_vault_ruin_n", -24 - 32, -38, 26, -160, -20, VF + 8, VF - 10);
        sc.clear();
    }

    private SkyRun skyRun(String name) {
        for (SkyRun r : skyRuns) if (r.name().equals(name)) return r;
        return null;
    }

    /** True if nothing but air and cloud is at (x, y, z). */
    private static boolean open(Sampler sc, int x, int y, int z) {
        Mat m = sc.at(x, y, z);
        return m == null || m == Mat.AIR || m == Mat.CLOUD;
    }

    /**
     * A disc platform {@code dy} up or down a terrace stair off run {@code r}'s parapet at {@code u} on {@code side},
     * if the run is level there, the disc stays in the Sky's band and its whole volume is open.
     */
    private boolean terraceNode(Sampler sc, SkyRun r, int u, int side, int dy, String name) {
        Frame f = r.f();
        int H = runFloor(u, r.len(), r.f0(), r.f1());
        for (int k = -5; k <= 5; k++)
            if (u + k < 0 || u + k > r.len() || runStair(u + k, r.len(), r.f0(), r.f1()) || runFloor(u + k, r.len(), r.f0(), r.f1()) != H) return false;
        Dir out = f.alongV(side);
        Frame st = new Frame(f.x(u, 4 * side), f.z(u, 4 * side), out);
        int top = H + dy, cx = st.x(19, 0), cz = st.z(19, 0);
        LabyrinthZone S = LabyrinthZone.SKY;
        if (top < S.yMin + 1 || top > S.yMax - 3) return false;
        if (cx < S.x0 + 12 || cx > S.x1 - 12 || cz < S.z0 + 12 || cz > S.z1 - 12) return false;
        int yTop = Math.max(H, top) + 6;
        for (int uu = 2; uu <= 26; uu++) for (int vv = -8; vv <= 8; vv++) {
            int x = st.x(uu, vv), z = st.z(uu, vv);
            if (LabyrinthZone.at(x, z) != S) return false;
            for (int y = FOOT_Y; y <= yTop; y++) if (!open(sc, x, y, z)) return false;
        }
        int[] plan = dy > 0 ? new int[]{4, 3, 5} : new int[]{-4, 3, -5};
        double colAng = Math.toDegrees(Math.atan2(out.dz, out.dx)) + (hash(cx, 93, cz) < 0.5 ? 55 : -55);
        cloudSkirt(st.x(6, 0), st.z(6, 0), 5.5);
        skyDisc(name, cx, cz, 6, top, new int[][]{{st.x(13, 0), st.z(13, 0)}}, colAng);
        terraceStair(name + "_stair", st, H, plan);
        skyLayerLog.add(name + " " + r.name() + " u" + u + " side" + side + " top" + top + " at " + cx + "," + cz);
        return true;
    }

    /** A giant arch (30 wide) over run {@code r} at {@code u}, if its piers and its head are in the open. */
    private boolean archNode(Sampler sc, SkyRun r, int u, String name) {
        Frame f = r.f();
        int maxH = 0;
        for (int k = -3; k <= 3; k++) maxH = Math.max(maxH, runFloor(Math.max(0, Math.min(r.len(), u + k)), r.len(), r.f0(), r.f1()));
        int spring = maxH + 12;
        for (int s : new int[]{-1, 1}) if (LabyrinthZone.at(f.x(u, 13 * s), f.z(u, 13 * s)) != LabyrinthZone.SKY) return false;
        for (int uu = u - 3; uu <= u + 3; uu++) for (int vv = -13; vv <= 13; vv++) {
            int x = f.x(uu, vv), z = f.z(uu, vv);
            for (int y = FOOT_Y; y <= spring + 12; y++) {
                if (Math.abs(vv) <= 6 && y < spring - 1) continue;   // the bridge itself
                if (!open(sc, x, y, z)) return false;
            }
        }
        for (int s : new int[]{-1, 1}) cloudSkirt(f.x(u, 9 * s), f.z(u, 9 * s), 5.5);   // first: the piers win over it
        giantArch(name, f.x(u, 0), f.z(u, 0), f.dx == 0, 30, spring);
        skyLayerLog.add(name + " " + r.name() + " u" + u + " spring" + spring);
        return true;
    }

    /** A curved ruin wall round (cx, cz) over the longest open stretch of {@code a0}..{@code a1} (24 degrees at least). */
    private void ruinArc(Sampler sc, String name, int cx, int cz, int R, int a0, int a1, int top, int winSill) {
        int bestS = 0, bestE = -1, s = a0;
        for (int a = a0; a <= a1 + 1; a++) {
            boolean free = a <= a1;
            double c = Math.cos(Math.toRadians(a)), sn = Math.sin(Math.toRadians(a));
            for (double rr = R - 2; rr <= R + 6 && free; rr += 0.5) {
                int x = cx + (int) Math.floor(c * rr), z = cz + (int) Math.floor(sn * rr);
                if (LabyrinthZone.at(x, z) != LabyrinthZone.SKY) { free = false; break; }
                for (int y = FOOT_Y; y <= top + 2 && free; y++) free = open(sc, x, y, z);
            }
            if (!free) { if (a - 1 - s > bestE - bestS) { bestS = s; bestE = a - 1; } s = a + 1; }
        }
        if (bestE - bestS < 24) return;
        ruinRing(name, cx, cz, R, bestS + 2, bestE - 2, top, 2.4, 999, 999, 0, NO_GATE, winSill, true);
        skyLayerLog.add(name + " " + (bestS + 2) + ".." + (bestE - 2));
    }

    /** P0: a rough cone of pale stone about five across drifting in the air, its top at {@code top}. */
    private void driftStone(int X, int T, int Z, int seed) {
        add(X - 3, T - 4, Z - 3, X + 3, T, Z + 3, (x, y, z) -> {
            int h = y - T;
            double r = new double[]{2.7, 2.3, 1.7, 1.05, 0.5}[-h] + 0.5 * (noise2(x / 2.0, z / 2.0, seed) - 0.5);
            return Math.hypot(x - X, z - Z) > r ? null : h == 0 ? Mat.PALE : Mat.BRICK;
        });
    }

    /** P0: a domed bank of cloud round a stone foot at (x, z), in the cloud banks' band ({@code r} across its half). */
    private void cloudSkirt(int X, int Z, double r) {
        int b = (int) Math.ceil(r) + 2;
        add(X - b, LabyrinthLayout.CLOUD_BANK_MIN, Z - b, X + b, CLOUD_BANK_MAX, Z + b, (x, y, z) -> {
            double t = (y - CLOUD_BANK_MIN + 0.5) / (CLOUD_BANK_MAX - CLOUD_BANK_MIN + 1.0);
            double rr = Math.hypot(x - X, z - Z), reach = (r + 1.2 * (noise2(x / 2.5, z / 2.5, 95) - 0.5)) * Math.sqrt(Math.max(0, 1 - t * t));
            return rr <= reach ? Mat.CLOUD : null;
        });
    }

    /** P0: how far a pier or wall foot flares out below the cloud banks' top (0 above Y47, 3 at Y36). */
    private static double flare(int y) { return y < 47 ? (47 - y) / 3.6 : 0; }

    /** P0: the lowest any of these stones go: just over the cloud sea's safe line. */
    static final int FOOT_Y = 36;

    /** P0: no gateway in a {@link #ruinRing}. */
    static final int NO_GATE = Integer.MIN_VALUE;

    /**
     * P0: a curved ruin wall round a centre at radius {@code R} (2.5 thick) from {@code a0} to {@code a1} degrees (0
     * east, 90 south), from the cloud sea up to about {@code top0}, notched along its top with a deep break here and
     * there, and crumbling {@code endDrop} a degree over the last 14 degrees at each end, rubble lying on the broken
     * steps there. Between {@code lowA0} and {@code lowA1} degrees it is broken right down to about {@code low} (so a
     * view runs out over it). Two tiers of round-arched windows (sills {@code winSill} + 8 and - 14) and, at 90, a
     * round-topped gateway 9 wide with its sill at {@code gateSill} (none if {@link #NO_GATE}). The foot flares out in
     * the cloud banks.
     */
    private void ruinRing(String name, int cx, int cz, int R, int a0, int a1, int top0, double endDrop,
                          int lowA0, int lowA1, int low, int gateSill, int winSill) {
        ruinRing(name, cx, cz, R, a0, a1, top0, endDrop, lowA0, lowA1, low, gateSill, winSill, false);
    }

    /** As above; {@code broken}: deep breaks twice as often and half as deep again (so it reads as a ruin, not a tower). */
    private void ruinRing(String name, int cx, int cz, int R, int a0, int a1, int top0, double endDrop,
                          int lowA0, int lowA1, int low, int gateSill, int winSill, boolean broken) {
        ruinRing(name, cx, cz, R, a0, a1, top0, endDrop, lowA0, lowA1, low, gateSill, winSill, broken, NO_GATE, NO_GATE);
    }

    /**
     * As above; unless {@code splitY} is {@link #NO_GATE}, the wall does not stand as one tall curved sheet (which
     * reads as a fluted column from afar, the round-3 review): below {@code splitY} it splits into legs 10 apart along
     * it, round arches between them, the legs tapering toward the clouds; a ledge runs round its outer face at
     * {@code splitY} + 2 and at {@code ledgeY} (where the wall stands above it); and its top steps down in staggered
     * blocks, rubble on the steps.
     */
    private void ruinRing(String name, int cx, int cz, int R, int a0, int a1, int top0, double endDrop,
                          int lowA0, int lowA1, int low, int gateSill, int winSill, boolean broken, int splitY, int ledgeY) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        boolean split = splitY != NO_GATE;
        int B = R + 7, bx0 = cx + B, bx1 = cx - B, bz0 = cz + B, bz1 = cz - B;
        for (int a = a0; a <= a1; a++) {
            double c = Math.cos(Math.toRadians(a)), s = Math.sin(Math.toRadians(a));
            for (double r : new double[]{R - 2, R + 6}) {
                int x = cx + (int) Math.floor(c * r), z = cz + (int) Math.floor(s * r);
                bx0 = Math.min(bx0, x - 1); bx1 = Math.max(bx1, x + 2); bz0 = Math.min(bz0, z - 1); bz1 = Math.max(bz1, z + 2);
            }
        }
        modules.add(new Module(name, LabyrinthZone.SKY, "bridge", bx0, FOOT_Y, bz0, bx1, top0 + 4, bz1));
        for (int a = a0; a <= a1; a += 12) cloudSkirt(cx + (int) Math.round(Math.cos(Math.toRadians(a)) * (R + 1)), cz + (int) Math.round(Math.sin(Math.toRadians(a)) * (R + 1)), 5);
        add(bx0, FOOT_Y, bz0, bx1, top0 + 4, bz1, (x, y, z) -> {
            double dx = x - cx, dz = z - cz, rr = Math.hypot(dx, dz), ang = Math.toDegrees(Math.atan2(dz, dx));
            if (ang < a0 - 180) ang += 360;
            if (ang < a0 || ang > a1) return null;
            double fl = flare(y), in = R - fl * 0.5, out = R + 2.5 + fl;
            boolean ledgeRow = split && (y == splitY + 2 || y == ledgeY);
            double arc = Math.toRadians(ang - 90) * (R + 1.2);
            // round 5 (the upper half read flat): over the legs the outer face stands out in layers - a cornice 2 out
            // over the arches, an arcade tier 1 out, a cornice 2 out at ledgeY (and 1 in on the inner face), then the
            // top tier set back flush with pilasters 1 out over the legs; the cornices broken here and there
            double ext = 0, inExt = 0, dLeg = 5 - Math.abs(arc - 10 * Math.round(arc / 10.0));
            if (split && y > splitY) {
                boolean gapC = noise2(arc / 4.0, y, 86) > 0.72;
                if (ledgeRow) ext = gapC ? (y == ledgeY ? 0 : 1) : 2;
                else if (y < ledgeY) ext = 1;
                else if (dLeg <= 1.5) ext = 1;
                if (y == ledgeY && !gapC) inExt = 1;
            }
            if (rr < in - inExt || rr >= out + ext) return null;
            // the top: notched, a deep break here and there, crumbling down toward both ends, broken low in the gap
            double ends = Math.max(0, a0 + 14 - ang) * endDrop + Math.max(0, ang - (a1 - 14)) * endDrop;
            double brk = broken ? (noise2(ang / 6.0, 4.5, 82) > 0.5 ? Math.min(16, (top0 - FOOT_Y) / 3) : 0)
                    : noise2(ang / 9.0, 4.5, 82) > 0.66 ? Math.min(10, (top0 - FOOT_Y) / 4) : 0;
            // split walls: the top stepped down in staggered blocks about 2 wide, 0, 4 or 8 lower
            double step = split ? 4 * (int) (hash((int) Math.floor(ang / 5.0), 97, R) * 3) : 0;
            double hi = top0 + 5 * (noise2(ang / 5.0, 1.5, 81) - 0.5) - brk - ends - step;
            double gap = Math.max(0, Math.min(1, Math.min(ang - lowA0, lowA1 - ang) / 5.0));
            int top = (int) Math.round(hi + (low - 1 + 3 * noise2(ang / 2.5, 7.5, 83) - hi) * gap);
            if (y > top + 1) return null;
            // the ledges and cornices: out from the faces, where the wall stands at least 2 above; moss on the outer
            // row in patches. The arcade tier and the pilasters are wall, cut by the openings below
            if (rr >= out || rr < in) {
                if (ledgeRow || rr < in) {
                    if (y > top - 2) return null;
                    return rr >= out + 1 && noise2(arc / 3.0, y, 87) > 0.58 ? Mat.MOSS : p.trim();
                }
                // a pilaster stops short of the top now and then, its head broken off
                if (y > top || y > ledgeY && y > top - 1 - (int) (hash((int) Math.round((arc - 5) / 10.0), 99, R) * 6)) return null;
            }
            boolean gate = gateSill != NO_GATE;
            double gr = gate ? Math.hypot(arc, Math.max(0, y - (gateSill + 6))) : 99;
            if (y == top + 1) {   // rubble on the broken steps of the ends (and a split wall's steps), never in a window or the gateway
                if (ends <= 0 && step <= 0 || gr <= 5.6 || ruinWindow(arc, top, winSill, top) != 0 || rr < in + 0.5 || rr >= out - 0.5 || hash(x, 96, z) < 0.5) return null;
                if (split && top > splitY + 2 && 5 - dLeg <= 3.4) return null;   // not over the upper arcade's bays (open, or broken open)
                double r = hash(x, 91, z);
                return r < 0.16 ? Mat.PSLAB : r < 0.27 ? stair(true, Dir.values()[(int) (hash(x, 92, z) * 4)], false) : null;
            }
            // the gateway over the stair down: round-topped, 9 wide, a pale ring round it
            if (gate && y > gateSill && Math.abs(arc) <= 4.5 && gr <= 4.5) return null;
            if (gate && y > gateSill && Math.abs(arc) <= 5.6 && gr <= 5.6) return p.trim();
            boolean face = rr < in - inExt + 1 || rr >= out + ext - 1;
            if (split && y > splitY + 2) {
                // the upper arcade: a round-headed opening 5 wide over each arch below (springing 4 under ledgeY), a
                // sill course under it and a pale ring round it; about a third of the bays broken open, the break
                // widening up through the cornice into the top
                double e = 5 - dLeg;
                int sp = ledgeY - 4;
                boolean broke = hash((int) Math.round(arc / 10.0), 98, R) < 0.34;
                if (y >= splitY + 4) {
                    boolean open = y <= sp ? e <= 2.2 : Math.hypot(e, y - sp) <= 2.4 || broke && e <= 2.2 + (y - sp) * 0.4;
                    if (open) return null;
                    if (face && y <= sp + 4 && Math.hypot(e, Math.max(0, y - sp)) <= 3.4) return p.trim();
                } else if (e <= 2.6) return p.trim();
            }
            if (split && y <= splitY && y < top) {
                // legs 10 apart along the wall, round arches between (crowns at splitY), widening downward so the legs
                // taper toward the clouds
                double d = 5 - Math.abs(arc - 10 * Math.round(arc / 10.0)), spring = splitY - 3;
                double half = 3 + (splitY - y) / 18.0;
                if (y <= spring ? d <= half : Math.hypot(d, y - spring) <= 3) return null;
                if (face && y > spring - 1 && Math.hypot(d, Math.max(0, y - spring)) <= 4.1) return p.trim();
            }
            // split walls: the top tier's windows over the bays, in step with the arcade (not ruinWindow's 12)
            int w = split ? (y > ledgeY ? bayWindow(5 - dLeg, y, ledgeY + 3, top) : 0) : ruinWindow(arc, y, winSill, top);
            if (w == 1) return null;
            if (w == 2) return p.trim();
            if (y == top) return split && noise2(arc / 3.0, 0, 85) > 0.6 ? Mat.MOSS : hash(x, 96, z) < 0.5 ? Mat.PSLAB : p.trim();
            if (face && Math.floorMod(y, 7) == 3) return p.band();
            return face ? p.wall() : p.wallBack();
        });
    }

    /**
     * P0: a {@link #ruinRing}'s round-arched windows every 12 along it in two tiers: 0 wall, 1 opening, 2 its trim. Not
     * where its wall's broken top ({@code top}) leaves less than two courses over the window's head.
     */
    /**
     * P0 round 5: a split {@link #ruinRing}'s top-tier window over a bay, {@code e} off the bay's centre: 3 wide, round
     * headed, with its sill at {@code sill}; 0 wall, 1 opening, 2 its trim. Not where the top leaves under two courses over it.
     */
    private static int bayWindow(double e, int y, int sill, int top) {
        if (top < sill + 8) return 0;
        int h = y - sill;
        if (e <= 1.1 && h >= 1 && h <= 4 || e <= 0.6 && h == 5) return 1;
        if (e <= 2.1 && (h == 0 || h >= 1 && h <= 6 && e > 1.1)) return 2;
        return 0;
    }

    private static int ruinWindow(double arc, int y, int winSill, int top) {
        int k = (int) Math.round(arc / 12.0);
        double off = arc - k * 12;
        if (k == 0) return 0;
        for (int wsill : new int[]{winSill + 8, winSill - 14}) {
            if (top < wsill + 8) continue;
            int h = y - wsill;
            if (Math.abs(off) <= 1.5 && h >= 1 && h <= 4 || Math.abs(off) <= 0.6 && h == 5) return 1;
            if (Math.abs(off) <= 2.5 && (h == 0 || h >= 1 && h <= 6 && Math.abs(off) > 1.5)) return 2;
        }
        return 0;
    }

    /**
     * P0: a giant arch standing in the clouds across a walkway at (cx, cz): its opening {@code span} wide (its piers
     * either side of the walkway, along x if {@code alongX}), its round head springing at {@code spring}, 3 thick, the
     * piers flaring into the cloud banks.
     */
    private void giantArch(String name, int cx, int cz, boolean alongX, int span, int spring) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        double rin = span / 2.0 - 7, rout = span / 2.0 - 4.5;
        int ext = span / 2 + 4;
        int x0 = alongX ? cx - ext : cx - 5, x1 = alongX ? cx + ext : cx + 5, z0 = alongX ? cz - 5 : cz - ext, z1 = alongX ? cz + 5 : cz + ext;
        modules.add(new Module(name, LabyrinthZone.SKY, "bridge", x0, FOOT_Y, z0, x1, spring + (int) rout + 1, z1));
        add(x0, FOOT_Y, z0, x1, spring + (int) rout + 1, z1, (x, y, z) -> {
            double a = alongX ? x - cx : z - cz, t = Math.abs(alongX ? z - cz : x - cx), fl = flare(y);
            if (y >= spring) {
                double d = Math.hypot(a, y - spring);
                if (t > 1 || d < rin || d >= rout) return null;
                if (Math.abs(a) < 0.6 && d >= rout - 1.3) return Mat.KEYSTONE;
                return d < rin + 1 || d >= rout - 1 ? p.trim() : t == 0 ? p.wallBack() : p.wall();
            }
            double aa = Math.abs(a);
            if (t > 1 + fl || aa < rin - fl || aa >= rout + fl) return null;
            if (y == spring - 1) return p.trim();
            boolean edge = aa < rin + 1 || aa >= rout - 1 || t >= 1;
            if (edge && Math.floorMod(y, 7) == 3) return p.band();
            return edge ? p.wall() : p.wallBack();
        });
    }

    /** P0: whether (x, z) is on the outermost ring of a disc platform. */
    private static boolean discRim(int x, int z, int cx, int cz, int R) {
        double rr = Math.hypot(x - cx, z - cz);
        return rr <= R + 0.5 && rr > R - 0.5;
    }

    /**
     * P0: a round disc platform floating at {@code top}: paving in rings, a pale rim and a pierced balustrade round it
     * (open 9 wide at each of {@code opens}, where a stair or deck comes in), a tapering keel under it with a light at
     * its tip, and a broken column at {@code colAng} degrees standing in a skirt of rubble.
     */
    private void skyDisc(String name, int cx, int cz, int R, int top, int[][] opens, double colAng) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        int D = (int) (R * 1.4) + 2;
        int colX = cx + (int) Math.round(Math.cos(Math.toRadians(colAng)) * (R - 2.5)), colZ = cz + (int) Math.round(Math.sin(Math.toRadians(colAng)) * (R - 2.5));
        int colTop = 4 + (int) (hash(cx, 83, cz) * 3);
        modules.add(new Module(name, LabyrinthZone.SKY, "landing", cx - R, top - D, cz - R, cx + R, top + 4, cz + R));
        add(cx - R - 1, top - D - 1, cz - R - 1, cx + R + 1, top + 8, cz + R + 1, (x, y, z) -> {
            int du = x - cx, dv = z - cz, h = y - top;
            double rr = Math.hypot(du, dv);
            if (rr > R + 0.5) return null;
            if (h > 0) {
                int cdx = Math.abs(x - colX), cdz = Math.abs(z - colZ);
                if (cdx + cdz <= 1 && h <= colTop - (cdx + cdz) * (1 + (int) (hash(x, 84, z) * 2)))
                    return h == colTop ? Mat.PSLAB : cdx + cdz == 0 ? p.wallBack() : p.wall();
                double cr = Math.hypot(x - colX, z - colZ);
                if (h == 1 && cdx + cdz > 1 && cr <= 2.9 + 0.9 * (noise2(x / 1.5, z / 1.5, 85) - 0.5) && rr < R - 1.5) {
                    double r = hash(x, 86, z);
                    return r < 0.42 ? Mat.PSLAB : r < 0.68 ? stair(true, Dir.values()[(int) (hash(x, 87, z) * 4)], false) : r < 0.78 ? Mat.PALE : null;
                }
                if ((h == 1 || h == 2) && discRim(x, z, cx, cz, R)) {
                    for (int[] o : opens) if (Math.hypot(x - o[0], z - o[1]) < 4.6) return Mat.AIR;
                    boolean alongZ = Math.abs(du) >= Math.abs(dv);
                    int a = alongZ ? z : x, sx = alongZ ? 0 : 1, sz = alongZ ? 1 : 0, k = Math.floorMod(a, 3), lean = k == 1 ? -1 : 1;
                    boolean leanOpen = false;
                    for (int[] o : opens) if (Math.hypot(x + lean * sx - o[0], z + lean * sz - o[1]) < 4.6) leanOpen = true;
                    boolean arch = k != 0 && !leanOpen && discRim(x + lean * sx, z + lean * sz, cx, cz, R)
                            && (Math.abs(du + lean * sx) >= Math.abs(dv + lean * sz)) == alongZ;
                    return arch ? balustrade(a, h, alongZ ? Dir.SOUTH : Dir.EAST) : Mat.PALE;
                }
                return h <= 4 ? Mat.AIR : null;
            }
            if (h == 0) {
                if (rr > R - 0.5) return p.trim();
                if (rr < 1.5) return p.inlay();
                return ((int) (rr / 2)) % 2 == 0 ? Mat.PAVE : Mat.PAVE_ALT;
            }
            if (h == -1) return Mat.BRICK;
            double depth = -h;
            double allowed = R * Math.pow(Math.max(0, 1 - depth / D), 0.8) + 1.6 * (noise2(du / 4.0, dv / 4.0 + h / 4.0, 88) - 0.5);
            if (h == -2) allowed = Math.max(allowed, R - 0.5);
            if (rr > allowed) return null;
            if (depth >= D - 1.5 && rr < 1.5) return p.light();
            if (rr > allowed - 1.2 && Math.floorMod(h, 5) == 2) return p.band();
            return depth < 3 ? p.wall() : p.wallBack();
        });
        anchor(name, cx, top, cz, 3);
    }

    /**
     * P0: a high deck crossing over a walkway along z = {@code zc} from x0 to x1 at {@code top}, 7 wide between
     * pierced balustrades, carried on one wide arch between piers at {@code p0} and {@code p1} (its crown just under
     * the deck, so the walkway below keeps its headroom), the piers flaring into the cloud banks.
     */
    private void crossingDeck(String name, int x0, int x1, int zc, int top, int p0, int p1) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        Frame f = new Frame(x0, zc, Dir.EAST);
        int len = x1 - x0;
        double half = (p1 - p0) / 2.0, mid = (p0 + p1) / 2.0;
        module(name, LabyrinthZone.SKY, "bridge", f, 0, len, -4, 4, FOOT_Y, top + 3);
        local(f, 0, len, -8, 8, FOOT_Y, top + 4, (u, v, y) -> {
            int x = x0 + u, av = Math.abs(v), h = y - top;
            double fl = flare(y);
            boolean pier = Math.abs(x - p0) <= 2 + fl || Math.abs(x - p1) <= 2 + fl;
            if (av <= 3 && h >= 0) {
                if (h == 0) return v == 0 || Math.floorMod(u, 8) == 0 ? p.inlay() : p.floor();
                return h <= 4 ? Mat.AIR : null;
            }
            if (av == 4 && h >= 0) {
                if (h == 0) return p.trim();
                return h <= 2 ? balustrade(u, h, f.alongU(1)) : null;
            }
            if (av <= 4 && (h == -1 || h == -2)) return h == -1 ? Mat.BRICK : p.wallBack();
            if (h >= -2) return null;
            if (pier && av <= 2 + fl) return av >= 2 || Math.abs(x - p0) >= 2 && Math.abs(x - p1) >= 2 ? p.wall() : p.wallBack();
            if (av > 2) return null;
            if (x > p0 && x < p1) {
                double q = (x - mid) / half, arcY = top - 3 - q * q * 12;
                if (y >= arcY) return av == 2 ? p.wall() : p.wallBack();
                if (y >= arcY - 1) return p.trim();
                return null;
            }
            // beyond the piers, out to the discs: a short keel
            return y >= top - 2 - (3 - av) ? p.wallBack() : null;
        });
    }

    /**
     * P0: a terrace stair along {@code f} from u 0 (floor {@code y0}), 7 wide between pierced balustrades: {@code plan}
     * alternates a flight's rise (negative: down) and a landing's length. A wedge of masonry under it and a pier from
     * the first landing down into the clouds.
     */
    private void terraceStair(String name, Frame f, int y0, int[] plan) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        int n = 0;
        for (int i = 0; i < plan.length; i++) n += i % 2 == 0 ? Math.abs(plan[i]) : plan[i];
        int[] H = new int[n + 1], dir = new int[n + 1];
        int u = 0, y = y0, pierU = -1;
        H[0] = y0;
        for (int i = 0; i < plan.length; i++) {
            if (i % 2 == 0) for (int k = 0; k < Math.abs(plan[i]); k++) { u++; y += Integer.signum(plan[i]); H[u] = y; dir[u] = Integer.signum(plan[i]); }
            else { if (pierU < 0) pierU = u + 1 + plan[i] / 2; for (int k = 0; k < plan[i]; k++) { u++; H[u] = y; } }
        }
        int lo = y0, hi = y0;
        for (int h : H) { lo = Math.min(lo, h); hi = Math.max(hi, h); }
        final int PU = pierU, N = n;
        module(name, LabyrinthZone.SKY, "bridge", f, 0, n, -4, 4, lo - 4, hi + 4);
        local(f, 0, n, -7, 7, FOOT_Y, hi + 4, (uu, v, yy) -> {
            int av = Math.abs(v), h = yy - H[uu];
            boolean st = dir[uu] != 0;
            Dir up = f.alongU(dir[uu] >= 0 ? 1 : -1);
            if (av <= 3) {
                if (h == 0) return st ? paveStair(up) : v == 0 ? p.inlay() : p.floor();
                if (h >= 1 && h <= 4) return Mat.AIR;
            }
            if (av == 4) {
                if (h == 0) return st ? stair(true, up, false) : p.trim();
                if (h >= 1 && h <= 3) {
                    int k = Math.floorMod(uu, 3), lean = k == 1 ? uu - 1 : uu + 1;
                    boolean ok = k != 0 && lean >= 0 && lean <= N && (dir[lean] != 0) == st && (st || H[lean] == H[uu]);
                    if (!ok) return h <= (st ? 3 : 2) ? Mat.PALE : null;
                    return h == 3 ? null : balustrade(uu, h, f.alongU(1));
                }
            }
            if (av <= 4 && (h == -1 || h == -2)) return h == -1 ? Mat.BRICK : p.wallBack();
            if (h >= -2) return null;
            double fl = flare(yy);
            if (Math.abs(uu - PU) <= 1 + fl && av <= 1 + fl) return Math.abs(uu - PU) == 0 && av == 0 ? p.wallBack() : p.wall();
            return av <= 4 - (-2 - h) * 1.3 ? p.wallBack() : null;
        });
    }

    /**
     * P0: rubble round the feet of the island's broken masonry (2-3 out, never on its paths): pale slabs, a step or a
     * fallen block on the deck, so no ruin stands square on the flat floor.
     */
    private void islandRubble(int cx, int cz, int R, int[][] entries) {
        Sampler sc = new Sampler(this);
        int F = 80;
        Map<Long, Mat> rub = new HashMap<>();
        for (int x = cx - R; x <= cx + R; x++) for (int z = cz - R; z <= cz + R; z++) {
            Mat a = sc.at(x, F + 1, z), b = sc.at(x, F + 3, z);
            if (a == null || b == null || a.plant() || b.plant() || a == Mat.CYPRESS || b == Mat.CYPRESS || a == Mat.LOG || b == Mat.LEAVES) continue;
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                int nx = x + dx, nz = z + dz;
                double d = Math.hypot(dx, dz);
                if (d > 2.2 + 1.2 * noise2(nx / 1.7, nz / 1.7, 97) || Math.hypot(nx - cx, nz - cz) > R - 3) continue;
                if (pathDist(nx, nz, cx, cz, entries) < 3.5 || Math.hypot(nx - cx, nz - cz) < 7) continue;
                Mat fl = sc.at(nx, F, nz);
                if (fl == null || !fl.supports() || fl == Mat.WATER || sc.at(nx, F + 1, nz) != null) continue;
                double r = hash(nx, 98, nz);
                if (r > 0.62) continue;
                rub.put(posKey(nx, F + 1, nz), r < 0.32 ? Mat.PSLAB : r < 0.5 ? stair(true, Dir.values()[(int) (hash(nx, 99, nz) * 4)], false) : Mat.PALE);
            }
        }
        sc.clear();
        add(cx - R, F + 1, cz - R, cx + R, F + 1, cz + R, (x, y, z) -> rub.get(posKey(x, y, z)));
    }

    /**
     * A Shadow-door vault off a bridge: the bridge's parapet opened at (x0, z0) - one step back along {@code d}, a branch
     * {@code len} long from there with a gate wall across it (the doorway 3 x 4, filled with {@code count}-plort sundial
     * blocks), and a square landing at its end with two treasure pods at its far side.
     */
    private void shadowVault(String name, int x0, int z0, Dir d, int len, int F, String gate, int count) {
        LabyrinthZone S = LabyrinthZone.SKY;
        int N = 6;
        Frame f = new Frame(x0, z0, d);
        add(f.x(-1, -3), F + 1, f.z(-1, -3), f.x(-1, 3), F + 1, f.z(-1, 3), (x, y, z) -> Mat.AIR);
        int cu = len - 3 + N;
        int open = d == Dir.EAST ? SIDE_W : d == Dir.WEST ? SIDE_E : d == Dir.SOUTH ? SIDE_N : SIDE_S;
        landing(name, S, f.x(cu, 0), f.z(cu, 0), N, F, open);
        bridge("bridge_" + name, S, f, len, F, F, 0, 99);
        shadowGate(name + "_door", f, 12, F, gate, count, false);
        for (int v : new int[]{-3, 3}) pod(f.x(cu + N - 2, v), F + 1, f.z(cu + N - 2, v), f.alongU(-1));
    }

    /** A round pool sunk into an island's floor at (cx, F, cz) with a white stone rim (10:09). */
    private void pool(int cx, int F, int cz) {
        add(cx - 4, F, cz - 4, cx + 4, F + 4, cz + 4, (x, y, z) -> {
            double r = Math.hypot(x - cx, z - cz);
            if (y > F) return r < 3.5 ? Mat.AIR : null;
            return r < 2.6 ? Mat.WATER : r < 3.5 ? Mat.CALCITE : null;
        });
    }

    /**
     * The Twin Gordo's dais at the middle of its island: a 3 x 3 of white stone flush with the floor in two paved
     * rings, the nine story-portal cells hidden one block under it (they rise when the Gordo bursts, as #79's B pads
     * do), and the Gordo on top.
     */
    /**
     * A story Gordo on its round dais (white rings in the floor) over a hidden 3 x 3 return pad that rises once
     * {@code flag} is set, which the Gordo sets as it bursts; the pad is {@code padLink} and sends you home.
     */
    private void gordoDais(int cx, int F, int cz, String flag, String padLink, String species) {
        add(cx - 7, F, cz - 7, cx + 7, F, cz + 7, (x, y, z) -> {
            int dx = x - cx, dz = z - cz;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) return dx == 0 && dz == 0 ? Mat.CALCITE : Mat.QUARTZ;
            return (r >= 2.6 && r < 3.5) || (r >= 5.6 && r < 6.5) ? Mat.CALCITE : null;
        });
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            mechs.add(new Mech(cx + dx, F - 1, cz + dz, MechKind.RETURN_PAD, Dir.NORTH, flag, 0, null, dx + "," + dz + "|" + padLink));
        mechs.add(new Mech(cx, F + 1, cz, MechKind.GORDO, Dir.NORTH, flag, 0, null, species));
    }

    /**
     * The Sloomber Gordo's dais as SR2 has it (gBFserwA_E0, user 2026-12-20): a low round platform of mixed flagstones,
     * 4.5 across the middle, a darker rim, one step over the purple meadow (dream_ground.bin), the return pad's 3 x 3
     * in the middle. The same pad and Gordo mechanisms as {@link #gordoDais}.
     */
    private void sloomberDais(int cx, int F, int cz) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.DREAM);
        add(cx - 5, F, cz - 5, cx + 5, F, cz + 5, (x, y, z) -> {
            int dx = x - cx, dz = z - cz;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > 4.5) return null;
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) return dx == 0 && dz == 0 ? Mat.CALCITE : Mat.QUARTZ;
            if (r > 3.6) return p.band();
            double h = hash(x >> 1, 521, z >> 1);   // flagstones two blocks across, three greys
            return h < 0.45 ? Mat.PALE : h < 0.8 ? p.floorAlt() : p.floor();
        });
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            mechs.add(new Mech(cx + dx, F - 1, cz + dz, MechKind.RETURN_PAD, Dir.NORTH, SLOOMBER_GORDO_FLAG, 0, null, dx + "," + dz + "|" + SLOOMBER_RETURN_PAD));
        mechs.add(new Mech(cx, F + 1, cz, MechKind.GORDO, Dir.SOUTH, SLOOMBER_GORDO_FLAG, 0, null, "sloomber"));   // facing the way in from the isles (user: 「注意sloomber gordo轉向」)
    }

    /**
     * A balcony off one side ({@code s} -1 left, 1 right) of a bridge at {@code u0}: 9 long, 8 out, on a corbel with a
     * warm light under it, its parapet opened onto the deck, a 3 x 3 white plinth with a statue of {@code species}
     * three times a gate statue's size on it, facing the deck. The statue is a decoration: it starts fed (lit) and
     * opens nothing.
     */
    private void statueBalcony(Frame f, int u0, int s, int H, String species) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        local(f, u0 - 4, u0 + 4, s > 0 ? 4 : -12, s > 0 ? 12 : -4, H - 7, H + 2, (u, v, y) -> {
            int du = Math.abs(u - u0), av = Math.abs(v), h = y - H;
            if (av == 4) return h >= 1 && du <= 2 ? Mat.AIR : null;
            boolean rim = av == 12 || du == 4;
            boolean plinth = av >= 8 && av <= 10 && du <= 1;
            if (h == 0) return rim ? p.trim() : plinth && av == 9 && du == 0 ? Mat.CALCITE : p.floor();
            if (h == -1) return Mat.BRICK;
            if (h == -2) return p.wallBack();
            if (h == -3) return av <= 11 && du <= 3 ? p.wallBack() : null;
            if (h == -4) return av <= 10 && du <= 2 ? p.wallBack() : null;
            if (h == -5) return av <= 8 && du <= 1 ? p.wallBack() : null;
            if (h == -6) return av <= 6 && du == 0 ? p.wallBack() : null;
            if (h == -7) return av == 5 && du == 0 ? p.light() : null;
            if (h == 1) {
                if (plinth) return av == 9 && du == 0 ? Mat.CALCITE : Mat.QUARTZ;
                if (av == 12 && du == 4) return p.trim();
                // round 10: a pierced balustrade round the balcony instead of the slab
                if (rim) return av == 12 ? balustrade(u, 1, f.alongU(1)) : balustrade(v, 1, f.alongV(1));
                return null;
            }
            if (h == 2 && rim && !(av == 12 && du == 4)) return av == 12 ? balustrade(u, 2, f.alongU(1)) : balustrade(v, 2, f.alongV(1));
            return h == 2 && av == 12 && du == 4 ? Mat.LANTERN : null;
        });
        mechs.add(new Mech(f.x(u0, s * 9), H + 2, f.z(u0, s * 9), MechKind.PLORT_STATUE, f.alongV(-s), "", 0, null,
                species + "|" + species + "||" + AVENUE_STATUE_SCALE));
    }

    /** How much bigger than a gate statue the avenue's statues are drawn. */
    static final float AVENUE_STATUE_SCALE = 3.0F;

    /**
     * An SR2 Shadow door across a bridge at {@code u} (8:14 and its close-up): a round-topped doorway 5 wide and 6
     * high in a thick grey stone arch inside a cream ring, set in a cream wall ({@code big}: 17 wide and 17 high with
     * a golden sun and a pale crescent moon above the arch; else 15 wide and 14 high) standing on buttresses past the
     * deck's edges. The doorway is filled with {@code count}-plort sundial blocks, each showing its cell of the door
     * picture (sunburst, green emblem on the crossbar, a grille of bars), the same from both sides. Gold has set over
     * the arch and spilt across the floor both ways, and the bridge runs up to it between high walls with round-arched
     * windows.
     */
    private void shadowGate(String name, Frame f, int u, int H, String gate, int count, boolean big) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        int half = big ? 8 : 7;
        double top = big ? 9 : 7, rr = big ? 8.5 : 7.5;
        int hmax = (int) (top + rr);
        module(name, LabyrinthZone.SKY, "gate", f, u - 9, u + 1, -half, half, H - 3, H + hmax + 1);
        // the forecourt's high walls along the deck's edges, each with a round-arched window
        local(f, u - 9, u - 1, -4, 4, H + 1, H + 10, (uu, v, y) -> {
            if (Math.abs(v) != 4) return null;
            int du = uu - (u - 5), h = y - H, adu = Math.abs(du);
            if (uu == u - 1) return h == 1 || h >= 9 ? p.trim() : Mat.SKY_PILASTER;   // a pilaster beside the arch (#98's, not calcite)
            // a round-arched window 5 wide open to the sky (round 5: one big arch, not two square-looking slots),
            // under a ring of voussoirs and a keystone
            WinPart w = win(du, h - 2, 2, ARCH_ROWS);   // round 6: the wall windows' profile
            if (w == WinPart.OPEN) return Mat.AIR;
            if (w != WinPart.OFF) return winStone(w, du, f.alongU(1).dx, f.alongU(1).dz);
            if (h == 1 || h == 10) return p.trim();
            return h == 9 ? p.band() : p.wall();
        });
        // the gate wall and its arch
        local(f, u, u + 1, -half, half, H - 3, H + hmax + 1, (uu, v, y) -> {
            int av = Math.abs(v), h = y - H, layer = uu - u;
            if (h <= 0) return av >= 5 && av <= half + h ? (h == 0 ? p.trim() : p.wallBack()) : null;
            double r = Math.sqrt(v * v + Math.pow(Math.max(0, h - top), 2));
            if (r > rr) return null;
            double d = h <= 4 ? av : Math.hypot(v, h - 4);
            if (d <= 2.5) return Mat.AIR;
            // a smooth gold border following the arch (round 5: no checker over the door), and set gold pooled low
            // against the doorway's sides, running a little way up in uneven tongues
            int gs = f.x(u, 0) + 7 * f.z(u, 0);
            double run = 1 + 3.5 * noise2((v + 40) / 2.0, u * 0.37, gs);
            if (d <= 4.6) return layer == 0 && h <= run ? Mat.GOLD_FLOW : Mat.CAVE_ROCK;
            if (d <= 5.6) return layer == 0 ? Mat.GOLD_PALE : Mat.QUARTZ;
            if (r > rr - 1) return p.trim();
            if (layer == 1) return p.wallBack();
            if (big && Math.hypot(v + 5, h - 11) <= 2.05) return Mat.LIGHT_WARM;
            if (big && Math.hypot(v - 5, h - 11) <= 2.05 && Math.hypot(v - 6, h - 12) > 1.5) return Mat.LIGHT;
            return h == 1 ? p.trim() : p.wall();
        });
        // gold spilt over the deck both ways from the threshold in tongues of different lengths, streaked along the
        // way it flowed (brighter runs down their middles) and paler where it thinned out at their tips
        int seed = f.x(u, 0) * 31 + f.z(u, 0);
        local(f, u - 9, u + 7, -3, 3, H, H, (uu, v, y) -> {
            int du = uu - u, side = du < 0 ? -1 : 1;
            double d = du < 0 ? -du - 0.5 : du - 1.5;   // out from the doorway (it spans du 0-1)
            double len = 2.0 + 6.0 * noise2((v + 20) / 1.9, side * 5.3, seed) - 0.35 * Math.abs(v);
            if (d > len) return null;
            if (len - d < 1.2) return Mat.GOLD_PALE;
            return noise2((du + 20) / 3.2, (v + 20) / 0.9, seed + 1) > 0.58 ? Mat.GOLD_GLOW : Mat.GOLD_FLOW;
        });
        // the door: every cell of the 5 x 6 picture, its columns running along the frame's +x or +z
        Dir axis = f.alongV(1);
        boolean forward = axis == Dir.EAST || axis == Dir.SOUTH;
        for (int v = -2; v <= 2; v++) for (int h = 1; h <= 6; h++) {
            if ((h <= 4 ? Math.abs(v) : Math.hypot(v, h - 4)) > 2.5) continue;
            int part = (6 - h) * 5 + (forward ? v + 2 : 2 - v) + 1;
            mechs.add(new Mech(f.x(u, v), H + h, f.z(u, v), MechKind.SUNDIAL_DOOR, axis, gate, count, null, "sr2:" + part));   // the straight bars (user 2026-12-19 「只有神殿與寶石需要改網格版 其他的都用直柵欄」)
        }
    }

    // ------------------------------------------------------------------ L6: the Impossible Sky's ring wall

    /** The ring wall's centre line (spec LOOK_SPEC 0): a rectangle 6 blocks outside the Sky's body. */
    static final int WALL_W = LabyrinthZone.SKY.x0 - 6, WALL_E = LabyrinthZone.SKY.x1 + 22,   // east: out past the four-pipe building (x 144-158)
            WALL_N = LabyrinthZone.SKY.z0 - 6, WALL_S = LabyrinthZone.SKY.z1 + 6;
    /** The ring wall's foot (in the clouds) and its top course. */
    static final int WALL_FOOT = 34, WALL_TOP = 124;   // nothing solid below 34: a fall must end in the clouds
    /** Where the ring wall opened over a walkway: "side:t@deck", for the tests. */
    final List<String> wallOpenings = new ArrayList<>();
    /** The two arcade tiers' sills: the lower (5 x 6 round arches recessed one deep), the upper (3 x 5 over light sky glass). */
    static final int ARCADE_LOW = 86, ARCADE_HIGH = 100;
    /** The plinth's top course and the cornice's first course (no merlons: the top is a cornice stepping out). */
    static final int PLINTH_TOP = 62, CORNICE = WALL_TOP - 3;
    /** The thin pale copper bands, one block high and at least 10 apart. */
    static final int[] BANDS = {74, 96, 110};
    /** The wall's bays: a pilaster, a pier, a 5-wide arch, a pier. */
    static final int BAY = 8;
    /**
     * The arches' rows from the sill up (each row's width, odd). Round 6: every window in the wall has the same profile,
     * 5 wide and 5 tall under a 3-1 stepped head (a keystone over the 1), so it reads as a clean round arch.
     */
    /** The wall's and the forecourt's windows: 5 straight rows under the arch stones' row (round 6). */
    static final int ARCH_ROWS = 5;
    /**
     * The sill of the blind arches in the plinth (round 6, A2's half-embedded arches): one in every bay under the
     * windows, 5 wide; and a small one half buried in the clouds at the wall's foot between the great sunk arches.
     */
    static final int PLINTH_SILL = 52, BURIED_SILL = WALL_FOOT + 1;
    /** How far the towers reach out of the wall's line. */
    static final double TOWER_R = 6.5;

    /**
     * Encloses the Impossible Sky (LOOK_SPEC 0, NIGHT_PLAN A1-A2, frames #7, #18, #22-24): a closed wall 3 thick round
     * the zone, from the clouds up to y {@link #WALL_TOP}, in pink-cream ashlar over a darker plinth. Its inner face
     * is a two-tier arcade between pilasters every {@link #BAY}: round-headed windows 5 wide under curved arch stones
     * (round 6), recessed one deep onto smooth stone below and onto light sky glass above, and great blind arches half sunk into the clouds along its foot. Thin pale copper bands run round it at least 10 apart, a
     * cornice steps out over a row of dentils at its top, ivy hangs from under the cornice in curtains over a quarter
     * of it and thick round towers 13 across with green copper domes stand in it every 30-odd blocks. Built last of
     * the Sky: wherever a walkway already crosses the line, the wall opens over it in a round arch.
     */
    private void skyWall() {
        // every side: {fixed coordinate, from, to, inward step, along x?}
        int[][] sides = {{WALL_N, WALL_W, WALL_E, 1, 1}, {WALL_S, WALL_W, WALL_E, -1, 1},
                {WALL_W, WALL_N, WALL_S, 1, 0}, {WALL_E, WALL_N, WALL_S, -1, 0}};
        Sampler sc = new Sampler(this);
        for (int[] sd : sides) {
            int fixed = sd[0], a0 = sd[1], a1 = sd[2], in = sd[3];
            boolean alongX = sd[4] == 1;
            // walkways crossing the line: the deck height over each column (-1: none) - the highest surface on the
            // line that a person could also stand on four blocks either side (so not a ruin's ledge, nor the
            // shelves under a bridge)
            int n = a1 - a0 + 1;
            int[] deck = new int[n];
            java.util.Arrays.fill(deck, -1);
            for (int t = a0; t <= a1; t++) {
                int x = alongX ? t : fixed, z = alongX ? fixed : t;
                for (int y = 118; y >= 55 && deck[t - a0] < 0; y--) {
                    if (!standable(sc, x, y, z)) continue;
                    boolean both = true;
                    for (int side : new int[]{-4, 4}) {
                        int sx = alongX ? t : fixed + side * in, sz = alongX ? fixed + side * in : t;
                        boolean found = false;
                        for (int yy = y - 2; yy <= y + 2 && !found; yy++) found = standable(sc, sx, yy, sz);
                        both &= found;
                    }
                    if (both) deck[t - a0] = y;
                }
            }
            for (int i = 0; i < n; i++) if (deck[i] >= 0 && (i == 0 || deck[i - 1] < 0)) wallOpenings.add(fixed + ":" + (a0 + i) + "@" + deck[i]);
            // widen each crossing by 2 either side, keeping the lowest deck of the span
            int[] gate = new int[n];
            java.util.Arrays.fill(gate, -1);
            for (int i = 0; i < n; i++) {
                if (deck[i] < 0) continue;
                for (int j = Math.max(0, i - 2); j <= Math.min(n - 1, i + 2); j++)
                    gate[j] = gate[j] < 0 ? deck[i] : Math.min(gate[j], deck[i]);
            }
            // each opening's span, for its round top
            int[] gs = new int[n], ge = new int[n];
            boolean[] nearGate = new boolean[n];
            for (int i = 0; i < n; i++) {
                for (int j = Math.max(0, i - 3); j <= Math.min(n - 1, i + 3); j++) nearGate[i] |= gate[j] >= 0;
                if (gate[i] < 0) continue;
                int s = i;
                while (s > 0 && gate[s - 1] >= 0) s--;
                int e = i;
                while (e < n - 1 && gate[e + 1] >= 0) e++;
                gs[i] = s; ge[i] = e;
            }
            // columns where something already stands just in front of a face (the Terrarium's projectors, a branch
            // run up to the wall): no pilaster, relief, ivy or cloud there
            boolean[] busyIn = new boolean[n], busyOut = new boolean[n];
            for (int i = 0; i < n; i++) {
                int t = a0 + i;
                for (int off = 2; off <= 6 && !(busyIn[i] && busyOut[i]); off++) for (int y = WALL_FOOT; y <= 118; y += 2) {
                    for (int sgn = -1; sgn <= 1; sgn += 2) {
                        int x = alongX ? t : fixed + sgn * off * in, z = alongX ? fixed + sgn * off * in : t;
                        Mat m = sc.at(x, y, z);
                        if (m != null && m != Mat.CLOUD) { if (sgn > 0) busyIn[i] = true; else busyOut[i] = true; }
                    }
                }
            }
            final int[] g = gate, gS = gs, gE = ge;
            final boolean ax = alongX;
            WallFace face = (t, k, y) -> {
                int i = t - a0, o = i;
                // the span this column belongs to, or the one it flanks (its jambs and the ring's feet)
                if (g[i] < 0) {
                    o = -1;
                    for (int dj = 1; dj <= 2 && o < 0; dj++) {
                        if (i - dj >= 0 && g[i - dj] >= 0) o = i - dj;
                        else if (i + dj < g.length && g[i + dj] >= 0) o = i + dj;
                    }
                    if (o < 0) return null;
                }
                // a full round arch over the walkway (round 5, SR2 #14): straight jambs 5 up from the deck, then a
                // semicircle as wide as the opening, under a ring of voussoirs with a keystone at its crown
                double c = (gS[o] + gE[o]) / 2.0, w = (gE[o] - gS[o]) / 2.0 + 0.5, dx = i - c;
                int spring = g[(gS[o] + gE[o]) / 2] + 5;
                double d = y > spring ? Math.hypot(dx, y - spring) : Math.abs(dx);
                if (g[i] >= 0) {
                    if (y == g[i]) return Mat.PAVE;   // the walkway's paving carries on through the wall
                    if (bridgeOpen(g, gS[o], gE[o], i, y, c, w, spring)) {
                        // round 6: a curved arch stone in each step of the head, facing in, so the curve reads smooth
                        int out = dx < 0 ? -1 : 1;
                        if (y > spring && Math.abs(dx) >= 0.75 && !bridgeOpen(g, gS[o], gE[o], i, y + 1, c, w, spring)
                                && !bridgeOpen(g, gS[o], gE[o], i + out, y, c, w, spring))
                            return archStone(WinPart.R1, ax ? -out : 0, ax ? 0 : -out);
                        return Mat.AIR;
                    }
                }
                if (d <= w + 1.0 && y > Math.min(g[o], spring - 5)) {
                    if (y <= spring) return Math.abs(dx) <= w + 1.0 && Math.abs(dx) > w - 0.2 ? Mat.VOUSSOIR_Y : null;
                    return roundRingStone(dx, y - spring, ax);
                }
                return null;
            };
            Mat vine = alongX ? (in > 0 ? Mat.VINE_N : Mat.VINE_S) : (in > 0 ? Mat.VINE_W : Mat.VINE_E);
            if (alongX) {
                int z0 = fixed - 6 * in, z1 = fixed + 6 * in;
                final boolean south = fixed == WALL_S;
                add(a0, WALL_FOOT, Math.min(z0, z1), a1, WALL_TOP, Math.max(z0, z1), (x, y, z) -> {
                    int bt = south ? southViewTop(x) : WALL_TOP + 9;
                    if (y > bt + 1) return null;
                    Mat m = wallCell(x, (z - fixed) * in + 1, y, face, x - a0, nearGate, busyIn, busyOut, vine, true);
                    if (y <= bt || m == null || m == Mat.CLOUD || m.plant()) return y <= bt ? m : null;
                    double r = hash(x, 97, z);   // a few fallen blocks on the broken top
                    return r < 0.14 ? Mat.PSLAB : r < 0.22 ? stair(true, Dir.values()[(int) (hash(x, 98, z) * 4)], false) : null;
                });
            } else {
                int x0 = fixed - 6 * in, x1 = fixed + 6 * in;
                add(Math.min(x0, x1), WALL_FOOT, a0, Math.max(x0, x1), WALL_TOP, a1,
                        (x, y, z) -> wallCell(z, (x - fixed) * in + 1, y, face, z - a0, nearGate, busyIn, busyOut, vine, false));
            }
            // round towers: the corners and every 30-odd blocks, not over an opening
            int towers = Math.max(1, Math.round((a1 - a0) / 34.0f));
            for (int i = 0; i <= towers; i++) {
                int t = a0 + Math.round(i * (a1 - a0) / (float) towers);
                boolean clear = true;
                for (int j = Math.max(0, t - a0 - 10); j <= Math.min(n - 1, t - a0 + 10); j++) clear &= gate[j] < 0;
                if (alongX && fixed == WALL_S && Math.abs(t - SOUTH_VIEW_X) <= SOUTH_VIEW_HALF + 8) clear = false;   // the breach
                // nor where it would swallow something already built just inside the wall (the Terrarium's projectors)
                for (int lat = -8; lat <= 8 && clear; lat++) for (int off = 2; off <= 8 && clear; off++) {
                    int x = alongX ? t + lat : fixed + off * in, z = alongX ? fixed + off * in : t + lat;
                    for (int y = WALL_FOOT; y <= 118 && clear; y++) {
                        Mat m = sc.at(x, y, z);
                        clear = m == null || m.plant() || m == Mat.CLOUD;
                    }
                }
                if (!clear) continue;
                if (alongX) wallTower(t, fixed, in, true);
                else if (i > 0 && i < towers) wallTower(fixed, t, in, false);   // the corners came with the long sides
            }
        }
        // plants the vegetation pass laid where the wall now stands would hang in it or in the air
        for (List<int[]> list : overlay.values()) list.removeIf(e -> {
            boolean gone = inWallBand(e[0], e[2]);
            if (gone) overlayAt.remove(posKey(e[0], e[1], e[2]));
            return gone;
        });
        sc.clear();
        skyPaths();
        // cloudPillars(), distantArcades() and driftingStones() retired 2026-12-21: SR2's Hub and its Vista stand there
    }

    /**
     * Round 2 of P0 (user: 往南然後嘗試給他留一個幻象是空曠的): south of the Twin island the ring wall is breached, broken
     * right down below the island's floor for 50 blocks and stepping back up over 14 each side, so the view south from
     * the island runs out over the cloud sea to the distant arcades. The only stretch of the wall that is not closed.
     */
    static final int SOUTH_VIEW_X = 88, SOUTH_VIEW_HALF = 38;

    /** The ring wall's broken top at {@code x} in the south breach (over the wall's top outside it). */
    static int southViewTop(int x) {
        double d = Math.abs(x - SOUTH_VIEW_X);
        if (d > SOUTH_VIEW_HALF) return WALL_TOP + 9;
        double base = 60 + 6 * noise2(x / 4.0, 5.5, 141);
        double s = Math.max(0, (d - (SOUTH_VIEW_HALF - 14)) / 14.0);
        double steps = 8 * (noise2(x / 2.5, 9.5, 142) - 0.5) * Math.sin(Math.PI * Math.min(1, s));
        return (int) Math.round(base + (WALL_TOP + 1 - base) * Math.pow(s, 1.7) + steps);
    }

    /** Round 10: the small stones drifting off the Sky's island rims, {x, top y, z, island deck y}. */
    private final List<int[]> skyDebris = new ArrayList<>();

    /** Round 10: the Sky's drifting stones, {x, top y, z, island deck y} each. */
    public List<int[]> skyDebris() { return java.util.Collections.unmodifiableList(skyDebris); }

    /**
     * Round 10 (SR2's floating debris, user-approved from the footage review): two or three small stones drifting just
     * off the floating islands' rims, a little below their decks so no path is ever in their way - each a rough cone of
     * pale stone about five across (one with a broken stub of balustrade on it), only where the air around it is empty.
     */
    private void driftingStones() {
        List<Module> isl = new ArrayList<>();
        for (Module m : modules) if (m.zone() == LabyrinthZone.SKY && m.kind().equals("island") && !m.name().contains("vault")) isl.add(m);
        Sampler sc = new Sampler(this);
        int[] want = {2, 1};   // the plaza two, the Twin's island one
        for (int i = 0; i < isl.size() && i < want.length; i++) {
            Module m = isl.get(i);
            int cx = (m.x0() + m.x1()) / 2, cz = (m.z0() + m.z1()) / 2, R = (m.x1() - m.x0()) / 2, F = m.y1() - 9;
            int got = 0;
            for (int k = 0; k < 40 && got < want[i]; k++) {
                double ang = Math.toRadians(23 + k * 67.5 + i * 31);
                double d = R + 5 + hash(k, 81, i) * 3;
                int x = cx + (int) Math.round(Math.cos(ang) * d), z = cz + (int) Math.round(Math.sin(ang) * d);
                int top = F - 2 - (int) (hash(k, 82, i) * 4);
                boolean clear = true;
                for (int dx = -5; dx <= 5 && clear; dx++) for (int dz = -5; dz <= 5 && clear; dz++)
                    for (int y = top - 6; y <= F + 6 && clear; y++) clear = sc.at(x + dx, y, z + dz) == null;
                boolean apart = true;
                for (int[] o : skyDebris) apart &= Math.hypot(o[0] - x, o[2] - z) > 14;
                if (!clear || !apart) continue;
                final int X = x, Z = z, T = top, seed = k * 7 + i;
                final boolean stub = skyDebris.size() == 1;
                add(x - 3, top - 4, z - 3, x + 3, top + 2, z + 3, (xx, yy, zz) -> {
                    int dx = xx - X, dz = zz - Z, h = yy - T;
                    double rr = Math.hypot(dx, dz);
                    if (h >= 1) {   // a broken stub of balustrade along x on the second stone
                        if (!stub || dz != 0 || dx < -1 || dx > 1) return null;
                        return h == 1 ? (dx == 1 ? null : Mat.PALE) : h == 2 && dx == -1 ? Mat.PALE : h == 2 && dx == 0 ? stair(true, Dir.WEST, true) : null;
                    }
                    double r = new double[]{2.7, 2.3, 1.7, 1.05, 0.5}[-h] + 0.5 * (noise2(xx / 2.0, zz / 2.0, seed) - 0.5);
                    if (rr > r) return null;
                    return h == 0 ? Mat.PALE : Mat.BRICK;
                });
                skyDebris.add(new int[]{x, top, z, F});
                got++;
            }
        }
        sc.clear();
    }

    /**
     * The zone whose blocks a column is built in: the ring wall and the strip inside it belong to the Impossible Sky
     * (its cream courses), even where LabyrinthZone.at gives the strip to the nearest neighbouring zone. A
     * neighbour's own body keeps its own blocks.
     */
    public static LabyrinthZone blockZone(int x, int z) {
        LabyrinthZone zn = LabyrinthZone.at(x, z);
        if (zn == LabyrinthZone.SKY || zn.contains(x, z)) return zn;
        return x >= WALL_W - 9 && x <= WALL_E + 9 && z >= WALL_N - 9 && z <= WALL_S + 9 ? LabyrinthZone.SKY : zn;
    }

    /** Within 8 of the ring wall's line (its towers and cornice reach that far), where no plant laid earlier may stay. */
    static boolean inWallBand(int x, int z) {
        boolean xs = x >= WALL_W - 8 && x <= WALL_E + 8, zs = z >= WALL_N - 8 && z <= WALL_S + 8;
        return (xs && (Math.abs(z - WALL_N) <= 8 || Math.abs(z - WALL_S) <= 8))
                || (zs && (Math.abs(x - WALL_W) <= 8 || Math.abs(x - WALL_E) <= 8));
    }

    /** A solid block (not a plant or cloud) with three blocks of air or plants over it. */
    private static boolean standable(Sampler sc, int x, int y, int z) {
        Mat m = sc.at(x, y, z);
        if (m == null || m.plant() || m == Mat.CLOUD) return false;
        for (int dy = 1; dy <= 3; dy++) {
            Mat up = sc.at(x, y + dy, z);
            if (up != null && !up.plant()) return false;
        }
        return true;
    }

    @FunctionalInterface
    private interface WallFace { Mat at(int t, int k, int y); }

    /** 1 inside a round-topped arch whose rows from its sill up are {@code rows} wide, 2 on its ring, 0 off it. */
    static int arch(int dx, int r, int[] rows) {
        if (inArch(dx, r, rows)) return 1;
        for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) if (inArch(dx + a, r + c, rows)) return 2;
        return 0;
    }

    private static boolean inArch(int dx, int r, int[] rows) { return r >= 0 && r < rows.length && Math.abs(dx) * 2 < rows[r]; }

    /**
     * The stone for a ring cell of {@link #arch}: smooth under the sill, a keystone over the crown, voussoirs laid along
     * the wall ({@code alongX}: the wall runs along x) over the opening and upright beside it, so every ring reads round.
     */
    static Mat ringStone(int dx, int r, int[] rows, boolean alongX) {
        if (r < 0) return Mat.SKY_SMOOTH;
        if (inArch(dx, r - 1, rows)) return dx == 0 ? Mat.KEYSTONE : alongX ? Mat.VOUSSOIR_X : Mat.VOUSSOIR_Z;
        if (inArch(dx - 1, r, rows) || inArch(dx + 1, r, rows)) return Mat.VOUSSOIR_Y;
        return alongX ? Mat.VOUSSOIR_X : Mat.VOUSSOIR_Z;
    }

    /** The parts of a round-headed window (round 6). */
    enum WinPart { OFF, OPEN, SILL, JAMB, CROWN, KEY, R1, R2_SIDE, R2_TOP;
        boolean head() { return this == R1 || this == R2_SIDE || this == R2_TOP; }
        boolean inside() { return this == OPEN || head(); }
    }

    /**
     * One cell of a round-headed window {@code 2 hw + 1} wide (hw 1 or 2) whose {@code n} straight rows stand on its
     * sill (round 6, the 材質 session's placement): upright voussoirs up both jambs, the curved arch stones across the
     * opening's top row (r1 in both corners of a 3-wide one; r2_side and r2_top in a 5-wide one, the middle open), and
     * over them a row two wider of voussoirs laid along the wall with a keystone in the middle. Every window of a kind
     * has the same profile.
     */
    static WinPart win(int dx, int dy, int hw, int n) {
        int a = Math.abs(dx);
        if (a > hw + 1 || dy < -1 || dy > n + 1) return WinPart.OFF;
        if (dy == -1) return WinPart.SILL;
        if (dy == n + 1) return dx == 0 ? WinPart.KEY : WinPart.CROWN;
        if (a == hw + 1) return WinPart.JAMB;
        if (dy < n || a == 0) return WinPart.OPEN;
        return hw == 1 ? WinPart.R1 : a == 2 ? WinPart.R2_SIDE : WinPart.R2_TOP;
    }

    /** The stone for a window part, {@code dx} growing along ({@code tx}, {@code tz}); null for the opening. */
    static Mat winStone(WinPart w, int dx, int tx, int tz) {
        return switch (w) {
            case SILL -> Mat.SKY_SMOOTH;
            case JAMB -> Mat.VOUSSOIR_Y;
            case CROWN -> tx != 0 ? Mat.VOUSSOIR_X : Mat.VOUSSOIR_Z;
            case KEY -> Mat.KEYSTONE;
            case R1, R2_SIDE, R2_TOP -> archStone(w, dx < 0 ? tx : -tx, dx < 0 ? tz : -tz);
            default -> null;
        };
    }

    /** A curved arch stone of part {@code w} facing ({@code fx}, {@code fz}), into its opening. */
    static Mat archStone(WinPart w, int fx, int fz) {
        int f = fx > 0 ? 0 : fx < 0 ? 1 : fz > 0 ? 2 : 3;   // E W S N
        Mat[] r = w == WinPart.R1 ? new Mat[]{Mat.ARCH_R1_E, Mat.ARCH_R1_W, Mat.ARCH_R1_S, Mat.ARCH_R1_N}
                : w == WinPart.R2_SIDE ? new Mat[]{Mat.ARCH_R2S_E, Mat.ARCH_R2S_W, Mat.ARCH_R2S_S, Mat.ARCH_R2S_N}
                : new Mat[]{Mat.ARCH_R2T_E, Mat.ARCH_R2T_W, Mat.ARCH_R2T_S, Mat.ARCH_R2T_N};
        return r[f];
    }

    /** Whether a bridge opening's cell is open: under its round head, over its deck, inside its span. */
    private static boolean bridgeOpen(int[] g, int s0, int s1, int i, int y, double c, double w, int spring) {
        if (i < s0 || i > s1 || g[i] < 0 || y <= g[i]) return false;
        double d = y > spring ? Math.hypot(i - c, y - spring) : Math.abs(i - c);
        return d <= w - 0.2;
    }

    /** The same for a circular ring centred {@code dx}, {@code dy} away: upright low on its sides, along the wall above. */
    static Mat roundRingStone(double dx, double dy, boolean alongX) {
        if (Math.abs(dx) <= 0.5 && dy > 0) return Mat.KEYSTONE;
        return dy > Math.abs(dx) ? (alongX ? Mat.VOUSSOIR_X : Mat.VOUSSOIR_Z) : Mat.VOUSSOIR_Y;
    }

    /** 1 inside, 2 on the ring of the great blind arch half sunk into the clouds at the wall's foot (one every 32), else 0. */
    private static int sunkArch(int t, int y) {
        int dx = Math.floorMod(t, 32) - 16;
        double d = Math.hypot(dx, y - (WALL_FOOT + 3));
        return d <= 10.2 ? 1 : d <= 11.6 ? 2 : 0;
    }

    /**
     * One cell of the ring wall: {@code t} along it, {@code k} 2 the inner face, 1 the core, 0 the outer face, 3-7
     * standing out in front of the inner face and -1 to -5 in front of the outer one, at height {@code y}. {@code face}
     * cuts the openings over walkways.
     */
    private Mat wallCell(int t, int k, int y, WallFace face, int i, boolean[] nearGate, boolean[] busyIn, boolean[] busyOut, Mat vine,
                         boolean alongX) {
        int b = Math.floorMod(t, BAY), tx = alongX ? 1 : 0, tz = alongX ? 0 : 1;
        WinPart lw = win(b - 4, y - ARCADE_LOW, 2, ARCH_ROWS), uw = win(b - 4, y - ARCADE_HIGH, 2, ARCH_ROWS);
        int hb = Math.floorMod(t + 16, 32) - 16;   // the half-buried arch sits between two great sunk arches
        WinPart pw = win(b - 4, y - PLINTH_SILL, 2, ARCH_ROWS), bw = win(hb, y - BURIED_SILL, 1, 3);   // its foot in the cloud collar
        boolean inner = k > 2;
        int out = k > 2 ? k - 2 : k < 0 ? -k : 0;
        // the cornice: a pale course, the wall's top stepping out twice over a row of dentils, on both faces
        if (y >= CORNICE) {
            if (out == 0) return y == WALL_TOP ? Mat.SKY_SMOOTH : y == CORNICE && k != 1 ? Mat.SKY_CORNICE : Mat.ASHLAR;
            if (out == 1) return y > CORNICE ? Mat.SKY_SMOOTH : Mat.SKY_CORNICE;   // the moulding carries the dentils
            return out == 2 && y == WALL_TOP ? Mat.SKY_SLAB_TOP : null;
        }
        if (out == 0) {
            Mat open = face.at(t, k, y);
            if (open != null) return open;
            // round 6: a bay keeps both its windows whole or has none (none by an opening over a bridge)
            boolean arcade = true;
            for (int j = Math.max(0, i - b + 1); j <= Math.min(nearGate.length - 1, i - b + 7); j++) arcade &= !nearGate[j];
            if (k == 2 && arcade) {
                if (y < PLINTH_TOP) {
                    // round 6: the blind arches, smooth stone one deep behind their curved arch stones
                    for (WinPart w : new WinPart[]{pw, bw}) {
                        if (w == WinPart.OPEN) return Mat.AIR;
                        if (w != WinPart.OFF) return winStone(w, w == pw ? b - 4 : hb, tx, tz);
                    }
                    int a = sunkArch(t, y);
                    if (a == 1) return Mat.SKY_SMOOTH;
                    if (a == 2) return roundRingStone(Math.floorMod(t, 32) - 16, y - (WALL_FOOT + 3), alongX);
                }
                // round 6: every bay the same, two windows 5 wide under curved arch stones, a reveal one deep: smooth
                // stone at the back of the lower, glass at the back of the upper
                for (WinPart w : new WinPart[]{lw, uw}) {
                    if (w == WinPart.OPEN) return Mat.AIR;
                    if (w != WinPart.OFF) return winStone(w, b - 4, tx, tz);
                }
            }
            if (k == 1 && arcade) {
                if (lw.inside() || pw.inside() || bw.inside()) return Mat.SKY_SMOOTH;
                if (uw.inside()) return Mat.GLASS_SKY;
            }
            if (y < PLINTH_TOP) return Mat.SKY_COURSING;
            if (y == PLINTH_TOP && k != 1) return Mat.ASHLAR_TRIM;
            if (k != 1) for (int band : BANDS) if (y == band) return Mat.COPPER;
            return Mat.ASHLAR;
        }
        // in front of a face
        boolean busy = inner ? busyIn[i] : busyOut[i];
        if (busy || nearGate[i]) return null;
        if (y <= WALL_FOOT + 2) {
            // a collar of cloud round the wall's foot, hiding the gap over the cloud sea
            double c = noise2(t / 3.5, out * 0.8 + (inner ? 0 : 40), 77);
            return c > 0.3 + 0.09 * out + 0.12 * (y - WALL_FOOT) ? Mat.CLOUD : null;
        }
        if (out != 1) return null;
        if (b == 0 && y > PLINTH_TOP) return Mat.SKY_PILASTER;                                 // a pilaster
        if ((b == 1 || b == 7) && (y == PLINTH_TOP + 1 || y == CORNICE - 1)) return Mat.ASHLAR_TRIM;   // its base and capital
        if (y == PLINTH_TOP) return Mat.ASHLAR_TRIM;                                            // the plinth's string course
        if (!inner) return null;
        if (y < PLINTH_TOP && sunkArch(t, y) == 1) {
            // round 7: a curved arch stone in each step of the relief ring's inner edge, so the great arch reads round
            int dx = Math.floorMod(t, 32) - 16, sx = dx < 0 ? -1 : 1;
            if (dx != 0 && y > WALL_FOOT + 3 && sunkArch(t, y + 1) == 2 && sunkArch(t + sx, y) == 2)
                return archStone(WinPart.R1, -sx * tx, -sx * tz);
        }
        if (y < PLINTH_TOP && sunkArch(t, y) == 2)                                                // the sunk arch's ring, in relief
            return roundRingStone(Math.floorMod(t, 32) - 16, y - (WALL_FOOT + 3), alongX);
        return ivy(t, y, b, vine);
    }

    /**
     * Ivy (round 6, after SR2): narrow clumps 1-3 wide, not curtains. Most hang from under the cornice, 3-12 long and
     * now and then past 20, thinning at their tips; others drape over a window's head and a little down its sides, or
     * trail down beside a pilaster. Gaps of open wall between them; about 15-20% of the inner face.
     */
    private Mat ivy(int t, int y, int b, Mat vine) {
        WinPart lo = win(b - 4, y - ARCADE_LOW, 2, ARCH_ROWS), hi = win(b - 4, y - ARCADE_HIGH, 2, ARCH_ROWS);
        if (lo.inside() || hi.inside()) return null;
        boolean ring = lo != WinPart.OFF || hi != WinPart.OFF;   // only the draped heads below cover a window's ring
        int sd = 90 + vine.ordinal();
        // from the cornice: a clump in most runs of 4 columns, 1-3 wide, each column its own length (a ragged foot)
        int cell = Math.floorDiv(t, 4);
        if (!ring && hash(cell, 17, sd) < 0.9) {
            int w = 1 + (int) (hash(cell, 15, sd) * 3), c0 = cell * 4 + (int) (hash(cell, 16, sd) * (5 - w));
            if (t >= c0 && t < c0 + w) {
                double h = hash(t, 18, sd);
                // down to the upper windows' heads; beside a window (by its jamb) a long strand may go on to the band
                int floor = b == 1 || b == 7 ? BANDS[1] + 1 : ARCADE_HIGH + ARCH_ROWS + 2;
                int len = 5 + (int) (h * 9 + (hash(cell, 19, sd) < 0.5 ? 4 + hash(t, 20, sd) * 22 : 0)), d = CORNICE - 1 - y;
                len = Math.min(len, CORNICE - floor);
                if (d >= 0 && d < len) return d < len - 2 || hash(t, y, sd) < 0.5 ? vine : null;
            }
        }
        // a small clump over some windows' heads, 2-3 wide to one side of the keystone, a row or two above the crown
        // with a column or two dangling one more over it
        for (int sill : new int[]{ARCADE_LOW, ARCADE_HIGH}) {
            int crown = sill + ARCH_ROWS + 1, bay = Math.floorDiv(t, BAY), dx = b - 4;
            if (hash(bay, sill, sd) > 0.8) continue;
            int side = hash(bay, sill + 1, sd) < 0.5 ? -1 : 1, w = 2 + (int) (hash(bay, sill + 2, sd) * 3);
            int from = side < 0 ? -w : 0, to = side < 0 ? 0 : w;   // from the keystone out to one side
            if (dx < from || dx > to) continue;
            int tall = 1 + (int) (hash(t, sill + 3, sd) * 3.4);   // 1-4 rows down from crown + 3
            if (y <= crown + 3 && y > crown + 3 - tall) return vine;
        }
        return null;
    }

    /**
     * A thick round tower 13 across standing in the ring wall at (cx, cz) (LOOK_SPEC 0, frames #7, #18): pink-cream
     * ashlar over the wall's plinth with the wall's thin copper bands, two tiers of round-arched windows facing in and
     * to the sides, a cornice stepping out under a drum and a green copper dome with a pale finial.
     */
    private void wallTower(int cx, int cz, int in, boolean alongX) {
        double R = TOWER_R;
        int capY = WALL_TOP + 8;
        double ax = alongX ? 0 : in, az = alongX ? in : 0;   // the inward direction
        add(cx - 8, WALL_FOOT, cz - 8, cx + 8, capY + 10, cz + 8, (x, y, z) -> {
            double dx = x - cx, dz = z - cz, r = Math.sqrt(dx * dx + dz * dz);
            if (y > capY) {
                int h = y - capY;
                if (h <= 2) return r <= R - 1 ? (h == 2 ? Mat.ASHLAR_TRIM : Mat.ASHLAR) : null;   // the drum
                double dome = Math.sqrt(Math.max(0, (R - 1) * (R - 1) - Math.pow(h - 2, 2) * 1.5));
                if (r <= dome) return Mat.COPPER_ROOF;
                return r < 0.7 && h <= 9 ? Mat.ASHLAR_TRIM : null;   // the finial
            }
            if (y == WALL_FOOT && r <= R + 1.5) return Mat.CLOUD;
            if (y <= WALL_FOOT + 2 && r > R && r <= R + 3 && noise2(x / 2.5, z / 2.5, 79) > 0.35 + 0.12 * (y - WALL_FOOT)) return Mat.CLOUD;
            // the cornice: two courses stepping out over dentils
            if (y >= capY - 2) {
                if (r <= R) return y == capY ? Mat.SKY_SMOOTH : y == capY - 2 ? Mat.SKY_CORNICE : Mat.ASHLAR;
                if (r <= R + 1) return y > capY - 2 ? Mat.SKY_SMOOTH : Mat.SKY_CORNICE;
                return null;
            }
            if (r > R) return null;
            boolean shell = r > R - 1.3;
            // a window in each arcade tier straight out of the drum's flat facing in (round 5: square to the grid, so
            // its stepped round head reads clean), a ring of voussoirs round it
            int along = (int) Math.round(dx * ax + dz * az), dl = (int) Math.round(dx * az - dz * ax);
            if (along >= (int) R - 1) {
                for (int sill : new int[]{PLINTH_SILL, ARCADE_LOW, ARCADE_HIGH}) {
                    // round 6: 3 wide and 4 tall under two r1 arch stones, a reveal one deep, glass behind (a blind
                    // arch in the plinth, smooth stone behind)
                    WinPart w = win(dl, y - sill, 1, 4);
                    Mat back = sill == PLINTH_SILL ? Mat.SKY_SMOOTH : Mat.GLASS_SKY;
                    if (w == WinPart.OPEN) return along >= (int) R ? Mat.AIR : back;
                    if (w.head()) return along >= (int) R ? winStone(w, dl, (int) Math.round(az), (int) Math.round(-ax)) : back;
                    if (w != WinPart.OFF && shell) return winStone(w, dl, (int) Math.round(az), (int) Math.round(-ax));
                }
            }
            if (!shell) return Mat.SKY_SMOOTH;
            if (y < PLINTH_TOP) return Mat.SKY_COURSING;
            if (y == PLINTH_TOP) return Mat.ASHLAR_TRIM;
            for (int band : BANDS) if (y == band) return Mat.COPPER;
            return Mat.ASHLAR;
        });
    }

    // ------------------------------------------------------------------ L6 routes: the jetpack deck chain and the wheel window

    /**
     * The Starlight route's jetpack hop (SR2 8:04:42, unverified against more footage): a side branch off bridge 4's west parapet.
     * Free-standing round shafts rise out of the cloud sea along the south wall's inner face, each carrying a wide round
     * deck like a mushroom cap: grey-blue paving, a low pale curb round its rim (open toward its neighbours), a bronze
     * band round its edge and a stepped collar under it (a pink copper band, then a bronze ring) down to the shaft.
     * The decks climb from the bridge to under the {@link #skyWheelWindow wheel window} (8:04:42: vined round decks with
     * bronze rims over the cloud sea along a tower wall, the round window over them, a projector's beam among them);
     * the third carries a Radiant Projector, decoration only (user: not a puzzle for now). {cx, cz, R, top}; gaps 3-4
     * blocks, 3 up each hop. Where the chain leads past the last deck no SR2 frame shows yet: it ends there.
     */
    static final int[][] HOP_DECKS = {{-22, 128, 4, 90}, {-33, 131, 4, 90}, {-44, 128, 5, 90}, {-56, 131, 4, 90},
            {-68, 128, 4, 90}, {-72, 139, 5, 90}};
    /**
     * The deck chain's beam puzzle (coordinator, from the old video's 29070-29121: the projectors' beam carried deck to
     * deck to the round door, the garden behind it): every deck at y 90 so the beam runs level at y 92 (a projector's
     * lens is its upper half). The light source stands on a pillar on bridge 4's west parapet; a projector on each deck
     * passes it on west along z 130 (they start turned the wrong way: the player turns them); the fifth turns it south
     * to the last deck, where the last, aimed up, throws it into the orb over the wheel window, which opens it.
     * {x, z, facing it starts at, the facing that solves it}; the last is aimed up.
     */
    static final int SKY_BEAM_Z = 130, SKY_BEAM_SRC_X = -14;
    static final Object[][] HOP_BEAM = {{-22, SKY_BEAM_Z, Dir.NORTH, Dir.WEST}, {-33, SKY_BEAM_Z, Dir.SOUTH, Dir.WEST},
            {-44, SKY_BEAM_Z, Dir.EAST, Dir.WEST}, {-56, SKY_BEAM_Z, Dir.NORTH, Dir.WEST}, {-70, SKY_BEAM_Z, Dir.WEST, Dir.SOUTH},
            {-70, 143, Dir.NORTH, Dir.NORTH}};
    /** The orb over the wheel window, the beam's end: above the window's moulding, in front of the wall's face. */
    static final int SKY_ORB_Y = 113;
    /** The garden behind the wheel window (SR2 29122): a round terrace over the clouds, its floor level with the threshold. */
    static final int GARDEN_X = -70, GARDEN_Z = 166, GARDEN_FLOOR = 97;
    static final double GARDEN_R = 17;
    /**
     * The wheel window's centre on the south wall (x, y): behind the last deck, between the towers at x -90 and -54,
     * its foot level with the deck's curb (8:04:42: the window stands down among the decks, not over them).
     */
    static final int WHEEL_X = -70, WHEEL_Y = 104;
    /** The wheel window's radius to its bronze rim (8 spokes inside, a hub and an inner ring). */
    static final double WHEEL_R = 7.5;

    private void skyHopChain() {
        // the branch's mouth: a 3-wide gap in bridge 4's west parapet, opposite the first deck
        SkyRun b4 = skyRun("bridge_4_water");
        if (b4 != null) {
            int u = b4.f().u(HOP_DECKS[0][0], HOP_DECKS[0][1]), H = runFloor(u, b4.len(), b4.f0(), b4.f1());
            local(b4.f(), u - 1, u + 1, 4, 4, H + 1, H + 4, (uu, v, y) -> Mat.AIR);
        }
        for (int i = 0; i < HOP_DECKS.length; i++) {
            int[] d = HOP_DECKS[i];
            int[] prev = i > 0 ? HOP_DECKS[i - 1] : new int[]{-12, HOP_DECKS[0][1]};
            int[] next = i + 1 < HOP_DECKS.length ? HOP_DECKS[i + 1] : null;
            hopDeck("sky_hop_deck_" + i, d[0], d[1], d[2], d[3], prev, next, false);
        }
        // the beam puzzle: the light source on its pillar on the parapet, a projector on each deck, the orb over the window
        int top = HOP_DECKS[0][3], foot = b4 != null ? runFloor(b4.f().u(SKY_BEAM_SRC_X, SKY_BEAM_Z), b4.len(), b4.f0(), b4.f1()) + 1 : top - 8;
        add(SKY_BEAM_SRC_X, foot, SKY_BEAM_Z, SKY_BEAM_SRC_X, top, SKY_BEAM_Z, (x, y, z) -> y == top || y == foot ? Mat.ASHLAR_TRIM : Mat.SKY_PILASTER);
        mechs.add(new Mech(SKY_BEAM_SRC_X, top + 1, SKY_BEAM_Z, MechKind.LIGHT_SOURCE, Dir.WEST, SKY_WHEEL_GATE));
        for (int i = 0; i < HOP_BEAM.length; i++) {
            Object[] b = HOP_BEAM[i];
            boolean up = i == HOP_BEAM.length - 1;
            mechs.add(new Mech((int) b[0], top + 1, (int) b[1], MechKind.PROJECTOR, (Dir) b[2], SKY_WHEEL_GATE, 0, (Dir) b[3], up ? "up" : ""));
        }
        Object[] last = HOP_BEAM[HOP_BEAM.length - 1];
        int ox = (int) last[0], oz = (int) last[1];
        mechs.add(new Mech(ox, SKY_ORB_Y, oz, MechKind.ORB, Dir.NORTH, SKY_WHEEL_GATE));
        add(ox, SKY_ORB_Y - 1, oz + 1, ox, SKY_ORB_Y + 1, oz + 1, (x, y, z) -> y == SKY_ORB_Y - 1 ? Mat.ASHLAR_TRIM : Mat.BRONZE);   // its bracket
    }

    /** Degrees from (cx, cz) toward (x, z), 0..360. */
    private static double bearing(int cx, int cz, int x, int z) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z - cz, x - cx))), 360);
    }

    private void hopDeck(String name, int cx, int cz, int R, int top, int[] prev, int[] next, boolean bronzeCurb) {
        double rs = R >= 5 ? 2.6 : 2.2;   // the shaft
        double toPrev = bearing(cx, cz, prev[0], prev[1]), toNext = next == null ? -1 : bearing(cx, cz, next[0], next[1]);
        modules.add(new Module(name, LabyrinthZone.SKY, "deck", cx - R, WALL_FOOT, cz - R, cx + R, top + 2, cz + R));   // jetpack only: off the walking network
        add(cx - R - 4, WALL_FOOT, cz - R - 4, cx + R + 4, top + 1, cz + R + 4, (x, y, z) -> {
            double r = Math.hypot(x - cx, z - cz);
            int h = y - top;
            if (y <= WALL_FOOT + 2 && r > rs + 0.8)   // a collar of cloud round the shaft's foot
                return r <= rs + 4 && noise2(x / 2.2, z / 2.2 + y, cx * 7 + cz) > 0.32 + 0.1 * (y - WALL_FOOT) + 0.05 * (r - rs) ? Mat.CLOUD : null;
            if (h == 1) {   // the curb: one high round the rim, open 3 wide toward each neighbour
                if (r > R + 0.5 || r <= R - 0.5) return null;
                double a = bearing(cx, cz, x, z);
                for (double g : new double[]{toPrev, toNext})
                    if (g >= 0 && Math.abs(Math.floorMod((int) Math.round(a - g) + 180, 360) - 180) * Math.PI / 180 * R < 2.2) return null;
                return bronzeCurb ? Mat.BRONZE : Mat.SKY_SMOOTH;
            }
            if (h == 0) {   // the deck: paving in rings, a smooth rim
                if (r > R + 0.5) return null;
                if (r > R - 0.5) return Mat.SKY_SMOOTH;
                return Math.floorMod((int) Math.round(r), 3) == 0 ? Mat.PAVE_ALT : Mat.PAVE;
            }
            // 8:04:42: a pale disc with one bronze band round its rim, its underside stepping in like a plate
            if (h == -1) return r <= R + 0.5 ? (r > R - 0.7 ? Mat.BRONZE : Mat.SKY_SMOOTH) : null;   // the bronze edge band
            if (h == -2) return r <= R - 0.8 ? Mat.SKY_SMOOTH : null;                                  // the plate steps in
            if (h == -3) return r <= Math.max(rs + 1.0, R - 2.0) ? Mat.SKY_SMOOTH : null;
            if (r > rs) return null;
            if (h == -4 || Math.floorMod(top - 4 - y, 12) == 11) return Mat.ASHLAR_TRIM;   // a trim under the collar, rings down the shaft
            return Mat.SKY_SMOOTH;
        });
    }

    /**
     * The round window behind the deck chain (SR2 8:04:42): set into the south wall's inner face over the last decks, a
     * bronze rim, an inner ring and a hub joined by 8 spokes, light sky glass between them on the wall's middle layer
     * (the face layer open: the window sits one deep), a pale moulding round it. Laid after the wall, over a plain
     * stretch of ashlar it clears of the arcade's windows round it, down to the last deck.
     */
    private void skyWheelWindow() {
        int face = WALL_S - 1, mid = WALL_S;   // the inner face layer and the wall's middle
        for (int x = WHEEL_X - 7; x <= WHEEL_X + 7; x++)
            for (int y = WHEEL_Y - 7; y <= WHEEL_Y + 7; y++) {
                double dx = x - WHEEL_X, dy = y - WHEEL_Y, r = Math.hypot(dx, dy);
                if (r > WHEEL_R - 1.0) continue;
                double off = Math.abs(Math.IEEEremainder(Math.atan2(dy, dx), Math.PI / 4)) * r;
                boolean bronze = r < 1.5 || Math.abs(r - 3.2) < 0.55 || off < 0.55;
                if (bronze) mechs.add(new Mech(x, y, face, MechKind.WHEEL_DOOR, Dir.NORTH, SKY_WHEEL_GATE, 0, null, ""));
                mechs.add(new Mech(x, y, mid, MechKind.WHEEL_DOOR, Dir.NORTH, SKY_WHEEL_GATE, 0, null, bronze ? "" : "glass"));
            }
        skyGarden();
        // its frame (coordinator: the brown block rim becomes a crest ring the window's size): #136's d17, a block
        // proud of the wall on the deck side; inside its lip the wall steps back to the door, the step rounded with stairs
        strandRings.add(new int[]{WHEEL_X, WHEEL_Y - 8, face - 1, Dir.NORTH.ordinal(), 17});
        int span = 10;   // clear of the towers either side (x -90 and -54, 6.5 round)
        int sill = HOP_DECKS[HOP_DECKS.length - 1][3] + 1;
        add(WHEEL_X - span, sill - 3, face - 1, WHEEL_X + span, CORNICE - 1, mid + 1, (x, y, z) -> {
            double dx = x - WHEEL_X, dy = y - WHEEL_Y, r = Math.hypot(dx, dy);
            if (z == mid + 1) return r <= WHEEL_R - 1.0 ? Mat.AIR : null;   // the wall's back layer open behind the door
            if (z == face - 1) return r <= WHEEL_R + 1.2 ? Mat.AIR : null;    // the crest ring's layer (strandRings)
            if (r <= WHEEL_R + 1.2) {
                if (r > WHEEL_R - 1.0) {   // between the door and the ring's lip: a round recess, the wall's middle its back
                    if (z == mid) return Mat.ASHLAR;
                    double rin = (8.0 * 17 - com.pryuan.mcslime.block.BrassRingMath.RING_WIDTH[17]) / 16.0;
                    if (r <= rin - 0.05) return Mat.AIR;
                    // a wall cell whose inner corner pokes inside the lip: a stair, its high half outward
                    if (dx != 0 && dy != 0 && r <= rin + 0.75 && Math.hypot(Math.abs(dx) - 0.5, Math.abs(dy) - 0.5) < rin - 0.1)
                        return stair(true, dx < 0 ? Dir.WEST : Dir.EAST, dy > 0);
                    return Mat.ASHLAR;
                }
                double a = Math.atan2(dy, dx), off = Math.abs(Math.IEEEremainder(a, Math.PI / 4)) * r;   // across the nearest spoke
                boolean bronze = r < 1.5 || Math.abs(r - 3.2) < 0.55 || off < 0.55;
                // the spokes, hub, inner ring and panes are the door (coordinator: the wheel window is the door):
                // wheel door blocks placed as mechanisms, gone once the beam has charged the orb
                if (z == face && !bronze) return Mat.AIR;
                return z == face || z == mid ? Mat.AIR : null;
            }
            // a plain panel round the window: the face layer and the middle back to ashlar, the copper bands kept
            if (z == face - 1) return null;
            for (int b : BANDS) if (y == b) return Mat.COPPER;
            return Mat.ASHLAR;
        });
    }

    /**
     * The garden behind the wheel window (coordinator: the beam opens the round door onto a garden, SR2 29122's garden
     * room: an arched opening, a teal fountain): a round terrace 35 across over the clouds south of the wall, its floor
     * level with the window's threshold, reached by a short paved walk from the window; moss and flowers, cypresses,
     * a round fountain in its middle (its water poured from the column's top) and a ring of slender columns carrying a trim round its south half. It lies in a
     * Sky box of {@link LabyrinthZone} (otherwise it would take the Waterworks' light), clear of the wall's towers.
     */
    private void skyGarden() {
        int F = GARDEN_FLOOR, back = WALL_S + 1;
        // the walk from the threshold to the terrace
        add(WHEEL_X - 3, F - 2, back + 1, WHEEL_X + 3, F + 1, GARDEN_Z - (int) GARDEN_R + 1, (x, y, z) -> {
            int dx = Math.abs(x - WHEEL_X), h = y - F;
            if (h == 1) return dx == 3 ? Mat.PATH_CAP : null;
            if (h == 0) return dx == 3 ? Mat.PATH_STONE : Mat.PAVE;
            return dx <= 2 ? Mat.SKY_SMOOTH : null;
        });
        int R = (int) Math.ceil(GARDEN_R);
        add(GARDEN_X - R - 1, F - 6, GARDEN_Z - R - 1, GARDEN_X + R + 1, F + 9, GARDEN_Z + R + 1, (x, y, z) -> {
            int dx = x - GARDEN_X, dz = z - GARDEN_Z, h = y - F;
            double r = Math.hypot(dx, dz);
            if (r > GARDEN_R + 0.5) return null;
            boolean walk = Math.abs(x - WHEEL_X) <= 2 && dz < 0;
            if (h < 0) {   // a pale plate stepping in under the terrace
                if (h == -1) return r > GARDEN_R - 0.7 ? Mat.BRONZE : Mat.SKY_SMOOTH;
                return r <= GARDEN_R - 1.5 * -h ? Mat.SKY_SMOOTH : null;
            }
            // the fountain: a round basin 7 across, a column in it with the water falling from its top
            double f = Math.hypot(dx, dz);
            if (f <= 3.6) {
                if (f <= 0.8) return h <= 3 ? (h == 3 ? Mat.WATER : h == 0 ? Mat.SKY_SMOOTH : Mat.SKY_PILASTER) : null;
                if (f <= 2.8) return h == 0 ? Mat.WATER : null;
                return h == 0 ? Mat.PATH_STONE : h == 1 ? Mat.PATH_CAP : null;
            }
            if (h == 0) return r > GARDEN_R - 0.5 ? Mat.SKY_SMOOTH : walk || Math.floorMod((int) Math.round(f), 5) == 0 ? Mat.PAVE : Mat.MOSS;
            // the rim: a low curb, open where the walk comes in
            if (r > GARDEN_R - 0.5) {
                if (walk) return null;
                if (h == 1) return Mat.SKY_SMOOTH;
                // the colonnade round the south half: a column every 30 degrees, a trim course over them
                if (dz > 2 && h >= 2 && h <= 8) {
                    double a = Math.toDegrees(Math.atan2(dz, dx));
                    boolean col = Math.abs(Math.IEEEremainder(a, 30)) * Math.PI / 180 * GARDEN_R < 0.6;
                    if (h == 8) return Mat.ASHLAR_TRIM;
                    if (col) return h == 2 ? Mat.ASHLAR_TRIM : Mat.SKY_PILASTER;
                }
                return null;
            }
            // cypresses round the fountain, flowering bushes and grass on the moss
            for (int k = 0; k < 6; k++) {
                double a = Math.PI / 6 + k * Math.PI / 3;
                int tx = GARDEN_X + (int) Math.round(Math.cos(a) * 9), tz = GARDEN_Z + (int) Math.round(Math.sin(a) * 9);
                if (Math.abs(tx - WHEEL_X) <= 2 && tz < GARDEN_Z) continue;
                int m = Math.abs(x - tx) + Math.abs(z - tz), H = 6 + k % 2;
                if (m == 0 && h >= 1 && h <= H) return h <= 2 ? Mat.LOG : Mat.CYPRESS;
                if (m == 1 && h >= 3 && h <= H - 2) return Mat.CYPRESS;
            }
            if (h == 1 && !walk && Math.floorMod((int) Math.round(f), 5) != 0) {
                double n = hash(x, y, z);
                return n < 0.10 ? Mat.FLOWER_LEAVES : n < 0.20 ? Mat.BLUE_FLOWER : n < 0.28 ? Mat.PURPLE_FLOWER : n < 0.55 ? Mat.SHORT_GRASS : null;
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ L6 round 4: paths, pillars, distant arcades

    /**
     * Along every Sky bridge inside the ring wall (NIGHT_PLAN A5, A6, A2): the slab parapet raised into a low wall 2-4
     * high with short gaps, ivy hanging down its outer face, a small blind arch in it here and there; a grass patch
     * 2-3 x 3-4 with flowers inset into the paving every 12-20 blocks; and mossy boulders (moss and mossy cobble in a
     * round lump) leaning on the wall at least twice a bridge. Only where the parapet still stands: not over a
     * branch's opening, a lamp post, a balcony, a Shadow door's forecourt or a temple gate.
     */
    private void skyPaths() {
        Sampler sc = new Sampler(this);
        for (SkyRun run : skyRuns) {
            Frame f = run.f();
            int len = run.len(), seed = run.name().hashCode();
            int[] hgt = new int[len + 1];
            boolean[][] wall = new boolean[2][len + 1];
            for (int si = 0; si < 2; si++) {
                int s = si == 0 ? -1 : 1;
                for (int u = 1; u < len; u++) {
                    if (!dressable(sc, run, u, 4 * s)) continue;
                    wall[si][u] = noise2(u / 7.0, s * 13 + 0.5, seed) > 0.06;
                    if (wall[si][u]) dropOverlay(f.x(u, 4 * s), f.z(u, 4 * s), runFloor(u, len, run.f0(), run.f1()) + 1, runFloor(u, len, run.f0(), run.f1()) + 6);
                }
            }
            // round 7: 3-4 high (SR2 92's raised side walls), about half their stretches a planter of moss and grass
            boolean[][] planter = new boolean[2][len + 1], foot = new boolean[2][len + 1];
            for (int u = 0; u <= len; u++) hgt[u] = 3 + (noise2(u / 6.0, 2.5, seed + 1) > 0.5 ? 1 : 0);
            for (int si = 0; si < 2; si++) for (int u = 1; u < len; u++) {
                planter[si][u] = noise2(u / 9.0, si * 7 + 0.5, seed + 3) > 0.5;
                foot[si][u] = wall[si][u] && dressable(sc, run, u, 3 * (si == 0 ? -1 : 1));
            }
            // round 9 ([LabFloat]): ivy hangs down the wall's outer face only where that side is open sky; where another
            // deck or a landing meets the bridge it would cut into that floor and leave its plants on vines
            boolean[][] outerOpen = new boolean[2][len + 1];
            for (int si = 0; si < 2; si++) for (int u = 1; u < len; u++) {
                int s = si == 0 ? -1 : 1, H = runFloor(u, len, run.f0(), run.f1()), ox = f.x(u, 5 * s), oz = f.z(u, 5 * s);
                boolean open = true;
                for (int dy = -9; dy <= 5 && open; dy++) open = sc.at(ox, H + dy, oz) == null;
                outerOpen[si][u] = open;
            }
            // the moss strip at the wall's foot (user: 蘚苔在大區一點): in runs along the wall rather than single blocks
            boolean[][] strip = new boolean[2][len + 1];
            for (int si = 0; si < 2; si++) for (int u = 1; u < len; u++)
                strip[si][u] = foot[si][u] && noise2(u / 3.0, si * 5 + 0.5, seed + 61) > 0.42;
            int[] st = pathStats.computeIfAbsent(run.name(), k -> new int[4]);
            int[] st2 = pathInlays.computeIfAbsent(run.name(), k -> new int[1]);
            for (int si = 0; si < 2; si++) for (int u = 1; u < len; u++) {
                int x = f.x(u, 0), z = f.z(u, 0);
                if (x < WALL_W + 8 || x > WALL_E - 8 || z < WALL_N + 8 || z > WALL_S - 8) continue;
                st[0]++;
                if (wall[si][u]) st[1]++;
            }
            // a blind arch in the wall every 11, where it is 4 high
            local(f, 0, len, -5, 5, Math.min(run.f0(), run.f1()) - 8, Math.max(run.f0(), run.f1()) + 6, (u, v, y) -> {
                int av = Math.abs(v), si = v < 0 ? 0 : 1;
                if (u < 1 || u >= len || av < 3 || av > 5) return null;
                if (!wall[si][u]) return null;
                int H = runFloor(u, len, run.f0(), run.f1()), h = y - H;
                int c = Math.floorMod(u + seed, 11);
                boolean arched = c >= 1 && c <= 5 && wallRun(wall[si], u - c + 1, 5), green = planter[si][u] && !arched;
                int top = arched ? 4 : hgt[u];
                if (av == 4) {
                    if (green && h == top + 1) {   // the planter's grass and flowers
                        double r = hash(u, 53, seed + si);
                        return r < 0.45 ? Mat.SHORT_GRASS : r < 0.62 ? Mat.FERN : r < 0.7 ? Mat.BLUE_FLOWER : r < 0.76 ? Mat.PETALS : null;
                    }
                    if (h < 1 || h > top) return null;
                    if (h == top) return green ? Mat.MOSS : Mat.PATH_CAP;
                    if (arched) {
                        // round 6: a niche 3 wide under two r1 arch stones, smooth stone at its back
                        WinPart w = win(c - 3, h - 1, 1, 1);
                        if (w == WinPart.OPEN) return Mat.AIR;
                        if (w != WinPart.OFF) return winStone(w, c - 3, f.alongU(1).dx, f.alongU(1).dz);
                    }
                    // moss creeping up from the foot
                    return h == 1 && hash(u, 54, seed + si) < 0.35 || h == 2 && hash(u, 55, seed + si) < 0.12 ? Mat.MOSSY_BRICK : Mat.PATH_STONE;
                }
                if (av == 3) {
                    // ivy in strands 1-2 wide down the wall's inner face from its top
                    int cell = Math.floorDiv(u, 5);
                    if (hash(cell, 56, seed + si) < 0.55 && !(arched && Math.abs(c - 3) <= 1 && h <= 2)) {
                        int c0 = cell * 5 + (int) (hash(cell, 57, seed + si) * 4), w = hash(cell, 58, seed + si) < 0.5 ? 1 : 2;
                        int drop = 1 + (int) (hash(u, 59, seed + si) * (top - 0.01));
                        if (u >= c0 && u < c0 + w && h <= top - 1 && h >= top - drop) return vine(f.alongV(v < 0 ? -1 : 1));
                    }
                    // grass and ferns at its foot, on a strip of moss
                    if (!strip[si][u]) return null;
                    if (h == 0) return Mat.MOSS;
                    if (h == 1) return hash(u, 61, seed + si) < 0.65 ? Mat.SHORT_GRASS : Mat.FERN;
                    return null;
                }
                if (arched && h >= 1 && h <= 2 && Math.abs(c - 3) <= 1) return Mat.PATH_STONE;   // the niche's back
                // ivy down its outer face and the bridge's edge
                if (!outerOpen[si][u]) return null;
                double iv = hash(u, 41, seed + si);
                if (iv > 0.4 || h > top - 1) return null;
                int drop = 2 + (int) (hash(u, 42, seed + si) * 6);
                return h >= -2 - drop + (iv < 0.15 ? -3 : 0) ? vine(f.alongV(v < 0 ? 1 : -1)) : null;
            });
            // round 9: small teal-green inlays (SR2 92) - moss let into the paving along its edges, in short runs where
            // no wall-foot strip already is, and in the slab joints, each with a sprout, a root or a tuft over it
            // (decided up front: the sampler must not be asked from inside a piece)
            boolean[][] inl = new boolean[len + 1][7];
            // round 9 moss (user: 蘚苔在大區一點): the edge runs 1-3 long and more of them, and where the edge is green
            // on three in a row (a run or the wall's foot strip) the moss spills one block further in, raggedly
            boolean[][] edge = new boolean[2][len + 2];
            for (int si = 0; si < 2; si++) for (int uu = 1; uu < len; uu++) {
                int cell = Math.floorDiv(uu, 3);
                double h = hash(cell, 71, seed + si);
                edge[si][uu] = strip[si][uu] || hash(cell, 70, seed + si) < 0.52 && Math.floorMod(uu, 3) < (h < 0.3 ? 1 : h < 0.7 ? 2 : 3);
            }
            for (int uu = 1; uu < len; uu++) for (int v = -3; v <= 3; v++) {
                int av = Math.abs(v), si = v < 0 ? 0 : 1;
                boolean green;
                if (av == 3) {
                    if (strip[si][uu]) continue;   // the wall's foot strip is there
                    green = edge[si][uu];
                } else if (av == 2 && edge[si][uu] && edge[si][uu - 1] && edge[si][uu + 1]) {
                    green = hash(uu, 74, seed + si) < 0.62;
                } else {
                    double q = hash(uu, 72, v * 17 + seed);
                    green = Math.floorMod(uu, 8) == 0 ? q < 0.18 : q < 0.035;
                }
                if (!green || !dressable(sc, run, uu, v)) continue;
                inl[uu][v + 3] = true;
                int H = runFloor(uu, len, run.f0(), run.f1());
                dropOverlay(f.x(uu, v), f.z(uu, v), H + 1, H + 1);
                st2[0]++;
            }
            local(f, 1, len - 1, -3, 3, Math.min(run.f0(), run.f1()), Math.max(run.f0(), run.f1()) + 1, (uu, v, y) -> {
                if (uu < 1 || uu >= len || Math.abs(v) > 3 || !inl[uu][v + 3]) return null;
                int H = runFloor(uu, len, run.f0(), run.f1());
                if (y == H) return Mat.MOSS;
                if (y != H + 1) return null;
                double r = hash(uu, 73, v * 13 + seed);
                return r < 0.35 ? Mat.TEAL_SPROUT : r < 0.5 ? Mat.TEAL_ROOTS : r < 0.75 ? Mat.SHORT_GRASS : r < 0.88 ? Mat.FERN : null;
            });
            // grass patches inset into the paving
            int u = 6 + (int) (hash(seed, 43, 0) * 8);
            while (u + 4 < len) {
                int lu = hash(u, 44, seed) < 0.5 ? 6 : 7, lv = 3, s = hash(u, 46, seed) < 0.5 ? -1 : 1;   // round 9 moss: 6-7 x 3
                boolean ok = false;
                // round 7: try either side, then a smaller patch, before moving along
                for (int shift = 0; shift < 12 && !ok && u + 4 < len; shift++, u++) {
                    for (int tryk = 0; tryk < 6 && !ok; tryk++) {
                        int ts = tryk % 2 == 0 ? s : -s, tv = tryk < 2 ? lv : 2, tu = tryk < 2 ? lu : tryk < 4 ? 5 : 4;
                        boolean fit = Math.abs(u + tu / 2 - len / 2) > 4;
                        for (int du = 0; du < tu && fit; du++) for (int dv = 1; dv <= tv && fit; dv++) fit = dressable(sc, run, u + du, dv * ts);
                        if (fit) { ok = true; s = ts; lv = tv; lu = tu; }
                    }
                    if (ok) break;
                }
                if (ok) {
                    st[3]++;
                    pathDress.add(new int[]{0, f.x(u + lu / 2, s * 2), runFloor(u, len, run.f0(), run.f1()), f.z(u + lu / 2, s * 2)});
                    final int u0 = u, LU = lu, LV = lv, S = s;
                    int H = runFloor(u, len, run.f0(), run.f1());
                    for (int du = 0; du < lu; du++) for (int dv = 1; dv <= lv; dv++) dropOverlay(f.x(u + du, dv * s), f.z(u + du, dv * s), H + 1, H + 1);
                    // round 9 moss: a ragged fringe of moss off both ends (fewer cells further from the wall), so a patch
                    // fades into the paving instead of stopping square; clumps of grass and ferns over about half of it
                    boolean[][] fringe = new boolean[2][lv + 1];
                    for (int e = 0; e < 2; e++) for (int dv = 1; dv <= lv; dv++) {
                        int fu = e == 0 ? u - 1 : u + lu;
                        if (fu < 1 || fu >= len || hash(fu, 75, dv * 7 + seed) > (dv == lv ? 0.85 : dv == 1 ? 0.35 : 0.6)) continue;
                        if (!dressable(sc, run, fu, dv * s)) continue;
                        fringe[e][dv] = true;
                        dropOverlay(f.x(fu, dv * s), f.z(fu, dv * s), H + 1, H + 1);
                    }
                    LShape patch = (uu, v, y) -> {
                        int du = uu - u0, dv = Math.abs(v);
                        if (du < 0 || du >= LU) {   // the fringe
                            if (!fringe[du < 0 ? 0 : 1][dv]) return null;
                            if (y == H) return Mat.MOSS;
                            double c = noise2(uu / 2.0, v * 0.9 + seed % 97, seed + 76);
                            return c > 0.48 ? (hash(uu, 77, v + seed) < 0.7 ? Mat.SHORT_GRASS : Mat.FERN) : null;
                        }
                        if ((du == 0 || du == LU - 1) && dv == LV && LU * LV >= 12) return null;   // round off its corners
                        if (y == H) return Mat.MOSS;
                        double r = hash(uu, 47, v * 31 + seed);
                        // round 7: a pink, a white and a blue flower in every patch, grass and ferns round them
                        if (du == 1 && dv == 1) return Mat.PETALS;
                        if (du == LU - 2 && dv == LV) return Mat.PURPLE_FLOWER;   // white in the Sky (an oxeye daisy)
                        if (du == LU - 1 && dv == 1) return Mat.BLUE_FLOWER;
                        return r < 0.6 ? Mat.SHORT_GRASS : r < 0.8 ? Mat.FERN : r < 0.86 ? Mat.BLUE_FLOWER : r < 0.92 ? Mat.PETALS : null;
                    };
                    local(f, u0 - 1, u0 + LU, Math.min(S, S * LV), Math.max(S, S * LV), H, H + 1, patch);
                    u += 12 + (int) (hash(u, 48, seed) * 9);
                }   // else the search has already moved 12 along
            }
            // mossy boulders leaning on the wall, alternating sides, at least two a bridge
            int count = Math.max(2, len / 28);
            for (int k = 0; k < count; k++) {
                int bu = (int) Math.round((k + 0.5) * len / count + (hash(k, 49, seed) - 0.5) * 6);
                int s = (k + (seed & 1)) % 2 == 0 ? -1 : 1;
                for (int tries = 0; tries < 24; tries++) {
                    int uu = bu + (tries % 2 == 0 ? tries / 2 : -(tries / 2 + 1)) * 2;
                    if (uu < 3 || uu > len - 3 || !dressable(sc, run, uu, 4 * s) || !dressable(sc, run, uu, 3 * s) || !dressable(sc, run, uu, 2 * s)) continue;
                    boulder(f, uu, s, runFloor(uu, len, run.f0(), run.f1()), seed + k);
                    pathDress.add(new int[]{1, f.x(uu, 3 * s), runFloor(uu, len, run.f0(), run.f1()), f.z(uu, 3 * s)});
                    st[2]++;
                    break;
                }
            }
        }
        sc.clear();
    }

    /** Round 7: where the Sky paths' grass patches (0) and mossy boulders (1) went, {kind, x, deck y, z}. */
    final List<int[]> pathDress = new ArrayList<>();

    /** Round 9: per Sky bridge, {moss inlays let into its paving}. */
    final Map<String, int[]> pathInlays = new java.util.TreeMap<>();

    /** Per Sky bridge: {deck columns inside the ring wall (both sides), of them walled, boulders, grass patches}. */
    final Map<String, int[]> pathStats = new java.util.TreeMap<>();

    /** True where the wall stands unbroken over {@code n} columns from {@code u0}. */
    private static boolean wallRun(boolean[] wall, int u0, int n) {
        for (int u = u0; u < u0 + n; u++) if (u < 0 || u >= wall.length || !wall[u]) return false;
        return true;
    }

    /**
     * Whether a Sky bridge at (u, v) inside the ring wall may be dressed: a level stretch whose parapet ({@code |v| 4})
     * still stands with nothing on it, or whose paving ({@code |v| < 4}) is bare - far from the temple gates.
     */
    boolean dressable(Sampler sc, SkyRun run, int u, int v) {
        Frame f = run.f();
        if (u < 1 || u >= run.len() || runStair(u, run.len(), run.f0(), run.f1())) return false;
        int x = f.x(u, v), z = f.z(u, v), H = runFloor(u, run.len(), run.f0(), run.f1());
        if (x < WALL_W + 8 || x > WALL_E - 8 || z < WALL_N + 8 || z > WALL_S - 8) return false;
        // the arch kit's temple gate stands from 2 behind its front to 6 beyond it (LabyrinthArch)
        for (BridgeGate bg : bridgeGates) {
            int ax = -bg.front().dx, az = -bg.front().dz, dx = x - bg.x(), dz = z - bg.z();
            int along = dx * ax + dz * az, lat = Math.abs(dx * az - dz * ax);
            if (along >= -2 && along <= 6 && lat <= 10) return false;
        }
        Mat floor = sc.at(x, H, z);
        if (Math.abs(v) == 4) {
            if (sc.at(x, H + 1, z) != Mat.PSLAB) return false;
        } else {
            if (floor != Mat.PALE && floor != Mat.BRICK && floor != Mat.PAVE && floor != Mat.PAVE_ALT) return false;
            if (!airOrPlant(sc.at(x, H + 1, z))) return false;
        }
        return airOrPlant(sc.at(x, H + 2, z)) && airOrPlant(sc.at(x, H + 3, z));
    }

    private static boolean airOrPlant(Mat m) { return m == null || m.plant() || m == Mat.SHORT_GRASS || m == Mat.FERN || m == Mat.MOSS_CARPET || m == Mat.PETALS || m == Mat.TEAL_SPROUT || m == Mat.TEAL_ROOTS; }

    /** Drops the vegetation pass's plants in column (x, z) from y0 to y1 (a wall or patch now stands there). */
    private void dropOverlay(int x, int z, int y0, int y1) {
        List<int[]> list = overlay.get(chunkKey(x >> 4, z >> 4));
        if (list == null) return;
        list.removeIf(e -> {
            boolean gone = e[0] == x && e[2] == z && e[1] >= y0 && e[1] <= y1;
            if (gone) overlayAt.remove(posKey(e[0], e[1], e[2]));
            return gone;
        });
    }

    /**
     * A mossy boulder at the foot of a bridge's wall at u, on the paving side (round 8, after SR2 92): an irregular
     * cluster, not a cube - a core of stone and mossy cobble 2-3 high, uneven, stepping down through mossy-cobble
     * stairs (their backs to the core) and slabs at its edges, moss carpet and a fern or two over its top. It leaves
     * the middle of the path clear.
     */
    private void boulder(Frame f, int u0, int s, int H, int seed) {
        double ru = 2.2 + hash(u0, 50, seed) * 0.9, rv = 1.6, cv = 3.1 * s;
        LShape lump = (u, v, y) -> {
            int av = Math.abs(v), h = y - H;
            if (av < 2 || av > 4 || h < 1) return null;
            double d = Math.hypot((u - u0) / ru, (v - cv) / rv) + 0.3 * (noise2(u / 1.3, v / 1.3, seed) - 0.5);
            if (d > 1) return null;
            int hc = d < 0.45 ? 3 : d < 0.75 ? 2 : 1;
            if (hc > 1 && hash(u, 62, v + seed) < 0.3) hc--;   // uneven
            if (h > hc + 1) return null;
            boolean edge = d >= 0.45 || hc < 3;
            if (h == hc + 1) {   // over a full top: moss carpet, a fern or two
                if (edge) return null;
                double r = hash(u, 63, v + seed);
                return r < 0.6 ? Mat.MOSS_CARPET : r < 0.85 ? Mat.FERN : null;
            }
            if (h == hc && edge) {
                if (d > 0.75 && hash(u, 64, v + seed) < 0.45) return Mat.BOULDER_SLAB;
                // a stair, its back toward the core
                double du = u0 - u, dv = cv - v;
                Dir in = Math.abs(du) >= Math.abs(dv) ? f.alongU(du >= 0 ? 1 : -1) : f.alongV(dv >= 0 ? 1 : -1);
                return switch (in) { case NORTH -> Mat.BOULDER_STAIR_N; case EAST -> Mat.BOULDER_STAIR_E; case SOUTH -> Mat.BOULDER_STAIR_S; default -> Mat.BOULDER_STAIR_W; };
            }
            return hash(u, y * 7 + 52, v + seed) < 0.4 ? Mat.BOULDER_STONE : Mat.MOSSY_COBBLE;
        };
        local(f, u0 - 4, u0 + 4, Math.min(2 * s, 4 * s), Math.max(2 * s, 4 * s), H + 1, H + 5, lump);
        clearOverlay(f, u0 - 4, u0 + 4, Math.min(2 * s, 4 * s), Math.max(2 * s, 4 * s), H + 1, H + 5, lump);
    }

    /** Drops the vegetation pass's plants where a local shape has just put something solid. */
    private void clearOverlay(Frame f, int u0, int u1, int v0, int v1, int y0, int y1, LShape shape) {
        int xa = Math.min(f.x(u0, v0), f.x(u1, v1)), xb = Math.max(f.x(u0, v0), f.x(u1, v1));
        int za = Math.min(f.z(u0, v0), f.z(u1, v1)), zb = Math.max(f.z(u0, v0), f.z(u1, v1));
        for (List<int[]> list : overlay.values()) list.removeIf(e -> {
            boolean gone = e[0] >= xa && e[0] <= xb && e[2] >= za && e[2] <= zb && e[1] >= y0 && e[1] <= y1;
            if (gone) {
                Mat m = shape.at(f.u(e[0], e[2]), f.v(e[0], e[2]), e[1]);
                gone = m != null && m != Mat.AIR && !m.plant();
            }
            if (gone) overlayAt.remove(posKey(e[0], e[1], e[2]));
            return gone;
        });
    }

    /**
     * Dark slate pillars rising out of the cloud sea inside the ring wall (NIGHT_PLAN A4, frames 104-105): round
     * shafts 3-5 across of four heights, a band every 9, a flared capital (or a broken top) and a collar of cloud at
     * the foot; about a third come in pairs joined by a round arch over their tops. Only where nothing else stands
     * within a few blocks.
     */
    private void cloudPillars() {
        Sampler sc = new Sampler(this);
        int[] tops = {54, 66, 80, 94};
        List<int[]> placed = new ArrayList<>();
        for (int gx = WALL_W + 14; gx <= WALL_E - 14; gx += 22) for (int gz = WALL_N + 14; gz <= WALL_S - 14; gz += 22) {
            if (hash(gx, 83, gz) < 0.3) continue;
            int x = gx + (int) ((hash(gx, 81, gz) - 0.5) * 10), z = gz + (int) ((hash(gx, 82, gz) - 0.5) * 10);
            int top = tops[(int) (hash(gx, 84, gz) * 4)];
            double r = 1.4 + hash(gx, 85, gz) * 1.0;
            boolean broken = hash(gx, 86, gz) < 0.3;
            if (!clearAround(sc, x, z, x, z, r + 9, top + 14) || tooClose(placed, x, z)) continue;   // well off islands and paths
            boolean paired = !broken && hash(gx, 87, gz) < 0.4;
            int px = x + 14 + (int) (hash(gx, 88, gz) * 5), pz = z;
            placed.add(new int[]{x, z});
            if (paired && !tooClose(placed, px, pz) && clearAround(sc, x, z, px, pz, r + 9, top + 14 + 9)) {
                placed.add(new int[]{px, pz});
                pillar(x, z, r, top, false, gx * 7 + gz);
                pillar(px, pz, r, top, false, gx * 7 + gz + 1);
                pillarArch(x, px, z, top, r);
            } else {
                pillar(x, z, r, top, broken, gx * 7 + gz);
            }
        }
        sc.clear();
    }

    private static boolean tooClose(List<int[]> placed, int x, int z) {
        for (int[] q : placed) if (Math.abs(q[0] - x) < 9 && Math.abs(q[1] - z) < 9) return true;
        return false;
    }

    /** Nothing but cloud in the box round the segment (x0, z0)-(x1, z1), {@code pad} out, from the wall's foot to {@code top}. */
    private static boolean clearAround(Sampler sc, int x0, int z0, int x1, int z1, double pad, int top) {
        int p = (int) Math.ceil(pad);
        for (int x = Math.min(x0, x1) - p; x <= Math.max(x0, x1) + p; x += 2)
            for (int z = Math.min(z0, z1) - p; z <= Math.max(z0, z1) + p; z += 2)
                for (int y = WALL_FOOT; y <= top; y += 2) {
                    Mat m = sc.at(x, y, z);
                    if (m != null && m != Mat.CLOUD) return false;
                }
        return true;
    }

    /** The cloud sea's pillars: {x, z, top}, for the tests. */
    final List<int[]> skyPillars = new ArrayList<>();

    private void pillar(int cx, int cz, double r, int top, boolean broken, int seed) {
        skyPillars.add(new int[]{cx, cz, top});
        add(cx - 5, WALL_FOOT, cz - 5, cx + 5, top + 1, cz + 5, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz);
            if (y <= WALL_FOOT + 2 && d > r + 0.8) {
                return d <= r + 4 && noise2(x / 2.2, z / 2.2 + y, seed) > 0.32 + 0.1 * (y - WALL_FOOT) + 0.05 * (d - r) ? Mat.CLOUD : null;
            }
            int t = broken ? top - (int) (noise2(x / 1.3, z / 1.3, seed) * 5) : top;
            if (y > t) return null;
            if (y <= WALL_FOOT + 1) return d <= r + 0.8 ? Mat.SLATE_CAP : null;       // the base
            if (!broken && y >= top - 1) return d <= r + (y == top ? 1.0 : 0.6) ? Mat.SLATE_CAP : null;   // the capital
            if (d > r) return null;
            return Math.floorMod(y - WALL_FOOT, 9) == 0 ? Mat.SLATE_CAP : hash(seed, 89, 0) < 0.35 ? Mat.SLATE_TEAL : Mat.SLATE_PILLAR;
        });
    }

    /** A round arch 2 thick over two pillars' tops at (x0, z) and (x1, z). */
    private void pillarArch(int x0, int x1, int z, int top, double r) {
        double cx = (x0 + x1) / 2.0, half = (x1 - x0) / 2.0;
        add(x0, top + 1, z - 1, x1, top + (int) half + 2, z + 1, (x, y, zz) -> {
            double d = Math.hypot(x - cx, y - top);
            if (d < half - r - 0.3 || d > half + 0.9) return null;
            if (Math.abs(zz - z) == 1 && d < half + 0.2) return null;   // the ring 1 thick at its sides, 3 at its crown line
            return d > half ? Mat.SLATE_CAP : Mat.SLATE_PILLAR;
        });
    }

    /** The distant arcades' line, this far outside the ring wall, and their bays (4-wide piers, 16-wide arches). */
    static final int DISTANT_OFF = 70, DISTANT_BAY = 20, DISTANT_TOP = 176;

    /**
     * Giant two-tier arcades standing in the open sky round the Impossible Sky, {@link #DISTANT_OFF} outside its ring
     * wall (NIGHT_PLAN A3, frames #23, 104): piers 4 wide and 3 thick, round arches 16 wide and over 40 high in two
     * tiers, up to y {@link #DISTANT_TOP} so their crowns show over the ring wall against the sky. A bay is built only
     * where its whole volume is open (no zone's building, rock or bridge in the way) and away from the open-air zones.
     */
    private void distantArcades() {
        Sampler sc = new Sampler(this);
        int X0 = WALL_W - DISTANT_OFF, X1 = WALL_E + DISTANT_OFF, Z0 = WALL_N - DISTANT_OFF, Z1 = WALL_S + DISTANT_OFF;
        int[][] sides = {{Z0, X0, X1, 1}, {Z1, X0, X1, 1}, {X0, Z0, Z1, 0}, {X1, Z0, Z1, 0}};
        for (int side = 0; side < 4; side++) {
            int[] sd = sides[side];
            int fixed = sd[0], a0 = sd[1], a1 = sd[2];
            boolean alongX = sd[3] == 1;
            for (int t0 = a0; t0 + DISTANT_BAY + 3 <= a1; t0 += DISTANT_BAY) {
                boolean ok = true;
                for (int t = t0; t <= t0 + DISTANT_BAY + 3 && ok; t += 3) for (int k = -1; k <= 1 && ok; k++) {
                    int x = alongX ? t : fixed + k, z = alongX ? fixed + k : t;
                    // not in the open-air zones' sky (Dream Land, the Waterworks, the Terrarium's glass); over the
                    // Lava Depths' rock and the Prisma Core's closed hall they cannot be seen from inside
                    if (LabyrinthZone.DREAM.distance(x, z) < 40 || LabyrinthZone.WATER.distance(x, z) < 12
                            || LabyrinthZone.TERRARIUM.distance(x, z) < 12) ok = false;
                    for (int y = WALL_FOOT; y <= DISTANT_TOP && ok; y += 4) {
                        Mat m = sc.at(x, y, z);
                        if (m != null && m != Mat.CLOUD) ok = false;
                    }
                }
                // the plinths' and cloud skirts' wider foot: open too
                for (int t = t0 - 6; t <= t0 + DISTANT_BAY + 9 && ok; t += 3) for (int k = -7; k <= 7 && ok; k += 2)
                    for (int y = WALL_FOOT - 3; y <= ARCADE_PLINTH_TOP + 2 && ok; y += 3) {
                        Mat m = sc.at(alongX ? t : fixed + k, y, alongX ? fixed + k : t);
                        if (m != null && m != Mat.CLOUD) ok = false;
                    }
                if (!ok) continue;
                final int T0 = t0;
                if (alongX) add(t0 - 6, WALL_FOOT - 3, fixed - 7, t0 + DISTANT_BAY + 9, DISTANT_TOP, fixed + 7, (x, y, z) -> distantCell(x - T0, y, z - fixed, true));
                else add(fixed - 7, WALL_FOOT - 3, t0 - 6, fixed + 7, DISTANT_TOP, t0 + DISTANT_BAY + 9, (x, y, z) -> distantCell(z - T0, y, x - fixed, false));
                distantBays.add(new int[]{side, t0});
            }
        }
        sc.clear();
    }

    /**
     * A windmill's blade hub: the empty cell in front of the bronze axle housing on its tower's hub band, where the
     * windmill hub block goes; {@code facing} is the way the blades face (toward the Sky), they turn in the plane
     * across it. {@code scale} is the hub block's blade scale, {@code reach} the blades' tip radius in blocks at that
     * scale (the part models reach 2.875 blocks at scale 1): about 3.5 times the tower's width across, so they clear
     * the tower's face and dome.
     */
    public record WindmillHub(int x, int y, int z, Dir facing, int scale, double reach) {}

    final List<WindmillHub> windmillHubs = new ArrayList<>();

    // ------------------------------------------------------------------ L6: the Strand court

    /*
     * L6 (user: 「strand 進去後有風車、有要跳的高台」; video ALl5YeG1MZw 2026-2160 s, L2's scale table, the plan the
     * coordinator approved: l6_strand_court_plan.md, every x 9 further west so the whole court sits in its own Sky box):
     * a tunnel out of the Waterworks arrival cave's west wall (the only cut in L1's cave) and a bridge to a court island
     * floating on the clouds - the temple (twin-column porch, bronze-framed round door, 7 steps, cypresses), towers A
     * and B, the swirl spout on a wall, the gold ring plaza and its bronze-banded column, the gem door with the shell fan
     * over it - three windmills far to the north-west and a route of discs on thin columns, bounce bloom to bounce bloom,
     * up to a walled grass top.
     */

    /** The court's floor (the block a player stands on, as in the arrival cave). */
    static final int SC_F = 79;
    /** The tunnel out of the arrival cave's west wall: z 441-443, 4 high, from the bridge to x -150 inside the cave. */
    static final int SC_TUNNEL_Z0 = 441, SC_TUNNEL_Z1 = 443, SC_TUNNEL_X_IN = -150;
    /** The court island's east edge: the Sky box's east side (LabyrinthZone), one west of the Waterworks hall's box. */
    static final int SC_EAST = -171;
    /** Where the bridge out of the tunnel meets the court (the cell a player stands in). */
    public static final int[] SC_EXIT = {-172, SC_F + 1, 442};
    /**
     * The jump route (SR2 2109/2133: discs on thin columns over the clouds), corner centres {x, z, floor}: the bloom on
     * the island, four discs of radius 3 with a 2x2 bounce bloom in the middle of each, and the walled grass top of
     * radius 4.5. Each step is 5.4 out and 4 up (coordinator: rises 4-5, gaps a bounce clears; the gap between discs is
     * the 4 up, their edges overlap a little in plan). Measured in game with a survival player holding forward and
     * nothing else: the bloom throws a player the moment they reach its near edge, 1.3 short of its middle; walking
     * they come back down to +4 4.0-4.5 on (the next disc's near edge is 3.7 from the launch), sprinting 5.8, so a
     * sprinting player lands on the next bloom itself, 0.4 further on each time (still on it at the fourth disc). The
     * first spacing, 7.2, was missed sprinting by 0.2; the second, 5 with discs of 2.5, carried a sprinting player off
     * the far side of the fourth.
     */
    public static final int[][] SC_ROUTE = {{-209, 476, SC_F}, {-214, 478, 83}, {-219, 480, 87}, {-224, 482, 91},
            {-229, 484, 95}, {-235, 486, 99}};
    public static final double SC_DISC_R = 3.0, SC_TOP_R = 4.5;
    /** The three windmills (SR2 2080 and 2159-2160: three on stone towers far to the north-west): tower axes {x, z}. */
    public static final int[][] SC_MILLS = {{-247, 400}, {-257, 428}, {-235, 372}};
    /**
     * The tower's radius at its top (11 across) and at its foot in the clouds (15 across; coordinator, round 2: a stone
     * tower with some weight to it, wider at its foot, banded, a ledge at its middle - not a column - from the cloud sea
     * up to about y 105, the rotor over it).
     */
    static final double SC_MILL_R = 5.5, SC_MILL_FOOT_R = 7.5;
    /**
     * The tower's foot (on its pillar out of the clouds), the top of its axle housing, the hub's height over the foot:
     * SR2 2080/2159 has the rotor on top of the tower, its axle out over the dome (coordinator, round 2), so a bronze mast
     * rises from the dome's crown and the axle runs out from it 3 over the dome to the housing.
     */
    static final int SC_MILL_BASE = 85, SC_MILL_H = 27, SC_MILL_HUB_H = 26;
    /**
     * The rotor's scale: 4, 23 across (tip radius 11.5; coordinator: 17 is the least, the user wants them very big; scale
     * 3 was 17.25, 1.5 times the tower); the axle housing 6 in front of the axis, the hub 7, clear of the gold rings.
     * The three towers are 28 apart north to south, so their rotors (23) never overlap.
     */
    static final int SC_MILL_SCALE = 4, SC_MILL_HOUSING = 6;
    static final double SC_MILL_REACH = 2.875 * SC_MILL_SCALE;
    /** Building axes {x, z}. */
    public static final int[] SC_TEMPLE = {-193, 462}, SC_TOWER_A = {-183, 428}, SC_TOWER_B = {-207, 424},
            SC_PLAZA = {-191, 404}, SC_GEM = {-191, 385};
    /** The court's paved paths {x0, z0, x1, z1}, 3 wide. */
    static final int[][] SC_PATHS = {
            {-172, 442, -193, 442},                            // from the bridge west to the temple steps' foot
            {-183, 442, -183, 434},                            // tower A's door
            {-192, 442, -191, 413},                            // north to the plaza
            {-191, 395, -191, 391},                            // the plaza to the gem door
            {-197, 410, -207, 419},                            // the plaza to tower B's door
            {-193, 442, -212, 450}, {-212, 450, -209, 473},    // round the temple to the jump route's bloom
            {-176, 442, -175, 447}};                           // the spout's basin

    /** The court's bounce blooms, their north-west blocks {x, y, z}, for the chunk generator's quarters. */
    final List<int[]> strandBlooms = new ArrayList<>();

    public List<int[]> strandBlooms() { return Collections.unmodifiableList(strandBlooms); }
    /** The court's brass hoops (#136 labyrinth_brass_band, coordinator round 3): air cells {x, y, z} beside a tower or column, and the band's width in px. */
    final List<int[]> strandBands = new ArrayList<>();
    public List<int[]> strandBands() { return Collections.unmodifiableList(strandBands); }
    /** The court's round brass frames (#136 labyrinth_brass_ring_d*): {bottom-middle x, y, z, facing (Dir ordinal), diameter}. */
    final List<int[]> strandRings = new ArrayList<>();
    public List<int[]> strandRings() { return Collections.unmodifiableList(strandRings); }

    /** The court's bronze grilles (labyrinth_bronze_grille, the Sky Shadow doors' bars): {x, y, z, part, 0 = along x / 1 = along z}. */
    final List<int[]> strandGrilles = new ArrayList<>();
    public List<int[]> strandGrilles() { return Collections.unmodifiableList(strandGrilles); }

    /** A grille cell of the bars only (the picture's row 4: row 3 holds the sun badge's foot), whose bars run on up and down: {@code col} 0..4. */
    static int grillePart(int col, int h) { return 4 * 5 + col + 1; }

    /**
     * A round door hole behind a crest ring {@code d} across (the 材質 session's way, review_brass_crest): a wall cell whose
     * middle lies inside the ring's inner edge is cut; the four corner cells of the cut take a pale stair, its high half
     * outward, so the square hole reads round. (ex, ey) is the cell's middle from the ring's middle; {@code left} the
     * direction of -ex as the wall runs. Null: not in the hole.
     */
    static Mat crestHole(int d, double ex, double ey, Dir left) {
        double rin = (8.0 * d - com.pryuan.mcslime.block.BrassRingMath.RING_WIDTH[d]) / 16.0;
        if (Math.hypot(ex, ey) > rin - 0.05) return null;
        double fx = Math.abs(ex) + 0.5, fy = Math.abs(ey) + 0.5;
        boolean corner = ex != 0 && ey != 0 && Math.hypot(fx, fy) > rin + 0.3;
        return corner ? stair(true, ex < 0 ? left : left.opposite(), ey > 0) : Mat.AIR;
    }

    /**
     * Every air cell at height {@code y} round a solid outline of {@code f} (its 8 neighbours) gets a brass band. A hoop is one width all the way round, that
     * of a ring as wide as the outline: on the map's own blocks, a tower with a room inside, only the piece of wall beside each cell would be measured.
     */
    private void scHoop(int cx, int cz, int y, int reach, Shape f) {
        com.pryuan.mcslime.block.BrassRingMath.Cells wall = (x, z) -> {
            Mat m = f.at(x, y, z);
            return m != null && m.supports();
        };
        int west = cx - reach;
        while (west < cx && !wall.wall(west, cz)) west++;
        int width = com.pryuan.mcslime.block.BrassRingMath.hoopWidth(com.pryuan.mcslime.block.BrassRingMath.measureDiameter(wall, west, cz, 1, 0));
        for (int x = cx - reach; x <= cx + reach; x++)
            for (int z = cz - reach; z <= cz + reach; z++) {
                if (f.at(x, y, z) != null) continue;
                boolean touch = false;
                for (int ax = -1; ax <= 1 && !touch; ax++)
                    for (int az = -1; az <= 1 && !touch; az++) touch = wall.wall(x + ax, z + az);
                if (touch) strandBands.add(new int[]{x, y, z, width});
            }
    }

    /** The plaza tower's radius (user: the plaza's column became a tower to climb), its height, its top room's floor. */
    static final double SC_PLAZA_TOWER_R = 4.5;
    static final int SC_PLAZA_TOWER_H = 27, SC_PLAZA_TOP = 20;
    /** The sky bridge from the plaza tower's top door to tower B's roof: its line {x0, z0, x1, z1}, its deck at SC_F + SC_PLAZA_TOP. */
    static final int[] SC_BRIDGE = {SC_PLAZA[0], SC_PLAZA[1] + 5, SC_TOWER_B[0], SC_TOWER_B[1]};

    /** A cell of the round-topped Shadow door picture, (v, h) from its foot's middle (the Sky doors' rounding, shadowGate's). */
    static boolean scDoorCell(int v, int h) {
        return h >= 1 && h <= 6 && Math.abs(v) <= 2 && (h <= 4 ? Math.abs(v) : Math.hypot(v, h - 4)) <= 2.5;
    }

    /**
     * A court Shadow door: a door picture, 5 x 6 round-topped, its foot's middle on (cx, H, cz), in a wall running
     * east-west. {@code picture} is the data prefix: "sr2" the shared Sky door, "temple" / "gem" the temple's and the
     * gem tower's own (ShadowSundialDoorBlock.Style).
     */
    private void scShadowDoor(int cx, int H, int cz, String gate, int count, String picture) {
        for (int v = -2; v <= 2; v++)
            for (int h = 1; h <= 6; h++)
                if (scDoorCell(v, h))
                    mechs.add(new Mech(cx + v, H + h, cz, MechKind.SUNDIAL_DOOR, Dir.EAST, gate, count, null, picture + ":" + ((6 - h) * 5 + v + 2 + 1)));
    }

    /**
     * Inside a round court tower (user: the towers behind the Shadow doors are rooms to explore): a stone newel up the
     * middle with warm lamps in it every 6, a spiral of steps round it, 12 to a turn, rising from the door on the south
     * (+z) toward the east, and an upper floor at {@code Lh} open over the stair's last three steps, the room over it up
     * to {@code top}. Null outside radius {@code ri} or below h 2 (the tower's floor).
     */
    static Mat scStairwell(int dx, int h, int dz, double ri, int Lh, int top) {
        if (Math.hypot(dx, dz) > ri || h < 2 || h > top) return null;
        if (dx == 0 && dz == 0) return h % 6 == 1 ? Mat.LIGHT_WARM : Mat.PALE;
        int s = (int) Math.floor(((Math.toDegrees(Math.atan2(dx, dz)) + 15 + 360) % 360) / 30);
        if (h == Lh) return s == (Lh - 4) % 12 || s == (Lh - 3) % 12 || s == (Lh - 2) % 12 ? Mat.AIR : Mat.PAVE;   // room to climb on
        int n = h - 1;
        return h < Lh && n <= Lh - 2 && n % 12 == s ? Mat.ASHLAR_TRIM : Mat.AIR;
    }

    static double scBridgeDist(int x, int z) { return segDist(x, z, SC_BRIDGE[0], SC_BRIDGE[1], SC_BRIDGE[2], SC_BRIDGE[3]); }

    /** The sky bridge: a paved deck 3 wide on a pale course, parapets of the court's path stone, open at both towers. */
    private static Mat scBridgeCell(int x, int y, int z) {
        int h = y - SC_F - SC_PLAZA_TOP;
        double d = scBridgeDist(x, z);
        double rp = Math.hypot(x - SC_PLAZA[0], z - SC_PLAZA[1]), rb = Math.hypot(x - SC_TOWER_B[0], z - SC_TOWER_B[1]);
        if (d > 2.3 || rp <= SC_PLAZA_TOWER_R + 0.1 || rb <= 4.6) return null;
        if (d <= 1.3) return h == -1 ? Mat.PALE : h == 0 ? Mat.PAVE : Mat.AIR;
        if (rp <= 6 || rb <= 6) return null;
        return h == 2 ? Mat.PATH_CAP : h >= 0 ? Mat.PATH_STONE : null;
    }

    private void strandCourt() {
        // the tunnel and its bridge, read against the cave as L1 built it: rock stays rock except in the tunnel's lane
        int X0 = SC_EAST + 1, X1 = SC_TUNNEL_X_IN;
        Mat[][][] was = new Mat[X1 - X0 + 1][5][];
        for (int i = 0; i <= X1 - X0; i++) for (int k = 0; k < 5; k++) was[i][k] = column(X0 + i, 440 + k);
        add(-220, SC_F - 34, 372, SC_EAST, SC_F + 2, 482, LabyrinthLayout::scIslandCell);
        add(SC_TEMPLE[0] - 10, SC_F, SC_TEMPLE[1] - 21, SC_TEMPLE[0] + 10, SC_F + 19, SC_TEMPLE[1] + 10, LabyrinthLayout::scTempleCell);
        add(SC_TOWER_A[0] - 7, SC_F, SC_TOWER_A[1] - 7, SC_TOWER_A[0] + 7, SC_F + 30, SC_TOWER_A[1] + 7, LabyrinthLayout::scTowerACell);
        add(SC_TOWER_B[0] - 6, SC_F, SC_TOWER_B[1] - 6, SC_TOWER_B[0] + 6, SC_F + 22, SC_TOWER_B[1] + 6, LabyrinthLayout::scTowerBCell);
        add(SC_GEM[0] - 6, SC_F, SC_GEM[1] - 6, SC_GEM[0] + 6, SC_F + 20, SC_GEM[1] + 6, LabyrinthLayout::scGemCell);
        add(SC_PLAZA[0] - 13, SC_F, SC_PLAZA[1] - 10, SC_PLAZA[0] + 13, SC_F + 30, SC_PLAZA[1] + 10, LabyrinthLayout::scPlazaCell);
        add(Math.min(SC_BRIDGE[0], SC_BRIDGE[2]) - 3, SC_F + 19, Math.min(SC_BRIDGE[1], SC_BRIDGE[3]) - 3,
                Math.max(SC_BRIDGE[0], SC_BRIDGE[2]) + 3, SC_F + 22, Math.max(SC_BRIDGE[1], SC_BRIDGE[3]) + 3, LabyrinthLayout::scBridgeCell);
        for (int h : new int[]{10, 14, 18})                                        // the plaza tower's brass hoops
            scHoop(SC_PLAZA[0], SC_PLAZA[1], SC_F + h, 6, (x, y, z) -> Math.hypot(x - SC_PLAZA[0], z - SC_PLAZA[1]) <= SC_PLAZA_TOWER_R ? Mat.ASHLAR : null);
        // the court's Shadow doors (user: the temple's, the gem door, the plaza tower's and its top door to the sky
        // bridge), each in front of a small room with treasure, its high windows the doors' bronze grille
        int tx = SC_TEMPLE[0], tz = SC_TEMPLE[1], px = SC_PLAZA[0], pz = SC_PLAZA[1];
        scShadowDoor(tx, SC_F + 8, tz - 8, STRAND_TEMPLE_SUNDIAL, STRAND_TEMPLE_SUNDIAL_COUNT, "temple");
        scShadowDoor(SC_GEM[0], SC_F + 1, SC_GEM[1] + 3, STRAND_GEM_SUNDIAL, STRAND_GEM_SUNDIAL_COUNT, "gem");
        scShadowDoor(px, SC_F + 1, pz + 4, STRAND_TOWER_SUNDIAL, STRAND_TOWER_SUNDIAL_COUNT, "temple");   // the plaza tower's two doors the temple's lattice, side pillars and all (user 2026-12-19 "Both ⑤ and ⑥")
        scShadowDoor(px, SC_F + SC_PLAZA_TOP, pz + 4, STRAND_TOWER_TOP_SUNDIAL, STRAND_TOWER_TOP_SUNDIAL_COUNT, "temple");
        pod(tx, SC_F + 12, tz, Dir.NORTH);                                         // on the cella's dais, facing the door
        pod(SC_GEM[0] + 2, SC_F + 14, SC_GEM[1] + 1, Dir.WEST);                    // the gem tower's upper floor
        pod(px - 3, SC_F + SC_PLAZA_TOP + 1, pz, Dir.EAST);                        // the plaza tower's top room
        pod(SC_TOWER_B[0] - 2, SC_F + 21, SC_TOWER_B[1] + 1, Dir.EAST);            // tower B's roof, over the bridge
        pod(SC_TOWER_B[0] + 1, SC_F + 21, SC_TOWER_B[1] + 2, Dir.NORTH);
        for (int h = 13; h <= 14; h++) {
            strandGrilles.add(new int[]{tx + 9, SC_F + h, tz, grillePart(2, h), 1});
            strandGrilles.add(new int[]{tx - 9, SC_F + h, tz, grillePart(2, h), 1});
            strandGrilles.add(new int[]{tx, SC_F + h, tz + 9, grillePart(2, h), 0});
        }
        for (int h = 14; h <= 15; h++) strandGrilles.add(new int[]{SC_GEM[0] + 4, SC_F + h, SC_GEM[1], grillePart(2, h), 1});
        for (int h = SC_PLAZA_TOP + 2; h <= SC_PLAZA_TOP + 3; h++)
            for (int side : new int[]{-4, 4}) strandGrilles.add(new int[]{px + side, SC_F + h, pz, grillePart(2, h), 1});
        strandRings.add(new int[]{-173, SC_F + 6, 451, Dir.WEST.ordinal(), 5});      // the swirl emblem's ring
        // round 4 (user: the gem and temple doors' frames looked cheap; frame them like the swirl emblem): crest rings
        // d7 on pale stone, the hole behind each rounded with stairs
        strandRings.add(new int[]{SC_TEMPLE[0], SC_F + 8, SC_TEMPLE[1] - 10, Dir.NORTH.ordinal(), 7});
        strandRings.add(new int[]{SC_GEM[0], SC_F + 1, SC_GEM[1] + 5, Dir.SOUTH.ordinal(), 7});
        // round 4 (user: use our own bronze bars): tower B's door and tower A's side windows are the Shadow doors' grille
        for (int dx = -1; dx <= 1; dx++)
            for (int h = 1; h <= 4; h++)
                if (h <= 3 || dx == 0) strandGrilles.add(new int[]{SC_TOWER_B[0] + dx, SC_F + h, SC_TOWER_B[1] - 4, grillePart(dx + 2, h), 0});
        for (int side : new int[]{-5, 5})
            for (int dz = -1; dz <= 1; dz++)
                for (int h = 9; h <= 13; h++)
                    if (win(dz, h - 9, 1, 1) == WinPart.OPEN)
                        strandGrilles.add(new int[]{SC_TOWER_A[0] + side, SC_F + h, SC_TOWER_A[1] + dz, grillePart(dz + 2, h), 1});
        add(-178, SC_F, 446, SC_EAST, SC_F + 11, 456, LabyrinthLayout::scSpoutCell);
        add(X0, SC_F - 1, 440, X1, SC_F + 5, 444, (x, y, z) -> {
            Mat[] col = was[x - X0][z - 440];
            boolean floor = col[SC_F] != null, rock = col[SC_F + 2] != null;
            boolean lane = z >= SC_TUNNEL_Z0 && z <= SC_TUNNEL_Z1;
            int h = y - SC_F;
            if (lane && h >= 1 && h <= 4) {   // round shoulders in the rock (a plant there loses its footing: air)
                Mat w = col[y];
                return h == 4 && z != 442 && w != null && !w.plant() ? null : Mat.AIR;
            }
            if (lane && !floor && h == 0) return Mat.PAVE;
            if (lane && !floor && h == -1) return Mat.PALE;
            if (floor || rock) return null;                                                     // the cave's own rock
            // the bridge over the gap between the hill and the court: its parapets
            if (h == 0 || h == 1) return Mat.PATH_STONE;
            if (h == 2) return Mat.PATH_CAP;
            return h == -1 ? Mat.PALE : null;
        });
        // the windmills: a slate pillar out of the clouds, a round banded tower, the hub on its east face
        for (int[] m : SC_MILLS) {
            int cx = m[0], cz = m[1];
            add(cx - 9, WALL_FOOT, cz - 9, cx + 9, SC_MILL_BASE + SC_MILL_HUB_H + 4, cz + 9, (x, y, z) -> scMillCell(x - cx, y, z - cz));
            windmillHubs.add(new WindmillHub(cx + SC_MILL_HOUSING + 1, SC_MILL_BASE + SC_MILL_HUB_H, cz, Dir.EAST, SC_MILL_SCALE, SC_MILL_REACH));
            for (int y : new int[]{50, 68, SC_MILL_BASE + 6, SC_MILL_BASE + 11, SC_MILL_BASE + 16})   // its brass hoops
                scHoop(cx, cz, y, 9, (x, yy, z) -> scMillCell(x - cx, yy, z - cz));
        }
        // the jump route: the island's bloom, the discs, the top
        for (int i = 0; i < SC_ROUTE.length; i++) {
            int[] c = SC_ROUTE[i];
            boolean top = i == SC_ROUTE.length - 1;
            if (!top) strandBlooms.add(new int[]{c[0] - 1, c[2] + 1, c[1] - 1});
            if (i == 0) {
                add(c[0] - 1, c[2] + 1, c[1] - 1, c[0], c[2] + 1, c[1], (x, y, z) -> Mat.BOUNCE);
                continue;
            }
            double R = top ? SC_TOP_R : SC_DISC_R;
            int e = (int) Math.ceil(R) + 1;
            add(c[0] - e, WALL_FOOT, c[1] - e, c[0] + e, c[2] + 3, c[1] + e, (x, y, z) -> scRouteCell(x, y, z, c, R, top));
        }
    }

    /** Distance to the nearest of the court's paths. */
    static double scPathDist(int x, int z) {
        double d = Double.MAX_VALUE;
        for (int[] p : SC_PATHS) d = Math.min(d, segDist(x, z, p[0], p[1], p[2], p[3]));
        return d;
    }

    /** How far inside the court island (x, z) is, roughly in blocks (> 0 inside). */
    static double scIsland(int x, int z) {
        if (x > SC_EAST) return -1;
        double nx = (x + 0.5 + 194) / 24.0, nz = (z + 0.5 - 429) / 51.0;
        double q = Math.pow(Math.pow(Math.abs(nx), 4) + Math.pow(Math.abs(nz), 4), 0.25);
        double body = (1 - q + 0.04 * (noise2(x / 5.0, z / 5.0, 701) - 0.5)) * 22.0;
        double spur = 3.5 - Math.hypot(x + 0.5 - SC_ROUTE[0][0], z + 0.5 - SC_ROUTE[0][1]);   // out to the route's bloom
        double apron = Math.min(Math.min(x + 179, SC_EAST + 1 - x), Math.min(z - 437, 447 - z));   // where the bridge lands
        return Math.max(body, Math.max(spur, apron));
    }

    private static Mat scIslandCell(int x, int y, int z) {
        double d = scIsland(x, z);
        if (d <= 0) return null;
        int h = y - SC_F;
        double path = scPathDist(x, z);
        if (h > 0) {
            boolean open = (x >= SC_EAST - 3 && z >= 439 && z <= 445)
                    || Math.hypot(x + 0.5 - SC_ROUTE[0][0], z + 0.5 - SC_ROUTE[0][1]) < 4.6;
            if (h == 1 && d < 1.0 && path > 2.0 && !open) return Mat.PATH_STONE;   // a low curb round the edge
            if (h == 1 && path > 1.6 && d >= 1.0 && hash(x, 703, z) < 0.16) return Mat.SHORT_GRASS;
            return null;
        }
        int depth = 3 + (int) Math.round(24 * Math.sqrt(Math.min(1, d / 14.0)) + 4 * (noise2(x / 6.0, z / 6.0, 705) - 0.5));
        if (h < -depth) return null;
        if (h == 0) return path <= 1.5 ? (hash(x, 707, z) < 0.3 ? Mat.PAVE_ALT : Mat.PAVE) : Mat.MOSS;
        return h >= -2 && d < 2.5 ? Mat.ASHLAR_TRIM : Mat.PALE;
    }

    /**
     * The temple (SR2 2036-2038): a round drum 19 across on a podium 7 high, its walls 11 high over the podium in the
     * pink ashlar, a cornice and a flat roof (its dome is not in the footage); on the north a porch on two columns over
     * the round door (round 4: a crest ring d7 round a green copper leaf set back in a rounded hole, so it reads round in blocks;
     * SR2's is about 3 across) and 7 steps down to the path; two cypresses east of it.
     */
    private static Mat scTempleCell(int x, int y, int z) {
        int tx = SC_TEMPLE[0], tz = SC_TEMPLE[1], dx = x - tx, dz = z - tz, h = y - SC_F;
        Mat tree = scCypress(x, y, z, -186, 451, 6);
        if (tree == null) tree = scCypress(x, y, z, -184, 454, 5);
        if (tree != null) return tree;
        double r = Math.hypot(dx, dz);
        // the steps: z tz-19 (1 up) to tz-14 (6 up), then the porch floor (7 up) at tz-13..tz-10
        int k = z - (tz - 20);
        if (k >= 1 && k <= 6 && Math.abs(dx) <= 3) {
            if (h <= 0) return null;
            if (Math.abs(dx) == 3) return h <= k ? Mat.PALE : h == k + 1 ? Mat.ASHLAR_TRIM : Mat.AIR;   // the cheeks
            return h < k ? Mat.PALE : h == k ? paveStair(Dir.SOUTH) : h <= k + 3 ? Mat.AIR : null;
        }
        boolean porch = Math.abs(dx) <= 4 && dz >= -13 && dz <= -10;
        // the round door on the drum's flat north face, its middle 11 up (round 4): a crest ring d7 in front of the wall
        // (strandRings), the hole in the wall rounded with stairs, the copper door leaf set back behind it
        if (dz == -9 && h >= 8 && h <= 14) { Mat c = crestHole(7, dx, h - 11, Dir.WEST); if (c != null) return c; }
        if (dz == -8 && scDoorCell(dx, h - 8)) return Mat.AIR;   // the Shadow door (scShadowDoor), where the copper leaf was
        if (porch) {
            if (h >= 1 && h <= 6) return Mat.PALE;
            if (h == 7) return Mat.PAVE;
            if ((dx == -3 || dx == 3) && dz == -12 && h >= 8 && h <= 14) return Mat.SKY_PILASTER;
            if (h >= 8 && h <= 14) return Mat.AIR;
            if (h == 15) return Mat.ASHLAR_TRIM;
            if (h == 16) return dz == -13 || Math.abs(dx) == 4 ? Mat.SKY_CORNICE : Mat.SKY_SLAB_TOP;
            return null;
        }
        if (r > 10 || h < 1) return null;
        if (h == 18) return r > 8.5 ? Mat.SKY_CORNICE : Mat.SKY_SMOOTH;
        if (r > 9.5 || h > 18) return null;
        if (h <= 7) return h == 1 && r > 8.5 ? Mat.ASHLAR_TRIM : Mat.PALE;   // the podium
        if ((dz == 0 && Math.abs(dx) == 9 || dx == 0 && dz == 9) && (h == 13 || h == 14)) return Mat.AIR;   // the cella's grille windows
        if (r <= 8.5) return scCellaCell(dx, h, dz, r);
        return h == 8 || h == 12 || h == 17 ? Mat.ASHLAR_TRIM : Mat.ASHLAR;   // the drum's face, courses that follow its curve
    }

    /**
     * The temple's cella behind its Shadow door (user: something to explore inside; SR2 has no footage of it): a round
     * room 15 across on the podium, 8 high, a treasure pod on a dais of three round steps in its middle; five niches in
     * the wall, moss on their sills and a warm lamp at their heads; grille windows high on the east, west and south.
     */
    private static Mat scCellaCell(int dx, int h, int dz, double r) {
        boolean wall = r > 7.5;
        if (h == 8) return wall ? Mat.PALE : r <= 3.5 ? Mat.ASHLAR_TRIM : Mat.PAVE;
        if (h >= 17) return Mat.PALE;
        if (wall) {
            double a = (Math.toDegrees(Math.atan2(dx, -dz)) + 360) % 360;   // 0 at the door
            if (a > 30 && a < 330 && Math.abs((a + 30) % 60 - 30) < 8)
                return h == 9 ? Mat.MOSS_CARPET : h == 10 ? Mat.AIR : h == 11 ? Mat.LIGHT_WARM : Mat.PALE;
            boolean win = (dz == 0 && Math.abs(dx) == 8) || (dx == 0 && dz == 8);
            return win && (h == 13 || h == 14) ? Mat.AIR : Mat.PALE;
        }
        if (h == 9 && r <= 3.5 || h == 10 && r <= 2.5 || h == 11 && r <= 1.5) return Mat.ASHLAR_TRIM;   // the dais
        return Mat.AIR;
    }

    /** A cypress (SR2 2036: blue-green, 1.5-2 doors tall): a short trunk and a narrow spire of leaves, {@code H} high. */
    private static Mat scCypress(int x, int y, int z, int tx, int tz, int H) {
        int dx = x - tx, dz = z - tz, h = y - SC_F, m = Math.abs(dx) + Math.abs(dz);
        if (h < 1 || h > H || m > 1) return null;
        if (m == 0) return h <= 2 ? Mat.LOG : Mat.CYPRESS;
        return h >= 3 && h <= H - 2 ? Mat.CYPRESS : null;
    }

    /**
     * A round court tower's shell (round 2: coursed ashlar with a trim course every 6, so the curve reads, SR2 2040/2060
     * being round): a trim course at its foot, a cornice and crenels at {@code H}.
     */
    private static Mat scTowerBody(int dx, int h, int dz, double R, int H) {
        double r = Math.hypot(dx, dz);
        if (h < 1 || h > H + 1) return null;
        if (h == 1) return r <= R + 0.6 ? Mat.ASHLAR_TRIM : null;
        if (h == H) return r <= R + 0.6 ? Mat.SKY_CORNICE : null;
        if (h == H + 1) {
            if (r > R || r <= R - 1) return null;
            double a = Math.atan2(dz, dx) + Math.PI;
            return ((int) Math.floor(a / (Math.PI / 8))) % 2 == 0 ? Mat.PALE : null;
        }
        if (r > R) return null;
        if (r <= R - 1) return Mat.PALE;
        return h % 6 == 0 ? Mat.ASHLAR_TRIM : Mat.ASHLAR;
    }

    /**
     * Tower A (SR2 2040): 11 across, 28 high; on the south a round-headed wooden door (the Sky's curved arch stones over
     * a 3-wide opening, a wooden leaf set back behind it), on its east and west faces a small round-headed window, dark.
     */
    private static Mat scTowerACell(int x, int y, int z) {
        int dx = x - SC_TOWER_A[0], dz = z - SC_TOWER_A[1], h = y - SC_F;
        WinPart door = win(dx, h - 1, 1, 3);
        if (dz == 5 && h >= 1 && door != WinPart.OFF) {
            if (door == WinPart.SILL) return null;
            return door == WinPart.OPEN ? Mat.AIR : winStone(door, dx, 1, 0);
        }
        if (dz == 4 && h >= 1 && h <= 4 && Math.abs(dx) <= 1) return Mat.WOOD_DARK;       // the wooden leaf
        int ax = Math.abs(dx);
        WinPart w = win(dz, h - 9, 1, 1);                                                    // the side windows
        if (ax == 5 && w != WinPart.OFF) return w == WinPart.OPEN ? Mat.AIR : winStone(w, dz, 0, 1);
        if (ax == 4 && Math.abs(dz) <= 1 && (w == WinPart.OPEN || w.head())) return Mat.DARK;   // dark inside
        return scTowerBody(dx, h, dz, 5.5, 28);
    }

    /** Tower B (SR2 2060): 9 across, 20 high, a latticed door in a wooden arch on the north. */
    private static Mat scTowerBCell(int x, int y, int z) {
        int dx = x - SC_TOWER_B[0], dz = z - SC_TOWER_B[1], h = y - SC_F;
        int adx = Math.abs(dx);
        boolean arch = adx <= 1 && h >= 1 && h <= 3 || dx == 0 && h == 4;
        if (dz == -4 && arch) return Mat.AIR;                                    // the grille (strandGrilles)
        if (dz == -3 && arch) return Mat.AIR;                                    // dark behind it
        if (dz == -4 && (adx == 2 && h >= 1 && h <= 3 || adx == 1 && h == 4)) return Mat.WOOD_DARK;   // the wooden arch
        if (dz == -4 && dx == 0 && h == 5) return Mat.KEYSTONE;
        if (h == 21 && scBridgeDist(x, z) <= 1.5) return Mat.AIR;               // the sky bridge comes in over the crenels
        return scTowerBody(dx, h, dz, 4.5, 20);
    }

    /**
     * The gem door (SR2 2066-2074) on a tower 9 across and 18 high north of the plaza: a round stone door 5 across set
     * back in a brass ring 7 across, a diamond of gem in its middle, three beads on the ring; over it, 13 up, the shell
     * fan (2070-2080, 7 across, it does not turn).
     */
    private static Mat scGemCell(int x, int y, int z) {
        int dx = x - SC_GEM[0], dz = z - SC_GEM[1], h = y - SC_F, cy = 4;
        double d = Math.hypot(dx, h - cy);
        if (dz == 5 && h >= 1) {
            if (d <= 3.5) return Mat.AIR;          // round 4: the crest ring d7's cells (strandRings), in front of the wall
            double f = Math.hypot(dx, h - 13);
            if (h == 13 && Math.abs(dx) <= 3) return Mat.BRONZE;                           // the fan's hinge
            if (h > 13 && f <= 3.2) {
                double a = Math.toDegrees(Math.atan2(h - 13, dx));
                return a % 30 < 9 || a % 30 > 21 ? Mat.GOLD_PALE : Mat.SKY_SMOOTH;          // its ribs
            }
            return null;
        }
        if (dz == 4 && h >= 0 && h <= 9 && Math.abs(dx) <= 4) {
            Mat c = h >= 1 && h <= 7 ? crestHole(7, dx, h - cy, Dir.WEST) : null;
            if (c != null) return c;
            return dx == 0 && h == 8 ? Mat.AMETHYST : Mat.PALE;           // the portal wall, its round hole, the gem over it
        }
        if (dz == 3 && scDoorCell(dx, h - 1)) return Mat.AIR;            // the Shadow door (scShadowDoor), where the stone door was
        if (dz == 0 && (dx == 3 || dx == 4) && (h == 14 || h == 15)) return Mat.AIR;   // the upper floor's grille window
        Mat in = scStairwell(dx, h, dz, 2.5, 13, 16);
        return in != null ? in : scTowerBody(dx, h, dz, 4.5, 18);
    }

    /**
     * The gold ring plaza (SR2 2062-2066, 2084): 17 across, rings of the two golds, its middle a block up; a column 3
     * across and 13 high in the middle with three copper bands; the red planter on its east edge; cypresses west of it.
     */
    private static Mat scPlazaCell(int x, int y, int z) {
        int dx = x - SC_PLAZA[0], dz = z - SC_PLAZA[1], h = y - SC_F;
        Mat tree = scCypress(x, y, z, -203, 404, 6);
        if (tree == null) tree = scCypress(x, y, z, -204, 399, 5);
        if (tree == null) tree = scCypress(x, y, z, -202, 409, 5);
        if (tree != null) return tree;
        // the red-brown planter: 3 x 5, 3 high, in Ember Valley's red clay, flowering azaleas in it
        if (dx >= 10 && dx <= 12 && dz >= -2 && dz <= 2) {
            boolean in = dx == 11 && Math.abs(dz) <= 1;
            if (h >= 1 && h <= 2) return Mat.CLAY_RED;
            if (h == 3) return in ? Mat.MOSS : Mat.CLAY_RED;
            if (h == 4) return in ? Mat.AZALEA_FLOWERING : null;
            return null;
        }
        double r = Math.hypot(dx, dz);
        if (r > 8.5) return null;
        if (r <= SC_PLAZA_TOWER_R + 0.6 && h >= 1) {
            // user: the column is a tower now, 9 across, a Shadow door at its foot and one at its top room onto the sky
            // bridge, a stair inside; its hoops are brass bands (strandBands)
            if (dz == 4 && (scDoorCell(dx, h - 1) || scDoorCell(dx, h - SC_PLAZA_TOP))) return Mat.AIR;
            if (dz == 0 && Math.abs(dx) == 4 && (h == SC_PLAZA_TOP + 2 || h == SC_PLAZA_TOP + 3)) return Mat.AIR;   // grille windows
            Mat in = scStairwell(dx, h, dz, SC_PLAZA_TOWER_R - 1, SC_PLAZA_TOP, SC_PLAZA_TOWER_H - 2);
            if (in != null) return in;
            Mat b = scTowerBody(dx, h, dz, SC_PLAZA_TOWER_R, SC_PLAZA_TOWER_H);
            if (b != null) return b;
        }
        if (h == 0) return r < 4.5 ? Mat.PALE : r < 5.5 ? Mat.GOLD_FLOW : r < 7.5 ? Mat.GOLD_PALE : Mat.GOLD_FLOW;
        if (h == 1) return r < 2.5 ? Mat.GOLD_PALE : r < 3.5 ? Mat.GOLD_FLOW : r < 4.5 ? Mat.GOLD_PALE : Mat.AIR;
        return h <= 3 ? Mat.AIR : null;
    }

    /**
     * The swirl spout (SR2 2044): a wall south of the bridge with a round swirl emblem 5 across on its face (round 3:
     * the 材質 session's brass ring d5 round it, strandRings; inside, set into the wall, an S in a dark gold on pale
     * stone); the water comes out of a mouth under the emblem and falls into a basin at the wall's foot.
     */
    private static Mat scSpoutCell(int x, int y, int z) {
        int h = y - SC_F, dz = z - 451, dh = h - 8;
        if (x == -173 && Math.abs(dz) <= 2 && Math.abs(dh) <= 2) return Mat.AIR;            // the ring's cells
        if (x == -172 && Math.abs(dz) <= 1 && Math.abs(dh) <= 1) {
            boolean s = dz == 0 || dh == 1 && dz == 1 || dh == -1 && dz == -1;
            return s ? Mat.GOLD_FLOW : Mat.SKY_SMOOTH;                                       // the swirl
        }
        if (x >= -172) {
            if (z < 448 || z > 454 || h < 1 || h > 10) return null;
            return h == 10 ? Mat.ASHLAR_TRIM : Mat.PALE;
        }
        if (x == -173 && z == 451 && h == 5) return Mat.WATER;                              // the mouth under it
        if (x == -174 && z == 451 && h >= 1 && h <= 5) return Mat.FALL_WATER;
        double r = Math.hypot(x + 175, z - 451);
        if (r <= 2.2) return h == 0 ? Mat.WATER : h >= 1 && h <= 3 ? Mat.AIR : null;
        if (r <= 3.2 && h == 1) return Mat.PATH_STONE;
        return null;
    }

    /** One cell of a court windmill, (dx, dz) from its axis; it faces east. */
    private static Mat scMillCell(int dx, int y, int dz) {
        double r = Math.hypot(dx, dz), R = SC_MILL_R;
        int h = y - SC_MILL_BASE;
        if (h < 0) {   // the tower's lower part, out of the clouds: 15 across at its foot, drawn in to 11 under the ledge
            double t = (double) (y - WALL_FOOT) / (SC_MILL_BASE - WALL_FOOT);
            double Rl = SC_MILL_FOOT_R + (R - SC_MILL_FOOT_R) * t;
            if (y == WALL_FOOT || y == WALL_FOOT + 1) return r <= Rl + 0.8 ? Mat.ASHLAR_TRIM : null;    // its foot
            if (y == 59 || y == 60) return r <= Rl + (y == 60 ? 1.6 : 0.8) ? Mat.ASHLAR_TRIM : null;  // a ledge at its middle
            if (r > Rl) return null;
            if (r <= Rl - 1) return Mat.PALE;
            return (y - WALL_FOOT) % 8 == 0 ? Mat.ASHLAR_TRIM : Mat.ASHLAR;
        }
        int hh = h - SC_MILL_HUB_H;
        if (dx == SC_MILL_HOUSING && Math.abs(dz) <= 1 && Math.abs(hh) <= 1) return Mat.BRONZE;   // the axle housing
        if (hh == 0 && dz == 0 && dx >= 0 && dx < SC_MILL_HOUSING) return Mat.BRONZE;           // the axle over the dome
        if (h == 0) return r <= R + 1.5 ? Mat.ASHLAR_TRIM : null;
        if (h == 1) return r <= R + 0.6 ? Mat.ASHLAR_TRIM : null;
        if (h == 19) return r <= R + 0.5 ? Mat.ASHLAR_TRIM : null;
        // round 4 (user: a dome over the axle's root, SR2 2159's round caps): a verdigris dome on eight brass ribs, high
        // enough to close over the axle, which leaves it from the dome's side for the housing and the rotor; a finial
        if (h >= 20 && h <= SC_MILL_HUB_H + 3) {
            double f = (h - 19.5) / (SC_MILL_HUB_H - 19.5 + 2.5), rr = (R + 0.2) * Math.sqrt(Math.max(0, 1 - f * f)) + 0.3;
            if (r > rr) return h == SC_MILL_HUB_H + 3 && r < 0.5 ? Mat.BRASS : null;
            boolean rib = r > rr - 1.2 && Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) + Math.PI / 8, Math.PI / 4)) * Math.max(r, 1) < 0.55;
            return h == 20 ? Mat.ASHLAR_TRIM : rib ? Mat.BRASS : Mat.COPPER_ROOF;
        }
        if (h > SC_MILL_HUB_H + 3) return null;
        if (r > R) return null;
        if (r > R - 1 && Math.abs(Math.IEEEremainder(Math.atan2(dz, dx), Math.PI / 4)) * r < 0.6) return Mat.SKY_PILASTER;
        return Mat.PALE;
    }

    /** One cell of the jump route's disc (or the top) {@code c}: its floor, the bloom on a disc, the column under it. */
    private static Mat scRouteCell(int x, int y, int z, int[] c, double R, boolean top) {
        double r = Math.hypot(x + 0.5 - c[0], z + 0.5 - c[1]);
        int h = y - c[2];
        boolean core = x >= c[0] - 1 && x <= c[0] && z >= c[1] - 1 && z <= c[1];
        if (h == 0) return r <= R ? (r > R - 0.9 ? Mat.ASHLAR_TRIM : top ? Mat.MOSS : Mat.PAVE) : null;
        if (h > 0) {
            if (!top) return h == 1 && core ? Mat.BOUNCE : null;
            // the top's low wall (SR2 2143), open toward the last disc
            if (r <= R && r > R - 1 && h <= 2) {
                int[] p = SC_ROUTE[SC_ROUTE.length - 2];
                double toward = angle(p[0] - c[0], p[1] - c[1]), a = angle(x + 0.5 - c[0], z + 0.5 - c[1]);
                if (Math.abs(angDiff(a, toward)) < 38) return null;
                return h == 1 ? Mat.PATH_STONE : Mat.PATH_CAP;
            }
            return h == 1 && r <= R - 1 && hash(x, 709, z) < 0.35 ? Mat.SHORT_GRASS : null;
        }
        // underneath: drawn in to one column down to the clouds
        int k = -h;
        double rr = top ? R - 0.9 - 0.9 * (k - 1) : k == 1 ? 1.6 : k == 2 ? 1.0 : 0;
        if (rr >= 0.7) return r <= rr ? Mat.PALE : null;
        return x == c[0] - 1 && z == c[1] - 1 ? Mat.SLATE_PILLAR : null;
    }

    /** The distant arcade bays that stand: {side (0 north, 1 south, 2 west, 3 east), start}, for the tests. */
    final List<int[]> distantBays = new ArrayList<>();

    /** The top of the distant arcades' stepped plinths. */
    static final int ARCADE_PLINTH_TOP = WALL_FOOT + 16;

    /**
     * One cell of a distant arcade bay: {@code b} 0-23 along it (piers at 0-3 and 20-23), {@code k} -1..1 across; out
     * to b -6..29 and k -7..7 its piers' stepped plinths (out to 5 at the foot, so the arcade does not stand on nothing
     * seen end on, from the Terrarium), a few fallen blocks on their steps, its string courses as ledges a block proud
     * of both faces, and a skirt of cloud round the foot.
     */
    private static Mat distantCell(int b, int y, int k, boolean alongX) {
        int ak = Math.abs(k);
        boolean body = b >= 0 && b <= DISTANT_BAY + 3 && ak <= 1 && y >= WALL_FOOT;
        // how many steps out past a pier's footprint (b 0-3 or 20-23, k -1..1) the cell is
        int outB = b < 0 ? -b : b <= 3 ? 0 : b < 12 ? b - 3 : b < 20 ? 20 - b : b <= 23 ? 0 : b - 23;
        int out = Math.max(ak - 1, outB);
        if (out > 0 && y >= WALL_FOOT && y <= ARCADE_PLINTH_TOP) {
            if (out <= (ARCADE_PLINTH_TOP - y) / 4) return y == ARCADE_PLINTH_TOP - 4 * out ? Mat.ASHLAR_TRIM : Mat.ASHLAR;   // a step
            if (out <= 4 && y == ARCADE_PLINTH_TOP - 4 * out + 1 && hash(b * 7 + k, y, alongX ? 1 : 2) < 0.12) return Mat.ASHLAR;   // fallen on it
        }
        if (body) return distantBody(b, y, k, alongX);
        if (ak == 2 && b >= 0 && b <= DISTANT_BAY + 3 && (y == 100 || y == 118 || y == 158) && distantBody(b, y, 0, alongX) != null)
            return Mat.ASHLAR_TRIM;   // a ledge
        // the cloud skirt round the foot
        return y >= WALL_FOOT - 3 && y <= WALL_FOOT + 4 && out <= 6.5 - (y - WALL_FOOT + 3) * 0.45 + 1.5 * (noise2(b / 2.5, k / 2.5 + y / 3.0, 147) - 0.5) ? Mat.CLOUD : null;
    }

    private static Mat distantBody(int b, int y, int k, boolean alongX) {
        if (y <= WALL_FOOT + 1 && b >= 4 && b <= DISTANT_BAY - 1) return null;
        double dx = b - 11.5;
        // tier 1: 34-100 then its arch to 108; tier 2: 118-158 then its arch to 166; an attic and cornice to 176
        int[][] tiers = {{WALL_FOOT, 100}, {118, 158}};
        for (int[] tr : tiers) {
            if (b < 4 || b > DISTANT_BAY - 1) break;
            if (y >= tr[0] && y <= tr[1] && Math.abs(dx) < 8) return null;
            if (y > tr[1]) {
                double d = Math.hypot(dx, y - tr[1]);
                if (d < 8) return null;
                if (d < 9.2) return roundRingStone(dx, y - tr[1], alongX);   // the arch ring
            }
        }
        if (y == 100 || y == 158 || y == 112 || y == 118 || y == DISTANT_TOP) return Mat.ASHLAR_TRIM;   // imposts, string courses, the top
        if (y == DISTANT_TOP - 3 && Math.abs(k) == 1) return Mat.SKY_CORNICE;   // the cornice moulding
        if (y >= DISTANT_TOP - 2) return Math.abs(k) == 1 ? Mat.SKY_SMOOTH : Mat.ASHLAR;
        return Mat.ASHLAR;
    }

    /**
     * The great cave's two great pipes (user's SR2 Lava Depths analysis): one laid across the river's gorge as a bridge,
     * its round back flush with the walk on both sides and its ends sunk in the rock, and one out of the north wall
     * over the river, its mouth spilling lava (HubVol's spout). Pipes are drawn into air only, so they stop at the rock.
     */
    /** A 2 x 2 pipe over frame columns u and u + 1 from its open mouth at v = vMouth to v = vEnd, its mouth a ring. */
    /**
     * The thick round frame set in the wall where great pipes go in (SR2 7:41:09 t=27668-27669: a teal ring round the
     * pipe, a size bigger than it, with a narrow upright slot either side; user: 「加牆上大圓框」, the brass collar kept):
     * in the wall's slice {@code v}, every cell within {@code r} of a pipe's centre that is not a pipe's 4 x 4 shell, so
     * pipes side by side share theirs; and a strip of {@code slot} either side. {@code cores}: each pipe's first core
     * column u, left to right; {@code y} the cores' lower row. A piece of its own, laid after the room's: it wins there.
     */
    private void wallRing(Frame f, int[] cores, int v, int y, double r, Mat ring, Mat slot) {
        int ri = (int) Math.ceil(r), lo = cores[0], hi = cores[cores.length - 1];
        local(f, lo - ri - 3, hi + ri + 4, v, v, y - ri - 1, y + ri + 2, (u, vv, yy) -> {
            int dh = yy - y;
            for (int c : cores) if (u - c >= -1 && u - c <= 2 && dh >= -1 && dh <= 2) return null;   // the shells
            for (int c : cores) if (Math.hypot(u - c - 0.5, dh - 0.5) <= r) return ring;
            if (slot != null && (u == lo - ri - 2 || u == hi + ri + 3) && dh >= -2 && dh <= 3) return slot;
            return null;
        });
    }

    /** A great pipe's brass collar: the ring of its 4 x 4 shell at slice {@code v} (core columns u, u+1, lower row y). */
    private void greatPipeCollar(Frame f, int u, int v, int y) {
        for (int du = -1; du <= 2; du++)
            for (int dh = -1; dh <= 2; dh++)
                if (du < 0 || du > 1 || dh < 0 || dh > 1) pipeCollars.add(new int[]{f.x(u + du, v), y + dh, f.z(u + du, v)});
    }

    private static PipeRun mouthRun(Frame f, int u, int vMouth, int vEnd, int y) {
        int[] a = {f.x(u, vMouth), f.z(u, vMouth)}, b = {f.x(u + 1, vEnd), f.z(u + 1, vEnd)};
        boolean alongX = f.x(0, 1) != f.x(0, 0);
        int lo = alongX ? Math.min(a[0], b[0]) : Math.min(a[1], b[1]), len = Math.abs(alongX ? b[0] - a[0] : b[1] - a[1]) + 1;
        int mouth = (alongX ? a[0] : a[1]) - lo;
        return new PipeRun(Math.min(a[0], b[0]), y, Math.min(a[1], b[1]), alongX ? 0 : 2, len, mouth);
    }

    private void lavaPipes(Frame hub, int FH) {
        // the bridge: frame columns u -8 and -7 (between the stone bridge and the broken one), v -1 to 24, its top row at
        // the walk's height
        int[] a = {hub.x(-8, -1), hub.z(-8, -1)}, b = {hub.x(-7, 24), hub.z(-7, 24)};
        boolean alongZ = hub.x(0, 1) == hub.x(0, 0);
        pipes.add(alongZ ? new PipeRun(Math.min(a[0], b[0]), FH - 1, Math.min(a[1], b[1]), 2, Math.abs(b[1] - a[1]) + 1)
                : new PipeRun(Math.min(a[0], b[0]), FH - 1, Math.min(a[1], b[1]), 0, Math.abs(b[0] - a[0]) + 1));
        // the spout: two columns from u = SPOUT_U, from its ring mouth at v = SPOUT_V back 7, its end sunk in the wall
        int su = HubVol.SPOUT_U, sv = HubVol.SPOUT_V;
        pipes.add(mouthRun(hub, su, sv, sv + HubVol.SPOUT_BACK + 1, FH + HubVol.SPOUT_H).cored());   // a great pipe (greatPipe)
        for (int u = su; u <= su + 1; u++) for (int dv = 0; dv <= 2; dv++) liveColumn(hub, u, sv - dv, FH + HubVol.RIVER_H, FH + HubVol.SPOUT_H + 1);
        channelGuard(hub, su - 1, su + 2, sv - 2, sv + HubVol.SPOUT_BACK + 1, FH + HubVol.SPOUT_H - 1, FH + HubVol.SPOUT_H + 2);
        greatPipeCollar(hub, su, sv + 1, FH + HubVol.SPOUT_H);
        wallRing(hub, new int[]{su}, sv + 2, FH + HubVol.SPOUT_H, RING_R, Mat.BRASS, null);   // brass wall frame stands out from lava rock
    }

    /**
     * Lava Depths (video 9:09-9:21, 11:20-11:26): one natural cave system. The arrival cave opens into a rock tunnel
     * down to the great cave, where a lava river runs across under a stone bridge; a rock tunnel climbs from it to the
     * Impossible Sky. Stone is kept for what the mechanisms need, as ruins sunk into the rock: the statue door, the
     * two vaults and the exit to bridge 3, with a few broken arches and columns in the cave.
     */
    private void lava() {
        LabyrinthZone L = LabyrinthZone.LAVA;
        int FE = 71, FH = L.floor;
        Frame hub = new Frame(300, 20, Dir.WEST);
        Frame c1 = new Frame(300, 240 - CAVE_MOUTH, Dir.NORTH), c2 = new Frame(278, 20, Dir.WEST);
        int len1 = 185 - (CAVE_MOUTH - 13), len2 = 108;
        List<CaveVol> sys = new ArrayList<>();
        sys.add(new TunnelVol(L, c1, len1, FE, FH, true, false, -1, 71));
        sys.add(new HubVol(L, hub, FH, 73));
        sys.add(new TunnelVol(L, c2, len2, FH, 80, false, true, 3, 79));
        caveSystem(sys);
        lavaPipes(hub, FH);
        module("lava_corridor_entry", L, "corridor", c1, 0, len1, -7, 7, FH - 5, FE + 17);
        anchor("lava_corridor_entry", c1.x(len1 / 2, 2), runFloor(len1 / 2, len1, FE, FH), c1.z(len1 / 2, 2), 6);
        module("lava_hub", L, "cave", hub, -27, 27, -26, 26, FH - 8, FH + 27);
        anchor("lava_hub", hub.x(10, -6), FH, hub.z(10, -6), 5);
        anchor("lava_hub", hub.x(-12, -8), FH, hub.z(-12, -8), 5);
        anchor("lava_hub", hub.x(-14, 1), FH, hub.z(-14, 1), 5);
        module("lava_corridor_sky", L, "corridor", c2, 0, len2, -7, 7, FH - 5, 80 + 17);
        anchor("lava_corridor_sky", c2.x(len2 / 2, 2), runFloor(len2 / 2, len2, FH, 80), c2.z(len2 / 2, 2), 6);
        // arrive in a cave; its far end meets the tunnel at a half-buried arch
        Frame arrival = new Frame(300, 240, Dir.NORTH);
        cave("lava_entry_cave", L, arrival, FE, true);
        // the arrival spout's pipe: frame columns u 14-15, from its ring mouth at v ARRIVAL_SPOUT_V 4 back into the east wall
        pipes.add(mouthRun(arrival, 14, ARRIVAL_SPOUT_V, ARRIVAL_SPOUT_V + 2, FE + ARRIVAL_SPOUT_H).cored());   // a great pipe (greatPipe)
        for (int u = 14; u <= 15; u++) for (int dv = 0; dv <= 2; dv++) liveColumn(arrival, u, ARRIVAL_SPOUT_V - dv, FE - 1, FE + ARRIVAL_SPOUT_H + 1);
        channelGuard(arrival, 13, 16, ARRIVAL_SPOUT_V - 2, ARRIVAL_SPOUT_V + 2, FE + ARRIVAL_SPOUT_H - 1, FE + ARRIVAL_SPOUT_H + 2);
        greatPipeCollar(arrival, 14, ARRIVAL_SPOUT_V + 1, FE + ARRIVAL_SPOUT_H);
        wallRing(arrival, new int[]{14}, ARRIVAL_SPOUT_V + 2, FE + ARRIVAL_SPOUT_H, RING_R, Mat.BRASS, Mat.BRASS);
        // the statue's mouth lava, its upper basin and the notch it spills through, live too
        for (int dv = 2; dv <= 7; dv++) liveColumn(arrival, STATUE_U, STATUE_V + dv, FE + 1, FE + STATUE_H);   // from the step's floor
        // the stair, its walls and a block of floor either side stay bare (no magma on the walls or at their feet)
        channelGuard(arrival, STATUE_U - 2, STATUE_U + 2, STATUE_V - 1, STATUE_V + 8, FE, FE + STATUE_H + 3);
        // coordinator: no wall or roof fall within 8 of the stair either (one 5 off still looked like it touched it)
        int[] g = channelGuards.get(channelGuards.size() - 1);
        fallKeepOff.add(new int[]{g[0], g[2], g[3], g[5]});
        // and the statue across from it (t=33040): a gateless plort statue, 2.5 times a gate statue, facing the cave. SR2's
        // is its Boom switch (PlortSwitch_boom_terrariumtunnel: the magma spills from it; docs STATUES.md)
        mechs.add(new Mech(arrival.x(STATUE_U, STATUE_V), FE + STATUE_H, arrival.z(STATUE_U, STATUE_V), MechKind.PLORT_STATUE,
                arrival.alongV(1), "", 0, null, "boom|boom||2.5|0.4|lava"));   // its lips just into the lava cell, drips at the mouth
        // 3 Rock statues and a Boom statue by the west door open the shortcut to the Impossible Sky
        int[][] at = new int[4][];
        int[] us = {11, 14, 17, 20};
        for (int i = 0; i < 4; i++) at[i] = new int[]{hub.x(us[i], -15), hub.z(us[i], -15)};
        // the first is SR2's big one (user 2026-12-22: keep its 35 degrees, make it bigger): 1.5 of its 3.22 wide body is
        // 4.9 of ours, on the edge of the rock shelf behind the row, 4 over the floor, looking down as SR2's does from its
        // wall. Leaning, its foot stands clear of the shelf behind: rock fills that, and it sits half sunk in it
        int ru = 13, rv = -20, shelf = FH + 5;
        at[0] = new int[]{hub.x(ru, rv), hub.z(ru, rv), shelf, 49};
        int[] rise = {1, 2, 3, 3};   // 1 to 4 behind it
        for (int b = 0; b < rise.length; b++) for (int du = -2; du <= 2; du++)
            for (int h = 0; h < rise[b] - (Math.abs(du) == 2 ? 1 : 0); h++)
                block(hub.x(ru + du, rv - 1 - b), shelf + h, hub.z(ru + du, rv - 1 - b), Mat.CAVE_ROCK);
        statues(LAVA_STATUE_GATE, hub.alongV(1), FH + 2, new String[]{"rock", "rock", "rock", "boom"},
                new int[]{35, 0, -4, 0}, at);   // PlortSwitch_rock_FinalDoor, _rock_A, _rock_B, _Underground
        gateWall("lava_statue_door", L, c2, 3, FH, true, 3, MechKind.PLORT_DOOR, LAVA_STATUE_GATE, 0);
        roomAt(L, hub, 0, +1, FH, RoomKind.UNSTABLE_VAULT);
        roomAt(L, hub, -17, -1, FH, RoomKind.TREASURE);
    }

    // ------------------------------------------------------------------ module: cave system (Lava Depths)

    /** A volume of a cave system: null outside it, {@link #ROCK} in its rock shell, else what fills the cave there. */
    interface CaveVol {
        int[] box();
        Mat at(int x, int y, int z);
    }

    /** Marker for "rock shell" (resolved to cave rock); never placed itself. */
    private static final Mat ROCK = Mat.CRACK;
    /** Marker for the outermost layer of a rock shell, what is seen from outside (resolved to {@link #volcanic}). */
    private static final Mat SKIN = Mat.GILDED;

    /**
     * The Lava Depths' outside, seen from the other zones: the cave rock, mostly its darker shade, and now and then a
     * glowing magma crack.
     */
    static Mat volcanic(int x, int y, int z) {
        // the zone keeps its one grey-purple rock (#93: no black rock); the outside reads volcanic by its crags,
        // ledges and keel, darker for having few light patches, with a glowing magma crack here and there
        if (hash(x, y + 903, z) < 0.006) return Mat.MAGMA;
        return noise2((x + y * 0.4) / 3.5, (z - y * 0.4) / 3.5, 901) > 0.82 ? Mat.CAVE_ROCK_LIGHT : Mat.CAVE_ROCK;
    }

    /** Keels and undersides stop above the cloud sea's safe line (nothing solid below Y34 away from the core). */
    static final int KEEL_MIN_Y = 36;

    /** Ledge bands round a rock face: every 5 up (a wavy line), the face stands 1.5 further out. */
    static double ledge(int x, int y, int z, int seed) {
        return Math.floorMod(y + (int) Math.round(3 * noise2(x / 8.0, z / 8.0, seed + 11)), 5) == 0 ? 1.5 : 0;
    }

    /**
     * Joins cave volumes into one: whatever a volume puts inside itself (air, lava, a column) wins over another's rock
     * shell, so tunnels and caves open into each other wherever they meet.
     */
    private void caveSystem(List<CaveVol> vols) {
        List<CaveVol> all = List.copyOf(vols);
        Shape joined = (x, y, z) -> {
            boolean rock = false, skin = false;
            for (CaveVol c : all) {
                int[] b = c.box();
                if (x < b[0] || x > b[3] || y < b[1] || y > b[4] || z < b[2] || z > b[5]) continue;
                Mat m = c.at(x, y, z);
                if (m == null) continue;
                if (m == ROCK) { rock = true; continue; }
                if (m == SKIN) { skin = true; continue; }
                return m;
            }
            return rock ? caveRock(-1000, x, y, z, 71) : skin ? volcanic(x, y, z) : null;
        };
        for (CaveVol c : all) { int[] b = c.box(); add(b[0], b[1], b[2], b[3], b[4], b[5], joined); }
    }

    private static Mat caveLight(int x, int y, int z, int fl, int cl, double rate) {
        double lh = hash(x, y, z + 5);
        if (y == fl + 1 && lh < rate) return Mat.GLOW_F;
        if (y == cl - 1 && lh < rate * 0.8) return Mat.GLOW_C;
        return null;
    }

    /** Stalactite hanging from a roof at {@code cl} over a floor at {@code fl}, or null. */
    private static boolean stalactite(int x, int y, int z, int fl, int cl) {
        if (hash(x, 7, z) >= 0.06) return false;
        int len = 1 + (int) (hash(x, 8, z) * 4);
        return cl - len > fl + 4 && y >= cl - len;
    }

    /**
     * A rock tunnel along a frame, following a corridor's walkable climb ({@link #runFloor}): rough walls and roof,
     * stalactites, a broken stone rib every 40 blocks, a stone portal at a facade end, and at {@code gateU} a narrow
     * stone doorway in the rock for a gate wall.
     */
    private final class TunnelVol implements CaveVol {
        final ZonePalette p; final Frame f; final int len, f0, f1, gateU, seed; final boolean facadeStart, facadeEnd;
        final int[] box;
        TunnelVol(LabyrinthZone zn, Frame f, int len, int f0, int f1, boolean facadeStart, boolean facadeEnd, int gateU, int seed) {
            this.p = ZonePalette.of(zn); this.f = f; this.len = len; this.f0 = f0; this.f1 = f1; this.gateU = gateU; this.seed = seed;
            this.facadeStart = facadeStart; this.facadeEnd = facadeEnd;
            int xa = f.x(-3, -16), xb = f.x(len + 3, 16), za = f.z(-3, -16), zb = f.z(len + 3, 16);
            box = new int[]{Math.min(xa, xb), Math.min(f0, f1) - 20, Math.min(za, zb), Math.max(xa, xb), Math.max(f0, f1) + 18, Math.max(za, zb)};
        }
        public int[] box() { return box; }
        public Mat at(int x, int y, int z) {
            int u = f.u(x, z), v = f.v(x, z), av = Math.abs(v);
            if (u < -3 || u > len + 3) return null;
            int base = runFloor(Math.max(0, Math.min(len, u)), len, f0, f1), h = y - base;
            if (u < 0 || u > len) {                                       // reach into the cave at an open end
                boolean open = u < 0 ? !facadeStart : !facadeEnd;
                return open && av <= 3 && h >= 1 && h <= 6 ? Mat.AIR : null;
            }
            // the exit portal sits in a rock face: rock flanks it and grows over its edges
            int reachV = 9 + (int) Math.round(5 * noise2(y / 3.0, u / 3.0 + 7, seed + 7));
            int reachH = 16 + (int) Math.round(7 * noise2(v / 3.0 + 20, u / 3.0, seed + 8));
            int reachU = len - 1 - (int) Math.round(4 * noise2(v / 3.0, y / 3.0, seed + 9));
            if (facadeEnd && u >= reachU && !galleryOpening(v, h) && h >= -4 + (av > 6 ? av - 6 : 0) && h <= reachH && av <= reachV) {
                double bury = noise2(x / 3.0, (y + z) / 3.0, seed + 6) + (h - 8) * 0.04 + (av - 4) * 0.07;
                boolean portal = u >= len - 1 && h >= 0 && h <= 16 && av <= 7;
                if (!portal || bury > 0.62) return ROCK;
            }
            // a stone portal where the tunnel meets a bridge or a cave mouth
            if (((facadeStart && u <= 1) || (facadeEnd && u >= len - 1)) && h >= 0 && h <= 16 && av <= 7) {
                int face = u <= 1 ? 0 : len;
                if (galleryOpening(v, h)) {
                    double d = Math.sqrt(v * v + Math.max(0, h - 10) * Math.max(0, h - 10));
                    if (u == face && h > 0 && ((av == 4 && h <= 10) || (h > 10 && d >= 3.6))) return Mat.BRICK;
                    return h == 0 ? p.trim() : Mat.AIR;
                }
                if (h == 16 || av == 7) return p.wallBack();
                return v == 0 && h == 15 ? p.band() : p.trim();
            }
            // the statue door: a narrow stone doorway cut through the rock
            if (gateU >= 0 && u >= gateU - 3 && u <= gateU + 4) {
                if (h >= 1 && galleryOpening(v, h)) return Mat.AIR;
                if (h == 0 && av <= 4) return p.trim();
                if (av <= 9 && h >= -5 && h <= 18) {
                    boolean ring = (av == 5 && h >= 0 && h <= 10) || (h > 10 && Math.sqrt(v * v + (h - 10) * (h - 10)) < 5.6);
                    return ring && (u == gateU - 3 || u == gateU + 4) ? p.wall() : ROCK;
                }
                return null;
            }
            double W = 4.6 + 2.6 * noise2(x / 7.0, z / 7.0, seed);
            int fl = base + (av > 2 ? (int) Math.round(Math.max(0, av - (W - 2.5)) * 0.7) : 0);
            double k = Math.min(1, av / W);
            int cl = base + 6 + (int) Math.round((4 + 4 * noise2(x / 6.0, z / 6.0, seed + 1)) * Math.sqrt(Math.max(0, 1 - k * k))
                    + 1.2 * noise2(x / 3.0, z / 3.0, seed + 2));
            boolean inside = av < W && y > fl && y < cl;
            if (inside) {
                // a broken stone rib across the tunnel, an old arch the rock has grown over
                if (Math.floorMod(u - 20, 40) == 0 && (av >= W - 1.6 || y >= cl - 1) && hash(x, y, z) > 0.3)
                    return y <= fl + 1 ? p.trim() : p.wall();
                if (stalactite(x, y, z, fl, cl)) return ROCK_SOLID;
                Mat g = caveLight(x, y, z, fl, cl, 0.025);
                return g != null ? g : Mat.AIR;
            }
            // the shell seen from outside: underneath, a keel drawn in in steps
            double shell0 = W + 3 + 1.5 * noise2(x / 4.0, (base + 40) / 4.0, seed + 3);
            double shell = W + 3 + 1.5 * noise2(x / 4.0, (y + 40) / 4.0, seed + 3);
            int top = 11 + (int) Math.round(7 * noise2(x / 6.0, z / 6.0, seed + 4)) - (int) Math.max(0, av - W);
            int bottom = Math.max(Math.max(-16, KEEL_MIN_Y - base), -3 - 3 * (int) Math.floor(Math.max(0, shell0 - av) / 2.2)
                    - (int) Math.round(2 * noise2(x / 5.0 + 9, z / 5.0, seed + 5)));
            int topH = Math.max(top, cl - base + 2);
            if (av <= shell && h >= bottom && h <= topH) return av > shell - 1.6 || h < bottom + 2 || h > topH - 1 ? SKIN : ROCK;
            return null;
        }
    }

    /** Rock placed inside a cave (stalactites, boulders): wins over a neighbouring cave's air. */
    private static final Mat ROCK_SOLID = Mat.CAVE_ROCK;

    /**
     * The great cave of the Lava Depths around the old hub (frame u west, v north): a wide, round-cornered cave, a
     * lava river across its north half (5 or more blocks from the path to the west door) under a stone bridge on the
     * way to the north vault, a broken stone arch over the arrival path and a few broken columns. Its walls stop short
     * of the two vaults and the statue door, so those sit in the rock.
     */
    private final class HubVol implements CaveVol {
        final ZonePalette p; final Frame f; final int FH, seed; final int[] box;
        final int[][] columns = {{-19, -3, 6}, {16, 4, 4}, {-6, -15, 8}, {-22, 2, 3}};
        HubVol(LabyrinthZone zn, Frame f, int FH, int seed) {
            this.p = ZonePalette.of(zn); this.f = f; this.FH = FH; this.seed = seed;
            int xa = f.x(-38, -38), xb = f.x(38, 38), za = f.z(-38, -38), zb = f.z(38, 38);
            box = new int[]{Math.min(xa, xb), FH - 30, Math.min(za, zb), Math.max(xa, xb), FH + 30, Math.max(za, zb)};
        }
        public int[] box() { return box; }
        double radius(int u, int v, int x, int z) {
            double sc = 1 + 0.16 * (noise2(x / 9.0, z / 9.0, seed) - 0.5);
            double A = 26 * sc, B = 23 * sc;
            if (u > 0 && Math.abs(v) <= 16) A = Math.min(A, 21.5);     // the statue door stays in the rock
            // the vaults' passages run through rock
            if ((v > 0 && Math.abs(u) <= 9) || (v < 0 && u >= -26 && u <= -8)) B = Math.min(B, 19.5);
            double e = Math.pow(Math.abs(u) / A, 4) + Math.pow(Math.abs(v) / B, 4);
            double r = Math.pow(e, 0.25);
            // the statues and the vault passages always open onto the cave
            if (statueGround(u, v) || (Math.abs(u) <= 2 && v >= 12 && v <= 19) || (u >= -19 && u <= -15 && v >= -19 && v <= -12))
                return Math.min(r, 0.85);
            return r;
        }
        /** The statues stand on level ground well inside the cave. */
        boolean statueGround(int u, int v) { return u >= 8 && u <= 23 && v >= -19 && v <= -11; }
        /** Level ground where a door, tunnel or vault passage meets the cave. */
        boolean level(int u, int v) {
            return statueGround(u, v) || (u > 12 && Math.abs(v) <= 5) || (Math.abs(u) <= 5 && Math.abs(v) > 12)
                    || (v < -12 && u >= -22 && u <= -12);
        }
        /** Signed distance across the lava river (its centre line winds through the cave's north half). */
        double river(int u, int v) { return v - (11.5 + 2 * Math.sin(u / 6.0)); }
        /** The river's half width: broad under the cave's middle, narrower towards the statue door. */
        double riverHalf(int u, int x, int z) { return (u > 8 ? 3.5 : 5.0) + 1.2 * noise2(x / 7.0, z / 7.0, seed + 4); }
        /** Radius at frame cell (u, v). */
        double rr(int u, int v) { return radius(u, v, f.x(u, v), f.z(u, v)); }
        /** The cave roof over frame cell (u, v). */
        int roof(int u, int v) {
            int x = f.x(u, v), z = f.z(u, v);
            double r = rr(u, v);
            return FH + 5 + (int) Math.round(17 * Math.sqrt(Math.max(0, 1 - r * r)) + 2 * noise2(x / 4.0, z / 4.0, seed + 1));
        }
        /**
         * Lava falls where the river meets the cave wall at both its ends (#93 round 8, SR2 9:10 / 11:22): a 2-wide sheet
         * of falling lava down the last cell of open cave, fed by a source set into the rock just behind it. 1 at a fall
         * column, 2 at its source cell in the wall, else 0. {@code s} is the end's direction along u.
         */
        int fall(int u, int v) {
            for (int[] e : FALLS) {
                if (v < e[1] || v > e[1] + 1 || Math.abs(u - e[0]) > 5) continue;
                int s = e[2];
                if (rr(u, v) < 1 && rr(u + s, v) >= 1) return 1;
                if (rr(u, v) >= 1 && rr(u - s, v) < 1) return 2;
            }
            return 0;
        }
        /** The lava river's surface, down in its gorge, relative to the walk. */
        static final int RIVER_H = -7;
        /** The spout's pipe: its two columns from u = SPOUT_U, its lower row at height SPOUT_H, its bronze mouth at v = SPOUT_V. */
        static final int SPOUT_U = 6, SPOUT_V = 13, SPOUT_H = 9;
        /** How many slices the hub spout's great pipe runs behind its mouth before its rock plug (as the old run, 7 long). */
        static final int SPOUT_BACK = 5;
        /** {u near the river's end, first v of the sheet, direction}: the river's east end and west end. */
        final int[][] FALLS = {{20, 10, 1}, {-24, 12, -1}};
        public Mat at(int x, int y, int z) {
            int u = f.u(x, z), v = f.v(x, z), h = y - FH;
            if (Math.abs(u) > 38 || Math.abs(v) > 38) return null;
            int fk = fall(u, v);
            if (fk == 1 && h > RIVER_H && y < roof(u, v)) return Mat.FALL_LAVA;
            if (fk == 1 && (h == RIVER_H || h == RIVER_H - 1)) return Mat.LAVA;   // it lands in the river down in its gorge
            // the spout: a great pipe out of the north wall (lavaPipes) ends in a round ring mouth (SR2 9:10:40 t=33040,
            // right: a round pipe mouth with a thick ring shooting lava; 9:11:34 t=33094, left: a ring-faced outlet
            // pouring lava), lava spilling from it and falling as a 2-wide sheet into the river
            // its source in the mouth's lower row (the pipe is drawn only into air, so the mouth stays open there, the
            // ring's upper half a lip over it) and a trough beyond in its open half-pipe; the sheet falls off its end
            // (user: 「溶岩噴口改大水管」) a great pipe: a 4 x 4 shell round a 2 x 2 of lava, its run back to the wall
            if (u >= SPOUT_U - 1 && u <= SPOUT_U + 2 && v <= SPOUT_V + SPOUT_BACK + 1 && v >= SPOUT_V - 2) {
                Mat sm = greatPipe(f, u - SPOUT_U, SPOUT_V - v, h - SPOUT_H, SPOUT_H - RIVER_H - 1, SPOUT_BACK, Mat.LAVA, Mat.FALL_LAVA);
                if (sm != null) return sm;
            }
            if (fk == 2) {
                int src = roof(u - (u > 0 ? 1 : -1), v) - 1;
                if (y == src) return Mat.LAVA;
                if (y > src && y <= src + 2) return ROCK_SOLID;   // keep the source capped even where the shell thins
            }
            double rr = radius(u, v, x, z);
            double rv = river(u, v);
            double rw = riverHalf(u, x, z);
            boolean lv = level(u, v);
            // the ground in levels (SR2 footage review P0, layered terrain): the river runs in a gorge (RIVER_H), a
            // ledge (-4) steps down to it on each side, the walk (0), and a raised shelf (+4) round the cave's rim
            double ledgeW = rw + 3 + 0.8 * (noise2(x / 3.0, z / 3.0, seed + 13) - 0.5);
            boolean riverHere = Math.abs(rv) < rw && rr < 1 && !lv;
            int off = riverHere ? RIVER_H : !lv && rr < 1 && Math.abs(rv) < ledgeW ? -4
                    : !lv && rr > 0.86 + 0.03 * noise2(x / 4.0, z / 4.0, seed + 14) ? 4 : 0;
            // the stone bridge on the way to the north vault (an arched belly over the gorge) and a broken one upstream
            boolean bridge = Math.abs(u) <= 3 && Math.abs(rv) < ledgeW + 1 && rr < 1;
            boolean broken = u >= -14 && u <= -11 && rr < 1 && Math.abs(rv) < ledgeW + 1
                    && Math.abs(rv) > rw - 1.0 - 2.0 * hash(u, 17, (int) Math.round(rv));
            int belly = -1 - (int) Math.round(7 * Math.pow(Math.min(1, Math.abs(rv) / (ledgeW + 1)), 3));
            int fl = FH + off;
            int cl = FH + 5 + (int) Math.round(17 * Math.sqrt(Math.max(0, 1 - rr * rr)) + 2 * noise2(x / 4.0, z / 4.0, seed + 1));
            if (rr < 1 && y > fl - (riverHere ? 1 : 0) && y < cl) {
                // the broken one in cool grey-blue slabs (user's SR2 Lava Depths description: 「熔岩河中一座斷掉的冷灰藍
                // 石板橋」; not checked against a footage frame), the sound one in the zone's stone
                if (broken) {
                    // on stone posts down into the lava (t=33094 / t=33100: the broken grey-blue slab bridge on posts)
                    if ((u == -13 || u == -12) && Math.abs(rv) >= rw - 1 && Math.abs(rv) < rw && h < 0) return Mat.PAVE;
                    if (h == 0 || (h < 0 && h >= belly)) return Mat.PAVE;
                    if (h == 1 && (u == -14 || u == -11) && hash(x, y, z) > 0.25) return Mat.PAVE_ALT;
                }
                if (bridge) {
                    if (h == 0) return Math.abs(u) == 3 ? p.trim() : p.wall();
                    if (h == 1 && Math.abs(u) == 3 && hash(x, y, z) > 0.25) return p.trim();
                    if (h < 0 && h >= belly) return p.wall();
                }
                // a few dark rock islands in the river, clear of its banks, the bridges and the falls
                if (riverHere && h <= RIVER_H + 1 && Math.abs(rv) < rw - 1.5 && Math.abs(u) > 5 && (u < -16 || u > -9)
                        && Math.abs(u - SPOUT_U - 0.5) > 3
                        && fk == 0 && noise2(x / 3.0, z / 3.0, seed + 21) > 0.74) return Mat.EMBER_DARK;
                if (riverHere && h == RIVER_H) return Mat.LAVA;
                // a ruin wall leaning into the gorge's south cliff, a window in it
                if (u >= 6 && u <= 13 && h >= RIVER_H && h <= 3 && Math.abs(rv + rw + 2.2 + 0.4 * (h + 2)) < 0.7
                        && !((u == 9 || u == 10) && h >= -3 && h <= -1)) return h == 3 || u == 6 || u == 13 ? Mat.BRICK : Mat.PALE;
                // broken columns
                for (int[] c : columns) {
                    double d = Math.hypot(u - c[0], v - c[1]);
                    if (d < 1.3 && h >= 1 && h <= c[2] - (d > 0.8 && hash(x, y, z) < 0.4 ? 1 : 0))
                        return h == 1 || h == c[2] ? p.trim() : p.wall();
                }
                // a broken arch over the arrival path: two pillars, half its head fallen
                if (v == -17 || v == -18) {
                    int au = Math.abs(u);
                    if (au >= 4 && au <= 5 && h >= 1 && h <= (u < 0 ? 5 : 8)) return h == 1 ? p.trim() : p.wall();
                    double d = Math.sqrt(u * u + (h - 8) * (h - 8));
                    if (h >= 8 && d >= 3.5 && d < 5.4 && u >= 0) return p.trim();
                }
                if (rr < 0.85 && stalactite(x, y, z, fl, cl) && !bridge && !broken) return ROCK_SOLID;
                if (y == fl + 1 && !riverHere && !lv && rr > 0.55 && rr < 0.95 && hash(x, 11, z) < 0.025) return ROCK_SOLID;   // rubble
                Mat g = riverHere || bridge || broken ? null : caveLight(x, y, z, fl, cl, 0.02);
                return g != null ? g : Mat.AIR;
            }
            if (riverHere && h == RIVER_H - 1) return Mat.LAVA;
            // sand banks: a thin skirt of sand on the low ledge where it meets the lava, in a few patches
            if (rr < 1 && !riverHere && !bridge && !broken && off == -4 && h == -4 && Math.abs(rv) < rw + 1.6
                    && noise2(x / 5.0, z / 5.0, seed + 23) > 0.62) return Mat.SAND;
            // the shell seen from outside: underneath, a keel drawn in in steps
            double shell0 = 1 + (3.5 + 1.5 * noise2(x / 4.0, z / 4.0, seed + 2)) / 22.0;
            double shell = shell0;
            int bottom = Math.max(KEEL_MIN_Y - FH, -6 - 3 * (int) Math.floor(Math.max(0, shell0 - rr) * 22 / 2.2)
                    - (int) Math.round(2 * noise2(x / 5.0 + 9, z / 5.0, seed + 5)));
            bottom = Math.min(bottom, Math.min(0, off) - 3);                     // always rock under the gorge
            // its top: rounded shoulders in steps of 3 over the cave's roof, not a flat lid on sheer sides
            int topH = Math.min(26 + (int) (2 * noise2(x / 5.0, z / 5.0, seed + 3)),
                    7 + 3 * (int) Math.floor(20 * Math.sqrt(Math.max(0, 1 - Math.pow(rr / (shell0 + 0.06), 2))) / 3.0)
                            + (int) Math.round(1.5 * noise2(x / 4.0, z / 4.0, seed + 12)));
            if (rr <= shell && h >= bottom && h <= topH)
                return (shell - rr) * 22 < 1.6 || h < bottom + 2 || h > topH - 1 ? SKIN : ROCK;
            return null;
        }
    }

    /** Waterworks: Starlight arrival hall, corridor to the hub, statue door, junction and gatehouse to bridge 4. */
    private void water() {
        LabyrinthZone W = LabyrinthZone.WATER;
        int FE = 79, FH = W.floor;
        // arrive in a dim purple-grey cave with shallow pools; its far end meets the corridor at a half-buried arch
        Frame ce = new Frame(-140, 450 - CAVE_MOUTH, Dir.NORTH);
        corridor("water_corridor_entry", W, ce, 150 - (CAVE_MOUTH - 13), FE, FH, true, false);
        // the route alternates (SR2 footage review P0): the low wet grotto, then a glass tube with water all round it and
        // overhead, then the tall domed pool hall
        glassTube(W, ce, 40, 76, FE);
        waterHall("water_entry_cave", W, new Frame(-140, 450, Dir.NORTH), FE);
        Frame hub = new Frame(-140, 265, Dir.EAST);
        hall("water_hub", W, hub, 24, 20, FH, OPEN_UP | OPEN_VP | OPEN_VN, Theme.WATER_FOUNTAIN);
        // SR2's four Waterworks statues, Rock, Boom, Angler and Batty (docs STATUES.md; user 2026-12-22: 「不同的地方都照 SR2 改」),
        // by the east door open the way to the Impossible Sky
        int[][] at = new int[4][];
        int[] us = {8, 12, 16, 20};
        for (int i = 0; i < 4; i++) at[i] = new int[]{hub.x(us[i], -13), hub.z(us[i], -13)};
        statues(WATER_STATUE_GATE, hub.alongV(1), FH + 2, new String[]{"rock", "boom", "angler", "batty"},
                new int[]{12, 0, 0, 16}, at);   // PlortSwitch_rock_TowerDoor, _boom, _angler_Waterworks, _batty
        Frame c2 = new Frame(-118, 265, Dir.EAST);
        corridor("water_corridor_east", W, c2, 102, FH, FH, false, false);
        gateWall("water_statue_door", W, c2, 3, FH, true, 3, MechKind.PLORT_DOOR, WATER_STATUE_GATE, 0);
        hall("water_junction", W, new Frame(-10, 265, Dir.NORTH), 8, 16, FH, OPEN_UP | OPEN_VN, Theme.PLAIN);
        corridor("water_corridor_north", W, new Frame(-10, 259, Dir.NORTH), 76, FH, 79, false, false);
        hall("water_gatehouse", W, new Frame(-10, 175, Dir.NORTH), 10, 16, 79, OPEN_UP | OPEN_UN, Theme.PLAIN);
        roomAt(W, hub, 18, +1, FH, RoomKind.GATE_VAULT);
        roomAt(W, hub, 18, -1, FH, RoomKind.TREASURE);
    }

    /**
     * A stretch of corridor (u0..u1 on its frame, floor at F) turned into a glass tube through water: a path on a glass
     * floor, a ring of glass, a ring of water 2 thick all round and over it, an outer ring of glass, stone collars every
     * 8 (and at both ends, which seal the water in). The corridor's own walls and vault are cleared along it.
     */
    private void glassTube(LabyrinthZone zn, Frame f, int u0, int u1, int F) {
        ZonePalette p = ZonePalette.of(zn);
        local(f, u0, u1, -9, 9, F - 6, F + 17, (u, v, y) -> {
            int h = y - F, av = Math.abs(v);
            double r = Math.hypot(v, h - 3.5);
            if (h == 0 && av <= 3) return av <= 1 ? Mat.PALE : Mat.GLASS;
            if (r < 4.2 && h >= 1) return Mat.AIR;
            if (r >= 8.2) return Mat.AIR;
            if (u == u0 || u == u1 || Math.floorMod(u - u0, 8) == 0) return r >= 7.2 || r < 5.2 ? p.trim() : p.band();
            if (r < 5.2) return Mat.GLASS;
            if (r < 7.2) return Mat.WATER;
            return Mat.GLASS;
        });
    }

    /** Dream Land: gate landing (5), central island, north and west islands behind 4-projector doors, shortcut 6. */
    private void dream() {
        LabyrinthZone D = LabyrinthZone.DREAM;
        int F = D.floor;
        // user 2026-12-20 「你應該是先把現有的拔起來」: the three round islands, their bridges and landings are gone; Dream
        // Land is SR2's own ground (scripts/sr2/dreamland_ground.py, dream_ground.bin) and each door stands where SR2's
        // does, on a short bridge over the gap between two of its parts
        dreamGroundLoad();
        int nY = dreamPoint("c_npad")[1], wY = dreamPoint("c_wpad")[1], sY = dreamPoint("s_shadow")[1];
        // 5: SR2's SkyBridgesEntry, the gate landing at the end of the Sky bridge; bridge 5 first, so its deck runs on
        // through the landing's west parapet
        Frame b5 = new Frame(-174, 24, Dir.WEST);
        bridge("bridge_5_central", D, b5, 11, F, F);
        landing("dream_gate_landing", D, -165, 20, 11, F, SIDE_E | SIDE_W);
        beamPuzzle(SKY_BEAM_GATE, F + 1, new int[]{-157, 12}, new int[]{-170, 12}, new int[]{-170, 28}, new int[]{-160, 28});
        gateWall("dream_gate_door", D, b5, 3, F, false, 3, MechKind.PLORT_DOOR, SKY_BEAM_GATE, 0);
        // the north door: SR2's GardenWing_Entrance (labyDoorEnergyBeam_bronze), its beam puzzle on the court before it
        Frame bn = new Frame(-242, -50, Dir.NORTH);
        bridge("bridge_dream_north", D, bn, 12, nY, nY);
        gateWall("dream_north_door", D, bn, 4, nY, false, 3, MechKind.PLORT_DOOR, DREAM_NORTH_GATE, 0);
        beamPedestals(nY + 1, new int[]{-251, -33}, new int[]{-251, -46}, new int[]{-238, -46},
                new int[]{-238, -39}, new int[]{-245, -39}, new int[]{-245, -33});
        beamPuzzle(DREAM_NORTH_GATE, nY + 2, new int[]{-251, -33}, new int[]{-251, -46}, new int[]{-238, -46},
                new int[]{-238, -39}, new int[]{-245, -39}, new int[]{-245, -33});
        // the west door: SR2's SkyBridges_LighthouseGate
        Frame bw = new Frame(-259, 3, Dir.WEST);
        bridge("bridge_dream_west", D, bw, 12, wY, wY);
        gateWall("dream_west_door", D, bw, 4, wY, false, 3, MechKind.PLORT_DOOR, DREAM_WEST_GATE, 0);
        beamPedestals(wY + 1, new int[]{-241, 5}, new int[]{-255, 5}, new int[]{-255, -10},
                new int[]{-246, -10}, new int[]{-246, -3}, new int[]{-252, -3});
        beamPuzzle(DREAM_WEST_GATE, wY + 2, new int[]{-241, 5}, new int[]{-255, 5}, new int[]{-255, -10},
                new int[]{-246, -10}, new int[]{-246, -3}, new int[]{-252, -3});
        // 6: the Shadow plort door into SR2's TheMaze_Secret (labyDoorShadow_bronze, moved 21 east to stand between two
        // towers), then the shortcut bridge and a corridor back down to the Waterworks hub
        Frame bs = new Frame(-322, 60, Dir.SOUTH);
        bridge("bridge_dream_shadow", D, bs, 22, sY, sY);
        gateWall("dream_shadow_door", D, bs, 14, sY, false, 5, MechKind.SUNDIAL_DOOR, DREAM_SUNDIAL, DREAM_SUNDIAL_COUNT);
        Frame b6 = new Frame(-312, 88, Dir.EAST);
        bridge("bridge_6_shortcut", D, b6, 166, sY, 96);
        landing("dream_shortcut_node", D, -140, 88, 6, 96, SIDE_W | SIDE_S);
        corridor("corridor_6_waterworks", LabyrinthZone.WATER, new Frame(-140, 92, Dir.SOUTH), 151, 96, LabyrinthZone.WATER.floor, true, false);
        // the Sloomber Gordo on its dais (SR2: GardenWing_WindFarm_Offshoot, its burst opens the portal home)
        int[] sl = dreamPoint("sloomber");
        if (sl[0] != SLOOMBER_PAD[0] || sl[1] != SLOOMBER_PAD[1] || sl[2] != SLOOMBER_PAD[2])
            throw new IllegalStateException("dream_ground.bin's Sloomber pad " + java.util.Arrays.toString(sl) + " is not SLOOMBER_PAD");
        add(SLOOMBER_PAD[0] - 7, SLOOMBER_PAD[1] + 1, SLOOMBER_PAD[2] - 7, SLOOMBER_PAD[0] + 7, SLOOMBER_PAD[1] + 7, SLOOMBER_PAD[2] + 7,
                (x, y, z) -> Math.hypot(x - SLOOMBER_PAD[0], z - SLOOMBER_PAD[2]) <= 7.5 ? Mat.AIR : null);
        sloomberDais(SLOOMBER_PAD[0], SLOOMBER_PAD[1], SLOOMBER_PAD[2]);
        // a treasure pod in each part, facing its path
        for (String a : DREAM_AREAS) {
            int[] q = dreamPoint("pod_" + a.substring(6));
            pod(q[0], q[1] + 1, q[2], Dir.values()[q[3]]);
        }
        dreamGround();
        dreamSkyline();
        dreamRocks();
    }

    // ------------------------------------------------------------------ SR2 area models (scripts/sr2/sr2_area_model.py)

    /**
     * Builds an SR2 area model (user 2026-12-21: 「把 grey labyrinth 完整的復刻」) in its zone's palette: rock and brick in
     * the labyrinth's two-tone stone (a rock's top grassed, a brick's top paved), trims in the second tone, pipes brass,
     * water and lava as themselves, and the Main Nav floors SR2 has no mesh under as the zone's ground. It stays hidden
     * while the layout builds (so every builder lays out, samples and dresses as before) and shows in sr2Show(), cut
     * clear of everything built round it.
     */
    private SR2AreaModel sr2Area(LabyrinthZone zone, String area) {
        SR2AreaModel m = SR2AreaModel.load(area);
        SR2Placed pl = new SR2Placed(m, zone);
        sr2Placed.add(pl);
        ZonePalette p = ZonePalette.of(zone);
        boolean sky = zone == LabyrinthZone.SKY;
        add(m.x0, m.y0, m.z0, m.x1, m.y1, m.z1, (x, y, z) -> {
            java.util.BitSet keep = pl.keep;
            if (keep == null || !keep.get(pl.idx(x, y, z))) return null;
            boolean top = y == m.y1 || !keep.get(pl.idx(x, y + 1, z));
            int c = m.classAt(x, y, z);
            if (c == SR2AreaModel.WATER || c == SR2AreaModel.LAVA)   // a pool, never a standing sheet of a fall
                return pl.held(x, y, z) ? (c == SR2AreaModel.WATER ? p.liquid() : Mat.LAVA) : null;
            // moss only on a level top (its four sides' tops at the same height), not down a stepped slope or overhang
            boolean level = top && pl.flat(x, y, z);
            double k = hash(x >> 1, y >> 1, z >> 1);
            // v4 (#224 review): each SR2 material on a block of ours; rock in SR2's soft rock (light, its dark for the
            // dark and cave rock) instead of the cream brick, grass on its level tops
            return switch (c) {
                case SR2AreaModel.ROCK, SR2AreaModel.HILL, SR2AreaModel.LIGHTROCK -> level ? p.ground() : sky && top ? rockEdge(pl, x, y, z, k < 0.25 ? Mat.CAVE_ROCK : Mat.CAVE_ROCK_LIGHT) : k < 0.25 ? Mat.CAVE_ROCK : Mat.CAVE_ROCK_LIGHT;
                case SR2AreaModel.DARKROCK -> k < 0.2 ? Mat.CAVE_ROCK_LIGHT : Mat.CAVE_ROCK;
                // 2026-12-21 (user: 不喜歡現在的牆壁材質; SR2 footage: the Hub's houses are cream plaster over big blocks,
                // copper bands): in the Sky the walls are the cream smooth stone, its courses and big blocks where SR2 has
                // them, paving only on a level floor (not every wall's top)
                case SR2AreaModel.BRICK -> sky ? (level ? p.floor() : Mat.SKY_SMOOTH) : top ? p.floor() : p.wall();
                case SR2AreaModel.GRASS -> top ? (level || hash(x, y, z) < 0.6 ? p.ground() : p.floor()) : sky ? Mat.SKY_SMOOTH : p.wall();
                case SR2AreaModel.COURSED -> sky ? (level ? p.floor() : Mat.SKY_COURSING) : top ? p.floor() : p.wall();
                case SR2AreaModel.ASHLAR -> sky ? (level ? p.floor() : Mat.ASHLAR) : top ? p.floor() : p.wall();
                case SR2AreaModel.CRACK -> sky ? (level ? p.floor() : k < 0.3 ? Mat.CRACK : Mat.SKY_SMOOTH) : top ? p.floor() : k < 0.3 ? Mat.CRACK : p.wall();
                case SR2AreaModel.GOLD -> top ? (hash(x, y, z) < 0.2 ? Mat.GOLD_GLOW : Mat.GOLD_FLOW) : Mat.GILDED;
                case SR2AreaModel.STEEL -> Mat.STEEL;
                case SR2AreaModel.BRONZE -> sky ? Mat.COPPER : Mat.BRONZE;   // SR2's bronze trim is copper-orange, not planks
                case SR2AreaModel.GLASS -> sky ? Mat.GLASS_SKY : Mat.GLASS;
                case SR2AreaModel.SOIL -> top ? Mat.SOIL : Mat.CAVE_ROCK;
                case SR2AreaModel.SAND -> Mat.SAND;
                case SR2AreaModel.TRIM -> p.trim();
                case SR2AreaModel.PIPE -> Mat.BRASS;
                default -> top ? p.floor() : sky ? Mat.SKY_SMOOTH : p.wall();   // Main Nav floor with no mesh under it: a walkway
            };
        });
        return m;
    }

    /**
     * A soft-rock top on a slope's edge (user 2026-12-21: 看起來很層 → 坡面邊緣自動換半磚/樓梯): one side a step down and
     * the other side on, a stair with its back to the high side; a lone nub (three sides or more a step down), a slab.
     */
    private static Mat rockEdge(SR2Placed pl, int x, int y, int z, Mat rock) {
        int[][] d = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};   // N E S W
        boolean[] down = new boolean[4], on = new boolean[4];
        int downs = 0;
        for (int i = 0; i < 4; i++) {
            int nx = x + d[i][0], nz = z + d[i][1];
            if (pl.has(nx, y + 1, nz)) return rock;   // a wall beside it: it is a foot, not an edge
            boolean here = pl.has(nx, y, nz);
            on[i] = here;
            down[i] = !here && pl.has(nx, y - 1, nz);
            if (down[i]) downs++;
        }
        if (downs >= 3) return Mat.ROCK_SLAB;
        if (downs != 1) return rock;
        for (int i = 0; i < 4; i++)
            if (down[i] && on[(i + 2) % 4]) return new Mat[]{Mat.ROCK_STAIR_S, Mat.ROCK_STAIR_W, Mat.ROCK_STAIR_N, Mat.ROCK_STAIR_E}[i];
        return rock;
    }

    /** SR2's building classes (sr2_area_model.ARCH): a walkway's side lane leaves them standing. */
    private static boolean sr2Keep(int cls) {
        return switch (cls) {
            case SR2AreaModel.BRICK, SR2AreaModel.TRIM, SR2AreaModel.PIPE, SR2AreaModel.GOLD, SR2AreaModel.STEEL, SR2AreaModel.BRONZE,
                 SR2AreaModel.GLASS, SR2AreaModel.COURSED, SR2AreaModel.ASHLAR, SR2AreaModel.CRACK -> true;
            default -> false;
        };
    }

    /** A piece holding some of SR2's building (wall, trim, metal, glass): SR2's own, kept down to 8 blocks like the converter. */
    private static boolean sr2Built(SR2AreaModel m, int[] q, int n, int yz, SR2Placed pl) {
        for (int i = 0; i < n; i++) {
            int c = q[i], ix = c / yz, r = c - ix * yz, iy = r / pl.nz, iz = r - iy * pl.nz;
            if (sr2Keep(m.classAt(m.x0 + ix, m.y0 + iy, m.z0 + iz))) return true;
        }
        return false;
    }

    /** An SR2 area model laid in the layout; {@link #keep} (null while hidden) holds the voxels it shows. */
    private static final class SR2Placed {
        final SR2AreaModel m;
        final LabyrinthZone zone;
        final int ny, nz, size;
        volatile java.util.BitSet keep;

        SR2Placed(SR2AreaModel m, LabyrinthZone zone) {
            this.m = m;
            this.zone = zone;
            ny = m.y1 - m.y0 + 1;
            nz = m.z1 - m.z0 + 1;
            size = (m.x1 - m.x0 + 1) * ny * nz;
        }

        int idx(int x, int y, int z) { return ((x - m.x0) * ny + (y - m.y0)) * nz + (z - m.z0); }

        boolean has(int x, int y, int z) {
            java.util.BitSet k = keep;
            return k != null && x >= m.x0 && x <= m.x1 && y >= m.y0 && y <= m.y1 && z >= m.z0 && z <= m.z1 && k.get(idx(x, y, z));
        }

        /** A liquid voxel held in: stone (not more liquid: a solid lava volume is a fall, not a pool) under it, something kept on its four sides. */
        boolean held(int x, int y, int z) {
            int under = has(x, y - 1, z) ? m.classAt(x, y - 1, z) : 0;
            return under != 0 && under != SR2AreaModel.WATER && under != SR2AreaModel.LAVA && has(x - 1, y, z) && has(x + 1, y, z) && has(x, y, z - 1) && has(x, y, z + 1);
        }

        /** A top whose four neighbours are kept at its height with air over them too. */
        boolean flat(int x, int y, int z) {
            int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] e : d) if (!has(x + e[0], y, z + e[1]) || has(x + e[0], y + 1, z + e[1])) return false;
            return true;
        }

        /** Clears the box's voxels (clamped to the model); z runs fastest, so each (x, y) is one range. */
        void cut(java.util.BitSet b, int x0, int y0, int z0, int x1, int y1, int z1) {
            int xa = Math.max(m.x0, x0), xb = Math.min(m.x1, x1), ya = Math.max(m.y0, y0), yb = Math.min(m.y1, y1);
            int za = Math.max(m.z0, z0), zb = Math.min(m.z1, z1);
            if (xa > xb || ya > yb || za > zb) return;
            for (int x = xa; x <= xb; x++) for (int y = ya; y <= yb; y++) b.clear(idx(x, y, za), idx(x, y, zb) + 1);
        }
    }

    private final List<SR2Placed> sr2Placed = new ArrayList<>();
    /** How far an SR2 model keeps off a module of ours: across, under and over its box. */
    static final int SR2_MARGIN = 3, SR2_BELOW = 2, SR2_ABOVE = 4, SR2_MIN_PIECE = 64;

    /**
     * Shows the SR2 area models, once everything of ours is built: each voxel but those within SR2_MARGIN of a module
     * (from SR2_BELOW under it to SR2_ABOVE over it), of a mechanism or of a warp, so SR2's stone never stands in our
     * ways, gates or vaults nor gives a way round a door; then drops the pieces under SR2_MIN_PIECE blocks that the cut
     * leaves, which would hang loose in the air.
     */
    private void sr2Show() {
        for (SR2Placed pl : sr2Placed) {
            SR2AreaModel m = pl.m;
            java.util.BitSet keep = new java.util.BitSet(pl.size);
            m.forEachSpan((x, z, y0, y1, c) -> { for (int y = y0; y <= y1; y++) keep.set(pl.idx(x, y, z)); });
            // the Sky (2026-12-21, its old modules retired; what stands in it now sits on SR2's own floors): only the room
            // over a module's deck (its box's top 4, 4 more over it) and over a mechanism or warp, never the floor round
            // it, so nothing is left in a moat; elsewhere the margins as before
            boolean skyArea = pl.zone == LabyrinthZone.SKY;
            if (skyArea) for (int[] b : sr2ClearBoxes) pl.cut(keep, b[0], b[1], b[2], b[3], b[4], b[5]);
            for (Module md : modules)
                if (skyArea) { if (!md.kind().equals("gate")) pl.cut(keep, md.x0(), md.y1() - 3, md.z0(), md.x1(), md.y1() + SR2_ABOVE, md.z1()); }   // a gate's own frame clears its way
                else pl.cut(keep, md.x0() - SR2_MARGIN, md.y0() - SR2_BELOW, md.z0() - SR2_MARGIN, md.x1() + SR2_MARGIN, md.y1() + SR2_ABOVE, md.z1() + SR2_MARGIN);
            for (Mech mc : mechs)
                if (skyArea) pl.cut(keep, mc.x() - 2, mc.y(), mc.z() - 2, mc.x() + 2, mc.y() + 5, mc.z() + 2);
                else pl.cut(keep, mc.x() - 4, mc.y() - 2, mc.z() - 4, mc.x() + 4, mc.y() + 5, mc.z() + 4);
            for (Warp w : warpList)
                if (skyArea) { if (w.exit() != null) pl.cut(keep, w.x() - (w.opensNorthSouth() ? 8 : 2), w.y() + 1, w.z() - (w.opensNorthSouth() ? 2 : 8), w.x() + (w.opensNorthSouth() ? 8 : 3), w.y() + 11, w.z() + (w.opensNorthSouth() ? 3 : 8)); }   // an exit ring stands free, the floor round it kept
                else pl.cut(keep, w.x() - 6, w.y() - 2, w.z() - 6, w.x() + 6, w.y() + 10, w.z() + 6);
            // a liquid stays only held in (stone under it, something on its four sides): settled before the loose
            // pass, so what a dropped fall leaves hanging goes with it
            m.forEachSpan((x, z, y0, y1, c) -> {
                if (c != SR2AreaModel.WATER && c != SR2AreaModel.LAVA) return;
                for (int y = y0; y <= y1; y++) {
                    if (!keep.get(pl.idx(x, y, z))) continue;
                    int under = y > m.y0 && keep.get(pl.idx(x, y - 1, z)) ? m.classAt(x, y - 1, z) : 0;
                    boolean held = under != 0 && under != SR2AreaModel.WATER && under != SR2AreaModel.LAVA
                            && x > m.x0 && x < m.x1 && z > m.z0 && z < m.z1
                            && keep.get(pl.idx(x - 1, y, z)) && keep.get(pl.idx(x + 1, y, z)) && keep.get(pl.idx(x, y, z - 1)) && keep.get(pl.idx(x, y, z + 1));
                    if (!held) keep.clear(pl.idx(x, y, z));
                }
            });
            int yz = pl.ny * pl.nz, nx = m.x1 - m.x0 + 1;
            // pieces counted without what stands in the Sky's modules (they cover it), so a bit left beside a platform
            // is not held on through the platform's own floor
            java.util.BitSet conn = (java.util.BitSet) keep.clone();
            if (skyArea) for (Module md : modules) pl.cut(conn, md.x0(), md.y0(), md.z0(), md.x1(), md.y1(), md.z1());
            int[] q = new int[1 << 12];
            // twice in the Sky: without the modules' cells, then (what is left) with them, so a crumb inside a module's
            // box that its own floor does not hold goes too
            for (int pass = skyArea ? 0 : 1; pass < 2; pass++) {
            if (pass == 1) conn = (java.util.BitSet) keep.clone();
            java.util.BitSet seen = new java.util.BitSet(pl.size);
            for (int v = conn.nextSetBit(0); v >= 0; v = conn.nextSetBit(v + 1)) {
                if (seen.get(v)) continue;
                int head = 0, tail = 0;
                q[tail++] = v;
                seen.set(v);
                while (head < tail) {
                    int c = q[head++], ix = c / yz, r = c - ix * yz, iy = r / pl.nz, iz = r - iy * pl.nz;
                    for (int k = 0; k < 6; k++) {
                        int n;
                        switch (k) {
                            case 0 -> n = ix > 0 ? c - yz : -1;
                            case 1 -> n = ix < nx - 1 ? c + yz : -1;
                            case 2 -> n = iy > 0 ? c - pl.nz : -1;
                            case 3 -> n = iy < pl.ny - 1 ? c + pl.nz : -1;
                            case 4 -> n = iz > 0 ? c - 1 : -1;
                            default -> n = iz < pl.nz - 1 ? c + 1 : -1;
                        }
                        if (n < 0 || !conn.get(n) || seen.get(n)) continue;
                        seen.set(n);
                        if (tail == q.length) q = java.util.Arrays.copyOf(q, q.length * 2);
                        q[tail++] = n;
                    }
                }
                // a bit of SR2's building (8 blocks or more) stays, but near one of our modules (the windows
                // nothingHangsLooseInTheAir scans), where what the module's room cut off is a crumb
                if (tail < SR2_MIN_PIECE && !(tail >= 8 && sr2Built(m, q, tail, yz, pl) && !nearModule(m.x0 + q[0] / yz, m.y0 + (q[0] % yz) / pl.nz, m.z0 + q[0] % pl.nz)))
                    for (int i = 0; i < tail; i++) keep.clear(q[i]);
            }
            }
            pl.keep = keep;
            sr2Plants(pl);
            if (pl.zone == LabyrinthZone.SKY) sr2Walkways(pl);
        }
    }

    /** Whether the box keeps clear of every module, mechanism and warp of ours, by the margins sr2Show cuts the model by. */
    private boolean sr2Clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (Module md : modules)
            if (x1 >= md.x0() - SR2_MARGIN && x0 <= md.x1() + SR2_MARGIN && z1 >= md.z0() - SR2_MARGIN && z0 <= md.z1() + SR2_MARGIN
                    && y1 >= md.y0() - SR2_BELOW && y0 <= md.y1() + SR2_ABOVE) return false;
        for (Mech mc : mechs)
            if (x1 >= mc.x() - 4 && x0 <= mc.x() + 4 && z1 >= mc.z() - 4 && z0 <= mc.z() + 4 && y1 >= mc.y() - 2 && y0 <= mc.y() + 5) return false;
        for (Warp w : warpList)
            if (x1 >= w.x() - 6 && x0 <= w.x() + 6 && z1 >= w.z() - 6 && z0 <= w.z() + 6 && y1 >= w.y() - 2 && y0 <= w.y() + 10) return false;
        return true;
    }

    /** The top of the model's ground near (x, y, z): its highest kept block from y + 3 down to y - 3 with air over it; MIN_VALUE if none. */
    private static int sr2Ground(SR2Placed pl, int x, int y, int z) {
        for (int g = y + 3; g >= y - 3; g--) if (pl.has(x, g, z) && !pl.has(x, g + 1, z) && !pl.has(x, g + 2, z)) return g;
        return Integer.MIN_VALUE;
    }

    /**
     * SR2's plants on an area model (v4, #224 review: 「SR2 的樹／植物物件轉成我們現有的樹與植物」): every plant point
     * the converter exported (veg_tree_<colour>_<height>_<radius>, veg_bush_<colour>_<radius>, veg_vine_<length>,
     * veg_flower_<colour>, veg_grass, veg_crop) grown in our own blocks where its foot is on the model's kept ground
     * and clear of everything of ours: a tall narrow tree as a conifer, a broad one with a round crown; bushes as azalea
     * or a little leaf mound; vines down the wall beside them; flowers, grass and crops (fern for now) as low plants.
     */
    /**
     * The Hub's walked network (sr2_area_model.py, 2026-12-21 「全拆，照 SR2 重排」): each walkway again over all that was
     * built since, a 3-wide paved deck under the feet and 3 clear over it, so no plant, wall or cut breaks a way; the
     * room round a mechanism is left as it is.
     */
    private void sr2Walkways(SR2Placed pl) {
        ZonePalette p = ZonePalette.of(pl.zone);
        Map<String, int[]> pts = pl.m.points();
        // what this pass has forced so far: sample() does not see a force() until the layout is done
        Map<Long, Mat> done = sr2WalkForced;
        java.util.function.BiFunction<int[], Mat, Void> put = (c, m) -> { force(c[0], c[1], c[2], m); done.put(((long) (c[0] + 4096) << 40) | ((long) (c[2] + 4096) << 16) | c[1], m); return null; };
        java.util.function.Function<int[], Mat> at = c -> {
            Mat m = done.get(((long) (c[0] + 4096) << 40) | ((long) (c[2] + 4096) << 16) | c[1]);
            return m != null ? m : sample(c[0], c[1], c[2]);
        };
        // the converter's routes (scripts/sr2/sr2_route.py: along floors, through doorways, over bridges; a wall cut only
        // when there is no other way) as straight runs that rasterize back to their cells; laid as it lays them, in two
        // phases (every headroom, then every deck but in a middle lane's headroom), the side lanes leaving SR2's
        // buildings and marked floors standing (2026-12-21, user: 「你現在要做好可以用的工具」)
        List<int[]> cells = new ArrayList<>();
        List<Integer> chainStart = new ArrayList<>();   // a run that does not start where the last ended starts a new route
        java.util.Set<Long> midBody = new java.util.HashSet<>();
        int[] lastEnd = null;
        for (int i = 0; pts.containsKey("walkA_" + i); i++) {
            int[] a = pts.get("walkA_" + i), b = pts.get("walkB_" + i);
            if (b == null) continue;
            if (lastEnd == null || !java.util.Arrays.equals(lastEnd, a)) chainStart.add(cells.size());
            lastEnd = b;
            int n = Math.max(1, Math.max(Math.abs(b[0] - a[0]), Math.abs(b[2] - a[2])));
            for (int k = 0; k <= n; k++) {
                double t = k / (double) n;
                // Math.rint: half to even, as Python's round() in sr2_route.raster
                int x = (int) Math.rint(a[0] + (b[0] - a[0]) * t), z = (int) Math.rint(a[2] + (b[2] - a[2]) * t);
                int y = (int) Math.rint(a[1] + (b[1] - a[1]) * t);
                int[] last = cells.isEmpty() || (k == 0 && chainStart.get(chainStart.size() - 1) == cells.size()) ? null : cells.get(cells.size() - 1);
                if (last == null || last[0] != x || last[1] != y || last[2] != z) cells.add(new int[]{x, y, z});
            }
        }
        // the room a walker needs: feet and head over every cell, a third block where a step climbs from it or drops into
        // it (sr2_route.lay); no deck goes there
        java.util.Set<Integer> starts = new java.util.HashSet<>(chainStart);
        for (int i = 0; i < cells.size(); i++) {
            int[] c = cells.get(i);
            long k0 = ((long) (c[0] + 4096) << 40) | ((long) (c[2] + 4096) << 16);
            midBody.add(k0 | c[1]);
            midBody.add(k0 | (c[1] + 1));
            boolean prev = i > 0 && !starts.contains(i), next = i + 1 < cells.size() && !starts.contains(i + 1);
            if ((prev && cells.get(i - 1)[1] != c[1]) || (next && cells.get(i + 1)[1] != c[1])) midBody.add(k0 | (c[1] + 2));
        }
        // a diagonal step is walked through its corners: no side deck goes in a corner's way, from the lower end's feet to
        // over the higher's head (sr2_route.lay, over the runs as one sequence)
        java.util.Set<Long> corner = new java.util.HashSet<>();
        for (int i = 1; i < cells.size(); i++) {
            if (starts.contains(i)) continue;
            int[] a = cells.get(i - 1), b = cells.get(i);
            if (Math.abs(b[0] - a[0]) != 1 || Math.abs(b[2] - a[2]) != 1 || Math.abs(b[1] - a[1]) > 1) continue;
            for (int[] c : new int[][]{{b[0], a[2]}, {a[0], b[2]}})
                for (int yy = Math.min(a[1], b[1]); yy < Math.max(a[1], b[1]) + 3; yy++)
                    corner.add(((long) (c[0] + 4096) << 40) | ((long) (c[1] + 4096) << 16) | yy);
        }
        for (int[] c : cells) {
            int x = c[0], y = c[1], z = c[2];
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int xx = x + dx, zz = z + dz;
                if (nearMech(xx, y, zz)) continue;
                for (int h = 0; h < 3; h++) {
                    int cls = pl.m.classAt(xx, y + h, zz);
                    if (cls == SR2AreaModel.FLOOR || ((dx != 0 || dz != 0) && sr2Keep(cls))) continue;
                    Mat m = at.apply(new int[]{xx, y + h, zz});
                    if (m != null && m != Mat.AIR && !inSkyBuilt(xx, y + h, zz)) put.apply(new int[]{xx, y + h, zz}, Mat.AIR);   // our modules' own rails stay
                }
                Mat top = at.apply(new int[]{xx, y + 3, zz});   // a plant on what the headroom took goes with it
                if (top != null && top != Mat.AIR && !top.supports()) put.apply(new int[]{xx, y + 3, zz}, Mat.AIR);
            }
        }
        for (int[] c : cells) {
            int x = c[0], y = c[1], z = c[2];
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int xx = x + dx, zz = z + dz;
                if (nearMech(xx, y, zz)) continue;
                long dk = ((long) (xx + 4096) << 40) | ((long) (zz + 4096) << 16) | (y - 1);
                if (midBody.contains(dk) || ((dx != 0 || dz != 0) && corner.contains(dk))) continue;
                Mat under = at.apply(new int[]{xx, y - 1, zz});
                if ((under == null || !under.supports() || under == Mat.WATER) && !inSkyBuilt(xx, y - 1, zz)) {
                    put.apply(new int[]{xx, y - 1, zz}, p.floor());
                    // a second course under it, so a ramp's steps meet face to face and do not hang edgewise
                    Mat u2 = at.apply(new int[]{xx, y - 2, zz});
                    if ((u2 == null || u2 == Mat.AIR) && !inSkyBuilt(xx, y - 2, zz)
                            && !midBody.contains(dk - 1) && !corner.contains(dk - 1))
                        put.apply(new int[]{xx, y - 2, zz}, p.floor());
                }
            }
        }
        // a deck it laid with nothing of the rest beside, over or under it (its neighbour cut by a bridge or a mechanism's
        // room) goes again, so nothing hangs loose
        java.util.Set<Long> laid = new java.util.HashSet<>();
        done.forEach((k, m) -> { if (m != Mat.AIR) laid.add(k); });
        java.util.Set<Long> seen = new java.util.HashSet<>();
        List<int[]> six = new ArrayList<>();   // all 26 round it: a ramp's steps touch only edgewise
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dy != 0 || dz != 0) six.add(new int[]{dx, dy, dz});
        for (long k0 : laid) {
            if (!seen.add(k0)) continue;
            List<Long> comp = new ArrayList<>(List.of(k0));
            boolean held = false;
            for (int i = 0; i < comp.size(); i++) {
                long k = comp.get(i);
                int x = (int) (k >> 40) - 4096, z = (int) ((k >> 16) & 0xffffff) - 4096, y = (int) (k & 0xffff);
                for (int[] d : six) {
                    int[] c = {x + d[0], y + d[1], z + d[2]};
                    long kk = ((long) (c[0] + 4096) << 40) | ((long) (c[2] + 4096) << 16) | c[1];
                    if (laid.contains(kk)) { if (seen.add(kk)) comp.add(kk); continue; }
                    Mat m = at.apply(c);
                    if (m != null && m != Mat.AIR && m.supports()) held = true;
                }
            }
            if (!held && comp.size() <= 8)   // a ramp meets the floor at its ends only edgewise: just the crumbs go
                for (long k : comp) {
                    force((int) (k >> 40) - 4096, (int) (k & 0xffff), (int) ((k >> 16) & 0xffffff) - 4096, Mat.AIR);
                    done.put(k, Mat.AIR);
                }
        }
        // what a headroom cut off: a piece of SR2's stone or a vine left under 40 blocks (6 ways, as
        // nothingHangsLooseInTheAir counts) beside a cut goes too; never one with our own blocks in it
        java.util.Set<Long> big = new java.util.HashSet<>(), gone = new java.util.HashSet<>();
        int[][] six6 = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        List<int[]> seeds = new ArrayList<>();
        done.forEach((k, m) -> {
            if (m != Mat.AIR) return;
            int cx = (int) (k >> 40) - 4096, cz = (int) ((k >> 16) & 0xffffff) - 4096, cy = (int) (k & 0xffff);
            for (int[] d0 : six6) seeds.add(new int[]{cx + d0[0], cy + d0[1], cz + d0[2]});
        });
        for (int[] s0 : seeds) {
            {
                long k0 = ((long) (s0[0] + 4096) << 40) | ((long) (s0[2] + 4096) << 16) | s0[1];
                if (big.contains(k0) || gone.contains(k0)) continue;
                Mat m0 = at.apply(s0);
                if (m0 == null || m0 == Mat.AIR || m0 == Mat.CLOUD) continue;
                List<Long> comp = new ArrayList<>(List.of(k0));
                java.util.Set<Long> in = new java.util.HashSet<>(comp);
                boolean ours = false;
                for (int i = 0; i < comp.size() && comp.size() < 40; i++) {
                    long k = comp.get(i);
                    int x = (int) (k >> 40) - 4096, z = (int) ((k >> 16) & 0xffffff) - 4096, y = (int) (k & 0xffff);
                    Mat mk = at.apply(new int[]{x, y, z});
                    // our own: a block that is not SR2's, any solid block in a module's box (a module's floor stands on
                    // SR2's cells), or the ground a mechanism stands on; a vine or a tuft there is not
                    if (mk.supports() && ((pl.m.classAt(x, y, z) == 0 && !done.containsKey(k)) || inModuleBox(x, y, z) || nearMech(x, y, z))) ours = true;
                    for (int[] d : six6) {
                        int[] c = {x + d[0], y + d[1], z + d[2]};
                        long kk = ((long) (c[0] + 4096) << 40) | ((long) (c[2] + 4096) << 16) | c[1];
                        if (in.contains(kk)) continue;
                        if (big.contains(kk)) { comp.add(kk); in.add(kk); break; }
                        Mat m = at.apply(c);
                        if (m == null || m == Mat.AIR || m == Mat.CLOUD) continue;
                        comp.add(kk);
                        in.add(kk);
                    }
                }
                if (comp.size() >= 40 || ours) { big.addAll(comp); continue; }
                for (long k : comp) {
                    force((int) (k >> 40) - 4096, (int) (k & 0xffff), (int) ((k >> 16) & 0xffffff) - 4096, Mat.AIR);
                    done.put(k, Mat.AIR);
                    gone.add(k);
                }
            }
        }
    }

    /** Within a module's loose-scan window (4 round it, 18 under and over). */
    private boolean nearModule(int x, int y, int z) {
        for (Module m : modules)
            if (x >= m.x0() - 4 && x <= m.x1() + 4 && z >= m.z0() - 4 && z <= m.z1() + 4 && y >= m.y0() - 18 && y <= m.y1() + 18) return true;
        return false;
    }

    /** In one of our modules' boxes (its floor to 3 over its top). */
    private boolean inModuleBox(int x, int y, int z) {
        for (Module m : modules)
            if (x >= m.x0() && x <= m.x1() && z >= m.z0() && z <= m.z1() && y >= m.y0() && y <= m.y1() + 3) return true;
        return false;
    }

    /**
     * Where the walkways lay no deck: a module's box (its own floors) or an exit ring's room.
     */
    private boolean inSkyBuilt(int x, int y, int z) {
        for (Module m : modules)
            if (x >= m.x0() && x <= m.x1() && z >= m.z0() && z <= m.z1() && y >= m.y0() && y <= m.y1() + 3) return true;
        for (Warp w : warpList) if (ringRoom(w, x, y, z)) return true;
        return false;
    }


    /** The room an exit ring stands in (exitGateRingsStandFree's slab: 2 before it to 3 behind, 8 either side, 11 up). */
    private static boolean ringRoom(Warp w, int x, int y, int z) {
        int f = w.opensNorthSouth() ? z - w.z() : x - w.x(), u = w.opensNorthSouth() ? x - w.x() : z - w.z();
        return w.exit() != null && f >= -2 && f <= 3 && Math.abs(u) <= 8 && y > w.y() && y <= w.y() + 11;
    }

    private boolean nearMech(int x, int y, int z) {
        for (Mech m : mechs) if (Math.abs(m.x() - x) <= 2 && Math.abs(m.z() - z) <= 2 && Math.abs(m.y() - y) <= 4) return true;
        return false;
    }

    private void sr2Plants(SR2Placed pl) {
        LabyrinthZone zn = pl.zone;
        for (var e : pl.m.pointsStarting("veg_")) {
            String[] t = e.getKey().replaceFirst("#.*$", "").split("_");
            int[] pt = e.getValue();
            int x = pt[0], y = pt[1], z = pt[2];
            String kind = t[1], col = t.length > 2 ? t[2] : "green";
            if (kind.equals("vine")) {
                sr2Vine(pl, x, y, z, Integer.parseInt(t[2]));
                continue;
            }
            int g = sr2Ground(pl, x, y, z);
            if (g == Integer.MIN_VALUE) continue;
            int under = pl.m.classAt(x, g, z);
            if (under == SR2AreaModel.WATER || under == SR2AreaModel.LAVA || under == SR2AreaModel.GLASS) continue;
            Mat leaves = switch (col) {
                case "blue" -> Mat.COBALT_LEAVES;
                case "pink", "purple" -> Mat.CHERRY;
                case "gold", "orange" -> Mat.FLOWER_LEAVES;
                default -> Mat.LEAVES;
            };
            if (zn == LabyrinthZone.LAVA) leaves = Mat.WART;
            switch (kind) {
                case "tree" -> sr2Tree(pl, x, g, z, Integer.parseInt(t[3]), Integer.parseInt(t[4]), leaves);
                case "bush" -> {
                    int r = Integer.parseInt(t[3]);
                    if (r <= 1) {
                        if (sr2Clear(x, g + 1, z, x, g + 1, z)) plantAt(x, g + 1, z, col.equals("green") ? Mat.AZALEA : Mat.AZALEA_FLOWERING);
                    } else sr2Bush(pl, x, g, z, Math.min(r, 3), leaves);
                }
                default -> {
                    Mat m = switch (kind) {
                        case "flower" -> switch (col) {
                            case "blue" -> Mat.BLUE_FLOWER;
                            case "pink", "purple" -> Mat.PURPLE_FLOWER;
                            case "gold", "orange" -> Mat.FLOWER_YELLOW;
                            default -> Mat.FLOWER_WHITE;
                        };
                        case "crop" -> Mat.FERN;   // stand-in: SR2's carrot, lettuce and heartbeet beds (待畫)
                        default -> Mat.SHORT_GRASS;
                    };
                    if (zn == LabyrinthZone.LAVA) m = Mat.EMBER_SHRUB;
                    if (sr2Clear(x, g + 1, z, x, g + 1, z)) plantAt(x, g + 1, z, m);
                }
            }
        }
    }

    /** A tree on the model's ground g: a trunk, and a cone (tall and narrow, SR2's field pines) or a lumpy round crown. */
    private void sr2Tree(SR2Placed pl, int x, int g, int z, int h, int r, Mat leaves) {
        h = Math.max(5, Math.min(h, 40));
        r = Math.max(2, Math.min(r, 8));
        boolean cone = h >= 2.5 * r;
        int top = g + h, rr = r + 1;
        if (!sr2Clear(x - rr, g + 1, z - rr, x + rr, top + 1, z + rr)) return;
        for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) if (pl.has(x + a, g + 3, z + c)) return;   // no room
        final int H = h, R = r, G = g;
        final int trunk = cone ? h - 3 : (int) Math.round(h * 0.55);
        final double hc = cone ? 0 : h * 0.62, rv = Math.max(2, h * 0.42);
        add(x - rr, g + 1, z - rr, x + rr, top + 1, z + rr, (a, y, c) -> {
            if (pl.has(a, y, c)) return null;
            int dx = a - x, dz = c - z, dh = y - G;
            if (dx == 0 && dz == 0 && dh <= trunk) return Mat.LOG;
            double d = Math.sqrt(dx * dx + dz * dz) + 0.4 * (hash(a >> 1, y >> 1, c >> 1) - 0.5);   // lumps of 2, never a lone leaf
            if (cone) {
                if (dh < 3) return null;
                double tt = (dh - 3) / (double) (H - 2);
                double rad = (R + 0.4) * Math.pow(Math.max(0, 1 - tt), 0.85) * Math.min(1, (dh - 2) / 2.0);
                return d <= rad ? leaves : null;
            }
            double v = (dh - hc) / rv, q = d / (R + 0.5);
            return q * q + v * v <= 1 + 0.25 * (hash(a >> 1, y >> 1, c >> 1) - 0.5) ? leaves : null;
        });
    }

    /** A little leaf mound (radius r) on the model's ground g. */
    private void sr2Bush(SR2Placed pl, int x, int g, int z, int r, Mat leaves) {
        if (!sr2Clear(x - r, g + 1, z - r, x + r, g + r, z + r)) return;
        final int G = g, R = r;
        add(x - r, g + 1, z - r, x + r, g + r, z + r, (a, y, c) -> {
            if (pl.has(a, y, c)) return null;
            double dx = a - x, dz = c - z, dy = y - G - 0.5;
            if (!pl.has(a, G, c) && !pl.has(a, y - 1, c) && y > G + 1) return null;   // sits on the ground, never hangs
            return dx * dx + dz * dz + 2.2 * dy * dy <= R * R + 0.6 * hash(a, y, c) ? leaves : null;
        });
    }

    /** A vine of up to {@code len} hanging from (x, top, z) down the face of the model's wall beside it. */
    private void sr2Vine(SR2Placed pl, int x, int top, int z, int len) {
        for (int y0 = top; y0 >= top - 2; y0--) {
            if (pl.has(x, y0, z)) continue;
            for (Dir d : Dir.values()) {
                if (!pl.has(x + d.dx, y0, z + d.dz)) continue;
                int n = 0;
                for (int y = y0; y > y0 - len && n < 24; y--, n++) {
                    if (pl.has(x, y, z) || !pl.has(x + d.dx, y, z + d.dz) || !sr2Clear(x, y, z, x, y, z)) break;
                    if (!plantAt(x, y, z, vine(d))) break;
                }
                return;
            }
        }
    }

    // ------------------------------------------------------------------ Dreamland ground (SR2's floors)

    /**
     * SR2 Dreamland's ground (user 2026-12-20: 「照 SR2 地面重鋪平台、把機關搬到對應位置」): the walkable faces of each
     * cell's "Main Nav" collision, shrunk and shifted like the towers (0.4 across, 0.55 up, SR2's entry floor on our
     * landing's), smoothed, split into its four parts with a gap between them, paths carved between the doors and
     * the Sloomber's dais, and the ponds, terraces, pods and spawn spots picked where they can be walked to:
     * scripts/sr2/dreamland_ground.py. Per column: top, part, flags (1 path, 2 pond, 4 terrace), distance to a path
     * and to the part's edge; then named points.
     */
    static final String DREAM_GROUND = "/data/mcslime/labyrinth/dream_ground.bin";
    static final String[] DREAM_AREAS = {"dream_central", "dream_north", "dream_west", "dream_secret"};
    private final Map<Long, int[]> dreamGround = new HashMap<>();
    private SR2AreaModel sr2Sky;
    /** Boxes SR2's voxels give way in, for what is not a module (the statues' balconies): x0 y0 z0 x1 y1 z1. */
    private final List<int[]> sr2ClearBoxes = new ArrayList<>();
    /** What sr2Walkways forced (sample() does not see a force() until the layout is done), for the Hub's anchors. */
    private final Map<Long, Mat> sr2WalkForced = new HashMap<>();
    private final Map<String, List<int[]>> dreamPoints = new java.util.LinkedHashMap<>();
    private final Set<Long> dreamBlooms = new HashSet<>();

    public int dreamGroundColumns() { return dreamGround.size(); }

    static long colKey(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }

    private int[] dreamPoint(String name) {
        List<int[]> l = dreamPoints.get(name);
        if (l == null || l.isEmpty()) throw new IllegalStateException("dream_ground.bin has no point " + name);
        return l.get(0);
    }

    private void dreamGroundLoad() {
        if (!dreamGround.isEmpty()) return;
        try (var in = LabyrinthLayout.class.getResourceAsStream(DREAM_GROUND)) {
            if (in == null) throw new IllegalStateException("missing " + DREAM_GROUND);
            var d = new java.io.DataInputStream(new java.io.BufferedInputStream(in));
            if (d.readInt() != 0x44524731) throw new IllegalStateException("not a Dream ground file: " + DREAM_GROUND);
            for (int n = d.readInt(); n > 0; n--) {
                int x = d.readShort(), z = d.readShort(), y = d.readShort(), a = d.readByte();
                int f = d.readUnsignedByte(), pd = d.readUnsignedByte(), ed = d.readUnsignedByte();
                dreamGround.put(colKey(x, z), new int[]{y, a, f, pd, ed});
            }
            for (int n = d.readInt(); n > 0; n--) {
                String name = d.readUTF();
                int x = d.readShort(), y = d.readShort(), z = d.readShort(), e = d.readByte();
                dreamPoints.computeIfAbsent(name, k -> new ArrayList<>()).add(new int[]{x, y, z, e});
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** The ground's top at (x, z), its terrace's top where there is one; MIN_VALUE off the ground. */
    private int dreamTop(int x, int z) {
        int[] c = dreamGround.get(colKey(x, z));
        if (c == null) return Integer.MIN_VALUE;
        return c[0] + ((c[2] & 4) != 0 ? LEDGE_TOP : 0);
    }

    /**
     * Builds the ground: grass over Dream soil, paved paths and door courts, a small pond and a terrace with its
     * bounce bloom in each part (none in the little secret one), a low curb with balusters along the edges where no
     * path runs out, and under it all a keel of stone, deeper toward the middle of a part. One "island" module per
     * part (its names kept from the old islands, so the spawns, captures and tests find them).
     */
    private void dreamGround() {
        ZonePalette p = ZonePalette.of(LabyrinthZone.DREAM);
        LabyrinthZone D = LabyrinthZone.DREAM;
        int[][] box = new int[DREAM_AREAS.length][];
        int gx0 = Integer.MAX_VALUE, gx1 = Integer.MIN_VALUE, gz0 = Integer.MAX_VALUE, gz1 = Integer.MIN_VALUE, gy0 = Integer.MAX_VALUE, gy1 = 0;
        for (var en : dreamGround.entrySet()) {
            int x = (int) (en.getKey() >> 32), z = en.getKey().intValue();
            int[] c = en.getValue();
            int[] b = box[c[1]];
            if (b == null) b = box[c[1]] = new int[]{x, z, x, z, c[0], c[0]};
            b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], z); b[2] = Math.max(b[2], x); b[3] = Math.max(b[3], z);
            b[4] = Math.min(b[4], c[0]); b[5] = Math.max(b[5], c[0]);
            gx0 = Math.min(gx0, x); gx1 = Math.max(gx1, x); gz0 = Math.min(gz0, z); gz1 = Math.max(gz1, z);
            gy0 = Math.min(gy0, c[0]); gy1 = Math.max(gy1, c[0]);
        }
        for (int k = 0; k < DREAM_AREAS.length; k++) {
            int[] b = box[k];
            modules.add(new Module(DREAM_AREAS[k], D, "island", b[0], b[4] - 6, b[1], b[2], b[5] + 9, b[3]));
        }
        // each column's keel reaches at least a block under its lowest neighbour's top, so a cliff is one wall and
        // nothing of the ground hangs apart from the rest
        for (var en : dreamGround.entrySet()) {
            int x = (int) (en.getKey() >> 32), z = en.getKey().intValue();
            int[] c = en.getValue();
            int low = c[0];
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int[] n = dreamGround.get(colKey(x + o[0], z + o[1]));
                if (n != null) low = Math.min(low, n[0]);
            }
            en.setValue(new int[]{c[0], c[1], c[2], c[3], c[4], Math.min(DREAM_KEEL, c[0] - low + 1)});
        }
        // the terraces and their blooms
        for (String a : DREAM_AREAS) {
            String s = a.substring(6);
            if (!dreamPoints.containsKey("ledge_" + s)) continue;
            int[] l = dreamPoint("ledge_" + s), b = dreamPoint("bloom_" + s);
            ledges.add(new Ledge(a, l[0], l[2], l[3], l[1], LEDGE_TOP, b[0], b[2]));
            for (int i = 0; i < 4; i++) dreamBlooms.add(colKey(b[0] + i % 2, b[2] + i / 2));
        }
        add(gx0, gy0 - DREAM_KEEL - 1, gz0, gx1, gy1 + LEDGE_TOP + 4, gz1, (x, y, z) -> {
            int[] c = dreamGround.get(colKey(x, z));
            if (c == null) return null;
            int top = c[0], fl = c[2], pd = c[3], ed = c[4], h = y - top;
            boolean paved = (fl & 1) != 0, pond = (fl & 2) != 0, terrace = (fl & 4) != 0, rough = (fl & 8) != 0;
            if (h > 0) {
                if (rough && !paved) {   // an isle: no curb, grass and flowers to its ragged edge
                    if (h != 1) return null;
                    double ph = hash(x, 8, z);
                    return ph < 0.42 ? p.plant() : ph < 0.5 ? Mat.PURPLE_FLOWER : null;
                }
                if (terrace && h <= LEDGE_TOP) return h == LEDGE_TOP ? p.ground() : h == 1 ? p.trim() : h >= LEDGE_TOP - 2 ? Mat.SOIL : p.wall();
                if (dreamBlooms.contains(colKey(x, z))) return h == 1 ? Mat.BOUNCE : null;
                if (paved) return h <= 4 ? Mat.AIR : null;   // the way stays open, through a tower's foot too
                if (pond) return null;
                if (ed == 1 && pd > 2) {   // the edge: a low curb with balusters on every other block
                    if (h == 1) return p.band();
                    return h == 2 && ((x + z) & 1) == 0 ? p.trim() : null;
                }
                if (pd == 1 && !terrace) return h == 1 ? p.trim() : null;   // the grass beds end at a stone curb by the paths
                if (h == 1 && !terrace && pd >= 2) {
                    double ph = hash(x, 8, z);
                    if (ph < 0.38) return p.plant();
                    if (ph < 0.45) return Mat.PURPLE_FLOWER;
                }
                return null;
            }
            int depth = -h;
            if (pond && depth == 0) return Mat.WATER;
            if (depth == 0) {
                if (paved) return hash(x >> 1, 7, z >> 1) < 0.2 ? p.floorAlt() : p.floor();
                if (terrace) return Mat.SOIL;
                // light and shade on the grass (user 2026-12-20: 「做外面的地形的時候，也記得加上光影變化」): patches
                // of the second tone, not salt and pepper
                return noise2(x / 5.0, z / 5.0, 98) + 0.25 * (hash(x, 0, z) - 0.5) < 0.42 ? p.groundAlt() : p.ground();
            }
            // the keel: shallow at the edge, deeper toward the middle, its underside lumpy
            double keel = Math.max(c[5], 3 + Math.min(ed, 14) * 1.6 + 5 * (noise2(x / 7.0, z / 7.0, 83) - 0.5));
            if (rough)   // an isle's underside: ragged, deepest under its middle, with a hanging spur here and there
                keel = Math.max(c[5], 2 + 6.6 * Math.sqrt(Math.min(ed, 10)) + 7 * (noise2(x / 3.0, z / 3.0, 87) - 0.5)
                        + (hash(x, 88, z) < 0.14 ? 3 + 5 * hash(x, 89, z) : 0));
            if (depth > keel) return null;
            if (depth > keel - 1 && hash(x, 85, z) < 0.06) return p.light();
            if (paved) return depth == 1 ? Mat.BRICK : depth < 3 ? p.wall() : p.wallBack();
            if (!pond && depth < 2.5 + 1.5 * noise2(x / 3.0, z / 3.0, 63)) return Mat.SOIL;
            if (ed == 1 && !rough && Math.floorMod(y, 7) == 3) return p.band();
            return depth < 4 + 3 * noise2(x / 4.0, y / 3.0 + z / 4.0, 99) ? p.wall() : p.wallBack();
        });
        // the round boulders behind the Sloomber's dais (SR2 footage gBFserwA_E0): steep sides, a rounded top, sunk 2
        for (int[] b : dreamPoints.getOrDefault("boulder", List.of())) {
            int bx = b[0], bz = b[2], R = b[3], g = dreamGround.get(colKey(bx, bz))[0], H = b[1] - g + 2;
            add(bx - R - 1, g - 2, bz - R - 1, bx + R + 1, b[1] + 1, bz + R + 1, (x, y, z) -> {
                double d = Math.hypot(x - bx, z - bz) / (R + 0.5 + 0.6 * (noise2(x / 2.5, z / 2.5, 527) - 0.5));
                if (d > 1) return null;
                int h = (int) Math.round(H * Math.sqrt(1 - d * d * d * d));
                int top = g - 2 + h;
                if (y > top) return null;
                return y == top ? p.floor() : Math.floorMod(y + (x + z) / 3, 5) == 0 ? p.band() : p.wall();
            });
        }
        // the pipes laid across the gaps between the isles on the way to the Sloomber (user 2026-12-20, SR2 gBFserwA_E0):
        // walked on, so each sits one into the isle it leaves, its top that isle's floor
        for (int[] q : dreamPoints.getOrDefault("pipe", List.of())) {
            PipeRun r = new PipeRun(q[0], q[1], q[2], q[3] > 0 ? 0 : 2, Math.abs(q[3]));
            pipes.add(r);
            // each end runs straight into a block of the isle's rock standing a block over the pipe, so no open end or
            // cap stands out over a landing (user 2026-12-20: 「水管…漏在外面」, 「直接插進去方塊裡面…後面那塊可以再高一點」):
            // 2 deep and a block wider than the pipe each side: the slice at the end from under the pipe to its top (the
            // landing is level with it), its sides one higher, so the walk goes on level between them; the slice past it
            // a block lower all through, as the landing steps down
            Map<Long, Mat> plug = new HashMap<>();
            int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
            for (int i : new int[]{-2, -1, r.len(), r.len() + 1})
                for (int a = -1; a < 3; a++) for (int b = -1; b < 3; b++) {
                    boolean side = a < 0 || a > 1, outer = i == -2 || i == r.len() + 1;
                    int cap = (outer ? 0 : 1) + (side ? 1 : 0);
                    if (b > cap) continue;
                    int[] c = r.axis() == 0 ? r.at(i, b, a) : r.at(i, a, b);   // along x the cross axes are (y, z)
                    plug.put(posKey(c[0], c[1], c[2]), b == cap ? p.floor() : Math.floorMod(b + i, 4) == 0 ? p.band() : p.wall());
                    for (int k = 0; k < 3; k++) { lo[k] = Math.min(lo[k], c[k]); hi[k] = Math.max(hi[k], c[k]); }
                }
            add(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2], (x, y, z) -> plug.get(posKey(x, y, z)));
        }
        // spawn spots, picked by the script where the part can be walked to
        for (String a : DREAM_AREAS)
            for (int[] q : dreamPoints.getOrDefault("anchor_" + a.substring(6), List.of())) anchor(a, q[0], q[1], q[2], 3);
    }

    /** How deep the ground's keel may reach under its top. */
    static final int DREAM_KEEL = 30;

    // ------------------------------------------------------------------ Dreamland skyline

    /*
     * User (2026-12-20, after play5): our labyrinth is "not tall enough"; SR2 Dreamland has tall towers, tall domes and
     * beautiful windmills seen from far off; shapes from the SR2 models, details from what we already settled (ashlar,
     * trim belts, verdigris roofs on brass ribs, the Strand windmill's rotor). SR2 scene measurements
     * (dreamland_model_shapes.md): the towers are labyBuildingCylinder drums stretched up, 30-75 across and 90-200 tall
     * out of the clouds, with trim belts (labyTrim_ring) and rows of 8 x 16 arches (ArchHalf_16m); the windmills
     * (labyWindmill02, three blades 120 degrees apart) sit on the tallest; bldg02 carries an oblate glass dome 46 across
     * and 16 tall on crossing ribs. Our zone floor is 92, so the tops reach 150-185: 60-90 over the islands, as the
     * 81-block dome the user measured in play5.
     */

    /**
     * The towers {x, z, foot radius, middle radius, top radius, top y, crown: 0 a stone cupola, 1 a windmill, 2 a glass
     * dome, 3 a broken hollow rim}, clear of the islands and bridges. User (2026-12-20, round 3): "not alike enough" -
     * SR2's are 30-75 across and stacked from drums of different widths (labyBuildingCylinder Base/Half/Broken), an
     * open arcade (ArchHalf_16m) round the top drum, pale grey-lilac smooth stone; ours were one thin pink chimney each.
     */
    public static final int[][] DREAM_TOWERS = {   // from scripts/sr2/dreamland_placements.py (zoneLabyrinthDreamland A/B/C), radii clamped 6..30
            {-874,-350,30,30,30,207,1},
            {-848,-408,30,30,30,219,1},
            {-833,-134,18,9,12,283,0},
            {-764,-96,9,9,12,234,0},
            {-739,-448,13,16,18,256,0},
            {-716,-29,9,9,12,245,0},
            {-680,-202,6,6,13,143,0},
            {-679,142,10,11,11,159,0},
            {-675,124,7,7,10,177,0},
            {-646,140,26,26,26,173,2},
            {-637,39,8,8,10,199,0},
            {-621,47,8,8,10,185,0},
            {-615,142,8,8,10,216,0},
            {-551,-417,7,7,9,126,0},
            {-546,-450,30,30,30,110,0},
            {-543,125,8,8,10,230,0},
            {-525,-357,22,22,28,154,0},
            {-520,138,11,11,16,243,0},
            {-513,-313,30,30,30,103,0},
            {-511,-310,30,30,30,140,3},
            {-489,-351,13,13,18,136,0},
            {-485,-232,11,11,16,104,0},
            {-467,-233,9,9,13,99,0},
            {-455,-446,6,6,13,121,0},
            {-451,-130,30,30,30,201,0},
            {-441,-47,8,8,10,176,0},
            {-428,7,13,13,13,174,0},
            {-428,23,24,24,24,176,0},
            {-410,21,11,11,11,176,1},
            {-408,-388,25,25,30,95,0},
            {-393,-367,11,11,18,112,0},
            {-381,-365,8,8,9,129,0},
            {-380,-313,9,9,18,104,0},
            {-292,-76,30,19,22,177,2},
            {-281,-101,16,20,20,178,2},
            {-242,-13,23,23,23,123,0},
            {-185,-8,28,28,28,151,0},
            {-167,-26,11,11,11,149,0},
            {-159,-14,26,23,23,195,2},
    };
    /**
     * SR2 game coordinates to the mod, 1:1 (user 2026-12-20: "擴大 Dream 區 1:1"): SR2's Dreamland entry (cellSkyBridgesEntry,
     * its east edge) lands on our Dreamland arrival at (-165, 20), its main courtyard's floor on y 92; SR2 north (+z) is our -z.
     */
    public static final double DREAM_SR2_DX = -1473.272, DREAM_SR2_DZ = -901.482, DREAM_SR2_DY = -30.5;
    public static int[] sr2ToDream(double gx, double gy, double gz) {
        return new int[]{(int) Math.round(gx + DREAM_SR2_DX), (int) Math.round(gy + DREAM_SR2_DY), (int) Math.round(-gz + DREAM_SR2_DZ)};
    }
    /** The towers built, and those left out because they would stand in an island, a bridge or another zone's building. */
    private final List<int[]> dreamTowersBuilt = new ArrayList<>(), dreamTowersLeftOut = new ArrayList<>();
    public List<int[]> dreamTowersBuilt() { return Collections.unmodifiableList(dreamTowersBuilt); }
    public List<int[]> dreamTowersLeftOut() { return Collections.unmodifiableList(dreamTowersLeftOut); }
    /** The top drum's height (its arcade in the upper part), and where the foot drum steps in to the middle one. */
    static final int DREAM_TOP_DRUM = 30, DREAM_FOOT_TOP = 84;
    /** The rotors' scale on the Dreamland windmills: 6, about 34 across (SR2 blades 43 long at scale 0.4-1.7). */
    static final int DREAM_MILL_SCALE = 8;   // user 2026-12-20: the blades bigger than round 3's 6
    /** Height of one band between trim belts (SR2 ArchHalf_16m: 16 tall arches). */
    static final int DREAM_BAND = 16;

    /**
     * User (2026-12-20, after seeing 1:1): "整體太大了" - the whole of it shrunk back into the Dream zone: SR2's tower
     * places kept relative to each other at 0.4 (their east edge on our arrival's side), the drums half as wide, the
     * heights pressed to 0.55 over y 100 so they still stand tall over the islands.
     */
    static final double DREAM_PLACE_SCALE = 0.40, DREAM_RADIUS_SCALE = 0.5, DREAM_HEIGHT_SCALE = 0.55;

    /** A {@link #DREAM_TOWERS} row as built: shrunk into the zone. */
    static int[] dreamTowerShrunk(int[] row) {
        int[] t = java.util.Arrays.copyOf(row, 8);   // t[7]: the windmill's facing, an index into DREAM_MILL_FACINGS
        t[0] = (int) Math.round(-143 + DREAM_PLACE_SCALE * (row[0] + 133));   // SR2's entry on our Sky bridge landing (-165, 20)
        t[1] = (int) Math.round(-52 + DREAM_PLACE_SCALE * (row[1] + 157));
        for (int i = 2; i <= 4; i++) t[i] = Math.max(5, (int) Math.round(row[i] * DREAM_RADIUS_SCALE));
        t[5] = (int) Math.round(92 + DREAM_HEIGHT_SCALE * (row[5] - 92));   // SR2's entry floor on the landing's, 92
        t[5] = Math.min(t[5], HEIGHT - t[4] - 12);
        return t;
    }

    static final Dir[] DREAM_MILL_FACINGS = {Dir.EAST, Dir.SOUTH, Dir.WEST, Dir.NORTH};
    /** How much higher the windmill towers stand than SR2's shrink gives (user 2026-12-20: a hill in front of one). */
    static final int DREAM_MILL_RAISE = 12;
    /** The middle of the Dream ground (x, z): the windmills face it. */
    private final double[] dreamCentre = new double[2];

    private void dreamSkyline() {
        long n = 0;
        for (long k : dreamGround.keySet()) { dreamCentre[0] += (int) (k >> 32); dreamCentre[1] += (int) k; n++; }
        if (n > 0) { dreamCentre[0] /= n; dreamCentre[1] /= n; }
        for (int[] row : DREAM_TOWERS) {
            int[] t = dreamTowerShrunk(row);
            int cx = t[0], cz = t[1];
            // a tower over one of our own built pieces (the Sky landing, a door's bridge or gate) is left out: SR2's
            // entry has its towers where our landing stands
            boolean clash = false;
            for (Module m : modules) {
                if (!(m.kind().equals("bridge") || m.kind().equals("landing") || m.kind().equals("gate") || m.kind().equals("corridor"))) continue;
                if (m.x1() - m.x0() > 300 || m.z1() - m.z0() > 300) continue;
                int over = 0;   // the drum's cells over the piece's box: a corner grazed is left to the piece (it wins)
                for (int x = Math.max(m.x0(), cx - t[3]); x <= Math.min(m.x1(), cx + t[3]); x++)
                    for (int z = Math.max(m.z0(), cz - t[3]); z <= Math.min(m.z1(), cz + t[3]); z++)
                        if (Math.hypot(x - cx, z - cz) < t[3]) over++;
                if (over > 20) { clash = true; break; }
            }
            if (!clash) dreamPlinth(t);
            (clash ? dreamTowersLeftOut : dreamTowersBuilt).add(t);
        }
        for (int[] t : dreamTowersBuilt) {
            int cx = t[0], cz = t[1], e = t[2] + 5;
            if (t[6] == 1) {
                // the rotor faces into the island (user 2026-12-20: 「兩個風車應該都要朝向內部」), the tower raised so it
                // turns over what stands in front of it (「風車前面剛好擋了一座山…要再高一點」); only if no height
                // frees that side does it turn to another
                double reach = 2.875 * DREAM_MILL_SCALE;
                double ix = dreamCentre[0] - cx, iz = dreamCentre[1] - cz;
                int in = 0;
                for (int f = 1; f < 4; f++) {
                    Dir d = DREAM_MILL_FACINGS[f], b = DREAM_MILL_FACINGS[in];
                    if (d.dx * ix + d.dz * iz > b.dx * ix + b.dz * iz) in = f;
                }
                t[7] = in;
                t[5] = Math.min(t[5] + DREAM_MILL_RAISE, HEIGHT - t[4] - 12);
                while (!dreamSweepClear(t, t[5] + dreamCapHeight(t[4]) / 2, reach) && t[5] + 3 <= HEIGHT - t[4] - 12) t[5] += 3;
                if (!dreamSweepClear(t, t[5] + dreamCapHeight(t[4]) / 2, reach))
                    for (int f = 0; f < 4; f++) {
                        t[7] = f;
                        if (dreamSweepClear(t, t[5] + dreamCapHeight(t[4]) / 2, reach)) break;
                    }
                int hubY = t[5] + dreamCapHeight(t[4]) / 2;
                Dir d = DREAM_MILL_FACINGS[t[7]];
                windmillHubs.add(new WindmillHub(cx + (t[4] + 2) * d.dx, hubY, cz + (t[4] + 2) * d.dz, d, DREAM_MILL_SCALE, reach));
            }
            int top = t[5];
            boolean plinth = t[6] == DREAM_PLINTH;
            // a tower with no ground under it stands on a floating isle, not on a bare shaft down into the clouds
            // (user 2026-12-20: 「減少那種單獨垂直的生成 上方有建築就加浮島」)
            boolean afloat = !plinth && dreamTop(cx, cz) == Integer.MIN_VALUE;
            int yb = afloat ? dreamTowerIsle(cx, cz, t[3] + 5, DREAM_FOOT_TOP + 1 + (int) (hash(cx, 91, cz) * 7)) : 0;
            add(cx - e, WALL_FOOT, cz - e, cx + e, top + t[4] + 8, cz + e, (x, y, z) -> {
                if (afloat && y < yb - 4) return null;   // its foot sunk a few blocks into the isle's rock
                if (plinth) {   // cut at the floor; off the ground no lip or band standing out past the drum
                    int g = dreamTop(x, z);
                    if (g != Integer.MIN_VALUE ? y > g : y >= top - 1 && Math.hypot(x - cx, z - cz) > t[4]) return null;
                }
                return dreamTowerCell(x - cx, y, z - cz, t);
            });
        }
    }

    private final List<int[]> dreamTowerIsles = new ArrayList<>();
    private final java.util.Map<Long, Integer> dreamTowerIsleCols = new HashMap<>();
    /** The isles the floating towers stand on: centre x, top y, z, radius. */
    public List<int[]> dreamTowerIsles() { return Collections.unmodifiableList(dreamTowerIsles); }

    /**
     * The isle a tower off the ground stands on: a ragged outline about radius {@code R}, a grassy top a little domed at
     * {@code yb}, and a rock underside tapering to a point a little over R under it, darker deeper down, with a spur or
     * two hanging from it. Only where there is no ground of the island's own.
     */
    private int dreamTowerIsle(int cx, int cz, int R, int yb) {
        Integer shared = dreamTowerIsleCols.get(colKey(cx, cz));
        if (shared != null) {   // its foot on another tower's isle: the two stand on one
            dreamTowerIsles.add(new int[]{cx, shared, cz, R});
            return shared;
        }
        ZonePalette p = ZonePalette.of(LabyrinthZone.DREAM);
        double f = hash(cx, 92, cz) * 6.283;
        int D = (int) Math.round(R * 1.15) + 3;
        dreamTowerIsles.add(new int[]{cx, yb, cz, R});
        // its columns: inside the ragged outline, deep enough to hold a plant, not another isle's or the ground's, and
        // joined side to side to its middle (nothing on its rim hangs apart)
        java.util.Map<Long, double[]> cols = new HashMap<>();
        for (int x = cx - R - 3; x <= cx + R + 3; x++) for (int z = cz - R - 3; z <= cz + R + 3; z++) {
            if (dreamTop(x, z) != Integer.MIN_VALUE || dreamTowerIsleCols.containsKey(colKey(x, z))) continue;
            int dx = x - cx, dz = z - cz;
            double th = Math.atan2(dz, dx);
            double rr = R + 1.6 * Math.sin(2 * th + f) + 0.9 * Math.sin(3 * th + 2 * f) + 1.2 * (noise2(x / 3.0, z / 3.0, 93) - 0.5);
            double r = Math.hypot(dx, dz);
            if (r > rr) continue;
            double u = r / rr;
            double keel = 1.5 + D * Math.pow(1 - u, 0.6) + 5 * (noise2(x / 3.0, z / 3.0, 95) - 0.5)
                    + (hash(x, 96, z) < 0.1 ? 2 + 4 * hash(x, 97, z) : 0);
            if (keel >= 1) cols.put(colKey(x, z), new double[]{u, keel});
        }
        java.util.Set<Long> joined = new HashSet<>();
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        if (cols.containsKey(colKey(cx, cz))) { joined.add(colKey(cx, cz)); q.add(new int[]{cx, cz}); }
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                long k = colKey(c[0] + o[0], c[1] + o[1]);
                if (cols.containsKey(k) && joined.add(k)) q.add(new int[]{c[0] + o[0], c[1] + o[1]});
            }
        }
        for (long k : joined) dreamTowerIsleCols.put(k, yb);
        add(cx - R - 3, yb - D - 8, cz - R - 3, cx + R + 3, yb + 3, cz + R + 3, (x, y, z) -> {
            long k = colKey(x, z);
            if (!joined.contains(k)) return null;
            double u = cols.get(k)[0], keel = cols.get(k)[1];
            int topH = yb + (int) Math.round(1.4 * (1 - u * u) + 1.4 * (noise2(x / 4.0, z / 4.0, 94) - 0.5));
            if (y == topH + 1) {
                double ph = hash(x, 8, z);
                return ph < 0.4 ? p.plant() : ph < 0.47 ? Mat.PURPLE_FLOWER : null;
            }
            if (y > topH) return null;
            int depth = topH - y;
            if (depth > keel) return null;
            if (depth == 0) return noise2(x / 5.0, z / 5.0, 98) < 0.42 ? p.groundAlt() : p.ground();
            if (depth < 2.5 + 1.5 * noise2(x / 3.0, z / 3.0, 63)) return Mat.SOIL;
            if (depth > keel - 1 && hash(x, 85, z) < 0.05) return p.light();
            return depth < keel * 0.45 + 2 * (noise2(x / 4.0, y / 4.0, 99) - 0.5) ? p.wall() : p.wallBack();
        });
        return yb;
    }

    /** Crown 4: a low round building of SR2's whose roof is the walkway, cut off flat at the floor. */
    static final int DREAM_PLINTH = 4;

    /**
     * SR2's walkways run over the roofs of its low round buildings: where most of a tower's middle drum is ground and
     * its top is at or under the ground there, it is one of them; its top is taken down to the floor and it gets no cap.
     */
    private void dreamPlinth(int[] t) {
        if (t[6] == 1) return;
        int r = t[3] + 1, n = 0;
        List<Integer> tops = new ArrayList<>();
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
            if (a * a + b * b > r * r) continue;
            n++;
            int[] c = dreamGround.get(colKey(t[0] + a, t[1] + b));
            if (c != null) tops.add(c[0]);
        }
        if (tops.size() * 2 < n) return;
        Collections.sort(tops);
        int median = tops.get(tops.size() / 2);
        if (t[5] > median + 4) return;
        int[] mid = dreamGround.get(colKey(t[0], t[1]));
        t[5] = mid != null ? mid[0] : median;
        t[6] = DREAM_PLINTH;
    }

    /**
     * SR2 Dreamland's rock spires and cliffs (user 2026-12-20: "照模型蓋岩山", the mountains in the scene model), voxelized
     * from the scene files by scripts/sr2/dreamland_rocks.py with the towers' shrink (0.4 across, 0.55 in height) into
     * data/mcslime/labyrinth/dream_rocks.bin. The islands, bridges and mechanisms stay as they are this round: in their
     * boxes the rock only rises to just under them, so it holds them up and never blocks a way.
     */
    static final String DREAM_ROCKS = "/data/mcslime/labyrinth/dream_rocks.bin";
    private int dreamRockBlocks;
    public int dreamRockBlocks() { return dreamRockBlocks; }

    private void dreamRocks() {
        java.util.Map<Long, short[]> cols = new HashMap<>();
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE, y1 = 0;
        try (var in = LabyrinthLayout.class.getResourceAsStream(DREAM_ROCKS)) {
            if (in == null) return;
            var d = new java.io.DataInputStream(new java.io.BufferedInputStream(in));
            for (int n = d.readInt(); n > 0; n--) {
                int x = d.readShort(), z = d.readShort(), k = d.readUnsignedByte();
                short[] sp = new short[2 * k];
                for (int i = 0; i < 2 * k; i++) sp[i] = d.readShort();
                cols.put(((long) x << 32) ^ (z & 0xffffffffL), sp);
                x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z);
                y1 = Math.max(y1, sp[2 * k - 1]);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        if (cols.isEmpty()) return;
        int nx = x1 - x0 + 1, nz = z1 - z0 + 1;
        short[][] grid = new short[nx * nz][];
        short[] clear = new short[nx * nz];   // the rock stops under this height (an island's, a bridge's or a tower's foot)
        java.util.Arrays.fill(clear, Short.MAX_VALUE);
        for (Piece p : pieces) {
            if (p.y1() < LabyrinthZone.DREAM.floor - 12 || p.x1() - p.x0() > 300 || p.z1() - p.z0() > 300) continue;
            for (int x = Math.max(x0, p.x0() - 2); x <= Math.min(x1, p.x1() + 2); x++)
                for (int z = Math.max(z0, p.z0() - 2); z <= Math.min(z1, p.z1() + 2); z++) {
                    int i = (x - x0) * nz + (z - z0);
                    clear[i] = (short) Math.min(clear[i], p.y0() - 1);
                }
        }
        // the ground: rock up to its top only (it holds it up), and next to its edge no rock top a step up or a short
        // drop down from it, so the gaps between Dream Land's parts stay gaps
        for (var en : dreamGround.entrySet()) {
            int x = (int) (en.getKey() >> 32), z = en.getKey().intValue();
            if (x >= x0 && x <= x1 && z >= z0 && z <= z1) {
                int i = (x - x0) * nz + (z - z0);
                clear[i] = (short) Math.min(clear[i], en.getValue()[0]);
            }
        }
        for (var en : cols.entrySet()) {
            int x = (int) (en.getKey() >> 32), z = en.getKey().intValue();
            if (dreamGround.containsKey(colKey(x, z))) continue;
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                int[] c = dreamGround.get(colKey(x + a, z + b));
                if (c != null) { lo = Math.min(lo, c[0]); hi = Math.max(hi, c[0]); }
            }
            if (lo == Integer.MAX_VALUE) continue;
            int i = (x - x0) * nz + (z - z0);
            short[] sp = en.getValue();
            int rt = Integer.MIN_VALUE;
            for (int k = 0; k < sp.length; k += 2) if (sp[k] < clear[i]) rt = Math.max(rt, Math.min(sp[k + 1], clear[i] - 1));
            if (rt >= lo - 3 && rt <= hi + 1) clear[i] = (short) Math.min(clear[i], lo - 3);
        }
        for (WindmillHub h : windmillHubs) {   // and under the Dreamland rotors' sweep
            if (h.scale() != DREAM_MILL_SCALE) continue;
            int d = (int) Math.ceil(h.reach()) + 1;
            for (int ahead = -1; ahead <= 2; ahead++)
                for (int a = -d; a <= d; a++) {
                    int x = h.x() + ahead * h.facing().dx + a * h.facing().dz, z = h.z() + ahead * h.facing().dz + a * h.facing().dx;
                    if (x < x0 || x > x1 || z < z0 || z > z1) continue;
                    int i = (x - x0) * nz + (z - z0);
                    clear[i] = (short) Math.min(clear[i], h.y() - d - 1);
                }
        }
        for (var en : cols.entrySet()) {
            int x = (int) (en.getKey() >> 32), z = (int) (long) en.getKey().intValue(), i = (x - x0) * nz + (z - z0);
            grid[i] = en.getValue();
        }
        // what the cuts above leave hanging (an overhang whose hold was cut away) goes: every piece under 64 blocks
        int ny = y1 - WALL_FOOT + 1;
        java.util.BitSet rock = new java.util.BitSet(nx * nz * ny), loose = new java.util.BitSet(nx * nz * ny);
        for (int i = 0; i < nx * nz; i++) {
            short[] sp = grid[i];
            if (sp == null) continue;
            for (int j = 0; j < sp.length; j += 2)
                for (int y = Math.max(WALL_FOOT, sp[j]); y <= Math.min(sp[j + 1], clear[i] - 1); y++) rock.set(i * ny + y - WALL_FOOT);
        }
        java.util.BitSet seen = new java.util.BitSet(nx * nz * ny);
        int[] q = new int[64];
        for (int v = rock.nextSetBit(0); v >= 0; v = rock.nextSetBit(v + 1)) {
            if (seen.get(v)) continue;
            List<Integer> piece = new ArrayList<>();
            java.util.ArrayDeque<Integer> dq = new java.util.ArrayDeque<>();
            dq.add(v);
            seen.set(v);
            boolean big = false;
            while (!dq.isEmpty()) {
                int c = dq.poll();
                if (!big) { piece.add(c); if (piece.size() >= 64) big = true; }
                int yy = c % ny, ii = c / ny, xx = ii / nz, zz = ii % nz;
                int k = 0;
                if (yy > 0) q[k++] = c - 1;
                if (yy < ny - 1) q[k++] = c + 1;
                if (zz > 0) q[k++] = c - ny;
                if (zz < nz - 1) q[k++] = c + ny;
                if (xx > 0) q[k++] = c - nz * ny;
                if (xx < nx - 1) q[k++] = c + nz * ny;
                for (int t = 0; t < k; t++) if (rock.get(q[t]) && !seen.get(q[t])) { seen.set(q[t]); dq.add(q[t]); }
            }
            if (!big) for (int c : piece) loose.set(c);
        }
        dreamRockBlocks = rock.cardinality() - loose.cardinality();
        ZonePalette pal = ZonePalette.of(LabyrinthZone.DREAM);
        final int fx0 = x0, fz0 = z0, fnz = nz, fny = ny;
        add(x0, WALL_FOOT, z0, x1, y1, z1, (x, y, z) -> {
            int i = (x - fx0) * fnz + (z - fz0);
            short[] sp = grid[i];
            if (sp == null || y >= clear[i] || loose.get(i * fny + y - WALL_FOOT)) return null;
            for (int j = 0; j < sp.length; j += 2)
                if (y >= sp[j] && y <= sp[j + 1]) return y == sp[j + 1] && y + 1 < clear[i] ? pal.floor() : pal.wall();
            return null;
        });
    }

    /** Whether a windmill's blades, facing t[7], sweep clear of the other built towers (their widest drum and their crown). */
    private boolean dreamSweepClear(int[] t, int hubY, double reach) {
        Dir d = DREAM_MILL_FACINGS[t[7]];
        for (int ahead = 2; ahead <= 3; ahead++)
            for (int a = (int) -Math.ceil(reach); a <= reach; a++)
                for (int b = (int) -Math.ceil(reach); b <= reach; b++) {
                    if (Math.hypot(a, b) > reach + 1) continue;
                    double px = t[0] + (t[4] + ahead) * d.dx + a * d.dz, pz = t[1] + (t[4] + ahead) * d.dz + a * d.dx, py = hubY + b;
                    for (int[] o : dreamTowersBuilt) {
                        if (o == t) continue;
                        double R = Math.max(o[2], Math.max(o[3], o[4])) + 1.5;
                        if (Math.hypot(px - o[0], pz - o[1]) <= R && py <= o[5] + o[4] + 4) return false;
                    }
                }
        return true;
    }

    /** The cap's height over the tower top: a windmill's verdigris cap and a cupola are 0.8 of the radius, a glass dome 0.7 (SR2 bldg02 46 x 16, a little rounder so it reads from below). */
    static int dreamCapHeight(int R) {
        return (int) Math.round(R * 0.8);
    }

    /** One cell of a Dreamland tower {@code t} (see {@link #DREAM_TOWERS}), relative to its axis. */
    static Mat dreamTowerCell(int dx, int y, int dz, int[] t) {
        if (y < WALL_FOOT) return null;
        int top = t[5], crown = t[6], R = t[4];
        double r = Math.hypot(dx, dz);
        int h = y - top, drum2 = top - DREAM_TOP_DRUM;
        if (h <= 0) {
            // which drum: the wide foot out of the clouds, the middle one, the top one; a ledge and a copper band at each step
            int Rd = y <= DREAM_FOOT_TOP ? t[2] : y <= drum2 ? t[3] : t[4];
            double Rf = Rd + Math.max(0, WALL_FOOT + 12 - y) * 0.25;   // a flared foot in the clouds
            if (y == DREAM_FOOT_TOP || y == drum2 || y == top) return r <= Rf + 1.5 ? Mat.PALE : null;   // the ledges, the top one a cornice
            if (y == DREAM_FOOT_TOP - 1 || y == drum2 - 1 || y == top - 1) return r <= Rf + 0.7 ? Mat.COPPER : null;
            if (r > Rf) return null;
            if (r <= Rf - 3) return Mat.PALE;
            // the top drum's arcade (SR2 ArchHalf_16m round the drums' tops): piers and round-headed openings 3 deep,
            // about 7 apart, over a parapet; the rest of the drum plain pale stone (play5: no window rows)
            int k = top - y;
            if (k >= 3 && k <= 14) {
                int n = Math.max(6, (int) Math.round(2 * Math.PI * R / 7));
                double a = Math.atan2(dz, dx), slot = 2 * Math.PI / n;
                double pier = Math.abs(Math.IEEEremainder(a + slot / 2, slot)) * r;   // off the pier's axis
                double open = Math.PI * r / n - 1.2;                                  // half the opening's width here
                double off = Math.abs(Math.IEEEremainder(a, slot)) * r;
                if (pier < 1.2) return Mat.BRICK;
                double head = k <= 5 ? Math.sqrt(Math.max(0, 1 - Math.pow((6 - k) / 3.0, 2))) * open : open;   // a round head
                if (k >= 4 && k <= 12 && off < head) return k == 12 ? Mat.PALE : null;   // the opening, its sill
                if (k <= 4 && off < open + 0.6) return Mat.BRICK;                   // the arch ring
                return Mat.PALE;
            }
            return Mat.PALE;
        }
        if (crown == DREAM_PLINTH) return null;
        if (crown == 3) {   // a broken top (labyBuildingCylinder_Broken): a ragged hollow rim
            if (r > R || r < R - 2) return null;
            double rag = 2 + 5 * noise2(Math.atan2(dz, dx) * 3, 0.5, 733);
            return h <= rag ? Mat.PALE : null;
        }
        int capH = dreamCapHeight(R);
        if (crown == 0 || crown == 1) {
            // play5 frames (user: build it as the videos show): a smooth pale stone cap on a copper ring, a copper finial
            if (h > capH + 2) return null;
            if (h == capH + 1 || h == capH + 2) return r < 0.5 ? Mat.COPPER : null;
            double f = (h - 0.5) / (capH + 0.5), rr = (R + 0.3) * Math.sqrt(Math.max(0, 1 - f * f)) + 0.3;
            if (crown == 1) {   // the axle out of the cap's side to the housing; the rotor turns in front of it
                int hh = h - capH / 2;
                Dir d = DREAM_MILL_FACINGS[t.length > 7 ? t[7] : 0];
                int u = dx * d.dx + dz * d.dz, v = dx * d.dz + dz * d.dx;   // along the axle, across it
                if (u == R + 1 && Math.abs(v) <= 1 && Math.abs(hh) <= 1) return Mat.BRONZE;
                if (hh == 0 && v == 0 && u >= 0 && u <= R) return Mat.BRONZE;
            }
            if (r > rr) return null;
            return h == 1 ? Mat.COPPER : Mat.PALE;
        }
        // crown 2: an oblate glass dome (SR2 labyCurvedGlassDomeHalf x 2) on brass meridians and two parallels, a lantern on top
        int domeH = (int) Math.round((R + 1) * 0.7);
        if (h > domeH + 3) return null;
        if (h > domeH) return r < 1.5 ? (h == domeH + 3 ? Mat.BRASS : h == domeH + 1 ? Mat.BRONZE : Mat.LIGHT_WARM) : null;
        double Rd = R + 1, hs = h * Rd / domeH, s = Math.hypot(r, hs);
        if (s > Rd) return null;
        if (s <= Rd - 1.2 && h < domeH - 1) return h == 1 ? Mat.PALE : null;   // the floor under the dome; inside, open (the apex closed)
        double el = Math.atan2(hs, r);
        // play5 (the stabilizer tower's cage): a light copper frame, so the glass reads: 8 meridians, one parallel
        boolean meridian = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx), Math.PI / 4)) * Math.max(r, 1) < 0.5;
        boolean parallel = Math.abs(el - Math.toRadians(40)) * s < 0.5;
        if (h <= 1) return Mat.PALE;
        return meridian || parallel ? Mat.COPPER : Mat.GLASS;
    }

    /**
     * The four-pipe building's outside, as the Terrarium sees it (user: the neighbours seen from the Terrarium must look
     * good): stone buttresses tapering up the north, south and west faces, and under the hall a stepped keel drawn in
     * by ledges to a spike. Nothing on or past the east face (x 160+, where #94's ring wall stands), nothing below y 36,
     * the doors and the bridges' decks left clear, the west skirt within 2 of the wall. Sky stone only, no cloud.
     */
    private void pipeBuildingOutside(int cx, int cz, int N, int F) {
        ZonePalette p = ZonePalette.of(LabyrinthZone.SKY);
        int xw = cx - N, zn = cz - N, zs = cz + N;
        add(xw - 2, 40, zn - 2, cx + 9, F + 13, zs + 2, (x, y, z) -> {
            if (x >= 160) return null;
            int h = y - F, dx = x - cx, dz = z - cz;
            // buttresses, 2 out at the foot, 1 out above +5, sloped off at +12
            boolean wB = x < xw && (Math.floorMod(dz + 2, 6) <= 1) && Math.abs(dz) <= N - 2;
            boolean nsB = (z < zn || z > zs) && (x == xw + 1 || x == xw + 2);
            if ((wB || nsB) && h >= -6 && h <= 12) {
                int out = x < xw ? xw - x : z < zn ? zn - z : z - zs;
                int reach = h <= 4 ? 2 : h <= 10 ? 1 : 0;
                if (out <= reach) return h == 0 || h == 4 || h == 10 ? p.band() : p.wallBack();
                return null;
            }
            if (h >= -1 || x < xw || z < zn || z > zs) return null;
            // the keel: ledges 4 deep, each drawn in 2, with ragged lips; a spike under the middle
            int d = -h;
            double rr = Math.max(Math.abs(dx), Math.abs(dz)) * 0.7 + Math.hypot(dx, dz) * 0.3;
            double reach = 11 - 2 * Math.floor((d - 1) / 4.0) + 1.2 * (noise2(x / 3.0, z / 3.0, 741) - 0.5);
            if (rr < reach) return rr > reach - 1.2 && (d - 1) % 4 == 0 ? p.band() : p.wallBack();
            if (rr < 1.6 + 0.4 * noise2(x, z, 743) && d <= 34) return d >= 32 ? p.light() : p.wallBack();
            return null;
        });
    }

    /** Terrarium: the four-pipe building (8, 3 projectors), the corner landing and the glass dome. */
    private void terrarium() {
        LabyrinthZone T = LabyrinthZone.TERRARIUM;
        int F = T.floor;
        hall("four_pipe_building", LabyrinthZone.SKY, new Frame(150, -80, Dir.NORTH), 12, 16, 80, OPEN_UP | OPEN_UN, Theme.PIPES);
        pipeBuildingOutside(150, -80, 12, 80);
        beamPuzzle(TERRARIUM_BEAM_GATE, 81, new int[]{142, -73}, new int[]{142, -87}, new int[]{158, -87},
                new int[]{158, -73}, new int[]{156, -73});
        Frame b8 = new Frame(150, -90, Dir.NORTH);
        bridge("bridge_8_terrarium", T, b8, 94, 80, F);
        gateWall("terrarium_beam_door", LabyrinthZone.SKY, b8, 3, 80, false, 3, MechKind.PLORT_DOOR, TERRARIUM_BEAM_GATE, 0);
        landing("terrarium_corner", T, 150, -190, 6, F, SIDE_S | SIDE_E);
        // the land first (SR2 footage review: 「地形先成形，建築再嵌入」): the dome stands on a floating hill of terraces
        // with a sunken courtyard; the bridge now lands on the hill's walk round the dome
        terrariumHill(T, TERR_CX, TERR_CZ, F);
        bridge("bridge_8_dome", T, new Frame(154, -190, Dir.EAST), 17, F, F);
        dome("terrarium_dome", T, new Frame(205, -190, Dir.EAST), F);
        pod(211, F + 1, -184, Dir.WEST);
        mechs.add(new Mech(219, F + 1, -190, MechKind.GORDO, Dir.WEST, HYPER_GORDO_FLAG, 0, null, "hyper"));
    }

    // ------------------------------------------------------------------ warp pads

    /**
     * A warp pad set into the floor at (x, y, z) and where it sends a player: onto the floor block (tx, ty, tz), next to
     * the partner pad if there is one.
     */
    public record Warp(String name, int x, int y, int z, int tx, int ty, int tz, boolean opensNorthSouth, String on, String exit) {
        /** A warp inside the labyrinth, to (tx, ty, tz). */
        public Warp(String name, int x, int y, int z, int tx, int ty, int tz, boolean opensNorthSouth, String on) {
            this(name, x, y, z, tx, ty, tz, opensNorthSouth, on, "");
        }

        /**
         * SR2's ways out of the labyrinth (#93 round 8, user 「拱門要做SR2出入口」): back out through the Ember Valley or
         * Starlight Strand entrance, the Twin gordo's portal to the Rainbow Fields and the Sloomber gordo's one-way
         * portal to the ranch. {@link com.pryuan.mcslime.block.LabyrinthWarpPadBlock#landing} resolves them.
         */
        public static final String EXIT_ENTRY_LAVA = "entry_lava", EXIT_ENTRY_WATER = "entry_water",
                EXIT_RAINBOW = "rainbow_fields", EXIT_RANCH = "ranch";

        /** Whether this portal leads out of the labyrinth. */
        public boolean exits() { return exit != null && !exit.isEmpty(); }

        /**
         * Gate cell kinds: lilac brick, indigo brick, lilac stair rising toward +u / -u, door light, keystone, and (on the
         * buttresses in front of and behind the gate) a lilac stair sloping away from the gate and an upside-down lilac
         * stair under the cornice, both with their back to the gate.
         */
        public static final int STONE = 0, TRIM = 1, STEP_POS = 2, STEP_NEG = 3, LIGHT = 4, KEY = 5, CAP = 6, CORBEL = 7,
                INNER_POS = 8, INNER_NEG = 9, PLINTH = 10;   // round 11: upside-down stairs rounding the opening's head; the zone's floor stone

        /**
         * The upright gate over the portal's middle row (SR2's labyrinth teleporter, user #91 round 5: at least five blocks
         * tall, real blocks): {x, y, z, kind, u, h, f} per cell. u runs across the door (along x when it opens
         * north/south), h up from the floor, f through the door (f = 0 is the gate's own plane). Lilac columns with indigo
         * plinth and capital bands at u = +-3, an indigo door frame at u = +-2 and over the doorway, a 3 x 4 door of light
         * over the pads with a one-wide top (5 tall in all), a glowing keystone over it, a lilac lintel and a stepped
         * crown: 7 wide, 10 tall from the floor block up. Round 6 ("the wall is too flat"): the columns stand a block
         * proud on both faces as buttresses with sloped caps, and a corbelled cornice runs between them over the door,
         * so the door sits back in the gate. Round 7 (「下方傳送門要與上方等大小」): the gate's profile runs three deep
         * (f = -1..1), so the doorway is a 3-wide, 3-deep passage shaped like the door (3 wide to h4, 1 wide at h5) whose
         * floor is exactly the 3 x 3 pad; the buttresses stand at f = +-2 with a corbelled hood between them at h7.
         */
        /** Round 14: the gate ring's outer and inner radius and its centre's height over the floor block (h). */
        public static final double RING_OUT = 6.5, RING_IN = 4.5;
        public static final int RING_CY = 4;

        static double ringDist(int u, int h) { return Math.hypot(u, h - RING_CY); }

        /** Whether (u, h) (h >= 1, in the gate's plane f = 0) is in the ring's hole: the doorway you walk through. */
        public static boolean inHole(int u, int h) { return h >= 1 && ringDist(u, h) < RING_IN; }

        /**
         * A ring cell's kind: a stair where the curve runs diagonally (its empty corner toward the hole on the inner edge,
         * away from the centre on the outer edge), else plain stone. STEP_* are bottom-half stairs (empty corner up),
         * INNER_* top-half (empty corner down); POS / NEG face +u / -u (the full side).
         */
        static int ringEdge(int u, int h) {
            boolean inner = false, outer = false;
            int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] n : nb) {
                double dn = ringDist(u + n[0], h + n[1]);
                if (dn < RING_IN && h + n[1] >= 1) inner = true;
                if (dn > RING_OUT) outer = true;
            }
            if (inner == outer) return TRIM;
            double vx = u, vy = h - RING_CY, len = Math.hypot(vx, vy);
            double ex = (inner ? -vx : vx) / len, ey = (inner ? -vy : vy) / len;   // toward the empty side
            if (Math.abs(ex) < 0.35 || Math.abs(ey) < 0.35) return TRIM;
            if (ey > 0) return ex > 0 ? STEP_NEG : STEP_POS;
            return ex > 0 ? INNER_NEG : INNER_POS;
        }

        public java.util.List<int[]> gate() {
            // #93 round 12 (user: 「純石環，看的到一點傳送門：圓拱是空的，玩家走過門洞就自動被傳送，加一點明顯的光暈與粒子提示」)
            // and round 14 (user: 「圓環不夠圓 在大一點」; coordinator: an O like SR2 014's ring, not an arch on pillars): a
            // full stone circle standing in the gate's plane, 2 deep (f = 0, 1): stone where RING_IN <= d <= RING_OUT
            // from a centre RING_CY over the floor, so the ring's foot sinks into the floor (h0, with a plinth of the
            // zone's floor stone before and behind it) and the hole is round all the way up, 7 wide at your feet. Stairs on
            // the curve's diagonal edges, inner and outer, so it reads smooth from afar. The hole (LIGHT, f = 0 only,
            // h >= 1) is a see-through veil that glows and sparkles; walking through it warps.
            java.util.List<int[]> out = new ArrayList<>();
            int reach = (int) Math.ceil(RING_OUT);
            for (int f = -1; f <= 2; f++) for (int u = -reach; u <= reach; u++) for (int h = 0; h <= RING_CY + reach; h++) {
                double d = ringDist(u, h);
                boolean stone = d >= RING_IN && d <= RING_OUT, hole = d < RING_IN;
                int kind = -1;
                if (h == 0) kind = f == 0 || f == 1 ? (d <= RING_OUT ? TRIM : -1) : stone ? PLINTH : -1;   // round 15: a flush sill of the ring's stone across the threshold (no pad)
                else if (f < 0 || f > 1) kind = -1;
                else if (hole) kind = f == 0 ? LIGHT : -1;
                else if (stone) kind = ringEdge(u, h);
                if (kind < 0) continue;
                out.add(new int[]{x + (opensNorthSouth ? u : f), y + h, z + (opensNorthSouth ? f : u), kind, u, h, f});
            }
            return out;
        }
    }

    private final List<Warp> warpList = new ArrayList<>();

    public List<Warp> warps() { return Collections.unmodifiableList(warpList); }

    private void warp(String name, String on, int x, int y, int z, int tx, int ty, int tz, boolean opensNorthSouth) {
        warp(new Warp(name, x, y, z, tx, ty, tz, opensNorthSouth, on));
    }

    /**
     * A way out (#93 round 8) on the floor block (x, y, z): the gate stands over a 3 x 3 pad, the passage through it
     * and 3 blocks of approach on both sides are cleared to 6 high and floored, so it fits whatever ground it is put on.
     */
    private void exitGate(String name, String on, int x, int y, int z, boolean opensNorthSouth, String exit) {
        // round 14: room for the ring (13 wide, 11 tall) and a walk round it: 17 across, 9 through, 13 up
        int ru = opensNorthSouth ? 8 : 4, rf = opensNorthSouth ? 4 : 8;   // half-sizes along x and z
        // round 15 (user: 「熔岩區地面不該突然轉成石板很突兀」「其他區的也檢討一下」): no paved rectangle anywhere. In the
        // arrival caves the cleared ground is cave rock (levelling the rough cave floor); on the Sky plaza and Dream
        // Land's island the ground is left as it is (paving, path, grass) and only the air over it is cleared
        boolean cave = on.endsWith("_cave");
        add(x - ru, y - 1, z - rf, x + ru, y + 12, z + rf, (a, b, c) -> b > y ? Mat.AIR : cave ? Mat.CAVE_ROCK : null);
        warp(new Warp(name, x, y, z, 0, 0, 0, opensNorthSouth, on, exit));
    }

    private void warp(Warp w) {
        int x = w.x(), y = w.y(), z = w.z();
        warpList.add(w);
        // a 3 x 3 portal (SR2's labyrinth teleporters, user #91 round 3) centred on (x, z), flush with the floor, under
        // an upright brick gate across its middle row (round 5)
        // round 15 (user: 「底盤很突兀 改大小或讓它融入 不要這麼明顯的紫色」): no pad; the threshold is the ring's own stone
        for (int[] c : w.gate()) block(c[0], c[1], c[2], c[3] == Warp.LIGHT || c[3] == Warp.KEY ? Mat.WARP_LIGHT : Mat.WARP_STONE);
    }

    /**
     * The labyrinth places no warp of its own (user #93: 「照SR2做，拿掉內部傳送門」): SR2's Grey Labyrinth has no
     * teleporters between its own areas, only its ways in and out (the Ember Valley and Starlight Strand entrances, the
     * Twin gordo's portal to the Rainbow Fields, the Sloomber gordo's one-way portal home). {@link Warp}, its brick gate
     * and door of light stay for those portals; {@link #warp} is how one is placed.
     */
    private void placeWarps() {
        // #93 round 8 (user 「拱門要做SR2出入口」): the labyrinth's four ways out, each gate centred in its space.
        // Each arrival cave keeps a return gate 7 behind the arrival point, across the cave's middle, its door
        // facing the way you arrive (you land with it at your back, as in SR2)
        exitGate("exit_lava_entry", "lava_entry_cave", LAVA_ENTRY[0], LAVA_ENTRY[1] - 1, LAVA_ENTRY[2] + 7,
                true, Warp.EXIT_ENTRY_LAVA);
        exitGate("exit_water_entry", "water_entry_cave", WATER_ENTRY[0], WATER_ENTRY[1] - 1, WATER_ENTRY[2] + 7,
                true, Warp.EXIT_ENTRY_WATER);
        // the Twin gordo's portal to the Rainbow Fields, in the middle of the Impossible Sky's plaza; its door opens
        // east-west, along bridges 3 and 5
        exitGate("exit_twin_rainbow", "sky_plaza", 0, 81, 20, false, Warp.EXIT_RAINBOW);
        // (the Sloomber gordo's portal home is no gate here: SR2 has it rise in Dream Land north once the Gordo bursts,
        // see gordoDais; Dream Land is left on foot over bridge 5 to the Sky plaza's Twin gate)
    }


    // ------------------------------------------------------------------ round 9: dressing the zones (set pieces)

    /**
     * #93 round 9 (coordinator, after the user's 「主要是模仿不是省空間而導致缺乏細節都是重複的」): the big set pieces a
     * player sees, laid over the finished architecture as an overlay before the vegetation (which then grows round
     * them): wide falls of lava and water down the walls, light set into rock and brick, crystal clusters, ember shrubs,
     * warm stone by the lava, sand floors, pipes over the Waterworks' corridors, coral beds by its channels, a dressed
     * Core hall, and tiered beds and a pond in the Terrarium.
     */
    private void dress() {
        Sampler sc = new Sampler(this);
        Set<Long> keep = new HashSet<>();
        for (Warp w : warpList) for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) keep.add(((long) (w.x() + dx) << 32) ^ ((w.z() + dz) & 0xffffffffL));
        for (Mech m : mechs) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) keep.add(((long) (m.x() + dx) << 32) ^ ((m.z() + dz) & 0xffffffffL));
        for (Ledge l : ledges) for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            keep.add(((long) (l.x() + dx) << 32) ^ ((l.z() + dz) & 0xffffffffL));
            keep.add(((long) (l.bx() + dx) << 32) ^ ((l.bz() + dz) & 0xffffffffL));
        }
        // nothing of it reaches into the Impossible Sky's pieces (地形's), even where a lava tunnel runs into one
        for (Module m : modules) if (m.zone() == LabyrinthZone.SKY)
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) keep.add(((long) x << 32) ^ (z & 0xffffffffL));
        for (Module m : modules) {
            if (m.kind().equals("gate")) continue;
            switch (m.zone()) {
                case LAVA -> dressLava(m, sc, keep);
                case WATER -> dressWater(m, sc, keep);
                case DREAM -> { if (m.kind().equals("island")) dressDream(m, sc, keep); }
                case TERRARIUM -> { if (m.kind().equals("dome")) dressTerrarium(m, sc); }
                default -> { }
            }
        }
        dressCore(sc);
        waterDecor(keep);
    }

    // ------------------------------------------------------------------ the Waterworks' decor (#121, #124, #126)

    /** The entry route's modules that grow shelf fungus (SR2 7:40:06-7:40:07: violet caps on the ledges' sides). */
    static final java.util.Set<String> FUNGUS_MODULES = java.util.Set.of("water_entry_cave", "water_corridor_entry");

    /** A full opaque block: what a wall-hung piece holds on to and what a kelp strand hangs from (a sturdy face). */
    private static boolean fullBlock(Mat m) {
        return m != null && m.stopsBeam() && m != Mat.WATER && m != Mat.LAVA && !m.name().startsWith("FALL_");
    }

    static Mat onWall(Mat north, Dir toWall) {
        return Mat.values()[north.ordinal() + toWall.ordinal()];   // N, E, S, W follow Dir's order
    }

    /**
     * The material session's Waterworks decor, laid over the dressed zone (first writer wins, so nothing already there
     * moves), clear of the warps', mechanisms' and statues' keep-clear columns, the spouts' guarded troughs, the live
     * fluid columns and the pipes (drawn later into air only, so a decor block would hole one):
     * <ul>
     * <li>shelf fungus on the entry route's walls and ledge sides, 3-5 over the floor (over a walker's head), in small clusters (SR2 7:40:06 to
     *     7:40:07, t=27606-27607: two or three violet caps at a time on the ledges' sides along the way in);</li>
     * <li>hanging kelp, 1-3 long, under the rims of ledges and arches (an open edge, not a flat ceiling's middle) with 5
     *     clear under it, so it never hangs into a walker's head (SR2 7:41:09 t=27669: strands over the ledge above the
     *     falls; 7:48:13 t=28093: from an arch top);</li>
     * <li>swirl medallions on the walls beside the outlets (a fall's top, a pipe's open mouth), at most two by each and
     *     4 apart, 3-7 over the floor (SR2 7:41:05 t=27665 and 7:41:09 t=27669: a teal rosette beside the pipe outlet).</li>
     * </ul>
     */
    private void waterDecor(Set<Long> keep) {
        Sampler sc = new Sampler(this);   // a fresh look: the falls just poured are in it
        Set<Long> piped = new HashSet<>();
        for (PipeRun r : pipes) for (int i = -1; i <= r.len(); i++) for (int a = -1; a <= 2; a++) for (int b = -1; b <= 2; b++) {
            int[] c = r.at(i, a, b);
            piped.add(posKey(c[0], c[1], c[2]));
        }
        Dir[] dirs = Dir.values();
        List<int[]> medallions = new ArrayList<>();
        for (Module m : modules) {
            if (m.zone() != LabyrinthZone.WATER || m.kind().equals("gate")) continue;
            boolean fungus = FUNGUS_MODULES.contains(m.name());
            List<int[]> outlets = new ArrayList<>();
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0() + 1; y < m.y1(); y++)
                if (sc.at(x, y, z) == Mat.FALL_WATER && sc.at(x, y + 1, z) != Mat.FALL_WATER) outlets.add(new int[]{x, y, z});
            for (PipeRun r : pipes) if (r.mouth() >= 0) {
                int[] c = r.at(r.mouth(), 0, 0);
                if (c[0] >= m.x0() && c[0] <= m.x1() && c[2] >= m.z0() && c[2] <= m.z1()) outlets.add(c);
            }
            for (int x = m.x0() + 1; x < m.x1(); x++) for (int z = m.z0() + 1; z < m.z1(); z++) {
                if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
                for (int y = m.y0() + 2; y < m.y1() - 1; y++) {
                    if (sc.at(x, y, z) != null || piped.contains(posKey(x, y, z)) || live(x, y, z) || guarded(x, y, z)) continue;
                    // kelp under an open edge: the block over it full, one of that block's sides open, 5 clear below;
                    // in clumps over the falls and outlets (7:41:09), now and then off an arch's rim elsewhere (7:48:13)
                    boolean byOutlet = false;
                    for (int[] o : outlets) byOutlet |= Math.max(Math.abs(o[0] - x), Math.abs(o[2] - z)) <= 8 && Math.abs(o[1] - y) <= 4;
                    double clump = noise2(x / 5.0, z / 5.0, 811);
                    if (fullBlock(sc.at(x, y + 1, z)) && (byOutlet ? clump > 0.4 && hash(x, 813 + y, z) < 0.25
                            : clump > 0.72 && hash(x, 813 + y, z) < 0.06)) {
                        boolean rim = false, clear = true;
                        for (Dir d : dirs) rim |= sc.at(x + d.dx, y + 1, z + d.dz) == null;
                        for (int k = 1; k <= 5 && clear; k++) clear = sc.at(x, y - k, z) == null && !piped.contains(posKey(x, y - k, z));
                        if (rim && clear) {
                            int len = 1 + (int) (hash(x, 815 + y, z) * 3);
                            for (int k = 0; k < len; k++) {
                                if (!put2(x, y - k, z, k == len - 1 ? Mat.KELP_TIP : Mat.KELP)) {
                                    if (k > 0) retip(x, y - k + 1, z);
                                    break;
                                }
                            }
                            continue;
                        }
                    }
                    // a wall beside it: fungus on the entry route, medallions by the outlets
                    Dir wall = null;
                    for (Dir d : dirs) if (fullBlock(sc.at(x + d.dx, y, z + d.dz))) { wall = d; break; }
                    if (wall == null) continue;
                    int floor = 0;
                    for (int k = 1; k <= 8; k++) {
                        Mat b = sc.at(x, y - k, z);
                        if (b == null) continue;
                        floor = fullBlock(b) ? k : -1;
                        break;
                    }
                    // over a walker's head (3-5 up), so a cap is never in the way, in a few small clusters
                    if (fungus && floor >= 3 && floor <= 5 && noise2(x / 4.0, (z + y) / 4.0, 821) > 0.68 && hash(x, 823 + y, z) < 0.18) {
                        put(x, y, z, onWall(Mat.SHELF_FUNGUS_N, wall));
                        continue;
                    }
                    if (floor >= 3 && floor <= 7 && !outlets.isEmpty()) {
                        int[] near = null;
                        for (int[] o : outlets) {
                            int dh = Math.max(Math.abs(o[0] - x), Math.abs(o[2] - z));
                            if (dh >= 2 && dh <= 6 && Math.abs(o[1] - y) <= 6) { near = o; break; }
                        }
                        if (near == null) continue;
                        int by = 0;
                        boolean crowded = false;
                        for (int[] q : medallions) {
                            if (q[3] == near[0] && q[4] == near[1] && q[5] == near[2]) by++;
                            crowded |= Math.max(Math.abs(q[0] - x), Math.max(Math.abs(q[1] - y), Math.abs(q[2] - z))) < 4;
                        }
                        if (by >= 2 || crowded) continue;
                        final int[] o = near;
                        if (hash(x, 831 + y, z) > 0.35) continue;
                        if (put2(x, y, z, onWall(Mat.MEDALLION_N, wall))) medallions.add(new int[]{x, y, z, o[0], o[1], o[2]});
                    }
                }
            }
        }
    }

    /** Overlay a block, telling whether it went in (first writer wins). */
    private boolean put2(int x, int y, int z, Mat m) { return plantAt(x, y, z, m); }

    /** A strand cut short by something already there: its last piece becomes its tip. */
    private void retip(int x, int y, int z) {
        long k = posKey(x, y, z);
        if (overlayAt.get(k) != Mat.KELP) return;
        overlayAt.put(k, Mat.KELP_TIP);
        for (int[] e : overlay.get(chunkKey(x >> 4, z >> 4))) if (e[0] == x && e[1] == y && e[2] == z) e[3] = Mat.KELP_TIP.ordinal();
    }

    private static boolean solidAt(Mat m) {
        return m != null && m != Mat.WATER && m != Mat.LAVA && m != Mat.FALL_LAVA && m != Mat.FALL_WATER && m.supports()
                && m != Mat.WARP && m != Mat.WARP_STONE && !m.name().startsWith("GLASS") && m != Mat.GLASS;
    }

    private static boolean keepClear(Set<Long> keep, int x, int z) { return keep.contains(((long) x << 32) ^ (z & 0xffffffffL)); }

    /** The dressing stays in its own zone (the Impossible Sky is 地形's). */
    private static boolean offZone(Module m, int x, int z) { return LabyrinthZone.at(x, z) != m.zone(); }

    /** Overlay a block (first writer wins). */
    private void put(int x, int y, int z, Mat m) { plantAt(x, y, z, m); }

    /**
     * Wide falls down a module's walls (lava or water): where a stretch of wall stands at least {@code minH} high over a
     * level floor, a sheet {@code 3..maxW} wide pours from sources set into the rock at its top into a trough cut in the
     * floor at its foot. Picks the widest stretches, at least 14 apart; returns how many it poured.
     */
    private int wallFalls(Module m, Sampler sc, Set<Long> keep, Mat src, Mat fall, int want, int minH, int maxW) {
        record Cand(int x, int y, int z, int d, int top) {}
        int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        Map<String, List<Cand>> lines = new HashMap<>();
        for (int x = m.x0() + 1; x < m.x1(); x++) for (int z = m.z0() + 1; z < m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z) || nearKeepOff(x, z, 8)) continue;
            for (int d = 0; d < 4; d++) {
                int wx = x + D[d][0], wz = z + D[d][1];
                for (int y = m.y0() + 1; y < m.y1() - minH; y++) {
                    if (!solidAt(sc.at(x, y, z)) || !solidAt(sc.at(x, y - 1, z)) || sc.at(x, y + 1, z) != null) continue;
                    boolean ok = true;
                    for (int t = 1; t <= minH && ok; t++) ok = sc.at(x, y + t, z) == null && solidAt(sc.at(wx, y + t, wz));
                    // the trough's front and the wall behind the source stay solid
                    ok = ok && solidAt(sc.at(x - D[d][0], y, z - D[d][1]));
                    if (!ok || overlayAt.containsKey(posKey(x, y + 1, z)) || overlayAt.containsKey(posKey(x, y, z))) continue;
                    int top = y + minH;
                    while (top < y + 24 && sc.at(x, top + 1, z) == null && solidAt(sc.at(wx, top + 1, wz))) top++;
                    if (!solidAt(sc.at(wx, top + 1, wz)) || !solidAt(sc.at(wx + D[d][0], top, wz + D[d][1]))) break;
                    String key = d + ":" + (D[d][0] != 0 ? "x" + x : "z" + z) + ":" + y;
                    lines.computeIfAbsent(key, k -> new ArrayList<>()).add(new Cand(x, y, z, d, top));
                    break;
                }
            }
        }
        List<List<Cand>> runs = new ArrayList<>();
        for (List<Cand> line : lines.values()) {
            line.sort(Comparator.comparingInt(c -> D[c.d()][0] != 0 ? c.z() : c.x()));
            List<Cand> run = new ArrayList<>();
            for (Cand c : line) {
                if (!run.isEmpty()) {
                    Cand l = run.get(run.size() - 1);
                    int step = D[c.d()][0] != 0 ? c.z() - l.z() : c.x() - l.x();
                    if (step != 1) { runs.add(run); run = new ArrayList<>(); }
                }
                run.add(c);
            }
            if (!run.isEmpty()) runs.add(run);
        }
        runs.removeIf(r -> r.size() < 3);
        runs.sort(Comparator.comparingInt((List<Cand> r) -> -Math.min(r.size(), maxW) * 100 - r.stream().mapToInt(c -> c.top() - c.y()).min().orElse(0)));
        List<int[]> placed = new ArrayList<>();
        for (List<Cand> r : runs) {
            if (placed.size() >= want) break;
            int w = Math.min(r.size(), maxW), off = (r.size() - w) / 2;
            List<Cand> seg = r.subList(off, off + w);
            Cand mid = seg.get(w / 2);
            if (placed.stream().anyMatch(q -> Math.hypot(q[0] - mid.x(), q[1] - mid.z()) < 14)) continue;
            // the sheet's two ends: the rock beside the end sources and the floor beside the end troughs must hold
            Cand a = seg.get(0), b = seg.get(w - 1);
            int px = D[a.d()][0] != 0 ? 0 : 1, pz = 1 - px;
            int[] ends = {-1, 1};
            boolean ok = true;
            for (int e : ends) {
                Cand c = e < 0 ? a : b;
                int wx = c.x() + D[c.d()][0], wz = c.z() + D[c.d()][1];
                ok &= solidAt(sc.at(wx + e * px, c.top(), wz + e * pz)) && solidAt(sc.at(c.x() + e * px, c.y(), c.z() + e * pz));
            }
            if (!ok) continue;
            int top = seg.stream().mapToInt(Cand::top).min().orElse(0);
            for (Cand c : seg) {
                int wx = c.x() + D[c.d()][0], wz = c.z() + D[c.d()][1];
                put(wx, top, wz, src);
                for (int y = c.y() + 1; y <= top; y++) put(c.x(), y, c.z(), fall);
                for (int y = top + 1; y <= c.top(); y++) put(wx, y, wz, Mat.CAVE_ROCK);   // a sheet's top is level
                put(c.x(), c.y(), c.z(), src);   // the trough
            }
            placed.add(new int[]{mid.x(), mid.z()});
        }
        return placed.size();
    }

    /**
     * Falls from a cave's roof (the Lava Depths' caves are domes, their walls lean in, so no wall stands straight for
     * long): a sheet 3, 5 or 7 wide near a wall, along it, each column pouring from a source at one level just under the
     * roof down into a trough in the floor. A rock lip is set round the sources and troughs so the fluid stays put.
     */
    private int roofFalls(Module m, Sampler sc, Set<Long> keep, Mat src, Mat fall, int want, int minH) {
        return roofFalls(m, sc, keep, src, fall, want, minH, Mat.CAVE_ROCK);
    }

    private int roofFalls(Module m, Sampler sc, Set<Long> keep, Mat src, Mat fall, int want, int minH, Mat lip) {
        int[][] D = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        List<int[]> placed = new ArrayList<>();
        for (int x = m.x0() + 3; x <= m.x1() - 3 && placed.size() < want; x += 2) for (int z = m.z0() + 3; z <= m.z1() - 3 && placed.size() < want; z += 2) {
            final int fx = x, fz = z;
            if (keepClear(keep, x, z) || nearKeepOff(x, z, 12) || placed.stream().anyMatch(q -> Math.hypot(q[0] - fx, q[1] - fz) < 16)) continue;   // a sheet up to 7 wide
            int fy = floorAt(m, sc, x, z, 3);
            if (fy == Integer.MIN_VALUE) continue;
            // the wall's side: the nearest direction with rock 2..3 away at chest height
            int nd = -1;
            for (int d = 0; d < 4 && nd < 0; d++)
                for (int k = 2; k <= 3; k++) if (solidAt(sc.at(x + D[d][0] * k, fy + 2, z + D[d][1] * k))) { nd = d; break; }
            if (nd < 0) continue;
            int px = D[(nd + 1) % 4][0], pz = D[(nd + 1) % 4][1];
            for (int w : new int[]{7, 5, 3}) {
                int k = w / 2, T = Integer.MAX_VALUE;
                int[] floors = new int[w];
                boolean ok = true;
                for (int i = -k; i <= k && ok; i++) {
                    int cx = x + px * i, cz = z + pz * i;
                    if (keepClear(keep, cx, cz) || offZone(m, cx, cz) || offZone(m, cx + D[nd][0] * 2, cz + D[nd][1] * 2)) { ok = false; break; }
                    int f = Integer.MIN_VALUE;
                    for (int y = fy - 2; y <= fy + 2; y++) if (solidAt(sc.at(cx, y, cz)) && solidAt(sc.at(cx, y - 1, cz)) && sc.at(cx, y + 1, cz) == null) { f = y; break; }
                    if (f == Integer.MIN_VALUE || overlayAt.containsKey(posKey(cx, f + 1, cz)) || overlayAt.containsKey(posKey(cx, f, cz))) { ok = false; break; }
                    floors[i + k] = f;
                    int roof = f + 1;
                    while (roof < m.y1() && sc.at(cx, roof, cz) == null) roof++;
                    if (roof >= m.y1() || roof - f - 1 < minH) { ok = false; break; }
                    T = Math.min(T, roof - 1);
                }
                if (!ok || T - fy < minH) continue;
                for (int i = -k; i <= k; i++) {
                    int cx = x + px * i, cz = z + pz * i, f = floors[i + k];
                    put(cx, T, cz, src);
                    for (int y = f + 1; y < T; y++) put(cx, y, cz, fall);
                    put(cx, f, cz, src);
                    if (sc.at(cx, T + 1, cz) == null) put(cx, T + 1, cz, lip);
                    for (int sgn = -1; sgn <= 1; sgn += 2) {
                        int ox = D[nd][0] * sgn, oz = D[nd][1] * sgn;
                        if (sc.at(cx + ox, T, cz + oz) == null) put(cx + ox, T, cz + oz, lip);   // the lip
                        if (!solidAt(sc.at(cx + ox, f, cz + oz))) put(cx + ox, f, cz + oz, lip);
                    }
                }
                for (int e = -1; e <= 1; e += 2) {
                    int ex = x + px * e * (k + 1), ez = z + pz * e * (k + 1);
                    if (sc.at(ex, T, ez) == null) put(ex, T, ez, lip);
                    int f = floors[e < 0 ? 0 : w - 1];
                    if (!solidAt(sc.at(ex, f, ez))) put(ex, f, ez, lip);
                }
                placed.add(new int[]{x, z});
                break;
            }
        }
        return placed.size();
    }

    /** Light set into wall faces (noise patches) and here and there into the floor. */
    private void glowWalls(Module m, Sampler sc, Set<Long> keep, Mat glow, double wallRate, double floorRate, int seed) {
        for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            for (int y = m.y0() + 1; y < m.y1(); y++) {
                Mat at = sc.at(x, y, z);
                if (!solidAt(at) || at == Mat.LIGHT || at == Mat.LAVA) continue;
                boolean face = sc.at(x + 1, y, z) == null || sc.at(x - 1, y, z) == null || sc.at(x, y, z + 1) == null || sc.at(x, y, z - 1) == null;
                boolean open = sc.at(x, y + 1, z) == null;
                if (face && !open && solidAt(sc.at(x, y - 1, z))) {
                    double n = noise2((x + z) / 3.0, y / 2.5, seed);
                    if (n > 1 - wallRate && hash(x, y + seed, z) < 0.55) put(x, y, z, glow);
                } else if (open && sc.at(x, y + 2, z) == null && hash(x, y + seed + 1, z) < floorRate) put(x, y, z, glow);
            }
        }
    }

    /** The top block of the floor at (x, z) in the module, with at least {@code head} of air over it, or MIN_VALUE. */
    private static int floorAt(Module m, Sampler sc, int x, int z, int head) {
        for (int y = m.y0() + 1; y < m.y1() - head; y++) {
            if (!solidAt(sc.at(x, y, z)) || !solidAt(sc.at(x, y - 1, z))) continue;
            boolean ok = true;
            for (int t = 1; t <= head && ok; t++) ok = sc.at(x, y + t, z) == null;
            if (ok) return y;
        }
        return Integer.MIN_VALUE;
    }

    /** True when a wall stands within {@code r} of (x, z) at height y + 1. */
    private static boolean nearWall(Sampler sc, int x, int y, int z, int r) {
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (solidAt(sc.at(x + dx, y + 1, z + dz))) return true;
        return false;
    }

    /** A crystal cluster (SR2's big glowing crystals): a tall spire and 2-4 shorter ones round it, cluster tips. */
    private void crystals(Sampler sc, int x, int y, int z, int seed) {
        int main = 3 + (int) (hash(x, seed, z) * 3);
        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}};
        for (int t = 1; t <= main; t++) put(x, y + t, z, Mat.AMETHYST);
        put(x, y + main + 1, z, Mat.AMETHYST_CLUSTER);
        int n = 2 + (int) (hash(x, seed + 1, z) * 3);
        for (int k = 0; k < n; k++) {
            int[] o = around[(int) (hash(x + k, seed + 2, z) * around.length)];
            int ax = x + o[0], az = z + o[1];
            if (sc.at(ax, y + 1, az) != null || overlayAt.containsKey(posKey(ax, y + 1, az)) || !solidAt(sc.at(ax, y, az))) continue;
            int hgt = 1 + (int) (hash(ax, seed + 3, az) * (main - 1));
            for (int t = 1; t <= hgt; t++) put(ax, y + t, az, Mat.AMETHYST);
            put(ax, y + hgt + 1, az, Mat.AMETHYST_CLUSTER);
        }
        if (seed != 465) put(x, y, z, Mat.SHROOMLIGHT);   // lit from its foot, so it glows (round 11: not on Dream's grass)
    }

    private void dressLava(Module m, Sampler sc, Set<Long> keep) {
        boolean cave = m.kind().equals("cave"), corridor = m.kind().equals("corridor");
        int len = Math.max(m.x1() - m.x0(), m.z1() - m.z0());
        int want = cave ? 3 : corridor ? Math.max(2, len / 35) : 1;
        int got = wallFalls(m, sc, keep, Mat.LAVA, Mat.FALL_LAVA, want, cave ? 11 : 9, 7);
        if (got < want) got += roofFalls(m, sc, keep, Mat.LAVA, Mat.FALL_LAVA, want - got, cave ? 10 : 7);
        // round 10: every big cave gets one wide sheet from the roof as well (the wall stretches give 3-wide ones)
        if (cave) roofFalls(m, sc, keep, Mat.LAVA, Mat.FALL_LAVA, 1, 10);
        // L1 calm-down (user: 「熔岩區的環境分布太雜亂了眼睛看得很痛」): no more shroomlight speckled over every wall, roof
        // and floor (round 12's glowWalls); the light sits along the lava's seams, at the pillars' feet and in a few big
        // clusters in the roof
        // round 11 ("still mostly purple"): every face of cave rock within 3 of lava is warm stone (and glowing magma
        // right at it), and the cave roofs carry clusters of shroomlight
        for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            for (int y = m.y0(); y <= m.y1(); y++) {
                Mat c = sc.at(x, y, z);
                if (c != Mat.CAVE_ROCK && c != Mat.CAVE_ROCK_LIGHT) continue;
                boolean exposed = false;
                for (int[] o : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    Mat q = sc.at(x + o[0], y + o[1], z + o[2]);
                    if (q == null || q == Mat.AIR || q.plant()) { exposed = true; break; }
                }
                if (!exposed) continue;
                // a rock crumb of one or two blocks only plants held on to (they are thinner now) falls away
                if (rockLinks(sc, x, y, z) == 0 || (rockLinks(sc, x, y, z) == 1 && loneNeighbour(sc, x, y, z))) { put(x, y, z, Mat.AIR); continue; }
                // one dark stone over the roof; on the walls the lighter shade in wide strata, not dots, and nowhere else
                // (the floors' light patches too: the user's SR2 analysis, light shade as strata only)
                boolean roofFace = sc.at(x, y - 1, z) == null, floorFace = sc.at(x, y + 1, z) == null;
                int d = 9;
                for (int dx = -3; dx <= 3 && d > 1; dx++) for (int dz = -3; dz <= 3 && d > 1; dz++) for (int dy = -3; dy <= 1 && d > 1; dy++)
                    if (sc.at(x + dx, y + dy, z + dz) == Mat.LAVA) d = Math.min(d, Math.max(Math.abs(dx), Math.max(Math.abs(dz), Math.abs(dy))));
                Mat tone = floorFace && !roofFace ? Mat.CAVE_ROCK : !roofFace && Math.floorMod(y + (int) Math.floor(4 * noise2(x / 14.0, z / 14.0, 431)), 9) == 0
                        ? Mat.CAVE_ROCK_LIGHT : Mat.CAVE_ROCK;
                // light and shadow (user's SR2 analysis: only what the lava lights is warm; the back-lit roof and the deep
                // walls sink to dark plum): wide areas of the dark boulder rock over the roof and on the walls away from
                // the lava, never dotted
                if (d > 3 && !floorFace && (roofFace ? noise2(x / 12.0, z / 12.0, 453) > 0.42
                        : noise2((x + z) / 12.0, y / 7.0, 451) > 0.55)) tone = Mat.EMBER_DARK;
                if (tone != c) put(x, y, z, tone);
                if (d <= 3) put(x, y, z, d == 1 && noise2(x / 2.0, (z + y) / 2.0, 423) > 0.6 ? Mat.MAGMA
                        : noise2((x + y) / 3.0, (z - y) / 3.0, 425) > 0.5 ? Mat.WARM_STONE_Y : Mat.WARM_STONE);
            }
            // the roof over this column: the first rock above a floor with 5 clear
            int fl = floorAt(m, sc, x, z, 5);
            if (fl == Integer.MIN_VALUE) continue;
            int r = fl + 6;
            while (r < m.y1() && sc.at(x, r, z) == null) r++;
            if (r < m.y1() && solidAt(sc.at(x, r, z)) && noise2(x / 9.0, z / 9.0, 427) > (cave ? 0.85 : 0.9)) put(x, r, z, Mat.SHROOMLIGHT);
        }
        int count = 0;
        List<int[]> focal = new ArrayList<>(), patches = new ArrayList<>();
        int clumps = 0;
        for (int x = m.x0() + 2; x <= m.x1() - 2; x++) for (int z = m.z0() + 2; z <= m.z1() - 2; z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            int y = floorAt(m, sc, x, z, 6);
            if (y == Integer.MIN_VALUE) continue;
            // warm, light stone round the lava
            int lavaD = 99;
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++)
                if (sc.at(x + dx, y, z + dz) == Mat.LAVA) lavaD = Math.min(lavaD, Math.max(Math.abs(dx), Math.abs(dz)));
            boolean byLava = lavaD <= 6;
            if (byLava && sc.at(x, y, z) != Mat.LAVA) {
                // round 10: warm light clay round the lava, glowing magma right at its edge, and the walls beside it warm too
                if (lavaD <= 2 && noise2(x / 2.5, z / 2.5, 417) > 0.55) put(x, y, z, Mat.MAGMA);
                else if (hash(x, 403, z) < 0.92 - lavaD * 0.06)
                    put(x, y, z, noise2(x / 3.0, z / 3.0, 405) > 0.5 ? Mat.WARM_STONE_Y : Mat.WARM_STONE);
                for (Dir d : Dir.values()) for (int h = 1; h <= 7 - lavaD / 2; h++) {
                    Mat w = sc.at(x + d.dx, y + h, z + d.dz);
                    if (!solidAt(w) || sc.at(x, y + h, z) != null || keepClear(keep, x + d.dx, z + d.dz)) continue;
                    // the light runs in upright seams just over the lava, not in single blocks
                    put(x + d.dx, y + h, z + d.dz, lavaD <= 2 && h <= 3 && hash(x + d.dx, 419, z + d.dz) < 0.3 ? Mat.SHROOMLIGHT
                            : noise2((x + d.dx) / 3.0, (y + h) / 3.0, 421) > 0.5 ? Mat.WARM_STONE_Y : Mat.WARM_STONE);
                }
            }
            // a ring of light at the foot of each free-standing pillar
            for (Dir d : Dir.values()) {
                int px = x + d.dx, pz = z + d.dz;
                if (!pillarAt(sc, px, y + 1, pz) || keepClear(keep, px, pz)) continue;
                put(px, y + 1, pz, Mat.SHROOMLIGHT);
            }
            if (sc.at(x, y + 1, z) != null) continue;
            // the floor's plants grow in clumps (user, after the calm-down: 「植物還要在阿」), in the mod's brighter plants
            // (「改成多用模組內的方塊」): two kinds in a clump's middle on ember grass, ruby grass round its edge - spike
            // flowers and ember fungus beside the lava, spike flowers and amber tufts at the walls' feet
            double nl = noise2(x / 3.5, z / 3.5, 433), nw = noise2(x / 4.0, z / 4.0, 413);
            if (lavaD >= 2 && lavaD <= 4 && nl > 0.45 && hash(x, 435, z) < 0.85) {
                clumpCell(sc, x, y, z, nl < 0.53, hash(x, 415, z) < 0.65 ? Mat.FLAME_GRASS : Mat.EMBER_FUNGUS);
                continue;
            }
            if (lavaD > 4 && nearWall(sc, x, y, z, 2) && nw > 0.56 && hash(x, 437, z) < 0.85) {
                clumpCell(sc, x, y, z, nw < 0.63, hash(x, 415, z) < 0.5 ? Mat.FLAME_GRASS : Mat.AMBER_TUFT);
                continue;
            }
            // and a few big clumps out on the open floor (4-8 across), so it is not bare: lava plants and amber tufts
            if (lavaD > 4 && !nearWall(sc, x, y, z, 1) && hash(x, 439, z) < 0.03 && clumps < (cave ? 5 : 2)) {
                boolean apart = true;
                for (int[] c : patches) apart &= Math.hypot(c[0] - x, c[1] - z) > 12;
                for (int[] c : focal) apart &= Math.hypot(c[0] - x, c[1] - z) > 8;
                if (apart) { floorClump(sc, keep, x, y, z); patches.add(new int[]{x, z}); clumps++; continue; }
            }
            // a few big crystal formations as focal points, out in the open, well apart (SR2 048)
            if (lavaD > 4 && !nearWall(sc, x, y, z, 2) && hash(x, 407, z) < 0.03 && count < (cave ? 3 : 1)) {
                boolean apart = true;
                for (int[] c : focal) apart &= Math.hypot(c[0] - x, c[1] - z) > 16;
                if (apart) { crystals(sc, x, y, z, 411); focal.add(new int[]{x, z}); count++; }
            }
        }
    }

    /** A ragged round clump, 4-8 across, on the floor level y round (cx, cz): lava plants and amber tufts on ember grass in
     *  the middle, ruby grass round the edge. */
    private void floorClump(Sampler sc, Set<Long> keep, int cx, int y, int cz) {
        double r = 2 + 2 * hash(cx, 441, cz);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int x = cx + dx, z = cz + dz;
            double reach = r * (0.75 + 0.5 * noise2(x / 2.0, z / 2.0, 445)), d = Math.hypot(dx, dz);
            if (d > reach || keepClear(keep, x, z)) continue;
            if (!solidAt(sc.at(x, y, z)) || sc.at(x, y + 1, z) != null || sc.at(x, y + 2, z) != null) continue;
            if (hash(x, 447, z) < 0.85) clumpCell(sc, x, y, z, d > 0.7 * reach, hash(x, 449, z) < 0.4 ? Mat.LAVA_PLANT : Mat.AMBER_TUFT);
        }
    }

    /** One cell of a Lava clump: ruby grass on its edge; in its middle {@code plant} on ember grass (on cave rock only). */
    private void clumpCell(Sampler sc, int x, int y, int z, boolean edge, Mat plant) {
        if (edge) { put(x, y + 1, z, Mat.EMBER_SHRUB); return; }
        Mat ground = sc.at(x, y, z);
        if (ground == Mat.CAVE_ROCK || ground == Mat.CAVE_ROCK_LIGHT) put(x, y, z, Mat.EMBER_TURF);
        put(x, y + 1, z, plant);
    }

    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** How many of the block's six faces touch something solid (plants and liquids do not count). */
    private static int rockLinks(Sampler sc, int x, int y, int z) {
        int n = 0;
        for (int[] o : FACES) if (solidAt(sc.at(x + o[0], y + o[1], z + o[2]))) n++;
        return n;
    }

    /** The block's one solid neighbour touches nothing else solid either: the two make a loose crumb. */
    private static boolean loneNeighbour(Sampler sc, int x, int y, int z) {
        for (int[] o : FACES) if (solidAt(sc.at(x + o[0], y + o[1], z + o[2]))) return rockLinks(sc, x + o[0], y + o[1], z + o[2]) == 1;
        return false;
    }

    /** A free-standing pillar of the zone's brick at (x, y, z): brick 3 up, open on at least two sides at its foot. */
    private static boolean pillarAt(Sampler sc, int x, int y, int z) {
        for (int t = 0; t < 3; t++) {
            Mat a = sc.at(x, y + t, z);
            if (a != Mat.BRICK && a != Mat.PALE) return false;
        }
        int open = 0;
        for (Dir d : Dir.values()) if (sc.at(x + d.dx, y, z + d.dz) == null) open++;
        return open >= 2;
    }

    private void dressWater(Module m, Sampler sc, Set<Long> keep) {
        boolean hall = m.kind().equals("hall") || m.kind().equals("cave"), corridor = m.kind().equals("corridor");
        int len = Math.max(m.x1() - m.x0(), m.z1() - m.z0());
        int wantW = hall ? 2 : corridor ? Math.max(1, len / 45) : 1;
        int gotW = wallFalls(m, sc, keep, Mat.WATER, Mat.FALL_WATER, wantW, 8, 5);
        if (gotW < wantW) roofFalls(m, sc, keep, Mat.WATER, Mat.FALL_WATER, wantW - gotW, 8, Mat.PALE);
        // sea lanterns in the walls, a regular rhythm broken by the noise
        glowWalls(m, sc, keep, Mat.SEA_LANTERN, 0.07, 0.0, 421);
        for (int x = m.x0() + 1; x < m.x1(); x++) for (int z = m.z0() + 1; z < m.z1(); z++) {
            if (keepClear(keep, x, z) || offZone(m, x, z)) continue;
            // the Strand court's tunnel out of the arrival cave stays a clear walk (no sand heaped at its walls)
            if (x > SC_EAST && x <= SC_TUNNEL_X_IN && z >= SC_TUNNEL_Z0 && z <= SC_TUNNEL_Z1) continue;
            int y = floorAt(m, sc, x, z, 3);
            if (y == Integer.MIN_VALUE) continue;
            Mat fl = overlayAt.getOrDefault(posKey(x, y, z), sc.at(x, y, z));
            if (fl == Mat.WATER || fl == Mat.LAVA || overlayAt.containsKey(posKey(x, y + 1, z))) continue;   // a fall's trough
            boolean byWater = false;
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) byWater |= sc.at(x + o[0], y, z + o[1]) == Mat.WATER;
            // sand drifts over the floor (SR2 076/085), coral beds along the channels
            if (noise2(x / 6.0, z / 6.0, 423) > 0.58 && fl != Mat.WATER) put(x, y, z, Mat.SAND);
            // and pink sand heaped against the walls' feet (SR2 7:48:13 t=28093: a pink sand mound at a wall and its
            // gate; 7:52:31 t=28351: a sand pile in a corner): one or two high
            double mound = noise2(x / 4.0, z / 4.0, 433);
            if (mound > 0.66 && fl != Mat.WATER && !byWater && nearWall(sc, x, y + 1, z, 1) && sc.at(x, y + 1, z) == null) {
                put(x, y, z, Mat.SAND);
                put(x, y + 1, z, Mat.SAND);
                if (mound > 0.78 && sc.at(x, y + 2, z) == null && nearWall(sc, x, y + 2, z, 1)) put(x, y + 2, z, Mat.SAND);
                continue;
            }
            if (byWater && hash(x, 425, z) < 0.7) {
                double k = hash(x, 427, z);
                put(x, y + 1, z, k < 0.4 ? Mat.CORAL_LAND : k < 0.7 ? Mat.CORAL_FAN_LAND : Mat.ANEMONE_LAND);
            }
        }
        // in the channels: waterlogged coral on the bottom
        for (int x = m.x0() + 1; x < m.x1(); x++) for (int z = m.z0() + 1; z < m.z1(); z++)
            for (int y = m.y0() + 1; y < m.y1(); y++)
                if (sc.at(x, y, z) == Mat.WATER && solidAt(sc.at(x, y - 1, z)) && sc.at(x, y + 1, z) == null && hash(x, 429 + y, z) < 0.3 && !live(x, y, z))
                    put(x, y, z, hash(x, 431, z) < 0.5 ? Mat.CORAL_PINK : Mat.CORAL_FAN_PINK);
        // pipes across the corridors under the vault, every 22 blocks (SR2 088/090)
        if (corridor) {
            boolean alongX = m.x1() - m.x0() > m.z1() - m.z0();
            int a0 = alongX ? m.x0() : m.z0(), a1 = alongX ? m.x1() : m.z1();
            int c = alongX ? (m.z0() + m.z1()) / 2 : (m.x0() + m.x1()) / 2;
            for (int a = a0 + 11; a < a1 - 6; a += 22) {
                int x = alongX ? a : c, z = alongX ? c : a;
                int fl = floorAt(m, sc, x, z, 4);
                if (fl == Integer.MIN_VALUE) continue;
                int cl = fl + 1;
                while (cl < m.y1() && sc.at(x, cl, z) == null) cl++;
                if (cl - fl < 8) continue;
                int py = cl - 3;
                // across the open width only: from wall to wall at the pipe's height
                int lo = alongX ? z : x, hi = lo;
                while (sc.at(alongX ? x : lo - 1, py, alongX ? lo - 1 : z) == null && sc.at(alongX ? x : lo - 1, py + 1, alongX ? lo - 1 : z) == null && lo > (alongX ? m.z0() : m.x0())) lo--;
                while (sc.at(alongX ? x : hi + 1, py, alongX ? hi + 1 : z) == null && sc.at(alongX ? x : hi + 1, py + 1, alongX ? hi + 1 : z) == null && hi < (alongX ? m.z1() : m.x1())) hi++;
                if (hi - lo < 4) continue;
                if (alongX) pipes.add(new PipeRun(x, py, lo, 2, hi - lo + 1));
                else pipes.add(new PipeRun(lo, py, z, 0, hi - lo + 1));
            }
        }
    }

    private void dressDream(Module m, Sampler sc, Set<Long> keep) {
        int cx = (m.x0() + m.x1()) / 2, cz = (m.z0() + m.z1()) / 2;
        int ruins = 0, crys = 0;
        for (int x = m.x0() + 3; x <= m.x1() - 3; x++) for (int z = m.z0() + 3; z <= m.z1() - 3; z++) {
            if (keepClear(keep, x, z)) continue;
            int y = dreamFloorAt(m, sc, x, z, 7);
            if (y == Integer.MIN_VALUE) continue;
            Mat fl = sc.at(x, y, z);
            if (fl != Mat.MOSS && fl != Mat.SOIL && fl != Mat.RAINBOW_GRASS) continue;   // on grass, never on a path
            if (overlayAt.containsKey(posKey(x, y + 1, z))) continue;   // a crystal or a post put here already
            double r = Math.hypot(x - cx, z - cz);
            if (r < 6) continue;
            double g = hash(x, 451, z);
            // glowing mushrooms in rings and drifts (SR2 041's glowing bulbs)
            if (noise2(x / 5.0, z / 5.0, 453) > 0.7 && g < 0.45) put(x, y + 1, z, hash(x, 455, z) < 0.6 ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE);
            // glowing lamp mushrooms (SR2 041's bulbs on stalks) standing over the grass: a stalk and a glowing head
            else if (g > 0.985 && g <= 0.993 && sc.at(x, y + 1, z) == null) {
                int st = 1 + (int) (hash(x, 467, z) * 2);
                for (int t = 1; t <= st; t++) put(x, y + t, z, Mat.LOG);
                put(x, y + st + 1, z, Mat.LANTERN);   // a lantern on a post (round 10: no glowing cube)
                for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    if (hash(x + o[0], 469, z + o[1]) < 0.5 && sc.at(x + o[0], y + 1, z + o[1]) == null && solidAt(sc.at(x + o[0], y, z + o[1])))
                        put(x + o[0], y + 1, z + o[1], hash(x, 470, z) < 0.5 ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE);
            }
            // ruins: broken pillars of the old brick, some with a fallen block beside
            else if (g < 0.0035 && ruins < 10 && hash(x >> 4, 457, z >> 4) < 0.5) {
                int h = 2 + (int) (hash(x, 459, z) * 4);
                for (int t = 1; t <= h; t++) put(x, y + t, z, t == h && hash(x, 461, z) < 0.5 ? Mat.SLAB : t == 1 ? Mat.PALE : Mat.BRICK);
                if (hash(x, 463, z) < 0.6) put(x + 1, y + 1, z + 1, Mat.BRICK);
                ruins++;
            } else if (g > 0.9975 && crys < 6) { crystals(sc, x, y, z, 465); crys++; }
        }
        // round 10: ruined arches (two pillars and a broken lintel) and small pools on the grass
        // round 11: enough of them, and big enough, to show from above: 3 arches, 3 pools, 3 lantern clusters
        int arches = 0, pools = 0, lamps = 0;
        for (int x = m.x0() + 5; x <= m.x1() - 9; x += 3) for (int z = m.z0() + 5; z <= m.z1() - 9; z += 3) {
            if (arches >= 3 && pools >= 3 && lamps >= 3) break;
            double g = hash(x, 491, z);
            if (Math.hypot(x - cx, z - cz) < 7) continue;
            boolean alongX = hash(x, 493, z) < 0.5;
            if (arches < 3 && g < 0.06) {
                int ax = alongX ? 4 : 0, az = alongX ? 0 : 4;
                int y = grassFloor(m, sc, keep, x, z), y2 = grassFloor(m, sc, keep, x + ax, z + az);
                if (y == Integer.MIN_VALUE || y != y2) continue;
                boolean clear = true;
                for (int t = 0; t <= 4 && clear; t++) for (int h = 1; h <= 6 && clear; h++)
                    clear = sc.at(x + (alongX ? t : 0), y + h, z + (alongX ? 0 : t)) == null && !overlayAt.containsKey(posKey(x + (alongX ? t : 0), y + h, z + (alongX ? 0 : t)));
                if (!clear) continue;
                for (int h = 1; h <= 5; h++) { put(x, y + h, z, h == 1 ? Mat.PALE : Mat.BRICK); put(x + ax, y + h, z + az, h == 1 ? Mat.PALE : Mat.BRICK); }
                int broken = 1 + (int) (hash(x, 495, z) * 3);   // one of the lintel's three middle blocks has fallen
                for (int t = 1; t <= 3; t++) if (t != broken || hash(x, 497, z) < 0.3)
                    put(x + (alongX ? t : 0), y + 5, z + (alongX ? 0 : t), t == 2 ? Mat.BRICK : Mat.SLAB);
                put(x + (alongX ? broken : 0) + (alongX ? 0 : 1), y + 1, z + (alongX ? 1 : broken), Mat.BRICK);   // the fallen block
                arches++;
            } else if (lamps < 3 && g > 0.5 && g < 0.53) {
                // a lantern cluster: three or four lantern posts of different heights round a ring of glow mushrooms
                int y = grassFloor(m, sc, keep, x, z);
                if (y == Integer.MIN_VALUE) continue;
                int[][] posts = {{0, 0}, {2, 1}, {-1, 2}, {1, -2}};
                int placed = 0;
                for (int k = 0; k < posts.length; k++) {
                    int px = x + posts[k][0], pz = z + posts[k][1];
                    if (grassFloor(m, sc, keep, px, pz) != y) continue;
                    int ht = 1 + (k + (int) (hash(px, 505, pz) * 2)) % 3;
                    boolean clear = true;
                    for (int t = 1; t <= ht + 1 && clear; t++) clear = sc.at(px, y + t, pz) == null && !overlayAt.containsKey(posKey(px, y + t, pz));
                    if (!clear) continue;
                    for (int t = 1; t <= ht; t++) put(px, y + t, pz, Mat.LOG);
                    put(px, y + ht + 1, pz, Mat.LANTERN);
                    placed++;
                }
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                    if (hash(x + dx, 507, z + dz) < 0.4 && grassFloor(m, sc, keep, x + dx, z + dz) == y)
                        put(x + dx, y + 1, z + dz, hash(x + dx, 509, z + dz) < 0.5 ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE);
                if (placed >= 2) lamps++;
            } else if (pools < 3 && g > 0.94) {
                int y = grassFloor(m, sc, keep, x, z);
                if (y == Integer.MIN_VALUE) continue;
                double ra = 3.0 + hash(x, 499, z) * 2.0, rb = 2.2 + hash(x, 501, z) * 1.5;
                java.util.List<int[]> cells = new ArrayList<>();
                boolean ok = true;
                for (int dx = -8; dx <= 8 && ok; dx++) for (int dz = -8; dz <= 8 && ok; dz++) {
                    double e = Math.sqrt(dx * dx / (ra * ra) + dz * dz / (rb * rb));
                    if (e > 1.45) continue;
                    int yy = grassFloor(m, sc, keep, x + dx, z + dz);
                    ok = yy == y && solidAt(sc.at(x + dx, y - 1, z + dz));
                    if (e < 1.0) cells.add(new int[]{x + dx, z + dz});
                }
                if (!ok || cells.size() < 8) continue;
                for (int[] c : cells) {
                    put(c[0], y, c[1], Mat.WATER);
                    if (hash(c[0], 503, c[1]) < 0.18) put(c[0], y + 1, c[1], Mat.LILY_0);
                }
                pools++;
            }
        }
    }

    /** The grass floor at (x, z) of a Dream island, or MIN_VALUE where it is path, kept clear, dressed or open. */
    /** The Dream ground's floor at (x, z) with {@code head} clear over it (only on this module's part); MIN_VALUE if none. */
    private int dreamFloorAt(Module m, Sampler sc, int x, int z, int head) {
        if (dreamGround.isEmpty()) return floorAt(m, sc, x, z, head);
        int[] c = dreamGround.get(colKey(x, z));
        if (c == null || !DREAM_AREAS[c[1]].equals(m.name())) return Integer.MIN_VALUE;
        int y = dreamTop(x, z);
        for (int t = 1; t <= head; t++) if (sc.at(x, y + t, z) != null) return Integer.MIN_VALUE;
        return y;
    }

    private int grassFloor(Module m, Sampler sc, Set<Long> keep, int x, int z) {
        if (keepClear(keep, x, z)) return Integer.MIN_VALUE;
        int y = dreamFloorAt(m, sc, x, z, 7);
        if (y == Integer.MIN_VALUE) return y;
        Mat fl = sc.at(x, y, z);
        if (fl != Mat.MOSS && fl != Mat.SOIL && fl != Mat.RAINBOW_GRASS) return Integer.MIN_VALUE;
        if (overlayAt.containsKey(posKey(x, y + 1, z)) || overlayAt.containsKey(posKey(x, y, z))) return Integer.MIN_VALUE;
        return y;
    }

    private void dressTerrarium(Module m, Sampler sc) {
        int cx = (m.x0() + m.x1()) / 2, cz = (m.z0() + m.z1()) / 2;
        // the floor under the dome
        int F = floorAt(m, sc, cx + 12, cz, 4);
        if (F == Integer.MIN_VALUE) return;
        // a small pond with a stream to it, between the planters (SR2 095)
        for (int x = cx - 16; x <= cx + 16; x++) for (int z = cz - 16; z <= cz + 16; z++) {
            double px = x - (cx - 12.5), pz = z - (cz + 3.5);
            double pond = Math.sqrt(px * px / 7.0 + pz * pz / 4.0);
            boolean stream = z == cz + 3 && x > cx - 10 && x < cx - 4;
            if ((pond < 1.0 || stream) && sc.at(x, F + 1, z) == null && solidAt(sc.at(x, F, z)) && solidAt(sc.at(x, F - 1, z))) {
                put(x, F, z, Mat.WATER);
                if (pond < 0.55 && hash(x, 471, z) < 0.2) put(x, F + 1, z, Mat.LILY_0);
            } else if (pond < 1.45 && sc.at(x, F + 1, z) == null && solidAt(sc.at(x, F, z))) put(x, F, z, Mat.PALE);   // its rim
        }
        // tiered beds: a 2-high stone planter ring with a 1-high step round it, ferns and flowers on both levels
        int[][] beds = {{cx + 10, cz - 10}, {cx - 10, cz - 11}, {cx + 11, cz + 10}};
        for (int[] b : beds) {
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                int x = b[0] + dx, z = b[1] + dz, a = Math.max(Math.abs(dx), Math.abs(dz));
                if (sc.at(x, F + 1, z) != null || !solidAt(sc.at(x, F, z))) continue;
                if (a == 4) put(x, F + 1, z, Mat.PALE);
                else if (a == 3) { put(x, F + 1, z, Mat.MOSS); put(x, F + 2, z, hash(x, 473, z) < 0.5 ? Mat.FERN : Mat.SHORT_GRASS); }
                else if (a == 2) { put(x, F + 1, z, Mat.PALE); put(x, F + 2, z, Mat.PALE); }
                else {
                    put(x, F + 1, z, Mat.MOSS); put(x, F + 2, z, Mat.MOSS);
                    double k = hash(x, 475, z);
                    put(x, F + 3, z, a == 0 ? Mat.AZALEA_FLOWERING : k < 0.4 ? Mat.BLUE_FLOWER : k < 0.7 ? Mat.FERN : Mat.FLOWER_WHITE);
                }
            }
        }
        // ivy over the dome's outside, from its foot up (SR2 054): vines on the glass's outer faces
        for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
            if (noise2(x / 4.0, z / 4.0, 477) < 0.45) continue;
            for (int y = m.y0(); y <= m.y1(); y++) {
                if (sc.at(x, y, z) != null) continue;
                Dir to = null;
                for (Dir d : Dir.values()) {
                    Mat w = sc.at(x + d.dx, y, z + d.dz);
                    if (w != null && (w == Mat.GLASS || w.name().startsWith("GLASS") || w == Mat.PALE || w == Mat.BRICK)) { to = d; break; }
                }
                if (to == null) continue;
                double r = Math.hypot(x - cx, z - cz);
                if (r < 25) continue;   // outside only
                if (y - m.y0() > 4 + 14 * noise2(x / 3.0, z / 3.0, 479)) continue;
                put(x, y, z, vine(to));
            }
        }
    }

    /**
     * The Core hall dressed (coordinator, after SR2 039: the Prismacore's pedestal among red coral plants in a green
     * glow): a green-lit ring round the centre, raised planters of red ember shrubs round it, ivy up the walls between the
     * doors; the arena between the planters and the wall stays open.
     */
    private void dressCore(Sampler sc) {
        int F = CORE_FLOOR;
        for (int x = CX - 24; x <= CX + 24; x++) for (int z = CZ - 24; z <= CZ + 24; z++) {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (sc.at(x, F + 1, z) != null) continue;
            // the green glow in the floor round the pedestal
            if (r >= 2.5 && r < 3.5) put(x, F, z, Mat.LIGHT_GREEN);
            // eight raised planters on the ring r 10..12.6, between the spokes, clear of the fight's floor (+-7)
            double a = angle(dx, dz);
            double slot = nearestSlot(a, 22.5, 45), t = lateral(r, a, slot);
            if (r >= 10 && r <= 12.6 && t <= 1.9) {
                boolean rim = r < 10.6 || r > 12.0 || t > 1.3;
                put(x, F + 1, z, rim ? Mat.PALE : Mat.MOSS);
                if (!rim) {
                    // round 10: tall coral (a coral stem with coral on it), coral, red roots: fuller and taller
                    double k = hash(x, 481, z);
                    if (k < 0.4) { put(x, F + 2, z, Mat.CORAL_STEM); put(x, F + 3, z, hash(x, 482, z) < 0.5 ? Mat.CORAL_LAND : Mat.CORAL_FAN_LAND); }
                    else put(x, F + 2, z, k < 0.7 ? Mat.CORAL_LAND : Mat.EMBER_SHRUB);
                }
                else if (hash(x, 483, z) < 0.3) put(x, F + 2, z, Mat.FLAME_GRASS);
            }
        }
        // round 12 (user: 「核心的綠光柱是gigi的投影不是什麼台座的東西」): SR2 039's green light is Gigi's hologram in the
        // cutscene, not the room, so no beam and no pedestal; the glowing floor ring and the coral planters stay
        // ivy up the hall's wall, in clumps between the doors and niches
        for (int x = CX - 24; x <= CX + 24; x++) for (int z = CZ - 24; z <= CZ + 24; z++) {
            double r = Math.hypot(x - CX, z - CZ);
            if (r < 21.5 || r > 23.9 || noise2(x / 3.0, z / 3.0, 485) < 0.5) continue;
            for (int y = F + 1; y <= F + 14; y++) {
                if (sc.at(x, y, z) != null) continue;
                Dir to = null;
                for (Dir d : Dir.values()) if (solidAt(sc.at(x + d.dx, y, z + d.dz)) && Math.hypot(x + d.dx - CX, z + d.dz - CZ) > r) { to = d; break; }
                if (to == null || y - F > 4 + 10 * noise2(x / 2.0, z / 2.0, 487)) continue;
                put(x, y, z, vine(to));
            }
        }
    }

    /** The two arrival points (LabyrinthDimension's LAVA_ENTRY_POS and WATER_ENTRY_POS, the block a player stands in). */
    static final int[] LabyrinthDimension_LAVA = {300, 72, 240}, LabyrinthDimension_WATER = {-140, 80, 450};

    // ------------------------------------------------------------------ floating fragments

    /** Ruin fragments drifting over the clouds of the Impossible Sky and Dream Land, clear of every module. */
    private void skyFragments() {
        List<Module> mods = new ArrayList<>(modules);
        int placed = 0;
        for (int k = 0; k < 90 && placed < 26; k++) {
            int x = -460 + (int) (hash(k, 1, 77) * 600);
            int z = -320 + (int) (hash(k, 2, 77) * 460);
            int size = 3 + (int) (hash(k, 5, 77) * 6);
            int y = 55 + (int) (hash(k, 4, 77) * 55);
            LabyrinthZone zn = LabyrinthZone.at(x, z);
            if (zn != LabyrinthZone.SKY && zn != LabyrinthZone.DREAM) continue;
            boolean clear = Math.hypot(x - CX, z - CZ) > 60;
            for (Module m : mods) {
                int pad = size + 12;
                if (x >= m.x0() - pad && x <= m.x1() + pad && z >= m.z0() - pad && z <= m.z1() + pad) { clear = false; break; }
            }
            for (int[] fr : fragments) if (Math.hypot(fr[0] - x, fr[2] - z) < fr[3] + size + 10) clear = false;
            if (!clear) continue;
            if (zn == LabyrinthZone.SKY) { placed++; continue; }   // 2026-12-21: the Sky's drift is SR2's own now (Dream's stays as it was)
            fragment(x, y, z, size, hash(k, 6, 77) < 0.45);
            placed++;
        }
    }

    private void fragment(int cx, int cy, int cz, int size, boolean archOnTop) {
        fragments.add(new int[]{cx, cy, cz, size, archOnTop ? 1 : 0});
        ZonePalette p = ZonePalette.of(LabyrinthZone.at(cx, cz));
        int R = size;
        boolean alongX = hash(cx, cy, cz) < 0.5;
        add(cx - R - 2, cy - (int) (R * 1.8) - 2, cz - R - 2, cx + R + 2, cy + 2 * R + 3, cz + R + 2, (x, y, z) -> {
            int dx = x - cx, dz = z - cz, h = y - cy;
            double rr = Math.sqrt(dx * dx + dz * dz);
            if (h > 0) {
                if (archOnTop) {
                    // an inverted (U-shaped) arch standing on the fragment, its feet on the rock
                    int along = alongX ? dx : dz, across = alongX ? dz : dx;
                    if (across == 0) {
                        double ay = cy + R + 1.0, d = Math.sqrt(along * along + (y - ay) * (y - ay));
                        // only the U below the ring's centre: above it the band leaves loose tips at its ends
                        if (y <= ay && d >= R - 0.6 && d < R + 0.8 && y >= cy + 1 && Math.abs(along) <= R - 1) return d > R + 0.2 ? p.trim() : p.wall();
                    }
                } else if (rr < R * 0.5 && h <= 2 + (int) (hash(cx, 9, cz) * 3) && Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    return p.trim();   // stump of a column
                }
                return null;
            }
            double depth = -h;
            double allowed = R * Math.pow(Math.max(0, 1 - depth / (R * 1.8)), 0.75) + 1.4 * (noise2(x / 4.0, z / 4.0 + y / 3.0, 41) - 0.5);
            if (h == 0) allowed = Math.max(allowed, R - 0.5);
            if (rr > allowed) return null;
            if (h == 0) return hash(x, 0, z) < 0.35 ? p.ground() : p.trim();
            if (depth > R * 1.8 - 1.5) return p.light();
            return depth < 2 ? p.wall() : p.wallBack();
        });
    }

    // ------------------------------------------------------------------ spawn anchors

    private boolean standable(int x, int y, int z) {
        Mat below = sample(x, y - 1, z), at = sample(x, y, z), above = sample(x, y + 1, z);
        return below != null && below.supports() && below != Mat.PSLAB && (at == null || (at.passable() && at != Mat.WATER && at != Mat.CLOUD))
                && (above == null || above.passable()) && (sample(x, y + 2, z) == null || sample(x, y + 2, z).passable());
    }

    private boolean nearMat(int x, int y, int z, Mat a, Mat b) {
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int dy = -2; dy <= 1; dy++) {
            Mat m = sample(x + dx, y + dy, z + dz);
            if (m == a || m == b) return true;
        }
        return false;
    }

    /** Mechanisms a spawn anchor keeps {@value #ANCHOR_DEVICE_CLEAR} blocks from: the player works them, slimes would crowd them. */
    static boolean anchorShy(MechKind k) {
        return switch (k) {
            case TREASURE_POD, LIGHT_SOURCE, ORB, PROJECTOR, HARMONIZER, CONDUIT, CONSOLE, GORDO, RETURN_PAD, GIGI, SHADOW_COLLECTOR -> true;
            default -> false;
        };
    }

    /** Horizontal distance (and height) a spawn anchor keeps from an {@link #anchorShy} mechanism. */
    public static final int ANCHOR_DEVICE_CLEAR = 4;
    /** Of the 5 x 5 round a spawn anchor, at least this many cells a slime can stand on (no anchor on a ledge's lip). */
    public static final int ANCHOR_MIN_FOOTING = 12;

    /** Standable cells in the 5 x 5 round (x, y, z), at its own height. */
    private int footing(int x, int y, int z) {
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (standable(x + dx, y, z + dz)) n++;
        return n;
    }

    private boolean nearShyMech(int x, int y, int z) {
        for (Mech m : mechs)
            if (anchorShy(m.kind()) && Math.abs(m.y() - y) <= ANCHOR_DEVICE_CLEAR
                    && Math.hypot(m.x() - x, m.z() - z) <= ANCHOR_DEVICE_CLEAR) return true;
        return false;
    }

    /**
     * Spawn audit B, C (2026-12): anchors where a player walked with none 16-48 blocks off, so the spawner never
     * topped up there (the Waterworks arrival hall, the Strand court, the lava corridors), and more by the lava so the
     * Lava Depths' Fire slimes come out. Each is the floor under a walkable spot with room round it (found in the
     * finished layout); {@link #resolveAnchors} still checks it.
     */
    /** A block as it ends up after sr2Walkways (its forces), else as sampled. */
    private Mat hubAt(int x, int y, int z) {
        Mat m = sr2WalkForced.get(((long) (x + 4096) << 40) | ((long) (z + 4096) << 16) | y);
        return m != null ? (m == Mat.AIR ? null : m) : sample(x, y, z);
    }

    private void gapAnchors() {
        // Lava Depths: the corridor to the Sky along its lava channel, the corridor from the arrival cave, the arrival
        // cave's lava banks, the hub's river bank
        anchor("lava_corridor_sky", 180, 80, 18, 2);
        anchor("lava_corridor_sky", 204, 80, 18, 2);
        anchor("lava_corridor_entry", 297, 71, 90, 2);
        anchor("lava_entry_cave", 297, 71, 249, 2);
        anchor("lava_entry_cave", 306, 71, 207, 2);
        anchor("lava_hub", 300, 61, 45, 2);
        // Waterworks: out of the arrival hall (its own two are too near to fill it), along the east corridor, by the
        // gatehouse, up the shortcut corridor from Dream Land
        anchor("water_corridor_entry", -138, 79, 405, 2);
        anchor("water_corridor_east", -100, 75, 265, 2);
        anchor("water_corridor_east", -35, 75, 263, 2);
        anchor("water_corridor_north", -8, 79, 195, 2);
        anchor("corridor_6_waterworks", -142, runFloor(93, 151, 96, LabyrinthZone.WATER.floor), 185, 2);
        // the Strand court (none at all before), on its floor and up on the plaza
        anchor("strand_court", -208, 79, 392, 2);
        anchor("strand_court", -200, 79, 432, 2);
        anchor("strand_court", -192, 79, 472, 2);
        anchor("strand_court", -202, 99, 418, 2);
        // the Sky's bridge decks (2026-12-21: the retired skyLayers() discs held the anchors beside them; SR2's Hub
        // round them is scenery off the walkable network), one every 36 blocks off a stair
        for (SkyRun r : skyRuns)
            for (int u = 24; u < r.len() - 8; u += 36) {
                if (runStair(u, r.len(), r.f0(), r.f1())) continue;
                int x = r.f().x(u, 0), z = r.f().z(u, 0);
                if (LabyrinthZone.at(x, z) == LabyrinthZone.SKY) anchor("sky_bridge_deck", x, runFloor(u, r.len(), r.f0(), r.f1()), z, 2);
            }
        // SR2's Hub (2026-12-21, its old modules retired): an anchor at each end of the converter's walkways, none
        // within 14 of another, on the walked floor
        List<int[]> hub = new ArrayList<>();
        if (sr2Sky != null) {
            Map<String, int[]> pts = sr2Sky.points();
            // only the ends the converter walked both ways from the plaza (hubok_*)
            for (int i = 0; pts.containsKey("hubok_" + i); i++) {
                    int[] q = pts.get("hubok_" + i);
                    if (q == null || hub.stream().anyMatch(h -> Math.abs(h[0] - q[0]) < 14 && Math.abs(h[2] - q[2]) < 14 && Math.abs(h[1] - q[1]) < 8)) continue;
                    int room = 0;
                    for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                        Mat f = hubAt(q[0] + dx, q[1] - 1, q[2] + dz), a1 = hubAt(q[0] + dx, q[1], q[2] + dz), a2 = hubAt(q[0] + dx, q[1] + 1, q[2] + dz);
                        if (f != null && f.supports() && (a1 == null || a1 == Mat.AIR) && (a2 == null || a2 == Mat.AIR)) room++;
                    }
                    if (room < 21) continue;   // not on a ledge
                    Mat f0 = hubAt(q[0], q[1] - 1, q[2]);
                    if (f0 == null || !f0.supports() || hubAt(q[0], q[1], q[2]) != null || hubAt(q[0], q[1] + 1, q[2]) != null) continue;
                    if (modules.stream().anyMatch(md -> q[0] >= md.x0() - 2 && q[0] <= md.x1() + 2 && q[2] >= md.z0() - 2 && q[2] <= md.z1() + 2 && q[1] >= md.y0() && q[1] <= md.y1() + 4)) continue;   // a module's own
                    hub.add(q);
                    anchor("sky_hub", q[0], q[1] - 1, q[2], 3);
                }
        }
    }

    private void resolveAnchors() {
        java.util.Set<Long> mechAt = new java.util.HashSet<>();
        for (Mech m : mechs) mechAt.add(((long) m.x() << 32) ^ (m.z() & 0xffffffffL));
        for (Object[] c : anchorCandidates) {
            String room = (String) c[0];
            int x0 = (int) c[1], f = (int) c[2], z0 = (int) c[3], search = (int) c[4];
            int[] found = null;
            for (int r = 0; r <= search && found == null; r++) {
                for (int dx = -r; dx <= r && found == null; dx++) for (int dz = -r; dz <= r && found == null; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = x0 + dx, z = z0 + dz;
                    if (mechAt.contains(((long) x << 32) ^ (z & 0xffffffffL))) continue;
                    // (not by a pod or a puzzle device, not on a ledge's lip: spawn-audit D and E)
                    for (int y = f + 1; y >= f; y--) if (standable(x, y + 1, z) && footing(x, y + 1, z) >= ANCHOR_MIN_FOOTING
                            && !nearShyMech(x, y + 1, z)) { found = new int[]{x, y + 1, z}; break; }
                }
            }
            if (found == null) continue;
            LabyrinthZone zn = LabyrinthZone.at(found[0], found[2]);
            LabyrinthZone.Subzone sub = LabyrinthZone.subzoneAt(found[0], found[2]);
            if (zn == LabyrinthZone.CORE) continue;
            anchors.add(new SpawnAnchor(found[0], found[1], found[2], zn, sub, zn.speciesFor(sub), room,
                    nearMat(found[0], found[1], found[2], Mat.WATER, Mat.FALL_WATER), nearMat(found[0], found[1], found[2], Mat.LAVA, Mat.FALL_LAVA)));
        }
        anchorCandidates.clear();
    }

    // ------------------------------------------------------------------ vegetation

    /** Nothing that stops a beam over (x, y, z) for 24 up: out under the sky, not in a cave. */
    private static boolean openSky(Sampler sc, int x, int y, int z) {
        for (int k = 1; k <= 24; k++) { Mat m = sc.at(x, y + k, z); if (m != null && m.stopsBeam()) return false; }
        return true;
    }

    private static long chunkKey(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }

    private static long posKey(int x, int y, int z) { return ((long) (x + 4096) << 40) | ((long) (z + 4096) << 16) | y; }

    private boolean plantAt(int x, int y, int z, Mat m) {
        if (y < 1 || y >= HEIGHT || guarded(x, y, z) || (burns(m) && nearLiveLava(x, y, z, 4))) return false;
        if (overlayAt.putIfAbsent(posKey(x, y, z), m) != null) return false;
        overlay.computeIfAbsent(chunkKey(x >> 4, z >> 4), k -> new ArrayList<>()).add(new int[]{x, y, z, m.ordinal()});
        return true;
    }

    static Mat vine(Dir toWall) {
        return switch (toWall) {
            case NORTH -> Mat.VINE_N;
            case EAST -> Mat.VINE_E;
            case SOUTH -> Mat.VINE_S;
            case WEST -> Mat.VINE_W;
        };
    }

    /** A tall slender green cypress: a trunk and a narrow crown tapering to a point. */
    private void cypress(int x, int F, int z) {
        int H = 18;
        add(x - 3, F + 1, z - 3, x + 3, F + H + 1, z + 3, (a, y, c) -> {
            int dx = a - x, dz = c - z, h = y - F;
            if (dx == 0 && dz == 0 && h <= H - 3) return Mat.LOG;
            if (h < 4) return null;
            double t = (h - 4) / (double) (H - 3);
            double r = 2.6 * Math.pow(Math.max(0, 1 - t), 0.75) * Math.min(1, (h - 3) / 2.5);
            double d = Math.sqrt(dx * dx + dz * dz) + 0.35 * (hash(a, y, c) - 0.5);
            return d <= r ? Mat.CYPRESS : null;
        });
    }

    /**
     * "A little" vegetation (spec 4.1-4.5, about 10-20% of a view) in the stone's cracks, edges and corners: flame
     * grass and black crystals by the lava, moss, anemones, coral and big lily pads by and in the water, vines from
     * the top edges of the Sky's and Dream Land's islands, bridges and broken arches, purple grass at column feet,
     * blue flowers in the Terrarium. Corridors carry their own planter troughs; the Prisma Core stays bare. Run once
     * the architecture is final, as an overlay, so it only fills air (or water) the pieces left.
     */
    /** Floor a moss patch may spread onto: plain stone, brick or soil, never paving, steps, sand or glass. */
    private static boolean mossable(Mat m) {
        return m == Mat.BRICK || m == Mat.DARK || m == Mat.CRACK || m == Mat.CAVE_ROCK || m == Mat.CAVE_ROCK_LIGHT
                || m == Mat.SOIL || m == Mat.RAINBOW_GRASS || m == Mat.MOSSY_BRICK || m == Mat.CALCITE || m == Mat.EMBER_ROCK || m == Mat.BASALT;
    }

    private static boolean lowPlant(Mat m) {
        return m == Mat.SHORT_GRASS || m == Mat.FERN || m.plant() && m != Mat.AZALEA && m != Mat.AZALEA_FLOWERING;
    }

    private static boolean wet(Mat m) {
        return m == Mat.WATER || m == Mat.FALL_WATER || m == Mat.LAVA || m == Mat.FALL_LAVA;
    }

    /** The plants that grow on a zone's moss (light, low, in little groups), or null for none. */
    private static Mat mossPlant(LabyrinthZone zn, double k) {
        return switch (zn) {
            case WATER -> k < 0.55 ? Mat.FERN : k < 0.8 ? Mat.BLUE_FLOWER : Mat.PURPLE_FLOWER;
            case TERRARIUM, CORE -> k < 0.45 ? Mat.SHORT_GRASS : k < 0.75 ? Mat.FERN : k < 0.82 ? Mat.AZALEA
                    : k < 0.92 ? Mat.FLOWER_WHITE : Mat.FLOWER_YELLOW;
            case DREAM -> k < 0.6 ? Mat.PETALS : Mat.PURPLE_FLOWER;
            case LAVA -> k < 0.6 ? Mat.EMBER_SHRUB : Mat.FLAME_GRASS;
            default -> null;
        };
    }

    /**
     * #103 (user: 「請你讓各區的蘚苔方塊上面可以稍微放一些植物 然後在大區一點」): every zone's moss patches but the Impossible
     * Sky's (地形's, #94) grow about half again: moss blocks spread over the plain floor beside them and moss carpets
     * over the floor beside them, with ragged edges and a few satellite patches, never onto paving, steps, sand, by
     * water or lava, or near a gate or a puzzle. Then a few of the zone's own low plants stand on the moss tops in little
     * groups (about a fifth of them), each on a full moss block with two clear over it and floor all round it.
     */
    private void mossGarden() {
        Set<Long> keep = new HashSet<>();
        for (Warp w : warpList) for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) keep.add(((long) (w.x() + dx) << 32) ^ ((w.z() + dz) & 0xffffffffL));
        for (Mech m : mechs) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) keep.add(((long) (m.x() + dx) << 32) ^ ((m.z() + dz) & 0xffffffffL));
        for (Module m : modules) if (m.zone() == LabyrinthZone.SKY)
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) keep.add(((long) x << 32) ^ (z & 0xffffffffL));
        // 1. grow: collect against one view of the world, then lay it all
        Sampler sc = new Sampler(this);
        Map<Long, int[]> grow = new java.util.LinkedHashMap<>();
        Set<Long> seen = new HashSet<>();
        for (Module m : modules) {
            if (m.zone() == LabyrinthZone.SKY || m.kind().equals("gate")) continue;
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) {
                if (keepClear(keep, x, z) || LabyrinthZone.at(x, z) == LabyrinthZone.SKY) continue;
                for (int y = Math.max(2, m.y0()); y <= Math.min(HEIGHT - 3, m.y1() + 1); y++) {
                    Mat at = sc.at(x, y, z);
                    boolean block = at == Mat.MOSS && sc.at(x, y + 1, z) == null, carpet = at == Mat.MOSS_CARPET;
                    if ((!block && !carpet) || !seen.add(posKey(x, y, z))) continue;
                    // the patch reaches out 1-2 (ragged), and now and then a satellite 3-4 off
                    for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                        int d = Math.max(Math.abs(dx), Math.abs(dz)), nx = x + dx, nz = z + dz;
                        if (d == 0 || keepClear(keep, nx, nz) || LabyrinthZone.at(nx, nz) == LabyrinthZone.SKY) continue;
                        double n = noise2(nx / 2.3, nz / 2.3, 611);
                        boolean take = d == 1 ? n > 0.36 : d == 2 ? n > 0.62 : noise2(nx / 1.7, nz / 1.7, 613) > 0.86;
                        if (!take) continue;
                        int fy = block ? y : y - 1;                                   // the floor block's height
                        Mat fl = sc.at(nx, fy, nz);
                        Mat up1 = sc.at(nx, fy + 1, nz), up2 = sc.at(nx, fy + 2, nz);   // open over it, or only low plants
                        if (!mossable(fl) || up1 != null && !lowPlant(up1) || up2 != null && !lowPlant(up2)) continue;
                        if (!block && up1 != null) continue;                          // a carpet needs the cell itself
                        boolean dry = true;
                        for (int ax = -1; ax <= 1 && dry; ax++) for (int az = -1; az <= 1 && dry; az++)
                            for (int ay = 0; ay <= 1 && dry; ay++) dry = !wet(sc.at(nx + ax, fy + ay, nz + az));
                        if (!dry) continue;
                        if (block) grow.putIfAbsent(posKey(nx, fy, nz), new int[]{nx, fy, nz, 0});
                        else grow.putIfAbsent(posKey(nx, fy + 1, nz), new int[]{nx, fy + 1, nz, 1});
                    }
                }
            }
        }
        for (int[] g : grow.values()) put(g[0], g[1], g[2], g[3] == 0 ? Mat.MOSS : Mat.MOSS_CARPET);
        // 2. plants on the moss tops, in little groups
        Sampler pc = new Sampler(this);
        seen.clear();
        for (Module m : modules) {
            if (m.zone() == LabyrinthZone.SKY || m.kind().equals("gate")) continue;
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) {
                LabyrinthZone zn = LabyrinthZone.at(x, z);
                if (keepClear(keep, x, z) || zn == LabyrinthZone.SKY) continue;
                for (int y = Math.max(2, m.y0()); y <= Math.min(HEIGHT - 4, m.y1() + 1); y++) {
                    if (pc.at(x, y, z) != Mat.MOSS || pc.at(x, y + 1, z) != null || pc.at(x, y + 2, z) != null) continue;
                    if (!seen.add(posKey(x, y, z))) continue;
                    if (noise2(x / 2.2, z / 2.2, 617) < 0.4 || hash(x, y + 619, z) > 0.78) continue;
                    int floor = 0;                                                    // no narrow ledges
                    for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) if (solidAt(pc.at(x + ax, y, z + az))) floor++;
                    if (floor < 7) continue;
                    Mat p = mossPlant(zn, hash(x, y + 621, z));
                    if (p != null) put(x, y + 1, z, p);
                }
            }
        }
    }

    /** Floor paving open on top with the floor running on round it (not a planter rim, a step or a wall top). */
    static boolean openPaving(Sampler sc, int x, int y, int z) {
        if (!paving(sc.at(x, y, z)) || sc.at(x, y + 2, z) != null) return false;
        Mat up = sc.at(x, y + 1, z);
        if (up != null && up.supports()) return false;
        int n = 0;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            Mat b = sc.at(x + d[0], y, z + d[1]), b1 = sc.at(x + d[0], y + 1, z + d[1]);
            if (solidAt(b) && (b1 == null || !b1.supports())) n++;
        }
        return n >= 3;
    }

    /** How many of the 8 cells round (x, y, z) are open floor paving. */
    static int pavedRound(Sampler sc, int x, int y, int z) {
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if ((dx != 0 || dz != 0) && openPaving(sc, x + dx, y, z + dz)) n++;
        return n;
    }

    /** True at the foot of a wall: a block standing 2 high beside the cell's open top. */
    static boolean wallFoot(Sampler sc, int x, int y, int z) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            if (solidAt(sc.at(x + d[0], y + 1, z + d[1])) && solidAt(sc.at(x + d[0], y + 2, z + d[1]))) return true;
        return false;
    }

    private void force(int x, int y, int z, Mat m) {
        if (y < 0 || y >= HEIGHT) return;
        forced.computeIfAbsent(chunkKey(x >> 4, z >> 4), k -> new ArrayList<>()).add(new int[]{x, y, z, m.ordinal()});
    }

    /** Green things that never grow in the Lava Depths (SR2 footage review: the zone shows no green at all). */
    static boolean lavaForbidden(Mat m) {
        return switch (m) {
            case MOSS, MOSS_CARPET, SHORT_GRASS, FERN, LEAVES, FLOWER_LEAVES, AZALEA, AZALEA_FLOWERING, BLUE_FLOWER,
                 FLOWER_WHITE, FLOWER_YELLOW, RAINBOW_GRASS, VINE_N, VINE_E, VINE_S, VINE_W, GLOW_F, GLOW_C, GLOW_VINE,
                 LILY_0, LILY_1, LILY_2, LILY_3 -> true;
            default -> false;
        };
    }

    /** Plants that make a grass bed (Dream Land's tufts and flowers), kept off the paths. */
    static boolean bedPlant(Mat m) {
        return m == Mat.PETALS || m == Mat.PURPLE_FLOWER || m == Mat.SHORT_GRASS || m == Mat.FERN || m == Mat.BLUE_FLOWER
                || m == Mat.FLOWER_WHITE || m == Mat.FLOWER_YELLOW;
    }

    /** Paving: the zone's brick floor (main and trim tone). */
    static boolean paving(Mat m) {
        return m == Mat.PALE || m == Mat.BRICK;
    }

    /** A path's own stone (the main tone): the trim brick of curbs and inlay lines is its edge, not the path. */
    static boolean pathStone(Mat m) {
        return m == Mat.PALE;
    }

    /** True where water or the Waterworks' glass tubes lie within 3 across and 2 up or down. */
    static boolean nearWater(Sampler sc, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -2; dy <= 2; dy++) {
            Mat b = sc.at(x + dx, y + dy, z + dz);
            if (b == Mat.WATER || b == Mat.FALL_WATER || b == Mat.GLASS) return true;
        }
        return false;
    }

    /**
     * #103, from the SR2 footage review the user approved: the zones' finishing rules, laid over everything else.
     * <ul>
     * <li>The Lava Depths show no green: grass, ferns and green flowers become ember shrubs, leaves become wart, moss
     *     becomes cave rock, and moss carpets, vines and lichen go.</li>
     * <li>The Waterworks' lilac moss stays on dry ground only: within 3 of water or a glass tube a moss block takes its
     *     floor's stone back and a carpet becomes a fern, a land coral or bare floor.</li>
     * <li>Dream Land's paths stay clear: a curb of the darker trim brick runs where a grass bed meets the walkable
     *     paving, and no tuft or flower stands on the paving.</li>
     * </ul>
     */
    /** Within a Shadow Plort collector's seat (its 3 x 3 and the ring round it): no clump of plants there. */
    private static boolean byCollector(int x, int z) {
        for (ShadowCollector c : SHADOW_COLLECTORS) if (Math.abs(x - c.x()) <= 2 && Math.abs(z - c.z()) <= 2) return true;
        return false;
    }

    private void finishZones() {
        Sampler sc = new Sampler(this);
        Set<Long> seen = new HashSet<>();
        for (Module m : modules) {
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) {
                LabyrinthZone zn = LabyrinthZone.at(x, z);
                if (zn == LabyrinthZone.SKY) continue;
                for (int y = Math.max(1, m.y0() - 2); y <= Math.min(HEIGHT - 3, m.y1() + 2); y++) {
                    Mat a = sc.at(x, y, z);
                    if (a == null || !seen.add(posKey(x, y, z))) continue;
                    if (zn == LabyrinthZone.LAVA) {
                        if (!lavaForbidden(a)) continue;
                        // (the lichen just goes: L1 calm-down, no more single lights dotted where it clung)
                        Mat to = switch (a) {
                            case MOSS, RAINBOW_GRASS -> Mat.CAVE_ROCK;
                            case LEAVES, FLOWER_LEAVES -> Mat.WART;
                            case SHORT_GRASS, FERN, AZALEA, AZALEA_FLOWERING, BLUE_FLOWER, FLOWER_WHITE, FLOWER_YELLOW -> Mat.EMBER_SHRUB;
                            default -> Mat.AIR;
                        };
                        force(x, y, z, to);
                    } else if (zn == LabyrinthZone.TERRARIUM || zn == LabyrinthZone.CORE) {
                        // open paving stays clean: plants and carpets only in planters, on mounds and (Terrarium) in
                        // clumps at the wall feet
                        boolean foot = zn == LabyrinthZone.TERRARIUM && wallFoot(sc, x, y, z) && !byCollector(x, z);
                        if (openPaving(sc, x, y, z)) {
                            Mat up = sc.at(x, y + 1, z);
                            if (up != null && (up.plant() || bedPlant(up) || up == Mat.MOSS_CARPET || up == Mat.CORAL_STEM) && !foot) {
                                force(x, y + 1, z, Mat.AIR);
                                if (up == Mat.CORAL_STEM) force(x, y + 2, z, Mat.AIR);
                            }
                            else if (foot && up == null && noise2(x / 2.0, z / 2.0, 641) > 0.42) {
                                force(x, y, z, Mat.MOSS);   // a clump at the wall's foot
                                double k = hash(x, y + 643, z);
                                force(x, y + 1, z, k < 0.45 ? Mat.FERN : k < 0.8 ? Mat.SHORT_GRASS : Mat.FLOWER_WHITE);
                            }
                        } else if (a == Mat.MOSS && !foot && pavedRound(sc, x, y, z) >= 5) {
                            // moss that crept into the plaza goes back to paving, with whatever grew on it
                            force(x, y, z, Mat.PALE);
                            Mat up = sc.at(x, y + 1, z);
                            if (up != null && !up.supports()) force(x, y + 1, z, Mat.AIR);
                        }
                    } else if (zn == LabyrinthZone.WATER) {
                        if (a != Mat.MOSS && a != Mat.MOSS_CARPET || !nearWater(sc, x, y, z)) continue;
                        if (a == Mat.MOSS) {
                            Map<Mat, Integer> nb = new HashMap<>();
                            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}) {
                                Mat b = sc.at(x + d[0], y, z + d[1]);
                                if (b != null && b != Mat.MOSS && mossable(b)) nb.merge(b, 1, Integer::sum);
                            }
                            Mat to = nb.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(Mat.CAVE_ROCK);
                            force(x, y, z, to);
                        } else {
                            double k = hash(x, y + 631, z);
                            force(x, y, z, k < 0.3 ? Mat.FERN : k < 0.45 ? Mat.CORAL_LAND : Mat.AIR);
                        }
                    } else {
                        Mat up = sc.at(x, y + 1, z);
                        if (paving(a) && up != null && bedPlant(up)) { force(x, y + 1, z, Mat.AIR); continue; }
                        if (a != Mat.RAINBOW_GRASS || up != null && up.supports()) continue;
                        boolean edge = false;
                        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            Mat b = sc.at(x + d[0], y, z + d[1]), b1 = sc.at(x + d[0], y + 1, z + d[1]), b2 = sc.at(x + d[0], y + 2, z + d[1]);
                            if (pathStone(b) && (b1 == null || !b1.supports()) && b2 == null) { edge = true; break; }
                        }
                        if (!edge) continue;
                        force(x, y, z, Mat.BRICK);
                        if (up != null) force(x, y + 1, z, Mat.AIR);
                    }
                }
            }
        }
    }

    private void vegetation() {
        Set<Long> nearMech = new HashSet<>();
        for (Mech m : mechs)
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -1; dy <= 3; dy++)
                nearMech.add(posKey(m.x() + dx, m.y() + dy, m.z() + dz));
        // nothing grows on a gate, its pad or the way through it
        for (Warp w : warpList)
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) for (int dy = -1; dy <= 10; dy++)
                nearMech.add(posKey(w.x() + dx, w.y() + dy, w.z() + dz));
        // nor on a terrace's top where it is landed on, nor over a bounce bloom
        for (Ledge l : ledges)
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 0; dy <= 3; dy++) {
                nearMech.add(posKey(l.x() + dx, l.floor() + l.top() + dy, l.z() + dz));
                nearMech.add(posKey(l.bx() + dx, l.floor() + dy, l.bz() + dz));
            }
        coreGarden(new Sampler(this), nearMech);
        List<Object[]> boxes = new ArrayList<>();
        for (Module m : modules) {
            // the Lava Depths' tunnels are rock caves, not vaulted corridors: they grow like the caves (#93 round 8)
            boolean rockTunnel = m.zone() == LabyrinthZone.LAVA && m.kind().equals("corridor");
            if (m.zone() == LabyrinthZone.CORE || (m.kind().equals("corridor") && !rockTunnel) || m.kind().equals("gate")) continue;
            boxes.add(new Object[]{m.zone(), m.kind(), new int[]{m.x0() - 2, m.y0(), m.z0() - 2, m.x1() + 2, m.y1(), m.z1() + 2}});
        }
        for (int[] fr : fragments) {
            int R = fr[3];
            boxes.add(new Object[]{LabyrinthZone.at(fr[0], fr[2]), "fragment",
                    new int[]{fr[0] - R - 2, fr[1] - (int) (R * 1.8) - 2, fr[2] - R - 2, fr[0] + R + 2, fr[1] + 2 * R + 3, fr[2] + R + 2}});
        }
        for (Object[] b : boxes) {
            LabyrinthZone zn = (LabyrinthZone) b[0];
            String kind = (String) b[1];
            int[] bx = (int[]) b[2];
            ZonePalette.Flora fl = ZonePalette.flora(zn);
            if (fl == ZonePalette.Flora.NONE) continue;
            vegetate(zn, kind, fl, bx, new Sampler(this), nearMech);
        }
    }

    /**
     * #93 round 8 (zone audit D: vegetation on both sides of the Core's main paths): the arena floor stays clear for the
     * fight, but the ways in are planted. Beds of moss, grass, ferns and flowers flank every door's path from the wall to
     * the inner ring, run round the hall's foot between the doors and niches, and line both sides of the terrace's four
     * ways in; nothing grows on a path itself.
     */
    private void coreGarden(Sampler sc, Set<Long> nearMech) {
        int y = CORE_FLOOR + 1;
        for (int x = CX - 34; x <= CX + 34; x++) for (int z = CZ - 34; z <= CZ + 34; z++) {
            double dx = x - CX, dz = z - CZ, r = Math.sqrt(dx * dx + dz * dz);
            if (r < 12.5 || r > 34.2 || (r > 22.6 && r < 28.0)) continue;   // arena, and the wall itself
            if (nearMech.contains(posKey(x, y, z))) continue;
            double a = angle(dx, dz);
            double door = nearestSlot(a, 36, 72), niche = nearestSlot(a, 0, 72);
            double tD = lateral(r, a, door), tN = lateral(r, a, niche);
            boolean frontD = Math.abs(angDiff(a, door)) < 90, frontN = Math.abs(angDiff(a, niche)) < 90;
            boolean bed;
            if (r <= 22.6) {
                // flanking each door's path (lateral 4..7), and round the foot of the wall (r 19..22.6) away from doors and niches
                bed = (frontD && tD >= 4.0 && tD <= 7.0) || (r >= 19.5 && (!frontD || tD > 4.0) && (!frontN || tN > 3.5));
            } else {
                // the terrace: both sides of the four ways in (|dx| or |dz| 5..9), and the parapet's foot
                double path = Math.min(Math.abs(dx), Math.abs(dz));
                bed = (path >= 5.0 && path <= 9.0) || r >= 32.5;
                if (frontD && tD <= 4.5) bed = false;   // the door's own threshold
            }
            if (!bed || sc.at(x, y, z) != null || sc.at(x, y + 1, z) != null) continue;
            Mat floor = sc.at(x, y - 1, z);
            if (floor == null || !floor.supports() || floor.plant()) continue;
            double g = hash(x, 61, z), n = noise2(x / 4.0, z / 4.0, 63);
            if (g > 0.55 + 0.4 * n) continue;   // patchy, not a carpet laid by rule
            double k = hash(x, 62, z);
            Mat m = k < 0.34 ? Mat.MOSS_CARPET : k < 0.58 ? Mat.SHORT_GRASS : k < 0.72 ? Mat.FERN
                    : k < 0.80 ? Mat.BLUE_FLOWER : k < 0.87 ? Mat.FLOWER_WHITE : k < 0.93 ? Mat.FLOWER_YELLOW : Mat.PETALS;
            plantAt(x, y, z, m);
        }
    }

    private void vegetate(LabyrinthZone zn, String kind, ZonePalette.Flora fl, int[] b, Sampler sc, Set<Long> nearMech) {
        boolean outer = fl.outerVines() && (kind.equals("island") || kind.equals("bridge") || kind.equals("landing") || kind.equals("fragment") || kind.equals("deck"));
        boolean inner = fl.innerVines() && kind.equals("hall");
        Dir[] dirs = Dir.values();
        List<int[]> lilies = new ArrayList<>();
        for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) for (int y = Math.max(1, b[1]); y <= Math.min(HEIGHT - 3, b[4]); y++) {
            Mat a = vat(sc, x, y, z);
            if (a == Mat.WATER && fl.aquatic()) {
                Mat below = vat(sc, x, y - 1, z);
                if (below == null || !below.supports() || below.plant() || nearMech.contains(posKey(x, y, z)) || live(x, y, z)) continue;
                int fit = 0;
                for (int n = 3; n >= 2 && fit == 0; n--) {
                    boolean ok = true;
                    for (int i = 0; i < n && ok; i++) for (int k = 0; k < n && ok; k++)
                        ok = vat(sc, x + i, y, z + k) == Mat.WATER && vat(sc, x + i, y + 1, z + k) == null;
                    if (ok) fit = n;
                }
                if (fit > 0) lilies.add(new int[]{x, y + 1, z, fit});
                double r = hash(x, y, z);
                // coral grows thicker along the pool's walls
                boolean byWall = false;
                for (Dir d : dirs) { Mat n = vat(sc, x + d.dx, y, z + d.dz); if (n != null && n.stopsBeam()) byWall = true; }
                double k = byWall ? 2.2 : 1.0;
                if (r < 0.045 * k) plantAt(x, y, z, Mat.CORAL_PINK);
                else if (r < 0.075 * k) plantAt(x, y, z, Mat.ANEMONE);
                else if (r < 0.1 * k) plantAt(x, y, z, Mat.CORAL_FAN_PINK);
                continue;
            }
            if (a != null) continue;
            Mat below = vat(sc, x, y - 1, z), above = vat(sc, x, y + 1, z);
            // vines from a top edge out in the open (islands, bridges, broken arches) or under an indoor overhang
            if ((outer || inner) && below == null) {
                for (Dir d : dirs) {
                    Mat n = vat(sc, x + d.dx, y, z + d.dz);
                    if (n == null || !n.stopsBeam()) continue;
                    boolean start;
                    if (outer) {
                        Mat nUp = vat(sc, x + d.dx, y + 1, z + d.dz);
                        start = above == null && (nUp == null || !nUp.stopsBeam())
                                && hash(x * 4 + d.ordinal(), y, z) < (zn == LabyrinthZone.DREAM ? 0.2 : 0.13);
                    } else {
                        // indoors only in a wall corner, under the cornice, and rarely
                        Mat p1 = vat(sc, x + dirs[(d.ordinal() + 1) % 4].dx, y, z + dirs[(d.ordinal() + 1) % 4].dz);
                        Mat p3 = vat(sc, x + dirs[(d.ordinal() + 3) % 4].dx, y, z + dirs[(d.ordinal() + 3) % 4].dz);
                        boolean inCorner = (p1 != null && p1.stopsBeam()) || (p3 != null && p3.stopsBeam());
                        start = inCorner && above != null && above.stopsBeam() && hash(x * 4 + d.ordinal(), y, z) < 0.12;
                    }
                    if (!start) continue;
                    int L = 2 + (int) (hash(x, y + 7, z) * 4);
                    for (int k = 0; k < L && vat(sc, x, y - k, z) == null; k++) plantAt(x, y - k, z, vine(d));
                    break;
                }
                continue;
            }
            if (below == null || !below.supports() || below.plant() || above != null || fl.edge() == null) continue;
            if (nearMech.contains(posKey(x, y, z))) continue;
            int solid = 0, tall = 0;
            boolean lavaAdj = false, waterAdj = false, rim = false, corner = false;
            boolean prev = false, first = false;
            for (int i = 0; i < 4; i++) {
                Dir d = dirs[i];
                Mat n = vat(sc, x + d.dx, y, z + d.dz), nb = vat(sc, x + d.dx, y - 1, z + d.dz);
                boolean sol = n != null && n.stopsBeam();
                if (sol) {
                    solid++;
                    Mat n1 = vat(sc, x + d.dx, y + 1, z + d.dz), n2 = vat(sc, x + d.dx, y + 2, z + d.dz);
                    if (n1 != null && n1.stopsBeam() && n2 != null && n2.stopsBeam()) tall++;
                }
                if (i == 0) first = sol;
                if (sol && prev) corner = true;
                prev = sol;
                Mat nbb = vat(sc, x + d.dx, y - 2, z + d.dz);
                if (n == Mat.LAVA || n == Mat.FALL_LAVA || nb == Mat.LAVA || nb == Mat.FALL_LAVA || (nb == null && nbb == Mat.LAVA)) lavaAdj = true;
                if (n == Mat.WATER || nb == Mat.WATER) waterAdj = true;
                if (n == null && nb == null && vat(sc, x + d.dx, y - 2, z + d.dz) == null) rim = true;
            }
            if (prev && first) corner = true;
            boolean ground = below == Mat.MOSS || below == Mat.RAINBOW_GRASS;
            switch (zn) {
                case LAVA -> {
                    boolean rocky = kind.equals("cave") || kind.equals("corridor");
                    if (rocky && openSky(sc, x, y, z)) break;          // the crags' outside stays bare rock
                    // L1 calm-down: the caves' floors are dressed by dressLava alone (plants beside the lava and at the
                    // walls' feet, a few crystal formations); here only the odd lava urn in a corner, and a clump of
                    // ruby grass and ember fungus right at the lava's edge
                    if (!lavaAdj) {
                        if (rocky && corner && hash(x, y + 9, z) < 0.04) plantAt(x, y, z, Mat.POTTED_LAVA);
                        else if (!rocky && noise2(x / 3.0, z / 3.0, 49) > 0.62 && hash(x, y + 4, z) < 0.4) plantAt(x, y, z, fl.edge());
                        break;
                    }
                    if (noise2(x / 2.5, z / 2.5, 41) > 0.55) plantAt(x, y, z, hash(x, y + 15, z) < 0.8 ? Mat.EMBER_SHRUB : Mat.EMBER_FUNGUS);
                }
                case WATER -> {
                    // lamp blooms in wall corners and along the walls, so the dim halls light up as you walk them
                    if ((corner || (solid >= 1 && kind.equals("cave"))) && hash(x, y + 3, z) < (corner ? 0.12 : 0.03)) plantAt(x, y, z, Mat.LAMP);
                    else if (waterAdj && noise2(x / 3.0, z / 3.0, 43) > 0.45) plantAt(x, y, z, fl.edge());
                    else if (corner && hash(x, y, z) < 0.3) plantAt(x, y, z, fl.potted());
                    // #93 round 8 (SR2 8:05-8:14): coral beds out of the water along the walls, pink branches, fans and
                    // anemones mixed in one patch, with ferns and moss between them
                    else if (solid >= 1 && noise2(x / 3.0, z / 3.0, 57) > 0.58) {
                        double c = hash(x, y + 12, z);
                        plantAt(x, y, z, c < 0.3 ? Mat.CORAL_LAND : c < 0.5 ? Mat.CORAL_FAN_LAND : c < 0.68 ? Mat.ANEMONE_LAND
                                : c < 0.82 ? Mat.FERN : Mat.MOSS_CARPET);
                    }
                }
                case SKY -> {
                    // the jetpack decks (8:04:42): pale tops, a few teal clumps at the curb, the vines over the edge
                    if (kind.equals("deck")) {
                        if ((rim || corner || solid >= 1) && noise2(x / 2.0, z / 2.0, 44) > 0.62 && hash(x, y, z) < 0.6) plantAt(x, y, z, fl.edge());
                        break;
                    }
                    if ((rim || corner) && noise2(x / 3.0, z / 3.0, 45) > 0.42 && hash(x, y, z) < 0.75) plantAt(x, y, z, fl.edge());
                    // moss carpets on the cream ruins' tops (bridges, landings, broken column heads)
                    else if (!ground && (rim || corner) && !kind.equals("hall") && noise2(x / 4.0, z / 4.0, 46) > 0.6) plantAt(x, y, z, Mat.MOSS_CARPET);
                }
                case DREAM -> {
                    // #93 round 8 (SR2 9:42-9:50): glowing violet crystal clusters in small drifts in the grass and at
                    // the landings' corners
                    if ((ground && noise2(x / 3.0, z / 3.0, 59) > 0.74 && hash(x, y + 13, z) < 0.55)
                            || (!ground && corner && !dreamGround.containsKey(colKey(x, z)) && hash(x, y + 14, z) < 0.35)) plantAt(x, y, z, Mat.AMETHYST_CLUSTER);
                    else if (tall >= 1 && hash(x, y, z) < 0.7) plantAt(x, y, z, fl.edge());
                    else if (!ground && (rim || corner) && hash(x, y + 2, z) < 0.25) plantAt(x, y, z, Mat.PETALS);
                }
                case TERRARIUM -> {
                    // #93 round 8: moss over the landings' paving, thickest at the parapet and in the corners
                    if (!ground && kind.equals("landing") && (solid >= 1 || corner || noise2(x / 3.0, z / 3.0, 55) > 0.55)) plantAt(x, y, z, Mat.MOSS_CARPET);
                    else if (ground && hash(x, y + 5, z) < 0.006 && kind.equals("hall")) plantAt(x, y, z, Mat.DISPLAY);
                    else if (ground && noise2(x / 4.0, z / 4.0, 47) > 0.74) plantAt(x, y, z, fl.edge());
                }
                default -> { }
            }
        }
        // one or two big round lily pads per pool, well apart
        if (kind.equals("hall") && !lilies.isEmpty()) {
            // the 3x3 giant lily pads first, then the small 2x2 ones where nothing wider fits
            lilies.sort(java.util.Comparator.comparingDouble(l -> -l[3] + hash(l[0], l[1] + 3, l[2])));
            List<int[]> kept = new ArrayList<>();
            for (int[] l : lilies) {
                if (kept.size() >= 2) break;
                boolean far = true;
                for (int[] k : kept) if (Math.abs(k[0] - l[0]) < 6 && Math.abs(k[2] - l[2]) < 6) far = false;
                if (!far) continue;
                int n = l[3];
                boolean free = true;
                for (int c = 0; c < n * n; c++) if (overlayAt.containsKey(posKey(l[0] + c % n, l[1], l[2] + c / n))) free = false;
                if (!free) continue;
                Mat first = n == 3 ? Mat.GLILY_0 : Mat.LILY_0;
                for (int c = 0; c < n * n; c++) plantAt(l[0] + c % n, l[1], l[2] + c / n, ALL_MATS[first.ordinal() + c]);
                kept.add(l);
            }
        }
    }

    /** What the scan sees: vegetation placed so far, else the architecture. */
    private Mat vat(Sampler sc, int x, int y, int z) {
        Mat o = overlayAt.get(posKey(x, y, z));
        return o != null ? o : sc.at(x, y, z);
    }

    // ------------------------------------------------------------------ zone heights (kept for older callers)

    /** Walking floor block height of the zone that owns chunk (cx, cz). */
    public static int zoneFloorY(int cx, int cz) {
        return LabyrinthZone.at(cx * 16 + 8, cz * 16 + 8).floor;
    }

    // ------------------------------------------------------------------ mechanism rooms

    /**
     * The Lava Depths' vaults are ruins sunk in the rock: a volcanic rock mass round the room's box (never inside it),
     * with ledge bands, a rock cap over its roof and a keel drawn in in steps underneath, so from the other zones it
     * reads as a crag, not a pale box.
     */
    private void encaseRoom(Frame f, int uc, int side, int F) {
        int R = 6;
        int va = side > 0 ? ROOM_V - 14 : -(ROOM_V + 13 + R), vb = side > 0 ? ROOM_V + 13 + R : -(ROOM_V - 14);
        local(f, uc - 9 - R, uc + 9 + R, va, vb, F - 26, F + 17, (u, v, y) -> {
            int p = u - uc, q = side * v - ROOM_V, h = y - F, ap = Math.abs(p);
            if (ap <= 9 && q >= -15 && q <= 13 && h >= -4 && h <= 12) return null;     // the room's own box
            int x = f.x(u, v), z = f.z(u, v);
            double reach0 = 3.5 + 2 * noise2(x / 4.0, z / 4.0, 931);
            double reach = reach0 + ledge(x, y, z, 933);
            double ex = Math.max(0, ap - 9), eq = Math.max(0, q - 13), out = Math.hypot(ex, eq);
            if (q < -14 || out > reach) return null;
            double in = Math.min(9 - Math.min(9, ap), 13 - Math.min(13, Math.max(q, -13))) + Math.max(0, reach0 - out);
            int bottom = Math.max(KEEL_MIN_Y - F, -5 - 3 * (int) Math.floor(in / 2.2) - (int) Math.round(2 * noise2(x / 5.0, z / 5.0, 935)));
            int top = 13 + (int) Math.round(2.5 * noise2(x / 4.0, z / 4.0, 937)) - (int) Math.round(out * 0.6);
            if (h < bottom || h > top) return null;
            return volcanic(x, y, z);
        });
    }

    private void roomAt(LabyrinthZone zn, Frame f, int uc, int side, int F, RoomKind kind) {
        final Mat ACCENT = ZonePalette.of(zn).light();
        int vMin = side > 0 ? ROOM_V - 15 : -(ROOM_V + 13), vMax = side > 0 ? ROOM_V + 13 : -(ROOM_V - 15);
        Dir toBack = f.alongV(side);
        if (zn == LabyrinthZone.LAVA) encaseRoom(f, uc, side, F);
        local(f, uc - 9, uc + 9, vMin, vMax, F - 4, F + 12, (u, v, y) -> {
            int p = u - uc, q = side * v - ROOM_V, h = y - F, ap = Math.abs(p), aq = Math.abs(q);
            // passage from the hub (or bridge) into the room
            if (q >= -15 && q <= -9 && ap <= 3) {
                if ((ap <= 1 && h >= 1 && h <= 4) || (ap == 0 && h == 5)) return Mat.AIR;
                if (h == 0 && ap <= 1) return Mat.PALE;
                if (q == -13 && ((ap == 2 && h >= 1 && h <= 5) || (ap <= 1 && h == 6))) return ap == 0 ? Mat.BRICK : Mat.BRICK;
                if (q >= -11) {
                    if (h >= 0 && h <= 6 && ap >= 2) return ap == 2 ? (h == 0 ? Mat.PALE : Mat.PALE) : Mat.PALE;
                    if (h == 6 || h == 7) return h == 6 ? Mat.PALE : Mat.PALE;
                    if (h == -1) return Mat.PALE;
                }
                return null;
            }
            boolean alcove = kind == RoomKind.BEAM && q >= 7 && q <= 12 && ap <= 3;
            if (alcove && q >= 9) {
                if (h == 0) return ap <= 2 && q <= 11 ? Mat.BRICK : Mat.PALE;
                if (h < 0) return h >= -2 ? Mat.PALE : null;
                if (ap <= 2 && q <= 11 && h <= 5) return null;
                if (h == 6 && ap <= 2 && q <= 11) return ap == 0 && q == 10 ? ACCENT : Mat.PALE;
                if (h <= 7) return ap == 3 || q == 12 ? Mat.PALE : Mat.PALE;
                return null;
            }
            if ((ap == 9 && aq <= 9) || (aq == 9 && ap <= 9)) {
                if (q == -9 && ap <= 3) return null;           // passage
                if (alcove) return null;
                if (h < 0 || h > 11) return null;
                Dir in = ap == 9 && aq != 9 ? f.alongU(p > 0 ? -1 : 1) : f.alongV(-side * (q > 0 ? 1 : -1));
                if (h == 11) return ap == 9 && aq == 9 ? Mat.BRICK : stair(true, in, true);
                int along = ap == 9 ? q : p;
                boolean pil = (ap == 9 && aq == 9) || Math.floorMod(along, 4) == 0;
                if (pil) return h == 0 ? Mat.PALE : h == 10 ? Mat.BRICK : Mat.PALE;
                if (h == 0) return Mat.PALE;
                if (h == 1) return stair(false, in, false);
                return null;
            }
            if (ap > 8 || q < -8 || q > 8) return null;
            if (h == 12) return (ap == 8 || aq == 8) ? Mat.PSLAB : null;
            if (h < 0) return h >= -3 && ap <= 8 + h && aq <= 8 + h ? Mat.PALE : null;
            boolean wall = ap >= 7 || aq >= 7;
            if (h == 0) {
                if (wall) return Mat.PALE;
                if (ap == 6 || aq == 6) return Mat.BRICK;
                Mat floor = Mat.PALE;
                    if (zn == LabyrinthZone.TERRARIUM && kind == RoomKind.TREASURE && (p + q) % 2 != 0) floor = Mat.MOSS;
                if (zn == LabyrinthZone.WATER && kind == RoomKind.TREASURE && Math.max(ap, Math.abs(q - 1)) == 5 && ap > 1) floor = Mat.WATER;
                return floor;
            }
            if (h == 11) return (ap == 8 || aq == 8) ? Mat.BRICK : Mat.PALE;
            if (h == 10) {
                if (wall) return Mat.PALE;
                if (Math.floorMod(p, 4) == 0 && Math.floorMod(q, 4) == 0 && ap <= 4 && aq <= 4) return ACCENT;
                return (Math.floorMod(p, 4) == 0 || Math.floorMod(q, 4) == 0) ? Mat.PALE : Mat.PALE;
            }
            if (h > 11) return null;
            if (wall) {
                // door in the near wall
                if (q <= -7 && ((ap <= 1 && h <= 4) || (ap == 0 && h == 5))) return Mat.AIR;
                if (q == -7 && ((ap == 2 && h <= 5) || (ap <= 1 && h == 6))) return ap == 0 && h == 6 ? Mat.BRICK : Mat.BRICK;
                if (alcove && q <= 8 && ap <= 1 && h <= 3) return Mat.AIR;
                if (alcove && q == 7 && ((ap == 2 && h <= 4) || (ap <= 1 && h == 4))) return Mat.BRICK;
                if (ap == 7 || aq == 7) return h == 1 ? Mat.PALE : h == 5 ? Mat.BRICK : Mat.PALE;
                return Mat.PALE;
            }
            if (ap == 6 && aq == 6) return h == 5 ? Mat.BRICK : Mat.PALE;
            if (ap == 6 || aq == 6) {
                if (q == -6 && ap <= 1) return null;
                if (alcove && q == 6 && ap <= 1 && h <= 3) return null;
                Dir toWall = aq == 6 ? f.alongV(side * (q > 0 ? 1 : -1)) : f.alongU(p > 0 ? 1 : -1);
                if (h == 1) return stair(true, toWall, false);
                if (h == 9) return stair(true, toWall, true);
            }
            // contents
            switch (kind) {
                case BEAM -> {
                    if (h == 1 && ((ap == 5 && q == -3) || (ap == 5 && q == 4))) return Mat.PALE;
                }
                default -> {
                    if (h == 1 && ((p == 0 && q == 2) || (ap == 4 && q == 3))) return Mat.PALE;
                    if (zn == LabyrinthZone.DREAM && h <= 2 && ap >= 4 && ap <= 5 && aq >= 4 && aq <= 5 && q < 3) return Mat.CLOUD;
                    if (zn == LabyrinthZone.TERRARIUM && h <= 2 && ap == 5 && aq == 5) return Mat.LEAVES;
                    if (zn == LabyrinthZone.LAVA && h <= 3 && ap == 5 && q == -4) return h == 3 ? ACCENT : Mat.BRICK;
                }
            }
            return null;
        });
        // mechanisms
        java.util.function.BiFunction<Integer, Integer, int[]> at = (p, q) -> new int[]{f.x(uc + p, side * (q + ROOM_V)), f.z(uc + p, side * (q + ROOM_V))};
        Dir towardDoor = toBack.opposite();
        Dir plusP = f.alongU(1);
        int[] c = at.apply(0, 0), front = at.apply(0, -11);
        rooms.add(new Room(zn, kind, new int[]{c[0], F + 1, c[1]}, new int[]{front[0], F + 1, front[1]}));
        module("room_" + kind.name().toLowerCase(java.util.Locale.ROOT) + "_" + c[0] + "_" + c[1], zn, "room", f, uc - 9, uc + 9, vMin, vMax, F - 4, F + 12);
        // spawn-audit D: a vault's floor lies behind its shut door with the pods: no slimes waiting in there
        if (kind == RoomKind.BEAM) anchor("room_" + kind.name().toLowerCase(java.util.Locale.ROOT), c[0], F, c[1] - 0, 4);
        switch (kind) {
            case BEAM -> {
                String gate = "labyrinth:beam_room_" + c[0] + "_" + c[1];
                int[] s = at.apply(-5, -3), p1 = at.apply(5, -3), p2 = at.apply(5, 4), o = at.apply(-5, 4);
                mech(s[0], F + 2, s[1], MechKind.LIGHT_SOURCE, plusP, gate);
                mechs.add(new Mech(p1[0], F + 2, p1[1], MechKind.PROJECTOR, towardDoor, gate, 0, toBack));
                mechs.add(new Mech(p2[0], F + 2, p2[1], MechKind.PROJECTOR, plusP, gate, 0, plusP.opposite()));
                mech(o[0], F + 2, o[1], MechKind.ORB, Dir.NORTH, gate);
                Dir axis = plusP;   // the door plane runs along p
                // one 3 x 3 slab (its bottom-centre controller places the other cells) in the doorway's inner layer
                int[] d = at.apply(0, 8);
                mech(d[0], F + 1, d[1], MechKind.PLORT_DOOR, axis, gate);
                int[] pod = at.apply(0, 10);
                mech(pod[0], F + 1, pod[1], MechKind.TREASURE_POD, towardDoor, "");
            }
            default -> {
                int[] a = at.apply(0, 2), b = at.apply(-4, 3), d = at.apply(4, 3);
                for (int[] pp : new int[][]{a, b, d}) mech(pp[0], F + 2, pp[1], MechKind.TREASURE_POD, towardDoor, "");
                MechKind fill = switch (kind) {
                    case UNSTABLE_VAULT -> MechKind.UNSTABLE_WALL;
                    case GATE_VAULT -> MechKind.STABILIZING_GATE;
                    case SUNDIAL_VAULT -> MechKind.SUNDIAL_DOOR;
                    default -> null;
                };
                if (fill != null) {
                    int qMin = fill == MechKind.UNSTABLE_WALL ? -8 : -7;
                    for (int q = qMin; q <= -7; q++) for (int p = -1; p <= 1; p++) for (int h = 1; h <= 5; h++) {
                        if (h == 5 && p != 0) continue;
                        int[] dd = at.apply(p, q);
                        String id = fill == MechKind.SUNDIAL_DOOR ? DREAM_SUNDIAL : "";
                        mechs.add(new Mech(dd[0], F + h, dd[1], fill, plusP, id, fill == MechKind.SUNDIAL_DOOR ? DREAM_SUNDIAL_COUNT : 0, null));
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ Terrarium hill (layered terrain prototype)

    /** The Terrarium dome's centre; the hill and its courtyard are laid out round it. */
    static final int TERR_CX = 205, TERR_CZ = -190;
    /** The sunken courtyard south-east of the dome: centre, half-axes, depth below the walk. */
    static final int COURT_X = 217, COURT_Z = -148, COURT_RX = 12, COURT_RZ = 10, COURT_DEPTH = 8;
    /** The terraces' stair up the north-east lobe runs north along x 215..219. */
    static final int TSTAIR_X0 = 215, TSTAIR_X1 = 219;
    /** The terraces' lobe wraps the dome's north and east (degrees, z south). */
    static final double NE_A0 = -150, NE_A1 = 0;
    /** The earth bank against the dome's base (r 24.5..28) and the paved walk outside it (r 28..32.5). */
    static final double BANK_R = 28, WALK_R = 32.5;
    /** The SE lawn's mound and its toppled ruin. */
    static final int MOUND_X = 244, MOUND_Z = -174;

    private static double smooth01(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }

    /** How much of a lobe an angle (degrees, z south) lies in. */
    private static double lobe(double a, double from, double to) {
        return smooth01((a - from) / 15.0) * smooth01((to - a) / 15.0);
    }

    /** The hill's outline: radius from the dome's centre at angle a. */
    static double hillEdge(double a, int x, int z) {
        return 35 + 26 * lobe(a, NE_A0, NE_A1) + 25 * lobe(a, 10, 110) + 1.5 * (noise2(x / 5.0, z / 5.0, 701) - 0.5);
    }

    /** Height of the terraces' tier at radius r (0 on the walk level). */
    static int tierAt(double r) { return r < 36 ? 0 : r < 42 ? 5 : r < 48 ? 10 : 15; }

    /**
     * The terraces' height at (x, z): the tier, capped near the hill's rim so the outside steps back down in rock
     * ledges (5 down for every 2.5 in from the rim) instead of standing as one sheer face. 0 off the lobe.
     */
    static int neTier(int x, int z) {
        double r = Math.hypot(x - TERR_CX, z - TERR_CZ), a = Math.toDegrees(Math.atan2(z - TERR_CZ, x - TERR_CX));
        double e = hillEdge(a, x, z);
        if (r >= e || r < 36 || lobe(a, NE_A0, NE_A1) <= 0.5) return 0;
        return Math.max(0, Math.min(tierAt(r), 5 * (int) Math.floor((e - r) / 2.5)));
    }

    /** The terraces' stair: its height at z (the walk is 0), or MIN_VALUE off the stair. */
    static int terraceStair(int x, int z) {
        if (x < TSTAIR_X0 || x > TSTAIR_X1) return Integer.MIN_VALUE;
        // z -222..-226 steps 1..5, landing -227..-229 at 5, steps -230..-234 6..10, landing -235..-237 at 10,
        // steps -238..-242 11..15
        int k = -222 - z;
        if (k < 0 || k > 20) return Integer.MIN_VALUE;
        if (k <= 4) return k + 1;
        if (k <= 7) return 5;
        if (k <= 12) return k - 2;
        if (k <= 15) return 10;
        return k - 5;
    }

    /** The courtyard stair: down the court's north rim, 5 wide (x 215..219), a landing half way. */
    static int courtStair(int x, int z) {
        if (x < 215 || x > 219) return Integer.MIN_VALUE;
        int k = z + 160;   // z -160 is the top step
        if (k < 0 || k > 9) return Integer.MIN_VALUE;
        if (k <= 3) return -1 - k;          // -1..-4
        if (k <= 5) return -4;              // landing
        return -5 - (k - 6);                // -5..-8 at k 6..9; k 10 floor
    }

    /**
     * The Terrarium's hill: the dome's glass stands sunk into a floating hill instead of on a disc in the air. An earth
     * bank buries the dome's stone base (3 up against it, stepping down to the walk) except at its west door; round it
     * a paved walk with vine-hung arches over it every quarter; to the north the terraces (+5, +10, +15) wrap the dome
     * behind curved retaining walls, grass and plants spilling over their tops and through a few breaches, vines down
     * their faces, a half-buried broken arch and toppled column stubs with rubble skirts on them, a 5-wide stair with
     * landings up them, and their outside stepping back down to the rim in rock ledges; to the south-east a lawn with
     * a mound and a toppled ruin, and a courtyard sunk 8 into the hill, ringed by a curved retaining wall, a stair
     * down, a paved floor of rings round a pool with two channels and two stepped planters (where 材質's cobalt grass
     * will go). Underneath, the hill draws in at once in stepped rock ledges to a point.
     */
    private void terrariumHill(LabyrinthZone zn, int cx, int cz, int F) {
        int R = 64;
        modules.add(new Module("terrarium_hill", zn, "terraces", cx - R, F - 32, cz - R, cx + R, F + 20, cz + R));
        add(cx - R, F - 32, cz - R, cx + R, F + 20, cz + R, (x, y, z) -> {
            int dx = x - cx, dz = z - cz, h = y - F;
            double r = Math.hypot(dx, dz), a = Math.toDegrees(Math.atan2(dz, dx));
            double edge = hillEdge(a, x, z);
            if (r > edge) return null;
            if (r < 24.5 && h >= 0) return null;          // the dome's own floor and garden
            double ne = lobe(a, NE_A0, NE_A1), se = lobe(a, 10, 110);
            // ---- the ground's height here (relative to the walk) and what its top is
            int top = 0;
            Mat skin = Mat.RAINBOW_GRASS;
            boolean door = dx < 0 && Math.abs(dz) <= 6;
            boolean walk = r < WALK_R && (r >= BANK_R || door);
            double ce = Math.hypot((x - COURT_X) / (double) COURT_RX, (z - COURT_Z) / (double) COURT_RZ);
            int ts = terraceStair(x, z), cs = courtStair(x, z);
            double md = Math.hypot(x - MOUND_X, z - MOUND_Z);
            if (walk) skin = r >= WALK_R - 0.7 ? Mat.BRICK : Mat.PALE;
            else if (r < BANK_R) top = r < 26 ? 3 : r < 27 ? 2 : 1;   // the bank burying the dome's base
            else if (ts != Integer.MIN_VALUE && ne > 0.5) { top = ts; skin = Mat.PALE; }
            else if (ne > 0.5 && r >= 36) top = neTier(x, z);
            else if (se > 0.3 && ce < 1.0) { top = -COURT_DEPTH; skin = Mat.PALE; }
            else if (se > 0.3 && ce < 1.12) top = 1;                  // the court's retaining wall, a coping 1 up
            else if (se > 0.3 && ce < 1.6) top = noise2(x / 3.0, z / 3.0, 705) > 0.55 ? 1 : 0;   // the mound over it
            else if (md < 9) top = (int) Math.round(4.2 * smooth01(1 - md / 9.0) + 0.6 * (noise2(x / 2.5, z / 2.5, 721) - 0.5));
            if (cs != Integer.MIN_VALUE && ce < 1.25 && se > 0.3) { top = cs; skin = Mat.PALE; }
            // underneath: drawn in at once, in ledges 4 deep every 3 in from the rim, to a point
            double inEdge = edge - r;
            // uneven, not one smooth bulge: the ledges' depth and spacing change round the hill, crags hang below some
            // of them, and the lowest point wanders
            double sect = noise2(4 * dx / Math.max(1, r) + 9, 4 * dz / Math.max(1, r) + 9, 731);
            int stepD = 3 + (int) Math.round(3 * sect), stepW = 2 + (int) Math.round(2 * noise2(6 * dx / Math.max(1, r) + 3, 6 * dz / Math.max(1, r) + 3, 733));
            int bottom = -2 - stepD * (int) Math.floor((inEdge + 2 * noise2(11 * dx / Math.max(1, r), 11 * dz / Math.max(1, r), 735)) / stepW)
                    - (int) (3 * noise2(x / 4.0, z / 4.0, 703));
            double crag = noise2(x / 3.5, z / 3.5, 737);
            if (crag > 0.72 && inEdge > 2) bottom -= 3 + (int) ((crag - 0.72) * 30);
            bottom = Math.max(-31 + (int) (8 * noise2(x / 6.0, z / 6.0, 739)), Math.min(bottom, top - 3));
            if (h < bottom) return null;
            // ---- above ground: stairs, balustrades, arches, plants, ruins
            if (h > top) {
                // vines down the terraces' retaining walls (on whichever side the higher terrace is)
                if (ne > 0.5 && ts == Integer.MIN_VALUE && r >= 33 && noise2(a / 6.0, h / 3.0, 719) > 0.5) {
                    for (Dir d : new Dir[]{Dir.EAST, Dir.WEST, Dir.SOUTH, Dir.NORTH}) {
                        int nx = x + d.dx, nz = z + d.dz;
                        if (terraceStair(nx, nz) != Integer.MIN_VALUE || neTier(nx, nz) <= h) continue;
                        return vine(d);
                    }
                }
                // pierced balustrades along the stairs (not at landings, where the terraces open off)
                if (h == top + 1 && ne > 0.5 && (x == TSTAIR_X0 - 1 || x == TSTAIR_X1 + 1)) {
                    int t2 = terraceStair(x == TSTAIR_X0 - 1 ? x + 1 : x - 1, z);
                    if (t2 != Integer.MIN_VALUE && t2 % 5 != 0 && top < t2 && (z & 1) == 0) return Mat.BRICK;
                }
                if (h == top + 1 && se > 0.3 && (x == 214 || x == 220) && courtStair(x == 214 ? 215 : 219, z) != Integer.MIN_VALUE
                        && courtStair(x == 214 ? 215 : 219, z) != -4 && (z & 1) == 0 && top < 0) return Mat.BRICK;
                // vine-hung arches over the walk (compression), every quarter
                if (r >= BANK_R - 0.5 && r < WALK_R + 0.3) {
                    for (double a0 : new double[]{-100, -20, 60, 140}) {
                        double da = Math.toRadians(a - a0), lat = Math.abs(r * Math.sin(da));
                        if (Math.cos(da) < 0 || lat > 1.2) continue;
                        if (h >= 6 && h <= 7) return Mat.PALE;            // the lintel
                        if (h == 8) return lat < 0.8 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                        if (r >= WALK_R - 0.5 && h >= 1 && h <= 5) return Mat.PALE;   // the outer pillar
                    }
                }
                // the half-buried broken arch on the second terrace, sunk 2 into it, its east side fallen
                if (z >= -231 && z <= -230 && ne > 0.5) {
                    double ad = Math.hypot(x - 228, h - 8);
                    if (ad >= 3.4 && ad < 5.4 && !(x > 229 && h > 10)) return Mat.PALE;
                }
                // toppled column stubs on the first terrace with rubble skirts
                for (int[] col : new int[][]{{196, -228}, {240, -210}, {226, -224}}) {
                    int cdx = x - col[0], cdz = z - col[1];
                    if (Math.abs(cdx) > 4 || Math.abs(cdz) > 4 || neTier(col[0], col[1]) != top) continue;
                    if (cdx >= 0 && cdx <= 1 && cdz >= 0 && cdz <= 1 && h <= top + 2 + (int) (3 * hash(col[0], 707, col[1]))) return Mat.PALE;
                    double cr = Math.hypot(cdx - 0.5, cdz - 0.5);
                    if (cr < 3.3 && h == top + 1 && noise2(x / 1.5, z / 1.5, 709) > 0.4) return cr < 2.2 ? Mat.CRACK : Mat.SOIL;
                }
                // the SE lawn's ruin: a toppled column lying across the mound's east flank and a broken wall stub
                if (md < 9) {
                    if (z == MOUND_Z + 2 && x >= MOUND_X + 1 && x <= MOUND_X + 7 && h == top + 1) return Mat.PALE;
                    if (x >= MOUND_X - 3 && x <= MOUND_X - 1 && z == MOUND_Z - 2 && h <= top + 4 - (x - (MOUND_X - 3)) * 2
                            && !(x == MOUND_X - 2 && h == top + 2)) return h == top + 1 ? Mat.CRACK : Mat.PALE;
                    if (Math.abs(z - (MOUND_Z + 2)) == 1 && x >= MOUND_X + 1 && x <= MOUND_X + 7 && h == top + 1
                            && noise2(x / 1.5, z / 1.5, 723) > 0.55) return Mat.CRACK;
                }
                // the court's cobalt lawn: the odd blue and white flower
                if (h == top + 1 && top == -COURT_DEPTH && skin == Mat.PALE && ce < 0.93) {
                    double pd = Math.hypot(x - 220, z + 145);
                    boolean path = x >= 216 && x <= 218 && z < -146;
                    if (!path && pd >= 6.5 + 2 * noise2(x / 2.5, z / 2.5, 741) && !(x == 220 && z >= -157 && z < -148) && !(z == -145 && x > 223)) {
                        double k = hash(x, 743, z);
                        if (k < 0.07) return Mat.BLUE_FLOWER;
                        if (k < 0.10) return Mat.FLOWER_WHITE;
                    }
                }
                // plants on the grass tops: tufts, ferns, flowers, the odd bush
                if (h == top + 1 && skin == Mat.RAINBOW_GRASS && !walk) {
                    double k = hash(x, 711, z);
                    if (k < 0.22) return Mat.SHORT_GRASS;
                    if (k < 0.36) return Mat.FERN;
                    if (k < 0.44) return hash(x, 713, z) < 0.5 ? Mat.FLOWER_WHITE : Mat.BLUE_FLOWER;
                    if (k < 0.465) return Mat.AZALEA_FLOWERING;
                    if (k < 0.48) return Mat.LEAVES;
                }
                return Mat.AIR;
            }
            // ---- at and under the ground
            if (h == top) {
                // a stair block on each step (it faces up the stair)
                if (ts != Integer.MIN_VALUE && ne > 0.5 && ts % 5 != 0 && terraceStair(x, z - 1) == ts + 1) return stair(true, Dir.NORTH, false);
                if (cs != Integer.MIN_VALUE && se > 0.3 && top != -4 && top > -COURT_DEPTH && courtStair(x, z - 1) == top + 1) return stair(true, Dir.NORTH, false);
                // the court's floor: rings of paving round a pool, with a channel north and one east
                if (top == -COURT_DEPTH && skin == Mat.PALE) {
                    double pd = Math.hypot(x - 220, z + 145);
                    if (pd < 3.2) return Mat.WATER;
                    boolean chN = x == 220 && z >= -157 && z < -148, chE = z == -145 && x > 223 && x <= 228;
                    if (ce < 0.93 && (chN || chE)) return Mat.WATER;
                    if (ce < 0.93 && ((Math.abs(x - 220) == 1 && z >= -157 && z < -148) || (Math.abs(z + 145) == 1 && x > 223 && x <= 228))) return Mat.BRICK;
                    if (pd < 4.2) return Mat.BRICK;
                    // #110: past the paving's inner rings the court is a cobalt lawn, ragged where it meets the stone,
                    // with a paved path from the stair's foot to the pool
                    boolean path = x >= 216 && x <= 218 && z < -146;
                    if (!path && pd >= 6.5 + 2 * noise2(x / 2.5, z / 2.5, 741)) return Mat.COBALT_GRASS;
                    return ((int) Math.floor(pd) % 3 == 0) ? Mat.BRICK : (x + z & 3) == 0 ? Mat.CALCITE : Mat.PALE;
                }
                return skin;
            }
            if (top == -COURT_DEPTH && h == top - 1 && skin == Mat.PALE && ce < 0.93 && Math.hypot(x - 220, z + 145) >= 6.5) return Mat.SOIL;
            // the retaining walls: a terrace's face toward the dome, curved, down to the level in front of it
            if (ne > 0.5 && r >= 36 && ts == Integer.MIN_VALUE && skin == Mat.RAINBOW_GRASS) {
                int bx = x - (int) Math.round(dx / r), bz = z - (int) Math.round(dz / r);
                int below = Math.hypot(bx - cx, bz - cz) < 36 ? 0 : neTier(bx, bz);
                if (top > below && h > below) {
                    boolean breach = noise2(a / 9.0, top, 715) > 0.78;
                    if (breach) return h >= top - 1 ? Mat.MOSS : Mat.SOIL;
                    return h == top - 1 ? Mat.BRICK : Mat.PALE;
                }
            }
            // the bank's face against the walk: a low curb of stone
            if (r < BANK_R && !walk && h >= 1) return h == top ? skin : Mat.BRICK;
            if (se > 0.3 && ce >= 1.0 && ce < 1.12 && h > -COURT_DEPTH) return h >= 0 ? Mat.BRICK : Mat.PALE;
            // the court pool is 2 deep in the middle, on pale calcite; the channels are 1 deep
            if (top == -COURT_DEPTH && h == top - 1) {
                double pd = Math.hypot(x - 220, z + 145);
                if (pd < 2.0) return Mat.WATER;
                if (pd < 4.2) return Mat.CALCITE;
            }
            if (h >= top - 2) return walk || skin == Mat.PALE ? Mat.PALE : Mat.SOIL;
            return Mat.CAVE_ROCK;
        });
        // the court's two stepped planters (two tiers each) in cobalt grass, each with a blue-leaf tree whose crown
        // rises over the court's rim
        for (int[] p : new int[][]{{211, -144}, {224, -152}}) courtPlanter(p[0], F - COURT_DEPTH, p[1]);
        // spawn spots on the walk, the first terrace, the court floor and the SE lawn
        anchor("terrarium_hill", cx + 30, F, cz, 3);
        anchor("terrarium_hill", 211, F + 5, -230, 3);
        anchor("terrarium_hill", 213, F - COURT_DEPTH, -151, 3);
        anchor("terrarium_hill", MOUND_X - 6, F, MOUND_Z + 6, 3);
    }

    /** A round two-tier planter on the courtyard floor: a stone ring, a raised soil ring inside, a crowned middle. */
    private void courtPlanter(int cx, int floorY, int cz) {
        add(cx - 4, floorY + 1, cz - 4, cx + 4, floorY + 4, cz + 4, (x, y, z) -> {
            double d = Math.hypot(x - cx, z - cz);
            int h = y - floorY;
            if (d >= 3.6) return null;
            int tier = d < 1.6 ? 2 : 1;
            boolean lip = d >= 2.9 || (d >= 1.2 && d < 1.6);
            if (h < tier) return Mat.PALE;
            if (h == tier) return lip ? Mat.BRICK : d < 0.8 ? Mat.SOIL : Mat.COBALT_GRASS;
            if (h == tier + 1 && !lip && d >= 0.8) {
                double k = hash(x, 717, z);
                return k < 0.35 ? Mat.FERN : k < 0.6 ? Mat.BLUE_FLOWER : k < 0.7 ? Mat.FLOWER_WHITE : null;
            }
            return null;
        });
        // the tree: a trunk from the crowned middle, a lopsided round crown of cobalt leaves 6..11 over the floor
        int ox = hash(cx, 745, cz) < 0.5 ? 1 : -1, oz = hash(cx, 747, cz) < 0.5 ? 1 : -1;
        add(cx - 4, floorY + 3, cz - 4, cx + 4, floorY + 12, cz + 4, (x, y, z) -> {
            int h = y - floorY;
            if (x == cx && z == cz && h <= 9) return Mat.LOG;
            double ddx = x - cx - 0.4 * ox, ddz = z - cz - 0.4 * oz, dy = (h - 8.5) / 2.6;
            double e = Math.sqrt(ddx * ddx + ddz * ddz) / 3.4, rr = e * e + dy * dy;
            if (h >= 6 && rr < 1 - 0.25 * noise2(x / 1.7 + h, z / 1.7, 749)) return Mat.COBALT_LEAVES;
            return null;
        });
    }

    // ------------------------------------------------------------------ Terrarium glass dome

    /** The Terrarium dome is 23 wide in radius but about 30 high: heights are squashed by this factor. */
    static final double DOME_SQUASH = 23.0 / 30.0;

    private void dome(String name, LabyrinthZone zn, Frame f, int F) {
        int U = 0;
        module(name, zn, "dome", f, -27, 27, -27, 27, F - 6, F + 34);
        local(f, U - 27, U + 27, -27, 27, F - 6, F + 34, (u, v, y) -> {
            int du = u - U, h = y - F;
            double rr = Math.sqrt(du * du + v * v);
            if (rr > 26.5) return null;
            if (du < 0 && du >= -27 && Math.abs(v) <= 7 && galleryOpening(v, h) && rr > 17) return Mat.AIR;
            if (h < 0) {
                double reach = 25 + h * 1.2;
                if (rr > reach) return null;
                return h == -2 && rr > reach - 1 ? Mat.BRICK : Mat.PALE;
            }
            double a = angle(du, v);
            if (h == 0) {
                if (rr > 25) return null;
                if (rr >= 23) return Mat.PALE;
                if (Math.abs(v) <= 1 || Math.abs(du) <= 1 || (rr >= 13 && rr < 14.6)) return rr < 1.5 ? Mat.BRICK : Mat.PALE;
                return hash(du, 2, v) < 0.35 ? Mat.MOSS : Mat.RAINBOW_GRASS;
            }
            // stone base ring
            if (h <= 4 && rr >= 23 && rr < 25) return h == 4 || h == 1 ? Mat.PALE : Mat.PALE;
            double hs = h * DOME_SQUASH, s = Math.sqrt(rr * rr + hs * hs);
            if (h > 4 && s >= 23 && s < 24.5) {
                double el = Math.toDegrees(Math.asin(Math.min(1, hs / s)));
                boolean meridian = lateral(rr, a, nearestSlot(a, 0, 30)) < 0.7;
                boolean parallel = Math.abs(el - 30) * Math.PI / 180 * s < 0.7 || Math.abs(el - 60) * Math.PI / 180 * s < 0.7;
                if (hs >= 22.5) return hs >= 23.2 ? Mat.LIGHT : Mat.BRICK;
                if (meridian && parallel) return Mat.LIGHT;
                if (meridian || parallel) return Mat.BRICK;
                double n = noise2(a / 9.0, h / 4.0, 21);
                if (n > 0.42 + h / 55.0) return hash(du, h, v) < 0.3 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                return Mat.GLASS;
            }
            if (h > 2 && s >= 24.5 && s < 25.6) {
                double n = noise2(a / 9.0, h / 4.0, 21);
                if (n > 0.58 + h / 45.0) return Mat.LEAVES;
            }
            if (s >= 23) return null;
            // central tree
            if (du >= -1 && du <= 0 && v >= -1 && v <= 0 && h <= 17) return Mat.LOG;
            double ct = Math.sqrt(du * du + v * v + (h - 19) * (h - 19) * 1.8);
            if (ct < 8 + 1.2 * noise2(du / 3.0 + h, v / 3.0, 23)) return hash(du, h, v) < 0.22 ? Mat.FLOWER_LEAVES : hash(du, h + 1, v) < 0.04 ? Mat.LIGHT : Mat.LEAVES;
            if (h == 1 && rr < 3 && rr > 1.2 && hash(du, 4, v) < 0.5) return Mat.LOG;
            boolean path = Math.abs(v) <= 1 || Math.abs(du) <= 1 || (rr >= 13 && rr < 14.6);
            // #93 round 8 (SR2 11:14, 13:43): the garden as SR2 has it. Ivy hangs down the inside of the stone base ring
            if (rr >= 22 && h >= 2 && h <= 4 && hash(du, h + 40, v) < 0.55) {
                Dir out = Math.abs(du) >= Math.abs(v) ? f.alongU(du > 0 ? 1 : -1) : f.alongV(v > 0 ? 1 : -1);
                int nu = du + (Math.abs(du) >= Math.abs(v) ? Integer.signum(du) : 0), nv = v + (Math.abs(du) >= Math.abs(v) ? 0 : Integer.signum(v));
                if (Math.sqrt(nu * nu + nv * nv) >= 23) return vine(out);
            }
            // a ring of slender cone cypresses between the paths
            for (int k = 0; k < 8; k++) {
                double ang = Math.toRadians(22.5 + 45 * k), cr = 18.5 + 1.5 * hash(k, 41, 7);
                int tu = (int) Math.round(cr * Math.cos(ang)), tv = (int) Math.round(cr * Math.sin(ang));
                int ch = 8 + (int) (hash(k, 43, 7) * 4);                       // 8..11 tall
                int dx = du - tu, dz = v - tv;
                if (Math.abs(dx) > 2 || Math.abs(dz) > 2) continue;
                if (dx == 0 && dz == 0 && h >= 1 && h <= 2) return Mat.LOG;
                double rad = 1.8 * Math.max(0, 1 - (h - 2) / (double) (ch - 1));
                if (h >= 2 && h <= ch && Math.sqrt(dx * dx + dz * dz) <= rad + 0.25 * (hash(du, h, v) - 0.5)) return Mat.CYPRESS;
                if (h == 1 && Math.abs(dx) <= 2 && Math.abs(dz) <= 2) return null;   // bare soil at the trunk's foot
            }
            // four round raised planters around the great tree, stone rims with bushes and flowers in them
            for (int k = 0; k < 4; k++) {
                double ang = Math.toRadians(45 + 90 * k);
                double pu = 8.5 * Math.cos(ang), pv = 8.5 * Math.sin(ang), pd = Math.hypot(du - pu, v - pv);
                if (pd >= 2.6) continue;
                if (h == 1) return pd >= 1.7 ? Mat.PALE : Mat.MOSS;
                if (h == 2 && pd < 1.7) {
                    double q = hash(du, 9, v);
                    return pd < 0.8 ? (k % 2 == 0 ? Mat.AZALEA_FLOWERING : Mat.AZALEA)
                            : q < 0.35 ? Mat.FLOWER_YELLOW : q < 0.6 ? Mat.BLUE_FLOWER : q < 0.8 ? Mat.FLOWER_WHITE : Mat.FERN;
                }
                if (h == 2 && pd >= 1.7 && hash(du, 10, v) < 0.25) return Mat.MOSS_CARPET;
                return null;
            }
            if (!path && h >= 1 && h <= 3) {
                int cx = Math.floorDiv(du, 6), cz = Math.floorDiv(v, 6);
                if (hash(cx, 31, cz) < 0.6) {
                    double bx = cx * 6 + 3, bz = cz * 6 + 3;
                    double d = Math.sqrt((du - bx) * (du - bx) + (v - bz) * (v - bz) + (h - 1.5) * (h - 1.5) * 1.5);
                    if (d < 1.8) return hash(du, h, v) < 0.25 ? Mat.FLOWER_LEAVES : Mat.LEAVES;
                }
                if (h == 1) {
                    // ground cover on most of the beds: grass, ferns and four kinds of flowers in drifts
                    double q = hash(du, 8, v), dr = noise2(du / 4.0, v / 4.0, 77);
                    if (q < 0.36) return Mat.SHORT_GRASS;
                    if (q < 0.48) return Mat.FERN;
                    if (q < 0.62) return dr > 0.66 ? Mat.FLOWER_YELLOW : dr > 0.5 ? Mat.BLUE_FLOWER : dr > 0.34 ? Mat.FLOWER_WHITE : Mat.PETALS;
                    if (q < 0.72) return Mat.MOSS_CARPET;
                }
            }
            return null;
        });
        anchor(name, f.x(-8, 8), F, f.z(-8, 8), 5);
        anchor(name, f.x(8, -8), F, f.z(8, -8), 5);
        anchor(name, f.x(8, 8), F, f.z(8, 8), 5);
    }
}
