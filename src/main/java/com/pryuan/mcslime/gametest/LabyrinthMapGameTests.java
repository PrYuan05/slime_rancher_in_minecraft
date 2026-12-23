package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMapUpdate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A labyrinth that is laid again ({@link LabyrinthMapUpdate}) starts with every device as new; these check that each one is then put to what
 * the players had already done, on the layout's own mechanisms and with a progress of the test's own (the world's is not touched).
 */
final class LabyrinthMapGameTests {
    private LabyrinthMapGameTests() {}

    static void newMapShowsOldProgress(GameTestHelper helper) {
        ProgressionSavedData none = new ProgressionSavedData(), some = new ProgressionSavedData(), all = new ProgressionSavedData();
        List<LabyrinthLayout.Mech> mechs = LabyrinthLayout.get().mechs();
        LabyrinthLayout.Mech fed = mechs.stream().filter(m -> m.kind() == LabyrinthLayout.MechKind.PLORT_STATUE && !m.id().isEmpty()).findFirst().orElseThrow();
        some.submitGateCondition(fed.id(), fed.data().split("\\|", -1)[1], Set.of("another_statue"));
        for (LabyrinthLayout.Mech m : mechs) {
            if (m.kind() == LabyrinthLayout.MechKind.PLORT_STATUE && !m.id().isEmpty()) all.unlockFlag(m.id());
            if (m.kind() == LabyrinthLayout.MechKind.HARMONIZER) all.unlockFlag(PurificationBattleManager.harmonizerFlag(m.id()));
            if (m.kind() == LabyrinthLayout.MechKind.GORDO) all.unlockFlag(m.id());
        }
        all.setLabyrinthStabilized(true);

        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        Set<LabyrinthLayout.MechKind> seen = new HashSet<>();
        for (LabyrinthLayout.Mech m : mechs) {
            switch (m.kind()) {
                case PLORT_STATUE, HARMONIZER, STABILIZING_GATE -> {
                    if (m.kind() == LabyrinthLayout.MechKind.PLORT_STATUE && m.id().isEmpty()) continue;
                    com.pryuan.mcslime.world.labyrinth.LabyrinthChunkGenerator.placeMech(helper.getLevel(), at, m, false);
                    BlockState laid = helper.getLevel().getBlockState(at);
                    helper.assertTrue(LabyrinthMapUpdate.shows(m, laid, none) == laid, "Without progress " + m + " must stay as it was laid");
                    BlockState done = LabyrinthMapUpdate.shows(m, laid, all);
                    helper.assertTrue(switch (m.kind()) {
                        case PLORT_STATUE -> done.getValue(PlortStatueBlock.ACTIVATED);
                        case HARMONIZER -> done.getValue(HarmonizerBlock.ACTIVE);
                        default -> done.isAir();
                    }, "With all progress " + m + " must look done, was " + done);
                    helper.assertTrue(LabyrinthMapUpdate.shows(m, done, all) == done, "A done " + m + " must be left alone");
                    if (m.kind() == LabyrinthLayout.MechKind.PLORT_STATUE)
                        helper.assertTrue((LabyrinthMapUpdate.shows(m, laid, some) != laid) == (m == fed), "With one statue fed only that one looks fed: " + m);
                    helper.getLevel().removeBlock(at, false);
                    helper.getLevel().removeBlock(at.above(), false);
                    seen.add(m.kind());
                }
                case GORDO -> {
                    GordoSlimeEntity gordo = McSlimeEntities.GORDO_SLIME.get().create(helper.getLevel(), EntitySpawnReason.STRUCTURE);
                    gordo.setLinkId(m.id());
                    helper.assertTrue(!LabyrinthMapUpdate.hasBurst(gordo, none) && LabyrinthMapUpdate.hasBurst(gordo, all), "Only a burst Gordo stays away: " + m);
                    seen.add(m.kind());
                }
                default -> { }
            }
        }
        helper.assertTrue(seen.size() == 4, "Statues, harmonizers, gates and Gordos must all be in the layout, found " + seen);
        helper.succeed();
    }
}
