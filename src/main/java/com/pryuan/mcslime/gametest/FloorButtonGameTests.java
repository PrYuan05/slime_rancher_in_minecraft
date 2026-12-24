package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlockEntity;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock.Press;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlockEntity;
import com.pryuan.mcslime.block.PortalSwitchFlow;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

/** The Labyrinth's round floor button: put down whole, walked onto, pressed once for good, and the gates and round doors it opens (2026-12-23). */
final class FloorButtonGameTests {
    private FloorButtonGameTests() {}

    private static final int R = 12;

    private static LabyrinthFloorButtonBlock button() {
        return McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get();
    }

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 5, R))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 5, R))) {
            if (level.getBlockState(p).is(button())) out.put(p.immutable(), level.getBlockState(p));
        }
        return out;
    }

    /** A player who looks {@code look} uses a button on the side {@code face} of the block behind {@code at}. */
    private static void put(GameTestHelper helper, BlockPos at, Direction look, Direction face, boolean rune) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 from = Vec3.atBottomCenterOf(at.relative(look, -6));
        player.setPos(from.x, from.y, from.z);
        player.setYRot(look.toYRot());
        player.setYHeadRot(look.toYRot());
        ItemStack stack = new ItemStack(rune ? McSlimeItems.LABYRINTH_FLOOR_BUTTON_RUNE_ITEM.get() : button().asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos on = at.relative(face, -1);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false)));
    }

    private static boolean room(ServerLevel level, Vec3 feet) {
        return level.noCollision(AABB.ofSize(feet.add(0, 0.91, 0), 0.6, 1.8, 0.6));
    }

    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 240, 0));
        for (Direction look : Direction.Plane.HORIZONTAL) for (boolean wall : new boolean[] {false, true}) for (boolean rune : new boolean[] {false, true}) {
            String how = (rune ? "with the sign, looking " : "looking ") + look + (wall ? " at a wall" : " at the floor");
            arena(level, c);
            if (wall) level.setBlock(c.relative(look), Blocks.STONE.defaultBlockState(), 3);
            Direction face = wall ? look.getOpposite() : Direction.UP, away = wall ? look.getOpposite() : look;
            BlockPos taken = c.relative(away, 1).above();                    // where the bell's top belongs
            level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
            put(helper, c, look, face, rune);
            if (!found(level, c).isEmpty()) { helper.fail(how + ": a button should not go down where a cell is taken"); return; }
            level.setBlock(taken, Blocks.AIR.defaultBlockState(), 3);
            put(helper, c, look, face, rune);
            Map<BlockPos, BlockState> is = found(level, c);
            if (!is.containsKey(c)) { helper.fail(how + ": no button went down"); return; }
            BlockPos origin = LabyrinthFloorButtonBlock.originOf(is.get(c), c);
            if (is.size() != LabyrinthFloorButtonBlock.PARTS || !is.equals(button().cells(origin, look.getOpposite(), rune))) { helper.fail(how + ": the button is not whole, " + is.size() + " cells: " + is); return; }
            // turned and mirrored as a structure is, it is a button again
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                Map<BlockPos, BlockState> to = new HashMap<>();
                is.forEach((p, s) -> {
                    BlockPos q = p.subtract(c);
                    q = new BlockPos(m == Mirror.FRONT_BACK ? -q.getX() : q.getX(), q.getY(), m == Mirror.LEFT_RIGHT ? -q.getZ() : q.getZ()).rotate(r);
                    to.put(q, s.mirror(m).rotate(r));
                });
                var one = to.entrySet().iterator().next();
                if (!to.equals(button().cells(LabyrinthFloorButtonBlock.originOf(one.getValue(), one.getKey()), one.getValue().getValue(LabyrinthFloorButtonBlock.FACING), rune))) {
                    helper.fail(how + ": the button falls apart when it is " + m + " and " + r);
                    return;
                }
            }
            // the platform is a low step all round, and no one walks through the bell
            Vec3 middle = Vec3.atBottomCenterOf(origin).add(1.5, 0, 1.5);
            double step = 2 / 16.0, stand = 1.55;
            for (int i = 0; i < 24; i++) {
                double a = Math.toRadians(15 * i);
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                if (!room(level, middle.add(out.scale(stand)).add(0, step, 0))) { helper.fail(how + ": no room to stand on the platform at " + 15 * i + " degrees"); return; }
                if (room(level, middle.add(out.scale(stand)).add(0, step - 0.05, 0))) { helper.fail(how + ": no platform to stand on at " + 15 * i + " degrees"); return; }
                if (room(level, middle.add(out.scale(0.4)).add(0, step + 1.25, 0))) { helper.fail(how + ": the bell is not solid at " + 15 * i + " degrees"); return; }
            }
            Player player = helper.makeMockPlayer(GameType.CREATIVE);
            BlockPos hit = origin.offset(wall ? 1 : 0, wall ? 1 : 0, 2);
            button().playerWillDestroy(level, hit, level.getBlockState(hit), player);
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!found(level, c).isEmpty()) { helper.fail(how + ": a broken button should go whole, " + found(level, c).size() + " cells are left"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    /** A shut round door that looks south, its front's middle at {@code middle}. */
    private static void doorway(ServerLevel level, BlockPos middle) {
        McSlimeBlocks.LABYRINTH_ROUND_DOOR.get().cells(middle, Direction.SOUTH).forEach((p, s) -> level.setBlock(p, s, 3));
    }

    static void presses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 250, 0)), gate = c.offset(-2, 0, 8), door = c.offset(2, 2, -8);
        arena(level, c);
        button().cells(c, Direction.EAST, false).forEach((p, s) -> level.setBlock(p, s, 3));
        McSlimeBlocks.LABYRINTH_COPPER_GATE.get().cells(gate, 0).forEach((p, s) -> level.setBlock(p, s, 3));
        doorway(level, door);
        List<Vec3> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> {
            if (e.getLevel() == level && e.getSound() != null && e.getSound().value() == McSlimeSounds.LABYRINTH_SWITCH_PRESS.get()
                    && e.getPosition().distanceTo(Vec3.atCenterOf(c)) < 16) heard.add(e.getPosition());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, ear);
        // with a Vacpack in the hand, as it is played: the block is asked first, then used as if by an empty hand
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack vacpack = new ItemStack(McSlimeItems.VACPACK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, vacpack);
        BlockPos at = c.offset(2, 1, 1);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        InteractionResult first = level.getBlockState(at).useItemOn(vacpack, level, player, InteractionHand.MAIN_HAND, hit);
        InteractionResult then = level.getBlockState(at).useWithoutItem(level, player, hit);
        List<BlockState> half = List.copyOf(found(level, c).values());
        InteractionResult again = level.getBlockState(at).useWithoutItem(level, player, hit);
        boolean twice = LabyrinthFloorButtonBlock.press(level, c);
        helper.runAfterDelay(Math.max(LabyrinthCopperGateBlockEntity.SINK, LabyrinthRoundDoorBlockEntity.SINK) + 4, () -> {
            NeoForge.EVENT_BUS.unregister(ear);
            if (!(first instanceof InteractionResult.TryEmptyHandInteraction) || !then.consumesAction()) { helper.fail("a player with a Vacpack should press the button: " + first + ", " + then); return; }
            if (half.size() != LabyrinthFloorButtonBlock.PARTS || half.stream().anyMatch(s -> s.getValue(LabyrinthFloorButtonBlock.PRESS) != Press.HALF)) { helper.fail("the whole button should be half way down at first: " + half); return; }
            if (again.consumesAction() || twice) { helper.fail("a pressed button should not be pressed again"); return; }
            Map<BlockPos, BlockState> is = found(level, c);
            if (is.size() != LabyrinthFloorButtonBlock.PARTS || is.values().stream().anyMatch(s -> s.getValue(LabyrinthFloorButtonBlock.PRESS) != Press.DOWN)) { helper.fail("the button should stay down: " + is); return; }
            if (is.get(at).getLightEmission(level, at) != 9) { helper.fail("the ring round a pressed disc should shine, got " + is.get(at).getLightEmission(level, at)); return; }
            if (heard.size() != 1 || heard.getFirst().distanceTo(Vec3.atLowerCornerOf(c).add(2, 1.5, 2)) > 0.01) { helper.fail("the button should be heard once, from its middle: " + heard); return; }
            if (level.getBlockState(gate).getValue(LabyrinthCopperGateBlock.GATE) != LabyrinthCopperGateBlock.Gate.OPEN) { helper.fail("the gate near it should be open: " + level.getBlockState(gate)); return; }
            if (level.getBlockState(door).getValue(LabyrinthRoundDoorBlock.GATE) != LabyrinthCopperGateBlock.Gate.OPEN) { helper.fail("the round door near it should be open: " + level.getBlockState(door)); return; }
            // a portal switch opens a round door too, and then looks for no portal
            arena(level, c);
            doorway(level, door);
            level.setBlock(c, McSlimeBlocks.PORTAL_SWITCH.get().defaultBlockState(), 3);
            String flag = PortalSwitchFlow.press(level, c);
            if (flag != null || level.getBlockState(door).getValue(LabyrinthRoundDoorBlock.GATE) != LabyrinthCopperGateBlock.Gate.SINKING) { helper.fail("a portal switch should open the round door and nothing else: " + flag + ", " + level.getBlockState(door)); return; }
            arena(level, c);
            helper.succeed();
        });
    }
}
