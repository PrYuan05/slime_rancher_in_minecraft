package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.slime.SlimeSpecies;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The colours of radiant slimes. SR2 draws one in the same pose and with the same shading as its normal slime and gives each part another
 * colour: its two icons of a species, laid over each other, are the table below. A body has a texture ({@code <species>_slime_radiant.png})
 * and a {@link SlimeBodyMesh.Style} of its own; its parts carry their colour in their vertices (ears, tails, wings, stones, flames) and are
 * turned on their way to the buffer. A normal slime never comes here. Render thread only.
 */
final class RadiantColors {
    /** The species that have their radiant colours in the mod; the others still look like their normal ones. One more: its texture, its Style and its name here. */
    static final Set<SlimeSpecies> DONE = Collections.unmodifiableSet(EnumSet.of(SlimeSpecies.PINK, SlimeSpecies.COTTON, SlimeSpecies.TABBY));

    /** Three numbers for each colour: normal, radiant, and how much of the icon has it (in tenths of a percent). First the body's own, then its parts'. */
    private static final Map<SlimeSpecies, int[]> BODY = new EnumMap<>(SlimeSpecies.class), PARTS = new EnumMap<>(SlimeSpecies.class);

    private static void put(SlimeSpecies s, int[] body, int[] parts) {
        BODY.put(s, body);
        PARTS.put(s, parts);
    }

    static {
        put(SlimeSpecies.ANGLER, new int[]{0x319EE9, 0x448BC0, 520}, new int[]{0x1E4FA7, 0x105565, 207, 0x65B1E7, 0x89B0D1, 15, 0xFFFBE2, 0xFFFBE2, 40, 0xFFDE4A, 0xFFDE4A, 40, 0xFFD95A, 0xFFD95A, 40, 0xFFA82C, 0xFFA82C, 40, 0xFFF8D6, 0xFFF8D6, 40});
        put(SlimeSpecies.BATTY, new int[]{0x6537A5, 0x89354F, 544}, new int[]{0x522B86, 0x6E283C, 117, 0x42226E, 0x522031, 47, 0xF9554A, 0xF9518F, 24});
        put(SlimeSpecies.BOOM, new int[]{0xEC2E31, 0xCB4134, 453}, new int[]{0xC01A36, 0xA22020, 207, 0xFFDD54, 0xF4A234, 60, 0xF7780D, 0xEC5605, 8});
        put(SlimeSpecies.COTTON, new int[]{0xECC473, 0xF9AFD0, 404}, new int[]{0xFFDB94, 0xFFCAE1, 265});
        put(SlimeSpecies.CRYSTAL, new int[]{0x5247C2, 0xB559AD, 530}, new int[]{});
        put(SlimeSpecies.DERVISH, new int[]{0x7E4A89, 0x2E92DE, 349}, new int[]{0x817CA1, 0x8CC5E9, 173, 0x91599F, 0x3FAEE7, 146, 0x9C98B8, 0xBDDBF1, 60, 0x683F73, 0x2375C8, 9});
        put(SlimeSpecies.FIRE, new int[]{0xEC2E31, 0xEF3CBD, 373}, new int[]{0xF7780D, 0xFF94F1, 294, 0xC01A36, 0xD61AA2, 74, 0xFFDD54, 0xFFC2F9, 57});
        put(SlimeSpecies.FLUTTER, new int[]{0xE95239, 0xEF4394, 474}, new int[]{0xF75142, 0xEF3EE4, 114, 0x2E2B3F, 0x421070, 53, 0x3C2C63, 0x4F197B, 31});
        put(SlimeSpecies.HONEY, new int[]{0xC86C21, 0xDE5E10, 624}, new int[]{0x945939, 0xFFEF49, 88, 0xF1A823, 0xF9A810, 77, 0x6D3D21, 0xFFB121, 22});
        put(SlimeSpecies.HUNTER, new int[]{0x84594F, 0x4F3470, 262}, new int[]{0x3C395A, 0x262475, 174, 0x2E3144, 0x211E5A, 137, 0x6B443E, 0x3F2A5A, 130});
        put(SlimeSpecies.HYPER, new int[]{0xFFA223, 0x1D9CE1, 403}, new int[]{0xFFE52B, 0x83DDFC, 212, 0xFFA82B, 0x02C1F1, 116, 0xFF8437, 0x02B7EE, 22, 0xFE8E29, 0x0DD0F4, 15});
        put(SlimeSpecies.PHOSPHOR, new int[]{0x787CE1, 0xD6BEE4, 409}, new int[]{0xF1D399, 0xF9EBCB, 109, 0xA79FE1, 0xE6C8DC, 119, 0xDEDFF4, 0xE6C8DC, 82});
        put(SlimeSpecies.PINK, new int[]{0xF45D8C, 0xF777EF, 688}, new int[]{});
        put(SlimeSpecies.PUDDLE, new int[]{0x129ACE, 0xA7B1FC, 379}, new int[]{0x0580BD, 0x89A0F7, 255, 0x31D8F4, 0xC0C9FC, 146});
        put(SlimeSpecies.RINGTAIL, new int[]{0x734C37, 0x754B78, 395}, new int[]{0x5A3A29, 0x523458, 177, 0x4A3123, 0x422847, 140, 0xBD8F6B, 0xC8A0C6, 120});
        put(SlimeSpecies.ROCK, new int[]{0x4F70C3, 0xE38E39, 297}, new int[]{0x556170, 0xA73508, 312, 0x627289, 0xB84D20, 82, 0x7889A2, 0xD0703C, 71});
        put(SlimeSpecies.SABER, new int[]{0xC89A68, 0xB89FAA, 511}, new int[]{0x996C41, 0x836979, 202, 0xE1B791, 0xD3C0C8, 70, 0x2A0A0C, 0x2A0A0C, 40, 0x6E0812, 0x6E0812, 40, 0xE8788C, 0xE8788C, 40});
        put(SlimeSpecies.SLOOMBER, new int[]{0xF4A3FC, 0xC676AD, 258}, new int[]{0xDEAFFF, 0xA566B0, 298, 0xB29FFF, 0xAD69A4, 93, 0xF1CCFF, 0xC381D3, 93, 0x76B3FF, 0x865991, 42, 0xD6B6FF, 0xD681BD, 22, 0xAFB3FF, 0xC06CBA, 17});
        put(SlimeSpecies.TABBY, new int[]{0x979E9F, 0xFC9B7B, 597}, new int[]{0x6E7579, 0xE67847, 131, 0x787F80, 0xEC8157, 35, 0x868D91, 0xF48E6A, 27});
        put(SlimeSpecies.TANGLE, new int[]{0x26D083, 0x1ECB8E, 595}, new int[]{0xFFC531, 0xF4554F, 138, 0xFFE55A, 0xF77760, 65, 0x15A863, 0x10AA68, 16, 0x26D083, 0x1ECB8E, 60, 0xE8A062, 0xF2836F, 60, 0xB8693A, 0xB5483C, 60, 0x358752, 0x358752, 40, 0x4E9A4A, 0x4E9A4A, 40, 0xB5D44E, 0xB5D44E, 40, 0xDDF07A, 0xDDF07A, 40, 0xE8455A, 0xE8455A, 40, 0xF08A2C, 0xF08A2C, 40, 0xF2EAD6, 0xF2EAD6, 40});
        put(SlimeSpecies.TWIN, new int[]{0xEF4355, 0xD3CCC5, 370}, new int[]{0x398CFC, 0x5A656E, 177, 0x02AAF7, 0x39515A, 136, 0xFF5B5A, 0xDED7D0, 111});
        put(SlimeSpecies.YOLKY, new int[]{0xECC434, 0x52DD10, 424}, new int[]{0xFFF3CB, 0xD8F8BA, 378, 0xF4DB81, 0xA2EF63, 22});
    }

