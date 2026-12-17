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
    /** SR2: a Shadow plort collector in the Grey Labyrinth (Hub_C) hands it out; see {@link #giveGreyLabyrinthPortal}. */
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

    /**
     * Hands this player the Grey Labyrinth Portal blueprint item ({@code mcslime:grey_labyrinth_portal_blueprint}): into
     * their inventory, or dropped at their feet when it is full. For the labyrinth's Shadow plort collector in Hub_C.
     * They still right-click it to learn the recipe.
     */
    public static void giveGreyLabyrinthPortal(ServerPlayer player) {
        net.minecraft.world.item.ItemStack stack =
                new net.minecraft.world.item.ItemStack(com.pryuan.mcslime.registry.McSlimeItems.GREY_LABYRINTH_PORTAL_BLUEPRINT.get());
        if (!player.getInventory().add(stack)) {
            net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), stack);
        }
    }

    /** Learns a blueprint; false if the player knew it already. */
    public static boolean learn(ServerPlayer player, String blueprint) {
        boolean added = player.getData(McSlimeAttachments.SLIMEPEDIA_DATA).unlock(blueprint);
        if (added) player.syncData(McSlimeAttachments.SLIMEPEDIA_DATA);
        return added;
    }
}
