package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.WaterworksGateBlock;
import com.pryuan.mcslime.block.WaterworksGateBlock.Size;
import com.pryuan.mcslime.block.WaterworksGateBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeSounds;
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
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The Waterworks' round-topped steel gates, both sizes: put down whole, shut to a player, opened by a button near them or by redstone (user 2026-12-25). */
final class WaterworksGateGameTests {
    private WaterworksGateGameTests() {}

    private static final int R = 12, UP = 8;

    private static List<WaterworksGateBlock> gates() {
        return List.of(McSlimeBlocks.WATERWORKS_GATE.get(), McSlimeBlocks.WATERWORKS_GATE_SMALL.get());
    }

    private static int count(Size size) {
        return size == Size.GREAT ? 38 : 14;
    }

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, UP, R))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, UP, R))) {
            if (level.getBlockState(p).getBlock() instanceof WaterworksGateBlock) out.put(p.immutable(), level.getBlockState(p));
        }
        return out;
    }

    /** Whether somebody as big as a player, standing on the sill, finds room there. */
    private static boolean room(ServerLevel level, Vec3 at) {
        return level.noCollision(AABB.ofSize(at.add(0, 1.45, 0), 0.6, 1.8, 0.6));
    }

    /** Where the gate's middle is on the floor: the low edge of its first cell. */
    private static Vec3 middle(BlockPos core, Direction.Axis axis) {
        return axis == Direction.Axis.X ? new Vec3(core.getX(), core.getY(), core.getZ() + 0.5) : new Vec3(core.getX() + 0.5, core.getY(), core.getZ());
    }

    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 206, 0));
        for (WaterworksGateBlock gate : gates()) for (Direction look : Direction.Plane.HORIZONTAL) {
            arena(level, c);
            Direction.Axis axis = look.getClockWise().getAxis();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(Vec3.atBottomCenterOf(c.relative(look, -6)));
            player.setYRot(look.toYRot());
            player.setYHeadRot(look.toYRot());
            Runnable put = () -> {
                ItemStack stack = new ItemStack(gate);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(c.below()).relative(Direction.UP, 0.5), Direction.UP, c.below(), false)));
            };
            BlockPos taken = c.above(2);
            level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
            put.run();
            if (!found(level, c).isEmpty()) { helper.fail("a gate should not go down where a cell is taken"); return; }
            level.setBlock(taken, Blocks.AIR.defaultBlockState(), 3);
            put.run();
            Map<BlockPos, BlockState> is = found(level, c);
            if (is.size() != count(gate.size) || !is.equals(gate.cells(c, axis)) || !(level.getBlockEntity(c) instanceof WaterworksGateBlockEntity)) {
                helper.fail("looking " + look + " a " + gate.size + " gate should be " + count(gate.size) + " cells along " + axis + ", got " + is.size() + " " + is.get(c));
                return;
            }
            for (var e : is.entrySet()) {
                if (!WaterworksGateBlock.coreOf(e.getValue(), e.getKey()).equals(c)) { helper.fail("the cell " + e + " does not know its gate at " + c); return; }
            }
            Vec3 way = new Vec3(axis == Direction.Axis.X ? 1 : 0, 0, axis == Direction.Axis.X ? 0 : 1);
            double side = gate.size.radius / 16.0 - 0.3;
            for (double t = -side; t <= side; t += 0.1) {
                if (room(level, middle(c, axis).add(way.scale(t)))) { helper.fail("there is a way through a shut " + gate.size + " gate, " + t + " from its middle"); return; }
            }
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {              // as a structure is turned
                Map<BlockPos, BlockState> to = new HashMap<>();
                is.forEach((p, s) -> {
                    BlockPos q = p.subtract(c);
                    q = new BlockPos(m == Mirror.FRONT_BACK ? -q.getX() : q.getX(), q.getY(), m == Mirror.LEFT_RIGHT ? -q.getZ() : q.getZ()).rotate(r);
                    to.put(q, s.mirror(m).rotate(r));
                });
                var one = to.entrySet().iterator().next();
                if (!to.equals(gate.cells(WaterworksGateBlock.coreOf(one.getValue(), one.getKey()), one.getValue().getValue(WaterworksGateBlock.AXIS)))) {
                    helper.fail("a gate along " + axis + " falls apart when it is " + m + " and " + r);
                    return;
                }
            }
            BlockPos hit = is.keySet().iterator().next();
            gate.playerWillDestroy(level, hit, level.getBlockState(hit), helper.makeMockPlayer(GameType.CREATIVE));
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!found(level, c).isEmpty()) { helper.fail("a broken gate should go whole, " + found(level, c).size() + " cells are left"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    static void opens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 220, 0)), great = c.offset(-6, 0, -4), small = c.offset(6, 0, 5);
        arena(level, c);
        WaterworksGateBlock g = gates().get(0), s = gates().get(1);
        g.cells(great, Direction.Axis.X).forEach((p, state) -> level.setBlock(p, state, 3));
        s.cells(small, Direction.Axis.Z).forEach((p, state) -> level.setBlock(p, state, 3));
        Vec3 a = middle(great, Direction.Axis.X), b = middle(small, Direction.Axis.Z);
        if (room(level, a) || room(level, b)) { helper.fail("a gate should be shut at first"); return; }
        List<Vec3> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> {
            if (e.getLevel() == level && e.getSound() != null && e.getPosition().distanceTo(Vec3.atCenterOf(c)) < 20 && e.getSound().value() == McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get()) heard.add(e.getPosition());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, ear);
        level.setBlock(small.offset(1, 0, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);      // the small one by redstone, the great one as a button does it
        int opened = LabyrinthCopperGateBlock.openNear(level, c);
        LabyrinthCopperGateBlock.openNear(level, c);                                             // it is on its way: nothing more happens
        level.setBlock(small.offset(1, 0, 0), Blocks.AIR.defaultBlockState(), 3);
        helper.runAfterDelay(WaterworksGateBlockEntity.SINK / 2, () -> {
            for (BlockPos o : List.of(great, small)) {
                BlockPos top = o.above(o == great ? 6 : 3);
                if (level.getBlockState(o).getValue(WaterworksGateBlock.GATE) != Gate.SINKING || level.getBlockState(top).getValue(WaterworksGateBlock.GATE) != Gate.OPEN) {
                    helper.fail("half way down a gate's top row should be open and its foot not yet: " + level.getBlockState(o) + ", " + level.getBlockState(top));
                }
            }
        });
        helper.runAfterDelay(WaterworksGateBlockEntity.SINK + 4, () -> {
            NeoForge.EVENT_BUS.unregister(ear);
            if (opened < 1 || heard.size() != 2) { helper.fail("two gates should be heard once each, a button's reach found " + opened + ": " + heard); return; }
            Map<BlockPos, BlockState> is = found(level, c);
            if (is.size() != count(Size.GREAT) + count(Size.SMALL)) { helper.fail("the open gates should still be there, " + is.size() + " cells are"); return; }
            for (BlockState state : is.values()) if (state.getValue(WaterworksGateBlock.GATE) != Gate.OPEN) { helper.fail("a cell is still " + state); return; }
            if (!room(level, a) || !room(level, b)) { helper.fail("an open gate should let a player through"); return; }
            arena(level, c);
            helper.succeed();
        });
    }
}
