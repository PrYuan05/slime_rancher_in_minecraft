package com.pryuan.mcslime.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Labyrinth has one set of metal colours: docs/art_spec_v7/labyrinth/materials.json names every metal, its ramps, and which texture is which metal.
 * A texture that uses another metal's colours, or a new one that is not in the table, fails here. The same check without the game, with hints:
 * {@code python -X utf8 docs/art_spec_v7/labyrinth/materials.py}.
 */
class LabyrinthMaterialsTest {
    /** How far from a ramp a colour may lie (Lab), how many % of a picture may lie further, and how much metal makes a picture need a row. As in materials.py. */
    private static final double NEAR = 4, FEW = 0.5, MANY = 5;
    /** What a lamp does to the metal round it, at its brightest. */
    private static final double[] LAMP = {0.05, -0.03, -0.15};
    private static final Pattern SHADE = Pattern.compile("_shade(\\d\\d)$");

    private static final Path ROOT = root();
    private static final Path HOME = ROOT.resolve("docs/art_spec_v7/labyrinth");
    private static final Path TEXTURES = ROOT.resolve("src/main/resources/assets/mcslime/textures");
    private static final JsonObject DATA = read();

    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
        throw new IllegalStateException("project folder not found");
    }

    private static JsonObject read() {
        try {
            return JsonParser.parseString(Files.readString(HOME.resolve("materials.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------------------------------------ colours
    private static double[] lab(double r, double g, double b) {
        double[] c = {r / 255, g / 255, b / 255};
        for (int i = 0; i < 3; i++) c[i] = c[i] > 0.04045 ? Math.pow((c[i] + 0.055) / 1.055, 2.4) : c[i] / 12.92;
        double[] x = {(c[0] * 0.4124 + c[1] * 0.3576 + c[2] * 0.1805) / 0.9505, c[0] * 0.2126 + c[1] * 0.7152 + c[2] * 0.0722, (c[0] * 0.0193 + c[1] * 0.1192 + c[2] * 0.9505) / 1.089};
        for (int i = 0; i < 3; i++) x[i] = x[i] > 0.008856 ? Math.cbrt(x[i]) : 7.787 * x[i] + 16 / 116.0;
        return new double[]{116 * x[1] - 16, 500 * (x[0] - x[1]), 200 * (x[1] - x[2])};
    }

    /** Warm, neither grey nor nearly black nor white: what bronze, brass and copper look like. */
    private static boolean metal(double[] p) {
        double chroma = Math.hypot(p[1], p[2]), hue = (Math.toDegrees(Math.atan2(p[2], p[1])) + 360) % 360;
        return hue >= 28 && hue <= 88 && chroma >= 14 && p[0] >= 18 && p[0] <= 92;
    }

    /** The distance to the line through a ramp's tones. */
    private static double away(double[] p, double[][] ramp) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < ramp.length; i++) {
            double[] a = ramp[i], b = ramp[Math.min(i + 1, ramp.length - 1)];
            double dot = 0, len = 0, d = 0;
            for (int k = 0; k < 3; k++) {
                dot += (p[k] - a[k]) * (b[k] - a[k]);
                len += (b[k] - a[k]) * (b[k] - a[k]);
            }
            double t = len < 1e-9 ? 0 : Math.clamp(dot / len, 0, 1);
            for (int k = 0; k < 3; k++) d += Math.pow(p[k] - a[k] - t * (b[k] - a[k]), 2);
            best = Math.min(best, Math.sqrt(d));
        }
        return best;
    }

    private static double[][] rgb(String hexes) {
        String[] h = hexes.trim().split("\\s+");
        double[][] out = new double[h.length][];
        for (int i = 0; i < h.length; i++) {
            int v = Integer.parseInt(h[i].substring(1), 16);
            out[i] = new double[]{v >> 16, v >> 8 & 255, v & 255};
        }
        return out;
    }

    private static double[][] ramp(String name) {
        JsonElement r = DATA.getAsJsonObject("ramps").get(name);
        assertNotNull(r, "materials.json has no ramp " + name);
        return rgb(r.getAsJsonObject().get("tones").getAsString());
    }

    private static double[][] lab(double[][] rgb) {
        double[][] out = new double[rgb.length][];
        for (int i = 0; i < rgb.length; i++) out[i] = lab(rgb[i][0], rgb[i][1], rgb[i][2]);
        return out;
    }

    // ------------------------------------------------------------------------------------------------ the table
    private static String of(JsonObject row, String key) {
        return row.has(key) ? row.get(key).getAsString() : "";
    }

    private static String[] words(String s) {
        return s.isBlank() ? new String[0] : s.trim().split("\\s+");
    }

    private static boolean fits(String name, String pattern) {
        return name.matches(Pattern.quote(pattern).replace("*", "\\E.*\\Q"));
    }

    private static JsonObject rowOf(String name) {
        for (JsonElement e : DATA.getAsJsonArray("textures"))
            for (String p : words(of(e.getAsJsonObject(), "textures")))
                if (fits(name, p)) return e.getAsJsonObject();
        return null;
    }

    /** Every line of colours a texture may use: its ramps, those ramps in its own lamp's light or under a thin skin of verdigris, and what else is in the picture. */
    private static List<double[][]> allowed(JsonObject row) {
        List<double[][]> out = new ArrayList<>();
        for (String n : words(of(row, "ramps"))) out.add(ramp(n));
        if (row.has("lamp"))
            for (double[][] r : List.copyOf(out))
                for (int k = 1; k <= 3; k++) {
                    double[][] lit = new double[r.length][3];
                    for (int i = 0; i < r.length; i++) for (int c = 0; c < 3; c++) lit[i][c] = Math.min(255, r[i][c] * (1 + LAMP[c] * k / 3));
                    out.add(lit);
                }
        if (row.has("thin")) {
            double[][] skin = ramp(of(row, "thin"));
            for (double[][] r : List.copyOf(out))
                for (double k : new double[]{0.25, 0.5, 0.75}) {
                    double[][] mixed = new double[r.length][3];
                    for (int i = 0; i < r.length; i++) {
                        double at = r.length == 1 ? 0 : (skin.length - 1.0) * i / (r.length - 1);
                        int j = Math.min((int) at, skin.length - 1), j1 = Math.min(j + 1, skin.length - 1);
                        for (int c = 0; c < 3; c++) {
                            double green = skin[j][c] + (at - j) * (skin[j1][c] - skin[j][c]);
                            mixed[i][c] = r[i][c] + (green - r[i][c]) * k;
                        }
                    }
                    out.add(mixed);
                }
            out.add(skin);
        }
        for (String line : of(row, "with").split("\\|")) if (!line.isBlank()) out.add(rgb(line));
        out.replaceAll(LabyrinthMaterialsTest::lab);
        return out;
    }

    /** What is wrong with a picture, or null. */
    private static String look(String name, BufferedImage picture, JsonObject row) {
        Matcher shade = SHADE.matcher(name);
        double light = shade.find() ? Integer.parseInt(shade.group(1)) / 100.0 : 1;
        Map<Integer, Integer> colours = new HashMap<>();
        int all = 0;
        for (int y = 0; y < picture.getHeight(); y++)
            for (int x = 0; x < picture.getWidth(); x++) {
                int c = picture.getRGB(x, y);
                if (c >>> 24 <= 40) continue;
                colours.merge(c & 0xffffff, 1, Integer::sum);
                all++;
            }
        List<double[][]> lines = row == null || of(row, "ramps").isEmpty() ? List.of() : allowed(row);
        boolean whole = row != null && row.has("whole");
        int warm = 0, off = 0, most = 0;
        String worst = "";
        for (var e : colours.entrySet()) {
            double[] c = new double[3];
            for (int k = 0; k < 3; k++) c[k] = Math.min(255, Math.rint((e.getKey() >> 16 - 8 * k & 255) / light));
            double[] p = lab(c[0], c[1], c[2]);
            boolean m = metal(p);
            if (m) warm += e.getValue();
            if (!m && !whole || lines.isEmpty() || lines.stream().anyMatch(l -> away(p, l) <= NEAR)) continue;
            off += e.getValue();
            if (e.getValue() > most) {
                most = e.getValue();
                worst = String.format(Locale.ROOT, "#%02x%02x%02x", (int) c[0], (int) c[1], (int) c[2]);
            }
        }
        if (row == null) return 100.0 * warm > MANY * all ? name + ": " + 100 * warm / all + "% metal, and no row in materials.json" : null;
        return 100.0 * off > (row.has("few") ? row.get("few").getAsDouble() : FEW) * all ? name + ": " + Math.max(1, 100 * off / all) + "% is not on " + of(row, "ramps") + ", most of it " + worst : null;
    }

    private static List<Path> watched() throws IOException {
        String[] prefixes = words(DATA.get("watch").getAsString());
        List<Path> out = new ArrayList<>();
        for (String kind : new String[]{"block", "item"})
            try (var list = Files.list(TEXTURES.resolve(kind))) {
                list.filter(f -> f.toString().endsWith(".png") && List.of(prefixes).stream().anyMatch(p -> f.getFileName().toString().startsWith(p))).sorted().forEach(out::add);
            }
        return out;
    }

    private static String nameOf(Path f) {
        String n = f.getFileName().toString().replace(".png", "");
        return f.getParent().endsWith("item") ? "item/" + n : n;
    }

    // ------------------------------------------------------------------------------------------------ the tests
    @Test
    void everyMetalTextureUsesItsOwnRamp() throws IOException {
        List<String> wrong = new ArrayList<>();
        List<Path> files = watched();
        for (Path f : files) {
            String w = look(nameOf(f), ImageIO.read(f.toFile()), rowOf(nameOf(f)));
            if (w != null) wrong.add(w);
        }
        assertTrue(files.size() > 400, "only " + files.size() + " textures found");
        assertTrue(wrong.isEmpty(), "Take the colours from materials.py, or add the new texture to materials.json (docs/art_spec_v7/labyrinth):\n" + String.join("\n", wrong));
    }

    /** A row may name textures of a branch that is not merged yet: it says so under "later". */
    @Test
    void theTableNamesTexturesThatExist() throws IOException {
        List<String> names = watched().stream().map(LabyrinthMaterialsTest::nameOf).toList(), missing = new ArrayList<>();
        for (JsonElement e : DATA.getAsJsonArray("textures"))
            for (String p : words(of(e.getAsJsonObject(), "textures")))
                if (!e.getAsJsonObject().has("later") && names.stream().noneMatch(n -> fits(n, p))) missing.add(p);
        assertEquals(List.of(), missing, "materials.json names textures that do not exist");
    }

    /** The page people read is written from the same file: materials.py --table. */
    @Test
    void thePageHasEveryRampAndRow() throws IOException {
        String page = Files.readString(HOME.resolve("MATERIALS.md"));
        List<String> missing = new ArrayList<>();
        for (var e : DATA.getAsJsonObject("ramps").entrySet())
            if (!page.contains("| `" + e.getKey() + "` |") || !page.contains(of(e.getValue().getAsJsonObject(), "tones").replace("#", ""))) missing.add(e.getKey());
        for (JsonElement e : DATA.getAsJsonArray("textures"))
            if (!page.contains("| " + of(e.getAsJsonObject(), "what") + " |")) missing.add(of(e.getAsJsonObject(), "what"));
        assertEquals(List.of(), missing, "run python -X utf8 docs/art_spec_v7/labyrinth/materials.py --table");
    }

    /** The check itself: the rose copper of before is found on a bronze thing, and so is a new metal thing nobody wrote down. */
    @Test
    void aWrongMetalIsFound() {
        JsonObject gate = rowOf("labyrinth_copper_gate");
        assertNotNull(gate);
        assertNull(look("labyrinth_copper_gate", plain("bronze_kit"), gate));
        assertNotNull(look("labyrinth_copper_gate", plain("rose"), gate));
        assertNotNull(look("labyrinth_copper_gate", plain("brass"), gate));
        assertNull(rowOf("labyrinth_something_new"));
        assertNotNull(look("labyrinth_something_new", plain("bronze"), null));
        assertNull(look("labyrinth_something_new", plain("pale_stone"), null));
    }

    /** A picture with one column for each tone of a ramp. */
    private static BufferedImage plain(String ramp) {
        double[][] c = ramp(ramp);
        BufferedImage out = new BufferedImage(c.length, 1, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < c.length; x++) out.setRGB(x, 0, 255 << 24 | (int) c[x][0] << 16 | (int) c[x][1] << 8 | (int) c[x][2]);
        return out;
    }
}
