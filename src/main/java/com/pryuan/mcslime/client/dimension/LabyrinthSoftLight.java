package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import java.util.EnumMap;
import java.util.Map;

/**
 * The Grey Labyrinth's soft light, after SR2's look: a screen pass over the finished frame that leans the shadows
 * toward each zone's cool tint (blue-violet in the Sky), warms the lit faces a little, lifts the contrast a touch and
 * gives the brightest things (the cloud sea, lanterns, glow blocks) a faint bloom, with a light vignette.
 *
 * <p>Each zone has a {@link Profile}; they are blended across zone borders with the same 48-block weights as the zone
 * fog colours ({@link LabyrinthZone#fogRgbAt}). The blended values are packed into four RGBA pixels that the
 * {@code mcslime:labyrinth_soft_light} post effect reads ({@link #encode}). Pure Java, so the profiles are unit-tested.
 */
public final class LabyrinthSoftLight {

    /**
     * One zone's grading.
     *
     * @param shadowTint      colour the shadows lean toward (only its hue is used; luminance is kept)
     * @param shadowAmount    0..1, how far
     * @param highlightTint   colour lit, non-blue faces lean toward
     * @param highlightAmount 0..1
     * @param contrast        0..1, blend toward a gentle S-curve
     * @param saturation      0..2, 1 = unchanged
     * @param bloom           0..1, strength of the soft glow around the brightest pixels
     * @param bloomThreshold  0..1, luminance where the glow starts
     * @param vignette        0..1, darkening toward the corners
     */
    public record Profile(int shadowTint, float shadowAmount, int highlightTint, float highlightAmount,
                          float contrast, float saturation, float bloom, float bloomThreshold, float vignette) {}

    static final Map<LabyrinthZone, Profile> PROFILES = new EnumMap<>(LabyrinthZone.class);

    static {
        // L6 Impossible Sky: blue-violet shade under the arches, warm cream on the sunlit brick, a glow on the cloud sea
        PROFILES.put(LabyrinthZone.SKY, new Profile(0x5C66D0, 0.32F, 0xFFDDB0, 0.16F, 0.12F, 1.06F, 0.28F, 0.78F, 0.16F));
        // Prisma Core: deep violet shade, cool white glow from the prisms
        PROFILES.put(LabyrinthZone.CORE, new Profile(0x5A3CC0, 0.30F, 0xD8E8FF, 0.12F, 0.14F, 1.08F, 0.40F, 0.66F, 0.22F));
        // lava: wine-purple shade, orange on the lit faces, the lava glows
        PROFILES.put(LabyrinthZone.LAVA, new Profile(0x8A3E78, 0.28F, 0xFFB070, 0.16F, 0.12F, 1.06F, 0.36F, 0.70F, 0.18F));
        // waterworks: deep blue shade, aqua highlights
        PROFILES.put(LabyrinthZone.WATER, new Profile(0x3448B8, 0.30F, 0xB8F4F0, 0.12F, 0.12F, 1.06F, 0.32F, 0.70F, 0.20F));
        // dream: violet shade, pink-cream light
        PROFILES.put(LabyrinthZone.DREAM, new Profile(0x7A52C8, 0.28F, 0xFFD8E8, 0.16F, 0.10F, 1.06F, 0.32F, 0.76F, 0.16F));
        // terrarium: teal-blue shade, warm green-gold light
        PROFILES.put(LabyrinthZone.TERRARIUM, new Profile(0x3C78B0, 0.26F, 0xFFF0B0, 0.14F, 0.10F, 1.05F, 0.26F, 0.78F, 0.16F));
    }

    /** Number of RGBA pixels {@link #encode} writes (the post effect's parameter texture is this wide, 1 high). */
    public static final int PIXELS = 4;

    private LabyrinthSoftLight() {}

    public static Profile profile(LabyrinthZone zone) {
        return PROFILES.get(zone);
    }

    /**
     * Each zone's share of the blend at (x, z): the weights of {@link LabyrinthZone#fogRgbAt} ({@code (1 - d/48)^3},
     * normalised), all Sky over the open clouds beyond every zone. Indexed by {@link LabyrinthZone#ordinal()}.
     */
    public static float[] zoneWeights(double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        LabyrinthZone[] zones = LabyrinthZone.values();
        float[] w = new float[zones.length];
        double total = 0;
        for (LabyrinthZone zn : zones) {
            double d = Math.max(0, 1 - zn.distance(bx, bz) / 48.0);
            if (d <= 0) continue;
            d = d * d * d;
            w[zn.ordinal()] = (float) d;
            total += d;
        }
        if (total <= 0) {
            w[LabyrinthZone.SKY.ordinal()] = 1.0F;
            return w;
        }
        for (int i = 0; i < w.length; i++) w[i] = (float) (w[i] / total);
        return w;
    }

