package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.LabyrinthBounceBloomBlock;
import com.pryuan.mcslime.block.LabyrinthBrassBandBlock;
import com.pryuan.mcslime.block.LabyrinthBrassRingBlock;
import com.pryuan.mcslime.block.LabyrinthPipeBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity;
import com.pryuan.mcslime.block.LabyrinthWindmillHubBlock;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.block.ShadowSundialDoorBlock;
import com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.item.LabyrinthWaterDiscItem;
import com.pryuan.mcslime.registry.McSlimeCreativeTabs;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
            level.destroyBlock(c, false);
            if (!found(level, c, part).isEmpty()) { helper.fail("a broken door leaves unseen solid parts"); return; }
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

    /** Harmonizers and hives (standing and hanging) follow the player; old saves and other nodes do not change. */
    static void facing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 100, 0));
        List<Block> harmonizers = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof HarmonizerBlock).toList();
        if (harmonizers.size() != 5) { helper.fail("expected 5 harmonizers, got " + harmonizers); return; }
        Block hive = McSlimeBlocks.RESOURCE_NODE_HIVE.get();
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

    /**
     * A whole 5 x 6 vault door each way, or none without room. Plorts fed into any of its cells count for all; a full
     * door opens in every cell, and only that door: the others, and one placed afterwards, stay shut.
     */
    static void sundialDoor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block block = McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get();
        Map<Direction, BlockPos> feet = new HashMap<>();
        int y = 120;
        for (Direction look : Direction.Plane.HORIZONTAL) {
            BlockPos c = helper.absolutePos(new BlockPos(0, y, 0));
            y += 15;
            feet.put(look, c);
            Direction.Axis across = look.getClockWise().getAxis();
            arena(level, c);
            boolean used = use(helper, block, c.below(), Direction.UP, look);
            Map<BlockPos, BlockState> door = found(level, c, block);
            HashSet<Integer> parts = new HashSet<>();
            HashSet<String> ids = new HashSet<>();
            for (var e : door.entrySet()) {
                BlockState s = e.getValue();
                BlockPos off = e.getKey().subtract(c);
                int part = s.getValue(ShadowSundialDoorBlock.PART);
                parts.add(part);
                ids.add(((ShadowSundialDoorBlockEntity) level.getBlockEntity(e.getKey())).getDoorId());
                if (s.getValue(ShadowSundialDoorBlock.AXIS) != across || s.getValue(ShadowSundialDoorBlock.STYLE) != ShadowSundialDoorBlock.Style.VAULT
                        || part != (5 - off.getY()) * 5 + off.get(across) + 3 || part > 5 && s.getCollisionShape(level, e.getKey()).isEmpty()) {
                    helper.fail("sundial door looking " + look + ", wrong cell at " + off + ": " + s);
                    return;
                }
            }
            if (!used || door.size() != 30 || parts.size() != 30 || ids.size() != 1) {
                helper.fail("sundial door looking " + look + ": used " + used + ", " + door.size() + " cells, " + parts.size() + " parts, ids " + ids);
                return;
            }
            for (BlockPos cell : door.keySet()) {
                if (cell.equals(c)) continue;
                arena(level, c);
                level.setBlock(cell, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
                if (use(helper, block, c.below(), Direction.UP, look) || !found(level, c, block).isEmpty()) {
                    helper.fail("a sundial door without room at " + cell.subtract(c) + " should not be placed");
                    return;
                }
            }
            arena(level, c);
            use(helper, block, c.below(), Direction.UP, look);
            // 2 plorts into the foot, and for the doors north and east 3 more into the cell beside it: 5 in all
            feed(helper, c, 2);
            if (look == Direction.NORTH || look == Direction.EAST) feed(helper, c.relative(across, 1), 3);
            int want = look == Direction.NORTH || look == Direction.EAST ? 5 : 2;
            for (BlockPos p : door.keySet()) {
                int got = ((ShadowSundialDoorBlockEntity) level.getBlockEntity(p)).getDepositedCount();
                if (got != want) { helper.fail("the door looking " + look + " counts " + got + " at " + p.subtract(c) + ", expected " + want); return; }
            }
        }
        if (block.defaultBlockState().getValue(ShadowSundialDoorBlock.PART) != 0) { helper.fail("the map's plain door should still be the default"); return; }
        BlockPos later = helper.absolutePos(new BlockPos(0, y, 0));
        helper.runAfterDelay(12, () -> {
            arena(level, later);
            use(helper, block, later.below(), Direction.UP, Direction.NORTH);
        });
        helper.runAfterDelay(30, () -> {
            for (var e : feet.entrySet()) {
                boolean open = e.getKey() == Direction.NORTH || e.getKey() == Direction.EAST;
                Map<BlockPos, BlockState> door = found(level, e.getValue(), block);
                if (door.size() != 30 || door.entrySet().stream().anyMatch(d -> d.getValue().getValue(ShadowSundialDoorBlock.OPEN) != open
                        || open && d.getValue().getCollisionShape(level, d.getKey()).isEmpty() == stoneOverVault(d.getValue().getValue(ShadowSundialDoorBlock.PART)))) {
                    helper.fail("the whole door looking " + e.getKey() + " should be " + (open ? "open" : "shut") + ": " + door);
                    return;
                }
                arena(level, e.getValue());
            }
            Map<BlockPos, BlockState> last = found(level, later, block);
            if (last.size() != 30 || last.values().stream().anyMatch(s -> s.getValue(ShadowSundialDoorBlock.OPEN))) {
                helper.fail("a door placed after another was opened should be whole and shut: " + last);
                return;
            }
            arena(level, later);
            helper.succeed();
        });
    }

    /** Which cells of a vault door hold some of the stone over its round top, which stays: the top row, and the outer ones of the two rows under it. */
    private static boolean stoneOverVault(int part) {
        int row = (part - 1) / 5, column = (part - 1) % 5;
        return row == 0 || row < 3 && (column == 0 || column == 4);
    }

    /** Uses {@code count} Shadow plorts on the door cell at {@code at}. */
    private static void feed(GameTestHelper helper, BlockPos at, int count) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack plorts = new ItemStack(McSlimeItems.SHADOW_PLORT.get(), count);
        player.setItemInHand(InteractionHand.MAIN_HAND, plorts);
        helper.getLevel().getBlockState(at).useItemOn(plorts, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    /** Breaks the block at {@code at} as a creative player does (ServerPlayerGameMode.destroyBlock's two steps). */
    private static void breakBy(GameTestHelper helper, BlockPos at, boolean sneaking) {
        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setShiftKeyDown(sneaking);
        BlockState s = level.getBlockState(at);
        s.getBlock().playerWillDestroy(level, at, s, player);
        level.removeBlock(at, false);
    }

    private static boolean dropped(ServerLevel level, BlockPos c) {
        return !level.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(24)).isEmpty();
    }

    /** The cells of {@code cells} where {@code block} still is. */
    private static List<BlockPos> left(ServerLevel level, List<BlockPos> cells, Block block) {
        return cells.stream().filter(p -> level.getBlockState(p).is(block)).toList();
    }

    /** Puts a ring down as a structure does, and lists its cells in index order. */
    private static List<BlockPos> ring(ServerLevel level, LabyrinthBrassRingBlock ring, BlockPos bottomLeft, Direction facing) {
        LabyrinthBrassRingBlock.place(level, bottomLeft, facing, ring, Block.UPDATE_CLIENTS);
        return ring.cells().stream()
                .map(c -> com.pryuan.mcslime.block.BrassFrameGeometry.offset(bottomLeft, facing, c[0], c[1])).toList();
    }

    /**
     * A player who breaks any cell of a brass ring takes that ring away and no other: not one of the same size touching
     * it at the side, on top or in front, nor one of another size inside it. Sneaking takes one cell, and so does
     * everything that is not a player. A corner put between two bands takes the turn and the width that they have.
     */
    static void brassRings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 200, 0));
        LabyrinthBrassRingBlock small = (LabyrinthBrassRingBlock) McSlimeBlocks.LABYRINTH_BRASS_RING_D2.get();
        for (LabyrinthBrassRingBlock block : McSlimeBlocks.labyrinthBrassRings()) {
            int d = block.diameter();
            for (Direction facing : d <= 7 ? Direction.values() : new Direction[] {Direction.NORTH, Direction.EAST, Direction.UP}) {
                String what = block.modelName() + " facing " + facing;
                Direction right = com.pryuan.mcslime.block.BrassFrameGeometry.right(facing), up = com.pryuan.mcslime.block.BrassFrameGeometry.up(facing);
                BlockPos o = c.relative(right, -d / 2);
                List<BlockPos> others = new java.util.ArrayList<>();
                others.addAll(ring(level, block, o.relative(right, d), facing));
                others.addAll(ring(level, block, o.relative(facing), facing));
                others.addAll(ring(level, block, o.relative(facing, 2), facing.getOpposite()));
                if (d <= 7) others.addAll(ring(level, block, o.relative(up, d), facing));
                if (d >= 7) others.addAll(ring(level, small, o.relative(right, d / 2 - 1).relative(up, d / 2 - 1), facing));
                int all = others.size();
                List<BlockPos> cells = ring(level, block, o, facing);
                int n = cells.size();
                for (int i : new int[] {0, n / 2, n - 1}) {
                    ring(level, block, o, facing);
                    breakBy(helper, cells.get(i), true);
                    if (left(level, cells, block).size() != n - 1) { helper.fail(what + ": sneaking should take cell " + i + " alone, left " + left(level, cells, block).size() + " of " + n); return; }
                    // with that cell missing the rest is still one ring
                    breakBy(helper, cells.get((i + 1) % n), false);
                    if (!left(level, cells, block).isEmpty()) { helper.fail(what + ": broken at " + (i + 1) % n + " leaves " + left(level, cells, block).size()); return; }
                    if (others.stream().filter(p -> level.getBlockState(p).getBlock() instanceof LabyrinthBrassRingBlock).count() != all) {
                        helper.fail(what + ": breaking it took some of the rings beside it");
                        return;
                    }
                }
                ring(level, block, o, facing);
                level.setBlock(cells.get(0), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.destroyBlock(cells.get(1), true);
                level.removeBlock(cells.get(2), true);
                if (left(level, cells, block).size() != n - 3) { helper.fail(what + ": only a player may take the whole ring"); return; }
                for (List<BlockPos> l : List.of(cells, others)) for (BlockPos p : l) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        BlockState band = McSlimeBlocks.LABYRINTH_BRASS_BAND.get().defaultBlockState(), corner = McSlimeBlocks.LABYRINTH_BRASS_CORNER.get().defaultBlockState();
        for (Direction facing : Direction.values()) {
            BlockPos wall = c.relative(facing.getOpposite());
            level.setBlock(wall, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int t = 0; t < 4; t++) {
                BlockPos one = c.relative(LabyrinthBrassBandBlock.leftSide(facing, t).getOpposite()), two = c.relative(LabyrinthBrassBandBlock.leftSide(facing, t + 1));
                BlockState along = band.setValue(LabyrinthBrassBandBlock.FACING, facing).setValue(LabyrinthBrassBandBlock.TURN, t), on = along.setValue(LabyrinthBrassBandBlock.TURN, (t + 1) % 4);
                BlockState want = corner.setValue(LabyrinthBrassBandBlock.FACING, facing).setValue(LabyrinthBrassBandBlock.TURN, t);
                level.setBlock(one, along.setValue(LabyrinthBrassBandBlock.WIDTH, 6), Block.UPDATE_CLIENTS);
                level.setBlock(two, on.setValue(LabyrinthBrassBandBlock.WIDTH, 5), Block.UPDATE_CLIENTS);
                use(helper, corner.getBlock(), wall, facing, facing.getAxis().isHorizontal() ? facing.getOpposite() : Direction.NORTH);
                BlockState placed = level.getBlockState(c);
                level.setBlock(one, along.setValue(LabyrinthBrassBandBlock.WIDTH, 9), Block.UPDATE_ALL);
                level.setBlock(two, on.setValue(LabyrinthBrassBandBlock.WIDTH, 9), Block.UPDATE_ALL);
                if (placed != want.setValue(LabyrinthBrassBandBlock.WIDTH, 5) || level.getBlockState(c) != want.setValue(LabyrinthBrassBandBlock.WIDTH, 9)) {
                    helper.fail("a corner between bands of turn " + t + " facing " + facing + ": placed " + placed + ", then with broader bands " + level.getBlockState(c));
                    return;
                }
                for (BlockPos p : List.of(c, one, two)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(wall, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (dropped(level, c)) { helper.fail("a broken ring should drop nothing"); return; }
        helper.succeed();
    }

    /** The portal switch needs room for its top part; breaking either half takes both, and it does not come back. */
    static void portalSwitch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 225, 0));
        Block block = McSlimeBlocks.PORTAL_SWITCH.get(), top = McSlimeBlocks.PORTAL_SWITCH_TOP.get();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            arena(level, c);
            level.setBlock(c.above(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            if (use(helper, block, c.below(), Direction.UP, look) || !level.getBlockState(c).isAir() || !level.getBlockState(c.above()).is(Blocks.GOLD_BLOCK)) {
                helper.fail("a switch with a block over it should not be placed, nor used up");
                return;
            }
            for (BlockPos broken : List.of(c, c.above())) {
                arena(level, c);
                boolean used = use(helper, block, c.below(), Direction.UP, look);
                BlockState s = level.getBlockState(c);
                if (!used || !s.is(block) || s.getValue(PortalSwitchBlock.FACING) != look.getOpposite() || !level.getBlockState(c.above()).is(top)) {
                    helper.fail("a switch placed looking " + look + ": " + s + " under " + level.getBlockState(c.above()));
                    return;
                }
                breakBy(helper, broken, false);
                if (!level.getBlockState(c).isAir() || !level.getBlockState(c.above()).isAir()) {
                    helper.fail("breaking " + broken.subtract(c) + " should take the whole switch: " + level.getBlockState(c) + " / " + level.getBlockState(c.above()));
                    return;
                }
            }
        }
        // after its ticker's turn (every 40 ticks) the top part is still gone
        helper.runAfterDelay(45, () -> {
            if (!level.getBlockState(c).isAir() || !level.getBlockState(c.above()).isAir()) { helper.fail("the broken switch came back"); return; }
            arena(level, c);
            helper.succeed();
        });
    }

    /** A bloom broken at any quarter goes whole, and the one touching it stays; what is not a player takes one quarter. */
    static void bounceBloom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 240, 0));
        Block block = McSlimeBlocks.LABYRINTH_BOUNCE_BLOOM.get();
        for (int i = 0; i < 4; i++) {
            arena(level, c);
            use(helper, block, c.below(), Direction.UP, Direction.NORTH);
            use(helper, block, c.east(2).below(), Direction.UP, Direction.NORTH);
            use(helper, block, c.south(2).below(), Direction.UP, Direction.NORTH);
            if (found(level, c, block).size() != 12) { helper.fail("three blooms should have 12 quarters: " + found(level, c, block)); return; }
            BlockPos q = c.offset(i % 2, 0, i / 2);
            if (level.getBlockState(q).getValue(LabyrinthBounceBloomBlock.QUARTER) != i) { helper.fail("quarter " + i + " is " + level.getBlockState(q)); return; }
            LabyrinthBounceBloomBlock.fling(level, c);   // in the middle of its animation too
            breakBy(helper, q, false);
            Map<BlockPos, BlockState> rest = found(level, c, block);
            if (rest.size() != 8 || rest.keySet().stream().anyMatch(p -> p.getX() < c.getX() + 2 && p.getZ() < c.getZ() + 2)) {
                helper.fail("breaking quarter " + i + " should take that bloom alone, left " + rest);
                return;
            }
            level.destroyBlock(c.east(2), true);
            if (found(level, c, block).size() != 7) { helper.fail("only a player may take the whole bloom"); return; }
        }
        if (dropped(level, c)) { helper.fail("a broken bloom should drop nothing"); return; }
        arena(level, c);
        helper.succeed();
    }

    /**
     * The round water gate stands on the clicked cell (or hangs under a clicked ceiling), solid all over (user
     * 2026-12-22: 「要擋人」), or is not placed. Broken anywhere it goes whole, and leaves the gate behind it alone.
     */
    static void waterDisc(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 260, 0));
        Block block = McSlimeBlocks.LABYRINTH_WATER_DISC.get(), part = McSlimeBlocks.LABYRINTH_WATER_DISC_PART.get();
        int up = LabyrinthWaterDiscItem.UP;
        BlockPos centre = c.above(up);
        for (Direction look : Direction.Plane.HORIZONTAL) {
            Direction side = look.getClockWise();
            clearFor(level, c);
            level.setBlock(c.below(), Blocks.STONE.defaultBlockState(), 3);
            boolean used = use(helper, block, c.below(), Direction.UP, look);
            BlockState s = level.getBlockState(centre);
            if (!used || !s.is(block) || s.getValue(LabyrinthWaterGateBlock.FACING) != look.getOpposite()) {
                helper.fail("a round gate placed looking " + look + ": " + s + " at its centre");
                return;
            }
            List<BlockPos> cells = new java.util.ArrayList<>();
            for (int a = -10; a <= 10; a++) for (int b = -10; b <= 10; b++) {
                BlockPos p = centre.relative(side, a).above(b);
                BlockState at = level.getBlockState(p);
                double r = Math.hypot(a, b);
                boolean solid = at.is(block) || at.is(part);
                if (solid) cells.add(p);
                if (solid && at.getCollisionShape(level, p).isEmpty() || r <= 8.5 && !solid || r > 9.2 && solid) {
                    helper.fail("the round gate looking " + look + ", " + a + " across and " + b + " up: " + at);
                    return;
                }
            }
            if (!cells.contains(c)) { helper.fail("you could walk under the round gate's foot"); return; }
            for (BlockPos p : cells) {
                BlockState at = level.getBlockState(p);
                if (!at.getCloneItemStack(level, p, false).is(block.asItem())) { helper.fail("picking " + p.subtract(centre) + " should give the round gate"); return; }
                for (Direction push : Direction.values()) {
                    if (PistonBaseBlock.isPushable(at, level, p, push, true, push)) { helper.fail("a piston should not move " + at); return; }
                }
            }
            level.explode(null, c.getX() + 0.5, c.getY() + 3.5, c.getZ() + 0.5, 6.0F, Level.ExplosionInteraction.TNT);
            if (left(level, cells, part).size() != cells.size() - 1 || !level.getBlockState(centre).is(block)) { helper.fail("an explosion should not harm the round gate"); return; }
            level.setBlock(c.below(), Blocks.STONE.defaultBlockState(), 3);   // the ground may have gone
            // another one right behind it stays when the first goes, whichever cell is broken
            BlockPos behind = c.relative(look);
            level.setBlock(behind.below(), Blocks.STONE.defaultBlockState(), 3);
            use(helper, block, behind.below(), Direction.UP, look);
            for (BlockPos broken : List.of(c, centre, cells.getFirst(), cells.getLast())) {
                if (!level.getBlockState(centre).is(block)) use(helper, block, c.below(), Direction.UP, look);
                if (left(level, cells, part).size() != cells.size() - 1) { helper.fail("a second round gate looking " + look + " is not whole"); return; }
                breakBy(helper, broken, false);
                if (cells.stream().anyMatch(p -> !level.getBlockState(p).isAir())) { helper.fail("breaking " + broken.subtract(centre) + " leaves unseen solid cells"); return; }
                List<BlockPos> second = cells.stream().map(p -> p.relative(look)).toList();
                if (left(level, second, part).size() != cells.size() - 1 || !level.getBlockState(centre.relative(look)).is(block)) {
                    helper.fail("breaking one round gate took some of the one behind it");
                    return;
                }
            }
            level.destroyBlock(centre.relative(look), false);
            if (cells.stream().anyMatch(p -> !level.getBlockState(p.relative(look)).isAir())) { helper.fail("a removed round gate leaves unseen solid cells"); return; }
            // no room in any one cell: nothing is placed or used up
            for (BlockPos taken : cells) {
                level.setBlock(taken, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                boolean usedUp = !taken.equals(c) && use(helper, block, c.below(), Direction.UP, look);
                level.setBlock(taken, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                if (usedUp || cells.stream().anyMatch(p -> !level.getBlockState(p).isAir())) {
                    helper.fail("a round gate without room at " + taken.subtract(centre) + " should not be placed");
                    return;
                }
            }
            clearFor(level, c);
            BlockPos ceiling = c.above(2 * up + 1);
            level.setBlock(ceiling, Blocks.STONE.defaultBlockState(), 3);
            use(helper, block, ceiling, Direction.DOWN, look);
            if (!level.getBlockState(centre).is(block)) { helper.fail("a round gate under a ceiling should hang from it"); return; }
        }
        clearFor(level, c);
        // it only turns: nothing ticks it, so its solid cells never open; and the part is no item
        if (block.defaultBlockState().getTicker(level, McSlimeBlockEntities.LABYRINTH_WATER_GATE.get()) != null) { helper.fail("the round gate should not open and shut"); return; }
        if (part.asItem() != Items.AIR) { helper.fail("the unseen part should have no item"); return; }
        // the rectangular gate of the same class: its foot on the clicked cell, a thin plate to aim at, no collision, no parts
        Block tall = McSlimeBlocks.LABYRINTH_WATER_GATE.get();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            level.setBlock(c.below(), Blocks.STONE.defaultBlockState(), 3);
            boolean used = use(helper, tall, c.below(), Direction.UP, look);
            BlockState s = level.getBlockState(c);
            VoxelShape plate = s.getShape(level, c);
            double thick = Math.min(plate.max(Direction.Axis.X) - plate.min(Direction.Axis.X), plate.max(Direction.Axis.Z) - plate.min(Direction.Axis.Z));
            if (!used || !s.is(tall) || s.getValue(LabyrinthWaterGateBlock.FACING) != look.getOpposite() || thick != 0.125
                    || !s.getCollisionShape(level, c).isEmpty() || s.getTicker(level, McSlimeBlockEntities.LABYRINTH_WATER_GATE.get()) == null) {
                helper.fail("the rectangular gate looking " + look + " should be as it was: " + s + ", " + thick + " thick");
                return;
            }
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-10, -1, -10), c.offset(10, 20, 10))) {
                if (level.getBlockState(p).is(part)) { helper.fail("the rectangular gate has no parts"); return; }
            }
            // shut, half open or open, its barriers go with it, and nothing else in or by its face
            for (int step : new int[] {0, LabyrinthWaterGateBlockEntity.STEPS / 2, LabyrinthWaterGateBlockEntity.STEPS}) {
                if (!level.getBlockState(c).is(tall)) use(helper, tall, c.below(), Direction.UP, look);
                BlockPos stone = c.above(5), beside = c.relative(look).above(3);
                level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(beside, Blocks.BARRIER.defaultBlockState(), 3);
                LabyrinthWaterGateBlockEntity.setFace(level, c, look.getOpposite(), false, step);
                int shut = found(level, c, Blocks.BARRIER).size();
                if (step == 0 && shut < 50) { helper.fail("a shut rectangular gate should be a wall, got " + shut); return; }
                breakBy(helper, c, false);
                for (BlockPos p : BlockPos.betweenClosed(c.offset(-10, 0, -10), c.offset(10, 20, 10))) {
                    if (level.getBlockState(p).is(Blocks.BARRIER) && !p.equals(beside)) { helper.fail("a broken rectangular gate leaves an unseen wall at " + p.subtract(c)); return; }
                }
                if (!level.getBlockState(stone).is(Blocks.STONE) || !level.getBlockState(beside).is(Blocks.BARRIER)) { helper.fail("breaking the rectangular gate took a block that is not its own"); return; }
            }
            clearFor(level, c);
        }
        helper.succeed();
    }

    /** Empties the space of a round gate standing on {@code c}, and of one behind it. */
    private static void clearFor(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-10, -1, -10), c.offset(10, 20, 10))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The items that were in no creative tab are in the mod's; the story's rift seal is still not. */
    static void creativeTab(GameTestHelper helper) {
        var tab = McSlimeCreativeTabs.MCSLIME_TAB.get();
        tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
                helper.getLevel().enabledFeatures(), true, helper.getLevel().registryAccess()));
        for (var item : List.of(McSlimeItems.LABYRINTH_BOUNCE_BLOOM_ITEM, McSlimeItems.LABYRINTH_LAMP_BLOOM_ITEM, McSlimeItems.LABYRINTH_WARP_PAD_ITEM,
                McSlimeItems.LABYRINTH_LILAC_MOSS_ITEM, McSlimeItems.LABYRINTH_LILAC_MOSS_CARPET_ITEM, McSlimeItems.DREAM_SOIL_ITEM,
                McSlimeItems.CHISELED_LABYRINTH_BRICK_ITEM, McSlimeItems.STARLIGHT_VIOLET_LEAVES_ITEM, McSlimeItems.SCARECROW_ITEM, McSlimeItems.HARVESTER_ITEM)) {
            if (tab.getDisplayItems().stream().noneMatch(s -> s.is(item.get()))) { helper.fail(item.getId() + " is in no creative tab"); return; }
        }
        if (tab.getDisplayItems().stream().anyMatch(s -> s.is(McSlimeItems.SS_RIFT_SEAL_ITEM.get()))) { helper.fail("the rift seal should stay out"); return; }
        helper.succeed();
    }

    /** How far {@code shape} reaches from the cell's middle toward {@code d}. */
    private static double edge(VoxelShape shape, Direction d) {
        return d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? shape.max(d.getAxis()) - 0.5 : 0.5 - shape.min(d.getAxis());
    }
}
