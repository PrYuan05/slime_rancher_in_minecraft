package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.Consumer;

/**
 * 四區的種樹規劃（使用者 2026-12-23：樹會互相卡到、種得很雜，要有規劃）。
 *
 * <p>地面分成一塊一塊約 {@link #PATCH} 格寬的地，每塊是下面其中一種，塊和塊之間留一條空地：
 * <ul>
 * <li>果園：整塊只有一種果樹；
 * <li>樹林：整塊只有一種樹，是哪一種由各區看 {@link Site#roll} 和地面決定；
 * <li>空地：沒有樹，一半的空地中間有一棵單獨的大樹。
 * </ul>
 * 塊的邊界是彎的，不是直線。樹排成交錯的一排一排，每棵稍微歪一點：果樹至少隔 {@link #FRUIT_SPACING} 格，樹林裡的樹至少隔
 * {@code spacing} 格（兩個樹冠寬），所以長得密也不會長在一起。果樹種不活的地面（雪地、火山）不分果園。野生果樹（世界生成的 feature）和地形的樹讀同一份規劃。
 * 哪塊種什麼用等分數列分配，每種水果走幾塊地就找得到，數量也不會因為運氣差很多。
 * 只看種子和座標，每個區塊算出來都一樣。
 */
public final class TreePlan {
    /** 每塊地平均多寬、相鄰兩棵果樹至少隔多遠（樹冠半徑最多 3.4）。 */
    static final int PATCH = 54, FRUIT_SPACING = 8;
    /** 果樹排的間隔和歪多少；{@code BEND} 是邊界彎多少，{@code SLACK} 補回彎曲把距離拉近的部分。 */
    private static final double ROW = 8.7, JITTER = 0.5, FRUIT_EDGE = 4.5, BEND = 6, SLACK = 1.35;

    /** 每區怎麼分：樹林、果園各佔幾成（其餘是空地）、果樹和各自的份數。 */
    public enum Style {
        RAINBOW(0, 0.67, "cuberry", 32, "pogofruit", 52, "phase_lemon", 16),
        EMBER(0.25, 0.65, "pomegranite", 20, "prickle_pear", 44, "cuberry", 21, "pogofruit", 15),
        STRAND(0.22, 0.7, "mint_mango", 45, "phase_lemon", 19, "cuberry", 24, "pogofruit", 12),
        POWDER(0.35, 0.57, "polaricherry", 24, "cuberry", 21, "pogofruit", 55);

        final double woods, orchards;
        final Object[] fruit;

        Style(double woods, double orchards, Object... fruit) {
            this.woods = woods;
            this.orchards = orchards;
            this.fruit = fruit;
        }

        /** 這區果園裡的果樹（名字不含 {@code _sapling}）。 */
        public List<String> fruits() {
            List<String> out = new ArrayList<>();
            for (int i = 0; i < fruit.length; i += 2) out.add((String) fruit[i]);
            return out;
        }

        private String pick(double roll) {
            double sum = 0;
            for (int i = 1; i < fruit.length; i += 2) sum += (Integer) fruit[i];
            double at = roll * sum;
            for (int i = 0; i < fruit.length; i += 2) if ((at -= (Integer) fruit[i + 1]) < 0) return (String) fruit[i];
            return (String) fruit[0];
        }
    }

    /** 一棵樹：位置、果樹的名字（樹林的樹是 null）、這塊地的數字（0 到 1，同一塊都一樣，用來選樹種）、這棵自己的亂數。 */
    public record Site(int x, int z, String fruit, double roll, long seed) {
        SplittableRandom random() {
            return new SplittableRandom(seed);
        }
    }

    /** (x, z) 的樹林裡，兩棵樹至少隔多遠。 */
    @FunctionalInterface
    interface Spacing {
        double at(int x, int z);
    }

    /** 果樹在 (x, z) 附近的地面種不種得活。 */
    @FunctionalInterface
    interface Fertile {
        boolean at(double x, double z);
    }

    private enum Use { WOOD, ORCHARD, CLEARING }

    private record Patch(double x, double z, Use use, double roll, double pick) {}

    private final long seed;
    private final Style style;
    private final Fertile fertile;
    private final java.util.Map<Long, Patch> patches = new java.util.HashMap<>();

    TreePlan(long seed, Style style) {
        this(seed, style, (x, z) -> true);
    }

    TreePlan(long seed, Style style, Fertile fertile) {
        this.fertile = fertile;
        this.seed = seed ^ 0x7E3EL * 0x9E3779B97F4A7C15L;
        this.style = style;
    }

    private static long mix(long seed, long salt, long a, long b) {
        long h = seed * 0x9E3779B97F4A7C15L ^ salt * 0xC2B2AE3D27D4EB4FL ^ a * 0x165667B19E3779F9L ^ b * 0x27D4EB2F165667C5L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return h ^ h >>> 31;
    }

