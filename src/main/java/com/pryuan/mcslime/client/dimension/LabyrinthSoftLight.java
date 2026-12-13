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
     * @param shadowDesaturate 0..1, how much of the shadows' own colour is taken out before the tint (the Lava Depths:
     *                        dark red rock reads cool grey-violet, whatever its block light, while the lava stays hot)
     */
    public record Profile(int shadowTint, float shadowAmount, int highlightTint, float highlightAmount,
                          float contrast, float saturation, float bloom, float bloomThreshold, float vignette,
                          float shadowDesaturate) {}

    static final Map<LabyrinthZone, Profile> PROFILES = new EnumMap<>(LabyrinthZone.class);

    // SR2's paint light: lit sides a touch warm (highlight amount <= 0.10), shadows a touch cool (shadow amount <= 0.15)
    static {
        // L6 Impossible Sky: warm peach light on the sunlit brick, cool grey-blue shade, a glow on the cloud sea
        PROFILES.put(LabyrinthZone.SKY, new Profile(0x6A80C8, 0.14F, 0xFFCCA4, 0.10F, 0.08F, 1.04F, 0.20F, 0.80F, 0.10F, 0.0F));
        // Prisma Core: bright and clear, pale teal shade, a faint prismatic softness that never blows out
        PROFILES.put(LabyrinthZone.CORE, new Profile(0x5E9AB0, 0.12F, 0xFFF8F0, 0.06F, 0.06F, 1.02F, 0.24F, 0.76F, 0.08F, 0.0F));
        // lava: SR2's warm bright orange-pink kept on the lit rock and the mid-tones, orange-gold on the lit faces; only the
        // true shadows (luma under ~0.35) lose a third of their red before the cool grey-violet tint, so rock and ruins read
        // cool on their shadow sides however brightly the lava lights them
        PROFILES.put(LabyrinthZone.LAVA, new Profile(0x6A5E9C, 0.15F, 0xFFC060, 0.10F, 0.08F, 1.00F, 0.26F, 0.74F, 0.12F, 0.35F));
        // waterworks: cool teal-grey shade, faint warm gold on the lit faces (the amber wall lamps)
        PROFILES.put(LabyrinthZone.WATER, new Profile(0x4E8494, 0.14F, 0xFFD68A, 0.08F, 0.08F, 1.02F, 0.24F, 0.74F, 0.12F, 0.0F));
        // dream: soft peach light by day, cool lavender-blue shade
        PROFILES.put(LabyrinthZone.DREAM, new Profile(0x7C7CC4, 0.12F, 0xFFC8A6, 0.10F, 0.08F, 1.04F, 0.22F, 0.78F, 0.10F, 0.0F));
        // terrarium: bright and clear, pale teal shade, the lightest warm touch
        PROFILES.put(LabyrinthZone.TERRARIUM, new Profile(0x5C9EA4, 0.12F, 0xFFF2D6, 0.06F, 0.06F, 1.02F, 0.20F, 0.80F, 0.08F, 0.0F));
    }

    /**
     * Every zone at midnight: indigo shade, the lamps' warm light on what they reach, more glow around the lamps and the
     * glowing grass, a slightly deeper vignette. Blended in by tonight's amount ({@link #blendAt(double, double, float)}).
     */
    static final Profile NIGHT = new Profile(0x3C44B0, 0.15F, 0xFFC07A, 0.10F, 0.08F, 1.02F, 0.30F, 0.70F, 0.16F, 0.0F);

    /**
     * How far each zone moves toward {@link #NIGHT} at midnight: the Lava Depths are lit by their own lava, so only half
     * (a full night grade there brightened and washed out the hall); every other zone all the way.
     */
    static float nightWeight(LabyrinthZone zone) {
        return zone == LabyrinthZone.LAVA ? 0.5F : 1.0F;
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

    /** The day profiles blended by {@link #zoneWeights} at (x, z), then moved toward {@link #NIGHT} by {@code night}. */
    public static Profile blendAt(double x, double z, float night) {
        float n = Math.min(1.0F, Math.max(0.0F, night));
        if (n <= 0.0F) return blendAt(x, z);
        float[] w = zoneWeights(x, z);
        float k = 0;
        for (LabyrinthZone zn : LabyrinthZone.values()) k += w[zn.ordinal()] * nightWeight(zn);
        return lerp(blendAt(x, z), NIGHT, n * k);
    }

    /**
     * {@code a} moved toward {@code b} by {@code t}, every value and both tints, except that {@code a}'s shadow
     * desaturation is kept: night never takes the Lava Depths' cool shade away.
     */
    public static Profile lerp(Profile a, Profile b, float t) {
        if (t <= 0.0F) return a;
        return new Profile(lerpRgb(a.shadowTint(), b.shadowTint(), t), a.shadowAmount() + (b.shadowAmount() - a.shadowAmount()) * t,
                lerpRgb(a.highlightTint(), b.highlightTint(), t), a.highlightAmount() + (b.highlightAmount() - a.highlightAmount()) * t,
                a.contrast() + (b.contrast() - a.contrast()) * t, a.saturation() + (b.saturation() - a.saturation()) * t,
                a.bloom() + (b.bloom() - a.bloom()) * t, a.bloomThreshold() + (b.bloomThreshold() - a.bloomThreshold()) * t,
                a.vignette() + (b.vignette() - a.vignette()) * t, a.shadowDesaturate());
    }

    private static int lerpRgb(int a, int b, float t) {
        float[] out = new float[3];
        addRgb(out, a, 1.0F - t);
        addRgb(out, b, t);
        return toRgb(out);
    }

    /** The day profiles blended by {@link #zoneWeights} at (x, z). */
    public static Profile blendAt(double x, double z) {
        float[] w = zoneWeights(x, z);
        float[] sh = new float[3], hi = new float[3];
        float shA = 0, hiA = 0, con = 0, sat = 0, bl = 0, thr = 0, vig = 0, des = 0;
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
            des += p.shadowDesaturate() * k;
        }
        return new Profile(toRgb(sh), shA, toRgb(hi), hiA, con, sat, bl, thr, vig, des);
    }

    /**
     * The four ARGB pixels the post effect reads: 0 = shadow tint and amount, 1 = highlight tint and amount,
     * 2 = contrast, saturation / 2, bloom, bloom threshold, 3 = vignette, master amount, shadow desaturation.
     */
    public static int[] encode(Profile p, float amount) {
        return new int[]{
                argb(p.shadowAmount(), p.shadowTint()),
                argb(p.highlightAmount(), p.highlightTint()),
                argb(p.bloomThreshold(), byteOf(p.contrast()), byteOf(p.saturation() / 2.0F), byteOf(p.bloom())),
                argb(1.0F, byteOf(p.vignette()), byteOf(amount), byteOf(p.shadowDesaturate()))
        };
    }

    // ---- the grading itself, mirrored from shaders/post/labyrinth_grade.fsh, for the unit tests

    static final float[] LUMA = {0.2126F, 0.7152F, 0.0722F};
    /** The shadow desaturation is full under this luma and gone by {@link #DESAT_TO}: true shadows only. */
    static final float DESAT_FROM = 0.22F, DESAT_TO = 0.38F;

    /** The grade (without bloom and vignette) of one colour, as the shader does it. */
    static float[] grade(float[] src, Profile p) {
        float[] c = src.clone();
        float l = dot(c, LUMA);
        // shadows lean toward the tint's hue (its chroma: tint minus its own luminance), luminance kept; pure black barely moves
        float sw = (1.0F - smoothstep(0.1F, 0.75F, l)) * smoothstep(0.0F, 0.12F, l);
        // first some of the true shadows' own colour out (the Lava Depths' red rock; mid-tones and lit rock untouched), then
        // the cool tint in
        float dw = (1.0F - smoothstep(DESAT_FROM, DESAT_TO, l)) * smoothstep(0.0F, 0.12F, l);
        for (int i = 0; i < 3; i++) c[i] = l + (c[i] - l) * (1.0F - p.shadowDesaturate() * dw);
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
