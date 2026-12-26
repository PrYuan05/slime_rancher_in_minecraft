package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.List;

/**
 * 四區戶外樹的樹形（SR2 場景檔的樹，70%）。每種樹有一到四個樹形，木頭是一格一格的 {@code OutdoorTreeBlock}，樹葉是原本的樹葉方塊；棕櫚的葉子是薄片，和木頭同一種方塊。
 * 資料在 {@link TreeShapesData}，和模型一起由 {@code docs/art_spec_v7/overworld_trees/build_trees.py} 產生。這個類別不碰遊戲本體，離線測試可以直接用。
 */
public final class TreeShapes {
    /** 每種樹的木頭方塊。{@link #id} 是方塊的名字。 */
    public enum Kind {
        RF_BONSAI, EV_CHARWOOD, SS_UMBRELLA, CRIMSON_SPRUCE, RF_CYPRESS, EV_AMBER, EV_PALM, MAGMA_PALM, REDWOOD, AURORA_PINE, SS_GREAT, SS_MIDDAY, SS_MANGROVE;

        public final String id = name().toLowerCase(java.util.Locale.ROOT) + "_tree";
        private Shape[] shapes;
        private Wood[] parts;

        /** 這種樹會不會轉方向：巨樹只有一棵，不轉，方塊狀態少四分之三。 */
        public boolean turns() {
            return this != SS_GREAT;
        }

        /** 野外和樹苗會長的樹形有幾種。排在最後的 {@code straight_}（直樹幹）和 {@code laby_}（圓樹的樹幹）只有灰色迷宮用，不算在內。 */
        public int count() {
            int n = shapes().length;
            while (shapes()[n - 1].name.startsWith("straight_") || shapes()[n - 1].name.startsWith("laby_")) n--;
            return n;
        }

        /** 這種樹的各個樹形，連迷宮專用的樹幹。 */
        Shape[] shapes() {
            if (shapes == null) load();
            return shapes;
        }

        /** 方塊的每個 {@code part}：這種樹所有樹形的木頭依序排下來。 */
        public Wood[] parts() {
            if (parts == null) load();
            return parts;
        }

        private synchronized void load() {
            List<Shape> all = new ArrayList<>();
            List<Wood> wood = new ArrayList<>();
            for (String[] row : TreeShapesData.ROWS) {
                if (!row[0].startsWith(id + "/")) continue;
                int first = wood.size();
                for (int[] c : cells(row[1])) wood.add(new Wood(c[0], c[1], c[2], c[3], new int[]{c[4], c[5], c[6], c[7], c[8], c[9]}, c[1] == WET));
                boolean big = row.length > 4;
                String[] tip = row[3].split(" ");
                all.add(new Shape(row[0].substring(id.length() + 1), first, wood.subList(first, wood.size()).toArray(new Wood[0]), cells(row[2]),
                        new double[]{Double.parseDouble(tip[0]), Double.parseDouble(tip[1]), Double.parseDouble(tip[2])},
                        cells(big ? row[4] : ""), cells(big ? row[5] : ""), big ? crown(row[6]) : new double[0][], big && !row[7].isEmpty() ? cells(row[7])[0] : new int[0]));
            }
            shapes = all.toArray(new Shape[0]);
            parts = wood.toArray(new Wood[0]);
        }
    }

    /**
     * 大樹的最後幾格另有用途：{@link #FILL} 是樹皮和實木之間、看不見但會擋人的一格；{@link #WET} 是 {@link Shape#wet} 那幾格泡在水裡的樣子。
     */
    private static final int FILL = -99, WET = -98;

    /**
     * 一格木頭：離樹腳那一格多遠、有多粗（16 整格、8 半格、4 柵欄寬；棕櫚的環有自己的寬度；1 是只有棕櫚葉的一格）、木頭佔到的範圍（像素，從 x y z 到 x y z）。都是方塊朝北時的樣子。
     */
    public record Wood(int x, int y, int z, int width, int[] box, boolean wet) {
        /** 夠粗，砍下來是原木，會擋人；柵欄寬的細枝不是。 */
        public boolean thick() {
            return width > 4;
        }

        /** 只有棕櫚的薄葉片：可以走過去，挖下來是樹葉。 */
        public boolean frond() {
            return width == 1;
        }
    }

    /**
     * 一個樹形：第一格木頭的編號、木頭、樹葉的格子、樹幹頂端。大樹另外有：裡面的實木、擋人的空格、樹冠的葉團（中心和三個方向的半徑，格；迷宮的樹多一個數字：最低到哪裡有葉子）、
     * 哪幾格木頭有泡水的樣子。
     */
    record Shape(String name, int first, Wood[] wood, int[][] leaves, double[] tip, int[][] core, int[][] fill, double[][] crown, int[] wet) {}

    static final int[][] TURN = {{1, 0, 0, 1}, {0, -1, 1, 0}, {-1, 0, 0, -1}, {0, 1, -1, 0}};   // 北、東、南、西

    private TreeShapes() {}

