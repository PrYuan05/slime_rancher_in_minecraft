package com.pryuan.mcslime.world;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;

/**
 * The outline of a wild tilled field (user 2026-12-19: 「耕田太方正了要隨機外拓變不是方形的」): a small rectangle core with
 * some corners nibbled off, grown outward cell by cell at random so the edge wanders. A new cell prefers spots that touch
 * the field on two sides, so the edge bulges and dents instead of sprouting one-cell spikes. Cells are {x, z} offsets from
 * the core's corner; {@code ok} says whether a cell may be tilled (flat soil, room above).
 */
public final class FieldShape {
    private FieldShape() {}

    public static List<int[]> grow(RandomSource random, int w, int d, BiPredicate<Integer, Integer> ok) {
        Set<Long> field = new LinkedHashSet<>();
        for (int i = 0; i < w; i++) for (int k = 0; k < d; k++) field.add(key(i, k));
        // nibble corners (never so many that the core stops being one piece)
        int[][] corners = {{0, 0}, {w - 1, 0}, {0, d - 1}, {w - 1, d - 1}};
        for (int[] c : corners) if (random.nextInt(100) < 45) field.remove(key(c[0], c[1]));
        int target = field.size() + Math.round(w * d * (0.45F + 0.55F * random.nextFloat()));
        int reach = Math.max(w, d) / 2 + 3;
        float cx = (w - 1) / 2.0F, cz = (d - 1) / 2.0F;
        Set<Long> refused = new java.util.HashSet<>();
        for (int tries = 0; tries < 400 && field.size() < target; tries++) {
            List<Long> frontier = new ArrayList<>();
            for (long f : field) {
                int x = (int) (f >> 32), z = (int) f;
                for (int[] s : SIDES) {
                    long n = key(x + s[0], z + s[1]);
                    if (!field.contains(n) && !refused.contains(n)) frontier.add(n);
                }
            }
            if (frontier.isEmpty()) break;
            long pick = frontier.get(random.nextInt(frontier.size()));
            int x = (int) (pick >> 32), z = (int) pick;
            if (Math.abs(x - cx) > reach || Math.abs(z - cz) > reach) { refused.add(pick); continue; }
            int touching = 0;
            for (int[] s : SIDES) if (field.contains(key(x + s[0], z + s[1]))) touching++;
            if (touching < 2 && random.nextInt(100) >= 30) continue;   // a lone spike only now and then
            if (!ok.test(x, z)) { refused.add(pick); continue; }
            field.add(pick);
        }
        List<int[]> out = new ArrayList<>();
        for (long f : field) out.add(new int[]{(int) (f >> 32), (int) f});
        return out;
    }

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }
}