    private static final Map<Integer, RadiantColors> MADE = new HashMap<>();
    /** Flickering lights have a new colour every frame: so many are kept, then it starts afresh. */
    private static final int ROOM = 1 << 14;
    private static final double HUE = 0.33, MOST = 1.6;

    /** For each colour of the table: light, green-red and blue-yellow (OKLab) of the normal and of the radiant one. */
    private final float[][] from, to;
    private final float[] weight;
    /** Colours that SR2 leaves as they are. */
    private final boolean[] stays;
    private final Int2IntOpenHashMap known = new Int2IntOpenHashMap();

    /**
     * The colours of this slime's parts; null where nothing changes. In a largo they are painted in the first one's body colour, so that is in
     * its table too, and what belongs to a species without radiant colours stays as it is.
     */
    static RadiantColors of(SlimeSpecies first, SlimeSpecies second) {
        SlimeSpecies other = second == first ? null : second;
        if (!DONE.contains(first) && (other == null || !DONE.contains(other))) return null;
        return MADE.computeIfAbsent(first.ordinal() << 8 | (other == null ? 0 : other.ordinal() + 1), k -> new RadiantColors(other == null ? parts(first)
                : Stream.of(body(first), parts(first), parts(other)).flatMapToInt(IntStream::of).toArray()));
    }

    /** The table of a species' body, by which its Style is coloured. */
    static RadiantColors ofBody(SlimeSpecies s) { return new RadiantColors(body(s)); }

    static int[] body(SlimeSpecies s) { return rows(BODY, s); }

    static int[] parts(SlimeSpecies s) { return rows(PARTS, s); }

    private static int[] rows(Map<SlimeSpecies, int[]> table, SlimeSpecies s) {
        int[] rows = table.getOrDefault(s, new int[0]).clone();
        if (!DONE.contains(s)) for (int i = 0; i < rows.length; i += 3) rows[i + 1] = rows[i];
        return rows;
    }

