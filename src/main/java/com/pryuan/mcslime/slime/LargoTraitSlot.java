package com.pryuan.mcslime.slime;

import java.util.EnumSet;
import java.util.Set;

/**
 * Modular 3D anatomical trait slots for the Composable Largo Fusion Engine (Stage 3.4+).
 * <p>
 * Every Largo-able slime species (all SR2 species EXCEPT Puddle &amp; Fire) declares which
 * non-overlapping 3D trait slots it contributes. When two species fuse into a Largo (1.85x scale),
 * the Largo inherits:
 * <ul>
 *   <li>Primary species deformable jelly body texture &amp; base palette</li>
 *   <li>Union of 3D anatomical traits from BOTH primary and secondary species (no slot conflicts)</li>
 *   <li>Blended glossy sheen, belly bounce light, and night rim halo incorporating secondary species</li>
 * </ul>
 * Future Batch 1-4 articulated bone traits (WINGS, EARS, TAIL, ANTENNA) can be driven by GeckoLib 5.5.7.
 */
public enum LargoTraitSlot {
    /** Top-of-head crown / cap (e.g., Honey 3-cell honeycomb crown, Crystal crown). */
    CROWN,
    /** Articulated ears (future: Tabby cat ears, Cotton bunny ears, Batty ears, Hunter ears). */
    EARS,
    /** Articulated tail (future: Tabby striped tail, Cotton pom tail, Angler fin tail, Ringtail tail). */
    TAIL,
    /** Articulated wings (future: Phosphor wings, Batty wings, Flutter butterfly wings). */
    WINGS,
    /** Head antenna / lure (future: Phosphor antennae, Angler glowing lure, Flutter antennae). */
    ANTENNA,
    /** Dorsal spikes / shards (future: Rock spikes, Crystal shards). */
    BACK_SPINES,
    /** Facial markings / fangs (future: Tabby stripes, Hunter mask, Saber fangs). */
    FACE_EXTRAS,
    /** Ambient energy aura (future: Rad field, Dervish rings, Mosaic glitter). */
    AURA;

    /**
     * Resolves the combined set of 3D trait slots for a Largo fusion of two species.
     */
    public static EnumSet<LargoTraitSlot> combine(SlimeSpecies primary, SlimeSpecies secondary) {
        EnumSet<LargoTraitSlot> combined = EnumSet.noneOf(LargoTraitSlot.class);
        if (primary != null) {
            combined.addAll(primary.getTraitSlots());
        }
        if (secondary != null && secondary != primary) {
            combined.addAll(secondary.getTraitSlots());
        }
        return combined;
    }

    /**
     * Convenience helper for immutable species trait declarations.
     */
    public static Set<LargoTraitSlot> of(LargoTraitSlot... slots) {
        if (slots == null || slots.length == 0) {
            return EnumSet.noneOf(LargoTraitSlot.class);
        }
        EnumSet<LargoTraitSlot> set = EnumSet.noneOf(LargoTraitSlot.class);
        java.util.Collections.addAll(set, slots);
        return java.util.Collections.unmodifiableSet(set);
    }
}
