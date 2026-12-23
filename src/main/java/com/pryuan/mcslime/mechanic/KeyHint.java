package com.pryuan.mcslime.mechanic;

import net.minecraft.network.chat.Component;

/**
 * The keys a message tells the player to press. The server only names the action; each player's own client puts in the key
 * they have for it: a picture on the message card, the key's name in chat, the narrator and the log.
 */
public final class KeyHint {
    /** The mouse wheel is not a key that can be set, so it has a text of its own. */
    public static final String WHEEL_KEY = "key.mcslime.mouse_wheel";

    private KeyHint() {}

    public static Component use() {
        return Component.keybind("key.use");
    }

    public static Component attack() {
        return Component.keybind("key.attack");
    }

    public static Component sneak() {
        return Component.keybind("key.sneak");
    }

    /** Held with the wheel: the Vacpack's next four slots. */
    public static Component vacPage() {
        return Component.keybind("key.mcslime.vac_page");
    }

    public static Component wheel() {
        return Component.translatable(WHEEL_KEY);
    }
}
