package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Renders pure slimes & Largo hybrid slimes with procedural Squash & Stretch hop physics
 * and automatic Normal vs Radiant (★) texture switching.
 */
public class CubeSlimeRenderer<T extends BaseSlimeEntity> extends MobRenderer<T, CubeSlimeRenderState, CubeSlimeModel> {
    public CubeSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new CubeSlimeModel(context.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 0.45F);
    }

    @Override
    public CubeSlimeRenderState createRenderState() {
        return new CubeSlimeRenderState();
    }

    @Override
    public void extractRenderState(T entity, CubeSlimeRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.species = entity.getSpecies();
        state.secondarySpecies = (entity instanceof LargoSlimeEntity largo) ? largo.getSecondarySpecies() : null;
        state.isRadiant = entity.isRadiant();
        state.expression = entity.getExpression();
        state.accessory = entity.getAccessory();
        state.squish = Mth.lerp(partialTick, entity.oSquish, entity.squish);
        state.visualScale = (entity instanceof LargoSlimeEntity) ? 1.85F : 1.0F;
        state.isTarr = false;
    }

    @Override
    protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
        float s = state.visualScale;
        float squishFactor = 1.0F / (state.squish * 0.5F + 1.0F);
        float xz = squishFactor * s;
        float y = (1.0F / squishFactor) * s;
        if (state.species == SlimeSpecies.PUDDLE) {
            xz *= 1.15F;
            y *= 0.52F; // Iconic flat jelly puddle silhouette!
        }
        poseStack.scale(xz, y, xz);
    }

    @Override
    public Identifier getTextureLocation(CubeSlimeRenderState state) {
        String id = state.species.getId();
        String suffix = state.isRadiant ? "_radiant" : "";
        return McSlimeMod.id("textures/entity/slime/" + id + "_slime" + suffix + ".png");
    }
}
