package com.pryuan.mcslime.gametest;

import com.mojang.logging.LogUtils;
import com.pryuan.mcslime.block.LabyrinthPipeKitBlock;
import com.pryuan.mcslime.block.LabyrinthPipeLargeBlock;
import com.pryuan.mcslime.block.LabyrinthPipeMedBlock;
import com.pryuan.mcslime.block.LabyrinthPipeWaterBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The labyrinth's pipes in water: the water stands round them and never in them (user 2026-12-23). */
final class PipeWaterGameTests {
    private PipeWaterGameTests() {}

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    /** Water needs 5 ticks a block; no tank is more than 13 across. */
    private static final int WAIT = 70;

    private static List<Block> pipes() {
        return BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof LabyrinthPipeWaterBlock).toList();
    }

    private static boolean wet(BlockState s) {
        return s.getValue(LabyrinthPipeWaterBlock.WATERLOGGED);
    }

    /**
     * Every state of every pipe: dry it is what it was; in water its walls are closed to water toward the hollow, and what
     * someone bumps into is no different. A state saved before there was the property loads, and is dry.
     */
    static void states(GameTestHelper helper) {
        List<Block> pipes = pipes();
        if (pipes.size() != 29) { helper.fail("29 kinds of pipe expected, " + pipes.size() + " found"); return; }
        CollisionContext cow = CollisionContext.of(helper.makeMockPlayer(GameType.SURVIVAL));
        int count = 0, closed = 0;
        for (Block block : pipes) {
            if (wet(block.defaultBlockState())) { helper.fail(block + " is waterlogged by default"); return; }
            for (BlockState dry : block.getStateDefinition().getPossibleStates()) {
                count++;
                if (wet(dry)) continue;
                BlockState in = dry.setValue(LabyrinthPipeWaterBlock.WATERLOGGED, true);
                if (!dry.getFluidState().isEmpty() || !in.getFluidState().isSourceOfType(Fluids.WATER)) { helper.fail("wrong fluid: " + in); return; }
                VoxelShape own = dry.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), toWater = in.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (differ(own, in.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO))
                        || differ(dry.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, cow), in.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, cow))) {
                    helper.fail("water changes the shape of " + in);
                    return;
                }
                int inward = ((LabyrinthPipeWaterBlock) block).inward(dry);
                if (inward == 0 && differ(dry.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), toWater)) { helper.fail("closed for nothing: " + in); return; }
                for (Direction d : Direction.values()) {
                    if ((inward & LabyrinthPipeWaterBlock.bit(d)) == 0) continue;
                    closed++;
                    if (!Block.isFaceFull(toWater, d)) { helper.fail(d + " of " + in + " lets water into the pipe"); return; }
                }
                Tag old = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, dry).getOrThrow();           // a block's default state is its bare name
                if (old instanceof CompoundTag tag) for (String key : List.of("Properties", "properties")) tag.getCompound(key).ifPresent(p -> p.remove("waterlogged"));
                if (old.toString().contains("waterlogged")) { helper.fail("still names waterlogged: " + old); return; }
                BlockState loaded = BlockState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
                if (loaded != dry) { helper.fail(old + " loads as " + loaded); return; }
            }
        }
        LogUtils.getLogger().info("[PipeWater] {} pipes, {} states ({} before), {} faces toward a hollow closed; {} states in the game", pipes.size(), count, count / 2, closed,
                BuiltInRegistries.BLOCK.stream().mapToInt(b -> b.getStateDefinition().getPossibleStates().size()).sum());
        helper.succeed();
    }

    private static boolean differ(VoxelShape a, VoxelShape b) {
        return Shapes.joinIsNotEmpty(a, b, BooleanOp.NOT_SAME);
    }

    // --- tanks

    /** A pipe with stone in its ends: its cells, dry, and the cells of its hollow. */
    private record Closed(String name, Map<BlockPos, BlockState> cells, Set<BlockPos> plugs, Set<BlockPos> hollow) {}

    /** The hollow is what one gets to from the faces that look into it; if that is outside too, the walls are named wrong. */
    private static Closed closed(String name, Map<BlockPos, BlockState> cells, Set<BlockPos> plugs) {
        Set<BlockPos> hollow = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>();
        cells.forEach((p, s) -> {
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if ((((LabyrinthPipeWaterBlock) s.getBlock()).inward(s) & LabyrinthPipeWaterBlock.bit(d)) != 0 && !plugs.contains(q) && hollow.add(q)) todo.add(q);
            }
        });
        while (!todo.isEmpty() && hollow.size() < 400) {
            BlockPos p = todo.pop();
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (!cells.containsKey(q) && !plugs.contains(q) && hollow.add(q)) todo.add(q);
            }
        }
        return new Closed(name, cells, plugs, hollow);
    }

    /** Cells one deep all round, and stone round those. {@code open}: no stone in the end above the water. */
    private static final class Tank {
        final Closed pipe;
        final int level;
        final BlockPos lo, hi;

        Tank(Closed pipe, boolean half) {
            this.pipe = pipe;
            int[] a = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, b = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
            for (Set<BlockPos> set : List.of(pipe.cells.keySet(), pipe.plugs)) {
                for (BlockPos p : set) {
                    int[] v = {p.getX(), p.getY(), p.getZ()};
                    for (int i = 0; i < 3; i++) { a[i] = Math.min(a[i], v[i]); b[i] = Math.max(b[i], v[i]); }
                }
            }
            lo = new BlockPos(a[0] - 2, a[1] - 2, a[2] - 2);
            hi = new BlockPos(b[0] + 2, b[1] + 2, b[2] + 2);
            level = half ? (a[1] + b[1]) / 2 : hi.getY();
        }

        void fill(ServerLevel world) {
            for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
                boolean shell = p.getX() == lo.getX() || p.getX() == hi.getX() || p.getY() == lo.getY() || p.getY() == hi.getY() || p.getZ() == lo.getZ() || p.getZ() == hi.getZ();
                BlockState pipeHere = pipe.cells.get(p), s;
                if (shell || pipe.plugs.contains(p)) s = Blocks.STONE.defaultBlockState();
                else if (pipeHere != null) s = pipeHere.setValue(LabyrinthPipeWaterBlock.WATERLOGGED, p.getY() <= level);
                else s = p.getY() <= level && !pipe.hollow.contains(p) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                world.setBlock(p, s, QUIET);
            }
            for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
                if (!world.getFluidState(p).isEmpty()) world.scheduleTick(p.immutable(), Fluids.WATER, 1);
            }
        }

        /** What is wrong with the water now, or null. */
        String check(ServerLevel world) {
            for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
                BlockState s = world.getBlockState(p), was = pipe.cells.get(p);
                String at = pipe.name + " in water up to " + (level - lo.getY()) + " of " + (hi.getY() - lo.getY()) + ", " + p.subtract(lo) + ": ";
                if (pipe.hollow.contains(p) && !s.isAir()) return at + "in the pipe there is " + s;
                if (was != null && s != was.setValue(LabyrinthPipeWaterBlock.WATERLOGGED, p.getY() <= level)) return at + "the pipe has become " + s;
                if (p.getY() > level && !s.getFluidState().isEmpty()) return at + "above the water there is " + s;
            }
            return null;
        }

        void clear(ServerLevel world) {
            for (BlockPos p : BlockPos.betweenClosed(lo, hi)) world.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        }
    }

    /** One tank after the other, each left to itself for {@link #WAIT} ticks. */
    private static void run(GameTestHelper helper, List<Tank> tanks, int i) {
        ServerLevel world = helper.getLevel();
        if (i == tanks.size()) { helper.succeed(); return; }
        Tank tank = tanks.get(i);
        tank.fill(world);
        helper.runAfterDelay(WAIT, () -> {
            String wrong = tank.check(world);
            tank.clear(world);
            if (wrong != null) helper.fail(wrong);
            else run(helper, tanks, i + 1);
        });
    }

    /** Straight pipe of both widths, all three ways, under water and half out of it. */
    static void straight(GameTestHelper helper) {
        BlockPos c = helper.absolutePos(new BlockPos(0, 40, 0));
        List<Tank> tanks = new ArrayList<>();
        for (int width : new int[] {3, 5}) {
            for (Direction.Axis axis : Direction.Axis.values()) {
                Map<BlockPos, BlockState> cells = new HashMap<>();
                Set<BlockPos> plugs = new HashSet<>();
                Direction along = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
                for (int k = 0; k < 5; k++) {
                    BlockPos at = c.relative(along, k);
                    if (width == 3) {
                        for (int p = 0; p < 8; p++) cells.put(LabyrinthPipeMedBlock.partPos(at, axis, p), McSlimeBlocks.LABYRINTH_PIPE_MED.get().defaultBlockState()
                                .setValue(LabyrinthPipeMedBlock.AXIS, axis).setValue(LabyrinthPipeMedBlock.PART, p).setValue(LabyrinthPipeMedBlock.RING, k == 2));
                    } else {
                        for (int p = 0; p < 16; p++) cells.put(LabyrinthPipeLargeBlock.partPos(at, axis, p), McSlimeBlocks.LABYRINTH_PIPE_LARGE.get().defaultBlockState()
                                .setValue(LabyrinthPipeLargeBlock.AXIS, axis).setValue(LabyrinthPipeLargeBlock.PART, p).setValue(LabyrinthPipeLargeBlock.RING, k == 2));
                    }
                }
                for (int k : new int[] {-1, 5}) {
                    BlockPos at = c.relative(along, k);
                    BlockPos.betweenClosed(at, at.offset(axis == Direction.Axis.X ? 0 : width - 1, axis == Direction.Axis.Y ? 0 : width - 1, axis == Direction.Axis.Z ? 0 : width - 1))
                            .forEach(p -> plugs.add(p.immutable()));
                }
                String name = width + " wide pipe along " + axis;
                Closed pipe = closed(name, cells, plugs);
                if (pipe.hollow.size() != 5 * (width - 2) * (width - 2)) { helper.fail(name + ": its hollow has " + pipe.hollow.size() + " cells"); return; }
                tanks.add(new Tank(pipe, false));
                tanks.add(new Tank(pipe, true));
                if (axis != Direction.Axis.Y) continue;
                // standing in the water with its mouth open above it
                Set<BlockPos> foot = new HashSet<>(plugs);
                foot.removeIf(p -> p.getY() > c.getY());
                tanks.add(new Tank(new Closed(name + ", mouth open", cells, foot, pipe.hollow), true));
            }
        }
        run(helper, tanks, 0);
    }

    /** The pieces, put down by hand on the floor, on a ceiling and on a wall each way; under water and half out of it. */
    static void pieces(GameTestHelper helper, int first, int last) {
        ServerLevel world = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 60, 0));
        List<Block> kit = pipes().stream().filter(b -> b instanceof LabyrinthPipeKitBlock && b != McSlimeBlocks.LABYRINTH_PIPE_MED_SLANT.get()).toList();
        List<Tank> tanks = new ArrayList<>();
        for (Block block : kit.subList(first, Math.min(last, kit.size()))) {
            Set<Integer> turns = new HashSet<>();
            for (Direction face : Direction.values()) {
                for (Direction look : Direction.Plane.HORIZONTAL) {
                    if (face.getAxis().isHorizontal() && look != face.getOpposite()) continue;
                    empty(world, c);
                    BlockPos on = c.relative(face.getOpposite());
                    world.setBlock(on, Blocks.STONE.defaultBlockState(), QUIET);
                    use(helper, block, on, face, look);
                    Map<BlockPos, BlockState> cells = found(world, c, block);
                    if (cells.isEmpty()) { helper.fail(block + " does not go on the " + face + " side looking " + look); return; }
                    if (!turns.add(cells.values().iterator().next().getValue(LabyrinthPipeKitBlock.TURN))) continue;
                    int half = LabyrinthPipeKitBlock.halfWidth(block);
                    Set<BlockPos> plugs = new HashSet<>();
                    cells.forEach((p, s) -> {
                        for (Direction d : Direction.values()) {
                            BlockPos mid = LabyrinthPipeKitBlock.openEnd(s, p, d);
                            if (mid != null) plug(plugs, mid.relative(d), d, half);
                            if (mid != null && block == McSlimeBlocks.LABYRINTH_PIPE_MED_BURST.get()) plug(plugs, mid.relative(d, -3), d, half);     // its torn mouth is no opening
                        }
                    });
                    if (block == McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW45.get()) slantedEnd(world, cells, plugs);
                    String name = block + " on the " + face + " side looking " + look;
                    Closed pipe = closed(name, cells, plugs);
                    if (pipe.hollow.isEmpty()) {        // one cell thick, the hollow is what it goes on: a length of straight pipe there
                        List.copyOf(cells.keySet()).forEach(p -> {
                            for (Direction d : Direction.values()) {
                                BlockPos mid = LabyrinthPipeKitBlock.openEnd(cells.get(p), p, d);
                                if (mid == null || cells.containsKey(mid.relative(d).relative(d.getAxis() == Direction.Axis.X ? Direction.UP : Direction.EAST))) continue;
                                BlockPos next = mid.relative(d);
                                plugs.removeIf(q -> q.get(d.getAxis()) == next.get(d.getAxis()));
                                Direction.Axis axis = d.getAxis();
                                BlockPos low = next.offset(axis == Direction.Axis.X ? 0 : -1, axis == Direction.Axis.Y ? 0 : -1, axis == Direction.Axis.Z ? 0 : -1);
                                for (int part = 0; part < 8; part++) cells.put(LabyrinthPipeMedBlock.partPos(low, axis, part), McSlimeBlocks.LABYRINTH_PIPE_MED.get().defaultBlockState()
                                        .setValue(LabyrinthPipeMedBlock.AXIS, axis).setValue(LabyrinthPipeMedBlock.PART, part));
                                plug(plugs, next.relative(d), d, 1);
                            }
                        });
                        pipe = closed(name, cells, plugs);
                    }
                    if (pipe.hollow.isEmpty() || pipe.hollow.size() > (half == 1 ? 40 : 100)) { helper.fail(name + ": its hollow has " + pipe.hollow.size() + " cells"); return; }
                    tanks.add(new Tank(pipe, false));
                    tanks.add(new Tank(pipe, true));
                }
            }
        }
        empty(world, c);
        run(helper, tanks, 0);
    }

    /** A slanted run, bend, two lengths and bend, leaning all four ways; under water and half out of it. */
    static void slanted(GameTestHelper helper) {
        ServerLevel world = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 60, 0));
        Block bend = McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW45.get(), slant = McSlimeBlocks.LABYRINTH_PIPE_MED_SLANT.get();
        List<Tank> tanks = new ArrayList<>();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            empty(world, c);
            BlockPos on = c.below(9);
            world.setBlock(on, Blocks.STONE.defaultBlockState(), QUIET);
            use(helper, bend, on, Direction.UP, look);
            use(helper, slant, top(world, c, bend), Direction.UP, look);
            use(helper, slant, top(world, c, slant), Direction.UP, look);
            use(helper, bend, top(world, c, slant), Direction.UP, look);
            Map<BlockPos, BlockState> cells = found(world, c, bend);
            int bends = cells.size();
            cells.putAll(found(world, c, slant));               // two lengths and what the second bend adds to meet them
            String name = "a slanted run looking " + look;
            if (bends != 38 || cells.size() < 38 + 24 || cells.size() > 38 + 36) { helper.fail(name + " has " + cells.size() + " cells"); return; }
            Set<BlockPos> plugs = new HashSet<>();
            cells.forEach((p, s) -> {
                for (Direction d : Direction.values()) {
                    BlockPos mid = LabyrinthPipeKitBlock.openEnd(s, p, d);
                    if (mid != null) plug(plugs, mid.relative(d), d, 1);
                }
            });
            Closed pipe = closed(name, cells, plugs);
            if (plugs.size() != 18 || pipe.hollow.isEmpty() || pipe.hollow.size() > 60) { helper.fail(name + ": " + plugs.size() + " stones in its ends, its hollow has " + pipe.hollow.size() + " cells"); return; }
            tanks.add(new Tank(pipe, false));
            tanks.add(new Tank(pipe, true));
        }
        empty(world, c);
        run(helper, tanks, 0);
    }

    private static BlockPos top(ServerLevel world, BlockPos c, Block block) {
        return found(world, c, block).keySet().stream().filter(p -> world.getBlockState(p.above()).isAir()).max(Comparator.comparingInt(BlockPos::getY)).orElse(c);
    }

    private static void plug(Set<BlockPos> plugs, BlockPos mid, Direction out, int half) {
        int x = out.getAxis() == Direction.Axis.X ? 0 : half, y = out.getAxis() == Direction.Axis.Y ? 0 : half, z = out.getAxis() == Direction.Axis.Z ? 0 : half;
        BlockPos.betweenClosed(mid.offset(-x, -y, -z), mid.offset(x, y, z)).forEach(p -> plugs.add(p.immutable()));
    }

    /** The 45 degree bend ends aslant, with no flat opening: every cell beside its hollow's far end that is not pipe is stopped up. */
    private static void slantedEnd(ServerLevel world, Map<BlockPos, BlockState> cells, Set<BlockPos> plugs) {
        Set<BlockPos> inner = new HashSet<>();
        cells.forEach((p, s) -> {
            for (Direction d : Direction.values()) {
                if ((((LabyrinthPipeWaterBlock) s.getBlock()).inward(s) & LabyrinthPipeWaterBlock.bit(d)) != 0 && !plugs.contains(p.relative(d))) inner.add(p.relative(d));
            }
        });
        for (BlockPos p : inner) {
            for (Direction d : Direction.values()) if (!cells.containsKey(p.relative(d)) && !inner.contains(p.relative(d))) plugs.add(p.relative(d));
        }
    }

    private static void empty(ServerLevel world, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-12, -12, -12), c.offset(12, 12, 12))) if (!world.getBlockState(p).isAir()) world.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
    }

    private static Map<BlockPos, BlockState> found(ServerLevel world, BlockPos c, Block block) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-12, -12, -12), c.offset(12, 12, 12))) {
            BlockState s = world.getBlockState(p);
            if (s.is(block)) out.put(p.immutable(), s);
        }
        return out;
    }

    private static Player use(GameTestHelper helper, Block block, BlockPos on, Direction face, Direction look) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atCenterOf(on).relative(look.getOpposite(), 6);
        player.setPos(at.x, at.y - 1.62, at.z);
        player.setYRot(look.toYRot());
        player.setXRot(-10);
        player.setYHeadRot(look.toYRot());
        ItemStack stack = new ItemStack(block);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false)));
        return player;
    }

    // --- by hand

    /**
     * A box of water, two deep: of each pipe put down in it the cells in the water are waterlogged and the others are not. Broken
     * again it leaves the water. A bucket takes the water out of a cell and puts it back.
     */
    static void byHand(GameTestHelper helper) {
        ServerLevel world = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 60, 0));
        for (Block block : pipes()) {
            if (block.asItem() == Items.AIR) continue;
            pool(world, c);
            use(helper, block, c.below(), Direction.UP, Direction.NORTH);
            Map<BlockPos, BlockState> cells = found(world, c, block);
            if (cells.isEmpty()) { helper.fail(block + " does not go down in water"); return; }
            for (var e : cells.entrySet()) {
                if (wet(e.getValue()) != (e.getKey().getY() < c.getY() + 2)) { helper.fail(block + ", " + e.getKey().subtract(c) + " of it in water two deep: " + e.getValue()); return; }
            }
            LabyrinthPipeWaterBlock pipe = (LabyrinthPipeWaterBlock) block;
            BlockPos low = cells.keySet().stream().filter(p -> p.getY() == c.getY()).findFirst().orElse(null);
            if (low == null) { helper.fail(block + " has no cell on the ground"); return; }
            ItemStack bucket = pipe.pickupBlock(null, world, low, world.getBlockState(low));
            if (!bucket.is(Items.WATER_BUCKET) || wet(world.getBlockState(low))) { helper.fail(block + ": a bucket takes " + bucket + ", " + world.getBlockState(low)); return; }
            if (!pipe.placeLiquid(world, low, world.getBlockState(low), Fluids.WATER.getSource(false)) || !wet(world.getBlockState(low))) { helper.fail(block + " takes no water from a bucket"); return; }

            block.playerWillDestroy(world, low, world.getBlockState(low), helper.makeMockPlayer(GameType.CREATIVE));
            world.removeBlock(low, false);
            Map<BlockPos, BlockState> left = found(world, c, block);
            if (block instanceof LabyrinthPipeKitBlock && !left.isEmpty()) { helper.fail(block + " leaves " + left); return; }
            for (BlockPos p : cells.keySet()) {
                if (!left.containsKey(p) && world.getFluidState(p).isSource() != p.getY() < c.getY() + 2) { helper.fail(block + " broken leaves " + world.getBlockState(p) + " at " + p.subtract(c)); return; }
            }
        }
        empty(world, c);
        helper.succeed();
    }

    /** What else {@code HandPlacement} puts down in several cells is as it was: put down in water it holds none, and broken it leaves air. */
    static void others(GameTestHelper helper) {
        ServerLevel world = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 60, 0));
        for (Block block : List.of(McSlimeBlocks.LABYRINTH_VIOLET_BOULDER.get(), McSlimeBlocks.LABYRINTH_BOUNCE_BLOOM.get(), McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get())) {
            empty(world, c);
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -1, -8), c.offset(8, -1, 8))) world.setBlock(p, Blocks.STONE.defaultBlockState(), QUIET);
            use(helper, block, c.below(), Direction.UP, Direction.NORTH);
            Map<BlockPos, BlockState> dry = found(world, c, block);
            pool(world, c);
            use(helper, block, c.below(), Direction.UP, Direction.NORTH);
            Map<BlockPos, BlockState> wet = found(world, c, block);
            if (dry.size() < 2 || !dry.equals(wet)) { helper.fail(block + " is " + dry + " on dry ground and " + wet + " in water"); return; }
            BlockPos hit = wet.keySet().stream().filter(p -> p.getY() == c.getY()).findFirst().orElseThrow();
            block.playerWillDestroy(world, hit, wet.get(hit), helper.makeMockPlayer(GameType.CREATIVE));
            for (BlockPos p : wet.keySet()) {
                if (!p.equals(hit) && !world.getBlockState(p).isAir()) { helper.fail(block + " broken leaves " + world.getBlockState(p) + " at " + p.subtract(c)); return; }
            }
        }
        empty(world, c);
        helper.succeed();
    }

    /** Stone underfoot and water two deep, walled in. */
    private static void pool(ServerLevel world, BlockPos c) {
        empty(world, c);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-9, -1, -9), c.offset(9, 1, 9))) {
            boolean shell = p.getY() < c.getY() || Math.abs(p.getX() - c.getX()) == 9 || Math.abs(p.getZ() - c.getZ()) == 9;
            world.setBlock(p, (shell ? Blocks.STONE : Blocks.WATER).defaultBlockState(), QUIET);
        }
    }
}
