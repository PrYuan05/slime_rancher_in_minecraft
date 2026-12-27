package com.pryuan.mcslime.datagen;

import com.google.gson.JsonArray;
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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * MC 26.3 DataGen provider for Milestone 2 Science Gadgets:
 * - Drop-self block loot tables ({@link #bootstrapLoot})
 * - Custom SR2-faithful multi-element 3D block models, blockstates, item models, and Client Items
 */
public final class McSlimeGadgetData {
    private static final String[] GADGET_IDS = {
            "slime_bait", "hydro_turret", "teleporter", "market_link", "refinery_link"
    };

    private McSlimeGadgetData() {}

    public static void bootstrapLoot(BootstrapContext<LootTable> ctx) {
        registerDropSelf(ctx, McSlimeBlocks.SLIME_BAIT.get());
        registerDropSelf(ctx, McSlimeBlocks.HYDRO_TURRET.get());
        registerDropSelf(ctx, McSlimeBlocks.TELEPORTER.get());
        registerDropSelf(ctx, McSlimeBlocks.MARKET_LINK.get());
        registerDropSelf(ctx, McSlimeBlocks.REFINERY_LINK.get());
    }

    private static void registerDropSelf(BootstrapContext<LootTable> ctx, Block block) {
        block.getLootTable().ifPresent(key -> ctx.register(key, LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(Holder.direct(new ConstantValue(1)))
                        .add(LootItem.lootTableItem(block)))
                .build()));
    }

    static JsonObject box(double x1, double y1, double z1, double x2, double y2, double z2, String texKey) {
        return rotBox(x1, y1, z1, x2, y2, z2, texKey, null, 0, 8, 8, 8);
    }

    static JsonObject rotBox(double x1, double y1, double z1, double x2, double y2, double z2,
                             String texKey, String axis, double angle, double ox, double oy, double oz) {
        JsonObject el = new JsonObject();
        el.add("from", vec3(x1, y1, z1));
        el.add("to", vec3(x2, y2, z2));
        if (axis != null && Math.abs(angle) > 1e-4) {
            JsonObject rot = new JsonObject();
            rot.add("origin", vec3(ox, oy, oz));
            rot.addProperty("axis", axis);
            rot.addProperty("angle", angle);
            el.add("rotation", rot);
        }
        JsonObject faces = new JsonObject();
        for (String dir : new String[]{"north", "south", "east", "west", "up", "down"}) {
            JsonObject f = new JsonObject();
            f.addProperty("texture", "#" + texKey);
            faces.add(dir, f);
        }
        el.add("faces", faces);
        return el;
    }

    private static JsonArray vec3(double x, double y, double z) {
        JsonArray a = new JsonArray();
        a.add(x);
        a.add(y);
        a.add(z);
        return a;
    }

    static JsonObject buildBlockModel(String particleTex, Map<String, String> textures, List<JsonObject> elements) {
        JsonObject root = new JsonObject();
        root.addProperty("parent", "minecraft:block/block");
        JsonObject tex = new JsonObject();
        tex.addProperty("particle", McSlimeMod.MODID + ":block/" + particleTex);
        textures.forEach((k, v) -> tex.addProperty(k, McSlimeMod.MODID + ":block/" + v));
        root.add("textures", tex);
        JsonArray els = new JsonArray();
        elements.forEach(els::add);
        root.add("elements", els);
        return root;
    }

    private static JsonObject parentOnly(String model) {
        JsonObject root = new JsonObject();
        root.addProperty("parent", McSlimeMod.MODID + ":block/" + model);
        return root;
    }

    private static JsonObject buildModelFor(String id) {
        return switch (id) {
            // 誘餌、水砲台：手做模型（docs/art_spec_v7/models/build_gadgets_c.py，工法 H，2026-12-09），這裡只指過去
            case "slime_bait" -> parentOnly("slime_bait_fruit_shell");   // 物品圖示用水果版
            case "hydro_turret" -> parentOnly("hydro_turret_shell");
            // 傳送器、市場連結、精煉廠連結：手做模型（docs/art_spec_v7/models/build_gadgets_g4.py，工法 H，2026-12-10 GOAL G4）
            case "teleporter" -> parentOnly("teleporter_shell");
            case "market_link" -> parentOnly("market_link_shell");
            case "refinery_link" -> parentOnly("refinery_link_shell");
            default -> throw new IllegalArgumentException("Unknown gadget id: " + id);
        };
    }

    public static final class ModelAssetsProvider implements DataProvider {
        private final PackOutput output;

        public ModelAssetsProvider(PackOutput output) {
            this.output = output;
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            PackOutput.PathProvider blockstates = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "blockstates");
            PackOutput.PathProvider blockModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/block");
            PackOutput.PathProvider itemModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/item");
            PackOutput.PathProvider clientItems = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "items");

            List<CompletableFuture<?>> futures = new ArrayList<>();
            for (String id : GADGET_IDS) {
                Identifier res = McSlimeMod.id(id);
                String blockModelRef = McSlimeMod.MODID + ":block/" + id;
                String itemModelRef = McSlimeMod.MODID + ":item/" + id;

                // 1. blockstates/<id>.json
                JsonObject bs = new JsonObject();
                JsonObject variants = new JsonObject();
                if ("teleporter".equals(id)) {
                    for (int ch = 0; ch < 8; ch++) {
                        JsonObject v = new JsonObject();   // 每個頻道的底座有自己的顏色（build_small_gadgets.py）
                        v.addProperty("model", ch == 0 ? blockModelRef : McSlimeMod.MODID + ":block/teleporter_shell_" + ch);
                        variants.add("channel=" + ch, v);
                    }
                } else if ("slime_bait".equals(id)) {   // 食物 × 朝向；每種食物一個手做模型（build_small_gadgets.py）
                    String[] dirs = {"north", "east", "south", "west"};
                    for (String food : new String[]{"none", "fruit", "veggie", "meat"}) {
                        for (int i = 0; i < 4; i++) {
                            JsonObject v = new JsonObject();
                            v.addProperty("model", McSlimeMod.MODID + ":block/slime_bait_" + food + "_shell");
                            if (i > 0) v.addProperty("y", 90 * i);
                            variants.add("facing=" + dirs[i] + ",food=" + food, v);
                        }
                    }
                } else if ("hydro_turret".equals(id)) {   // 鏡頭朝放下的玩家（模型預設朝北）
                    String[] dirs = {"north", "east", "south", "west"};
                    for (int i = 0; i < 4; i++) {
                        JsonObject v = new JsonObject();
                        v.addProperty("model", blockModelRef);
                        if (i > 0) v.addProperty("y", 90 * i);
                        variants.add("facing=" + dirs[i], v);
                    }
                } else if ("market_link".equals(id)) {   // 上面空著時是兩格高的大台，由上半畫；不然是一格的小台（build_silo.py）
                    String[][] halves = {{"small", "market_link"}, {"lower", "market_link_lower"}, {"upper", "market_link_tall"}};
                    for (String[] half : halves) {
                        JsonObject v = new JsonObject();
                        v.addProperty("model", McSlimeMod.MODID + ":block/" + half[1]);
                        variants.add("half=" + half[0], v);
                    }
                } else {
                    JsonObject v = new JsonObject();
                    v.addProperty("model", blockModelRef);
                    variants.add("", v);
                }
                bs.add("variants", variants);
                futures.add(DataProvider.saveStable(cache, bs, blockstates.json(res)));

                // 2. models/block/<id>.json (sculpted SR2 multi-element 3D model)
                futures.add(DataProvider.saveStable(cache, buildModelFor(id), blockModels.json(res)));

                // 3. models/item/<id>.json (inherits 3D block model in hand/inventory)
                JsonObject im = new JsonObject();
                // 傳送器的物品多一圈圓環；放下後的圓環由 PlayerTeleporterRenderer 畫
                im.addProperty("parent", "teleporter".equals(id) ? McSlimeMod.MODID + ":block/teleporter_item"
                        : "market_link".equals(id) ? McSlimeMod.MODID + ":block/market_link_tall" : blockModelRef);
                futures.add(DataProvider.saveStable(cache, im, itemModels.json(res)));

                // 4. items/<id>.json (MC 26.3 Client Items)
                JsonObject ci = new JsonObject();
                JsonObject modelObj = new JsonObject();
                modelObj.addProperty("type", "minecraft:model");
                modelObj.addProperty("model", itemModelRef);
                ci.add("model", modelObj);
                Path ciPath = clientItems.json(res);
                futures.add(DataProvider.saveStable(cache, ci, ciPath));
            }
            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        @Override
        public String getName() {
            return "McSlime M2 Gadget 3D Models & Blockstates";
        }
    }
}
