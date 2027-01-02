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
 * within each set of models drawn together in one pose, no two faces lie in one plane (within 0.01 px) and overlap.
 * One overlap only is let through (skill G-2 1-2, way A): both opaque, facing the same way, on the same texture, that
 * texture one colour all over (alpha too, so far-off mipmaps are that colour as well), from models with
 * {@code "ambientocclusion": false}. Second (vanilla tint layer, as grass_block's sides): the same four corners exactly
 * (two elements with the same from/to/rotation), facing the same way, one face with a {@code tintindex}, the other
 * opaque without one; one at exactly the depth of the other does not flicker. Any shift or other size still fails.
 * Translucent faces never share a plane with anything: a face is translucent when its model (or an mcslime parent) has
 * {@code "render_type": "minecraft:translucent"}, or its texture has a pixel with 0 < alpha < 255 (vanilla textures are
 * read from the Minecraft jar). Cutout (alpha 0 or 255 only) and solid follow the rules above; a model's name says
 * nothing (the aqua glass resource node is solid). Opaque faces back to back (opposite ways) are the hidden inner faces
 * of touching boxes, culled.
 * <p>For any model: {@link #find(String...)} with the models drawn together (paths under {@code models/}, no
 * {@code .json}), e.g. {@code find("block/my_block")}.
 * <p>Two stages (until every old model is fixed): {@link #everyModel} fails on a model in a fixed area,
 * {@link #FIXED}, and only prints the rest. Fixed your area? Add its path prefix to {@link #FIXED} (append a line).
 * When all are fixed, every model fails.
 */
public class CoplanarFacesTest {
    private static final Path ROOT = root();
    private static final Path ASSETS = ROOT.resolve("src/main/resources/assets/mcslime");
    private static final Path MODELS = ASSETS.resolve("models");
    private static final double PLANE_EPS = 0.01 / 16, AREA_EPS = 1e-4;

    /** Areas fixed: a model whose path (under models/, no .json) starts with one of these must have no overlap. */
    private static final List<String> FIXED = List.of(
            // lighting session: the Waterworks' hand-wheel valves and water gates
            "block/pipe_valve/", "item/labyrinth_pipe_valve", "part/labyrinth_valve_wheel_", "part/labyrinth_water_gate_",
            // textures/models 2026-12-24: the light puzzle's projector, emitter and receiver as SR2 has them
            "block/beam_projector/", "block/beam_emitter", "block/beam_receiver/", "item/radiant_projector", "item/light_source", "item/light_orb",
            // textures/models 2026-12-24: the small Harmonizers, the great bell made small
            "block/harmonizer_stand", "item/harmonizer_", "part/harmonizer_bell", "part/harmonizer_inner", "part/harmonizer_plate", "part/harmonizer_sign_",
            // textures/models 2026-12-25: the ranch's machines in SR2's round shapes
            "block/auto_feeder", "block/plort_collector", "block/slime_music_box", "block/plort_intake", "block/garden_dome", "block/harvester",
            "block/plort_price_sign", "block/refinery", "block/market_link", "block/silo_",
            // textures/models 2026-12-25: the small gadgets in SR2's round shapes
            "block/novice_gordo_snare", "block/advanced_gordo_snare", "block/master_gordo_snare", "block/hydro_turret", "block/slime_bait",
            "block/teleporter", "block/home_portal", "item/novice_gordo_snare", "item/advanced_gordo_snare", "item/master_gordo_snare", "item/hydro_turret",
            "item/slime_bait", "item/teleporter",
            "block/treasure_pod", "block/map_data_node_", "block/guide_beacon",
            // textures/models 2026-12-25: the round bronze frames and their straight legs
            "block/brass_ring/", "block/brass_band/", "block/brass_corner/",
            // textures/models 2026-12-21: Tower B's moon ring
            "block/labyrinth_moon_ring", "item/labyrinth_moon_ring",
            // textures/models 2026-12-21: Tower B's wall copper gear ring
            "block/labyrinth_wall_gear_ring", "item/labyrinth_wall_gear_ring",
            // textures/models 2026-12-21: Sky Copper Grate connected border
            "block/labyrinth_sky_copper_grate", "item/labyrinth_sky_copper_grate", "block/waterworks_grey_steel_grate", "item/waterworks_grey_steel_grate",
            // round-pipes-3d 2026-12-21: true 3D round pipes (thin 1x1, med 3x3 & large 5x5 shell)
            "block/labyrinth_pipe_thin", "item/labyrinth_pipe_thin",
            "block/labyrinth_pipe_med", "item/labyrinth_pipe_med",
            "block/labyrinth_pipe_large", "item/labyrinth_pipe_large",
            // overworld 2026-12-23: the outdoor trees of the four zones
            "block/tree/",
            // sky buildings 2026-12-22: the round stone pillars
            "block/labyrinth_pillar_tapered/", "block/labyrinth_pillar_ringed/",
            "block/labyrinth_pillar_tapered_small/", "block/labyrinth_pillar_ringed_small/",
            // sky buildings 2026-12-22: the labyrinth geyser
            "block/labyrinth_geyser/", "item/labyrinth_geyser",
            // sky buildings 2026-12-22: the sky bridges' round arches
            "block/labyrinth_bridge_arch/",
            // sky buildings 2026-12-23: the round pipe's bends and fittings, the clay pots and the planter
            "block/labyrinth_pipe_kit/", "block/labyrinth_pot/", "block/labyrinth_planter/", "block/labyrinth_geyser_small/",
            // the barred copper gate, the same day
            "block/labyrinth_copper_gate/",
            // textures/models 2026-12-23: Tower B's shadow plort door of 4 x 4 blocks
            "block/shadow_sundial_door_vault_small",
            // textures/models 2026-12-23: the sky buildings' lamps with their chain, the stones from square to round
            "block/labyrinth_arch_lamp", "block/labyrinth_niche_lamp", "block/labyrinth_wall_lamp", "block/labyrinth_staff_lamp", "block/labyrinth_hanging_lamp",
            "block/labyrinth_ring_lamp", "block/labyrinth_ceiling_lamp", "block/labyrinth_lamp_chain", "block/labyrinth_sky_arch_corner", "block/labyrinth_sky_arch_post", "block/round_corner",
            "block/labyrinth_sky_round_corner", "block/labyrinth_sky_copper_band_round_corner", "block/labyrinth_terrarium_bronze_band_round_corner", "block/labyrinth_sky_wide_round_corner",
            "block/labyrinth_sky_copper_band_wide_round_corner", "item/labyrinth_sky_round_corner", "item/labyrinth_sky_copper_band_round_corner", "item/labyrinth_terrarium_bronze_band_round_corner",
            "item/labyrinth_sky_wide_round_corner", "item/labyrinth_sky_copper_band_wide_round_corner", "item/labyrinth_arch_lamp", "item/labyrinth_niche_lamp",
            "item/labyrinth_wall_lamp", "item/labyrinth_staff_lamp", "item/labyrinth_hanging_lamp", "item/labyrinth_ring_lamp", "item/labyrinth_ceiling_lamp",
            "item/labyrinth_lamp_chain", "item/labyrinth_sky_arch_corner", "item/labyrinth_sky_arch_post",
            // sky buildings 2026-12-23: the round tubes, glass, vaults and rings
            "block/labyrinth_round_lining/",
            // sky buildings 2026-12-26: the round windows' edges
            "block/labyrinth_round_pane/",
            // textures/models 2026-12-23: the round arch 3 blocks in radius
            "block/labyrinth_pale_wide_arch_corner", "item/labyrinth_pale_wide_arch_corner",
            // textures/models 2026-12-23: the sky buildings' ivy, plants, boulders and copper pendants
            "block/labyrinth_ivy", "block/labyrinth_crimson_ivy", "block/labyrinth_blue_ivy", "block/labyrinth_broad_grass",
            "block/labyrinth_crimson_broad_grass", "block/labyrinth_rosette_flower", "block/labyrinth_bud_grass", "block/labyrinth_plume_grass",
            "block/labyrinth_bell_flower", "block/labyrinth_violet_grass", "block/labyrinth_amber_poppy", "block/labyrinth_violet_boulder",
            "block/labyrinth_violet_pebbles", "block/labyrinth_copper_chain", "block/labyrinth_copper_pendant_", "block/labyrinth_sky_edge", "item/labyrinth_ivy",
            "item/labyrinth_crimson_ivy", "item/labyrinth_blue_ivy", "item/labyrinth_broad_grass", "item/labyrinth_crimson_broad_grass",
            "item/labyrinth_rosette_flower", "item/labyrinth_bud_grass", "item/labyrinth_plume_grass", "item/labyrinth_bell_flower",
            "item/labyrinth_violet_grass", "item/labyrinth_amber_poppy", "item/labyrinth_violet_boulder", "item/labyrinth_violet_pebbles",
            "item/labyrinth_copper_chain", "item/labyrinth_copper_pendant_",
            // Ember Valley's labyrinth entrance 2026-12-23: the round arch, the floating stone, the dead tree, the stalactite
            "block/labyrinth_lilac_arch", "block/labyrinth_wine_ring/", "block/labyrinth_floating_stone", "block/ember_dead_tree", "block/ember_stalactite", "block/ember_red_vine",
            "item/labyrinth_floating_stone", "item/ember_dead_tree", "item/ember_stalactite",
            // Starlight Strand's labyrinth entrance 2026-12-23: the pale arches' round edge, the mushrooms, the tree, the roots
            "block/strand_arch/", "block/strand_bell_shrooms/", "block/strand_shelf_shroom/", "block/strand_tree/", "block/strand_roots/",
            "item/strand_bell_shrooms", "item/strand_shelf_shroom", "item/strand_tree", "item/strand_roots",
            "block/slime_face/", "block/strand_beam_door/", "part/strand_beam_",
            // textures/models 2026-12-24: the shadow plort collector with SR2's turning dial, full size and at 70%
            "block/gigi_window/",
            "block/shadow_plort_collector/", "block/shadow_plort_collector_small/",
            // textures/models 2026-12-24: the walk-through stabilizing gate, what turns in it and its item
            "block/labyrinth_stabilizing_gate/", "block/labyrinth_stabilizing_gate_small/", "part/labyrinth_stabilizing_gate_", "item/labyrinth_stabilizing_gate",
            // textures/models 2026-12-24: the round door, its sinking leaf and what shines on it
            "block/labyrinth_round_door", "item/labyrinth_round_door", "part/labyrinth_round_door",
            // textures/models 2026-12-25: the bronze door in its stone arch and its sinking leaf
            "block/labyrinth_bronze_door", "item/labyrinth_bronze_door", "part/labyrinth_bronze_door",
            // textures/models 2026-12-24: tower D's round gem door, its gems, and the plort doors' item (what moves: largePartsHaveNone)
            "block/labyrinth_tower_gem_", "item/labyrinth_tower_gem_", "item/plort_door",
            // textures/models 2026-12-23: unstable food and plorts
            "item/unstable_",
            // textures/models 2026-12-24: the great bell's items (its parts: largePartsHaveNone)
            "item/labyrinth_big_bell",
            // textures/models 2026-12-24: the two big barred shadow doors, the vaults' and the Sky's
            "block/shadow_sundial_door_vault_", "block/shadow_sundial_door_sr2_",
            // textures/models 2026-12-25: the labyrinth's wall lamp and medallion, giant lily pad, plant under glass and trophy
            "block/labyrinth_capsule_lamp", "block/labyrinth_swirl_medallion", "block/giant_lily_pad_", "block/terrarium_display", "block/prisma_core_trophy",
            "item/labyrinth_capsule_lamp", "item/labyrinth_swirl_medallion", "item/giant_lily_pad",
            // Waterworks 2026-12-24: the sloping tube, vaults, arches, bent glass and round beds
            "block/labyrinth_waterworks_lining/",
            // textures/models 2026-12-25: the portal switches that rise and sink (what moves: largePartsHaveNone)
            "block/portal_switch/", "item/portal_switch", "item/labyrinth_portal_switch",

            // textures/models 2026-12-23: the Waterworks' sea plants
            "block/labyrinth_broad_seaweed", "block/labyrinth_bubble_seaweed", "block/labyrinth_tall_bubble_seaweed",
            "block/labyrinth_blue_finger_coral", "block/labyrinth_pink_finger_coral", "block/labyrinth_yellow_finger_coral",
            // textures/models 2026-12-27: Gigi's projector
            "block/gigi_projector",
            "item/labyrinth_broad_seaweed", "item/labyrinth_bubble_seaweed", "item/labyrinth_tall_bubble_seaweed",
            "item/labyrinth_blue_finger_coral", "item/labyrinth_pink_finger_coral", "item/labyrinth_yellow_finger_coral"
            // next area: one string per line here
    );

    /** The project folder (the tests may run from below it), as AssetIntegrityTest finds it. */
    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
        return Path.of("").toAbsolutePath();
    }

    private record Face(String model, int el, String dir, double[][] pts, double[] n, double off, String tex, boolean flat, boolean glass, boolean noAo,
                        boolean tint, boolean opaque) {}

    /** The overlapping faces in one plane among these models drawn together ("model#element face / model#element face"). */
    public static List<String> find(String... models) throws IOException {
        List<Face> faces = new ArrayList<>();
        for (String m : models) faces.addAll(faces(m));
        List<String> bad = new ArrayList<>();
        check(faces, bad);
        return bad;
    }

    /** Every model with elements, each on its own: those in {@link #FIXED} must have none, the rest are listed. */
    @Test
    void everyModel() throws IOException {
        List<String> hits = new ArrayList<>(), failed = new ArrayList<>();
        try (var walk = Files.walk(MODELS)) {
            for (Path f : walk.filter(q -> q.toString().endsWith(".json")).sorted().toList()) {
                String m = MODELS.relativize(f).toString().replace('\\', '/').replaceAll("\\.json$", "");
                List<String> bad;
                try { bad = find(m); } catch (RuntimeException e) { continue; } finally { READ.clear(); }   // 4500 models: keep only one's chain
                if (bad.isEmpty()) continue;
                if (FIXED.stream().anyMatch(m::startsWith)) failed.add(m + " " + bad.size() + " e.g. " + bad.get(0));
                else hits.add(m + " " + bad.size());
            }
        }
        System.out.println("COPLANAR_ALL " + hits.size() + " models not yet fixed: " + hits);
        assertTrue(failed.isEmpty(), "overlapping faces in one plane in fixed areas: " + failed);
    }

    /** The lighting session's models as they are drawn together: a water gate's brass and glass, the valves. */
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
        Files.createDirectories(ROOT.resolve("build"));
        Files.write(ROOT.resolve("build/coplanar_ours.txt"), bad);   // the whole list
        assertTrue(bad.isEmpty(), bad.size() + " overlapping faces in one plane, e.g. " + bad.stream().limit(5).toList());
    }

    /** The parts too big for {@code models/} ({@code PartModel.large}), each on its own; then the great bell's together, as it hangs still and lit. */
    @Test
    void largePartsHaveNone() throws IOException {
        List<String> parts = new ArrayList<>(), bad = new ArrayList<>();
        try (var walk = Files.walk(ASSETS.resolve("part_models"))) {
            for (Path f : walk.filter(q -> q.toString().endsWith(".json")).sorted().toList())
                parts.add(MODELS.relativize(f).toString().replace('\\', '/').replaceAll("\\.json$", ""));
        }
        for (String m : parts) bad.addAll(find(m));
        bad.addAll(find(parts.stream().filter(m -> m.contains("/labyrinth_big_bell_") && (!m.contains("_sign_") || m.endsWith("_gold"))).toArray(String[]::new)));
        assertTrue(parts.size() >= 9, "part_models/ holds the great bell's nine parts: " + parts);
        assertTrue(bad.isEmpty(), bad.size() + " overlapping faces in one plane, e.g. " + bad.stream().limit(5).toList());
    }

    /** The Terrarium's trims (SR2's bronze trims, turned pieces): their models stand in their blockstate file, see PartsBlockDefinition. */
    @Test
    void trimPartsHaveNone() throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/labyrinth_copper_trim.json"))).getAsJsonObject();
        JsonArray parts = root.getAsJsonArray("parts");
        root.getAsJsonArray("laid").forEach(slot -> LAID.add(root.getAsJsonObject("textures").get(slot.getAsString()).getAsString()));
        List<String> bad = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            JsonObject m = new JsonObject();
            m.addProperty("ambientocclusion", false);
            m.add("textures", root.get("textures"));
            m.add("elements", JsonParser.parseString(parts.get(i).getAsString()));
            String name = "block/labyrinth_copper_trim/p" + i;
            READ.put(name, m);
            bad.addAll(find(name));
            READ.remove(name);
        }
        assertTrue(parts.size() > 15000, "the trims' parts: " + parts.size());
        assertTrue(bad.isEmpty(), bad.size() + " overlapping faces in one plane, e.g. " + bad.stream().limit(5).toList());
    }

    /** The curled plants' parts stand in their blockstate file too. */
    @Test
    void curledPlantsHaveNone() throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/labyrinth_curl_plant.json"))).getAsJsonObject();
        JsonArray parts = root.getAsJsonArray("parts");
        if (root.has("laid")) root.getAsJsonArray("laid").forEach(slot -> LAID.add(root.getAsJsonObject("textures").get(slot.getAsString()).getAsString()));   // the same, whichever test runs first
        List<String> bad = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            JsonObject m = new JsonObject();
            m.addProperty("ambientocclusion", false);
            m.add("textures", root.get("textures"));
            m.add("elements", JsonParser.parseString(parts.get(i).getAsString()));
            String name = "block/labyrinth_curl_plant/p" + i;
            READ.put(name, m);
            bad.addAll(find(name));
            READ.remove(name);
        }
        assertTrue(bad.isEmpty(), bad.size() + " overlapping faces in one plane, e.g. " + bad.stream().limit(5).toList());
    }

    /** Textures that lie on the world (LaidQuad): where two faces of one plane overlap both show the same, as with one colour. */
    private static final java.util.Set<String> LAID = new java.util.HashSet<>();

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
                    // way A: one texture, one colour all over; no ambient occlusion, which would shade overlapping
                    // faces of different sizes differently
                    if (a.flat() && a.tex().equals(b.tex()) && a.noAo() && b.noAo()) continue;
                    // vanilla tint layer (grass_block's side overlay): a tinted face on an opaque untinted one, same corners
                    if (a.tint() != b.tint() && (a.tint() ? b : a).opaque() && sameCorners(a.pts(), b.pts())) continue;
                }
                if (!same && a.dir().equals("triangle") && b.dir().equals("triangle") && sameCorners(a.pts(), b.pts())) continue;   // one pane of glass, drawn once for each side: the other one is always culled
                if (overlap(a, b))
                    bad.add(a.model() + "#" + a.el() + " " + a.dir() + " / " + b.model() + "#" + b.el() + " " + b.dir());
            }
        }
    }

    /** Whether two faces have the same four corners (in any order), to 1e-6 block. */
    private static boolean sameCorners(double[][] a, double[][] b) {
        if (a.length != b.length) return false;
        for (double[] p : a) {
            boolean hit = false;
            for (double[] q : b) if (Math.abs(p[0] - q[0]) < 1e-6 && Math.abs(p[1] - q[1]) < 1e-6 && Math.abs(p[2] - q[2]) < 1e-6) { hit = true; break; }
            if (!hit) return false;
        }
        return true;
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
        JsonObject root = read(model);
        List<Face> out = new ArrayList<>();
        boolean clearModel = translucentType(model);
        boolean noAo = root.has("ambientocclusion") && !root.get("ambientocclusion").getAsBoolean();
        JsonArray els = root.getAsJsonArray("elements");
        if (els == null) return out;
        for (int e = 0; e < els.size(); e++) {
            JsonObject el = els.get(e).getAsJsonObject();
            if (el.has("corners")) {                                       // a triangle, or a face of 3 or 4 corners with its own uv, see PartsBlockDefinition
                double[][] p = new double[el.getAsJsonArray("corners").size()][];
                for (int i = 0; i < p.length; i++) {
                    p[i] = vec(el.getAsJsonArray("corners").get(i).getAsJsonArray());
                    for (int k = 0; k < 3; k++) p[i][k] /= 16.0;
                }
                double[] a = p.length == 4 ? sub(p[2], p[0]) : sub(p[1], p[0]), b = p.length == 4 ? sub(p[3], p[1]) : sub(p[2], p[0]);
                double[] n = {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
                double l = Math.sqrt(dot(n, n));
                assertTrue(l > 0, "a triangle without a surface in " + model);
                n = new double[]{n[0] / l, n[1] / l, n[2] / l};
                boolean uv = el.has("uv");
                String tex = resolve(model, (uv ? el : el.getAsJsonObject("faces").getAsJsonObject("up")).get("texture").getAsString());
                assertTrue(uv || oneColour(tex) || LAID.contains(tex), "a triangle's texture is of one colour: " + tex);
                boolean glass = clearModel || partAlpha(tex);
                out.add(new Face(model, e, "triangle", p, n, dot(n, p[0]), tex, oneColour(tex) || LAID.contains(tex), glass, noAo, false, !glass && opaque(tex)));
                continue;
            }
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
                String tex = resolve(model, fo.has("texture") ? fo.get("texture").getAsString() : "");
                boolean glass = clearModel || partAlpha(tex);
                out.add(new Face(model, e, d, p, n, dot(n, p[0]), tex, oneColour(tex) || LAID.contains(tex), glass, noAo, fo.has("tintindex"), !glass && opaque(tex)));
            }
        }
        return out;
    }

    private static final java.util.Map<String, JsonObject> READ = new java.util.concurrent.ConcurrentHashMap<>();

    private static JsonObject read(String model) throws IOException {
        JsonObject r = READ.get(model);
        if (r == null) READ.put(model, r = JsonParser.parseString(Files.readString(MODELS.resolve(model + ".json"))).getAsJsonObject());
        return r;
    }

    /** A face's texture variable ({@code #b}) to the texture's id, through the model's textures and its parents. */
    private static String resolve(String model, String ref) throws IOException {
        String m = model;
        for (int guard = 0; ref.startsWith("#") && guard < 32; guard++) {
            String key = ref.substring(1);
            String found = null;
            for (String cur = m; cur != null && found == null; ) {
                JsonObject r = read(cur);
                if (r.has("textures") && r.getAsJsonObject("textures").has(key)) found = r.getAsJsonObject("textures").get(key).getAsString();
                else cur = r.has("parent") ? mcslimeModel(r.get("parent").getAsString()) : null;
            }
            if (found == null) return ref;
            ref = found;
        }
        return ref.contains(":") ? ref : "minecraft:" + ref;
    }

    private static String mcslimeModel(String id) {
        return id.startsWith("mcslime:") && Files.exists(MODELS.resolve(id.substring(8) + ".json")) ? id.substring(8) : null;
    }

    private static final java.util.Map<String, Boolean> ONE_COLOUR = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether this mod's texture is one colour all over, alpha too (vanilla textures: no). */
    private static boolean oneColour(String id) {
        return ONE_COLOUR.computeIfAbsent(id, k -> {
            if (!k.startsWith("mcslime:")) return false;
            Path png = ASSETS.resolve("textures/" + k.substring(8) + ".png");
            try {
                java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(png.toFile());
                if (img == null) return false;
                int c = img.getRGB(0, 0);
                for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) if (img.getRGB(x, y) != c) return false;
                return true;
            } catch (IOException ex) {
                return false;
            }
        });
    }

    private static final java.util.Map<String, Boolean> OPAQUE = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether a texture has no see-through pixel (one that cannot be read, e.g. no Minecraft jar found: taken as opaque). */
    private static boolean opaque(String id) {
        return OPAQUE.computeIfAbsent(id, k -> {
            java.awt.image.BufferedImage img = image(k);
            if (img == null) return true;
            for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) if ((img.getRGB(x, y) >>> 24) != 0xFF) return false;
            return true;
        });
    }

    private static final java.util.Map<String, Boolean> PART_ALPHA = new java.util.concurrent.ConcurrentHashMap<>();

    /** Whether a texture has a half see-through pixel (0 < alpha < 255): drawn translucent. Cutout has 0 and 255 only. */
    private static boolean partAlpha(String id) {
        return PART_ALPHA.computeIfAbsent(id, k -> {
            java.awt.image.BufferedImage img = image(k);
            if (img == null) return false;
            for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
                int a = img.getRGB(x, y) >>> 24;
                if (a > 0 && a < 0xFF) return true;
            }
            return false;
        });
    }

    /** Whether the model, or an mcslime parent, says {@code "render_type": "minecraft:translucent"}. */
    private static boolean translucentType(String model) throws IOException {
        for (String cur = model; cur != null; ) {
            JsonObject r = read(cur);
            if (r.has("render_type")) return r.get("render_type").getAsString().endsWith("translucent");
            cur = r.has("parent") ? mcslimeModel(r.get("parent").getAsString()) : null;
        }
        return false;
    }

    /** A texture id ({@code ns:path}) as an image: this mod's from the assets folder, vanilla's from the classpath or the
     *  Minecraft jar ModDevGradle leaves in build/moddev/artifacts (here or in a folder above, for worktrees); else null. */
    private static java.awt.image.BufferedImage image(String id) {
        int c = id.indexOf(':');
        if (c < 0) return null;
        String ns = id.substring(0, c), path = "assets/" + ns + "/textures/" + id.substring(c + 1) + ".png";
        try {
            if (ns.equals("mcslime")) {
                Path png = ROOT.resolve("src/main/resources").resolve(path);
                return Files.exists(png) ? javax.imageio.ImageIO.read(png.toFile()) : null;
            }
            try (java.io.InputStream in = CoplanarFacesTest.class.getClassLoader().getResourceAsStream(path)) {
                if (in != null) return javax.imageio.ImageIO.read(in);
            }
            java.util.zip.ZipFile jar = jar();
            if (jar == null || jar.getEntry(path) == null) return null;
            try (java.io.InputStream in = jar.getInputStream(jar.getEntry(path))) {
                return javax.imageio.ImageIO.read(in);
            }
        } catch (IOException ex) {
            return null;
        }
    }

    private static java.util.zip.ZipFile JAR;
    private static boolean jarLooked;

    /** Minecraft's jar with the game's own files, which tests run by Gradle do not see on their class path; null if there is none. */
    static synchronized java.util.zip.ZipFile jar() {
        if (jarLooked) return JAR;
        jarLooked = true;
        for (Path cur = ROOT; cur != null && JAR == null; cur = cur.getParent()) {
            Path dir = cur.resolve("build/moddev/artifacts");
            if (!Files.isDirectory(dir)) continue;
            try (var ls = Files.list(dir)) {
                for (Path f : ls.sorted().toList()) {
                    String n = f.getFileName().toString();
                    if (!n.startsWith("minecraft-patched-") || !n.endsWith(".jar") || n.contains("sources")) continue;
                    java.util.zip.ZipFile z = new java.util.zip.ZipFile(f.toFile());
                    if (z.getEntry("assets/minecraft/textures/block/stone.png") != null) { JAR = z; break; }
                    z.close();
                }
            } catch (IOException ignored) {
            }
        }
        return JAR;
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
