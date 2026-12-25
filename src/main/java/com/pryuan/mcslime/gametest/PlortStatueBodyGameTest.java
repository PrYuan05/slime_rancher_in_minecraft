package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.block.PlortStatuePartBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An overworld statue as big as SR2's: every cell of its body takes the right plort by hand and by a throw, one plort counts once, a
 * turned structure keeps the body on its statue, and taking the statue away takes the body too. Statues without a body (the labyrinth's,
 * and those of older saves) reach exactly as far as before whatever their size.
 */
final class PlortStatueBodyGameTest {
    private PlortStatueBodyGameTest() {}

    static void run(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
        List<BlockPos> cells = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) if (!p.equals(at)) cells.add(p.immutable());
        var boom = McSlimeItems.getPlortItem(SlimeSpecies.BOOM);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);

        // by hand, on each cell
        for (BlockPos p : cells) {
            PlortStatueBlockEntity be = build(level, at, true);
            ItemStack two = new ItemStack(boom, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, two);
            for (int click = 0; click < 2; click++)
                level.getBlockState(p).useItemOn(two, level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false));
            if (!fed(level, at) || two.getCount() != 1) { helper.fail("two clicks on cell " + p.subtract(at) + " should feed it one plort, left " + two.getCount()); return; }
            if (!be.getPartId().equals("body")) { helper.fail("the statue lost what it is"); return; }
        }
        // the body turns with its structure
        for (Rotation turn : Rotation.values()) for (BlockPos p : cells) {
            BlockPos d = p.subtract(at);
            BlockState s = level.getBlockState(p).rotate(turn);
            BlockPos to = d.rotate(turn);
            if (s.getValue(PlortStatuePartBlock.X) != to.getX() + 1 || s.getValue(PlortStatuePartBlock.Y) != to.getY() || s.getValue(PlortStatuePartBlock.Z) != to.getZ() + 1) {
                helper.fail("cell " + d + " turned " + turn + " is " + s); return;
            }
        }
        // by a throw, at the outer side of each cell; then what must not reach a statue without a body
        throwAt(helper, level, at, cells, 0);
    }

    private static void throwAt(GameTestHelper helper, ServerLevel level, BlockPos at, List<BlockPos> cells, int n) {
        if (n == cells.size()) {
            bare(helper, level, at, 0);
            return;
        }
        build(level, at, true);
        BlockPos d = cells.get(n).subtract(at);
        ItemEntity e = drop(level, Vec3.atCenterOf(cells.get(n)).add(d.getX() * 0.95, d.getY() == 2 ? 0.95 : 0, d.getZ() * 0.95), 2);
        helper.runAfterDelay(7, () -> {
            int left = e.isAlive() ? e.getItem().getCount() : 0;
            e.discard();
            if (!fed(level, at) || left != 1) { helper.fail("a throw of two at cell " + d + " should feed it one, left " + left); return; }
            throwAt(helper, level, at, cells, n + 1);
        });
    }

    /** Sizes 1, 2.5 and 3.3 without a body: 1.2 blocks past the statue's own block is out of reach, half a block is in. */
    private static void bare(GameTestHelper helper, ServerLevel level, BlockPos at, int n) {
        float[] sizes = {1.0F, 2.5F, PlortStatuePartBlock.SCALE};
        if (n == sizes.length) {
            end(helper, level, at);
            return;
        }
        build(level, at, false).setScale(sizes[n]);
        ItemEntity far = drop(level, Vec3.atCenterOf(at).add(1.7, 0, 0), 1);
        helper.runAfterDelay(8, () -> {
            if (!far.isAlive() || fed(level, at)) { helper.fail("size " + sizes[n] + " without a body reached further than before"); return; }
            far.discard();
            ItemEntity near = drop(level, Vec3.atCenterOf(at).add(1.0, 0, 0), 1);
            helper.runAfterDelay(8, () -> {
                if (near.isAlive() || !fed(level, at)) { helper.fail("size " + sizes[n] + " without a body no longer takes a plort beside it"); return; }
                bare(helper, level, at, n + 1);
            });
        });
    }

    private static void end(GameTestHelper helper, ServerLevel level, BlockPos at) {
        build(level, at, true);
        var creative = helper.makeMockPlayer(GameType.CREATIVE);
        level.getBlockState(at).getBlock().playerWillDestroy(level, at, level.getBlockState(at), creative);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1)))
            if (level.getBlockState(p).is(McSlimeBlocks.PLORT_STATUE_PART.get())) { helper.fail("the body stayed behind at " + p.subtract(at)); return; }
        helper.succeed();
    }

    private static PlortStatueBlockEntity build(ServerLevel level, BlockPos at, boolean body) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) {
            level.removeBlock(p, false);
            BlockPos d = p.subtract(at);
            if (body && !p.equals(at)) level.setBlockAndUpdate(p, McSlimeBlocks.PLORT_STATUE_PART.get().defaultBlockState()
                    .setValue(PlortStatuePartBlock.X, d.getX() + 1).setValue(PlortStatuePartBlock.Y, d.getY()).setValue(PlortStatuePartBlock.Z, d.getZ() + 1));
        }
        level.setBlockAndUpdate(at, McSlimeBlocks.PLORT_STATUE.get().defaultBlockState());
        var be = (PlortStatueBlockEntity) level.getBlockEntity(at);
        be.configure("boom", "gate:gametest_statue_body", "body", Set.of("body", "never"));
        if (body) be.setScale(PlortStatuePartBlock.SCALE);
        return be;
    }

    private static boolean fed(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getValue(PlortStatueBlock.ACTIVATED);
    }

    private static ItemEntity drop(ServerLevel level, Vec3 at, int count) {
        ItemEntity e = new ItemEntity(level, at.x, at.y - 0.125, at.z, new ItemStack(McSlimeItems.getPlortItem(SlimeSpecies.BOOM), count), 0, 0, 0);
        e.setNoGravity(true);
        level.addFreshEntity(e);
        return e;
    }
}
