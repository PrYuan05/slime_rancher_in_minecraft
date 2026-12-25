package com.pryuan.mcslime.slime;

import java.util.List;
import java.util.Map;

/**
 * Strict Slime Rancher 2 food registry lookup.
 * Ensures every slime strictly obeys SR2 dietary rules (no vanilla apples/bread/etc. bypassing SR2 crops/chickens).
 */
public final class SlimeFoodRegistry {
    private static final Map<String, SlimeDiet> ITEM_FOOD_DIETS = Map.ofEntries(
            Map.entry("pogofruit", SlimeDiet.FRUIT),
            Map.entry("mint_mango", SlimeDiet.FRUIT),
            Map.entry("cuberry", SlimeDiet.FRUIT),
            Map.entry("phase_lemon", SlimeDiet.FRUIT),
            Map.entry("polaricherry", SlimeDiet.FRUIT),
            Map.entry("pomegranite", SlimeDiet.FRUIT),
            Map.entry("prickle_pear", SlimeDiet.FRUIT),
            Map.entry("kookadoba", SlimeDiet.FRUIT),
            Map.entry("slime_carrot", SlimeDiet.VEGGIE),
            Map.entry("water_lettuce", SlimeDiet.VEGGIE),
            Map.entry("heart_beet", SlimeDiet.VEGGIE),
            Map.entry("oca_oca", SlimeDiet.VEGGIE),
            Map.entry("odd_onion", SlimeDiet.VEGGIE),
            Map.entry("silver_parsnip", SlimeDiet.VEGGIE),
            Map.entry("gilded_ginger", SlimeDiet.VEGGIE),
            Map.entry("turbo_tater", SlimeDiet.VEGGIE),
            Map.entry("moondew_nectar", SlimeDiet.NECTAR),
            Map.entry("ash", SlimeDiet.ASH)
    );

    private SlimeFoodRegistry() {}

    /**
     * Returns the strict SR2 diet category for an item path in the {@code mcslime} namespace,
     * or {@code null} if the item is not a valid SR2 slime food.
     */
    public static SlimeDiet getFoodCategory(String namespace, String path) {
        if (!"mcslime".equals(namespace)) {
            return null;
        }
        return ITEM_FOOD_DIETS.get(path);
    }

    /** The item paths of all slime foods in the {@code mcslime} namespace, by name. */
    public static List<String> foodPaths() {
        return ITEM_FOOD_DIETS.keySet().stream().sorted().toList();
    }

    public static boolean isSlimeEdibleItem(SlimeDiet slimeDiet, String namespace, String path) {
        SlimeDiet foodCat = getFoodCategory(namespace, path);
        return foodCat != null && slimeDiet.acceptsFoodCategory(foodCat);
    }
}
