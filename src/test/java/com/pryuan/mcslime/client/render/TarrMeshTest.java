package com.pryuan.mcslime.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.junit.jupiter.api.Test;

/** The Tarr's drawing: whole at every moment, its face on the skin and never under it, coarser only far off, and its skin a dark one. */
class TarrMeshTest {
    /** One corner of what is drawn: its place (px), colour and texel. */
    private record Corner(float x, float y, float z, int colour, float u, float v) {}

    private static final class Ink implements VertexConsumer {
        final List<Corner> corners = new ArrayList<>();
        private float x, y, z, u, v;
        private int colour;
        private boolean open;

        List<Corner> done() {
            if (open) corners.add(new Corner(x, y, z, colour, u, v));
            open = false;
            return corners;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            done();
            this.x = x;
            this.y = y;
            this.z = z;
            colour = -1;
            open = true;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            colour = a << 24 | r << 16 | g << 8 | b;
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            colour = argb;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv2(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv3(float u, float v) { return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) { return this; }

        @Override
        public VertexConsumer setLineWidth(float width) { return this; }
    }

    private static final PoseStack.Pose STILL = new PoseStack().last();

    private static SlimeBodyMesh.Params params(float t, float bite) {
        float sag = 0.10F + 0.03F * (float) Math.sin(t * 2.1F);
        return new SlimeBodyMesh.Params(sag - 0.06F * bite, 0.10F * bite, 1, t, 0.02F);
    }

    private static TarrMesh.Frame frame(float t, float bite, int detail) {
        TarrMesh.Frame f = new TarrMesh.Frame();
        f.detail = detail;
        return f.compute(params(t, bite), bite);
    }

    private static List<Corner> body(TarrMesh.Frame f) {
        Ink ink = new Ink();
        TarrMesh.emitBody(STILL, ink, f, 0xF000F0, OverlayTexture.NO_OVERLAY);
        return ink.done();
    }

    private static List<Corner> solid(TarrMesh.Frame f) {
        Ink ink = new Ink();
        new TarrMesh.Face(f).emitSolid(STILL, ink);
        return ink.done();
    }

    private static List<Corner> glow(TarrMesh.Frame f) {
        Ink ink = new Ink();
        new TarrMesh.Face(f).emitGlow(STILL, ink);
        return ink.done();
    }

    @Test
    void everyMomentIsWhole() {
        for (int detail = 0; detail < 4; detail++) for (float bite : new float[]{0, 0.003F, 0.2F, 0.5F, 0.8F, 1}) for (float t = 0; t < 9; t += 0.37F) {
            TarrMesh.Frame f = frame(t, bite, detail);
            for (List<Corner> part : List.of(body(f), solid(f), glow(f))) for (Corner c : part) {
                String when = "t " + t + ", bite " + bite + ", detail " + detail + ": " + c;
                assertTrue(Float.isFinite(c.x + c.y + c.z + c.u + c.v), when);
                assertTrue(Math.abs(c.x) < 13 && c.y > -1.5F && c.y < 18 && Math.abs(c.z) < 14, "far from the body at " + when);
            }
        }
    }

    @Test
    void asFewFacesAsPlanned() {
        assertEquals(List.of(384, 240, 152), counts(frame(1.5F, 0, 0)));
        assertEquals(List.of(384, 240, 152), counts(frame(1.5F, 0, 2)));
        List<Integer> far = counts(frame(1.5F, 0, 3));
        assertEquals(96, far.get(0));
        assertTrue(far.get(1) + far.get(2) < 150, "far off: " + far);
        assertEquals(384, counts(frame(1.5F, 0.6F, 3)).get(0), "the torn mouth needs the fine body, even far off");
    }

    private static List<Integer> counts(TarrMesh.Frame f) {
        return List.of(body(f).size() / 4, solid(f).size() / 4, glow(f).size() / 4);
    }

    /** Seen from outside every quad runs counter-clockwise: the game does not draw the back of the light round the face. That light crosses itself in the notches between the teeth. */
    @Test
    void everythingFacesOutwards() {
        for (int detail : new int[]{0, 3}) for (float t = 0; t < 4.6F; t += 0.23F) {
            TarrMesh.Frame f = frame(t, 0, detail);
            assertEquals(0, inwards(body(f)), "skin at t " + t + ", detail " + detail);
            assertEquals(0, inwards(solid(f)), "face at t " + t + ", detail " + detail);
            List<Corner> light = glow(f);
            assertTrue(inwards(light) * 20 < light.size() / 4, "light at t " + t + ", detail " + detail + ": " + inwards(light));
        }
    }

    private static int inwards(List<Corner> part) {
        int found = 0;
        for (int q = 0; q < part.size(); q += 4) {
            double[] n = normal(part, q);
            Corner a = part.get(q);
            if (n[0] * (a.x - 0.4) + n[1] * (a.y - 5) + n[2] * a.z < -0.002) found++;
        }
        return found;
    }

    private static double[] normal(List<Corner> part, int q) {
        Corner a = part.get(q), b = part.get(q + 1), c = part.get(q + 2), d = part.get(q + 3);
        double ux = c.x - a.x, uy = c.y - a.y, uz = c.z - a.z, vx = d.x - b.x, vy = d.y - b.y, vz = d.z - b.z;
        return new double[]{uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx};
    }

    /** The mouth and the eyes lie a little off the skin's flat faces everywhere: under them they would show holes, on them they would flicker. */
    @Test
    void theFaceLiesOnTheSkin() {
        for (int detail : new int[]{0, 3}) for (float t = 0; t < 4.6F; t += 0.31F) {
            TarrMesh.Frame f = frame(t, 0, detail);
            for (List<Corner> part : List.of(solid(f), glow(f))) liesOn(body(f), part, "t " + t + ", detail " + detail + (part.size() > 700 ? ", face" : ", light"));
        }
    }

    /** While it bites as well, for the eyes and the light round them: the torn skin is bent sharply there, and black holes in the eyes were seen in the game. */
    @Test
    void theEyesStayWholeWhileItBites() {
        for (float bite : new float[]{0.1F, 0.3F, 0.5F, 0.65F, 0.8F, 0.9F, 1}) for (float t = 0; t < 4.6F; t += 0.47F) {
            TarrMesh.Frame f = frame(t, bite, 0);
            List<Corner> skin = body(f), face = solid(f), light = glow(f);
            liesOn(skin, face.subList(176 * 4, 240 * 4), "t " + t + ", bite " + bite + ", eyes");
            liesOn(skin, light.subList(96 * 4, 128 * 4), "t " + t + ", bite " + bite + ", light of the eyes");
        }
    }

    private static void liesOn(List<Corner> skin, List<Corner> part, String what) {
        for (int q = 0; q < part.size(); q += 4) for (float[] w : WHERE) {
            double x = 0, y = 0, z = 0;
            for (int c = 0; c < 4; c++) {
                Corner k = part.get(q + c);
                x += k.x * w[c];
                y += k.y * w[c];
                z += k.z * w[c];
            }
            double off = offSkin(skin, x, y, z);
            assertTrue(off > 0.012, String.format("%s: quad %d lies %.3f px off the skin at %.2f %.2f %.2f", what, q / 4, off, x, y, z));
        }
    }

    /** The corners of a quad, its middle and the middles of its edges. */
    private static final float[][] WHERE = {{1, 0, 0, 0}, {0, 1, 0, 0}, {0, 0, 1, 0}, {0, 0, 0, 1}, {0.25F, 0.25F, 0.25F, 0.25F}, {0.5F, 0.5F, 0, 0}, {0, 0.5F, 0.5F, 0}, {0, 0, 0.5F, 0.5F}, {0.5F, 0, 0, 0.5F}};

    /** How far beyond the skin a place lies, seen from the body's middle (px). */
    private static double offSkin(List<Corner> skin, double x, double y, double z) {
        double mx = 0.4, my = 5, mz = 0, dx = x - mx, dy = y - my, dz = z - mz, far = Math.sqrt(dx * dx + dy * dy + dz * dz), hit = 0;
        for (int q = 0; q < skin.size(); q += 4) for (int half = 0; half < 2; half++) {
            Corner a = skin.get(q), b = skin.get(q + 1 + half), c = skin.get(q + 2 + half);
            double e1x = b.x - a.x, e1y = b.y - a.y, e1z = b.z - a.z, e2x = c.x - a.x, e2y = c.y - a.y, e2z = c.z - a.z;
            double px = dy * e2z - dz * e2y, py = dz * e2x - dx * e2z, pz = dx * e2y - dy * e2x, det = e1x * px + e1y * py + e1z * pz;
            if (Math.abs(det) < 1.0E-9) continue;
            double tx = mx - a.x, ty = my - a.y, tz = mz - a.z, u = (tx * px + ty * py + tz * pz) / det;
            double qx = ty * e1z - tz * e1y, qy = tz * e1x - tx * e1z, qz = tx * e1y - ty * e1x, v = (dx * qx + dy * qy + dz * qz) / det;
            if (u < -1.0E-6 || v < -1.0E-6 || u + v > 1 + 1.0E-6) continue;
            hit = Math.max(hit, (e2x * qx + e2y * qy + e2z * qz) / det);
        }
        assertTrue(hit > 0, "no skin in the direction of " + x + " " + y + " " + z);
        return (1 - hit) * far;
    }

    /** Its four looks take turns, and none jumps into the next. */
    @Test
    void theLooksFlowIntoOneAnother() {
        float step = 0.02F, most = 0;
        List<Corner> last = null;
        for (float t = 0; t < 4.5F; t += step) {
            List<Corner> now = solid(frame(t, 0, 0));
            if (last != null) for (int i = 0; i < now.size(); i++) most = Math.max(most, away(now.get(i), last.get(i)));
            last = now;
        }
        assertTrue(most < 0.9F, "a corner of the face goes " + most + " px in a fiftieth of a second");
        assertTrue(away(solid(frame(0.2F, 0, 0)).get(400), solid(frame(1.3F, 0, 0)).get(400)) + away(solid(frame(0.2F, 0, 0)).get(80), solid(frame(1.3F, 0, 0)).get(80)) > 0.2F, "the first two looks are the same");
    }

    private static float away(Corner a, Corner b) {
        return (float) Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z));
    }

