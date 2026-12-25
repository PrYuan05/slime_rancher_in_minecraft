package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Writes a window of a terrain kit field into a live level (used by {@code /mcslime terrainkit}).
 *
 * <p>The zone's sea level is put on the world's sea level, the window border blends into the ground
 * that was already there, and the area gets the zone's own biome (grass colour, sky, fog). Field
 * coordinates are world coordinates minus {@code (offX, offZ)}: with the same seed and offset, windows
 * built next to each other join up into one continuous landscape.
 */
public final class TerrainKitBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;

    private TerrainKitBuilder() {}

    /** Result summary for the command feedback. */
    public record Result(int changed, BlockPos standOn, int baseY, long millis) {}

    private static BlockState leaves(Block b) {
        BlockState st = b.defaultBlockState();
        return st.hasProperty(LeavesBlock.PERSISTENT) ? st.setValue(LeavesBlock.PERSISTENT, true) : st;
    }

    private static BlockState dyed(DyeColor c) {
        return Blocks.DYED_TERRACOTTA.pick(c).defaultBlockState();
    }

    /** Block state for every {@link Mat}; one shared, read-only map. */
    public static Map<Mat, BlockState> palette() {
        Map<Mat, BlockState> p = PALETTE;
        if (p == null) PALETTE = p = buildPalette();
        return p;
    }

    /**
     * The block state for sculpt cell (x, y, z): the palette entry, except that a Gordo geyser vent takes the ground
     * it is cut into (the cell below, else a side) so its sides and rim of stones match the rock around it.
     */
    public static BlockState stateAt(Sculpt s, Map<Mat, BlockState> pal, int x, int y, int z) {
        Mat m = s.get(x, y, z);
        BlockState st = pal.get(m);
        if (m == Mat.TREE_WOOD) return McSlimeBlocks.outdoorTree(s.tree(x, y, z));
        if (s.falls(x, y, z) && st.hasProperty(com.pryuan.mcslime.block.LeafFall.FALLS)) return st.setValue(com.pryuan.mcslime.block.LeafFall.FALLS, true);
        if (m != Mat.GORDO_GEYSER) return st;
        int[][] around = {{0, -1, 0}, {0, 0, -1}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}};
        for (int[] d : around) {
            if (y + d[1] < 0) continue;
            com.pryuan.mcslime.block.GeyserGround g = com.pryuan.mcslime.block.GeyserGround.of(pal.get(s.get(x + d[0], y + d[1], z + d[2])));
            if (g != null) return st.setValue(com.pryuan.mcslime.block.GeyserGround.PROPERTY, g);
        }
        return st;
    }

    private static volatile Map<Mat, BlockState> PALETTE;

    private static Map<Mat, BlockState> buildPalette() {
        Map<Mat, BlockState> m = new EnumMap<>(Mat.class);
        m.put(Mat.AIR, Blocks.AIR.defaultBlockState());
        m.put(Mat.WATER, Blocks.WATER.defaultBlockState());
        m.put(Mat.LAVA, Blocks.LAVA.defaultBlockState());

        m.put(Mat.GRASS, McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState());
        m.put(Mat.DIRT, Blocks.DIRT.defaultBlockState());
        m.put(Mat.BIOME_GRASS, Blocks.GRASS_BLOCK.defaultBlockState());
        m.put(Mat.SANDSTONE, Blocks.SANDSTONE.defaultBlockState());
        m.put(Mat.SMOOTH_STONE, Blocks.SMOOTH_STONE.defaultBlockState());
        m.put(Mat.STONE_BRICKS, Blocks.STONE_BRICKS.defaultBlockState());
        m.put(Mat.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        m.put(Mat.CRACKED_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS.defaultBlockState());
        m.put(Mat.AZALEA_LEAVES, Blocks.AZALEA_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        m.put(Mat.TEAL_GRASS, McSlimeBlocks.EMBER_TEAL_GRASS.get().defaultBlockState());
        m.put(Mat.TUFF, Blocks.TUFF.defaultBlockState());
        m.put(Mat.BASALT, Blocks.BASALT.defaultBlockState());
        m.put(Mat.JUNGLE_LOG, Blocks.JUNGLE_LOG.defaultBlockState());
        m.put(Mat.DARK_OAK_LOG, Blocks.DARK_OAK_LOG.defaultBlockState());
        m.put(Mat.DANDELION, Blocks.DANDELION.defaultBlockState());
        m.put(Mat.ORANGE_TULIP, Blocks.ORANGE_TULIP.defaultBlockState());
        m.put(Mat.WARPED_ROOTS, Blocks.WARPED_ROOTS.defaultBlockState());
        m.put(Mat.AURORA_BRIDGE, McSlimeBlocks.AURORA_BRIDGE.get().defaultBlockState());
        m.put(Mat.COARSE_DIRT, Blocks.COARSE_DIRT.defaultBlockState());
        m.put(Mat.SAND, Blocks.SAND.defaultBlockState());
        m.put(Mat.RED_SAND, Blocks.RED_SAND.defaultBlockState());
        m.put(Mat.CLAY, Blocks.CLAY.defaultBlockState());
        m.put(Mat.CALCITE, Blocks.CALCITE.defaultBlockState());
        m.put(Mat.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ.defaultBlockState());

        // SR2 fruit trees from the mod (thin trunks, fruiting leaves)
        m.put(Mat.CUBERRY_LOG, McSlimeBlocks.CUBERRY_LOG.get().defaultBlockState());
        m.put(Mat.CUBERRY_LEAVES, McSlimeBlocks.CUBERRY_LEAVES.get().defaultBlockState());
        m.put(Mat.POGO_LOG, McSlimeBlocks.POGOFRUIT_LOG.get().defaultBlockState());
        m.put(Mat.POGO_LEAVES, McSlimeBlocks.POGOFRUIT_LEAVES.get().defaultBlockState());
        m.put(Mat.PRICKLE_LOG, McSlimeBlocks.PRICKLE_PEAR_LOG.get().defaultBlockState());
        m.put(Mat.PRICKLE_LEAVES, McSlimeBlocks.PRICKLE_PEAR_LEAVES.get().defaultBlockState());
        m.put(Mat.MANGO_LOG, McSlimeBlocks.MINT_MANGO_LOG.get().defaultBlockState());
        m.put(Mat.MANGO_LEAVES, McSlimeBlocks.MINT_MANGO_LEAVES.get().defaultBlockState());
        m.put(Mat.POLARI_LOG, McSlimeBlocks.POLARICHERRY_LOG.get().defaultBlockState());
        m.put(Mat.POLARI_LEAVES, McSlimeBlocks.POLARICHERRY_LEAVES.get().defaultBlockState());

        // Rainbow Fields: lavender-blue rock with pale bands and deep blue-violet shade
        // route A: Rainbow Fields' soft grey-violet rock, soil, sandstone and sand are mod blocks (no vanilla on show)
        m.put(Mat.RF_ROCK, McSlimeBlocks.SR2_SOFT_ROCK.get().defaultBlockState());
        m.put(Mat.RF_ROCK_DEEP, McSlimeBlocks.SR2_SOFT_ROCK_DARK.get().defaultBlockState());
        m.put(Mat.RF_ROCK_BAND, McSlimeBlocks.SR2_SOFT_ROCK_LIGHT.get().defaultBlockState());
        m.put(Mat.RF_SOIL, McSlimeBlocks.SR2_SOIL.get().defaultBlockState());
        m.put(Mat.RF_SAND, McSlimeBlocks.SR2_SAND.get().defaultBlockState());
        m.put(Mat.RF_SANDSTONE, McSlimeBlocks.SR2_SANDSTONE.get().defaultBlockState());
        m.put(Mat.GORDO_GEYSER, McSlimeBlocks.GORDO_GEYSER.get().defaultBlockState());
        m.put(Mat.RF_TALL_GRASS_LOWER, McSlimeBlocks.RAINBOW_TALL_GRASS.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER));
        m.put(Mat.RF_TALL_GRASS_UPPER, McSlimeBlocks.RAINBOW_TALL_GRASS.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));

        // Ember Valley
        m.put(Mat.EMBER_GRASS, McSlimeBlocks.EMBER_GRASS.get().defaultBlockState());
        m.put(Mat.EV_TERRACOTTA, Blocks.TERRACOTTA.defaultBlockState());
        m.put(Mat.EV_ORANGE, dyed(DyeColor.ORANGE));
        m.put(Mat.EV_RED, dyed(DyeColor.RED));
        m.put(Mat.EV_YELLOW, dyed(DyeColor.YELLOW));
        m.put(Mat.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        m.put(Mat.EV_BOULDER, dyed(DyeColor.PURPLE));
        m.put(Mat.EV_BOULDER_DARK, dyed(DyeColor.BLUE));
        m.put(Mat.BLACKSTONE, Blocks.BLACKSTONE.defaultBlockState());
        m.put(Mat.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        m.put(Mat.MAGMA, Blocks.MAGMA_BLOCK.defaultBlockState());
        m.put(Mat.EMBER_CYPRESS_LEAVES, McSlimeBlocks.EMBER_CYPRESS_LEAVES.get().defaultBlockState());
        m.put(Mat.ACACIA_LOG, Blocks.ACACIA_LOG.defaultBlockState());
        m.put(Mat.RED_SHRUB, Blocks.NETHER_WART_BLOCK.defaultBlockState());

        // Starlight Strand
        m.put(Mat.SS_PINK_GRASS, McSlimeBlocks.STARLIGHT_PINK_GRASS.get().defaultBlockState());
        m.put(Mat.SS_BLUE_GRASS, McSlimeBlocks.STARLIGHT_BLUE_GRASS.get().defaultBlockState());
        m.put(Mat.SS_PINK_ROCK, dyed(DyeColor.PINK));
        m.put(Mat.SS_MAGENTA_ROCK, dyed(DyeColor.MAGENTA));
        m.put(Mat.SS_BLUE_ROCK, dyed(DyeColor.LIGHT_BLUE));
        m.put(Mat.SS_CYAN_ROCK, dyed(DyeColor.BLUE));
        m.put(Mat.SS_WHITE_ROCK, dyed(DyeColor.WHITE));
        m.put(Mat.SS_PINK_LEAVES, McSlimeBlocks.STARLIGHT_PINK_LEAVES.get().defaultBlockState());
        m.put(Mat.SS_BLUE_LEAVES, McSlimeBlocks.STARLIGHT_BLUE_LEAVES.get().defaultBlockState());
        m.put(Mat.CHERRY_LOG, Blocks.CHERRY_LOG.defaultBlockState());
        m.put(Mat.CHERRY_WOOD, Blocks.STRIPPED_CHERRY_WOOD.defaultBlockState());

        // Powderfall Bluffs
        m.put(Mat.SNOW_BLOCK, Blocks.SNOW_BLOCK.defaultBlockState());
        m.put(Mat.PACKED_ICE, Blocks.PACKED_ICE.defaultBlockState());
        m.put(Mat.BLUE_ICE, Blocks.BLUE_ICE.defaultBlockState());
        m.put(Mat.FROZEN_STONE, McSlimeBlocks.FROZEN_STONE.get().defaultBlockState());
        m.put(Mat.GLACIER_STONE, McSlimeBlocks.ICY_GLACIER_STONE.get().defaultBlockState());
        m.put(Mat.SPRUCE_LOG, Blocks.SPRUCE_LOG.defaultBlockState());
        m.put(Mat.FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        m.put(Mat.SHROOMLIGHT, Blocks.SHROOMLIGHT.defaultBlockState());
        m.put(Mat.MOONDEW, McSlimeBlocks.MOONDEW_FLOWER.get().defaultBlockState());

        // route A M2 (blueprint 1.2): no bare vanilla / dyed-terracotta ground on Ember Valley and Powderfall any more;
        // these override the entries above (later puts win). Starlight's own rocks wait for M3.
        BlockState sandstone = McSlimeBlocks.SR2_SANDSTONE.get().defaultBlockState();
        BlockState ash = McSlimeBlocks.EMBER_ASH_ROCK.get().defaultBlockState();
        BlockState soil = McSlimeBlocks.SR2_SOIL.get().defaultBlockState();
        BlockState ice = McSlimeBlocks.SR2_GLACIER_ICE.get().defaultBlockState();
        m.put(Mat.DIRT, soil);
        m.put(Mat.COARSE_DIRT, soil);
        m.put(Mat.SMOOTH_SANDSTONE, sandstone);
        m.put(Mat.CALCITE, sandstone);
        m.put(Mat.TUFF, McSlimeBlocks.SR2_SOFT_ROCK_DARK.get().defaultBlockState());
        m.put(Mat.EV_TERRACOTTA, McSlimeBlocks.EMBER_CLAY_RED.get().defaultBlockState());
        m.put(Mat.EV_ORANGE, McSlimeBlocks.EMBER_CLAY_ORANGE.get().defaultBlockState());
        m.put(Mat.EV_RED, McSlimeBlocks.EMBER_CLAY_RED.get().defaultBlockState());
        m.put(Mat.EV_YELLOW, McSlimeBlocks.EMBER_CLAY_YELLOW.get().defaultBlockState());
        m.put(Mat.EV_BOULDER, McSlimeBlocks.EMBER_BOULDER_ROCK.get().defaultBlockState());
        m.put(Mat.EV_BOULDER_DARK, McSlimeBlocks.EMBER_BOULDER_ROCK_DARK.get().defaultBlockState());
        m.put(Mat.BLACKSTONE, ash);
        m.put(Mat.POLISHED_BLACKSTONE, ash);
        m.put(Mat.BASALT, ash);
        m.put(Mat.RED_SHRUB, McSlimeBlocks.EMBER_RED_SHRUB.get().defaultBlockState());
        m.put(Mat.WARPED_ROOTS, McSlimeBlocks.EMBER_TEAL_TUFT.get().defaultBlockState());
        m.put(Mat.BIOME_GRASS, McSlimeBlocks.RUBY_GRASS_BLOCK.get().defaultBlockState());
        m.put(Mat.SNOW_BLOCK, McSlimeBlocks.SR2_SNOW.get().defaultBlockState());
        m.put(Mat.PACKED_ICE, ice);
        m.put(Mat.BLUE_ICE, ice);
        m.put(Mat.GLACIER_SNOW_CAP, McSlimeBlocks.GLACIER_SNOW_CAP.get().defaultBlockState());
        m.put(Mat.GLACIER_ICE_CORE, McSlimeBlocks.GLACIER_ICE_CORE.get().defaultBlockState());
        m.put(Mat.MONOLITH_ICE, McSlimeBlocks.CHISELED_MONOLITH_ICE.get().defaultBlockState());
        m.put(Mat.CRACKED_GROUND_ICE, McSlimeBlocks.CRACKED_GROUND_ICE.get().defaultBlockState());
        m.put(Mat.AURORA_CRACK, McSlimeBlocks.AURORA_CRACK.get().defaultBlockState());
        m.put(Mat.ICICLE_TIP, McSlimeBlocks.GLACIER_ICICLE_TIP.get().defaultBlockState());
        m.put(Mat.GLACIER_ICICLE, McSlimeBlocks.GLACIER_ICICLE.get().defaultBlockState());
        m.put(Mat.GLACIER_DEEP_ICE, McSlimeBlocks.GLACIER_DEEP_ICE.get().defaultBlockState());
        m.put(Mat.RF_CORAL, McSlimeBlocks.RF_CORAL_ROCK.get().defaultBlockState());
        m.put(Mat.RF_CORAL_LIGHT, McSlimeBlocks.RF_CORAL_ROCK_LIGHT.get().defaultBlockState());
        m.put(Mat.RF_CYPRESS_LEAVES, McSlimeBlocks.RF_CYPRESS_LEAVES.get().defaultBlockState());
        m.put(Mat.RF_GLOW_VINE, McSlimeBlocks.RF_GLOW_VINE.get().defaultBlockState());
        m.put(Mat.RF_BONSAI_LEAVES, McSlimeBlocks.RF_BONSAI_LEAVES.get().defaultBlockState());
        m.put(Mat.RF_GLOW_VINE_TOP, McSlimeBlocks.RF_GLOW_VINE.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.GlowVineBlock.TOP, true));

        // Ember Valley reshape: no vanilla blocks left on the island. These Mats are only used by the Ember kit, so
        // they are re-pointed at its own blocks here (later puts win).
        m.put(Mat.MAGMA, McSlimeBlocks.EV_MAGMA_CRACK.get().defaultBlockState());
        m.put(Mat.ACACIA_LOG, McSlimeBlocks.EV_AMBER_LOG.get().defaultBlockState());
        m.put(Mat.JUNGLE_LOG, McSlimeBlocks.EV_PALM_LOG.get().defaultBlockState());
        m.put(Mat.DARK_OAK_LOG, McSlimeBlocks.EV_CHARWOOD_LOG.get().defaultBlockState());
        m.put(Mat.SHROOMLIGHT, McSlimeBlocks.EV_AMBER_GLOW.get().defaultBlockState());
        m.put(Mat.ORANGE_TULIP, McSlimeBlocks.EV_OCHRE_POPPY.get().defaultBlockState());
        m.put(Mat.DRY_GRASS, McSlimeBlocks.EV_AMBER_TUFT.get().defaultBlockState());
        m.put(Mat.DEAD_BUSH, McSlimeBlocks.EV_AMBER_TUFT.get().defaultBlockState());
        m.put(Mat.EV_SUN_DAISY, McSlimeBlocks.EV_SUN_DAISY.get().defaultBlockState());
        m.put(Mat.EV_TEAL_BELL, McSlimeBlocks.EV_TEAL_BELL.get().defaultBlockState());
        m.put(Mat.EV_PALM_LEAVES, McSlimeBlocks.EV_PALM_LEAVES.get().defaultBlockState());

        // Starlight Strand reshape: no vanilla blocks left on the strand. These Mats are only used by the Starlight
        // kit (the dyed-terracotta rocks, sands, cherry wood), so they are re-pointed at its own blocks here.
        m.put(Mat.SS_PINK_ROCK, McSlimeBlocks.SS_PINK_ROCK.get().defaultBlockState());
        m.put(Mat.SS_MAGENTA_ROCK, McSlimeBlocks.SS_MAGENTA_ROCK.get().defaultBlockState());
        m.put(Mat.SS_BLUE_ROCK, McSlimeBlocks.SS_BLUE_ROCK.get().defaultBlockState());
        m.put(Mat.SS_CYAN_ROCK, McSlimeBlocks.SS_CYAN_ROCK.get().defaultBlockState());
        m.put(Mat.SS_WHITE_ROCK, McSlimeBlocks.SS_WHITE_ROCK.get().defaultBlockState());
        m.put(Mat.SAND, McSlimeBlocks.SR2_SAND.get().defaultBlockState());
        m.put(Mat.RED_SAND, McSlimeBlocks.SS_PINK_SAND.get().defaultBlockState());
        m.put(Mat.CLAY, McSlimeBlocks.SS_BLUE_SAND.get().defaultBlockState());
        m.put(Mat.CHERRY_LOG, McSlimeBlocks.SS_PUFFBALL_LOG.get().defaultBlockState());
        m.put(Mat.CHERRY_WOOD, McSlimeBlocks.SS_MANGROVE_WOOD.get().defaultBlockState());
        m.put(Mat.SS_STAR_GLOW, McSlimeBlocks.SS_STAR_GLOW.get().defaultBlockState());
        m.put(Mat.SS_SPIRAL_SHROOM, McSlimeBlocks.SS_SPIRAL_SHROOM.get().defaultBlockState());
        m.put(Mat.SS_RUIN, McSlimeBlocks.SS_RUIN_STONE.get().defaultBlockState());
        m.put(Mat.SS_RUIN_PALE, McSlimeBlocks.SS_RUIN_STONE_PALE.get().defaultBlockState());
        m.put(Mat.SS_RUIN_ROSE, McSlimeBlocks.SS_RUIN_STONE_ROSE.get().defaultBlockState());
        m.put(Mat.SS_RUIN_SEAM, McSlimeBlocks.SS_RUIN_SEAM.get().defaultBlockState());
        m.put(Mat.SS_RUIN_CARVING, McSlimeBlocks.SS_RUIN_CARVING.get().defaultBlockState());
        m.put(Mat.SS_PINK_TUFT, McSlimeBlocks.SS_PINK_TUFT.get().defaultBlockState());
        m.put(Mat.SS_BLUE_TUFT, McSlimeBlocks.SS_BLUE_TUFT.get().defaultBlockState());
        m.put(Mat.SS_DUNE_TUFT, McSlimeBlocks.SS_DUNE_TUFT.get().defaultBlockState());
        m.put(Mat.SS_GOLD_SAND, McSlimeBlocks.SS_GOLDEN_SAND.get().defaultBlockState());
        m.put(Mat.SS_SANDSTONE, McSlimeBlocks.SS_SANDSTONE.get().defaultBlockState());
        m.put(Mat.SS_SANDSTONE_AMBER, McSlimeBlocks.SS_SANDSTONE_AMBER.get().defaultBlockState());
        m.put(Mat.SS_SANDSTONE_ROSE, McSlimeBlocks.SS_SANDSTONE_ROSE.get().defaultBlockState());
        m.put(Mat.SS_CAVE_ROCK, McSlimeBlocks.SS_CAVE_ROCK.get().defaultBlockState());
        m.put(Mat.CAVE_WALL, McSlimeBlocks.SR2_CAVE_WALL.get().defaultBlockState());
        m.put(Mat.CAVE_FLOOR, McSlimeBlocks.SR2_CAVE_FLOOR.get().defaultBlockState());
        m.put(Mat.CAVE_ROOF, McSlimeBlocks.SR2_CAVE_ROOF.get().defaultBlockState());
        m.put(Mat.EV_CAVE_PLATE, McSlimeBlocks.EV_CAVE_PLATE_ROCK.get().defaultBlockState());
        m.put(Mat.PB_CAVE_ICE, McSlimeBlocks.PB_CAVE_ICE_ROCK.get().defaultBlockState());
        m.put(Mat.PB_CAVE_ICE_FLOOR, McSlimeBlocks.PB_CAVE_ICE_FLOOR.get().defaultBlockState());
        m.put(Mat.EV_CAVE_SEAM, McSlimeBlocks.EV_CAVE_LAVA_SEAM.get().defaultBlockState());
        m.put(Mat.EV_CAVE_SEAM_V, McSlimeBlocks.EV_CAVE_LAVA_SEAM_VERTICAL.get().defaultBlockState());
        m.put(Mat.EV_CAVE_SEAM_X, McSlimeBlocks.EV_CAVE_LAVA_SEAM_CROSS.get().defaultBlockState());
        m.put(Mat.CAVE_LIGHT, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15));   // hidden cave light: up to 5 over the floor, so the floor gets about 8-10
        m.put(Mat.SHADE_LIGHT, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 14));
        m.put(Mat.SHADE_LIGHT_DIM, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 12));
        m.put(Mat.PB_SPIRE_LEAVES, McSlimeBlocks.PB_SPIRE_LEAVES.get().defaultBlockState());
        m.put(Mat.PB_FROST_SHRUB, McSlimeBlocks.PB_FROST_SHRUB.get().defaultBlockState());
        m.put(Mat.PB_FROST_FLOWER, McSlimeBlocks.PB_FROST_FLOWER.get().defaultBlockState());
        m.put(Mat.TREE_WOOD, McSlimeBlocks.RF_BONSAI_LOG.get().defaultBlockState());   // stateAt knows which tree
        m.put(Mat.RF_BONSAI_LOG, McSlimeBlocks.RF_BONSAI_LOG.get().defaultBlockState());
        m.put(Mat.RF_CYPRESS_LOG, McSlimeBlocks.RF_CYPRESS_LOG.get().defaultBlockState());

        // Grey Labyrinth
        m.put(Mat.GL_STONE, Blocks.CALCITE.defaultBlockState());
        m.put(Mat.GL_TRIM, Blocks.POLISHED_DIORITE.defaultBlockState());
        m.put(Mat.GL_ACCENT, Blocks.PURPUR_BLOCK.defaultBlockState());
        m.put(Mat.GL_GOLD, Blocks.GOLD_BLOCK.defaultBlockState());
        m.put(Mat.LAB_DARK_BRICK, McSlimeBlocks.LABYRINTH_DARK_BRICK.get().defaultBlockState());
        m.put(Mat.LAB_STONE_BRICK, McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState());
        m.put(Mat.LAB_PALE_BRICK, McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState());
        m.put(Mat.LAB_GILDED_BRICK, McSlimeBlocks.GILDED_LABYRINTH_BRICK.get().defaultBlockState());
        m.put(Mat.CLOUD_WHITE, Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState());
        m.put(Mat.CLOUD_PINK, Blocks.WOOL.pick(DyeColor.PINK).defaultBlockState());
        m.put(Mat.FLOWERING_AZALEA_LEAVES, leaves(Blocks.FLOWERING_AZALEA_LEAVES));

        // plants and covers
        m.put(Mat.SHORT_GRASS, McSlimeBlocks.RAINBOW_SHORT_GRASS.get().defaultBlockState());
        m.put(Mat.BIOME_SHORT_GRASS, Blocks.SHORT_GRASS.defaultBlockState());
        m.put(Mat.CORNFLOWER, Blocks.CORNFLOWER.defaultBlockState());
        m.put(Mat.ALLIUM, Blocks.ALLIUM.defaultBlockState());
        m.put(Mat.PINK_TULIP, Blocks.PINK_TULIP.defaultBlockState());
        m.put(Mat.BLUE_ORCHID, Blocks.BLUE_ORCHID.defaultBlockState());
        m.put(Mat.OXEYE_DAISY, Blocks.OXEYE_DAISY.defaultBlockState());
        m.put(Mat.LILY_PAD, McSlimeBlocks.GIANT_LILYPAD.get().defaultBlockState());
        Mat[] bigPad = {Mat.LILY_PAD_BIG_NW, Mat.LILY_PAD_BIG_NE, Mat.LILY_PAD_BIG_SW, Mat.LILY_PAD_BIG_SE};
        for (int c = 0; c < 4; c++) {
            m.put(bigPad[c], McSlimeBlocks.GIANT_LILYPAD_BIG.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.GiantLilypadBigBlock.CORNER, c));
        }
        m.put(Mat.SNOW_LAYER, Blocks.SNOW.defaultBlockState());
        m.put(Mat.SNOW_DRIFT, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 4));
        m.put(Mat.SNOW_DRIFT_HIGH, Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, 6));
        m.put(Mat.SS_RED_VINE, Blocks.WEEPING_VINES_PLANT.defaultBlockState());
        m.put(Mat.SS_RED_VINE_TIP, Blocks.WEEPING_VINES.defaultBlockState());
        m.put(Mat.SS_CORAL, McSlimeBlocks.LABYRINTH_CORAL.get().defaultBlockState());
        m.put(Mat.SS_CORAL_FAN, McSlimeBlocks.LABYRINTH_CORAL_FAN.get().defaultBlockState());
        m.put(Mat.SS_ANEMONE, McSlimeBlocks.LABYRINTH_ANEMONE.get().defaultBlockState());
        m.put(Mat.ASH_LAYER, McSlimeBlocks.ASH_LAYER.get().defaultBlockState());
        m.put(Mat.EMBER_SPIKE, McSlimeBlocks.EMBER_SPIKE_FLOWER.get().defaultBlockState());
        m.put(Mat.STAR_BLOOM, McSlimeBlocks.STAR_BLOOM_FLOWER.get().defaultBlockState());
        m.put(Mat.GLOW_SHROOM_PINK, McSlimeBlocks.STARLIGHT_GLOW_SHROOM_PINK.get().defaultBlockState());
        m.put(Mat.GLOW_SHROOM_BLUE, McSlimeBlocks.STARLIGHT_GLOW_SHROOM_BLUE.get().defaultBlockState());
        m.put(Mat.AURORA_FLOWER, McSlimeBlocks.AURORA_FLOWER.get().defaultBlockState());
        m.put(Mat.REDWOOD_LOG, McSlimeBlocks.REDWOOD_LOG.get().defaultBlockState());
        m.put(Mat.REDWOOD_LEAVES, McSlimeBlocks.REDWOOD_LEAVES.get().defaultBlockState());
        m.put(Mat.AURORA_PINE_LOG, McSlimeBlocks.AURORA_PINE_LOG.get().defaultBlockState());
        m.put(Mat.AURORA_PINE_LEAVES, McSlimeBlocks.AURORA_PINE_LEAVES.get().defaultBlockState());
        m.put(Mat.CRIMSON_SPRUCE_LOG, McSlimeBlocks.CRIMSON_SPRUCE_LOG.get().defaultBlockState());
        m.put(Mat.CRIMSON_SPRUCE_LEAVES, McSlimeBlocks.CRIMSON_SPRUCE_LEAVES.get().defaultBlockState());
        m.put(Mat.MAGMA_PALM_LOG, McSlimeBlocks.MAGMA_PALM_LOG.get().defaultBlockState());
        m.put(Mat.MAGMA_PALM_LEAVES, McSlimeBlocks.MAGMA_PALM_LEAVES.get().defaultBlockState());
        m.put(Mat.MAGMA_PALM_FROND_TIP, McSlimeBlocks.MAGMA_PALM_FROND_TIP.get().defaultBlockState());
        for (Mat mat : Mat.values()) {
            if (!m.containsKey(mat)) throw new IllegalStateException("terrain palette has no block for " + mat);
        }
        return m;
    }

    static ResourceKey<Biome> biomeOf(TerrainKits.Zone zone) {
        return switch (zone) {
            case RAINBOW_FIELDS -> RainbowIslandBiomes.RAINBOW_FIELDS;
            case EMBER_VALLEY -> RainbowIslandBiomes.EMBER_VALLEY_BASIN;
            case STARLIGHT_STRAND -> RainbowIslandBiomes.STARLIGHT_STRAND_PINK;
            case POWDERFALL_BLUFFS -> RainbowIslandBiomes.POWDERFALL_BLUFFS;
            case GREY_LABYRINTH -> RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY;
        };
    }

    /**
     * Builds the window of radius {@code radius} around world column (cx, cz).
     *
     * @param offX field-to-world offset: world x = field x + offX (0 keeps field and world aligned)
     */
    public static Result build(ServerLevel level, TerrainKits.Zone zone, long seed, int cx, int cz, int radius,
                               int offX, int offZ) {
        long t0 = System.currentTimeMillis();
        int baseY = level.getSeaLevel() - 1 - TerrainKits.BASE;
        baseY = Math.max(level.getMinY(), Math.min(baseY, level.getMaxY() - TerrainKits.HEIGHT));
        final int by = baseY;
        int x0 = cx - radius - offX, x1 = cx + radius - offX, z0 = cz - radius - offZ, z1 = cz + radius - offZ;
        int border = Math.max(8, Math.min(28, radius / 4));

        // ground that is already there, so the window edge can meet it
        int w = x1 - x0 + 1;
        int[] existing = new int[w * w];
        int[] water = new int[w * w];
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                existing[(x - x0) * w + (z - z0)] = heightAt(level, Heightmap.Types.OCEAN_FLOOR, x + offX, z + offZ);
                water[(x - x0) * w + (z - z0)] = waterSurface(level, x + offX, z + offZ);
            }
        }
        Sculpt.Feather feather = new Sculpt.Feather() {
            @Override
            public double weight(int x, int z) {
                int d = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                return TerrainKits.smoothstep(0, border, d);
            }

            @Override
            public double worldHeight(int x, int z) {
                int wy = (x >= x0 && x <= x1 && z >= z0 && z <= z1) ? existing[(x - x0) * w + (z - z0)]
                        : heightAt(level, Heightmap.Types.OCEAN_FLOOR, x + offX, z + offZ);
                return wy - by + 0.5;
            }

            @Override
            public double worldWater(int x, int z) {
                int wy = (x >= x0 && x <= x1 && z >= z0 && z <= z1) ? water[(x - x0) * w + (z - z0)]
                        : waterSurface(level, x + offX, z + offZ);
                return wy == Integer.MIN_VALUE ? -1 : wy - by;
            }
        };

        Sculpt s = zone.generate(seed, x0, z0, x1, z1, feather);
        Map<Mat, BlockState> pal = palette();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int changed = 0;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = 0; y < s.height; y++) {
                    BlockState want = stateAt(s, pal, x, y, z);
                    p.set(x + offX, baseY + y, z + offZ);
                    if (want.getBlock() instanceof com.pryuan.mcslime.block.GiantLilypadBigBlock) {
                        want = com.pryuan.mcslime.block.GiantLilypadBigBlock.orient(want, p);
                    }
                    if (level.getBlockState(p) == want) continue;
                    level.setBlock(p, want, FLAGS);
                    changed++;
                }
            }
        }
        fillBiome(level, biomeOf(zone), cx - radius + border / 2, cz - radius + border / 2,
                cx + radius - border / 2, cz + radius - border / 2, baseY, baseY + s.height);

        int top = s.top(cx - offX, cz - offZ);
        BlockPos stand = new BlockPos(cx, baseY + Math.max(top, TerrainKits.BASE) + 1, cz);
        return new Result(changed, stand, baseY, System.currentTimeMillis() - t0);
    }

    /**
     * World y of the top block of a heightmap. Loads (and if needed generates) the chunk first:
     * {@code Level#getHeight} answers the world's minimum y for unloaded chunks, which would drag the
     * blended border down to the bottom of the box.
     */
    private static int heightAt(ServerLevel level, Heightmap.Types type, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        return level.getHeight(type, x, z) - 1;
    }

    /** World y of the top water block in a column, or {@link Integer#MIN_VALUE} when the column is dry. */
    private static int waterSurface(ServerLevel level, int x, int z) {
        int top = heightAt(level, Heightmap.Types.MOTION_BLOCKING, x, z);
        int floor = heightAt(level, Heightmap.Types.OCEAN_FLOOR, x, z);
        if (top <= floor) return Integer.MIN_VALUE;
        return level.getFluidState(new BlockPos(x, top, z)).isEmpty() ? Integer.MIN_VALUE : top;
    }

    /** Like /fillbiome but without its volume limit: sets the biome in a box and resends the chunks. */
    static void fillBiome(ServerLevel level, ResourceKey<Biome> key, int ax, int az, int bx, int bz, int ay, int byTop) {
        var lookup = level.registryAccess().lookupOrThrow(Registries.BIOME).get(key);
        if (lookup.isEmpty()) return;
        Holder<Biome> biome = lookup.get();
        List<ChunkAccess> chunks = new ArrayList<>();
        for (int chx = ax >> 4; chx <= bx >> 4; chx++) {
            for (int chz = az >> 4; chz <= bz >> 4; chz++) {
                ChunkAccess chunk = level.getChunk(chx, chz, ChunkStatus.FULL, true);
                if (chunk == null) continue;
                chunk.fillBiomesFromNoise((qx, qy, qz) -> {
                    int x = QuartPos.toBlock(qx), y = QuartPos.toBlock(qy), z = QuartPos.toBlock(qz);
                    boolean in = x >= ax && x <= bx && z >= az && z <= bz && y >= ay && y <= byTop;
                    return in ? biome : chunk.getNoiseBiome(qx, qy, qz);
                });
                chunk.markUnsaved();
                chunks.add(chunk);
            }
        }
        level.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
    }
}
