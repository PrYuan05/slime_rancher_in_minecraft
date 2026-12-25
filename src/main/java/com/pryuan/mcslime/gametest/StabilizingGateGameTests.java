package com.pryuan.mcslime.gametest;

import com.mojang.authlib.GameProfile;
import com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock;
import com.pryuan.mcslime.block.LabyrinthStabilizingGateBlockEntity;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The labyrinth's walk-through stabilizing gate, the large one and the small one: put down by hand, and what is thrown or carried through its ring. */
final class StabilizingGateGameTests {
    private StabilizingGateGameTests() {}

    private static final int R = 12;

    private static List<LabyrinthStabilizingGateBlock> gates() {
        return List.of(McSlimeBlocks.LABYRINTH_STABILIZING_GATE.get(), McSlimeBlocks.LABYRINTH_STABILIZING_GATE_SMALL.get());
    }

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 7, R))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, LabyrinthStabilizingGateBlock gate, BlockPos c) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 7, R))) {
            if (level.getBlockState(p).is(gate)) out.put(p.immutable(), level.getBlockState(p));
        }
        return out;
    }

    /** A player who stands two blocks before the cell {@code at} and looks {@code look} puts a gate on the floor there. */
    private static void put(GameTestHelper helper, LabyrinthStabilizingGateBlock gate, BlockPos at, Direction look) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 from = Vec3.atBottomCenterOf(at.relative(look, -2));
        player.setPos(from.x, from.y, from.z);
        player.setYRot(look.toYRot());
        player.setYHeadRot(look.toYRot());
        ItemStack stack = new ItemStack(gate);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at.below()).relative(Direction.UP, 0.5), Direction.UP, at.below(), false)));
    }

    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 114, 0));
        for (LabyrinthStabilizingGateBlock gate : gates()) for (Direction look : Direction.Plane.HORIZONTAL) {
            Direction facing = look.getOpposite();
            BlockPos step = c.relative(facing, 2);
            arena(level, c);
            BlockPos taken = c.above(gate.size().scale < 1 ? 3 : 5).relative(look.getClockWise(), 2);
            level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
            put(helper, gate, step, look);
            if (!found(level, gate, c).isEmpty()) { helper.fail("a gate should not go down where a cell is taken"); return; }
            level.setBlock(taken, Blocks.AIR.defaultBlockState(), 3);
            put(helper, gate, step, look);
            Map<BlockPos, BlockState> is = found(level, gate, c);
            if (!is.equals(gate.cells(c, facing))) { helper.fail("looking " + look + " " + gate + " should be " + gate.cells(c, facing).size() + " cells with its front to the player, got " + is.size() + " " + is.values().stream().findAny().orElse(null)); return; }
            for (var e : is.entrySet()) if (!LabyrinthStabilizingGateBlock.middleOf(e.getValue(), e.getKey()).equals(c)) { helper.fail(e + " does not know the gate's middle"); return; }
            for (BlockPos p : is.keySet()) if (level.getBlockEntity(p) instanceof LabyrinthStabilizingGateBlockEntity != p.equals(c)) { helper.fail("only the middle holds what is drawn, not " + p.subtract(c)); return; }
            // turned and mirrored as a structure is, it is a gate again
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                Map<BlockPos, BlockState> to = new HashMap<>();
                is.forEach((p, s) -> {
                    BlockPos q = p.subtract(c);
                    q = new BlockPos(m == Mirror.FRONT_BACK ? -q.getX() : q.getX(), q.getY(), m == Mirror.LEFT_RIGHT ? -q.getZ() : q.getZ()).rotate(r);
                    to.put(q, s.mirror(m).rotate(r));
                });
                if (!to.equals(gate.cells(BlockPos.ZERO, to.get(BlockPos.ZERO).getValue(LabyrinthStabilizingGateBlock.FACING)))) {
                    helper.fail(gate + " facing " + facing + " falls apart when it is " + m + " and " + r);
                    return;
                }
            }
            Player player = helper.makeMockPlayer(GameType.CREATIVE);
            BlockPos hit = is.keySet().iterator().next();
            gate.playerWillDestroy(level, hit, level.getBlockState(hit), player);
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!found(level, gate, c).isEmpty()) { helper.fail("a broken gate should go whole, " + found(level, gate, c).size() + " cells are left"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    private static ItemStack unstable(ServerLevel level, Item item, int n) {
        ItemStack st = new ItemStack(item, n);
        PrismaDisruptionManager.markUnstable(st, level.getGameTime());
        return st;
    }

    /**
     * Three plorts thrown at the gate from its front, so far right of its middle and so high over the floor, where they are after so many ticks. They are not
     * part of the level, which may not let anything move in the next chunk.
     */
    private static ItemEntity thrown(ServerLevel level, BlockPos middle, Direction facing, double right, double up, double speed, int ticks) {
        Vec3 a = Vec3.atLowerCornerOf(facing.getCounterClockWise().getUnitVec3i()), f = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        Vec3 from = Vec3.atBottomCenterOf(middle).add(a.scale(right)).add(f.scale(4)).add(0, up, 0);
        ItemEntity e = new ItemEntity(level, from.x, from.y, from.z, unstable(level, McSlimeItems.PINK_PLORT.get(), 3));
        e.setDeltaMovement(f.scale(-speed));
        for (int i = 0; i < ticks; i++) e.tick();
        return e;
    }

    private static double before(BlockPos middle, Direction facing, Vec3 at) {
        return at.subtract(Vec3.atBottomCenterOf(middle)).dot(Vec3.atLowerCornerOf(facing.getUnitVec3i()));
    }

    static void walkThrough(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 92, 0));
        for (LabyrinthStabilizingGateBlock gate : gates()) for (Direction facing : Direction.Plane.HORIZONTAL) {
            float scale = gate.size().scale;
            arena(level, c);
            gate.cells(c, facing).forEach((p, s) -> level.setBlock(p, s, 3));
            FakePlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "TestGateWalk"));
            Vec3 way = Vec3.atLowerCornerOf(facing.getUnitVec3i()), from = Vec3.atBottomCenterOf(c).add(way.scale(3.5));
            p.setPos(from.x, from.y, from.z);
            p.getInventory().setItem(20, unstable(level, McSlimeItems.TABBY_PLORT.get(), 7));
            p.getInventory().setItem(21, new ItemStack(McSlimeItems.PINK_PLORT.get(), 4));
            double most = 0;
            for (int i = 0; i < 80 && before(c, facing, p.position()) > -3.5; i++) {
                Vec3 was = p.position();
                p.setOnGround(true);
                p.move(MoverType.SELF, way.scale(-0.12).add(0, -0.3, 0));
                p.applyEffectsFromBlocks(was, p.position());
                most = Math.max(most, p.getY() - c.getY());
                boolean stable = p.getInventory().countItem(McSlimeItems.PRISMA_PLORT.get()) == 7;
                double at = before(c, facing, p.position());
                if (at > 1 && stable || at < -0.5 && !stable) { helper.fail(gate + ": the plorts turn stable in the ring, " + (stable ? "not already" : "but not yet") + " " + at + " blocks before its middle, facing " + facing); return; }
            }
            if (before(c, facing, p.position()) > -3.5 || Math.abs(p.getY() - c.getY()) > 0.01) { helper.fail(gate + " facing " + facing + " a player gets no further than " + p.position().subtract(Vec3.atBottomCenterOf(c))); return; }
            if (most < 1.1 * scale || most > 1.5 * scale) { helper.fail(gate + ": the way leads through the ring, not " + most + " blocks high"); return; }
            if (p.getInventory().countItem(McSlimeItems.PINK_PLORT.get()) != 4) { helper.fail("ordinary plorts stay as they are"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    static void throwThrough(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 70, 0));
        for (LabyrinthStabilizingGateBlock gate : gates()) for (Direction facing : Direction.Plane.HORIZONTAL) {
            float scale = gate.size().scale;
            arena(level, c);
            gate.cells(c, facing).forEach((p, s) -> level.setBlock(p, s, 3));
            for (ItemEntity e : new ItemEntity[] {thrown(level, c, facing, 0.4 * scale, 2.9 * scale, 0.7, 40), thrown(level, c, facing, -0.5 * scale, 3.0 * scale, 2.4, 3)}) {      // the second is through in one tick
                String at = " at " + e.position().subtract(Vec3.atBottomCenterOf(c)) + ", " + gate + " facing " + facing;
                if (!ItemStack.matches(e.getItem(), new ItemStack(McSlimeItems.PRISMA_PLORT.get(), 3))) { helper.fail("three Unstable Plorts through the ring should be three Prisma Plorts, not " + e.getItem() + at); return; }
                if (before(c, facing, e.position()) > -1) { helper.fail("they should be behind the gate, not" + at); return; }
            }
            ItemEntity over = thrown(level, c, facing, 0, 5.7 * scale + 1.2, 0.7, 40), beside = thrown(level, c, facing, 2.9 * scale, 1.6 * scale, 0.7, 40),
                    against = thrown(level, c, facing, 0, 5.2 * scale + 0.8, 0.7, 7);                 // on the ring itself, over its hole
            for (ItemEntity e : new ItemEntity[] {over, beside, against}) {
                if (!PrismaDisruptionManager.isUnstable(e.getItem())) { helper.fail("what does not go through the ring stays unstable: " + e.getItem() + " at " + e.position().subtract(Vec3.atBottomCenterOf(c)) + ", " + gate + " facing " + facing); return; }
            }
            if (before(c, facing, over.position()) > -1 || before(c, facing, beside.position()) < 0.9) { helper.fail("one flies over the gate and one bounces off its stone: " + over.position() + " " + beside.position() + ", " + gate + " facing " + facing); return; }
        }
        arena(level, c);
        helper.succeed();
    }
}