    /** Biting, the mouth opens wider and wider, and without a jump at its beginning. */
    @Test
    void theBiteOpensTheMouth() {
        float before = 0;
        for (float bite : new float[]{0, 0.25F, 0.5F, 0.75F, 1}) {
            float high = mouth(frame(1.3F, bite, 0));
            assertTrue(high > before, "bite " + bite + ": " + high + " px after " + before);
            before = high;
        }
        List<Corner> shut = solid(frame(1.3F, 0, 0)), first = solid(frame(1.3F, 0.02F, 0));
        for (int i = 0; i < shut.size(); i++) assertTrue(away(shut.get(i), first.get(i)) < 0.9F, "corner " + i + " jumps by " + away(shut.get(i), first.get(i)));
    }

    /** From the lower to the upper lip in the middle of the mouth. */
    private static float mouth(TarrMesh.Frame f) {
        List<Corner> c = solid(f);
        int middle = 22 * 4;
        return away(c.get(middle + 1), c.get(3 * 44 * 4 + middle));
    }

    /** The edge it has at night lies half a pixel off the skin, all round it, strong where the skin turns away and hardly there in the middle; as on the other slimes. */
    @Test
    void theNightEdgeFollowsTheSkin() {
        for (int detail : new int[]{0, 3}) for (float bite : new float[]{0, 0.6F, 1}) {
            TarrMesh.Frame f = frame(2.2F, bite, detail);
            Ink ink = new Ink();
            TarrMesh.emitRim(STILL, ink, f, 0, 0, -1, 0.5F, new float[]{0.6F, 0.6F, 1});
            List<Corner> edge = ink.done(), skin = body(f);
            assertEquals(skin.size(), edge.size());
            int least = 255, most = 0;
            for (int i = 0; i < edge.size(); i++) {
                assertEquals(0.5F, away(edge.get(i), skin.get(i)), 0.01F, "corner " + i + ", bite " + bite);
                least = Math.min(least, edge.get(i).colour >>> 24);
                most = Math.max(most, edge.get(i).colour >>> 24);
            }
            assertTrue(least < 20 && most > 100 && most < 145, "bite " + bite + ", detail " + detail + ": alpha " + least + " to " + most);
            if (bite == 0) assertEquals(0, inwards(edge));
        }
    }

