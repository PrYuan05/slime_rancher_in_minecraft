package com.pryuan.mcslime.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 水工廠圓弧內壁：建築檔裡記的是零件編號，所以編號不能重排。每一棟用到它的建築都對一次位置和半徑。 */
class LabyrinthWaterworksLiningTest {
    private static final String NAME = "labyrinth_waterworks_lining", ID = "mcslime:" + NAME;

    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
        throw new IllegalStateException("project folder not found");
    }

    /** 一個圓：軸上一點、軸的方向、半徑、沿軸從哪到哪（mod 座標，和 mechs.json 的 rounds 相同）。 */
    private record Round(String name, double[] at, double[] along, int run, double r, double from, double to, boolean half, double leg, boolean opening, double[] side, double[] up, JsonArray seen) {
        static Round of(JsonObject o) {
            double[] at = three(o.getAsJsonArray("at")), u = three(o.getAsJsonArray("along"));
            int run = "xyz".indexOf(o.get("run").getAsString());
            double[] side = {1, 0, 0}, up = {0, 0, 1};
            if (run != 1) {
                double n = Math.hypot(u[0], u[2]);
                side = new double[]{-u[2] / n, 0, u[0] / n};
                up = new double[]{side[1] * u[2] - side[2] * u[1], side[2] * u[0] - side[0] * u[2], side[0] * u[1] - side[1] * u[0]};
                if (up[1] < 0) up = new double[]{-up[0], -up[1], -up[2]};
            }
            JsonArray t = o.getAsJsonArray("t");
            return new Round(o.get("name").getAsString(), at, u, run, o.get("r").getAsDouble(), t.get(0).getAsDouble(), t.get(1).getAsDouble(),
                    o.get("half").getAsBoolean(), o.get("leg").getAsDouble(), o.get("solid").getAsString().equals("out"), side, up, o.getAsJsonArray("seen"));
        }

        /** 圓面在這裡有沒有露出來：seen 的一排是 [從, 到, 位元]，第 {@code i} 位是 3.75 + 7.5 i 度。 */
        boolean shows(double t, int i) {
            for (var e : seen) {
                JsonArray row = e.getAsJsonArray();
                if (t > row.get(0).getAsDouble() && t < row.get(1).getAsDouble()) return (Long.parseUnsignedLong(row.get(2).getAsString(), 16) >>> i & 1) != 0;
            }
            return false;
        }

        /** 離軸 {@code d}、角度 {@code deg}、軸向座標 {@code t} 的點。 */
        double[] point(double t, double deg, double d) {
            double a = Math.cos(Math.toRadians(deg)) * d, b = Math.sin(Math.toRadians(deg)) * d;
            double[] p = new double[3];
            for (int i = 0; i < 3; i++) p[i] = at[i] + side[i] * a + up[i] * b;
            double more = (t - p[run]) / along[run];
            for (int i = 0; i < 3; i++) p[i] += along[i] * more;
            return p;
        }

        boolean has(double[] p, double grow) {
            double a = 0, b = 0;
            for (int i = 0; i < 3; i++) {
                a += (p[i] - at[i]) * side[i];
                b += (p[i] - at[i]) * up[i];
            }
            double d = half && b < 0 ? Math.abs(a) + r - leg : Math.hypot(a, b);
            return p[run] > from - 1e-6 && p[run] < to + 1e-6 && d < r + grow;
        }
    }

    private static double[] three(JsonArray a) {
        return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    private static List<Integer> cell(double[] p) {
        return List.of((int) Math.floor(p[0]), (int) Math.floor(p[1]), (int) Math.floor(p[2]));
    }

    private static boolean solid(int part, double[] p) {
        int bit = 0;
        for (int i = 2; i >= 0; i--) bit = bit * 4 + (int) Math.floor((p[i] - Math.floor(p[i])) * 4);
        return (LabyrinthWaterworksLiningData.solid(part) >>> bit & 1) != 0;
    }

    /** 建築裡每一格圓弧零件的編號；沒用到就是空的。 */
    private static Map<List<Integer>, Integer> parts(CompoundTag tag, int[] origin) {
        var palette = tag.getListOrEmpty("palette");
        Map<Integer, Integer> part = new HashMap<>();
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag entry = palette.getCompoundOrEmpty(i);
            if (!ID.equals(entry.getStringOr("id", entry.getStringOr("Name", "")))) continue;
            CompoundTag properties = entry.contains("properties") ? entry.getCompoundOrEmpty("properties") : entry.getCompoundOrEmpty("Properties");
            part.put(i, Integer.parseInt(properties.getStringOr("part", "-1")));
        }
        Map<List<Integer>, Integer> out = new HashMap<>();
        if (part.isEmpty()) return out;
        var blocks = tag.getListOrEmpty("blocks");
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i);
            Integer n = part.get(block.getIntOr("state", -1));
            if (n == null) continue;
            var pos = block.getListOrEmpty("pos");
            out.put(List.of(origin[0] + pos.getIntOr(0, 0), origin[1] + pos.getIntOr(1, 0), origin[2] + pos.getIntOr(2, 0)), n);
        }
        return out;
    }

    /** 每棟建築：編號都在範圍內；圓的邊上都有零件，往裡 1/4 格是空的、往外 1/4 格是實心。有 seen 的圓只看露出來的地方。 */
    @Test
    void everyBuildingHasItsRoundsWhereItSays() throws IOException {
        List<Path> files;
        try (var list = Files.list(root().resolve("src/main/resources/data/mcslime/structure/sr2_bld"))) {
            files = list.filter(f -> f.toString().endsWith(".nbt")).sorted().toList();
        }
        int buildings = 0;
        for (Path f : files) {
            CompoundTag tag;
            try (var in = Files.newInputStream(f)) {
                tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            }
            if (parts(tag, new int[3]).isEmpty()) continue;
            buildings++;
            String name = f.getFileName().toString().replace(".nbt", "");
            JsonObject doc = JsonParser.parseString(Files.readString(f.resolveSibling(name + "_mechs.json"))).getAsJsonObject();
            assertTrue(doc.has("rounds"), name + "_mechs.json does not list its rounds");
            double[] o = three(doc.getAsJsonArray("origin_mod_y100"));
            Map<List<Integer>, Integer> cells = parts(tag, new int[]{(int) o[0], (int) o[1], (int) o[2]});
            cells.forEach((c, n) -> assertTrue(n >= 0 && n < LabyrinthWaterworksLiningData.COUNT, name + " " + c + " has part " + n + " of " + LabyrinthWaterworksLiningData.COUNT));
            List<Round> rounds = new ArrayList<>();
            doc.getAsJsonArray("rounds").forEach(e -> rounds.add(Round.of(e.getAsJsonObject())));
            List<String> wrong = new ArrayList<>();
            int looked = 0;
            for (Round r : rounds)
                for (double t = r.from + 0.125; t < r.to; t += 0.25)
                    for (int i = 0; i < (r.opening && r.seen == null ? 24 : 48); i++) {
                        if (r.seen != null && !r.shows(t, i)) continue;
                        for (double more = -0.25; more <= 0.25; more += 0.25) {
                            double[] p = r.point(t, 3.75 + 7.5 * i, r.r + more);
                            if (r.seen == null && rounds.stream().anyMatch(q -> q != r && q.has(p, 0.2))) continue;
                            looked++;
                            Integer n = cells.get(cell(p));
                            boolean fine = more == 0 ? !r.opening || n != null : n == null || solid(n, p) == (more > 0 == r.opening);
                            if (!fine) wrong.add(r.name + " " + more + " at " + cell(p) + " part " + n);
                        }
                    }
            assertTrue(looked > 200, name + ": only " + looked + " points looked at");
            assertTrue(wrong.isEmpty(), name + ": " + wrong.size() + " of " + looked + " points are not as its rounds say, e.g. " + wrong.stream().limit(5).toList());
        }
        assertTrue(buildings > 0, "no building uses " + ID);
    }

    /** 清單、模型、方塊狀態、碰撞箱是同一份，數目一樣；發光的零件就是模型裡有燈的零件，有玻璃的都算玻璃（有些只有鋼框）。 */
    @Test
    void theListTheModelsAndTheShapesAgree() throws IOException {
        List<String> lines = Files.readAllLines(root().resolve("scripts/sr2/ww_lining_parts.txt"));
        assertEquals(lines.size(), LabyrinthWaterworksLiningData.COUNT);
        assertEquals(lines.size(), lines.stream().distinct().count(), "a part twice in the list");
        Path assets = root().resolve("src/main/resources/assets/mcslime");
        // 方塊狀態檔不列清單，只寫模型名字的開頭（NumberedModelsDefinition）：列一萬六千種，遊戲每次開都要多花 13 秒
        JsonObject states = JsonParser.parseString(Files.readString(assets.resolve("blockstates/" + NAME + ".json"))).getAsJsonObject();
        assertEquals("mcslime:numbered", states.get("neoforge:definition_type").getAsString());
        assertEquals("part", states.get("property").getAsString());
        assertEquals("mcslime:block/" + NAME + "/p", states.get("models").getAsString());
        for (int n = 0; n < lines.size(); n++) {
            String[] word = lines.get(n).split(" ");
            assertEquals(Long.parseUnsignedLong(word[1], 16), LabyrinthWaterworksLiningData.solid(n), "shape of part " + n);
            assertEquals(Integer.parseInt(word[2]), LabyrinthWaterworksLiningData.kind(n), "kind of part " + n);
            assertTrue(Files.exists(assets.resolve("models/block/" + NAME + "/p" + n + ".json")), "no model for part " + n);
            String model = Files.readString(assets.resolve("models/block/" + NAME + "/p" + n + ".json"));
            // 亮的面：圓燈（天花板燈，或銅圈裡的蛙明燈）和管口的藍光（浮冰）
            boolean lit = Stream.of("labyrinth_ceiling_lamp", "ochre_froglight", "waterworks_lamp", "packed_ice").anyMatch(t -> model.contains("block/" + t));
            assertEquals(LabyrinthWaterworksLiningData.kind(n) == 2, lit, "part " + n + ": what has a lit face shines, nothing else does");
            assertTrue(LabyrinthWaterworksLiningData.kind(n) == 1 || !model.contains("light_blue_stained_glass"), "part " + n + " has glass in it but counts as stone");
        }
        try (var list = Files.list(assets.resolve("models/block/" + NAME))) {
            assertEquals(lines.size(), list.count(), "models no part uses");
        }
    }

    /** 斜放的零件：from、to 是整數 px，不開 rescale。圓壁燈和吊鏈是搬現成的模型（貼圖鍵 g_ 開頭），只要求大小是整數；天花板按鈕照搬地面圓按鈕，那個模型本來就有不是整數的零件，不在這裡查。 */
    @Test
    void piecesAreWholePixelsAndNeverRescaled() throws IOException {
        List<String> bad = new ArrayList<>();
        try (var list = Files.list(root().resolve("src/main/resources/assets/mcslime/models/block/" + NAME))) {
            for (Path f : list.toList()) {
                String text = Files.readString(f);
                assertFalse(text.contains("rescale"), f + " rescales");
                for (var e : JsonParser.parseString(text).getAsJsonObject().getAsJsonArray("elements")) {
                    double[] a = three(e.getAsJsonObject().getAsJsonArray("from")), b = three(e.getAsJsonObject().getAsJsonArray("to"));
                    boolean lamp = e.getAsJsonObject().get("faces").toString().contains("#g_");
                    if (e.getAsJsonObject().get("faces").toString().contains("#g_labyrinth_floor_button")) continue;
                    for (int i = 0; i < 3; i++) {
                        double size = b[i] - a[i];
                        if (lamp ? Math.abs(size - Math.rint(size)) > 0.002 : a[i] != Math.rint(a[i]) || b[i] != Math.rint(b[i])) bad.add(f.getFileName() + " " + e);
                    }
                }
            }
        }
        assertTrue(bad.isEmpty(), bad.size() + " pieces are not whole pixels, e.g. " + bad.stream().limit(3).toList());
    }
}