    private static int[][] cells(String rows) {
        if (rows.isEmpty()) return new int[0][];
        String[] each = rows.split(";");
        int[][] out = new int[each.length][];
        for (int i = 0; i < each.length; i++) out[i] = java.util.Arrays.stream(each[i].split(" ")).mapToInt(Integer::parseInt).toArray();
        return out;
    }

    private static double[][] crown(String rows) {
        return java.util.Arrays.stream(rows.split(";")).map(r -> java.util.Arrays.stream(r.split(" ")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
    }

    /** {@link Sculpt#tree} 記的數字：哪種樹、朝哪裡、第幾格。 */
    public static int code(Kind kind, int facing, int part) {
        return kind.ordinal() << 16 | facing << 12 | part;
    }

    public static Kind kind(int code) {
        return Kind.values()[code >> 16];
    }

    /** 從北順時針數：0 北、1 東、2 南、3 西。 */
    public static int facing(int code) {
        return code >> 12 & 3;
    }

    public static int part(int code) {
        return code & 0xFFF;
    }

    /** 樹葉和草、花：木頭可以蓋過去的東西（棕櫚的葉片不蓋別棵的樹葉）。地面和水不行，不然會在地上挖出洞。 */
    private static boolean gives(Mat m, boolean frond) {
        return m == Mat.AIR || !m.solid() && !m.fluid() || !frond && LEAVES.contains(m);
    }

    private static final java.util.Set<Mat> LEAVES = java.util.EnumSet.of(Mat.RF_BONSAI_LEAVES, Mat.RF_CYPRESS_LEAVES, Mat.EMBER_CYPRESS_LEAVES, Mat.EV_PALM_LEAVES,
            Mat.RED_SHRUB, Mat.SS_PINK_LEAVES, Mat.SS_BLUE_LEAVES, Mat.CRIMSON_SPRUCE_LEAVES, Mat.MAGMA_PALM_LEAVES, Mat.MAGMA_PALM_FROND_TIP, Mat.PB_SPIRE_LEAVES,
            Mat.PB_FROST_SHRUB, Mat.AURORA_PINE_LEAVES, Mat.MANGO_LEAVES, Mat.CUBERRY_LEAVES, Mat.POGO_LEAVES, Mat.PRICKLE_LEAVES);

    /**
     * 種一棵：樹腳那一格在 (x, y, z)。每個窗格都畫得出同一棵樹的同一部分，所以跨區塊不會斷。
     *
     * @return 樹幹頂端
     */
    static double[] grow(Sculpt s, Kind kind, int shape, int facing, int x, int y, int z, Sculpt.ColumnMat leaf) {
        Shape t = kind.shapes()[shape];
        int[] r = TURN[facing];
        s.crown(true);
        for (int[] c : t.leaves) {
            int px = x + r[0] * c[0] + r[1] * c[2], pz = z + r[2] * c[0] + r[3] * c[2];
            Mat m = s.get(px, y + c[1], pz);
            if (m == Mat.AIR || !m.solid() && !m.fluid()) s.set(px, y + c[1], pz, leaf.at(px, pz));
        }
        s.crown(false);
        for (int i = 0; i < t.wood.length; i++) {
            Wood c = t.wood[i];
            int px = x + r[0] * c.x + r[1] * c.z, pz = z + r[2] * c.x + r[3] * c.z;
            if (s.inside(px, y + c.y, pz) && gives(s.get(px, y + c.y, pz), c.frond())) s.setTree(px, y + c.y, pz, code(kind, facing, t.first + i));
        }
        for (int[] c : t.core) {
            int px = x + r[0] * c[0] + r[1] * c[2], pz = z + r[2] * c[0] + r[3] * c[2];
            if (s.inside(px, y + c[1], pz) && (gives(s.get(px, y + c[1], pz), false) || s.get(px, y + c[1], pz).fluid())) s.set(px, y + c[1], pz, Mat.CHERRY_WOOD);
        }
        int fill = t.first + t.wood.length - t.wet.length - 1;
        for (int[] c : t.fill) {
            int px = x + r[0] * c[0] + r[1] * c[2], pz = z + r[2] * c[0] + r[3] * c[2];
            if (s.inside(px, y + c[1], pz) && gives(s.get(px, y + c[1], pz), false)) s.setTree(px, y + c[1], pz, code(kind, facing, fill));
        }
        for (int i = 0; i < t.wet.length; i++) {
            Wood c = t.wood[t.wet[i]];
            int px = x + r[0] * c.x + r[1] * c.z, pz = z + r[2] * c.x + r[3] * c.z;
            if (s.inside(px, y + c.y, pz) && s.get(px, y + c.y, pz) == Mat.WATER) s.setTree(px, y + c.y, pz, code(kind, facing, fill + 1 + i));
        }
        double tx = t.tip[0] - 0.5, tz = t.tip[2] - 0.5;
        return new double[]{x + 0.5 + r[0] * tx + r[1] * tz, y + t.tip[1], z + 0.5 + r[2] * tx + r[3] * tz};
    }

    /** 撐著棕櫚葉片的那一格：樹幹最靠近頂端的粗木頭。 */
    private static int hub(Shape t) {
        int best = -1;
        double near = Double.MAX_VALUE;
        for (int i = 0; i < t.wood.length; i++) {
            Wood w = t.wood[i];
            double d = Math.pow(w.x + 0.5 - t.tip[0], 2) + Math.pow(w.y + 0.5 - t.tip[1], 2) + Math.pow(w.z + 0.5 - t.tip[2], 2);
            if (w.thick() && w.y > -90 && d < near) {
                near = d;
                best = i;
            }
        }
        return best;
    }

    /** 第 {@code part} 格沒了，哪些葉片跟著掉：離它的 x、y、z，和葉片是第幾格。只有棕櫚樹幹最上面那格撐著葉片，別的都是空的。 */
    public static List<int[]> held(Kind kind, int part, int facing) {
        List<int[]> out = new ArrayList<>();
        for (Shape t : kind.shapes()) {
            if (part < t.first || part >= t.first + t.wood.length) continue;
            if (part - t.first != hub(t)) return out;
            Wood h = t.wood[part - t.first];
            int[] r = TURN[facing];
            for (int i = 0; i < t.wood.length; i++) {
                Wood w = t.wood[i];
                if (w.frond()) out.add(new int[]{r[0] * (w.x - h.x) + r[1] * (w.z - h.z), w.y - h.y, r[2] * (w.x - h.x) + r[3] * (w.z - h.z), t.first + i});
            }
        }
        return out;
    }

    /** 一棵小樹的每一格，給結構檔用：離樹腳的 x、y、z，第幾格木頭（樹葉是 -1）。木頭在前面。 */
    public static List<int[]> cells(Kind kind, int shape, int facing) {
        Shape t = kind.shapes()[shape];
        int[] r = TURN[facing];
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < t.wood.length; i++) out.add(new int[]{r[0] * t.wood[i].x + r[1] * t.wood[i].z, t.wood[i].y, r[2] * t.wood[i].x + r[3] * t.wood[i].z, t.first + i});
        for (int[] c : t.leaves) out.add(new int[]{r[0] * c[0] + r[1] * c[2], c[1], r[2] * c[0] + r[3] * c[2], -1});
        return out;
    }

    /** {@link #grown} 裡不是木頭編號的兩種：樹葉、大樹裡面的實木。 */
    public static final int LEAF = -1, CORE = -2;

    /** 樹苗長出來的整棵樹：離樹腳的 x、y、z，第幾格木頭（或 {@link #LEAF}、{@link #CORE}）。木頭在前面。 */
    public static List<int[]> grown(Kind kind, int shape, int facing) {
        Shape t = kind.shapes()[shape];
        List<int[]> out = new ArrayList<>();
        java.util.Set<List<Integer>> taken = new java.util.HashSet<>();
        for (int i = 0; i < t.wood.length; i++) if (t.wood[i].y > -90) turn(out, taken, facing, t.wood[i].x, t.wood[i].y, t.wood[i].z, t.first + i);
        for (int[] c : t.core) turn(out, taken, facing, c[0], c[1], c[2], CORE);
        for (int[] c : t.fill) turn(out, taken, facing, c[0], c[1], c[2], t.first + t.wood.length - t.wet.length - 1);
        for (int[] c : t.leaves) turn(out, taken, facing, c[0], c[1], c[2], LEAF);
        for (double[] c : t.crown)
            for (int x = (int) Math.floor(c[0] - c[3]); x <= c[0] + c[3]; x++)
                for (int y = (int) Math.floor(c[1] - c[4]); y <= c[1] + c[4]; y++)
                    for (int z = (int) Math.floor(c[2] - c[5]); z <= c[2] + c[5]; z++)
                        if (Math.pow(Math.abs(x - c[0]) / c[3], 2.2) + Math.pow(Math.abs(y + 0.5 - c[1]) / c[4], 2.4) + Math.pow(Math.abs(z - c[2]) / c[5], 2.2) < 1) turn(out, taken, facing, x, y, z, LEAF);
        return out;
    }

    private static void turn(List<int[]> out, java.util.Set<List<Integer>> taken, int facing, int x, int y, int z, int what) {
        int[] r = TURN[facing];
        if (taken.add(List.of(x, y, z))) out.add(new int[]{r[0] * x + r[1] * z, y, r[2] * x + r[3] * z, what});
    }

    /** 大樹的葉團在世界裡的位置和大小：x、y、z、三個方向的半徑（x、z 是格子座標，格子中心是整數）。 */
    static double[][] crown(Kind kind, int shape, int facing, int x, int y, int z) {
        int[] r = TURN[facing];
        boolean across = facing % 2 == 1;
        return java.util.Arrays.stream(kind.shapes()[shape].crown).map(c -> new double[]{x + r[0] * c[0] + r[1] * c[2], y + c[1], z + r[2] * c[0] + r[3] * c[2],
                c[across ? 5 : 3], c[4], c[across ? 3 : 5]}).toArray(double[][]::new);
    }
}
