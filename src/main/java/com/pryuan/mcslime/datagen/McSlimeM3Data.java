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
        registerDropSelf(ctx, McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get());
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

    /** 間歇泉裡用寬扁低丘（不是岩堆）的資源，和 rebuild_resource_nodes.py 的 GEYSER_FLAT_RES 一致。 */
    private static final List<String> GEYSER_FLAT_RES = List.of("dream_bubble", "perfect_snowflake");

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
        // 2026-12-10：內容物也改成手寫資源 {@code <id>_cnt_<resource>}（每種礦自己的大小，切在 16 px 格線上、UV 用世界座標 mod 16，
        // 沒有斷面也不會取到圖集外），由 docs/art_spec_v7/models/rebuild_resource_nodes.py 產生；這裡只寫指過去的 parent。
        return parentOnly(id + "_cnt_" + (res == null ? "unset" : res));
    }

    /** Full node (shell + default contents + static copies of the animated parts) for the inventory item. */
    private static JsonObject buildNodeModel(String id) {
        return parentOnly(id + "_full");
    }

    /**
     * The item's own model: the full node, turned, moved and shrunk to fill its inventory slot (they are up to 45 px
     * across, far more than the slot's 16). Reckoned from the {@code _full} models' corners: look again when those change.
     */
    private static JsonObject itemModel(String id) {
        float[] view = switch (id) {   // turn, right, up, scale
            case "resource_node_mineral" -> new float[] {225, -1.01F, 0.5F, 0.357F};
            case "resource_node_geyser" -> new float[] {225, 0.82F, -0.35F, 0.295F};
            case "resource_node_hive" -> new float[] {45, -0.09F, -1.04F, 0.411F};
            default -> new float[] {225, 0.44F, 2.02F, 0.578F};
        };
        JsonObject gui = new JsonObject();
        gui.add("rotation", numbers(30, view[0], 0));
        gui.add("translation", numbers(view[1], view[2], 0));
        gui.add("scale", numbers(view[3], view[3], view[3]));
        JsonObject display = new JsonObject();
        display.add("gui", gui);
        JsonObject m = parentOnly(id);
        m.add("display", display);
        return m;
    }

    private static com.google.gson.JsonArray numbers(float... n) {
        com.google.gson.JsonArray a = new com.google.gson.JsonArray();
        for (float f : n) a.add(f);
        return a;
    }

    private static JsonObject part(String model, JsonObject when) {
        JsonObject p = new JsonObject();
        JsonObject apply = new JsonObject();
        apply.addProperty("model", model);
        p.add("apply", apply);
        if (when != null) p.add("when", when);
        return p;
    }

    /** The model for each way the block faces: as modelled for south, turned with it for the others. */
    private static void turned(com.google.gson.JsonArray multipart, String model, JsonObject when) {
        for (net.minecraft.core.Direction d : new net.minecraft.core.Direction[] {net.minecraft.core.Direction.SOUTH,
                net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST}) {
            JsonObject w = when.deepCopy();
            w.addProperty("facing", d.getSerializedName());
            JsonObject p = part(model, w);
            if (d != net.minecraft.core.Direction.SOUTH) p.getAsJsonObject("apply").addProperty("y", (int) d.toYRot());
            multipart.add(p);
        }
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
                    turned(multipart, blockModelRef + "_hanging", hanging);
                    futures.add(DataProvider.saveStable(cache, parentOnly(id + "_hanging_shell"),
                            blockModels.json(McSlimeMod.id(id + "_hanging"))));
                }
                if (id.equals("resource_node_geyser")) {
                    // SR2：夢泡泡、完美雪花的間歇泉沒有岩堆，是一塊寬扁的低丘（手寫 resource_node_geyser_flat_shell）
                    List<String> rock = new ArrayList<>(NODE_CONTENTS.get(id));
                    rock.removeAll(GEYSER_FLAT_RES);
                    rock.add(0, "unset");
                    lowerOnly.addProperty("resource", String.join("|", rock));
                    JsonObject flat = new JsonObject();
                    flat.addProperty("half", "lower");
                    flat.addProperty("resource", String.join("|", GEYSER_FLAT_RES));
                    multipart.add(part(blockModelRef + "_base", lowerOnly));
                    multipart.add(part(blockModelRef + "_flat", flat));
                    futures.add(DataProvider.saveStable(cache, parentOnly(id + "_flat_shell"),
                            blockModels.json(McSlimeMod.id(id + "_flat"))));
                } else if (id.equals("resource_node_hive")) {
                    turned(multipart, blockModelRef + "_base", lowerOnly);
                } else {
                    multipart.add(part(blockModelRef + "_base", lowerOnly));
                }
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

                futures.add(DataProvider.saveStable(cache, itemModel(id), itemModels.json(res)));

                JsonObject ci = new JsonObject();
                JsonObject modelObj = new JsonObject();
                modelObj.addProperty("type", "minecraft:model");
                modelObj.addProperty("model", itemModelRef);
                ci.add("model", modelObj);
                futures.add(DataProvider.saveStable(cache, ci, clientItems.json(res)));
            }

            // 陽光樹液：貼在樹幹側面，一格。模型朝上建好，x=90 + y 轉到四個方向（和 rebuild_sun_sap_node.py 一致）
            {
                String id = "resource_node_sun_sap";
                Identifier res = McSlimeMod.id(id);
                String ref = McSlimeMod.MODID + ":block/" + id;
                com.google.gson.JsonArray multipart = new com.google.gson.JsonArray();
                String[] facings = {"north", "east", "south", "west"};
                for (int contents = 0; contents < 2; contents++) {
                    for (int i = 0; i < 4; i++) {
                        JsonObject when = new JsonObject();
                        if (contents == 1) when.addProperty("charged", "true");
                        when.addProperty("facing", facings[i]);
                        JsonObject apply = new JsonObject();
                        apply.addProperty("model", ref + (contents == 1 ? "_contents" : "_base"));
                        apply.addProperty("x", 90);
                        apply.addProperty("y", i * 90);
                        JsonObject p = new JsonObject();
                        p.add("apply", apply);
                        p.add("when", when);
                        multipart.add(p);
                    }
                }
                JsonObject bs = new JsonObject();
                bs.add("multipart", multipart);
                futures.add(DataProvider.saveStable(cache, bs, blockstates.json(res)));
                futures.add(DataProvider.saveStable(cache, parentOnly(id + "_shell"), blockModels.json(McSlimeMod.id(id + "_base"))));
                futures.add(DataProvider.saveStable(cache, parentOnly(id + "_cnt"), blockModels.json(McSlimeMod.id(id + "_contents"))));
                futures.add(DataProvider.saveStable(cache, parentOnly(id + "_full"), blockModels.json(res)));
                futures.add(DataProvider.saveStable(cache, itemModel(id), itemModels.json(res)));
                JsonObject ci = new JsonObject();
                JsonObject modelObj = new JsonObject();
                modelObj.addProperty("type", "minecraft:model");
                modelObj.addProperty("model", McSlimeMod.MODID + ":item/" + id);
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
