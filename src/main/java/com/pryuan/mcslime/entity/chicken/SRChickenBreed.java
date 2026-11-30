package com.pryuan.mcslime.entity.chicken;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Slime Rancher 2 chicken breeds. Each breed has a hen variant, an optional rooster variant and an
 * optional chick variant (variant ids are also the entity / texture names).
 * Breeds differ in beak, comb, face (expression) and plumage; the body is the vanilla 26.3 chicken.
 */
public enum SRChickenBreed {
    HEN_HEN("hen_hen", "roostro", "chickadoo"),
    STONY("stony_hen", null, "stony_chick"),
    SEA("sea_hen", null, "sea_chick"),
    BRIAR("briar_hen", null, "briar_chick"),
    PAINTED("painted_hen", null, "painted_chick"),
    CANDIED("candied_hen", null, "candied_chick"),
    THUNDER("thundercluck", null, "thunder_chick"),
    ELDER("elder_hen", "elder_roostro", null);

    public enum Stage { HEN, ROOSTER, CHICK }

    public final String hen;
    public final String rooster;
    public final String chick;

    SRChickenBreed(String hen, String rooster, String chick) {
        this.hen = hen;
        this.rooster = rooster;
        this.chick = chick;
    }

    private static final Map<String, SRChickenBreed> BY_VARIANT = new LinkedHashMap<>();
    private static final Map<String, Stage> STAGE = new LinkedHashMap<>();

    static {
        for (SRChickenBreed b : values()) {
            BY_VARIANT.put(b.hen, b);
            STAGE.put(b.hen, Stage.HEN);
            if (b.rooster != null) { BY_VARIANT.put(b.rooster, b); STAGE.put(b.rooster, Stage.ROOSTER); }
            if (b.chick != null) { BY_VARIANT.put(b.chick, b); STAGE.put(b.chick, Stage.CHICK); }
        }
    }

    public static SRChickenBreed of(String variant) {
        return BY_VARIANT.getOrDefault(variant, HEN_HEN);
    }

    public static Stage stageOf(String variant) {
        return STAGE.getOrDefault(variant, Stage.HEN);
    }

    /** All variant ids in display order (hen, rooster, chick per breed). */
    public static List<String> allVariants() {
        return Collections.unmodifiableList(new ArrayList<>(BY_VARIANT.keySet()));
    }

    /** Adult (hen + rooster) variant ids; each has its own model layer. */
    public static List<String> adultVariants() {
        List<String> out = new ArrayList<>();
        for (String v : BY_VARIANT.keySet()) if (STAGE.get(v) != Stage.CHICK) out.add(v);
        return out;
    }
}
