package com.pryuan.mcslime.slime;

import java.util.Map;

/**
 * Strict Slime Rancher 2 food registry lookup.
 * Ensures every slime strictly obeys SR2 dietary rules (no vanilla apples/bread/etc. bypassing SR2 crops/chickens).
 */
public final class SlimeFoodRegistry {
    private static final Map<String, SlimeDiet> ITEM_FOOD_DIETS = Map.of(
            "pogofruit", SlimeDiet.FRUIT,
            "mint_mango", SlimeDiet.FRUIT,
            "slime_carrot", SlimeDiet.VEGGIE,
            "water_lettuce", SlimeDiet.VEGGIE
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

    public static boolean isSlimeEdibleItem(SlimeDiet slimeDiet, String namespace, String path) {
        SlimeDiet foodCat = getFoodCategory(namespace, path);
        return foodCat != null && slimeDiet.acceptsFoodCategory(foodCat);
    }
}
