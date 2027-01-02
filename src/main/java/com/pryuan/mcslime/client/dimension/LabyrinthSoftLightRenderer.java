package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Turns on the {@code mcslime:labyrinth_soft_light} post effect ({@link LabyrinthSoftLight}) while the camera is in
 * the Grey Labyrinth, and feeds it the zone-blended grading through a 4 x 1 parameter texture.
 *
 * <p>Runs on {@link RenderFrameEvent.Pre}: after vanilla has gathered the frame's post effects and before it renders,
 * so the effect is added to exactly the frames that show the labyrinth. Off with the env var
 * {@code MCSLIME_SOFT_LIGHT=0} (used for before/after captures in one build).
 *
 * <p>It also sets tonight's amount ({@link LabyrinthNight}, from the Rainbow Island clock) for the fog, the sky and the
 * clouds, and turns the blocks' unlit ambient light toward a dim indigo at night (the lightmap is drawn after this
 * event), so walls darken while lamp light stays warm. {@code MCSLIME_LAB_NIGHT=0} keeps the labyrinth in daylight.
 */
public final class LabyrinthSoftLightRenderer {
    public static final Identifier EFFECT = McSlimeMod.id("labyrinth_soft_light");
    /** Where the effect's {@code Grade} texture input resolves ({@code textures/effect/<location>.png}). */
    private static final Identifier PARAMS = McSlimeMod.id("textures/effect/labyrinth_soft_light.png");
    private static final boolean DISABLED = "0".equals(System.getenv("MCSLIME_SOFT_LIGHT"));
    private static final boolean NO_NIGHT = "0".equals(System.getenv("MCSLIME_LAB_NIGHT"));

    private static DynamicTexture params;
    private static int[] uploaded;
    /** The god rays' {@code Rays} texture input ({@link LabyrinthGodRays#encode}). */
    private static final Identifier RAYS = McSlimeMod.id("textures/effect/labyrinth_god_rays.png");
    private static DynamicTexture rays;
    private static int[] raysUploaded;
    private static int raysLog;

    private LabyrinthSoftLightRenderer() {}

    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !LabyrinthDimension.isLabyrinth(mc.level)) {
            LabyrinthNight.setCurrent(0.0F);
            return;
        }
        float night = NO_NIGHT ? 0.0F : LabyrinthNight.nightFactor(mc.level.getOverworldClockTime());
        LabyrinthNight.setCurrent(night);
        GameRenderState state = mc.gameRenderer.gameRenderState();
        if (!state.shouldRenderLevel) return;
        if (night > 0.0F && state.lightmapRenderState.needsUpdate) {
            Vector3fc a = state.lightmapRenderState.ambientColor;
            float[] c = LabyrinthNight.ambient(new float[]{a.x(), a.y(), a.z()}, night);
            state.lightmapRenderState.ambientColor = new Vector3f(c[0], c[1], c[2]);
        }
        if (DISABLED || !state.levelRenderState.playerRenderState.hasPlayer) return;

        Vec3 cam = state.levelRenderState.cameraRenderState.pos;
        int[] px = LabyrinthSoftLight.encode(LabyrinthSoftLight.blendAt(cam.x, cam.y, cam.z, night), 1.0F);
        if (params == null) {
            // registered before the effect is first requested, so the post chain binds this texture, not a missing file
            params = new DynamicTexture(() -> "mcslime labyrinth soft light parameters", LabyrinthSoftLight.PIXELS, 1, true);
            mc.getTextureManager().register(PARAMS, params);
            uploaded = null;
        }
        if (!Arrays.equals(px, uploaded)) {
            for (int i = 0; i < px.length; i++) params.getPixels().setPixel(i, 0, px[i]);
            params.upload();
            uploaded = px;
        }
        // the god rays' passes in the same effect (LabyrinthGodRays): the sun's place on the screen, tint, amount
        var camState = state.levelRenderState.cameraRenderState;
        float[] sun = LabyrinthGodRays.sunScreen(camState.projectionMatrix, camState.viewRotationMatrix);
        float rayAmount = LabyrinthGodRays.amount(LabyrinthSkyLighting.skyShare(cam.x, cam.y, cam.z), night, sun);
        if (LabyrinthGodRays.DEBUG != null && (++raysLog % 200) == 1)
            McSlimeMod.LOGGER.info("[god rays] sun uv {} {} front {} skyShare {} night {} amount {}", sun[0], sun[1], sun[2],
                    LabyrinthSkyLighting.skyShare(cam.x, cam.y, cam.z), night, rayAmount);
        int[] rp = LabyrinthGodRays.encode(sun, rayAmount, LabyrinthGodRays.tint(night));
        if (rays == null) {
            rays = new DynamicTexture(() -> "mcslime labyrinth god rays parameters", LabyrinthGodRays.PIXELS, 1, true);
            mc.getTextureManager().register(RAYS, rays);
            raysUploaded = null;
        }
        if (!Arrays.equals(rp, raysUploaded)) {
            for (int i = 0; i < rp.length; i++) rays.getPixels().setPixel(i, 0, rp[i]);
            rays.upload();
            raysUploaded = rp;
        }
        if (!state.requestedPostEffects.contains(EFFECT)) state.requestedPostEffects.add(EFFECT);
    }
}
