package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;

/**
 * The Saber Gordo moved from Powderfall's summit to the springs, so a world from before can hold both: once the link has been
 * unlocked (one of them burst) the other leaves quietly, and a Gordo of any other link stays.
 */
final class SaberMovedGameTest {
    private SaberMovedGameTest() {}

    static void run(GameTestHelper helper) {
        GordoSlimeEntity second = gordo(helper, 2, PortalNetwork.SABER_RETURN);
        GordoSlimeEntity other = gordo(helper, 6, "link:gametest_not_the_saber");
        boolean open = ProgressionSavedData.get(helper.getLevel()).isFlagUnlocked(PortalNetwork.SABER_RETURN);
        // a Gordo looks every 20 ticks of its own, which begin when its chunk has come up
        int[] burst = {-1, -1};
        helper.onEachTick(() -> {
            if (burst[0] < 0) {
                if (!open && !second.isAlive()) { helper.fail("the Saber left before any Saber had burst"); return; }
                if (second.isAlive() && second.tickCount < 25 || other.tickCount < 25) return;
                ProgressionSavedData.get(helper.getLevel()).unlockFlag(PortalNetwork.SABER_RETURN);
                burst[0] = second.tickCount;
                burst[1] = other.tickCount;
                return;
            }
            if (second.isAlive() && second.tickCount < burst[0] + 22 || other.isAlive() && other.tickCount < burst[1] + 22) return;
            if (second.isAlive()) { helper.fail("the second Saber is still there after the first one burst"); return; }
            if (!other.isAlive()) { helper.fail("a Gordo of another link left as well"); return; }
            other.discard();
            helper.succeed();
        });
    }

    private static GordoSlimeEntity gordo(GameTestHelper helper, int x, String link) {
        ServerLevel level = helper.getLevel();
        GordoSlimeEntity g = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.STRUCTURE);
        g.setSpecies(SlimeSpecies.SABER);
        g.setLinkId(link);
        BlockPos at = helper.absolutePos(new BlockPos(x, 2, 4));
        g.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);   // only the chunk of the test's own corner runs by itself, and that may end between the two
        level.addFreshEntity(g);
        return g;
    }
}