    /** The profiles blended by {@link #zoneWeights} at (x, z). */
    public static Profile blendAt(double x, double z) {
        float[] w = zoneWeights(x, z);
        float[] sh = new float[3], hi = new float[3];
        float shA = 0, hiA = 0, con = 0, sat = 0, bl = 0, thr = 0, vig = 0;
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            float k = w[zn.ordinal()];
            if (k <= 0) continue;
            Profile p = PROFILES.get(zn);
            addRgb(sh, p.shadowTint(), k);
            addRgb(hi, p.highlightTint(), k);
            shA += p.shadowAmount() * k;
            hiA += p.highlightAmount() * k;
            con += p.contrast() * k;
            sat += p.saturation() * k;
            bl += p.bloom() * k;
            thr += p.bloomThreshold() * k;
            vig += p.vignette() * k;
        }
        return new Profile(toRgb(sh), shA, toRgb(hi), hiA, con, sat, bl, thr, vig);
    }

    /**
     * The four ARGB pixels the post effect reads: 0 = shadow tint and amount, 1 = highlight tint and amount,
     * 2 = contrast, saturation / 2, bloom, bloom threshold, 3 = vignette, master amount.
     */
    public static int[] encode(Profile p, float amount) {
        return new int[]{
                argb(p.shadowAmount(), p.shadowTint()),
                argb(p.highlightAmount(), p.highlightTint()),
                argb(p.bloomThreshold(), byteOf(p.contrast()), byteOf(p.saturation() / 2.0F), byteOf(p.bloom())),
                argb(1.0F, byteOf(p.vignette()), byteOf(amount), 0)
        };
    }

    // ---- the grading itself, mirrored from shaders/post/labyrinth_grade.fsh, for the unit tests

    static final float[] LUMA = {0.2126F, 0.7152F, 0.0722F};

    /** The grade (without bloom and vignette) of one colour, as the shader does it. */
    static float[] grade(float[] src, Profile p) {
        float[] c = src.clone();
        float l = dot(c, LUMA);
        // shadows lean toward the tint's hue (its chroma: tint minus its own luminance), luminance kept; pure black barely moves
        float sw = (1.0F - smoothstep(0.1F, 0.75F, l)) * smoothstep(0.0F, 0.12F, l);
        float[] st = chroma(rgb(p.shadowTint()));
        // lit faces warm up, but not the blue things (sky, cloud sea): they keep their own colour
        float blue = clamp((c[2] - c[0]) * 4.0F, 0.0F, 1.0F);
        float hw = smoothstep(0.45F, 0.95F, l) * (1.0F - blue);
        float[] ht = chroma(rgb(p.highlightTint()));
        for (int i = 0; i < 3; i++) c[i] = clamp(c[i] + st[i] * p.shadowAmount() * sw + ht[i] * p.highlightAmount() * hw, 0.0F, 1.0F);
        for (int i = 0; i < 3; i++) c[i] = c[i] + (c[i] * c[i] * (3.0F - 2.0F * c[i]) - c[i]) * p.contrast();
        float l2 = dot(c, LUMA);
        for (int i = 0; i < 3; i++) c[i] = clamp(l2 + (c[i] - l2) * p.saturation(), 0.0F, 1.0F);
        return c;
    }

    static float[] rgb(int hex) {
        return new float[]{((hex >> 16) & 255) / 255F, ((hex >> 8) & 255) / 255F, (hex & 255) / 255F};
    }

    private static float[] chroma(float[] c) {
        float l = dot(c, LUMA);
        return new float[]{c[0] - l, c[1] - l, c[2] - l};
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float smoothstep(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static void addRgb(float[] acc, int hex, float k) {
        acc[0] += ((hex >> 16) & 255) * k;
        acc[1] += ((hex >> 8) & 255) * k;
        acc[2] += (hex & 255) * k;
    }

    private static int toRgb(float[] c) {
        return (Math.round(c[0]) & 255) << 16 | (Math.round(c[1]) & 255) << 8 | (Math.round(c[2]) & 255);
    }

    static int byteOf(float v) {
        return Math.round(clamp(v, 0.0F, 1.0F) * 255.0F);
    }

    private static int argb(float alpha, int rgb) {
        return byteOf(alpha) << 24 | (rgb & 0xFFFFFF);
    }

    private static int argb(float alpha, int r, int g, int b) {
        return byteOf(alpha) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }
}
