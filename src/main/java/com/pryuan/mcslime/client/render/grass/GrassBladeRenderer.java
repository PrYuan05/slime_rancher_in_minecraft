package com.pryuan.mcslime.client.render.grass;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.McSlimeClientConfig;
import com.pryuan.mcslime.client.color.RainbowGrassColor;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.PrepareRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * GPU grass blades on the Rainbow Fields (and on Ember Valley's and Starlight Strand's grass blocks, in their own
 * colours): rounded, wind-swayed leaves in patches over the grass blocks, and
 * the rainbow short / tall grass plants drawn as tufts of the same leaves (short tufts are plump, tall tufts long
 * and bowing; see {@link GrassTuftModels} for the sprite fallback when the blades are off).
 *
 * <p>Three stages, each kept off the per-frame hot path:
 * <ol>
 *   <li><b>Section scan (chunk build threads).</b> Whenever vanilla queues a section for (re)building, the
 *       {@link AddSectionGeometryEvent} hook adds a callback that walks the section on the build thread and keeps
 *       a compact list of rainbow grass tops with open air above them and of rainbow grass plants, with their light.
 *       Nothing is added to the vanilla mesh. Block changes and light updates rebuild sections, so the list is
 *       always current.</li>
 *   <li><b>Instance upload ({@link PrepareRenderBuffersEvent}).</b> Sections near the camera get one GPU buffer of
 *       blade records ({@link GrassBladePipeline#BLADE_INSTANCE}): the ground blades, then the tufts. Rebuilt only
 *       when the scan or a setting changes, a few sections per frame at most. Far sections are freed.</li>
 *   <li><b>Draw ({@link RenderLevelStageEvent.AfterOpaqueBlocks}).</b> Instanced draws per visible section inside
 *       the solid terrain pass, so blades share terrain's depth buffer, lightmap and fog. Shape, wind, the
 *       root-to-tip gradient and the distance thinning are all in {@code grass_blades.vsh}.</li>
 * </ol>
 */
public final class GrassBladeRenderer {
    /** Scan entry kinds (bits 12-13 of the local index). */
    private static final int KIND_GROUND = 0, KIND_SHORT_TUFT = 1, KIND_TALL_TUFT = 2, KIND_ISLE_TUFT = 3;

    /** Section scans, keyed by {@link SectionPos#asLong}. Written by build threads, read on the render thread. */
    private static final Map<Long, SectionGrass> SCANS = new ConcurrentHashMap<>();
    private static final AtomicLong SCAN_VERSION = new AtomicLong();
    /** Uploaded blade buffers, render thread only. */
    private static final Long2ObjectOpenHashMap<SectionMesh> MESHES = new Long2ObjectOpenHashMap<>();

    /** Upload budget per frame (sections / blades), so walking into a new meadow never hitches. */
    private static final int MAX_SECTION_UPLOADS_PER_FRAME = 6;
    private static final int MAX_BLADE_UPLOADS_PER_FRAME = 48_000;
    /** Ground blades still standing at the radius, as a share of the full density; tufts keep more. */
    private static final float GROUND_FAR_KEEP = 0.35F, TUFT_FAR_KEEP = 0.7F;
    /** Tufts replace the plants' sprites, so they reach further than the ground blades. */
    private static final int TUFT_EXTRA_RADIUS = 40, TUFT_MIN_RADIUS = 64;
    private static final int SHORT_TUFT_BLADES = 20, TALL_TUFT_BLADES = 18, ISLE_TUFT_BLADES = 32, DENSE_TUFT_BLADES = 52;
    /** A tuft's roots reach this close to its block's edges, so neighbouring tufts meet. */
    private static final float TUFT_EDGE = 0.03F;
    private static final float WIND = 1.0F;
    private static final float ROOT_SHADE = 0.75F;

    private static GpuBuffer indexBuffer;
    private static ClientLevel meshLevel;
    /** Whether the plant sprites are currently hidden; chunk meshes are rebuilt when this flips. */
    private static volatile boolean tuftsActive = true;
    private static long lastStatsLog;
    private static int lastDrawnSections, lastDrawnBlades;

    private static final boolean LOG_STATS = !System.getProperty("mcslime.captureStage",
            System.getenv().getOrDefault("MCSLIME_CAPTURE_STAGE", "")).isEmpty();

    private GrassBladeRenderer() {}

    /**
     * Grass of one section: local index {@code x | z << 4 | y << 8 | kind << 12} (y is the grass block for ground
     * entries, the plant's own block for tufts) and the packed light the blades stand in.
     */
    private record SectionGrass(long version, int originX, int originY, int originZ, short[] local, int[] light, byte[] mat, int[] tint, byte[] walls, boolean lab) {}

    /**
     * Ground-blade materials: index into {@link #groundBlocks()}. Rainbow grass (0) takes its colour from
     * {@link RainbowGrassColor}; the other islands' grass blocks pick one of three tones of their own grass top per
     * blade (Ember Valley amber / teal, Starlight Strand pink / blue).
     */
    private static final int[][] MAT_TONES = {
            null,
            {0x933618, 0xA35224, 0xB37138},   // ember_grass
            {0x1D8A93, 0x29A39F, 0x3DB3A3},   // ember_teal_grass
            {0xC04A92, 0xCD5892, 0xDA6C98},   // starlight_pink_grass
            {0x337AC0, 0x4097CD, 0x56B4DA},   // starlight_blue_grass
            {0xA84449, 0xB95055, 0xCB675E},   // ruby_grass_block (Powderfall thaw)
            {0x388A84, 0x469E8F, 0x57B29B},   // ember_teal_tuft   (6)
            {0xB8943F, 0xC9A656, 0xE6D17C},   // ev_amber_tuft     (7)
            {0xD0649F, 0xE27FB8, 0xF3AED3},   // ss_pink_tuft      (8)
            {0x5C96D6, 0x78B0EA, 0xA9D6F6},   // ss_blue_tuft      (9)
            {0xD6AE52, 0xE8C266, 0xF6DF98},   // ss_dune_tuft      (10)
            null,                             // BIOME_MAT         (11)
            // Grey Labyrinth grounds (user: 在這個dimension GPU草要修顏色與茂密度): each in its own block's top, a
            // touch brighter, so the blades read as the moss grown up rather than a different plant
            // the Sky's blades in the moss block's own deep teal, not a brighter mint (user: 跟牆頂苔方塊一樣的深青綠。
            // 現在草葉比苔方塊亮，偏薄荷色): the texture's three middle tones
            {0x2B656B, 0x378080, 0x41918B},   // labyrinth_teal_moss (Impossible Sky, SR2's blue-teal grass)  (12)
            {0x5E4C98, 0x6E5AAA, 0x8670BE},   // labyrinth_lilac_moss (Waterworks)                            (13)
            {0x8445B2, 0x9A52C2, 0xB466D2},   // dream_grass_block (Dream Land)                               (14)
            {0x4F6A2A, 0x5E7A30, 0x76903A},   // moss_block (Terrarium, Core; Labyrinth only)                 (15)
            // 材質's zone grounds (#110), each in its texture's middle tones
            // brighter than the texture's middle tones: in them the short blades vanished into the moss top and the
            // patch read as a flat carpet (user: 青色草地直接平的用地毯鋪上很假)
            {0x2F7262, 0x3D8A72, 0x52A386},   // labyrinth_terrarium_moss (Terrarium, Core: cool green, not the Sky's teal)  (16)
            {0x4772B2, 0x5288C4, 0x5E9AD1},   // labyrinth_cobalt_grass (the Terrarium's cobalt court, round 2: S -20%)          (17)
    };
    private static final int FIRST_TUFT_MAT = 6;
    /** Vanilla grass and ferns: the biome's grass colour, sampled at scan time. */
    private static final int BIOME_MAT = 11;
    /** First Labyrinth ground material; order = {@link #labyrinthGroundBlocks()}. */
    private static final int LAB_MAT0 = 12;

    /** Grey Labyrinth grounds that grow blades, in the Labyrinth only (vanilla moss stays bare in the overworld). */
    private static Block[] labyrinthGroundBlocks() {
        return new Block[]{McSlimeBlocks.LABYRINTH_TEAL_MOSS.get(), McSlimeBlocks.LABYRINTH_LILAC_MOSS.get(),
                McSlimeBlocks.DREAM_GRASS_BLOCK.get(), Blocks.MOSS_BLOCK,
                McSlimeBlocks.LABYRINTH_TERRARIUM_MOSS.get(), McSlimeBlocks.LABYRINTH_COBALT_GRASS.get()};
    }

    /**
     * Labyrinth moss carpets grow the same blades as their moss (user: 青色草地直接平的用地毯鋪上很假): a carpet is a
     * ground of its own, its blades rooted on the carpet's 1 px top; order matches the moss's index in
     * {@link #labyrinthGroundBlocks()} via {@link #CARPET_GROUND}.
     */
    private static Block[] labyrinthCarpetBlocks() {
        return new Block[]{McSlimeBlocks.LABYRINTH_TEAL_MOSS_CARPET.get(), McSlimeBlocks.LABYRINTH_LILAC_MOSS_CARPET.get(),
                Blocks.MOSS_CARPET, McSlimeBlocks.LABYRINTH_TERRARIUM_MOSS_CARPET.get()};
    }

    /** {@link #labyrinthCarpetBlocks()} index → its moss's index in {@link #labyrinthGroundBlocks()}. */
    private static final int[] CARPET_GROUND = {0, 1, 3, 4};
    /** Flag bit in a scan entry: a carpet ground, its blades rooted 1 px up instead of on a full block's top. */
    private static final int CARPET_BIT = 1 << 14;

    /** The other islands' grass tufts (crossed sprites), drawn as GPU tufts in their own tones; order = MAT_TONES 5.. */
    static Block[] isleTuftBlocks() {
        return new Block[]{McSlimeBlocks.EMBER_TEAL_TUFT.get(), McSlimeBlocks.EV_AMBER_TUFT.get(),
                McSlimeBlocks.SS_PINK_TUFT.get(), McSlimeBlocks.SS_BLUE_TUFT.get(), McSlimeBlocks.SS_DUNE_TUFT.get()};
    }

    private static Block[] groundBlocks() {
        return new Block[]{McSlimeBlocks.RAINBOW_GRASS_BLOCK.get(), McSlimeBlocks.EMBER_GRASS.get(),
                McSlimeBlocks.EMBER_TEAL_GRASS.get(), McSlimeBlocks.STARLIGHT_PINK_GRASS.get(),
                McSlimeBlocks.STARLIGHT_BLUE_GRASS.get(), McSlimeBlocks.RUBY_GRASS_BLOCK.get()};
    }

    /**
     * The Dream Land's petal tufts: drawn as GPU tufts too (user: 夢境上還有用自己材質而非gpu草的（但形狀要變）), in the
     * violet of their own sprite (9949B9 / B759CD / D66CE2), so they keep their look but take the blades' shape.
     */
    static Block[] labyrinthTuftBlocks() {
        return new Block[]{McSlimeBlocks.DREAM_TUFT.get()};
    }

    private static final int DREAM_TUFT_COLOR = 0xB759CD;

    /** Vanilla plants drawn as GPU tufts in the biome's grass colour: short ones, then the double-tall ones. */
    static Block[] vanillaShortPlants() {
        return new Block[]{Blocks.SHORT_GRASS, Blocks.FERN};
    }

    static Block[] vanillaTallPlants() {
        return new Block[]{Blocks.TALL_GRASS, Blocks.LARGE_FERN};
    }

    /** Flowers and mushrooms drawn as GPU plant patches ({@link FlowerPatches}); their models show when the blades are off. */
    static Block[] flowerBlocks() {
        return FlowerPatches.blocks();
    }

    private static final int FLOWER_MAT0 = FlowerPatches.MAT0;

    /** Starlight's pink / blue / dune tufts: thick clumps (user: 要真的比較多草). */
    private static boolean denseTuft(int mat) {
        return mat >= FIRST_TUFT_MAT + 2 && mat <= FIRST_TUFT_MAT + 4;
    }

    private static int groundMaterial(BlockState state, Block[] grounds) {
        for (int m = 0; m < grounds.length; m++) if (state.is(grounds[m])) return m;
        return -1;
    }

    private static final class SectionMesh {
        final GpuBuffer buffer;
        final int groundBlades, tuftBlades;
        final boolean hasGround;
        final long version;
        final int density;
        final int originX, originY, originZ;

        SectionMesh(GpuBuffer buffer, int groundBlades, int tuftBlades, boolean hasGround, long version, int density,
                int originX, int originY, int originZ) {
            this.buffer = buffer;
            this.groundBlades = groundBlades;
            this.tuftBlades = tuftBlades;
            this.hasGround = hasGround;
            this.version = version;
            this.density = density;
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
        }
    }

    // ------------------------------------------------------------------------------------------------ settings

    /** Config, overridable with {@code MCSLIME_GRASS_BLADES=0/1} or {@code -Dmcslime.grassBlades} for A/B captures. */
    public static boolean enabled() {
        String override = System.getProperty("mcslime.grassBlades", System.getenv().getOrDefault("MCSLIME_GRASS_BLADES", ""));
        if ("0".equals(override) || "off".equalsIgnoreCase(override) || "false".equalsIgnoreCase(override)) return false;
        if ("1".equals(override) || "on".equalsIgnoreCase(override) || "true".equalsIgnoreCase(override)) return true;
        try {
            return McSlimeClientConfig.GRASS_BLADES.get();
        } catch (IllegalStateException notLoaded) {
            return McSlimeClientConfig.GRASS_BLADES.getDefault();
        }
    }

    /** Read by {@link GrassTuftModels} on chunk build threads. */
    static boolean tuftsActive() {
        return tuftsActive;
    }

    private static int density() {
        try {
            return McSlimeClientConfig.GRASS_BLADE_DENSITY.get();
        } catch (IllegalStateException notLoaded) {
            return McSlimeClientConfig.GRASS_BLADE_DENSITY.getDefault();
        }
    }

    private static int radius() {
        try {
            return McSlimeClientConfig.GRASS_BLADE_RADIUS.get();
        } catch (IllegalStateException notLoaded) {
            return McSlimeClientConfig.GRASS_BLADE_RADIUS.getDefault();
        }
    }

    private static int tuftRadius(int radius) {
        return Math.max(TUFT_MIN_RADIUS, radius + TUFT_EXTRA_RADIUS);
    }

    // ------------------------------------------------------------------------------------------------ 1. scan

    /** Main thread, once per section queued for building: decide cheaply whether to scan it on the build thread. */
    public static void onAddSectionGeometry(AddSectionGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = event.getLevel();
        if (level != mc.level) return;   // e.g. a guidebook's private level
        BlockPos origin = event.getSectionOrigin();
        int sx = SectionPos.blockToSectionCoord(origin.getX());
        int sy = SectionPos.blockToSectionCoord(origin.getY());
        int sz = SectionPos.blockToSectionCoord(origin.getZ());
        long key = SectionPos.asLong(sx, sy, sz);
        int index = level.getSectionIndexFromSectionY(sy);
        if (index < 0 || index >= level.getSectionsCount()) return;
        LevelChunk chunk = level.getChunk(sx, sz);
        LevelChunkSection section = chunk.getSection(index);
        boolean lab = level.dimension() == com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL;
        Block[] grounds = groundBlocks();
        Block[] labGrounds = lab ? labyrinthGroundBlocks() : new Block[0];
        Block[] labCarpets = lab ? labyrinthCarpetBlocks() : new Block[0];
        Block[] isleTufts = isleTuftBlocks();
        Block[] labTufts = labyrinthTuftBlocks();
        Block[] vShort = vanillaShortPlants(), vTall = vanillaTallPlants();
        Block[] flowers = flowerBlocks();
        Block shortGrass = McSlimeBlocks.RAINBOW_SHORT_GRASS.get();
        Block tallGrass = McSlimeBlocks.RAINBOW_TALL_GRASS.get();
        // palette check: no grass block or rainbow plant in this section, nothing to scan
        if (section.hasOnlyAir() || !section.maybeHas(state -> groundMaterial(state, grounds) >= 0 || groundMaterial(state, labGrounds) >= 0 || groundMaterial(state, labCarpets) >= 0 || groundMaterial(state, isleTufts) >= 0 || groundMaterial(state, labTufts) >= 0
                || groundMaterial(state, vShort) >= 0 || groundMaterial(state, vTall) >= 0 || groundMaterial(state, flowers) >= 0
                || state.is(shortGrass) || state.is(tallGrass))) {
            SCANS.remove(key);
            return;
        }
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        event.addRenderer(context -> scan(key, ox, oy, oz, context.getRegion(), lab, grounds, labGrounds, labCarpets, isleTufts, labTufts, vShort, vTall, flowers, shortGrass, tallGrass));
    }

    /** Build thread: grass tops with open air above, rainbow grass plants, and the light they stand in. */
    private static void scan(long key, int ox, int oy, int oz, BlockAndTintGetter region, boolean lab, Block[] grounds, Block[] labGrounds, Block[] labCarpets, Block[] isleTufts, Block[] labTufts, Block[] vShort, Block[] vTall, Block[] flowers,
                             Block shortGrass, Block tallGrass) {
        short[] local = new short[64];
        int[] light = new int[64];
        byte[] mats = new byte[64];
        byte[] walls = new byte[64];
        int[] tints = new int[64];
        int n = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos above = new BlockPos.MutableBlockPos();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    pos.set(ox + x, oy + y, oz + z);
                    BlockState state = region.getBlockState(pos);
                    int kind;
                    int packedLight;
                    int fixedTint = -1;
                    int flags = 0;
                    int mat = groundMaterial(state, grounds);
                    if (mat < 0 && groundMaterial(state, labGrounds) >= 0) mat = LAB_MAT0 + groundMaterial(state, labGrounds);
                    if (mat < 0 && groundMaterial(state, labCarpets) >= 0) {
                        mat = LAB_MAT0 + CARPET_GROUND[groundMaterial(state, labCarpets)];
                        flags = CARPET_BIT;
                    }
                    if (mat >= 0) {
                        above.set(ox + x, oy + y + 1, oz + z);
                        BlockState up = region.getBlockState(above);
                        if (up.is(shortGrass) || up.is(tallGrass) || groundMaterial(up, isleTufts) >= 0 || groundMaterial(up, labTufts) >= 0
                                || groundMaterial(up, vShort) >= 0 || groundMaterial(up, vTall) >= 0
                                || groundMaterial(up, flowers) >= 0 || !canGrowUnder(up)) continue;   // a tuft stands there
                        kind = KIND_GROUND;
                        packedLight = LightCoordsUtil.getLightCoords(region, above);
                    } else if (groundMaterial(state, isleTufts) >= 0) {
                        mat = FIRST_TUFT_MAT + groundMaterial(state, isleTufts);
                        kind = KIND_ISLE_TUFT;
                        packedLight = LightCoordsUtil.getLightCoords(region, pos);
                    } else if (groundMaterial(state, labTufts) >= 0) {
                        mat = BIOME_MAT;   // one colour, three shades per blade, like vanilla grass
                        fixedTint = DREAM_TUFT_COLOR;
                        kind = KIND_ISLE_TUFT;
                        packedLight = LightCoordsUtil.getLightCoords(region, pos);
                    } else if (groundMaterial(state, flowers) >= 0) {
                        mat = FlowerPatches.material(groundMaterial(state, flowers), state);
                        kind = KIND_ISLE_TUFT;
                        packedLight = LightCoordsUtil.getLightCoords(region, pos);
                    } else if (groundMaterial(state, vShort) >= 0) {
                        mat = BIOME_MAT;
                        kind = KIND_ISLE_TUFT;
                        packedLight = LightCoordsUtil.getLightCoords(region, pos);
                    } else if (groundMaterial(state, vTall) >= 0 && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER) {
                        mat = BIOME_MAT;
                        kind = KIND_TALL_TUFT;
                        packedLight = LightCoordsUtil.getLightCoords(region, pos);
                    } else if (state.is(shortGrass)) {
                        mat = 0;
                        kind = KIND_SHORT_TUFT;
                        packedLight = LightCoordsUtil.getLightCoords(region, pos);
                    } else if (state.is(tallGrass) && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER) {
                        mat = 0;
                        kind = KIND_TALL_TUFT;
                        packedLight = LightCoordsUtil.getLightCoords(region, pos);
                    } else {
                        continue;
                    }
                    // a plant's tuft stands on the block under it: over air, a bottom slab, a stair or a wall
                    // top it would hang in the air (user: GPU草的放置處不要懸空), so it is left out
                    if (kind != KIND_GROUND && !standsOnSolidTop(region, above.set(ox + x, oy + y - 1, oz + z))) continue;
                    if (n == local.length) {
                        local = Arrays.copyOf(local, n * 2);
                        light = Arrays.copyOf(light, n * 2);
                        mats = Arrays.copyOf(mats, n * 2);
                        tints = Arrays.copyOf(tints, n * 2);
                        walls = Arrays.copyOf(walls, n * 2);
                    }
                    // in the Labyrinth the rainbow grass is the zone's own grass (user: GPU草也修改一下已有的草 讓他也符合),
                    // so its blades take the zone's biome grass colour, as its block top does (RainbowGrassColor)
                    tints[n] = fixedTint >= 0 ? fixedTint
                            : mat == 0 && lab ? BiomeColors.getAverageGrassColor(region, pos)
                            : mat != BIOME_MAT ? 0
                            : lab ? labyrinthTuftColor(region, pos, labGrounds) : BiomeColors.getAverageGrassColor(region, pos);
                    local[n] = (short) (x | z << 4 | y << 8 | kind << 12 | flags);
                    light[n] = packedLight;
                    mats[n] = (byte) mat;
                    // the sides its leaves must not lean through: a solid block beside them (a raised block next to a
                    // lower lawn; user 12/19: 草葉從方塊側面長出來)
                    walls[n] = (byte) wallSides(region, ox + x, kind == KIND_GROUND ? oy + y + 1 : oy + y, oz + z, kind == KIND_TALL_TUFT);
                    n++;
                }
            }
        }
        if (n == 0) {
            SCANS.remove(key);
        } else {
            SCANS.put(key, new SectionGrass(SCAN_VERSION.incrementAndGet(), ox, oy, oz,
                    Arrays.copyOf(local, n), Arrays.copyOf(light, n), Arrays.copyOf(mats, n), Arrays.copyOf(tints, n), Arrays.copyOf(walls, n), lab));
        }
    }

    /**
     * A Labyrinth grass or fern tuft in the colour of the ground it grows from (a little brighter), so tufts on the
     * Sky's teal moss are teal, not the olive of a vanilla biome tint; on any other ground, the zone's biome colour.
     */
    private static int labyrinthTuftColor(BlockAndTintGetter region, BlockPos plant, Block[] labGrounds) {
        BlockPos below = plant.below();
        BlockState ground = region.getBlockState(below);
        int m = groundMaterial(ground, labGrounds);
        int base;
        if (m >= 0) base = MAT_TONES[LAB_MAT0 + m][1];
        else return BiomeColors.getAverageGrassColor(region, plant);   // rainbow grass too: in the Labyrinth it is the zone's grass
        if (m == 0) return base;   // the Sky's teal: exactly the moss block's, no brighter
        return clamp255(((base >> 16) & 255) * 1.08F) << 16 | clamp255(((base >> 8) & 255) * 1.08F) << 8 | clamp255((base & 255) * 1.08F);
    }

    /** Bit 0 -x, 1 +x, 2 -z, 3 +z: the neighbour at {@code y} (and, for a tall plant, one above) has a collision shape. */
    private static int wallSides(BlockGetter region, int x, int y, int z, boolean tall) {
        int bits = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int[][] d = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int k = 0; k < 4; k++) {
            for (int dy = 0; dy <= (tall ? 1 : 0); dy++) {
                p.set(x + d[k][0], y + dy, z + d[k][1]);
                if (!region.getBlockState(p).getCollisionShape(region, p).isEmpty()) { bits |= 1 << k; break; }
            }
        }
        return bits;
    }

    /** The block at {@code below} has a top face a tuft's roots can sit on, flush with the plant's own block. */
    static boolean standsOnSolidTop(BlockGetter region, BlockPos below) {
        return region.getBlockState(below).isFaceSturdy(region, below, Direction.UP, SupportType.CENTER);
    }

    /** Blades need open air (or a plant they can grow through); never water, snow or a block. */
    private static boolean canGrowUnder(BlockState above) {
        if (above.isAir()) return true;
        return above.canBeReplaced() && above.getFluidState().isEmpty() && !above.is(Blocks.SNOW);
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        int cx = event.getChunk().getPos().x(), cz = event.getChunk().getPos().z();
        SCANS.keySet().removeIf(key -> SectionPos.x(key) == cx && SectionPos.z(key) == cz);
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        SCANS.clear();
        freeMeshes();
    }

    /** Between frames: when the blades are switched on or off, the plants' sprites go (or come back) with them. */
    public static void onClientTick(ClientTickEvent.Post event) {
        boolean on = enabled();
        if (on == tuftsActive) return;
        tuftsActive = on;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) mc.levelExtractor.allChanged();   // rebuild the chunk meshes once
    }

    // ------------------------------------------------------------------------------------------------ 2. upload

    /** Before the frame's render passes open: free far meshes, upload a few near ones. */
    public static void onPrepareRenderBuffers(PrepareRenderBuffersEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !tuftsActive) {
            if (!MESHES.isEmpty()) freeMeshes();
            return;
        }
        if (level != meshLevel) {
            freeMeshes();
            meshLevel = level;
        }
        if (indexBuffer == null) {
            int bytes = (GrassBladePipeline.BLADE_INDICES.length * 2 + 3) & ~3;
            ByteBuffer data = MemoryUtil.memAlloc(bytes);
            try {
                for (short i : GrassBladePipeline.BLADE_INDICES) data.putShort(i);
                while (data.position() < bytes) data.putShort((short) 0);
                data.flip();
                indexBuffer = RenderSystem.getDevice().createBuffer(() -> "mcslime grass blade indices", GpuBuffer.USAGE_INDEX, data);
            } finally {
                MemoryUtil.memFree(data);
            }
        }

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        int radius = radius();
        int density = density();
        double groundBuild = radius + 12.0;
        double build = tuftRadius(radius) + 12.0, keep = build + 12.0;

        // free meshes that went far away or whose section no longer has grass
        var it = MESHES.long2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Long2ObjectMap.Entry<SectionMesh> e = it.next();
            SectionMesh m = e.getValue();
            if (!SCANS.containsKey(e.getLongKey()) || horizontalDistance(cam, m.originX, m.originZ) > keep) {
                m.buffer.close();
                it.remove();
            }
        }

        // (re)upload the nearest stale sections: changed scan or density, or ground blades now in range
        List<SectionGrass> stale = new ArrayList<>();
        for (Map.Entry<Long, SectionGrass> e : SCANS.entrySet()) {
            SectionGrass g = e.getValue();
            double d = horizontalDistance(cam, g.originX, g.originZ);
            if (d > build) continue;
            if (Math.abs(g.originY + 8 - cam.y) > build + 8) continue;
            SectionMesh m = MESHES.get(e.getKey().longValue());
            if (m == null || m.version != g.version || m.density != density || (!m.hasGround && d <= groundBuild)) stale.add(g);
        }
        if (stale.isEmpty()) return;
        stale.sort(Comparator.comparingDouble(g -> horizontalDistance(cam, g.originX, g.originZ)));
        int sections = 0, blades = 0;
        for (SectionGrass g : stale) {
            if (sections >= MAX_SECTION_UPLOADS_PER_FRAME || blades >= MAX_BLADE_UPLOADS_PER_FRAME) break;
            long key = SectionPos.asLong(SectionPos.blockToSectionCoord(g.originX), SectionPos.blockToSectionCoord(g.originY),
                    SectionPos.blockToSectionCoord(g.originZ));
            SectionMesh old = MESHES.remove(key);
            if (old != null) old.buffer.close();
            boolean withGround = horizontalDistance(cam, g.originX, g.originZ) <= groundBuild;
            SectionMesh mesh = upload(g, density, withGround);
            if (mesh != null) {
                MESHES.put(key, mesh);
                blades += mesh.groundBlades + mesh.tuftBlades;
            }
            sections++;
        }
    }

    /**
     * Lay out the section's blades, deterministically from world position: the ground blades (patchy, a few
     * per grass top where the patch is thick) first, then the tufts.
     */
    private static SectionMesh upload(SectionGrass g, int density, boolean withGround) {
        // count first, so the buffer is exactly sized
        int[] perEntry = new int[g.local.length];
        int ground = 0, tufts = 0;
        for (int i = 0; i < g.local.length; i++) {
            int lx = g.local[i] & 15, lz = (g.local[i] >> 4) & 15, kind = (g.local[i] >> 12) & 3;
            int wx = g.originX + lx, wz = g.originZ + lz;
            switch (kind) {
                case KIND_GROUND -> {
                    if (!withGround) continue;
                    perEntry[i] = groundBladesAt(wx, wz, density, g.lab);
                    ground += perEntry[i];
                }
                case KIND_SHORT_TUFT -> { perEntry[i] = SHORT_TUFT_BLADES; tufts += perEntry[i]; }
                case KIND_ISLE_TUFT -> { perEntry[i] = g.mat[i] >= FLOWER_MAT0 ? FlowerPatches.count(g.mat[i], wx, g.originY + ((g.local[i] >> 8) & 15), wz) : denseTuft(g.mat[i]) || g.lab ? DENSE_TUFT_BLADES : ISLE_TUFT_BLADES; tufts += perEntry[i]; }
                default -> { perEntry[i] = TALL_TUFT_BLADES; tufts += perEntry[i]; }
            }
        }
        if (ground + tufts == 0) return null;
        // which entry sits at each cell of the section, so a ground blade near a block edge can take the colour of the
        // ground (or tuft) next door: two grounds meet in a soft seam, not a ruled line (user: 鈷藍草...直接突破的連接到旁邊草地有點不好看)
        short[] at = new short[4096];
        Arrays.fill(at, (short) -1);
        for (int i = 0; i < g.local.length; i++) at[g.local[i] & 0xFFF] = (short) i;
        ByteBuffer data = MemoryUtil.memAlloc((ground + tufts) * GrassBladePipeline.INSTANCE_BYTES);
        try {
            for (int pass = 0; pass < 2; pass++) {   // 0: ground blades, 1: tufts
                for (int i = 0; i < g.local.length; i++) {
                    int kind = (g.local[i] >> 12) & 3;
                    if ((kind == KIND_GROUND) != (pass == 0) || perEntry[i] == 0) continue;
                    int lx = g.local[i] & 15, lz = (g.local[i] >> 4) & 15, ly = (g.local[i] >> 8) & 15;
                    int wx = g.originX + lx, wy = g.originY + ly, wz = g.originZ + lz;
                    int mat = g.mat[i];
                    int tint = mat == 0 ? RainbowGrassColor.sampleColor(wx, wz) : 0;
                    int light = g.light[i];
                    short lu = (short) (light & 0xFFFF), lv = (short) ((light >>> 16) & 0xFFFF);
                    if (mat >= FLOWER_MAT0) {
                        FlowerPatches.write(data, mat, lx, ly, lz, wx, wy, wz, lu, lv);
                        continue;
                    }
                    for (int b = 0; b < perEntry[i]; b++) {
                        long h = mix(wx, wy, wz, b + kind * 4096);
                        float fx, fz, len, yaw;
                        if (kind == KIND_GROUND) {
                            fx = 0.05F + 0.90F * unit(h, 0);
                            fz = 0.05F + 0.90F * unit(h, 1);
                            yaw = unit(h, 3) * (float) (Math.PI * 2.0);
                            float clump = 0.8F + 0.4F * smoothNoise((wx + fx) / 4.5F, (wz + fz) / 4.5F);
                            float r = unit(h, 4);
                            len = (0.15F + 0.24F * r * r) * clump;   // short, plump leaves
                        } else if (kind == KIND_ISLE_TUFT) {
                            // one clump over the whole block (user: 每個gpu草也要減少每個方塊間的草的距離現在都聚在中間):
                            // roots spread edge to edge, the middle leaves tallest, the outer ones shorter and leaning
                            // out over the next block, so neighbouring tufts close up into one bed with no gaps
                            fx = TUFT_EDGE + (1.0F - 2.0F * TUFT_EDGE) * unit(h, 0);
                            fz = TUFT_EDGE + (1.0F - 2.0F * TUFT_EDGE) * unit(h, 1);
                            float dx = fx - 0.5F, dz = fz - 0.5F;
                            float rr = Math.min(1.0F, (float) Math.sqrt(dx * dx + dz * dz) / 0.68F);
                            yaw = (float) Math.atan2(dz, dx) + (unit(h, 3) - 0.5F) * 1.2F;
                            float r = unit(h, 4);
                            len = (0.62F + 0.30F * r) * (1.0F - 0.30F * rr);
                            // vanilla short grass and ferns outside the Labyrinth: about vanilla's own height, not a knee-high
                            // bush of broad leaves (user 12/19 playtest: 草出問題了, leaves far too big)
                            if (g.mat[i] == BIOME_MAT && !g.lab) len *= 0.62F;
                        } else {
                            // a tuft's roots spread over the plant's block (one per cell of a jittered grid, so
                            // they never bunch on one point), a margin of bare ground left round the edge; each
                            // leaf leans away from the block's middle, give or take
                            int cells = (int) Math.ceil(Math.sqrt(perEntry[i]));
                            int cell = (b * 7 + (int) (unit(mix(wx, wy, wz, kind), 0) * 25.0F)) % (cells * cells);   // 7 steps round the grid: no two leaves share a cell, the spare cells stay bare
                            float cu = (cell % cells + 0.05F + 0.90F * unit(h, 0)) / cells;
                            float cv = (cell / cells + 0.05F + 0.90F * unit(h, 1)) / cells;
                            fx = TUFT_EDGE + (1.0F - 2.0F * TUFT_EDGE) * cu;   // edge to edge: no bare margin between neighbouring tufts
                            fz = TUFT_EDGE + (1.0F - 2.0F * TUFT_EDGE) * cv;
                            yaw = (float) Math.atan2(fz - 0.5F, fx - 0.5F) + (unit(h, 3) - 0.5F) * 1.6F;
                            float r = unit(h, 4);
                            len = kind == KIND_SHORT_TUFT ? 0.42F + 0.36F * r
                                    : 0.95F + 0.65F * r;
                        }
                        int wall = g.walls[i];
                        if (wall != 0) {   // a solid block beside: roots kept off it, the leaf turned to lean away from it
                            float cx = (float) Math.cos(yaw), cz = (float) Math.sin(yaw), m = kind == KIND_GROUND ? 0.12F : 0.2F;
                            if ((wall & 1) != 0) { fx = Math.max(fx, m); cx = Math.abs(cx); }
                            if ((wall & 2) != 0) { fx = Math.min(fx, 1.0F - m); cx = -Math.abs(cx); }
                            if ((wall & 4) != 0) { fz = Math.max(fz, m); cz = Math.abs(cz); }
                            if ((wall & 8) != 0) { fz = Math.min(fz, 1.0F - m); cz = -Math.abs(cz); }
                            yaw = (float) Math.atan2(cz, cx);
                        }
                        int src = i;   // whose colour this blade takes
                        if (g.lab && (kind == KIND_GROUND || kind == KIND_ISLE_TUFT)) src = seamNeighbour(g, at, i, lx, ly, lz, fx, fz, h);
                        mat = g.mat[src];
                        if (mat == BIOME_MAT || mat == 0 && g.lab) {   // vanilla grass / ferns (and the Labyrinth's rainbow grass): the biome colour, three shades per blade
                            float sh = new float[]{0.86F, 1.0F, 1.12F}[Math.min(2, (int) (unit(mix(wx, wy, wz, b + 7919), 0) * 3.0F))];
                            int bt = g.tint[src];
                            tint = clamp255(((bt >> 16) & 255) * sh) << 16 | clamp255(((bt >> 8) & 255) * sh) << 8 | clamp255((bt & 255) * sh);
                        } else if (mat != 0) {   // other islands: one of the grass top's three tones per blade
                            int[] tones = MAT_TONES[mat];
                            tint = tones[Math.min(2, (int) (unit(mix(wx, wy, wz, b + 7919), 0) * 3.0F))];
                        }
                        // per-blade colour: brightness and a slight warm/cool drift, so the sea is not one flat sheet
                        float k = 0.90F + 0.16F * unit(h, 5);
                        float warm = (unit(h, 6) - 0.5F) * 0.06F;
                        int cr = clamp255(((tint >> 16) & 0xFF) * k * (1.0F + warm));
                        int cg = clamp255(((tint >> 8) & 0xFF) * k);
                        int cb = clamp255((tint & 0xFF) * k * (1.0F - warm));
                        float rootY = kind != KIND_GROUND ? ly : (g.local[i] & CARPET_BIT) != 0 ? ly + 0.0625F : ly + 1.0F;
                        data.putFloat(lx + fx).putFloat(rootY).putFloat(lz + fz);
                        data.put((byte) cr).put((byte) cg).put((byte) cb).put((byte) Math.min(255, (int) (unit(h, 2) * 255.0F)));
                        data.putFloat(len).putFloat(yaw);
                        data.putShort(lu).putShort(lv);
                    }
                }
            }
            data.flip();
            GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "mcslime grass blades", GpuBuffer.USAGE_VERTEX, data);
            return new SectionMesh(buffer, ground, tufts, withGround, g.version, density, g.originX, g.originY, g.originZ);
        } finally {
            MemoryUtil.memFree(data);
        }
    }

    /**
     * The entry whose colour a ground blade at (fx, fz) in block (lx, ly, lz) takes: its own, or, within half a block
     * of an edge, now and then the neighbour's across that edge (a ground at the same height, or a tuft standing on
     * it) - up to half the blades right at the edge, none at the middle. Only within the section, and only between
     * different grounds; a blade's position and shape never change, so the seam blurs without a bare line.
     */
    private static int seamNeighbour(SectionGrass g, short[] at, int i, int lx, int ly, int lz, float fx, float fz, long h) {
        int nx = fx < 0.5F ? lx - 1 : lx + 1, nz = fz < 0.5F ? lz - 1 : lz + 1;
        float ex = Math.min(fx, 1.0F - fx), ez = Math.min(fz, 1.0F - fz);
        boolean xFirst = ex <= ez;
        long h2 = (h ^ (h >>> 31)) * 0x9E3779B97F4A7C15L;   // fresh bits: unit()'s 7 slots of h are taken
        for (int k = 0; k < 2; k++) {
            boolean alongX = xFirst == (k == 0);
            float d = alongX ? ex : ez;
            float p = 0.6F * (1.0F - d / 0.5F);
            if (unit(h2, k) >= p) continue;
            int cx = alongX ? nx : lx, cz = alongX ? lz : nz;
            if (cx < 0 || cx > 15 || cz < 0 || cz > 15) continue;
            // a ground blade looks for the neighbour's ground at its own level, then a tuft one up; a tuft's leaf
            // looks for a tuft at its own level, then the neighbour's ground one down
            boolean tuft = ((g.local[i] >> 12) & 3) != KIND_GROUND;
            int y0 = ly, y1 = tuft ? ly - 1 : ly + 1;
            int j = at[cx | cz << 4 | y0 << 8];
            if (j < 0 || g.mat[j] >= FLOWER_MAT0 || (((g.local[j] >> 12) & 3) == KIND_GROUND) == tuft) {
                j = y1 >= 0 && y1 <= 15 ? at[cx | cz << 4 | y1 << 8] : -1;
                if (j < 0 || g.mat[j] >= FLOWER_MAT0) continue;
            }
            if (g.mat[j] == g.mat[i] && g.tint[j] == g.tint[i]) continue;
            return j;
        }
        return i;
    }

    /**
     * Ground blades on the grass top at (x, z): the meadow grows in clumps. Two octaves of smooth noise pick thick
     * clumps (full density) over most of the ground; between them the grass only thins out (a little over a third of
     * the density), with a bare spot here and there where the block's own top shows.
     */
    static int groundBladesAt(int x, int z, int density, boolean lush) {
        float n = 0.7F * smoothNoise(x / 7.0F + 31.7F, z / 7.0F - 12.3F) + 0.3F * smoothNoise(x / 2.6F - 5.1F, z / 2.6F + 8.9F);
        float cover = Math.max(0.0F, Math.min(1.0F, (n - 0.24F) / 0.26F));
        cover = cover * cover * (3.0F - 2.0F * cover);
        // rare bare spots in the deepest gaps; the Labyrinth's lawns are a thick carpet (SR2's Impossible Sky), so
        // there the gaps only thin to three quarters and nothing is bare
        float bare = lush ? 0.75F : n < 0.16F ? 0.0F : 0.38F;
        int blades = Math.round(density * Math.max(cover, bare));
        return blades < 2 ? 0 : blades;
    }

    // ------------------------------------------------------------------------------------------------ 3. draw

    /** Inside the solid terrain pass, after chunk geometry: instanced draws per visible section. */
    public static void onAfterOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        if (MESHES.isEmpty() || indexBuffer == null || !tuftsActive) return;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        int radius = radius();
        int tuftRadius = tuftRadius(radius);
        double groundReach = radius + 12.0, reach = tuftRadius + 12.0;

        // only sections the terrain renderer itself found visible (frustum + occlusion culling for free)
        LongOpenHashSet visible = new LongOpenHashSet();
        event.getRenderableSections().forEach(section -> {
            BlockPos o = section.getRenderOrigin();
            if (horizontalDistance(cam, o.getX(), o.getZ()) <= reach) {
                visible.add(SectionPos.asLong(SectionPos.blockToSectionCoord(o.getX()), SectionPos.blockToSectionCoord(o.getY()),
                        SectionPos.blockToSectionCoord(o.getZ())));
            }
        });

        RenderPass pass = event.getRenderPass();
        pass.pushDebugGroup(() -> "mcslime grass blades");
        pass.setPipeline(RenderSystem.getCompiledPipeline(GrassBladePipeline.PIPELINE));
        pass.setUniform("Sampler2", Minecraft.getInstance().gameRenderer.lightmap(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        pass.setIndexBuffer(indexBuffer, IndexType.SHORT);

        Matrix4f modelView = new Matrix4f(event.getModelViewMatrix());
        float seconds = (float) ((Util.getMillis() % 3_600_000L) / 1000.0);
        Vector4f groundParams = new Vector4f(seconds, WIND, radius, GROUND_FAR_KEEP);
        Vector4f tuftParams = new Vector4f(seconds, WIND, tuftRadius, TUFT_FAR_KEEP);
        int sections = 0, blades = 0;
        for (Long2ObjectMap.Entry<SectionMesh> e : MESHES.long2ObjectEntrySet()) {
            SectionMesh m = e.getValue();
            if (!visible.contains(e.getLongKey())) continue;
            double d = horizontalDistance(cam, m.originX, m.originZ);
            if (d > reach) continue;
            boolean drew = false;
            if (m.groundBlades > 0 && d <= groundReach) {
                drawRange(pass, modelView, groundParams, cam, m, 0, m.groundBlades);
                blades += m.groundBlades;
                drew = true;
            }
            if (m.tuftBlades > 0) {
                drawRange(pass, modelView, tuftParams, cam, m, m.groundBlades, m.tuftBlades);
                blades += m.tuftBlades;
                drew = true;
            }
            if (drew) sections++;
        }
        pass.popDebugGroup();
        lastDrawnSections = sections;
        lastDrawnBlades = blades;
        logStats();
    }

    private static void drawRange(RenderPass pass, Matrix4f modelView, Vector4f params, Vec3 cam, SectionMesh m, int first, int count) {
        Vector3f offset = new Vector3f((float) (m.originX - cam.x), (float) (m.originY - cam.y), (float) (m.originZ - cam.z));
        Matrix4f extra = new Matrix4f(
                m.originX & 1023, m.originY, m.originZ & 1023, 0.0F,   // column 0: world-anchored noise phase
                1.0F, ROOT_SHADE, 0.0F, 0.0F,                          // column 1: (unused), root shade
                0.0F, 0.0F, 0.0F, 0.0F,
                0.0F, 0.0F, 0.0F, 0.0F);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(modelView, params, offset, extra);
        pass.setUniform("DynamicTransforms", transforms);
        long bytes = GrassBladePipeline.INSTANCE_BYTES;
        pass.setVertexBuffer(0, m.buffer.slice(first * bytes, count * bytes));
        pass.drawIndexed(GrassBladePipeline.BLADE_INDICES.length, count, 0, 0, 0);
    }

    // ------------------------------------------------------------------------------------------------ helpers

    private static void logStats() {
        if (!LOG_STATS) return;
        long now = Util.getMillis();
        if (now - lastStatsLog < 5000L) return;
        lastStatsLog = now;
        int uploaded = 0;
        for (SectionMesh m : MESHES.values()) uploaded += m.groundBlades + m.tuftBlades;
        McSlimeMod.LOGGER.info("[GrassBlades] fps={} drawnSections={} drawnBlades={} uploadedSections={} uploadedBlades={} scannedSections={}",
                Minecraft.getInstance().getFps(), lastDrawnSections, lastDrawnBlades, MESHES.size(), uploaded, SCANS.size());
    }

    private static void freeMeshes() {
        for (SectionMesh m : MESHES.values()) m.buffer.close();
        MESHES.clear();
    }

    /** Horizontal distance from the camera to the section column at (originX, originZ), to its nearest corner roughly. */
    private static double horizontalDistance(Vec3 cam, int originX, int originZ) {
        double dx = originX + 8.0 - cam.x, dz = originZ + 8.0 - cam.z;
        return Math.sqrt(dx * dx + dz * dz) - 11.3;
    }

    private static long mix(int x, int y, int z, int b) {
        long h = x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ b * 0xD6E8FEB86659FD93L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    /** The {@code slot}-th 9-bit slice of the hash, as [0, 1). */
    private static float unit(long h, int slot) {
        return (int) ((h >>> (slot * 9)) & 511) / 512.0F;
    }

    private static int clamp255(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    /** Smooth value noise in [0, 1]. */
    private static float smoothNoise(float x, float z) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        float fx = x - xi, fz = z - zi;
        fx = fx * fx * (3.0F - 2.0F * fx);
        fz = fz * fz * (3.0F - 2.0F * fz);
        float a = unit(mix(xi, 0, zi, 977), 0), b = unit(mix(xi + 1, 0, zi, 977), 0);
        float c = unit(mix(xi, 0, zi + 1, 977), 0), d = unit(mix(xi + 1, 0, zi + 1, 977), 0);
        return (a + (b - a) * fx) * (1.0F - fz) + (c + (d - c) * fx) * fz;
    }
}
