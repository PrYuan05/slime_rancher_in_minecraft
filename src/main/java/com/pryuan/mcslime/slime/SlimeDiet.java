package com.pryuan.mcslime.slime;

/**
 * Strict Slime Rancher 2 diet categories.
 */
public enum SlimeDiet {
    OMNIVORE("omnivore"),
    FRUIT("fruit"),
    VEGGIE("veggie"),
    MEAT("meat"),
    WATER("water"),
    ASH("ash"),
    NECTAR("nectar"),
    /** Shadow slimes eat nothing; they only drop plorts when struck by an item. */
    NONE("none");

    private final String id;

    SlimeDiet(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    /**
     * Checks whether a food belonging to {@code foodCategory} satisfies this slime's strict diet.
     * Per Slime Rancher 2 rules, OMNIVORE accepts FRUIT, VEGGIE, and MEAT (never WATER, ASH, or NECTAR).
     */
    public boolean acceptsFoodCategory(SlimeDiet foodCategory) {
        if (foodCategory == null) {
            return false;
        }
        if (this == OMNIVORE) {
            return foodCategory == FRUIT || foodCategory == VEGGIE || foodCategory == MEAT;
        }
        return this == foodCategory;
    }
}
