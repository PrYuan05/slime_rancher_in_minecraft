package com.pryuan.mcslime.economy;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;

/**
 * SR2 blueprints: a Refinery recipe that stays locked for a player until they have learned its blueprint (right-click
 * the blueprint item, which is used up). What a player has learned lives in their Slimepedia progress
 * ({@link McSlimeAttachments.SlimepediaData}, per player, synced, kept on death) under a {@code blueprint:} key.
 */
public final class RefineryBlueprints {
    /** SR2: found behind a Shadow Plort Door in the Grey Labyrinth. */
    public static final String GREY_LABYRINTH_PORTAL = "blueprint:grey_labyrinth_portal";

    /** Recipe id -> the blueprint it needs. */
    private static final Map<String, String> NEEDS = Map.of("grey_labyrinth_portal", GREY_LABYRINTH_PORTAL);

    private RefineryBlueprints() {}

    /** The blueprint this recipe needs, or null. */
    public static String needed(String recipeId) {
        return NEEDS.get(recipeId);
    }

    public static boolean knows(Player player, String blueprint) {
        return player.getData(McSlimeAttachments.SLIMEPEDIA_DATA).getUnlockedEntries().contains(blueprint);
    }

    /** Whether this player may not craft this recipe yet. */
    public static boolean locked(Player player, String recipeId) {
        String need = needed(recipeId);
        return need != null && !knows(player, need);
    }

    /** Learns a blueprint; false if the player knew it already. */
    public static boolean learn(ServerPlayer player, String blueprint) {
        boolean added = player.getData(McSlimeAttachments.SLIMEPEDIA_DATA).unlock(blueprint);
        if (added) player.syncData(McSlimeAttachments.SLIMEPEDIA_DATA);
        return added;
    }
}
