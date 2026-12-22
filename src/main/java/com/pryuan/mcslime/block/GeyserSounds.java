package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * How a geyser tells the client's sound side that it is there (client/GeyserSoundClient): a running jet loops SR2's
 * geyser rumble from its middle, and a jet that stops while heard plays SR2's sputter once. A geyser block calls
 * {@link #near} from its client ticker or {@code animateTick}, as often as it likes; the sound side then asks the
 * source every tick until the player is far away. Does nothing on a server.
 */
public final class GeyserSounds {
    /** Whether the jet is up now; false for good once the geyser is gone. */
    @FunctionalInterface
    public interface Source {
        boolean spouting();
    }

    @FunctionalInterface
    public interface Listener {
        void near(BlockPos middle, Source source);
    }

    /** Set by the client at start-up. */
    public static Listener listener = (middle, source) -> { };

    private GeyserSounds() {}

    /** {@code middle}: the geyser's middle block, the one place its sound comes from. */
    public static void near(Level level, BlockPos middle, Source source) {
        if (level.isClientSide()) listener.near(middle, source);
    }
}
