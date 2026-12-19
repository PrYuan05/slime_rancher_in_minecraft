package com.pryuan.mcslime.client.render.grass;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.PrepareRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Plants that sway a little in the wind: the garden crops and the Lava Depths' lava plant ({@link #swayBlocks()}). Their own block
 * models, unchanged, are drawn by {@code sway_plants.vsh}, which pushes each vertex sideways by its height above the
 * block's base, so the roots stay put and the tops move. Same three stages as {@link GrassBladeRenderer}: scan on
 * the chunk build thread, upload before the frame, draw in the solid pass; while it is on, the plants are left out of
 * the chunk mesh (and drawn as usual when the GPU grass is switched off).
 * <p>
 * Crops sway only near the camera (user 2026-12-18: 「作物在地上有辦法密集一點嗎? 開GPU版的時候」: past the sway radius a
 * field was bare soil). A section with crops is "near" once it comes within {@link #NEAR_IN} and stops being near past
 * {@link #NEAR_OUT} (the gap keeps a section on the line from flipping back and forth); a near section's crops are
 * drawn here and left out of its chunk mesh, a far one's stay in the chunk mesh as still models. Each section's
 * build decides once ({@link #BUILT_NEAR}), and both its chunk mesh and its sway scan read that one answer, so a crop
 * is never in both or in neither. A section that crosses the line is rebuilt, at most
 * {@link #MAX_SWITCHES_PER_FRAME} a frame. The lava plant sways at any distance, as before.
 */
public final class SwayingPlants {
    /**
     * Position (section-relative), colour (shade, a = sway weight), atlas UV, packed light, block (x, z) in section, and
     * growth (start second on the draw clock, starting scale) and the point it grows from (section space).
     */
    public static final VertexFormat VERTEX = VertexFormat.builder(0)
            .addAttribute("Position", com.mojang.renderpearl.api.GpuFormat.RGB32_FLOAT)
            .addAttribute("Color", com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM)
            .addAttribute("UV0", com.mojang.renderpearl.api.GpuFormat.RG32_FLOAT)
            .addAttribute("UV2", com.mojang.renderpearl.api.GpuFormat.RG16_SINT)
            .addAttribute("UV1", com.mojang.renderpearl.api.GpuFormat.RG16_SINT)
            .addAttribute("Grow", com.mojang.renderpearl.api.GpuFormat.RG32_FLOAT)
            .addAttribute("GrowOrigin", com.mojang.renderpearl.api.GpuFormat.RGB32_FLOAT)
            .build();
    private static final int VERTEX_BYTES = 52;
    /**
     * Growing up a stage (user 2026-12-18: 「作物(包含蔬果)會有長大的過程(由小到大)」, 「B只有GPU版內是平滑長大」): a crop seen to
     * go up exactly one stage while near starts its new model at the old stage's height and grows into it over
     * {@link #GROW_SECONDS}, scaled about its base centre. Seen means this client had already scanned it at the
     * stage below: a field coming into range, a chunk loading, joining or a jump of several stages (bone meal,
     * harvest) shows the stage as it is. The clock is the draw clock ({@link #drawSeconds}, an hour round), not game
     * time, so /time set does nothing to it; a growth that has finished is rescanned flat, so the hour coming round
     * never replays it.
     */
    private static final float GROW_SECONDS = 3.0F;
    private record Growth(float start, float from, long millis) {}
    /** Client: each crop's stage as last scanned, and the crops growing now (block pos as long). */
    private static final Map<Long, Integer> KNOWN_AGE = new ConcurrentHashMap<>();
    private static final Map<Long, Growth> GROWING = new ConcurrentHashMap<>();
    private static final Map<BlockState, Float> HEIGHT = new ConcurrentHashMap<>();

    private static float drawSeconds() {
        return FruitGrowth.drawSeconds();
    }

    /** How many crops are growing a stage right now (for captures). */
    public static int growingNow() {
        return GROWING.size();
    }

    /** The player has just used bone meal on this block: its next stage shows at once. */
    private static boolean bonemealed(long at) {
        Long when = FruitGrowth.BONE_MEAL.get(at);
        return when != null && Util.getMillis() - when < 3000L;
    }

    public static void onRightClickBlock(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!event.getLevel().isClientSide() || !(event.getItemStack().getItem() instanceof net.minecraft.world.item.BoneMealItem)) return;
        long now = Util.getMillis();
        FruitGrowth.BONE_MEAL.values().removeIf(t -> now - t > 10_000L);
        FruitGrowth.BONE_MEAL.put(event.getPos().asLong(), now);
    }

    /** The top of a crop stage's model, in blocks above its base. */
    private static float heightOf(BlockState state, BlockStateModel model, BlockAndTintGetter region, BlockPos pos) {
        return HEIGHT.computeIfAbsent(state, st -> {
            List<BlockStateModelPart> ps = new ArrayList<>();
            model.collectParts(region, pos, st, RandomSource.create(0), ps);
            float top = 0.05F;
            for (BlockStateModelPart part : ps) for (Direction face : FACES) for (BakedQuad q : part.getQuads(face))
                for (int v = 0; v < 4; v++) top = Math.max(top, q.position(v).y());
            return top;
        });
    }

    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/sway_plants"))
            .withVertexShader(McSlimeMod.id("core/sway_plants"))
            .withFragmentShader(McSlimeMod.id("core/sway_plants"))
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER2)
            .withVertexBinding(0, VERTEX)
            .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(com.mojang.renderpearl.api.pipeline.DepthStencilState.DEFAULT)
            .withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT)
            .withCull(true)   // as vanilla terrain: a two-sided leaf shows its lit face, not its shaded back
            .build();

    private static final int RADIUS = 48;
    private static final int MAX_SECTION_UPLOADS_PER_FRAME = 8;
    private static final float WIND = 1.0F;
    /** A crop section starts swaying inside this distance and stops past {@link #NEAR_OUT} (see {@link #distance}). */
    private static final double NEAR_IN = 44.0, NEAR_OUT = 52.0;
    private static final int MAX_SWITCHES_PER_FRAME = 4;
    /** Render thread: crop sections that are near now. */
    private static final LongOpenHashSet NEAR = new LongOpenHashSet();
    /** What each section's latest build was told: true = its crops sway (left out of the chunk mesh). */
    private static final Map<Long, Boolean> BUILT_NEAR = new ConcurrentHashMap<>();
    /** Sections that hold crops, with their origin (x, y, z). */
    private static final Map<Long, int[]> CROP_SECTIONS = new ConcurrentHashMap<>();

    /** The plants' own models, kept from model baking: drawn here, or in the chunk mesh when swaying is off. */
    private static final Map<BlockState, BlockStateModel> ORIGINALS = new IdentityHashMap<>();
    private static final Map<Long, SectionPlants> SCANS = new ConcurrentHashMap<>();
    private static final AtomicLong SCAN_VERSION = new AtomicLong();
    private static final Long2ObjectOpenHashMap<Mesh> MESHES = new Long2ObjectOpenHashMap<>();
    private static ClientLevel meshLevel;

    private record SectionPlants(long version, int originX, int originY, int originZ, byte[] vertices, int count) {}

    private record Mesh(GpuBuffer buffer, int vertices, long version, int originX, int originY, int originZ) {}

    private SwayingPlants() {}

    static Block[] swayBlocks() {
        return new Block[]{McSlimeBlocks.SLIME_CARROT_CROP.get(), McSlimeBlocks.WATER_LETTUCE_CROP.get(),
                McSlimeBlocks.HEART_BEET_CROP.get(), McSlimeBlocks.OCA_OCA_CROP.get(), McSlimeBlocks.ODD_ONION_CROP.get(),
                McSlimeBlocks.SILVER_PARSNIP_CROP.get(), McSlimeBlocks.GILDED_GINGER_CROP.get(), McSlimeBlocks.TURBO_TATER_CROP.get(),
                McSlimeBlocks.LABYRINTH_LAVA_PLANT.get()};   // user: 新的岩漿植物和金色草叢要能隨風擺動 (the amber tuft is already a GPU tuft)   // the islands' flowers and mushrooms are GPU plants (FlowerPatches)
    }

    private static boolean active() {
        return GrassBladeRenderer.tuftsActive();
    }

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    // ------------------------------------------------------------------------------------------------ models

    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        synchronized (ORIGINALS) {
            ORIGINALS.clear();
            for (Block block : swayBlocks()) {
                for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                    BlockStateModel original = models.get(state);
                    if (original == null) continue;
                    if (original instanceof HiddenWhileSwaying h) original = h.original();
                    ORIGINALS.put(state, original);
                    models.put(state, new HiddenWhileSwaying(original, isCrop(block)));
                }
            }
            FRUIT_ORIGINALS.clear();
            for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                if (!FruitGrowth.isFruit(block.defaultBlockState())) continue;
                for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                    BlockStateModel original = models.get(state);
                    if (original == null) continue;
                    if (original instanceof FruitGrowth.Wrapped w) original = w.original();
                    FRUIT_ORIGINALS.put(state, original);
                    models.put(state, new FruitGrowth.Wrapped(original));
                }
            }
        }
        HEIGHT.clear();
        FRUIT_SIZE.clear();
        FruitGrowth.BARE.clear();
        synchronized (ORIGINALS) {   // each fruit tree's bare leaves: every quad of its stage 0, all variants
            for (Map.Entry<BlockState, BlockStateModel> e : FRUIT_ORIGINALS.entrySet()) {
                BlockState st = e.getKey();
                if (!(st.getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock) || FruitGrowth.age(st) != 0) continue;
                java.util.Set<String> bare = FruitGrowth.BARE.computeIfAbsent(st.getBlock(), b -> ConcurrentHashMap.newKeySet());
                for (int seed = 0; seed < 64; seed++) {
                    List<BlockStateModelPart> parts = new ArrayList<>();
                    e.getValue().collectParts(RandomSource.create(seed), parts);
                    for (BlockStateModelPart part : parts) for (Direction face : FACES)
                        for (BakedQuad q : part.getQuads(face)) bare.add(FruitGrowth.signature(q));
                }
            }
        }
        logFruitSplit();
    }

    /** The fruit blocks' own models, kept from model baking. */
    private static final Map<BlockState, BlockStateModel> FRUIT_ORIGINALS = new IdentityHashMap<>();
    private static final Map<BlockState, Float> FRUIT_SIZE = new ConcurrentHashMap<>();

    /**
     * The log the coordinator asked for: for every fruit tree's leaves, each stage and variant, how many of its quads
     * count as leaf cube and how many as fruit ([FruitSplit]); a leaves model whose leaf faces are not 6 is flagged.
     */
    private static void logFruitSplit() {
        synchronized (ORIGINALS) {
            for (Map.Entry<BlockState, BlockStateModel> e : FRUIT_ORIGINALS.entrySet()) {
                BlockState state = e.getKey();
                if (!(state.getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock) && !(state.getBlock() instanceof com.pryuan.mcslime.block.HangingFruitBlock)) continue;
                if (state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && state.hasProperty(net.minecraft.world.level.block.LeavesBlock.DISTANCE)
                        && (state.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) != 1 || state.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                        || state.hasProperty(net.minecraft.world.level.block.LeavesBlock.WATERLOGGED) && state.getValue(net.minecraft.world.level.block.LeavesBlock.WATERLOGGED))) continue;
                java.util.Set<String> seen = new java.util.TreeSet<>();
                for (int seed = 0; seed < 64; seed++) {
                    List<BlockStateModelPart> parts = new ArrayList<>();
                    e.getValue().collectParts(RandomSource.create(seed), parts);
                    int leaf = 0, fruit = 0;
                    java.util.Set<BakedQuad> quads = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
                    for (BlockStateModelPart part : parts) {
                        quads.addAll(part.getQuads(null));
                        for (Direction d : Direction.values()) quads.addAll(part.getQuads(d));
                    }
                    for (BakedQuad q : quads) if (FruitGrowth.isLeaf(state.getBlock(), q)) leaf++; else fruit++;
                    seen.add("leaf " + leaf + " fruit " + fruit + (state.getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock
                            && (leaf == 0 || FruitGrowth.age(state) == 0 && fruit != 0) ? " (!)" : ""));
                }
                McSlimeMod.LOGGER.info("[FruitSplit] {} age {}: {}", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()),
                        FruitGrowth.age(state), seen);
            }
        }
    }

    private static boolean isCrop(Block block) {
        return block instanceof com.pryuan.mcslime.block.SlimeCropBlock;
    }

    /** Whether this build of the section holding {@code pos} draws its crops here (true) or in the chunk mesh. */
    private static boolean builtNear(int sx, int sy, int sz) {
        return BUILT_NEAR.getOrDefault(SectionPos.asLong(sx, sy, sz), Boolean.FALSE);
    }

    /**
     * The plant's own model when swaying is off; nothing (drawn by {@link SwayingPlants}) when it is on, except a crop
     * in a far section, which keeps its still model in the chunk mesh.
     */
    private record HiddenWhileSwaying(BlockStateModel original, boolean crop) implements DynamicBlockStateModel {
        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            if (active() && (!crop || builtNear(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getY()),
                    SectionPos.blockToSectionCoord(pos.getZ())))) return;
            original.collectParts(level, pos, state, random, parts);
        }

        @Override
        @Deprecated
        public Material.Baked particleMaterial() {
            return original.particleMaterial();
        }

        @Override
        public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return original.particleMaterial(level, pos, state);
        }

        @Override
        @Deprecated
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return original.materialFlags();
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return original.materialFlags(level, pos, state);
        }
    }

    // ------------------------------------------------------------------------------------------------ 1. scan

    public static void onAddSectionGeometry(AddSectionGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = event.getLevel();
        if (level != mc.level) return;
        BlockPos origin = event.getSectionOrigin();
        int sx = SectionPos.blockToSectionCoord(origin.getX());
        int sy = SectionPos.blockToSectionCoord(origin.getY());
        int sz = SectionPos.blockToSectionCoord(origin.getZ());
        long key = SectionPos.asLong(sx, sy, sz);
        int index = level.getSectionIndexFromSectionY(sy);
        if (index < 0 || index >= level.getSectionsCount()) return;
        LevelChunk chunk = level.getChunk(sx, sz);
        LevelChunkSection section = chunk.getSection(index);
        Set<Block> blocks = Set.of(swayBlocks());
        boolean fruitGrowing = noteFruit(key, origin, section);
        if (section.hasOnlyAir() || !fruitGrowing && !section.maybeHas(state -> blocks.contains(state.getBlock()))) {
            SCANS.remove(key);
            CROP_SECTIONS.remove(key);
            BUILT_NEAR.remove(key);
            return;
        }
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        if (section.maybeHas(state -> isCrop(state.getBlock()))) {
            CROP_SECTIONS.put(key, new int[]{ox, oy, oz});
            boolean near;
            synchronized (NEAR) {
                near = NEAR.contains(key);
            }
            BUILT_NEAR.put(key, near);
        } else {
            CROP_SECTIONS.remove(key);
            BUILT_NEAR.remove(key);
        }
        event.addRenderer(context -> scan(key, ox, oy, oz, context.getRegion(), blocks, context.getBlockRenderer()));
    }

    private static final Direction[] FACES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    /** Render thread: where the camera was last frame, for deciding a growth is near. */
    private static volatile Vec3 lastCam = Vec3.ZERO;

    /**
     * Main thread, before a section's build: each fruit block's stage is checked against the last one seen, a stage seen
     * to come one up near the camera (fancy leaves, GPU grass on) starts growing, and the section's build is told which
     * fruit it draws growing ({@link FruitGrowth#BUILT}). Returns whether there are any.
     */
    private static boolean noteFruit(long key, BlockPos origin, LevelChunkSection section) {
        if (section.hasOnlyAir() || !section.maybeHas(FruitGrowth::isFruit)) {
            FruitGrowth.BUILT.remove(key);
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        boolean near = active() && distance(lastCam, origin.getX(), origin.getZ()) < NEAR_IN
                && Math.abs(origin.getY() + 8 - lastCam.y) < NEAR_IN;
        boolean cutoutLeaves = mc.options.cutoutLeaves().get();
        Map<Long, FruitGrowth.Growth> built = new java.util.HashMap<>();
        long now = Util.getMillis();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockState state = section.getBlockState(x, y, z);
            if (!FruitGrowth.isFruit(state)) continue;
            long at = BlockPos.asLong(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
            int age = FruitGrowth.age(state);
            Integer before = FruitGrowth.KNOWN_AGE.put(at, age);
            if (before != null && before != age) {
                FruitGrowth.GROWING.remove(at);
                if (near && age == before + 1 && !bonemealed(at) && !net.minecraft.client.renderer.block.ModelBlockRenderer.forceOpaque(cutoutLeaves, state)) {
                    float from = Math.max(0.15F, Math.min(1.0F, fruitSize(FruitGrowth.withAge(state, before), at) / Math.max(0.01F, fruitSize(state, at))));
                    if (from < 0.98F) FruitGrowth.GROWING.put(at, new FruitGrowth.Growth(drawSeconds(), from, now));
                }
            }
            FruitGrowth.Growth g = FruitGrowth.GROWING.get(at);
            if (g != null && active()) built.put(at, g);
        }
        if (built.isEmpty()) FruitGrowth.BUILT.remove(key);
        else FruitGrowth.BUILT.put(key, built);
        return !built.isEmpty();
    }

    /** How big a fruit stage's fruit is (its quads' biggest side), 0 for none. */
    private static float fruitSize(BlockState state, long at) {
        return FRUIT_SIZE.computeIfAbsent(state, st -> {
            BlockStateModel model;
            synchronized (ORIGINALS) {
                model = FRUIT_ORIGINALS.get(st);
            }
            if (model == null) return 0.0F;
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(0), parts);
            List<BakedQuad> fruit = new ArrayList<>();
            for (BlockStateModelPart part : parts) for (Direction face : FACES)
                for (BakedQuad q : part.getQuads(face)) if (!FruitGrowth.isLeaf(st.getBlock(), q)) fruit.add(q);
            return FruitGrowth.size(fruit);
        });
    }

    /**
     * Build thread: the growing fruit of this section, drawn by the same block renderer as its chunk mesh (so the light,
     * ambient occlusion and tint match), each quad with its fruit's origin.
     */
    private static int scanFruit(long key, int ox, int oy, int oz, BlockAndTintGetter region,
                                 net.minecraft.client.renderer.block.ModelBlockRenderer renderer, ByteBuffer[] outRef, int count) {
        Map<Long, FruitGrowth.Growth> built = FruitGrowth.BUILT.get(key);
        if (built == null || renderer == null) return count;
        int[] n = {count};
        for (Map.Entry<Long, FruitGrowth.Growth> e : built.entrySet()) {
            BlockPos pos = BlockPos.of(e.getKey());
            BlockState state = region.getBlockState(pos);
            if (!FruitGrowth.isFruit(state)) continue;
            BlockStateModel model;
            synchronized (ORIGINALS) {
                model = FRUIT_ORIGINALS.get(state);
            }
            if (model == null) continue;
            Map<BakedQuad, float[]> origins = FruitGrowth.origins(FruitGrowth.fruitQuads(model, region, pos, state),
                    state.getBlock() instanceof com.pryuan.mcslime.block.HangingFruitBlock);
            int bx = pos.getX() - ox, by = pos.getY() - oy, bz = pos.getZ() - oz;
            FruitGrowth.Growth g = e.getValue();
            renderer.tesselateBlock((x, y, z, quad, inst) -> {
                float[] o = origins.getOrDefault(quad, new float[]{0.5F, 0.5F, 0.5F});
                for (int v : new int[]{0, 1, 2, 0, 2, 3}) {
                    if (outRef[0].remaining() < VERTEX_BYTES) outRef[0] = grow(outRef[0]);
                    ByteBuffer out = outRef[0];
                    Vector3fc p = quad.position(v);
                    out.putFloat(x + p.x()).putFloat(y + p.y()).putFloat(z + p.z());
                    int c = inst.getColor(v);
                    out.put((byte) ((c >> 16) & 0xFF)).put((byte) ((c >> 8) & 0xFF)).put((byte) (c & 0xFF)).put((byte) 0);   // no sway
                    long uv = quad.packedUV(v);
                    out.putFloat(UVPair.unpackU(uv)).putFloat(UVPair.unpackV(uv));
                    int light = inst.getLightCoords(v);
                    out.putShort((short) (light & 0xFFFF)).putShort((short) ((light >>> 16) & 0xFFFF));
                    out.putShort((short) bx).putShort((short) bz);
                    out.putFloat(g.start()).putFloat(g.from()).putFloat(bx + o[0]).putFloat(by + o[1]).putFloat(bz + o[2]);
                    n[0]++;
                }
            }, bx, by, bz, region, pos, state, new FruitGrowth.Wrapped(model).fruitOnly(), state.getSeed(pos));
        }
        return n[0];
    }

    /** Build thread: every swaying plant's quads, as triangles, in section space. */
    private static void scan(long key, int ox, int oy, int oz, BlockAndTintGetter region, Set<Block> blocks,
                             net.minecraft.client.renderer.block.ModelBlockRenderer renderer) {
        boolean cropsHere = BUILT_NEAR.getOrDefault(key, Boolean.FALSE);   // a far section's crops are in its chunk mesh
        ByteBuffer out = ByteBuffer.allocate(4096).order(java.nio.ByteOrder.nativeOrder());
        int count = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<BlockStateModelPart> parts = new ArrayList<>();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    pos.set(ox + x, oy + y, oz + z);
                    BlockState state = region.getBlockState(pos);
                    if (!blocks.contains(state.getBlock())) continue;
                    if (isCrop(state.getBlock())) noteAge(pos.asLong(), state, cropsHere, region, pos);
                    if (!cropsHere && isCrop(state.getBlock())) continue;
                    BlockStateModel model;
                    synchronized (ORIGINALS) {
                        model = ORIGINALS.get(state);
                    }
                    if (model == null) continue;
                    float growStart = -1000.0F, growFrom = 1.0F;
                    if (isCrop(state.getBlock())) {
                        long at = pos.asLong();
                        Growth g = GROWING.get(at);
                        if (g != null && g.from < 1.0F) {
                            growStart = g.start;
                            growFrom = g.from;
                        }
                    }
                    parts.clear();
                    model.collectParts(region, pos, state, RandomSource.create(state.getSeed(pos)), parts);
                    // lit exactly as vanilla's flat lighting does it (BlockModelLighter.prepareQuadFlat): a culled face
                    // is skipped when covered and takes its light from the block it faces; the rest take the block's own
                    Vec3 offset = state.getOffset(pos);
                    net.minecraft.world.level.CardinalLighting cardinal = region.cardinalLighting();
                    BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
                    boolean crop = isCrop(state.getBlock());
                    float[][] copies = crop ? fieldBunch(region, pos, state) : ONE_COPY;
                    for (int ci = 0; ci < copies.length; ci++) {
                    float[] cp = copies[ci];
                    float cdx = cp[0], cdz = cp[1], cs = cp[2];
                    int turns = (int) cp[3];
                    // crops: own size, a lean and a small yaw, from fields that change smoothly across the ground
                    float[] pose = crop ? plantPose(ox + x, oz + z, ci, cdx, cdz, copies.length > 1) : STRAIGHT;
                    cs *= pose[0];
                    float leanX = pose[1], leanZ = pose[2], leanSin = pose[3], leanCos = pose[4], yawSin = pose[5], yawCos = pose[6];
                    // a leaning plant is pressed a little into the soil, so the edge that tips up does not float
                    // (user 2026-12-19: 「傾倒的就稍微向下壓」)
                    float sink = leanSin * 0.24F * cs;
                    for (BlockStateModelPart part : parts) {
                        for (Direction face : FACES) {
                            int light;
                            if (face != null) {
                                side.setWithOffset(pos, face);
                                if (!Block.shouldRenderFace(state, region.getBlockState(side), face)) continue;
                                light = LightCoordsUtil.getLightCoords(region, side);
                            } else {
                                light = LightCoordsUtil.getLightCoords(region, pos);
                            }
                            short lu = (short) (light & 0xFFFF), lv = (short) ((light >>> 16) & 0xFFFF);
                            for (BakedQuad quad : part.getQuads(face)) {
                                if (out.remaining() < 6 * VERTEX_BYTES) out = grow(out);
                                Direction shadeDir = quad.materialInfo().shadeDirectionOverride();
                                Direction lit = shadeDir != null ? shadeDir : quad.direction();
                                for (int t = 0; t < turns && lit.getAxis().isHorizontal(); t++) lit = lit.getClockWise();
                                float shade = cardinal.byFace(lit);
                                for (int v : new int[]{0, 1, 2, 0, 2, 3}) {
                                    Vector3fc p = quad.position(v);
                                    float lx = p.x() - 0.5F, lz = p.z() - 0.5F;
                                    for (int t = 0; t < turns; t++) { float k = lx; lx = -lz; lz = k; }
                                    float yx = lx * yawCos - lz * yawSin, yz = lx * yawSin + lz * yawCos;
                                    float rx = yx * cs, ry = p.y() * cs, rz = yz * cs;
                                    // lean about the plant's foot, toward (leanX, leanZ); nothing sinks below the soil
                                    float h = rx * leanX + rz * leanZ;
                                    float h2 = h * leanCos + ry * leanSin, ry2 = Math.max(Math.min(ry, 0.0F), ry * leanCos - h * leanSin);
                                    rx += (h2 - h) * leanX;
                                    rz += (h2 - h) * leanZ;
                                    float px = (float) (0.5F + rx + cdx + offset.x), py = (float) (ry2 - sink + offset.y),
                                            pz = (float) (0.5F + rz + cdz + offset.z);
                                    out.putFloat(x + px).putFloat(y + py).putFloat(z + pz);
                                    int c = Math.round(shade * 255.0F);
                                    // sway weight by height along the stem, so a leaning plant still pivots at its foot
                                    int weight = Math.max(0, Math.min(255, Math.round((float) (ry + offset.y) * 200.0F)));   // 0 at the base, ~1.3 blocks = 255
                                    out.put((byte) c).put((byte) c).put((byte) c).put((byte) weight);
                                    long uv = quad.packedUV(v);
                                    out.putFloat(UVPair.unpackU(uv)).putFloat(UVPair.unpackV(uv));
                                    out.putShort(lu).putShort(lv);
                                    out.putShort((short) x).putShort((short) z);
                                    out.putFloat(growStart).putFloat(growFrom).putFloat(x + 0.5F + cdx).putFloat((float) y).putFloat(z + 0.5F + cdz);
                                    count++;
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
        ByteBuffer[] outRef = {out};
        count = scanFruit(key, ox, oy, oz, region, renderer, outRef, count);
        out = outRef[0];
        if (count == 0) {
            SCANS.remove(key);
        } else {
            SCANS.put(key, new SectionPlants(SCAN_VERSION.incrementAndGet(), ox, oy, oz, Arrays.copyOf(out.array(), count * VERTEX_BYTES), count));
        }
    }

    private static final float[][] ONE_COPY = {{0.0F, 0.0F, 1.0F, 0.0F}};
    /** {size, leanX, leanZ, sin lean, cos lean, sin yaw, cos yaw} for a plant drawn as modelled. */
    private static final float[] STRAIGHT = {1.0F, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, 1.0F};

    /**
     * GPU only (user 2026-12-19: 「作物一叢一叢效果不好（要有大有小，有斜的有略倒的，且要有連貫性）」): one crop plant's
     * size, lean (3-10 degrees) and yaw (within 10 degrees). Size and how steeply plants lean come from smooth noise over
     * the ground, so neighbours grow alike (a patch of small ones, a patch leaning a little more) with a little of each
     * plant's own on top; the direction a plant leans is its own, so a patch never all faces one way. Same plant, same pose, every rebuild. See {@link #STRAIGHT} for the layout.
     * A plant standing alone in its block (not in a bunch) only changes size: it stands upright and square
     * (user 2026-12-19: 「單一株作物就擺好不要斜放」).
     */
    static float[] plantPose(int bx, int bz, int copy, float cdx, float cdz, boolean bunched) {
        float wx = bx + 0.5F + cdx, wz = bz + 0.5F + cdz;
        RandomSource rng = RandomSource.create(net.minecraft.util.Mth.getSeed(bx, 4099 + copy * 31, bz));
        float size = 0.70F + 0.44F * smoothNoise(wx / 5.0F, wz / 5.0F, 11) + 0.16F * (rng.nextFloat() - 0.5F);
        if (bunched) size = Math.min(1.0F, size);   // a bunch is packed edge to edge: smaller only, never overlapping
        size = Math.max(0.62F, size);
        if (!bunched) return new float[]{size, 1.0F, 0.0F, 0.0F, 1.0F, 0.0F, 1.0F};
        // each plant leans its own way (user 2026-12-19: 「蔬菜不要都朝某一邊轉」); only how far it leans runs in patches
        float dir = net.minecraft.util.Mth.TWO_PI * rng.nextFloat();
        // 3 to 10 degrees (user 2026-12-19: 「作物轉的幅度小一點(3到10度)」), steeper in patches
        float steep = smoothNoise(wx / 4.0F, wz / 4.0F, 37);
        float deg = 3.0F + 7.0F * net.minecraft.util.Mth.clamp(0.55F * steep + 0.45F * rng.nextFloat(), 0.0F, 1.0F);
        float a = deg * net.minecraft.util.Mth.DEG_TO_RAD;
        float yaw = (rng.nextFloat() - 0.5F) * 20.0F * net.minecraft.util.Mth.DEG_TO_RAD;   // within +-10 degrees
        return new float[]{size, net.minecraft.util.Mth.cos(dir), net.minecraft.util.Mth.sin(dir),
                net.minecraft.util.Mth.sin(a), net.minecraft.util.Mth.cos(a),
                net.minecraft.util.Mth.sin(yaw), net.minecraft.util.Mth.cos(yaw)};
    }

    /** Value noise in 0..1, smooth between whole-number lattice points; {@code salt} picks an independent field. */
    static float smoothNoise(float x, float z, int salt) {
        int x0 = net.minecraft.util.Mth.floor(x), z0 = net.minecraft.util.Mth.floor(z);
        float fx = x - x0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        float a = lattice(x0, z0, salt), b = lattice(x0 + 1, z0, salt), c = lattice(x0, z0 + 1, salt), d = lattice(x0 + 1, z0 + 1, salt);
        return net.minecraft.util.Mth.lerp(fz, net.minecraft.util.Mth.lerp(fx, a, b), net.minecraft.util.Mth.lerp(fx, c, d));
    }

    private static float lattice(int x, int z, int salt) {
        long h = net.minecraft.util.Mth.getSeed(x, salt, z);
        h ^= h >>> 29;
        return (float) ((h >>> 11) & 0xFFFFFL) / (float) 0xFFFFFL;
    }
    private static final int[][] PAIRS = {{0, 1}, {2, 3}, {0, 2}, {1, 3}, {0, 3}, {1, 2}};

    /**
     * GPU only (user 2026-12-18: 「在農田裡也要有 隨機位置讓他們看起來更靠近(僅限GPU版)然後不要互相堆疊」): a crop on
     * farmland or nutrient soil is drawn as a bunch of two or three plants, each in its own quarter of the block at a
     * random spot inside that quarter and turned its own way, so a field looks close-packed but no two plants overlap
     * (a plant wider than a quarter is drawn smaller to fit). Wild tilled soil bunches too (2026-12-19); a wild crop on
     * plain ground is one upright, centred plant ({@link #loose}). The plain chunk render keeps one centred plant.
     * Per copy: {dx, dz, scale, quarter turns}.
     */
    static float[][] fieldBunch(BlockAndTintGetter region, BlockPos pos, BlockState state) {
        BlockState below = region.getBlockState(pos.below());
        if (!below.is(net.minecraft.world.level.block.Blocks.FARMLAND)
                && !(below.getBlock() instanceof com.pryuan.mcslime.block.NutrientSoilBlock)
                && !(below.getBlock() instanceof com.pryuan.mcslime.block.WildTilledSoilBlock)) return loose(pos);
        // sized and placed by the ripe plant, so the bunch keeps its spots while it grows
        BlockState ripe = state.setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, com.pryuan.mcslime.block.SlimeCropBlock.MAX_AGE);
        BlockStateModel model;
        synchronized (ORIGINALS) {
            model = ORIGINALS.get(ripe);
        }
        if (model == null) return ONE_COPY;
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(region, pos, ripe, RandomSource.create(ripe.getSeed(pos)), parts);
        float min = 1, max = 0;   // the plant's widest reach from the block's centre line, either way round
        for (BlockStateModelPart part : parts) for (Direction f : FACES) for (BakedQuad q : part.getQuads(f))
            for (int v = 0; v < 4; v++) {
                Vector3fc p = q.position(v);
                min = Math.min(min, Math.min(p.x(), p.z()));
                max = Math.max(max, Math.max(p.x(), p.z()));
            }
        float half = Math.max(0.5F - min, max - 0.5F);
        if (half <= 0) return ONE_COPY;
        return bunch(net.minecraft.util.Mth.getSeed(pos.getX(), pos.getY(), pos.getZ()), half);
    }

    /** A crop growing wild on plain ground: one plant, centred in its block, turned a whole quarter its own way. */
    static float[][] loose(BlockPos pos) {
        RandomSource rng = RandomSource.create(net.minecraft.util.Mth.getSeed(pos.getX(), pos.getY() + 17, pos.getZ()));
        return new float[][]{{0.0F, 0.0F, 1.0F, rng.nextInt(4)}};
    }

    /** The bunch for a plant reaching {@code half} blocks out from its centre line, seeded by its block. */
    static float[][] bunch(long seed, float half) {
        float scale = Math.min(1.0F, 0.235F / half);      // half a quarter (0.25) less a little air
        float room = Math.max(0.0F, 0.25F - half * scale); // how far it may wander inside its quarter
        RandomSource rng = RandomSource.create(seed);
        int[] quarters;
        if (rng.nextBoolean()) {   // three of the four quarters
            int skip = rng.nextInt(4), k = 0;
            quarters = new int[3];
            for (int qd = 0; qd < 4; qd++) if (qd != skip) quarters[k++] = qd;
        } else {                   // two: side by side, one behind the other, or corner to corner
            quarters = PAIRS[rng.nextInt(PAIRS.length)];
        }
        float[][] out = new float[quarters.length][];
        for (int i = 0; i < quarters.length; i++) {
            int qd = quarters[i];
            float cx = (qd & 1) == 0 ? -0.25F : 0.25F, cz = (qd & 2) == 0 ? -0.25F : 0.25F;
            out[i] = new float[]{cx + (rng.nextFloat() * 2 - 1) * room, cz + (rng.nextFloat() * 2 - 1) * room, scale, rng.nextInt(4)};
        }
        return out;
    }

    /** Build thread: a crop seen one stage up while near starts growing (see {@link #GROW_SECONDS}). */
    private static void noteAge(long at, BlockState state, boolean near, BlockAndTintGetter region, BlockPos pos) {
        int age = state.getValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE);
        Integer before = KNOWN_AGE.put(at, age);
        if (before == null || before == age) return;
        GROWING.remove(at);
        if (!near || age != before + 1 || bonemealed(at)) return;
        BlockStateModel now, was;
        BlockState prev = state.setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, before);
        synchronized (ORIGINALS) {
            now = ORIGINALS.get(state);
            was = ORIGINALS.get(prev);
        }
        if (now == null || was == null) return;
        float from = Math.min(1.0F, heightOf(prev, was, region, pos) / heightOf(state, now, region, pos));
        if (from < 0.98F) GROWING.put(at, new Growth(drawSeconds(), from, Util.getMillis()));
    }

    private static ByteBuffer grow(ByteBuffer b) {
        ByteBuffer n = ByteBuffer.allocate(b.capacity() * 2).order(java.nio.ByteOrder.nativeOrder());
        b.flip();
        n.put(b);
        return n;
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        int cx = event.getChunk().getPos().x(), cz = event.getChunk().getPos().z();
        SCANS.keySet().removeIf(key -> SectionPos.x(key) == cx && SectionPos.z(key) == cz);
        CROP_SECTIONS.keySet().removeIf(key -> SectionPos.x(key) == cx && SectionPos.z(key) == cz);
        BUILT_NEAR.keySet().removeIf(key -> SectionPos.x(key) == cx && SectionPos.z(key) == cz);
        KNOWN_AGE.keySet().removeIf(at -> BlockPos.getX(at) >> 4 == cx && BlockPos.getZ(at) >> 4 == cz);
        GROWING.keySet().removeIf(at -> BlockPos.getX(at) >> 4 == cx && BlockPos.getZ(at) >> 4 == cz);
        FruitGrowth.KNOWN_AGE.keySet().removeIf(at -> BlockPos.getX(at) >> 4 == cx && BlockPos.getZ(at) >> 4 == cz);
        FruitGrowth.GROWING.keySet().removeIf(at -> BlockPos.getX(at) >> 4 == cx && BlockPos.getZ(at) >> 4 == cz);
        FruitGrowth.BUILT.keySet().removeIf(key -> SectionPos.x(key) == cx && SectionPos.z(key) == cz);
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        SCANS.clear();
        CROP_SECTIONS.clear();
        BUILT_NEAR.clear();
        KNOWN_AGE.clear();
        GROWING.clear();
        FruitGrowth.KNOWN_AGE.clear();
        FruitGrowth.GROWING.clear();
        FruitGrowth.BUILT.clear();
        synchronized (NEAR) {
            NEAR.clear();
        }
        freeMeshes();
    }

    // ------------------------------------------------------------------------------------------------ 2. upload

    public static void onPrepareRenderBuffers(PrepareRenderBuffersEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !active()) {
            if (!MESHES.isEmpty()) freeMeshes();
            synchronized (NEAR) {
                NEAR.clear();   // switched back on: every crop starts in the chunk mesh, near ones are switched over below
            }
            return;
        }
        if (level != meshLevel) {
            freeMeshes();
            meshLevel = level;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        lastCam = cam;
        finishGrowths();
        switchNearSections(level, cam);
        double build = RADIUS + 12.0, keep = build + 12.0;
        var it = MESHES.long2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Long2ObjectMap.Entry<Mesh> e = it.next();
            Mesh m = e.getValue();
            SectionPlants s = SCANS.get(e.getLongKey());
            if (s == null || s.version != m.version || distance(cam, m.originX, m.originZ) > keep) {
                m.buffer.close();
                it.remove();
            }
        }
        List<Map.Entry<Long, SectionPlants>> stale = new ArrayList<>();
        for (Map.Entry<Long, SectionPlants> e : SCANS.entrySet()) {
            SectionPlants s = e.getValue();
            if (distance(cam, s.originX, s.originZ) > build || Math.abs(s.originY + 8 - cam.y) > build + 8) continue;
            if (!MESHES.containsKey(e.getKey().longValue())) stale.add(e);
        }
        stale.sort(Comparator.comparingDouble(e -> distance(cam, e.getValue().originX, e.getValue().originZ)));
        int n = 0;
        for (Map.Entry<Long, SectionPlants> e : stale) {
            if (n++ >= MAX_SECTION_UPLOADS_PER_FRAME) break;
            SectionPlants s = e.getValue();
            ByteBuffer data = MemoryUtil.memAlloc(s.vertices.length);
            try {
                data.put(s.vertices).flip();
                GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "mcslime swaying plants", GpuBuffer.USAGE_VERTEX, data);
                MESHES.put(e.getKey().longValue(), new Mesh(buffer, s.count, s.version, s.originX, s.originY, s.originZ));
            } finally {
                MemoryUtil.memFree(data);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ 3. draw

    public static void onAfterOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        if (MESHES.isEmpty() || !active()) return;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        LongOpenHashSet visible = new LongOpenHashSet();
        event.getRenderableSections().forEach(section -> {
            BlockPos o = section.getRenderOrigin();
            visible.add(SectionPos.asLong(SectionPos.blockToSectionCoord(o.getX()), SectionPos.blockToSectionCoord(o.getY()),
                    SectionPos.blockToSectionCoord(o.getZ())));
        });
        AbstractTexture atlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS);
        RenderPass pass = event.getRenderPass();
        pass.pushDebugGroup(() -> "mcslime swaying plants");
        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
        pass.setUniform("Sampler0", atlas.getTextureView(), atlas.getSampler());
        pass.setUniform("Sampler2", Minecraft.getInstance().gameRenderer.lightmap(),
                RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
        Matrix4f modelView = new Matrix4f(event.getModelViewMatrix());
        float seconds = drawSeconds();
        Vector4f params = new Vector4f(seconds, WIND, 0.0F, 0.0F);
        for (Long2ObjectMap.Entry<Mesh> e : MESHES.long2ObjectEntrySet()) {
            Mesh m = e.getValue();
            if (!visible.contains(e.getLongKey()) || distance(cam, m.originX, m.originZ) > RADIUS + 12.0) continue;
            Vector3f offset = new Vector3f((float) (m.originX - cam.x), (float) (m.originY - cam.y), (float) (m.originZ - cam.z));
            Matrix4f extra = new Matrix4f(
                    m.originX & 1023, m.originY, m.originZ & 1023, 0.0F,
                    0.0F, 0.0F, 0.0F, 0.0F,
                    0.0F, 0.0F, 0.0F, 0.0F,
                    0.0F, 0.0F, 0.0F, 0.0F);
            GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(modelView, params, offset, extra);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, m.buffer.slice(0, (long) m.vertices * VERTEX_BYTES));
            pass.draw(m.vertices, 1, 0, 0);
        }
        pass.popDebugGroup();
    }

    /**
     * Crop sections that crossed the line (in past {@link #NEAR_IN}, out past {@link #NEAR_OUT}) are rebuilt, nearest
     * first and at most {@link #MAX_SWITCHES_PER_FRAME} a frame; the rest wait for the next frame.
     */
    /** Growths that have played out are dropped and their sections rescanned without them. */
    private static void finishGrowths() {
        if (GROWING.isEmpty() && FruitGrowth.GROWING.isEmpty()) return;
        long now = Util.getMillis();
        var extractor = Minecraft.getInstance().levelExtractor;
        FruitGrowth.GROWING.entrySet().removeIf(e -> {
            if (now - e.getValue().millis() < (long) (GROW_SECONDS * 1000) + 500L) return false;
            long at = e.getKey();
            extractor.setSectionDirty(BlockPos.getX(at) >> 4, BlockPos.getY(at) >> 4, BlockPos.getZ(at) >> 4);
            return true;
        });
        GROWING.entrySet().removeIf(e -> {
            if (now - e.getValue().millis < (long) (GROW_SECONDS * 1000) + 500L) return false;
            long at = e.getKey();
            extractor.setSectionDirty(BlockPos.getX(at) >> 4, BlockPos.getY(at) >> 4, BlockPos.getZ(at) >> 4);
            return true;
        });
    }

    private static boolean growingIn(long sectionKey) {
        for (long at : GROWING.keySet())
            if (SectionPos.asLong(BlockPos.getX(at) >> 4, BlockPos.getY(at) >> 4, BlockPos.getZ(at) >> 4) == sectionKey) return true;
        return false;
    }

    private static void switchNearSections(ClientLevel level, Vec3 cam) {
        List<long[]> cross = new ArrayList<>();
        synchronized (NEAR) {
            for (Map.Entry<Long, int[]> e : CROP_SECTIONS.entrySet()) {
                long key = e.getKey();
                double d = distance(cam, e.getValue()[0], e.getValue()[2]);
                boolean near = NEAR.contains(key);
                if (Boolean.getBoolean("mcslime.cropSwayAll")) d = 0;   // A/B captures: every crop sways, as before the switch
                if (near && d > NEAR_OUT && growingIn(key)) continue;   // let a growing crop finish before it goes still
                if (!near && d < NEAR_IN || near && d > NEAR_OUT) cross.add(new long[]{key, Double.doubleToLongBits(d)});
            }
            NEAR.removeIf(key -> !CROP_SECTIONS.containsKey(key));
        }
        if (cross.isEmpty()) return;
        cross.sort(Comparator.comparingDouble(c -> Double.longBitsToDouble(c[1])));
        var extractor = Minecraft.getInstance().levelExtractor;
        for (int i = 0; i < cross.size() && i < MAX_SWITCHES_PER_FRAME; i++) {
            long key = cross.get(i)[0];
            synchronized (NEAR) {
                if (!NEAR.remove(key)) NEAR.add(key);
            }
            extractor.setSectionDirty(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key));
        }
    }

    private static void freeMeshes() {
        for (Mesh m : MESHES.values()) m.buffer.close();
        MESHES.clear();
    }

    private static double distance(Vec3 cam, int originX, int originZ) {
        double dx = originX + 8.0 - cam.x, dz = originZ + 8.0 - cam.z;
        return Math.sqrt(dx * dx + dz * dz) - 11.3;
    }
}
