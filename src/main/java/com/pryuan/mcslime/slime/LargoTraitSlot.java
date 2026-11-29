package com.pryuan.mcslime.slime;

import java.util.EnumSet;
import java.util.Set;

/**
 * 11 Orthogonal Modular 3D Trait Slots for the Composable Largo Fusion Engine
 * (aligned 1:1 with docs/collab/slime_models_plan.md §3 / art_spec_v7).
 */
public enum LargoTraitSlot {
    /** Top-of-head crown / cap / ring (Honey honeycomb, Rock spikes, Crystal shards, Tangle flower, Angler dorsal fin, Fire flame). */
    CROWN,
    /** Articulated ears (Tabby cat ears, Cotton bunny ears, Batty ears, Ringtail ears, Hunter ears). */
    EARS,
    /** Head antennae / lure (Phosphor bulb antennae, Flutter curly antennae, Angler glowing lure). */
    ANTENNAE,
    /** Articulated wings (Phosphor insect wings, Batty bat wings, Flutter butterfly wings). */
    WINGS,
    /** Articulated tail (Tabby striped tail, Cotton puff tail, Ringtail bushy tail, Hunter tail, Angler tail fin). */
    TAIL,
    /** Facial modifiers (Tabby cat mouth, Rock bar eyes, Cotton whiskers, Saber fangs, etc.). */
    FACE,
    /** Secondary shell overlay pattern (Tabby stripes, Boom cracks, Mosaic tiles, Twin crescent, etc.). */
    PATTERN,
    /** Specialized inner core / emissive core (Phosphor butter-yellow glow core, Rad core, Fire core, Yolky yolk). */
    CORE,
    /** Ambient additive glow / particles / shell aura (Phosphor night glow, Rad shell, Sloomber halo, etc.). */
    AURA,
    /** Ground-level skirt or base studs (Rock side studs, Crystal shards, Angler pectoral fins, Yolky/Sloomber skirt). */
    BASE,
    /** Equatorial belt / ring (Dervish Saturn ring). */
    BELT;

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

    public static Set<LargoTraitSlot> of(LargoTraitSlot... slots) {
        if (slots == null || slots.length == 0) {
            return EnumSet.noneOf(LargoTraitSlot.class);
        }
        EnumSet<LargoTraitSlot> set = EnumSet.noneOf(LargoTraitSlot.class);
        java.util.Collections.addAll(set, slots);
        return java.util.Collections.unmodifiableSet(set);
    }
}
