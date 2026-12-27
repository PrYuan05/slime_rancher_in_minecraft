package com.pryuan.mcslime.mechanic.gigi;

import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.MultiActionDialog;

/** Which windows are a talk with Gigi: those get her own look on the player's screen, every other window stays vanilla's. */
public final class GigiWindow {
    /** The title of all her windows. */
    public static final String NAME = "dialogue.mcslime.gigi.name";

    private GigiWindow() {}

    /** One with answers under her name. It must close with Escape: a window that holds the player keeps vanilla's look and its way out. */
    public static boolean isHers(Dialog window) {
        return window instanceof MultiActionDialog && window.common().canCloseWithEscape()
                && window.common().title().getContents() instanceof TranslatableContents title && title.getKey().equals(NAME);
    }
}
