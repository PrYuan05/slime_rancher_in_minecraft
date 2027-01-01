package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Client-side 3-layer Grey Labyrinth atmosphere state machine:
 * Layer 1 (Base Labyrinth fog), Layer 2 (+65% pastel Prisma Disruption rainbow cycle),
 * Layer 3 (+0..92% pure white cloud-sea fog between Y=50 and Y=28).
 */
public final class LabyrinthAtmosphereState {
    public static final float[] BASE_FOG_RGB = {0.68F, 0.71F, 0.77F};
    public static final float[] CLOUD_WHITE_RGB = {0.91F, 0.94F, 0.98F};

    public static final float[][] DISRUPTION_PALETTE = {
            {0.28F, 0.86F, 0.94F}, // #47DBF0
            {0.96F, 0.48F, 0.78F}, // #F57AC7
            {0.99F, 0.82F, 0.36F}, // #FCD15C
            {0.69F, 0.49F, 0.98F}  // #B07DFA
    };

    private static volatile boolean disruptionActive = false;
    private static volatile Identifier activeZoneId = ProgressionSavedData.NO_ZONE;
    private static volatile int remainingTicks = 0;

    private static float rawBlend = 0.0F;
    private static long animTicks = 0L;

    private LabyrinthAtmosphereState() {}

    public static void applySync(boolean active, Identifier zoneId, int ticks) {
        disruptionActive = active;
        activeZoneId = zoneId == null ? ProgressionSavedData.NO_ZONE : zoneId;
        remainingTicks = Math.max(0, ticks);
    }

    public static void reset() {
        disruptionActive = false;
        activeZoneId = ProgressionSavedData.NO_ZONE;
        remainingTicks = 0;
        rawBlend = 0.0F;
    }

    public static void clientTick() {
        animTicks++;
        float step = 1.0F / 60.0F;
        if (disruptionActive) {
            rawBlend = Math.min(1.0F, rawBlend + step);
        } else {
            rawBlend = Math.max(0.0F, rawBlend - step);
        }
    }

    public static boolean isDisruptionActive() { return disruptionActive; }
    public static Identifier getActiveZoneId() { return activeZoneId; }
    public static int getRemainingTicks() { return remainingTicks; }
    public static long getAnimTicks() { return animTicks; }

