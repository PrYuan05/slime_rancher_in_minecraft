package com.pryuan.mcslime.world.labyrinth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pipe fittings (cap, grate, wall flange, clamp, burst end, window) keep one model per cell, facing north, and every
 * other direction is the blockstate's x/y rotation of it (user 2026-12-18: one model and rotations). Through those
 * rotations each round ring must close all the way round in all six directions (no gap to see through).
 * (2026-12-18: when each direction had its own model, the ones on upright pipes had every bar turned the wrong way.)
 */
class PipeFittingModelsTest {
    private static final String[] DIRS = {"xn", "xp", "yn", "yp", "zn", "zp"};

    /** (kind, ring radius in px from the pipe's centre line, depth in px from the pipe end) that must be solid all round. */
    private static final Object[][] RINGS = {
            {"cap", 13.5, 1.5}, {"cap", 11.0, 4.0}, {"cap", 3.5, 8.5},
            {"grate", 13.5, 1.5},
            {"flange", 13.5, 8.0}, {"flange", 23.5, 1.5}, {"flange", 23.5, 4.0},
    };

    @Test
    void everyRingClosesInEveryDirection() throws Exception {
        List<String> gaps = new ArrayList<>();
        for (Object[] ring : RINGS) {
            String kind = (String) ring[0];
            double r = (Double) ring[1], depth = (Double) ring[2];
            for (String dir : DIRS) {
                char axis = dir.charAt(0);
                boolean positive = dir.charAt(1) == 'p';
                List<Placed> els = elements(kind, dir);
                int n = 96, miss = 0;
                for (int k = 0; k < n; k++) {
                    double th = 2 * Math.PI * (k + 0.5) / n;
                    double[] w = world(axis, r * Math.cos(th), r * Math.sin(th), positive ? depth : 16 - depth);
                    boolean hit = false;
                    for (Placed p : els) {
                        if (isPlate(p.element())) continue;
                        double[] local = unrotate(new double[]{w[0] - p.offset()[0], w[1] - p.offset()[1], w[2] - p.offset()[2]}, p.rx(), p.ry());
                        if (inside(p.element(), local)) { hit = true; break; }
                    }
                    if (!hit) miss++;
                }
                if (miss > 0) gaps.add(kind + "_" + dir + " r=" + r + " d=" + depth + ": " + miss + "/" + n);
            }
        }
        assertTrue(gaps.isEmpty(), "rings with gaps: " + gaps);
    }

    @Test
    void everyDirectionRotatesTheOneNorthModel() throws Exception {
        for (String kind : new String[]{"cap", "grate", "flange", "support", "burst", "port"}) {
            JsonObject variants = blockstate(kind);
            java.util.Set<String> used = new java.util.TreeSet<>(), north = new java.util.TreeSet<>();
            for (Map.Entry<String, JsonElement> v : variants.entrySet()) {
                JsonObject o = v.getValue().getAsJsonObject();
                String model = o.get("model").getAsString();
                if (!model.contains("pipe_fitting/" + kind + "_")) continue;             // empty cells and the plain pipe
                for (String k : o.keySet()) assertTrue(k.equals("model") || k.equals("x") || k.equals("y"), kind + " " + v.getKey() + " has " + k);
                String base = kind.equals("port") ? "pipe_fitting/port_z_" : "pipe_fitting/" + kind + "_zn_";
                assertTrue(model.contains(base), kind + " " + v.getKey() + " uses " + model + ", not a north model");
                used.add(model);
                boolean isNorth = kind.equals("port") ? v.getKey().contains("axis=z") : v.getKey().contains("axis=z") && v.getKey().contains("positive=false");
                if (isNorth) {
                    assertTrue(!o.has("x") && !o.has("y"), kind + " " + v.getKey() + ": the north model itself is turned");
                    north.add(model);
                }
            }
            assertTrue(!used.isEmpty(), "no " + kind + " models");
            assertEquals(north, used, kind + ": every direction uses the same models as north");
            for (String m : used) assertTrue(model(m.substring(m.indexOf(':') + 1).replace("block/", "")) != null, "missing model " + m);
        }
    }

    /** (kind, face texture, half its width in px, depth of the face in px): each round face drawn on a plate in front of its ring of bars. */
    private static final Object[][] PLATES = {
            {"cap", "cap_rim", 16, 3}, {"cap", "cap_body", 16, 7}, {"cap", "cap_boss", 16, 10},
            {"grate", "grate_rim", 16, 3},
            {"flange", "flange_collar", 16, 15}, {"flange", "flange_disc", 32, 3}, {"flange", "flange_rim", 32, 5},
    };

    /**
     * The face plate must reach at least as far out as the ring of bars behind it, in every direction: a ring poking out
     * past its face shows its open front from aside, a crack between face and side (user 2026-12-18).
     */
    @Test
    void everyFaceCoversItsSide() throws Exception {
        List<String> bad = new ArrayList<>();
        for (Object[] pl : PLATES) {
            String kind = (String) pl[0], name = (String) pl[1];
            int s = (Integer) pl[2], d = (Integer) pl[3];
            java.awt.image.BufferedImage img;
            try (InputStream in = PipeFittingModelsTest.class.getResourceAsStream("/assets/mcslime/textures/block/labyrinth_pipe_face_" + name + ".png")) {
                img = javax.imageio.ImageIO.read(in);
            }
            List<Placed> els = elements(kind, "zn");
            double worst = 0;
            for (int k = 0; k < 64; k++) {
                double th = 2 * Math.PI * (k + 0.5) / 64, plate = 0, side = 0;
                for (int i = 0; i < s * 30; i++) {
                    double r = i / 20.0, h = r * Math.cos(th), u = r * Math.sin(th);
                    int px = (int) Math.floor(h + s), py = (int) Math.floor(s - u);
                    if (px >= 0 && py >= 0 && px < 2 * s && py < 2 * s && (img.getRGB(px, py) >>> 24) != 0) plate = r;
                    double[] w = {h, u, 16 - (d - 0.5)};                       // the north model: x across, y up, the face toward -z
                    for (Placed p : els) {
                        if (isPlate(p.element())) continue;
                        if (inside(p.element(), new double[]{w[0] - p.offset()[0], w[1] - p.offset()[1], w[2] - p.offset()[2]})) { side = r; break; }
                    }
                }
                worst = Math.max(worst, side - plate);
            }
            if (worst > 1e-9) bad.add(kind + "/" + name + ": the side sticks out " + worst + " px");
        }
        assertTrue(bad.isEmpty(), "faces smaller than their sides: " + bad);
    }

