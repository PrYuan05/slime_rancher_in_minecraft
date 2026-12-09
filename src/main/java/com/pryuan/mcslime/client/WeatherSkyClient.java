package com.pryuan.mcslime.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Draws the synced SR2 weather on the client with vanilla's own weather renderer: the client level's rain and thunder
 * levels are eased toward what the zone's pattern and intensity call for, so rain falls (snow over cold Powderfall
 * Bluffs, nothing over dry Ember Valley), the sky and fog grey over and lightning flashes the sky. Server-side vanilla
 * weather is left alone: while the world itself is raining this steps aside. Pollen and aurora tint the fog instead.
 */
public final class WeatherSkyClient {
    /** Rain / thunder ease over ~10 s, like SR2's weather building in. */
    private static final float EASE = 1.0F / 200.0F;
    private static final float[] RAIN = {0.0F, 0.35F, 0.65F, 1.0F};
    private static final float[] STORM_RAIN = {0.0F, 0.7F, 0.85F, 1.0F};
    private static final float[] STORM_THUNDER = {0.0F, 0.35F, 0.65F, 1.0F};
    private static final float[] SLIMEFALL_RAIN = {0.0F, 0.3F, 0.45F, 0.6F};
    private static final float[] SNOW = {0.0F, 0.45F, 0.75F, 1.0F};

    private static float rain = 0.0F;
    private static float thunder = 0.0F;
    private static float tint = 0.0F;
    private static int tintColor = 0;
    private static boolean owning = false;
    /** What we wrote last tick, and the world's own (server vanilla) rain / thunder seen through it. */
    private static float wroteRain = -1.0F, wroteThunder = -1.0F;
    private static float worldRain = 0.0F, worldThunder = 0.0F;

    private WeatherSkyClient() {}

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) {
            rain = thunder = tint = 0.0F;
            owning = false;
            wroteRain = wroteThunder = -1.0F;
            worldRain = worldThunder = 0.0F;
            return;
        }
        String id = McSlimeHudOverlay.weatherId();
        int lvl = Math.clamp(McSlimeHudOverlay.weatherIntensity(), 0, 3);
        float rainTarget = switch (id) {
            case "rain" -> RAIN[lvl];
            case "storm" -> STORM_RAIN[lvl];
            case "slimefall" -> SLIMEFALL_RAIN[lvl];
            case "snow" -> SNOW[lvl];
            default -> 0.0F;
        };
        float thunderTarget = "storm".equals(id) ? STORM_THUNDER[lvl] : 0.0F;
        float tintTarget = switch (id) {
            case "pollen" -> 0.10F + 0.07F * lvl;
            case "aurora" -> 0.18F;
            default -> 0.0F;
        };
        if ("pollen".equals(id)) tintColor = 0xF2D27A;
        else if ("aurora".equals(id)) tintColor = 0x7FE0D0;

        if (!mc.isPaused()) {
            rain += Math.clamp(rainTarget - rain, -EASE, EASE);
            thunder += Math.clamp(thunderTarget - thunder, -EASE, EASE);
            tint += Math.clamp(tintTarget - tint, -EASE, EASE);
        }

        // the server's vanilla weather arrives as packets that overwrite the level: anything we didn't write is the world's
        float seenRain = mc.level.getRainLevel(1.0F);
        float seenThunder = mc.level.getThunderLevel(1.0F) / Math.max(0.001F, seenRain);
        if (wroteRain < 0.0F || Math.abs(seenRain - wroteRain) > 1.0E-4F) worldRain = seenRain;
        if (wroteThunder < 0.0F || Math.abs(seenThunder - wroteThunder) > 1.0E-3F) worldThunder = seenRain > 0.001F ? seenThunder : 0.0F;
        if (rain <= 0.0F && thunder <= 0.0F && !owning) {
            wroteRain = wroteThunder = -1.0F;
            return;
        }
        float outRain = Math.max(worldRain, rain);
        float outThunder = Math.max(worldThunder, outRain > 0.0F ? Math.min(1.0F, thunder / outRain) : 0.0F);   // vanilla multiplies thunder by rain
        mc.level.setRainLevel(outRain);
        mc.level.setThunderLevel(outThunder);
        wroteRain = outRain;
        wroteThunder = outThunder;
        owning = (rain > 0.0F || thunder > 0.0F) && rain > worldRain;
    }

    /** True while the rain falling on screen is ours, so vanilla's rain patter can make way for the SR2 beds. */
    public static boolean ownsRain() {
        return owning && rain > 0.0F;
    }

    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (tint <= 0.001F) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        float r = ((tintColor >> 16) & 0xFF) / 255.0F, g = ((tintColor >> 8) & 0xFF) / 255.0F, b = (tintColor & 0xFF) / 255.0F;
        event.setRed(event.getRed() + (r - event.getRed()) * tint);
        event.setGreen(event.getGreen() + (g - event.getGreen()) * tint);
        event.setBlue(event.getBlue() + (b - event.getBlue()) * tint);
    }

    /** Thick pollen and heavy snow close the view in a little. */
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.ATMOSPHERIC) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        String id = McSlimeHudOverlay.weatherId();
        float closeIn = 0.0F;
        if ("pollen".equals(id)) closeIn = tint * 1.4F;
        else if ("snow".equals(id)) closeIn = rain * 0.35F;
        else if ("storm".equals(id)) closeIn = thunder * 0.2F;
        if (closeIn <= 0.001F) return;
        event.scaleFarPlaneDistance(1.0F - Math.min(0.45F, closeIn));
        event.scaleNearPlaneDistance(1.0F - Math.min(0.6F, closeIn * 1.3F));
    }

    public static String debugState() {
        return String.format("sky rain=%.2f thunder=%.2f tint=%.2f owning=%s", rain, thunder, tint, owning);
    }
}
