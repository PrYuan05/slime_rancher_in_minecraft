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
            // every Gordo its own home (SR2 "All Gordo Locations"): the ones that shared a cave or the vault moved out
            "rf_tabby_sea_stack",
            "ss_honey_cave",
            "ss_angler_cave",
            "ss_hunter_cave",
            // SR2's blue-side Flutter plort door, on its own crag away from the Flutter Gordo
            "ss_flutter_ledge",
            // Rainbow Fields' own map node, in a small ruin on the natural ground just north of the spawn plateau's rim
            "rf_rainbow_node"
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
            case "rf_tabby_sea_stack" -> buildRfTabbySeaStack();
            case "ss_honey_cave" -> buildSsHoneyCave();
            case "ss_angler_cave" -> buildSsAnglerCave();
            case "ss_hunter_cave" -> buildSsHunterCave();
            case "ss_flutter_ledge" -> buildSsFlutterLedge();
            case "rf_rainbow_node" -> buildRfRainbowNode();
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
    /**
     * SR2's Pink Gordo: on a round stone base in a sunny grass hollow tucked between big rounded boulders, open on
     * one side. The floor block is template y 4 (the structure starts 4 below the ground, so the hollow's footing
     * reaches down into it); the geyser and the portal to Ember stand on the grass in front of the Gordo.
     */
    private static CompoundTag buildRfPinkGeyserLedge() {
        int n = 43, h = 20, base = 4;   // room round the nook for its ground to slope down into the land
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.nook(g, 0x9171AL, c, c, base, 11.5, n, h, n, GordoHomes.RAINBOW);
        GordoHomes.disc(g, c, c - 2, base + 1, 2.6, "mcslime:sr2_soft_rock_light");   // the Gordo's stone base
        GordoHomes.disc(g, c, c - 2, base, 3.6, "mcslime:sr2_soft_rock");
        g.set((int) (c - 6.5), base + 1, (int) (c + 3.5), "mcslime:geyser");
        g.set((int) (c - 0.5), base + 1, (int) (c + 6.5), "mcslime:story_portal", portalNbt("portal:overworld_to_ember", "link:rf_pink_geyser",
                "portal:ember_from_overworld", "minecraft:overworld", -728, 82, -376));
        g.addGordo(c, base + 2.0, c - 2, "pink", "link:rf_pink_geyser");
        return g.toNbt();
    }

    // --- 3. RF Cotton Cave (14, 14) ---
    /**
     * SR2's Cotton Gordo: deep under a grassy rock hill, in a wide, low hollow reached through a broad overhanging
     * mouth. SR2 cave rock inside, softly lit by hidden lights. The portal to Starlight and a map node stand inside.
     */
    private static CompoundTag buildRfCottonCave() {
        int n = 45, h = 24, base = 4;   // the hill and the skirt its foot slopes down on
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.Hill hill = new GordoHomes.Hill(0xC0770L, c, c, base).size(15.5, 11.5, 14.5)
                .chamber(c, c - 1.5, 7.5, 6, 7, 3.2).mouth(2.8, 4.2, 1.4);
        GordoHomes.build(g, hill, GordoHomes.RAINBOW, n, h, n, 0);
        GordoHomes.skinCave(g, hill, n, h, n, GordoHomes.SR2_CAVE);   // SR2 cave rock inside, hidden lights
        double[][] cottonKeep = {{c, c - 4, 2.6}, {c, c + 4, 1.6}, {c - 3, c + 1.5, 1.2}};
        GordoHomes.furnish(g, hill, GordoHomes.SR2_CAVE.furnishing(GordoHomes.RAINBOW), n, h, n, 61, cottonKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:rainbow_short_grass", 0.30, 3, cottonKeep);
        g.set((int) c, base + 1, (int) (c + 4), "mcslime:story_portal", portalNbt("portal:overworld_to_starlight", "link:rf_cotton_portal",
                "portal:starlight_from_overworld", "minecraft:overworld", 936, 78, 872));
        nodeRuin(g, (int) (c - 3), base + 1, (int) (c + 1), "node:rainbow_east", new double[]{c + 0.5, c + 4.5, 2.5}, new double[]{c, c - 4, 3.2});
        g.addGordo(c, base + 1.0, c - 4, "cotton", "link:rf_cotton_portal");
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
        g.addGordo(c, base + 1.0, c - 4, "phosphor", "link:rf_phosphor_stash");
        return g.toNbt();
    }

    // --- 4b. RF Tabby Sea Stack (31, 1): off the east coast ---
    /**
     * SR2's Tabby Gordo: on a carved stone ring platform on top of a sea stack standing out in the sea off the island,
     * reached by swimming out and climbing the ledge that winds up the stack. Template y 0 is world y 46 (under the
     * sea floor at 49), the water line is y 16 (world 62) and the top y 32 (world 78).
     */
    private static CompoundTag buildRfTabbySeaStack() {
        int n = 21, h = 38, water = 16, top = 32;
        double c = n / 2.0;
        TemplateGrid g = new TemplateGrid(n, h, n);
        GordoHomes.seaStack(g, 0x7ABB1L, c, c, water, top, n, n, GordoHomes.RAINBOW);
        // the ring platform: a pale stone disc in a polished ring with four froglights set flush at its quarters
        GordoHomes.disc(g, c, c, top, 4.6, "minecraft:polished_diorite");
        GordoHomes.disc(g, c, c, top, 3.4, "mcslime:sr2_soft_rock_light");
        for (int[] d : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) g.set((int) c + d[0] - (d[0] < 0 ? 1 : 0), top, (int) c + d[1] - (d[1] < 0 ? 1 : 0), "minecraft:pearlescent_froglight");
        g.addGordo(c, top + 1.0, c, "tabby", "link:rf_tabby_stack");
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
        g.set(11, 1, 11, "mcslime:story_portal", portalNbt("portal:ember_from_overworld", "",
                "portal:overworld_to_ember", "minecraft:overworld", -216, 74, -184));
        // SR2's triple Boom door: a shortcut out the back of the Rock Gordo's cave that opens once all three Boom
        // statues round the cave are fed. The room keeps its own z+ toward world south (mcslime:fixed_facing); the
        // Ember kit cuts the flat face round the door at template z 0 and the passage north behind it
        String boom = "boom_a,boom_b,boom_c";
        statues(g, 1, ROCK_STATUE_SPOTS, 8.5, 0.5, true, statueNbt("boom", "gate:ev_rock_boom", "boom_a", boom),
                statueNbt("boom", "gate:ev_rock_boom", "boom_b", boom), statueNbt("boom", "gate:ev_rock_boom", "boom_c", boom));
        doorFrame(g, 8, 1, 0, true);   // the rock frame round the opening the kit cuts
        g.set(8, 1, 0, "mcslime:plort_door[axis=x]", doorNbt("gate:ev_rock_boom"));
        g.addGordo(8.0, 1.0, 5.5, "rock", "link:ev_rock_geyser");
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
    /** Where the vault's three statues may stand (template x, z): round the pivot, clear of the shrine and the decor. */
    public static final int[][] VAULT_STATUE_SPOTS = {{5, 7}, {8, 7}, {11, 7}, {4, 9}, {12, 9}, {4, 5}, {12, 5}};
    private static CompoundTag buildEvWaterfallVault() {
        TemplateGrid g = new TemplateGrid(18, 12, 18);
        g.fill(0, 0, 0, 17, 11, 17, "minecraft:smooth_sandstone");
        g.fill(2, 1, 2, 15, 8, 15, "minecraft:air");
        g.fill(7, 1, 0, 10, 6, 2, "minecraft:air");
        // Waterfall curtain at entrance
        g.fill(7, 7, 1, 10, 7, 1, "minecraft:water");
        // Boom + Tabby + Batty statues controlling gate:ev_waterfall_vault (laid out close around the room's centre, so
        // the cave around them can be snug)
        statues(g, 1, VAULT_STATUE_SPOTS, 8.5, 10.5, true, statueNbt("boom", "gate:ev_waterfall_vault", "boom", "boom,tabby,batty"),
                statueNbt("tabby", "gate:ev_waterfall_vault", "tabby", "boom,tabby,batty"),
                statueNbt("batty", "gate:ev_waterfall_vault", "batty", "boom,tabby,batty"));
        // the portal stands in a small shrine of the vault's own rock (LocalStoneProcessor markers) whose only way in is the 5 x 5 door (cave air carves the
        // shrine out of the kit's rock; the kit's cavern is too low for the door alone)
        for (int x = 5; x <= 11; x++) for (int z = 10; z <= 15; z++) for (int y = 1; y <= 6; y++) {
            boolean shell = x == 5 || x == 11 || z == 10 || z == 15 || y == 6;
            boolean corner = (x == 5 || x == 11) && z == 10;
            g.set(x, y, z, !shell ? "minecraft:cave_air" : corner ? RUIN_WEATHERED : GordoHomes.hash(0x5A11L, x, y, z) < 0.35 ? RUIN_ERODED : RUIN_ROCK);
        }
        for (int x = 6; x <= 10; x++) for (int z = 11; z <= 14; z++) g.set(x, 0, z, GordoHomes.hash(0x5A12L, x, 0, z) < 0.3 ? RUIN_WEATHERED : RUIN_DRESSED);
        doorway(g, 8, 1, 10, true, "gate:ev_waterfall_vault", "minecraft:cave_air");
        g.set(8, 1, 12, "mcslime:story_portal", portalNbt("portal:ember_to_powderfall", "gate:ev_waterfall_vault",
                "portal:powderfall_to_ember", "minecraft:overworld", 8, 110, -1720));
        g.addGordo(8.5, 1.0, 3.5, "crystal", "link:ev_crystal_outer");
        // (the Tabby Gordo moved out to its own sea stack off Rainbow Fields: rf_tabby_sea_stack)
        decorateEvWaterfallVault(g);
        // the room turns about this block (story_ev_waterfall_vault's start_jigsaw_name), the middle of its pieces,
        // so they all stay within 6.3 blocks of the pivot however it turns and the cave around them can stay snug;
        // it becomes a carved stone between the Gordo and the statues
        CompoundTag centre = new CompoundTag();
        centre.putString("name", "mcslime:vault_centre");
        centre.putString("target", "minecraft:empty");
        centre.putString("pool", "minecraft:empty");
        centre.putString("final_state", "mcslime:ev_cave_plate_rock");
        centre.putString("joint", "rollable");
        g.set(VAULT_CENTRE_X, 0, VAULT_CENTRE_Z, "minecraft:jigsaw", centre);
        return g.toNbt();
    }

    /** The vault room's turning point (template x, z): a jigsaw block in the Gordo's light ring. */
    static final int VAULT_CENTRE_X = 8, VAULT_CENTRE_Z = 6;

    /**
     * Floor decor of the vault room (route A M2). The cave around it is the Ember kit's (its walls, air and water are
     * ignored by {@code mcslime:ev_waterfall_vault}), so everything here sits on the floor layer (y 0) or just above it
     * (y 1) and turns with the room. The Crystal Gordo gets a ring: carved stones set flush into the floor at its four
     * sides, amethyst clusters on the diagonals. The statues stand on a paved plaza of the vault's stone between two lanterns, and
     * a short paved way leads to the door and the portal.
     */
    static void decorateEvWaterfallVault(TemplateGrid g) {
        for (int x = 3; x <= 13; x++) for (int z = 6; z <= 8; z++) g.set(x, 0, z, GordoHomes.hash(0x5A13L, x, 0, z) < 0.3 ? RUIN_WEATHERED : RUIN_DRESSED);                    // the statues' plaza
        for (int x : new int[]{5, 8, 11}) g.set(x, 0, 7, RUIN_WEATHERED);
        for (int x : new int[]{3, 13}) g.set(x, 1, 7, "minecraft:lantern");
        for (int x = 7; x <= 9; x++) for (int z = 9; z <= 12; z++) g.set(x, 0, z, RUIN_DRESSED);                 // the way to the door and portal
        for (int x : new int[]{6, 10}) {
            g.set(x, 0, 12, RUIN_WEATHERED);
            g.set(x, 1, 12, "minecraft:lantern");
        }
        // the Gordo's light ring (laid last, so the plaza does not cover the ring)
        int[][] sides = {{-3, 0}, {3, 0}, {0, -3}, {0, 3}}, corners = {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}};
        for (int[] d : sides) g.set(8 + d[0], 0, 3 + d[1], RUIN_WEATHERED);
        for (int[] d : corners) {
            g.set(8 + d[0], 0, 3 + d[1], "minecraft:amethyst_block");
            g.set(8 + d[0], 1, 3 + d[1], "minecraft:amethyst_cluster");
        }
    }

    // --- 8. EV Labyrinth Gate (-112, -44) ---
    /**
     * SR2's Boom Gordo: wedged in a round stone archway cut into a grassy rock hill, plugging the tunnel behind it.
     * The tunnel leads to a small chamber with the portal to the Grey Labyrinth's lava depths and a map node.
     */
    private static CompoundTag buildEvLabyrinthGate() {
        int n = 45, h = 22, base = 4;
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
        // a clean round arch through the face (no ragged rock in the doorway), framed by two rings of dark stone
        for (int z = face - 5; z <= face + 1; z++) for (int x = 0; x < n; x++) for (int y = base + 1; y < h; y++) {
            double u = (x + 0.5 - c) / 2.6, v = (y + 0.5 - base) / 6.2, e = u * u + v * v;
            if (e < 1) g.set(x, y, z, GordoHomes.AIR);
            else if (z >= face - 1 && z <= face && e < 1.75 && hill.rock(x, y, z)) {
                boolean key = Math.abs(x + 0.5 - c) < 1 && y + 0.5 - base > 6;
                g.set(x, y, z, key ? "minecraft:chiseled_polished_blackstone" : e < 1.35 ? "minecraft:polished_blackstone_bricks" : "minecraft:deepslate_bricks");
            }
        }
        g.set((int) c, base + 1, (int) (c - 5), "mcslime:story_portal", portalNbt("portal:labyrinth_lava_overworld", "link:ev_boom_gate",
                "portal:labyrinth_lava_dim", "mcslime:grey_labyrinth", -288, 72, 8));
        nodeRuin(g, (int) (c - 3), base + 1, (int) (c - 3), "node:ember_volcano", new double[]{c + 0.5, c - 4.5, 2.5});
        // the node's corner of the hill is unlit: a hidden light over its ruin (SR2's nodes glow in the dark)
        for (int up = 4; up >= 2; up--) if (isOpen(g.idAt((int) (c - 3), base + 1 + up, (int) (c - 3)))) {
            g.set((int) (c - 3), base + 1 + up, (int) (c - 3), "minecraft:light[level=11]");
            break;
        }
        g.addGordo(c, base + 1.0, face - 2.0, "boom", "link:ev_boom_gate");
        return g.toNbt();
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
        g.set(15, 1, 5, "mcslime:story_portal", portalNbt("portal:starlight_from_overworld", "",
                "portal:overworld_to_starlight", "minecraft:overworld", 232, 74, 232));
        // the Ringtail Gordo's cave alone: Honey, Angler and Hunter have caves of their own (ss_honey_cave, ss_angler_cave,
        // ss_hunter_cave), as in SR2
        g.addGordo(14.0, 1.0, 11.0, "ringtail", "link:ss_ringtail_return");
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
        double[][] honeyKeep = {{c, c - 4, 3.6}};
        GordoHomes.furnish(g, hill, cave.furnishing(skin), n, h, n, 65, honeyKeep);
        GordoHomes.floorScatter(g, hill, n, n, "minecraft:amethyst_cluster", 0.14, 9, honeyKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:starlight_glow_shroom_pink", 0.28, 11, honeyKeep);
        // the earth mound the Gordo sits on
        GordoHomes.disc(g, c, c - 4, base + 1, 3.4, "mcslime:sr2_soil");
        GordoHomes.disc(g, c, c - 4, base + 2, 2.3, "mcslime:sr2_soil");
        phosphorTunnel(g, skin, base, n, h);
        g.addGordo(c, base + 3.0, c - 4, "honey", "link:ss_honey_cave");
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
        double[][] hunterKeep = {{c, c - 4, 2.6}};
        GordoHomes.furnish(g, hill, cave.furnishing(skin), n, h, n, 69, hunterKeep);
        GordoHomes.floorScatter(g, hill, n, n, "mcslime:starlight_glow_shroom_blue", 0.32, 19, hunterKeep);
        g.addGordo(c, base + 1.0, c - 4, "hunter", "link:ss_hunter_cave");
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
        g.set(16, ry0, rz0 + 3, "mcslime:story_portal", portalNbt("portal:labyrinth_water_overworld", "link:ss_flutter_rift",
                "portal:labyrinth_water_dim", "mcslime:grey_labyrinth", 8, 80, 288));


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
        g.addGordo(RIFT_GORDO_X, RIFT_GORDO_Y, RIFT_GORDO_Z, "flutter", "link:ss_flutter_rift", 180F);   // faces out over its garden (z-)
        return g.toNbt();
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
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (Math.hypot(dx, dz) < 2.4) g.set(9 + dx, 1, 5 + dz, "minecraft:air");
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
        CompoundTag pad = portalNbt("portal:powderfall_to_ember", "link:pb_saber_return",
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
        g.addGordo(9.5, 1.0, 5.0, "saber", "link:pb_saber_return");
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

    private static boolean isOpen(String id) {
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
