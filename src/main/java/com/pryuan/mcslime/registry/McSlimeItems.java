package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.item.EmeraldPouchItem;
import com.pryuan.mcslime.item.FashionAccessoryItem;
import com.pryuan.mcslime.item.RanchZoningToolItem;
import com.pryuan.mcslime.item.SlimeToyItem;
import com.pryuan.mcslime.item.SlimepediaItem;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.slime.FashionAccessory;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class McSlimeItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(McSlimeMod.MODID);

    // Core Tools & Guides
    public static final DeferredItem<VacpackItem> VACPACK =
            ITEMS.registerItem("vacpack", VacpackItem::new);
    public static final DeferredItem<SlimepediaItem> SLIMEPEDIA =
            ITEMS.registerItem("slimepedia", SlimepediaItem::new);
    public static final DeferredItem<EmeraldPouchItem> EMERALD_POUCH =
            ITEMS.registerItem("emerald_pouch", EmeraldPouchItem::new);
    public static final DeferredItem<RanchZoningToolItem> RANCH_ZONING_TOOL =
            ITEMS.registerItem("ranch_zoning_tool", RanchZoningToolItem::new);

    // Plorts
    public static final DeferredItem<Item> PINK_PLORT = ITEMS.registerSimpleItem("pink_plort");
    public static final DeferredItem<Item> HONEY_PLORT = ITEMS.registerSimpleItem("honey_plort");
    public static final DeferredItem<Item> PUDDLE_PLORT = ITEMS.registerSimpleItem("puddle_plort");
    public static final DeferredItem<Item> TABBY_PLORT = ITEMS.registerSimpleItem("tabby_plort");
    public static final DeferredItem<Item> ROCK_PLORT = ITEMS.registerSimpleItem("rock_plort");
    public static final DeferredItem<Item> PHOSPHOR_PLORT = ITEMS.registerSimpleItem("phosphor_plort");
    public static final DeferredItem<Item> COTTON_PLORT = ITEMS.registerSimpleItem("cotton_plort");
    public static final DeferredItem<Item> ANGLER_PLORT = ITEMS.registerSimpleItem("angler_plort");
    public static final DeferredItem<Item> BATTY_PLORT = ITEMS.registerSimpleItem("batty_plort");
    public static final DeferredItem<Item> FLUTTER_PLORT = ITEMS.registerSimpleItem("flutter_plort");
    public static final DeferredItem<Item> RINGTAIL_PLORT = ITEMS.registerSimpleItem("ringtail_plort");
    public static final DeferredItem<Item> BOOM_PLORT = ITEMS.registerSimpleItem("boom_plort");
    public static final DeferredItem<Item> RAD_PLORT = ITEMS.registerSimpleItem("rad_plort");
    public static final DeferredItem<Item> CRYSTAL_PLORT = ITEMS.registerSimpleItem("crystal_plort");
    public static final DeferredItem<Item> HUNTER_PLORT = ITEMS.registerSimpleItem("hunter_plort");
    public static final DeferredItem<Item> FIRE_PLORT = ITEMS.registerSimpleItem("fire_plort");
    public static final DeferredItem<Item> QUANTUM_PLORT = ITEMS.registerSimpleItem("quantum_plort");
    public static final DeferredItem<Item> DERVISH_PLORT = ITEMS.registerSimpleItem("dervish_plort");
    public static final DeferredItem<Item> TANGLE_PLORT = ITEMS.registerSimpleItem("tangle_plort");
    public static final DeferredItem<Item> MOSAIC_PLORT = ITEMS.registerSimpleItem("mosaic_plort");
    public static final DeferredItem<Item> SABER_PLORT = ITEMS.registerSimpleItem("saber_plort");
    public static final DeferredItem<Item> YOLKY_PLORT = ITEMS.registerSimpleItem("yolky_plort");
    public static final DeferredItem<Item> TWIN_PLORT = ITEMS.registerSimpleItem("twin_plort");
    public static final DeferredItem<Item> SLOOMBER_PLORT = ITEMS.registerSimpleItem("sloomber_plort");

    // Strict SR2 Exclusive Foods (plantable veggies use BlockItem -> SlimeCropBlock!)
    public static final DeferredItem<Item> POGOFRUIT = ITEMS.registerSimpleItem("pogofruit",
            p -> p.food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.4F).build()));
    public static final DeferredItem<Item> MINT_MANGO = ITEMS.registerSimpleItem("mint_mango",
            p -> p.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build()));
    public static final DeferredItem<Item> CUBERRY = ITEMS.registerSimpleItem("cuberry",
            p -> p.food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F).build()));
    public static final DeferredItem<Item> PHASE_LEMON = ITEMS.registerSimpleItem("phase_lemon",
            p -> p.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> POLARICHERRY = ITEMS.registerSimpleItem("polaricherry",
            p -> p.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> POMEGRANITE = ITEMS.registerSimpleItem("pomegranite",
            p -> p.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> PRICKLE_PEAR = ITEMS.registerSimpleItem("prickle_pear",
            p -> p.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> MOONDEW_NECTAR = ITEMS.registerSimpleItem("moondew_nectar",
            p -> p.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.8F).build()));
    public static final DeferredItem<BlockItem> SLIME_CARROT = ITEMS.registerItem("slime_carrot",
            p -> new BlockItem(McSlimeBlocks.SLIME_CARROT_CROP.get(),
                    p.food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.5F).build())));
    public static final DeferredItem<BlockItem> WATER_LETTUCE = ITEMS.registerItem("water_lettuce",
            p -> new BlockItem(McSlimeBlocks.WATER_LETTUCE_CROP.get(),
                    p.food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> HEART_BEET = ITEMS.registerItem("heart_beet",
            p -> new BlockItem(McSlimeBlocks.HEART_BEET_CROP.get(),
                    p.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> OCA_OCA = ITEMS.registerItem("oca_oca",
            p -> new BlockItem(McSlimeBlocks.OCA_OCA_CROP.get(),
                    p.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> ODD_ONION = ITEMS.registerItem("odd_onion",
            p -> new BlockItem(McSlimeBlocks.ODD_ONION_CROP.get(),
                    p.food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> SILVER_PARSNIP = ITEMS.registerItem("silver_parsnip",
            p -> new BlockItem(McSlimeBlocks.SILVER_PARSNIP_CROP.get(),
                    p.food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build())));

    // Favorite Slime Toys
    public static final DeferredItem<SlimeToyItem> BEACH_BALL =
            ITEMS.registerItem("beach_ball", p -> new SlimeToyItem("beach_ball", p));
    public static final DeferredItem<SlimeToyItem> BUZZY_BEE =
            ITEMS.registerItem("buzzy_bee", p -> new SlimeToyItem("buzzy_bee", p));
    public static final DeferredItem<SlimeToyItem> RUBBER_DUCKY =
            ITEMS.registerItem("rubber_ducky", p -> new SlimeToyItem("rubber_ducky", p));

    // Pet Fashion Accessories
    public static final DeferredItem<FashionAccessoryItem> ACCESSORY_RIBBON_BOW =
            ITEMS.registerItem("accessory_ribbon_bow", p -> new FashionAccessoryItem(FashionAccessory.RIBBON_BOW, p));
    public static final DeferredItem<FashionAccessoryItem> ACCESSORY_SUNGLASSES =
            ITEMS.registerItem("accessory_sunglasses", p -> new FashionAccessoryItem(FashionAccessory.SUNGLASSES, p));
    public static final DeferredItem<FashionAccessoryItem> ACCESSORY_MINI_CROWN =
            ITEMS.registerItem("accessory_mini_crown", p -> new FashionAccessoryItem(FashionAccessory.MINI_CROWN, p));
    public static final DeferredItem<FashionAccessoryItem> ACCESSORY_FLOWER_CROWN =
            ITEMS.registerItem("accessory_flower_crown", p -> new FashionAccessoryItem(FashionAccessory.FLOWER_CROWN, p));
    public static final DeferredItem<FashionAccessoryItem> ACCESSORY_TOP_HAT =
            ITEMS.registerItem("accessory_top_hat", p -> new FashionAccessoryItem(FashionAccessory.TOP_HAT, p));
    public static final DeferredItem<FashionAccessoryItem> ACCESSORY_HYDRO_BUBBLE =
            ITEMS.registerItem("accessory_hydro_bubble", p -> new FashionAccessoryItem(FashionAccessory.HYDRO_BUBBLE, p));

    // Block Items
    public static final DeferredItem<BlockItem> REFINERY_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.REFINERY);
    public static final DeferredItem<BlockItem> REFINERY_CASING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.REFINERY_CASING);
    public static final DeferredItem<BlockItem> REFINERY_BASE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.REFINERY_BASE);
    public static final DeferredItem<BlockItem> PLORT_MARKET_BOARD_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PLORT_MARKET_BOARD);
    public static final DeferredItem<BlockItem> PLORT_PRICE_SIGN_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PLORT_PRICE_SIGN);
    public static final DeferredItem<BlockItem> PLORT_INTAKE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PLORT_INTAKE);
    public static final DeferredItem<BlockItem> SPRINKLER_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.SPRINKLER);
    public static final DeferredItem<BlockItem> NUTRIENT_SOIL_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.NUTRIENT_SOIL);
    public static final DeferredItem<BlockItem> GARDEN_RAIL_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.GARDEN_RAIL);
    public static final DeferredItem<BlockItem> GARDEN_DOME_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.GARDEN_DOME);
    public static final DeferredItem<BlockItem> AIR_NET_PROJECTOR_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.AIR_NET_PROJECTOR);
    public static final DeferredItem<BlockItem> PLORT_COLLECTOR_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PLORT_COLLECTOR);
    public static final DeferredItem<BlockItem> AUTO_FEEDER_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.AUTO_FEEDER);
    public static final DeferredItem<BlockItem> SLIME_MUSIC_BOX_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.SLIME_MUSIC_BOX);
    public static final DeferredItem<BlockItem> SOLAR_SHIELD_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.SOLAR_SHIELD);
    public static final DeferredItem<BlockItem> TREASURE_POD_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.TREASURE_POD);
    public static final DeferredItem<BlockItem> POGOFRUIT_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POGOFRUIT_SAPLING);
    public static final DeferredItem<BlockItem> MINT_MANGO_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.MINT_MANGO_SAPLING);
    public static final DeferredItem<BlockItem> CUBERRY_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.CUBERRY_SAPLING);
    public static final DeferredItem<BlockItem> PHASE_LEMON_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PHASE_LEMON_SAPLING);
    public static final DeferredItem<BlockItem> POLARICHERRY_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POLARICHERRY_SAPLING);
    public static final DeferredItem<BlockItem> POMEGRANITE_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POMEGRANITE_SAPLING);
    public static final DeferredItem<BlockItem> PRICKLE_PEAR_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PRICKLE_PEAR_SAPLING);
    public static final DeferredItem<BlockItem> POGOFRUIT_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POGOFRUIT_LOG);
    public static final DeferredItem<BlockItem> MINT_MANGO_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.MINT_MANGO_LOG);
    public static final DeferredItem<BlockItem> CUBERRY_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.CUBERRY_LOG);
    public static final DeferredItem<BlockItem> PHASE_LEMON_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PHASE_LEMON_LOG);
    public static final DeferredItem<BlockItem> POLARICHERRY_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POLARICHERRY_LOG);
    public static final DeferredItem<BlockItem> POMEGRANITE_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POMEGRANITE_LOG);
    public static final DeferredItem<BlockItem> PRICKLE_PEAR_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PRICKLE_PEAR_LOG);

    // Spawn Eggs (MC 26.3 uses Properties.spawnEgg(EntityType))
    public static final DeferredItem<SpawnEggItem> PINK_SLIME_SPAWN_EGG = ITEMS.registerItem("pink_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.PINK_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> HONEY_SLIME_SPAWN_EGG = ITEMS.registerItem("honey_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.HONEY_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> PUDDLE_SLIME_SPAWN_EGG = ITEMS.registerItem("puddle_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.PUDDLE_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> TABBY_SLIME_SPAWN_EGG = ITEMS.registerItem("tabby_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.TABBY_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> ROCK_SLIME_SPAWN_EGG = ITEMS.registerItem("rock_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.ROCK_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> PHOSPHOR_SLIME_SPAWN_EGG = ITEMS.registerItem("phosphor_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.PHOSPHOR_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> COTTON_SLIME_SPAWN_EGG = ITEMS.registerItem("cotton_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.COTTON_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> ANGLER_SLIME_SPAWN_EGG = ITEMS.registerItem("angler_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.ANGLER_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> BATTY_SLIME_SPAWN_EGG = ITEMS.registerItem("batty_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.BATTY_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> FLUTTER_SLIME_SPAWN_EGG = ITEMS.registerItem("flutter_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.FLUTTER_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> RINGTAIL_SLIME_SPAWN_EGG = ITEMS.registerItem("ringtail_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.RINGTAIL_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> BOOM_SLIME_SPAWN_EGG = ITEMS.registerItem("boom_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.BOOM_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> RAD_SLIME_SPAWN_EGG = ITEMS.registerItem("rad_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.RAD_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> CRYSTAL_SLIME_SPAWN_EGG = ITEMS.registerItem("crystal_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.CRYSTAL_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> HUNTER_SLIME_SPAWN_EGG = ITEMS.registerItem("hunter_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.HUNTER_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> FIRE_SLIME_SPAWN_EGG = ITEMS.registerItem("fire_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.FIRE_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> QUANTUM_SLIME_SPAWN_EGG = ITEMS.registerItem("quantum_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.QUANTUM_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> DERVISH_SLIME_SPAWN_EGG = ITEMS.registerItem("dervish_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.DERVISH_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> TANGLE_SLIME_SPAWN_EGG = ITEMS.registerItem("tangle_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.TANGLE_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> MOSAIC_SLIME_SPAWN_EGG = ITEMS.registerItem("mosaic_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.MOSAIC_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> SABER_SLIME_SPAWN_EGG = ITEMS.registerItem("saber_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.SABER_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> YOLKY_SLIME_SPAWN_EGG = ITEMS.registerItem("yolky_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.YOLKY_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> TWIN_SLIME_SPAWN_EGG = ITEMS.registerItem("twin_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.TWIN_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> SLOOMBER_SLIME_SPAWN_EGG = ITEMS.registerItem("sloomber_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.SLOOMBER_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> TARR_SLIME_SPAWN_EGG = ITEMS.registerItem("tarr_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.TARR_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> HEN_HEN_SPAWN_EGG = ITEMS.registerItem("hen_hen_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.HEN_HEN.get())));
    public static final DeferredItem<SpawnEggItem> ROOSTRO_SPAWN_EGG = ITEMS.registerItem("roostro_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.ROOSTRO.get())));
    public static final DeferredItem<SpawnEggItem> CHICKADOO_SPAWN_EGG = ITEMS.registerItem("chickadoo_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.CHICKADOO.get())));

    /** Spawn eggs for the other SR2 chicken breeds, keyed by variant id (item id = variant + "_spawn_egg"). */
    public static final java.util.Map<String, DeferredItem<SpawnEggItem>> CHICKEN_SPAWN_EGGS = new java.util.LinkedHashMap<>();

    static {
        McSlimeEntities.EXTRA_CHICKENS.forEach((v, holder) -> CHICKEN_SPAWN_EGGS.put(v,
                ITEMS.registerItem(v + "_spawn_egg", p -> new SpawnEggItem(p.spawnEgg(holder.get())))));
    }

    public static Item getPlortItem(SlimeSpecies species) {
        return switch (species) {
            case PINK -> PINK_PLORT.get();
            case HONEY -> HONEY_PLORT.get();
            case PUDDLE -> PUDDLE_PLORT.get();
            case TABBY -> TABBY_PLORT.get();
            case ROCK -> ROCK_PLORT.get();
            case PHOSPHOR -> PHOSPHOR_PLORT.get();
            case COTTON -> COTTON_PLORT.get();
            case ANGLER -> ANGLER_PLORT.get();
            case BATTY -> BATTY_PLORT.get();
            case FLUTTER -> FLUTTER_PLORT.get();
            case RINGTAIL -> RINGTAIL_PLORT.get();
            case BOOM -> BOOM_PLORT.get();
            case RAD -> RAD_PLORT.get();
            case CRYSTAL -> CRYSTAL_PLORT.get();
            case HUNTER -> HUNTER_PLORT.get();
            case FIRE -> FIRE_PLORT.get();
            case QUANTUM -> QUANTUM_PLORT.get();
            case DERVISH -> DERVISH_PLORT.get();
            case TANGLE -> TANGLE_PLORT.get();
            case MOSAIC -> MOSAIC_PLORT.get();
            case SABER -> SABER_PLORT.get();
            case YOLKY -> YOLKY_PLORT.get();
            case TWIN -> TWIN_PLORT.get();
            case SLOOMBER -> SLOOMBER_PLORT.get();
        };
    }

    public static Item getToyItem(String toyId) {
        return switch (toyId) {
            case "buzzy_bee" -> BUZZY_BEE.get();
            case "rubber_ducky" -> RUBBER_DUCKY.get();
            default -> BEACH_BALL.get();
        };
    }

    public static Item getAccessoryItem(FashionAccessory accessory) {
        return switch (accessory) {
            case RIBBON_BOW -> ACCESSORY_RIBBON_BOW.get();
            case SUNGLASSES -> ACCESSORY_SUNGLASSES.get();
            case MINI_CROWN -> ACCESSORY_MINI_CROWN.get();
            case FLOWER_CROWN -> ACCESSORY_FLOWER_CROWN.get();
            case TOP_HAT -> ACCESSORY_TOP_HAT.get();
            case HYDRO_BUBBLE -> ACCESSORY_HYDRO_BUBBLE.get();
            case NONE -> null;
        };
    }

    private McSlimeItems() {}
}
