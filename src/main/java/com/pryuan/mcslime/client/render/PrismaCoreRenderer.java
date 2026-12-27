package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PrismaCoreBlock;
import com.pryuan.mcslime.block.PrismaCoreBlockEntity;
import com.pryuan.mcslime.block.PrismaCoreSkinBlock;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.PrepareRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

/**
 * Draws the Prisma Core round its heart ({@link PrismaCoreBlock}): SR2's splashed core, or the round one that floats there once the labyrinth is purified
 * (使用者 2026-12-27, sheet 138). Each of the two bodies is put on the graphics card once and is one draw a frame; what its skin looks like, and that its colours
 * wander, is all in {@code shaders/core/prisma_core.fsh}. The bodies are made by {@code scripts/sr2/prisma_core_body.py}.
 * <p>
 * Should the graphics card not take the shader, the same bodies are drawn plainly: slower, but what one bumps into is never unseen.
 */
public class PrismaCoreRenderer implements BlockEntityRenderer<PrismaCoreBlockEntity, PrismaCoreRenderer.State> {
    /** A corner as it stands in the mesh files ({@link PrismaCoreMesh}). */
    public static final VertexFormat CORNER = VertexFormat.builder(0)
            .addAttribute("Position", GpuFormat.RGB32_FLOAT)
            .addAttribute("Normal", GpuFormat.RGBA8_SNORM)
            .addAttribute("Color", GpuFormat.RGBA8_UNORM)
            .build();
    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/prisma_core"))
            .withVertexShader(McSlimeMod.id("core/prisma_core"))
            .withFragmentShader(McSlimeMod.id("core/prisma_core"))
            .withVertexBinding(0, CORNER)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build();

    /** How long the one takes to become the other, in ticks. */
    static final int CHANGES = 40;
    /** How small the splashed one gets before it goes: small enough to lie inside the round one. */
    static final float HIDDEN = 0.17F;
    /** The middle of the round one, from the middle of the heart: what the splashed one draws in to, and what the round one grows out of. */
    static final Vector3f MIDDLE = new Vector3f(0.7F, 1.0F, -1.05F);

    private enum Body {
        SPLASHED("splashed"), CALM("calm");

        private final String name;
        private @Nullable PrismaCoreMesh mesh;
        private @Nullable GpuBuffer corners, indices;

        Body(String name) { this.name = name; }

        PrismaCoreMesh mesh() {
            if (mesh == null)
                try (InputStream in = Minecraft.getInstance().getResourceManager().open(McSlimeMod.id("meshes/prisma_core_" + name + ".bin"))) {
                    mesh = PrismaCoreMesh.read(in);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            return mesh;
        }

        void upload() {
            if (corners != null) return;
            corners = buffer(" corners", GpuBuffer.USAGE_VERTEX, mesh().corners());
            indices = buffer(" indices", GpuBuffer.USAGE_INDEX, mesh().indices());
        }

        private GpuBuffer buffer(String of, int usage, ByteBuffer bytes) {
            ByteBuffer data = MemoryUtil.memAlloc(bytes.capacity());
            try {
                data.put(0, bytes, 0, bytes.capacity());
                return RenderSystem.getDevice().createBuffer(() -> "mcslime prisma core " + name + of, usage, data);
            } finally {
                MemoryUtil.memFree(data);
            }
        }

        void free() {
            if (corners != null) corners.close();
            if (indices != null) indices.close();
            corners = indices = null;
        }
    }

    public static class State extends BlockEntityRenderState {
        private Seen core = new Seen(Vec3.ZERO, Direction.SOUTH, false, Float.MAX_VALUE);
    }

    /** A core that is looked at in this frame: the middle of its heart, where that faces, whether it is calm, and for how many ticks. */
    private record Seen(Vec3 middle, Direction front, boolean calm, float since) {
        float turn() { return (float) Math.atan2(-front.getStepZ(), front.getStepX()); }
    }

    private static final Map<BlockPos, Seen> SEEN = new HashMap<>();

    public PrismaCoreRenderer(BlockEntityRendererProvider.Context context) {}

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerOptionalPipeline(PIPELINE);
    }

    /** No frame round what one aims at: the game would frame a single unseen cell, a box askew on the skin. */
    public static void onOutline(ExtractBlockOutlineRenderStateEvent event) {
        Block b = event.getBlockState().getBlock();
        if (b instanceof PrismaCoreBlock || b instanceof PrismaCoreSkinBlock) event.setCanceled(true);
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        SEEN.clear();
        for (Body body : Body.values()) body.free();
    }

