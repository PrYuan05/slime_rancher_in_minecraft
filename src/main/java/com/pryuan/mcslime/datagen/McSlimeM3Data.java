package com.pryuan.mcslime.datagen;

import com.google.gson.JsonObject;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.Holder;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static com.pryuan.mcslime.datagen.McSlimeGadgetData.box;
import static com.pryuan.mcslime.datagen.McSlimeGadgetData.buildBlockModel;
import static com.pryuan.mcslime.datagen.McSlimeGadgetData.rotBox;

/**
 * MC 26.3 DataGen providers for Milestone 3:
 * - 15 SR2 resource item models & Client Items
 * - 3 sculpted SR2-style 3D Resource Node block models, blockstates, Client Items, and drop-self loot tables
 */
public final class McSlimeM3Data {
    public static final String[] M3_RESOURCE_IDS = {
            "jellystone", "deep_brine", "primordy_oil", "silky_sand", "radiant_ore",
            "strange_diamond", "slime_fossil", "lava_dust", "magma_comb", "drift_crystal",
            "wild_honey", "buzz_wax", "sun_sap", "royal_jelly", "perfect_snowflake"
    };

    public static final String[] M3_NODE_IDS = {
            "resource_node_mineral", "resource_node_geyser", "resource_node_hive"
    };

    private McSlimeM3Data() {}

    public static void bootstrapLoot(BootstrapContext<LootTable> ctx) {
        registerDropSelf(ctx, McSlimeBlocks.RESOURCE_NODE_MINERAL.get());
        registerDropSelf(ctx, McSlimeBlocks.RESOURCE_NODE_GEYSER.get());
        registerDropSelf(ctx, McSlimeBlocks.RESOURCE_NODE_HIVE.get());
    }

