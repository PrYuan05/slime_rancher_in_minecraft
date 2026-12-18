package com.pryuan.mcslime.world.labyrinth;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No flicker (z-fighting) in the labyrinth's model sets (user 2026-12-18: no block may flicker): two faces of a model
 * that face the same way, lie in the same plane (within 0.16 px) and overlap on pixels both of them draw (a cut-out
 * texture's clear pixels draw nothing) fight for the same screen pixels. Rotated elements are turned into place first,
 * so a slanted bar lying along an upright one is caught too. Faces that face opposite ways never show together and pass,
 * and so do two faces painted with the same single-colour texture (the flat front every bar of a round part shares,
 * user 2026-12-18 "only paint the sides": same colour, same normal, same light, nothing to see flicker).
 */
class NoCoplanarFacesTest {
    /** Model folders (under models/block) checked here: every model in each. */
    private static final String[] FOLDERS = {"pipe_fitting", "shadow_plort_collector"};

    @Test
    void noCoplanarOverlappingFaces() throws Exception {
        List<String> bad = new ArrayList<>();
        int models = 0;
        for (String folder : FOLDERS) {
            // the folder on the classpath, else in the sources (the test classpath may hold resources in a jar)
            URL url = NoCoplanarFacesTest.class.getResource("/assets/mcslime/models/block/" + folder);
            Path dir = url != null && "file".equals(url.getProtocol()) ? Path.of(url.toURI())
                    : com.pryuan.mcslime.ModelReferencesTest.projectRoot().resolve("src/main/resources/assets/mcslime/models/block").resolve(folder);
            assertTrue(Files.isDirectory(dir), "no model folder " + folder + " (" + dir.toAbsolutePath() + ")");
            List<Path> files;
            try (Stream<Path> s = Files.list(dir)) {
                files = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
            }
            for (Path f : files) {
                JsonObject m;
                try (var r = Files.newBufferedReader(f)) { m = JsonParser.parseReader(r).getAsJsonObject(); }
                if (!m.has("elements")) continue;
                models++;
                for (String pair : overlaps(m)) bad.add(folder + "/" + f.getFileName() + ": " + pair);
            }
        }
        assertTrue(models > 0, "no models checked");
        assertTrue(bad.isEmpty(), bad.size() + " coplanar overlapping face pairs (flicker):\n" + String.join("\n", bad.subList(0, Math.min(40, bad.size()))));
    }

    // ------------------------------------------------------------------ the check

    private static final Map<String, double[]> NORMAL = Map.of(
            "north", new double[]{0, 0, -1}, "south", new double[]{0, 0, 1}, "east", new double[]{1, 0, 0},
            "west", new double[]{-1, 0, 0}, "up", new double[]{0, 1, 0}, "down", new double[]{0, -1, 0});
    private static final Map<String, BufferedImage> TEXTURES = new HashMap<>();
    private static final Map<BufferedImage, Boolean> UNIFORM = new HashMap<>();

    /** Every pixel the same colour (so its mipmaps are too). */
    private static boolean uniform(BufferedImage img) {
        return UNIFORM.computeIfAbsent(img, i -> {
            int c = i.getRGB(0, 0);
            for (int y = 0; y < i.getHeight(); y++) for (int x = 0; x < i.getWidth(); x++) if (i.getRGB(x, y) != c) return false;
            return true;
        });
    }

    /** One face of one element, turned into place. */
    private record Face(int element, String dir, double[][] quad, double[] n, double[] from, double[] to,
                        JsonObject rotation, double[] uv, BufferedImage img) {
        boolean draws(double[] p) {
            if (img == null || uv == null) return true;
            double[] l = rotate(p, rotation, true);
            double[] fr = frac(dir, from, to, l);
            double u = uv[0] + fr[0] * (uv[2] - uv[0]), v = uv[1] + fr[1] * (uv[3] - uv[1]);
            int px = Math.min(img.getWidth() - 1, Math.max(0, (int) Math.floor(u / 16 * img.getWidth())));
            int py = Math.min(img.getHeight() - 1, Math.max(0, (int) Math.floor(v / 16 * img.getHeight())));
            return (img.getRGB(px, py) >>> 24) != 0;
        }
    }

    static List<String> overlaps(JsonObject model) throws Exception {
        JsonObject textures = model.has("textures") ? model.getAsJsonObject("textures") : new JsonObject();
        List<Face> faces = new ArrayList<>();
        JsonArray els = model.getAsJsonArray("elements");
        for (int i = 0; i < els.size(); i++) {
            JsonObject e = els.get(i).getAsJsonObject();
            double[] f = vec(e.getAsJsonArray("from")), t = vec(e.getAsJsonArray("to"));
            JsonObject rot = e.has("rotation") ? e.getAsJsonObject("rotation") : null;
            for (Map.Entry<String, JsonElement> fe : e.getAsJsonObject("faces").entrySet()) {
                String d = fe.getKey();
                JsonObject fc = fe.getValue().getAsJsonObject();
                double[][] q = quad(f, t, d);
                for (int k = 0; k < 4; k++) q[k] = rotate(q[k], rot, false);
                double[] n = rotateDir(NORMAL.get(d), rot);
                double[] uv = fc.has("uv") ? vec(fc.getAsJsonArray("uv")) : null;
                faces.add(new Face(i, d, q, n, f, t, rot, uv, texture(textures, fc.get("texture").getAsString())));
            }
        }
        List<String> out = new ArrayList<>();
        for (int a = 0; a < faces.size(); a++) {
            Face A = faces.get(a);
            for (int b = a + 1; b < faces.size(); b++) {
                Face B = faces.get(b);
                if (A.element == B.element || dot(A.n, B.n) < 0.9999) continue;
                if (A.img != null && A.img == B.img && uniform(A.img)) continue;
                if (Math.abs(dot(sub(A.quad[0], B.quad[0]), A.n)) > 0.16) continue;
                if (overlapDrawn(A, B)) out.add("element " + A.element + " " + A.dir + " / element " + B.element + " " + B.dir);
            }
        }
        return out;
    }

    /** Sample the shared part of the two faces every 1/4 px: any point both draw is a flicker. */
    private static boolean overlapDrawn(Face A, Face B) {
        double[][] basis = basis(A.n);
        double off = dot(A.quad[0], A.n);
        double[][] pa = flat(A.quad, basis), pb = flat(B.quad, basis);
        double x0 = Math.max(min(pa, 0), min(pb, 0)), x1 = Math.min(max(pa, 0), max(pb, 0));
        double y0 = Math.max(min(pa, 1), min(pb, 1)), y1 = Math.min(max(pa, 1), max(pb, 1));
        if (x1 - x0 < 0.05 || y1 - y0 < 0.05) return false;
        for (double x = Math.floor(x0 * 4) / 4 + 0.125; x < x1; x += 0.25)
            for (double y = Math.floor(y0 * 4) / 4 + 0.125; y < y1; y += 0.25) {
                if (!inside(pa, x, y) || !inside(pb, x, y)) continue;
                double[] p = new double[3];
                for (int k = 0; k < 3; k++) p[k] = x * basis[0][k] + y * basis[1][k] + off * A.n[k];
                if (A.draws(p) && B.draws(p)) return true;
            }
        return false;
    }

    private static BufferedImage texture(JsonObject textures, String ref) throws Exception {
        String key = ref;
        for (int guard = 0; key.startsWith("#") && guard < 8; guard++) {
            JsonElement v = textures.get(key.substring(1));
            key = v == null ? "missing" : v.getAsString();
        }
        if (!key.startsWith("mcslime:")) return null;          // vanilla textures: treated as solid
        if (TEXTURES.containsKey(key)) return TEXTURES.get(key);
        BufferedImage img = null;
        try (InputStream in = NoCoplanarFacesTest.class.getResourceAsStream("/assets/mcslime/textures/" + key.substring(8) + ".png")) {
            if (in != null) img = ImageIO.read(in);
        }
        if (img == null) {   // the test classpath may not hold the resources: read the source file
            java.nio.file.Path p = com.pryuan.mcslime.ModelReferencesTest.projectRoot()
                    .resolve("src/main/resources/assets/mcslime/textures/" + key.substring(8) + ".png");
            if (java.nio.file.Files.isRegularFile(p)) img = ImageIO.read(p.toFile());
        }
        TEXTURES.put(key, img);
        return img;
    }

    // ------------------------------------------------------------------ geometry

    private static double[][] quad(double[] f, double[] t, String d) {
        double x0 = f[0], y0 = f[1], z0 = f[2], x1 = t[0], y1 = t[1], z1 = t[2];
        return switch (d) {
            case "north" -> new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}};
            case "south" -> new double[][]{{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
            case "west" -> new double[][]{{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}};
            case "east" -> new double[][]{{x1, y0, z0}, {x1, y0, z1}, {x1, y1, z1}, {x1, y1, z0}};
            case "down" -> new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}};
            default -> new double[][]{{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
        };
    }

    /** Where p lies across the face (0..1 along the texture's u and v), as in vanilla's face UV layout. */
    private static double[] frac(String d, double[] f, double[] t, double[] p) {
        double dx = Math.max(t[0] - f[0], 1e-9), dy = Math.max(t[1] - f[1], 1e-9), dz = Math.max(t[2] - f[2], 1e-9);
        return switch (d) {
            case "north" -> new double[]{(t[0] - p[0]) / dx, (t[1] - p[1]) / dy};
            case "south" -> new double[]{(p[0] - f[0]) / dx, (t[1] - p[1]) / dy};
            case "east" -> new double[]{(t[2] - p[2]) / dz, (t[1] - p[1]) / dy};
            case "west" -> new double[]{(p[2] - f[2]) / dz, (t[1] - p[1]) / dy};
            case "up" -> new double[]{(p[0] - f[0]) / dx, (p[2] - f[2]) / dz};
            default -> new double[]{(p[0] - f[0]) / dx, (t[2] - p[2]) / dz};
        };
    }

    /** 26.3 element rotation: one axis (right-hand, counter-clockwise), or x then y then z. */
    private static double[] rotate(double[] p, JsonObject r, boolean inverse) {
        if (r == null) return p;
        double[] o = r.has("origin") ? vec(r.getAsJsonArray("origin")) : new double[]{8, 8, 8};
        List<Object[]> steps = new ArrayList<>();
        if (r.has("axis")) steps.add(new Object[]{r.get("axis").getAsString(), r.get("angle").getAsDouble()});
        else for (String a : new String[]{"x", "y", "z"}) if (r.has(a)) steps.add(new Object[]{a, r.get(a).getAsDouble()});
        if (inverse) {
            List<Object[]> inv = new ArrayList<>();
            for (int i = steps.size() - 1; i >= 0; i--) inv.add(new Object[]{steps.get(i)[0], -(Double) steps.get(i)[1]});
            steps = inv;
        }
        double[] q = sub(p, o);
        for (Object[] s : steps) q = turn(q, (String) s[0], Math.toRadians((Double) s[1]));
        return new double[]{q[0] + o[0], q[1] + o[1], q[2] + o[2]};
    }

    private static double[] rotateDir(double[] v, JsonObject r) {
        if (r == null) return v;
        JsonObject z = r.deepCopy();
        JsonArray o = new JsonArray();
        o.add(0); o.add(0); o.add(0);
        z.add("origin", o);
        return rotate(v, z, false);
    }

    private static double[] turn(double[] p, String axis, double a) {
        double c = Math.cos(a), s = Math.sin(a), x = p[0], y = p[1], z = p[2];
        return switch (axis) {
            case "x" -> new double[]{x, y * c - z * s, y * s + z * c};
            case "y" -> new double[]{z * s + x * c, y, z * c - x * s};
            default -> new double[]{x * c - y * s, x * s + y * c, z};
        };
    }

    private static double[][] basis(double[] n) {
        double[] a = Math.abs(n[0]) < 0.9 ? new double[]{1, 0, 0} : new double[]{0, 1, 0};
        double[] u = norm(cross(a, n));
        return new double[][]{u, cross(n, u)};
    }

    private static double[][] flat(double[][] q, double[][] b) {
        double[][] out = new double[q.length][];
        for (int i = 0; i < q.length; i++) out[i] = new double[]{dot(q[i], b[0]), dot(q[i], b[1])};
        return out;
    }

    /** Inside a convex polygon, at least 0.05 px from every edge (faces that only touch along an edge pass). */
    private static boolean inside(double[][] P, double x, double y) {
        int sign = 0;
        for (int i = 0; i < P.length; i++) {
            double[] a = P[i], b = P[(i + 1) % P.length];
            double c = (b[0] - a[0]) * (y - a[1]) - (b[1] - a[1]) * (x - a[0]);
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (Math.abs(c) / Math.max(len, 1e-9) < 0.05) return false;
            int sg = c > 0 ? 1 : -1;
            if (sign == 0) sign = sg;
            else if (sg != sign) return false;
        }
        return true;
    }

    private static double min(double[][] P, int k) { double m = Double.MAX_VALUE; for (double[] p : P) m = Math.min(m, p[k]); return m; }
    private static double max(double[][] P, int k) { double m = -Double.MAX_VALUE; for (double[] p : P) m = Math.max(m, p[k]); return m; }
    private static double[] vec(JsonArray a) { double[] v = new double[a.size()]; for (int i = 0; i < v.length; i++) v[i] = a.get(i).getAsDouble(); return v; }
    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    private static double[] norm(double[] a) { double l = Math.sqrt(dot(a, a)); return new double[]{a[0] / l, a[1] / l, a[2] / l}; }
}
