package com.pryuan.mcslime.client.overworld;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.dimension.LabyrinthGodRays;
import com.pryuan.mcslime.client.dimension.LabyrinthSoftLight;
import com.pryuan.mcslime.client.dimension.LabyrinthSoftLight.Profile;
import com.pryuan.mcslime.world.archipelago.SeaFog;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Turns on the {@code mcslime:overworld_light} post effect in the overworld only: the biome's soft light
 * ({@link OverworldSoftLight}) and the god rays ({@link OverworldGodRays}), fed through two small parameter textures.
 *
 * <p>Runs on {@link RenderFrameEvent.Pre}, like the labyrinth's renderer: after vanilla has gathered the frame's post
 * effects, so this one is simply added to the list (vanilla's own effects, such as a spectator's creeper view, still
 * run; each writes the main target in turn). The labyrinth, the Nether and the End never get it.
 *
 * <p>The grading eases across biome lines over about two seconds. Under water, in lava or powder snow, or inside the
 * slime sea, the whole effect is off; the rays are also off at night, in rain and behind the sea-fog barrier.
 * {@code MCSLIME_OW_LIGHT=0} turns the whole effect off (before/after captures, other sessions' comparison shots);
 * {@code MCSLIME_OW_GOD_RAYS=0} only the rays.
 */
public final class OverworldLightRenderer {
    public static final Identifier EFFECT = McSlimeMod.id("overworld_light");
    /** The effect's {@code Grade} and {@code Rays} texture inputs ({@code textures/effect/<location>.png}). */
    private static final Identifier PARAMS = McSlimeMod.id("textures/effect/overworld_soft_light.png");
    private static final Identifier RAYS = McSlimeMod.id("textures/effect/overworld_god_rays.png");
    public static final boolean DISABLED = "0".equals(System.getenv("MCSLIME_OW_LIGHT"));
    /** The grading's ease across biome lines and in and out of the sun's phases (seconds). */
    private static final float EASE_SECONDS = 0.7F;

    private static DynamicTexture params, rays;
    private static int[] uploaded, raysUploaded;
    private static Profile current;
    private static long lastNanos;
    private static int log;

    private OverworldLightRenderer() {}

    private static int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
    private static boolean lastOffshore;

    /** {@link SeaFog#farOffshore}, cached per block column (it runs every frame). */
    private static boolean offshore(int x, int z) {
        if (x != lastX || z != lastZ) {
            lastX = x;
            lastZ = z;
            lastOffshore = SeaFog.farOffshore(x, z);
        }
        return lastOffshore;
    }

    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (DISABLED || mc.level == null || mc.level.dimension() != Level.OVERWORLD) {
            current = null;
            return;
        }
        GameRenderState state = mc.gameRenderer.gameRenderState();
        if (!state.shouldRenderLevel || !state.levelRenderState.playerRenderState.hasPlayer) return;
        var camState = state.levelRenderState.cameraRenderState;
        Vec3 cam = camState.pos;
        BlockPos at = BlockPos.containing(cam.x, cam.y, cam.z);
        // in a fluid (vanilla's water / lava / powder snow view, or the slime sea, which has its own tint): leave it be
        if (camState.fogType != FogType.NONE || !mc.level.getFluidState(at).isEmpty()) {
            current = null;
            return;
        }

        float sunAngle = state.levelRenderState.skyRenderState.sunAngle;
        float[] dir = OverworldGodRays.sunDir(sunAngle);
        float rain = mc.level.getRainLevel(1.0F);
        String biome = mc.level.getBiome(at).unwrapKey().map(k -> k.identifier().toString()).orElse("");
        Profile target = OverworldSoftLight.at(biome, dir[1], rain);
        long now = System.nanoTime();
        float dt = current == null ? 0.0F : Math.min(0.25F, (now - lastNanos) / 1.0e9F);
        lastNanos = now;
        current = current == null ? target : OverworldSoftLight.mix(current, target, OverworldSoftLight.ease(dt, EASE_SECONDS));

        int[] px = LabyrinthSoftLight.encode(current, 1.0F);
        if (params == null) {
            // registered before the effect is first requested, so the post chain binds this texture, not a missing file
            params = new DynamicTexture(() -> "mcslime overworld soft light parameters", LabyrinthSoftLight.PIXELS, 1, true);
            mc.getTextureManager().register(PARAMS, params);
            uploaded = null;
        }
        if (!Arrays.equals(px, uploaded)) {
            for (int i = 0; i < px.length; i++) params.getPixels().setPixel(i, 0, px[i]);
            params.upload();
            uploaded = px;
        }

        float[] sun = OverworldGodRays.sunScreen(camState.projectionMatrix, camState.viewRotationMatrix, dir);
        boolean fogged = SeaFog.clientEnabled && offshore(at.getX(), at.getZ());
        float amount = OverworldGodRays.amount(dir[1], rain, fogged, sun);
        if (LabyrinthGodRays.DEBUG != null && (++log % 200) == 1)
            McSlimeMod.LOGGER.info("[overworld light] biome {} sunAngle {} sunY {} uv {} {} front {} rain {} rays {}", biome,
                    sunAngle, dir[1], sun[0], sun[1], sun[2], rain, amount);
        int[] rp = OverworldGodRays.encode(sun, amount, OverworldGodRays.tint(dir[1]));
        if (rays == null) {
            rays = new DynamicTexture(() -> "mcslime overworld god rays parameters", OverworldGodRays.PIXELS, 1, true);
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
