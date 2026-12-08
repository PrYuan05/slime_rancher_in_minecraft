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
 * - 3 two-block-tall SR2-style 3D Resource Node block models, blockstates, Client Items, and drop-self loot tables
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

    // ---- 兩格高節點的內容物幾何（第三批，照 SR2 遊戲模型；唯一來源是 docs/art_spec_v7/models/rebuild_resource_nodes.py，
    //      用 --java 印出貼上）。外殼與物品模型是手寫資源（見 buildNodeBase）。----
    private static final List<JsonObject> GEYSER_POOL = List.of(
            box(4, 4, 4, 12, 5, 12, "res")
    );
    private static final List<JsonObject> MINERAL_CRYSTAL = List.of(
            box(6, 13, 6, 10, 27, 10, "res"),
            box(7, 27, 7, 9, 30, 9, "res"),
            rotBox(2, 12, 7, 5, 22, 10, "res", "z", 22.5, 3.5, 12, 8.5),
            rotBox(11, 12, 5, 14, 21, 8, "res", "z", -22.5, 12.5, 12, 6.5),
            rotBox(6, 12, 10, 9, 20, 13, "res", "x", 22.5, 7.5, 12, 11.5),
            rotBox(8, 12, 2, 10, 18, 4, "res", "x", -22.5, 9, 12, 3),
            rotBox(0, 5, 6, 2, 9, 8, "res", "z", 22.5, 1, 5, 7),
            box(13, 7, 11, 15, 11, 13, "res")
    );
    private static final List<JsonObject> MINERAL_PETAL = List.of(
            box(7, 13, 7, 9, 21, 9, "res"),
            box(3, 12, 10, 4, 17, 11, "res"),
            box(12, 12, 3, 13, 16, 4, "res"),
            box(6, 21, 6, 10, 23, 10, "res"),
            rotBox(1, 21, 7, 6, 22, 9, "res", "z", -22.5, 6, 21.5, 8),
            rotBox(10, 21, 7, 15, 22, 9, "res", "z", 22.5, 10, 21.5, 8),
            rotBox(7, 21, 1, 9, 22, 6, "res", "x", 22.5, 8, 21.5, 6),
            rotBox(7, 21, 10, 9, 22, 15, "res", "x", -22.5, 8, 21.5, 10),
            box(2, 17, 9, 5, 19, 12, "res"),
            box(11, 16, 2, 14, 18, 5, "res")
    );
    private static final List<JsonObject> MINERAL_FOSSIL = List.of(
            box(4, 13, 5, 11, 18, 11, "res"),
            box(5, 18, 6, 10, 19, 10, "res"),
            box(12, 13, 4, 13, 19, 5, "res"),
            box(12, 13, 6, 13, 19, 7, "res"),
            box(12, 13, 8, 13, 19, 9, "res"),
            box(12, 13, 10, 13, 19, 11, "res"),
            box(11, 19, 3, 14, 20, 12, "res"),
            rotBox(2, 13, 3, 9, 15, 5, "res", "y", -22.5, 5.5, 14, 4)
    );
    private static final List<JsonObject> MINERAL_POWDER = List.of(
            box(3, 13, 3, 13, 16, 13, "res"),
            box(4, 16, 4, 12, 19, 12, "res"),
            box(6, 19, 6, 10, 21, 10, "res"),
            box(7, 21, 7, 9, 22, 9, "res")
    );
    private static final List<JsonObject> MINERAL_FLAKE = List.of(
            box(7, 13, 7, 9, 15, 9, "res"),
            box(7, 15, 7, 9, 25, 9, "res"),
            box(3, 19, 7, 7, 21, 9, "res"),
            box(9, 19, 7, 13, 21, 9, "res"),
            rotBox(3, 19, 7, 7, 21, 9, "res", "z", 45, 8, 20, 8),
            rotBox(9, 19, 7, 13, 21, 9, "res", "z", 45, 8, 20, 8),
            rotBox(3, 19, 7, 7, 21, 9, "res", "z", -45, 8, 20, 8),
            rotBox(9, 19, 7, 13, 21, 9, "res", "z", -45, 8, 20, 8)
    );

    /** 礦物節點依資源換造型：花瓣、化石、粉堆、雪花，其餘是晶叢。 */
    private static List<JsonObject> mineralShape(String res) {
        if (res == null) return MINERAL_CRYSTAL;
        return switch (res) {
            case "tin_petal" -> MINERAL_PETAL;
            case "slime_fossil" -> MINERAL_FOSSIL;
            case "silky_sand", "lava_dust" -> MINERAL_POWDER;
            case "perfect_snowflake" -> MINERAL_FLAKE;
            default -> MINERAL_CRYSTAL;
        };
    }

    /** The baked (non-animated) contents of a charged node; the hive's honey is drawn by the renderer. */
    private static List<JsonObject> contentElements(String id, String res) {
        return switch (id) {
            case "resource_node_mineral" -> mineralShape(res);
            case "resource_node_geyser" -> GEYSER_POOL;
            default -> List.of();
        };
    }

    private static String defaultContentTexture(String id) {
        return switch (id) {
            case "resource_node_geyser" -> "sr2_part_cyan_glow";
            case "resource_node_hive" -> "node_res_wild_honey";
            default -> "sr2_part_amber_crystal";
        };
    }

    private static String particleTexture(String id) {
        return id.equals("resource_node_hive") ? "sr2_part_wood" : "sr2_part_rock";
    }

    /**
     * 外殼與物品用的完整模型是手寫資源（工法 H 打包的零重疊 UV，src/main/resources 的 {@code <id>_shell}、{@code <id>_full}，
     * 由 docs/art_spec_v7/models/rebuild_resource_nodes.py 產生）；這裡只寫指過去的 parent。
     */
    private static JsonObject parentOnly(String model) {
        JsonObject m = new JsonObject();
        m.addProperty("parent", McSlimeMod.MODID + ":block/" + model);
        return m;
    }

    private static JsonObject buildNodeBase(String id) {
        return parentOnly(id + "_shell");
    }

    /** Upper half: no geometry (the lower half's model reaches y=32), only a particle texture. */
    private static JsonObject buildNodeUpper(String id) {
        return buildBlockModel(particleTexture(id), Map.of(), List.of());
    }

    /**
     * The visible contents of a charged node, drawn in the colours of the held resource
     * ({@code textures/block/node_res_<resource>.png}). {@code res == null} keeps the default look.
     */
    private static JsonObject buildNodeContents(String id, String res) {
        String t = res == null ? defaultContentTexture(id) : "node_res_" + res;
        return buildBlockModel(t, Map.of("res", t), contentElements(id, res));
    }

    /** Full node (shell + default contents + static copies of the animated parts) for the inventory item. */
    private static JsonObject buildNodeModel(String id) {
        return parentOnly(id + "_full");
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

                // Multipart: lower half = empty shell always, plus the held resource's contents while charged;
                // upper half = empty model (collision/outline only). The hive's contents are drawn by ResourceNodeRenderer.
                com.google.gson.JsonArray multipart = new com.google.gson.JsonArray();
                JsonObject lowerOnly = new JsonObject();
                lowerOnly.addProperty("half", "lower");
                if (id.equals("resource_node_hive")) {
                    // 蜂巢吊在樹上（hanging=true）時沒有木架，只有樹枝下的柄（手寫 resource_node_hive_hanging_shell）
                    lowerOnly.addProperty("hanging", "false");
                    JsonObject hanging = new JsonObject();
                    hanging.addProperty("half", "lower");
                    hanging.addProperty("hanging", "true");
                    multipart.add(part(blockModelRef + "_hanging", hanging));
                    futures.add(DataProvider.saveStable(cache, parentOnly(id + "_hanging_shell"),
                            blockModels.json(McSlimeMod.id(id + "_hanging"))));
                }
                multipart.add(part(blockModelRef + "_base", lowerOnly));
                futures.add(DataProvider.saveStable(cache, buildNodeBase(id), blockModels.json(McSlimeMod.id(id + "_base"))));
                JsonObject upperOnly = new JsonObject();
                upperOnly.addProperty("half", "upper");
                multipart.add(part(blockModelRef + "_upper", upperOnly));
                futures.add(DataProvider.saveStable(cache, buildNodeUpper(id), blockModels.json(McSlimeMod.id(id + "_upper"))));

                if (!id.equals("resource_node_hive")) {
                    List<String> contents = new ArrayList<>(NODE_CONTENTS.get(id));
                    contents.add(0, "unset");
                    for (String r : contents) {
                        String modelPath = id + "_contents_" + r;
                        futures.add(DataProvider.saveStable(cache, buildNodeContents(id, r.equals("unset") ? null : r),
                                blockModels.json(McSlimeMod.id(modelPath))));
                        JsonObject when = new JsonObject();
                        when.addProperty("charged", "true");
                        when.addProperty("half", "lower");
                        when.addProperty("resource", r);
                        multipart.add(part(McSlimeMod.MODID + ":block/" + modelPath, when));
                    }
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
