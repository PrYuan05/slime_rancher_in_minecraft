package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.UnstableWallBlock;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent;
import net.neoforged.neoforge.client.event.PrepareRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/**
 * The film of the unstable walls. All blocks of a {@link UnstableWallBlock} wall that touch share one sheet, as large as the wall and
 * with one patch like oil on water in its middle ({@code unstable_film.fsh}), so nothing of the blocks shows, whatever the doorway's
 * size and shape. It is laid over the blocks' own model, a quiet violet cube in the chunk mesh: where the film cannot be drawn, that is
 * still there, and a wall is never invisible.
 * <p>
 * A section with wall blocks tells of them when it is built; the few walls there are get their faces once, before the next frame, and
 * after that a wall costs one small draw a frame.
 */
public final class UnstableFilm {
    /** Drawn right on the blocks' own faces, so nearer by a hair, as vanilla draws the cracks of a block being broken. */
    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/unstable_film"))
            .withVertexShader(McSlimeMod.id("core/unstable_film"))
            .withFragmentShader(McSlimeMod.id("core/unstable_film"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true, 1.0F, 10.0F))
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(true)
            .build();
    private static final Direction[] SIDES = Direction.values();
    /** A face's corners along its two sides, as two triangles. */
    private static final int[][] CORNERS = {{0, 0}, {1, 0}, {1, 1}, {0, 0}, {1, 1}, {0, 1}};
    /** Floats of a vertex: its place from the wall's lowest corner, and on the film from its middle; both in blocks. */
    static final int VERTEX = 5;

    /** One wall's sheet: the wall's lowest corner, the film's width and height, and the triangles it is drawn with. */
    record Film(BlockPos low, float width, float height, float[] vertices) {}

    private record Drawn(Film film, GpuBuffer buffer) {}

    /** Client thread: the closed wall blocks of every section that has some, as it was last built. */
    private static final Map<Long, List<BlockPos>> WALLS = new HashMap<>();
    private static final List<Drawn> DRAWN = new ArrayList<>();
    private static boolean changed;

