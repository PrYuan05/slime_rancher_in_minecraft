package com.pryuan.mcslime.client.exploration;

import com.pryuan.mcslime.network.GigiPointPayload;
import com.pryuan.mcslime.progression.MapNodeTracker.NodeSpec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Where the Gigi over a projector sends the player. In the overworld the marker belongs to the beacons, so she shows no way there. */
public final class GigiMark {
    private static @Nullable ResourceKey<Level> dimension;
    private static @Nullable NodeSpec mark;

    private GigiMark() {}

    public static void handle(GigiPointPayload payload) {
        dimension = payload.level();
        mark = payload.at().map(at -> new NodeSpec("gigi", "", at, "", "")).orElse(null);
    }

    /** Leaving the world. */
    public static void reset() {
        dimension = null;
        mark = null;
    }

    static @Nullable NodeSpec in(ResourceKey<Level> level) {
        return level.equals(dimension) && !level.equals(Level.OVERWORLD) ? mark : null;
    }
}
