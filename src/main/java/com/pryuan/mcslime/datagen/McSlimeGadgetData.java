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

    private static JsonObject buildModelFor(String id) {
        return switch (id) {
            case "slime_bait" -> buildBlockModel("sr2_part_fruit_red", Map.of(
                    "base", "sr2_part_cream",
                    "metal", "sr2_part_metal",
                    "fruit", "sr2_part_fruit_red",
                    "wood", "sr2_part_wood",
                    "leaf", "sr2_part_leaf_teal"
            ), List.of(
                    box(2, 0, 2, 14, 2, 14, "base"),
                    box(4, 2, 4, 12, 3, 12, "base"),
                    box(6, 3, 6, 10, 5, 10, "metal"),
                    rotBox(5.5, 5, 5.5, 10.5, 7, 10.5, "metal", "y", 22.5, 8, 6, 8),
                    box(6, 7, 6, 10, 9, 10, "metal"),
                    box(4.5, 9, 4.5, 11.5, 14.5, 11.5, "fruit"),
                    box(7.5, 14.5, 7.5, 8.5, 16, 8.5, "wood"),
                    rotBox(8.2, 14.2, 7.2, 12, 15.2, 8.8, "leaf", "z", -22.5, 8.2, 14.7, 8)
            ));
            case "hydro_turret" -> buildBlockModel("sr2_part_blue", Map.of(
                    "base", "sr2_part_cream",
                    "metal", "sr2_part_metal",
                    "dark", "sr2_part_dark",
                    "blue", "sr2_part_blue",
                    "cyan", "sr2_part_cyan_glow",
                    "lime", "sr2_part_lime_glow"
            ), List.of(
                    box(1.5, 0, 1.5, 14.5, 2.5, 14.5, "base"),
                    box(5, 2.5, 5, 11, 6, 11, "metal"),
                    box(3.5, 6, 4, 12.5, 13.5, 12, "blue"),
                    box(5, 13.5, 5.5, 11, 15, 10.5, "blue"),
                    box(2.5, 7.5, 6, 3.5, 12, 10, "dark"),
                    box(12.5, 7.5, 6, 13.5, 12, 10, "dark"),
                    box(2.2, 9, 7, 2.6, 10.5, 9, "lime"),
                    box(6.5, 8.5, 0.5, 9.5, 11.5, 4, "metal"),
                    box(7, 9, 0, 9, 11, 0.6, "cyan")
            ));
            case "teleporter" -> buildBlockModel("sr2_part_pink_glow", Map.of(
                    "dark", "sr2_part_dark",
                    "metal", "sr2_part_metal",
                    "pink", "sr2_part_pink_glow"
            ), List.of(
                    box(1, 0, 2, 15, 2, 14, "dark"),
                    box(2, 0, 1, 14, 2, 15, "dark"),
                    box(5.5, 2, 1, 10.5, 4, 3.5, "metal"),
                    box(1.5, 2, 10.5, 4.5, 4, 14, "metal"),
                    box(11.5, 2, 10.5, 14.5, 4, 14, "metal"),
                    box(3.5, 2, 3.5, 12.5, 3.5, 5, "pink"),
                    box(3.5, 2, 11, 12.5, 3.5, 12.5, "pink"),
                    box(3.5, 2, 5, 5, 3.5, 11, "pink"),
                    box(11, 2, 5, 12.5, 3.5, 11, "pink"),
                    box(5.5, 2.2, 5.5, 10.5, 3.2, 10.5, "pink")
            ));
            case "market_link" -> buildBlockModel("sr2_part_cream", Map.of(
                    "base", "sr2_part_cream",
                    "blue", "sr2_part_blue",
                    "dark", "sr2_part_dark",
                    "lime", "sr2_part_lime_glow"
            ), List.of(
                    box(1.5, 0, 1.5, 14.5, 2, 14.5, "base"),
                    box(3, 2, 3, 13, 5, 13, "blue"),
                    box(3.5, 5, 4, 12.5, 15.5, 12, "base"),
                    box(5.5, 6, 3.2, 10.5, 10.5, 4, "dark"),
                    box(6.5, 7, 2.8, 9.5, 9.5, 3.3, "lime"),
                    box(5, 11.5, 3.3, 11, 14.5, 4, "dark"),
                    box(4.4, 14.4, 3.5, 5.4, 15.2, 4.1, "lime"),
                    box(10.6, 14.4, 3.5, 11.6, 15.2, 4.1, "lime")
            ));
            case "refinery_link" -> buildBlockModel("sr2_part_cream", Map.of(
                    "base", "sr2_part_cream",
                    "blue", "sr2_part_blue",
                    "dark", "sr2_part_dark",
                    "lime", "sr2_part_lime_glow"
            ), List.of(
                    box(1.5, 0, 1.5, 14.5, 2, 14.5, "base"),
                    box(3, 2, 3, 13, 3.5, 13, "blue"),
                    box(4.5, 3.5, 4.5, 11.5, 5, 11.5, "lime"),
                    box(3.5, 5, 3.5, 12.5, 13.5, 12.5, "base"),
                    box(5, 13.5, 5, 11, 14.8, 11, "base"),
                    box(5, 6.5, 2.8, 11, 12, 3.6, "dark"),
                    box(6.5, 8, 2.4, 9.5, 10.5, 2.9, "lime"),
                    rotBox(3.5, 13.5, 7.2, 4.8, 16, 8.8, "lime", "z", 22.5, 4.1, 13.5, 8),
                    rotBox(11.2, 13.5, 7.2, 12.5, 16, 8.8, "lime", "z", -22.5, 11.9, 13.5, 8)
            ));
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
                        JsonObject v = new JsonObject();
                        v.addProperty("model", blockModelRef);
                        variants.add("channel=" + ch, v);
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
                im.addProperty("parent", blockModelRef);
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
