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
     * strips and the liquid itself: warm orange in the Lava Depths, teal in the Waterworks, pink everywhere else
     * (Dream Land's, shared by the Sky, the Prisma Core and the Terrarium). Grass and leaves stay natural.
     */
    public static ZonePalette of(LabyrinthZone z) {
        return switch (z) {
            case SKY -> zone(Mat.LIGHT, Mat.MOSS, Mat.MOSS, Mat.SHORT_GRASS, Mat.LEAVES, Mat.WATER);
            case CORE -> zone(Mat.LIGHT, MAIN, MAIN, null, null, Mat.WATER);
            case LAVA -> zone(Mat.LIGHT_WARM, SECOND, SECOND, null, null, Mat.LAVA);
            case WATER -> zone(Mat.SEA_LANTERN, Mat.MOSS, Mat.MOSS, Mat.FERN, null, Mat.WATER);
            case DREAM -> zone(Mat.LIGHT, Mat.RAINBOW_GRASS, Mat.RAINBOW_GRASS, Mat.PETALS, Mat.CHERRY, Mat.WATER);
            case TERRARIUM -> zone(Mat.LIGHT, Mat.MOSS, Mat.MOSS, Mat.FERN, Mat.LEAVES, Mat.WATER);
        };
    }

    private static ZonePalette zone(Mat accent, Mat ground, Mat groundAlt, Mat plant, Mat canopy, Mat liquid) {
        // wall, wallBack, floor and floorAlt are all MAIN: no checker or scatter on the paving, only the SECOND inlay line
        return new ZonePalette(MAIN, MAIN, SECOND, SECOND, MAIN, MAIN, SECOND, accent, ground, groundAlt, plant, canopy, liquid);
    }
}
