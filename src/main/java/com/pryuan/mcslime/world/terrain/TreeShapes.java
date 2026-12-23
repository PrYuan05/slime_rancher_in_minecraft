package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.List;

/**
 * 四區戶外樹的樹形（SR2 場景檔的樹，70%）。每種樹有一到四個樹形，木頭是一格一格的 {@code OutdoorTreeBlock}，樹葉是原本的樹葉方塊。
 * 資料在 {@link TreeShapesData}，和模型一起由 {@code docs/art_spec_v7/overworld_trees/build_trees.py} 產生。這個類別不碰遊戲本體，離線測試可以直接用。
 */
public final class TreeShapes {
    /** 每種樹的木頭方塊。{@link #id} 是方塊的名字。 */
    public enum Kind {
        RF_BONSAI, EV_CHARWOOD, SS_UMBRELLA, CRIMSON_SPRUCE, RF_CYPRESS, EV_AMBER, EV_PALM, MAGMA_PALM, REDWOOD, AURORA_PINE;

        public final String id = name().toLowerCase(java.util.Locale.ROOT) + "_tree";
        private Shape[] shapes;
        private Wood[] parts;

        /** 這種樹的各個樹形。 */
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
                for (int[] c : cells(row[1])) wood.add(new Wood(c[0], c[1], c[2], c[3], new int[]{c[4], c[5], c[6], c[7], c[8], c[9]}));
                String[] tip = row[3].split(" ");
                all.add(new Shape(row[0].substring(id.length() + 1), first, wood.subList(first, wood.size()).toArray(new Wood[0]), cells(row[2]),
                        new double[]{Double.parseDouble(tip[0]), Double.parseDouble(tip[1]), Double.parseDouble(tip[2])}));
            }
            shapes = all.toArray(new Shape[0]);
            parts = wood.toArray(new Wood[0]);
        }
    }

    /**
     * 一格木頭：離樹腳那一格多遠、有多粗（16 整格、8 半格、4 柵欄寬）、木頭佔到的範圍（像素，從 x y z 到 x y z）。都是方塊朝北時的樣子。
     */
    public record Wood(int x, int y, int z, int width, int[] box) {
        /** 夠粗，砍下來是原木，會擋人；柵欄寬的細枝不是。 */
        public boolean thick() {
            return width > 4;
        }
    }

    /** 一個樹形：第一格木頭的編號、木頭、樹葉的格子、樹幹頂端（棕櫚的樹冠從那裡長）。 */
    record Shape(String name, int first, Wood[] wood, int[][] leaves, double[] tip) {}

    private static final int[][] TURN = {{1, 0, 0, 1}, {0, -1, 1, 0}, {-1, 0, 0, -1}, {0, 1, -1, 0}};   // 北、東、南、西

    private TreeShapes() {}

    private static int[][] cells(String rows) {
        if (rows.isEmpty()) return new int[0][];
        String[] each = rows.split(";");
        int[][] out = new int[each.length][];
        for (int i = 0; i < each.length; i++) out[i] = java.util.Arrays.stream(each[i].split(" ")).mapToInt(Integer::parseInt).toArray();
        return out;
    }

    /** {@link Sculpt#tree} 記的數字：哪種樹、朝哪裡、第幾格。 */
    static int code(Kind kind, int facing, int part) {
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

    /** 樹葉和草、花：木頭可以蓋過去的東西。地面和水不行，不然會在地上挖出洞。 */
    private static boolean gives(Mat m, Mat leaf) {
        return m == Mat.AIR || m == leaf || !m.solid() && !m.fluid() || LEAVES.contains(m);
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
        for (int[] c : t.leaves) {
            int px = x + r[0] * c[0] + r[1] * c[2], pz = z + r[2] * c[0] + r[3] * c[2];
            Mat m = s.get(px, y + c[1], pz);
            if (m == Mat.AIR || !m.solid() && !m.fluid()) s.set(px, y + c[1], pz, leaf.at(px, pz));
        }
        for (int i = 0; i < t.wood.length; i++) {
            Wood c = t.wood[i];
            int px = x + r[0] * c.x + r[1] * c.z, pz = z + r[2] * c.x + r[3] * c.z;
            if (s.inside(px, y + c.y, pz) && gives(s.get(px, y + c.y, pz), Mat.AIR)) s.setTree(px, y + c.y, pz, code(kind, facing, t.first + i));
        }
        double tx = t.tip[0] - 0.5, tz = t.tip[2] - 0.5;
        return new double[]{x + 0.5 + r[0] * tx + r[1] * tz, y + t.tip[1], z + 0.5 + r[2] * tx + r[3] * tz};
    }
}
