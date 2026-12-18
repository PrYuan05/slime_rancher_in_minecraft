package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.economy.RefineryBlueprints;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.UUID;

/** The labyrinth's upgrade blueprints (RefineryBlueprints): each locks one tier of a Vacpack upgrade until learned. */
public final class UpgradeBlueprintGameTests {
    private UpgradeBlueprintGameTests() {}

    private static FakePlayer player(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        FakePlayer sp = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
        level.addNewPlayer(sp);
        return sp;
    }

    /**
     * Tank tier 1 is free; tier 2 waits for its blueprint (the Refinery refuses it), then opens; tier 3 waits for the next one. The first
     * regenerator tier and the fourth heart tier wait for theirs, the heart's first three do not. Every blueprint
     * item names a blueprint in the table, and the collectors hand them out.
     */
    static void tiersWaitForTheirBlueprints(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestUpgradeBlueprints");
        var vac = sp.getData(McSlimeAttachments.VACPACK_DATA);
        BlockPos refPos = new BlockPos(4, 2, 2);
        helper.setBlock(refPos, McSlimeBlocks.REFINERY.get());
        RefineryBlockEntity ref = helper.getBlockEntity(refPos, RefineryBlockEntity.class);
        // (the Refinery's plorts are shared by every test running at once: this one never deposits nor crafts)
        helper.assertFalse(RefineryBlueprints.locked(sp, "vac_tank_booster"), "tank tier 1 locked");
        vac.setTankLevel(1);
        helper.assertTrue(RefineryBlueprints.locked(sp, "vac_tank_booster"), "tank tier 2 open without its blueprint");
        helper.assertFalse(ref.craftRecipe(sp, "vac_tank_booster"), "tank tier 2 crafted without its blueprint");

        ItemStack bp = new ItemStack(McSlimeItems.TANK_BOOSTER_2_BLUEPRINT.get());
        sp.setItemInHand(InteractionHand.MAIN_HAND, bp);
        helper.assertTrue(bp.use(helper.getLevel(), sp, InteractionHand.MAIN_HAND).consumesAction(), "tank tier 2 blueprint not learned");
        helper.assertFalse(RefineryBlueprints.locked(sp, "vac_tank_booster"), "tank tier 2 still locked");
        vac.setTankLevel(2);
        helper.assertTrue(RefineryBlueprints.needed(sp, "vac_tank_booster").equals(RefineryBlueprints.TANK_BOOSTER_3), "tank tier 3's blueprint");
        helper.assertTrue(RefineryBlueprints.locked(sp, "vac_tank_booster"), "tank tier 3 open without its blueprint");

        helper.assertTrue(RefineryBlueprints.locked(sp, "vac_regenerator"), "regenerator tier 1 open without its blueprint");
        vac.setHeartModuleLevel(2);
        helper.assertFalse(RefineryBlueprints.locked(sp, "vac_heart_module"), "heart tier 3 locked");
        vac.setHeartModuleLevel(3);
        helper.assertTrue(RefineryBlueprints.locked(sp, "vac_heart_module"), "heart tier 4 open without its blueprint");
        helper.assertFalse(RefineryBlueprints.locked(sp, "vac_jetpack"), "a recipe with no blueprint is locked");

        for (var item : new net.minecraft.world.item.Item[]{McSlimeItems.TANK_BOOSTER_2_BLUEPRINT.get(), McSlimeItems.TANK_BOOSTER_3_BLUEPRINT.get(),
                McSlimeItems.HEART_MODULE_4_BLUEPRINT.get(), McSlimeItems.REGENERATOR_1_BLUEPRINT.get(), McSlimeItems.GREY_LABYRINTH_PORTAL_BLUEPRINT.get()}) {
            String key = ((com.pryuan.mcslime.item.BlueprintItem) item).blueprint();
            helper.assertTrue(RefineryBlueprints.ALL.stream().anyMatch(u -> u.blueprint().equals(key)), "no unlock for " + key);
            RefineryBlueprints.give(sp, item);
            helper.assertTrue(sp.getInventory().countItem(item) >= 1, "not handed out: " + key);
        }
        helper.getLevel().removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }
}