    private Patch patch(int i, int j) {
        return patches.computeIfAbsent((long) i << 32 ^ j & 0xFFFFFFFFL, k -> {
            SplittableRandom r = new SplittableRandom(mix(seed, 1, i, j));
            double x = (i + 0.2 + 0.6 * r.nextDouble()) * PATCH, z = (j + 0.2 + 0.6 * r.nextDouble()) * PATCH;
            double use = i * 0.7548776662466927 + j * 0.5698402909980532 + (mix(seed, 5, 0, 0) >>> 40) / (double) (1 << 24);   // R2: evenly shared out
            use -= Math.floor(use);
            boolean orchard = use >= style.woods && use < style.woods + style.orchards;
            if (orchard && !fertile.at(x, z)) return new Patch(x, z, use - style.woods < style.orchards / 2 ? Use.WOOD : Use.CLEARING, r.nextDouble(), 1);
            return new Patch(x, z, use < style.woods ? Use.WOOD : orchard ? Use.ORCHARD : Use.CLEARING, r.nextDouble(),
                    orchard ? (use - style.woods) / style.orchards : r.nextDouble());
        });
    }

    /** 邊界彎曲：查 (x, z) 在哪塊地之前先推開一點。 */
    private double[] bend(double x, double z) {
        double a = (mix(seed, 6, 0, 0) >>> 40) * 1e-4, b = (mix(seed, 7, 0, 0) >>> 40) * 1e-4;
        return new double[]{x + BEND * 0.6 * Math.sin(z / 13 + a) + BEND * 0.4 * Math.sin((x + z) / 9 + b),
                z + BEND * 0.6 * Math.sin(x / 13 + b) + BEND * 0.4 * Math.sin((x - z) / 9 + a)};
    }

    /** (x, z) 在哪塊 {@code use}；不是這種地、或離種別種樹的地不到 {@code room} 格（樹冠會碰到隔壁）就是 null。 */
    private Patch inside(double x, double z, Use use, double room) {
        double[] at = bend(x, z);
        int ci = Math.floorDiv((int) Math.floor(at[0]), PATCH), cj = Math.floorDiv((int) Math.floor(at[1]), PATCH);
        Patch best = null;
        double d1 = Double.MAX_VALUE;
        for (int i = ci - 2; i <= ci + 2; i++) {
            for (int j = cj - 2; j <= cj + 2; j++) {
                Patch p = patch(i, j);
                double d = Math.hypot(p.x - at[0], p.z - at[1]);
                if (d < d1) {
                    d1 = d;
                    best = p;
                }
            }
        }
        if (best.use != use) return null;
        for (int i = ci - 2; i <= ci + 2; i++) {
            for (int j = cj - 2; j <= cj + 2; j++) {
                Patch p = patch(i, j);
                // orchard to orchard: the rows run on, so the trees keep their distance; a clearing's one tree stands in its middle
                if (p == best || p.use == Use.CLEARING || use == Use.ORCHARD && p.use == Use.ORCHARD) continue;
                double d = Math.hypot(p.x - at[0], p.z - at[1]), edge = (d * d - d1 * d1) / 2 / Math.hypot(p.x - best.x, p.z - best.z);
                if (edge < SLACK * room) return null;
            }
        }
        return best;
    }

    /** 交錯的一排一排：從 (x, z) 起算、轉 {@code turn}、同排每 {@code pitch} 格一棵，每棵歪最多 {@code jitter} 格。 */
    private final class Rows {
        final long salt;
        final double x, z, cos, sin, pitch, row, jitter, least;

        Rows(long salt, double x, double z, double pitch, double jitter, double least) {
            this.salt = mix(seed, 8, salt, 0);
            double turn = (this.salt >>> 40) / (double) (1 << 24) * Math.PI;
            this.x = x;
            this.z = z;
            this.cos = Math.cos(turn);
            this.sin = Math.sin(turn);
            this.pitch = pitch;
            this.row = pitch * Math.sqrt(0.75);
            this.jitter = jitter;
            this.least = least;
        }

        /** 第 j 排第 i 棵站哪一格。 */
        int[] spot(int i, int j) {
            long h = mix(salt, 10, i, j);
            double u = (i + (j & 1) * 0.5) * pitch + ((h >>> 8 & 0xFFFF) / 32768.0 - 1) * jitter, v = j * row + ((h >>> 24 & 0xFFFF) / 32768.0 - 1) * jitter;
            return new int[]{(int) Math.floor(x + u * cos - v * sin), (int) Math.floor(z + u * sin + v * cos)};
        }

