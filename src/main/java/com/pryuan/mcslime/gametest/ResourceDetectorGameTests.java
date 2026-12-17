package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.toy.ResourceDetector;
import com.pryuan.mcslime.toy.ResourceDetector.Lock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * GameTests for the Resource Detector toy's lock ({@link ResourceDetector.Lock}): it takes the nearest charged node,
 * skips harvested (uncharged) ones, lets go when the node is harvested and takes the next, drops the lock when put
 * away, and slimes standing around change nothing. The nodes sit 160 blocks up with a 12-block lock range, so the
 * nodes other tests place (biomes_registered puts one on its floor) stay out of reach.
 */
final class ResourceDetectorGameTests {
    private ResourceDetectorGameTests() {}

    private static final int RANGE = 12;

    static void lockNearestCharged(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1)).above(160);
        Vec3 from = Vec3.atCenterOf(origin);
        BlockPos uncharged = node(level, origin.offset(3, 0, 0), false);    // nearest, but already harvested
        BlockPos near = node(level, origin.offset(0, 0, 6), true);
        BlockPos far = node(level, origin.offset(-10, 0, 0), true);
        node(level, origin.offset(0, 0, RANGE + 4), true);                    // out of range: never taken

        // slimes beside the detector and on top of the nodes are not resources and don't move the lock
        for (BlockPos p : new BlockPos[]{origin.offset(1, 0, 1), uncharged.above(2), near.above(2)}) {
            BaseSlimeEntity slime = McSlimeEntities.PINK_SLIME.get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (slime == null) {
                helper.fail("could not create a Pink Slime");
                return;
            }
            slime.setNoAi(true);
            slime.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0F, 0F);
            level.addFreshEntity(slime);
        }

        Lock lock = new Lock(RANGE);
        if (lock.step(level, from, true) != Lock.Event.LOCKED || !near.equals(lock.target())) {
            helper.fail("should lock the nearest charged node " + near + " (skipping the uncharged one at " + uncharged
                    + "), got " + lock.target());
            return;
        }
        if (lock.step(level, from, true) != Lock.Event.NONE || !near.equals(lock.target())) {
            helper.fail("the lock should hold while its node stays charged, got " + lock.target());
            return;
        }
        // someone harvests it: the node goes uncharged, the lock lets go and the next search takes the far node
        level.setBlock(near, level.getBlockState(near).setValue(ResourceNodeBlock.CHARGED, false), 3);
        if (lock.step(level, from, true) != Lock.Event.LOST || lock.target() != null) {
            helper.fail("harvesting the locked node should release the lock");
            return;
        }
        if (lock.step(level, from, true) != Lock.Event.LOCKED || !far.equals(lock.target())) {
            helper.fail("after the harvest it should lock the next node " + far + ", got " + lock.target());
            return;
        }
        // putting it away drops the lock (SR2: drop it and pick it back up to reset)
        if (lock.step(level, from, false) != Lock.Event.RELEASED || lock.target() != null) {
            helper.fail("putting the detector away should drop the lock");
            return;
        }
        // nothing charged in range: no lock
        level.setBlock(far, level.getBlockState(far).setValue(ResourceNodeBlock.CHARGED, false), 3);
        if (lock.step(level, from, true) != Lock.Event.NONE || lock.target() != null) {
            helper.fail("with no charged node in range it should not lock, got " + lock.target());
            return;
        }
        helper.succeed();
    }

    private static BlockPos node(ServerLevel level, BlockPos pos, boolean charged) {
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        BlockState state = McSlimeBlocks.RESOURCE_NODE_MINERAL.get().defaultBlockState()
                .setValue(ResourceNodeBlock.CHARGED, charged);
        level.setBlockAndUpdate(pos, state);
        return pos.immutable();
    }
}
