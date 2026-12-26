package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Gigi as SR2's projectors show her: a flat picture made of light, 16 px a block, that always turns to whoever looks. It is laid down row by
 * row, and a darker line in every third one sinks slowly through her; a white line runs round her, a cone of light stands behind her and
 * short dashes rise in it. She builds up from her feet, waves when she has come, now and then again, and goes out from the top. The picture
 * is made by docs/art_spec_v7/facilities/build_gigi_projector.py, whose cells these are.
 */
public class GigiRenderer extends EntityRenderer<GigiEntity, GigiRenderer.State> {
    private static final Identifier PICTURE = McSlimeMod.id("textures/entity/gigi_hologram.png");
    private static final int FULL_BRIGHT = 0x00F000F0;
    /** The picture's cells, 4 in a row of it: her poses, then as many white shapes of them, the light behind her and a plain white one. */
    static final int STILL = 0, BREATH = 1, WAVE = 2, WAVE_SHUT = 4, POSES = 6, GLOW = 12, WHITE = 13;
    /** Rows (and px) of a cell. */
    static final int CELL = 32;
    private static final float PX = 1 / 16F;
    /** Ticks: until she is all there; how long she waves; from one wave to the next. */
    private static final int BUILD = 12, WAVING = 48, AGAIN = 320;
    private static final int DASHES = 7;

    public GigiRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    public static class State extends EntityRenderState {
        /** How much of her there is, 0 to 1. */
        float shown = 1.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GigiEntity gigi, State state, float partialTicks) {
        super.extractRenderState(gigi, state, partialTicks);
        state.shown = Math.min(gigi.shown(partialTicks), Mth.clamp(state.ageInTicks / BUILD, 0.0F, 1.0F));
    }

    /** Which picture of her is due. */
    static int pose(float age) {
        float wave = (age - BUILD) % AGAIN;
        if (wave < 0 || wave >= WAVING) return age % 64 < 40 ? STILL : BREATH;
        return (wave > 14 && wave < 34 ? WAVE_SHUT : WAVE) + (int) (wave / 6) % 2;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.shown <= 0) return;
        double dx = camera.pos.x - state.x, dz = camera.pos.z - state.z;
        float age = state.ageInTicks, rows = state.shown * CELL;
        poseStack.pushPose();
        poseStack.rotate(dx * dx + dz * dz > 0.04 ? Axis.YP.rotation((float) Mth.atan2(dx, dz)) : Axis.YP.rotationDegrees(180.0F - camera.yRot));
        collector.order(0).submitCustomGeometry(poseStack, GlowRenderTypes.added(PICTURE),
                (pose, vc) -> part(vc, pose, GLOW, 0, CELL, 0, 0, -1.6F, 1, 1, 1, state.shown));
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(PICTURE), (pose, vc) -> {
            dashes(vc, pose, age, state.shown);
            figure(vc, pose, pose(age), rows, age);
        });
        poseStack.popPose();
    }

    /** The white shape four times, each a third of a px off and all a little behind her, then her rows from her feet up. */
    private static void figure(VertexConsumer vc, PoseStack.Pose at, int pose, float rows, float age) {
        for (int k = 0; k < 4; k++) {
            float off = k % 2 == 0 ? 0.33F : -0.33F;
            part(vc, at, POSES + pose, 0, rows, k < 2 ? off : 0, k < 2 ? 0 : off, -0.4F + 0.08F * k, 0.94F, 1.0F, 0.93F, 0.88F);
        }
        int whole = (int) rows;
        for (int row = 0; row < whole; row++) {
            float light = 1.0F - 0.17F * line(row + age * 0.04F);
            part(vc, at, pose, row, row + 1, 0, 0, 0, light, light, light, 0.9F);
        }
        if (rows < CELL && whole > 0) part(vc, at, POSES + pose, whole - 1, whole, 0, 0, 0.08F, 0.94F, 1.0F, 0.93F, 0.9F);   // where she is being drawn
    }

    /** 1 in the middle of a dark line, 0 from one row off: one line every three rows. */
    static float line(float at) {
        float off = Mth.positiveModulo(at, 3.0F);
        return Math.max(0.0F, 1.0F - Math.min(off, 3.0F - off));
    }

    /** Short strokes that rise beside her, each in its own time and place. */
    private static void dashes(VertexConsumer vc, PoseStack.Pose at, float age, float shown) {
        for (int k = 0; k < DASHES; k++) {
            float time = age / (46 + 7 * (k % 3)) + k * 0.37F;
            float up = time - Mth.floor(time), side = 5.0F + ((k * 5 + Mth.floor(time) * 3) % 7) * 0.8F;
            float x = k % 2 == 0 ? side : -side, y = 2 + 23 * up, alpha = 0.8F * shown * Math.min(1.0F, 5 * Math.min(up, 1 - up));
            if (alpha > 0.1F) quad(vc, at, x, y, x + 0.6F, y + 2 + k % 3, -1.0F, cellU(WHITE) + 0.05F, cellV(WHITE) + 0.05F, cellU(WHITE) + 0.06F, cellV(WHITE) + 0.06F, 0.55F, 1.0F, 0.82F, alpha);
        }
    }

    /** The rows of a cell from one to another, counted from its foot, moved so many px. */
    private static void part(VertexConsumer vc, PoseStack.Pose at, int cell, float from, float to, float dx, float dy, float z, float r, float g, float b, float a) {
        float u = cellU(cell), v = cellV(cell) + 0.25F;
        quad(vc, at, dx - CELL / 2F, from + dy, dx + CELL / 2F, to + dy, z, u, v - from / (4 * CELL), u + 0.25F, v - to / (4 * CELL), r, g, b, a);
    }

    static float cellU(int cell) {
        return cell % 4 * 0.25F;
    }

    static float cellV(int cell) {
        return cell / 4 * 0.25F;
    }

    /** An upright quad that looks at the viewer; places in px, u0 and v0 at its lower left corner. */
    private static void quad(VertexConsumer vc, PoseStack.Pose at, float x0, float y0, float x1, float y1, float z,
                             float u0, float v0, float u1, float v1, float r, float g, float b, float a) {
        vertex(vc, at, x0, y0, z, u0, v0, r, g, b, a);
        vertex(vc, at, x1, y0, z, u1, v0, r, g, b, a);
        vertex(vc, at, x1, y1, z, u1, v1, r, g, b, a);
        vertex(vc, at, x0, y1, z, u0, v1, r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose at, float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        vc.addVertex(at, x * PX, y * PX, z * PX).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(at, 0, 1, 0);
    }
}
