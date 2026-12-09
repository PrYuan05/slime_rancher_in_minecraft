package com.pryuan.mcslime;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;

import java.util.function.Consumer;

/**
 * Single sided-dispatch bridge for client-only visual/audio hooks invoked from common gameplay classes.
 * Defaults to safe no-ops on dedicated servers; populated once during client mod initialization.
 */
public final class McSlimeClientBridge {
    private static volatile Consumer<BaseSlimeEntity> dervishSound = s -> {};
    private static volatile Runnable vacpackShootAnim = () -> {};

    private McSlimeClientBridge() {}

    public static void install(Consumer<BaseSlimeEntity> onDervishSound,
                               Runnable onVacpackShootAnim) {
        if (onDervishSound != null) dervishSound = onDervishSound;
        if (onVacpackShootAnim != null) vacpackShootAnim = onVacpackShootAnim;
    }

    public static void playDervishSound(BaseSlimeEntity slime) {
        dervishSound.accept(slime);
    }

    public static void triggerVacpackShoot() {
        vacpackShootAnim.run();
    }
}
