package com.pryuan.mcslime.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-only settings (Mods > mcslime > Config, or config/mcslime-client.toml). */
public final class McSlimeClientConfig {
    public enum Side { LEFT, RIGHT }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<Side> VAC_HUD_SIDE = BUILDER
            .comment("With the Vacpack equipped (V), the health / food / armour / air / XP bars move to this side of the screen.",
                    "RIGHT keeps them at mid-height so the vanilla subtitle box (bottom right) stays readable.")
            .translation("mcslime.configuration.vacHudSide")
            .defineEnum("vacHudSide", Side.LEFT);

    public static final ModConfigSpec.BooleanValue GRASS_BLADES = BUILDER
            .comment("Rainbow Fields grass blades: thin, wind-swayed blades drawn on the GPU over the rainbow grass block.")
            .translation("mcslime.configuration.grassBlades")
            .define("grassBlades", true);

    public static final ModConfigSpec.IntValue GRASS_BLADE_DENSITY = BUILDER
            .comment("Grass blades per grass block (near the player; fewer further out).")
            .translation("mcslime.configuration.grassBladeDensity")
            .defineInRange("grassBladeDensity", 32, 4, 64);

    public static final ModConfigSpec.IntValue GRASS_BLADE_RADIUS = BUILDER
            .comment("Grass blades are drawn up to this many blocks from the player.")
            .translation("mcslime.configuration.grassBladeRadius")
            .defineInRange("grassBladeRadius", 24, 8, 64);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private McSlimeClientConfig() {}
}
