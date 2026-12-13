package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat;

/**
 * One zone's materials, so every room module (hall, corridor, bridge, island) builds from roles instead of each zone
 * keeping its own block list. L1 uses the existing labyrinth bricks and vanilla blocks; L3's new bricks
 * (labyrinth_wine_brick, labyrinth_indigo_brick, ...) only need to be swapped in here.
 *
 * @param wall      main wall face
 * @param wallBack  wall core, undersides and keels
 * @param trim      pilasters, plinths, frames (stands proud of the wall)
 * @param band      metal bands and pipe rings
 * @param floor     main paving
 * @param floorAlt  second paving tone (checker, scatter)
 * @param inlay     paving lines and thresholds
 * @param light     built-in lights
 * @param ground    top of islands and planters
 * @param groundAlt scatter on {@code ground}
 * @param plant     small plant on the ground (null: none)
 * @param canopy    leaves for shrubs and canopies (null: none)
 * @param liquid    pools and channels
 */
public record ZonePalette(Mat wall, Mat wallBack, Mat trim, Mat band, Mat floor, Mat floorAlt, Mat inlay, Mat light,
                          Mat ground, Mat groundAlt, Mat plant, Mat canopy, Mat liquid) {

    /** Main colour (about 70%): the labyrinth's light lilac-grey brick on walls, pillars, floors and arches. */
    public static final Mat MAIN = Mat.PALE;
    /** Secondary (about 20%): the same hue one step darker, only on trims, plinths, arch rings and floor borders. */
    public static final Mat SECOND = Mat.BRICK;

    /**
     * Two-tone architecture in every zone; the only per-zone colour is one accent (at most 10%) kept to lights, glow
     * strips and the liquid itself, matched to the zone's light (its biome's ambient colour and block-light tint): warm
     * gold in the sunny Sky and orange in the Lava Depths, cool sea lanterns in the violet Waterworks and the dark
     * Prisma Core, pink in Dream Land, mint in the Terrarium. Grass and leaves stay natural.
     */
    public static ZonePalette of(LabyrinthZone z) {
        return switch (z) {
            // round 9 (L6): the Sky's decks, plaza paths and landings in grey-blue paving, a second tone in its joints;
            // walls, trims, undersides and gates stay cream
            case SKY -> new ZonePalette(MAIN, MAIN, SECOND, SECOND, Mat.PAVE, Mat.PAVE_ALT, Mat.PAVE_ALT, Mat.LIGHT_WARM,
                    Mat.MOSS, Mat.MOSS, Mat.SHORT_GRASS, Mat.LEAVES, Mat.WATER);
            case CORE -> zone(Mat.SEA_LANTERN, MAIN, MAIN, null, null, Mat.WATER);
            case LAVA -> zone(Mat.LIGHT_WARM, SECOND, SECOND, null, null, Mat.LAVA);
            case WATER -> zone(Mat.SEA_LANTERN, Mat.MOSS, Mat.MOSS, Mat.FERN, null, Mat.WATER);
            case DREAM -> zone(Mat.LIGHT, Mat.RAINBOW_GRASS, Mat.RAINBOW_GRASS, Mat.PETALS, Mat.CHERRY, Mat.WATER);
            case TERRARIUM -> zone(Mat.LIGHT_GREEN, Mat.MOSS, Mat.MOSS, Mat.FERN, Mat.LEAVES, Mat.WATER);
        };
    }

    private static ZonePalette zone(Mat accent, Mat ground, Mat groundAlt, Mat plant, Mat canopy, Mat liquid) {
        // wall, wallBack, floor and floorAlt are all MAIN: no checker or scatter on the paving, only the SECOND inlay line
        return new ZonePalette(MAIN, MAIN, SECOND, SECOND, MAIN, MAIN, SECOND, accent, ground, groundAlt, plant, canopy, liquid);
    }

    /**
     * A zone's vegetation, kept to "a little" (10-20% of a view): it grows in the stone's cracks, edges and corners
     * and counts as the zone's accent, never as a third architecture colour. L1 uses vanilla and existing mod plants;
     * L3's labyrinth plants (lamp grass, flame grass, wisteria, big lily pad...) only need to be swapped in here and in
     * {@code LabyrinthChunkGenerator}'s Mat table.
     *
     * @param edge          tufts along lava or water edges, island rims and in corners (null: none)
     * @param crystal       a rare crystal by the lava (null: none)
     * @param soil          the fill of the ruinPlanter stone troughs in corridors
     * @param potted        what grows in those troughs
     * @param outerVines    vines hang from the top edges of island rims, bridges and broken arches (tinted by foliage:
     *                      green in the Sky, lilac wisteria in Dream Land)
     * @param innerVines    a few vines hang under cornices and in wall corners indoors
     * @param aquatic       coral, anemones and big lily pads in pools and channels
     */
    public record Flora(Mat edge, Mat crystal, Mat soil, Mat potted, boolean outerVines, boolean innerVines, boolean aquatic) {
        public static final Flora NONE = new Flora(null, null, null, null, false, false, false);
    }

    public static Flora flora(LabyrinthZone z) {
        return switch (z) {
            // moss, vines and grass in the cracks of the cream ruins; one tall cypress per big island (10:05)
            case SKY -> new Flora(Mat.SHORT_GRASS, null, Mat.MOSS, Mat.FERN, true, false, false);
            // the Prisma Core stays bare
            case CORE -> Flora.NONE;
            // red flame grass by the lava; potted lava plants; nothing green in dry corridors. No black crystals (#93: a
            // tinted-glass stand-in with nothing in SR2's Lava Depths behind it; Black Indigonium waits for the resources)
            case LAVA -> new Flora(Mat.FLAME_GRASS, null, Mat.MAGMA, Mat.FLAME_GRASS, false, false, false);
            // moss and anemones by the channels, coral in the water, big round lily pads, a few hanging vines
            case WATER -> new Flora(Mat.MOSS_CARPET, null, Mat.MOSS, Mat.FERN, false, true, true);
            // wisteria over the sky bridges and ruins, purple grass at the column feet (the garden islands have theirs)
            case DREAM -> new Flora(Mat.PURPLE_FLOWER, null, Mat.RAINBOW_GRASS, Mat.PURPLE_FLOWER, true, false, false);
            // already green: only a few clumps of big blue flowers (11:14)
            case TERRARIUM -> new Flora(Mat.BLUE_FLOWER, null, Mat.MOSS, Mat.BLUE_FLOWER, false, false, false);
        };
    }
}
