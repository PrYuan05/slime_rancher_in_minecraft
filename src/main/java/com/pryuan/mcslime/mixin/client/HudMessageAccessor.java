package com.pryuan.mcslime.mixin.client;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the vanilla line above the hotbar (what sendOverlayMessage shows), so MessagePopup can draw it as a card. */
@Mixin(Hud.class)
public interface HudMessageAccessor {
    @Accessor("overlayMessageString")
    @Nullable Component mcslime$message();

    /** Ticks left; vanilla starts every message at 60. */
    @Accessor("overlayMessageTime")
    int mcslime$ticksLeft();
}
