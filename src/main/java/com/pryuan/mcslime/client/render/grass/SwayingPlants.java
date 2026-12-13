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
 */
public final class SwayingPlants {
    /** Position (section-relative), colour (shade, a = sway weight), atlas UV, packed light, block (x, z) in section. */
    public static final VertexFormat VERTEX = VertexFormat.builder(0)
            .addAttribute("Position", com.mojang.renderpearl.api.GpuFormat.RGB32_FLOAT)
            .addAttribute("Color", com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM)
            .addAttribute("UV0", com.mojang.renderpearl.api.GpuFormat.RG32_FLOAT)
            .addAttribute("UV2", com.mojang.renderpearl.api.GpuFormat.RG16_SINT)
            .addAttribute("UV1", com.mojang.renderpearl.api.GpuFormat.RG16_SINT)
            .build();
    private static final int VERTEX_BYTES = 32;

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
                    models.put(state, new HiddenWhileSwaying(original));
                }
            }
        }
    }

    /** The plant's own model when swaying is off; nothing (drawn by {@link SwayingPlants}) when it is on. */
    private record HiddenWhileSwaying(BlockStateModel original) implements DynamicBlockStateModel {
        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            if (active()) return;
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
        if (section.hasOnlyAir() || !section.maybeHas(state -> blocks.contains(state.getBlock()))) {
            SCANS.remove(key);
            return;
        }
        int ox = origin.getX(), oy = origin.getY(), oz = origin.getZ();
        event.addRenderer(context -> scan(key, ox, oy, oz, context.getRegion(), blocks));
    }

    private static final Direction[] FACES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** Build thread: every swaying plant's quads, as triangles, in section space. */
    private static void scan(long key, int ox, int oy, int oz, BlockAndTintGetter region, Set<Block> blocks) {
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
                    BlockStateModel model;
                    synchronized (ORIGINALS) {
                        model = ORIGINALS.get(state);
                    }
                    if (model == null) continue;
                    parts.clear();
                    model.collectParts(region, pos, state, RandomSource.create(state.getSeed(pos)), parts);
                    // lit exactly as vanilla's flat lighting does it (BlockModelLighter.prepareQuadFlat): a culled face
                    // is skipped when covered and takes its light from the block it faces; the rest take the block's own
                    Vec3 offset = state.getOffset(pos);
                    net.minecraft.world.level.CardinalLighting cardinal = region.cardinalLighting();
                    BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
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
                                float shade = cardinal.byFace(shadeDir != null ? shadeDir : quad.direction());
                                for (int v : new int[]{0, 1, 2, 0, 2, 3}) {
                                    Vector3fc p = quad.position(v);
                                    float px = (float) (p.x() + offset.x), py = (float) (p.y() + offset.y), pz = (float) (p.z() + offset.z);
                                    out.putFloat(x + px).putFloat(y + py).putFloat(z + pz);
                                    int c = Math.round(shade * 255.0F);
                                    int weight = Math.max(0, Math.min(255, Math.round(py * 200.0F)));   // 0 at the base, ~1.3 blocks = 255
                                    out.put((byte) c).put((byte) c).put((byte) c).put((byte) weight);
                                    long uv = quad.packedUV(v);
                                    out.putFloat(UVPair.unpackU(uv)).putFloat(UVPair.unpackV(uv));
                                    out.putShort(lu).putShort(lv);
                                    out.putShort((short) x).putShort((short) z);
                                    count++;
                                }
                            }
                        }
                    }
                }
            }
        }
        if (count == 0) {
            SCANS.remove(key);
        } else {
            SCANS.put(key, new SectionPlants(SCAN_VERSION.incrementAndGet(), ox, oy, oz, Arrays.copyOf(out.array(), count * VERTEX_BYTES), count));
        }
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
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        SCANS.clear();
        freeMeshes();
    }

    // ------------------------------------------------------------------------------------------------ 2. upload

    public static void onPrepareRenderBuffers(PrepareRenderBuffersEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !active()) {
            if (!MESHES.isEmpty()) freeMeshes();
            return;
        }
        if (level != meshLevel) {
            freeMeshes();
            meshLevel = level;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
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
        float seconds = (float) ((Util.getMillis() % 3_600_000L) / 1000.0);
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

    private static void freeMeshes() {
        for (Mesh m : MESHES.values()) m.buffer.close();
        MESHES.clear();
    }

    private static double distance(Vec3 cam, int originX, int originZ) {
        double dx = originX + 8.0 - cam.x, dz = originZ + 8.0 - cam.z;
        return Math.sqrt(dx * dx + dz * dz) - 11.3;
    }
}
