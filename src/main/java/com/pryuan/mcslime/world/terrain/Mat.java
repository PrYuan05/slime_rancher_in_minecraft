package com.pryuan.mcslime.world.terrain;

/**
 * Block palette of the terrain kits, kept free of Minecraft classes so kits can be unit tested.
 * {@code TerrainKitBuilder} maps each entry to a real block state.
 */
public enum Mat {
    AIR(false), WATER(false), LAVA(false),

    // shared ground
    GRASS, DIRT, COARSE_DIRT,
    // vanilla grass block, coloured by the biome (Powderfall's ruby red) instead of the rainbow noise
    BIOME_GRASS, SAND, SANDSTONE, SMOOTH_STONE, STONE_BRICKS, MOSSY_STONE_BRICKS, CRACKED_STONE_BRICKS, AZALEA_LEAVES,
    TEAL_GRASS, TUFF, BASALT, JUNGLE_LOG, DARK_OAK_LOG, RED_SAND, CLAY, CALCITE, SMOOTH_QUARTZ,

    // SR2 fruit trees (mod blocks: thin 6 px trunks and fruiting leaves)
    CUBERRY_LOG, CUBERRY_LEAVES, POGO_LOG, POGO_LEAVES, PRICKLE_LOG, PRICKLE_LEAVES,
    MANGO_LOG, MANGO_LEAVES, POLARI_LOG, POLARI_LEAVES,

    // Rainbow Fields (route A: soft grey-violet rock in three tones, warm soil, beige sandstone and sand)
    RF_ROCK, RF_ROCK_DEEP, RF_ROCK_BAND, RF_SOIL, RF_SAND, RF_SANDSTONE,
    // Gordo geyser vent: launches players ~22 blocks up (route A level-design gate)
    GORDO_GEYSER,

    // Ember Valley
    EMBER_GRASS, EV_TERRACOTTA, EV_ORANGE, EV_RED, EV_YELLOW, SMOOTH_SANDSTONE, EV_BOULDER, EV_BOULDER_DARK,
    BLACKSTONE, POLISHED_BLACKSTONE, MAGMA, EMBER_CYPRESS_LEAVES, ACACIA_LOG, RED_SHRUB,
    // glowing amber veins in the waterfall vault cave's roof and walls
    SHROOMLIGHT,

    // Starlight Strand
    SS_PINK_GRASS, SS_BLUE_GRASS, SS_PINK_ROCK, SS_MAGENTA_ROCK, SS_BLUE_ROCK, SS_CYAN_ROCK, SS_WHITE_ROCK,
    SS_PINK_LEAVES, SS_BLUE_LEAVES, CHERRY_LOG, CHERRY_WOOD,

    // Powderfall Bluffs
    SNOW_BLOCK, PACKED_ICE, BLUE_ICE, FROZEN_STONE, GLACIER_STONE, SPRUCE_LOG, FROGLIGHT,
    REDWOOD_LOG, REDWOOD_LEAVES, AURORA_PINE_LOG, AURORA_PINE_LEAVES,
    GLACIER_SNOW_CAP, GLACIER_ICE_CORE, MONOLITH_ICE, CRACKED_GROUND_ICE, AURORA_CRACK(false), ICICLE_TIP(false), GLACIER_ICICLE, GLACIER_DEEP_ICE,

    // Grey Labyrinth
    GL_STONE, GL_TRIM, GL_ACCENT, GL_GOLD, CLOUD_WHITE, CLOUD_PINK, FLOWERING_AZALEA_LEAVES,
    // the Labyrinth's ancient wall where it rises in the outside world (mod bricks, dark -> pale -> gilded)
    LAB_DARK_BRICK, LAB_STONE_BRICK, LAB_PALE_BRICK, LAB_GILDED_BRICK,

