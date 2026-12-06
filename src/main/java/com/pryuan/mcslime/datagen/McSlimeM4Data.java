package com.pryuan.mcslime.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * MC 26.3 DataGen providers for Milestone 4:
 * - 6 Grey Labyrinth & SR2 Weather resource item models + Client Items
 * - 7-node Minecraft Advancements tree ({@code data/mcslime/advancement/*.json})
 */
public final class McSlimeM4Data {
    public static final String[] M4_RESOURCE_IDS = {
            "dream_bubble", "aqua_glass", "tin_petal", "black_indigonium",
            "lightning_mote", "storm_glass"
    };

    private McSlimeM4Data() {}

    public static final class ResourceAssetsProvider implements DataProvider {
        private final PackOutput output;

        public ResourceAssetsProvider(PackOutput output) {
            this.output = output;
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            PackOutput.PathProvider itemModels = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/item");
            PackOutput.PathProvider clientItems = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "items");

            List<CompletableFuture<?>> futures = new ArrayList<>();
            for (String id : M4_RESOURCE_IDS) {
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
            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        @Override
        public String getName() {
            return "McSlime M4 Resource Item Models";
        }
    }

    public static final class AdvancementProvider implements DataProvider {
        private final PackOutput output;

        public AdvancementProvider(PackOutput output) {
            this.output = output;
        }

        @Override
        public CompletableFuture<?> run(CachedOutput cache) {
            PackOutput.PathProvider advs = output.createPathProvider(PackOutput.Target.DATA_PACK, "advancement");
            List<CompletableFuture<?>> futures = new ArrayList<>();

            futures.add(saveAdv(cache, advs, "root", null, "mcslime:slimepedia", "task",
                    "minecraft:block/moss_block", List.of("mcslime:slimepedia")));
            futures.add(saveAdv(cache, advs, "first_vacpack", "mcslime:root", "mcslime:vacpack", "task",
                    null, List.of("mcslime:vacpack")));
            futures.add(saveAdv(cache, advs, "first_plort", "mcslime:first_vacpack", "mcslime:pink_plort", "task",
                    null, List.of("mcslime:pink_plort")));
            futures.add(saveAdv(cache, advs, "first_gadget", "mcslime:first_plort", "mcslime:hydro_turret", "task",
                    null, List.of("mcslime:slime_bait", "mcslime:hydro_turret", "mcslime:teleporter",
                            "mcslime:market_link", "mcslime:refinery_link")));
            futures.add(saveAdv(cache, advs, "teleporter_network", "mcslime:first_gadget", "mcslime:teleporter", "goal",
                    null, List.of("mcslime:teleporter")));
            futures.add(saveAdv(cache, advs, "labyrinth_explorer", "mcslime:first_gadget", "mcslime:dream_bubble", "challenge",
                    null, List.of("mcslime:dream_bubble", "mcslime:aqua_glass", "mcslime:tin_petal", "mcslime:black_indigonium")));
            futures.add(saveAdv(cache, advs, "storm_chaser", "mcslime:first_vacpack", "mcslime:lightning_mote", "goal",
                    null, List.of("mcslime:lightning_mote", "mcslime:storm_glass")));

            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }

        private static CompletableFuture<?> saveAdv(CachedOutput cache, PackOutput.PathProvider advs,
                                                    String id, String parent, String iconItem, String frame,
                                                    String background, List<String> anyItems) {
            JsonObject root = new JsonObject();
            if (parent != null) root.addProperty("parent", parent);

            JsonObject display = new JsonObject();
            JsonObject icon = new JsonObject();
            icon.addProperty("id", iconItem);
            display.add("icon", icon);

            JsonObject title = new JsonObject();
            title.addProperty("translate", "advancement.mcslime." + id + ".title");
            display.add("title", title);

            JsonObject desc = new JsonObject();
            desc.addProperty("translate", "advancement.mcslime." + id + ".desc");
            display.add("description", desc);

            display.addProperty("frame", frame);
            display.addProperty("show_toast", true);
            display.addProperty("announce_to_chat", !"root".equals(id));
            display.addProperty("hidden", false);
            if (background != null) display.addProperty("background", background);
            root.add("display", display);

            JsonObject criteria = new JsonObject();
            JsonArray reqGroup = new JsonArray();
            for (int i = 0; i < anyItems.size(); i++) {
                String critName = "has_item_" + i;
                reqGroup.add(critName);
                JsonObject crit = new JsonObject();
                crit.addProperty("trigger", "minecraft:inventory_changed");
                JsonObject cond = new JsonObject();
                JsonArray items = new JsonArray();
                JsonObject pred = new JsonObject();
                pred.addProperty("items", anyItems.get(i));
                items.add(pred);
                cond.add("items", items);
                crit.add("conditions", cond);
                criteria.add(critName, crit);
            }
            root.add("criteria", criteria);

            JsonArray requirements = new JsonArray();
            requirements.add(reqGroup);
            root.add("requirements", requirements);

            return DataProvider.saveStable(cache, root, advs.json(McSlimeMod.id(id)));
        }

        @Override
        public String getName() {
            return "McSlime M4 Advancements";
        }
    }
}
