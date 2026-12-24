package com.pryuan.mcslime.world.labyrinth;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Shadow Plort collector's models (fill_0..8 and claimed) stand on the floor: the lowest point of the model is the
 * bottom of the block under the machine's middle (y -16, the floor's top), and faces there close it from below
 * (user 2026-12-18: a gap showed under the collector).
 */
class ShadowCollectorModelTest {
    @Test
    void everyModelSitsOnTheFloorWithABottom() throws Exception {
        sitsOnTheFloor("shadow_plort_collector", 16);
        sitsOnTheFloor("shadow_plort_collector_small", 5);          // the 70% one's bottom is five crossed plates
    }

    private static void sitsOnTheFloor(String folder, int plates) throws Exception {
        String[] names = {"fill_0", "fill_1", "fill_2", "fill_3", "fill_4", "fill_5", "fill_6", "fill_7", "fill_8", "claimed"};
        for (String name : names) {
            JsonObject m;
            try (InputStream in = ShadowCollectorModelTest.class.getResourceAsStream("/assets/mcslime/models/block/" + folder + "/" + name + ".json")) {
                assertNotNull(in, "missing model " + folder + "/" + name);
                m = JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
            }
            double low = Double.MAX_VALUE;
            int bottoms = 0;
            for (JsonElement je : m.getAsJsonArray("elements")) low = Math.min(low, je.getAsJsonObject().getAsJsonArray("from").get(1).getAsDouble());
            for (JsonElement je : m.getAsJsonArray("elements")) {
                JsonObject e = je.getAsJsonObject();
                if (e.getAsJsonArray("from").get(1).getAsDouble() == low && e.getAsJsonObject("faces").has("down")) bottoms++;
            }
            assertEquals(-16.0, low, folder + "/" + name + ": the base does not reach the floor");
            assertTrue(bottoms >= plates, folder + "/" + name + ": the base has no bottom (" + bottoms + " faces)");
        }
    }

    /**
     * The hood grows out of the drum (user 2026-12-18: the drum and the stone arch above it did not join): in every
     * direction round the back half, the hood's outer edge just above the drum's top (design y 13, model y -3) is
     * exactly as far out as the drum's just below it, so there is no ledge and no overhang.
     */
    @Test
    void theHoodRisesFromTheDrumsOwnOutline() throws Exception {
        JsonObject m;
        try (InputStream in = ShadowCollectorModelTest.class.getResourceAsStream("/assets/mcslime/models/block/shadow_plort_collector/fill_0.json")) {
            m = JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
        }
        for (int k = 0; k <= 8; k++) {
            double th = Math.toRadians(22.5 * k), dx = Math.cos(th), dz = Math.sin(th);
            double below = reach(m, -3.5, dx, dz), above = reach(m, -2.5, dx, dz);
            assertTrue(below > 20, "no drum at " + 22.5 * k + " degrees");
            assertEquals(below, above, 0.01, "at " + 22.5 * k + " degrees the hood reaches " + above + " px, the drum " + below);
        }
    }

    /** How far out from the middle (8, 8) along (dx, dz) the elements that span height y reach. */
    private static double reach(JsonObject m, double y, double dx, double dz) {
        double best = 0;
        for (JsonElement je : m.getAsJsonArray("elements")) {
            JsonObject e = je.getAsJsonObject();
            double[] f = vec(e.getAsJsonArray("from")), t = vec(e.getAsJsonArray("to"));
            double[][] rot = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
            double[] o = {0, 0, 0};
            if (e.has("rotation")) {
                JsonObject r = e.getAsJsonObject("rotation");
                o = vec(r.getAsJsonArray("origin"));
                if (r.has("axis")) rot = axis(r.get("axis").getAsString(), r.get("angle").getAsDouble());
                else rot = mul(axis("z", r.get("z").getAsDouble()), mul(axis("y", r.get("y").getAsDouble()), axis("x", r.get("x").getAsDouble())));
            }
            double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE, out = -Double.MAX_VALUE;
            for (int c = 0; c < 8; c++) {
                double[] p = {(c & 1) == 0 ? f[0] : t[0], (c & 2) == 0 ? f[1] : t[1], (c & 4) == 0 ? f[2] : t[2]};
                double[] q = new double[3];
                for (int i = 0; i < 3; i++) q[i] = o[i] + rot[i][0] * (p[0] - o[0]) + rot[i][1] * (p[1] - o[1]) + rot[i][2] * (p[2] - o[2]);
                lo = Math.min(lo, q[1]); hi = Math.max(hi, q[1]);
                out = Math.max(out, (q[0] - 8) * dx + (q[2] - 8) * dz);
            }
            if (lo < y && hi > y) best = Math.max(best, out);
        }
        return best;
    }

    private static double[] vec(com.google.gson.JsonArray a) { return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()}; }

    /** 26.3's element rotation: right-handed, counterclockwise (about y, z turns toward x). */
    private static double[][] axis(String ax, double deg) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        return switch (ax) {
            case "x" -> new double[][]{{1, 0, 0}, {0, c, -s}, {0, s, c}};
            case "y" -> new double[][]{{c, 0, s}, {0, 1, 0}, {-s, 0, c}};
            default -> new double[][]{{c, -s, 0}, {s, c, 0}, {0, 0, 1}};
        };
    }

    private static double[][] mul(double[][] a, double[][] b) {
        double[][] r = new double[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) r[i][j] += a[i][k] * b[k][j];
        return r;
    }
}