    private UnstableFilm() {}

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerOptionalPipeline(PIPELINE);
    }

    private static boolean shows(BlockState state) {
        return state.getBlock() instanceof UnstableWallBlock && !state.getValue(UnstableWallBlock.OPEN);
    }

    public static void onAddSectionGeometry(AddSectionGeometryEvent event) {
        Level level = event.getLevel();
        if (level != Minecraft.getInstance().level) return;
        BlockPos origin = event.getSectionOrigin();
        int index = level.getSectionIndex(origin.getY());
        if (index < 0 || index >= level.getSectionsCount()) return;
        LevelChunkSection section = level.getChunk(origin).getSection(index);
        List<BlockPos> here = new ArrayList<>();
        if (section.maybeHas(UnstableFilm::shows))
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                if (shows(section.getBlockState(x, y, z))) here.add(origin.offset(x, y, z));
        long key = SectionPos.asLong(origin);
        List<BlockPos> before = here.isEmpty() ? WALLS.remove(key) : WALLS.put(key, here);
        changed |= before != null || !here.isEmpty();   // also when only what stands in front of a wall is new
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        int x = event.getChunk().getPos().x(), z = event.getChunk().getPos().z();
        changed |= WALLS.keySet().removeIf(key -> SectionPos.x(key) == x && SectionPos.z(key) == z);
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        WALLS.clear();
        free();
    }

    public static void onPrepareRenderBuffers(PrepareRenderBuffersEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!changed || level == null) return;
        changed = false;
        free();
        List<BlockPos> known = WALLS.values().stream().flatMap(List::stream).toList();
        // a wall opens and closes whole: what the world holds now counts, not which of its sections happens to be built already
        for (Film film : films(known, pos -> shows(level.getBlockState(pos)), (pos, side) -> Block.shouldRenderFace(level.getBlockState(pos), level.getBlockState(pos.relative(side)), side))) {
            if (film.vertices.length == 0) continue;
            ByteBuffer data = MemoryUtil.memAlloc(film.vertices.length * Float.BYTES);
            try {
                data.asFloatBuffer().put(film.vertices);
                DRAWN.add(new Drawn(film, RenderSystem.getDevice().createBuffer(() -> "mcslime unstable wall", GpuBuffer.USAGE_VERTEX, data)));
            } finally {
                MemoryUtil.memFree(data);
            }
        }
    }

    public static void onAfterOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        if (DRAWN.isEmpty()) return;
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(PIPELINE);
        if (pipeline == null) {   // the blocks' own model it is, until a wall is built anew
            free();
            return;
        }
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Matrix4f modelView = new Matrix4f(event.getModelViewMatrix());
        RenderPass pass = event.getRenderPass();
        pass.pushDebugGroup(() -> "mcslime unstable walls");
        pass.setPipeline(pipeline);
        for (Drawn drawn : DRAWN) {
            Film film = drawn.film;
            long own = Mth.getSeed(film.low);
            Matrix4f look = new Matrix4f().m00(film.width).m01(film.height).m02(own >>> 20 & 255).m03(own >>> 40 & 255);
            Vector3f offset = new Vector3f((float) (film.low.getX() - cam.x), (float) (film.low.getY() - cam.y), (float) (film.low.getZ() - cam.z));
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(modelView, new Vector4f(1.0F), offset, look));
            pass.setVertexBuffer(0, drawn.buffer.slice());
            pass.draw(film.vertices.length / VERTEX, 1, 0, 0);
        }
        pass.popDebugGroup();
    }

    private static void free() {
        DRAWN.forEach(drawn -> drawn.buffer.close());
        DRAWN.clear();
    }

    /** The walls that the {@code known} blocks are part of, each of all blocks that touch, with a film on every face that {@code seen} lets through. */
    static List<Film> films(Collection<BlockPos> known, Predicate<BlockPos> isWall, BiPredicate<BlockPos, Direction> seen) {
        List<Film> films = new ArrayList<>();
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos first : known) {
            if (!isWall.test(first) || !done.add(first)) continue;
            List<BlockPos> wall = new ArrayList<>(List.of(first));
            for (int i = 0; i < wall.size(); i++) for (Direction side : SIDES) {
                BlockPos next = wall.get(i).relative(side);
                if (isWall.test(next) && done.add(next)) wall.add(next);
            }
            films.add(film(wall, done, seen));
        }
        return films;
    }

    /** {@code blocks} holds all of the wall's and none that touch it. */
    private static Film film(List<BlockPos> wall, Set<BlockPos> blocks, BiPredicate<BlockPos, Direction> seen) {
        BoundingBox box = BoundingBox.encapsulatingPositions(wall).orElseThrow();
        BlockPos low = new BlockPos(box.minX(), box.minY(), box.minZ());
        int thinnest = Math.min(box.getZSpan(), Math.min(box.getXSpan(), box.getYSpan()));
        Direction.Axis through = thinnest == box.getZSpan() ? Direction.Axis.Z : thinnest == box.getXSpan() ? Direction.Axis.X : Direction.Axis.Y;
        Direction.Axis across = through == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X, up = through == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
        Vec3i size = new Vec3i(box.getXSpan(), box.getYSpan(), box.getZSpan());
        List<float[]> vertices = new ArrayList<>();
        for (BlockPos pos : wall) for (Direction side : SIDES) {
            if (blocks.contains(pos.relative(side)) || !seen.test(pos, side)) continue;
            // two sides of the face, so that a x b points out of the block: its corners run counter-clockwise
            Vec3i n = side.getUnitVec3i(), a = (side.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST).getUnitVec3i(), b = n.cross(a);
            BlockPos corner = pos.subtract(low).offset((1 + n.getX() - a.getX() - b.getX()) / 2, (1 + n.getY() - a.getY() - b.getY()) / 2, (1 + n.getZ() - a.getZ() - b.getZ()) / 2);
            for (int[] c : CORNERS) {
                BlockPos at = corner.offset(a.multiply(c[0])).offset(b.multiply(c[1]));
                // round an edge of the wall the film goes on, by how deep in the wall it is
                int deep = at.get(through);
                float u = at.get(across) - size.get(across) / 2.0F + n.get(across) * deep, v = at.get(up) - size.get(up) / 2.0F + n.get(up) * deep;
                vertices.add(new float[]{at.getX(), at.getY(), at.getZ(), u, v});
            }
        }
        float[] all = new float[vertices.size() * VERTEX];
        for (int i = 0; i < vertices.size(); i++) System.arraycopy(vertices.get(i), 0, all, i * VERTEX, VERTEX);
        return new Film(low, size.get(across), size.get(up), all);
    }
}
