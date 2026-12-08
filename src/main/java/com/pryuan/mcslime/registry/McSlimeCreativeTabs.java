package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class McSlimeCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, McSlimeMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MCSLIME_TAB =
            TABS.register("mcslime_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.mcslime"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> McSlimeItems.PINK_PLORT.get().getDefaultInstance())
                    .displayItems((params, out) -> {
                        // Core Tools
                        out.accept(McSlimeItems.VACPACK.get());
                        out.accept(McSlimeItems.SLIMEPEDIA.get());
                        out.accept(McSlimeItems.EMERALD_POUCH.get());
                        out.accept(McSlimeItems.RANCH_ZONING_TOOL.get());
                        // Plorts
                        out.accept(McSlimeItems.PINK_PLORT.get());
                        out.accept(McSlimeItems.HONEY_PLORT.get());
                        out.accept(McSlimeItems.PUDDLE_PLORT.get());
                        out.accept(McSlimeItems.TABBY_PLORT.get());
                        out.accept(McSlimeItems.ROCK_PLORT.get());
                        out.accept(McSlimeItems.PHOSPHOR_PLORT.get());
                        out.accept(McSlimeItems.COTTON_PLORT.get());
                        out.accept(McSlimeItems.ANGLER_PLORT.get());
                        out.accept(McSlimeItems.BATTY_PLORT.get());
                        out.accept(McSlimeItems.FLUTTER_PLORT.get());
                        out.accept(McSlimeItems.RINGTAIL_PLORT.get());
                        out.accept(McSlimeItems.BOOM_PLORT.get());
                        out.accept(McSlimeItems.RAD_PLORT.get());
                        out.accept(McSlimeItems.CRYSTAL_PLORT.get());
                        out.accept(McSlimeItems.HUNTER_PLORT.get());
                        out.accept(McSlimeItems.FIRE_PLORT.get());
                        out.accept(McSlimeItems.QUANTUM_PLORT.get());
                        out.accept(McSlimeItems.DERVISH_PLORT.get());
                        out.accept(McSlimeItems.TANGLE_PLORT.get());
                        out.accept(McSlimeItems.MOSAIC_PLORT.get());
                        out.accept(McSlimeItems.SABER_PLORT.get());
                        out.accept(McSlimeItems.YOLKY_PLORT.get());
                        out.accept(McSlimeItems.TWIN_PLORT.get());
                        out.accept(McSlimeItems.SLOOMBER_PLORT.get());
                        out.accept(McSlimeItems.SHADOW_PLORT.get());
                        out.accept(McSlimeItems.HYPER_PLORT.get());
                        out.accept(McSlimeItems.GOLD_PLORT.get());
                        // SR2 Foods & Saplings
                        out.accept(McSlimeItems.POGOFRUIT.get());
                        out.accept(McSlimeItems.MINT_MANGO.get());
                        out.accept(McSlimeItems.CUBERRY.get());
                        out.accept(McSlimeItems.PHASE_LEMON.get());
                        out.accept(McSlimeItems.POLARICHERRY.get());
                        out.accept(McSlimeItems.POMEGRANITE.get());
                        out.accept(McSlimeItems.PRICKLE_PEAR.get());
                        out.accept(McSlimeItems.KOOKADOBA.get());
                        out.accept(McSlimeItems.MOONDEW_NECTAR.get());
                        out.accept(McSlimeItems.SLIME_CARROT.get());
                        out.accept(McSlimeItems.WATER_LETTUCE.get());
                        out.accept(McSlimeItems.HEART_BEET.get());
                        out.accept(McSlimeItems.OCA_OCA.get());
                        out.accept(McSlimeItems.ODD_ONION.get());
                        out.accept(McSlimeItems.SILVER_PARSNIP.get());
                        out.accept(McSlimeItems.GILDED_GINGER.get());
                        out.accept(McSlimeItems.TURBO_TATER.get());
                        out.accept(McSlimeItems.POGOFRUIT_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.MINT_MANGO_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.CUBERRY_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.PHASE_LEMON_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.POLARICHERRY_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.POMEGRANITE_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.PRICKLE_PEAR_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.KOOKADOBA_SAPLING_ITEM.get());
                        out.accept(McSlimeItems.POGOFRUIT_LOG_ITEM.get());
                        out.accept(McSlimeItems.MINT_MANGO_LOG_ITEM.get());
                        out.accept(McSlimeItems.CUBERRY_LOG_ITEM.get());
                        out.accept(McSlimeItems.PHASE_LEMON_LOG_ITEM.get());
                        out.accept(McSlimeItems.POLARICHERRY_LOG_ITEM.get());
                        out.accept(McSlimeItems.POMEGRANITE_LOG_ITEM.get());
                        out.accept(McSlimeItems.PRICKLE_PEAR_LOG_ITEM.get());
                        out.accept(McSlimeItems.KOOKADOBA_LOG_ITEM.get());
                        // Ranch Facilities & Economy
                        out.accept(McSlimeItems.REFINERY_ITEM.get());
                        out.accept(McSlimeItems.REFINERY_CASING_ITEM.get());
                        out.accept(McSlimeItems.REFINERY_BASE_ITEM.get());
                        out.accept(McSlimeItems.PLORT_MARKET_BOARD_ITEM.get());
                        out.accept(McSlimeItems.PLORT_PRICE_SIGN_ITEM.get());
                        out.accept(McSlimeItems.PLORT_INTAKE_ITEM.get());
                        out.accept(McSlimeItems.SPRINKLER_ITEM.get());
                        out.accept(McSlimeItems.NUTRIENT_SOIL_ITEM.get());
                        out.accept(McSlimeItems.GARDEN_RAIL_ITEM.get());
                        out.accept(McSlimeItems.GARDEN_DOME_ITEM.get());
                        out.accept(McSlimeItems.INCINERATOR_ITEM.get());
                        out.accept(McSlimeItems.SILO_ITEM.get());
                        out.accept(McSlimeItems.NOVICE_GORDO_SNARE_ITEM.get());
                        out.accept(McSlimeItems.ADVANCED_GORDO_SNARE_ITEM.get());
                        out.accept(McSlimeItems.MASTER_GORDO_SNARE_ITEM.get());
                        out.accept(McSlimeItems.ASH.get());
                        out.accept(McSlimeItems.PLORT_COLLECTOR_ITEM.get());
                        out.accept(McSlimeItems.AUTO_FEEDER_ITEM.get());
                        out.accept(McSlimeItems.SLIME_MUSIC_BOX_ITEM.get());
                        out.accept(McSlimeItems.TREASURE_POD_ITEM.get());
                        out.accept(McSlimeItems.GIANT_EGG_ITEM.get());
                        out.accept(McSlimeItems.SLIME_BAIT_ITEM.get());
                        out.accept(McSlimeItems.HYDRO_TURRET_ITEM.get());
                        out.accept(McSlimeItems.TELEPORTER_ITEM.get());
                        out.accept(McSlimeItems.MARKET_LINK_ITEM.get());
                        out.accept(McSlimeItems.REFINERY_LINK_ITEM.get());
                        // Grey Labyrinth & Weather Resources (M4)
                        out.accept(McSlimeItems.DREAM_BUBBLE.get());
                        out.accept(McSlimeItems.AQUA_GLASS.get());
                        out.accept(McSlimeItems.TIN_PETAL.get());
                        out.accept(McSlimeItems.BLACK_INDIGONIUM.get());
                        out.accept(McSlimeItems.LIGHTNING_MOTE.get());
                        out.accept(McSlimeItems.STORM_GLASS.get());
                        // Remaining 15 SR2 Resources + 3 Resource Nodes (M3)
                        out.accept(McSlimeItems.JELLYSTONE.get());
                        out.accept(McSlimeItems.DEEP_BRINE.get());
                        out.accept(McSlimeItems.PRIMORDY_OIL.get());
                        out.accept(McSlimeItems.SILKY_SAND.get());
                        out.accept(McSlimeItems.RADIANT_ORE.get());
                        out.accept(McSlimeItems.STRANGE_DIAMOND.get());
                        out.accept(McSlimeItems.SLIME_FOSSIL.get());
                        out.accept(McSlimeItems.LAVA_DUST.get());
                        out.accept(McSlimeItems.MAGMA_COMB.get());
                        out.accept(McSlimeItems.DRIFT_CRYSTAL.get());
                        out.accept(McSlimeItems.WILD_HONEY.get());
                        out.accept(McSlimeItems.BUZZ_WAX.get());
                        out.accept(McSlimeItems.SUN_SAP.get());
                        out.accept(McSlimeItems.ROYAL_JELLY.get());
                        out.accept(McSlimeItems.PERFECT_SNOWFLAKE.get());
                        out.accept(McSlimeItems.RESOURCE_NODE_MINERAL_ITEM.get());
                        out.accept(McSlimeItems.RESOURCE_NODE_GEYSER_ITEM.get());
                        out.accept(McSlimeItems.RESOURCE_NODE_HIVE_ITEM.get());
                        // SR2 Rainbow Island Terrain & Foliage Blocks
                        out.accept(McSlimeItems.STARLIGHT_PINK_GRASS_ITEM.get());
                        out.accept(McSlimeItems.STARLIGHT_BLUE_GRASS_ITEM.get());
                        out.accept(McSlimeItems.STARLIGHT_PINK_LEAVES_ITEM.get());
                        out.accept(McSlimeItems.STARLIGHT_BLUE_LEAVES_ITEM.get());
                        out.accept(McSlimeItems.EMBER_GRASS_ITEM.get());
                        out.accept(McSlimeItems.EMBER_TEAL_GRASS_ITEM.get());
                        out.accept(McSlimeItems.EMBER_CYPRESS_LEAVES_ITEM.get());
                        out.accept(McSlimeItems.FROZEN_STONE_ITEM.get());
                        out.accept(McSlimeItems.ICY_GLACIER_STONE_ITEM.get());
                        out.accept(McSlimeItems.FROZEN_STONE_BRICKS_ITEM.get());
                        out.accept(McSlimeItems.RAINBOW_GRASS_BLOCK_ITEM.get());
                        out.accept(McSlimeItems.RAINBOW_SHORT_GRASS_ITEM.get());
                        out.accept(McSlimeItems.RAINBOW_TALL_GRASS_ITEM.get());
                        out.accept(McSlimeItems.STORY_PORTAL_ITEM.get());
                        out.accept(McSlimeItems.PLORT_STATUE_ITEM.get());
                        out.accept(McSlimeItems.PLORT_DOOR_ITEM.get());
                        out.accept(McSlimeItems.GEYSER_ITEM.get());
                        out.accept(McSlimeItems.AURORA_BRIDGE_ITEM.get());
                        // route A terrain (terrain session)
                        out.accept(McSlimeItems.SR2_SOIL_ITEM.get());
                        out.accept(McSlimeItems.SR2_SOFT_ROCK_LIGHT_ITEM.get());
                        out.accept(McSlimeItems.SR2_SOFT_ROCK_ITEM.get());
                        out.accept(McSlimeItems.SR2_SOFT_ROCK_DARK_ITEM.get());
                        out.accept(McSlimeItems.SR2_SANDSTONE_ITEM.get());
                        out.accept(McSlimeItems.SR2_SAND_ITEM.get());
                        out.accept(McSlimeItems.GORDO_GEYSER_ITEM.get());
                        out.accept(McSlimeItems.GUIDE_BEACON_ITEM.get());
                        out.accept(McSlimeItems.MAP_DATA_NODE_ITEM.get());
                        out.accept(McSlimeItems.REDWOOD_LOG_ITEM.get());
                        out.accept(McSlimeItems.REDWOOD_LEAVES_ITEM.get());
                        out.accept(McSlimeItems.AURORA_PINE_LOG_ITEM.get());
                        out.accept(McSlimeItems.AURORA_PINE_LEAVES_ITEM.get());
                        out.accept(McSlimeItems.AURORA_FLOWER_ITEM.get());
                        out.accept(McSlimeItems.STARLIGHT_GLOW_SHROOM_BLUE_ITEM.get());
                        out.accept(McSlimeItems.STARLIGHT_GLOW_SHROOM_PINK_ITEM.get());
                        out.accept(McSlimeItems.STAR_BLOOM_FLOWER_ITEM.get());
                        out.accept(McSlimeItems.EMBER_SPIKE_FLOWER_ITEM.get());
                        out.accept(McSlimeItems.GIANT_LILYPAD_ITEM.get());
                        out.accept(McSlimeItems.LABYRINTH_DARK_BRICK_ITEM.get());
                        out.accept(McSlimeItems.LABYRINTH_STONE_BRICK_ITEM.get());
                        out.accept(McSlimeItems.LABYRINTH_PALE_BRICK_ITEM.get());
                        out.accept(McSlimeItems.GILDED_LABYRINTH_BRICK_ITEM.get());
                        out.accept(McSlimeItems.LABYRINTH_VOID_CRACK_ITEM.get());
                        out.accept(McSlimeItems.UNSTABLE_PRISMA_MATTER.get());
                        out.accept(McSlimeItems.PRISMA_PLORT.get());
                        out.accept(McSlimeItems.NULLIFIER_MATRIX.get());
                        out.accept(McSlimeItems.NULLIFIER.get());
                        out.accept(McSlimeItems.LIGHT_SOURCE_ITEM.get());
                        out.accept(McSlimeItems.RADIANT_PROJECTOR_ITEM.get());
                        out.accept(McSlimeItems.LIGHT_ORB_ITEM.get());
                        out.accept(McSlimeItems.STABILIZING_GATE_ITEM.get());
                        out.accept(McSlimeItems.UNSTABLE_WALL_ITEM.get());
                        out.accept(McSlimeItems.HARMONIZER_GOLD_ITEM.get());
                        out.accept(McSlimeItems.HARMONIZER_BLUE_ITEM.get());
                        out.accept(McSlimeItems.HARMONIZER_RED_ITEM.get());
                        out.accept(McSlimeItems.HARMONIZER_VIOLET_ITEM.get());
                        out.accept(McSlimeItems.HARMONIZER_EMERALD_ITEM.get());
                        out.accept(McSlimeItems.ENERGY_CONDUIT_ITEM.get());
                        out.accept(McSlimeItems.TARR_GROWTH_ITEM.get());
                        out.accept(McSlimeItems.PRISMA_CORE_CONSOLE_ITEM.get());
                        out.accept(McSlimeItems.PRISMA_CORE_TROPHY_ITEM.get());
                        out.accept(McSlimeItems.SHADOW_SUNDIAL_DOOR_ITEM.get());
                        // Favorite Slime Toys
                        McSlimeItems.getAllToyItems().forEach(t -> out.accept(t.get()));
                        // Spawn Eggs
                        out.accept(McSlimeItems.PINK_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.HONEY_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.PUDDLE_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.TABBY_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.ROCK_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.PHOSPHOR_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.COTTON_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.ANGLER_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.BATTY_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.FLUTTER_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.RINGTAIL_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.BOOM_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.RAD_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.CRYSTAL_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.HUNTER_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.FIRE_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.QUANTUM_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.DERVISH_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.TANGLE_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.MOSAIC_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.SABER_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.YOLKY_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.TWIN_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.SLOOMBER_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.SHADOW_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.HYPER_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.GOLD_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.LUCKY_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.TARR_SLIME_SPAWN_EGG.get());
                        out.accept(McSlimeItems.HEN_HEN_SPAWN_EGG.get());
                        out.accept(McSlimeItems.ROOSTRO_SPAWN_EGG.get());
                        out.accept(McSlimeItems.CHICKADOO_SPAWN_EGG.get());
                        McSlimeItems.CHICKEN_SPAWN_EGGS.values().forEach(egg -> out.accept(egg.get()));
                    }).build());

    private McSlimeCreativeTabs() {}
}