    // ------------------------------------------------------------------ helpers

    private record Placed(JsonObject element, double[] offset, int rx, int ry) {}

    private static List<Placed> elements(String kind, String dir) throws Exception {
        char axis = dir.charAt(0);
        JsonObject variants = blockstate(kind);
        List<Placed> out = new ArrayList<>();
        int found = 0;
        for (int part = 0; part < 16; part++) {
            JsonObject v = variants.getAsJsonObject("axis=" + axis + ",part=" + part + ",positive=" + (dir.charAt(1) == 'p'));
            String name = v.get("model").getAsString();
            if (name.endsWith("/empty")) continue;
            JsonObject m = model(name.substring(name.indexOf(':') + 1).replace("block/", ""));
            assertTrue(m != null, "missing model " + name);
            found++;
            int a = part % 4, b = part / 4;
            double[] off = new double[3];
            char[] cross = cross(axis);
            off[idx(cross[0])] = (a - 2) * 16;
            off[idx(cross[1])] = (b - 2) * 16;
            int rx = v.has("x") ? v.get("x").getAsInt() : 0, ry = v.has("y") ? v.get("y").getAsInt() : 0;
            for (JsonElement e : m.getAsJsonArray("elements")) out.add(new Placed(e.getAsJsonObject(), off, rx, ry));
        }
        assertTrue(found > 0, "no models for " + kind + "_" + dir);
        return out;
    }

    private static JsonObject blockstate(String kind) throws Exception {
        try (InputStream in = PipeFittingModelsTest.class.getResourceAsStream("/assets/mcslime/blockstates/labyrinth_pipe_" + kind + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().getAsJsonObject("variants");
        }
    }

    /** Undo a blockstate rotation (x first, then y; x=90 turns north to down, y=90 north to east) about the block's centre. */
    private static double[] unrotate(double[] p, int rx, int ry) {
        double x = p[0] - 8, y = p[1] - 8, z = p[2] - 8;
        for (int k = 0; k < ((360 - ry) % 360) / 90; k++) { double nx = -z, nz = x; x = nx; z = nz; }
        for (int k = 0; k < ((360 - rx) % 360) / 90; k++) { double ny = z, nz = -y; y = ny; z = nz; }
        return new double[]{x + 8, y + 8, z + 8};
    }

    private static JsonObject model(String name) throws Exception {
        try (InputStream in = PipeFittingModelsTest.class.getResourceAsStream("/assets/mcslime/models/block/" + name + ".json")) {
            return in == null ? null : JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
        }
    }

    private static char[] cross(char axis) {
        return switch (axis) {
            case 'x' -> new char[]{'y', 'z'};
            case 'y' -> new char[]{'x', 'z'};
            default -> new char[]{'x', 'y'};
        };
    }

    private static int idx(char c) {
        return c - 'x';
    }

    /** A point given as (first cross axis, second cross axis, along the pipe) in world x, y, z. */
    private static double[] world(char axis, double c0, double c1, double along) {
        char[] cr = cross(axis);
        double[] w = new double[3];
        w[idx(cr[0])] = c0;
        w[idx(cr[1])] = c1;
        w[idx(axis)] = along;
        return w;
    }

    private static boolean isPlate(JsonObject e) {
        double[] f = vec(e.getAsJsonArray("from")), t = vec(e.getAsJsonArray("to"));
        return !e.has("rotation") && (t[0] <= f[0] || t[1] <= f[1] || t[2] <= f[2]);
    }

    /** Whether a point (model units) lies inside an element, undoing its rotation (26.3: right-handed, counter-clockwise). */
    private static boolean inside(JsonObject e, double[] p) {
        double[] q = p.clone();
        if (e.has("rotation")) {
            JsonObject r = e.getAsJsonObject("rotation");
            int ax = idx(r.get("axis").getAsString().charAt(0));
            double[] o = vec(r.getAsJsonArray("origin"));
            double t = Math.toRadians(-r.get("angle").getAsDouble());
            int i = ax == 0 ? 1 : ax == 1 ? 2 : 0, j = ax == 0 ? 2 : ax == 1 ? 0 : 1;
            double[] v = {q[0] - o[0], q[1] - o[1], q[2] - o[2]};
            double vi = v[i] * Math.cos(t) - v[j] * Math.sin(t), vj = v[i] * Math.sin(t) + v[j] * Math.cos(t);
            v[i] = vi;
            v[j] = vj;
            q = new double[]{v[0] + o[0], v[1] + o[1], v[2] + o[2]};
        }
        double[] f = vec(e.getAsJsonArray("from")), t = vec(e.getAsJsonArray("to"));
        for (int k = 0; k < 3; k++) if (q[k] < f[k] - 1e-6 || q[k] > t[k] + 1e-6) return false;
        return true;
    }

    private static double[] vec(JsonArray a) {
        return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }
}
