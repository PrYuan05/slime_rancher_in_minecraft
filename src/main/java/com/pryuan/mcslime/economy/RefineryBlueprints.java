package com.pryuan.mcslime.economy;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * SR2 blueprints: a Refinery recipe, or one tier of a Vacpack upgrade, that stays locked for a player until they have
 * learned its blueprint (right-click the blueprint item, which is used up). What a player has learned lives in their
 * Slimepedia progress ({@link McSlimeAttachments.SlimepediaData}, per player, synced, kept on death) under a
 * {@code blueprint:} key.
 * <p>
 * SR2's Grey Labyrinth hands them out from Shadow plort collectors: the Grey Labyrinth Portal's blueprint, and the
 * upgrade parts (Storage Cell, Heart Cell, Regen Module) that unlock Tank Booster V and VI, Heart Module IV and
 * Regenerator I at the Fabricator. Our upgrades have fewer tiers, so those map onto our top tank tiers (2 and 3), the
 * top heart tier (4) and the first regenerator tier (1). A tier a player already has is never taken back.
 */
public final class RefineryBlueprints {
    /** SR2: a Shadow plort collector in the Grey Labyrinth (Hub_C) hands it out. */
    public static final String GREY_LABYRINTH_PORTAL = "blueprint:grey_labyrinth_portal";
    /** SR2 Tank Booster V (Storage Cell, StrandEntrance's collector): our tank tier 2. */
    public static final String TANK_BOOSTER_2 = "blueprint:tank_booster_2";
    /** SR2 Tank Booster VI (Storage Cell, ValleyEntrance_B's collector): our tank tier 3. */
    public static final String TANK_BOOSTER_3 = "blueprint:tank_booster_3";
    /** SR2 Heart Module IV (Heart Cell, ValleyEntrance's collector in a lava cave): our heart tier 4. */
    public static final String HEART_MODULE_4 = "blueprint:heart_module_4";
    /** SR2 Regenerator I (Regen Module, Dreamland_C's collector at the very end of Dreamland): our regenerator tier 1. */
    public static final String REGENERATOR_1 = "blueprint:regenerator_1";

    /** A blueprint: the recipe it unlocks and, for a tiered Vacpack upgrade, the tier (0: the whole recipe). */
    public record Unlock(String blueprint, String recipe, int tier) {}

    public static final List<Unlock> ALL = List.of(
            new Unlock(GREY_LABYRINTH_PORTAL, "grey_labyrinth_portal", 0),
            new Unlock(TANK_BOOSTER_2, "vac_tank_booster", 2),
            new Unlock(TANK_BOOSTER_3, "vac_tank_booster", 3),
            new Unlock(HEART_MODULE_4, "vac_heart_module", 4),
            new Unlock(REGENERATOR_1, "vac_regenerator", 1));

    private RefineryBlueprints() {}

    /** The tier this player's next craft of a tiered Vacpack upgrade would give (0 for any other recipe). */
    public static int nextTier(Player player, String recipeId) {
        RefineryRecipeRegistry.RefineryRecipe r = RefineryRecipeRegistry.byId(recipeId);
        if (r == null) return 0;
        var vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        return switch (r.rewardType()) {
            case VACPACK_TANK_UPGRADE -> vac.getTankLevel() + 1;
            case VACPACK_HEART_MODULE -> vac.getHeartModuleLevel() + 1;
            case VACPACK_REGENERATOR -> vac.getRegeneratorLevel() + 1;
            default -> 0;
        };
    }

    /** The blueprint this player needs for their next craft of this recipe, or null. */
    public static String needed(Player player, String recipeId) {
        int next = -1;
        for (Unlock u : ALL) {
            if (!u.recipe().equals(recipeId)) continue;
            if (u.tier() == 0) return u.blueprint();
            if (next < 0) next = nextTier(player, recipeId);
            if (u.tier() == next) return u.blueprint();
        }
        return null;
    }

    public static boolean knows(Player player, String blueprint) {
        return player.getData(McSlimeAttachments.SLIMEPEDIA_DATA).getUnlockedEntries().contains(blueprint);
    }

    /** Whether this player may not craft this recipe yet. */
    public static boolean locked(Player player, String recipeId) {
        String need = needed(player, recipeId);
        return need != null && !knows(player, need);
    }

    /**
     * Hands this player a blueprint item: into their inventory, or dropped at their feet when it is full. They still
     * right-click it to learn it.
     */
    public static void give(ServerPlayer player, Item blueprint) {
        ItemStack stack = new ItemStack(blueprint);
        if (!player.getInventory().add(stack)) {
            net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), stack);
        }
    }

    /** The Grey Labyrinth Portal's blueprint item ({@code mcslime:grey_labyrinth_portal_blueprint}), as {@link #give}. */
    public static void giveGreyLabyrinthPortal(ServerPlayer player) {
        give(player, com.pryuan.mcslime.registry.McSlimeItems.GREY_LABYRINTH_PORTAL_BLUEPRINT.get());
    }

    /** Learns a blueprint; false if the player knew it already. */
    public static boolean learn(ServerPlayer player, String blueprint) {
        boolean added = player.getData(McSlimeAttachments.SLIMEPEDIA_DATA).unlock(blueprint);
        if (added) player.syncData(McSlimeAttachments.SLIMEPEDIA_DATA);
        return added;
    }
}
