package com.pryuan.mcslime.client.fx;

import com.mojang.blaze3d.platform.NativeImage;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * SR2 的傳送過渡（通關影片 RPOdy1XP2WI 14:46～14:48，docs/collab/reference_sr2_switch/sr2_walkthrough_RF_to_ember_teleport_1443-1449.jpg）：
 * 一圈彩虹光環從畫面中央往外撐開 → 白光湧上、幾道彩虹光帶在白光裡打轉約 1 秒 → 淡出。
 * 純 client 的全螢幕效果，顏色依目的地區域：Rainbow Fields 青綠、Ember 橘粉、Starlight 藍紫粉、Powderfall 白藍、
 * Grey Labyrinth 紫。傳送門流程呼叫 {@link #play(Identifier, Runnable)}，畫面最白的時候（{@link #PEAK}）執行傳送。
 */
public final class TeleportTransition {
    /** Seconds: the ring opens, the white and the swirl peak, everything has faded. */
    public static final float RING_END = 0.45F, PEAK = 0.95F, END = 1.75F;

    public enum Zone {
        RAINBOW_FIELDS(0x7EF0D0, 0x3FD0B0, 0xB4F59A, 0xFFF3A8, 0x8FD8FF),
        EMBER_VALLEY(0xFFB04A, 0xFF7A5C, 0xFF8FC0, 0xFFD27A, 0xFF5F8A),
        STARLIGHT_STRAND(0x8FB0FF, 0xB28CFF, 0xFF9AD8, 0x7FE0FF, 0xD6A8FF),
        POWDERFALL_BLUFFS(0xE6F4FF, 0xA8DCFF, 0xCFE8FF, 0xFFFFFF, 0x8FC8F0),
        GREY_LABYRINTH(0x9A6CFF, 0xC49CFF, 0x7A4CE0, 0xE0C8FF, 0xFF9AD8);

        final int[] palette;

        Zone(int... palette) {
            this.palette = palette;
        }

        /** The zone a destination names: a biome, dimension or zone id containing its name; Rainbow Fields otherwise. */
        public static Zone of(Identifier dest) {
            String p = dest == null ? "" : dest.getPath();
            if (p.contains("ember")) return EMBER_VALLEY;
            if (p.contains("starlight")) return STARLIGHT_STRAND;
            if (p.contains("powderfall")) return POWDERFALL_BLUFFS;
            if (p.contains("labyrinth")) return GREY_LABYRINTH;
            return RAINBOW_FIELDS;
        }
    }

    private static final Identifier RING = McSlimeMod.id("dynamic/teleport/ring");
    private static final Identifier ARM = McSlimeMod.id("dynamic/teleport/arm");
    private static final Identifier GLOW = McSlimeMod.id("dynamic/teleport/glow");
    private static final int TEX = 256;

    private static boolean texturesMade;
    private static long startedAt = -1;
    private static Zone zone = Zone.RAINBOW_FIELDS;
    private static Runnable atPeak;
    /** For captures: when non-negative, the effect is drawn at this many seconds instead of by the clock. */
    private static float frozenAt = -1;

    private TeleportTransition() {}

    /** Plays the transition toward a destination zone (a biome, dimension or zone id). */
    public static void play(Identifier destZone) {
        play(destZone, null);
    }

    /** Plays the transition; {@code onPeak} runs on the render thread when the screen is at its whitest. */
    public static void play(Identifier destZone, Runnable onPeak) {
        zone = Zone.of(destZone);
        atPeak = onPeak;
        frozenAt = -1;
        startedAt = Util.getMillis();
    }

    public static boolean active() {
        return startedAt >= 0;
    }

    /** Dev captures: hold the effect of a zone at a given time. Negative clears it. */
    public static void freeze(Zone z, float seconds) {
        zone = z;
        atPeak = null;
        frozenAt = seconds;
        startedAt = seconds < 0 ? -1 : Util.getMillis();
    }

    public static void render(GuiGraphicsExtractor gui, DeltaTracker delta) {
        if (startedAt < 0) return;
        float t = frozenAt >= 0 ? frozenAt : (Util.getMillis() - startedAt) / 1000.0F;
        if (atPeak != null && t >= PEAK) {
            Runnable r = atPeak;
            atPeak = null;
            r.run();
        }
        if (t >= END) {
            if (frozenAt < 0) startedAt = -1;
            return;
        }
        ensureTextures();
        int w = gui.guiWidth(), h = gui.guiHeight();
        float cx = w / 2.0F, cy = h / 2.0F;
        float diag = (float) Math.hypot(w, h);
        int[] pal = zone.palette;

        // everything fades out together at the end
        float out = 1.0F - smooth(clamp01((t - 1.30F) / (END - 1.30F)));

        // 1. the rainbow ring: concentric bands in the zone's colours, opening out past the screen's edges
        float open = smooth(clamp01(t / RING_END));
        float ringA = Math.min(1.0F, t / 0.12F) * (1.0F - smooth(clamp01((t - 0.75F) / 0.5F))) * out;
        if (ringA > 0.01F) {
            float base = diag * (0.22F + 0.62F * open);
            for (int i = 0; i < pal.length; i++) {
                float s = base * (1.0F + 0.062F * i);
                quad(gui, RING, cx, cy, s, 0.0F, pal[i], 0.95F * ringA);
            }
        }

        // 2. the white light swelling from the centre
        float glowA = smooth(clamp01((t - 0.10F) / 0.55F)) * out;
        if (glowA > 0.01F) quad(gui, GLOW, cx, cy, diag * (0.5F + 1.1F * smooth(clamp01(t / 0.8F))), 0.0F, 0xFFFFFF, glowA);
        float washA = 0.86F * smooth(clamp01((t - 0.30F) / 0.50F)) * out;
        if (washA > 0.01F) gui.fill(0, 0, w, h, argb(0xFFFFFF, washA));

        // 3. the rainbow swirl: one spiral arm per colour, turning faster and faster inside the white
        float swirlA = smooth(clamp01((t - 0.35F) / 0.35F)) * out;
        if (swirlA > 0.01F) {
            float spin = 1.2F * t + 3.4F * t * t;   // radians
            float s = diag * (0.9F + 0.7F * smooth(clamp01((t - 0.35F) / 1.0F)));
            for (int i = 0; i < pal.length; i++) {
                float a = spin + i * (float) (2 * Math.PI / pal.length);
                quad(gui, ARM, cx, cy, s, a, pal[i], 0.80F * swirlA);
            }
            // the bright heart of the swirl
            quad(gui, GLOW, cx, cy, diag * 0.55F, 0.0F, 0xFFFFFF, 0.9F * swirlA);
        }
    }

    private static void quad(GuiGraphicsExtractor gui, Identifier tex, float cx, float cy, float size, float angle, int rgb, float alpha) {
        int s = Math.max(2, Math.round(size));
        gui.pose().pushMatrix();
        gui.pose().translate(cx, cy);
        if (angle != 0.0F) gui.pose().rotate(angle);
        gui.blit(RenderPipelines.GUI_TEXTURED, tex, -s / 2, -s / 2, 0.0F, 0.0F, s, s, TEX, TEX, TEX, TEX, argb(rgb, alpha));
        gui.pose().popMatrix();
    }

    private static int argb(int rgb, float alpha) {
        return (Mth.clamp((int) (alpha * 255), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static float clamp01(float v) {
        return Mth.clamp(v, 0.0F, 1.0F);
    }

    private static float smooth(float v) {
        return v * v * (3 - 2 * v);
    }

    // ------------------------------------------------------------------ textures (white, shaped by alpha; tinted when drawn)

    private static void ensureTextures() {
        if (texturesMade) return;
        texturesMade = true;
        var tm = Minecraft.getInstance().getTextureManager();
        tm.register(RING, new DynamicTexture(RING::toString, paint(TeleportTransition::ringAlpha)));
        tm.register(ARM, new DynamicTexture(ARM::toString, paint(TeleportTransition::armAlpha)));
        tm.register(GLOW, new DynamicTexture(GLOW::toString, paint(TeleportTransition::glowAlpha)));
    }

    private interface Shape {
        float alpha(float r, float theta);
    }

    private static NativeImage paint(Shape shape) {
        NativeImage img = new NativeImage(TEX, TEX, false);
        for (int y = 0; y < TEX; y++) for (int x = 0; x < TEX; x++) {
            float dx = (x + 0.5F) / TEX * 2 - 1, dy = (y + 0.5F) / TEX * 2 - 1;
            float r = (float) Math.hypot(dx, dy);
            float a = r >= 1 ? 0 : clamp01(shape.alpha(r, (float) Math.atan2(dy, dx)));
            img.setPixel(x, y, ((int) (a * 255) << 24) | 0xFFFFFF);
        }
        return img;
    }

    /** A soft band near the rim (one colour of the rainbow ring). */
    static float ringAlpha(float r, float theta) {
        float d = Math.abs(r - 0.90F) / 0.028F;
        return (float) Math.exp(-d * d);
    }

    /** One arm of a logarithmic spiral: brightest midway out, fading into the centre and the rim. */
    static float armAlpha(float r, float theta) {
        if (r < 0.02F) return 0;
        double phase = theta - 2.1 * Math.log(r);          // constant along the arm
        double d = Math.IEEEremainder(phase, 2 * Math.PI);  // angular distance from the arm's centre line
        float width = 0.12F + 0.16F * r;                   // a thin streak, widening a little outward
        float across = (float) Math.exp(-(d * d) / (width * width));
        float along = smooth(clamp01((r - 0.10F) / 0.30F)) * (1.0F - smooth(clamp01((r - 0.70F) / 0.30F)));
        return across * along;
    }

    /** A radial glow. */
    static float glowAlpha(float r, float theta) {
        float v = 1.0F - r;
        return v * v;
    }
}
