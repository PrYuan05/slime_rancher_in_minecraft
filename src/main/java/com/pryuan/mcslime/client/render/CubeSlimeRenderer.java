package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.WeakHashMap;

/**
 * Fallback cube renderer for non-Pink slimes prior to Stage 3, already using the new
 * parametric vector face ({@link SlimeFace}) instead of the removed SlimeFaceLayer / face PNGs.
 */
public class CubeSlimeRenderer<T extends BaseSlimeEntity> extends MobRenderer<T, CubeSlimeRenderState, CubeSlimeModel> {
    private static final WeakHashMap<BaseSlimeEntity, SlimeFace.State> FACE_STATES = new WeakHashMap<>();

    public CubeSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new CubeSlimeModel(context.bakeLayer(CubeSlimeModel.LAYER_LOCATION)), 0.45F);
    }

    @Override
    protected RenderType getRenderType(CubeSlimeRenderState state, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (bodyVisible) {
            return RenderTypes.entityTranslucent(this.getTextureLocation(state));
        }
        return super.getRenderType(state, bodyVisible, translucent, glowing);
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
        SlimeFace.State faceState = FACE_STATES.computeIfAbsent(entity, k -> new SlimeFace.State());
        state.faceParams = faceState.update(SlimeFace.Expr.from(state.expression));
    }

    @Override
    public void submit(CubeSlimeRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (!state.isInvisible && !state.isTarr && state.faceParams != null) {
            float s = state.visualScale * state.scale;
            float squishFactor = 1.0F / (state.squish * 0.5F + 1.0F);
            float xz = squishFactor * s;
            float y = (1.0F / squishFactor) * s;
            if (state.species == SlimeSpecies.PUDDLE) {
                xz *= 1.15F;
                y *= 0.52F;
            }
            double dx = camera.pos.x - state.x;
            double dy = camera.pos.y - state.y;
            double dz = camera.pos.z - state.z;
            double distSq = dx * dx + dy * dy + dz * dz;
            SlimeFace.FaceParams fp = state.faceParams;

            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.YP, 180.0F - state.bodyRot);
            poseStack.scale(xz / 16.0F, y / 16.0F, xz / 16.0F);
            collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                    (pose, vc) -> SlimeFace.emit(pose, vc, state.lightCoords, fp, distSq, SlimeFace.FLAT));
            poseStack.popPose();
        }
    }

    @Override
    protected void scale(CubeSlimeRenderState state, PoseStack poseStack) {
        float s = state.visualScale;
        float squishFactor = 1.0F / (state.squish * 0.5F + 1.0F);
        float xz = squishFactor * s;
        float y = (1.0F / squishFactor) * s;
        if (state.species == SlimeSpecies.PUDDLE) {
            xz *= 1.15F;
            y *= 0.52F;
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
