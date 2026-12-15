package com.pryuan.mcslime.client.overworld;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.overworld.OverworldSky.Night;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Puts {@link OverworldSky} on the overworld's frame: the night sky, the sunrise / sunset glow, the stars and the
 * clouds in the frame's sky state ({@link RenderFrameEvent.Pre}, after vanilla extracted them, before they are drawn),
 * and the night fog colour the horizon fades into ({@link ViewportEvent.ComputeFogColor}).
 *
 * <p>The fog handler runs before {@code WeatherSkyClient}'s (registered at a higher priority), so its pollen and
 * aurora tints still blend over these colours; the rain's greying is in the night targets themselves. Only in the
 * overworld and with the camera in the air. {@code MCSLIME_OW_SKY=0} turns it all off.
 */
public final class OverworldSkyRenderer {
    public static final boolean DISABLED = "0".equals(System.getenv("MCSLIME_OW_SKY"));
    private static final float EASE_SECONDS = 1.5F;

    private static Night current;
    private static long lastNanos;
    /** This frame's night amount and rain, for the fog colour event. */
    private static float night, rain, thunder;
    private static boolean active;
    /** Scheme B's post effect and its {@code Band} texture input ({@link OverworldSkyBand}). */
    public static final Identifier BAND = McSlimeMod.id("overworld_sky_band");
    private static final Identifier BAND_PARAMS = McSlimeMod.id("textures/effect/overworld_sky_band.png");
    private static DynamicTexture band;
    private static int[] bandUploaded;

    private OverworldSkyRenderer() {}

    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        active = false;
        if (DISABLED || mc.level == null || mc.level.dimension() != Level.OVERWORLD) {
            current = null;
            return;
        }
        GameRenderState state = mc.gameRenderer.gameRenderState();
        if (!state.shouldRenderLevel) return;
        var level = state.levelRenderState;
        Vec3 cam = level.cameraRenderState.pos;
        BlockPos at = BlockPos.containing(cam.x, cam.y, cam.z);
        String biome = mc.level.getBiome(at).unwrapKey().map(k -> k.identifier().toString()).orElse("");
        Night target = OverworldSky.night(biome);
        long now = System.nanoTime();
        float dt = current == null ? 0.0F : Math.min(0.25F, (now - lastNanos) / 1.0e9F);
        lastNanos = now;
        current = current == null ? target : OverworldSky.mix(current, target, OverworldSoftLight.ease(dt, EASE_SECONDS));

        SkyRenderState sky = level.skyRenderState;
        float sunY = OverworldGodRays.sunDir(sky.sunAngle)[1];
        night = OverworldSky.nightAmount(sunY);
        rain = mc.level.getRainLevel(1.0F);
        thunder = mc.level.getThunderLevel(1.0F);
        active = true;
        if (sky.skyColor != null && night > 0.0F) {
            float[] c = OverworldSky.toward(new float[]{sky.skyColor.x(), sky.skyColor.y(), sky.skyColor.z()},
                    OverworldSky.stormed(OverworldSky.rained(current.sky(), rain), thunder), night);
            sky.skyColor = new Vector3f(c[0], c[1], c[2]);
        }
        if (sky.sunriseAndSunsetColor != null && sky.sunriseAndSunsetColor.w() > 0.0F) {
            var g = sky.sunriseAndSunsetColor;
            float[] c = OverworldSky.glow(new float[]{g.x(), g.y(), g.z()}, rain);
            sky.sunriseAndSunsetColor = new Vector4f(c[0], c[1], c[2], g.w());
        }
        sky.starBrightness = OverworldSky.stars(sky.starBrightness);
        int cc = level.cloudColor;
        boolean playerClouds = ARGB.alpha(cc) > 0 && mc.options.cloudStatus().get() != net.minecraft.client.CloudStatus.OFF;
        if (OverworldSkyBand.ENABLED) {
            // scheme B: SR2's soft clouds (the band effect) in place of vanilla's blocks
            level.cloudColor = 0;
        } else if (night > 0.0F && ARGB.alpha(cc) > 0) {
            float[] c = OverworldSky.toward(new float[]{ARGB.red(cc) / 255.0F, ARGB.green(cc) / 255.0F, ARGB.blue(cc) / 255.0F},
                    OverworldSky.stormed(OverworldSky.rained(current.clouds(), rain), thunder), night);
            level.cloudColor = ARGB.color(ARGB.alpha(cc), Math.round(c[0] * 255), Math.round(c[1] * 255), Math.round(c[2] * 255));
        }
        if (OverworldSkyBand.ENABLED && level.cameraRenderState.fogType == FogType.NONE && mc.level.getFluidState(at).isEmpty())
            band(mc, state, sunY, OverworldGodRays.sunDir(sky.sunAngle), playerClouds);
    }

    /** Scheme B: the horizon band's parameters, and its effect first in the frame's list (the soft light grades it too). */
    private static void band(Minecraft mc, GameRenderState state, float sunY, float[] sunDir, boolean playerClouds) {
        var cam = state.levelRenderState.cameraRenderState;
        double ticks = state.levelRenderState.gameTime + state.levelRenderState.worldPartialTicks;
        int[] px = OverworldSkyBand.encode(OverworldSkyBand.basis(cam.projectionMatrix, cam.viewRotationMatrix),
                OverworldSkyBand.colours(sunY, rain, thunder), OverworldSkyBand.amount(rain), OverworldSkyBand.sunAzimuth(sunDir),
                OverworldSkyBand.offset(cam.pos.x, cam.pos.z, ticks), OverworldSkyBand.clouds(playerClouds), OverworldSkyBand.cover(rain));
        if (band == null) {
            band = new DynamicTexture(() -> "mcslime overworld sky band parameters", OverworldSkyBand.PIXELS, 1, true);
            mc.getTextureManager().register(BAND_PARAMS, band);
            bandUploaded = null;
        }
        if (!java.util.Arrays.equals(px, bandUploaded)) {
            for (int i = 0; i < px.length; i++) band.getPixels().setPixel(i, 0, px[i]);
            band.upload();
            bandUploaded = px;
        }
        if (!state.requestedPostEffects.contains(BAND)) state.requestedPostEffects.add(0, BAND);
    }

    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (!active || night <= 0.0F || current == null) return;
        if (event.getCamera().getFluidInCamera() != FogType.NONE) return;
        float[] c = OverworldSky.toward(new float[]{event.getRed(), event.getGreen(), event.getBlue()},
                OverworldSky.stormed(OverworldSky.rained(current.fog(), rain), thunder), night);
        event.setRed(c[0]);
        event.setGreen(c[1]);
        event.setBlue(c[2]);
    }

    static {
        if (DISABLED) McSlimeMod.LOGGER.info("[overworld sky] off (MCSLIME_OW_SKY=0)");
    }
}
