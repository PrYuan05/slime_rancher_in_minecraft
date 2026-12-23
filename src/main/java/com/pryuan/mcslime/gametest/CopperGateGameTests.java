package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlockEntity;
import com.pryuan.mcslime.block.PortalSwitchFlow;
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

/** The barred copper gate: put down whole, straight or askew, shut to a player, and opened by a switch (sky buildings, 2026-12-23). */
final class CopperGateGameTests {
    private CopperGateGameTests() {}

    private static final int R = 14;

    private static LabyrinthCopperGateBlock gate() {
        return McSlimeBlocks.LABYRINTH_COPPER_GATE.get();
    }

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 7, R))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 7, R))) {
            if (level.getBlockState(p).is(gate())) out.put(p.immutable(), level.getBlockState(p));
        }
        return out;
    }

    /** A player looking {@code yaw} degrees round from south puts a gate on the floor at {@code at}. */
    private static void put(GameTestHelper helper, BlockPos at, float yaw) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        double a = Math.toRadians(yaw);
        player.setPos(at.getX() + 0.5 + 6 * Math.sin(a), at.getY(), at.getZ() + 0.5 - 6 * Math.cos(a));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        ItemStack stack = new ItemStack(gate());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at.below()).relative(Direction.UP, 0.5), Direction.UP, at.below(), false)));
    }

    /** Whether somebody as wide as a player finds room at every step of the way through the gate's middle, or at none. */
    private static boolean room(ServerLevel level, Vec3 at) {
        return level.noCollision(AABB.ofSize(at.add(0, 0.95, 0), 0.6, 1.8, 0.6));
    }

    private static Vec3 along(int turn) {
        double a = Math.toRadians(45 * turn);
        return new Vec3(Math.cos(a), 0, -Math.sin(a));
    }

    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 144, 0));
        for (int eighth = 0; eighth < 8; eighth++) {
            float yaw = 45 * eighth - 180;
            arena(level, c);
            int turn = Math.floorMod(-eighth, 4), want = turn % 2 == 0 ? 14 : 10;
            BlockPos taken = c.above(2);
            level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
            put(helper, c, yaw);
            if (!found(level, c).isEmpty()) { helper.fail("a gate should not go down where a cell is taken"); return; }
            level.setBlock(taken, Blocks.AIR.defaultBlockState(), 3);
            put(helper, c, yaw);
            Map<BlockPos, BlockState> is = found(level, c);
            if (is.size() != want || is.values().stream().anyMatch(s -> s.getValue(LabyrinthCopperGateBlock.TURN) != turn)) {
                helper.fail("looking " + yaw + " a gate should be " + want + " cells turned " + turn + ", got " + is.size() + " " + is.values().stream().findAny().orElse(null));
                return;
            }
            BlockPos origin = LabyrinthCopperGateBlock.originOf(is.get(c), c);
            if (!is.equals(gate().cells(origin, turn)) || !(level.getBlockEntity(origin) instanceof LabyrinthCopperGateBlockEntity)) { helper.fail("the cells of a gate turned " + turn + " are not where it says"); return; }
            // nobody slips past it, between its cells either: all along its line there is no room for a player
            Vec3 middle = LabyrinthCopperGateBlock.middle(origin, turn).subtract(0, LabyrinthCopperGateBlock.HEIGHT / 2.0, 0);
            for (double t = -1.9; t <= 1.9; t += 0.1) {
                if (room(level, middle.add(along(turn).scale(t)))) { helper.fail("there is a way through a shut gate turned " + turn + ", " + t + " from its middle"); return; }
            }
            // turned and mirrored as a structure is, it is a gate again
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                Map<BlockPos, BlockState> to = new HashMap<>();
                is.forEach((p, s) -> {
                    BlockPos q = p.subtract(c);
                    q = new BlockPos(m == Mirror.FRONT_BACK ? -q.getX() : q.getX(), q.getY(), m == Mirror.LEFT_RIGHT ? -q.getZ() : q.getZ()).rotate(r);
                    to.put(q, s.mirror(m).rotate(r));
                });
                var one = to.entrySet().iterator().next();
                if (!to.equals(gate().cells(LabyrinthCopperGateBlock.originOf(one.getValue(), one.getKey()), one.getValue().getValue(LabyrinthCopperGateBlock.TURN)))) {
                    helper.fail("a gate turned " + turn + " falls apart when it is " + m + " and " + r);
                    return;
                }
            }
            Player player = helper.makeMockPlayer(GameType.CREATIVE);
            BlockPos hit = is.keySet().iterator().next();
            gate().playerWillDestroy(level, hit, level.getBlockState(hit), player);
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!found(level, c).isEmpty()) { helper.fail("a broken gate should go whole, " + found(level, c).size() + " cells are left"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    static void opens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 134, 0)), straight = c.offset(-8, 0, 0), askew = c.offset(6, 0, 1), third = c.offset(0, 0, 11);
        arena(level, c);
        gate().cells(straight, 0).forEach((p, s) -> level.setBlock(p, s, 3));
        gate().cells(askew, 1).forEach((p, s) -> level.setBlock(p, s, 3));
        List<Vec3> ways = List.of(Vec3.atBottomCenterOf(straight).add(1.5, 0, 0), Vec3.atBottomCenterOf(askew).add(1, 0, -1));
        BlockPos button = c.offset(0, 0, -8);
        level.setBlock(button, McSlimeBlocks.PORTAL_SWITCH.get().defaultBlockState(), 3);
        for (Vec3 w : ways) if (room(level, w)) { helper.fail("a gate should be shut at first"); return; }
        List<Vec3> heard = new ArrayList<>(), pressed = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> {
            if (e.getLevel() != level || e.getSound() == null || e.getPosition().distanceTo(Vec3.atCenterOf(c)) >= 20) return;
            if (e.getSound().value() == McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get()) heard.add(e.getPosition());
            if (e.getSound().value() == McSlimeSounds.LABYRINTH_SWITCH_PRESS.get() || e.getSound().value() == McSlimeSounds.PORTAL_SWITCH_ACTIVATE.get()) pressed.add(e.getPosition());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, ear);
        PortalSwitchFlow.press(level, button);
        PortalSwitchFlow.press(level, button);               // it is on already: nothing more happens
        // a redstone signal opens one too
        gate().cells(third, 2).forEach((p, s) -> level.setBlock(p, s, 3));
        level.setBlock(third.offset(1, 0, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        helper.runAfterDelay(LabyrinthCopperGateBlockEntity.SINK / 2, () -> {
            for (BlockPos o : List.of(straight, askew, third)) {
                BlockPos foot = o, head = o.offset(o == askew ? 1 : o == straight ? 1 : 0, 3, o == askew ? -1 : o == third ? -1 : 0);
                if (level.getBlockState(foot).getValue(LabyrinthCopperGateBlock.GATE) != LabyrinthCopperGateBlock.Gate.SINKING
                        || level.getBlockState(head).getValue(LabyrinthCopperGateBlock.GATE) != LabyrinthCopperGateBlock.Gate.OPEN) {
                    helper.fail("half way down a gate's top row should be open and its foot not yet: " + level.getBlockState(foot) + ", " + level.getBlockState(head));
                }
            }
        });
        helper.runAfterDelay(LabyrinthCopperGateBlockEntity.SINK + 4, () -> {
            NeoForge.EVENT_BUS.unregister(ear);
            List<Vec3> from = List.of(LabyrinthCopperGateBlock.middle(straight, 0), LabyrinthCopperGateBlock.middle(askew, 1), LabyrinthCopperGateBlock.middle(third, 2));
            if (heard.size() != 3 || from.stream().anyMatch(m -> heard.stream().noneMatch(h -> h.distanceTo(m) < 0.01))) { helper.fail("three gates should be heard once each, from their middles " + from + ": " + heard); return; }
            if (pressed.size() != 1) { helper.fail("the switch should be heard once: " + pressed); return; }
            for (BlockState s : found(level, c).values()) if (s.getValue(LabyrinthCopperGateBlock.GATE) != LabyrinthCopperGateBlock.Gate.OPEN) { helper.fail("a cell is still " + s); return; }
            for (Vec3 w : ways) if (!room(level, w)) { helper.fail("an open gate should let a player through at " + w); return; }
            if (found(level, c).size() != 14 + 10 + 14) { helper.fail("the open gates should still be there"); return; }
            arena(level, c);
            helper.succeed();
        });
    }
}
