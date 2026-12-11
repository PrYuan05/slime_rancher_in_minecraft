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

    public static ZonePalette of(LabyrinthZone z) {
        return switch (z) {
            // cream-white weathered ruins with moss and green cypress (8:17, 10:06)
            case SKY -> new ZonePalette(Mat.CALCITE, Mat.PALE, Mat.QUARTZ, Mat.BRONZE, Mat.PALE, Mat.CALCITE, Mat.GILDED,
                    Mat.LIGHT, Mat.MOSS, Mat.RAINBOW_GRASS, Mat.SHORT_GRASS, Mat.LEAVES, Mat.WATER);
            case CORE -> new ZonePalette(Mat.BRICK, Mat.DARK, Mat.PALE, Mat.BRONZE, Mat.BRICK, Mat.PALE, Mat.GILDED,
                    Mat.LIGHT, Mat.PALE, Mat.BRICK, null, null, Mat.WATER);
            // dark wine and purple-grey stone lit by lava (9:12, 9:16)
            case LAVA -> new ZonePalette(Mat.NETHER_BRICK, Mat.DARK, Mat.BRICK, Mat.BRONZE, Mat.BRICK, Mat.BASALT, Mat.EMBER_DARK,
                    Mat.LIGHT_WARM, Mat.EMBER_DARK, Mat.MAGMA, null, null, Mat.LAVA);
            // indigo stone with teal water and big pipes (7:42, 7:48)
            case WATER -> new ZonePalette(Mat.DARK, Mat.DARK, Mat.PALE, Mat.BRONZE, Mat.BRICK, Mat.DARK_PRISMARINE, Mat.PRISMARINE,
                    Mat.SEA_LANTERN, Mat.MOSS, Mat.PRISMARINE, Mat.FERN, null, Mat.WATER);
            // lilac ruins on magenta grass under pink sky (9:35, 9:47)
            case DREAM -> new ZonePalette(Mat.PURPUR, Mat.DARK, Mat.QUARTZ, Mat.BRONZE, Mat.PALE, Mat.PURPUR, Mat.AMETHYST,
                    Mat.LIGHT, Mat.RAINBOW_GRASS, Mat.MOSS, Mat.PETALS, Mat.CHERRY, Mat.WATER);
            // mossy glass greenhouse (11:14)
            case TERRARIUM -> new ZonePalette(Mat.MOSSY_BRICK, Mat.DARK, Mat.PALE, Mat.BRONZE, Mat.PALE, Mat.MOSS, Mat.GILDED,
                    Mat.LIGHT_GREEN, Mat.MOSS, Mat.RAINBOW_GRASS, Mat.FERN, Mat.LEAVES, Mat.WATER);
        };
    }
}
