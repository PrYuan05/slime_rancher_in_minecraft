package com.pryuan.mcslime.client.render;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.pryuan.mcslime.McSlimeMod;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/** Light that is added to what is behind it: the game's own shader of the charged creeper's swirl, weighed by the picture's alpha and hiding nothing. */
public final class GlowRenderTypes {
    private static final RenderPipeline ADDED = RenderPipeline.builder(RenderPipelines.ENERGY_SWIRL_SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/added_light"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();
    private static final Function<Identifier, RenderType> TYPES = Util.memoize(texture -> RenderType.create("mcslime_added_light",
            RenderSetup.builder(ADDED).setOitPipelines(RenderPipelines.OIT_ENERGY_SWIRL).withTexture("Sampler0", texture).sortOnUpload().createRenderSetup()));

    private GlowRenderTypes() {}

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(ADDED);
    }

    /** For quads in the entity vertex format; what is thinner than a tenth in the picture is left out. */
    public static RenderType added(Identifier texture) {
        return TYPES.apply(texture);
    }
}
