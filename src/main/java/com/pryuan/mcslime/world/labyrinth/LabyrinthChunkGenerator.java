package com.pryuan.mcslime.world.labyrinth;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.block.ArchStoneBlock;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity;
import com.pryuan.mcslime.block.TreasurePodBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FlowerBedBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * {@link ChunkGenerator} for the {@code mcslime:grey_labyrinth} dimension. All geometry comes from the pure
 * {@link LabyrinthLayout}; this class maps its palette to block states, keeps the worldgen heightmaps primed,
 * and places the configured mechanism blocks (beam devices, doors, Harmonizers, pods) during decoration.
 */
public final class LabyrinthChunkGenerator extends ChunkGenerator {
    public static final MapCodec<LabyrinthChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
    ).apply(inst, LabyrinthChunkGenerator::new));

    private static final int MIN_Y = 0;
    private static final int GEN_DEPTH = LabyrinthLayout.HEIGHT;
    private static final int CLOUD_SEA_Y = LabyrinthLayout.CLOUD_Y;

    private static volatile Map<Mat, BlockState> palette;

    public LabyrinthChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public int getGenDepth() { return GEN_DEPTH; }

    @Override
    public int getSeaLevel() { return CLOUD_SEA_Y; }

    @Override
    public int getMinY() { return MIN_Y; }

    /** Walking floor block height of the zone owning chunk (cx, cz), or -1 for open Impossible Sky. */
    public static int deckYForChunk(int cx, int cz) {
        return LabyrinthLayout.zoneFloorY(cx, cz);
    }

    // ------------------------------------------------------------------ palette

    public static BlockState state(Mat m) {
        Map<Mat, BlockState> p = palette;
        if (p == null) {
            synchronized (LabyrinthChunkGenerator.class) {
                if (palette == null) palette = buildPalette();
                p = palette;
            }
        }
        return p.get(m);
    }

    private static BlockState persistent(Block leaves) {
        return leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    private static Map<Mat, BlockState> buildPalette() {
        Map<Mat, BlockState> m = new EnumMap<>(Mat.class);
        m.put(Mat.AIR, Blocks.AIR.defaultBlockState());
        m.put(Mat.BRICK, McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState());
        m.put(Mat.DARK, McSlimeBlocks.LABYRINTH_DARK_BRICK.get().defaultBlockState());
        m.put(Mat.PALE, McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState());
        m.put(Mat.GILDED, McSlimeBlocks.GILDED_LABYRINTH_BRICK.get().defaultBlockState());
        m.put(Mat.CRACK, McSlimeBlocks.LABYRINTH_VOID_CRACK.get().defaultBlockState());
        m.put(Mat.BRONZE, McSlimeBlocks.LABYRINTH_BRONZE.get().defaultBlockState());
        m.put(Mat.STEEL, McSlimeBlocks.LABYRINTH_STEEL.get().defaultBlockState());
        m.put(Mat.CLOUD, McSlimeBlocks.LABYRINTH_CLOUD.get().defaultBlockState());
        m.put(Mat.GLASS, Blocks.GLASS.defaultBlockState());
        m.put(Mat.GLASS_YELLOW, Blocks.STAINED_GLASS.yellow().defaultBlockState());
        m.put(Mat.GLASS_BLUE, Blocks.STAINED_GLASS.blue().defaultBlockState());
        m.put(Mat.GLASS_RED, Blocks.STAINED_GLASS.red().defaultBlockState());
        m.put(Mat.GLASS_PURPLE, Blocks.STAINED_GLASS.purple().defaultBlockState());
        m.put(Mat.GLASS_LIME, Blocks.STAINED_GLASS.lime().defaultBlockState());
        m.put(Mat.LIGHT, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        m.put(Mat.LIGHT_WARM, Blocks.OCHRE_FROGLIGHT.defaultBlockState());
        m.put(Mat.LIGHT_GREEN, Blocks.VERDANT_FROGLIGHT.defaultBlockState());
        m.put(Mat.WATER, Blocks.WATER.defaultBlockState());
        m.put(Mat.FALL_WATER, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        m.put(Mat.LAVA, Blocks.LAVA.defaultBlockState());
        m.put(Mat.FALL_LAVA, Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        m.put(Mat.MOSS, Blocks.MOSS_BLOCK.defaultBlockState());
        m.put(Mat.MOSS_CARPET, Blocks.MOSS_CARPET.defaultBlockState());
        m.put(Mat.RAINBOW_GRASS, McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState());
        m.put(Mat.SHORT_GRASS, Blocks.SHORT_GRASS.defaultBlockState());
        m.put(Mat.FERN, Blocks.FERN.defaultBlockState());
        m.put(Mat.LEAVES, persistent(Blocks.AZALEA_LEAVES));
        m.put(Mat.FLOWER_LEAVES, persistent(Blocks.FLOWERING_AZALEA_LEAVES));
        m.put(Mat.CHERRY, persistent(Blocks.CHERRY_LEAVES));
        m.put(Mat.PETALS, Blocks.PINK_PETALS.defaultBlockState().setValue(FlowerBedBlock.AMOUNT, 4));
        m.put(Mat.AMETHYST, Blocks.AMETHYST_BLOCK.defaultBlockState());
        m.put(Mat.AMETHYST_CLUSTER, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
        m.put(Mat.EMBER_ROCK, McSlimeBlocks.EMBER_BOULDER_ROCK.get().defaultBlockState());
        m.put(Mat.EMBER_DARK, McSlimeBlocks.EMBER_BOULDER_ROCK_DARK.get().defaultBlockState());
        m.put(Mat.BASALT, Blocks.SMOOTH_BASALT.defaultBlockState());
        m.put(Mat.LOG, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        m.put(Mat.CHAIN, Blocks.IRON_CHAIN.defaultBlockState());
        m.put(Mat.LANTERN, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        m.put(Mat.LANTERN_HANG, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        m.put(Mat.BARS_X, Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true));
        m.put(Mat.BARS_Z, Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true));
        Direction[] dirs = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int pale = 0; pale < 2; pale++) {
            Block stairs = pale == 0 ? McSlimeBlocks.LABYRINTH_STONE_BRICK_STAIRS.get() : McSlimeBlocks.LABYRINTH_PALE_BRICK_STAIRS.get();
            for (int top = 0; top < 2; top++) {
                for (int d = 0; d < 4; d++) {
                    Mat mat = LabyrinthLayout.stair(pale == 1, LabyrinthLayout.Dir.values()[d], top == 1);
                    m.put(mat, stairs.defaultBlockState().setValue(StairBlock.FACING, dirs[d])
                            .setValue(StairBlock.HALF, top == 1 ? Half.TOP : Half.BOTTOM));
                }
            }
        }
        BlockState slab = McSlimeBlocks.LABYRINTH_STONE_BRICK_SLAB.get().defaultBlockState();
        BlockState pslab = McSlimeBlocks.LABYRINTH_PALE_BRICK_SLAB.get().defaultBlockState();
        m.put(Mat.SLAB, slab.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        m.put(Mat.SLAB_TOP, slab.setValue(SlabBlock.TYPE, SlabType.TOP));
        m.put(Mat.PSLAB, pslab.setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        m.put(Mat.PSLAB_TOP, pslab.setValue(SlabBlock.TYPE, SlabType.TOP));
        // L1 zone palettes: vanilla stand-ins until L3's labyrinth bricks
        m.put(Mat.NETHER_BRICK, Blocks.NETHER_BRICKS.defaultBlockState());
        m.put(Mat.MAGMA, Blocks.MAGMA_BLOCK.defaultBlockState());
        m.put(Mat.PURPUR, Blocks.PURPUR_BLOCK.defaultBlockState());
        m.put(Mat.CALCITE, Blocks.CALCITE.defaultBlockState());
        m.put(Mat.QUARTZ, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        m.put(Mat.MOSSY_BRICK, Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        m.put(Mat.PRISMARINE, Blocks.PRISMARINE_BRICKS.defaultBlockState());
        m.put(Mat.DARK_PRISMARINE, Blocks.DARK_PRISMARINE.defaultBlockState());
        m.put(Mat.SEA_LANTERN, Blocks.SEA_LANTERN.defaultBlockState());
        // L6: set gold spilt from the Sky's Shadow doors, and its brighter streaks (round 4: raw gold's blotches read
        // as set liquid; the honeycomb's grid read as a checkerboard)
        m.put(Mat.GOLD_FLOW, Blocks.DYED_TERRACOTTA.orange().defaultBlockState());
        m.put(Mat.GOLD_GLOW, Blocks.RAW_GOLD_BLOCK.defaultBlockState());
        // L6 round 5: the material session's sky stone (#98): pale copper bands, pink-cream ashlar, smooth trim, the
        // fine-coursed plinth, the cornice moulding with a smooth slab over it, pilasters, voussoirs and keystones
        m.put(Mat.COPPER, McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND.get().defaultBlockState());
        m.put(Mat.ASHLAR, McSlimeBlocks.LABYRINTH_SKY_ASHLAR.get().defaultBlockState());
        m.put(Mat.ASHLAR_TRIM, McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState());
        m.put(Mat.SKY_SMOOTH, McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState());
        m.put(Mat.SKY_COURSING, McSlimeBlocks.LABYRINTH_SKY_COURSING.get().defaultBlockState());
        m.put(Mat.SKY_CORNICE, McSlimeBlocks.LABYRINTH_SKY_CORNICE.get().defaultBlockState());
        m.put(Mat.SKY_SLAB_TOP, McSlimeBlocks.LABYRINTH_SKY_SMOOTH_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        m.put(Mat.SKY_PILASTER, McSlimeBlocks.LABYRINTH_SKY_PILASTER.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        BlockState vous = McSlimeBlocks.LABYRINTH_SKY_VOUSSOIR.get().defaultBlockState();
        m.put(Mat.VOUSSOIR_Y, vous.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
        m.put(Mat.VOUSSOIR_X, vous.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        m.put(Mat.VOUSSOIR_Z, vous.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
        m.put(Mat.KEYSTONE, McSlimeBlocks.LABYRINTH_SKY_KEYSTONE.get().defaultBlockState());
        // round 7: the Sky paths' low walls in the cool grey labyrinth stone, capped with its slab
        m.put(Mat.PATH_STONE, McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState());
        m.put(Mat.PATH_CAP, McSlimeBlocks.LABYRINTH_STONE_BRICK_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        // round 8: the paths' boulders, stone and mossy cobble rounded off with mossy-cobble slabs and stairs
        m.put(Mat.BOULDER_STONE, Blocks.COBBLESTONE.defaultBlockState());   // smooth stone read as a cube up close
        m.put(Mat.BOULDER_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        BlockState bstair = Blocks.MOSSY_COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.HALF, Half.BOTTOM);
        m.put(Mat.BOULDER_STAIR_N, bstair.setValue(StairBlock.FACING, Direction.NORTH));
        m.put(Mat.BOULDER_STAIR_E, bstair.setValue(StairBlock.FACING, Direction.EAST));
        m.put(Mat.BOULDER_STAIR_S, bstair.setValue(StairBlock.FACING, Direction.SOUTH));
        m.put(Mat.BOULDER_STAIR_W, bstair.setValue(StairBlock.FACING, Direction.WEST));
        // round 9: the Sky's grey-blue paving (placeholder until the 材質 session's paving block lands) and its teal tufts
        Block pave = opt("labyrinth_sky_paving", Blocks.POLISHED_ANDESITE), paveStairs = opt("labyrinth_sky_paving_stairs", Blocks.ANDESITE_STAIRS);
        m.put(Mat.PAVE, pave.defaultBlockState());
        m.put(Mat.PAVE_ALT, pave.defaultBlockState());
        for (int d = 0; d < 4; d++)
            m.put(LabyrinthLayout.paveStair(LabyrinthLayout.Dir.values()[d]), paveStairs.defaultBlockState()
                    .setValue(StairBlock.FACING, new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}[d]).setValue(StairBlock.HALF, Half.BOTTOM));
        m.put(Mat.TEAL_SPROUT, Blocks.NETHER_SPROUTS.defaultBlockState());
        m.put(Mat.TEAL_ROOTS, Blocks.WARPED_ROOTS.defaultBlockState());
        // round 6: the curved arch stones, by part and facing
        BlockState arch = McSlimeBlocks.LABYRINTH_SKY_ARCH.get().defaultBlockState();
        Direction[] faces = {Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.NORTH};
        Mat[][] arches = {{Mat.ARCH_R1_E, Mat.ARCH_R1_W, Mat.ARCH_R1_S, Mat.ARCH_R1_N},
                {Mat.ARCH_R2S_E, Mat.ARCH_R2S_W, Mat.ARCH_R2S_S, Mat.ARCH_R2S_N},
                {Mat.ARCH_R2T_E, Mat.ARCH_R2T_W, Mat.ARCH_R2T_S, Mat.ARCH_R2T_N}};
        ArchStoneBlock.Part[] parts = {ArchStoneBlock.Part.R1, ArchStoneBlock.Part.R2_SIDE, ArchStoneBlock.Part.R2_TOP};
        for (int pi = 0; pi < 3; pi++) for (int fi = 0; fi < 4; fi++)
            m.put(arches[pi][fi], arch.setValue(ArchStoneBlock.FACING, faces[fi]).setValue(ArchStoneBlock.PART, parts[pi]));
        // the open half-pipe, by part and the way to its centre line
        BlockState trough = McSlimeBlocks.LABYRINTH_PIPE_TROUGH.get().defaultBlockState();
        com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.Part[] troughParts = com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.Part.values();
        for (int pi = 0; pi < troughParts.length; pi++) for (LabyrinthLayout.Dir d : LabyrinthLayout.Dir.values())
            m.put(LabyrinthLayout.trough(pi, d), trough.setValue(com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.FACING, dir(d))
                    .setValue(com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.PART, troughParts[pi]));
        // the same 2-wide pieces upside down: the great pipes' upper halves
        for (int pi = 0; pi < 3; pi++) for (LabyrinthLayout.Dir d : LabyrinthLayout.Dir.values())
            m.put(LabyrinthLayout.troughUp(pi, d), trough.setValue(com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.FACING, dir(d))
                    .setValue(com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.PART, troughParts[pi])
                    .setValue(com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.UPPER, true));
        m.put(Mat.COPPER_ROOF, Blocks.CUT_COPPER.waxed().weathered().defaultBlockState());
        m.put(Mat.GLASS_SKY, Blocks.STAINED_GLASS.lightBlue().defaultBlockState());
        // the cloud sea's pillars (round 6: blue-grey slate, clay and some packed-ice shafts, so they read blue
        // even in shade; lighter caps and bands)
        // the cloud sea's pillars in one stone (user: 石柱分兩色太奇怪): shaft, bands and capital all the Sky's
        // grey-blue brick (#100), the capital and the bands told apart by their shape, not by a second colour
        BlockState pillarStone = McSlimeBlocks.LABYRINTH_CREAM_BRICK.get().defaultBlockState();
        m.put(Mat.SLATE_PILLAR, pillarStone);
        m.put(Mat.SLATE_TEAL, pillarStone);
        m.put(Mat.SLATE_CAP, pillarStone);
        m.put(Mat.MOSSY_COBBLE, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        m.put(Mat.GOLD_PALE, Blocks.DYED_TERRACOTTA.yellow().defaultBlockState());
        // L1 vegetation: vanilla and existing mod plants until L3's labyrinth plants land (swap here and in ZonePalette.Flora)
        m.put(Mat.VINE_N, Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.NORTH, true));
        m.put(Mat.VINE_E, Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.EAST, true));
        m.put(Mat.VINE_S, Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.SOUTH, true));
        m.put(Mat.VINE_W, Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.WEST, true));
        m.put(Mat.FLAME_GRASS, McSlimeBlocks.EMBER_SPIKE_FLOWER.get().defaultBlockState());
        m.put(Mat.BLACK_CRYSTAL, Blocks.TINTED_GLASS.defaultBlockState());
        // L3 Waterworks coral, waterlogged where they stand in the pools
        m.put(Mat.CORAL_PINK, wet(McSlimeBlocks.LABYRINTH_CORAL.get()));
        m.put(Mat.CORAL_FAN_PINK, wet(McSlimeBlocks.LABYRINTH_CORAL_FAN.get()));
        m.put(Mat.ANEMONE, wet(McSlimeBlocks.LABYRINTH_ANEMONE.get()));
        for (int c = 0; c < 9; c++) m.put(Mat.valueOf("GLILY_" + c), McSlimeBlocks.GIANT_LILY_PAD.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.GiantLilyPadBlock.PART, c));
        m.put(Mat.WISTERIA, McSlimeBlocks.DREAM_WISTERIA.get().defaultBlockState());
        m.put(Mat.WISTERIA_TOP, McSlimeBlocks.DREAM_WISTERIA.get().defaultBlockState().setValue(com.pryuan.mcslime.block.GlowVineBlock.TOP, true));
        m.put(Mat.POTTED_LAVA, McSlimeBlocks.POTTED_LAVA_PLANT.get().defaultBlockState());
        m.put(Mat.DISPLAY, McSlimeBlocks.TERRARIUM_DISPLAY.get().defaultBlockState());
        m.put(Mat.SOIL, McSlimeBlocks.DREAM_SOIL.get().defaultBlockState());
        m.put(Mat.BOUNCE, McSlimeBlocks.LABYRINTH_BOUNCE_BLOOM.get().defaultBlockState());
        m.put(Mat.LAMP, McSlimeBlocks.LABYRINTH_LAMP_BLOOM.get().defaultBlockState());
        m.put(Mat.WARP, McSlimeBlocks.LABYRINTH_WARP_PAD.get().defaultBlockState());
        m.put(Mat.WARP_STONE, McSlimeBlocks.LABYRINTH_LILAC_BRICK.get().defaultBlockState());
        m.put(Mat.WARP_LIGHT, McSlimeBlocks.LABYRINTH_WARP_LIGHT.get().defaultBlockState());
        for (int c = 0; c < 4; c++) m.put(Mat.valueOf("LILY_" + c), McSlimeBlocks.GIANT_LILYPAD_BIG.get().defaultBlockState()
                .setValue(com.pryuan.mcslime.block.GiantLilypadBigBlock.CORNER, c));
        m.put(Mat.BLUE_FLOWER, Blocks.CORNFLOWER.defaultBlockState());
        m.put(Mat.PURPLE_FLOWER, McSlimeBlocks.STAR_BLOOM_FLOWER.get().defaultBlockState());
        m.put(Mat.CYPRESS, McSlimeBlocks.RF_CYPRESS_LEAVES.get().defaultBlockState());
        // arrival caves: the grey-purple SR2 soft rock and its light shade (L3 may swap in its own lilac cave rock)
        m.put(Mat.CAVE_ROCK, McSlimeBlocks.SR2_SOFT_ROCK.get().defaultBlockState());
        m.put(Mat.CAVE_ROCK_LIGHT, McSlimeBlocks.SR2_SOFT_ROCK_LIGHT.get().defaultBlockState());
        // the Sky's soft rock stepped down its slopes' edges (2026-12-21)
        m.put(Mat.ROCK_SLAB, McSlimeBlocks.SR2_SOFT_ROCK_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        BlockState rstair = McSlimeBlocks.SR2_SOFT_ROCK_STAIRS.get().defaultBlockState().setValue(StairBlock.HALF, Half.BOTTOM);
        m.put(Mat.ROCK_STAIR_N, rstair.setValue(StairBlock.FACING, Direction.NORTH));
        m.put(Mat.ROCK_STAIR_E, rstair.setValue(StairBlock.FACING, Direction.EAST));
        m.put(Mat.ROCK_STAIR_S, rstair.setValue(StairBlock.FACING, Direction.SOUTH));
        m.put(Mat.ROCK_STAIR_W, rstair.setValue(StairBlock.FACING, Direction.WEST));
        m.put(Mat.GLOW_F, Blocks.GLOW_LICHEN.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN, true));
        m.put(Mat.GLOW_C, Blocks.GLOW_LICHEN.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, true));
        // #93 round 8: dry coral on the Waterworks floors, the Terrarium's flowers and azalea bushes
        m.put(Mat.CORAL_LAND, McSlimeBlocks.LABYRINTH_CORAL.get().defaultBlockState());
        m.put(Mat.CORAL_FAN_LAND, McSlimeBlocks.LABYRINTH_CORAL_FAN.get().defaultBlockState());
        m.put(Mat.ANEMONE_LAND, McSlimeBlocks.LABYRINTH_ANEMONE.get().defaultBlockState());
        m.put(Mat.FLOWER_YELLOW, Blocks.DANDELION.defaultBlockState());
        m.put(Mat.FLOWER_WHITE, Blocks.AZURE_BLUET.defaultBlockState());
        m.put(Mat.AZALEA, Blocks.AZALEA.defaultBlockState());
        m.put(Mat.AZALEA_FLOWERING, Blocks.FLOWERING_AZALEA.defaultBlockState());
        // #93 round 9: the zones' dressing
        m.put(Mat.SHROOMLIGHT, Blocks.SHROOMLIGHT.defaultBlockState());
        m.put(Mat.WARM_STONE, McSlimeBlocks.EMBER_CLAY_ORANGE.get().defaultBlockState());
        m.put(Mat.WARM_STONE_Y, McSlimeBlocks.EMBER_CLAY_YELLOW.get().defaultBlockState());
        // round 10: the ember plants are cross plants, not the leafy cube (it read as debris in the caves)
        m.put(Mat.EMBER_SHRUB, McSlimeBlocks.LABYRINTH_RUBY_GRASS.get().defaultBlockState());     // was vanilla crimson_roots
        m.put(Mat.EMBER_FUNGUS, McSlimeBlocks.LABYRINTH_EMBER_FUNGUS.get().defaultBlockState());   // was vanilla crimson_fungus
        m.put(Mat.WART, Blocks.NETHER_WART_BLOCK.defaultBlockState());
        m.put(Mat.COBALT_GRASS, McSlimeBlocks.LABYRINTH_COBALT_GRASS.get().defaultBlockState());
        m.put(Mat.COBALT_LEAVES, McSlimeBlocks.LABYRINTH_COBALT_LEAVES.get().defaultBlockState());
        m.put(Mat.LAVA_PLANT, McSlimeBlocks.LABYRINTH_LAVA_PLANT.get().defaultBlockState());
        m.put(Mat.AMBER_TUFT, McSlimeBlocks.EV_AMBER_TUFT.get().defaultBlockState());
        m.put(Mat.EMBER_TURF, McSlimeBlocks.EMBER_GRASS.get().defaultBlockState());
        m.put(Mat.CORAL_STEM, McSlimeBlocks.LABYRINTH_CORAL_BLOCK.get().defaultBlockState());
        m.put(Mat.HANG_LANTERN, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        m.put(Mat.GLOW_SHROOM_PINK, McSlimeBlocks.STARLIGHT_GLOW_SHROOM_PINK.get().defaultBlockState());
        m.put(Mat.GLOW_SHROOM_BLUE, McSlimeBlocks.STARLIGHT_GLOW_SHROOM_BLUE.get().defaultBlockState());
        m.put(Mat.GLOW_VINE, McSlimeBlocks.RF_GLOW_VINE.get().defaultBlockState());
        m.put(Mat.SAND, Blocks.SAND.defaultBlockState());
        m.put(Mat.CLAY_RED, McSlimeBlocks.EMBER_CLAY_RED.get().defaultBlockState());   // L6 Strand court planter
        m.put(Mat.BRASS, McSlimeBlocks.LABYRINTH_BRASS_BLOCK.get().defaultBlockState());   // L6 Strand court door rings (#136)
        // the Waterworks' decor (#121, #124, #126): the Mat's suffix is the way to the wall, FACING the way out of it
        Direction[] out = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};   // wall N, E, S, W
        Mat[] fungus = {Mat.SHELF_FUNGUS_N, Mat.SHELF_FUNGUS_E, Mat.SHELF_FUNGUS_S, Mat.SHELF_FUNGUS_W};
        Mat[] medallion = {Mat.MEDALLION_N, Mat.MEDALLION_E, Mat.MEDALLION_S, Mat.MEDALLION_W};
        for (int i = 0; i < 4; i++) {
            m.put(fungus[i], McSlimeBlocks.LABYRINTH_SHELF_FUNGUS.get().defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthWallMountBlock.FACING, out[i]));
            m.put(medallion[i], McSlimeBlocks.LABYRINTH_SWIRL_MEDALLION.get().defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthWallMountBlock.FACING, out[i]));
        }
        m.put(Mat.KELP, McSlimeBlocks.LABYRINTH_HANGING_KELP.get().defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthHangingKelpBlock.TIP, false));
        m.put(Mat.KELP_TIP, McSlimeBlocks.LABYRINTH_HANGING_KELP.get().defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthHangingKelpBlock.TIP, true));
        m.put(Mat.UNSEEN, Blocks.BARRIER.defaultBlockState());
        m.put(Mat.WOOD_DARK, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(com.pryuan.mcslime.McSlimeMod.id("rf_cypress_planks")).defaultBlockState());
        for (Mat mat : Mat.values()) {
            if (!m.containsKey(mat)) throw new IllegalStateException("Labyrinth palette misses " + mat);
        }
        return m;
    }

    private static BlockState wet(Block coral) {
        return coral.defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthCoralBlock.WATERLOGGED, true);
    }

    // ------------------------------------------------------------------ L3 zone blocks

    private static volatile Map<LabyrinthZone, Map<Mat, BlockState>> zoneBlocks;

    /**
     * The block for {@code m} in zone {@code zn}: the layout builds every zone from the same two-tone roles (PALE main,
     * BRICK second, their stairs and slabs) and the zone's L3 brick family takes them here. The Lava Depths are wine
     * brick, the Waterworks indigo walls with lilac trims, the Impossible Sky cream, Dream Land lilac with indigo
     * trims and its purple grass, tufts and canopy, the Terrarium its framed glass. The Prisma Core keeps the
     * original lilac-grey bricks.
     */
    public static BlockState state(Mat m, LabyrinthZone zn) {
        Map<LabyrinthZone, Map<Mat, BlockState>> z = zoneBlocks;
        if (z == null) {
            synchronized (LabyrinthChunkGenerator.class) {
                if (zoneBlocks == null) zoneBlocks = buildZoneBlocks();
                z = zoneBlocks;
            }
        }
        Map<Mat, BlockState> o = z.get(zn);
        BlockState st = o == null ? null : o.get(m);
        return st != null ? st : state(m);
    }

    private record Family(Block brick, Block stairs, Block slab) {}

    private static Family wine() { return new Family(McSlimeBlocks.LABYRINTH_WINE_BRICK.get(), McSlimeBlocks.LABYRINTH_WINE_BRICK_STAIRS.get(), McSlimeBlocks.LABYRINTH_WINE_BRICK_SLAB.get()); }
    private static Family indigo() { return new Family(McSlimeBlocks.LABYRINTH_INDIGO_BRICK.get(), McSlimeBlocks.LABYRINTH_INDIGO_BRICK_STAIRS.get(), McSlimeBlocks.LABYRINTH_INDIGO_BRICK_SLAB.get()); }
    private static Family cream() { return new Family(McSlimeBlocks.LABYRINTH_CREAM_BRICK.get(), McSlimeBlocks.LABYRINTH_CREAM_BRICK_STAIRS.get(), McSlimeBlocks.LABYRINTH_CREAM_BRICK_SLAB.get()); }
    private static Family lilac() { return new Family(McSlimeBlocks.LABYRINTH_LILAC_BRICK.get(), McSlimeBlocks.LABYRINTH_LILAC_BRICK_STAIRS.get(), McSlimeBlocks.LABYRINTH_LILAC_BRICK_SLAB.get()); }

    /** PALE and its stairs/slabs take {@code main}; BRICK and its stairs/slabs take {@code second}. */
    private static void bricks(Map<Mat, BlockState> m, Family main, Family second) {
        Direction[] dirs = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int pale = 0; pale < 2; pale++) {
            Family f = pale == 1 ? main : second;
            m.put(pale == 1 ? Mat.PALE : Mat.BRICK, f.brick().defaultBlockState());
            for (int top = 0; top < 2; top++) for (int d = 0; d < 4; d++)
                m.put(LabyrinthLayout.stair(pale == 1, LabyrinthLayout.Dir.values()[d], top == 1), f.stairs().defaultBlockState()
                        .setValue(StairBlock.FACING, dirs[d]).setValue(StairBlock.HALF, top == 1 ? Half.TOP : Half.BOTTOM));
        }
        m.put(Mat.SLAB, second.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        m.put(Mat.SLAB_TOP, second.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        m.put(Mat.PSLAB, main.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        m.put(Mat.PSLAB_TOP, main.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
    }

    /**
     * Round 9 (user: 牆面或是拱門還在用舊的材質): what was still old stone in the Sky - the path walls' grey L1 brick
     * and its slab cap, their vanilla mossy stone bricks, the calcite and quartz of plinths, the portal landing and
     * the Shadow doors' rings - in the Sky's own family: the walls in the gradient brick of their height, the
     * plinths and rings in #98's smooth stone and coursing.
     */
    private static void skyWalls(Map<Mat, BlockState> m, Family f) {
        m.put(Mat.PATH_STONE, f.brick().defaultBlockState());
        m.put(Mat.MOSSY_BRICK, f.brick().defaultBlockState());
        m.put(Mat.PATH_CAP, f.slab().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        m.put(Mat.CALCITE, McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState());
        m.put(Mat.QUARTZ, McSlimeBlocks.LABYRINTH_SKY_COURSING.get().defaultBlockState());
    }

    private static Map<LabyrinthZone, Map<Mat, BlockState>> buildZoneBlocks() {
        Map<LabyrinthZone, Map<Mat, BlockState>> out = new EnumMap<>(LabyrinthZone.class);
        Map<Mat, BlockState> lava = new EnumMap<>(Mat.class), water = new EnumMap<>(Mat.class), sky = new EnumMap<>(Mat.class),
                dream = new EnumMap<>(Mat.class), terr = new EnumMap<>(Mat.class);
        bricks(lava, wine(), wine());
        // #93 round 12 (user: 「熔岩區的整體色調照sr2走」): the Lava Depths' cave rock in SR2's warm light tones - now 材質's
        // ember soft rock and its light shade (user's SR2 Lava Depths analysis; terracotta stood in till it landed), and
        // the warm stone's yellow clay (it jumped out) in the light shade too
        lava.put(Mat.CAVE_ROCK, McSlimeBlocks.SR2_SOFT_ROCK_EMBER.get().defaultBlockState());
        lava.put(Mat.CAVE_ROCK_LIGHT, McSlimeBlocks.SR2_SOFT_ROCK_EMBER_LIGHT.get().defaultBlockState());
        lava.put(Mat.WARM_STONE_Y, McSlimeBlocks.SR2_SOFT_ROCK_EMBER_LIGHT.get().defaultBlockState());
        // the great cave's broken bridge: light grey-blue slabs (SR2 t=33094 / t=33100); sky paving reads slate-purple
        // in the lava light
        lava.put(Mat.PAVE, McSlimeBlocks.LABYRINTH_CREAM_BRICK.get().defaultBlockState());
        lava.put(Mat.PAVE_ALT, McSlimeBlocks.LABYRINTH_CREAM_BRICK.get().defaultBlockState());
        // L1 (user: 改成多用模組內的方塊): the Lava Depths' light in Ember Valley's amber glow, its foliage in the red shrub
        lava.put(Mat.SHROOMLIGHT, McSlimeBlocks.EV_AMBER_GLOW.get().defaultBlockState());
        lava.put(Mat.WART, McSlimeBlocks.EMBER_RED_SHRUB.get().defaultBlockState());
        // the sand banks at the river's shore in SR2's own sand
        lava.put(Mat.SAND, McSlimeBlocks.SR2_SAND.get().defaultBlockState());
        bricks(water, indigo(), lilac());
        // the Waterworks' moss in its own violet, not green (#91 round 3)
        water.put(Mat.MOSS, McSlimeBlocks.LABYRINTH_LILAC_MOSS.get().defaultBlockState());
        // the Waterworks' sand pink (SR2 7:48:07 t=28087 / 7:48:13 t=28093: pink sand over the floors and heaped at the walls)
        water.put(Mat.SAND, McSlimeBlocks.SS_PINK_SAND.get().defaultBlockState());
        water.put(Mat.MOSS_CARPET, McSlimeBlocks.LABYRINTH_LILAC_MOSS_CARPET.get().defaultBlockState());
        bricks(sky, cream(), cream());
        // round 7: the Sky's grass patches want a white flower (SR2 92); the Sky has no star blooms of its own
        sky.put(Mat.PURPLE_FLOWER, Blocks.OXEYE_DAISY.defaultBlockState());
        // round 9: the Sky's greenery leans teal (user: 更往青色走) once the 材質 session's teal moss lands
        skyWalls(sky, cream());
        sky.put(Mat.MOSS, opt("labyrinth_teal_moss", Blocks.MOSS_BLOCK).defaultBlockState());
        sky.put(Mat.MOSS_CARPET, opt("labyrinth_teal_moss_carpet", Blocks.MOSS_CARPET).defaultBlockState());
        bricks(dream, lilac(), indigo());
        dream.put(Mat.RAINBOW_GRASS, McSlimeBlocks.DREAM_GRASS_BLOCK.get().defaultBlockState());
        dream.put(Mat.PETALS, McSlimeBlocks.DREAM_TUFT.get().defaultBlockState());
        dream.put(Mat.CHERRY, McSlimeBlocks.DREAM_CANOPY.get().defaultBlockState());
        terr.put(Mat.GLASS, McSlimeBlocks.TERRARIUM_GLASS.get().defaultBlockState());
        // #110: the Terrarium's and the Prisma Core's moss in 材質's cool teal-green terrarium moss
        Map<Mat, BlockState> core = new EnumMap<>(Mat.class);
        for (Map<Mat, BlockState> mm : List.of(terr, core)) {
            mm.put(Mat.MOSS, McSlimeBlocks.LABYRINTH_TERRARIUM_MOSS.get().defaultBlockState());
            mm.put(Mat.MOSS_CARPET, McSlimeBlocks.LABYRINTH_TERRARIUM_MOSS_CARPET.get().defaultBlockState());
        }
        out.put(LabyrinthZone.CORE, core);
        out.put(LabyrinthZone.LAVA, lava);
        out.put(LabyrinthZone.WATER, water);
        out.put(LabyrinthZone.SKY, sky);
        out.put(LabyrinthZone.DREAM, dream);
        out.put(LabyrinthZone.TERRARIUM, terr);
        return out;
    }

    /** Small stable hash in [0, 1) for scatter decisions. */
    private static double hash01(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Draws the layout's Waterworks pipes into the chunk's air: 2x2 runs with a ring every 8 blocks, and bend joints. */
    /**
     * Fluid ticks on the layout's live fluid columns (spouts, sluices, the lava statue), so worldgen's still blocks
     * flow once the chunk loads: the sources pour from their mouths, the sheets settle into their pools.
     */
    private static void liveFluids(ChunkAccess chunk, int bx, int bz) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int[] c : LabyrinthLayout.get().liveFluids()) {
            if (c[0] < bx || c[0] >= bx + 16 || c[1] < bz || c[1] >= bz + 16) continue;
            for (int y = c[2]; y <= c[3]; y++) {
                net.minecraft.world.level.material.FluidState fs = chunk.getFluidState(pos.set(c[0], y, c[1]));
                if (fs.isEmpty()) continue;
                chunk.getFluidTicks().schedule(new net.minecraft.world.ticks.ScheduledTick<>(fs.getType(), pos.immutable(), 0L, 0L));
            }
        }
    }

    private static void pipes(ChunkAccess chunk, Mat[] mats, int bx, int bz) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LabyrinthLayout layout = LabyrinthLayout.get();
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (r.core()) continue;   // a great pipe's water and shell are in the block grid (the sluices)
            Direction.Axis axis = Direction.Axis.values()[r.axis()];
            for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] p = r.at(i, a, b);
                if (!openAir(mats, p[0] - bx, p[1], p[2] - bz)) continue;
                Block pipe = r.ring(i) ? McSlimeBlocks.LABYRINTH_PIPE_RING.get() : McSlimeBlocks.LABYRINTH_PIPE.get();
                // cross-section corner: the two cross axes in x -> y -> z order, skipping the run's axis
                chunk.setBlockState(pos.set(p[0], p[1], p[2]), com.pryuan.mcslime.block.LabyrinthPipeBlock.state(pipe, axis, a, b));
            }
        }
        Block bend = McSlimeBlocks.LABYRINTH_PIPE_BEND.get();
        for (LabyrinthLayout.PipeJoint j : layout.pipeJoints()) {
            for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++) {
                int x = j.x() + dx, y = j.y() + dy, z = j.z() + dz;
                if (!openAir(mats, x - bx, y, z - bz)) continue;
                chunk.setBlockState(pos.set(x, y, z), com.pryuan.mcslime.block.LabyrinthPipeBendBlock.state(bend, dx, dy, dz));
            }
        }
        // the sluices' brass collars: the shell piece already laid there takes its collar (no Mat of its own)
        for (int[] c : layout.pipeCollars()) {
            if (c[0] - bx < 0 || c[0] - bx > 15 || c[2] - bz < 0 || c[2] - bz > 15) continue;
            BlockState st = chunk.getBlockState(pos.set(c[0], c[1], c[2]));
            if (st.is(McSlimeBlocks.LABYRINTH_PIPE_TROUGH.get()))
                chunk.setBlockState(pos, st.setValue(com.pryuan.mcslime.block.LabyrinthPipeTroughBlock.COLLAR, true));
        }
        // the brass fittings on the 2 x 2 pipes (caps, grates, wall flanges): into air, or over the pipe's own block for
        // a flange's sleeve
        java.util.Set<Long> burstCaps = LabyrinthPipeExtras.capsReplaced();
        for (LabyrinthLayout.PipeFitting f : layout.pipeFittings()) {
            if (f.x() - bx < 0 || f.x() - bx > 15 || f.z() - bz < 0 || f.z() - bz > 15) continue;
            if (burstCaps.contains(LabyrinthPipeExtras.key(f.x(), f.y(), f.z()))) continue;   // a burst end there instead
            BlockState here = chunk.getBlockState(pos.set(f.x(), f.y(), f.z()));
            if (!openAir(mats, f.x() - bx, f.y(), f.z() - bz) && !(here.getBlock() instanceof com.pryuan.mcslime.block.LabyrinthPipeBlock)) continue;
            if (!here.isAir() && !(here.getBlock() instanceof com.pryuan.mcslime.block.LabyrinthPipeBlock)) continue;
            Block b = switch (f.kind()) {
                case CAP -> McSlimeBlocks.LABYRINTH_PIPE_CAP.get();
                case GRATE -> McSlimeBlocks.LABYRINTH_PIPE_GRATE.get();
                case FLANGE -> McSlimeBlocks.LABYRINTH_PIPE_FLANGE.get();
            };
            chunk.setBlockState(pos, b.defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.LabyrinthPipeFittingBlock.AXIS, Direction.Axis.values()[f.axis()])
                    .setValue(com.pryuan.mcslime.block.LabyrinthPipeFittingBlock.POSITIVE, f.positive())
                    .setValue(com.pryuan.mcslime.block.LabyrinthPipeFittingBlock.PART, f.part()));
        }
        // and the clamps, windows and burst ends (LabyrinthPipeExtras): a clamp into air, a window or a burst end over
        // the pipe's own block
        for (LabyrinthPipeExtras.Cell c : LabyrinthPipeExtras.cells()) {
            if (c.x() - bx < 0 || c.x() - bx > 15 || c.z() - bz < 0 || c.z() - bz > 15) continue;
            BlockState here = chunk.getBlockState(pos.set(c.x(), c.y(), c.z()));
            boolean pipe = here.getBlock() instanceof com.pryuan.mcslime.block.LabyrinthPipeBlock;
            Direction.Axis axis = Direction.Axis.values()[c.axis()];
            BlockState st = switch (c.kind()) {
                case SUPPORT -> here.isAir() && openAir(mats, c.x() - bx, c.y(), c.z() - bz)
                        ? McSlimeBlocks.LABYRINTH_PIPE_SUPPORT.get().defaultBlockState() : null;
                case BURST -> pipe ? McSlimeBlocks.LABYRINTH_PIPE_BURST.get().defaultBlockState() : null;
                case PORT -> pipe ? com.pryuan.mcslime.block.LabyrinthPipeBlock.state(McSlimeBlocks.LABYRINTH_PIPE_PORT.get(), axis, c.a(), c.b())
                        .setValue(com.pryuan.mcslime.block.LabyrinthPipePortBlock.SECTION,
                                com.pryuan.mcslime.block.LabyrinthPipePortBlock.Section.values()[c.section()]) : null;
            };
            if (st == null) continue;
            if (c.kind() != LabyrinthPipeExtras.Kind.PORT)
                st = st.setValue(com.pryuan.mcslime.block.LabyrinthPipeFittingBlock.AXIS, axis)
                        .setValue(com.pryuan.mcslime.block.LabyrinthPipeFittingBlock.POSITIVE, c.positive())
                        .setValue(com.pryuan.mcslime.block.LabyrinthPipeFittingBlock.PART, c.part());
            chunk.setBlockState(pos, st);
        }
    }

    /**
     * The 3 x 3 warp portals and 2 x 2 bounce blooms: each block gets its place in the whole (a warp portal's part, a
     * bloom's quarter), which the plain Mat table cannot know.
     */
    private static void multiblocks(ChunkAccess chunk, int bx, int bz) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LabyrinthLayout layout = LabyrinthLayout.get();
        // #93 round 15: the exit gates stand on a flush sill of their ring's stone, no 3 x 3 warp pad
        // the upright brick gate over each portal (#91 round 5), in the same lilac / indigo whatever the zone
        Block light = McSlimeBlocks.LABYRINTH_WARP_LIGHT.get();
        BlockState lilac = McSlimeBlocks.LABYRINTH_LILAC_BRICK.get().defaultBlockState();
        BlockState indigo = McSlimeBlocks.LABYRINTH_INDIGO_BRICK.get().defaultBlockState();
        for (LabyrinthLayout.Warp w : layout.warps()) {
            // round 13 (coordinator: "a lighter stone that belongs to each zone; SR2's ring is pale stone"): the Sky's
            // cream, the Lava Depths' pale warm sandstone, the Sky's grey-blue (#100 repainted the cream brick), the Waterworks' blue-grey stone, Dream Land's lilac
            LabyrinthZone gz = LabyrinthZone.at(w.x(), w.z());
            BlockState[] ring = switch (gz) {
                // round 15 (user, of the Dream gate: 「這個的配色可以 其他的改一下」): every ring a muted, mid-light brick of the
                // zone's family like Dream's lilac; Lava and Water take the desaturated pale brick (Lava's until 材質's
                // warm grey-peach brick lands); the Lava ring now in #107's ember brick, made for it
                case LAVA -> new BlockState[]{McSlimeBlocks.LABYRINTH_EMBER_BRICK.get().defaultBlockState(), McSlimeBlocks.LABYRINTH_EMBER_BRICK_STAIRS.get().defaultBlockState()};
                case WATER -> new BlockState[]{McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState(), McSlimeBlocks.LABYRINTH_PALE_BRICK_STAIRS.get().defaultBlockState()};
                                case DREAM -> new BlockState[]{lilac, McSlimeBlocks.LABYRINTH_LILAC_BRICK_STAIRS.get().defaultBlockState()};
                default -> new BlockState[]{McSlimeBlocks.LABYRINTH_CREAM_BRICK.get().defaultBlockState(), McSlimeBlocks.LABYRINTH_CREAM_BRICK_STAIRS.get().defaultBlockState()};
            };
            BlockState trim = ring[0], stairs = ring[1];
            Direction.Axis axis = w.opensNorthSouth() ? Direction.Axis.X : Direction.Axis.Z;
            Direction plusU = w.opensNorthSouth() ? Direction.EAST : Direction.SOUTH;
            Direction plusF = w.opensNorthSouth() ? Direction.SOUTH : Direction.EAST;
            for (int[] c : w.gate()) {
                if (c[0] - bx < 0 || c[0] - bx > 15 || c[2] - bz < 0 || c[2] - bz > 15) continue;
                BlockState st = switch (c[3]) {
                    case LabyrinthLayout.Warp.STONE -> lilac;
                    case LabyrinthLayout.Warp.TRIM -> c[5] == 0 && w.on().endsWith("_cave") ? state(Mat.CAVE_ROCK, gz) : trim;   // in a cave the ring sinks into the rock
                    case LabyrinthLayout.Warp.STEP_POS -> stairs.setValue(StairBlock.FACING, plusU);
                    case LabyrinthLayout.Warp.STEP_NEG -> stairs.setValue(StairBlock.FACING, plusU.getOpposite());
                    // round 11: the opening's rounded head, upside-down, full side away from the opening
                    case LabyrinthLayout.Warp.INNER_POS -> stairs.setValue(StairBlock.FACING, plusU)
                            .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                    case LabyrinthLayout.Warp.INNER_NEG -> stairs.setValue(StairBlock.FACING, plusU.getOpposite())
                            .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                    // the ring's foot sits in the ground it stands on: cave rock in the arrival caves (round 15), else paving
                    case LabyrinthLayout.Warp.PLINTH -> state(w.on().endsWith("_cave") ? Mat.CAVE_ROCK : ZonePalette.of(gz).floor(), gz);
                    // buttress caps and cornice corbels keep their back to the gate (f = 0)
                    case LabyrinthLayout.Warp.CAP -> stairs.setValue(StairBlock.FACING, c[6] > 0 ? plusF.getOpposite() : plusF);
                    case LabyrinthLayout.Warp.CORBEL -> stairs.setValue(StairBlock.FACING, c[6] > 0 ? plusF.getOpposite() : plusF)
                            .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP);
                    default -> com.pryuan.mcslime.block.LabyrinthWarpLightBlock.state(light,
                            com.pryuan.mcslime.block.LabyrinthWarpLightBlock.partAt(Math.max(-1, Math.min(1, c[4])), Math.max(1, Math.min(5, c[5]))), axis);   // every veil block draws the whole veil
                };
                chunk.setBlockState(pos.set(c[0], c[1], c[2]), st);
            }
        }
        Block bloom = McSlimeBlocks.LABYRINTH_BOUNCE_BLOOM.get();
        for (LabyrinthLayout.Ledge l : layout.ledges())
            for (int i = 0; i < 4; i++) {
                int x = l.bx() + i % 2, z = l.bz() + i / 2;
                if (x - bx < 0 || x - bx > 15 || z - bz < 0 || z - bz > 15) continue;
                chunk.setBlockState(pos.set(x, l.floor() + 1, z), bloom.defaultBlockState()
                        .setValue(com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.QUARTER, i));
            }
        // L6 routes A4: the windmill towers' hubs, the blades scaled to the tower. A block entity block set straight into
        // a proto chunk needs the same DUMMY entry WorldGenRegion.setBlock leaves, or the chunk never makes its entity.
        BlockState hubBlock = McSlimeBlocks.LABYRINTH_WINDMILL_HUB.get().defaultBlockState();
        for (LabyrinthLayout.WindmillHub h : layout.windmillHubs()) {
            if (h.x() - bx < 0 || h.x() - bx > 15 || h.z() - bz < 0 || h.z() - bz > 15) continue;
            pos.set(h.x(), h.y(), h.z());
            chunk.setBlockState(pos, hubBlock.setValue(com.pryuan.mcslime.block.LabyrinthWallMountBlock.FACING, dir(h.facing()))
                    .setValue(com.pryuan.mcslime.block.LabyrinthWindmillHubBlock.SCALE, h.scale()));
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            tag.putInt("x", h.x()); tag.putInt("y", h.y()); tag.putInt("z", h.z());
            tag.putString("id", "DUMMY");
            chunk.setBlockEntityNbt(tag);
        }
        // L6: the Strand court's bounce blooms (its jump route), each block its quarter of the 2 x 2
        for (int[] b : layout.strandBlooms())
            for (int i = 0; i < 4; i++) {
                int x = b[0] + i % 2, z = b[2] + i / 2;
                if (x - bx < 0 || x - bx > 15 || z - bz < 0 || z - bz > 15) continue;
                chunk.setBlockState(pos.set(x, b[1], z), bloom.defaultBlockState()
                        .setValue(com.pryuan.mcslime.block.LabyrinthBounceBloomBlock.QUARTER, i));
            }
        // L6: the Strand court's brass hoops round its towers and column (#136), each band turned to the wall beside it
        Block band = McSlimeBlocks.LABYRINTH_BRASS_BAND.get();
        for (int[] b : layout.strandBands()) {
            if (b[0] - bx < 0 || b[0] - bx > 15 || b[2] - bz < 0 || b[2] - bz > 15) continue;
            BlockState st = com.pryuan.mcslime.block.LabyrinthBrassBandBlock.hoopState(band, new BlockPos(b[0], b[1], b[2]), p -> {
                Mat w = layout.column(p.getX(), p.getZ())[p.getY()];
                return w != null && w.supports();
            });
            if (st != null) chunk.setBlockState(pos.set(b[0], b[1], b[2]), st.setValue(com.pryuan.mcslime.block.LabyrinthBrassBandBlock.WIDTH, b[3]));
        }
        // L6: the Strand court's round brass frames (#136), every cell of the ring that falls in this chunk
        for (int[] r : layout.strandRings()) {
            Direction facing = dir(LabyrinthLayout.Dir.values()[r[3]]);
            com.pryuan.mcslime.block.LabyrinthBrassRingBlock ring = McSlimeBlocks.labyrinthBrassRing(r[4]);
            BlockPos bl = com.pryuan.mcslime.block.LabyrinthBrassRingBlock.bottomLeftFromBottomMiddle(new BlockPos(r[0], r[1], r[2]), facing, r[4]);
            java.util.List<int[]> cs = com.pryuan.mcslime.block.LabyrinthBrassRingBlock.cells(r[4]);
            for (int i = 0; i < cs.size(); i++) {
                BlockPos p = com.pryuan.mcslime.block.BrassFrameGeometry.offset(bl, facing, cs.get(i)[0], cs.get(i)[1]);
                if (p.getX() - bx < 0 || p.getX() - bx > 15 || p.getZ() - bz < 0 || p.getZ() - bz > 15) continue;
                chunk.setBlockState(p, ring.defaultBlockState().setValue(com.pryuan.mcslime.block.LabyrinthBrassRingBlock.FACING, facing)
                        .setValue(ring.cellProperty(), i));
            }
        }
        // L6: the court's bronze grilles (round 4), cells of the Sky Shadow doors' bars standing still
        for (int[] g : layout.strandGrilles()) {
            if (g[0] - bx < 0 || g[0] - bx > 15 || g[2] - bz < 0 || g[2] - bz > 15) continue;
            chunk.setBlockState(new BlockPos(g[0], g[1], g[2]), McSlimeBlocks.LABYRINTH_BRONZE_GRILLE.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.LabyrinthBronzeGrilleBlock.PART, g[3])
                    .setValue(com.pryuan.mcslime.block.LabyrinthBronzeGrilleBlock.AXIS, g[4] == 0 ? Direction.Axis.X : Direction.Axis.Z));
        }
    }

    /** In this chunk and air in the layout. */
    private static boolean openAir(Mat[] mats, int lx, int y, int lz) {
        if (lx < 0 || lx > 15 || lz < 0 || lz > 15 || y < 0 || y >= GEN_DEPTH) return false;
        Mat here = mats[lx + 16 * (lz + 16 * y)];
        return here == null || here == Mat.AIR;
    }

    static Direction dir(LabyrinthLayout.Dir d) {
        return switch (d) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
        };
    }

    // ------------------------------------------------------------------ terrain

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(
            ChunkAccess chunk, Blender blender, RandomState randomState,
            StructureManager structureManager, BiomeManager biomeManager,
            WorldGenRegion region, Set<Holder<Biome>> biomes
    ) {
        ChunkPos cp = chunk.getPos();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        LabyrinthMap.get().blocks(cp.x(), cp.z(), (x, y, z, state) -> chunk.setBlockState(pos.set(x, y, z), state));
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    /** Lays a chunk of the map before {@link LabyrinthMap}, {@link LabyrinthLayout}'s. No world is laid with it any more. */
    static void layLayout(ChunkAccess chunk) {
        ChunkPos cp = chunk.getPos();
        Mat[] mats = LabyrinthLayout.get().fillChunk(cp.x(), cp.z());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int bx = cp.x() << 4, bz = cp.z() << 4;
        LabyrinthZone[] zones = new LabyrinthZone[256];
        for (int lz = 0; lz < 16; lz++) for (int lx = 0; lx < 16; lx++) zones[lx + 16 * lz] = LabyrinthLayout.blockZone(bx + lx, bz + lz);
        BlockState coralFloor = McSlimeBlocks.LABYRINTH_CORAL_BLOCK.get().defaultBlockState();
        for (int y = 0; y < GEN_DEPTH; y++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    Mat m = mats[lx + 16 * (lz + 16 * y)];
                    if (m == null) continue;
                    LabyrinthZone zn = zones[lx + 16 * lz];
                    BlockState st = state(m, zn);
                    // round 9 (L6): the cloud sea in tones by height, the Sky's stone shading up from grey-blue to pink-cream
                    // (user: no bright pink cloud in the Sky - its pink-lilac comes from the light and the upper stone only)
                    if (m == Mat.CLOUD && (y <= LabyrinthLayout.CLOUD_BANK_MAX || zn == LabyrinthZone.SKY)) st = cloudTone(mats, lx, lz, y, bx + lx, bz + lz);
                    else if (zn == LabyrinthZone.SKY) st = skyTone(m, st, bx + lx, y, bz + lz);
                    // Waterworks pools: coral block patches on the stone floor under the water
                    if (zn == LabyrinthZone.WATER && (m == Mat.PALE || m == Mat.BRICK) && y + 1 < GEN_DEPTH
                            && mats[lx + 16 * (lz + 16 * (y + 1))] == Mat.WATER && hash01((bx + lx) >> 1, y, (bz + lz) >> 1) < 0.35)
                        st = coralFloor;
                    chunk.setBlockState(pos.set(bx + lx, y, bz + lz), st);
                }
            }
        }
        pipes(chunk, mats, bx, bz);
        liveFluids(chunk, bx, bz);
        multiblocks(chunk, bx, bz);
        LabyrinthValvePlacer.place(chunk, bx, bz);   // the handwheel valves (光影 session)
        LabyrinthWaterGatePlacer.place(chunk, bx, bz);   // the water gates (光影 session)
        dropFloatingPlants(chunk, mats, bx, bz);
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
    }

    // ------------------------------------------------------------------ round 9 (L6): cloud tones, the Sky's stone gradient

    /** A block of ours by name, or {@code fallback} while the 材質 session's block has not landed yet. */
    private static Block opt(String name, Block fallback) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.Identifier.fromNamespaceAndPath("mcslime", name)).orElse(fallback);
    }

    private static volatile BlockState[] cloudTones;   // white, mist, shade

    /**
     * The cloud sea's tone at (x, y, z) (user: 雲朵調整白一點，顏色可以疊加深度): white on the mounds' and banks' tops,
     * light grey-blue mist on their flanks and the low sea's tops, blue-lilac shade underneath and in the deepest
     * hollows, dithered where two meet. No pink (user: 上面粉色的雲刪掉, 我不要看到這麼跳色的): the wall-foot collars
     * (between the mounds and the banks) and any cloud higher up take the same tones, their tops half mist so a faint
     * lilac stays at the wall's foot.
     */
    private static BlockState cloudTone(Mat[] mats, int lx, int lz, int y, int x, int z) {
        boolean up = y + 1 < GEN_DEPTH && mats[lx + 16 * (lz + 16 * (y + 1))] == Mat.CLOUD;
        boolean down = y > 0 && mats[lx + 16 * (lz + 16 * (y - 1))] == Mat.CLOUD;
        boolean nearTop = y + 2 < GEN_DEPTH && mats[lx + 16 * (lz + 16 * (y + 2))] != Mat.CLOUD;
        return cloudTone(up, down, nearTop, y, x, z);
    }

    /** The Sky's cloud block at (x, y, z) in the layout's column {@code c} there, as the generator places it (for the GameTests). */
    public static BlockState cloudBlockAt(Mat[] c, int x, int y, int z) {
        if (c[y] != Mat.CLOUD) return null;
        return cloudTone(y + 1 < c.length && c[y + 1] == Mat.CLOUD, y > 0 && c[y - 1] == Mat.CLOUD, y + 2 >= c.length || c[y + 2] != Mat.CLOUD, y, x, z);
    }

    private static BlockState cloudTone(boolean up, boolean down, boolean nearTop, int y, int x, int z) {
        BlockState[] t = cloudTones;
        if (t == null) {
            t = cloudTones = new BlockState[]{opt("labyrinth_cloud_white", McSlimeBlocks.LABYRINTH_CLOUD.get()).defaultBlockState(),
                    opt("labyrinth_cloud_mist", McSlimeBlocks.LABYRINTH_CLOUD.get()).defaultBlockState(),
                    opt("labyrinth_cloud_shade", McSlimeBlocks.LABYRINTH_CLOUD.get()).defaultBlockState()};
        }
        double r = hash01(x, y, z);
        boolean bank = y >= LabyrinthLayout.CLOUD_BANK_MIN, collar = !bank && y > LabyrinthLayout.CLOUD_MOUND_MAX;
        if (!up) {   // a top
            if (collar) return r < 0.5 ? t[0] : t[1];
            if (bank || y >= 33) return t[0];
            if (y >= 31) return r < 0.65 ? t[0] : t[1];
            return y >= 29 || r < 0.5 ? t[1] : t[2];
        }
        if (!down) return t[2];   // an underside
        if (bank || collar) return nearTop && r < 0.6 ? t[0] : y <= LabyrinthLayout.CLOUD_BANK_MIN + 1 && r < 0.4 ? t[2] : t[1];   // white caps, mist flanks
        if (nearTop && y >= 31) return r < 0.5 ? t[0] : t[1];
        return y <= 27 && r < 0.6 ? t[2] : t[1];
    }

    private static volatile Map<Mat, BlockState>[] skyTones;

    /**
     * The Sky's stone by height (user: 就是要有一個過渡的意思): grey-blue down by the decks, through grey-mauve and pale
     * pink-grey to the wall's pink-cream up high, each band's edge dithered over about three blocks so they blend.
     * Paving, the walls' own stones and everything not of the cream family keep their block.
     */
    @SuppressWarnings("unchecked")
    private static BlockState skyTone(Mat m, BlockState st, int x, int y, int z) {
        Map<Mat, BlockState>[] t = skyTones;
        if (t == null) {
            synchronized (LabyrinthChunkGenerator.class) {
                if (skyTones == null) {
                    Map<Mat, BlockState>[] maps = new Map[4];
                    String[] names = {null, "labyrinth_dusk_brick", "labyrinth_rose_brick", "labyrinth_blush_brick"};
                    for (int i = 0; i < 4; i++) {
                        Family c = cream(), f = names[i] == null ? c : new Family(opt(names[i], c.brick()), opt(names[i] + "_stairs", c.stairs()), opt(names[i] + "_slab", c.slab()));
                        maps[i] = new EnumMap<>(Mat.class);
                        bricks(maps[i], f, f);
                        skyWalls(maps[i], f);
                        // the cloud-sea pillars (one stone, 石柱分兩色太奇怪) climb the same gradient as the walls
                        for (Mat p : new Mat[]{Mat.SLATE_PILLAR, Mat.SLATE_TEAL, Mat.SLATE_CAP}) maps[i].put(p, f.brick().defaultBlockState());
                    }
                    skyTones = maps;
                }
                t = skyTones;
            }
        }
        if (!t[0].containsKey(m)) return st;
        return t[skyToneAt(x, y, z)].get(m);
    }

    /** The block the generator puts for {@code m} at (x, y, z) in the Impossible Sky (its zone block, then its tone by height). */
    public static BlockState skyBlock(Mat m, int x, int y, int z) {
        return skyTone(m, state(m, LabyrinthZone.SKY), x, y, z);
    }

    /** Which of the four Sky stone tones (0 grey-blue ... 3 pink-cream) block (x, y, z) takes, its band edge dithered. */
    public static int skyToneAt(int x, int y, int z) {
        double yy = y + (hash01(x, y * 3 + 1, z) - 0.5) * 3.0;
        return yy <= 82.5 ? 0 : yy <= 88.5 ? 1 : yy <= 94.5 ? 2 : 3;
    }

    private static volatile Block[][] skyToneBlocks;   // [tone][brick, stairs, slab, wall]

    /**
     * The temple gates' and pillars' stone in the Sky (the arch kit's cream tier) in the same tones by height as the
     * layout's: {@code st} of the cream family (block, stairs, slab, wall) moved to tone {@link #skyToneAt}, its shape
     * kept; anything else unchanged.
     */
    public static BlockState skyToneState(BlockState st, int x, int y, int z) {
        Block[][] t = skyToneBlocks;
        if (t == null) {
            String[] names = {"labyrinth_cream_brick", "labyrinth_dusk_brick", "labyrinth_rose_brick", "labyrinth_blush_brick"};
            Block[][] b = new Block[4][];
            for (int i = 0; i < 4; i++) {
                Block base = opt(names[i], McSlimeBlocks.LABYRINTH_CREAM_BRICK.get());
                b[i] = new Block[]{base, opt(names[i] + "_stairs", McSlimeBlocks.LABYRINTH_CREAM_BRICK_STAIRS.get()),
                        opt(names[i] + "_slab", McSlimeBlocks.LABYRINTH_CREAM_BRICK_SLAB.get()), opt(names[i] + "_wall", McSlimeBlocks.LABYRINTH_CREAM_BRICK_WALL.get())};
            }
            t = skyToneBlocks = b;
        }
        Block blk = st.getBlock();
        for (int role = 0; role < 4; role++) {
            if (blk != t[0][role]) continue;
            Block to = t[skyToneAt(x, y, z)][role];
            return to == blk ? st : to.withPropertiesOf(st);
        }
        return st;
    }

    /** Ground plants (grass, ferns, flowers, carpets) the layout set over a bottom slab, a stair, a wall top or air
     *  would hang in the air (user: GPU草的放置處不要懸空): they are cleared once every block of the chunk is down. */
    static boolean groundPlant(Mat m) {
        return switch (m) {
            case SHORT_GRASS, FERN, PETALS, MOSS_CARPET, FLAME_GRASS, BLUE_FLOWER, PURPLE_FLOWER,
                 FLOWER_YELLOW, FLOWER_WHITE, CORAL_LAND, CORAL_FAN_LAND, ANEMONE_LAND, GLOW_SHROOM_PINK, GLOW_SHROOM_BLUE, LAVA_PLANT, AMBER_TUFT -> true;
            default -> false;
        };
    }

    /** How many floating plants worldgen has cleared since the game started (the dev capture logs it). */
    public static final java.util.concurrent.atomic.AtomicInteger DROPPED_PLANTS = new java.util.concurrent.atomic.AtomicInteger();

    private static void dropFloatingPlants(ChunkAccess chunk, Mat[] mats, int bx, int bz) {
        BlockPos.MutableBlockPos below = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = 1; y < GEN_DEPTH; y++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    Mat m = mats[lx + 16 * (lz + 16 * y)];
                    if (m == null || !groundPlant(m)) continue;
                    below.set(bx + lx, y - 1, bz + lz);
                    if (chunk.getBlockState(below).isFaceSturdy(chunk, below, net.minecraft.core.Direction.UP,
                            net.minecraft.world.level.block.SupportType.CENTER)) continue;
                    chunk.setBlockState(at.set(bx + lx, y, bz + lz), Blocks.AIR.defaultBlockState());
                    DROPPED_PLANTS.incrementAndGet();
                }
            }
        }
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        super.applyBiomeDecoration(level, chunk, structureManager);
        ChunkPos cp = chunk.getPos();
        blockEntities(chunk);
        for (LabyrinthMap.Gordo g : LabyrinthMap.get().gordos())
            if (g.at().getX() >> 4 == cp.x() && g.at().getZ() >> 4 == cp.z()) spawnGordo(level, g.at(), g.species(), g.link(), g.facing());
        // ores, food and hens where SR2 has them
        LabyrinthForagePlacer.decorate(level, cp.x(), cp.z());
    }

    /**
     * The block entities of what {@link #buildTerrain} laid: laying a block into a chunk in the making does not make one, and without it the block
     * neither shows nor does anything until somebody happens to ask for it.
     */
    private static void blockEntities(ChunkAccess chunk) {
        int bx = chunk.getPos().getMinBlockX(), bz = chunk.getPos().getMinBlockZ();
        var sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            var section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(BlockState::hasBlockEntity)) continue;
            int by = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                if (section.getBlockState(x, y, z).hasBlockEntity()) chunk.setBlockEntityNbt(entityTag("DUMMY", bx + x, by + y, bz + z, new CompoundTag()));   // as WorldGenRegion: made when the chunk is done
        }
        LabyrinthMap.get().data(chunk.getPos().x(), chunk.getPos().z(), (at, data) -> {
            BlockState state = chunk.getBlockState(at);   // a later building may have taken its place
            BlockEntity be = state.getBlock() instanceof EntityBlock b ? b.newBlockEntity(at, state) : null;
            if (be != null) chunk.setBlockEntityNbt(entityTag(String.valueOf(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())), at.getX(), at.getY(), at.getZ(), data.copy()));
        });
    }

    private static CompoundTag entityTag(String id, int x, int y, int z, CompoundTag tag) {
        tag.putString("id", id);
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        return tag;
    }

    /**
     * Places one mechanism block and configures its block entity. {@code solved}: put projectors at their
     * solution facing (used by tests); worldgen leaves them turned the wrong way for the player.
     */
    public static void placeMech(LevelAccessor level, BlockPos pos, Mech m, boolean solved) {
        if (m.kind() == LabyrinthLayout.MechKind.GORDO) { spawnGordo(level, pos, m); return; }
        if (m.kind() == LabyrinthLayout.MechKind.GIGI) { spawnGigi(level, pos, m); return; }
        BlockState st = switch (m.kind()) {
            case LIGHT_SOURCE -> McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, dir(m.facing()));
            case PROJECTOR -> McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState()
                    .setValue(RadiantProjectorBlock.FACING, dir(solved && m.solution() != null ? m.solution() : m.facing()))
                    .setValue(RadiantProjectorBlock.AIM_UP, "up".equals(m.data()));   // L6: the deck chain's last throws the beam up
            case ORB -> McSlimeBlocks.LIGHT_ORB.get().defaultBlockState();
            case PLORT_DOOR -> McSlimeBlocks.PLORT_DOOR.get().defaultBlockState().setValue(PlortDoorBlock.AXIS, dir(m.facing()).getAxis());
            // L6's Sky doors carry their cell of an arched door picture ("<sr2|temple|gem>:<part>", the prefix picks the
            // picture: the Strand court's temple and gem doors have their own) and run along their facing
            case SUNDIAL_DOOR -> com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.ofData(m.data()) != null
                    ? McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get().defaultBlockState()
                        .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.PART, com.pryuan.mcslime.block.ShadowSundialDoorBlock.partOfData(m.data()))
                        .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.STYLE, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.ofData(m.data()))
                        .setValue(com.pryuan.mcslime.block.ShadowSundialDoorBlock.AXIS, dir(m.facing()).getAxis())
                    : McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get().defaultBlockState();
            case UNSTABLE_WALL -> McSlimeBlocks.UNSTABLE_WALL.get().defaultBlockState();
            case STABILIZING_GATE -> McSlimeBlocks.STABILIZING_GATE.get().defaultBlockState();
            case TREASURE_POD -> McSlimeBlocks.TREASURE_POD.get().defaultBlockState().setValue(TreasurePodBlock.FACING, dir(m.facing()));
            case HARMONIZER -> harmonizer(m.id()).defaultBlockState();
            case CONDUIT -> McSlimeBlocks.ENERGY_CONDUIT.get().defaultBlockState();
            case CONSOLE -> McSlimeBlocks.PRISMA_CORE_CONSOLE.get().defaultBlockState();
            // a statue with no door is a decoration (L6's avenue): it stands fed and lit
            case PLORT_STATUE -> McSlimeBlocks.PLORT_STATUE.get().defaultBlockState().setValue(PlortStatueBlock.FACING, dir(m.facing()))
                    .setValue(PlortStatueBlock.ACTIVATED, m.id().isEmpty());
            case RETURN_PAD -> McSlimeBlocks.STORY_PORTAL.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.StoryPortalBlock.PART, padPart(m.data()));
            case GORDO -> throw new IllegalStateException("a Gordo is an entity");
            case GIGI -> throw new IllegalStateException("Gigi is an entity");
            // SR2's Shadow Plort collector: the middle of its 3 x 3 x 3, its dial along its facing
            case SHADOW_COLLECTOR -> McSlimeBlocks.SHADOW_PLORT_COLLECTOR.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.ShadowPlortCollectorBlock.FACING, dir(m.facing()));
            // L6: a cell of the Sky's wheel window door, bronze or a pane of the Sky's glass
            case WHEEL_DOOR -> McSlimeBlocks.LABYRINTH_WHEEL_DOOR.get().defaultBlockState()
                    .setValue(com.pryuan.mcslime.block.LabyrinthWheelDoorBlock.GLASS, "glass".equals(m.data()));
        };
        level.setBlock(pos, st, 2);
        // worldgen setBlock skips onPlace, so the 2-tall Prisma devices get their invisible upper half here
        if (st.getBlock() instanceof com.pryuan.mcslime.block.TallPrismaDevice && level.getBlockState(pos.above()).isAir())
            level.setBlock(pos.above(), McSlimeBlocks.PRISMA_UPPER.get().defaultBlockState(), 2);
        var be = level.getBlockEntity(pos);
        if (be instanceof LightOrbBlockEntity orb) orb.setGateId(m.id());
        else if (be instanceof PlortDoorBlockEntity door) {
            door.setGateId(m.id());
            door.setSize(PlortDoorBlockEntity.LABYRINTH_SIZE, PlortDoorBlockEntity.LABYRINTH_SIZE);
        }
        else if (be instanceof ShadowSundialDoorBlockEntity sundial) sundial.configure(m.id(), m.count());
        else if (be instanceof com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity collector) collector.configure(m.id(), m.count(), m.data());
        else if (be instanceof com.pryuan.mcslime.block.LabyrinthWheelDoorBlockEntity wheel) wheel.setGateId(m.id());   // L6
        else if (be instanceof PlortStatueBlockEntity statue) {
            // data: species|part|part1,part2,...
            String[] d = m.data().split("\\|", -1);
            statue.configure(d[0], m.id(), d.length > 1 ? d[1] : d[0],
                    d.length > 2 ? new java.util.LinkedHashSet<>(java.util.Arrays.asList(d[2].split(","))) : java.util.Set.of());
            // data's fourth field, when there: how big the statue is drawn (L6's avenue)
            if (d.length > 3 && !d[3].isEmpty()) statue.setScale(Float.parseFloat(d[3]));
            // fifth: drawn this far forward (blocks); sixth "lava": lava pours from its mouth (the Lava arrival cave's)
            if (d.length > 4 && !d[4].isEmpty()) statue.setShift(Float.parseFloat(d[4]));
            if (d.length > 5) statue.setPours("lava".equals(d[5]));
            // seventh: degrees it leans forward
            if (d.length > 6 && !d[6].isEmpty()) statue.setTilt(Float.parseFloat(d[6]));
        }
        else if (be instanceof com.pryuan.mcslime.block.StoryPortalBlockEntity pad) {
            // a Gordo's hidden return pad (#79 type B): home to the spawn plateau once the Gordo's link is set
            String[] d = m.data().split("\\|", -1);
            pad.configure(d.length > 1 ? d[1] : "", m.id(), "", "minecraft:overworld",
                    new BlockPos(0, com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.CONSERVATORY_PLATEAU_Y + 1, 0));
            pad.setHidden(true);
        }
        if (be != null) be.setChanged();
    }

    /** The 3 x 3 part of a return pad cell from its data's leading "dx,dz". */
    static com.pryuan.mcslime.block.StoryPortalBlock.Part padPart(String data) {
        String[] d = data.split("\\|", -1)[0].split(",");
        return com.pryuan.mcslime.block.LabyrinthWarpPadBlock.partOf(Integer.parseInt(d[0].trim()), Integer.parseInt(d[1].trim()));
    }

    /** The Gordo sitting on a hidden return pad (L6): spawned with its chunk, its species and link set, facing its way in. */
    private static void spawnGordo(LevelAccessor level, BlockPos pos, Mech m) {
        spawnGordo(level, pos, com.pryuan.mcslime.slime.SlimeSpecies.byId(m.data()), m.id(), dir(m.facing()));
    }

    private static void spawnGordo(LevelAccessor level, BlockPos pos, com.pryuan.mcslime.slime.SlimeSpecies species, String link, Direction facing) {
        if (!(level instanceof net.minecraft.world.level.ServerLevelAccessor sla)) return;
        var g = com.pryuan.mcslime.registry.McSlimeEntities.GORDO_SLIME.get().create(sla.getLevel(), net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if (g == null) return;
        g.setSpecies(species);
        g.setLinkId(link);
        float yaw = facing.toYRot();
        g.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        g.setYRot(yaw);
        g.setYBodyRot(yaw);
        g.setYHeadRot(yaw);
        level.addFreshEntity(g);
    }

    /** Gigi, the holographic guardian in the Prisma Core: spawned with her chunk beside the console dais. */
    private static void spawnGigi(LevelAccessor level, BlockPos pos, Mech m) {
        if (!(level instanceof net.minecraft.world.level.ServerLevelAccessor sla)) return;
        var g = com.pryuan.mcslime.registry.McSlimeEntities.GIGI.get().create(sla.getLevel(), net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if (g == null) return;
        g.setPersistenceRequired();
        float yaw = dir(m.facing()).toYRot();
        g.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        g.setYRot(yaw);
        g.setYBodyRot(yaw);
        g.setYHeadRot(yaw);
        level.addFreshEntity(g);
    }

    public static Block harmonizer(String color) {
        return switch (color) {
            case "gold" -> McSlimeBlocks.HARMONIZER_GOLD.get();
            case "blue" -> McSlimeBlocks.HARMONIZER_BLUE.get();
            case "red" -> McSlimeBlocks.HARMONIZER_RED.get();
            case "violet" -> McSlimeBlocks.HARMONIZER_VIOLET.get();
            default -> McSlimeBlocks.HARMONIZER_EMERALD.get();
        };
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        // Spawning handled via biome spawn tables & dedicated labyrinth managers
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        BlockState[] col = column(x, z);
        for (int y = GEN_DEPTH - 1; y >= 0; y--) if (type.isOpaque().test(col[y])) return y + 1;
        return MIN_Y;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        return new NoiseColumn(MIN_Y, column(x, z));
    }

    private static BlockState[] column(int x, int z) {
        BlockState[] out = new BlockState[GEN_DEPTH];
        java.util.Arrays.fill(out, Blocks.AIR.defaultBlockState());
        LabyrinthMap.get().blocks(x >> 4, z >> 4, (bx, y, bz, state) -> {
            if (bx == x && bz == z) out[y] = state;
        });
        return out;
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos, SamplerContext context) {
        ResourceKey<Biome> z = LabyrinthBiomeSource.biomeKey(LabyrinthZones.at(pos.getX(), pos.getY(), pos.getZ()));
        info.add("Grey Labyrinth Subzone: " + z.identifier().getPath());
    }
}
