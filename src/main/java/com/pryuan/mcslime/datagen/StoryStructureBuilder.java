package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.SharedConstants;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Generates the Rainbow Archipelago story structure {@code .nbt} templates (no Conservatory: players build their own)
 * into {@code data/mcslime/structure/story/*.nbt} with explicit {@code minecraft:air}
 * cavern/interior carving, linked Gordos, plort statues, vault doors, geysers,
 * story portals, aurora bridges, and map data nodes.
 */
public final class StoryStructureBuilder implements DataProvider {
    /** The portal network's flags and arrival spots (fallbacks for the far pads). */
    private static final class PN {
        static final String SWITCH_EMBER = com.pryuan.mcslime.world.archipelago.PortalNetwork.SWITCH_EMBER;
        static final String SWITCH_STARLIGHT = com.pryuan.mcslime.world.archipelago.PortalNetwork.SWITCH_STARLIGHT;
        static final net.minecraft.core.BlockPos EMBER_ARRIVAL = com.pryuan.mcslime.world.archipelago.PortalNetwork.EMBER_ARRIVAL;
        static final net.minecraft.core.BlockPos STARLIGHT_ARRIVAL = com.pryuan.mcslime.world.archipelago.PortalNetwork.STARLIGHT_ARRIVAL;
    }

    public static final String[] OVERWORLD_STORY_IDS = {
            "rf_pink_geyser_ledge",
            "rf_cotton_cave",
            "rf_phosphor_rift",
            "ev_rock_cavern",
            "ev_batty_lava_cave",
            "ev_waterfall_vault",
            "ev_labyrinth_gate",
            "ss_gordo_caves",
            "ss_labyrinth_rift",
            "pb_saber_return",
            // every Gordo its own home (SR2 "All Gordo Locations"): the ones that shared a cave or the vault moved out;
            // Tabby is Ember's way home (portal flow type B), on a lone plateau in northern Ember Valley
            "ev_tabby_plateau",
            "ss_honey_cave",
            "ss_angler_cave",
            "ss_hunter_cave",
            // SR2's blue-side Flutter plort door, on its own crag away from the Flutter Gordo
            "ss_flutter_ledge",
            // Rainbow Fields' own map node, in a small ruin on the natural ground just north of the spawn plateau's rim
            "rf_rainbow_node",
            // the far ends of the Rainbow Fields switch portals (portal flow type A): a natural rock platform among ruins
            "ev_ember_arrival",
            "ss_starlight_arrival"
    };

    /**
     * The story structures with plort statues: each is built in three layouts ({@code name}, {@code name_b},
     * {@code name_c}) whose statues stand on different spots, and its template pool picks one per world.
     */
    public static final String[] STATUE_STORY_IDS = {
            "rf_phosphor_rift", "ev_rock_cavern", "ev_waterfall_vault", "ss_gordo_caves", "ss_flutter_ledge", "ss_honey_cave"};
    public static final String[] LAYOUT_SUFFIXES = {"", "_b", "_c"};
    /** The layout being built (an index into {@link #LAYOUT_SUFFIXES}): it seeds where the statues stand. */
    private static int layout;

    private static CompoundTag build(String id) {
        return switch (id) {
            case "rf_pink_geyser_ledge" -> buildRfPinkGeyserLedge();
            case "rf_cotton_cave" -> buildRfCottonCave();
            case "rf_phosphor_rift" -> buildRfPhosphorRift();
            case "ev_rock_cavern" -> buildEvRockCavern();
            case "ev_batty_lava_cave" -> buildEvBattyLavaCave();
            case "ev_waterfall_vault" -> buildEvWaterfallVault();
            case "ev_labyrinth_gate" -> buildEvLabyrinthGate();
            case "ss_gordo_caves" -> buildSsGordoCaves();
            case "ss_labyrinth_rift" -> buildSsLabyrinthRift();
            case "pb_saber_return" -> buildPbSaberReturn();
            case "ev_tabby_plateau" -> buildEvTabbyPlateau();
            case "ss_honey_cave" -> buildSsHoneyCave();
            case "ss_angler_cave" -> buildSsAnglerCave();
            case "ss_hunter_cave" -> buildSsHunterCave();
            case "ss_flutter_ledge" -> buildSsFlutterLedge();
            case "rf_rainbow_node" -> buildRfRainbowNode();
            case "ev_ember_arrival" -> buildArrival("portal:ember_from_overworld", PN.SWITCH_EMBER, "portal:overworld_to_ember", -216, 74, -166, 0xE3BE1L);
            case "ss_starlight_arrival" -> buildArrival("portal:starlight_from_overworld", PN.SWITCH_STARLIGHT, "portal:overworld_to_starlight", 226, 74, 254, 0x57A71L);
            default -> throw new IllegalArgumentException("unknown story structure " + id);
        };
    }

    /** For tests: the grid of one story structure in one layout (what the data generator writes). */
    public static TemplateGrid gridForTest(String id, int v) {
        layout = v;
        try {
            build(id);
            return lastBuilt;
        } finally {
            layout = 0;
        }
    }

    private static TemplateGrid lastBuilt;

    private final PackOutput output;

    public StoryStructureBuilder(PackOutput output) {
        this.output = output;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        Path base = output.getOutputFolder(PackOutput.Target.DATA_PACK)
                .resolve(McSlimeMod.MODID)
                .resolve("structure")
                .resolve("story");

        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (String id : OVERWORLD_STORY_IDS) {
            int layouts = java.util.Arrays.asList(STATUE_STORY_IDS).contains(id) ? LAYOUT_SUFFIXES.length : 1;
            for (int v = 0; v < layouts; v++) {
                layout = v;
                futures.add(saveTemplate(cache, base.resolve(id + LAYOUT_SUFFIXES[v] + ".nbt"), build(id)));
            }
        }
        layout = 0;
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
    }

    @Override
    public String getName() {
        return "McSlime Story Structures";
    }

    private static CompletableFuture<?> saveTemplate(CachedOutput cache, Path path, CompoundTag tag) {
        return CompletableFuture.runAsync(() -> {
            try {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                NbtIo.writeCompressed(tag, baos);
                byte[] bytes = baos.toByteArray();
                com.google.common.hash.HashCode hash = com.google.common.hash.Hashing.sha1().hashBytes(bytes);
                cache.writeIfNeeded(path, bytes, hash);
            } catch (IOException e) {
                throw new RuntimeException("Failed writing structure template " + path, e);
            }
        });
    }

    // --- 2. RF Pink Geyser Ledge (-14, -12) ---
    /** Pink's switch tower: its centre (template, from the hollow's centre) and the height of the switch room's floor over the geyser. */
    static final int PINK_TOWER_DZ = -6, PINK_SWITCH_RISE = 7;

    /**
     * SR2's Pink Gordo (portal flow type A, docs/collab/portal_flow.md): a sunny grass hollow tucked between big
     * rounded boulders, open on one side (z+). At its back stands a round rock tower; its only way in is a low arch on
     * the hollow side, and the Pink Gordo sits in that arch, its barrier filling it. Inside, a geyser throws you up a
     * shaft into a closed room at the top with the Ember portal switch. The portal itself waits out past the hollow's
     * open side on a raised rock platform among ruins, dark (no beam) until the switch is pressed. The floor block is
     * template y 4 (the structure starts 4 below the ground, so the hollow's footing reaches down into it).
     */
    private static CompoundTag buildRfPinkGeyserLedge() {
        int n = 51, h = 22, base = 4;   // room round the nook for its ground to slope down, and for the portal site
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.nook(g, 0x9171AL, c, c, base, 11.5, n, h, n, GordoHomes.RAINBOW);
        int tx = (int) c, tz = (int) c + PINK_TOWER_DZ, top = base + 1 + PINK_SWITCH_RISE;   // top: the switch room's floor
        // SR2: the Pink Gordo waits in a narrow gap between tall, rounded rock pillars that lean together over it. The
        // tower is the biggest of them: it tapers and leans a little, its crown is a grassy dome; two smaller pillars
        // stand either side of the Gordo's arch, grown into the tower behind and the boulder ring beside them, and a
        // rough rock lintel bridges them over the Gordo, so it sits in a short rock passage, not by a box.
        java.util.Set<Long> rock = new java.util.HashSet<>();
        pinkPillar(g, rock, 0x9171BL, tx + 0.5, tz + 0.5, base - 1, top + 6, 4.6, 4.7, 0.6, -0.4);   // the tower
        pinkPillar(g, rock, 0x9171EL, tx - 5.6, tz + 4.0, base - 1, base + 12, 2.9, 2.1, 0.9, -1.4);  // west of the arch, leaning in on the tower
        pinkPillar(g, rock, 0x9171FL, tx + 6.4, tz + 3.6, base - 1, base + 11, 2.7, 2.0, -0.8, -1.3);  // east of the arch, leaning in on the tower
        pinkLintel(g, rock, 0x91720L, tx - 5.0, tx + 5.8, tz + 4.2, base + 8.6);
        for (long k : rock) {   // grass where a pillar's top or ledge is open to the sky
            int x = (int) (k >> 32), y = (int) ((k >> 16) & 0xFFFF), z = (int) (short) (k & 0xFFFF);
            if (y > base + 3 && !rock.contains(pinkKey(x, y + 1, z))) g.set(x, y, z, "mcslime:rainbow_grass_block");
        }
        // carve the tower: a 3 x 3 shaft over the geyser, the switch room at the top, walls round both however the
        // tower's outline dents (only within a round 3.6, so a dent never shows a square corner)
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int y = base + 1; y <= top + 4; y++) {
            boolean shaft = Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && y < top;
            boolean room = Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && y > top && y <= top + 3;
            if (shaft || room) g.set(tx + dx, y, tz + dz, "minecraft:cave_air");
            else if (Math.hypot(dx, dz) <= 3.6 && !rock.contains(pinkKey(tx + dx, y, tz + dz)))
                g.set(tx + dx, y, tz + dz, GordoHomes.rockAt(0x9171CL, GordoHomes.RAINBOW, tx + dx, y, tz + dz));
        }
        // the passage from the arch out to the hollow, under the lintel: round-topped, widening as it leaves the tower
        for (int z = tz + 2; z <= tz + 10; z++) for (int x = tx - 4; x <= tx + 4; x++) for (int y = base + 1; y <= base + 7; y++) {
            if (!rock.contains(pinkKey(x, y, z))) continue;
            double w = z <= tz + 4 ? 1.5 : Math.min(3.2, 1.5 + 0.45 * (z - tz - 4)), hh = z <= tz + 4 ? 3.0 : Math.min(6.0, 3.0 + 0.8 * (z - tz - 4));
            double ex = (x + 0.5 - (tx + 0.5)) / w, ey = (y - base - 0.5) / hh;
            if (ex * ex + Math.max(0, ey) * ey < 1 + 0.15 * GordoHomes.rough(0x91721L, x, y, z, 2.5)) {
                g.set(x, y, z, "minecraft:air");
                rock.remove(pinkKey(x, y, z));
            }
        }
        // the ring floor round the shaft's mouth: the geyser throws you up through the hole and you step off onto it
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            g.set(tx + dx, top, tz + dz, dx == 0 && dz == 0 ? "minecraft:cave_air" : "mcslime:sr2_soft_rock_light");
        g.set(tx, base + 1, tz, "mcslime:geyser");
        g.set(tx + 2, top + 3, tz - 2, "minecraft:light[level=12]");
        portalSwitch(g, tx, top + 1, tz - 2, "south");
        // the arch on the hollow side: 3 wide, 3 high; the Gordo sits in it and its barrier fills it
        for (int dx = -1; dx <= 1; dx++) for (int dz = 2; dz <= 4; dz++) for (int y = base + 1; y <= base + 3; y++) g.set(tx + dx, y, tz + dz, "minecraft:cave_air");
        GordoHomes.disc(g, tx + 0.5, tz + 5.5, base, 2.6, "mcslime:sr2_soft_rock_light");   // the Gordo's stone base
        g.addGordo(tx + 0.5, base + 1.0, tz + 4.6, "pink", "link:rf_pink_geyser");
        gordoWall(g, tx - 1, base + 1, tz + 2, tx + 1, base + 3, tz + 4, "link:rf_pink_geyser");
        gordoWall(g, tx - 1, base + 2, tz - 1, tx + 1, top - 1, tz + 1, "link:rf_pink_geyser");   // caps the geyser's shaft too
        // the portal to Ember, out past the hollow's open side
        int pz = (int) c + 18;
        portalSite(g, (int) c - 3, base + 1, pz, portalNbt("portal:overworld_to_ember", PN.SWITCH_EMBER,
                "portal:ember_from_overworld", "minecraft:overworld", PN.EMBER_ARRIVAL.getX(), PN.EMBER_ARRIVAL.getY(), PN.EMBER_ARRIVAL.getZ()),
                0x9171DL, c, c + 10);
        return g.toNbt();
    }

    private static long pinkKey(int x, int y, int z) {
        return (((long) x) << 32) | (((long) y) << 16) | (z & 0xFFFFL);
    }

    /**
     * One of Pink's rock pillars: from y0 to y1 its radius goes from r0 to r1 (a little flare at the foot), its centre
     * drifts by (leanX, leanZ) over the height, the outline bulges and dents with noise, and the crown is rounded off
     * over its last three blocks. Rock cells go into {@code rock} (keys from {@link #pinkKey}).
     */
    private static void pinkPillar(TemplateGrid g, java.util.Set<Long> rock, long seed, double cx, double cz, int y0, int y1,
                                   double r0, double r1, double leanX, double leanZ) {
        for (int y = y0; y <= y1; y++) {
            double t = (double) (y - y0) / (y1 - y0);
            double r = r0 + (r1 - r0) * t + (y <= y0 + 2 ? 0.7 * (y0 + 3 - y) / 3.0 : 0);
            if (y > y1 - 3) r *= Math.sqrt(Math.max(0, 1 - Math.pow((y - (y1 - 3)) / 3.6, 2)));   // the domed crown
            double ccx = cx + leanX * t * t, ccz = cz + leanZ * t * t;
            for (int x = (int) Math.floor(ccx - r - 2); x <= (int) Math.ceil(ccx + r + 2); x++)
                for (int z = (int) Math.floor(ccz - r - 2); z <= (int) Math.ceil(ccz + r + 2); z++) {
                    double dx = x + 0.5 - ccx, dz = z + 0.5 - ccz;
                    double rr = r + 0.75 * GordoHomes.rough(seed, x, y * 0.6, z, 3.2)
                            + 0.5 * GordoHomes.noise(seed + 3, Math.atan2(dz, dx) * 1.6, y / 4.0, 0.5);
                    if (Math.hypot(dx, dz) >= rr) continue;
                    g.set(x, y, z, GordoHomes.rockAt(seed, GordoHomes.RAINBOW, x, y, z));
                    rock.add(pinkKey(x, y, z));
                }
        }
    }

    /** A rough rock lintel from x0 to x1 along z = cz, sagging a little in the middle, its underside at about {@code y}. */
    private static void pinkLintel(TemplateGrid g, java.util.Set<Long> rock, long seed, double x0, double x1, double cz, double y) {
        for (double x = x0; x <= x1; x += 0.5) {
            double f = (x - x0) / (x1 - x0);
            double cy = y + 1.4 + 1.2 * Math.pow(2 * f - 1, 2);           // higher where it grows out of the pillars
            double rad = 1.5 + 0.6 * Math.pow(2 * f - 1, 2);
            for (int bx = (int) Math.floor(x - 3); bx <= (int) Math.ceil(x + 3); bx++)
                for (int by = (int) Math.floor(cy - 3); by <= (int) Math.ceil(cy + 3); by++)
                    for (int bz = (int) Math.floor(cz - 3); bz <= (int) Math.ceil(cz + 3); bz++) {
                        double d = Math.sqrt(Math.pow(bx + 0.5 - x, 2) + Math.pow((by + 0.5 - cy) * 1.3, 2) + Math.pow((bz + 0.5 - cz) * 0.8, 2));
                        if (d + 0.5 * GordoHomes.rough(seed, bx, by, bz, 2.5) >= rad || by + 0.5 < y) continue;
                        g.set(bx, by, bz, GordoHomes.rockAt(seed, GordoHomes.RAINBOW, bx, by, bz));
                        rock.add(pinkKey(bx, by, bz));
                    }
        }
    }

    // --- 3. RF Cotton Cave (14, 14) ---
    /**
     * SR2's Cotton Gordo (portal flow type A): deep under a grassy rock hill, in a wide, low hollow reached through a
     * broad overhanging mouth; SR2 cave rock inside, softly lit by hidden lights. The Cotton Gordo plugs the tunnel
     * where it meets the hollow (its barrier fills the tunnel wall to wall), and the Starlight portal switch stands at
     * the back of the hollow behind it, by a map node. The portal is outside, a walk on from the mouth, on a raised
     * rock platform among ruins, dark until the switch is pressed.
     */
    private static CompoundTag buildRfCottonCave() {
        int n = 61, h = 24, base = 4;   // the hill, the skirt its foot slopes down on, and the portal site
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Hill hill = new GordoHomes.Hill(0xC0770L, c, c, base).size(15.5, 11.5, 14.5)
                .chamber(c, c - 1.5, 7.5, 6, 7, 3.2).mouth(2.8, 4.2, 1.4);
        GordoHomes.build(g, hill, GordoHomes.RAINBOW, n, h, n, 0);
        GordoHomes.skinCave(g, hill, n, h, n, GordoHomes.SR2_CAVE);   // SR2 cave rock inside, hidden lights
        double[][] cottonKeep = {{c, c + 6.5, 2.8}, {c + 0.5, c - 6.5, 1.8}, {c - 3, c + 1.5, 1.2}};
        GordoHomes.furnish(g, hill, GordoHomes.SR2_CAVE.furnishing(GordoHomes.RAINBOW), n, h, n, 61, cottonKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:rainbow_short_grass", 0.30, 3, cottonKeep);
        nodeRuin(g, (int) (c - 3), base + 1, (int) (c + 1), "node:rainbow_east", new double[]{c + 0.5, c + 6.5, 3.2}, new double[]{c + 0.5, c - 6.5, 2.2});
        portalSwitch(g, (int) c, base + 1, (int) (c - 7), "south");
        g.addGordo(c, base + 1.0, c + 6.5, "cotton", "link:rf_cotton_portal");
        gordoWall(g, (int) c - 5, base + 1, (int) c + 5, (int) c + 5, base + 6, (int) c + 7, "link:rf_cotton_portal");
        portalSite(g, (int) c - 6, base + 1, (int) c + 22, portalNbt("portal:overworld_to_starlight", PN.SWITCH_STARLIGHT,
                "portal:starlight_from_overworld", "minecraft:overworld", PN.STARLIGHT_ARRIVAL.getX(), PN.STARLIGHT_ARRIVAL.getY(), PN.STARLIGHT_ARRIVAL.getZ()),
                0xC0771L, c, c + 15);
        return g.toNbt();
    }

    // --- 4. RF Phosphor Rift (-16, 16) ---
    /**
     * SR2's Phosphor Gordo: at the back of a tall, narrow crevice in a rock crag, dark but for pale blue glow shrooms
     * (Phosphors glow by themselves); SR2 cave rock inside. The Tabby statue, its door and the treasure
     * pod it guards stand in the crevice.
     */
    private static CompoundTag buildRfPhosphorRift() {
        int n = 41, h = 30, base = 4;
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Skin skin = new GordoHomes.Skin("mcslime:rainbow_grass_block", "mcslime:sr2_soil", "mcslime:sr2_soft_rock_dark",
                "mcslime:sr2_soft_rock", "mcslime:sr2_soft_rock_dark", "minecraft:sea_lantern");
        GordoHomes.Hill hill = new GordoHomes.Hill(0xF05F0L, c, c, base).size(13.5, 18, 12)
                .chamber(c, c - 1, 5, 10, 6, 2.2).mouth(1.8, 7, 1.0);
        GordoHomes.build(g, hill, skin, n, h, n, 0);
        GordoHomes.Cave cave = GordoHomes.SR2_CAVE.withLight(null);   // lit by its blue glow shrooms alone
        GordoHomes.skinCave(g, hill, n, h, n, cave);
        double[][] phosphorKeep = {{c, c - 4, 2.4}, {c, c + 3, 1.8}, {c - 3, c + 1.5, 1.2}};
        GordoHomes.furnish(g, hill, cave.furnishing(skin), n, h, n, 63, phosphorKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:starlight_glow_shroom_blue", 0.40, 5, phosphorKeep);
        // SR2's Tabby door: in the Phosphor cave's side wall, a 5 x 5 door in a flat face of cave rock opens into a small
        // room with the treasure pod (the Tank Liner in SR2); the Tabby statue stands beside it on the cave floor
        int fx = 14, fz = 19, fy = base + 1;   // the face's plane (template x), the door's centre (z) and floor
        for (int z = fz - 6; z <= fz + 6; z++) for (int y = fy; y <= fy + 8; y++) g.set(fx, y, z, "mcslime:sr2_cave_wall");
        for (int x = fx - 5; x <= fx - 1; x++) for (int z = fz - 4; z <= fz + 4; z++) for (int y = base; y <= fy + 6; y++)
            g.set(x, y, z, "mcslime:sr2_cave_wall");                                  // the room's shell
        for (int x = fx - 4; x <= fx - 1; x++) for (int z = fz - 3; z <= fz + 3; z++) {
            g.set(x, base, z, "mcslime:sr2_cave_floor");
            for (int y = fy; y <= fy + 4; y++) g.set(x, y, z, GordoHomes.AIR);       // the room
        }
        for (int x = fx + 1; x <= fx + 2; x++) for (int z = fz - 2; z <= fz + 2; z++) {
            g.set(x, base, z, "mcslime:sr2_cave_floor");
            for (int y = fy; y <= fy + 4; y++) g.set(x, y, z, GordoHomes.AIR);       // the way up to the door
        }
        doorway(g, fx, fy, fz, false, "statue:rf_tabby");
        g.set(fx - 3, fy, fz, "mcslime:treasure_pod");
        g.set(fx + 1, fy + 4, fz - 3, "mcslime:starlight_glow_shroom_blue");
        java.util.List<int[]> tabbySpots = openSpots(g, base + 1, fx + 3, fx + 9, fz - 6, fz + 6, (x, z) ->
                Math.hypot(x + 0.5 - c, z + 0.5 - (c - 4)) > 3.2 && Math.hypot(x + 0.5 - (fx + 1.5), z + 0.5 - (fz + 0.5)) <= 7);
        tabbySpots.add(new int[]{(int) (c - 3), (int) (c + 1.5)});   // the old spot (its floor set below if picked)
        int[] tabby = statues(g, base + 1, tabbySpots.toArray(int[][]::new), fx + 0.5, fz + 0.5, false,
                statueNbt("tabby", "statue:rf_tabby", "tabby", "tabby")).getFirst();
        g.set(tabby[0], base, tabby[1], "mcslime:sr2_cave_floor");
        // portal flow type C: the Phosphor Gordo plugs a treasure alcove at the back of the crevice
        gordoStash(g, (int) c, base + 1, (int) (c - 6), -1, 4, "link:rf_phosphor_stash", "mcslime:sr2_cave_wall", "mcslime:sr2_cave_floor");
        mantle(g, skin, 0xF05F0L, (int) c - 2, (int) (c - 6) - 4, (int) c + 2, (int) (c - 6), base + 4, base);
        g.addGordo(c, base + 1.0, c - 4.6, "phosphor", "link:rf_phosphor_stash");
        return g.toNbt();
    }

    // --- 4b. EV Tabby Plateau (-54, -66): a lone mesa in northern Ember Valley ---
    /**
     * SR2's Tabby Gordo (portal flow type B, Ember's way home): on a lone rock plateau standing up out of northern Ember
     * Valley, reached by the ledge that winds up its side. The Tabby Gordo sits on a dais of the zone's stone in the
     * middle of a ring of ruins on top; the dais is the roof of a hidden 3 x 3 portal, which rises into its place when
     * the Gordo bursts (both ends, this one and the spawn plateau's niche A, light up together). Template y 0 is three
     * under the ground, the top y {@code top}.
     */
    private static CompoundTag buildEvTabbyPlateau() {
        int n = 21, h = 30, foot = 3, top = 24;
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Skin skin = new GordoHomes.Skin("mcslime:ember_ash_rock", "mcslime:ember_ash_rock", "mcslime:ember_boulder_rock",
                "mcslime:ember_boulder_rock_dark", "minecraft:blackstone", "mcslime:ev_amber_glow");
        GordoHomes.seaStack(g, 0x7ABB1L, c, c, foot, top, n, n, skin);
        // seaStack's shore bands (sand by the water line) are the plateau's foot here: the zone's rock instead
        for (int[] cell : g.cellsOf("mcslime:sr2_sand")) g.set(cell[0], cell[1], cell[2], GordoHomes.rockAt(0x7ABB2L, skin, cell[0], cell[1], cell[2]));
        // the top: worn paving round the dais, a few stumps of a ruin ring at its edge
        java.util.Random r = new java.util.Random(0x7ABB3L);
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double d = Math.hypot(dx, dz);
            if (d < 4.4 && r.nextDouble() < 0.6) g.set((int) c + dx, top, (int) c + dz, r.nextDouble() < 0.3 ? RUIN_WEATHERED : RUIN_DRESSED);
        }
        for (int i = 0; i < 5; i++) {
            double a = i * 2 * Math.PI / 5 + 0.4 * r.nextDouble();
            int x = (int) Math.round(c - 0.5 + Math.cos(a) * 4.6), z = (int) Math.round(c - 0.5 + Math.sin(a) * 4.6);
            int hgt = 1 + r.nextInt(i == 0 ? 3 : 2);
            for (int k = 1; k <= hgt; k++) g.set(x, top + k, z, k == hgt ? RUIN_WEATHERED : RUIN_DRESSED);
        }
        int pc = (int) c;
        hiddenPad(g, pc, top + 1, pc, portalNbt("portal:shortcut_ember_tabby", "link:ev_tabby_return", "portal:niche_ember",
                "minecraft:overworld", 0, 73, 0));
        g.addGordo(pc + 0.5, top + 2.0, pc + 0.5, "tabby", "link:ev_tabby_return");
        return g.toNbt();
    }

    // --- 5. EV Rock Cavern (-46, -24) ---
    /** Where the Boom statues may stand (template x, z): on the Ember kit's flat stage, clear of the Gordo, geyser, node and portal. */
    public static final int[][] ROCK_STATUE_SPOTS = {{3, 6}, {13, 6}, {3, 9}, {13, 9}, {6, 13}, {10, 13}, {4, 3}, {12, 4}, {8, 13}};
    private static CompoundTag buildEvRockCavern() {
        TemplateGrid g = new TemplateGrid(16, 12, 16);
        g.fill(0, 0, 0, 15, 11, 15, "minecraft:dripstone_block");
        g.fill(2, 1, 2, 13, 8, 13, "minecraft:air");
        g.fill(5, 9, 5, 10, 11, 10, "minecraft:air"); // Skylight oculus
        g.fill(6, 1, 0, 9, 5, 2, "minecraft:air");
        g.set(8, 1, 8, "mcslime:geyser");
        nodeRuin(g, 4, 1, 11, "node:ember_basin", spotsClear(ROCK_STATUE_SPOTS, new double[]{11.5, 11.5, 2.5}, new double[]{8.5, 8.5, 2}, new double[]{8, 5.5, 3}));
        // (the Ember arrival portal moved out of the cave onto a rock platform among ruins: ev_ember_arrival)
        // SR2's triple Boom door: a shortcut out the back of the Rock Gordo's cave that opens once all three Boom
        // statues round the cave are fed. The room keeps its own z+ toward world south (mcslime:fixed_facing); the
        // Ember kit cuts the flat face round the door at template z 0 and the passage north behind it
        String boom = "boom_a,boom_b,boom_c";
        statues(g, 1, ROCK_STATUE_SPOTS, 8.5, 0.5, true, statueNbt("boom", "gate:ev_rock_boom", "boom_a", boom),
                statueNbt("boom", "gate:ev_rock_boom", "boom_b", boom), statueNbt("boom", "gate:ev_rock_boom", "boom_c", boom));
        doorFrame(g, 8, 1, 0, true);   // the rock frame round the opening the kit cuts
        g.set(8, 1, 0, "mcslime:plort_door[axis=x]", doorNbt("gate:ev_rock_boom"));
        // portal flow type C: the Rock Gordo blocks the geyser (its barrier caps it), the way up out of the skylight
        g.addGordo(8.0, 1.0, 6.0, "rock", "link:ev_rock_geyser");
        gordoWall(g, 7, 2, 7, 9, 3, 9, "link:ev_rock_geyser");
        return g.toNbt();
    }

    // --- 6. EV Batty Lava Cave (-82, -52) ---
    private static CompoundTag buildEvBattyLavaCave() {
        TemplateGrid g = new TemplateGrid(16, 11, 16);
        g.fill(0, 0, 0, 15, 10, 15, "minecraft:smooth_basalt");
        g.fill(2, 1, 2, 13, 8, 13, "minecraft:air");
        g.fill(6, 1, 0, 9, 5, 2, "minecraft:air");
        g.fill(3, 0, 10, 12, 0, 12, "minecraft:lava");
        g.fill(6, 0, 9, 9, 0, 13, "minecraft:blackstone");
        // the Batty shortcut door (opens when the Batty Gordo bursts): in the flat face the Ember kit cuts across the
        // cave's north side at template z 0, a passage north behind it (EmberValley.grottoBackDoor)
        doorFrame(g, 8, 1, 0, true);   // the rock frame round the opening the kit cuts
        g.set(8, 1, 0, "mcslime:plort_door[axis=x]", doorNbt("link:ev_batty_shortcut"));
        g.addGordo(8.0, 1.0, 6.0, "batty", "link:ev_batty_shortcut");
        return g.toNbt();
    }

    // --- 7. EV Waterfall Vault (-64, -76) ---
    /** Where the vault's three statues stand (template x, z): round the floor seal, each facing it (VaultIceCave). */
    public static final int[][] VAULT_STATUE_SPOTS = VaultIceCave.STATUE_SPOTS;
    private static CompoundTag buildEvWaterfallVault() {
        // the chamber floor is level v; under it the ice crystal cave the seal sinks into (VaultIceCave)
        int v = VaultIceCave.DEPTH;
        TemplateGrid g = new TemplateGrid(18, 13 + v, 18);
        g.fill(0, 0, 0, 17, 12 + v, 17, "minecraft:smooth_sandstone");   // ignored: the kit's rock stays
        g.fill(2, v + 1, 2, 15, v + 8, 15, "minecraft:air");
        g.fill(7, v + 1, 0, 10, v + 6, 2, "minecraft:air");
        // Waterfall curtain at entrance
        g.fill(7, v + 7, 1, 10, v + 7, 1, "minecraft:water");
        // SR2: feeding the Boom, Tabby and Batty statues (gate:ev_waterfall_vault) sinks the round seal in the floor
        // into the ice crystal cave below, where the 3 x 3 portal to Powderfall waits (lit by the same flag)
        VaultIceCave.cave(g, v, portalNbt("portal:ember_to_powderfall", VaultIceCave.GATE,
                "portal:powderfall_to_ember", "minecraft:overworld", 8, 110, -1720));
        g.addGordo(8.5, v + 1.0, 3.5, "crystal", "link:ev_crystal_outer");
        // portal flow type C: beside the Crystal Gordo a geyser, capped by its barrier up the whole shaft, throws you
        // up through a hole in the cave roof into a sealed treasure niche
        int gx = 6, gz = 3, ny = v + 9;
        g.set(gx, v + 1, gz, "mcslime:geyser");
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = ny - 1; y <= ny + 3; y++) {
            boolean inside = Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && y > ny && y <= ny + 2;
            boolean ring = Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && y == ny && (dx != 0 || dz != 0);
            g.set(gx + dx, y, gz + dz, inside ? "minecraft:cave_air" : ring ? RUIN_DRESSED : dx == 0 && dz == 0 && y >= ny - 1 && y <= ny ? "minecraft:cave_air" : RUIN_ROCK);
        }
        for (int y = v + 2; y < ny - 1; y++) g.set(gx, y, gz, "minecraft:cave_air");   // the shaft up through the roof
        g.set(gx - 1, ny + 1, gz - 1, "mcslime:treasure_pod");
        g.set(gx + 1, ny + 2, gz + 1, "minecraft:light[level=9]");
        gordoWall(g, gx, v + 2, gz, gx, ny, gz, "link:ev_crystal_outer");
        // (the Tabby Gordo moved out to its own plateau in northern Ember Valley: ev_tabby_plateau)
        decorateEvWaterfallVault(g, v);
        // the seal and the statues round it, laid over the room's paving
        VaultIceCave.seal(g, v);
        VaultIceCave.statues(g, v, layout, statueNbt("boom", VaultIceCave.GATE, "boom", "boom,tabby,batty"),
                statueNbt("tabby", VaultIceCave.GATE, "tabby", "boom,tabby,batty"),
                statueNbt("batty", VaultIceCave.GATE, "batty", "boom,tabby,batty"));
        // the room turns about this block (story_ev_waterfall_vault's start_jigsaw_name), the middle of its pieces,
        // so they all stay within 6.3 blocks of the pivot however it turns and the cave around them can stay snug;
        // it becomes a carved stone between the Gordo and the statues
        CompoundTag centre = new CompoundTag();
        centre.putString("name", "mcslime:vault_centre");
        centre.putString("target", "minecraft:empty");
        centre.putString("pool", "minecraft:empty");
        centre.putString("final_state", "mcslime:ev_cave_plate_rock");
        centre.putString("joint", "rollable");
        g.set(VAULT_CENTRE_X, v, VAULT_CENTRE_Z, "minecraft:jigsaw", centre);
        return g.toNbt();
    }

    /** The vault room's turning point (template x, z): a jigsaw block in the Gordo's light ring. */
    static final int VAULT_CENTRE_X = 8, VAULT_CENTRE_Z = 6;

    /**
     * Floor decor of the vault room (route A M2). The cave around it is the Ember kit's (its walls, air and water are
     * ignored by {@code mcslime:ev_waterfall_vault}), so everything here sits on the floor layer (y 0) or just above it
     * (y 1) and turns with the room. The Crystal Gordo gets a ring: carved stones set flush into the floor at its four
     * sides, amethyst clusters on the diagonals. A paved plaza of the vault's stone between two lanterns leads to the
     * seal and its statues (VaultIceCave), with two more lanterns either side of the south statue. {@code y0} is the chamber floor.
     */
    static void decorateEvWaterfallVault(TemplateGrid g, int y0) {
        for (int x = 3; x <= 13; x++) for (int z = 6; z <= 8; z++) g.set(x, y0, z, GordoHomes.hash(0x5A13L, x, 0, z) < 0.3 ? RUIN_WEATHERED : RUIN_DRESSED);                    // the statues' plaza
        for (int x : new int[]{5, 8, 11}) g.set(x, y0, 7, RUIN_WEATHERED);
        for (int x : new int[]{3, 13}) g.set(x, y0 + 1, 7, "minecraft:lantern");
        for (int x : new int[]{6, 10}) {   // lanterns either side of the south statue's niche
            g.set(x, y0, 12, RUIN_WEATHERED);
            g.set(x, y0 + 1, 12, "minecraft:lantern");
        }
        // the Gordo's light ring (laid last, so the plaza does not cover the ring)
        int[][] sides = {{-3, 0}, {3, 0}, {0, -3}, {0, 3}}, corners = {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}};
        for (int[] d : sides) g.set(8 + d[0], y0, 3 + d[1], RUIN_WEATHERED);
        for (int[] d : corners) {
            g.set(8 + d[0], y0, 3 + d[1], "minecraft:amethyst_block");
            g.set(8 + d[0], y0 + 1, 3 + d[1], "minecraft:amethyst_cluster");
        }
    }

    // --- 8. EV Labyrinth Gate (-112, -44) ---
    /**
     * SR2's Boom Gordo: wedged in a round stone archway cut into a grassy rock hill, plugging the tunnel behind it.
     * The tunnel leads to a small chamber with the portal to the Grey Labyrinth's lava depths and a map node.
     */
    private static CompoundTag buildEvLabyrinthGate() {
        // h 30 (was 22): the hall past the beam door is 1.6 times as high now (user: 洞穴大小可以增大); same footprint
        int n = 45, h = 30, base = 4;
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        // dressed like the volcanic field it stands in (ash ground with magma cracks), so its foot runs into the land
        GordoHomes.Skin skin = new GordoHomes.Skin("mcslime:ember_ash_rock", "mcslime:ember_ash_rock", "mcslime:ember_boulder_rock",
                "mcslime:ember_boulder_rock_dark", "minecraft:blackstone", "mcslime:ev_amber_glow");
        GordoHomes.Hill hill = new GordoHomes.Hill(0xB0042L, c, c, base).size(15, 12, 14.5)
                .chamber(c, c - 5, 5.5, 5.5, 5, 2.5).mouth(2.6, 6.2, 0);
        GordoHomes.build(g, hill, skin, n, h, n, 0);
        GordoHomes.skinCave(g, hill, n, h, n, GordoHomes.EMBER_CAVE);   // plate rock lit by its lava seams
        GordoHomes.furnish(g, hill, GordoHomes.EMBER_CAVE.furnishing(skin), n, h, n, 71, new double[]{c, c - 5, 1.6}, new double[]{c - 3, c - 3, 1.2});
        GordoHomes.topSpeckle(g, n, h, n, "mcslime:ember_ash_rock", "mcslime:ev_magma_crack", 0.13, 73);
        // the hill's face on the tunnel line, where the carved archway stands
        int face = (int) c;
        for (int z = n - 1; z > (int) c; z--) {
            if (hill.rock((int) c, base + 7, z)) {
                face = z;
                break;
            }
        }
        // SR2 9:09:24 (t=32964, the Labyrinth's arched wall in the volcanic cliff): a great round-headed niche let into
        // the rock, three arches stepping back into it one behind the other (salmon-red trim bands on lavender stone
        // panels), the small round-headed doorway at the foot of the innermost, a low stone ledge along its foot and
        // green vines hanging over it. The Boom Gordo plugs the doorway.
        evArchedWall(g, c, base, face, n, h);
        // the doorway: a clean round arch through the face and on into the chamber (no ragged rock in it), a band of
        // the trim round it on the niche's back panel
        for (int z = face - 6; z <= face + 3; z++) for (int x = 0; x < n; x++) for (int y = base + 1; y < h; y++) {
            double u = (x + 0.5 - c) / 2.6, v = (y + 0.5 - base) / 6.2, e = u * u + v * v;
            if (e < 1) g.set(x, y, z, GordoHomes.AIR);
            else if (z == face - 3 && e < 1.45 && EV_WALL_PANEL.equals(g.idAt(x, y, z))) g.set(x, y, z, EV_WALL_TRIM);
        }
        // portal flow type A: past the Boom Gordo, a beam puzzle (the lamp's beam bounced off a Radiant Projector onto
        // the receiver) opens the beam door in the back of the chamber; behind it, in a rough rock chamber bulging out
        // of the hill's back, the rainbow arch with the 3 x 3 portal to the Grey Labyrinth (LabyrinthGateway)
        int cx = (int) c;
        nodeRuin(g, cx - 3, base + 1, cx - 3, "node:ember_volcano", new double[]{c + 0.5, c - 7.5, 2.8},
                new double[]{cx - 2.5, cx - 4.5, 1.6}, new double[]{cx + 3.5, cx - 4.5, 1.6}, new double[]{cx + 3.5, cx - 7.5, 1.6});
        beamPuzzle(g, base + 1, new int[]{cx - 3, cx - 5}, "east", new int[]{cx + 3, cx - 5}, "south", new int[]{cx + 3, cx - 8},
                com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_EMBER_LABYRINTH);
        String emberBeam = com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_EMBER_LABYRINTH;
        // SR2: past the door, a wide dark hall, a raised walkway across its sunk floor to the free-standing gate
        // the hall: 1.5 times as wide (rx 10 -> 15) and 1.6 times as high (10 -> 16) as it was (user, SR2 9:09:38: a
        // tall wide cave); as deep as before, its north wall at the template's edge
        LabyrinthGateway.annex(g, c, base, 6.5, EV_HALL_RX, EV_HALL_HIGH, 5.0, 0xA4C3L, "mcslime:ev_cave_plate_rock", "mcslime:ember_ash_rock",
                "mcslime:ev_cave_plate_rock", (x, y, z) -> z <= 11);
        LabyrinthGateway.walkway(g, cx, base, 5, cx - 10, cx - 16, cx + 16, "mcslime:ev_cave_plate_rock", "mcslime:ev_cave_plate_rock",
                com.pryuan.mcslime.world.gateway.RainbowArch.Style.EMBER);
        LabyrinthGateway.beamDoor(g, cx, base + 1, cx - 10, true, emberBeam);
        LabyrinthGateway.arch(g, cx, base + 1, 5, 0, 1, emberBeam, portalNbt("portal:labyrinth_lava_overworld", emberBeam,
                "portal:labyrinth_lava_dim", "mcslime:grey_labyrinth", com.pryuan.mcslime.dimension.LabyrinthDimension.LAVA_ENTRY_POS), "mcslime:labyrinth_capsule_lamp",   // #122's capsule wall lamps (user)
                com.pryuan.mcslime.world.gateway.RainbowArch.Style.EMBER);   // SR2 9:10:14: the wide stepped opening
        LabyrinthGateway.lichen(g, (int) c - 7, base + 2, 0, (int) c + 7, base + 14, 14, 0xA4C5L, 0.2);
        // the node's corner of the hill is unlit: a hidden light over its ruin (SR2's nodes glow in the dark)
        for (int up = 4; up >= 2; up--) if (isOpen(g.idAt((int) (c - 3), base + 1 + up, (int) (c - 3)))) {
            g.set((int) (c - 3), base + 1 + up, (int) (c - 3), "minecraft:light[level=11]");
            break;
        }
        g.addGordo(c, base + 1.0, face - 2.0, "boom", "link:ev_boom_gate");
        gordoWall(g, (int) c - 3, base + 1, face - 2, (int) c + 3, base + 7, face, "link:ev_boom_gate");
        evCharredCave(g, c, base, n, h);   // last: only where the chamber's floor is still open
        evPurpleHall(g, n, h);
        evSaddle(g, base, n, h, face - 3);
        return g.toNbt();
    }

    /**
     * The Ember gate's arched wall (SR2 9:09:24): lilac stone panels, the concentric arch rings in a dark wine-red stone
     * (coordinator round 2: 深色的紫紅石材), the cliff round the niche in the hill's purple-grey boulder rock.
     */
    static final String EV_WALL_PANEL = "mcslime:labyrinth_lilac_brick", EV_WALL_TRIM = "mcslime:labyrinth_wine_brick",
            EV_WALL_LEDGE = "mcslime:labyrinth_stone_brick", EV_CLIFF = "mcslime:ember_boulder_rock", EV_CLIFF_DARK = "mcslime:ember_boulder_rock_dark";
    /**
     * The niche's arch rings' outer radii (about the doorway's foot), innermost first: the outermost 14, so the niche is
     * about 28 wide, 5-6 times the doorway (5.2). Each ring steps the niche's back 2 deeper toward the middle.
     */
    static final double[] EV_WALL_RINGS = {7.0, 10.5, 14.0};
    /** The cliff's highest level: round 2's template top (21); the hall grew to 30 high, the cliff must not rise out of the hill. */
    static final int EV_CLIFF_TOP = 21;
    /** How far out either side of the niche's middle the crag round it reaches the ground (the outermost ring's 14, plus its slope). */
    static final double EV_CLIFF_SPREAD = 21.0;
    /** How wide each ring's band of the wine stone is. */
    static final double EV_WALL_BAND = 1.5;

    /**
     * SR2 9:09:24 (t=32964): a great half-round niche let into the cliff over the Ember gate ({@code face}: the hill's
     * surface on the tunnel line), centred on the doorway ({@code c}, {@code base} + 1). Coordinator round 2: not a
     * free-standing dome but a recess in the rock face. A cliff of the hill's boulder rock is raised round it, up to
     * 3 over its crown and 4 out either side, its front at {@code face} + 2; inside the outermost radius the face is cut
     * back in three steps, 2 deeper per ring (the innermost at {@code face} - 3), each ring's outer edge a band of the
     * wine stone (on the step's face too), the rest lilac panels backed with 2 more of them. A ledge 1 high runs along the
     * niche's foot, open in the doorway's lane; vines hang over the rings' upper edges.
     */
    private static void evArchedWall(TemplateGrid g, double c, int base, int face, int n, int h) {
        double rOut = EV_WALL_RINGS[2];
        int cy = base + 1, front = Math.min(n - 1, face + 2);
        // the cliff: rock round the niche, filled only where the hill left it open. User (Boom Gordo's outer wall): it
        // was a flat-topped block (37 wide, 9 deep, 17 high, cut straight at the back and both sides) standing out of the
        // hill like a square pillar. Now a rounded crag: its top follows a dome over the niche (2-3 over the rings'
        // crowns), falling away to the ground at the sides; behind the niche it slopes back down into the hill; lumpy.
        int back = face - 6;
        for (int x = 0; x < n; x++) {
            double ax = Math.abs(x + 0.5 - c);
            if (ax > EV_CLIFF_SPREAD) continue;
            double dome = cy + (EV_CLIFF_TOP + 1 - cy) * (1 - (ax / EV_CLIFF_SPREAD) * (ax / EV_CLIFF_SPREAD));
            for (int z = Math.max(0, back - 14); z <= front; z++) {
                double t = dome + 1.8 * GordoHomes.rough(0xE7B0L, x, 0, z, 4.0) - (z < back ? 1.0 * (back - z) : 0);
                // round the crag's front corners outside the niche, so its sides are no sheer slab either
                if (ax > rOut) t -= 0.5 * (ax - rOut) * Math.max(0, z - (face - 1));
                int top = (int) Math.min(EV_CLIFF_TOP, t);
                // behind the niche only over the hill (the chamber and tunnels under it stay as they are)
                int from = base;
                if (z < back) for (int y = h - 1; y >= base; y--) if (!isOpenOrNull(g.idAt(x, y, z))) { from = y + 1; break; }
                for (int y = from; y <= top; y++) {
                    if (Math.hypot(x + 0.5 - c, y + 0.5 - cy) < rOut && y >= cy) continue;
                    // the front stays a rough face: its outer cells thin out toward the cliff's top and sides
                    if (z == front && GordoHomes.hash(0xE7B1L, x, y, z) < 0.25 + 0.08 * Math.max(0, ax - rOut)) continue;
                    if (!isOpenOrNull(g.idAt(x, y, z))) continue;
                    // user (中間斷層太明顯): the pale crag stood against the dark ash hill with a straight seam between
                    // them. Away from the niche's face the crag turns into the hill's ash rock, in ragged patches
                    double ash = (face - 2 - z) / 7.0 + Math.max(0, ax - rOut) / 6.0 + 0.45 * GordoHomes.rough(0xE7B3L, x, y, z, 2.5);
                    String rock = ash > 0.55 ? "mcslime:ember_ash_rock" : GordoHomes.hash(0xE7B2L, x, y, z) < 0.3 ? EV_CLIFF_DARK : EV_CLIFF;
                    g.set(x, y, z, rock);
                }
            }
        }
        // the niche: three steps back, a wine band at each ring's edge, lilac panels
        for (int x = 0; x < n; x++) for (int y = cy; y < h; y++) {
            double r = Math.hypot(x + 0.5 - c, y + 0.5 - cy);
            if (r >= rOut) continue;
            int ring = r < EV_WALL_RINGS[0] ? 0 : r < EV_WALL_RINGS[1] ? 1 : 2;
            int surf = face - 3 + 2 * ring;
            String b = EV_WALL_RINGS[ring] - r <= EV_WALL_BAND ? EV_WALL_TRIM : EV_WALL_PANEL;
            for (int z = surf + 1; z <= front; z++) g.set(x, y, z, GordoHomes.AIR);
            g.set(x, y, surf, b);
            for (int z = surf - 1; z >= surf - 2; z--) if (isOpenOrNull(g.idAt(x, y, z))) g.set(x, y, z, EV_WALL_PANEL);
        }
        // the steps' sides: where a ring's surface meets the deeper one inside it, the band runs back along the step
        for (int x = 0; x < n; x++) for (int y = cy; y < h; y++) {
            double r = Math.hypot(x + 0.5 - c, y + 0.5 - cy);
            for (int k = 0; k < 2; k++) {
                double rr = EV_WALL_RINGS[k];
                if (r < rr || r >= rr + 1.0) continue;
                int outer = face - 3 + 2 * (k + 1);
                for (int z = outer - 2; z < outer; z++) g.set(x, y, z, EV_WALL_TRIM);
            }
        }
        // the ledge along its foot (and the ground in front of the cut kept closed)
        for (int x = (int) Math.floor(c - rOut); x <= (int) Math.ceil(c + rOut); x++) {
            if (x < 0 || x >= n || Math.abs(x + 0.5 - c) <= 3.5) continue;   // the doorway's lane
            for (int z = face - 3; z <= front; z++) {
                if (Math.hypot(x + 0.5 - c, 0.5) >= rOut) continue;
                if (isOpenOrNull(g.idAt(x, base, z))) g.set(x, base, z, EV_WALL_LEDGE);
                if (z >= face - 2 && isOpenOrNull(g.idAt(x, base + 1, z))) g.set(x, base + 1, z, EV_WALL_LEDGE);
            }
        }
        // vines over the rings' upper edges, strands 3-7 long hanging on the band in front of the panel
        int strands = 0;
        for (int x = (int) (c - rOut); x <= (int) (c + rOut) && strands < 8; x += 2) {
            if (x < 0 || x >= n || GordoHomes.hash(0xE7A1L, x, 0, face) < 0.4) continue;
            for (int y = h - 2; y > cy + 3; y--) {
                double r = Math.hypot(x + 0.5 - c, y + 0.5 - cy);
                if (r >= rOut || r < EV_WALL_RINGS[0] - EV_WALL_BAND) continue;
                int ring = r < EV_WALL_RINGS[0] ? 0 : r < EV_WALL_RINGS[1] ? 1 : 2, z = face - 3 + 2 * ring + 1;
                if (z >= n) break;
                int len = 3 + (int) (GordoHomes.hash(0xE7A2L, x, y, z) * 5);
                for (int k = 0; k < len; k++) {
                    String behind = g.idAt(x, y - k, z - 1);
                    if (!isOpenOrNull(g.idAt(x, y - k, z)) || behind == null || isOpen(behind) || y - k <= base + 1) break;
                    g.set(x, y - k, z, "minecraft:vine[east=false,north=true,south=false,up=false,west=false]");
                }
                strands++;
                break;
            }
        }
    }

    /**
     * User (Boom Gordo's outer wall): the hall's dome behind the gate stood 7-10 over the hill in front of it with a
     * straight drop between them. Fills the sky over that saddle (and any other step in the template's ground short of
     * the niche, {@code z} < {@code zMax}) with the hill's ash rock so no column stands more than about 1.4 per block
     * under its neighbours: a scree slope, not a wall; it runs down to the ground at the template's edges. Only cells over a column's highest solid block (never the hall,
     * the chamber or a tunnel under a roof); columns the template leaves empty are left alone.
     */
    private static void evSaddle(TemplateGrid g, int base, int n, int h, int zMax) {
        int[][] top = new int[n][n];
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
            top[x][z] = -1;
            for (int y = h - 1; y >= 0; y--) {
                String id = g.idAt(x, y, z);
                if (!isOpenOrNull(id) && !id.contains("light") && !id.contains("vine")) { top[x][z] = y; break; }
            }
        }
        int r = 7;
        for (int x = 0; x < n; x++) for (int z = 0; z < Math.min(n, zMax); z++) {
            if (top[x][z] < 0) continue;
            double want = top[x][z];
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                int xx = x + dx, zz = z + dz;
                if (xx < 0 || zz < 0 || xx >= n || zz >= zMax || top[xx][zz] < 0) continue;
                want = Math.max(want, top[xx][zz] - 1.4 * Math.hypot(dx, dz) - 0.6 + 1.2 * GordoHomes.hash(0xE7D1L, x, 0, z));
            }
            // and down to the ground at the template's edges and where it leaves the land as it is (about base high)
            double edge = Math.min(Math.min(x, n - 1 - x), z);
            for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
                int xx = x + dx, zz = z + dz;
                if (xx >= 0 && zz >= 0 && xx < n && zz < n && top[xx][zz] < 0) edge = Math.min(edge, Math.hypot(dx, dz) - 1);
            }
            int to = (int) Math.min(Math.min(h - 2, want), base + 2.0 * edge);
            for (int y = top[x][z] + 1; y <= to; y++) {
                if (!isOpenOrNull(g.idAt(x, y, z))) break;
                g.set(x, y, z, y == to && GordoHomes.hash(0xE7D2L, x, y, z) < 0.13 ? "mcslime:ev_magma_crack" : "mcslime:ember_ash_rock");
            }
        }
    }

    private static boolean isOpenOrNull(String id) {
        return id == null || isOpen(id);
    }

    /** The Ember hall's half-width and height (LabyrinthGateway.annex), 1.5 and 1.6 times round 1's 10 and 10. */
    static final double EV_HALL_RX = 15.0, EV_HALL_HIGH = 16.0;

    /**
     * SR2 9:09:38 (t=32978): the cave behind the Ember gate is purple-blue (user: 照 SR2 改成紫藍色, close to Ember
     * Valley's own). The hall's faces (rock next to its air, z 0-11) take #134's violet variants of Ember Valley's
     * rocks: the violet cave plate rock on most of them, the dark violet boulder rock on the roof only, a few patches of
     * the light violet boulder rock. The rest of Ember Valley keeps its own rocks. SR2's cave is a bright blue-violet with
     * a blue glow in its depths, which is SR2's ambient light (user: 不用做): hidden lights (level 15) every 5 blocks over
     * the whole floor and a few halfway up the walls, and plain violet rock on the wings' end walls. No lanterns or
     * torches in here.
     */
    private static void evPurpleHall(TemplateGrid g, int n, int h) {
        int[][] side = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int x = 0; x < n; x++) for (int y = 0; y < h; y++) for (int z = 0; z <= 11; z++) {
            String id = g.idAt(x, y, z);
            if (!"mcslime:ev_cave_plate_rock".equals(id) && !"mcslime:ember_ash_rock".equals(id)) continue;
            boolean face = false;
            for (int[] d : side) if ("minecraft:cave_air".equals(g.idAt(x + d[0], y + d[1], z + d[2]))) face = true;
            if (!face) continue;
            double v = GordoHomes.rough(0xE7C1L, x, y, z, 3.0);
            boolean roof = "minecraft:cave_air".equals(g.idAt(x, y - 1, z)) && y >= 16;
            g.set(x, y, z, roof && v > -0.3 ? EV_ROCK_VIOLET_DARK : v < -0.4 ? EV_ROCK_VIOLET_LIGHT : EV_ROCK_VIOLET);
        }
        // hidden lights (round 5: bright, the colour needs the light): 3 over the floor every 5 blocks in two rows
        // across both wings, and every 10 blocks 7 over the floor, halfway up the walls
        for (int x = 2; x < n; x += 5) for (int z : new int[]{3, 8}) evHallLight(g, x, z, 3, h);
        for (int x = 4; x < n; x += 10) for (int z : new int[]{3, 9}) evHallLight(g, x, z, 7, h);
    }

    /** A hidden light {@code up} over the hall's floor in column (x, z), if that cell is the hall's air. */
    private static void evHallLight(TemplateGrid g, int x, int z, int up, int h) {
        for (int y = 3; y < h - 4; y++) {
            if (!"minecraft:cave_air".equals(g.idAt(x, y, z)) || isOpen(g.idAt(x, y - 1, z))) continue;
            if ("minecraft:cave_air".equals(g.idAt(x, y + up, z))) g.set(x, y + up, z, "minecraft:light[level=" + EV_HALL_LIGHT + "]");
            return;
        }
    }

    /** #134's violet Ember rocks, for the cave behind the Ember gate only. */
    static final String EV_ROCK_VIOLET = "mcslime:ev_cave_plate_rock_violet", EV_ROCK_VIOLET_LIGHT = "mcslime:ember_boulder_rock_violet",
            EV_ROCK_VIOLET_DARK = "mcslime:ember_boulder_rock_dark_violet";
    /** The hall's hidden lights' level (round 5: full; a little warm, but the violet reads). */
    static final int EV_HALL_LIGHT = 15;
    /** How far out from the hall's middle the dead trees stand at least. */
    static final int EV_TREE_OUT = 7;

    /**
     * SR2 9:09:38 (t=32978, the dark cave behind the Ember gate): bare charred trees standing in it and small
     * orange-glowing spiky plants at the foot of its walls. Over the chamber behind the Boom Gordo and the dark hall
     * past the beam door ({@code c}: the template's centre; the hall's floor partly sunk 2): two dead trees of charwood
     * (a trunk 3-4 high, a branch or two) on the two open floor spots the farthest apart, off the walkway's lane, and
     * spike flowers in floor cells against the rock.
     */
    private static void evCharredCave(TemplateGrid g, double c, int base, int n, int h) {
        int cx = (int) c, z1 = (int) c + 1;
        List<int[]> spots = new ArrayList<>();
        int[][] side = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int x = cx - 14; x <= cx + 14; x++) for (int z = 1; z <= z1; z++) {
            if (x < 1 || x >= n - 1 || Math.abs(x - cx) <= 4) continue;   // the walkway's and the doorway's lane
            // the trees clear of the sight line from the beam door (you step out at the hall's front middle, z 10.5)
            // to the glow in each wing's depths (z 5.5, 17.5 out): their arms reach 3 out, so more than 4.5 off it
            // (coordinator round 6/7: the glow straight ahead as you come in, the trees beside it)
            double off = Math.abs(x + 0.5 - (cx + 0.5)), lineZ = 10.5 - 5.0 * off / 17.5;
            boolean aside = off >= EV_TREE_OUT && Math.abs(z + 0.5 - lineZ) > 4.5;
            int fy = evFloor(g, x, z, base);
            if (fy < 0) continue;
            boolean clear = true;
            for (int y = fy + 1; y <= fy + 10 && clear; y++) if (!"minecraft:cave_air".equals(g.idAt(x, y, z))) clear = false;
            int around = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                if ("minecraft:cave_air".equals(g.idAt(x + dx, fy + 1, z + dz))) around++;
            if (aside && clear && around >= 8) spots.add(new int[]{x, fy, z});
            // a spike flower against the rock
            boolean wall = false;
            for (int[] d : side) {
                String id = g.idAt(x + d[0], fy + 1, z + d[1]);
                if (id != null && (id.contains("rock") || id.contains("ash"))) wall = true;
            }
            if (wall && "minecraft:cave_air".equals(g.idAt(x, fy + 1, z)) && GordoHomes.hash(0xE7A3L, x, fy, z) < 0.4)
                g.set(x, fy + 1, z, "mcslime:ember_spike_flower");
        }
        spots.removeIf(t -> !"minecraft:cave_air".equals(g.idAt(t[0], t[1] + 1, t[2])));
        int[] best = null;
        double far = 0;
        for (int i = 0; i < spots.size(); i++) for (int j = i + 1; j < spots.size(); j++) {
            double d = Math.hypot(spots.get(i)[0] - spots.get(j)[0], spots.get(i)[2] - spots.get(j)[2]);
            if (d > far) { far = d; best = new int[]{i, j}; }
        }
        if (best == null) return;
        // SR2 32978's dead trees are tall and thin, branching all the way up (coordinator round 2: make ours bigger, in
        // proportion to the cave): a trunk 8-9 high, arms 2-3 out turning up 2-3 on alternate sides, a fork at the top
        for (int k = 0; k < 2; k++) {
            int[] t = spots.get(best[k]);
            int x = t[0], z = t[2], top = t[1] + 8 + k, sx = x < cx ? -1 : 1;
            for (int y = t[1] + 1; y <= top; y++) g.set(x, y, z, "mcslime:ev_charwood_log[axis=y]");
            // arms: {height above the floor, dx, dz}; in proportion to the taller hall
            int[][] arms = {{3, sx, 0}, {5, 0, 1}, {6, -sx, 0}, {7, 0, -1}, {top - t[1], sx, 0}, {top - t[1], -sx, 0}};
            for (int[] a : arms) {
                int y = t[1] + a[0], ax = x + a[1], az = z + a[2];
                String axis = a[1] != 0 ? "x" : "z";
                // out 1-2, then the tip turns up 1-2
                int len = a[0] >= 7 ? 2 : 3;
                for (int o = 1; o <= len; o++) {
                    ax = x + a[1] * o;
                    az = z + a[2] * o;
                    if (!"minecraft:cave_air".equals(g.idAt(ax, y, az))) { len = o - 1; break; }
                    g.set(ax, y, az, "mcslime:ev_charwood_log[axis=" + axis + "]");
                }
                if (len == 0) continue;
                ax = x + a[1] * len;
                az = z + a[2] * len;
                for (int up = 1; up <= 2 + (a[0] & 1); up++) {
                    if (!"minecraft:cave_air".equals(g.idAt(ax, y + up, az))) break;
                    g.set(ax, y + up, az, "mcslime:ev_charwood_log[axis=y]");
                }
            }
        }
    }

    /** The floor under (x, z) near {@code base}: the first solid cell from base down to base - 3 with open air over it, or -1. */
    private static int evFloor(TemplateGrid g, int x, int z, int base) {
        for (int y = base; y >= base - 3; y--) {
            String id = g.idAt(x, y, z);
            if (isOpenOrNull(id)) continue;
            return "minecraft:cave_air".equals(g.idAt(x, y + 1, z)) && (id.contains("rock") || id.contains("ash")) ? y : -1;
        }
        return -1;
    }

    // --- 9. SS Gordo Caves (58, 54) ---
    /** Where the Hunter and Rock statues may stand (template x, z): on the Starlight kit's stage, clear of the Gordos and the door's way. */
    public static final int[][] GORDO_CAVES_STATUE_SPOTS = {{6, 7}, {6, 13}, {6, 14}, {4, 14}, {7, 15}, {9, 16}, {11, 16}, {8, 3}, {8, 9}};
    private static CompoundTag buildSsGordoCaves() {
        TemplateGrid g = new TemplateGrid(20, 11, 20);
        g.fill(0, 0, 0, 19, 10, 19, "minecraft:calcite");
        g.fill(2, 1, 2, 17, 7, 17, "minecraft:air");
        g.fill(8, 1, 0, 11, 5, 2, "minecraft:air");
        // the door: a shortcut out the cave's west side (away from the way in), in the flat face the Starlight kit cuts
        // at template x 3 with a passage behind it (StarlightStrand.gcBackDoor); the room keeps its own z+ toward
        // world south (mcslime:fixed_facing), so the face is always west
        statues(g, 1, GORDO_CAVES_STATUE_SPOTS, 3.5, 10.5, false, statueNbt("hunter", "gate:ss_hunter_rock", "hunter", "hunter,rock"),
                statueNbt("rock", "gate:ss_hunter_rock", "rock", "hunter,rock"));
        doorFrame(g, 3, 1, 10, false);   // the rock frame round the opening the kit cuts
        g.set(3, 1, 10, "mcslime:plort_door[axis=z]", doorNbt("gate:ss_hunter_rock"));
        nodeRuin(g, 14, 1, 15, "node:starlight_coast", spotsClear(GORDO_CAVES_STATUE_SPOTS, new double[]{15.5, 5.5, 2.5}, new double[]{14, 11, 3},
                new double[]{10, 6, 3}, new double[]{11, 1.5, 3}));
        // (the Starlight arrival portal moved out onto a rock platform among ruins: ss_starlight_arrival)
        // the Ringtail Gordo's cave alone: Honey, Angler and Hunter have caves of their own (ss_honey_cave, ss_angler_cave,
        // ss_hunter_cave), as in SR2. Portal flow type B: it sits on a dais over a hidden 3 x 3 portal home (niche B),
        // which rises into the dais when it bursts
        hiddenPad(g, 14, 1, 11, portalNbt("portal:shortcut_starlight", "link:ss_ringtail_return", "portal:niche_starlight",
                "minecraft:overworld", 0, 73, 0));
        g.addGordo(14.5, 2.0, 11.5, "ringtail", "link:ss_ringtail_return");
        // route A M3: a skylight over the Ringtail Gordo, so it turns to stone by day and wakes at dusk as in SR2
        // (docs/art_spec_v7/terrain/patch_gordo_caves_skylight.py patches the generated .nbt the same way).
        // In the world the calcite and air are skipped (processor list mcslime:ss_gordo_caves): the Starlight kit
        // raises a knoll there and carves the cave, tunnel and skylight itself (TerrainKits.StarlightStrand.withGordoCaves)
        g.fill(12, 8, 9, 16, 10, 13, "minecraft:air");
        return g.toNbt();
    }

    // --- 9b. SS Honey Cave (94, 56): the pink side ---
    /**
     * SR2's Honey Gordo: in a cave under a pink-grass knoll among pale crystal rock, sitting up on a mound of earth.
     * SR2 cave rock with one pink rock layer, softly lit by hidden lights; pink glow shrooms and amethyst on the floor.
     */
    private static CompoundTag buildSsHoneyCave() {
        int n = 45, h = 24, base = 4;
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Skin skin = new GordoHomes.Skin("mcslime:starlight_pink_grass", "mcslime:ss_pink_sand", "mcslime:ss_pink_rock",
                "mcslime:ss_white_rock", "mcslime:ss_pink_sand", "mcslime:ss_star_glow");
        GordoHomes.Hill hill = new GordoHomes.Hill(0x40E1L, c, c, base).size(15.5, 12, 14.5)
                .chamber(c, c - 2, 7, 7.8, 7, 3.6).mouth(2.6, 4.5, 2.0);
        GordoHomes.build(g, hill, skin, n, h, n, 0);
        // SR2 cave rock with one pink rock layer; softly lit by hidden lights (the Honey cave is not a dark one in SR2)
        GordoHomes.Cave cave = GordoHomes.SR2_CAVE.withBand("mcslime:ss_pink_rock");
        GordoHomes.skinCave(g, hill, n, h, n, cave);
        double[][] honeyKeep = {{c, c - 5.5, 3.8}};
        GordoHomes.furnish(g, hill, cave.furnishing(skin), n, h, n, 65, honeyKeep);
        GordoHomes.floorScatter(g, hill, n, n, "minecraft:amethyst_cluster", 0.14, 9, honeyKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:starlight_glow_shroom_pink", 0.28, 11, honeyKeep);
        // the earth mound the Gordo sits on
        GordoHomes.disc(g, c, c - 5.5, base + 1, 3.4, "mcslime:sr2_soil");
        GordoHomes.disc(g, c, c - 5.5, base + 2, 2.3, "mcslime:sr2_soil");
        phosphorTunnel(g, skin, base, n, h);
        // portal flow type C: the Honey Gordo, up on its mound, plugs a treasure alcove at the back of the cave
        gordoStash(g, (int) c, base + 1, (int) (c - 8), -1, 4, "link:ss_honey_cave", "mcslime:sr2_cave_wall", "mcslime:sr2_cave_floor");
        mantle(g, skin, 0x40E1L, (int) c - 2, (int) (c - 8) - 4, (int) c + 2, (int) (c - 8), base + 4, base);
        g.addGordo(c, base + 3.0, c - 5.5, "honey", "link:ss_honey_cave");
        return g.toNbt();
    }

    /**
     * SR2's two Phosphor doors: a tunnel out of the Honey cave behind its Gordo, shut by a 5 x 5 door at each end. The
     * inner door's statue stands in the cave, the outer door's outside by the tunnel's mouth, so it is a shortcut
     * either way once both are fed. The tunnel runs template z- (the cave's back) through a rock outcrop raised against
     * the hill, whose front face holds the outer door.
     */
    private static void phosphorTunnel(TemplateGrid g, GordoHomes.Skin skin, int base, int sx, int sy) {
        final int tx = 27, inner = 14, outer = 5, fy = base + 1;   // tunnel centre x, the doors' planes (z), floor
        final double moundX = sx / 2.0, moundZ = sx / 2.0 - 4;
        // the outcrop: a rounded rock ridge against the hill's back, grass on top, footing down into the ground
        for (int x = tx - 7; x <= tx + 7; x++) for (int z = outer; z <= inner; z++) {
            double ax = Math.abs(x + 0.5 - (tx + 0.5)) / 7.0, az = (inner + 0.5 - (z + 0.5)) / (inner - outer);
            int top = fy + (int) Math.round(8.5 - 4.5 * ax * ax - 1.2 * az + 0.8 * GordoHomes.noise(0x40E1L, x / 3.0, 0.5, z / 3.0));
            for (int y = base - 3; y <= top && y < sy; y++) {
                if (g.idAt(x, y, z) != null) continue;   // the hill is there already
                g.set(x, y, z, y == top ? skin.top() : GordoHomes.rockAt(0x40E1L, skin, x, y, z));
            }
        }
        // the faces the doors stand in (solid round each opening, up past the tunnel's roof)
        for (int x = tx - 6; x <= tx + 6; x++) for (int y = fy; y <= fy + 7; y++) {
            g.set(x, y, inner, "mcslime:sr2_cave_wall");
            if (Math.abs(x - tx) <= 4 && y <= fy + 6) g.set(x, y, outer, GordoHomes.rockAt(0x40E1L, skin, x, y, outer));
        }
        // the tunnel: 5 wide, 6 tall, a cave floor, cave rock round it
        for (int z = outer + 1; z < inner; z++) for (int x = tx - 3; x <= tx + 3; x++) for (int y = base; y <= fy + 6; y++) {
            boolean inside = Math.abs(x - tx) <= 2 && y >= fy && y <= fy + 5;
            g.set(x, y, z, inside ? GordoHomes.AIR : y == base ? "mcslime:sr2_cave_floor" : "mcslime:sr2_cave_wall");
        }
        // the inner door's vestibule (clear of the Gordo's mound)
        for (int x = tx - 2; x <= tx + 4; x++) for (int z = inner + 1; z <= inner + 3; z++) {
            if (Math.hypot(x + 0.5 - moundX, z + 0.5 - moundZ) < 3.7) continue;
            g.set(x, base, z, "mcslime:sr2_cave_floor");
            for (int y = fy; y <= fy + 4; y++) g.set(x, y, z, GordoHomes.AIR);
        }
        doorway(g, tx, fy, inner, true, "gate:ss_honey_phosphor_inner");
        doorway(g, tx, fy, outer, true, "gate:ss_honey_phosphor_outer");
        java.util.List<int[]> innerSpots = openSpots(g, fy, tx - 6, tx + 7, inner + 1, inner + 7, (x, z) ->
                Math.abs(x - tx) > 2 && Math.hypot(x + 0.5 - moundX, z + 0.5 - moundZ) > 3.9
                        && Math.hypot(x + 0.5 - (tx + 0.5), z + 0.5 - (inner + 0.5)) <= 6.5);
        innerSpots.add(new int[]{tx + 4, inner + 2});
        statues(g, fy, innerSpots.toArray(int[][]::new), tx + 0.5, inner + 0.5, true,
                statueNbt("phosphor", "gate:ss_honey_phosphor_inner", "phosphor", "phosphor"));
        // outside: the outer statue on a stone pad by the mouth, the ground in front kept clear
        for (int x = tx - 3; x <= tx + 5; x++) for (int z = outer - 3; z < outer; z++) for (int y = fy; y <= fy + 4; y++)
            if (g.idAt(x, y, z) != null) g.set(x, y, z, GordoHomes.AIR);
        int[] out = statues(g, fy, new int[][]{{tx + 4, outer - 2}, {tx + 4, outer - 3}, {tx - 3, outer - 2}, {tx - 3, outer - 3},
                {tx + 5, outer - 1}, {tx + 3, outer - 3}}, tx + 0.5, outer + 0.5, true,
                statueNbt("phosphor", "gate:ss_honey_phosphor_outer", "phosphor", "phosphor")).getFirst();
        for (int y = base - 2; y <= base; y++) g.set(out[0], y, out[1], GordoHomes.rockAt(0x40E1L, skin, out[0], y, out[1]));
        // the ridge's sides stood as flat walls (it is square in plan): bury them in a mound. Last, so the doors' frames,
        // the statues and the ways in are all set already (mantle only fills what the template leaves to the world);
        // the outer door's way in is kept clear
        mantle(g, skin, 0x40E1L, tx - 7, outer, tx + 7, inner, fy + 7, base,
                (x, z) -> z < outer + 1 && x >= tx - 4 && x <= tx + 6);
    }

    // --- 9c. SS Angler Cave (50, 78): the blue side ---
    /**
     * SR2's Angler Gordo: at the end of a long, winding purple cave tunnel, dark but for scattered glow shrooms and a
     * few star glows (Anglers carry their own lure light).
     */
    private static CompoundTag buildSsAnglerCave() {
        int n = 47, h = 22, base = 4;
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Skin skin = new GordoHomes.Skin("mcslime:starlight_blue_grass", "mcslime:ss_blue_sand", "mcslime:ss_magenta_rock",
                "mcslime:ss_cave_rock", "mcslime:ss_cave_rock", "mcslime:ss_star_glow");
        GordoHomes.Hill hill = new GordoHomes.Hill(0xA4C1EL, c, c, base).size(16.5, 11, 15.5)
                .chamber(c, c - 7, 6.5, 5.5, 6, 2.8).mouth(2.2, 4.0, 3.2);
        GordoHomes.build(g, hill, skin, n, h, n, 0);
        // SR2 cave rock with one purple rock layer; lit by its glow shrooms (and the Angler's own lure)
        GordoHomes.Cave cave = GordoHomes.SR2_CAVE.withBand("mcslime:ss_magenta_rock").withLight(null);
        GordoHomes.skinCave(g, hill, n, h, n, cave);
        double[][] anglerKeep = {{c, c - 8, 2.6}};
        GordoHomes.furnish(g, hill, cave.furnishing(skin), n, h, n, 67, anglerKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:starlight_glow_shroom_pink", 0.22, 13, anglerKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:starlight_glow_shroom_blue", 0.16, 15, anglerKeep);
        // portal flow type C: the Angler Gordo plugs a geyser alcove at the tunnel's end; the geyser throws you up a
        // shaft into a sealed grotto with a treasure pod
        gordoGeyser(g, (int) c, base + 1, (int) (c - 10), -1, 6, "link:ss_angler_cave", "mcslime:sr2_cave_wall", "mcslime:sr2_cave_floor");
        // the geyser's shaft and grotto stood out of the hill's back as a 5 x 4 x 11 block of flat-faced rock: bury it
        mantle(g, skin, 0xA4C1EL, (int) c - 2, (int) (c - 10) - 3, (int) c + 2, (int) (c - 10), base + 1 + 6 + 3, base);
        g.addGordo(c, base + 1.0, c - 8, "angler", "link:ss_angler_cave");
        return g.toNbt();
    }

    // --- 9d. SS Hunter Cave (69, 91): the blue side ---
    /**
     * SR2's Hunter Gordo: in a softly lit cave of SR2 cave rock with one blue crystal rock layer, blue glow shrooms on its
     * floor.
     */
    private static CompoundTag buildSsHunterCave() {
        int n = 45, h = 24, base = 4;
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Skin skin = new GordoHomes.Skin("mcslime:starlight_blue_grass", "mcslime:ss_blue_sand", "mcslime:ss_blue_rock",
                "mcslime:ss_cyan_rock", "mcslime:ss_blue_sand", "mcslime:ss_star_glow");
        GordoHomes.Hill hill = new GordoHomes.Hill(0x4B7E8L, c, c, base).size(15.5, 12, 14.5)
                .chamber(c, c - 2, 7, 6, 7, 3.2).mouth(2.6, 4.2, 1.8);
        GordoHomes.build(g, hill, skin, n, h, n, 0);
        // SR2 cave rock with one blue crystal rock layer; hidden lights (the shrooms alone left it too dark, review round 2)
        GordoHomes.Cave cave = GordoHomes.SR2_CAVE.withBand("mcslime:ss_blue_rock");
        GordoHomes.skinCave(g, hill, n, h, n, cave);
        double[][] hunterKeep = {{c, c - 6.8, 2.6}, {c, c - 9, 2.2}};
        GordoHomes.furnish(g, hill, cave.furnishing(skin), n, h, n, 69, hunterKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:starlight_glow_shroom_blue", 0.32, 19, hunterKeep);
        // portal flow type C: the Hunter Gordo plugs a shortcut tunnel out through the back of the hill
        int tx = (int) c;
        // a round, gently wandering bore (it was a square 3 x 3 box, flat walls and roof; review "a wall too flat"): an
        // arch off a flat floor, its width and height breathing along it, always at least 3 wide and 3 high to walk
        for (int z = (int) (c - 8); z >= (int) (c - 18); z--) {
            double off = 0.7 * GordoHomes.noise(0x4B7E8L + 71, z / 5.0, 0.5, 0.5);
            for (int dx = -4; dx <= 4; dx++) for (int y = base; y <= base + 6; y++) {
                int x = tx + dx;
                double w = 2.5 + 0.6 * GordoHomes.rough(0x4B7E8L + 73, x, y, z, 3), hh = 3.7 + 0.8 * GordoHomes.rough(0x4B7E8L + 75, x, 0, z, 4);
                double u = (x + 0.5 - (tx + 0.5) - off) / w, v = (y + 0.5 - (base + 1)) / hh;
                boolean core = Math.abs(dx) <= 1 && y > base && y <= base + 3;
                boolean in = y > base && (core || u * u + v * v < 1);
                if (!hill.rock(x, y, z) && g.idAt(x, y, z) == null) {   // past the hill: just the way out, no walls
                    if (in) g.set(x, y, z, "minecraft:cave_air");
                    continue;
                }
                if (in) g.set(x, y, z, "minecraft:cave_air");
                else if (u * u + v * v < 1.7 || y == base && Math.abs(dx) <= 2)
                    g.set(x, y, z, y == base ? "mcslime:sr2_cave_floor" : "mcslime:sr2_cave_wall");
            }
        }
        g.addGordo(c, base + 1.0, c - 6.8, "hunter", "link:ss_hunter_cave");
        gordoWall(g, tx - 4, base + 1, (int) (c - 9), tx + 4, base + 6, (int) (c - 8), "link:ss_hunter_cave");   // the whole bore
        return g.toNbt();
    }

    // --- 10. SS Labyrinth Rift (96, 98): the Flutter Gordo's garden ruin ---
    /** Side of the rift room's square footprint (template x and z). */
    public static final int RIFT_SIZE = 32;
    /** The Flutter Gordo's spot (template, continuous) on top of its round platform, against the wall. */
    public static final double RIFT_GORDO_X = 16.0, RIFT_GORDO_Y = 6.0, RIFT_GORDO_Z = 20.6;
    /** The wall's front face (template z): everything from here back is the wall and its hidden room. */
    public static final int RIFT_WALL_Z = 22;

    /**
     * SR2's Flutter Gordo in its garden ruin: the Gordo sits on a round stone platform of three tiers, each narrower
     * than the one below with a pale bevelled lip, right against a tall wall of the labyrinth's lavender stones. Behind
     * it a big crack splits the wall, fourteen blocks tall, narrow at both ends: open one block deep, then filled with
     * dark rift seal stones (the crack's shadowed depth) that hide a small room with the portal to the Grey
     * Labyrinth; when the Gordo bursts the seal stones are blown out and the crack opens into the room
     * ({@code com.pryuan.mcslime.world.RiftWallBurst}). Around the platform lie
     * fallen blocks and broken columns, four antler-branched white trees with round pink, violet and blue crowns,
     * pink and blue grass with tufts, glow shrooms and moondew. The processor list mcslime:ss_labyrinth_rift keeps
     * the room facing its own z+ toward the giant wall however the jigsaw turns it (FixedFacingProcessor); cave air
     * carves the hidden room out of the terrain's wall.
     */
    /** How far the Strand rift's template reaches below its garden's ground (the underground cave). */
    public static final int SS_RIFT_DEPTH = 26;

    /** The rift's underground cave (template cells, after the shift): a rough box under the garden and the wall. */
    static final int SS_CAVE_X0 = 2, SS_CAVE_X1 = 30, SS_CAVE_Z0 = 2, SS_CAVE_Z1 = 29, SS_CAVE_FLOOR = 3;

    /**
     * The way down (user: a naturally eroded stair, long and winding): a spur of rock from the beam door, east along
     * the inside of the wall, then switching back and forth down the cave's north half to its floor. Each point
     * {x, z, floor top}; under 0.75 down a block along it, so it is walked in single steps.
     */
    static final double[][] SS_STAIR = {{21, 26, 31.5}, {28.5, 26, 25.5}, {29, 20.5, 21.5}, {24, 18.5, 18.5}, {19, 22, 15.5},
            {14, 25.5, 12.5}, {12.5, 20.5, 9.5}, {17, 17.5, 7}, {22, 15, 4.5}, {26, 12, 3}};

    /** The cave's roof: under the garden 4 blocks of rock below its ground; under the wall higher, under its stones. */
    private static int ssCaveCeil(int z) {
        return z <= RIFT_WALL_Z + 1 ? SS_RIFT_DEPTH - 4 : SS_RIFT_DEPTH + 1;
    }

    /** The cave's own floor: level in the north, climbing westward in terraces to the gate in the south hall. */
    private static int ssCaveFloor(int x, int z) {
        if (z <= 17) return SS_CAVE_FLOOR + Math.clamp((19 - x) / 2, 0, 3);
        return SS_CAVE_FLOOR + (GordoHomes.rough(0x55ADL, x, 0, z, 4.0) > 0.45 ? 1 : 0);
    }

    /** {distance from the stair's line, the floor top there (its height along the line), the line's half width there}. */
    static double[] ssStairAt(double x, double z) {
        double best = Double.MAX_VALUE, h = 0, run = 0, at = 0;
        for (int i = 0; i + 1 < SS_STAIR.length; i++) {
            double[] a = SS_STAIR[i], b = SS_STAIR[i + 1];
            double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
            double t = Math.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / (len * len), 0, 1);
            double d = Math.hypot(x - a[0] - t * dx, z - a[1] - t * dz);
            if (d < best) { best = d; h = a[2] + (b[2] - a[2]) * t; at = run + t * len; }
            run += len;
        }
        // narrow where it runs inside the wall, then wider and uneven: worn away more in some places than others
        double hw = at < 7.5 ? 1.5 : 1.9 + 0.55 * Math.sin(at * 0.7) + 0.35 * Math.sin(at * 1.9 + 1.3);
        return new double[]{best, h, hw};
    }

    /**
     * Carves the Strand rift's way down (template cells, after the shift) from the beam door at {@code doorX} (its
     * floor {@code y - 1}): the eroded stair, the cave round it up to its rough roof; lines it all in dark cave rock
     * and returns where the gate stands {x, y, z}.
     */
    private static int[] ssRiftPassage(TemplateGrid g, int doorX, int y, int n) {
        java.util.List<int[]> open = new java.util.ArrayList<>();
        java.util.Set<Long> floors = new java.util.HashSet<>();
        for (int x = 1; x < n - 1; x++) for (int z = 1; z < n - 1; z++) {
            double[] st = ssStairAt(x + 0.5, z + 0.5);
            double d = st[0], hw = st[2];
            boolean stair = d <= hw && (x > doorX || st[1] < y - 6);   // (not back through the puzzle room)
            int e = Math.min(Math.min(x - SS_CAVE_X0, SS_CAVE_X1 - x), Math.min(z - SS_CAVE_Z0, SS_CAVE_Z1 - z));
            double rough = GordoHomes.rough(0x55ABL, x, 0, z, 3.0);
            boolean cave = e >= 0 && e >= 2 * (rough + 0.5) - 0.6;   // ragged walls
            if (!stair && !cave) continue;
            int ceil = ssCaveCeil(z) - Math.max(0, 3 - e) - (rough > 0.3 ? 1 : 0);
            int f, top;
            if (stair) {
                f = (int) Math.floor(st[1]);
                double worn = GordoHomes.rough(0x55AEL, x, f, z, 2.0);
                if (d > hw - 0.9 && worn > 0.15) f--;   // its edges crumbled a block lower
                top = cave ? Math.max(f + 4, ceil) : f + 4;
            } else {
                f = ssCaveFloor(x, z);
                if (d < hw + 3.5) f = Math.max(f, (int) Math.floor(st[1] - 2.3 * (d - hw)));   // the spur's flanks, sloping out like scree
                f = Math.min(f, ceil);   // (a flank higher than the roof is just rock: nothing of the wall or the room above is touched)
                top = ceil;
            }
            boolean pale = stair && x > doorX && GordoHomes.rough(0x55AFL, x, f, z, 1.5) > 0.35;   // here and there an old worn step
            boolean path = !stair && z <= 17 && Math.abs(z - 10) <= 2 && x <= 26;   // the old way up to the gate
            g.set(x, f, z, pale || path ? ((x + z) % 4 == 0 ? "mcslime:ss_ruin_stone" : "mcslime:ss_ruin_stone_pale") : "mcslime:ss_cave_rock");
            floors.add(((long) x << 32) | ((long) f << 16) | z);
            if (cave || stair && f < SS_RIFT_DEPTH) for (int v = f - 1; v >= SS_CAVE_FLOOR; v--) g.set(x, v, z, "mcslime:ss_cave_rock");   // solid beneath
            for (int v = f + 1; v <= top; v++) {
                g.set(x, v, z, "minecraft:cave_air");
                open.add(new int[]{x, v, z});
            }
        }
        // the lining: a shell two blocks thick of dark cave rock round the way, laid by the template itself (not left
        // to the terrain: an underground cave or water there stays out); steps stay pale. Every other cell of the
        // template's underground part is left unset, so the terrain there is untouched (as structure_void)
        int[][] six = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        java.util.List<int[]> shell = new java.util.ArrayList<>();
        for (int[] c : open) for (int[] d : six) {
            int x = c[0] + d[0], v = c[1] + d[1], z = c[2] + d[2];
            String id = g.idAt(x, v, z);
            if (id != null && isOpen(id)) continue;
            if (floors.contains(((long) x << 32) | ((long) v << 16) | z)) { shell.add(new int[]{x, v, z}); continue; }
            if (id != null && (id.startsWith("mcslime:plort_door") || id.startsWith("mcslime:ss_rift_seal"))) continue;
            g.set(x, v, z, "mcslime:ss_cave_rock");
            shell.add(new int[]{x, v, z});
        }
        for (int[] c : shell) for (int[] d : six) {   // the second layer: only where nothing is set yet (terrain)
            int x = c[0] + d[0], v = c[1] + d[1], z = c[2] + d[2];
            if (v < SS_RIFT_DEPTH && g.idAt(x, v, z) == null) g.set(x, v, z, "mcslime:ss_cave_rock");
        }
        int gx = 7, gz = 10;
        return new int[]{gx, ssCaveFloor(gx, gz) + 1, gz};
    }

    /**
     * Glow shrooms along the way's edges, and a big mushroom either side of the gate (SR2 7:40:36: mushrooms by the
     * frame): a pale stem, a blue cap, glow shrooms on top.
     */
    private static void ssRiftShrooms(TemplateGrid g, int[] gate) {
        int k = 0;
        for (int x = 1; x < g.sx() - 1; x++) for (int z = 1; z < g.sz() - 1; z++) for (int y = 1; y < g.sy() - 1; y++) {
            if (y >= SS_RIFT_DEPTH && z <= RIFT_WALL_Z) continue;   // not out in the garden
            if (!"minecraft:cave_air".equals(g.idAt(x, y, z))) continue;
            String below = g.idAt(x, y - 1, z);
            if (below == null || !(below.startsWith("mcslime:ss_ruin_stone") || below.equals("mcslime:ss_cave_rock"))) continue;
            boolean edge = false;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if ("mcslime:ss_cave_rock".equals(g.idAt(x + d[0], y, z + d[1]))) edge = true;
            if (!edge || Math.floorMod(x * 7 + z * 3 + y, 9) != 0) continue;
            g.set(x, y, z, (k++ & 1) == 0 ? "mcslime:starlight_glow_shroom_blue" : "mcslime:starlight_glow_shroom_pink");
        }
        for (int side : new int[]{-1, 1}) {
            int mx = gate[0] + 4, mz = gate[2] + side * 5, base = gate[1];
            if (!"minecraft:cave_air".equals(g.idAt(mx, base, mz))) continue;
            for (int y = base; y < base + 4; y++) g.set(mx, y, mz, "minecraft:mushroom_stem");
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                int cy = base + 4 - (Math.abs(dx) == 2 || Math.abs(dz) == 2 ? 1 : 0);
                if ("minecraft:cave_air".equals(g.idAt(mx + dx, cy, mz + dz))) g.set(mx + dx, cy, mz + dz, "mcslime:starlight_blue_leaves");
            }
            if ("minecraft:cave_air".equals(g.idAt(mx, base + 5, mz))) g.set(mx, base + 5, mz, "mcslime:starlight_glow_shroom_blue");
        }
    }

    private static CompoundTag buildSsLabyrinthRift() {
        final int n = RIFT_SIZE, h = 44, wz = RIFT_WALL_Z;
        TemplateGrid g = new TemplateGrid(n, h, n);
        java.util.SplittableRandom r = new java.util.SplittableRandom(0xF1077E2L);
        final double pcx = 16.0, pcz = 20.0;   // platform centre

        // the ground: pink and blue grass in soft patches
        for (int x = 0; x < n; x++) for (int z = 0; z < wz; z++) {
            double v = Math.sin(x * 0.37 + z * 0.11) + Math.cos(z * 0.29 - x * 0.07) + 0.6 * Math.sin((x + z) * 0.71);
            g.set(x, 0, z, v > 0.15 ? "mcslime:starlight_pink_grass" : "mcslime:starlight_blue_grass");
        }

        // the wall: courses of big stones (6 high, 12 long, running bond), a seam under and left of each stone, a
        // pale top edge, one tone per stone; the crown rounds off in uneven slabs
        String[] tones = {"mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone", "mcslime:ss_ruin_stone_pale", "mcslime:ss_ruin_stone_rose"};
        for (int x = 0; x < n; x++) {
            int crown = 36 + (int) Math.round(2.5 * Math.sin(x * 0.45) + 1.5 * Math.cos(x * 0.9 + 1.0));
            for (int z = wz; z < n; z++) {
                int top = z == wz ? crown - 1 : crown;   // the front edge of the crown bevelled
                for (int y = 0; y <= top; y++) {
                    int row = (y - 1) / 6, fy = Math.floorMod(y - 1, 6);
                    int shift = (row & 1) * 6, col = Math.floorDiv(x + shift, 12), fa = Math.floorMod(x + shift, 12);
                    String b;
                    if (y == 0) b = "mcslime:ss_ruin_stone";
                    else if (fy == 0 || fa == 0) b = "mcslime:ss_ruin_seam";
                    else if (fy == 5 || y == top) b = "mcslime:ss_ruin_stone_pale";
                    else b = tones[Math.floorMod(col * 7 + row * 3, tones.length)];
                    g.set(x, y, z, b);
                }
            }
        }
        // stones standing proud of the face, here and there
        for (int i = 0; i < 6; i++) {
            int row = 2 + r.nextInt(4), x0 = r.nextInt(n - 10);
            if (row * 6 + 2 <= 20 && x0 + 10 >= 9 && x0 + 1 <= 23) continue;   // not across the crack
            for (int x = x0 + 1; x < x0 + 11; x++) for (int y = row * 6 + 2; y <= row * 6 + 5; y++)
                g.set(x, y, wz - 1, y == row * 6 + 5 ? "mcslime:ss_ruin_stone_pale" : "mcslime:ss_ruin_stone");
        }

        // the crack: fourteen blocks tall, up to four wide, narrow at the foot and the top, wandering side to side
        // with a ragged lip, three or four blocks deep and narrowing inward. Its first block is open; behind that
        // seal stones fill it (blown out when the Gordo bursts). Dark cave rock lines it, dark seams edge its lip.
        final int cy0 = 6, cy1 = 19;
        for (int y = cy0; y <= cy1; y++) {
            double t = (y - cy0 + 0.5) / (cy1 - cy0 + 1);
            double cx = 16.0 + 0.7 * Math.sin(y * 0.9 + 0.4) + 0.35 * Math.sin(y * 2.3);
            double hw = 0.5 + 1.75 * Math.pow(Math.sin(Math.PI * t), 0.6) + 0.3 * Math.sin(y * 1.7 + 1.0);
            for (int x = 10; x <= 22; x++) for (int z = wz; z <= wz + 3; z++) {
                double lip = z == wz ? 0.45 * Math.sin(y * 2.9 + (x < cx ? 0.0 : 2.2)) + 0.2 : 0.0;   // the ragged lip
                double off = Math.abs(x + 0.5 - cx), reach = hw + lip - 0.3 * (z - wz);
                boolean way = x >= 15 && x <= 16 && y <= cy0 + 1;   // the way in, 2 wide and 2 high
                if (off <= reach || way) g.set(x, y, z, z == wz ? "minecraft:cave_air" : "mcslime:ss_rift_seal");
            }
        }
        for (int x = 8; x <= 24; x++) for (int y = cy0 - 1; y <= cy1 + 1; y++) for (int z = wz; z <= wz + 4; z++) {
            if (isCrack(g, x, y, z)) continue;
            boolean nextToCrack = false;
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, -1}})
                if (isCrack(g, x + d[0], y + d[1], z + d[2])) nextToCrack = true;
            if (nextToCrack) g.set(x, y, z, z == wz ? "mcslime:ss_ruin_seam" : "mcslime:ss_cave_rock");
        }
        // a few pink glow shrooms on the ledges of its open lip
        int shrooms = 0;
        for (int y = cy0 + 3; y <= cy1 - 1 && shrooms < 3; y += 3) for (int x = 12; x <= 20; x++) {
            if (!"minecraft:cave_air".equals(g.idAt(x, y, wz)) || isCrack(g, x, y - 1, wz)) continue;
            g.set(x, y, wz, "mcslime:starlight_glow_shroom_pink");
            shrooms++;
            break;
        }

        // the hidden room: cave air (carves the terrain's wall too), a pale floor, glowing corners, the portal
        int rx0 = 12, rx1 = 19, rz0 = wz + 2, rz1 = wz + 7, ry0 = 6, ry1 = 13;
        for (int x = rx0 - 1; x <= rx1 + 1; x++) for (int z = rz0; z <= rz1 + 1; z++) {
            g.set(x, ry0 - 1, z, "mcslime:ss_ruin_stone_pale");
            g.set(x, ry1 + 1, z, "mcslime:ss_ruin_stone_pale");
        }
        for (int x = rx0; x <= rx1; x++) for (int z = rz0; z <= rz1; z++) for (int y = ry0; y <= ry1; y++)
            g.set(x, y, z, "minecraft:cave_air");
        for (int[] c : new int[][]{{rx0, rz1}, {rx1, rz1}, {rx0, rz0}, {rx1, rz0}})
            for (int y = ry0; y <= ry1; y++) g.set(c[0], y, c[1], y % 3 == 0 ? "mcslime:ss_star_glow" : "mcslime:ss_ruin_carving");
        for (int x = rx0 + 1; x < rx1; x++) for (int y = ry0 + 1; y < ry1; y++)
            if ((x + y) % 4 == 0) g.set(x, y, rz1 + 1, "mcslime:ss_ruin_carving");
        // portal flow type A: once the Flutter Gordo has burst the wall open, the room's beam puzzle (the lamp's beam
        // bounced off a Radiant Projector onto the receiver)...
        // ...which opens the beam door in the room's east wall; behind it, carved rough into the ruin wall, the rainbow
        // arch with the 3 x 3 portal to the Grey Labyrinth (LabyrinthGateway)
        String starBeam = com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_STARLIGHT_LABYRINTH;
        beamPuzzle(g, ry0, new int[]{rx0 + 1, rz0 + 1}, "east", new int[]{rx1 - 1, rz0 + 1}, "north", new int[]{rx1 - 1, rz1 - 1},
                com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_STARLIGHT_LABYRINTH);
        for (int[] d : new int[][]{{rx0 + 1, rz0 + 1}, {rx1 - 1, rz0 + 1}, {rx1 - 1, rz1 - 1}}) g.set(d[0], ry0 - 1, d[1], "mcslime:ss_ruin_stone_pale");


        // the platform: three round tiers (2, 2 and 1 high), each with a pale bevelled lip, butting onto the wall
        double[][] tiers = {{1, 2, 8.6}, {3, 4, 6.3}, {5, 5, 4.2}};   // y0, y1, radius
        for (double[] t : tiers) {
            for (int x = 0; x < n; x++) for (int z = 0; z < wz; z++) {
                double d = Math.hypot(x + 0.5 - pcx, z + 0.5 - pcz);
                for (int y = (int) t[0]; y <= (int) t[1]; y++) {
                    boolean topLayer = y == (int) t[1];
                    double rad = topLayer ? t[2] - 0.6 : t[2];   // the bevel: the top layer a little in
                    if (d > rad) continue;
                    String b = topLayer && d > rad - 1.1 ? "mcslime:ss_ruin_stone_pale"
                            : y == (int) t[0] && d > rad - 1.1 ? "mcslime:ss_ruin_seam" : "mcslime:ss_ruin_stone";
                    if (y == 5 && d < 1.6) b = "mcslime:ss_ruin_carving";   // the boss under the Gordo
                    g.set(x, y, z, b);
                }
            }
        }

        // fallen blocks and broken columns around the platform
        List<double[]> taken = new ArrayList<>();
        taken.add(new double[]{pcx, pcz, 10});
        int placed = 0;
        for (int tries = 0; tries < 200 && placed < 11; tries++) {
            double x = 1.5 + r.nextDouble() * (n - 3), z = 1.5 + r.nextDouble() * (wz - 3);
            if (blocked(taken, x, z, 2.2)) continue;
            taken.add(new double[]{x, z, 2.2});
            placed++;
            int bx = (int) x, bz = (int) z, kind = r.nextInt(4);
            if (kind == 0) {   // a broken column: pale shaft on a seam base, a ragged top
                int hh = 2 + r.nextInt(4);
                for (int y = 1; y <= hh; y++) {
                    String b = y == 1 ? "mcslime:ss_ruin_seam" : y == hh ? "mcslime:ss_ruin_stone_pale" : "mcslime:ss_ruin_stone";
                    g.set(bx, y, bz, b);
                    if (y <= 2) { g.set(bx + 1, y, bz, b); g.set(bx, y, bz + 1, b); g.set(bx + 1, y, bz + 1, b); }
                    else if (y < hh) g.set(bx + 1, y, bz, b);
                }
            } else if (kind == 1) {   // a fallen column lying on the grass, its drum ends pale
                boolean alongX = r.nextBoolean();
                int len = 3 + r.nextInt(3);
                for (int i = 0; i < len; i++) {
                    int px = alongX ? bx + i : bx, pz = alongX ? bz : bz + i;
                    String b = i == 0 || i == len - 1 ? "mcslime:ss_ruin_stone_pale" : "mcslime:ss_ruin_stone";
                    if (pz < wz - 1) g.set(px, 1, pz, b);
                }
            } else {   // a tumbled block of the wall, some tipped onto a smaller one
                int sx = 2 + r.nextInt(2), sy = 1 + r.nextInt(2), sz = 2;
                String b = r.nextBoolean() ? "mcslime:ss_ruin_stone" : "mcslime:ss_ruin_stone_rose";
                for (int x2 = 0; x2 < sx; x2++) for (int y2 = 1; y2 <= sy; y2++) for (int z2 = 0; z2 < sz; z2++)
                    if (bz + z2 < wz - 1) g.set(bx + x2, y2, bz + z2, y2 == sy ? "mcslime:ss_ruin_stone_pale" : b);
                if (kind == 3) g.set(bx + sx, 1, bz, "mcslime:ss_ruin_seam");
            }
        }

        // four antler trees: a white trunk forking into curved branches, each ending in a round crown
        String[] crowns = {"mcslime:starlight_pink_leaves", "mcslime:starlight_violet_leaves", "mcslime:starlight_blue_leaves",
                "mcslime:starlight_pink_leaves"};
        double[][] spots = {{4.5, 6.5}, {27.5, 5.5}, {3.5, 17.5}, {28.5, 16.5}};
        for (int i = 0; i < spots.length; i++) {
            double tx = spots[i][0], tz = spots[i][1];
            taken.add(new double[]{tx, tz, 3});
            int trunk = 4 + r.nextInt(2);
            for (int y = 1; y <= trunk; y++) g.set((int) tx, y, (int) tz, "mcslime:ss_mangrove_wood");
            int branches = 3;
            double phase = r.nextDouble() * Math.PI * 2;
            for (int b = 0; b < branches; b++) {
                double ang = phase + b * Math.PI * 2 / branches + r.nextDouble() * 0.6;
                double reach = 2.8 + r.nextDouble() * 1.4, rise = 3.5 + r.nextDouble() * 2.5;
                double ex = tx + Math.cos(ang) * reach, ez = tz + Math.sin(ang) * reach, ey = trunk + rise;
                for (double s = 0; s <= 1.0001; s += 0.08) {   // the branch curves up: out first, then up
                    double px = tx + (ex - tx) * Math.sqrt(s), pz = tz + (ez - tz) * Math.sqrt(s), py = trunk + (ey - trunk) * s * s;
                    g.set((int) Math.floor(px), (int) Math.floor(py), (int) Math.floor(pz), "mcslime:ss_mangrove_wood");
                }
                double cr = 2.3 + r.nextDouble() * 0.7;
                for (int x = (int) (ex - 4); x <= ex + 4; x++) for (int z = (int) (ez - 4); z <= ez + 4; z++)
                    for (int y = (int) (ey - 2); y <= ey + 4; y++) {
                        double d = Math.hypot(Math.hypot(x + 0.5 - ex, z + 0.5 - ez), (y + 0.5 - ey - 1.2) * 1.25);
                        if (d <= cr && z < wz && z >= 0 && x >= 0 && x < n) {
                            if (!g.has(x, y, z)) g.set(x, y, z, crowns[i]);
                        }
                    }
            }
        }

        // tufts, glow shrooms and moondew on the open grass (the Flutter Gordo eats only moondew nectar)
        for (int x = 0; x < n; x++) for (int z = 0; z < wz - 1; z++) {
            if (g.has(x, 1, z)) continue;
            double v = r.nextDouble();
            boolean pink = "mcslime:starlight_pink_grass".equals(g.idAt(x, 0, z));
            if (v < 0.07) g.set(x, 1, z, "mcslime:moondew_flower");
            else if (v < 0.30) g.set(x, 1, z, pink ? "mcslime:ss_pink_tuft" : "mcslime:ss_blue_tuft");
            else if (v < 0.33) g.set(x, 1, z, pink ? "mcslime:starlight_glow_shroom_pink" : "mcslime:starlight_glow_shroom_blue");
        }

        nodeRuin(g, 4, 1, 11, "node:starlight_south");
        // user: the passage goes underground, a big cave. The template reaches SS_RIFT_DEPTH below the garden (its
        // ground stays at RIFT_FLOOR_Y: the structure's start_height is that much lower); past the beam door a
        // tunnel steps down inside the wall, then a ledge down the cave's east side, then the cave floor climbs in
        // terraces to the square frame (SR2 7:40, t=27605-27636: the dark blue cave, the portal frame at its end)
        final int D = SS_RIFT_DEPTH;
        TemplateGrid big = g.shiftedUp(D);
        int[] gateAt = ssRiftPassage(big, rx1 + 1, ry0 + D, n);
        // the giant wall's back is the template's edge: its last row stays rock, so the passage never opens out there
        for (int y = 0; y < big.sy(); y++) for (int i = 0; i < n; i++) {
            if (isOpen(big.idAt(i, y, n - 1))) big.set(i, y, n - 1, "mcslime:ss_cave_rock");
            if (i > wz && isOpen(big.idAt(n - 1, y, i))) big.set(n - 1, y, i, "mcslime:ss_cave_rock");
        }
        LabyrinthGateway.beamDoor(big, rx1 + 1, ry0 + D, 26, false, starBeam);
        LabyrinthGateway.arch(big, gateAt[0], gateAt[1], gateAt[2], 1, 0, starBeam, portalNbt("portal:labyrinth_water_overworld", starBeam,
                "portal:labyrinth_water_dim", "mcslime:grey_labyrinth", com.pryuan.mcslime.dimension.LabyrinthDimension.WATER_ENTRY_POS), "minecraft:soul_lantern",
                com.pryuan.mcslime.world.gateway.RainbowArch.Style.STRAND);   // SR2 7:40:36: the thick lintel over square pillars
        LabyrinthGateway.lichen(big, 2, 4, 2, 30, ry0 + D + 4, 30, 0x55AAL, 0.2);
        ssRiftShrooms(big, gateAt);
        big.addGordo(RIFT_GORDO_X, RIFT_GORDO_Y + D, RIFT_GORDO_Z, "flutter", "link:ss_flutter_rift", 180F);   // faces out over its garden (z-)
        return big.toNbt();
    }

    // --- 10b. SS Flutter Ledge (63, 108): SR2's blue-side Flutter door, away from the Flutter Gordo ---
    /** Where the Flutter statue may stand (template x, z), on the grass before the crag; the door is at x 16, z 14. */
    public static final int[][] FLUTTER_STATUE_SPOTS = {{13, 8}, {11, 9}, {16, 7}, {14, 5}, {10, 6}, {17, 9}, {12, 4}};

    /**
     * SR2's blue-side Flutter door ("look up against the walls"): a 5 x 5 door high in the flat face of a blue rock
     * crag on the open strand, on a ledge reached by tumbled stones stepping up from the grass; behind it a small
     * room with a treasure pod (the Sureshot Module in SR2). The Flutter statue that opens it stands on the grass
     * before the crag. It stands well away from the Flutter Gordo's rift (the user's call).
     */
    private static CompoundTag buildSsFlutterLedge() {
        final int n = 33, h = 26, base = 4, wz = 14, dx = 16, fy = base + 8;   // face plane z, door centre x, door floor
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Skin skin = new GordoHomes.Skin("mcslime:starlight_blue_grass", "mcslime:ss_blue_sand", "mcslime:ss_blue_rock",
                "mcslime:ss_cyan_rock", "mcslime:ss_blue_sand", "mcslime:ss_star_glow");
        // the crag: a rounded blue rock ridge, highest behind the door, its front a sheer face at z = wz (ragged
        // away from the door), grass on top, footing down into the ground
        for (int x = 2; x <= n - 3; x++) for (int z = wz - 1; z <= n - 3; z++) {
            double ax = Math.abs(x + 0.5 - (dx + 0.5)) / 14.0, az = (z + 0.5 - wz) / (n - 3 - wz);
            double edge = Math.hypot(ax, Math.max(0, az - 0.35) / 0.65);
            if (edge > 1) continue;
            int face = wz + (Math.abs(x - dx) <= 5 ? 0 : (int) Math.round(1.2 + 1.2 * GordoHomes.noise(0xF1A7L, x / 3.0, 0.5, 0.5)));
            if (z < face) continue;
            int top = base + (int) Math.round(15 - 9 * edge * edge + 1.3 * GordoHomes.noise(0xF1A7L, x / 4.0, 1.5, z / 4.0));
            for (int y = base - 3; y <= top && y < h; y++) g.set(x, y, z, y == top ? skin.top() : GordoHomes.rockAt(0xF1A7L, skin, x, y, z));
        }
        // the grass before the crag (the steps and the statue stand on it)
        for (int x = 4; x <= n - 5; x++) for (int z = 1; z < wz; z++) {
            if (g.idAt(x, base, z) != null || Math.hypot((x - dx) / 12.0, (z - wz) / 13.0) > 1) continue;
            g.set(x, base, z, skin.top());
            for (int y = base - 2; y < base; y++) g.set(x, y, z, "mcslime:ss_blue_sand");
            for (int y = base + 1; y <= base + 3; y++) g.set(x, y, z, GordoHomes.AIR);
        }
        flutterDoor(g, skin, wz, dx, fy, base);
        statues(g, base + 1, FLUTTER_STATUE_SPOTS, dx + 0.5, wz + 0.5, true, statueNbt("flutter", "gate:ss_flutter_door", "flutter", "flutter"));
        return g.toNbt();
    }

    /**
     * The Flutter door in a rock face at z = {@code wz} (template), door centre x {@code dx}, its floor y {@code fy}:
     * a ledge three deep along the face, tumbled stones stepping up to it from the grass (top at {@code ground}),
     * and a small room with a treasure pod behind the door. Cave air carves the room and the way up out of the rock.
     */
    private static void flutterDoor(TemplateGrid g, GordoHomes.Skin skin, int wz, int dx, int fy, int ground) {
        // the ledge: three deep along the face, pale lip
        for (int x = dx - 4; x <= dx + 4; x++) for (int z = wz - 3; z < wz; z++) for (int y = fy - 2; y < fy; y++)
            g.set(x, y, z, y == fy - 1 && z == wz - 3 ? "mcslime:ss_ruin_stone_pale" : GordoHomes.rockAt(0xF1A8L, skin, x, y, z));
        for (int x = dx - 4; x <= dx + 4; x++) for (int z = wz - 3; z < wz; z++) for (int y = fy; y <= fy + 5; y++) g.set(x, y, z, "minecraft:cave_air");
        // the steps: tumbled blocks, one lower each, from the ledge's east end down to the grass
        for (int k = 0; fy - 2 - k > ground; k++) {
            int z = wz - 4 - k, top = fy - 2 - k;
            for (int x = dx + 3; x <= dx + 4; x++) {
                for (int y = ground - 1; y <= top; y++) g.set(x, y, z, y == top ? "mcslime:ss_ruin_stone_pale" : (k & 1) == 0 ? "mcslime:ss_ruin_stone" : "mcslime:ss_ruin_stone_rose");
                for (int y = top + 1; y <= top + 3; y++) g.set(x, y, z, "minecraft:cave_air");
            }
        }
        // the room behind the door
        for (int x = dx - 3; x <= dx + 3; x++) for (int z = wz + 1; z <= wz + 4; z++) {
            g.set(x, fy - 1, z, "mcslime:ss_ruin_stone_pale");
            for (int y = fy; y <= fy + 4; y++) g.set(x, y, z, "minecraft:cave_air");
        }
        g.set(dx - 3, fy + 4, wz + 4, "mcslime:ss_star_glow");
        g.set(dx + 3, fy + 4, wz + 4, "mcslime:ss_star_glow");
        g.set(dx, fy, wz + 3, "mcslime:treasure_pod");
        doorway(g, dx, fy, wz, true, "gate:ss_flutter_door", "minecraft:cave_air");
    }

    /** The Flutter Gordo's crack: its open lip or the seal stones filling it. */
    private static boolean isCrack(TemplateGrid g, int x, int y, int z) {
        String id = g.idAt(x, y, z);
        return "minecraft:cave_air".equals(id) || "mcslime:ss_rift_seal".equals(id);
    }

    private static boolean blocked(List<double[]> taken, double x, double z, double rad) {
        for (double[] t : taken) if (Math.hypot(x - t[0], z - t[1]) < rad + t[2]) return true;
        return false;
    }

    // --- 11. PB Saber Return (0, -108) ---
    /**
     * SR2's Saber Gordo out in the open on Powderfall's snowy bluffs, beside the 3 x 3 portal back to Ember on a low
     * ruined platform and the Powderfall map node. No air and no floor slab: the template sets only its own pieces,
     * so the snow, the ground and its plants stay as the world made them, and the structure's beard_thin levels the
     * ground under it with a slope at its edges instead of a cut. Frost shrubs, frost flowers, snow drifts and small
     * ice crystal clusters lie scattered round it.
     */
    private static CompoundTag buildPbSaberReturn() {
        TemplateGrid g = new TemplateGrid(18, 5, 18);   // low: beard_thin carves only the box, so keep it shallow
        int pcx = 9, pcz = 11;
        // the only air: head room over the pads and round the Gordo (snow drifts there would bury them)
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int k = 2; k <= 3; k++) g.set(pcx + dx, k, pcz + dz, "minecraft:air");
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.hypot(dx, dz) < 2.4) g.set(9 + dx, 2, 5 + dz, "minecraft:air");
        // the platform: a foundation of the bluff's rock under the pads, a raised rim of dressed stones round them,
        // and broken paving round its foot (some taken by the ground)
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            int x = pcx + dx, z = pcz + dz;
            double d = Math.hypot(dx, dz) + 0.6 * GordoHomes.noise(0x5ABE0L, x / 2.0, 0.5, z / 2.0);
            boolean pad = Math.abs(dx) <= 1 && Math.abs(dz) <= 1, rim = Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && !pad;
            if (pad || rim) {
                g.set(x, 0, z, RUIN_ROCK);
                if (rim && !(Math.abs(dx) == 2 && Math.abs(dz) == 2)) g.set(x, 1, z, GordoHomes.hash(0x5ABE1L, x, 1, z) < 0.3 ? RUIN_WEATHERED : RUIN_DRESSED);
            } else if (d < 3.6 && GordoHomes.hash(0x5ABE2L, x, 0, z) < 0.55) {
                g.set(x, 0, z, GordoHomes.hash(0x5ABE3L, x, 0, z) < 0.4 ? RUIN_ERODED : RUIN_WEATHERED);
            }
        }
        // the arrival from the vault: it shares the vault statues' flag, so whoever arrives finds it already lit
        CompoundTag pad = portalNbt("portal:powderfall_to_ember", "gate:ev_waterfall_vault",
                "portal:ember_to_powderfall", "minecraft:overworld", -1016, 86, -1208);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) g.set(pcx + dx, 1, pcz + dz, "mcslime:story_portal", pad.copy());
        // the map node in a small ruin west of it, on a patch of ground of its own (the ruin needs a floor to lie on)
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (Math.hypot(dx, dz) < 3.2) g.set(3 + dx, 0, 5 + dz, RUIN_ROCK);
        nodeRuin(g, 3, 1, 5, "node:powderfall", new double[]{pcx + 0.5, pcz + 0.5, 3.6}, new double[]{9.5, 5.0, 2.8}, new double[]{3.5, 8.5, 2.2});
        // scattered (not in rows): frost shrubs and flowers, snow drifts, little clusters of ice crystals
        java.util.Random r = new java.util.Random(0x5ABE4L);
        java.util.List<double[]> taken = new ArrayList<>(List.of(new double[]{pcx + 0.5, pcz + 0.5, 3.8}, new double[]{9.5, 5.0, 2.8},
                new double[]{3.5, 5.5, 3.4}));
        int placed = 0;
        for (int tries = 0; tries < 400 && placed < 16; tries++) {
            int x = 1 + r.nextInt(16), z = 1 + r.nextInt(16);
            if (blocked(taken, x + 0.5, z + 0.5, 1.2)) continue;
            double v = r.nextDouble();
            if (v < 0.25) {   // an ice crystal cluster: a spire with a shorter one leaning beside it
                int h = 1 + r.nextInt(2);
                for (int k = 1; k <= h; k++) g.set(x, k, z, k == h ? "minecraft:blue_ice" : "minecraft:packed_ice");
                int[] side = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}[r.nextInt(4)];
                g.set(x + side[0], 1, z + side[1], "minecraft:blue_ice");
                taken.add(new double[]{x + 0.5, z + 0.5, 2.2});
            } else if (v < 0.5) {
                g.set(x, 1, z, "minecraft:snow[layers=" + (2 + r.nextInt(3)) + "]");
                if (r.nextBoolean()) g.set(x + 1, 1, z, "minecraft:snow[layers=1]");
                taken.add(new double[]{x + 0.5, z + 0.5, 1.4});
            } else if (v < 0.8) {
                g.set(x, 1, z, "mcslime:pb_frost_shrub");
                taken.add(new double[]{x + 0.5, z + 0.5, 1.6});
            } else {
                g.set(x, 1, z, "mcslime:pb_frost_flower");
                taken.add(new double[]{x + 0.5, z + 0.5, 1.2});
            }
            placed++;
        }
        // portal flow type B: the Saber Gordo sits on a dais over a hidden 3 x 3 portal home (niche C), which rises
        // into the dais where it sat once it bursts
        hiddenPad(g, 9, 1, 5, portalNbt("portal:shortcut_saber", "link:pb_saber_return", "portal:niche_saber",
                "minecraft:overworld", 0, 73, 0));
        g.addGordo(9.5, 2.0, 5.5, "saber", "link:pb_saber_return");
        return g.toNbt();
    }

    /**
     * Rainbow Fields' map node (it reveals Rainbow Fields on the map), off the spawn plateau on the grass north of its
     * boulder rim: the same small ruin as every other node, on a floor no more than one block up (the node is
     * becoming a low ground device, so nothing here leans on its height or a pillar), with the ground in front of it,
     * left clear for two or three blocks on three sides. No floor slab and no fill: the ruin's paving is
     * set into the ground and everything else is the world's own.
     */
    private static CompoundTag buildRfRainbowNode() {
        TemplateGrid g = new TemplateGrid(11, 5, 11);
        int c = 5;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (Math.hypot(dx, dz) < 3.2) g.set(c + dx, 0, c + dz, RUIN_ROCK);
        g.set(c, 3, c, "minecraft:air");   // head room over the node
        g.set(c, 4, c, "minecraft:air");
        // the piece takes a random rotation, so the stumps keep to one side and the other three stay clear: whichever
        // way the player comes from the plateau, the ground before the node is open for two or three blocks
        nodeRuin(g, c, 1, c, "node:rainbow_fields", new double[]{c + 0.5, c + 3.5, 2.6}, new double[]{c + 3.5, c + 0.5, 2.6},
                new double[]{c - 2.5, c + 0.5, 2.6});
        return g.toNbt();
    }

    // --- portal flow helpers (docs/collab/portal_flow.md) ---

    /** The approved 3 x 3 story portal: nine pads on level {@code y} round ({@code cx}, {@code cz}), all carrying {@code pad}. */
    static void pad3(TemplateGrid g, int cx, int y, int cz, CompoundTag pad) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) g.set(cx + dx, y, cz + dz, "mcslime:story_portal", pad.copy());
    }

    /**
     * A B-type return portal hidden under its Gordo (SR2: the Gordo sits on the portal and the portal is there once it
     * bursts): a 3 x 3 dais of the zone's dressed stone on level {@code y}, the Gordo on top, and the nine pads one block
     * under it, marked Hidden. When the pads' flag (the Gordo's link) unlocks, each pad swaps places with the stone over
     * it ({@code StoryPortalBlockEntity}), so the portal rises into the dais exactly where the Gordo sat.
     */
    static void hiddenPad(TemplateGrid g, int cx, int y, int cz, CompoundTag pad) {
        CompoundTag hidden = pad.copy();
        hidden.putBoolean("Hidden", true);
        pad3(g, cx, y - 1, cz, hidden);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            g.set(cx + dx, y, cz + dz, dx == 0 && dz == 0 ? RUIN_WEATHERED : RUIN_DRESSED);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int k = 1; k <= 2; k++) {
            String at = g.idAt(cx + dx, y + k, cz + dz);
            if (at == null || isPlant(at)) g.set(cx + dx, y + k, cz + dz, "minecraft:cave_air");   // head room once it is up
        }
    }

    static CompoundTag barrierNbt(String linkId) {
        CompoundTag t = new CompoundTag();
        t.putString("id", "mcslime:gordo_barrier");
        t.putString("LinkId", linkId);
        return t;
    }

    /**
     * The Gordo's bulk for walkers (a player walks through the Gordo entity): every open cell of the box (air, plants,
     * cells the template leaves to the world) becomes a Gordo barrier tied to {@code linkId}, gone when that Gordo
     * bursts. The box is the passage the Gordo plugs, Gordo and all, wall to wall and up to its roof.
     */
    static void gordoWall(TemplateGrid g, int x0, int y0, int z0, int x1, int y1, int z1, String linkId) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) {
            String id = g.idAt(x, y, z);
            if (id == null || isOpen(id) || isPlant(id)) g.set(x, y, z, "mcslime:gordo_barrier", barrierNbt(linkId));
        }
    }

    /**
     * A story portal's site (SR2: the portal is a round stone disc set into a natural rock platform among ancient
     * ruins): the 3 x 3 portal on a slightly raised platform of local rock with a ragged edge, ruin paving round it,
     * and on a ring outside it a broken arch, stumps of pillar and a bit of low wall, all LocalStoneProcessor markers
     * (each zone's own stone). {@code y} is the pads' level; ruins keep out of {@code clear} (x, z, radius), and the
     * way onto the platform from ({@code ax}, {@code az}) stays open. One clear block of ground round the 3 x 3.
     */
    static void portalSite(TemplateGrid g, int cx, int y, int cz, CompoundTag pad, long seed, double ax, double az, double[]... clear) {
        java.util.Random r = new java.util.Random(seed + layout * 977L);
        double inA = Math.atan2(az - cz - 0.5, ax - cx - 0.5);
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            int x = cx + dx, z = cz + dz;
            double d = Math.hypot(dx, dz), n = GordoHomes.noise(seed, x / 2.5, y, z / 2.5);
            if (d + 0.9 * n < 4.7) {   // the platform: rock at the pads' level out to ~3.4, a step down to ~4.6
                boolean top = d + 0.9 * n < 3.5 || Math.abs(dx) <= 2 && Math.abs(dz) <= 2;
                for (int k = 1; k <= 3; k++) {
                    String under = g.idAt(x, y - k, z);
                    if (k == 1 || under == null || isOpen(under) || isPlant(under)) g.set(x, y - k, z, RUIN_ROCK);
                }
                g.set(x, y, z, top ? RUIN_ROCK : "minecraft:cave_air");
                for (int k = 1; k <= 4; k++) g.set(x, y + k, z, "minecraft:cave_air");
                if (top && (Math.abs(dx) >= 2 || Math.abs(dz) >= 2)) {   // ruin paving on the rim round the pads
                    double v = r.nextDouble();
                    g.set(x, y, z, v < 0.45 ? RUIN_DRESSED : v < 0.7 ? RUIN_WEATHERED : RUIN_ROCK);
                }
            } else if (d < 6.2 && r.nextDouble() < 0.5) {   // scattered paving round the foot, some taken by the ground
                String at = g.idAt(x, y - 1, z);
                if (at != null && !isOpen(at) && !isPiece(at) && (g.idAt(x, y, z) == null || isOpen(g.idAt(x, y, z)) || isPlant(g.idAt(x, y, z)))) {
                    g.set(x, y - 1, z, r.nextDouble() < 0.3 ? RUIN_ERODED : RUIN_WEATHERED);
                }
            }
        }
        pad3(g, cx, y, cz, pad);
        // ruins on the ring 5.5 .. 7 out: a broken arch across from the way in, stumps and a bit of wall elsewhere
        java.util.function.BiPredicate<Integer, Integer> free = (x, z) -> {
            for (double[] k : clear) if (Math.hypot(x + 0.5 - k[0], z + 0.5 - k[1]) < k[2]) return false;
            double a = Math.atan2(z - cz, x - cx), da = Math.abs(Math.IEEEremainder(a - inA, 2 * Math.PI));
            if (da < 0.55) return false;   // the way in
            String below = g.idAt(x, y - 1, z), at = g.idAt(x, y, z);
            return below != null && !isOpen(below) && !isPiece(below) && (at == null || isOpen(at) || isPlant(at));
        };
        double archA = inA + Math.PI + (r.nextDouble() - 0.5) * 0.6;
        for (int side : new int[]{-1, 1}) {   // the arch's two legs, 3 apart across the ring, one broken short
            double a = archA + side * 0.30;
            int x = cx + (int) Math.round(Math.cos(a) * 6), z = cz + (int) Math.round(Math.sin(a) * 6);
            if (!free.test(x, z)) continue;
            int h = side < 0 ? 5 : 2 + r.nextInt(2);
            for (int k = 0; k < h; k++) g.set(x, y + k, z, k == h - 1 && side > 0 ? RUIN_WEATHERED : RUIN_DRESSED);
            if (side < 0) {   // the lintel's surviving stub, reaching toward the broken leg
                int lx = cx + (int) Math.round(Math.cos(archA) * 6), lz = cz + (int) Math.round(Math.sin(archA) * 6);
                if (g.idAt(lx, y + 4, lz) == null || isOpen(g.idAt(lx, y + 4, lz))) g.set(lx, y + 4, lz, RUIN_WEATHERED);
                g.set(x, y + 5, z, RUIN_WEATHERED);
            }
        }
        int pieces = 3 + r.nextInt(2);
        for (int i = 0; i < 24 && pieces > 0; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = 5.5 + r.nextDouble() * 1.5;
            int x = cx + (int) Math.round(Math.cos(a) * d), z = cz + (int) Math.round(Math.sin(a) * d);
            if (Math.abs(Math.IEEEremainder(a - archA, 2 * Math.PI)) < 0.6 || !free.test(x, z)) continue;
            if (r.nextInt(3) == 0) {   // a bit of low wall along the ring
                double ta = a + Math.PI / 2;
                for (int k = -1; k <= 1; k++) {
                    int wx = x + (int) Math.round(Math.cos(ta) * k), wz = z + (int) Math.round(Math.sin(ta) * k);
                    if (!free.test(wx, wz)) continue;
                    g.set(wx, y, wz, RUIN_DRESSED);
                    if (k == 0 || r.nextBoolean()) g.set(wx, y + 1, wz, k == 0 ? RUIN_WEATHERED : RUIN_DRESSED);
                }
            } else {
                int h = 1 + r.nextInt(3);
                for (int k = 0; k < h; k++) g.set(x, y + k, z, k == h - 1 ? RUIN_WEATHERED : RUIN_DRESSED);
                int fx = x + r.nextInt(3) - 1, fz = z + r.nextInt(3) - 1;   // a fallen piece beside it
                if (free.test(fx, fz)) g.set(fx, y, fz, RUIN_RUBBLE);
            }
            pieces--;
        }
    }

    /**
     * Buries a box the template built out of hard planes (a Gordo's stash or geyser shell, the Phosphor tunnel's
     * outcrop) where it stands out of its hill. Every cell the template leaves to the world round the box's footprint
     * ({@code x0..x1}, {@code z0..z1}) is raised into a lumpy mound of the hill's own rock with its grass on top, the
     * mound a block over the box's top ({@code topY}) and falling away from it by about a block and a third per block
     * out, down to {@code fromY}. So the shell's flat faces and square top end up inside the hill instead of standing
     * out of it (review: "some Gordo caves have one wall that is too flat"). Only cells the template leaves to the world
     * are filled: the cave, the hill and the pieces keep what they are. Columns {@code keep} accepts are left alone
     * (a door's way in).
     */
    static void mantle(TemplateGrid g, GordoHomes.Skin skin, long seed, int x0, int z0, int x1, int z1, int topY, int fromY,
                       java.util.function.BiPredicate<Integer, Integer> keep) {
        final double fall = 1.35;
        int reach = (int) Math.ceil((topY + 2 - fromY) / fall) + 2;
        for (int x = x0 - reach; x <= x1 + reach; x++) for (int z = z0 - reach; z <= z1 + reach; z++) {
            if (x < 0 || z < 0 || x >= g.sx() || z >= g.sz() || keep.test(x, z)) continue;
            double dx = Math.max(0, Math.max(x0 - x, x - x1)), dz = Math.max(0, Math.max(z0 - z, z - z1));
            double d = Math.hypot(dx, dz);
            int top = (int) Math.floor(topY + 1.6 - fall * d + 1.8 * GordoHomes.rough(seed + 61, x, 0, z, 4.5));
            if (d == 0) top = Math.max(top, topY + 1);   // at least a block of cover over the box
            // down to the ground by the template's edge, so the mound never ends in a cut face there
            int edge = Math.min(Math.min(x, z), Math.min(g.sx() - 1 - x, g.sz() - 1 - z));
            top = Math.min(top, fromY - 1 + (int) Math.floor(edge * fall));
            int highest = -1;
            for (int y = fromY; y <= top && y < g.sy(); y++) {
                if (g.idAt(x, y, z) != null) continue;
                g.set(x, y, z, GordoHomes.rockAt(seed, skin, x, y, z));
                highest = y;
            }
            if (highest >= 0 && g.idAt(x, highest + 1, z) == null) g.set(x, highest, z, skin.top());
        }
    }

    static void mantle(TemplateGrid g, GordoHomes.Skin skin, long seed, int x0, int z0, int x1, int z1, int topY, int fromY) {
        mantle(g, skin, seed, x0, z0, x1, z1, topY, fromY, (x, z) -> false);
    }

    /**
     * What a C-type Gordo guards (SR2: every Gordo blocks the way to something): a stash alcove right behind it, 3 wide,
     * 3 high and {@code depth} deep from row {@code z0} on along {@code uz}, walled in {@code wall} with a treasure pod
     * at its back. The Gordo's barrier fills the alcove's mouth, so there is no reaching the pod (on foot or by jetpack)
     * until it bursts. {@code x} is the alcove's middle column, {@code y} its floor (air) level.
     */
    static void gordoStash(TemplateGrid g, int x, int y, int z0, int uz, int depth, String linkId, String wall, String floor) {
        for (int k = 0; k <= depth; k++) for (int dx = -2; dx <= 2; dx++) for (int h = -1; h <= 3; h++) {
            int z = z0 + uz * k;
            boolean inside = k < depth && Math.abs(dx) <= 1 && h >= 0 && h <= 2;
            String at = g.idAt(x + dx, y + h, z);
            if (inside) g.set(x + dx, y + h, z, "minecraft:cave_air");
            else if (h == -1 && Math.abs(dx) <= 1 && k < depth) g.set(x + dx, y + h, z, floor);
            else if (at == null || !isOpen(at) || k > 0) g.set(x + dx, y + h, z, wall);
        }
        g.set(x, y, z0 + uz * (depth - 1), "mcslime:treasure_pod");
        g.set(x + 1, y + 2, z0 + uz * (depth - 1), "minecraft:light[level=9]");
        gordoWall(g, x - 1, y, z0, x + 1, y + 2, z0, linkId);
    }

    /**
     * A C-type Gordo's geyser: a geyser in a 3 x 3 alcove right behind the Gordo, under a shaft {@code rise} blocks up
     * to a small grotto with a treasure pod on its floor's far side. The Gordo's barrier fills the alcove's mouth and
     * caps the geyser, so the grotto can't be reached until it bursts. Same frame as {@link #gordoStash}.
     */
    static void gordoGeyser(TemplateGrid g, int x, int y, int z0, int uz, int rise, String linkId, String wall, String floor) {
        int gz = z0 + uz * 2;
        for (int k = 0; k <= 3; k++) for (int dx = -2; dx <= 2; dx++) for (int h = -1; h <= rise + 3; h++) {
            int z = z0 + uz * k;
            boolean alcove = k < 3 && Math.abs(dx) <= 1 && h >= 0 && h <= 2;
            boolean shaft = k >= 1 && k < 3 && Math.abs(dx) <= 1 && h > 2 && h <= rise;
            boolean grotto = k < 3 && Math.abs(dx) <= 1 && h > rise && h <= rise + 2;
            if (alcove || shaft || grotto) g.set(x + dx, y + h, z, "minecraft:cave_air");
            else if (h == -1 && Math.abs(dx) <= 1 && k < 3) g.set(x + dx, y + h, z, floor);
            else g.set(x + dx, y + h, z, wall);
        }
        for (int dx = -1; dx <= 1; dx++) g.set(x + dx, y + rise, z0, floor);   // the grotto's floor ledge over the alcove mouth
        g.set(x, y, gz, "mcslime:geyser");
        g.set(x, y + rise + 1, z0, "mcslime:treasure_pod");
        g.set(x + 1, y + rise + 2, z0, "minecraft:light[level=9]");
        gordoWall(g, x - 1, y, z0, x + 1, y + 2, z0, linkId);
    }

    /**
     * A beam-door puzzle (SR2: a lamp's beam, bounced off a Radiant Projector onto the receiver, lights the portal):
     * devices stand on level {@code y} with their upper halves set too (a template's blocks get no onPlace): the light
     * source at {@code src} facing {@code srcDir}, the projector at {@code p1} turned the wrong way ({@code p1Dir};
     * clicking it turns it), the receiver at {@code orb} unlocking {@code gate}. The beam's row is cleared of rock.
     */
    static void beamPuzzle(TemplateGrid g, int y, int[] src, String srcDir, int[] p1, String p1Dir, int[] orb, String gate) {
        for (int[][] seg : new int[][][]{{src, p1}, {p1, orb}}) {
            int x0 = Math.min(seg[0][0], seg[1][0]), x1 = Math.max(seg[0][0], seg[1][0]);
            int z0 = Math.min(seg[0][1], seg[1][1]), z1 = Math.max(seg[0][1], seg[1][1]);
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int k = 0; k <= 1; k++) g.set(x, y + k, z, "minecraft:cave_air");
        }
        g.set(src[0], y, src[1], "mcslime:light_source[facing=" + srcDir + "]");
        g.set(p1[0], y, p1[1], "mcslime:radiant_projector[facing=" + p1Dir + "]");
        CompoundTag o = new CompoundTag();
        o.putString("id", "mcslime:light_orb");
        o.putString("GateId", gate);
        g.set(orb[0], y, orb[1], "mcslime:light_orb", o);
        for (int[] d : new int[][]{src, p1, orb}) {
            g.set(d[0], y + 1, d[1], "mcslime:prisma_upper");
            g.set(d[0], y - 1, d[1], RUIN_DRESSED);
        }
    }

    /** A portal switch (the texture session's {@code mcslime:portal_switch}), off, its mirror toward {@code facing}. */
    static void portalSwitch(TemplateGrid g, int x, int y, int z, String facing) {
        g.set(x, y, z, "mcslime:portal_switch[facing=" + facing + ",active=false]");
        g.set(x, y + 1, z, "minecraft:cave_air");
        g.set(x, y + 2, z, "minecraft:cave_air");
        g.set(x, y - 1, z, RUIN_DRESSED);
    }

    /** The topmost cell of column (x, z) that is not open (rock, ground, pieces), or -1. */
    static int topSolid(TemplateGrid g, int x, int z) {
        for (int y = g.sizeY() - 1; y >= 0; y--) {
            String id = g.idAt(x, y, z);
            if (id != null && !isOpen(id) && !isPlant(id)) return y;
        }
        return -1;
    }

    /**
     * Where a Rainbow Fields switch portal comes out (portal flow type A; SR2: you arrive on a natural rock platform
     * in the open, ancient ruins round it): the 3 x 3 portal on a platform of the zone's rock a block over the ground,
     * a broken arch, stumps and a bit of wall round it. It shares the switch's flag, so it stays dark (no beam, no
     * travel) until the switch at the other end is pressed. Template y 1 is the ground, the pads y 2.
     */
    private static CompoundTag buildArrival(String linkId, String flag, String targetLinkId, int tx, int ty, int tz, long seed) {
        TemplateGrid g = new TemplateGrid(17, 9, 17);   // low: beard_thin carves only the box
        portalSite(g, 8, 2, 8, portalNbt(linkId, flag, targetLinkId, "minecraft:overworld", tx, ty, tz), seed, 8.5, 16.5);
        return g.toNbt();
    }

    // --- BlockEntity NBT Helpers ---
    private static CompoundTag portalNbt(String linkId, String unlockFlag, String targetLinkId,
                                         String targetDim, int tx, int ty, int tz) {
        CompoundTag t = new CompoundTag();
        t.putString("id", "mcslime:story_portal");
        t.putString("LinkId", linkId);
        t.putString("UnlockFlag", unlockFlag);
        t.putString("TargetLinkId", targetLinkId);
        t.putString("TargetDimension", targetDim);
        t.putInt("TargetX", tx);
        t.putInt("TargetY", ty);
        t.putInt("TargetZ", tz);
        return t;
    }

    /**
     * A pad into the Grey Labyrinth: its fallback target is the zone's arrival spot (Lava or Waterworks), the same
     * one {@code LabyrinthDimension} lands the player on, not a hand-copied coordinate that drifts when L1 moves it.
     */
    private static CompoundTag portalNbt(String linkId, String unlockFlag, String targetLinkId,
                                         String targetDim, net.minecraft.core.BlockPos target) {
        return portalNbt(linkId, unlockFlag, targetLinkId, targetDim, target.getX(), target.getY(), target.getZ());
    }

    /**
     * Stands the statues on spots (template x, z, all at height {@code y}) picked for this {@link #layout}: shuffled
     * by the layout, at least 3 apart where they can be, each turned to face the door at ({@code doorX}, {@code doorZ}).
     * Returns the spots used, in the statues' order.
     */
    private static java.util.List<int[]> statues(TemplateGrid g, int y, int[][] spots, double doorX, double doorZ, boolean doorAlongX, CompoundTag... nbts) {
        java.util.List<int[]> pool = new ArrayList<>(java.util.Arrays.asList(spots));
        java.util.Collections.shuffle(pool, new java.util.Random(0x57A7_0E5L + layout * 0x9E3779B9L + spots[0][0] * 31L + spots[0][1]));
        // never in the way through the door: spots straight in front of the opening (within its width) go last
        int half = com.pryuan.mcslime.block.PlortDoorBlockEntity.STORY_SIZE / 2;
        pool.sort(java.util.Comparator.comparingInt(sp -> Math.abs((doorAlongX ? sp[0] + 0.5 - doorX : sp[1] + 0.5 - doorZ)) <= half + 0.5 ? 1 : 0));
        java.util.List<int[]> picked = new ArrayList<>();
        for (int[] s : pool) {
            boolean apart = picked.size() < nbts.length;
            for (int[] p : picked) apart &= Math.hypot(p[0] - s[0], p[1] - s[1]) >= 3;
            if (apart) picked.add(s);
        }
        for (int[] s : pool) if (picked.size() < nbts.length && !picked.contains(s)) picked.add(s);
        for (int i = 0; i < nbts.length; i++) {
            int[] s = picked.get(i);
            g.set(s[0], y, s[1], "mcslime:plort_statue[facing=" + statueFacing(s, doorX, doorZ, doorAlongX) + "]", nbts[i]);
        }
        return picked.subList(0, nbts.length);
    }

    /** Keep-clear circles (x, z, radius) for every statue spot, plus {@code more}. */
    private static double[][] spotsClear(int[][] spots, double[]... more) {
        java.util.List<double[]> out = new ArrayList<>();
        for (int[] p : spots) out.add(new double[]{p[0] + 0.5, p[1] + 0.5, 1.6});
        out.addAll(java.util.Arrays.asList(more));
        return out.toArray(double[][]::new);
    }

    /**
     * A statue faces the way its door faces out (the user: the statue faces the same way as the door's outer side, so
     * a player standing outside the door sees both from the front): the door's normal, toward the side the statue is on.
     */
    public static String statueFacing(int[] spot, double doorX, double doorZ, boolean doorAlongX) {
        return doorAlongX ? (spot[1] + 0.5 >= doorZ ? "south" : "north") : (spot[0] + 0.5 >= doorX ? "east" : "west");
    }

    /** The horizontal facing nearest the direction (dx, dz). */
    private static String facing(double dx, double dz) {
        return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
    }

    /**
     * Cells in the box (at height {@code y}) a statue can stand on: solid floor under, air for three blocks (a floor
     * plant may be replaced), and passing {@code keep}.
     */
    private static java.util.List<int[]> openSpots(TemplateGrid g, int y, int x0, int x1, int z0, int z1, java.util.function.BiPredicate<Integer, Integer> keep) {
        java.util.List<int[]> out = new ArrayList<>();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            String floor = g.idAt(x, y - 1, z);
            if (floor == null || isOpen(floor) || isPlant(floor) || !keep.test(x, z)) continue;
            String at = g.idAt(x, y, z);
            if (at == null || !(isOpen(at) || isPlant(at))) continue;
            if (!isOpen(g.idAt(x, y + 1, z)) || !isOpen(g.idAt(x, y + 2, z))) continue;
            out.add(new int[]{x, z});
        }
        return out;
    }

    static boolean isOpen(String id) {
        return "minecraft:air".equals(id) || "minecraft:cave_air".equals(id);
    }

    private static boolean isPlant(String id) {
        return id != null && (id.contains("shroom") || id.contains("amethyst_cluster") || id.contains("short_grass") || id.contains("fern")
                || id.contains("tuft") || id.contains("moondew") || id.contains("flower"));
    }

    // LocalStoneProcessor's markers: each becomes the local stone where the structure lands
    static final String RUIN_ROCK = "minecraft:infested_stone", RUIN_DRESSED = "minecraft:infested_stone_bricks",
            RUIN_WEATHERED = "minecraft:infested_cracked_stone_bricks", RUIN_RUBBLE = "minecraft:infested_cobblestone",
            RUIN_ERODED = "minecraft:infested_mossy_stone_bricks";

    /** True for the template's working pieces (doors, statues, portals, nodes, pods, geysers, lights): ruins never cover them. */
    private static boolean isPiece(String id) {
        return id != null && (id.contains("door") || id.contains("statue") || id.contains("portal") || id.contains("node")
                || id.contains("treasure") || id.contains("geyser") || id.contains("light") || id.contains("lantern")
                || id.contains("glow") || id.contains("jigsaw") || id.contains("water") || id.contains("lava"));
    }

    /**
     * SR2's doors sit deep in the rock: a thick, ragged frame of rock round the 5 x 5 opening (wider at the bottom,
     * jutting blocks and broken edges, thinning out into the wall), in the door's plane and jutting a block or two out
     * of it either side, never in front of the opening itself. Marker rock, so it takes the zone's cave rock.
     */
    private static void doorFrame(TemplateGrid g, int x, int y, int z, boolean alongX) {
        // the rock round the doorway is no flat frame on a flat wall (the user: "你生成的牆他周圍的牆都太平了"): a
        // lumpy halo of rock blocks of uneven size swelling out of the wall on both sides (up to three blocks proud
        // near the opening, less further out), in layered bands of the local rock's tones with scree at its foot,
        // fading into the wall two to five blocks out
        int half = com.pryuan.mcslime.block.PlortDoorBlockEntity.STORY_SIZE / 2, top = com.pryuan.mcslime.block.PlortDoorBlockEntity.STORY_SIZE - 1;
        long seed = 0xD00FL + x * 341L + z * 7919L + y;
        for (int a = -half - 6; a <= half + 6; a++) for (int j = -1; j <= top + 5; j++) for (int o = -3; o <= 3; o++) {
            if (Math.abs(a) <= half && j >= 0 && j <= top) continue;   // the opening and the way through it
            if (j < 0 && o != 0) continue;
            double ea = Math.max(0, Math.abs(a) - half), ej = j < 0 ? 0 : Math.max(0, j - top);
            // big blocky lumps: noise sampled on a coarse 2-block lattice, so the rock comes in chunks, not single cells
            double lump = GordoHomes.noise(seed, Math.floorDiv(a, 2) / 1.3, Math.floorDiv(j, 2) / 1.3, o / 1.7);
            double fine = GordoHomes.noise(seed + 7, a / 1.4, j / 1.4, o / 1.4);
            double e = Math.hypot(ea, ej) + 1.1 * lump + 0.45 * fine;
            int ao = Math.abs(o);
            double reach = ao == 0 ? 4.4 - 0.10 * j : ao == 1 ? 2.9 - 0.10 * j : ao == 2 ? (j >= 0 ? 1.9 - 0.08 * j : -1) : (j >= 1 ? 1.0 : -1);
            if (e > reach) continue;
            int bx = alongX ? x + a : x + o, bz = alongX ? z + o : z + a, by = y + j;
            String id = g.idAt(bx, by, bz);
            if (isPiece(id)) continue;
            // on the passage side of a lump, keep the floor one block in front of the opening's edge walkable
            if (ao >= 1 && j == 0 && Math.abs(a) == half + 1 && ao <= 1) continue;
            // right beside the opening the rock stands out one block at most, so a tight vestibule is not crowded
            if (ao >= 2 && Math.abs(a) == half + 1 && j <= top) continue;
            // layered bands (the rock's strata) with eroded patches; loose rubble at the foot
            double band = (j + 1.2 * GordoHomes.noise(seed + 3, a / 3.0, 0.5, o / 3.0)) / 2.0;
            int layer = Math.floorMod((int) Math.floor(band), 3);
            String m = layer == 0 ? RUIN_ROCK : layer == 1 ? RUIN_WEATHERED : RUIN_ROCK;
            if (fine > 0.35) m = RUIN_ERODED;
            if (j <= 0 && ao >= 1) m = RUIN_RUBBLE;
            g.set(bx, by, bz, m);
        }
    }

    /**
     * A map node on a low plinth in a small ruin (the user found the bare node odd in a cave): broken paving round
     * it, one to three stumps of pillar or a bit of low wall and a few fallen stones, all LocalStoneProcessor markers,
     * so they take the stone of wherever the structure lands; some paving is taken by the ground. Stumps and stones
     * stand only on open floor and keep out of {@code clear} (x, z, radius): ways, doors, portals, statues, Gordos.
     */
    private static void nodeRuin(TemplateGrid g, int x, int y, int z, String nodeId, double[]... clear) {
        java.util.Random r = new java.util.Random(0x40DEL + x * 7919L + z * 31L + y + layout * 101L);
        java.util.function.BiPredicate<Integer, Integer> free = (cx, cz) -> {
            if (Math.abs(cx - x) <= 1 && Math.abs(cz - z) <= 1) return false;
            for (double[] k : clear) if (Math.hypot(cx + 0.5 - k[0], cz + 0.5 - k[1]) < k[2]) return false;
            return true;
        };
        // paving: the floor round the node, ragged edged, some of it gone to the ground
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            int px = x + dx, pz = z + dz;
            double d = Math.hypot(dx, dz) + 0.8 * GordoHomes.noise(0x40DFL, px / 2.0, y, pz / 2.0);
            if (d > 3.1) continue;
            String floor = g.idAt(px, y - 1, pz), above = g.idAt(px, y, pz);
            if (floor == null || isOpen(floor) || isPiece(floor) || isPiece(above)) continue;
            if (above != null && !isOpen(above) && !isPlant(above)) continue;
            double v = r.nextDouble();
            g.set(px, y - 1, pz, Math.abs(dx) <= 1 && Math.abs(dz) <= 1 ? RUIN_DRESSED : v < 0.2 ? RUIN_ERODED : v < 0.45 ? RUIN_WEATHERED : RUIN_DRESSED);
            if (above != null && isPlant(above)) g.set(px, y, pz, GordoHomes.AIR);
        }
        // the plinth: the node stands one up on a dressed block (where there is head room)
        boolean room = openAt(g.idAt(x, y + 1, z)) && openAt(g.idAt(x, y + 2, z));
        if (room) g.set(x, y, z, RUIN_DRESSED);
        g.set(x, room ? y + 1 : y, z, "mcslime:map_data_node", mapNodeNbt(nodeId));
        // stumps of pillar (one a bit of low wall) and fallen stones on the ring round it
        java.util.List<int[]> ring = new ArrayList<>();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double d = Math.hypot(dx, dz);
            if (d >= 2.2 && d <= 3.3 && free.test(x + dx, z + dz)) ring.add(new int[]{x + dx, z + dz});
        }
        java.util.Collections.shuffle(ring, r);
        int stumps = 1 + r.nextInt(3), placed = 0;
        for (int[] c : ring) {
            if (placed >= stumps) break;
            int h = 1 + r.nextInt(3);
            boolean ok = !isOpen(g.idAt(c[0], y - 1, c[1])) && g.idAt(c[0], y - 1, c[1]) != null;
            for (int k = 0; k <= h && ok; k++) ok = openAt(g.idAt(c[0], y + k, c[1])) || k == 0 && isPlant(g.idAt(c[0], y, c[1]));
            if (!ok) continue;
            for (int k = 0; k < h; k++) g.set(c[0], y + k, c[1], k == h - 1 && r.nextBoolean() ? RUIN_WEATHERED : RUIN_DRESSED);
            if (placed == 0 && h == 1) {   // a bit of low wall: the stump's neighbours along the ring
                for (int[] nb : new int[][]{{c[0] + 1, c[1]}, {c[0], c[1] + 1}}) {
                    if (free.test(nb[0], nb[1]) && openAt(g.idAt(nb[0], y, nb[1])) && openAt(g.idAt(nb[0], y + 1, nb[1]))
                            && g.idAt(nb[0], y - 1, nb[1]) != null && !isOpen(g.idAt(nb[0], y - 1, nb[1]))) g.set(nb[0], y, nb[1], RUIN_WEATHERED);
                }
            }
            placed++;
        }
        int stones = 2 + r.nextInt(3);
        for (int[] c : ring) {
            if (stones == 0) break;
            if (!openAt(g.idAt(c[0], y, c[1])) || g.idAt(c[0], y - 1, c[1]) == null || isOpen(g.idAt(c[0], y - 1, c[1]))) continue;
            g.set(c[0], y, c[1], RUIN_RUBBLE);
            stones--;
        }
    }

    /** Open for a ruin piece: air, or a cell the template leaves to the world (open ground in a garden). */
    private static boolean openAt(String id) {
        return id == null || isOpen(id);
    }

    private static CompoundTag statueNbt(String species, String gateId, String partId, String requiredPartsCsv) {
        CompoundTag t = new CompoundTag();
        t.putString("id", "mcslime:plort_statue");
        t.putString("RequiredSpecies", species);
        t.putString("GateId", gateId);
        t.putString("PartId", partId);
        t.putString("RequiredParts", requiredPartsCsv);
        return t;
    }

    private static CompoundTag doorNbt(String gateId) {
        CompoundTag t = new CompoundTag();
        t.putString("id", "mcslime:plort_door");
        t.putString("GateId", gateId);
        t.putInt("Width", com.pryuan.mcslime.block.PlortDoorBlockEntity.STORY_SIZE);    // SR2's 4.8 m square slab
        t.putInt("Height", com.pryuan.mcslime.block.PlortDoorBlockEntity.STORY_SIZE);
        return t;
    }

    /**
     * A 5 x 5 plort door (SR2's 4.8 m slab): its opening cleared with {@code air} and the controller at the bottom
     * centre ({@code x, y, z}), spanning x ({@code alongX}) or z. The controller puts the slab's other cells in itself.
     */
    private static void doorway(TemplateGrid g, int x, int y, int z, boolean alongX, String gateId, String air) {
        doorFrame(g, x, y, z, alongX);
        int size = com.pryuan.mcslime.block.PlortDoorBlockEntity.STORY_SIZE, half = size / 2;
        for (int a = -half; a <= half; a++) for (int j = 0; j < size; j++) g.set(alongX ? x + a : x, y + j, alongX ? z : z + a, air);
        g.set(x, y, z, "mcslime:plort_door[axis=" + (alongX ? "x" : "z") + "]", doorNbt(gateId));
    }

    private static void doorway(TemplateGrid g, int x, int y, int z, boolean alongX, String gateId) {
        doorway(g, x, y, z, alongX, gateId, GordoHomes.AIR);
    }

    private static CompoundTag mapNodeNbt(String nodeId) {
        CompoundTag t = new CompoundTag();
        t.putString("id", "mcslime:map_data_node");
        t.putString("NodeId", nodeId);
        return t;
    }

    /** Compact programmatic builder for MC 26.3 StructureTemplate {@code .nbt} files. */
    public static final class TemplateGrid {
        private final int sx, sy, sz;
        private final Map<String, Integer> paletteIndex = new LinkedHashMap<>();
        private final List<String> paletteList = new ArrayList<>();
        private final Map<Long, BlockCell> cells = new LinkedHashMap<>();
        private final List<CompoundTag> entities = new ArrayList<>();

        private record BlockCell(int x, int y, int z, int state, CompoundTag nbt) {}

        public TemplateGrid(int sx, int sy, int sz) {
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
        }

        public int sx() { return sx; }
        public int sy() { return sy; }
        public int sz() { return sz; }

        private int stateOf(String blockId) {
            return paletteIndex.computeIfAbsent(blockId, id -> {
                int idx = paletteList.size();
                paletteList.add(id);
                return idx;
            });
        }

        public void set(int x, int y, int z, String blockId) {
            set(x, y, z, blockId, null);
        }

        public void set(int x, int y, int z, String blockId, CompoundTag nbt) {
            if (x < 0 || x >= sx || y < 0 || y >= sy || z < 0 || z >= sz) return;
            long key = (((long) x) << 32) | (((long) y) << 16) | (z & 0xFFFFL);
            cells.put(key, new BlockCell(x, y, z, stateOf(blockId), nbt));
        }

        public boolean has(int x, int y, int z) {
            return cells.containsKey((((long) x) << 32) | (((long) y) << 16) | (z & 0xFFFFL));
        }

        public String idAt(int x, int y, int z) {
            BlockCell c = cells.get((((long) x) << 32) | (((long) y) << 16) | (z & 0xFFFFL));
            return c == null ? null : paletteList.get(c.state());
        }

        public void fill(int x0, int y0, int z0, int x1, int y1, int z1, String blockId) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    for (int x = x0; x <= x1; x++) {
                        set(x, y, z, blockId);
                    }
                }
            }
        }

        public void addGordo(double x, double y, double z, String species, String linkId, float yaw) {
            addGordo(x, y, z, species, linkId);
            CompoundTag nbt = entities.get(entities.size() - 1).getCompoundOrEmpty("nbt");
            ListTag rot = new ListTag();
            rot.add(net.minecraft.nbt.FloatTag.valueOf(yaw));
            rot.add(net.minecraft.nbt.FloatTag.valueOf(0F));
            nbt.put("Rotation", rot);
        }

        public void addGordo(double x, double y, double z, String species, String linkId) {
            CompoundTag nbt = new CompoundTag();
            nbt.putString("id", "mcslime:gordo_slime");
            nbt.putString("Species", species);
            if (linkId != null && !linkId.isEmpty()) {
                nbt.putString("LinkId", linkId);
            }
            addEntity(x, y, z, nbt);
        }

        public void addEntity(double x, double y, double z, CompoundTag nbt) {
            CompoundTag entry = new CompoundTag();
            ListTag pos = new ListTag();
            pos.add(DoubleTag.valueOf(x));
            pos.add(DoubleTag.valueOf(y));
            pos.add(DoubleTag.valueOf(z));
            entry.put("pos", pos);

            ListTag bpos = new ListTag();
            bpos.add(IntTag.valueOf((int) Math.floor(x)));
            bpos.add(IntTag.valueOf((int) Math.floor(y)));
            bpos.add(IntTag.valueOf((int) Math.floor(z)));
            entry.put("blockPos", bpos);
            entry.put("nbt", nbt);
            entities.add(entry);
        }

        /** Every cell whose block id starts with {@code prefix}: {x, y, z}. */
        public java.util.List<int[]> cellsOf(String prefix) {
            java.util.List<int[]> out = new ArrayList<>();
            for (BlockCell c : cells.values()) if (paletteList.get(c.state()).startsWith(prefix)) out.add(new int[]{c.x(), c.y(), c.z()});
            return out;
        }

        public @org.jspecify.annotations.Nullable CompoundTag nbtAt(int x, int y, int z) {
            BlockCell c = cells.get((((long) x) << 32) | (((long) y) << 16) | (z & 0xFFFFL));
            return c == null ? null : c.nbt();
        }

        public int sizeX() { return sx; }

        public int sizeZ() { return sz; }

        public int sizeY() { return sy; }

        /** The template's entities (Gordos), as written: {pos, blockPos, nbt}. */
        public java.util.List<CompoundTag> entities() { return java.util.Collections.unmodifiableList(entities); }

        /** A copy {@code d} taller, every block and entity {@code d} higher (room below for an underground part). */
        public TemplateGrid shiftedUp(int d) {
            TemplateGrid out = new TemplateGrid(sx, sy + d, sz);
            for (BlockCell c : cells.values()) out.set(c.x(), c.y() + d, c.z(), paletteList.get(c.state()), c.nbt());
            for (CompoundTag e : entities) {
                ListTag p = e.getListOrEmpty("pos");
                out.addEntity(p.getDoubleOr(0, 0), p.getDoubleOr(1, 0) + d, p.getDoubleOr(2, 0), e.getCompoundOrEmpty("nbt"));
            }
            return out;
        }

        public CompoundTag toNbt() {
            lastBuilt = this;
            CompoundTag root = new CompoundTag();
            root.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());

            ListTag sizeTag = new ListTag();
            sizeTag.add(IntTag.valueOf(sx));
            sizeTag.add(IntTag.valueOf(sy));
            sizeTag.add(IntTag.valueOf(sz));
            root.put("size", sizeTag);

            ListTag palTag = new ListTag();
            for (String id : paletteList) {
                CompoundTag p = new CompoundTag();
                int br = id.indexOf('[');   // "minecraft:light[level=11]": the id and its block-state properties
                p.putString("id", br < 0 ? id : id.substring(0, br));   // 26.3 block-state codec key (was "Name": every block loaded as air)
                if (br >= 0) {
                    CompoundTag props = new CompoundTag();
                    for (String kv : id.substring(br + 1, id.length() - 1).split(",")) {
                        String[] e = kv.split("=", 2);
                        props.putString(e[0].trim(), e[1].trim());
                    }
                    p.put("properties", props);   // 26.3 block-state codec key (was "Properties": every state loaded as its default)
                }
                palTag.add(p);
            }
            root.put("palette", palTag);

            ListTag blocksTag = new ListTag();
            for (BlockCell c : cells.values()) {
                CompoundTag bt = new CompoundTag();
                ListTag pos = new ListTag();
                pos.add(IntTag.valueOf(c.x()));
                pos.add(IntTag.valueOf(c.y()));
                pos.add(IntTag.valueOf(c.z()));
                bt.put("pos", pos);
                bt.putInt("state", c.state());
                if (c.nbt() != null) {
                    bt.put("nbt", c.nbt().copy());
                }
                blocksTag.add(bt);
            }
            root.put("blocks", blocksTag);

            ListTag entTag = new ListTag();
            for (CompoundTag e : entities) {
                entTag.add(e.copy());
            }
            root.put("entities", entTag);
            return root;
        }
    }
}