        /** 歪了以後離旁邊那棵不到 {@code least}：編號前面的留下。 */
        boolean crowded(int i, int j, int[] c) {
            for (int b = -1; b <= 0; b++) {
                for (int a = -2; a <= (b == 0 ? -1 : 2); a++) {
                    if (apart(spot(i + a, j + b), c) < least) return true;
                }
            }
            return false;
        }

        /** 站在 [x0, x1] x [z0, z1] 裡的每一棵。 */
        void each(int x0, int z0, int x1, int z1, Row out) {
            double u0 = Double.MAX_VALUE, u1 = -u0, v0 = u0, v1 = u1;
            for (int k = 0; k < 4; k++) {   // the window's corners, in rows
                double dx = (k % 2 == 0 ? x0 - 2 : x1 + 3) - x, dz = (k / 2 == 0 ? z0 - 2 : z1 + 3) - z, u = dx * cos + dz * sin, v = dz * cos - dx * sin;
                u0 = Math.min(u0, u);
                u1 = Math.max(u1, u);
                v0 = Math.min(v0, v);
                v1 = Math.max(v1, v);
            }
            for (int j = (int) Math.floor(v0 / row) - 1; j <= Math.ceil(v1 / row) + 1; j++) {
                for (int i = (int) Math.floor(u0 / pitch) - 2; i <= Math.ceil(u1 / pitch) + 1; i++) {
                    int[] c = spot(i, j);
                    if (c[0] >= x0 && c[0] <= x1 && c[1] >= z0 && c[1] <= z1 && !crowded(i, j, c)) out.at(i, j, c);
                }
            }
        }
    }

    @FunctionalInterface
    private interface Row {
        void at(int i, int j, int[] c);
    }

    private static double apart(int[] a, int[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    /** 這個範圍裡的果樹。 */
    public void fruits(int x0, int z0, int x1, int z1, Consumer<Site> out) {
        new Rows(0, 0, 0, ROW, JITTER, FRUIT_SPACING).each(x0, z0, x1, z1, (i, j, c) -> {
            Patch p = inside(c[0] + 0.5, c[1] + 0.5, Use.ORCHARD, FRUIT_EDGE);
            if (p != null) out.accept(new Site(c[0], c[1], style.pick(p.pick), p.roll, mix(seed, 9, c[0], c[1])));
        });
    }

    /** 這個範圍裡樹林的樹，和空地中間單獨的那一棵。 */
    void woods(int x0, int z0, int x1, int z1, Spacing spacing, Consumer<Site> out) {
        if (style.woods == 0) return;
        for (int i = Math.floorDiv(x0, PATCH) - 2; i <= Math.floorDiv(x1, PATCH) + 2; i++) {
            for (int j = Math.floorDiv(z0, PATCH) - 2; j <= Math.floorDiv(z1, PATCH) + 2; j++) {
                Patch p = patch(i, j);
                int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
                if (p.use == Use.CLEARING && p.pick < 0.5 && x >= x0 && x <= x1 && z >= z0 && z <= z1) out.accept(new Site(x, z, null, p.roll, mix(seed, 9, x, z)));
                if (p.use == Use.WOOD) wood(p, mix(seed, 11, i, j), Math.max(x0, x - 2 * PATCH), Math.max(z0, z - 2 * PATCH), Math.min(x1, x + 2 * PATCH), Math.min(z1, z + 2 * PATCH), spacing, out);
            }
        }
    }

    private void wood(Patch p, long salt, int x0, int z0, int x1, int z1, Spacing spacing, Consumer<Site> out) {
        if (x0 > x1 || z0 > z1) return;
        double base = spacing.at((int) Math.floor(p.x), (int) Math.floor(p.z));
        Rows rows = new Rows(salt, p.x, p.z, base + 1.1, 0.9, base);
        rows.each(x0, z0, x1, z1, (i, j, c) -> {
            double own = spacing.at(c[0], c[1]);
            if (own > base) {   // a wider tree than the patch was laid out for: every other one of every other row
                if ((i & 1) != 0 || (j & 1) != 0) return;
            } else {
                for (int b = -2; b <= 2; b++) for (int a = -2; a <= 2; a++) {   // a wider one stands near: this one leaves it room
                    if ((i + a & 1) != 0 || (j + b & 1) != 0 || a == 0 && b == 0) continue;
                    int[] o = rows.spot(i + a, j + b);
                    double wide = spacing.at(o[0], o[1]);
                    if (wide > base && apart(o, c) < (wide + own) / 2) return;
                }
            }
            if (inside(c[0] + 0.5, c[1] + 0.5, Use.WOOD, own / 2) == p) out.accept(new Site(c[0], c[1], null, p.roll, mix(seed, 9, c[0], c[1])));
        });
    }
}
