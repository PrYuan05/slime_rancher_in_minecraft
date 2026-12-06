package com.pryuan.mcslime.slime;

import java.util.Locale;

/**
 * Data-driven Slime Rancher 2 species definitions.
 * Adding new species in Phase 2-4 requires only registering an entry here plus its assets & behaviors.
 */
public enum SlimeSpecies {
    PINK(
            "pink",
            SlimeDiet.OMNIVORE,
            null,
            "beach_ball",
            "pink_plort",
            true,
            false,
            0xFF82B9,
            0xFF5AA0,
            0xFFB9F5,
            ModelFeature.NONE,
            LargoTraitSlot.of(),
            2000,
            2,
            "librarian"
    ),
    HONEY(
            "honey",
            SlimeDiet.FRUIT,
            "mint_mango",
            "buzzy_bee",
            "honey_plort",
            true,
            false,
            0xF5A523,
            0xE17D0F,
            0xE6B4FF,
            ModelFeature.HONEYCOMB_CROWN,
            LargoTraitSlot.of(LargoTraitSlot.CROWN),
            1500,
            9,
            "farmer"
    ),
    PUDDLE(
            "puddle",
            SlimeDiet.WATER,
            null,
            "rubber_ducky",
            "puddle_plort",
            false,
            true,
            0x55CDFF,
            0x2DA5EB,
            0x7DFFE1,
            ModelFeature.PUDDLE_FLAT,
            LargoTraitSlot.of(),
            75,
            9,
            "fisherman"
    ),
    TABBY(
            "tabby",
            SlimeDiet.MEAT,
            "stony_hen",
            "yarn_ball",
            "tabby_plort",
            true,
            false,
            0xA5ACAD,
            0x6C7172,
            0xD6E4FF,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.EARS, LargoTraitSlot.TAIL, LargoTraitSlot.PATTERN, LargoTraitSlot.FACE),
            1500,
            4,
            "butcher"
    ),
    ROCK(
            "rock",
            SlimeDiet.VEGGIE,
            "heart_beet",
            "big_rock",
            "rock_plort",
            true,
            false,
            0x2F5CCD,
            0x162787,
            0x8CE8FF,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.CROWN, LargoTraitSlot.BASE, LargoTraitSlot.FACE),
            1500,
            4,
            "mason"
    ),
    PHOSPHOR(
            "phosphor",
            SlimeDiet.FRUIT,
            "cuberry",
            "night_light",
            "phosphor_plort",
            true,
            false,
            0x5D62EB,
            0xF3E2B8,
            0xFFF0B8,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.ANTENNAE, LargoTraitSlot.WINGS, LargoTraitSlot.CORE, LargoTraitSlot.AURA),
            1500,
            4,
            "cleric"
    ),
    COTTON(
            "cotton",
            SlimeDiet.VEGGIE,
            "water_lettuce",
            "bouncy_ball",
            "cotton_plort",
            true,
            false,
            0xE6CAA1,   // 暖米色（同身體貼圖）
            0xA26C2E,
            0xFFE8B8,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.EARS, LargoTraitSlot.TAIL, LargoTraitSlot.FACE),
            1500,
            3,
            "farmer"
    ),
    ANGLER(
            "angler",
            SlimeDiet.MEAT,
            "sea_hen",
            "pufferfish",
            "angler_plort",
            true,
            false,
            0x1D9CF3,
            0x084EA1,
            0x7EE4FF,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.ANTENNAE, LargoTraitSlot.CROWN, LargoTraitSlot.TAIL, LargoTraitSlot.BASE, LargoTraitSlot.FACE),
            1200,
            4,
            "fisherman"
    ),
    BATTY(
            "batty",
            SlimeDiet.FRUIT,
            "pomegranite",
            "full_moon",
            "batty_plort",
            true,
            false,
            0x5F19BF,
            0x2A087E,
            0xFF6B7D,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.EARS, LargoTraitSlot.WINGS, LargoTraitSlot.FACE),
            1200,
            4,
            "cleric"
    ),
    FLUTTER(
            "flutter",
            SlimeDiet.FRUIT,
            "moondew_nectar",
            "glow_worm",
            "flutter_plort",
            true,
            false,
            0xF34A22,
            0x9E120C,
            0xFFD06B,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.ANTENNAE, LargoTraitSlot.WINGS, LargoTraitSlot.PATTERN),
            1000,
            4,
            "farmer"
    ),
    RINGTAIL(
            "ringtail",
            SlimeDiet.OMNIVORE,
            null,
            "trash_can",
            "ringtail_plort",
            true,
            false,
            0x946247,
            0x5A3426,
            0xE0B892,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.EARS, LargoTraitSlot.TAIL, LargoTraitSlot.FACE, LargoTraitSlot.PATTERN),
            1000,
            5,
            "butcher"
    ),
    BOOM(
            "boom",
            SlimeDiet.MEAT,
            "briar_hen",
            "bomb_ball",
            "boom_plort",
            true,
            false,
            0xF61E21,
            0xA2081F,
            0xFFDF5C,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.PATTERN, LargoTraitSlot.FACE, LargoTraitSlot.AURA),
            1100,
            9,
            "weaponsmith"
    ),
    RAD(
            "rad",
            SlimeDiet.VEGGIE,
            "oca_oca",
            "power_cell",
            "rad_plort",
            true,
            false,
            0x17BF18,
            0x067E17,
            0x5AFF9C,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.PATTERN, LargoTraitSlot.CORE, LargoTraitSlot.AURA, LargoTraitSlot.FACE),
            1100,
            9,
            "cleric"
    ),
    CRYSTAL(
            "crystal",
            SlimeDiet.VEGGIE,
            "odd_onion",
            "crystal_ball",
            "crystal_plort",
            true,
            false,
            0x3828D4,
            0x12107A,
            0x5DCBC7,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.CROWN, LargoTraitSlot.BASE, LargoTraitSlot.AURA),
            1000,
            12,
            "mason"
    ),
    HUNTER(
            "hunter",
            SlimeDiet.MEAT,
            "roostro",
            "stuffed_chicken",
            "hunter_plort",
            true,
            false,
            0x946459,
            0x5A3431,
            0xE8D45E,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.EARS, LargoTraitSlot.TAIL, LargoTraitSlot.FACE, LargoTraitSlot.AURA),
            1000,
            12,
            "butcher"
    ),
    FIRE(
            "fire",
            SlimeDiet.ASH,
            null,
            "charcoal_brick",
            "fire_plort",
            false,
            false,
            0xF61E21,
            0xF7780D,
            0xFDD059,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.CROWN, LargoTraitSlot.AURA),
            1000,
            9,
            "toolsmith"
    ),
    QUANTUM(
            "quantum",
            SlimeDiet.FRUIT,
            "phase_lemon",
            "puzzle_cube",
            "quantum_plort",
            true,
            false,
            0xEAC41C,
            0xAF6D1C,
            0xFFF772,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.BASE, LargoTraitSlot.PATTERN, LargoTraitSlot.AURA),
            1000,
            12,
            "cleric"
    ),
    DERVISH(
            "dervish",
            SlimeDiet.FRUIT,
            "prickle_pear",
            "gyro_top",
            "dervish_plort",
            true,
            false,
            0xAB4DBF,
            0x573C5D,
            0x8B86A9,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.BELT, LargoTraitSlot.PATTERN),
            1000,
            15,
            "cartographer"
    ),
    TANGLE(
            "tangle",
            SlimeDiet.MEAT,
            "painted_hen",
            "sol_mate",
            "tangle_plort",
            true,
            false,
            0x1ADA83,
            0x358752,
            0xF3C635,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.CROWN, LargoTraitSlot.FACE),
            1000,
            6,
            "farmer"
    ),
    MOSAIC(
            "mosaic",
            SlimeDiet.VEGGIE,
            "silver_parsnip",
            "disco_ball",
            "mosaic_plort",
            true,
            false,
            0x1B6BBF,
            0x2F308C,
            0x65E58A,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.PATTERN, LargoTraitSlot.AURA),
            1000,
            15,
            "mason"
    ),
    SABER(
            "saber",
            SlimeDiet.MEAT,
            "thundercluck",
            "stego_buddy",
            "saber_plort",
            true,
            false,
            0xD2A26D,
            0x9C6F44,
            0xF4E6CC,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.FACE, LargoTraitSlot.PATTERN),
            1000,
            12,
            "leatherworker"
    ),
    YOLKY(
            "yolky",
            SlimeDiet.NONE,
            null,
            "happy_plush_bread_loaf",
            "yolky_plort",
            false,
            false,
            0xFAA81E,
            0xFFE680,
            0xFFF3CB,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.BASE, LargoTraitSlot.CORE),
            1000,
            6,
            "farmer"
    ),
    TWIN(
            "twin",
            SlimeDiet.FRUIT,
            "polaricherry",
            "spinner_toy",
            "twin_plort",
            true,
            false,
            0xFA7FB0,   // 遊戲內的半透明粉紅
            0x3FA8E8,
            0x78D2F7,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.PATTERN, LargoTraitSlot.AURA),
            1000,
            10,
            "cleric"
    ),
    SLOOMBER(
            "sloomber",
            SlimeDiet.MEAT,
            "candied_hen",
            "stuffed_sheep",
            "sloomber_plort",
            true,
            false,
            0xD497FF,
            0x99B5FF,
            0xEFCBFF,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.BASE, LargoTraitSlot.PATTERN, LargoTraitSlot.AURA),
            1000,
            10,
            "librarian"
    ),
    /** SR2 Shadow: near-black, slightly translucent, white eyes; eats nothing, flees, vanishes in a swirl. */
    SHADOW(
            "shadow",
            SlimeDiet.NONE,
            null,
            null,
            "shadow_plort",
            false,
            false,
            0x1C162C,
            0x08060F,
            0x8C7EB4,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.BASE, LargoTraitSlot.AURA),
            1000,
            14,
            "cleric"
    ),
    /** SR2 Hyper: docile veggie eater that dashes about; favourite Turbo Tater, toy Rocket Ship. */
    HYPER(
            "hyper",
            SlimeDiet.VEGGIE,
            "turbo_tater",
            "rocket_ship",
            "hyper_plort",
            true,
            false,
            0xF5801E,
            0xE8560E,
            0xFFE84A,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.TAIL, LargoTraitSlot.AURA),
            1000,
            12,
            "farmer"
    ),
    /** SR2 Gold: rare, eats nothing, flees and vanishes; any item that hits it knocks loose a Gold Plort. */
    GOLD(
            "gold",
            SlimeDiet.NONE,
            null,
            null,
            "gold_plort",
            false,
            false,
            0xF0A81A,
            0xD47A12,
            0xFFE070,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.BASE),
            1000,
            60,
            "armorer"
    ),
    /** SR2 Lucky: rare grey cat slime with a coin on its head; eats meat and bursts into emeralds, makes no plort. */
    LUCKY(
            "lucky",
            SlimeDiet.MEAT,
            null,
            null,
            null,
            false,
            false,
            0xCACBCF,
            0x9EA0A6,
            0xFFD24A,
            ModelFeature.NONE,
            LargoTraitSlot.of(LargoTraitSlot.EARS),
            1000,
            0,
            "cleric"
    );

    public enum ModelFeature {
        NONE,
        HONEYCOMB_CROWN,
        PUDDLE_FLAT
    }

    private final String id;
    private final SlimeDiet diet;
    private final String favoriteFoodId;
    private final String favoriteToyId;
    private final String plortId;
    private final boolean canLargo;
    private final boolean waterDependent;
    private final int outerColor;
    private final int innerColor;
    private final int radiantColor;
    private final ModelFeature modelFeature;
    private final java.util.Set<LargoTraitSlot> traitSlots;
    private final int radiantShuffleBagSize;
    private final int baseEmeraldPrice;
    private final String buyerProfession;

    SlimeSpecies(
            String id,
            SlimeDiet diet,
            String favoriteFoodId,
            String favoriteToyId,
            String plortId,
            boolean canLargo,
            boolean waterDependent,
            int outerColor,
            int innerColor,
            int radiantColor,
            ModelFeature modelFeature,
            java.util.Set<LargoTraitSlot> traitSlots,
            int radiantShuffleBagSize,
            int baseEmeraldPrice,
            String buyerProfession
    ) {
        this.id = id;
        this.diet = diet;
        this.favoriteFoodId = favoriteFoodId;
        this.favoriteToyId = favoriteToyId;
        this.plortId = plortId;
        this.canLargo = canLargo;
        this.waterDependent = waterDependent;
        this.outerColor = outerColor;
        this.innerColor = innerColor;
        this.radiantColor = radiantColor;
        this.modelFeature = modelFeature;
        this.traitSlots = traitSlots;
        this.radiantShuffleBagSize = radiantShuffleBagSize;
        this.baseEmeraldPrice = baseEmeraldPrice;
        this.buyerProfession = buyerProfession;
    }

    public String getId() { return id; }
    public SlimeDiet getDiet() { return diet; }
    public String getFavoriteFoodId() { return favoriteFoodId; }
    public String getFavoriteToyId() { return favoriteToyId; }
    public String getPlortId() { return plortId; }
    public boolean canLargo() { return canLargo; }
    public boolean isWaterDependent() { return waterDependent; }
    public int getOuterColor() { return outerColor; }
    public int getInnerColor() { return innerColor; }
    public int getRadiantColor() { return radiantColor; }
    public ModelFeature getModelFeature() { return modelFeature; }
    public java.util.Set<LargoTraitSlot> getTraitSlots() { return traitSlots; }
    public int getRadiantShuffleBagSize() { return radiantShuffleBagSize; }
    public int getBaseEmeraldPrice() { return baseEmeraldPrice; }
    public String getBuyerProfession() { return buyerProfession; }
    public boolean hasPlort() { return plortId != null; }

    /** Rare wild slimes (Gold, Lucky): can't be vacuumed, eaten by Tarr, or turned into Largos. */
    public boolean isRareWild() { return this == GOLD || this == LUCKY; }

    /** Species whose plorts are traded on the market (everything except Lucky, which makes none). */
    public static java.util.List<SlimeSpecies> sellable() {
        java.util.List<SlimeSpecies> out = new java.util.ArrayList<>();
        for (SlimeSpecies sp : values()) if (sp.hasPlort()) out.add(sp);
        return out;
    }

    public boolean isFavoriteFood(String foodPath) {
        return favoriteFoodId != null && favoriteFoodId.equals(foodPath);
    }

    public boolean isFavoriteToy(String toyPath) {
        return favoriteToyId != null && favoriteToyId.equals(toyPath);
    }

    /**
     * Checks if two pure species can combine into a Largo hybrid.
     * Universal SR2 rule: ALL slimes can fuse into Largos EXCEPT Puddle (water) and future Fire (lava).
     */
    public static boolean canFormLargo(SlimeSpecies a, SlimeSpecies b) {
        return a != null && b != null && a != b && a.canLargo && b.canLargo;
    }

    public static SlimeSpecies byId(String id) {
        if (id == null) return PINK;
        String lower = id.toLowerCase(Locale.ROOT);
        for (SlimeSpecies species : values()) {
            if (species.id.equals(lower)) {
                return species;
            }
        }
        return PINK;
    }

    public static SlimeSpecies byPlortId(String plortPath) {
        if (plortPath == null) return null;
        for (SlimeSpecies species : values()) {
            if (plortPath.equals(species.plortId)) {
                return species;
            }
        }
        return null;
    }
}
