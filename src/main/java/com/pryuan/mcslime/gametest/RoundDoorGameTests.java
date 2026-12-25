package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlockEntity;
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

/** The round door: put down whole, shut to a player, opened by a button near it or by redstone, and a way through afterwards (2026-12-24); the bronze door works the same way. */
final class RoundDoorGameTests {
    private RoundDoorGameTests() {}

    private static final int R = 12;

    private static LabyrinthRoundDoorBlock door() {
        return McSlimeBlocks.LABYRINTH_ROUND_DOOR.get();
    }

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 6, R))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c) {
        return found(level, c, door());
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c, Block door) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, 6, R))) {
            if (level.getBlockState(p).is(door)) out.put(p.immutable(), level.getBlockState(p));
        }
        return out;
    }

    /** A player who looks {@code look} puts a door on the floor at {@code at}. */
    private static void put(GameTestHelper helper, BlockPos at, Direction look) {
        put(helper, at, look, door());
    }

    private static void put(GameTestHelper helper, BlockPos at, Direction look, Block door) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 from = Vec3.atBottomCenterOf(at.relative(look, -6));
        player.setPos(from.x, from.y, from.z);
        player.setYRot(look.toYRot());
        player.setYHeadRot(look.toYRot());
        ItemStack stack = new ItemStack(door);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at.below()).relative(Direction.UP, 0.5), Direction.UP, at.below(), false)));
    }

    /** Whether somebody as big as a player has room with the feet {@code up} blocks over the hole's foot, {@code right} of the middle of the wall and {@code out} before it. */
    private static boolean room(ServerLevel level, BlockPos middle, Direction facing, double right, double up, double out) {
        Vec3 a = Vec3.atLowerCornerOf(facing.getCounterClockWise().getUnitVec3i()), f = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        Vec3 feet = Vec3.atBottomCenterOf(middle.below(2)).add(a.scale(right)).add(f.scale(out - 0.5)).add(0, up, 0);
        return level.noCollision(AABB.ofSize(feet.add(0, 0.9, 0), 0.6, 1.8, 0.6));
    }

    /** The way through the middle, a pixel over the hole's foot where the tube's floor is. */
    private static boolean through(ServerLevel level, BlockPos middle, Direction facing) {
        return through(level, middle, facing, 0, 0.0635);
    }

    private static boolean through(ServerLevel level, BlockPos middle, Direction facing, double right, double up) {
        for (double out = -2; out <= 2; out += 0.1) if (!room(level, middle, facing, right, up, out)) return false;
        return true;
    }

    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 114, 0)), middle = c.above(2);
        for (Direction look : Direction.Plane.HORIZONTAL) {
            Direction facing = look.getOpposite();
            arena(level, c);
            BlockPos taken = c.above(4).relative(look).relative(look.getClockWise(), 2);
            level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
            put(helper, c, look);
            if (!found(level, c).isEmpty()) { helper.fail("a door should not go down where a cell is taken"); return; }
            level.setBlock(taken, Blocks.AIR.defaultBlockState(), 3);
            put(helper, c, look);
            Map<BlockPos, BlockState> is = found(level, c);
            if (!is.equals(door().cells(middle, facing))) { helper.fail("looking " + look + " a door should be 50 cells with its front to the player, got " + is.size() + " " + is.values().stream().findAny().orElse(null)); return; }
            for (var e : is.entrySet()) if (!LabyrinthRoundDoorBlock.middleOf(e.getValue(), e.getKey()).equals(middle)) { helper.fail(e + " does not know the door's middle"); return; }
            if (!(level.getBlockEntity(c) instanceof LabyrinthRoundDoorBlockEntity be) || !be.middle().equals(middle)) { helper.fail("the lowest middle cell should know when the leaf sinks"); return; }
            for (double right = -2.2; right <= 2.2; right += 0.2) for (double up = 0; up <= 3.2; up += 0.2) {
                if (room(level, middle, facing, right, up, 0)) { helper.fail("there is a way through a shut door facing " + facing + ", " + right + " right and " + up + " up"); return; }
            }
            // turned and mirrored as a structure is, it is a door again
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                Map<BlockPos, BlockState> to = new HashMap<>();
                is.forEach((p, s) -> {
                    BlockPos q = p.subtract(c);
                    q = new BlockPos(m == Mirror.FRONT_BACK ? -q.getX() : q.getX(), q.getY(), m == Mirror.LEFT_RIGHT ? -q.getZ() : q.getZ()).rotate(r);
                    to.put(q, s.mirror(m).rotate(r));
                });
                var one = to.entrySet().iterator().next();
                if (!to.equals(door().cells(LabyrinthRoundDoorBlock.middleOf(one.getValue(), one.getKey()), one.getValue().getValue(LabyrinthRoundDoorBlock.FACING)))) {
                    helper.fail("a door facing " + facing + " falls apart when it is " + m + " and " + r);
                    return;
                }
            }
            Player player = helper.makeMockPlayer(GameType.CREATIVE);
            BlockPos hit = is.keySet().iterator().next();
            door().playerWillDestroy(level, hit, level.getBlockState(hit), player);
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!found(level, c).isEmpty()) { helper.fail("a broken door should go whole, " + found(level, c).size() + " cells are left"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    private record Door(BlockPos middle, Direction facing) {
        BlockState at(ServerLevel level, int part) {
            return level.getBlockState(LabyrinthRoundDoorBlock.cell(middle, facing, part));
        }
    }

    static void opens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 92, 0));
        arena(level, c);
        Door one = new Door(c.offset(-6, 2, 0), Direction.SOUTH), two = new Door(c.offset(7, 2, 0), Direction.EAST), third = new Door(c.offset(0, 2, 9), Direction.NORTH);
        List<Door> all = List.of(one, two, third);
        List<Vec3> heard = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> {
            if (e.getLevel() == level && e.getSound() != null && e.getPosition().distanceTo(Vec3.atCenterOf(c)) < 20
                    && e.getSound().value() == McSlimeSounds.LABYRINTH_BRONZE_DOOR_OPEN.get()) heard.add(e.getPosition());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, ear);
        for (Door d : List.of(one, two)) door().cells(d.middle, d.facing).forEach((p, s) -> level.setBlock(p, s, 3));
        String wrong = null;
        if (through(level, one.middle, one.facing) || through(level, two.middle, two.facing)) wrong = "a door should be shut at first";
        else if (LabyrinthRoundDoorBlock.openNear(level, c.above(40)) != 0) wrong = "a button 40 blocks away reaches no door";
        else if (one.at(level, 0).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.SHUT) wrong = "nobody has pressed anything yet";
        else if (LabyrinthRoundDoorBlock.openNear(level, c) != 2) wrong = "a button should find both doors";
        else if (LabyrinthRoundDoorBlock.openNear(level, c) != 2) wrong = "the doors are still there for a second button";
        else if (LabyrinthRoundDoorBlock.open(level, one.middle)) wrong = "a door that is opening cannot be opened again";
        else for (Door d : List.of(one, two)) for (int part = 0; part < 50; part++) {
            if (d.at(level, part).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.SINKING) wrong = "all of a door sets off at once, part " + part + " does not";
        }
        if (wrong != null) { NeoForge.EVENT_BUS.unregister(ear); helper.fail(wrong); return; }
        // a redstone signal at any of its cells opens one too
        door().cells(third.middle, third.facing).forEach((p, s) -> level.setBlock(p, s, 3));
        level.setBlock(third.middle.offset(3, 0, 0), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        helper.runAfterDelay(LabyrinthRoundDoorBlockEntity.SINK / 2, () -> {
            for (Door d : all) for (int part = 0; part < 50; part++) {
                Gate want = part / 5 % 5 < 2 ? Gate.OPEN : Gate.SINKING;
                if (d.at(level, part).getValue(LabyrinthRoundDoorBlock.GATE) != want) { helper.fail("half way down a door's two upper rows should be open and the others not yet: part " + part + " is " + d.at(level, part)); return; }
            }
        });
        helper.runAfterDelay(LabyrinthRoundDoorBlockEntity.SINK + 4, () -> {
            NeoForge.EVENT_BUS.unregister(ear);
            if (heard.size() != 3 || all.stream().anyMatch(d -> heard.stream().noneMatch(h -> h.distanceTo(Vec3.atCenterOf(d.middle)) < 0.01))) { helper.fail("three doors should be heard once each, from their middles: " + heard); return; }
            for (Door d : all) {
                for (int part = 0; part < 50; part++) if (d.at(level, part).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.OPEN) { helper.fail("a cell is still " + d.at(level, part)); return; }
                if (!through(level, d.middle, d.facing)) { helper.fail("an open door should let a player through, facing " + d.facing); return; }
                // the tube is round: beside its foot there is no room, higher up there is
                if (room(level, d.middle, d.facing, 1.6, 0.0635, 0) || room(level, d.middle, d.facing, -1.6, 0.0635, 0) || !room(level, d.middle, d.facing, 1.6, 1.4, 0)) { helper.fail("the open door's tube should be round, facing " + d.facing); return; }
            }
            if (LabyrinthRoundDoorBlock.openNear(level, c) != 3 || heard.size() != 3) { helper.fail("an open door stays open"); return; }
            arena(level, c);
            helper.succeed();
        });
    }

    /** The bronze door at the foot of the switch room's well: whole by hand, shut to a player, and once opened a way out over its sill for good. */
    static void bronze(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LabyrinthRoundDoorBlock door = McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get();
        BlockPos c = helper.absolutePos(new BlockPos(0, 232, 0)), middle = c.above(2);
        double sill = 6.0 / 16 + 0.001;
        for (Direction look : Direction.Plane.HORIZONTAL) {
            Direction facing = look.getOpposite();
            arena(level, c);
            put(helper, c, look, door);
            Map<BlockPos, BlockState> is = found(level, c, door);
            if (!is.equals(door.cells(middle, facing))) { helper.fail("looking " + look + " a bronze door should be 50 cells with its front to the player, got " + is.size()); return; }
            for (double right = -2.2; right <= 2.2; right += 0.2) for (double up = 0; up <= 3.2; up += 0.2) {
                if (room(level, middle, facing, right, up, 0.5)) { helper.fail("there is a way through a shut bronze door facing " + facing + ", " + right + " right and " + up + " up"); return; }
            }
            BlockPos hit = is.keySet().iterator().next();
            door.playerWillDestroy(level, hit, level.getBlockState(hit), helper.makeMockPlayer(GameType.CREATIVE));
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!found(level, c, door).isEmpty()) { helper.fail("a broken bronze door should go whole, " + found(level, c, door).size() + " cells are left"); return; }
        }
        Door one = new Door(middle, Direction.WEST);
        arena(level, c);
        door.cells(middle, one.facing).forEach((p, s) -> level.setBlock(p, s, 3));
        if (!LabyrinthRoundDoorBlock.open(level, LabyrinthRoundDoorBlock.cell(middle, one.facing, 37))) { helper.fail("any of its cells opens a shut door"); return; }
        if (LabyrinthRoundDoorBlock.open(level, middle)) { helper.fail("a door that is opening cannot be opened again"); return; }
        helper.runAfterDelay(LabyrinthRoundDoorBlockEntity.SINK / 2, () -> {
            for (int part = 0; part < 50; part++) {
                Gate want = part / 5 % 5 < 2 ? Gate.OPEN : Gate.SINKING;
                if (one.at(level, part).getValue(LabyrinthRoundDoorBlock.GATE) != want) { helper.fail("half way down the bronze door's two upper rows should be open and the others not yet: part " + part + " is " + one.at(level, part)); return; }
            }
        });
        helper.runAfterDelay(LabyrinthRoundDoorBlockEntity.SINK + 4, () -> {
            for (int part = 0; part < 50; part++) if (one.at(level, part).getValue(LabyrinthRoundDoorBlock.GATE) != Gate.OPEN) { helper.fail("a cell is still " + one.at(level, part)); return; }
            for (double right : new double[]{-1.4, 0, 1.4}) if (!through(level, middle, one.facing, right, sill)) { helper.fail("an open bronze door should let a player through, " + right + " right of its middle"); return; }
            if (room(level, middle, one.facing, 1.6, sill, 0) || room(level, middle, one.facing, -1.6, sill, 0) || room(level, middle, one.facing, 1.4, 1.6, 0)) { helper.fail("the arch should stand round the way through"); return; }
            for (double out : new double[]{-1.7, 0, 1.7}) if (room(level, middle, one.facing, 0, 0.3, out)) { helper.fail("the sill should be there to step on, " + out + " before the wall's middle"); return; }
            if (LabyrinthRoundDoorBlock.openNear(level, c) != 1 || LabyrinthRoundDoorBlock.open(level, middle)) { helper.fail("an open door stays open"); return; }
            arena(level, c);
            helper.succeed();
        });
    }
}
