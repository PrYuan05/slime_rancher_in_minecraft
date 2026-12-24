package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 哪幾格木頭撐著哪片樹葉。只算形狀，不碰遊戲：一格木頭的編號（{@link TreeShapes#code}）就說得出整棵樹在哪裡。
 * 規則見 docs/art_spec_v7/overworld_trees/leaves_fall.md。
 */
public final class LeafHold {
    /** 世界裡某一格的樹木編號，不是樹木就是 -1。 */
    @FunctionalInterface
    public interface WoodAt {
        int code(int x, int y, int z);
    }

    /** 比最近的木頭再遠多少格，也還算撐著。 */
    private static final double SLACK = 1.5;
    /** 大樹的樹冠邊緣會起伏，算葉子時往外多算幾格。紅樹林的毛邊最遠伸出快 3 格，少算的葉子整棵砍完也不會掉。 */
    private static final double RAGGED = 3.2;
    /** 葉子旁邊多遠還要找別棵樹的木頭：水平、往下、往上。 */
    private static final int SIDE = 9, DOWN = 14, UP = 9;

    private static final Map<TreeShapes.Shape, Table> TABLES = new java.util.concurrent.ConcurrentHashMap<>();

    /** 一個樹形：每片葉子由哪幾格木頭撐（離樹腳的位置 → 第幾格），和反過來每格木頭撐哪些葉子。 */
    private record Table(Map<Integer, int[]> holders, int[][] held) {}

    private LeafHold() {}

    private static int pack(int x, int y, int z) {
        return x + 512 << 20 | y + 512 << 10 | z + 512;
    }

    private static int[] unpack(int p) {
        return new int[]{(p >>> 20) - 512, (p >>> 10 & 1023) - 512, (p & 1023) - 512};
    }

    private static Table table(TreeShapes.Shape t) {
        return TABLES.computeIfAbsent(t, LeafHold::build);
    }

    /** 星光巨樹的表要算約半秒，遊戲啟動時先在背景算好，第一次砍才不會頓一下。 */
    public static void warm() {
        for (TreeShapes.Shape t : TreeShapes.Kind.SS_GREAT.shapes()) table(t);
    }

    /** 這一格是樹形裡的真木頭：不是棕櫚葉片，也不是大樹最後那幾格特別的。 */
    private static boolean real(TreeShapes.Wood w) {
        return !w.frond() && w.y() > -90;
    }

    private static Table build(TreeShapes.Shape t) {
        java.util.Set<Integer> cells = new java.util.LinkedHashSet<>();
        for (int[] c : t.leaves()) cells.add(pack(c[0], c[1], c[2]));
        for (double[] c : t.crown()) {
            double rx = c[3] + RAGGED, ry = c[4] + RAGGED, rz = c[5] + RAGGED;
            for (int x = (int) Math.floor(c[0] - rx); x <= c[0] + rx; x++)
                for (int y = (int) Math.floor(c[1] - ry); y <= c[1] + ry; y++)
                    for (int z = (int) Math.floor(c[2] - rz); z <= c[2] + rz; z++)
                        if (cube((x - c[0]) / rx) + cube((y + 0.5 - c[1]) / ry) + cube((z - c[2]) / rz) < 1) cells.add(pack(x, y, z));
        }
        TreeShapes.Wood[] wood = t.wood();
        Map<Integer, int[]> holders = new HashMap<>();
        List<List<Integer>> held = new ArrayList<>();
        for (int i = 0; i < wood.length; i++) held.add(new ArrayList<>());
        int n = wood.length;
        int[] wx = new int[n], wy = new int[n], wz = new int[n], id = new int[n], d = new int[n], by = new int[n];
        int m = 0;
        for (int i = 0; i < n; i++) {
            if (!real(wood[i])) continue;
            wx[m] = wood[i].x();
            wy[m] = wood[i].y();
            wz[m] = wood[i].z();
            id[m++] = i;
        }
        for (int cell : cells) {
            int[] c = unpack(cell);
            int near = Integer.MAX_VALUE;
            for (int i = 0; i < m; i++) {
                int dx = wx[i] - c[0], dy = wy[i] - c[1], dz = wz[i] - c[2];
                d[i] = dx * dx + dy * dy + dz * dz;
                if (d[i] < near) near = d[i];
            }
            if (near == Integer.MAX_VALUE) break;
            double reach = Math.pow(Math.sqrt(near) + SLACK, 2);
            int k = 0;
            for (int i = 0; i < m; i++) {
                if (d[i] > reach) continue;
                by[k++] = id[i];
                held.get(id[i]).add(cell);
            }
            holders.put(cell, Arrays.copyOf(by, k));
        }
        return new Table(holders, held.stream().map(l -> l.stream().mapToInt(i -> i).toArray()).toArray(int[][]::new));
    }

    private static double cube(double v) {
        return Math.abs(v * v * v);
    }

    /** 世界裡的一棵樹：樹形、朝向、樹腳，和看到的那一格是樹形裡第幾格（泡水的算成原來那格；擋人的空格是 -1）。 */
    private record Tree(TreeShapes.Kind kind, TreeShapes.Shape shape, int facing, int x, int y, int z, int part) {
        int[] world(int[] c) {
            int[] r = TreeShapes.TURN[facing];
            return new int[]{x + r[0] * c[0] + r[1] * c[2], y + c[1], z + r[2] * c[0] + r[3] * c[2]};
        }

        int cell(int px, int py, int pz) {
            int[] r = TreeShapes.TURN[facing];
            int dx = px - x, dy = py - y, dz = pz - z;
            int a = r[0] * dx + r[2] * dz, c = r[1] * dx + r[3] * dz;
            return Math.abs(a) < 500 && Math.abs(dy) < 500 && Math.abs(c) < 500 ? pack(a, dy, c) : -1;
        }

        boolean stands(int i, WoodAt world) {
            TreeShapes.Wood w = shape.wood()[i];
            int[] at = world(new int[]{w.x(), w.y(), w.z()});
            int code = world.code(at[0], at[1], at[2]);
            return code >= 0 && TreeShapes.kind(code) == kind && TreeShapes.facing(code) == facing && local(shape, TreeShapes.part(code)) == i;
        }
    }

    /** 這個編號在樹形裡是第幾格真木頭，沒有就是 -1。 */
    private static int local(TreeShapes.Shape t, int part) {
        int i = part - t.first(), n = t.wood().length;
        if (i < 0 || i >= n) return -1;
        if (t.wet().length > 0 && i >= n - t.wet().length) return t.wet()[i - (n - t.wet().length)];
        return real(t.wood()[i]) ? i : -1;
    }

    private static Tree tree(int code, int x, int y, int z) {
        TreeShapes.Kind kind = TreeShapes.kind(code);
        for (TreeShapes.Shape t : kind.shapes()) {
            int i = local(t, TreeShapes.part(code));
            if (i < 0) continue;
            TreeShapes.Wood w = t.wood()[i];
            int[] r = TreeShapes.TURN[TreeShapes.facing(code)];
            return new Tree(kind, t, TreeShapes.facing(code), x - r[0] * w.x() - r[1] * w.z(), y - w.y(), z - r[2] * w.x() - r[3] * w.z(), i);
        }
        return null;
    }

    /**
     * (x, y, z) 那格木頭剛剛不見了：自己的樹再也撐不住的葉子在哪裡。不管那裡是不是真的有葉子，也還沒看別棵樹。
     */
    public static List<int[]> loosened(int code, int x, int y, int z, WoodAt world) {
        Tree t = tree(code, x, y, z);
        if (t == null) return List.of();
        Table table = table(t.shape);
        List<int[]> out = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < t.shape.wood().length && !any; i++) any = i != t.part && real(t.shape.wood()[i]) && t.stands(i, world);
        if (!any) {
            for (int cell : table.holders.keySet()) out.add(t.world(unpack(cell)));
            return out;
        }
        Map<Integer, Boolean> seen = new HashMap<>();
        for (int cell : table.held[t.part]) {
            boolean hangs = false;
            for (int i : table.holders.get(cell)) {
                if (i == t.part) continue;
                if (seen.computeIfAbsent(i, k -> t.stands(k, world))) {
                    hangs = true;
                    break;
                }
            }
            if (!hangs) out.add(t.world(unpack(cell)));
        }
        return out;
    }

    /** 附近有沒有哪一棵樹還撐著 (x, y, z) 這片葉子。 */
    public static boolean held(int x, int y, int z, WoodAt world) {
        for (int dx = -SIDE; dx <= SIDE; dx++)
            for (int dz = -SIDE; dz <= SIDE; dz++)
                for (int dy = -DOWN; dy <= UP; dy++) {
                    int code = world.code(x + dx, y + dy, z + dz);
                    if (code < 0) continue;
                    Tree t = tree(code, x + dx, y + dy, z + dz);
                    if (t == null) continue;
                    int cell = t.cell(x, y, z);
                    int[] by = cell < 0 ? null : table(t.shape).holders.get(cell);
                    if (by != null && Arrays.binarySearch(by, t.part) >= 0) return true;
                }
        return false;
    }
}
