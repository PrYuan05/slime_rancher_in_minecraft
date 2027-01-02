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
import net.minecraft.client.renderer.oit.OitPipelineSet;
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
 * the walls and towers far off fade into the deeper haze. Under the horizon it is the cloud sea's own colour (white-blue
 * below the player, light haze toward the horizon), so the cloud layers' puffs sit on a white sea, not the dark haze.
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
     * The Impossible Sky's night stars ({@link LabyrinthStars}): procedural, on a dome over the gradient, added to it
     * (additive), no depth. ColorModulator.a carries tonight's star amount.
     */
    public static final RenderPipeline STAR_PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(McSlimeMod.id("pipeline/labyrinth_stars"))
            .withVertexShader(McSlimeMod.id("core/labyrinth_stars"))
            .withFragmentShader(McSlimeMod.id("core/labyrinth_stars"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private static final RenderPipeline.Snippet CLOUD_SLICE_SNIPPET = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1)
            .withVertexShader(McSlimeMod.id("core/labyrinth_cloud"))
            .withFragmentShader(McSlimeMod.id("core/labyrinth_cloud"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withCull(false)
            .buildSnippet();
    /**
     * The Impossible Sky's cloud sea as a stack of slices ({@link LabyrinthCloudLight}): its own shader shapes each
     * slice's puffs from the texture's density and lights their rims; the normal carries the slice's height and the
     * daylight and the lowest mound top that shows the slice; Sampler1 is {@link LabyrinthCloudTops}, the mound
     * tops around the camera, so the slices only draw over the cloud blocks' mounds. Translucent, depth-tested, no
     * world fog.
     */
    public static final RenderPipeline CLOUD_SLICE_PIPELINE = RenderPipeline.builder(CLOUD_SLICE_SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/labyrinth_cloud_slices"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();
    /** The slices with the video setting "improved transparency", where the game draws all that is see-through in three steps (OIT). */
    private static final OitPipelineSet CLOUD_SLICE_OIT =
            OitPipelineSet.builder(McSlimeMod.id("labyrinth_cloud_slices"), RenderPipeline.builder(CLOUD_SLICE_SNIPPET)).build();
    /**
     * The Impossible Sky's cloud floor: an untextured, vertex-coloured sheet over the cloud blocks, depth-tested so
     * pillars and walkways stand in front of it, and without world fog (the haze would dye the whole sea violet).
     */
    public static final RenderPipeline FLOOR_PIPELINE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(McSlimeMod.id("pipeline/labyrinth_sky_cloud_floor"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withCull(false)
            .build();
    private static RenderType floorType;

    public static RenderType floorType() {
        if (floorType == null) floorType = RenderType.create("mcslime_labyrinth_sky_cloud_floor",
                RenderSetup.builder(FLOOR_PIPELINE).setOitPipelines(RenderPipelines.OIT_DEBUG_QUADS).sortOnUpload().createRenderSetup());
        return floorType;
    }

    private static final java.util.Map<Identifier, RenderType> CLOUD_SLICE_TYPES = new java.util.HashMap<>();

    public static RenderType cloudSliceType(Identifier texture) {
        return CLOUD_SLICE_TYPES.computeIfAbsent(texture, t -> RenderType.create("mcslime_labyrinth_cloud_slices",
                RenderSetup.builder(CLOUD_SLICE_PIPELINE).setOitPipelines(CLOUD_SLICE_OIT).withTexture("Sampler0", t)
                        .withTexture("Sampler1", LabyrinthCloudTops.TEXTURE).sortOnUpload().createRenderSetup()));
    }

    private static final float RADIUS = 100.0F;
    private static final int SEGMENTS = 32;
    /** Ring elevations in degrees, below the horizon to the zenith. */
    private static final float[] RINGS = {-90, -70, -55, -40, -30, -22, -14, -8, -4, -1, 2, 5, 9, 14, 20, 27, 35, 45, 56, 68, 80, 90};

    private static GpuBuffer floorDome, nadirDome, horizonDome, zenithDome, starDome;
    /** Review aid, {@code MCSLIME_STARS=0}: no stars (before/after captures in one build). */
    private static final boolean NO_STARS = "0".equals(System.getenv("MCSLIME_STARS"));
    private static int vertexCount;

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
        event.registerPipeline(STAR_PIPELINE);
        event.registerPipeline(CLOUD_SLICE_PIPELINE);
        event.registerOitPipelineSet(CLOUD_SLICE_OIT);
        event.registerPipeline(FLOOR_PIPELINE);
    }

    public static void onRegisterRenderers(RegisterCustomEnvironmentEffectRendererEvent event) {
        event.registerSkyboxRenderer(ID, new LabyrinthSkyDome());
    }

    @Override
    public boolean renderSky(LevelRenderState levelRenderState, SkyRenderState skyRenderState, Matrix4fc modelViewMatrix, GpuBufferSlice skyFog) {
        Vec3 cam = levelRenderState.cameraRenderState.pos;
        float sky = LabyrinthSkyLighting.skyShare(cam.x, cam.y, cam.z);
        // inside the clouds and during a Prisma disruption the fog's own colours take over again
        float share = sky * (1.0F - LabyrinthAtmosphereState.cloudCoverWeight(cam.y, sky) / 0.92F);
        share *= 1.0F - LabyrinthAtmosphereState.smoothBlend();
        if (share <= 0.002F) return true;   // every other zone: no sky drawn, as before (the clear colour is the fog)

        ensureMeshes();
        Matrix4f view = new Matrix4f(modelViewMatrix);
        // under the horizon: the far cloud sea's colour, then its white-blue base below the player (the cloud layers
        // draw their puffs on it); over it: the horizon band, then the light blue zenith
        GpuBuffer[] domes = {floorDome, nadirDome, horizonDome, zenithDome};
        float[][] colours = {LabyrinthSkyLighting.cloudHazeRgb(cam.y), LabyrinthSkyLighting.cloudBaseRgb(cam.y),
                LabyrinthSkyLighting.horizonRgb(cam.y), LabyrinthSkyLighting.zenithRgb(cam.y)};
        GpuBufferSlice[] transforms = new GpuBufferSlice[domes.length];
        for (int k = 0; k < domes.length; k++)
            transforms[k] = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(colours[k][0], colours[k][1], colours[k][2], share));
        float stars = NO_STARS ? 0.0F : LabyrinthStars.amount(LabyrinthNight.current()) * share;
        GpuBufferSlice starTransform = stars > 0.002F
                ? RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1.0F, 1.0F, 1.0F, stars)) : null;

        RenderTarget target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "mcslime labyrinth sky dome",
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
            for (int k = 0; k < domes.length; k++) {
                pass.setUniform("DynamicTransforms", transforms[k]);
                pass.setVertexBuffer(0, domes[k].slice());
                pass.draw(vertexCount, 1, 0, 0);
            }
            if (starTransform != null) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(STAR_PIPELINE));
                pass.setUniform("DynamicTransforms", starTransform);
                pass.setVertexBuffer(0, starDome.slice());
                pass.draw(vertexCount, 1, 0, 0);
            }
        }
        return true;
    }

    private static void ensureMeshes() {
        if (horizonDome != null) return;
        floorDome = buildDome("Labyrinth sky cloud floor dome", LabyrinthSkyLighting::floorAlpha);
        nadirDome = buildDome("Labyrinth sky cloud base dome", LabyrinthSkyLighting::nadirAlpha);
        horizonDome = buildDome("Labyrinth sky horizon dome", LabyrinthSkyLighting::horizonAlpha);
        zenithDome = buildDome("Labyrinth sky zenith dome", LabyrinthSkyLighting::zenithAlpha);
        starDome = buildDome("Labyrinth sky star dome", e -> 1.0F);
    }

    /** A camera-centred sphere of white triangles whose alpha follows the layer's elevation profile. */
    private static GpuBuffer buildDome(String label, it.unimi.dsi.fastutil.floats.Float2FloatFunction alpha) {
        int quads = (RINGS.length - 1) * SEGMENTS;
        vertexCount = quads * 6;
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertexCount * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(bytes, PrimitiveTopology.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            for (int r = 0; r < RINGS.length - 1; r++) {
                for (int s = 0; s < SEGMENTS; s++) {
                    float[] p00 = point(RINGS[r], s), p10 = point(RINGS[r], s + 1);
                    float[] p01 = point(RINGS[r + 1], s), p11 = point(RINGS[r + 1], s + 1);
                    int c0 = ARGB.white(alpha.get(RINGS[r]));
                    int c1 = ARGB.white(alpha.get(RINGS[r + 1]));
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