    /**
     * How large a body is drawn when it has been so for {@code since} ticks. The splashed one draws in to the middle of the round one and stays hidden there, while
     * that grows out of it; and back again, should the labyrinth be as before.
     */
    static float size(boolean calmBody, boolean calm, float since) {
        float t = Math.clamp(since / CHANGES, 0, 1);
        if (!calm) t = 1 - t;
        if (t == 0 || t == 1) return calmBody == (t == 1) ? 1 : 0;
        float in = Math.min(t / 0.7F, 1), out = 1 - Math.max(t - 0.25F, 0) / 0.75F;
        return calmBody ? 1 - out * out * out : 1 - (1 - HIDDEN) * in * in * (3 - 2 * in);
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public int getViewDistance() { return 192; }

    @Override
    public boolean shouldRenderOffScreen() { return true; }

    @Override
    public AABB getRenderBoundingBox(PrismaCoreBlockEntity be) {
        return PrismaCoreBlock.room(be.getBlockPos(), be.getBlockState().getValue(PrismaCoreBlock.FACING));
    }

    @Override
    public void extractRenderState(PrismaCoreBlockEntity be, State s, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, crumblingOverlay);
        s.core = new Seen(Vec3.atCenterOf(be.getBlockPos()), be.getBlockState().getValue(PrismaCoreBlock.FACING), be.getBlockState().getValue(PrismaCoreBlock.CALM), be.sinceItChanged(partialTick));
        SEEN.put(be.getBlockPos(), s.core);
    }

    public static void onPrepareRenderBuffers(PrepareRenderBuffersEvent event) {
        if (!SEEN.isEmpty()) for (Body body : Body.values()) body.upload();
    }

    public static void onAfterOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        if (SEEN.isEmpty()) return;
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(PIPELINE);
        if (pipeline != null) {
            Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
            RenderPass pass = event.getRenderPass();
            pass.pushDebugGroup(() -> "mcslime prisma core");
            pass.setPipeline(pipeline);
            for (Seen core : SEEN.values()) {
                // the shader works in the core's own places, so the eye is brought there, and the hall's turn goes into the view
                Vector3f eye = cam.subtract(core.middle).toVector3f().rotateY(-core.turn());
                Matrix4f view = new Matrix4f(event.getModelViewMatrix()).rotateY(core.turn());
                for (Body body : Body.values()) {
                    float size = size(body == Body.CALM, core.calm, core.since);
                    if (size == 0 || body.corners == null || body.indices == null) continue;
                    Matrix4f look = new Matrix4f().m00(MIDDLE.x).m01(MIDDLE.y).m02(MIDDLE.z).m03(size).m10(body.ordinal());
                    pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1.0F), eye.negate(new Vector3f()), look));
                    pass.setVertexBuffer(0, body.corners.slice());
                    pass.setIndexBuffer(body.indices, IndexType.SHORT);
                    pass.drawIndexed(body.mesh().indexCount(), 1, 0, 0, 0);
                }
            }
            pass.popDebugGroup();
        }
        SEEN.clear();
    }

    /** Only where there is no shader for it. */
    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (RenderSystem.getCompiledPipelineNullable(PIPELINE) != null) return;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.rotate(Axis.YP.rotation(s.core.turn()));
        boolean calm = s.core.calm;
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> plain(pose, vc, (calm ? Body.CALM : Body.SPLASHED).mesh(), calm));
        poseStack.popPose();
    }

    private static void plain(PoseStack.Pose pose, VertexConsumer vc, PrismaCoreMesh mesh, boolean calm) {
        int dark = calm ? 0xFFC28DCC : 0xFF5E1A59, light = calm ? 0xFFFBE8E6 : 0xFFEF95BC;
        for (int i = 0; i < mesh.indexCount(); i += 3)
            for (int k = 0; k < 4; k++) {   // a quad whose last two corners are the same
                int c = mesh.index(i + Math.min(k, 2));
                vc.addVertex(pose, mesh.place(c, 0), mesh.place(c, 1), mesh.place(c, 2)).setColor(ARGB.srgbLerp(Math.clamp(0.4F + 0.35F * mesh.way(c, 1) + 0.4F * mesh.hollow(c), 0, 1), dark, light));
            }
    }
}