    @Test
    void fartherOffItIsCoarserAndDoesNotFlickerBetweenTheTwo() {
        assertEquals(0, TarrMesh.detail(3, 0));
        assertEquals(1, TarrMesh.detail(9, 0));
        assertEquals(2, TarrMesh.detail(20, 0));
        assertEquals(3, TarrMesh.detail(27, 0));
        assertEquals(3, TarrMesh.detail(25.5, 3), "just back over the edge: as before");
        assertEquals(2, TarrMesh.detail(24.5, 3));
    }

    @Test
    void theSkinIsDarkAndHasItsSmallerCopies() throws Exception {
        int wide = 512;
        for (String size : new String[]{"", "_half", "_quarter"}) {
            String file = "/assets/mcslime/textures/entity/slime/tarr_skin" + size + ".png";
            BufferedImage im;
            try (InputStream in = TarrMeshTest.class.getResourceAsStream(file)) {
                assertNotNull(in, file);
                im = ImageIO.read(in);
            }
            assertEquals(wide, im.getWidth());
            assertEquals(wide / 2, im.getHeight());
            long sum = 0;
            for (int y = 0; y < im.getHeight(); y++) for (int x = 0; x < im.getWidth(); x++) {
                int c = im.getRGB(x, y);
                assertEquals(255, c >>> 24, "a hole in " + file);
                sum += Math.max(c >> 16 & 255, Math.max(c >> 8 & 255, c & 255));
            }
            float bright = sum / (float) (wide * wide / 2);
            assertTrue(bright > 15 && bright < 60, file + ": " + bright);
            wide /= 2;
        }
    }
}
