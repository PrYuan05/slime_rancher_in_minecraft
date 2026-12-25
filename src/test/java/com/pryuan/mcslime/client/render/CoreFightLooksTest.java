package com.pryuan.mcslime.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.CoreSprinklerBlock;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** What CoreFightRenderer draws of the last battle: whole, turned outwards, no more faces than it needs, and where mechanic/corefight counts the hits. */
class CoreFightLooksTest {
    private static JsonObject places() throws IOException {
        try (InputStream in = CoreFightLooksTest.class.getResourceAsStream("/data/mcslime/labyrinth/core_fight.json")) {
            assertNotNull(in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** The barrier hangs on the sprinkler's block: its middle has to be the middle of the space in which water hits it. */
    @Test
    void theBarrierIsDrawnWhereItIsHit() throws IOException {
        var sprinkler = places().getAsJsonArray("sprinkler");
        JsonObject barrier = places().getAsJsonObject("barrier");
        assertEquals(barrier.get("x").getAsInt(), sprinkler.get(0).getAsInt());
        assertEquals(barrier.get("z").getAsInt(), sprinkler.get(2).getAsInt());
        assertEquals((barrier.get("bottom").getAsInt() + barrier.get("top").getAsInt()) / 2, sprinkler.get(1).getAsInt() - CoreSprinklerBlock.CORE);
        assertEquals(barrier.get("radius").getAsInt(), CoreBarrierMesh.RADIUS, 0.5F);
        assertEquals(2, sprinkler.get(1).getAsInt() - CoreSprinklerBlock.CORE + 0.5F + CoreBarrierMesh.FLOOR, 0.01F, "the hall's floor");
        assertEquals(-CoreSprinklerBlock.NOZZLE, CoreFightRenderer.NOZZLE, 0.75F);
    }

    /** One skin: open only under the floor, and nowhere farther out than it says. */
    @Test
    void theBarrierHasNoHole() {
        int[] quads = CoreBarrierMesh.quads();
        assertTrue(CoreBarrierMesh.faces() <= 1500, CoreBarrierMesh.faces() + " faces");
        Map<Long, Integer> edges = new HashMap<>();
        for (int q = 0; q < quads.length; q += 4) for (int c = 0; c < 4; c++) {
            long a = quads[q + c], b = quads[q + (c + 1) % 4];
            edges.merge(Math.min(a, b) << 32 | Math.max(a, b), 1, Integer::sum);
        }
        for (float red : new float[]{0, 0.4F, 1}) for (float t = 0; t < 12; t += 0.7F) {
            float[] at = new CoreBarrierMesh().compute(red, 1, t).at();
            for (var e : edges.entrySet()) {
                assertTrue(e.getValue() <= 2);
                if (e.getValue() == 1) for (int k : new int[]{(int) (e.getKey() >> 32), (int) (long) e.getKey()})
                    assertTrue(at[k * 3 + 1] < CoreBarrierMesh.FLOOR + 0.6F, "an edge " + (at[k * 3 + 1] - CoreBarrierMesh.FLOOR) + " blocks over the floor, red " + red + ", t " + t);
            }
            for (int i = 0; i < at.length; i += 3) assertTrue(Math.hypot(Math.hypot(at[i], at[i + 1]), at[i + 2]) < CoreBarrierMesh.REACH);
            for (int q = 0; q < quads.length; q += 4) {
                // turned outwards, seen from its middle, whichever way it is cut in two
                float[] a = corner(at, quads[q]), b = corner(at, quads[q + 1]), c = corner(at, quads[q + 2]), d = corner(at, quads[q + 3]);
                assertTrue(volume(a, b, c) > 0 && volume(a, c, d) > 0, "a face turned inwards, red " + red + ", t " + t);
            }
        }
    }

    private static float[] corner(float[] at, int k) { return new float[]{at[k * 3], at[k * 3 + 1], at[k * 3 + 2]}; }

    /** Six times what lies between the triangle and 0, 0, 0; more than 0 when its front looks away from there. */
    private static float volume(float[] a, float[] b, float[] c) {
        return a[0] * (b[1] * c[2] - b[2] * c[1]) - a[1] * (b[0] * c[2] - b[2] * c[0]) + a[2] * (b[0] * c[1] - b[1] * c[0]);
    }

    /** What lies in the body or in the floor is left out, and far off it is coarser. */
    @Test
    void aGrowthsLumpsAreFew() {
        for (boolean red : new boolean[]{false, true}) {
            var near = CoreFightRenderer.Tar.of(red, false);
            var far = CoreFightRenderer.Tar.of(red, true);
            int n = near.lumps().faces() + near.oil().faces(), f = far.lumps().faces() + far.oil().faces();
            assertTrue(n > 300 && n < 800, n + " faces near");
            assertTrue(f < n / 2, f + " faces far, " + n + " near");
            for (CoreTarMesh m : List.of(near.lumps(), near.oil())) for (int q = 0; q < m.faces(); q++) {
                float high = -9;
                for (int c = 0; c < 4; c++) high = Math.max(high, m.corner(q, c)[1]);
                assertTrue(high > -0.03F, "a face under the floor");
            }
        }
    }

    /** The streaks on the black oil go on from face to face, neither cut off nor drawn out. */
    @Test
    void theOilsStreaksAreNotCut() {
        for (boolean far : new boolean[]{false, true}) {
            var tar = CoreFightRenderer.Tar.of(false, far);
            for (CoreTarMesh m : List.of(tar.lumps(), tar.oil())) {
                Map<List<Integer>, float[]> seen = new HashMap<>();
                int shared = 0;
                for (int q = 0; q < m.faces(); q++) for (int c = 0; c < 4; c++) {
                    float[] at = m.corner(q, c), uv = m.picture(q, c), next = m.corner(q, (c + 1) % 4), uvNext = m.picture(q, (c + 1) % 4);
                    float[] before = seen.putIfAbsent(List.of(Math.round(at[0] * 4096), Math.round(at[1] * 4096), Math.round(at[2] * 4096)), uv);
                    if (before != null) {
                        shared++;
                        assertTrue(Math.hypot((uv[0] - before[0]) * 512, (uv[1] - before[1]) * 256) < 0.05, "cut at " + Arrays.toString(at) + ", far " + far);
                    }
                    double texels = Math.hypot((uvNext[0] - uv[0]) * 512, (uvNext[1] - uv[1]) * 256), blocks = Math.sqrt(sq(next[0] - at[0]) + sq(next[1] - at[1]) + sq(next[2] - at[2]));
                    assertTrue(texels > blocks * 44 * 0.9, texels / blocks + " texels a block, far " + far);
                }
                assertTrue(shared > m.faces(), shared + " corners shared by " + m.faces() + " faces");
            }
        }
    }

    private static double sq(double x) { return x * x; }

    /** It comes up with a small swing past its size, and stops there. */
    @Test
    void itSettles() {
        assertEquals(0, CoreFightRenderer.settle(0), 1.0E-4F);
        assertEquals(1, CoreFightRenderer.settle(1), 1.0E-4F);
        float most = 0;
        for (float x = 0; x <= 1; x += 0.01F) most = Math.max(most, CoreFightRenderer.settle(x));
        assertTrue(most > 1.02F && most < 1.12F, "at most " + most);
    }

    /** Every picture is there, as large as the code lays it, in sizes the game can halve. */
    @Test
    void itsPicturesAreThere() throws IOException {
        Map<String, int[]> size = Map.of("entity/slime/core_barrier", new int[]{256, 256}, "entity/slime/core_barrier_red", new int[]{256, 256}, "entity/slime/core_tar_red", new int[]{64, 64},
                "effect/core_water_ball", new int[]{32, 32}, "effect/core_water_ribbon", new int[]{16, 16}, "effect/core_water_stream", new int[]{16, 64}, "effect/core_sprinkler", new int[]{256, 256});
        for (var e : size.entrySet()) try (InputStream in = CoreFightLooksTest.class.getResourceAsStream("/assets/mcslime/textures/" + e.getKey() + ".png")) {
            assertNotNull(in, e.getKey());
            BufferedImage im = ImageIO.read(in);
            assertEquals(e.getValue()[0], im.getWidth(), e.getKey());
            assertEquals(e.getValue()[1], im.getHeight(), e.getKey());
        }
    }

    /** The sprinkler hangs from its block's top and is as high as its nozzle says. */
    @Test
    void theSprinklerHangsFromItsBlock() throws IOException {
        try (InputStream in = CoreFightLooksTest.class.getResourceAsStream("/assets/mcslime/part_models/core_sprinkler.json")) {
            assertNotNull(in);
            var boxes = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("elements");
            float top = -999, sieve = 0;
            for (var b : boxes) {
                JsonObject o = b.getAsJsonObject();
                top = Math.max(top, o.getAsJsonArray("to").get(1).getAsFloat());
                if (o.getAsJsonObject("faces").size() == 1 && o.getAsJsonObject("faces").has("down")) sieve = Math.min(sieve, o.getAsJsonArray("from").get(1).getAsFloat());
            }
            assertEquals(0, top, 0.05F);
            assertEquals(1 + sieve / 16, CoreFightRenderer.NOZZLE, 0.15F);
        }
    }
}