    // plants and thin covers: only ever placed into air, never count as ground
    SHORT_GRASS(false), BIOME_SHORT_GRASS(false), DRY_GRASS(false), DEAD_BUSH(false), CORNFLOWER(false), ALLIUM(false), PINK_TULIP(false),
    BLUE_ORCHID(false), DANDELION(false), ORANGE_TULIP(false), WARPED_ROOTS(false), OXEYE_DAISY(false), LILY_PAD(false), SNOW_LAYER(false), ASH_LAYER(false),
    AURORA_BRIDGE(false), EMBER_SPIKE(false), STAR_BLOOM(false), GLOW_SHROOM_PINK(false), GLOW_SHROOM_BLUE(false), AURORA_FLOWER(false),
    RF_TALL_GRASS_LOWER(false), RF_TALL_GRASS_UPPER(false),
    // Starlight route A: the moondew flower (opens at night, one Moondew Nectar each)
    MOONDEW(false),
    // Rainbow Fields reshape: pink coral pillars (two tones), emerald cypress leaves, glowing blossom vines (hang in air)
    RF_CORAL, RF_CORAL_LIGHT, RF_CYPRESS_LEAVES, RF_GLOW_VINE(false),
    // the giant bonsai's clumpy pink crown, and the vine's first segment that droops out of it
    RF_BONSAI_LEAVES, RF_GLOW_VINE_TOP(false),
    // Ember Valley reshape: its own flowers (the vanilla dandelion and blue orchid stay on the other islands)
    EV_SUN_DAISY(false), EV_TEAL_BELL(false),
    // the north canyon's emerald palm fronds
    EV_PALM_LEAVES,
    // Starlight Strand reshape: the giant wall's glow stones and the violet spiral shrooms
    SS_STAR_GLOW, SS_SPIRAL_SHROOM(false),
    // Starlight Strand: the Grey Labyrinth wall's huge smooth stones (three tones and the seam between stones)
    SS_RUIN, SS_RUIN_PALE, SS_RUIN_ROSE, SS_RUIN_SEAM, SS_RUIN_CARVING,
    // each island's own blocks where it used to borrow another island's (worldgen_block_audit.md): Starlight's tufts,
    // golden north sand and sandstone bands and sea-cave rock; Powderfall's spire leaves, oasis shrub and flower;
    // Rainbow Fields' bonsai and cypress trunks
    SS_PINK_TUFT(false), SS_BLUE_TUFT(false), SS_DUNE_TUFT(false), SS_GOLD_SAND, SS_SANDSTONE, SS_SANDSTONE_AMBER,
    SS_SANDSTONE_ROSE, SS_CAVE_ROCK, CAVE_WALL, CAVE_FLOOR, CAVE_ROOF, EV_CAVE_PLATE, PB_CAVE_ICE, PB_CAVE_ICE_FLOOR, EV_CAVE_SEAM, EV_CAVE_SEAM_V, EV_CAVE_SEAM_X, CAVE_LIGHT(false), PB_SPIRE_LEAVES, PB_FROST_SHRUB, PB_FROST_FLOWER(false), RF_BONSAI_LOG, RF_CYPRESS_LOG,
    // Powderfall's two SR2 tree species: the crimson spruce (icetree) and the magma palm with its crimson frond tips
    CRIMSON_SPRUCE_LOG, CRIMSON_SPRUCE_LEAVES, MAGMA_PALM_LOG, MAGMA_PALM_LEAVES, MAGMA_PALM_FROND_TIP,
    // Starlight's 2×2 big lily pad, one entry per quarter (north-west, north-east, south-west, south-east)
    LILY_PAD_BIG_NW(false), LILY_PAD_BIG_NE(false), LILY_PAD_BIG_SW(false), LILY_PAD_BIG_SE(false),
    // Powderfall's snow drifts: snow layers 4 and 6 high banked against a one-block step, so the stairs read as a slope
    SNOW_DRIFT(false), SNOW_DRIFT_HIGH(false),
    // Starlight's red vines on the giant wall (vanilla weeping vines: the hanging stem, and its tip at the bottom)
    SS_RED_VINE(false), SS_RED_VINE_TIP(false),
    // Starlight's golden north: dry coral clumps at the rocks' feet (SR2 2:20:00), the labyrinth's own coral blocks
    SS_CORAL(false), SS_CORAL_FAN(false), SS_ANEMONE(false),
    // the outdoor trees' round wood: which tree and which part of it is in Sculpt.tree
    TREE_WOOD,
    /** Daylight falling through a big crown: hidden light over the ground, and a weaker one nearer the trunk. */
    SHADE_LIGHT(false), SHADE_LIGHT_DIM(false);

    private final boolean solid;

    Mat() {
        this(true);
    }

    Mat(boolean solid) {
        this.solid = solid;
    }

    /** True for blocks that count as ground (things can stand on them). */
    public boolean solid() {
        return solid;
    }

    public boolean fluid() {
        return this == WATER || this == LAVA;
    }
}
