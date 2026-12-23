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
 * 同一塊裡的樹至少隔 {@code spacing} 格（兩個樹冠寬），所以不會長在一起。野生果樹（世界生成的 feature）和地形的樹讀同一份規劃。
 * 只看種子和座標，每個區塊算出來都一樣。
 */
public final class TreePlan {
    /** 每塊地平均多寬、相鄰兩棵果樹至少隔多遠（樹冠半徑最多 3.4）。 */
    static final int PATCH = 54, FRUIT_SPACING = 8;
    private static final int CELL = 5;
    private static final double FRUIT_EDGE = 4.5;

    /** 每區怎麼分：樹林、果園各佔幾成（其餘是空地）、樹林裡最寬的樹冠半徑、果樹和各自的份數。 */
    public enum Style {
        RAINBOW(0, 0.5, 0, "cuberry", 4, "pogofruit", 4, "phase_lemon", 2),
        EMBER(0.5, 0.28, 8, "pomegranite", 35, "prickle_pear", 35, "cuberry", 15, "pogofruit", 15),
        STRAND(0.45, 0.33, 6, "mint_mango", 4, "phase_lemon", 2, "cuberry", 2, "pogofruit", 2),
        POWDER(0.5, 0.25, 8, "polaricherry", 5, "cuberry", 3, "pogofruit", 2);

        final double woods, orchards, reach;
        final Object[] fruit;

        Style(double woods, double orchards, double reach, Object... fruit) {
            this.woods = woods;
            this.orchards = orchards;
            this.reach = reach;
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

    private enum Use { WOOD, ORCHARD, CLEARING }

    private record Patch(double x, double z, Use use, double roll, double pick) {}

    private final long seed;
    private final Style style;
    private final java.util.Map<Long, Patch> patches = new java.util.HashMap<>();

    TreePlan(long seed, Style style) {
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
            double x = (i + 0.2 + 0.6 * r.nextDouble()) * PATCH, z = (j + 0.2 + 0.6 * r.nextDouble()) * PATCH, use = r.nextDouble();
            return new Patch(x, z, use < style.woods ? Use.WOOD : use < style.woods + style.orchards ? Use.ORCHARD : Use.CLEARING, r.nextDouble(), r.nextDouble());
        });
    }

    /** (x, z) 在哪塊地；離那塊地的邊不到 {@code edge} 格就是 null（兩邊各退一步，樹冠碰不到隔壁）。 */
    private Patch inside(double x, double z) {
        int ci = Math.floorDiv((int) Math.floor(x), PATCH), cj = Math.floorDiv((int) Math.floor(z), PATCH);
        Patch best = null;
        double d1 = Double.MAX_VALUE, d2 = Double.MAX_VALUE;
        for (int i = ci - 2; i <= ci + 2; i++) {
            for (int j = cj - 2; j <= cj + 2; j++) {
                Patch p = patch(i, j);
                double d = Math.hypot(p.x - x, p.z - z);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                    best = p;
                } else if (d < d2) d2 = d;
            }
        }
        double edge = best.use == Use.WOOD ? Math.max(style.reach, 5) : FRUIT_EDGE;
        return (d2 - d1) / 2 < edge ? null : best;
    }

    private record Candidate(int x, int z, Patch patch, long rank) {}

    private Candidate candidate(int ci, int cj, Use use) {
        long h = mix(seed, 2 + use.ordinal(), ci, cj);
        int x = ci * CELL + (int) ((h >>> 8 & 0xFFFF) % CELL), z = cj * CELL + (int) ((h >>> 24 & 0xFFFF) % CELL);
        Patch p = inside(x + 0.5, z + 0.5);
        return p == null || p.use != use ? null : new Candidate(x, z, p, h);
    }

    /** 這個範圍裡的果樹。 */
    public void fruits(int x0, int z0, int x1, int z1, Consumer<Site> out) {
        sites(x0, z0, x1, z1, Use.ORCHARD, (x, z) -> FRUIT_SPACING, out);
    }

    /** 這個範圍裡樹林的樹，和空地中間單獨的那一棵。 */
    void woods(int x0, int z0, int x1, int z1, Spacing spacing, Consumer<Site> out) {
        if (style.woods == 0) return;
        sites(x0, z0, x1, z1, Use.WOOD, spacing, out);
        for (int i = Math.floorDiv(x0, PATCH); i <= Math.floorDiv(x1, PATCH); i++) {
            for (int j = Math.floorDiv(z0, PATCH); j <= Math.floorDiv(z1, PATCH); j++) {
                Patch p = patch(i, j);
                int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
                if (p.use == Use.CLEARING && p.pick < 0.5 && x >= x0 && x <= x1 && z >= z0 && z <= z1) out.accept(new Site(x, z, null, p.roll, mix(seed, 9, x, z)));
            }
        }
    }

    /** 每格 {@link #CELL} 一個候選，附近沒有排名更前面的才種：任兩棵一定隔 {@code spacing} 以上，看多大的範圍都是同一批。 */
    private void sites(int x0, int z0, int x1, int z1, Use use, Spacing spacing, Consumer<Site> out) {
        java.util.Map<Long, Candidate> all = new java.util.HashMap<>();
        for (int ci = Math.floorDiv(x0, CELL); ci <= Math.floorDiv(x1, CELL); ci++) {
            for (int cj = Math.floorDiv(z0, CELL); cj <= Math.floorDiv(z1, CELL); cj++) {
                Candidate c = at(all, ci, cj, use);
                if (c == null || c.x < x0 || c.x > x1 || c.z < z0 || c.z > z1 || !first(all, c, ci, cj, use, spacing)) continue;
                out.accept(new Site(c.x, c.z, use == Use.ORCHARD ? style.pick(c.patch.pick) : null, c.patch.roll, mix(seed, 9, c.x, c.z)));
            }
        }
    }

    private Candidate at(java.util.Map<Long, Candidate> all, int ci, int cj, Use use) {
        long k = (long) ci << 32 ^ cj & 0xFFFFFFFFL;
        if (!all.containsKey(k)) all.put(k, candidate(ci, cj, use));
        return all.get(k);
    }

    private boolean first(java.util.Map<Long, Candidate> all, Candidate c, int ci, int cj, Use use, Spacing spacing) {
        double mine = spacing.at(c.x, c.z);
        int reach = (int) Math.ceil(MAX_SPACING / CELL) + 1;
        for (int i = -reach; i <= reach; i++) {
            for (int j = -reach; j <= reach; j++) {
                if (i == 0 && j == 0) continue;
                Candidate o = at(all, ci + i, cj + j, use);
                if (o == null || o.rank <= c.rank) continue;
                double d = Math.hypot(o.x - c.x, o.z - c.z);
                if (d < mine || d < MAX_SPACING && d < spacing.at(o.x, o.z)) return false;
            }
        }
        return true;
    }

    /** {@link Spacing} 最大可以給多少。 */
    static final double MAX_SPACING = 15;
}
