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

    public static final ModConfigSpec SPEC = BUILDER.build();

    private McSlimeClientConfig() {}
}
