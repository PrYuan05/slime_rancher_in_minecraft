package com.pryuan.mcslime;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server-synced mod configuration (ModConfig.Type.SYNCED) for mcslime, including the Cozy Mode Tarr toggle.
 */
public class McSlimeConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE_TARR = BUILDER
            .comment("Enable The Tarr hostile mutations when a Largo eats a 3rd distinct plort. Set false for Cozy Mode!")
            .define("enableTarr", true);

    public static final ModConfigSpec.BooleanValue TARR_BLOCK_GRIEFING = BUILDER
            .comment("Whether Tarr slimes can break blocks (default false to protect player ranches).")
            .define("tarrBlockGriefing", false);

    public static final ModConfigSpec.DoubleValue RADIANT_BAG_MULTIPLIER = BUILDER
            .comment("Multiplier for Radiant (shiny) Shuffle Bag sizes. Lower values make Radiant slimes more frequent.")
            .defineInRange("radiantBagMultiplier", 1.0, 0.05, 5.0);

    public static final ModConfigSpec.DoubleValue MARKET_VOLATILITY = BUILDER
            .comment("Daily price swing volatility for the Villager Floating Plort Market.")
            .defineInRange("marketVolatility", 1.0, 0.25, 2.5);

    public static final ModConfigSpec.IntValue SLIME_HUNGER_INTERVAL_TICKS = BUILDER
            .comment("Ticks between slime hunger increments (default 1200 ticks = 60 seconds).")
            .defineInRange("slimeHungerIntervalTicks", 1200, 100, 12000);

    public static final ModConfigSpec.IntValue PUDDLE_PLORT_INTERVAL_TICKS = BUILDER
            .comment("Ticks between Puddle Slime automatic plort drops while hydrated and not shy.")
            .defineInRange("puddlePlortIntervalTicks", 2400, 200, 24000);

    public static final ModConfigSpec.BooleanValue ENABLE_KNOCKOUT = BUILDER
            .comment("Enable SR2-style Knockout on lethal damage (clears Vacpack tank contents and returns player to respawn point instead of vanilla death).")
            .define("enableKnockout", true);

    public enum OutsideArchipelagoMode {
        VANILLA_OVERWORLD,
        INFINITE_SLIME_SEA
    }

    public static final ModConfigSpec.EnumValue<OutsideArchipelagoMode> OUTSIDE_ARCHIPELAGO_MODE = BUILDER
            .comment("Behavior beyond the 2,400-block Rainbow Archipelago radius: VANILLA_OVERWORLD delegates cleanly to vanilla/TerraBlender; INFINITE_SLIME_SEA extends mcslime:slime_sea.")
            .defineEnum("outsideArchipelagoMode", OutsideArchipelagoMode.VANILLA_OVERWORLD);

    public static final ModConfigSpec.BooleanValue SLIME_SEA_PENALTY_ENABLED = BUILDER
            .comment("Clear unlocked Vacpack cargo slots when rescued from Slime Sea fall (tools/upgrades/hotbar 1-5 preserved).")
            .define("slimeSeaPenaltyEnabled", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean isInfiniteSlimeSeaOutside() {
        return SPEC.isLoaded() && OUTSIDE_ARCHIPELAGO_MODE.get() == OutsideArchipelagoMode.INFINITE_SLIME_SEA;
    }

    public static boolean isSlimeSeaPenaltyEnabled() {
        return !SPEC.isLoaded() || SLIME_SEA_PENALTY_ENABLED.get();
    }
}
