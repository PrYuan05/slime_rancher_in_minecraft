package com.pryuan.mcslime.slime;

/**
 * Wearable Fashion Pod accessories for pet slimes.
 * Hydro Bubble uniquely protects Puddle Slimes from evaporating on dry land during companion adventures!
 */
public enum FashionAccessory {
    NONE("none", false),
    RIBBON_BOW("ribbon_bow", false),
    SUNGLASSES("sunglasses", false),
    MINI_CROWN("mini_crown", false),
    FLOWER_CROWN("flower_crown", false),
    TOP_HAT("top_hat", false),
    HYDRO_BUBBLE("hydro_bubble", true);

    private final String id;
    private final boolean protectsPuddleOnLand;

    FashionAccessory(String id, boolean protectsPuddleOnLand) {
        this.id = id;
        this.protectsPuddleOnLand = protectsPuddleOnLand;
    }

    public String getId() {
        return id;
    }

    public boolean protectsPuddleOnLand() {
        return protectsPuddleOnLand;
    }

    public static FashionAccessory byId(String id) {
        for (FashionAccessory acc : values()) {
            if (acc.id.equals(id)) {
                return acc;
            }
        }
        return NONE;
    }
}
