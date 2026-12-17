package com.pryuan.mcslime.economy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-driven catalog of Interactive Refinery recipes.
 * Every craft consumes both Refinery stored materials (Plorts + vanilla resources) AND Emerald Pouch currency!
 */
public final class RefineryRecipeRegistry {
    public enum RewardType {
        ITEM,
        VACPACK_TANK_UPGRADE,
        VACPACK_WATER_TANK,
        VACPACK_JETPACK,
        VACPACK_PULSE_WAVE,
        VACPACK_COMPANION_WHISTLE,
        VACPACK_HEART_MODULE,
        VACPACK_REGENERATOR,
        VACPACK_DASH_BOOTS,
        VACPACK_EXTRA_TANK
    }

    public record RefineryRecipe(
            String id,
            String displayName,
            int emeraldCost,
            Map<String, Integer> requiredMaterials,
            RewardType rewardType,
            String rewardItemId,
            int rewardCount
    ) {
        public boolean canCraft(Map<String, Integer> storedMaterials, long emeraldBalance) {
            if (emeraldBalance < emeraldCost) return false;
            for (var entry : requiredMaterials.entrySet()) {
                if (storedMaterials.getOrDefault(entry.getKey(), 0) < entry.getValue()) {
                    return false;
                }
            }
            return true;
        }

        public boolean consume(Map<String, Integer> storedMaterials, EmeraldPouchModel pouch) {
            if (!canCraft(storedMaterials, pouch.getBalance())) return false;
            if (!pouch.spend(emeraldCost)) return false;
            for (var entry : requiredMaterials.entrySet()) {
                int left = storedMaterials.getOrDefault(entry.getKey(), 0) - entry.getValue();
                if (left <= 0) {
                    storedMaterials.remove(entry.getKey());
                } else {
                    storedMaterials.put(entry.getKey(), left);
                }
            }
            return true;
        }
    }

