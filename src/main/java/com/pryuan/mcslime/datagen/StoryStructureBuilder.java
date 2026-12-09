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
 * Generates all 11 unique Rainbow Archipelago story structure {@code .nbt} templates
 * into {@code data/mcslime/structure/story/*.nbt} with explicit {@code minecraft:air}
 * cavern/interior carving, linked Gordos, plort statues, vault doors, geysers,
 * story portals, aurora bridges, and map data nodes.
 */
public final class StoryStructureBuilder implements DataProvider {
    public static final String[] OVERWORLD_STORY_IDS = {
            "conservatory_hub",
            "rf_pink_geyser_ledge",
            "rf_cotton_cave",
            "rf_phosphor_rift",
            "ev_rock_cavern",
            "ev_batty_lava_cave",
            "ev_waterfall_vault",
            "ev_labyrinth_gate",
            "ss_gordo_caves",
            "ss_labyrinth_rift",
            "pb_saber_return"
    };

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
        futures.add(saveTemplate(cache, base.resolve("conservatory_hub.nbt"), buildConservatoryHub()));
        futures.add(saveTemplate(cache, base.resolve("rf_pink_geyser_ledge.nbt"), buildRfPinkGeyserLedge()));
        futures.add(saveTemplate(cache, base.resolve("rf_cotton_cave.nbt"), buildRfCottonCave()));
        futures.add(saveTemplate(cache, base.resolve("rf_phosphor_rift.nbt"), buildRfPhosphorRift()));
        futures.add(saveTemplate(cache, base.resolve("ev_rock_cavern.nbt"), buildEvRockCavern()));
        futures.add(saveTemplate(cache, base.resolve("ev_batty_lava_cave.nbt"), buildEvBattyLavaCave()));
        futures.add(saveTemplate(cache, base.resolve("ev_waterfall_vault.nbt"), buildEvWaterfallVault()));
        futures.add(saveTemplate(cache, base.resolve("ev_labyrinth_gate.nbt"), buildEvLabyrinthGate()));
        futures.add(saveTemplate(cache, base.resolve("ss_gordo_caves.nbt"), buildSsGordoCaves()));
        futures.add(saveTemplate(cache, base.resolve("ss_labyrinth_rift.nbt"), buildSsLabyrinthRift()));
        futures.add(saveTemplate(cache, base.resolve("pb_saber_return.nbt"), buildPbSaberReturn()));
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

    // --- 1. Conservatory Hub (0, 0) ---
    private static CompoundTag buildConservatoryHub() {
        TemplateGrid g = new TemplateGrid(24, 12, 24);
        g.fill(0, 1, 0, 23, 11, 23, "minecraft:air");
        // Main glass-and-calcite ranch plaza floor
        g.fill(0, 0, 0, 23, 0, 23, "mcslime:rainbow_grass_block");
        g.fill(6, 0, 6, 17, 0, 17, "minecraft:smooth_quartz");
        // Calcite greenhouse arches
        for (int x : new int[]{6, 17}) {
            for (int z : new int[]{6, 17}) {
                g.fill(x, 1, z, x, 6, z, "minecraft:calcite");
            }
        }
        g.fill(6, 7, 6, 17, 7, 17, "minecraft:glass");
        g.fill(7, 7, 7, 16, 7, 16, "minecraft:light_blue_stained_glass");

        // Existing Refinery + Plort Market Board + Plort Intake (Zero-Touch existing blocks!)
        g.set(9, 1, 8, "mcslime:refinery");
        g.set(14, 1, 8, "mcslime:plort_market_board");
        g.set(14, 1, 9, "mcslime:plort_intake");
        // Initial Map Data Node pillar
        g.set(12, 1, 15, "mcslime:map_data_node", mapNodeNbt("node:rainbow_hub"));
        // Starter toolbox chest
        g.set(11, 1, 16, "minecraft:chest");
        // 5 surrounding corral grass pads marked with quartz corners
        int[][] pads = {{1, 1}, {1, 12}, {18, 1}, {18, 12}, {9, 19}};
        for (int[] p : pads) {
            g.fill(p[0], 0, p[1], Math.min(23, p[0] + 4), 0, Math.min(23, p[1] + 4), "minecraft:smooth_stone");
        }
        return g.toNbt();
    }

    // --- 2. RF Pink Geyser Ledge (-14, -12) ---
    private static CompoundTag buildRfPinkGeyserLedge() {
        TemplateGrid g = new TemplateGrid(15, 10, 15);
        g.fill(0, 1, 0, 14, 9, 14, "minecraft:air");
        g.fill(0, 0, 0, 14, 0, 14, "minecraft:calcite");
        g.fill(2, 0, 2, 12, 0, 12, "mcslime:rainbow_grass_block");
        g.set(7, 1, 4, "mcslime:geyser");
        g.set(7, 1, 10, "mcslime:story_portal", portalNbt("portal:overworld_to_ember", "link:rf_pink_geyser",
                "portal:ember_from_overworld", "minecraft:overworld", -728, 82, -376));
        g.addGordo(7.5, 1.0, 7.5, "pink", "link:rf_pink_geyser");
        return g.toNbt();
    }

    // --- 3. RF Cotton Cave (14, 14) ---
    private static CompoundTag buildRfCottonCave() {
        TemplateGrid g = new TemplateGrid(16, 10, 16);
        g.fill(0, 0, 0, 15, 9, 15, "minecraft:andesite");
        g.fill(2, 1, 2, 13, 7, 13, "minecraft:air"); // Carved cave chamber
        g.fill(6, 1, 0, 9, 5, 2, "minecraft:air");   // Entrance tunnel
        g.fill(2, 0, 2, 13, 0, 13, "minecraft:smooth_stone");
        g.set(8, 1, 11, "mcslime:story_portal", portalNbt("portal:overworld_to_starlight", "link:rf_cotton_portal",
                "portal:starlight_from_overworld", "minecraft:overworld", 936, 78, 872));
        g.set(4, 1, 10, "mcslime:map_data_node", mapNodeNbt("node:rainbow_east"));
        g.addGordo(8.0, 1.0, 6.0, "cotton", "link:rf_cotton_portal");
        return g.toNbt();
    }

    // --- 4. RF Phosphor Rift (-16, 16) ---
    private static CompoundTag buildRfPhosphorRift() {
        TemplateGrid g = new TemplateGrid(15, 10, 15);
        g.fill(0, 0, 0, 14, 9, 14, "minecraft:calcite");
        g.fill(2, 1, 2, 12, 7, 12, "minecraft:air");
        g.fill(6, 1, 0, 8, 4, 2, "minecraft:air");
        g.set(5, 1, 8, "mcslime:plort_statue", statueNbt("tabby", "statue:rf_tabby", "tabby", "tabby"));
        g.set(7, 1, 10, "mcslime:plort_door", doorNbt("statue:rf_tabby"));
        g.set(7, 1, 12, "mcslime:treasure_pod");
        g.addGordo(7.5, 1.0, 5.5, "phosphor", "link:rf_phosphor_stash");
        return g.toNbt();
    }

    // --- 5. EV Rock Cavern (-46, -24) ---
    private static CompoundTag buildEvRockCavern() {
        TemplateGrid g = new TemplateGrid(16, 12, 16);
        g.fill(0, 0, 0, 15, 11, 15, "minecraft:dripstone_block");
        g.fill(2, 1, 2, 13, 8, 13, "minecraft:air");
        g.fill(5, 9, 5, 10, 11, 10, "minecraft:air"); // Skylight oculus
        g.fill(6, 1, 0, 9, 5, 2, "minecraft:air");
        g.set(8, 1, 8, "mcslime:geyser");
        g.set(4, 1, 11, "mcslime:map_data_node", mapNodeNbt("node:ember_basin"));
        g.set(11, 1, 11, "mcslime:story_portal", portalNbt("portal:ember_from_overworld", "",
                "portal:overworld_to_ember", "minecraft:overworld", -216, 74, -184));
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
        g.set(8, 1, 13, "mcslime:plort_door", doorNbt("link:ev_batty_shortcut"));
        g.addGordo(8.0, 1.0, 6.0, "batty", "link:ev_batty_shortcut");
        return g.toNbt();
    }

    // --- 7. EV Waterfall Vault (-64, -76) ---
    private static CompoundTag buildEvWaterfallVault() {
        TemplateGrid g = new TemplateGrid(18, 12, 18);
        g.fill(0, 0, 0, 17, 11, 17, "minecraft:smooth_sandstone");
        g.fill(2, 1, 2, 15, 8, 15, "minecraft:air");
        g.fill(7, 1, 0, 10, 6, 2, "minecraft:air");
        // Waterfall curtain at entrance
        g.fill(7, 7, 1, 10, 7, 1, "minecraft:water");
        // Boom + Tabby + Batty statues controlling gate:ev_waterfall_vault
        g.set(5, 1, 7, "mcslime:plort_statue", statueNbt("boom", "gate:ev_waterfall_vault", "boom", "boom,tabby,batty"));
        g.set(9, 1, 7, "mcslime:plort_statue", statueNbt("tabby", "gate:ev_waterfall_vault", "tabby", "boom,tabby,batty"));
        g.set(13, 1, 7, "mcslime:plort_statue", statueNbt("batty", "gate:ev_waterfall_vault", "batty", "boom,tabby,batty"));
        g.set(9, 1, 11, "mcslime:plort_door", doorNbt("gate:ev_waterfall_vault"));
        g.set(9, 1, 14, "mcslime:story_portal", portalNbt("portal:ember_to_powderfall", "gate:ev_waterfall_vault",
                "portal:powderfall_to_ember", "minecraft:overworld", 8, 110, -1720));
        g.addGordo(4.5, 1.0, 3.5, "crystal", "link:ev_crystal_outer");
        g.addGordo(13.5, 1.0, 3.5, "tabby", "link:ev_tabby_outer");
        decorateEvWaterfallVault(g);
        return g.toNbt();
    }

    /**
     * Floor decor of the vault room (route A M2). The cave around it is the Ember kit's (its walls, air and water are
     * ignored by {@code mcslime:ev_waterfall_vault}), so everything here sits on the floor layer (y 0) or just above it
     * (y 1) and turns with the room. Each Gordo gets a lit ring: froglights set flush into the floor at its four
     * sides, amethyst clusters (Crystal) or lanterns (Tabby) on the diagonals. The statues stand on a red sandstone
     * plaza between two lanterns, and a paved way leads to the door and the portal. Mirrored in
     * {@code docs/art_spec_v7/terrain/patch_vault_template.py}, which patches the generated .nbt.
     */
    static void decorateEvWaterfallVault(TemplateGrid g) {
        g.fill(4, 0, 6, 14, 0, 8, "minecraft:cut_red_sandstone");                     // the statues' plaza
        for (int x : new int[]{5, 9, 13}) g.set(x, 0, 7, "minecraft:chiseled_red_sandstone");
        for (int x : new int[]{7, 11}) g.set(x, 1, 7, "minecraft:lantern");
        g.fill(8, 0, 9, 10, 0, 14, "minecraft:smooth_red_sandstone");                 // the way to the door and portal
        for (int x : new int[]{7, 11}) {
            g.set(x, 0, 13, "minecraft:chiseled_red_sandstone");
            g.set(x, 1, 13, "minecraft:lantern");
        }
        // the Gordos' light rings (laid last, so the plaza does not cover the rings' inner froglights)
        int[][] sides = {{-3, 0}, {3, 0}, {0, -3}, {0, 3}}, corners = {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}};
        for (int[] d : sides) g.set(4 + d[0], 0, 3 + d[1], "minecraft:pearlescent_froglight");
        for (int[] d : corners) {
            g.set(4 + d[0], 0, 3 + d[1], "minecraft:amethyst_block");
            g.set(4 + d[0], 1, 3 + d[1], "minecraft:amethyst_cluster");
        }
        for (int[] d : sides) g.set(13 + d[0], 0, 3 + d[1], "minecraft:ochre_froglight");
        for (int[] d : corners) {
            g.set(13 + d[0], 0, 3 + d[1], "minecraft:chiseled_red_sandstone");
            g.set(13 + d[0], 1, 3 + d[1], "minecraft:lantern");
        }
    }

    // --- 8. EV Labyrinth Gate (-112, -44) ---
    private static CompoundTag buildEvLabyrinthGate() {
        TemplateGrid g = new TemplateGrid(18, 12, 18);
        g.fill(0, 1, 0, 17, 11, 17, "minecraft:air");
        g.fill(0, 0, 0, 17, 0, 17, "minecraft:blackstone");
        g.fill(3, 1, 12, 14, 8, 15, "minecraft:deepslate_bricks");
        g.fill(7, 1, 12, 10, 6, 15, "minecraft:air");
        g.set(9, 1, 13, "mcslime:story_portal", portalNbt("portal:labyrinth_lava_overworld", "link:ev_boom_gate",
                "portal:labyrinth_lava_dim", "mcslime:grey_labyrinth", -288, 72, 8));
        g.set(4, 1, 8, "mcslime:map_data_node", mapNodeNbt("node:ember_volcano"));
        g.addGordo(9.0, 1.0, 6.0, "boom", "link:ev_boom_gate");
        return g.toNbt();
    }

    // --- 9. SS Gordo Caves (58, 54) ---
    private static CompoundTag buildSsGordoCaves() {
        TemplateGrid g = new TemplateGrid(20, 11, 20);
        g.fill(0, 0, 0, 19, 10, 19, "minecraft:calcite");
        g.fill(2, 1, 2, 17, 7, 17, "minecraft:air");
        g.fill(8, 1, 0, 11, 5, 2, "minecraft:air");
        g.set(4, 1, 15, "mcslime:plort_statue", statueNbt("hunter", "gate:ss_hunter_rock", "hunter", "hunter,rock"));
        g.set(7, 1, 15, "mcslime:plort_statue", statueNbt("rock", "gate:ss_hunter_rock", "rock", "hunter,rock"));
        g.set(10, 1, 16, "mcslime:plort_door", doorNbt("gate:ss_hunter_rock"));
        g.set(14, 1, 15, "mcslime:map_data_node", mapNodeNbt("node:starlight_coast"));
        g.set(15, 1, 5, "mcslime:story_portal", portalNbt("portal:starlight_from_overworld", "",
                "portal:overworld_to_starlight", "minecraft:overworld", 232, 74, 232));
        g.addGordo(5.0, 1.0, 6.0, "honey", "link:ss_honey_cave");
        g.addGordo(10.0, 1.0, 6.0, "angler", "link:ss_angler_cave");
        g.addGordo(5.0, 1.0, 11.0, "hunter", "link:ss_hunter_cave");
        g.addGordo(14.0, 1.0, 11.0, "ringtail", "link:ss_ringtail_return");
        // route A M3: a skylight over the Ringtail Gordo, so it turns to stone by day and wakes at dusk as in SR2
        // (docs/art_spec_v7/terrain/patch_gordo_caves_skylight.py patches the generated .nbt the same way).
        // In the world the calcite and air are skipped (processor list mcslime:ss_gordo_caves): the Starlight kit
        // raises a knoll there and carves the cave, tunnel and skylight itself (TerrainKits.StarlightStrand.withGordoCaves)
        g.fill(12, 8, 9, 16, 10, 13, "minecraft:air");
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
     * than the one below with a pale bevelled lip, right against a tall wall of the labyrinth's lavender stones. A
     * carved, glowing seal in the wall behind it hides a small room with the portal to the Grey Labyrinth; when the
     * Gordo bursts the seal is blown out ({@code com.pryuan.mcslime.world.RiftWallBurst}). Around the platform lie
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
            if (x0 > 5 && x0 < 22) continue;   // not over the seal
            for (int x = x0 + 1; x < x0 + 11; x++) for (int y = row * 6 + 2; y <= row * 6 + 5; y++)
                g.set(x, y, wz - 1, y == row * 6 + 5 ? "mcslime:ss_ruin_stone_pale" : "mcslime:ss_ruin_stone");
        }

        // the hidden room: cave air (carves the terrain's wall too), a pale floor, glowing corners, the portal
        int rx0 = 12, rx1 = 19, rz0 = 24, rz1 = 29, ry0 = 6, ry1 = 13;
        for (int x = rx0 - 1; x <= rx1 + 1; x++) for (int z = rz0 - 1; z <= rz1 + 1; z++) {
            g.set(x, ry0 - 1, z, "mcslime:ss_ruin_stone_pale");
            g.set(x, ry1 + 1, z, "mcslime:ss_ruin_stone_pale");
        }
        for (int x = rx0; x <= rx1; x++) for (int z = rz0 - 2; z <= rz1; z++) for (int y = ry0; y <= ry1; y++) {
            double ax = (x + 0.5 - 16) / 4.0, ay = (y - ry0) / (double) (ry1 - ry0 + 1);
            if (z < rz0 && ax * ax + Math.max(0, ay - 0.45) * Math.max(0, ay - 0.45) * 3.5 > 1.0) continue;   // arched doorway
            g.set(x, y, z, "minecraft:cave_air");
        }
        for (int[] c : new int[][]{{rx0, rz1}, {rx1, rz1}, {rx0, rz0}, {rx1, rz0}})
            for (int y = ry0; y <= ry1; y++) g.set(c[0], y, c[1], y % 3 == 0 ? "mcslime:ss_star_glow" : "mcslime:ss_ruin_carving");
        for (int x = rx0 + 1; x < rx1; x++) for (int y = ry0 + 1; y < ry1; y++)
            if ((x + y) % 4 == 0) g.set(x, y, rz1 + 1, "mcslime:ss_ruin_carving");
        g.set(16, ry0, 27, "mcslime:story_portal", portalNbt("portal:labyrinth_water_overworld", "link:ss_flutter_rift",
                "portal:labyrinth_water_dim", "mcslime:grey_labyrinth", 8, 80, 288));

        // the seal: the arched doorway's two front layers, carved and glowing; a carved ring frames it on the face
        for (int x = rx0; x <= rx1; x++) for (int z = wz; z < rz0; z++) for (int y = ry0; y <= ry1 + 1; y++) {
            double ax = (x + 0.5 - 16) / 4.0, ay = (y - ry0) / (double) (ry1 - ry0 + 1);
            if (ax * ax + Math.max(0, ay - 0.45) * Math.max(0, ay - 0.45) * 3.5 > 1.0) continue;
            g.set(x, y, z, "mcslime:ss_rift_seal");
        }
        for (int x = 8; x <= 23; x++) for (int y = ry0 - 1; y <= ry1 + 6; y++) {
            double d = Math.hypot(x + 0.5 - 16, (y - (ry0 + 4.5)) * 0.95);
            if (d > 6.0 && d < 7.3 && y >= ry0) g.set(x, y, wz, (x + y) % 5 == 0 ? "mcslime:ss_star_glow" : "mcslime:ss_ruin_carving");
        }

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

        g.set(4, 1, 11, "mcslime:map_data_node", mapNodeNbt("node:starlight_south"));
        g.addGordo(RIFT_GORDO_X, RIFT_GORDO_Y, RIFT_GORDO_Z, "flutter", "link:ss_flutter_rift", 180F);   // faces out over its garden (z-)
        return g.toNbt();
    }

    private static boolean blocked(List<double[]> taken, double x, double z, double rad) {
        for (double[] t : taken) if (Math.hypot(x - t[0], z - t[1]) < rad + t[2]) return true;
        return false;
    }

    // --- 11. PB Saber Return (0, -108) ---
    private static CompoundTag buildPbSaberReturn() {
        TemplateGrid g = new TemplateGrid(18, 12, 18);
        g.fill(0, 1, 0, 17, 11, 17, "minecraft:air");
        g.fill(0, 0, 0, 17, 0, 17, "mcslime:frozen_stone");
        // Aurora light bridge corridor across chasm
        g.fill(7, 2, 1, 10, 2, 7, "mcslime:aurora_bridge");
        // Redwood trunks for daytime SunSap secretion + Aurora pine accents
        g.fill(2, 1, 3, 2, 6, 3, "mcslime:redwood_log");
        g.fill(1, 6, 2, 3, 7, 4, "mcslime:redwood_leaves");
        g.fill(15, 1, 3, 15, 6, 3, "mcslime:aurora_pine_log");
        g.fill(14, 6, 2, 16, 7, 4, "mcslime:aurora_pine_leaves");
        g.set(9, 1, 14, "mcslime:story_portal", portalNbt("portal:powderfall_to_ember", "link:pb_saber_return",
                "portal:ember_to_powderfall", "minecraft:overworld", -1016, 86, -1208));
        g.set(4, 1, 13, "mcslime:map_data_node", mapNodeNbt("node:powderfall"));
        g.addGordo(9.0, 1.0, 10.0, "saber", "link:pb_saber_return");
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
        return t;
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

        public CompoundTag toNbt() {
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
                p.putString("id", id);   // 26.3 block-state codec key (was "Name": every block loaded as air)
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
