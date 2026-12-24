package com.pryuan.mcslime.client;

import com.pryuan.mcslime.mechanic.CameraShake;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Turns the camera while something heavy shakes it ({@link CameraShake}), as much as the game's own option "Damage Tilt" allows. */
public final class CameraShakeView {
    private CameraShakeView() {}

    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        double allowed = mc.options.damageTiltStrength().get();
        if (mc.level == null || allowed <= 0) return;
        double[] by = CameraShake.at(event.getCamera().position(), mc.level.getGameTime() + event.getPartialTick());
        event.setYaw(event.getYaw() + (float) (by[0] * allowed));
        event.setPitch(event.getPitch() + (float) (by[1] * allowed));
        event.setRoll(event.getRoll() + (float) (by[2] * allowed));
    }
}
