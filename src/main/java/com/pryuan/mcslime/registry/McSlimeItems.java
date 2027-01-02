package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.item.EmeraldPouchItem;
import com.pryuan.mcslime.item.RanchZoningToolItem;
import com.pryuan.mcslime.item.SlimeToyItem;
import com.pryuan.mcslime.item.SlimepediaItem;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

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
    public static final DeferredItem<Item> PINK_PLORT = ITEMS.registerSimpleItem("pink_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> HONEY_PLORT = ITEMS.registerSimpleItem("honey_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> PUDDLE_PLORT = ITEMS.registerItem("puddle_plort", com.pryuan.mcslime.item.PuddlePlortItem::new, p -> p.stacksTo(32));
    public static final DeferredItem<Item> TABBY_PLORT = ITEMS.registerSimpleItem("tabby_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> ROCK_PLORT = ITEMS.registerSimpleItem("rock_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> PHOSPHOR_PLORT = ITEMS.registerItem("phosphor_plort", com.pryuan.mcslime.item.PhosphorPlortItem::new, p -> p.stacksTo(32));
    public static final DeferredItem<Item> COTTON_PLORT = ITEMS.registerSimpleItem("cotton_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> ANGLER_PLORT = ITEMS.registerSimpleItem("angler_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> BATTY_PLORT = ITEMS.registerSimpleItem("batty_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> FLUTTER_PLORT = ITEMS.registerSimpleItem("flutter_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> RINGTAIL_PLORT = ITEMS.registerSimpleItem("ringtail_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> BOOM_PLORT = ITEMS.registerSimpleItem("boom_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> RAD_PLORT = ITEMS.registerSimpleItem("rad_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> CRYSTAL_PLORT = ITEMS.registerSimpleItem("crystal_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> HUNTER_PLORT = ITEMS.registerSimpleItem("hunter_plort", p -> p.stacksTo(32));
    public static final DeferredItem<com.pryuan.mcslime.item.FirePlortItem> FIRE_PLORT =
            ITEMS.registerItem("fire_plort", com.pryuan.mcslime.item.FirePlortItem::new, p -> p.stacksTo(32));
    public static final DeferredItem<Item> QUANTUM_PLORT = ITEMS.registerSimpleItem("quantum_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> DERVISH_PLORT = ITEMS.registerSimpleItem("dervish_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> TANGLE_PLORT = ITEMS.registerSimpleItem("tangle_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> MOSAIC_PLORT = ITEMS.registerSimpleItem("mosaic_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> SABER_PLORT = ITEMS.registerSimpleItem("saber_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> YOLKY_PLORT = ITEMS.registerSimpleItem("yolky_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> TWIN_PLORT = ITEMS.registerSimpleItem("twin_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> SHADOW_PLORT = ITEMS.registerSimpleItem("shadow_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> HYPER_PLORT = ITEMS.registerSimpleItem("hyper_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> GOLD_PLORT = ITEMS.registerSimpleItem("gold_plort", p -> p.stacksTo(32));
    public static final DeferredItem<Item> SLOOMBER_PLORT = ITEMS.registerSimpleItem("sloomber_plort", p -> p.stacksTo(32));

    // Strict SR2 Exclusive Foods (plantable veggies use BlockItem -> SlimeCropBlock!)
    public static final DeferredItem<Item> POGOFRUIT = ITEMS.registerSimpleItem("pogofruit",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.4F).build()));
    public static final DeferredItem<Item> MINT_MANGO = ITEMS.registerSimpleItem("mint_mango",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build()));
    public static final DeferredItem<Item> CUBERRY = ITEMS.registerSimpleItem("cuberry",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F).build()));
    public static final DeferredItem<Item> PHASE_LEMON = ITEMS.registerSimpleItem("phase_lemon",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> POLARICHERRY = ITEMS.registerSimpleItem("polaricherry",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> POMEGRANITE = ITEMS.registerSimpleItem("pomegranite",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<Item> PRICKLE_PEAR = ITEMS.registerSimpleItem("prickle_pear",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build()));
    public static final DeferredItem<BlockItem> KOOKADOBA = ITEMS.registerItem("kookadoba",
            p -> new BlockItem(McSlimeBlocks.KOOKADOBA_LEAVES.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build())));
    public static final DeferredItem<Item> MOONDEW_NECTAR = ITEMS.registerSimpleItem("moondew_nectar",
            p -> p.stacksTo(32).food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.8F).build()));
    public static final DeferredItem<BlockItem> SLIME_CARROT = ITEMS.registerItem("slime_carrot",
            p -> new BlockItem(McSlimeBlocks.SLIME_CARROT_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.5F).build())));
    public static final DeferredItem<BlockItem> WATER_LETTUCE = ITEMS.registerItem("water_lettuce",
            p -> new BlockItem(McSlimeBlocks.WATER_LETTUCE_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> HEART_BEET = ITEMS.registerItem("heart_beet",
            p -> new BlockItem(McSlimeBlocks.HEART_BEET_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> OCA_OCA = ITEMS.registerItem("oca_oca",
            p -> new BlockItem(McSlimeBlocks.OCA_OCA_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> ODD_ONION = ITEMS.registerItem("odd_onion",
            p -> new BlockItem(McSlimeBlocks.ODD_ONION_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));
    public static final DeferredItem<BlockItem> SILVER_PARSNIP = ITEMS.registerItem("silver_parsnip",
            p -> new BlockItem(McSlimeBlocks.SILVER_PARSNIP_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build())));
    public static final DeferredItem<BlockItem> GILDED_GINGER = ITEMS.registerItem("gilded_ginger",
            p -> new BlockItem(McSlimeBlocks.GILDED_GINGER_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(8).saturationModifier(1.0F).build())));
    public static final DeferredItem<BlockItem> TURBO_TATER = ITEMS.registerItem("turbo_tater",
            p -> new BlockItem(McSlimeBlocks.TURBO_TATER_CROP.get(),
                    p.stacksTo(32).food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.7F).build())));

    // Favorite Slime Toys (all 25 species + Hyper Rocket Ship)
    private static final Map<String, DeferredItem<SlimeToyItem>> TOY_ITEMS = new LinkedHashMap<>();

    private static DeferredItem<SlimeToyItem> registerToy(String toyId) {
        DeferredItem<SlimeToyItem> item = ITEMS.registerItem(toyId, p -> new SlimeToyItem(toyId, p));
        TOY_ITEMS.put(toyId, item);
        return item;
    }

    public static final DeferredItem<SlimeToyItem> BEACH_BALL = registerToy("beach_ball");
    public static final DeferredItem<SlimeToyItem> YARN_BALL = registerToy("yarn_ball");
    public static final DeferredItem<SlimeToyItem> NIGHT_LIGHT = registerToy("night_light");
    public static final DeferredItem<SlimeToyItem> BUZZY_BEE = registerToy("buzzy_bee");
    public static final DeferredItem<SlimeToyItem> RUBBER_DUCKY = registerToy("rubber_ducky");
    public static final DeferredItem<SlimeToyItem> BOUNCY_BALL = registerToy("bouncy_ball");
    public static final DeferredItem<SlimeToyItem> GLOW_WORM = registerToy("glow_worm");
    public static final DeferredItem<SlimeToyItem> FULL_MOON = registerToy("full_moon");
    public static final DeferredItem<SlimeToyItem> PUFFERFISH = registerToy("pufferfish");
    public static final DeferredItem<SlimeToyItem> TRASH_CAN = registerToy("trash_can");
    public static final DeferredItem<SlimeToyItem> STEGO_BUDDY = registerToy("stego_buddy");
    public static final DeferredItem<SlimeToyItem> HAPPY_PLUSH_BREAD_LOAF = registerToy("happy_plush_bread_loaf");
    public static final DeferredItem<SlimeToyItem> STUFFED_CHICKEN = registerToy("stuffed_chicken");
    public static final DeferredItem<SlimeToyItem> SOL_MATE = registerToy("sol_mate");
    public static final DeferredItem<SlimeToyItem> GYRO_TOP = registerToy("gyro_top");
    public static final DeferredItem<SlimeToyItem> SPINNER_TOY = registerToy("spinner_toy");
    public static final DeferredItem<SlimeToyItem> STUFFED_SHEEP = registerToy("stuffed_sheep");
    public static final DeferredItem<SlimeToyItem> ROCKET_SHIP = registerToy("rocket_ship");
    public static final DeferredItem<SlimeToyItem> BIG_ROCK = registerToy("big_rock");
    public static final DeferredItem<SlimeToyItem> BOMB_BALL = registerToy("bomb_ball");
    public static final DeferredItem<SlimeToyItem> CRYSTAL_BALL = registerToy("crystal_ball");
    public static final DeferredItem<SlimeToyItem> CHARCOAL_BRICK = registerToy("charcoal_brick");
    public static final DeferredItem<SlimeToyItem> POWER_CELL = registerToy("power_cell");
    public static final DeferredItem<SlimeToyItem> PUZZLE_CUBE = registerToy("puzzle_cube");
    public static final DeferredItem<SlimeToyItem> DISCO_BALL = registerToy("disco_ball");
    /** SR2 v1.2: not a slime's favourite, it points the holder at the nearest unharvested resource ({@link com.pryuan.mcslime.toy.ResourceDetector}). */
    public static final DeferredItem<SlimeToyItem> RESOURCE_DETECTOR = registerToy("resource_detector");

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
    public static final DeferredItem<BlockItem> INCINERATOR_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.INCINERATOR);
    public static final DeferredItem<BlockItem> SILO_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.SILO);
    public static final DeferredItem<BlockItem> NOVICE_GORDO_SNARE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.NOVICE_GORDO_SNARE);
    public static final DeferredItem<BlockItem> ADVANCED_GORDO_SNARE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.ADVANCED_GORDO_SNARE);
    public static final DeferredItem<BlockItem> MASTER_GORDO_SNARE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.MASTER_GORDO_SNARE);
    /** SR2 Ash: what the Incinerator burns things into and the only thing Fire slimes eat. Placing it piles up Ash Layers (one item = one layer). */
    public static final DeferredItem<BlockItem> ASH = ITEMS.registerItem("ash", p -> new BlockItem(McSlimeBlocks.ASH_LAYER.get(), p.stacksTo(64)));
    public static final DeferredItem<BlockItem> PLORT_COLLECTOR_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PLORT_COLLECTOR);
    public static final DeferredItem<BlockItem> SCARECROW_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.SCARECROW);
    public static final DeferredItem<BlockItem> HARVESTER_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.HARVESTER);
    public static final DeferredItem<BlockItem> AUTO_FEEDER_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.AUTO_FEEDER);
    public static final DeferredItem<BlockItem> SLIME_MUSIC_BOX_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.SLIME_MUSIC_BOX);
    public static final DeferredItem<BlockItem> GIANT_EGG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.GIANT_EGG);
    public static final DeferredItem<BlockItem> TREASURE_POD_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.TREASURE_POD);
    public static final DeferredItem<BlockItem> SLIME_BAIT_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.SLIME_BAIT);
    public static final DeferredItem<BlockItem> HYDRO_TURRET_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.HYDRO_TURRET);
    public static final DeferredItem<BlockItem> TELEPORTER_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.TELEPORTER);
    public static final DeferredItem<BlockItem> MARKET_LINK_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.MARKET_LINK);
    public static final DeferredItem<BlockItem> REFINERY_LINK_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.REFINERY_LINK);

    // Grey Labyrinth & SR2 Weather High-Tier Resources (M4)
    public static final DeferredItem<Item> DREAM_BUBBLE = ITEMS.registerSimpleItem("dream_bubble", p -> p.stacksTo(64));
    public static final DeferredItem<Item> AQUA_GLASS = ITEMS.registerSimpleItem("aqua_glass", p -> p.stacksTo(64));
    public static final DeferredItem<Item> TIN_PETAL = ITEMS.registerSimpleItem("tin_petal", p -> p.stacksTo(64));
    public static final DeferredItem<Item> BLACK_INDIGONIUM = ITEMS.registerSimpleItem("black_indigonium", p -> p.stacksTo(64));
    public static final DeferredItem<Item> LIGHTNING_MOTE = ITEMS.registerSimpleItem("lightning_mote", p -> p.stacksTo(64));
    public static final DeferredItem<Item> STORM_GLASS = ITEMS.registerSimpleItem("storm_glass", p -> p.stacksTo(64));

    // Remaining 15 SR2 Harvestable Resources (M3 -> completes all 21 SR2 resources)
    public static final DeferredItem<Item> JELLYSTONE = ITEMS.registerSimpleItem("jellystone", p -> p.stacksTo(64));
    public static final DeferredItem<Item> DEEP_BRINE = ITEMS.registerSimpleItem("deep_brine", p -> p.stacksTo(64));
    public static final DeferredItem<Item> PRIMORDY_OIL = ITEMS.registerSimpleItem("primordy_oil", p -> p.stacksTo(64));
    public static final DeferredItem<Item> SILKY_SAND = ITEMS.registerSimpleItem("silky_sand", p -> p.stacksTo(64));
    public static final DeferredItem<Item> RADIANT_ORE = ITEMS.registerSimpleItem("radiant_ore", p -> p.stacksTo(64));
    public static final DeferredItem<Item> STRANGE_DIAMOND = ITEMS.registerSimpleItem("strange_diamond", p -> p.stacksTo(64));
    public static final DeferredItem<Item> SLIME_FOSSIL = ITEMS.registerSimpleItem("slime_fossil", p -> p.stacksTo(64));
    public static final DeferredItem<Item> LAVA_DUST = ITEMS.registerSimpleItem("lava_dust", p -> p.stacksTo(64));
    public static final DeferredItem<Item> MAGMA_COMB = ITEMS.registerSimpleItem("magma_comb", p -> p.stacksTo(64));
    public static final DeferredItem<Item> DRIFT_CRYSTAL = ITEMS.registerSimpleItem("drift_crystal", p -> p.stacksTo(64));
    public static final DeferredItem<Item> WILD_HONEY = ITEMS.registerSimpleItem("wild_honey", p -> p.stacksTo(64));
    public static final DeferredItem<Item> BUZZ_WAX = ITEMS.registerSimpleItem("buzz_wax", p -> p.stacksTo(64));
    public static final DeferredItem<Item> SUN_SAP = ITEMS.registerSimpleItem("sun_sap", p -> p.stacksTo(64));
    public static final DeferredItem<Item> ROYAL_JELLY = ITEMS.registerSimpleItem("royal_jelly", p -> p.stacksTo(64));
    public static final DeferredItem<Item> PERFECT_SNOWFLAKE = ITEMS.registerSimpleItem("perfect_snowflake", p -> p.stacksTo(64));

    // SR2 Resource Node Block Items (M3)
    public static final DeferredItem<BlockItem> RESOURCE_NODE_MINERAL_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.RESOURCE_NODE_MINERAL);
    public static final DeferredItem<BlockItem> RESOURCE_NODE_GEYSER_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.RESOURCE_NODE_GEYSER);
    public static final DeferredItem<BlockItem> RESOURCE_NODE_HIVE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.RESOURCE_NODE_HIVE);
    public static final DeferredItem<BlockItem> RESOURCE_NODE_SUN_SAP_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.RESOURCE_NODE_SUN_SAP);
    public static final DeferredItem<BlockItem> POGOFRUIT_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POGOFRUIT_SAPLING);
    public static final DeferredItem<BlockItem> MINT_MANGO_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.MINT_MANGO_SAPLING);
    public static final DeferredItem<BlockItem> CUBERRY_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.CUBERRY_SAPLING);
    public static final DeferredItem<BlockItem> PHASE_LEMON_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PHASE_LEMON_SAPLING);
    public static final DeferredItem<BlockItem> POLARICHERRY_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POLARICHERRY_SAPLING);
    public static final DeferredItem<BlockItem> POMEGRANITE_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POMEGRANITE_SAPLING);
    public static final DeferredItem<BlockItem> PRICKLE_PEAR_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PRICKLE_PEAR_SAPLING);
    public static final DeferredItem<BlockItem> KOOKADOBA_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.KOOKADOBA_SAPLING);
    public static final DeferredItem<BlockItem> POGOFRUIT_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POGOFRUIT_LOG);
    public static final DeferredItem<BlockItem> MINT_MANGO_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.MINT_MANGO_LOG);
    public static final DeferredItem<BlockItem> CUBERRY_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.CUBERRY_LOG);
    public static final DeferredItem<BlockItem> PHASE_LEMON_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PHASE_LEMON_LOG);
    public static final DeferredItem<BlockItem> POLARICHERRY_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POLARICHERRY_LOG);
    public static final DeferredItem<BlockItem> POMEGRANITE_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POMEGRANITE_LOG);
    public static final DeferredItem<BlockItem> PRICKLE_PEAR_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PRICKLE_PEAR_LOG);
    public static final DeferredItem<BlockItem> KOOKADOBA_LOG_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.KOOKADOBA_LOG);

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
    public static final DeferredItem<SpawnEggItem> SHADOW_SLIME_SPAWN_EGG = ITEMS.registerItem("shadow_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.SHADOW_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> HYPER_SLIME_SPAWN_EGG = ITEMS.registerItem("hyper_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.HYPER_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> GOLD_SLIME_SPAWN_EGG = ITEMS.registerItem("gold_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.GOLD_SLIME.get())));
    public static final DeferredItem<SpawnEggItem> LUCKY_SLIME_SPAWN_EGG = ITEMS.registerItem("lucky_slime_spawn_egg",
            p -> new SpawnEggItem(p.spawnEgg(McSlimeEntities.LUCKY_SLIME.get())));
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

    // SR2 Rainbow Island Custom Terrain Block Items
    public static final DeferredItem<BlockItem> STARLIGHT_PINK_GRASS_ITEM = ITEMS.registerSimpleBlockItem("starlight_pink_grass", McSlimeBlocks.STARLIGHT_PINK_GRASS);
    public static final DeferredItem<BlockItem> STARLIGHT_BLUE_GRASS_ITEM = ITEMS.registerSimpleBlockItem("starlight_blue_grass", McSlimeBlocks.STARLIGHT_BLUE_GRASS);
    public static final DeferredItem<BlockItem> STARLIGHT_PINK_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("starlight_pink_leaves", McSlimeBlocks.STARLIGHT_PINK_LEAVES);
    public static final DeferredItem<BlockItem> STARLIGHT_BLUE_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("starlight_blue_leaves", McSlimeBlocks.STARLIGHT_BLUE_LEAVES);
    public static final DeferredItem<BlockItem> EMBER_GRASS_ITEM = ITEMS.registerSimpleBlockItem("ember_grass", McSlimeBlocks.EMBER_GRASS);
    public static final DeferredItem<BlockItem> EMBER_TEAL_GRASS_ITEM = ITEMS.registerSimpleBlockItem("ember_teal_grass", McSlimeBlocks.EMBER_TEAL_GRASS);
    public static final DeferredItem<BlockItem> EMBER_CYPRESS_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("ember_cypress_leaves", McSlimeBlocks.EMBER_CYPRESS_LEAVES);
    public static final DeferredItem<BlockItem> FROZEN_STONE_ITEM = ITEMS.registerSimpleBlockItem("frozen_stone", McSlimeBlocks.FROZEN_STONE);
    public static final DeferredItem<BlockItem> ICY_GLACIER_STONE_ITEM = ITEMS.registerSimpleBlockItem("icy_glacier_stone", McSlimeBlocks.ICY_GLACIER_STONE);
    public static final DeferredItem<BlockItem> FROZEN_STONE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem("frozen_stone_bricks", McSlimeBlocks.FROZEN_STONE_BRICKS);
    public static final DeferredItem<BlockItem> RAINBOW_GRASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("rainbow_grass_block", McSlimeBlocks.RAINBOW_GRASS_BLOCK);
    public static final DeferredItem<BlockItem> RAINBOW_SHORT_GRASS_ITEM = ITEMS.registerSimpleBlockItem("rainbow_short_grass", McSlimeBlocks.RAINBOW_SHORT_GRASS);
    public static final DeferredItem<BlockItem> RAINBOW_TALL_GRASS_ITEM = ITEMS.registerSimpleBlockItem("rainbow_tall_grass", McSlimeBlocks.RAINBOW_TALL_GRASS);
    // M2 Story Exploration & Signature Flora Block Items
    public static final DeferredItem<BlockItem> STORY_PORTAL_ITEM = ITEMS.registerSimpleBlockItem("story_portal", McSlimeBlocks.STORY_PORTAL);
    public static final DeferredItem<BlockItem> PLORT_STATUE_ITEM = ITEMS.registerSimpleBlockItem("plort_statue", McSlimeBlocks.PLORT_STATUE);
    public static final DeferredItem<BlockItem> PLORT_DOOR_ITEM = ITEMS.registerSimpleBlockItem("plort_door", McSlimeBlocks.PLORT_DOOR);
    public static final DeferredItem<BlockItem> GEYSER_ITEM = ITEMS.registerSimpleBlockItem("geyser", McSlimeBlocks.GEYSER);
    public static final DeferredItem<BlockItem> AURORA_BRIDGE_ITEM = ITEMS.registerSimpleBlockItem("aurora_bridge", McSlimeBlocks.AURORA_BRIDGE);
    // --- route A terrain (terrain session)
    public static final DeferredItem<BlockItem> SR2_SOIL_ITEM = ITEMS.registerSimpleBlockItem("sr2_soil", McSlimeBlocks.SR2_SOIL);
    public static final DeferredItem<BlockItem> SR2_SOFT_ROCK_LIGHT_ITEM = ITEMS.registerSimpleBlockItem("sr2_soft_rock_light", McSlimeBlocks.SR2_SOFT_ROCK_LIGHT);
    public static final DeferredItem<BlockItem> SR2_SOFT_ROCK_ITEM = ITEMS.registerSimpleBlockItem("sr2_soft_rock", McSlimeBlocks.SR2_SOFT_ROCK);
    public static final DeferredItem<BlockItem> SR2_SOFT_ROCK_DARK_ITEM = ITEMS.registerSimpleBlockItem("sr2_soft_rock_dark", McSlimeBlocks.SR2_SOFT_ROCK_DARK);
    public static final DeferredItem<BlockItem> SR2_SOFT_ROCK_EMBER_ITEM = ITEMS.registerSimpleBlockItem("sr2_soft_rock_ember", McSlimeBlocks.SR2_SOFT_ROCK_EMBER);
    public static final DeferredItem<BlockItem> SR2_SOFT_ROCK_EMBER_LIGHT_ITEM = ITEMS.registerSimpleBlockItem("sr2_soft_rock_ember_light", McSlimeBlocks.SR2_SOFT_ROCK_EMBER_LIGHT);
    public static final DeferredItem<BlockItem> SR2_SOFT_ROCK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("sr2_soft_rock_stairs", McSlimeBlocks.SR2_SOFT_ROCK_STAIRS);
    public static final DeferredItem<BlockItem> SR2_SOFT_ROCK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("sr2_soft_rock_slab", McSlimeBlocks.SR2_SOFT_ROCK_SLAB);
    public static final DeferredItem<BlockItem> SR2_SANDSTONE_ITEM = ITEMS.registerSimpleBlockItem("sr2_sandstone", McSlimeBlocks.SR2_SANDSTONE);
    public static final DeferredItem<BlockItem> SR2_SAND_ITEM = ITEMS.registerSimpleBlockItem("sr2_sand", McSlimeBlocks.SR2_SAND);
    public static final DeferredItem<BlockItem> GORDO_GEYSER_ITEM = ITEMS.registerSimpleBlockItem("gordo_geyser", McSlimeBlocks.GORDO_GEYSER);
    public static final DeferredItem<BlockItem> GUIDE_BEACON_ITEM = ITEMS.registerSimpleBlockItem("guide_beacon", McSlimeBlocks.GUIDE_BEACON);
    public static final DeferredItem<BlockItem> EMBER_CLAY_ORANGE_ITEM = ITEMS.registerSimpleBlockItem("ember_clay_orange", McSlimeBlocks.EMBER_CLAY_ORANGE);
    public static final DeferredItem<BlockItem> EMBER_CLAY_RED_ITEM = ITEMS.registerSimpleBlockItem("ember_clay_red", McSlimeBlocks.EMBER_CLAY_RED);
    public static final DeferredItem<BlockItem> EMBER_CLAY_YELLOW_ITEM = ITEMS.registerSimpleBlockItem("ember_clay_yellow", McSlimeBlocks.EMBER_CLAY_YELLOW);
    public static final DeferredItem<BlockItem> EMBER_BOULDER_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ember_boulder_rock", McSlimeBlocks.EMBER_BOULDER_ROCK);
    public static final DeferredItem<BlockItem> EMBER_BOULDER_ROCK_DARK_ITEM = ITEMS.registerSimpleBlockItem("ember_boulder_rock_dark", McSlimeBlocks.EMBER_BOULDER_ROCK_DARK);
    public static final DeferredItem<BlockItem> EMBER_ASH_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ember_ash_rock", McSlimeBlocks.EMBER_ASH_ROCK);
    public static final DeferredItem<BlockItem> EMBER_RED_SHRUB_ITEM = ITEMS.registerSimpleBlockItem("ember_red_shrub", McSlimeBlocks.EMBER_RED_SHRUB);
    public static final DeferredItem<BlockItem> EMBER_TEAL_TUFT_ITEM = ITEMS.registerSimpleBlockItem("ember_teal_tuft", McSlimeBlocks.EMBER_TEAL_TUFT);
    public static final DeferredItem<BlockItem> MOONDEW_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("moondew_flower", McSlimeBlocks.MOONDEW_FLOWER);
    public static final DeferredItem<BlockItem> RUBY_GRASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("ruby_grass_block", McSlimeBlocks.RUBY_GRASS_BLOCK);
    public static final DeferredItem<BlockItem> SR2_SNOW_ITEM = ITEMS.registerSimpleBlockItem("sr2_snow", McSlimeBlocks.SR2_SNOW);
    public static final DeferredItem<BlockItem> SR2_GLACIER_ICE_ITEM = ITEMS.registerSimpleBlockItem("sr2_glacier_ice", McSlimeBlocks.SR2_GLACIER_ICE);
    public static final DeferredItem<BlockItem> SEA_FOG_LAMP_ITEM = ITEMS.registerSimpleBlockItem("sea_fog_lamp", McSlimeBlocks.SEA_FOG_LAMP);
    public static final DeferredItem<BlockItem> HOME_PORTAL_ITEM = ITEMS.registerSimpleBlockItem("home_portal", McSlimeBlocks.HOME_PORTAL);
    public static final DeferredItem<com.pryuan.mcslime.item.JetpackBoosterItem> JETPACK_BOOSTER =
            ITEMS.registerItem("jetpack_booster", com.pryuan.mcslime.item.JetpackBoosterItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<BlockItem> MAP_DATA_NODE_ITEM = ITEMS.registerSimpleBlockItem("map_data_node", McSlimeBlocks.MAP_DATA_NODE);
    public static final DeferredItem<BlockItem> PORTAL_SWITCH_ITEM = ITEMS.registerSimpleBlockItem("portal_switch", McSlimeBlocks.PORTAL_SWITCH);
    public static final DeferredItem<BlockItem> REDWOOD_LOG_ITEM = ITEMS.registerSimpleBlockItem("redwood_log", McSlimeBlocks.REDWOOD_LOG);
    public static final DeferredItem<BlockItem> REDWOOD_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("redwood_leaves", McSlimeBlocks.REDWOOD_LEAVES);
    public static final DeferredItem<BlockItem> AURORA_PINE_LOG_ITEM = ITEMS.registerSimpleBlockItem("aurora_pine_log", McSlimeBlocks.AURORA_PINE_LOG);
    public static final DeferredItem<BlockItem> AURORA_PINE_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("aurora_pine_leaves", McSlimeBlocks.AURORA_PINE_LEAVES);
    public static final DeferredItem<BlockItem> AURORA_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("aurora_flower", McSlimeBlocks.AURORA_FLOWER);
    public static final DeferredItem<BlockItem> STARLIGHT_GLOW_SHROOM_BLUE_ITEM = ITEMS.registerSimpleBlockItem("starlight_glow_shroom_blue", McSlimeBlocks.STARLIGHT_GLOW_SHROOM_BLUE);
    public static final DeferredItem<BlockItem> STARLIGHT_GLOW_SHROOM_PINK_ITEM = ITEMS.registerSimpleBlockItem("starlight_glow_shroom_pink", McSlimeBlocks.STARLIGHT_GLOW_SHROOM_PINK);
    public static final DeferredItem<BlockItem> STAR_BLOOM_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("star_bloom_flower", McSlimeBlocks.STAR_BLOOM_FLOWER);
    public static final DeferredItem<BlockItem> EMBER_SPIKE_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("ember_spike_flower", McSlimeBlocks.EMBER_SPIKE_FLOWER);
    // placed on water like the vanilla lily pad
    public static final DeferredItem<BlockItem> GIANT_LILYPAD_ITEM = ITEMS.registerItem("giant_lilypad",
            p -> new net.minecraft.world.item.PlaceOnWaterBlockItem(McSlimeBlocks.GIANT_LILYPAD.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_DARK_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dark_brick", McSlimeBlocks.LABYRINTH_DARK_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_STONE_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_stone_brick", McSlimeBlocks.LABYRINTH_STONE_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_PALE_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pale_brick", McSlimeBlocks.LABYRINTH_PALE_BRICK);
    public static final DeferredItem<BlockItem> GILDED_LABYRINTH_BRICK_ITEM = ITEMS.registerSimpleBlockItem("gilded_labyrinth_brick", McSlimeBlocks.GILDED_LABYRINTH_BRICK);
    public static final DeferredItem<BlockItem> SHADOW_POT_ITEM = ITEMS.registerSimpleBlockItem("shadow_pot", McSlimeBlocks.SHADOW_POT);
    public static final DeferredItem<BlockItem> LABYRINTH_VOID_CRACK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_void_crack", McSlimeBlocks.LABYRINTH_VOID_CRACK);
    public static final DeferredItem<BlockItem> LABYRINTH_SHELF_FUNGUS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_shelf_fungus", McSlimeBlocks.LABYRINTH_SHELF_FUNGUS);

    // M4 Prisma Items, Nullifier & Endgame Blocks
    public static final DeferredItem<Item> UNSTABLE_PRISMA_MATTER = ITEMS.registerSimpleItem("unstable_prisma_matter");
    public static final DeferredItem<Item> PRISMA_PLORT = ITEMS.registerSimpleItem("prisma_plort");
    public static final DeferredItem<Item> NULLIFIER_MATRIX = ITEMS.registerSimpleItem("nullifier_matrix");
    /** Put down beside an unstable wall it opens it; the same id as the right-click item it was, so stacks already held become it. */
    public static final DeferredItem<BlockItem> NULLIFIER = ITEMS.registerSimpleBlockItem("nullifier", McSlimeBlocks.NULLIFIER);
    // 光影 session: the placeable SR2 gadget (same id as #171's right-click item, so stacks already held become it)
    public static final DeferredItem<BlockItem> GREY_LABYRINTH_PORTAL =
            ITEMS.registerSimpleBlockItem("grey_labyrinth_portal", McSlimeBlocks.GREY_LABYRINTH_PORTAL);
    /** SR2: the Grey Labyrinth Portal's blueprint, behind a Shadow Plort Door in the labyrinth. */
    public static final DeferredItem<com.pryuan.mcslime.item.BlueprintItem> GREY_LABYRINTH_PORTAL_BLUEPRINT =
            ITEMS.registerItem("grey_labyrinth_portal_blueprint", p -> new com.pryuan.mcslime.item.BlueprintItem(p,
                    com.pryuan.mcslime.economy.RefineryBlueprints.GREY_LABYRINTH_PORTAL));
    /** SR2's upgrade parts from the labyrinth's Shadow plort collectors, as blueprints for one upgrade tier each. */
    public static final DeferredItem<com.pryuan.mcslime.item.BlueprintItem> TANK_BOOSTER_2_BLUEPRINT =
            ITEMS.registerItem("tank_booster_2_blueprint", p -> new com.pryuan.mcslime.item.BlueprintItem(p,
                    com.pryuan.mcslime.economy.RefineryBlueprints.TANK_BOOSTER_2));
    public static final DeferredItem<com.pryuan.mcslime.item.BlueprintItem> TANK_BOOSTER_3_BLUEPRINT =
            ITEMS.registerItem("tank_booster_3_blueprint", p -> new com.pryuan.mcslime.item.BlueprintItem(p,
                    com.pryuan.mcslime.economy.RefineryBlueprints.TANK_BOOSTER_3));
    public static final DeferredItem<com.pryuan.mcslime.item.BlueprintItem> HEART_MODULE_4_BLUEPRINT =
            ITEMS.registerItem("heart_module_4_blueprint", p -> new com.pryuan.mcslime.item.BlueprintItem(p,
                    com.pryuan.mcslime.economy.RefineryBlueprints.HEART_MODULE_4));
    public static final DeferredItem<com.pryuan.mcslime.item.BlueprintItem> REGENERATOR_1_BLUEPRINT =
            ITEMS.registerItem("regenerator_1_blueprint", p -> new com.pryuan.mcslime.item.BlueprintItem(p,
                    com.pryuan.mcslime.economy.RefineryBlueprints.REGENERATOR_1));

    public static final DeferredItem<BlockItem> LIGHT_SOURCE_ITEM = ITEMS.registerSimpleBlockItem("light_source", McSlimeBlocks.LIGHT_SOURCE);
    public static final DeferredItem<BlockItem> RADIANT_PROJECTOR_ITEM = ITEMS.registerSimpleBlockItem("radiant_projector", McSlimeBlocks.RADIANT_PROJECTOR);
    public static final DeferredItem<BlockItem> LIGHT_ORB_ITEM = ITEMS.registerSimpleBlockItem("light_orb", McSlimeBlocks.LIGHT_ORB);
    public static final DeferredItem<BlockItem> STABILIZING_GATE_ITEM = ITEMS.registerSimpleBlockItem("stabilizing_gate", McSlimeBlocks.STABILIZING_GATE);
    public static final DeferredItem<BlockItem> LABYRINTH_STABILIZING_GATE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_stabilizing_gate", McSlimeBlocks.LABYRINTH_STABILIZING_GATE);
    public static final DeferredItem<BlockItem> LABYRINTH_STABILIZING_GATE_SMALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_stabilizing_gate_small", McSlimeBlocks.LABYRINTH_STABILIZING_GATE_SMALL);
    public static final DeferredItem<BlockItem> UNSTABLE_PORTAL_ITEM = ITEMS.registerSimpleBlockItem("unstable_portal", McSlimeBlocks.UNSTABLE_PORTAL);
    public static final DeferredItem<BlockItem> UNSTABLE_WALL_ITEM = ITEMS.registerSimpleBlockItem("unstable_wall", McSlimeBlocks.UNSTABLE_WALL);
    public static final DeferredItem<BlockItem> HARMONIZER_GOLD_ITEM = ITEMS.registerSimpleBlockItem("harmonizer_gold", McSlimeBlocks.HARMONIZER_GOLD);
    public static final DeferredItem<BlockItem> HARMONIZER_BLUE_ITEM = ITEMS.registerSimpleBlockItem("harmonizer_blue", McSlimeBlocks.HARMONIZER_BLUE);
    public static final DeferredItem<BlockItem> HARMONIZER_RED_ITEM = ITEMS.registerSimpleBlockItem("harmonizer_red", McSlimeBlocks.HARMONIZER_RED);
    public static final DeferredItem<BlockItem> HARMONIZER_VIOLET_ITEM = ITEMS.registerSimpleBlockItem("harmonizer_violet", McSlimeBlocks.HARMONIZER_VIOLET);
    public static final DeferredItem<BlockItem> HARMONIZER_EMERALD_ITEM = ITEMS.registerSimpleBlockItem("harmonizer_emerald", McSlimeBlocks.HARMONIZER_EMERALD);
    public static final DeferredItem<BlockItem> ENERGY_CONDUIT_ITEM = ITEMS.registerSimpleBlockItem("energy_conduit", McSlimeBlocks.ENERGY_CONDUIT);
    public static final DeferredItem<BlockItem> TARR_GROWTH_ITEM = ITEMS.registerSimpleBlockItem("tarr_growth", McSlimeBlocks.TARR_GROWTH);
    public static final DeferredItem<BlockItem> PRISMA_CORE_CONSOLE_ITEM = ITEMS.registerSimpleBlockItem("prisma_core_console", McSlimeBlocks.PRISMA_CORE_CONSOLE);
    public static final DeferredItem<BlockItem> PRISMA_CORE_TROPHY_ITEM = ITEMS.registerSimpleBlockItem("prisma_core_trophy", McSlimeBlocks.PRISMA_CORE_TROPHY);
    public static final DeferredItem<BlockItem> SHADOW_SUNDIAL_DOOR_ITEM = ITEMS.registerSimpleBlockItem("shadow_sundial_door", McSlimeBlocks.SHADOW_SUNDIAL_DOOR);
    public static final DeferredItem<BlockItem> LABYRINTH_STONE_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_stone_brick_stairs", McSlimeBlocks.LABYRINTH_STONE_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_STONE_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_stone_brick_slab", McSlimeBlocks.LABYRINTH_STONE_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_PALE_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pale_brick_stairs", McSlimeBlocks.LABYRINTH_PALE_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_PALE_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pale_brick_slab", McSlimeBlocks.LABYRINTH_PALE_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_BRONZE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_bronze", McSlimeBlocks.LABYRINTH_BRONZE);
    public static final DeferredItem<BlockItem> LABYRINTH_STEEL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_steel", McSlimeBlocks.LABYRINTH_STEEL);
    public static final DeferredItem<BlockItem> LABYRINTH_CLOUD_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cloud", McSlimeBlocks.LABYRINTH_CLOUD);
    public static final DeferredItem<BlockItem> LABYRINTH_CLOUD_WHITE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cloud_white", McSlimeBlocks.LABYRINTH_CLOUD_WHITE);
    public static final DeferredItem<BlockItem> LABYRINTH_CLOUD_MIST_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cloud_mist", McSlimeBlocks.LABYRINTH_CLOUD_MIST);
    public static final DeferredItem<BlockItem> LABYRINTH_CLOUD_SHADE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cloud_shade", McSlimeBlocks.LABYRINTH_CLOUD_SHADE);
    public static final DeferredItem<BlockItem> LABYRINTH_WINDMILL_HUB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_windmill_hub", McSlimeBlocks.LABYRINTH_WINDMILL_HUB);
    public static final DeferredItem<BlockItem> LABYRINTH_DARK_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dark_brick_stairs", McSlimeBlocks.LABYRINTH_DARK_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_DARK_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dark_brick_slab", McSlimeBlocks.LABYRINTH_DARK_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_DARK_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dark_brick_wall", McSlimeBlocks.LABYRINTH_DARK_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_STONE_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_stone_brick_wall", McSlimeBlocks.LABYRINTH_STONE_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_PALE_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pale_brick_wall", McSlimeBlocks.LABYRINTH_PALE_BRICK_WALL);
    // Grey Labyrinth L3 new blocks (labyrinth spec 4.7)
    public static final DeferredItem<BlockItem> LABYRINTH_WINE_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_wine_brick", McSlimeBlocks.LABYRINTH_WINE_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_WINE_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_wine_brick_stairs", McSlimeBlocks.LABYRINTH_WINE_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_WINE_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_wine_brick_slab", McSlimeBlocks.LABYRINTH_WINE_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_WINE_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_wine_brick_wall", McSlimeBlocks.LABYRINTH_WINE_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_INDIGO_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_indigo_brick", McSlimeBlocks.LABYRINTH_INDIGO_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_INDIGO_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_indigo_brick_stairs", McSlimeBlocks.LABYRINTH_INDIGO_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_INDIGO_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_indigo_brick_slab", McSlimeBlocks.LABYRINTH_INDIGO_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_INDIGO_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_indigo_brick_wall", McSlimeBlocks.LABYRINTH_INDIGO_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_CREAM_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cream_brick", McSlimeBlocks.LABYRINTH_CREAM_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_CREAM_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cream_brick_stairs", McSlimeBlocks.LABYRINTH_CREAM_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_CREAM_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cream_brick_slab", McSlimeBlocks.LABYRINTH_CREAM_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_CREAM_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cream_brick_wall", McSlimeBlocks.LABYRINTH_CREAM_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_DUSK_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dusk_brick", McSlimeBlocks.LABYRINTH_DUSK_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_DUSK_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dusk_brick_stairs", McSlimeBlocks.LABYRINTH_DUSK_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_DUSK_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dusk_brick_slab", McSlimeBlocks.LABYRINTH_DUSK_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_DUSK_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dusk_brick_wall", McSlimeBlocks.LABYRINTH_DUSK_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_ROSE_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_rose_brick", McSlimeBlocks.LABYRINTH_ROSE_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_ROSE_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_rose_brick_stairs", McSlimeBlocks.LABYRINTH_ROSE_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_ROSE_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_rose_brick_slab", McSlimeBlocks.LABYRINTH_ROSE_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_ROSE_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_rose_brick_wall", McSlimeBlocks.LABYRINTH_ROSE_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_BLUSH_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_blush_brick", McSlimeBlocks.LABYRINTH_BLUSH_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_BLUSH_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_blush_brick_stairs", McSlimeBlocks.LABYRINTH_BLUSH_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_BLUSH_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_blush_brick_slab", McSlimeBlocks.LABYRINTH_BLUSH_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_BLUSH_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_blush_brick_wall", McSlimeBlocks.LABYRINTH_BLUSH_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ASHLAR_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_ashlar", McSlimeBlocks.LABYRINTH_SKY_ASHLAR);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ASHLAR_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_ashlar_stairs", McSlimeBlocks.LABYRINTH_SKY_ASHLAR_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ASHLAR_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_ashlar_slab", McSlimeBlocks.LABYRINTH_SKY_ASHLAR_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ASHLAR_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_ashlar_wall", McSlimeBlocks.LABYRINTH_SKY_ASHLAR_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COURSING_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_coursing", McSlimeBlocks.LABYRINTH_SKY_COURSING);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COURSING_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_coursing_stairs", McSlimeBlocks.LABYRINTH_SKY_COURSING_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COURSING_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_coursing_slab", McSlimeBlocks.LABYRINTH_SKY_COURSING_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COURSING_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_coursing_wall", McSlimeBlocks.LABYRINTH_SKY_COURSING_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_PRISM_CURTAIN_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_prism_curtain", McSlimeBlocks.LABYRINTH_PRISM_CURTAIN);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_SMOOTH_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_smooth", McSlimeBlocks.LABYRINTH_SKY_SMOOTH);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_SMOOTH_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_smooth_stairs", McSlimeBlocks.LABYRINTH_SKY_SMOOTH_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_SMOOTH_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_smooth_slab", McSlimeBlocks.LABYRINTH_SKY_SMOOTH_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_SMOOTH_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_smooth_wall", McSlimeBlocks.LABYRINTH_SKY_SMOOTH_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_CORNICE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_cornice", McSlimeBlocks.LABYRINTH_SKY_CORNICE);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_PILASTER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_pilaster", McSlimeBlocks.LABYRINTH_SKY_PILASTER);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_VOUSSOIR_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_voussoir", McSlimeBlocks.LABYRINTH_SKY_VOUSSOIR);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_KEYSTONE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_keystone", McSlimeBlocks.LABYRINTH_SKY_KEYSTONE);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ARCH_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_arch", McSlimeBlocks.LABYRINTH_SKY_ARCH);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COPPER_BAND_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_copper_band", McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND);
    public static final DeferredItem<BlockItem> LABYRINTH_LILAC_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lilac_brick", McSlimeBlocks.LABYRINTH_LILAC_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_LILAC_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lilac_brick_stairs", McSlimeBlocks.LABYRINTH_LILAC_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_LILAC_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lilac_brick_slab", McSlimeBlocks.LABYRINTH_LILAC_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_LILAC_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lilac_brick_wall", McSlimeBlocks.LABYRINTH_LILAC_BRICK_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_EMBER_BRICK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ember_brick", McSlimeBlocks.LABYRINTH_EMBER_BRICK);
    public static final DeferredItem<BlockItem> LABYRINTH_EMBER_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ember_brick_stairs", McSlimeBlocks.LABYRINTH_EMBER_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_EMBER_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ember_brick_slab", McSlimeBlocks.LABYRINTH_EMBER_BRICK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_EMBER_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ember_brick_wall", McSlimeBlocks.LABYRINTH_EMBER_BRICK_WALL);
    public static final DeferredItem<BlockItem> DREAM_GRASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("dream_grass_block", McSlimeBlocks.DREAM_GRASS_BLOCK);
    public static final DeferredItem<BlockItem> DREAM_TUFT_ITEM = ITEMS.registerSimpleBlockItem("dream_tuft", McSlimeBlocks.DREAM_TUFT);
    public static final DeferredItem<BlockItem> DREAM_CANOPY_ITEM = ITEMS.registerSimpleBlockItem("dream_canopy", McSlimeBlocks.DREAM_CANOPY);
    public static final DeferredItem<BlockItem> DREAM_WISTERIA_ITEM = ITEMS.registerSimpleBlockItem("dream_wisteria", McSlimeBlocks.DREAM_WISTERIA);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe", McSlimeBlocks.LABYRINTH_PIPE);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_RING_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_ring", McSlimeBlocks.LABYRINTH_PIPE_RING);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_BEND_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_bend", McSlimeBlocks.LABYRINTH_PIPE_BEND);
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_brass_block", McSlimeBlocks.LABYRINTH_BRASS_BLOCK);
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_brass_stairs", McSlimeBlocks.LABYRINTH_BRASS_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_brass_slab", McSlimeBlocks.LABYRINTH_BRASS_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_WALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_brass_wall", McSlimeBlocks.LABYRINTH_BRASS_WALL);
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_BAND_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_brass_band", McSlimeBlocks.LABYRINTH_BRASS_BAND);
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D2_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d2",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D2.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D3_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d3",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D3.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D4_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d4",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D4.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D5_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d5",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D5.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D6_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d6",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D6.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D7_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d7",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D7.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D8_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d8",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D8.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D9_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d9",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D9.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D11_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d11",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D11.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D13_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d13",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D13.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D15_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d15",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D15.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D17_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d17",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D17.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_RING_D7W14_ITEM = ITEMS.registerItem("labyrinth_brass_ring_d7w14",
            p -> new com.pryuan.mcslime.item.LabyrinthBrassRingItem(McSlimeBlocks.LABYRINTH_BRASS_RING_D7W14.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<BlockItem> LABYRINTH_BRASS_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_brass_corner", McSlimeBlocks.LABYRINTH_BRASS_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_SYMBOL_PLATE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_symbol_plate", McSlimeBlocks.LABYRINTH_SYMBOL_PLATE);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_TROUGH_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_trough", McSlimeBlocks.LABYRINTH_PIPE_TROUGH);
    public static final DeferredItem<BlockItem> GIANT_LILY_PAD_ITEM = ITEMS.registerSimpleBlockItem("giant_lily_pad", McSlimeBlocks.GIANT_LILY_PAD);
    public static final DeferredItem<BlockItem> LABYRINTH_CORAL_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_coral_block", McSlimeBlocks.LABYRINTH_CORAL_BLOCK);
    public static final DeferredItem<BlockItem> LABYRINTH_CORAL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_coral", McSlimeBlocks.LABYRINTH_CORAL);
    public static final DeferredItem<BlockItem> LABYRINTH_CORAL_FAN_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_coral_fan", McSlimeBlocks.LABYRINTH_CORAL_FAN);
    public static final DeferredItem<BlockItem> LABYRINTH_ANEMONE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_anemone", McSlimeBlocks.LABYRINTH_ANEMONE);
    public static final DeferredItem<BlockItem> POTTED_LAVA_PLANT_ITEM = ITEMS.registerSimpleBlockItem("potted_lava_plant", McSlimeBlocks.POTTED_LAVA_PLANT);
    public static final DeferredItem<BlockItem> TERRARIUM_GLASS_ITEM = ITEMS.registerSimpleBlockItem("terrarium_glass", McSlimeBlocks.TERRARIUM_GLASS);
    public static final DeferredItem<BlockItem> LABYRINTH_DOME_GLASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_dome_glass", McSlimeBlocks.LABYRINTH_DOME_GLASS);
    public static final DeferredItem<BlockItem> LABYRINTH_EMBER_GLASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ember_glass", McSlimeBlocks.LABYRINTH_EMBER_GLASS);
    public static final DeferredItem<BlockItem> LABYRINTH_ASH_GLASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ash_glass", McSlimeBlocks.LABYRINTH_ASH_GLASS);
    public static final DeferredItem<BlockItem> TERRARIUM_DISPLAY_ITEM = ITEMS.registerSimpleBlockItem("terrarium_display", McSlimeBlocks.TERRARIUM_DISPLAY);
    public static final DeferredItem<BlockItem> DREAM_SOIL_ITEM = ITEMS.registerSimpleBlockItem("dream_soil", McSlimeBlocks.DREAM_SOIL);
    public static final DeferredItem<BlockItem> LABYRINTH_SWIRL_MEDALLION_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_swirl_medallion", McSlimeBlocks.LABYRINTH_SWIRL_MEDALLION);
    public static final DeferredItem<BlockItem> LABYRINTH_LILAC_MOSS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lilac_moss", McSlimeBlocks.LABYRINTH_LILAC_MOSS);
    public static final DeferredItem<BlockItem> LABYRINTH_LILAC_MOSS_CARPET_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lilac_moss_carpet", McSlimeBlocks.LABYRINTH_LILAC_MOSS_CARPET);
    public static final DeferredItem<BlockItem> LABYRINTH_HANGING_KELP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_hanging_kelp", McSlimeBlocks.LABYRINTH_HANGING_KELP);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_PAVING_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_paving", McSlimeBlocks.LABYRINTH_SKY_PAVING);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_PAVING_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_paving_stairs", McSlimeBlocks.LABYRINTH_SKY_PAVING_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_PAVING_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_paving_slab", McSlimeBlocks.LABYRINTH_SKY_PAVING_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_TEAL_MOSS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_teal_moss", McSlimeBlocks.LABYRINTH_TEAL_MOSS);
    public static final DeferredItem<BlockItem> LABYRINTH_TEAL_MOSS_CARPET_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_teal_moss_carpet", McSlimeBlocks.LABYRINTH_TEAL_MOSS_CARPET);
    public static final DeferredItem<BlockItem> LABYRINTH_TERRARIUM_MOSS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_terrarium_moss", McSlimeBlocks.LABYRINTH_TERRARIUM_MOSS);
    public static final DeferredItem<BlockItem> LABYRINTH_TERRARIUM_MOSS_CARPET_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_terrarium_moss_carpet", McSlimeBlocks.LABYRINTH_TERRARIUM_MOSS_CARPET);
    public static final DeferredItem<BlockItem> LABYRINTH_COBALT_GRASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cobalt_grass", McSlimeBlocks.LABYRINTH_COBALT_GRASS);
    public static final DeferredItem<BlockItem> LABYRINTH_COBALT_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_cobalt_leaves", McSlimeBlocks.LABYRINTH_COBALT_LEAVES);
    public static final DeferredItem<BlockItem> LABYRINTH_RUBY_GRASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ruby_grass", McSlimeBlocks.LABYRINTH_RUBY_GRASS);
    public static final DeferredItem<BlockItem> LABYRINTH_EMBER_FUNGUS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ember_fungus", McSlimeBlocks.LABYRINTH_EMBER_FUNGUS);
    public static final DeferredItem<BlockItem> LABYRINTH_LAVA_PLANT_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lava_plant", McSlimeBlocks.LABYRINTH_LAVA_PLANT);
    public static final DeferredItem<BlockItem> LABYRINTH_BOUNCE_BLOOM_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_bounce_bloom", McSlimeBlocks.LABYRINTH_BOUNCE_BLOOM);
    public static final DeferredItem<BlockItem> LABYRINTH_LAMP_BLOOM_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lamp_bloom", McSlimeBlocks.LABYRINTH_LAMP_BLOOM);
    public static final DeferredItem<BlockItem> LABYRINTH_CAPSULE_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_capsule_lamp", McSlimeBlocks.LABYRINTH_CAPSULE_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_WARP_PAD_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_warp_pad", McSlimeBlocks.LABYRINTH_WARP_PAD);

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
            case SHADOW -> SHADOW_PLORT.get();
            case HYPER -> HYPER_PLORT.get();
            case GOLD -> GOLD_PLORT.get();
            case LUCKY -> null;
        };
    }

    public static Item getChickenSpawnEgg(String variant) {
        return switch (variant) {
            case com.pryuan.mcslime.entity.chicken.SRChickenEntity.HEN_HEN -> HEN_HEN_SPAWN_EGG.get();
            case com.pryuan.mcslime.entity.chicken.SRChickenEntity.ROOSTRO -> ROOSTRO_SPAWN_EGG.get();
            case com.pryuan.mcslime.entity.chicken.SRChickenEntity.CHICKADOO -> CHICKADOO_SPAWN_EGG.get();
            default -> {
                DeferredItem<SpawnEggItem> egg = CHICKEN_SPAWN_EGGS.get(variant);
                yield egg == null ? null : egg.get();
            }
        };
    }

    public static Item getToyItem(String toyId) {
        DeferredItem<SlimeToyItem> toy = TOY_ITEMS.get(toyId);
        return toy != null ? toy.get() : BEACH_BALL.get();
    }

    public static Collection<DeferredItem<SlimeToyItem>> getAllToyItems() {
        return TOY_ITEMS.values();
    }

    public static final DeferredItem<BlockItem> GLACIER_SNOW_CAP_ITEM = ITEMS.registerSimpleBlockItem("glacier_snow_cap", McSlimeBlocks.GLACIER_SNOW_CAP);
    public static final DeferredItem<BlockItem> GLACIER_ICE_CORE_ITEM = ITEMS.registerSimpleBlockItem("glacier_ice_core", McSlimeBlocks.GLACIER_ICE_CORE);
    public static final DeferredItem<BlockItem> CHISELED_MONOLITH_ICE_ITEM = ITEMS.registerSimpleBlockItem("chiseled_monolith_ice", McSlimeBlocks.CHISELED_MONOLITH_ICE);
    public static final DeferredItem<BlockItem> CRACKED_GROUND_ICE_ITEM = ITEMS.registerSimpleBlockItem("cracked_ground_ice", McSlimeBlocks.CRACKED_GROUND_ICE);

    public static final DeferredItem<BlockItem> CHISELED_MONOLITH_ICE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("chiseled_monolith_ice_stairs", McSlimeBlocks.CHISELED_MONOLITH_ICE_STAIRS);
    public static final DeferredItem<BlockItem> CHISELED_MONOLITH_ICE_SLAB_ITEM = ITEMS.registerSimpleBlockItem("chiseled_monolith_ice_slab", McSlimeBlocks.CHISELED_MONOLITH_ICE_SLAB);
    public static final DeferredItem<BlockItem> GLACIER_SNOW_CAP_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("glacier_snow_cap_stairs", McSlimeBlocks.GLACIER_SNOW_CAP_STAIRS);
    public static final DeferredItem<BlockItem> GLACIER_SNOW_CAP_SLAB_ITEM = ITEMS.registerSimpleBlockItem("glacier_snow_cap_slab", McSlimeBlocks.GLACIER_SNOW_CAP_SLAB);

    public static final DeferredItem<BlockItem> AURORA_CRACK_ITEM = ITEMS.registerSimpleBlockItem("aurora_crack", McSlimeBlocks.AURORA_CRACK);

    public static final DeferredItem<BlockItem> GLACIER_ICICLE_TIP_ITEM = ITEMS.registerSimpleBlockItem("glacier_icicle_tip", McSlimeBlocks.GLACIER_ICICLE_TIP);

    public static final DeferredItem<BlockItem> GLACIER_ICICLE_ITEM = ITEMS.registerSimpleBlockItem("glacier_icicle", McSlimeBlocks.GLACIER_ICICLE);

    public static final DeferredItem<BlockItem> GLACIER_DEEP_ICE_ITEM = ITEMS.registerSimpleBlockItem("glacier_deep_ice", McSlimeBlocks.GLACIER_DEEP_ICE);

    public static final DeferredItem<BlockItem> RF_CORAL_ROCK_ITEM = ITEMS.registerSimpleBlockItem("rf_coral_rock", McSlimeBlocks.RF_CORAL_ROCK);

    public static final DeferredItem<BlockItem> RF_CORAL_ROCK_LIGHT_ITEM = ITEMS.registerSimpleBlockItem("rf_coral_rock_light", McSlimeBlocks.RF_CORAL_ROCK_LIGHT);

    public static final DeferredItem<BlockItem> RF_CYPRESS_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("rf_cypress_leaves", McSlimeBlocks.RF_CYPRESS_LEAVES);

    public static final DeferredItem<BlockItem> RF_BONSAI_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("rf_bonsai_leaves", McSlimeBlocks.RF_BONSAI_LEAVES);

    // Ember Valley reshape
    public static final DeferredItem<BlockItem> EV_CHARWOOD_LOG_ITEM = ITEMS.registerSimpleBlockItem("ev_charwood_log", McSlimeBlocks.EV_CHARWOOD_LOG);
    public static final DeferredItem<BlockItem> EV_AMBER_LOG_ITEM = ITEMS.registerSimpleBlockItem("ev_amber_log", McSlimeBlocks.EV_AMBER_LOG);
    public static final DeferredItem<BlockItem> EV_PALM_LOG_ITEM = ITEMS.registerSimpleBlockItem("ev_palm_log", McSlimeBlocks.EV_PALM_LOG);
    public static final DeferredItem<BlockItem> EV_MAGMA_CRACK_ITEM = ITEMS.registerSimpleBlockItem("ev_magma_crack", McSlimeBlocks.EV_MAGMA_CRACK);
    public static final DeferredItem<BlockItem> EV_AMBER_GLOW_ITEM = ITEMS.registerSimpleBlockItem("ev_amber_glow", McSlimeBlocks.EV_AMBER_GLOW);
    public static final DeferredItem<BlockItem> EV_PALM_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("ev_palm_leaves", McSlimeBlocks.EV_PALM_LEAVES);
    public static final DeferredItem<BlockItem> CRIMSON_SPRUCE_LOG_ITEM = ITEMS.registerSimpleBlockItem("crimson_spruce_log", McSlimeBlocks.CRIMSON_SPRUCE_LOG);
    public static final DeferredItem<BlockItem> CRIMSON_SPRUCE_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("crimson_spruce_leaves", McSlimeBlocks.CRIMSON_SPRUCE_LEAVES);
    public static final DeferredItem<BlockItem> MAGMA_PALM_LOG_ITEM = ITEMS.registerSimpleBlockItem("magma_palm_log", McSlimeBlocks.MAGMA_PALM_LOG);
    public static final DeferredItem<BlockItem> MAGMA_PALM_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("magma_palm_leaves", McSlimeBlocks.MAGMA_PALM_LEAVES);
    public static final DeferredItem<BlockItem> MAGMA_PALM_FROND_TIP_ITEM = ITEMS.registerSimpleBlockItem("magma_palm_frond_tip", McSlimeBlocks.MAGMA_PALM_FROND_TIP);
    public static final DeferredItem<BlockItem> EV_OCHRE_POPPY_ITEM = ITEMS.registerSimpleBlockItem("ev_ochre_poppy", McSlimeBlocks.EV_OCHRE_POPPY);
    public static final DeferredItem<BlockItem> EV_SUN_DAISY_ITEM = ITEMS.registerSimpleBlockItem("ev_sun_daisy", McSlimeBlocks.EV_SUN_DAISY);
    public static final DeferredItem<BlockItem> EV_TEAL_BELL_ITEM = ITEMS.registerSimpleBlockItem("ev_teal_bell", McSlimeBlocks.EV_TEAL_BELL);
    public static final DeferredItem<BlockItem> EV_AMBER_TUFT_ITEM = ITEMS.registerSimpleBlockItem("ev_amber_tuft", McSlimeBlocks.EV_AMBER_TUFT);

    // Starlight Strand reshape
    public static final DeferredItem<BlockItem> SS_PINK_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ss_pink_rock", McSlimeBlocks.SS_PINK_ROCK);
    public static final DeferredItem<BlockItem> SS_MAGENTA_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ss_magenta_rock", McSlimeBlocks.SS_MAGENTA_ROCK);
    public static final DeferredItem<BlockItem> SS_BLUE_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ss_blue_rock", McSlimeBlocks.SS_BLUE_ROCK);
    public static final DeferredItem<BlockItem> SS_CYAN_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ss_cyan_rock", McSlimeBlocks.SS_CYAN_ROCK);
    public static final DeferredItem<BlockItem> SS_WHITE_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ss_white_rock", McSlimeBlocks.SS_WHITE_ROCK);
    public static final DeferredItem<BlockItem> SS_PINK_SAND_ITEM = ITEMS.registerSimpleBlockItem("ss_pink_sand", McSlimeBlocks.SS_PINK_SAND);
    public static final DeferredItem<BlockItem> SS_BLUE_SAND_ITEM = ITEMS.registerSimpleBlockItem("ss_blue_sand", McSlimeBlocks.SS_BLUE_SAND);
    public static final DeferredItem<BlockItem> SS_MANGROVE_WOOD_ITEM = ITEMS.registerSimpleBlockItem("ss_mangrove_wood", McSlimeBlocks.SS_MANGROVE_WOOD);
    public static final DeferredItem<BlockItem> SS_PUFFBALL_LOG_ITEM = ITEMS.registerSimpleBlockItem("ss_puffball_log", McSlimeBlocks.SS_PUFFBALL_LOG);
    public static final DeferredItem<BlockItem> SS_STAR_GLOW_ITEM = ITEMS.registerSimpleBlockItem("ss_star_glow", McSlimeBlocks.SS_STAR_GLOW);
    public static final DeferredItem<BlockItem> SS_SPIRAL_SHROOM_ITEM = ITEMS.registerSimpleBlockItem("ss_spiral_shroom", McSlimeBlocks.SS_SPIRAL_SHROOM);
    public static final DeferredItem<BlockItem> SS_RUIN_STONE_ITEM = ITEMS.registerSimpleBlockItem("ss_ruin_stone", McSlimeBlocks.SS_RUIN_STONE);
    public static final DeferredItem<BlockItem> SS_RUIN_STONE_PALE_ITEM = ITEMS.registerSimpleBlockItem("ss_ruin_stone_pale", McSlimeBlocks.SS_RUIN_STONE_PALE);
    public static final DeferredItem<BlockItem> SS_RUIN_STONE_ROSE_ITEM = ITEMS.registerSimpleBlockItem("ss_ruin_stone_rose", McSlimeBlocks.SS_RUIN_STONE_ROSE);
    public static final DeferredItem<BlockItem> SS_RUIN_SEAM_ITEM = ITEMS.registerSimpleBlockItem("ss_ruin_seam", McSlimeBlocks.SS_RUIN_SEAM);
    public static final DeferredItem<BlockItem> SS_RUIN_CARVING_ITEM = ITEMS.registerSimpleBlockItem("ss_ruin_carving", McSlimeBlocks.SS_RUIN_CARVING);
    public static final DeferredItem<BlockItem> SS_RIFT_SEAL_ITEM = ITEMS.registerSimpleBlockItem("ss_rift_seal", McSlimeBlocks.SS_RIFT_SEAL);
    public static final DeferredItem<BlockItem> STARLIGHT_VIOLET_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("starlight_violet_leaves", McSlimeBlocks.STARLIGHT_VIOLET_LEAVES);
    public static final DeferredItem<BlockItem> SS_PINK_TUFT_ITEM = ITEMS.registerSimpleBlockItem("ss_pink_tuft", McSlimeBlocks.SS_PINK_TUFT);
    public static final DeferredItem<BlockItem> SS_BLUE_TUFT_ITEM = ITEMS.registerSimpleBlockItem("ss_blue_tuft", McSlimeBlocks.SS_BLUE_TUFT);
    public static final DeferredItem<BlockItem> SS_DUNE_TUFT_ITEM = ITEMS.registerSimpleBlockItem("ss_dune_tuft", McSlimeBlocks.SS_DUNE_TUFT);
    public static final DeferredItem<BlockItem> PB_SPIRE_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("pb_spire_leaves", McSlimeBlocks.PB_SPIRE_LEAVES);
    public static final DeferredItem<BlockItem> PB_FROST_SHRUB_ITEM = ITEMS.registerSimpleBlockItem("pb_frost_shrub", McSlimeBlocks.PB_FROST_SHRUB);
    public static final DeferredItem<BlockItem> PB_FROST_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("pb_frost_flower", McSlimeBlocks.PB_FROST_FLOWER);
    public static final DeferredItem<BlockItem> RF_BONSAI_LOG_ITEM = ITEMS.registerSimpleBlockItem("rf_bonsai_log", McSlimeBlocks.RF_BONSAI_LOG);
    public static final DeferredItem<BlockItem> RF_CYPRESS_LOG_ITEM = ITEMS.registerSimpleBlockItem("rf_cypress_log", McSlimeBlocks.RF_CYPRESS_LOG);
    public static final DeferredItem<BlockItem> SS_GOLDEN_SAND_ITEM = ITEMS.registerSimpleBlockItem("ss_golden_sand", McSlimeBlocks.SS_GOLDEN_SAND);
    public static final DeferredItem<BlockItem> SS_SANDSTONE_ITEM = ITEMS.registerSimpleBlockItem("ss_sandstone", McSlimeBlocks.SS_SANDSTONE);
    public static final DeferredItem<BlockItem> SS_SANDSTONE_AMBER_ITEM = ITEMS.registerSimpleBlockItem("ss_sandstone_amber", McSlimeBlocks.SS_SANDSTONE_AMBER);
    public static final DeferredItem<BlockItem> SS_SANDSTONE_ROSE_ITEM = ITEMS.registerSimpleBlockItem("ss_sandstone_rose", McSlimeBlocks.SS_SANDSTONE_ROSE);
    public static final DeferredItem<BlockItem> SS_CAVE_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ss_cave_rock", McSlimeBlocks.SS_CAVE_ROCK);
    public static final DeferredItem<BlockItem> SR2_CAVE_WALL_ITEM = ITEMS.registerSimpleBlockItem("sr2_cave_wall", McSlimeBlocks.SR2_CAVE_WALL);
    public static final DeferredItem<BlockItem> SR2_CAVE_FLOOR_ITEM = ITEMS.registerSimpleBlockItem("sr2_cave_floor", McSlimeBlocks.SR2_CAVE_FLOOR);
    public static final DeferredItem<BlockItem> SR2_CAVE_ROOF_ITEM = ITEMS.registerSimpleBlockItem("sr2_cave_roof", McSlimeBlocks.SR2_CAVE_ROOF);
    public static final DeferredItem<BlockItem> EV_CAVE_PLATE_ROCK_ITEM = ITEMS.registerSimpleBlockItem("ev_cave_plate_rock", McSlimeBlocks.EV_CAVE_PLATE_ROCK);
    public static final DeferredItem<BlockItem> EV_CAVE_PLATE_ROCK_VIOLET_ITEM = ITEMS.registerSimpleBlockItem("ev_cave_plate_rock_violet", McSlimeBlocks.EV_CAVE_PLATE_ROCK_VIOLET);
    public static final DeferredItem<BlockItem> EMBER_BOULDER_ROCK_VIOLET_ITEM = ITEMS.registerSimpleBlockItem("ember_boulder_rock_violet", McSlimeBlocks.EMBER_BOULDER_ROCK_VIOLET);
    public static final DeferredItem<BlockItem> EMBER_BOULDER_ROCK_DARK_VIOLET_ITEM = ITEMS.registerSimpleBlockItem("ember_boulder_rock_dark_violet", McSlimeBlocks.EMBER_BOULDER_ROCK_DARK_VIOLET);
    public static final DeferredItem<BlockItem> PB_CAVE_ICE_ROCK_ITEM = ITEMS.registerSimpleBlockItem("pb_cave_ice_rock", McSlimeBlocks.PB_CAVE_ICE_ROCK);
    public static final DeferredItem<BlockItem> PB_CAVE_ICE_FLOOR_ITEM = ITEMS.registerSimpleBlockItem("pb_cave_ice_floor", McSlimeBlocks.PB_CAVE_ICE_FLOOR);
    public static final DeferredItem<BlockItem> EV_CAVE_LAVA_SEAM_ITEM = ITEMS.registerSimpleBlockItem("ev_cave_lava_seam", McSlimeBlocks.EV_CAVE_LAVA_SEAM);
    public static final DeferredItem<BlockItem> EV_CAVE_LAVA_SEAM_VERTICAL_ITEM = ITEMS.registerSimpleBlockItem("ev_cave_lava_seam_vertical", McSlimeBlocks.EV_CAVE_LAVA_SEAM_VERTICAL);
    public static final DeferredItem<BlockItem> EV_CAVE_LAVA_SEAM_CROSS_ITEM = ITEMS.registerSimpleBlockItem("ev_cave_lava_seam_cross", McSlimeBlocks.EV_CAVE_LAVA_SEAM_CROSS);

    public static final DeferredItem<BlockItem> RF_GLOW_VINE_ITEM = ITEMS.registerSimpleBlockItem("rf_glow_vine", McSlimeBlocks.RF_GLOW_VINE);

    public static final DeferredItem<BlockItem> CHISELED_LABYRINTH_BRICK_ITEM = ITEMS.registerSimpleBlockItem("chiseled_labyrinth_brick", McSlimeBlocks.CHISELED_LABYRINTH_BRICK);

    public static final DeferredItem<BlockItem> CHICKEN_NEST_ITEM = ITEMS.registerSimpleBlockItem("chicken_nest", McSlimeBlocks.CHICKEN_NEST);

    public static final DeferredItem<BlockItem> WILD_TILLED_SOIL_ITEM = ITEMS.registerSimpleBlockItem("wild_tilled_soil", McSlimeBlocks.WILD_TILLED_SOIL);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_VALVE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_valve", McSlimeBlocks.LABYRINTH_PIPE_VALVE);
    public static final DeferredItem<BlockItem> LABYRINTH_WATER_GATE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_water_gate", McSlimeBlocks.LABYRINTH_WATER_GATE);
    public static final DeferredItem<BlockItem> LABYRINTH_WATER_DISC_ITEM = ITEMS.registerItem("labyrinth_water_disc",
            p -> new com.pryuan.mcslime.item.LabyrinthWaterDiscItem(McSlimeBlocks.LABYRINTH_WATER_DISC.get(), p.useBlockDescriptionPrefix()));

    public static final DeferredItem<BlockItem> LABYRINTH_MOON_RING_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_moon_ring", McSlimeBlocks.LABYRINTH_MOON_RING);
    public static final DeferredItem<BlockItem> LABYRINTH_WALL_GEAR_RING_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_wall_gear_ring", McSlimeBlocks.LABYRINTH_WALL_GEAR_RING);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COPPER_GRATE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_copper_grate", McSlimeBlocks.LABYRINTH_SKY_COPPER_GRATE);

    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_THIN_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_thin", McSlimeBlocks.LABYRINTH_PIPE_THIN);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_med", McSlimeBlocks.LABYRINTH_PIPE_MED);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_LARGE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_large", McSlimeBlocks.LABYRINTH_PIPE_LARGE);

    public static final DeferredItem<BlockItem> LABYRINTH_PILLAR_TAPERED_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pillar_tapered", McSlimeBlocks.LABYRINTH_PILLAR_TAPERED);
    public static final DeferredItem<BlockItem> LABYRINTH_PILLAR_RINGED_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pillar_ringed", McSlimeBlocks.LABYRINTH_PILLAR_RINGED);
    public static final DeferredItem<BlockItem> LABYRINTH_PILLAR_TAPERED_SMALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pillar_tapered_small", McSlimeBlocks.LABYRINTH_PILLAR_TAPERED_SMALL);
    public static final DeferredItem<BlockItem> LABYRINTH_PILLAR_RINGED_SMALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pillar_ringed_small", McSlimeBlocks.LABYRINTH_PILLAR_RINGED_SMALL);
    public static final DeferredItem<BlockItem> RUIN_SLIME_STATUE_LAUGHING_ITEM = ITEMS.registerSimpleBlockItem("ruin_slime_statue_laughing", McSlimeBlocks.RUIN_SLIME_STATUE_LAUGHING);
    public static final DeferredItem<BlockItem> RUIN_SLIME_STATUE_SMILING_ITEM = ITEMS.registerSimpleBlockItem("ruin_slime_statue_smiling", McSlimeBlocks.RUIN_SLIME_STATUE_SMILING);
    public static final DeferredItem<BlockItem> RUIN_SLIME_STATUE_SLEEPING_ITEM = ITEMS.registerSimpleBlockItem("ruin_slime_statue_sleeping", McSlimeBlocks.RUIN_SLIME_STATUE_SLEEPING);
    public static final DeferredItem<BlockItem> RUIN_SLIME_STATUE_STARTLED_ITEM = ITEMS.registerSimpleBlockItem("ruin_slime_statue_startled", McSlimeBlocks.RUIN_SLIME_STATUE_STARTLED);
    public static final DeferredItem<BlockItem> RUIN_SLIME_STATUE_SHATTERED_ITEM = ITEMS.registerSimpleBlockItem("ruin_slime_statue_shattered", McSlimeBlocks.RUIN_SLIME_STATUE_SHATTERED);
    public static final DeferredItem<BlockItem> RUIN_SLIME_STATUE_CRACKED_ITEM = ITEMS.registerSimpleBlockItem("ruin_slime_statue_cracked", McSlimeBlocks.RUIN_SLIME_STATUE_CRACKED);

    public static final DeferredItem<BlockItem> LABYRINTH_GEYSER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_geyser", McSlimeBlocks.LABYRINTH_GEYSER);

    // sky buildings 2026-12-23: the round pipe's bends and fittings (their own item: a piece goes down whole), pots and planter
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_ELBOW_ITEM = pipeKit("labyrinth_pipe_med_elbow", McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_S_LONG_ITEM = pipeKit("labyrinth_pipe_med_s_long", McSlimeBlocks.LABYRINTH_PIPE_MED_S_LONG);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_S_SHORT_ITEM = pipeKit("labyrinth_pipe_med_s_short", McSlimeBlocks.LABYRINTH_PIPE_MED_S_SHORT);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_ELBOW45_ITEM = pipeKit("labyrinth_pipe_med_elbow45", McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW45);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_SLANT_ITEM = pipeKit("labyrinth_pipe_med_slant", McSlimeBlocks.LABYRINTH_PIPE_MED_SLANT);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_END_CAP_ITEM = pipeKit("labyrinth_pipe_med_end_cap", McSlimeBlocks.LABYRINTH_PIPE_MED_END_CAP);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_ROUND_GRATE_ITEM = pipeKit("labyrinth_pipe_med_round_grate", McSlimeBlocks.LABYRINTH_PIPE_MED_ROUND_GRATE);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_WALL_SEAT_ITEM = pipeKit("labyrinth_pipe_med_wall_seat", McSlimeBlocks.LABYRINTH_PIPE_MED_WALL_SEAT);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_ROUND_SUPPORT_ITEM = pipeKit("labyrinth_pipe_med_round_support", McSlimeBlocks.LABYRINTH_PIPE_MED_ROUND_SUPPORT);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_TEE_ITEM = pipeKit("labyrinth_pipe_med_tee", McSlimeBlocks.LABYRINTH_PIPE_MED_TEE);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_WINDOW_ITEM = pipeKit("labyrinth_pipe_med_window", McSlimeBlocks.LABYRINTH_PIPE_MED_WINDOW);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_MED_BURST_ITEM = pipeKit("labyrinth_pipe_med_burst", McSlimeBlocks.LABYRINTH_PIPE_MED_BURST);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_LARGE_ELBOW_ITEM = pipeKit("labyrinth_pipe_large_elbow", McSlimeBlocks.LABYRINTH_PIPE_LARGE_ELBOW);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_LARGE_TEE_ITEM = pipeKit("labyrinth_pipe_large_tee", McSlimeBlocks.LABYRINTH_PIPE_LARGE_TEE);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_THIN_ELBOW_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_thin_elbow", McSlimeBlocks.LABYRINTH_PIPE_THIN_ELBOW);

    private static DeferredItem<BlockItem> pipeKit(String name, java.util.function.Supplier<? extends net.minecraft.world.level.block.Block> block) {
        return ITEMS.registerItem(name, p -> new com.pryuan.mcslime.block.LabyrinthPipeKitBlock.Item(block.get(), p), p -> p.useBlockDescriptionPrefix());
    }

    public static final DeferredItem<BlockItem> LABYRINTH_POT_LOW_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pot_low", McSlimeBlocks.LABYRINTH_POT_LOW);
    public static final DeferredItem<BlockItem> LABYRINTH_POT_ROUND_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pot_round", McSlimeBlocks.LABYRINTH_POT_ROUND);
    public static final DeferredItem<BlockItem> LABYRINTH_POT_TALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pot_tall", McSlimeBlocks.LABYRINTH_POT_TALL);
    public static final DeferredItem<BlockItem> LABYRINTH_PLANTER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_planter", McSlimeBlocks.LABYRINTH_PLANTER);
    public static final DeferredItem<BlockItem> LABYRINTH_GEYSER_SMALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_geyser_small", McSlimeBlocks.LABYRINTH_GEYSER_SMALL);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COPPER_BAND_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_copper_band_slab", McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_COPPER_GATE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_copper_gate", McSlimeBlocks.LABYRINTH_COPPER_GATE);

    public static final DeferredItem<BlockItem> LABYRINTH_ARCH_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_arch_lamp", McSlimeBlocks.LABYRINTH_ARCH_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_NICHE_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_niche_lamp", McSlimeBlocks.LABYRINTH_NICHE_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_WALL_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_wall_lamp", McSlimeBlocks.LABYRINTH_WALL_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_STAFF_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_staff_lamp", McSlimeBlocks.LABYRINTH_STAFF_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_STAFF_LAMP_SINGLE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_staff_lamp_single", McSlimeBlocks.LABYRINTH_STAFF_LAMP_SINGLE);
    public static final DeferredItem<BlockItem> LABYRINTH_HANGING_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_hanging_lamp", McSlimeBlocks.LABYRINTH_HANGING_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_RING_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ring_lamp", McSlimeBlocks.LABYRINTH_RING_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_CEILING_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ceiling_lamp", McSlimeBlocks.LABYRINTH_CEILING_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_LAMP_CHAIN_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_lamp_chain", McSlimeBlocks.LABYRINTH_LAMP_CHAIN);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ARCH_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_arch_corner", McSlimeBlocks.LABYRINTH_SKY_ARCH_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ARCH_POST_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_arch_post", McSlimeBlocks.LABYRINTH_SKY_ARCH_POST);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ROUND_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_round_corner", McSlimeBlocks.LABYRINTH_SKY_ROUND_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_copper_band_round_corner", McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_TERRARIUM_BRONZE_BAND_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_terrarium_bronze_band", McSlimeBlocks.LABYRINTH_TERRARIUM_BRONZE_BAND);
    public static final DeferredItem<BlockItem> LABYRINTH_TERRARIUM_BRONZE_BAND_ROUND_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_terrarium_bronze_band_round_corner", McSlimeBlocks.LABYRINTH_TERRARIUM_BRONZE_BAND_ROUND_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_copper_band_round_corner_slab", McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_WIDE_ROUND_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_wide_round_corner", McSlimeBlocks.LABYRINTH_SKY_WIDE_ROUND_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_copper_band_wide_round_corner", McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_copper_band_wide_round_corner_slab", McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_ROUND_CORNER_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_round_corner_slab", McSlimeBlocks.LABYRINTH_SKY_ROUND_CORNER_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_PALE_WIDE_ARCH_CORNER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pale_wide_arch_corner", McSlimeBlocks.LABYRINTH_PALE_WIDE_ARCH_CORNER);
    public static final DeferredItem<BlockItem> LABYRINTH_IVY_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_ivy", McSlimeBlocks.LABYRINTH_IVY);
    public static final DeferredItem<BlockItem> LABYRINTH_CRIMSON_IVY_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_crimson_ivy", McSlimeBlocks.LABYRINTH_CRIMSON_IVY);
    public static final DeferredItem<BlockItem> LABYRINTH_BLUE_IVY_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_blue_ivy", McSlimeBlocks.LABYRINTH_BLUE_IVY);
    public static final DeferredItem<BlockItem> LABYRINTH_BROAD_GRASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_broad_grass", McSlimeBlocks.LABYRINTH_BROAD_GRASS);
    public static final DeferredItem<BlockItem> LABYRINTH_CRIMSON_BROAD_GRASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_crimson_broad_grass", McSlimeBlocks.LABYRINTH_CRIMSON_BROAD_GRASS);
    public static final DeferredItem<BlockItem> LABYRINTH_ROSETTE_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_rosette_flower", McSlimeBlocks.LABYRINTH_ROSETTE_FLOWER);
    public static final DeferredItem<BlockItem> LABYRINTH_BUD_GRASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_bud_grass", McSlimeBlocks.LABYRINTH_BUD_GRASS);
    public static final DeferredItem<BlockItem> LABYRINTH_PLUME_GRASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_plume_grass", McSlimeBlocks.LABYRINTH_PLUME_GRASS);
    public static final DeferredItem<BlockItem> LABYRINTH_BELL_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_bell_flower", McSlimeBlocks.LABYRINTH_BELL_FLOWER);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_GRASS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_grass", McSlimeBlocks.LABYRINTH_VIOLET_GRASS);
    public static final DeferredItem<BlockItem> LABYRINTH_AMBER_POPPY_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_amber_poppy", McSlimeBlocks.LABYRINTH_AMBER_POPPY);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_ROCK_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_rock", McSlimeBlocks.LABYRINTH_VIOLET_ROCK);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_ROCK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_rock_stairs", McSlimeBlocks.LABYRINTH_VIOLET_ROCK_STAIRS);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_ROCK_SLAB_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_rock_slab", McSlimeBlocks.LABYRINTH_VIOLET_ROCK_SLAB);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_BOULDER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_boulder", McSlimeBlocks.LABYRINTH_VIOLET_BOULDER);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_BOULDER_TALL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_boulder_tall", McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_TALL);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_BOULDER_WIDE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_boulder_wide", McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_WIDE);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_BOULDER_GROUP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_boulder_group", McSlimeBlocks.LABYRINTH_VIOLET_BOULDER_GROUP);
    public static final DeferredItem<BlockItem> LABYRINTH_VIOLET_PEBBLES_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_violet_pebbles", McSlimeBlocks.LABYRINTH_VIOLET_PEBBLES);
    public static final DeferredItem<BlockItem> LABYRINTH_SKY_EDGE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sky_edge", McSlimeBlocks.LABYRINTH_SKY_EDGE);
    public static final DeferredItem<BlockItem> LABYRINTH_COPPER_CHAIN_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_copper_chain", McSlimeBlocks.LABYRINTH_COPPER_CHAIN);
    public static final DeferredItem<BlockItem> LABYRINTH_COPPER_PENDANT_PLATE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_copper_pendant_plate", McSlimeBlocks.LABYRINTH_COPPER_PENDANT_PLATE);
    public static final DeferredItem<BlockItem> LABYRINTH_COPPER_PENDANT_KEYHOLE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_copper_pendant_keyhole", McSlimeBlocks.LABYRINTH_COPPER_PENDANT_KEYHOLE);
    public static final DeferredItem<BlockItem> LABYRINTH_COPPER_PENDANT_RING_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_copper_pendant_ring", McSlimeBlocks.LABYRINTH_COPPER_PENDANT_RING);
    public static final DeferredItem<BlockItem> LABYRINTH_COPPER_PENDANT_FLOWER_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_copper_pendant_flower", McSlimeBlocks.LABYRINTH_COPPER_PENDANT_FLOWER);
    public static final DeferredItem<BlockItem> LABYRINTH_COPPER_PENDANT_LOOP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_copper_pendant_loop", McSlimeBlocks.LABYRINTH_COPPER_PENDANT_LOOP);
    public static final DeferredItem<BlockItem> LABYRINTH_FLOOR_BUTTON_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_floor_button", McSlimeBlocks.LABYRINTH_FLOOR_BUTTON);
    /** The same button with the sign of the Waterworks' rune gate. */
    public static final DeferredItem<BlockItem> LABYRINTH_FLOOR_BUTTON_RUNE_ITEM = ITEMS.registerItem("labyrinth_floor_button_rune",
            p -> new com.pryuan.mcslime.block.LabyrinthFloorButtonBlock.RuneItem(McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> LABYRINTH_ROUND_DOOR_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_round_door", McSlimeBlocks.LABYRINTH_ROUND_DOOR);
    public static final DeferredItem<BlockItem> LABYRINTH_BRONZE_DOOR_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_bronze_door", McSlimeBlocks.LABYRINTH_BRONZE_DOOR);

    /** Tower D's round gem door and the three gems over it. */
    public static final DeferredItem<BlockItem> LABYRINTH_TOWER_GEM_DOOR_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_tower_gem_door", McSlimeBlocks.LABYRINTH_TOWER_GEM_DOOR);
    public static final java.util.List<DeferredItem<BlockItem>> LABYRINTH_TOWER_GEM_ITEMS = McSlimeBlocks.LABYRINTH_TOWER_GEMS.entrySet().stream()
            .map(e -> ITEMS.registerSimpleBlockItem("labyrinth_tower_gem_" + e.getKey().part(), e.getValue())).toList();

    /** The great bells of the five regions, one block. */
    public static final DeferredItem<BlockItem> LABYRINTH_BIG_BELL_GOLD_ITEM = bigBellOf(com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor.GOLD);
    public static final DeferredItem<BlockItem> LABYRINTH_BIG_BELL_BLUE_ITEM = bigBellOf(com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor.BLUE);
    public static final DeferredItem<BlockItem> LABYRINTH_BIG_BELL_RED_ITEM = bigBellOf(com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor.RED);
    public static final DeferredItem<BlockItem> LABYRINTH_BIG_BELL_VIOLET_ITEM = bigBellOf(com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor.VIOLET);
    public static final DeferredItem<BlockItem> LABYRINTH_BIG_BELL_EMERALD_ITEM = bigBellOf(com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor.EMERALD);

    private static DeferredItem<BlockItem> bigBellOf(com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor color) {
        return ITEMS.registerItem("labyrinth_big_bell_" + color.getSerializedName(),
                p -> new com.pryuan.mcslime.block.LabyrinthBigBellBlock.ColorItem(McSlimeBlocks.LABYRINTH_BIG_BELL.get(), color, p), p -> p.useBlockDescriptionPrefix());
    }

    public static BlockItem bigBell(com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor color) {
        return (switch (color) {
            case GOLD -> LABYRINTH_BIG_BELL_GOLD_ITEM;
            case BLUE -> LABYRINTH_BIG_BELL_BLUE_ITEM;
            case RED -> LABYRINTH_BIG_BELL_RED_ITEM;
            case VIOLET -> LABYRINTH_BIG_BELL_VIOLET_ITEM;
            case EMERALD -> LABYRINTH_BIG_BELL_EMERALD_ITEM;
        }).get();
    }

    public static final DeferredItem<BlockItem> LABYRINTH_BELL_LAMP_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_bell_lamp", McSlimeBlocks.LABYRINTH_BELL_LAMP);
    public static final DeferredItem<BlockItem> LABYRINTH_PIPE_LIGHT_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pipe_light", McSlimeBlocks.LABYRINTH_PIPE_LIGHT);

    // 餘燼山谷迷宮入口
    public static final DeferredItem<BlockItem> LABYRINTH_FLOATING_STONE_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_floating_stone", McSlimeBlocks.LABYRINTH_FLOATING_STONE);
    public static final DeferredItem<BlockItem> EMBER_DEAD_TREE_ITEM = ITEMS.registerSimpleBlockItem("ember_dead_tree", McSlimeBlocks.EMBER_DEAD_TREE);
    public static final DeferredItem<BlockItem> EMBER_STALACTITE_ITEM = ITEMS.registerSimpleBlockItem("ember_stalactite", McSlimeBlocks.EMBER_STALACTITE);
    // 星光海岸迷宮入口
    public static final DeferredItem<BlockItem> STRAND_BELL_SHROOMS_ITEM = ITEMS.registerSimpleBlockItem("strand_bell_shrooms", McSlimeBlocks.STRAND_BELL_SHROOMS);
    public static final DeferredItem<BlockItem> STRAND_SHELF_SHROOM_ITEM = ITEMS.registerSimpleBlockItem("strand_shelf_shroom", McSlimeBlocks.STRAND_SHELF_SHROOM);
    public static final DeferredItem<BlockItem> STRAND_TREE_ITEM = ITEMS.registerSimpleBlockItem("strand_tree", McSlimeBlocks.STRAND_TREE);
    public static final DeferredItem<BlockItem> STRAND_ROOTS_ITEM = ITEMS.registerSimpleBlockItem("strand_roots", McSlimeBlocks.STRAND_ROOTS);

    // the fruit trees' leaves, to put down by hand (they grow into shape by the trunk near them; Kookadoba's come with its fruit)
    public static final DeferredItem<BlockItem> POGOFRUIT_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POGOFRUIT_LEAVES);
    public static final DeferredItem<BlockItem> MINT_MANGO_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.MINT_MANGO_LEAVES);
    public static final DeferredItem<BlockItem> CUBERRY_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.CUBERRY_LEAVES);
    public static final DeferredItem<BlockItem> PHASE_LEMON_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PHASE_LEMON_LEAVES);
    public static final DeferredItem<BlockItem> POMEGRANITE_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POMEGRANITE_LEAVES);
    public static final DeferredItem<BlockItem> PRICKLE_PEAR_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.PRICKLE_PEAR_LEAVES);
    public static final DeferredItem<BlockItem> POLARICHERRY_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.POLARICHERRY_LEAVES);
    public static final DeferredItem<BlockItem> LABYRINTH_GLACIER_ICE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.LABYRINTH_GLACIER_ICE);
    public static final DeferredItem<BlockItem> LABYRINTH_DEEP_GLACIER_ICE_ITEM = ITEMS.registerSimpleBlockItem(McSlimeBlocks.LABYRINTH_DEEP_GLACIER_ICE);

    public static final java.util.List<DeferredItem<BlockItem>> LABYRINTH_CRYSTAL_ROCK_ITEMS =
            McSlimeBlocks.LABYRINTH_CRYSTAL_ROCK.stream().map(b -> ITEMS.registerSimpleBlockItem(b.getId().getPath(), b)).toList();

    public static final DeferredItem<BlockItem> LABYRINTH_SAND_STREAM_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_sand_stream", McSlimeBlocks.LABYRINTH_SAND_STREAM);
    public static final DeferredItem<BlockItem> LABYRINTH_WATER_STREAM_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_water_stream", McSlimeBlocks.LABYRINTH_WATER_STREAM);

    public static final java.util.List<DeferredItem<BlockItem>> WATERWORKS_STONE_ITEMS =
            McSlimeBlocks.WATERWORKS_STONES.stream().map(b -> ITEMS.registerSimpleBlockItem(b.getId().getPath(), b)).toList();
    public static final DeferredItem<BlockItem> WATERWORKS_GATE_ITEM = ITEMS.registerSimpleBlockItem("waterworks_gate", McSlimeBlocks.WATERWORKS_GATE);
    public static final DeferredItem<BlockItem> WATERWORKS_GATE_SMALL_ITEM = ITEMS.registerSimpleBlockItem("waterworks_gate_small", McSlimeBlocks.WATERWORKS_GATE_SMALL);
    public static final DeferredItem<BlockItem> WATERWORKS_GREY_STEEL_GRATE_ITEM = ITEMS.registerSimpleBlockItem("waterworks_grey_steel_grate", McSlimeBlocks.WATERWORKS_GREY_STEEL_GRATE);

    public static final DeferredItem<BlockItem> LABYRINTH_PORTAL_SWITCH_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_portal_switch", McSlimeBlocks.LABYRINTH_PORTAL_SWITCH);
    public static final DeferredItem<BlockItem> LABYRINTH_BROAD_SEAWEED_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_broad_seaweed", McSlimeBlocks.LABYRINTH_BROAD_SEAWEED);
    public static final DeferredItem<BlockItem> LABYRINTH_BUBBLE_SEAWEED_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_bubble_seaweed", McSlimeBlocks.LABYRINTH_BUBBLE_SEAWEED);
    public static final DeferredItem<BlockItem> LABYRINTH_TALL_BUBBLE_SEAWEED_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_tall_bubble_seaweed", McSlimeBlocks.LABYRINTH_TALL_BUBBLE_SEAWEED);
    public static final DeferredItem<BlockItem> LABYRINTH_BLUE_FINGER_CORAL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_blue_finger_coral", McSlimeBlocks.LABYRINTH_BLUE_FINGER_CORAL);
    public static final DeferredItem<BlockItem> LABYRINTH_PINK_FINGER_CORAL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_pink_finger_coral", McSlimeBlocks.LABYRINTH_PINK_FINGER_CORAL);
    public static final DeferredItem<BlockItem> LABYRINTH_YELLOW_FINGER_CORAL_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_yellow_finger_coral", McSlimeBlocks.LABYRINTH_YELLOW_FINGER_CORAL);

    public static final DeferredItem<BlockItem> GIGI_PROJECTOR_ITEM = ITEMS.registerSimpleBlockItem("gigi_projector", McSlimeBlocks.GIGI_PROJECTOR);

    private McSlimeItems() {}

    public static final DeferredItem<BlockItem> LABYRINTH_JAR_ITEM = ITEMS.registerSimpleBlockItem("labyrinth_jar", McSlimeBlocks.LABYRINTH_JAR);
}
