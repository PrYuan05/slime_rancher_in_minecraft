package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.LabyrinthPipeBlock;
import com.pryuan.mcslime.block.LabyrinthWindmillHubBlock;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.block.ShadowSundialDoorBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * Blocks placed by hand (user 2026-12-22, after the creative placement audit): pipes go down whole, the plort door and
 * the windmill in the map's size, harmonizers, hives and the sundial door turned to the player. Each is really used on
 * a block, looking all four ways. Everything is built in the air over the test, each test at its own height.
 */
final class HandPlacementGameTests {
    private HandPlacementGameTests() {}

    private static final int R = 7, H = 8;

    /** A pipe block and how many cells one placed section has. */
    private record Pipe(Block block, int cells) {}

    private static List<Pipe> all() {
        return List.of(new Pipe(McSlimeBlocks.LABYRINTH_PIPE.get(), 4), new Pipe(McSlimeBlocks.LABYRINTH_PIPE_RING.get(), 4),
                new Pipe(McSlimeBlocks.LABYRINTH_PIPE_BEND.get(), 8), new Pipe(McSlimeBlocks.LABYRINTH_PIPE_MED.get(), 8),
                new Pipe(McSlimeBlocks.LABYRINTH_PIPE_LARGE.get(), 16), new Pipe(McSlimeBlocks.LABYRINTH_PIPE_TROUGH.get(), 6));
    }

