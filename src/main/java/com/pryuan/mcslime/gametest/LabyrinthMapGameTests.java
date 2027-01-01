package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMapUpdate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.List;
import java.util.Set;

/**
 * A labyrinth that is laid again ({@link LabyrinthMapUpdate}) starts with every device as new; these check that each one is then put to what
 * the players had already done, on the map's own mechanisms and with a progress of the test's own (the world's is not touched).
 */
final class LabyrinthMapGameTests {
    private LabyrinthMapGameTests() {}

    static void newMapShowsOldProgress(GameTestHelper helper) {
        ProgressionSavedData none = new ProgressionSavedData(), some = new ProgressionSavedData(), all = new ProgressionSavedData();
        LabyrinthMap map = LabyrinthMap.get();
        List<LabyrinthMap.Placed> statues = map.placed().stream().filter(m -> m.state().getBlock() instanceof PlortStatueBlock && !m.data().getStringOr("GateId", "").isEmpty()).toList();
        LabyrinthMap.Placed fed = statues.getFirst();
        some.submitGateCondition(fed.data().getStringOr("GateId", ""), fed.data().getStringOr("PartId", ""), Set.of("another_statue"));
        for (LabyrinthMap.Placed m : statues) all.unlockFlag(m.data().getStringOr("GateId", ""));
        for (LabyrinthMap.Bell b : map.bells()) all.unlockFlag(PurificationBattleManager.harmonizerFlag(b.color().getSerializedName()));
        for (LabyrinthMap.Gordo g : map.gordos()) if (!g.link().isEmpty()) all.unlockFlag(g.link());
        all.setLabyrinthStabilized(true);

        for (LabyrinthMap.Placed m : map.placed()) {
            BlockState laid = m.state(), done = LabyrinthMapUpdate.shows(m, laid, all);
            helper.assertTrue(LabyrinthMapUpdate.shows(m, laid, none) == laid, "Without progress " + m + " must stay as it was laid");
            helper.assertTrue(LabyrinthMapUpdate.shows(m, done, all) == done, "A done " + m + " must be left alone");
            if (statues.contains(m)) {
                helper.assertTrue(done.getValue(PlortStatueBlock.ACTIVATED), "With all progress " + m + " must look fed");
                helper.assertTrue((LabyrinthMapUpdate.shows(m, laid, some) != laid) == (m == fed), "With one statue fed only that one looks fed: " + m);
            } else if (laid.getBlock() instanceof LabyrinthBigBellBlock) helper.assertTrue(done.getValue(LabyrinthBigBellBlock.ACTIVE), "With all progress " + m + " must look rung");
            else helper.assertTrue(done == laid || done.isAir(), m + " shows no progress, yet it became " + done);
        }
        for (LabyrinthMap.Gordo m : map.gordos()) {
            GordoSlimeEntity gordo = McSlimeEntities.GORDO_SLIME.get().create(helper.getLevel(), EntitySpawnReason.STRUCTURE);
            gordo.setLinkId(m.link());
            helper.assertTrue(!LabyrinthMapUpdate.hasBurst(gordo, none) && LabyrinthMapUpdate.hasBurst(gordo, all) != m.link().isEmpty(), "Only a burst Gordo stays away: " + m);
        }
        helper.assertTrue(!statues.isEmpty() && map.bells().size() == 5 && map.gordos().size() == 3, "statues, five bells and three Gordos must be on the map");
        helper.succeed();
    }

    /** Every block of the map that is set up by its data: laid as the generator lays it, its block entity must take all of it. */
    static void mapSetsUpItsDevices(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        int n = 0;
        for (LabyrinthMap.Placed m : LabyrinthMap.get().placed()) {
            if (m.data() == null) continue;
            level.setBlock(at, m.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            BlockEntity be = level.getBlockEntity(at);
            if (be == null) { helper.fail(m + " brings data but has no block entity"); return; }
            CompoundTag own = m.data().copy();
            be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), own));
            CompoundTag back = be.saveCustomOnly(level.registryAccess());
            for (String key : own.keySet()) helper.assertTrue(own.get(key).equals(back.get(key)) || back.contains(key) && own.get(key).toString().replaceAll("[a-zA-Z]$", "").equals(back.get(key).toString().replaceAll("[a-zA-Z]$", "")),
                    m.state() + " at " + m.at().toShortString() + " was given " + key + " = " + own.get(key) + " and keeps " + back.get(key));
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            n++;
        }
        helper.assertTrue(n > 100, "only " + n + " devices with data");
        helper.succeed();
    }
}
