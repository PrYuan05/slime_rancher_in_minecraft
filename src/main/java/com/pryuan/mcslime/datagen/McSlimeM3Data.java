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

    /** Empty shell of a node: what is left after harvesting. */
    private static List<JsonObject> baseElements(String id) {
        return switch (id) {
            // 岩塊堆，頂上一階讓輪廓變圓（整數格線，16 texel／格；幾何來源 docs/art_spec_v7/models/rebuild_resource_nodes.py）
            case "resource_node_mineral" -> List.of(
                    box(2, 0, 3, 10, 4, 11, "rock"),
                    box(8, 0, 7, 14, 3, 13, "rock"),
                    box(3, 0, 10, 8, 2, 15, "rock"),
                    box(9, 0, 2, 13, 2, 6, "rock"),
                    box(4, 4, 5, 8, 5, 9, "rock")
            );
            // 十字疊出的圓丘，上面一圈火山口壁，口底暗色
            case "resource_node_geyser" -> List.of(
                    box(2, 0, 4, 14, 2, 12, "rock"),
                    box(4, 0, 2, 12, 2, 4, "rock"),
                    box(4, 0, 12, 12, 2, 14, "rock"),
                    box(4, 2, 4, 12, 4, 6, "rock"),
                    box(4, 2, 10, 12, 4, 12, "rock"),
                    box(4, 2, 6, 6, 4, 10, "rock"),
                    box(10, 2, 6, 12, 4, 10, "rock"),
                    box(6, 2, 6, 10, 3, 10, "dark"),
                    box(10, 4, 10, 12, 5, 12, "rock"),
                    box(4, 4, 4, 6, 5, 6, "rock")
            );
            // 樹樁＋三條根，階梯狀圓蜂巢，正面暗色出入口
            case "resource_node_hive" -> List.of(
                    box(6, 0, 6, 10, 3, 10, "wood"),
                    box(3, 0, 7, 6, 1, 9, "wood"),
                    box(10, 0, 7, 13, 1, 9, "wood"),
                    box(7, 0, 10, 9, 1, 13, "wood"),
                    box(4, 3, 4, 12, 4, 12, "hive"),
                    box(3, 4, 4, 13, 11, 12, "hive"),
                    box(4, 4, 3, 12, 11, 4, "hive"),
                    box(4, 4, 12, 12, 11, 13, "hive"),
                    box(4, 11, 4, 12, 12, 12, "hive"),
                    box(5, 12, 5, 11, 14, 11, "hive"),
                    box(6, 14, 6, 10, 15, 10, "hive"),
                    box(7, 6, 2, 9, 8, 3, "dark")
            );
            default -> throw new IllegalArgumentException("Unknown node id: " + id);
        };
    }

    /** What a charged node holds, textured with {@code key}. */
    private static List<JsonObject> contentElements(String id, String key) {
        return switch (id) {
            // 5 根傾斜晶體（只有晶體保留 22.5°／45° 傾斜，不開 rescale）
            case "resource_node_mineral" -> List.of(
                    rotBox(5, 4, 5, 7, 13, 7, key, "y", 45, 6, 4, 6),
                    rotBox(10, 3, 8, 12, 10, 10, key, "z", -22.5, 11, 3, 9),
                    rotBox(3, 4, 8, 5, 9, 10, key, "x", 22.5, 4, 4, 9),
                    rotBox(11, 3, 11, 13, 8, 13, key, "x", -22.5, 12, 3, 12),
                    rotBox(7, 4, 3, 9, 8, 5, key, "z", -45, 8, 4, 4)
            );
            // 口內液面、噴柱、頂端水花與兩顆水滴
            case "resource_node_geyser" -> List.of(
                    box(6, 3, 6, 10, 4, 10, key),
                    box(7, 4, 7, 9, 12, 9, key),
                    box(6, 12, 7, 10, 13, 9, key),
                    box(7, 12, 6, 9, 13, 7, key),
                    box(7, 12, 9, 9, 13, 10, key),
                    box(8, 14, 5, 9, 15, 6, key),
                    box(10, 15, 8, 11, 16, 9, key)
            );
            // 從蜂巢四面滲出的蜜塊＋頂上一滴
            case "resource_node_hive" -> List.of(
                    box(9, 5, 2, 11, 9, 3, key),
                    box(13, 6, 6, 14, 10, 8, key),
                    box(2, 5, 9, 3, 8, 11, key),
                    box(9, 6, 13, 11, 9, 14, key),
                    box(7, 15, 7, 9, 16, 9, key)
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
