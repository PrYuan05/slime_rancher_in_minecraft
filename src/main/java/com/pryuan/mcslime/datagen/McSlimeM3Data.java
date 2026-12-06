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

    private static JsonObject buildNodeModel(String id) {
        return switch (id) {
            case "resource_node_mineral" -> buildBlockModel("sr2_part_rock", Map.of(
                    "rock", "sr2_part_rock",
                    "crystal", "sr2_part_amber_crystal",
                    "pink", "sr2_part_pink_glow"
            ), List.of(
                    box(1, 0, 1, 15, 3.5, 15, "rock"),
                    box(3, 3.5, 3, 13, 6, 13, "rock"),
                    box(6.5, 5.5, 6.5, 9.5, 15.5, 9.5, "crystal"),
                    rotBox(3.5, 5, 6.5, 6, 12.5, 9, "crystal", "z", 22.5, 5, 5, 8),
                    rotBox(10, 5, 6.5, 12.5, 12, 9, "pink", "z", -22.5, 11, 5, 8),
                    rotBox(6.5, 5, 3.5, 9, 11.5, 6, "crystal", "x", -22.5, 8, 5, 5),
                    rotBox(6.5, 5, 10, 9, 11, 12.5, "pink", "x", 22.5, 8, 5, 11)
            ));
            case "resource_node_geyser" -> buildBlockModel("sr2_part_rock", Map.of(
                    "rock", "sr2_part_rock",
                    "dark", "sr2_part_dark",
                    "cyan", "sr2_part_cyan_glow"
            ), List.of(
                    box(1, 0, 1, 15, 4, 15, "rock"),
                    box(2, 4, 2, 14, 7.5, 4.5, "dark"),
                    box(2, 4, 11.5, 14, 7.5, 14, "dark"),
                    box(2, 4, 4.5, 4.5, 7.5, 11.5, "dark"),
                    box(11.5, 4, 4.5, 14, 7.5, 11.5, "dark"),
                    box(4.5, 4, 4.5, 11.5, 6.5, 11.5, "cyan"),
                    box(6.5, 6.5, 6.5, 9.5, 12.5, 9.5, "cyan")
            ));
            case "resource_node_hive" -> buildBlockModel("sr2_part_hive", Map.of(
                    "wood", "sr2_part_wood",
                    "hive", "sr2_part_hive",
                    "amber", "sr2_part_amber_crystal",
                    "dark", "sr2_part_dark"
            ), List.of(
                    box(2, 0, 2, 14, 2.5, 14, "wood"),
                    box(3, 2.5, 3, 13, 6.5, 13, "hive"),
                    box(2, 6.5, 2, 14, 11, 14, "hive"),
                    box(4, 11, 4, 12, 14.5, 12, "hive"),
                    box(6, 14.5, 6, 10, 16, 10, "hive"),
                    box(6.5, 7, 1.5, 9.5, 10, 2.2, "dark"),
                    box(10, 4, 1.7, 11.5, 7.5, 2.2, "amber")
            ));
            default -> throw new IllegalArgumentException("Unknown node id: " + id);
        };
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

                JsonObject bs = new JsonObject();
                JsonObject variants = new JsonObject();
                for (String stateKey : new String[]{"charged=true", "charged=false"}) {
                    JsonObject v = new JsonObject();
                    v.addProperty("model", blockModelRef);
                    variants.add(stateKey, v);
                }
                bs.add("variants", variants);
                futures.add(DataProvider.saveStable(cache, bs, blockstates.json(res)));

                // Sculpted 3D node model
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
