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
import java.util.concurrent.CompletableFuture;

/**
 * MC 26.3 DataGen providers for Milestone 3:
 * - 15 SR2 resource item models & Client Items
 * - 3 harvestable Resource Node blockstates, models, Client Items, and drop-self loot tables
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

            // 3 resource node blocks (charged=true/false)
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

                JsonObject bm = new JsonObject();
                bm.addProperty("parent", "minecraft:block/cube_all");
                JsonObject tex = new JsonObject();
                tex.addProperty("all", blockModelRef);
                bm.add("textures", tex);
                futures.add(DataProvider.saveStable(cache, bm, blockModels.json(res)));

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
            return "McSlime M3 Resource & Node Assets";
        }
    }
}