    RadiantColors(int[] table) {
        int n = table.length / 3;
        from = new float[n][];
        to = new float[n][];
        weight = new float[n];
        stays = new boolean[n];
        for (int i = 0; i < n; i++) {
            from[i] = lab(table[i * 3]);
            to[i] = lab(table[i * 3 + 1]);
            weight[i] = (float) Math.sqrt(Math.sqrt(table[i * 3 + 2] / 10.0));
            stays[i] = table[i * 3] == table[i * 3 + 1];
        }
    }

    boolean isEmpty() { return weight.length == 0; }

    /** This colour as the radiant slime has it. Its alpha stays. */
    int turn(int argb) {
        if (weight.length == 0) return argb;
        int rgb = argb & 0xFFFFFF, hit = known.getOrDefault(rgb, -1);
        if (hit < 0) {
            if (known.size() >= ROOM) known.clear();
            known.put(rgb, hit = work(rgb));
        }
        return argb & 0xFF000000 | hit;
    }

    float[] turn(float[] rgb) {
        int c = turn(Math.round(rgb[0] * 255) << 16 | Math.round(rgb[1] * 255) << 8 | Math.round(rgb[2] * 255));
        return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    /**
     * Each colour goes where the nearest ones of the table go. By how much it is lighter or darker than that one, it stays so; if it is paler
     * or stronger, in the same measure; its hue keeps a third of what it is off, so that white stays white and a shade stays a shade.
     */
    private int work(int rgb) {
        float[] x = lab(rgb);
        double sum = 0, l = 0, a = 0, b = 0;
        for (int i = 0; i < weight.length; i++) {
            float[] f = from[i], t = to[i];
            double dl = (x[0] - f[0]) * 0.6, da = x[1] - f[1], db = x[2] - f[2], d2 = dl * dl + da * da + db * db;
            double w = weight[i] / (d2 * d2 * d2 + 1e-9), had = Math.hypot(f[1], f[2]), has = Math.hypot(x[1], x[2]);
            sum += w;
            if (stays[i]) {
                l += w * x[0];
                a += w * x[1];
                b += w * x[2];
                continue;
            }
            // of a grey the difference is added; a colour is turned and scaled
            double k = Math.clamp((had - 0.025) / 0.035, 0, 1), ga = t[1] + da * HUE, gb = t[2] + db * HUE;
            double off = Math.atan2(x[2] * f[1] - x[1] * f[2], x[1] * f[1] + x[2] * f[2]);
            double turn = HUE * Math.clamp(off, -0.9, 0.9), m = Math.min(has / (had + 1e-12), MOST), c = Math.cos(turn) * m, s = Math.sin(turn) * m;
            l += w * (t[0] + x[0] - f[0]);
            a += w * (ga * (1 - k) + (t[1] * c - t[2] * s) * k);
            b += w * (gb * (1 - k) + (t[1] * s + t[2] * c) * k);
        }
        return rgb(l / sum, a / sum, b / sum);
    }

    private static double linear(int c) {
        double v = c / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static int shown(double v) {
        v = Math.clamp(v, 0, 1);
        return (int) Math.rint(Math.clamp((v <= 0.0031308 ? v * 12.92 : 1.055 * Math.pow(v, 1 / 2.4) - 0.055) * 255, 0, 255));
    }

    static float[] lab(int rgb) {
        double r = linear(rgb >> 16 & 255), g = linear(rgb >> 8 & 255), b = linear(rgb & 255);
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b), m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b),
                s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        return new float[]{(float) (0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s), (float) (1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s),
                (float) (0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s)};
    }

    private static int rgb(double l, double a, double b) {
        double x = l + 0.3963377774 * a + 0.2158037573 * b, y = l - 0.1055613458 * a - 0.0638541728 * b, z = l - 0.0894841775 * a - 1.2914855480 * b;
        x *= x * x;
        y *= y * y;
        z *= z * z;
        return shown(4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z) << 16 | shown(-1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z) << 8
                | shown(-0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z);
    }

    /** A vertex's colour. White shows a painted texture as it is: the radiant slime has that repainted instead. */
    private int vertex(int argb) { return (argb & 0xFFFFFF) == 0xFFFFFF ? argb : turn(argb); }

    /** Passes vertices on with their colours turned. */
    VertexConsumer tint(VertexConsumer to) { return isEmpty() ? to : new Tint(to, this); }

    private record Tint(VertexConsumer d, RadiantColors c) implements VertexConsumer {
        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            d.addVertex(x, y, z, c.vertex(color), u, v, overlay, light, nx, ny, nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            d.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) { return setColor(a << 24 | r << 16 | g << 8 | b); }

        @Override
        public VertexConsumer setColor(int argb) {
            d.setColor(c.vertex(argb));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            d.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            d.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            d.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            d.setUv3(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            d.setNormal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float w) {
            d.setLineWidth(w);
            return this;
        }
    }
}
