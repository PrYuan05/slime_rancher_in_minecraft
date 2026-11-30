package com.pryuan.mcslime.client;

import net.minecraft.core.BlockPos;

/**
 * Safe common-to-client screen opener hook populated during client initialization
 * so dedicated servers never load client Screen classes.
 */
public final class ClientScreenOpener {
    public static Runnable openPouch = () -> {};
    public static Runnable openSlimepedia = () -> {};
    public static java.util.function.Consumer<BlockPos> openRefinery = pos -> {};
    /** Opens the corral management UI for the corral the player stands in / next to; returns false if none. */
    public static java.util.function.BooleanSupplier openNearestCorral = () -> false;
    /** Opens the SR2-style ranch menu (corral upgrades when standing in a corral, otherwise build options). */
    public static Runnable openRanchMenu = () -> {};

    public static void openEmeraldPouchScreen() {
        openPouch.run();
    }

    public static void openSlimepediaScreen() {
        openSlimepedia.run();
    }

    public static void openRefineryScreen(BlockPos pos) {
        openRefinery.accept(pos);
    }

    private ClientScreenOpener() {}
}