    private static final List<RefineryRecipe> RECIPES = List.of(
            // Vacpack Upgrades
            new RefineryRecipe("vac_water_tank", "Vacpack Water Tank", 12,
                    mapOf("mcslime:pink_plort", 6, "mcslime:puddle_plort", 4),
                    RewardType.VACPACK_WATER_TANK, "", 1),
            new RefineryRecipe("vac_tank_booster", "Vacpack Tank Booster", 20,
                    mapOf("mcslime:pink_plort", 10, "mcslime:honey_plort", 6),
                    RewardType.VACPACK_TANK_UPGRADE, "", 1),
            new RefineryRecipe("vac_jetpack", "Vacpack Jetpack", 35,
                    mapOf("mcslime:pink_plort", 12, "mcslime:honey_plort", 10, "mcslime:puddle_plort", 6),
                    RewardType.VACPACK_JETPACK, "", 1),
            new RefineryRecipe("vac_pulse_wave", "Vacpack Pulse Wave", 18,
                    mapOf("mcslime:pink_plort", 8, "mcslime:puddle_plort", 4),
                    RewardType.VACPACK_PULSE_WAVE, "", 1),
            new RefineryRecipe("vac_heart_module", "Heart Module (+2 Hearts)", 22,
                    mapOf("mcslime:pink_plort", 8, "mcslime:rock_plort", 6, "mcslime:cotton_plort", 4),
                    RewardType.VACPACK_HEART_MODULE, "", 1),
            new RefineryRecipe("vac_regenerator", "Regenerator (Auto-Heal)", 28,
                    mapOf("mcslime:honey_plort", 8, "mcslime:phosphor_plort", 6, "mcslime:flutter_plort", 4),
                    RewardType.VACPACK_REGENERATOR, "", 1),
            new RefineryRecipe("vac_dash_boots", "Dash Boots (+15% Speed)", 26,
                    mapOf("mcslime:tabby_plort", 8, "mcslime:cotton_plort", 6, "mcslime:dervish_plort", 4),
                    RewardType.VACPACK_DASH_BOOTS, "", 1),
            new RefineryRecipe("vac_extra_tank", "Extra Tank (+1 Vac Slot)", 32,
                    mapOf("mcslime:pink_plort", 12, "mcslime:angler_plort", 6, "mcslime:crystal_plort", 4),
                    RewardType.VACPACK_EXTRA_TANK, "", 1),

            // SR2 Science Gadgets (M2)
            new RefineryRecipe("slime_bait", "Slime Bait", 14,
                    mapOf("mcslime:pink_plort", 6, "mcslime:honey_plort", 4),
                    RewardType.ITEM, "mcslime:slime_bait", 1),
            new RefineryRecipe("hydro_turret", "Hydro Turret", 24,
                    mapOf("mcslime:puddle_plort", 8, "mcslime:rock_plort", 6),
                    RewardType.ITEM, "mcslime:hydro_turret", 1),
            new RefineryRecipe("teleporter", "Linked Teleporter x2", 45,
                    mapOf("mcslime:quantum_plort", 6, "mcslime:phosphor_plort", 8, "mcslime:crystal_plort", 4),
                    RewardType.ITEM, "mcslime:teleporter", 2),
            new RefineryRecipe("market_link", "Market Link", 30,
                    mapOf("mcslime:pink_plort", 10, "mcslime:honey_plort", 8, "mcslime:tabby_plort", 6),
                    RewardType.ITEM, "mcslime:market_link", 1),
            new RefineryRecipe("refinery_link", "Refinery Link", 30,
                    mapOf("mcslime:rock_plort", 10, "mcslime:phosphor_plort", 8, "mcslime:boom_plort", 4),
                    RewardType.ITEM, "mcslime:refinery_link", 1),

            // Modular Dynamic-Zoning Ranch Devices
            new RefineryRecipe("ranch_zoning_tool", "Ranch Zoning Wrench", 6,
                    mapOf("mcslime:pink_plort", 4),
                    RewardType.ITEM, "mcslime:ranch_zoning_tool", 1),
            new RefineryRecipe("sprinkler", "Ranch Sprinkler", 10,
                    mapOf("mcslime:puddle_plort", 4, "mcslime:pink_plort", 4),
                    RewardType.ITEM, "mcslime:sprinkler", 1),
            new RefineryRecipe("nutrient_soil", "Nutrient Soil x4", 8,
                    mapOf("mcslime:honey_plort", 3, "mcslime:pink_plort", 4),
                    RewardType.ITEM, "mcslime:nutrient_soil", 4),
            new RefineryRecipe("plort_collector", "Plort Collector", 16,
                    mapOf("mcslime:pink_plort", 8, "mcslime:honey_plort", 6),
                    RewardType.ITEM, "mcslime:plort_collector", 1),
            new RefineryRecipe("auto_feeder", "Auto-Feeder", 14,
                    mapOf("mcslime:pink_plort", 6, "mcslime:honey_plort", 6),
                    RewardType.ITEM, "mcslime:auto_feeder", 1),
            new RefineryRecipe("slime_music_box", "Slime Music Box", 12,
                    mapOf("mcslime:pink_plort", 6, "mcslime:honey_plort", 4),
                    RewardType.ITEM, "mcslime:slime_music_box", 1),

            // Favorite Toys & Pet Accessories
            new RefineryRecipe("beach_ball", "Beach Ball (Pink Fav)", 8,
                    mapOf("mcslime:pink_plort", 5),
                    RewardType.ITEM, "mcslime:beach_ball", 1),
            new RefineryRecipe("buzzy_bee", "Buzzy Bee (Honey Fav)", 12,
                    mapOf("mcslime:honey_plort", 5),
                    RewardType.ITEM, "mcslime:buzzy_bee", 1),
            new RefineryRecipe("rubber_ducky", "Rubber Ducky (Puddle Fav)", 15,
                    mapOf("mcslime:puddle_plort", 5),
                    RewardType.ITEM, "mcslime:rubber_ducky", 1),
            new RefineryRecipe("yarn_ball", "Yarn Ball (Tabby Fav)", 10,
                    mapOf("mcslime:tabby_plort", 5),
                    RewardType.ITEM, "mcslime:yarn_ball", 1),
            new RefineryRecipe("big_rock", "Big Rock (Rock Fav)", 10,
                    mapOf("mcslime:rock_plort", 5),
                    RewardType.ITEM, "mcslime:big_rock", 1),
            new RefineryRecipe("night_light", "Night Light (Phosphor Fav)", 12,
                    mapOf("mcslime:phosphor_plort", 5),
                    RewardType.ITEM, "mcslime:night_light", 1),
            new RefineryRecipe("bouncy_ball", "Bouncy Ball (Cotton Fav)", 10,
                    mapOf("mcslime:cotton_plort", 5),
                    RewardType.ITEM, "mcslime:bouncy_ball", 1),
            new RefineryRecipe("pufferfish", "Pufferfish (Angler Fav)", 16,
                    mapOf("mcslime:angler_plort", 5),
                    RewardType.ITEM, "mcslime:pufferfish", 1),
            new RefineryRecipe("full_moon", "Full Moon (Batty Fav)", 14,
                    mapOf("mcslime:batty_plort", 5),
                    RewardType.ITEM, "mcslime:full_moon", 1),
            new RefineryRecipe("glow_worm", "Glow Worm (Flutter Fav)", 18,
                    mapOf("mcslime:flutter_plort", 5),
                    RewardType.ITEM, "mcslime:glow_worm", 1),
            new RefineryRecipe("trash_can", "Trash Can (Ringtail Fav)", 14,
                    mapOf("mcslime:ringtail_plort", 5),
                    RewardType.ITEM, "mcslime:trash_can", 1),
            new RefineryRecipe("bomb_ball", "Bomb Ball (Boom Fav)", 16,
                    mapOf("mcslime:boom_plort", 5),
                    RewardType.ITEM, "mcslime:bomb_ball", 1),
            new RefineryRecipe("power_cell", "Power Cell (Rad Fav)", 16,
                    mapOf("mcslime:rad_plort", 5),
                    RewardType.ITEM, "mcslime:power_cell", 1),
            new RefineryRecipe("crystal_ball", "Crystal Ball (Crystal Fav)", 20,
                    mapOf("mcslime:crystal_plort", 5),
                    RewardType.ITEM, "mcslime:crystal_ball", 1),
            new RefineryRecipe("stuffed_chicken", "Stuffed Chicken (Hunter Fav)", 20,
                    mapOf("mcslime:hunter_plort", 5),
                    RewardType.ITEM, "mcslime:stuffed_chicken", 1),
            new RefineryRecipe("charcoal_brick", "Charcoal Brick (Fire Fav)", 18,
                    mapOf("mcslime:fire_plort", 5),
                    RewardType.ITEM, "mcslime:charcoal_brick", 1),
            new RefineryRecipe("puzzle_cube", "Puzzle Cube (Quantum Fav)", 24,
                    mapOf("mcslime:quantum_plort", 5),
                    RewardType.ITEM, "mcslime:puzzle_cube", 1),
            new RefineryRecipe("gyro_top", "Gyro Top (Dervish Fav)", 24,
                    mapOf("mcslime:dervish_plort", 5),
                    RewardType.ITEM, "mcslime:gyro_top", 1),
            new RefineryRecipe("sol_mate", "Sol Mate (Tangle Fav)", 24,
                    mapOf("mcslime:tangle_plort", 5),
                    RewardType.ITEM, "mcslime:sol_mate", 1),
            // SR2 sells it for 1000 Newbucks: our SR2-1000 toys cost 14-30 emeralds (emeraldCost, median about 20)
            // plus 5 of their favourite slime's plort; it has no favourite, so 5 + 5 of the two earliest plorts
            new RefineryRecipe("resource_detector", "Resource Detector", 20,
                    mapOf("mcslime:pink_plort", 5, "mcslime:rock_plort", 5),
                    RewardType.ITEM, "mcslime:resource_detector", 1),
            new RefineryRecipe("disco_ball", "Disco Ball (Mosaic Fav)", 26,
                    mapOf("mcslime:mosaic_plort", 5),
                    RewardType.ITEM, "mcslime:disco_ball", 1),
            new RefineryRecipe("stego_buddy", "Stego Buddy (Saber Fav)", 22,
                    mapOf("mcslime:saber_plort", 5),
                    RewardType.ITEM, "mcslime:stego_buddy", 1),
            new RefineryRecipe("happy_plush_bread_loaf", "Happy Plush Bread Loaf (Yolky Fav)", 22,
                    mapOf("mcslime:yolky_plort", 5),
                    RewardType.ITEM, "mcslime:happy_plush_bread_loaf", 1),
            new RefineryRecipe("spinner_toy", "Spinner Toy (Twin Fav)", 24,
                    mapOf("mcslime:twin_plort", 5),
                    RewardType.ITEM, "mcslime:spinner_toy", 1),
            new RefineryRecipe("stuffed_sheep", "Stuffed Sheep (Sloomber Fav)", 24,
                    mapOf("mcslime:sloomber_plort", 5),
                    RewardType.ITEM, "mcslime:stuffed_sheep", 1),
            new RefineryRecipe("rocket_ship", "Rocket Ship (Hyper Fav)", 30,
                    mapOf("mcslime:quantum_plort", 4, "mcslime:twin_plort", 4),
                    RewardType.ITEM, "mcslime:rocket_ship", 1),
            new RefineryRecipe("radiant_projector", "Radiant Projector", 18,
                    mapOf("mcslime:pink_plort", 6, "mcslime:crystal_plort", 6, "mcslime:radiant_ore", 4),
                    RewardType.ITEM, "mcslime:radiant_projector", 1),
            new RefineryRecipe("nullifier", "The Nullifier", 30,
                    mapOf("mcslime:prisma_plort", 3, "mcslime:nullifier_matrix", 1, "mcslime:radiant_ore", 4),
                    RewardType.ITEM, "mcslime:nullifier", 1),

            // Route A M2 (terrain session, append-only): exploration-resource recipes
            new RefineryRecipe("home_portal", "Home Portal Pair", 40,
                    mapOf("mcslime:jellystone", 8, "mcslime:radiant_ore", 6, "mcslime:drift_crystal", 4),
                    RewardType.ITEM, "mcslime:home_portal", 2),
            new RefineryRecipe("sea_fog_lamp", "Sea Fog Lamp", 20,
                    mapOf("mcslime:deep_brine", 6, "mcslime:aqua_glass", 4, "mcslime:perfect_snowflake", 2),
                    RewardType.ITEM, "mcslime:sea_fog_lamp", 1),
            new RefineryRecipe("jetpack_booster", "Jetpack Booster (24-block climb)", 45,
                    mapOf("mcslime:lava_dust", 8, "mcslime:primordy_oil", 4, "mcslime:sun_sap", 4, "mcslime:boom_plort", 6),
                    RewardType.ITEM, "mcslime:jetpack_booster", 1),

            // 光影 session: SR2's Grey Labyrinth Portal, locked until its blueprint is learned (RefineryBlueprints).
            // SR2 asks 5000 Newbucks + 20 Sloomber plorts, 10 Tangle plorts, 10 Magma Comb, 10 Black Indigonium; at
            // the toys' rate (SR2's 1000-Newbuck toys cost about 20 emeralds here) 5000 Newbucks is 100 emeralds
            new RefineryRecipe("grey_labyrinth_portal", "Grey Labyrinth Portal", 100,
                    mapOf("mcslime:sloomber_plort", 20, "mcslime:tangle_plort", 10, "mcslime:magma_comb", 10,
                            "mcslime:black_indigonium", 10),
                    RewardType.ITEM, "mcslime:grey_labyrinth_portal", 1)
    );

    private static Map<String, Integer> mapOf(Object... kv) {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], (Integer) kv[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    public static List<RefineryRecipe> getAll() {
        return RECIPES;
    }

    public static RefineryRecipe byId(String id) {
        for (RefineryRecipe r : RECIPES) {
            if (r.id().equals(id)) return r;
        }
        return null;
    }
}
