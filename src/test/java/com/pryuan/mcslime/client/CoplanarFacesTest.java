package com.pryuan.mcslime.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No flicker (z-fighting) in models (the user: 「玻璃有很明顯重疊的閃爍」, 「做模型貼上材質時不要讓方塊會有閃爍的問題」):
 * within each set of models drawn together in one pose, no two faces lie in one plane (within 0.01 px) and overlap,
 * unless both are opaque, face the same way, sample the same single texel of the same texture (one colour, so they
 * cannot be told apart; paint that texel's whole 16 x 16 tile one colour so far-off mipmaps stay so too) and come from
 * models with {@code "ambientocclusion": false} (skill G-2). Translucent faces (a model whose name ends in {@code _glass}) never share a plane with
 * anything. Opaque faces back to back (opposite ways) are the hidden inner faces of touching boxes, culled.
 * <p>For any model: {@link #find(String...)} with the models drawn together (paths under {@code models/}, no
 * {@code .json}), e.g. {@code find("block/my_block")}. {@link #everyModelReport} runs every model on its own and only
 * prints what it finds (it does not fail: other areas' models are theirs to fix); add your own models to
 * {@link #oursHaveNone} to have them held to it.
 */
public class CoplanarFacesTest {
    private static final Path MODELS = root().resolve("src/main/resources/assets/mcslime/models");

    /** The project folder (the tests may run from below it), as AssetIntegrityTest finds it. */
    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
        return Path.of("").toAbsolutePath();
    }
    private static final double PLANE_EPS = 0.01 / 16, AREA_EPS = 1e-4;

    private record Face(String model, int el, String dir, double[][] pts, double[] n, double off, float[] uv, String tex, boolean glass, boolean noAo) {}

    /** The overlapping faces in one plane among these models drawn together ("model#element face / model#element face"). */
    public static List<String> find(String... models) throws IOException {
        List<Face> faces = new ArrayList<>();
        for (String m : models) faces.addAll(faces(m));
        List<String> bad = new ArrayList<>();
        check(faces, bad);
        return bad;
    }

    /** Every model with elements, each on its own: prints those with overlapping faces in one plane. */
    @Test
    void everyModelReport() throws IOException {
        List<String> hits = new ArrayList<>();
        try (var walk = Files.walk(MODELS)) {
            for (Path f : walk.filter(q -> q.toString().endsWith(".json")).sorted().toList()) {
                String m = MODELS.relativize(f).toString().replace('\\', '/').replaceAll("\\.json$", "");
                List<String> bad;
                try { bad = find(m); } catch (RuntimeException e) { continue; }
                if (!bad.isEmpty()) hits.add(m + " " + bad.size());
            }
        }
        System.out.println("COPLANAR_ALL " + hits.size() + " models: " + hits);
    }

    /** The lighting session's models: the water gates (brass and glass together, as drawn), the valves. */
    @Test
    void oursHaveNone() throws IOException {
        List<String> bad = new ArrayList<>();
        String[][] sets = {
                {"part/labyrinth_water_gate_upper", "part/labyrinth_water_gate_upper_glass", "part/labyrinth_water_gate_lower", "part/labyrinth_water_gate_lower_glass"},
                {"part/labyrinth_water_gate_upper_flip", "part/labyrinth_water_gate_upper_glass", "part/labyrinth_water_gate_lower_flip", "part/labyrinth_water_gate_lower_glass"},
                // not the round gate (labyrinth_water_disc*): the user set it aside (LabyrinthWaterGatePlacer.PLACE_ROUND),
                // and it is to be rebuilt on skill G-2's 16-gons before it is placed
                {"part/labyrinth_valve_wheel_hub"}, {"part/labyrinth_valve_wheel_arm"},
                {"block/pipe_valve/none"}, {"block/pipe_valve/xp"}, {"block/pipe_valve/xn"}, {"block/pipe_valve/zp"}, {"block/pipe_valve/zn"},
                {"item/labyrinth_pipe_valve"}};
        for (String[] set : sets) bad.addAll(find(set));
        bad.stream().limit(20).forEach(b -> System.out.println("COPLANAR " + b));
        Files.createDirectories(root().resolve("build"));
        Files.write(root().resolve("build/coplanar_ours.txt"), bad);   // the whole list
        assertTrue(bad.isEmpty(), bad.size() + " overlapping faces in one plane, e.g. " + bad.stream().limit(5).toList());
    }

    private static void check(List<Face> faces, List<String> bad) {
        // group by plane: the normal up to sign, then the offset along it
        faces.sort(Comparator.<Face>comparingDouble(f -> key(f.n())[0]).thenComparingDouble(f -> key(f.n())[1])
                .thenComparingDouble(f -> key(f.n())[2]).thenComparingDouble(f -> sgn(f.n()) * f.off()));
        for (int i = 0; i < faces.size(); i++) {
            Face a = faces.get(i);
            double[] ka = key(a.n());
            for (int j = i + 1; j < faces.size(); j++) {
                Face b = faces.get(j);
                double[] kb = key(b.n());
                if (!Arrays.equals(ka, kb)) break;
                if (sgn(b.n()) * b.off() - sgn(a.n()) * a.off() > PLANE_EPS) break;
                boolean same = dot(a.n(), b.n()) > 0;
                if (!a.glass() && !b.glass()) {
                    if (!same) continue;                                   // back to back: hidden, culled
                    // one colour (skill G-2: the same whole single-colour tile), and no ambient occlusion, which would
                    // shade overlapping faces of different sizes differently
                    if (a.tex().equals(b.tex()) && Arrays.equals(a.uv(), b.uv()) && texel(a.uv()) && a.noAo() && b.noAo()) continue;
                }
                if (overlap(a, b))
                    bad.add(a.model() + "#" + a.el() + " " + a.dir() + " / " + b.model() + "#" + b.el() + " " + b.dir());
            }
        }
    }

    /** One texel at most (a 16 x 16 texture's; on a larger one, a 1/16 of it at most: one colour where it is painted so). */
    private static boolean texel(float[] uv) {
        return uv[0] >= 0 && Math.abs(uv[2] - uv[0]) <= 1.0001F && Math.abs(uv[3] - uv[1]) <= 1.0001F;
    }

    private static double[] key(double[] n) {
        double s = sgn(n);
        return new double[]{Math.round(n[0] * s * 1000) / 1000.0, Math.round(n[1] * s * 1000) / 1000.0, Math.round(n[2] * s * 1000) / 1000.0};
    }

    private static double sgn(double[] n) {
        for (double c : n) if (Math.abs(c) > 1e-6) return Math.signum(c);
        return 1;
    }

    private static double dot(double[] a, double[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }

    /** Whether two convex faces in one plane overlap by more than a sliver (separating axes in the plane). */
    private static boolean overlap(Face a, Face b) {
        double[] n = a.n();
        double[] u = Math.abs(n[0]) < 0.9 ? new double[]{0, -n[2], n[1]} : new double[]{n[2], 0, -n[0]};
        double ul = Math.sqrt(dot(u, u)); u = new double[]{u[0] / ul, u[1] / ul, u[2] / ul};
        double[] v = {n[1] * u[2] - n[2] * u[1], n[2] * u[0] - n[0] * u[2], n[0] * u[1] - n[1] * u[0]};
        double[][] pa = flat(a.pts(), u, v), pb = flat(b.pts(), u, v);
        for (double[][] poly : new double[][][]{pa, pb})
            for (int i = 0; i < poly.length; i++) {
                double[] p = poly[i], q = poly[(i + 1) % poly.length];
                double ax = -(q[1] - p[1]), ay = q[0] - p[0];
                double l = Math.hypot(ax, ay);
                if (l < 1e-9) continue;
                ax /= l; ay /= l;
                double[] ra = range(pa, ax, ay), rb = range(pb, ax, ay);
                if (Math.min(ra[1], rb[1]) - Math.max(ra[0], rb[0]) < AREA_EPS) return false;
            }
        return true;
    }

    private static double[][] flat(double[][] pts, double[] u, double[] v) {
        double[][] o = new double[pts.length][];
        for (int i = 0; i < pts.length; i++) o[i] = new double[]{dot(pts[i], u), dot(pts[i], v)};
        return o;
    }

    private static double[] range(double[][] poly, double ax, double ay) {
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (double[] p : poly) { double d = p[0] * ax + p[1] * ay; lo = Math.min(lo, d); hi = Math.max(hi, d); }
        return new double[]{lo, hi};
    }

    private static List<Face> faces(String model) throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(MODELS.resolve(model + ".json"))).getAsJsonObject();
        List<Face> out = new ArrayList<>();
        boolean glass = model.endsWith("_glass");
        boolean noAo = root.has("ambientocclusion") && !root.get("ambientocclusion").getAsBoolean();
        JsonArray els = root.getAsJsonArray("elements");
        if (els == null) return out;
        for (int e = 0; e < els.size(); e++) {
            JsonObject el = els.get(e).getAsJsonObject();
            double[] f = vec(el.getAsJsonArray("from")), t = vec(el.getAsJsonArray("to"));
            double[][] rot = null; double[] org = null;
            if (el.has("rotation")) {
                JsonObject r = el.getAsJsonObject("rotation");
                org = vec(r.getAsJsonArray("origin"));
                if (r.has("axis")) rot = axis(r.get("axis").getAsString(), r.get("angle").getAsDouble());
                else rot = mul(axis("z", r.has("z") ? r.get("z").getAsDouble() : 0),            // R = Rz Ry Rx
                        mul(axis("y", r.has("y") ? r.get("y").getAsDouble() : 0), axis("x", r.has("x") ? r.get("x").getAsDouble() : 0)));
            }
            for (var fe : el.getAsJsonObject("faces").entrySet()) {
                String d = fe.getKey();
                double[][] p = corners(d, f, t);
                double[] n = switch (d) {
                    case "north" -> new double[]{0, 0, -1}; case "south" -> new double[]{0, 0, 1};
                    case "east" -> new double[]{1, 0, 0}; case "west" -> new double[]{-1, 0, 0};
                    case "up" -> new double[]{0, 1, 0}; default -> new double[]{0, -1, 0};
                };
                if (rot != null) {
                    for (int i = 0; i < 4; i++) p[i] = add(mul(rot, sub(p[i], org)), org);
                    n = mul(rot, n);
                }
                for (double[] q : p) for (int i = 0; i < 3; i++) q[i] /= 16.0;
                JsonObject fo = fe.getValue().getAsJsonObject();
                JsonArray uv = fo.getAsJsonArray("uv");
                float[] u = {-1, -1, -1, -1};                                   // no UV: the default, by position
                if (uv != null) for (int i = 0; i < 4; i++) u[i] = uv.get(i).getAsFloat();
                String tex = fo.has("texture") ? fo.get("texture").getAsString() : "";
                out.add(new Face(model, e, d, p, n, dot(n, p[0]), u, tex, glass, noAo));
            }
        }
        return out;
    }

    private static double[][] corners(String d, double[] f, double[] t) {
        return switch (d) {
            case "north" -> new double[][]{{f[0], f[1], f[2]}, {t[0], f[1], f[2]}, {t[0], t[1], f[2]}, {f[0], t[1], f[2]}};
            case "south" -> new double[][]{{f[0], f[1], t[2]}, {t[0], f[1], t[2]}, {t[0], t[1], t[2]}, {f[0], t[1], t[2]}};
            case "west" -> new double[][]{{f[0], f[1], f[2]}, {f[0], f[1], t[2]}, {f[0], t[1], t[2]}, {f[0], t[1], f[2]}};
            case "east" -> new double[][]{{t[0], f[1], f[2]}, {t[0], f[1], t[2]}, {t[0], t[1], t[2]}, {t[0], t[1], f[2]}};
            case "down" -> new double[][]{{f[0], f[1], f[2]}, {t[0], f[1], f[2]}, {t[0], f[1], t[2]}, {f[0], f[1], t[2]}};
            default -> new double[][]{{f[0], t[1], f[2]}, {t[0], t[1], f[2]}, {t[0], t[1], t[2]}, {f[0], t[1], t[2]}};
        };
    }

    private static double[] vec(JsonArray a) { return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()}; }
    private static double[] sub(double[] a, double[] b) { return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]}; }
    private static double[] add(double[] a, double[] b) { return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }
    private static double[] mul(double[][] m, double[] v) {
        return new double[]{dot(m[0], v), dot(m[1], v), dot(m[2], v)};
    }

    private static double[][] mul(double[][] a, double[][] b) {
        double[][] o = new double[3][3];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) o[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j];
        return o;
    }

    /** A right-handed turn of {@code deg} degrees about one axis (as block models turn). */
    private static double[][] axis(String ax, double deg) {
        double c = Math.cos(Math.toRadians(deg)), s = Math.sin(Math.toRadians(deg));
        return switch (ax) {
            case "x" -> new double[][]{{1, 0, 0}, {0, c, -s}, {0, s, c}};
            case "y" -> new double[][]{{c, 0, s}, {0, 1, 0}, {-s, 0, c}};
            default -> new double[][]{{c, -s, 0}, {s, c, 0}, {0, 0, 1}};
        };
    }
}