    /** An empty box round {@code c} with a stone floor under it. */
    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, H, R))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Uses one {@code block} item in survival on {@code face} of {@code on}, looking {@code look}; whether it was used up. */
    private static boolean use(GameTestHelper helper, Block block, BlockPos on, Direction face, Direction look) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atCenterOf(on).relative(look.getOpposite(), 4);
        player.setPos(at.x, at.y, at.z);
        player.setYRot(look.toYRot());
        ItemStack stack = new ItemStack(block);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false)));
        return player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty();
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c, Block block) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, H, R))) {
            BlockState s = level.getBlockState(p);
            if (s.is(block)) out.put(p.immutable(), s);
        }
        return out;
    }

    private static Direction.Axis axisOf(BlockState s) {
        return s.hasProperty(LabyrinthPipeBlock.AXIS) ? s.getValue(LabyrinthPipeBlock.AXIS) : null;
    }

    /** Whole, every piece a different one, on the floor; then a second one from its end stands in line with it. */
    static void pipes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 40, 0));
        for (Pipe pipe : all()) {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                for (boolean wall : new boolean[] {false, true}) {
                    String what = pipe.block + (wall ? " on a wall" : " on the floor") + " looking " + look;
                    arena(level, c);
                    BlockPos on = c.below();
                    Direction face = Direction.UP;
                    if (wall) {
                        on = c.relative(look);
                        face = look.getOpposite();
                        level.setBlock(on, Blocks.STONE.defaultBlockState(), 3);
                    }
                    boolean used = use(helper, pipe.block, on, face, look);
                    Map<BlockPos, BlockState> first = found(level, c, pipe.block);
                    if (!used || first.size() != pipe.cells || new HashSet<>(first.values()).size() != pipe.cells) {
                        helper.fail(what + ": used " + used + ", expected " + pipe.cells + " different pieces, got " + first);
                        return;
                    }
                    if (!first.containsKey(c)) { helper.fail(what + ": no piece in the clicked cell"); return; }
                    Direction.Axis axis = axisOf(first.get(c));
                    if (axis != null && axis != face.getAxis()) { helper.fail(what + " runs along " + axis); return; }

                    // on from the end: the same section one step further, whichever of its cells is clicked
                    if (pipe.cells == 8 && axis == null) continue;   // a bend has no straight end
                    boolean trough = pipe.block == McSlimeBlocks.LABYRINTH_PIPE_TROUGH.get();
                    Direction step = trough && !wall ? look.getOpposite() : face;
                    for (BlockPos end : first.keySet()) {
                        found(level, c, pipe.block).keySet().stream().filter(p -> !first.containsKey(p))
                                .forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                        use(helper, pipe.block, end, step, look);
                        Map<BlockPos, BlockState> want = new HashMap<>(first);
                        first.forEach((p, s) -> want.put(p.relative(step), s));
                        Map<BlockPos, BlockState> got = found(level, c, pipe.block);
                        if (!got.equals(want)) { helper.fail(what + ": going on from " + end.subtract(c) + " is out of line: " + got); return; }
                    }
                }
            }
        }
        // a bend on a pipe's end stands in line with it
        Block pipe = McSlimeBlocks.LABYRINTH_PIPE.get(), bend = McSlimeBlocks.LABYRINTH_PIPE_BEND.get();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            arena(level, c);
            level.setBlock(c.relative(look), Blocks.STONE.defaultBlockState(), 3);
            use(helper, pipe, c.relative(look), look.getOpposite(), look);
            Map<BlockPos, BlockState> first = found(level, c, pipe);
            use(helper, bend, c, look.getOpposite(), look);
            Map<BlockPos, BlockState> joint = found(level, c, bend);
            for (BlockPos p : first.keySet()) {
                if (joint.size() != 8 || !joint.containsKey(p.relative(look.getOpposite())) || !joint.containsKey(p.relative(look.getOpposite(), 2))) {
                    helper.fail("a bend on a pipe looking " + look + " is out of line: " + joint.keySet());
                    return;
                }
            }
        }
        arena(level, c);
        helper.succeed();
    }

    /** One block in the way of any one piece: nothing is placed, nothing is replaced, the item is kept. */
    static void pipesBlocked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 60, 0));
        for (Pipe pipe : all()) {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                arena(level, c);
                use(helper, pipe.block, c.below(), Direction.UP, look);
                for (BlockPos cell : found(level, c, pipe.block).keySet()) {
                    if (cell.equals(c)) continue;
                    // another pipe is in the way like any other block
                    for (BlockState inTheWay : List.of(Blocks.GOLD_BLOCK.defaultBlockState(), McSlimeBlocks.LABYRINTH_PIPE_THIN.get().defaultBlockState())) {
                        arena(level, c);
                        level.setBlock(cell, inTheWay, 3);
                        boolean used = use(helper, pipe.block, c.below(), Direction.UP, look);
                        if (used || !found(level, c, pipe.block).isEmpty() || !level.getBlockState(cell).is(inTheWay.getBlock())) {
                            helper.fail(pipe.block + " looking " + look + " with " + inTheWay + " at " + cell.subtract(c) + ": should not be placed");
                            return;
                        }
                    }
                }
            }
        }
        arena(level, c);
        helper.succeed();
    }

    static void doorAndWindmill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 80, 0));
        Block door = McSlimeBlocks.PLORT_DOOR.get(), part = McSlimeBlocks.PLORT_DOOR_PART.get();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            Direction.Axis across = look.getClockWise().getAxis();
            arena(level, c);
            boolean used = use(helper, door, c.below(), Direction.UP, look);
            BlockState s = level.getBlockState(c);
            if (!used || !s.is(door) || s.getValue(PlortDoorBlock.AXIS) != across
                    || !(level.getBlockEntity(c) instanceof PlortDoorBlockEntity be) || be.width() != 3 || be.height() != 3) {
                helper.fail("a door placed looking " + look + " should be 3 x 3 across " + across + ", got " + s);
                return;
            }
            Map<BlockPos, BlockState> parts = found(level, c, part);
            for (BlockPos p : PlortDoorBlockEntity.cells(c, across, 3, 3)) {
                if (p.getY() < c.getY() || !p.equals(c) && !parts.containsKey(p)) { helper.fail("the door looking " + look + " misses " + p.subtract(c)); return; }
            }
            if (parts.size() != 8) { helper.fail("a 3 x 3 door has 8 parts, got " + parts.size()); return; }
            for (BlockPos cell : parts.keySet()) {
                arena(level, c);
                level.setBlock(cell, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
                if (use(helper, door, c.below(), Direction.UP, look) || !found(level, c, door).isEmpty() || !found(level, c, part).isEmpty()) {
                    helper.fail("a door without room at " + cell.subtract(c) + " should not be placed");
                    return;
                }
            }
            // the windmill on a wall
            arena(level, c);
            level.setBlock(c.relative(look), Blocks.STONE.defaultBlockState(), 3);
            use(helper, McSlimeBlocks.LABYRINTH_WINDMILL_HUB.get(), c.relative(look), look.getOpposite(), look);
            BlockState hub = level.getBlockState(c);
            if (!hub.is(McSlimeBlocks.LABYRINTH_WINDMILL_HUB.get()) || hub.getValue(LabyrinthWindmillHubBlock.SCALE) != 4
                    || hub.getValue(LabyrinthWindmillHubBlock.FACING) != look.getOpposite()) {
                helper.fail("a windmill placed looking " + look + " should be scale 4 facing the player, got " + hub);
                return;
            }
        }
        // a structure's door and windmill keep what they are given, and saves without a size stay as they were
        arena(level, c);
        level.setBlock(c, door.defaultBlockState(), 3);
        if (!(level.getBlockEntity(c) instanceof PlortDoorBlockEntity plain) || plain.width() != 1 || plain.height() != 1) {
            helper.fail("a door that is not placed by hand should stay 1 x 1 until it is given a size");
            return;
        }
        plain.setSize(5, 5);
        if (plain.width() != 5 || plain.height() != 5) { helper.fail("a given door size should stay"); return; }
        if (McSlimeBlocks.LABYRINTH_WINDMILL_HUB.get().defaultBlockState().getValue(LabyrinthWindmillHubBlock.SCALE) != 1) {
            helper.fail("the windmill's default scale should still be 1");
            return;
        }
        arena(level, c);
        helper.succeed();
    }

    /** Harmonizers, hives (standing and hanging) and the sundial door follow the player; old saves and other nodes do not change. */
    static void facing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 100, 0));
        List<Block> harmonizers = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof HarmonizerBlock).toList();
        if (harmonizers.size() != 5) { helper.fail("expected 5 harmonizers, got " + harmonizers); return; }
        Block hive = McSlimeBlocks.RESOURCE_NODE_HIVE.get(), sundial = McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            Direction front = look.getOpposite();
            for (Block h : harmonizers) {
                arena(level, c);
                use(helper, h, c.below(), Direction.UP, look);
                BlockState s = level.getBlockState(c);
                if (!s.is(h) || s.getValue(HarmonizerBlock.FACING) != front || !level.getBlockState(c.above()).is(McSlimeBlocks.PRISMA_UPPER.get())) {
                    helper.fail(h + " placed looking " + look + " should face " + front + " with its upper half, got " + s);
                    return;
                }
                arena(level, c);
                level.setBlock(c.above(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
                if (use(helper, h, c.below(), Direction.UP, look) || !level.getBlockState(c).isAir()) { helper.fail(h + " should need room above"); return; }
            }
            arena(level, c);
            use(helper, hive, c.below(), Direction.UP, look);
            BlockState lower = level.getBlockState(c), upper = level.getBlockState(c.above());
            if (!lower.is(hive) || !upper.is(hive) || lower.getValue(ResourceNodeBlock.HIVE_FACING) != front
                    || upper.getValue(ResourceNodeBlock.HIVE_FACING) != front) {
                helper.fail("a hive placed looking " + look + " should face " + front + " in both halves, got " + lower + " and " + upper);
                return;
            }
            // its post stands on the player's right, in both halves' collision
            Direction right = look.getClockWise();
            for (BlockPos p : List.of(c, c.above())) {
                VoxelShape shape = level.getBlockState(p).getCollisionShape(level, p);
                double toRight = edge(shape, right), toLeft = edge(shape, right.getOpposite());
                if (toRight < 0.49 || toLeft > 0.4) { helper.fail("the hive's post looking " + look + " is not on the right: " + toRight + " / " + toLeft); return; }
            }
            arena(level, c);
            level.setBlock(c.above(3), Blocks.STONE.defaultBlockState(), 3);
            use(helper, hive, c.above(3), Direction.DOWN, look);
            BlockState main = level.getBlockState(c.above(2)), aux = level.getBlockState(c.above());
            if (!main.is(hive) || !aux.is(hive) || !main.getValue(ResourceNodeBlock.HANGING) || main.getValue(ResourceNodeBlock.HIVE_FACING) != front
                    || aux.getValue(ResourceNodeBlock.HIVE_FACING) != front) {
                helper.fail("a hanging hive looking " + look + ": " + main + " and " + aux);
                return;
            }
            arena(level, c);
            level.setBlock(c.above(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            level.setBlock(c, Blocks.AIR.defaultBlockState(), 3);
            if (use(helper, hive, c.below(), Direction.UP, look) || !level.getBlockState(c).isAir()) { helper.fail("a hive should need two free cells"); return; }

            arena(level, c);
            use(helper, sundial, c.below(), Direction.UP, look);
            BlockState door = level.getBlockState(c);
            if (!door.is(sundial) || door.getValue(ShadowSundialDoorBlock.AXIS) != look.getClockWise().getAxis()
                    || !Block.isShapeFullBlock(door.getCollisionShape(level, c))) {
                helper.fail("a sundial door placed looking " + look + ": " + door);
                return;
            }
        }
        // saved before they could turn: no facing in the data, and they stand as they did
        for (Block b : List.of(harmonizers.get(0), hive)) {
            CompoundTag tag = NbtUtils.writeBlockState(b.defaultBlockState());
            tag.getCompoundOrEmpty("properties").remove("facing");
            if (tag.toString().contains("facing")) { helper.fail("the old save still has a facing: " + tag); return; }
            BlockState old = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, tag);
            if (old != b.defaultBlockState() || !tag.toString().contains(BuiltInRegistries.BLOCK.getKey(b).toString())) {
                helper.fail("an old save of " + b + " reads as " + old);
                return;
            }
        }
        if (hive.defaultBlockState().getValue(ResourceNodeBlock.HIVE_FACING) != Direction.SOUTH
                || harmonizers.get(0).defaultBlockState().getValue(HarmonizerBlock.FACING) != Direction.SOUTH) {
            helper.fail("south is the way they stood before they could turn");
            return;
        }
        for (Block b : List.of(McSlimeBlocks.RESOURCE_NODE_MINERAL.get(), McSlimeBlocks.RESOURCE_NODE_GEYSER.get())) {
            if (b.defaultBlockState().hasProperty(ResourceNodeBlock.HIVE_FACING)) { helper.fail(b + " should not have a facing"); return; }
        }
        arena(level, c);
        helper.succeed();
    }

    /** How far {@code shape} reaches from the cell's middle toward {@code d}. */
    private static double edge(VoxelShape shape, Direction d) {
        return d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(d.getAxis()) - 0.5 : 0.5 - shape.min(d.getAxis());
    }
}
