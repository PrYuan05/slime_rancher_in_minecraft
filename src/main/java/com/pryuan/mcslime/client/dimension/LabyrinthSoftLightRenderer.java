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

/**
 * Turns on the {@code mcslime:labyrinth_soft_light} post effect ({@link LabyrinthSoftLight}) while the camera is in
 * the Grey Labyrinth, and feeds it the zone-blended grading through a 4 x 1 parameter texture.
 *
 * <p>Runs on {@link RenderFrameEvent.Pre}: after vanilla has gathered the frame's post effects and before it renders,
 * so the effect is added to exactly the frames that show the labyrinth. Off with the env var
 * {@code MCSLIME_SOFT_LIGHT=0} (used for before/after captures in one build).
 */
public final class LabyrinthSoftLightRenderer {
    public static final Identifier EFFECT = McSlimeMod.id("labyrinth_soft_light");
    /** Where the effect's {@code Grade} texture input resolves ({@code textures/effect/<location>.png}). */
    private static final Identifier PARAMS = McSlimeMod.id("textures/effect/labyrinth_soft_light.png");
    private static final boolean DISABLED = "0".equals(System.getenv("MCSLIME_SOFT_LIGHT"));

    private static DynamicTexture params;
    private static int[] uploaded;

    private LabyrinthSoftLightRenderer() {}

    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        if (DISABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !LabyrinthDimension.isLabyrinth(mc.level)) return;
        GameRenderState state = mc.gameRenderer.gameRenderState();
        if (!state.shouldRenderLevel || !state.levelRenderState.playerRenderState.hasPlayer) return;

        Vec3 cam = state.levelRenderState.cameraRenderState.pos;
        int[] px = LabyrinthSoftLight.encode(LabyrinthSoftLight.blendAt(cam.x, cam.z), 1.0F);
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
        if (!state.requestedPostEffects.contains(EFFECT)) state.requestedPostEffects.add(EFFECT);
    }
}
