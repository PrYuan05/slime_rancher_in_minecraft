package com.pryuan.mcslime.client;

import com.pryuan.mcslime.network.PortalFadePayload;
import net.minecraft.resources.Identifier;

/** Client side of {@link PortalFadePayload}: plays the teleport swirl toward the destination zone. */
public final class PortalTravelFx {
    private PortalTravelFx() {}

    public static void handle(PortalFadePayload payload) {
        Identifier zone = Identifier.tryParse(payload.zone());
        com.pryuan.mcslime.client.fx.TeleportTransition.play(zone != null ? zone : Identifier.withDefaultNamespace("overworld"));
    }
}
