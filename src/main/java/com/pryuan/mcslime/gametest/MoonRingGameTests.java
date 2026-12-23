package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthMoonRingBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Tower B's moon ring at 70 %: put down whole or not at all, solid where it is seen, open where it is open, gone as one (2026-12-23). */
final class MoonRingGameTests {
    private MoonRingGameTests() {}

    private static final int R = 5, H = 6;
    /** From the floor to the ring's middle, and half way through its bar, in blocks. */
    private static final double MIDDLE = 37.5 / 16, BAR = 22.2 / 16;

    private static LabyrinthMoonRingBlock ring() {
        return McSlimeBlocks.LABYRINTH_MOON_RING.get();
    }

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, H, R))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, H, R))) {
            if (level.getBlockState(p).is(ring())) out.put(p.immutable(), level.getBlockState(p));
        }
        return out;
    }

    private static Map<BlockPos, BlockState> whole(BlockPos base, Direction facing) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (int part = 0; part < LabyrinthMoonRingBlock.OFFSETS.length; part++) {
            out.put(LabyrinthMoonRingBlock.partPos(base, facing, part), ring().defaultBlockState().setValue(LabyrinthMoonRingBlock.FACING, facing).setValue(LabyrinthMoonRingBlock.PART, part));
        }
        return out;
    }

    private static void put(GameTestHelper helper, BlockPos at, Direction look) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 from = Vec3.atBottomCenterOf(at.relative(look, -4));
        player.setPos(from.x, from.y, from.z);
        player.setYRot(look.toYRot());
        player.setYHeadRot(look.toYRot());
        ItemStack stack = new ItemStack(ring().asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos on = at.below();
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(Direction.UP, 0.5), Direction.UP, on, false)));
    }

    /** Whether a box this wide and high has room with its feet at {@code feet}. */
    private static boolean room(ServerLevel level, Vec3 feet, double wide, double high) {
        return level.noCollision(AABB.ofSize(feet.add(0, high / 2, 0), wide, high - 0.01, wide));
    }

    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 272, 0));
        for (Direction look : Direction.Plane.HORIZONTAL) {
            Direction facing = look.getOpposite();
            Map<BlockPos, BlockState> want = whole(c, facing);
            for (int part = 1; part < LabyrinthMoonRingBlock.OFFSETS.length; part++) {
                arena(level, c);
                level.setBlock(LabyrinthMoonRingBlock.partPos(c, facing, part), Blocks.STONE.defaultBlockState(), 3);
                put(helper, c, look);
                if (!found(level, c).isEmpty()) { helper.fail("looking " + look + ": a ring should not go down where the cell of part " + part + " is taken"); return; }
            }
            arena(level, c);
            put(helper, c, look);
            Map<BlockPos, BlockState> is = found(level, c);
            if (!is.equals(want)) { helper.fail("looking " + look + ": the ring is not whole: " + is); return; }
            // turned and mirrored as a structure is, it is a ring again
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                Map<BlockPos, BlockState> to = new HashMap<>();
                is.forEach((p, s) -> {
                    BlockPos q = p.subtract(c);
                    q = new BlockPos(m == Mirror.FRONT_BACK ? -q.getX() : q.getX(), q.getY(), m == Mirror.LEFT_RIGHT ? -q.getZ() : q.getZ()).rotate(r);
                    to.put(q, s.mirror(m).rotate(r));
                });
                if (!to.equals(whole(BlockPos.ZERO, to.get(BlockPos.ZERO).getValue(LabyrinthMoonRingBlock.FACING)))) { helper.fail("looking " + look + ": the ring falls apart when it is " + m + " and " + r); return; }
            }
            for (BlockPos hit : want.keySet()) {
                arena(level, c);
                ring().place(level, c, facing);
                level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
                if (!found(level, c).isEmpty()) { helper.fail("a broken ring should go whole, " + found(level, c).size() + " cells are left"); return; }
            }
        }
        arena(level, c);
        helper.succeed();
    }

    static void shape(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 282, 0));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            arena(level, c);
            ring().place(level, c, facing);
            Vec3 foot = Vec3.atBottomCenterOf(c), middle = foot.add(0, MIDDLE, 0), front = Vec3.atLowerCornerOf(facing.getUnitVec3i()), right = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
            // the bar is solid all the way round but for the opening at its upper right
            for (int a = 0; a < 360; a += 10) {
                double t = Math.toRadians(a);
                Vec3 at = middle.add(right.scale(BAR * Math.sin(t))).add(0, BAR * Math.cos(t) - 0.05, 0);
                if (a == 40 || a == 60) continue;                          // right at the rolled ends
                boolean open = a == 50;
                if (room(level, at, 0.1, 0.1) != open) { helper.fail("facing " + facing + ": the ring should be " + (open ? "open " : "solid ") + a + " degrees from its top"); return; }
            }
            // a player walks up the steps of its base and through it, and stands on its top
            double[][] path = {{1.45, 0}, {1.3, 5.5}, {1.1, 7.9}, {0.7, 11.1}, {0.2, 18.2}, {0, 18.2}, {-0.2, 18.2}, {-0.7, 11.1}, {-1.1, 7.9}, {-1.3, 5.5}, {-1.45, 0}};
            for (double[] step : path) {
                Vec3 feet = foot.add(front.scale(step[0])).add(0, step[1] / 16 + 0.01, 0);
                if (!room(level, feet, 0.6, 1.8)) { helper.fail("facing " + facing + ": no room for a player " + step[0] + " in front of the middle, " + step[1] + " px up"); return; }
                if (step[1] > 0 && room(level, feet.add(0, -0.08, 0), 0.6, 1.8)) { helper.fail("facing " + facing + ": nothing to stand on " + step[0] + " in front of the middle, " + step[1] + " px up"); return; }
            }
            Vec3 top = foot.add(right.scale(-0.2)).add(0, 62.0 / 16, 0);
            if (!room(level, top, 0.3, 1.8) || room(level, top.add(0, -0.08, 0), 0.3, 1.8)) { helper.fail("facing " + facing + ": a player should stand on the ring's top"); return; }
        }
        arena(level, c);
        helper.succeed();
    }
}
