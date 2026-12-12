package com.pryuan.mcslime.client.dimension;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.pryuan.mcslime.McSlimeMod;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import net.neoforged.neoforge.client.event.RegisterCustomEnvironmentEffectRendererEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * The Grey Labyrinth's skybox ({@code neoforge:custom_skybox} on its dimension type). Outside the Impossible Sky it
 * draws nothing, so the sky stays the plain fog colour every zone had before. In the Sky it lays a gradient dome over
 * that fog colour: a lavender / blue-purple band at the horizon ({@link LabyrinthSkyLighting#horizonRgb}) rising into
 * the zone's light blue ({@link LabyrinthSkyLighting#zenithRgb}). The dome takes no fog, so the sky stays light while
 * the walls and towers far off fade into the deeper haze. Below the horizon it thins out, and the cloud sea fades
 * into the haze.
 */
public final class LabyrinthSkyDome implements CustomSkyboxRenderer {
    public static final Identifier ID = McSlimeMod.id("grey_labyrinth");

    /** Vertex colours, tinted per draw by the colour modulator; no fog, no depth, blended over the clear colour. */
    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(McSlimeMod.id("pipeline/labyrinth_sky_dome"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    /**
     * The Impossible Sky's cloud sea: textured, vertex-coloured, translucent and depth-tested like the plain layers,
     * but without world fog (it fades by its own vertex colours, {@link LabyrinthSkyLighting#cloudHazeAmount}).
     */
    public static final RenderPipeline CLOUD_PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withLocation(McSlimeMod.id("pipeline/labyrinth_sky_clouds"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader("core/position_tex_color")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withCull(false)
            .build();
    private static final java.util.Map<Identifier, RenderType> CLOUD_TYPES = new java.util.HashMap<>();

    public static RenderType cloudType(Identifier texture) {
        return CLOUD_TYPES.computeIfAbsent(texture, t -> RenderType.create("mcslime_labyrinth_sky_clouds",
                RenderSetup.builder(CLOUD_PIPELINE).withTexture("Sampler0", t).sortOnUpload().createRenderSetup()));
    }

    private static final float RADIUS = 100.0F;
    private static final int SEGMENTS = 32;
    /** Ring elevations in degrees, below the horizon to the zenith. */
    private static final float[] RINGS = {-24, -14, -8, -4, -1, 2, 5, 9, 14, 20, 27, 35, 45, 56, 68, 80, 90};

    private static GpuBuffer horizonDome, zenithDome;
    private static int vertexCount;

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
        event.registerPipeline(CLOUD_PIPELINE);
    }

    public static void onRegisterRenderers(RegisterCustomEnvironmentEffectRendererEvent event) {
        event.registerSkyboxRenderer(ID, new LabyrinthSkyDome());
    }

    @Override
    public boolean renderSky(LevelRenderState levelRenderState, SkyRenderState skyRenderState, Matrix4fc modelViewMatrix, GpuBufferSlice skyFog) {
        Vec3 cam = levelRenderState.cameraRenderState.pos;
        float share = LabyrinthSkyLighting.skyShare(cam.x, cam.z);
        // inside the clouds and during a Prisma disruption the fog's own colours take over again
        share *= 1.0F - LabyrinthAtmosphereState.cloudCoverWeight(cam.y) / 0.92F;
        share *= 1.0F - LabyrinthAtmosphereState.smoothBlend();
        if (share <= 0.002F) return true;   // every other zone: no sky drawn, as before (the clear colour is the fog)

        ensureMeshes();
        float[] horizon = LabyrinthSkyLighting.horizonRgb(cam.y);
        float[] zenith = LabyrinthSkyLighting.zenithRgb(cam.y);
        Matrix4f view = new Matrix4f(modelViewMatrix);
        GpuBufferSlice horizonTransform = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(horizon[0], horizon[1], horizon[2], share));
        GpuBufferSlice zenithTransform = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(zenith[0], zenith[1], zenith[2], share));

        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "mcslime labyrinth sky dome",
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            pass.setUniform("DynamicTransforms", horizonTransform);
            pass.setVertexBuffer(0, horizonDome.slice());
            pass.draw(vertexCount, 1, 0, 0);
            pass.setUniform("DynamicTransforms", zenithTransform);
            pass.setVertexBuffer(0, zenithDome.slice());
            pass.draw(vertexCount, 1, 0, 0);
        }
        return true;
    }

    private static void ensureMeshes() {
        if (horizonDome != null) return;
        horizonDome = buildDome("Labyrinth sky horizon dome", true);
        zenithDome = buildDome("Labyrinth sky zenith dome", false);
    }

    /** A camera-centred dome of white triangles whose alpha follows the layer's elevation profile. */
    private static GpuBuffer buildDome(String label, boolean horizonLayer) {
        int quads = (RINGS.length - 1) * SEGMENTS;
        vertexCount = quads * 6;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertexCount * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(bytes, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            for (int r = 0; r < RINGS.length - 1; r++) {
                for (int s = 0; s < SEGMENTS; s++) {
                    float[] p00 = point(RINGS[r], s), p10 = point(RINGS[r], s + 1);
                    float[] p01 = point(RINGS[r + 1], s), p11 = point(RINGS[r + 1], s + 1);
                    int c0 = ARGB.white(horizonLayer ? LabyrinthSkyLighting.horizonAlpha(RINGS[r]) : LabyrinthSkyLighting.zenithAlpha(RINGS[r]));
                    int c1 = ARGB.white(horizonLayer ? LabyrinthSkyLighting.horizonAlpha(RINGS[r + 1]) : LabyrinthSkyLighting.zenithAlpha(RINGS[r + 1]));
                    b.addVertex(p00[0], p00[1], p00[2]).setColor(c0);
                    b.addVertex(p10[0], p10[1], p10[2]).setColor(c0);
                    b.addVertex(p11[0], p11[1], p11[2]).setColor(c1);
                    b.addVertex(p00[0], p00[1], p00[2]).setColor(c0);
                    b.addVertex(p11[0], p11[1], p11[2]).setColor(c1);
                    b.addVertex(p01[0], p01[1], p01[2]).setColor(c1);
                }
            }
            try (MeshData mesh = b.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    private static float[] point(float elevDeg, int segment) {
        float e = elevDeg * Mth.DEG_TO_RAD, a = segment * Mth.TWO_PI / SEGMENTS;
        float h = Mth.cos(e) * RADIUS;
        return new float[]{Mth.cos(a) * h, Mth.sin(e) * RADIUS, Mth.sin(a) * h};
    }
}
