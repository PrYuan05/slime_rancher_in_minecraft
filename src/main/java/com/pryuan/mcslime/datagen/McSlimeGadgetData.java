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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * MC 26.3 DataGen provider for Milestone 2 Science Gadgets:
 * - Drop-self block loot tables ({@link #bootstrapLoot})
 * - Blockstates, cube_all block models, item models, and MC 26.3 Client Items ({@link ModelAssetsProvider})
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

                // 2. models/block/<id>.json
                JsonObject bm = new JsonObject();
                bm.addProperty("parent", "minecraft:block/cube_all");
                JsonObject tex = new JsonObject();
                tex.addProperty("all", blockModelRef);
                bm.add("textures", tex);
                futures.add(DataProvider.saveStable(cache, bm, blockModels.json(res)));

                // 3. models/item/<id>.json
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
            return "McSlime M2 Gadget Models & Blockstates";
        }
    }
}