    private static void registerDropSelf(BootstrapContext<LootTable> ctx, Block block) {
        block.getLootTable().ifPresent(key -> ctx.register(key, LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(Holder.direct(new ConstantValue(1)))
                        .add(LootItem.lootTableItem(block)))
                .build()));
    }

    /** Resources each node kind can hold (must match {@code ResourceNodeBlock.pickContents}). */
    static final Map<String, List<String>> NODE_CONTENTS = Map.of(
            "resource_node_mineral", List.of("jellystone", "radiant_ore", "strange_diamond", "black_indigonium",
                    "aqua_glass", "tin_petal", "lava_dust", "slime_fossil", "perfect_snowflake", "drift_crystal", "silky_sand"),
            "resource_node_geyser", List.of("dream_bubble", "aqua_glass", "primordy_oil", "lava_dust",
                    "perfect_snowflake", "deep_brine", "silky_sand"),
            "resource_node_hive", List.of("tin_petal", "dream_bubble", "magma_comb", "buzz_wax", "sun_sap",
                    "royal_jelly", "wild_honey")
    );

    /**
     * Near-round column of outer radius {@code r}: four equal squares turned 0 / 22.5 / 45 / -22.5 degrees.
     * (Two squares at 0 and 45 make an 8-point star; four at 22.5-degree steps read as a circle.)
     */
    private static List<JsonObject> oct(double r, double y0, double y1, String tex) {
        double h = r / Math.sqrt(2);
        double a = 8 - h, b = 8 + h;
        return List.of(box(a, y0, a, b, y1, b, tex),
                rotBox(a, y0, a, b, y1, b, tex, "y", 22.5, 8, 8, 8),
                rotBox(a, y0, a, b, y1, b, tex, "y", 45, 8, 8, 8),
                rotBox(a, y0, a, b, y1, b, tex, "y", -22.5, 8, 8, 8));
    }

    @SafeVarargs
    private static List<JsonObject> concat(List<JsonObject>... parts) {
        List<JsonObject> out = new ArrayList<>();
        for (List<JsonObject> p : parts) out.addAll(p);
        return out;
    }

    /** Empty shell of a node: what is left after harvesting. */
    private static List<JsonObject> baseElements(String id) {
        return switch (id) {
            // Boulders turned off-grid so the pile reads as natural rock, not stacked slabs
            case "resource_node_mineral" -> List.of(
                    rotBox(2, 0, 3, 10, 4.5, 11, "rock", "y", 22.5, 6, 0, 7),
                    rotBox(8, 0, 6, 14.5, 3, 13, "rock", "y", -45, 11, 0, 9.5),
                    rotBox(3, 0, 9.5, 8, 2.5, 14.5, "rock", "y", 45, 5.5, 0, 12),
                    rotBox(9.5, 0, 2, 13, 2, 5.5, "rock", "y", 22.5, 11, 0, 4)
            );
            // Low octagonal mound with an octagonal crater rim
            case "resource_node_geyser" -> concat(
                    oct(7.6, 0, 2.5, "rock"),
                    oct(6.2, 2.5, 4.5, "dark"),
                    List.of(rotBox(10, 4.5, 10, 12, 6, 12, "rock", "y", 22.5, 11, 4.5, 11),
                            rotBox(3.5, 4.5, 4.5, 5, 5.5, 6, "rock", "y", -22.5, 4.25, 4.5, 5.25))
            );
            // Rounded hive: two octagonal sections on a stump with angled roots
            case "resource_node_hive" -> concat(
                    List.of(box(6, 0, 6, 10, 3, 10, "wood"),
                            rotBox(2.5, 0, 7, 6, 1.5, 9, "wood", "y", 22.5, 6, 0, 8),
                            rotBox(10, 0, 7, 13.5, 1.5, 9, "wood", "y", -45, 10, 0, 8)),
                    oct(6.3, 3, 11.5, "hive"),
                    oct(4.0, 11.5, 15, "hive"),
                    List.of(box(6.5, 6, 1.9, 9.5, 8.5, 2.3, "dark"))
            );
            default -> throw new IllegalArgumentException("Unknown node id: " + id);
        };
    }

    /** What a charged node holds, textured with {@code key}. */
    private static List<JsonObject> contentElements(String id, String key) {
        return switch (id) {
            case "resource_node_mineral" -> List.of(
                    rotBox(5, 4, 5, 7.5, 14, 7.5, key, "y", 45, 6.25, 4, 6.25),
                    rotBox(9, 2.5, 8, 11, 10, 10, key, "z", -22.5, 10, 2.5, 9),
                    rotBox(3, 3.5, 7.5, 5, 9.5, 9.5, key, "x", 22.5, 4, 3.5, 8.5),
                    rotBox(11, 2.5, 10.5, 12.5, 7.5, 12, key, "x", -45, 11.75, 2.5, 11.25),
                    rotBox(7.5, 4, 3.5, 9, 9, 5, key, "z", -45, 8.25, 4, 4.25)
            );
            case "resource_node_geyser" -> concat(
                    oct(5.2, 3, 4.8, key),
                    oct(1.7, 4.8, 12.5, key),
                    List.of(rotBox(7.5, 13, 5.5, 8.5, 14, 6.5, key, "y", 45, 8, 13.5, 6),
                            rotBox(9.5, 13.5, 8, 10.5, 14.5, 9, key, "y", 45, 10, 14, 8.5))
            );
            case "resource_node_hive" -> List.of(
                    box(10, 4.5, 1.9, 11.5, 9, 2.3, key),
                    box(13.7, 6, 6.5, 14.1, 10, 8, key),
                    box(1.9, 5.5, 9, 2.3, 8.5, 10.5, key),
                    box(9, 6, 13.7, 10.5, 9.5, 14.1, key),
                    box(7, 15, 7, 9, 15.6, 9, key)
            );
            default -> throw new IllegalArgumentException("Unknown node id: " + id);
        };
    }

    private static Map<String, String> baseTextures(String id) {
        return id.equals("resource_node_hive")
                ? Map.of("wood", "sr2_part_wood", "hive", "sr2_part_hive", "dark", "sr2_part_dark")
                : Map.of("rock", "sr2_part_rock", "dark", "sr2_part_dark");
    }

    private static String defaultContentTexture(String id) {
        return switch (id) {
            case "resource_node_geyser" -> "sr2_part_cyan_glow";
            default -> "sr2_part_amber_crystal";
        };
    }

    private static JsonObject buildNodeBase(String id) {
        return buildBlockModel(id.equals("resource_node_hive") ? "sr2_part_hive" : "sr2_part_rock", baseTextures(id), baseElements(id));
    }

    /**
     * The visible contents of a charged node, drawn in the colours of the held resource
     * ({@code textures/block/node_res_<resource>.png}). {@code res == null} keeps the default look.
     */
    private static JsonObject buildNodeContents(String id, String res) {
        String t = res == null ? defaultContentTexture(id) : "node_res_" + res;
        return buildBlockModel(t, Map.of("res", t), contentElements(id, "res"));
    }

    /** Full node (shell + default contents) for the inventory item. */
    private static JsonObject buildNodeModel(String id) {
        Map<String, String> tex = new java.util.HashMap<>(baseTextures(id));
        tex.put("res", defaultContentTexture(id));
        List<JsonObject> els = new ArrayList<>(baseElements(id));
        els.addAll(contentElements(id, "res"));
        return buildBlockModel(id.equals("resource_node_hive") ? "sr2_part_hive" : "sr2_part_rock", tex, els);
    }

    private static JsonObject part(String model, JsonObject when) {
        JsonObject p = new JsonObject();
        JsonObject apply = new JsonObject();
        apply.addProperty("model", model);
        p.add("apply", apply);
        if (when != null) p.add("when", when);
        return p;
    }

    public static final class AssetsProvider implements DataProvider {
        private final PackOutput output;

        public AssetsProvider(PackOutput output) {
            this.output = output;
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            PackOutput.PathProvider blockstates = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "blockstates");
            PackOutput.PathProvider blockModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/block");
            PackOutput.PathProvider itemModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/item");
            PackOutput.PathProvider clientItems = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "items");

            List<CompletableFuture<?>> futures = new ArrayList<>();

            // 15 resource items
            for (String id : M3_RESOURCE_IDS) {
                Identifier res = McSlimeMod.id(id);
                String texRef = McSlimeMod.MODID + ":item/" + id;

                JsonObject im = new JsonObject();
                im.addProperty("parent", "minecraft:item/generated");
                JsonObject textures = new JsonObject();
                textures.addProperty("layer0", texRef);
                im.add("textures", textures);
                futures.add(DataProvider.saveStable(cache, im, itemModels.json(res)));

                JsonObject ci = new JsonObject();
                JsonObject modelObj = new JsonObject();
                modelObj.addProperty("type", "minecraft:model");
                modelObj.addProperty("model", texRef);
                ci.add("model", modelObj);
                futures.add(DataProvider.saveStable(cache, ci, clientItems.json(res)));
            }

            // 3 sculpted resource node blocks (charged=true/false)
            for (String id : M3_NODE_IDS) {
                Identifier res = McSlimeMod.id(id);
                String blockModelRef = McSlimeMod.MODID + ":block/" + id;
                String itemModelRef = McSlimeMod.MODID + ":item/" + id;

                // Multipart: empty shell always, plus the held resource's contents while charged
                com.google.gson.JsonArray multipart = new com.google.gson.JsonArray();
                multipart.add(part(blockModelRef + "_base", null));
                futures.add(DataProvider.saveStable(cache, buildNodeBase(id), blockModels.json(McSlimeMod.id(id + "_base"))));

                List<String> contents = new ArrayList<>(NODE_CONTENTS.get(id));
                contents.add(0, "unset");
                for (String r : contents) {
                    String modelPath = id + "_contents_" + r;
                    futures.add(DataProvider.saveStable(cache, buildNodeContents(id, r.equals("unset") ? null : r),
                            blockModels.json(McSlimeMod.id(modelPath))));
                    JsonObject when = new JsonObject();
                    when.addProperty("charged", "true");
                    when.addProperty("resource", r);
                    multipart.add(part(McSlimeMod.MODID + ":block/" + modelPath, when));
                }
                JsonObject bs = new JsonObject();
                bs.add("multipart", multipart);
                futures.add(DataProvider.saveStable(cache, bs, blockstates.json(res)));

                // Full sculpted 3D node model (used by the item)
                futures.add(DataProvider.saveStable(cache, buildNodeModel(id), blockModels.json(res)));

                JsonObject im = new JsonObject();
                im.addProperty("parent", blockModelRef);
                futures.add(DataProvider.saveStable(cache, im, itemModels.json(res)));

                JsonObject ci = new JsonObject();
                JsonObject modelObj = new JsonObject();
                modelObj.addProperty("type", "minecraft:model");
                modelObj.addProperty("model", itemModelRef);
                ci.add("model", modelObj);
                futures.add(DataProvider.saveStable(cache, ci, clientItems.json(res)));
            }

            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        @Override
        public String getName() {
            return "McSlime M3 Resource & 3D Node Assets";
        }
    }
}
