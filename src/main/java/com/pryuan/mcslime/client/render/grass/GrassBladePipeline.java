package com.pryuan.mcslime.client.render.grass;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/**
 * The grass blade pipeline: opaque, double-sided triangles drawn into the solid pass right after the terrain, with
 * the shaders in {@code assets/mcslime/shaders/core/grass_blades.{vsh,fsh}}.
 *
 * <p>The only vertex input is a per-instance one (step rate 1): one 28-byte record per blade. The seven vertices of
 * each blade come from {@code gl_VertexIndex} and a 15-entry index buffer shared by every draw.
 */
public final class GrassBladePipeline {
    /** One record per blade: root (section-relative), tint + rank, height + facing, packed light. */
    public static final VertexFormat BLADE_INSTANCE = VertexFormat.builder(1)
            .addAttribute("Position", GpuFormat.RGB32_FLOAT)
            .addAttribute("Color", GpuFormat.RGBA8_UNORM)
            .addAttribute("UV0", GpuFormat.RG32_FLOAT)
            .addAttribute("UV2", GpuFormat.RG16_SINT)
            .build();
    public static final int INSTANCE_BYTES = 28;

    /** Vertices of one blade: five left/right pairs from the root up into the round head, then the tip. */
    public static final int VERTS_PER_BLADE = 11;
    /** Nine triangles: four quads' worth of strip, closed by the tip. */
    public static final short[] BLADE_INDICES = {
            0, 1, 3, 0, 3, 2,
            2, 3, 5, 2, 5, 4,
            4, 5, 7, 4, 7, 6,
            6, 7, 9, 6, 9, 8,
            8, 9, 10
    };

    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/grass_blades"))
            .withVertexShader(McSlimeMod.id("core/grass_blades"))
            .withFragmentShader(McSlimeMod.id("core/grass_blades"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
            .withVertexBinding(0, BLADE_INSTANCE)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build();

    private GrassBladePipeline() {}

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }
}