    /** Smoothstepped 0..1 transition weight over 60 ticks (3 seconds). */
    public static float smoothBlend() {
        float t = Mth.clamp(rawBlend, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** Samples the 4-color pastel Prisma rainbow cycle at phase {@code phase01} in [0..1). */
    public static float[] sampleDisruptionRainbow(float phase01) {
        float wrapped = phase01 - (float) Math.floor(phase01);
        float scaled = wrapped * DISRUPTION_PALETTE.length;
        int i0 = ((int) Math.floor(scaled)) % DISRUPTION_PALETTE.length;
        int i1 = (i0 + 1) % DISRUPTION_PALETTE.length;
        float frac = scaled - (float) Math.floor(scaled);
        float[] c0 = DISRUPTION_PALETTE[i0];
        float[] c1 = DISRUPTION_PALETTE[i1];
        return new float[]{
                Mth.lerp(frac, c0[0], c1[0]),
                Mth.lerp(frac, c0[1], c1[1]),
                Mth.lerp(frac, c0[2], c1[2])
        };
    }

    /**
     * The zone's own fog / sky colour at the camera column (spec 2 colour table: pale lilac-grey sky, dark wine lava,
     * indigo waterworks, pink-violet dream, mint-grey terrarium, a cycling rainbow over the Prisma Core), blended
     * across zone borders by {@link com.pryuan.mcslime.world.labyrinth.LabyrinthZones#fogRgbAt}.
     */
    public static float[] zoneFogRgb(double camX, double camY, double camZ, float phase01) {
        return com.pryuan.mcslime.world.labyrinth.LabyrinthZones.fogRgbAt(camX, camY, camZ, phase01);
    }

    /** Cloud-sea altitude cover weight: 0 above Y=50, rising smoothly to 0.92 at Y<=28. */
    public static float cloudCoverWeight(double camY) {
        if (camY >= 50.0D) return 0.0F;
        float t = (float) Mth.clamp((50.0D - camY) / 22.0D, 0.0D, 1.0D);
        return t * t * (3.0F - 2.0F * t) * 0.92F;
    }

    /**
     * As {@link #cloudCoverWeight(double)}, with the band's top lowered toward the cloud tops by the Impossible Sky's
     * share ({@link LabyrinthSkyLighting#diveTopY}); a share of 0 is exactly the plain weight.
     */
    public static float cloudCoverWeight(double camY, float skyShare) {
        if (skyShare <= 0.0F) return cloudCoverWeight(camY);
        double top = LabyrinthSkyLighting.diveTopY(skyShare);
        if (camY >= top) return 0.0F;
        float t = (float) Mth.clamp((top - camY) / (top - 28.0D), 0.0D, 1.0D);
        return t * t * (3.0F - 2.0F * t) * 0.92F;
    }

    /**
     * Exact 3-layer fog color composition:
     * Biome/Base fog -> +65% Prisma Disruption rainbow -> +0..92% pure white cloud fog.
     */
    public static float[] computeFogRgb(float baseR, float baseG, float baseB, double camY, float blendWeight, float phase01) {
        return computeFogRgb(baseR, baseG, baseB, camY, blendWeight, phase01, 0.0F);
    }

    /** As {@link #computeFogRgb(float, float, float, double, float, float)}, the cloud dive by {@link #cloudCoverWeight(double, float)}. */
    public static float[] computeFogRgb(float baseR, float baseG, float baseB, double camY, float blendWeight, float phase01, float skyShare) {
        float r = baseR;
        float g = baseG;
        float b = baseB;

        float disW = Mth.clamp(blendWeight, 0.0F, 1.0F) * 0.65F;
        if (disW > 0.001F) {
            float[] rainbow = sampleDisruptionRainbow(phase01);
            r = Mth.lerp(disW, r, rainbow[0]);
            g = Mth.lerp(disW, g, rainbow[1]);
            b = Mth.lerp(disW, b, rainbow[2]);
        }

        float cloudW = cloudCoverWeight(camY, skyShare);
        if (cloudW > 0.001F) {
            r = Mth.lerp(cloudW, r, CLOUD_WHITE_RGB[0]);
            g = Mth.lerp(cloudW, g, CLOUD_WHITE_RGB[1]);
            b = Mth.lerp(cloudW, b, CLOUD_WHITE_RGB[2]);
        }
        return new float[]{r, g, b};
    }

    /**
     * Computes fog {@code [near, far]} planes for render distance {@code renderDist} and {@code camY}.
     * Normal: 0.25 / 0.95; Disruption: 0.12 / 0.72; Cloud dive (Y<=50 -> Y=28): smoothly compresses to 2.0 / 22.0.
     */
    public static float[] computeFogDistances(float renderDist, double camY, float blendWeight) {
        return computeFogDistances(renderDist, camY, blendWeight, 0.0F);
    }

    /**
     * As {@link #computeFogDistances(float, double, float)}, with the Impossible Sky's closer haze
     * ({@link LabyrinthSkyLighting#blendDistances}) weighted in by {@code skyShare} before the cloud dive; a share of 0
     * gives exactly the planes above.
     */
    public static float[] computeFogDistances(float renderDist, double camY, float blendWeight, float skyShare) {
        float w = Mth.clamp(blendWeight, 0.0F, 1.0F);
        float near = renderDist * Mth.lerp(w, 0.25F, 0.12F);
        float far = renderDist * Mth.lerp(w, 0.95F, 0.72F);
        if (skyShare > 0.0F) {
            float[] sky = LabyrinthSkyLighting.blendDistances(near, far, skyShare);
            near = sky[0];
            far = sky[1];
        }
        double top = LabyrinthSkyLighting.diveTopY(skyShare);
        if (camY < top) {
            float t = (float) Mth.clamp((top - camY) / (top - 28.0D), 0.0D, 1.0D);
            float s = t * t * (3.0F - 2.0F * t);
            near = Mth.lerp(s, near, 2.0F);
            far = Mth.lerp(s, far, 22.0F);
        }
        return new float[]{near, far};
    }

    /** From here on the fog is full in the Waterworks, the Lava Depths and the Terrarium. */
    static final float OTHER_ZONES = 190.0F;

    /**
     * The far fog plane, drawn in so that one does not see the other zones' buildings from the Waterworks, the Lava Depths or the Terrarium
     * (user, 2026-12-30). The Sky has its own haze; the Dream Land and the Core keep theirs, for their far hills and the great sphere.
     *
     * @param weights how much of each zone there is at the eye, by its ordinal
     */
    static float hideOtherZones(float far, float[] weights) {
        float share = weights[LabyrinthZone.WATER.ordinal()] + weights[LabyrinthZone.LAVA.ordinal()] + weights[LabyrinthZone.TERRARIUM.ordinal()];
        return Mth.lerp(Mth.clamp(share, 0.0F, 1.0F), far, Math.min(far, OTHER_ZONES));
    }
}
