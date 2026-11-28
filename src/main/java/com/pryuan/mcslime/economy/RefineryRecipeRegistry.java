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
        VACPACK_COMPANION_WHISTLE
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
            new RefineryRecipe("air_net_projector", "Air Net Projector", 15,
                    mapOf("mcslime:pink_plort", 8, "mcslime:honey_plort", 4),
                    RewardType.ITEM, "mcslime:air_net_projector", 1),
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
            new RefineryRecipe("hydro_bubble", "Hydro Bubble (Puddle Land Travel)", 24,
                    mapOf("mcslime:puddle_plort", 8, "mcslime:honey_plort", 4),
                    RewardType.ITEM, "mcslime:accessory_hydro_bubble", 1),
            new RefineryRecipe("ribbon_bow", "Cute Ribbon Bow", 6,
                    mapOf("mcslime:pink_plort", 4),
                    RewardType.ITEM, "mcslime:accessory_ribbon_bow", 1),
            new RefineryRecipe("mini_crown", "Mini Crown", 20,
                    mapOf("mcslime:honey_plort", 8, "mcslime:pink_plort", 6),
                    RewardType.ITEM, "mcslime:accessory_mini_crown", 1)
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
