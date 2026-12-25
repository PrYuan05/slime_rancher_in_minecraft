package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthAmbientSound;
import com.pryuan.mcslime.block.LabyrinthArchCornerBlock;
import com.pryuan.mcslime.block.LabyrinthArchPostBlock;
import com.pryuan.mcslime.block.LabyrinthLampBlock;
import com.pryuan.mcslime.block.LabyrinthLampChainBlock;
import com.pryuan.mcslime.block.LabyrinthLampChainBlock.Piece;
import com.pryuan.mcslime.block.LabyrinthRoundCornerBlock;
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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The sky buildings' lamps go down whole, on a wall, aslant in the steps of a slanted one, on a floor, under a ceiling and under
 * their chain, and turn with a building; the stones that go from square to round face the right way (textures/models, 2026-12-23).
 */
final class SkyLampGameTests {
    private SkyLampGameTests() {}

    private static final int R = 7, H = 9;

    /** A lamp and how many of its blocks give light. */
    private record Lamp(LabyrinthLampBlock block, int lit) {}

    private static List<Lamp> all() {
        return List.of(new Lamp(McSlimeBlocks.LABYRINTH_ARCH_LAMP.get(), 3), new Lamp(McSlimeBlocks.LABYRINTH_NICHE_LAMP.get(), 2), new Lamp(McSlimeBlocks.LABYRINTH_WALL_LAMP.get(), 4),
                new Lamp(McSlimeBlocks.LABYRINTH_STAFF_LAMP.get(), 1), new Lamp(McSlimeBlocks.LABYRINTH_STAFF_LAMP_SINGLE.get(), 1), new Lamp(McSlimeBlocks.LABYRINTH_HANGING_LAMP.get(), 1),
                new Lamp(McSlimeBlocks.LABYRINTH_RING_LAMP.get(), 2), new Lamp(McSlimeBlocks.LABYRINTH_CEILING_LAMP.get(), 1));
    }

    static void fill(ServerLevel level, BlockPos a, BlockPos b, Block block) {
        for (BlockPos p : BlockPos.betweenClosed(a, b)) level.setBlock(p, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** An empty box round {@code c} with a stone floor under it. */
    static void arena(ServerLevel level, BlockPos c) {
        fill(level, c.offset(-R, 0, -R), c.offset(R, H, R), Blocks.AIR);
        fill(level, c.offset(-R, -1, -R), c.offset(R, -1, R), Blocks.STONE);
    }

    static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c, Block block) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, H, R))) {
            if (level.getBlockState(p).is(block)) out.put(p.immutable(), level.getBlockState(p));
        }
        return out;
    }

    /** Uses one item on {@code face} of {@code on}, looking {@code yaw} degrees round from south; whether it was used up. */
    static boolean use(GameTestHelper helper, Block block, BlockPos on, Direction face, float yaw) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        double a = Math.toRadians(yaw);
        player.setPos(on.getX() + 0.5 + 5 * Math.sin(a), on.getY(), on.getZ() + 0.5 - 5 * Math.cos(a));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        ItemStack stack = new ItemStack(block);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false)));
        return player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty();
    }

    /** Where a lamp turned {@code rotation} looks. */
    private static Vec3 front(int rotation) {
        double a = Math.toRadians(22.5 * rotation);
        return new Vec3(-Math.sin(a), 0, Math.cos(a));
    }

    private static Vec3 of(Direction a) {
        return new Vec3(a.getStepX(), 0, a.getStepZ());
    }

    static Vec3 turned(Vec3 v, Mirror mirror, Rotation rotation) {
        double x = mirror == Mirror.FRONT_BACK ? -v.x : v.x, z = mirror == Mirror.LEFT_RIGHT ? -v.z : v.z;
        return switch (rotation) {
            case NONE -> new Vec3(x, 0, z);
            case CLOCKWISE_90 -> new Vec3(-z, 0, x);
            case CLOCKWISE_180 -> new Vec3(-x, 0, -z);
            case COUNTERCLOCKWISE_90 -> new Vec3(z, 0, -x);
        };
    }

    /** One lamp whole from {@code base} looking {@code way}; what is wrong, or null. Then breaks it at each of its cells in turn. */
    private static String whole(GameTestHelper helper, BlockPos c, Lamp lamp, BlockPos base, Vec3 way, Runnable again) {
        ServerLevel level = helper.getLevel();
        for (int part = 0; part < lamp.block.kind().cells(); part++) {
            if (part > 0) again.run();
            Map<BlockPos, BlockState> is = found(level, c, lamp.block);
            if (is.size() != lamp.block.kind().cells()) return is.size() + " cells";
            var one = is.entrySet().iterator().next();
            int rotation = one.getValue().getValue(LabyrinthLampBlock.ROTATION);
            if (!is.equals(lamp.block.cells(base, rotation))) return "it stands on " + lamp.block.baseOf(one.getValue(), one.getKey()).subtract(c) + " and not on " + base.subtract(c);
            if (front(rotation).dot(way.normalize()) < 0.999) return "it is turned " + rotation;
            if (is.values().stream().filter(s -> s.getLightEmission() == 15).count() != lamp.lit || is.values().stream().anyMatch(s -> s.getLightEmission() % 15 != 0)) return "its light is wrong";
            BlockPos hit = base.above(part);
            lamp.block.playerWillDestroy(level, hit, level.getBlockState(hit), helper.makeMockPlayer(GameType.CREATIVE));
            level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
            if (!found(level, c, lamp.block).isEmpty()) return "broken at cell " + part + " it leaves " + found(level, c, lamp.block).size();
        }
        return null;
    }

    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 156, 0));
        for (Lamp lamp : all()) {
            int n = lamp.block.kind().cells();
            for (Direction look : Direction.Plane.HORIZONTAL) {
                String what = lamp.block + " looking " + look, wrong;
                Vec3 back = of(look.getOpposite());
                arena(level, c);
                BlockPos on, base;
                Direction face;
                Vec3 way = back;
                switch (lamp.block.kind()) {
                    case ARCH, NICHE, WALL -> {
                        // on a wall, clicked at any height: at its foot, or round the click
                        BlockPos wall = c.relative(look);
                        face = look.getOpposite();
                        fill(level, wall.relative(look.getClockWise(), 3), wall.relative(look.getClockWise(), -3).above(H), Blocks.STONE);
                        boolean foot = lamp.block.kind() != LabyrinthLampBlock.Kind.WALL;
                        for (int high = 0; high < 7; high++) {
                            BlockPos at = wall.above(high);
                            BlockPos stands = foot ? high < n ? c : c.above(high) : c.above(Math.max(0, high - n / 2));
                            use(helper, lamp.block, at, face, look.toYRot());
                            wrong = whole(helper, c, lamp, stands, back, () -> use(helper, lamp.block, at, face, look.toYRot()));
                            if (wrong != null) { helper.fail(what + ", at a wall, clicked " + high + " up: " + wrong); return; }
                        }
                        // in the steps of a wall at 45 degrees it comes out of the corner
                        for (Direction side : List.of(look.getClockWise(), look.getCounterClockWise())) {
                            fill(level, c.relative(side), c.relative(side).above(H), Blocks.STONE);
                            use(helper, lamp.block, wall, face, look.toYRot());
                            wrong = whole(helper, c, lamp, c, back.subtract(of(side)), () -> use(helper, lamp.block, wall, face, look.toYRot()));
                            if (wrong != null) { helper.fail(what + ", in a corner to the " + side + ": " + wrong); return; }
                            fill(level, c.relative(side), c.relative(side).above(H), Blocks.AIR);
                        }
                        on = wall;
                        base = c;
                    }
                    case STAFFS, STAFF -> {
                        on = c.below();
                        face = Direction.UP;
                        base = c;
                    }
                    default -> {
                        // under a ceiling, and under two links of its chain
                        on = c.above(H);
                        face = Direction.DOWN;
                        level.setBlock(on, Blocks.STONE.defaultBlockState(), 3);
                        Block chain = McSlimeBlocks.LABYRINTH_LAMP_CHAIN.get();
                        use(helper, chain, on, face, look.toYRot());
                        use(helper, chain, on.below(), face, look.toYRot());
                        use(helper, lamp.block, on.below(2), face, look.toYRot());
                        wrong = whole(helper, c, lamp, on.below(2 + n), way, () -> use(helper, lamp.block, on.below(2), face, look.toYRot()));
                        if (wrong != null) { helper.fail(what + ", under a chain: " + wrong); return; }
                        fill(level, on.below(2), on.below(), Blocks.AIR);
                        base = on.below(n);
                    }
                }
                use(helper, lamp.block, on, face, look.toYRot());
                wrong = whole(helper, c, lamp, base, way, () -> use(helper, lamp.block, on, face, look.toYRot()));
                if (wrong != null) { helper.fail(what + ": " + wrong); return; }
                if (n > 1) {
                    BlockPos taken = lamp.block.kind() == LabyrinthLampBlock.Kind.HANGING || lamp.block.kind() == LabyrinthLampBlock.Kind.RING ? base : base.above(n - 1);
                    level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
                    // a lamp for a wall may move up or down to where there is room, and there is none
                    if (lamp.block.kind() == LabyrinthLampBlock.Kind.WALL) level.setBlock(c.above(2), Blocks.STONE.defaultBlockState(), 3);
                    if (use(helper, lamp.block, on, face, look.toYRot()) || !found(level, c, lamp.block).isEmpty()) { helper.fail(what + ": it should not go down where a cell is taken"); return; }
                }
            }
        }
        // they hum, and the two that swing creak: the sounds' tags leave out a name they do not know without a word
        for (Lamp lamp : all()) {
            BlockState s = lamp.block.defaultBlockState();
            boolean large = s.is(LabyrinthAmbientSound.tag("labyrinth_lamp_swing_large")), small = s.is(LabyrinthAmbientSound.tag("labyrinth_lamp_swing_small"));
            if (!LabyrinthAmbientSound.LAMP_HUM.from(s) || large != (lamp.block.kind() == LabyrinthLampBlock.Kind.RING) || small != (lamp.block.kind() == LabyrinthLampBlock.Kind.HANGING)) {
                helper.fail(lamp.block + " hums: " + LabyrinthAmbientSound.LAMP_HUM.from(s) + ", creaks as a large one: " + large + ", as a small one: " + small);
                return;
            }
        }
        // the chain: a cap under the ceiling, then a ball in every other link
        arena(level, c);
        Block chain = McSlimeBlocks.LABYRINTH_LAMP_CHAIN.get();
        level.setBlock(c.above(6), Blocks.STONE.defaultBlockState(), 3);
        for (int k = 0; k < 5; k++) use(helper, chain, c.above(6 - k), Direction.DOWN, 0);
        List<Piece> want = List.of(Piece.CAP, Piece.ROD, Piece.JOINT, Piece.ROD, Piece.JOINT);
        for (int k = 0; k < 5; k++) {
            BlockState s = level.getBlockState(c.above(5 - k));
            if (!s.is(chain) || s.getValue(LabyrinthLampChainBlock.PIECE) != want.get(k)) { helper.fail("link " + k + " of a chain should be a " + want.get(k) + " and is " + s); return; }
        }
        // and a lamp lights what is round it, not only itself
        arena(level, c);
        use(helper, McSlimeBlocks.LABYRINTH_STAFF_LAMP_SINGLE.get(), c.below(), Direction.UP, 0);
        BlockPos lit = found(level, c, McSlimeBlocks.LABYRINTH_STAFF_LAMP_SINGLE.get()).entrySet().stream().filter(e -> e.getValue().getLightEmission() == 15).findFirst().orElseThrow().getKey();
        helper.runAfterDelay(40, () -> {
            int beside = level.getBrightness(LightLayer.BLOCK, lit.east()), far = level.getBrightness(LightLayer.BLOCK, lit.east(4));
            arena(level, c);
            if (beside != 14 || far != 11) helper.fail("beside a lamp the light is " + beside + " and four blocks off " + far + ", and should be 14 and 11");
            else helper.succeed();
        });
    }

    /** Turned and mirrored as a structure is, each lamp is one again and looks where it should; what is solid of it stays near it. */
    static void turned(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Lamp lamp : all()) {
            for (int rotation = 0; rotation < 16; rotation++) {
                Map<BlockPos, BlockState> cells = lamp.block.cells(BlockPos.ZERO, rotation);
                for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                    Map<BlockPos, BlockState> to = new HashMap<>();
                    cells.forEach((p, s) -> to.put(p, s.mirror(m).rotate(r)));
                    int now = to.get(BlockPos.ZERO).getValue(LabyrinthLampBlock.ROTATION);
                    if (!to.equals(lamp.block.cells(BlockPos.ZERO, now)) || front(now).dot(turned(front(rotation), m, r)) < 0.999) {
                        helper.fail(lamp.block + " turned " + rotation + " is turned " + now + " when it is " + m + " and " + r);
                        return;
                    }
                }
                for (BlockState s : cells.values()) {
                    AABB box = s.getShape(level, BlockPos.ZERO).bounds();
                    if (box.minX < -1 || box.minY < 0 || box.minZ < -1 || box.maxX > 2 || box.maxY > 1 || box.maxZ > 2) { helper.fail(s + " is solid as far as " + box); return; }
                }
            }
        }
        helper.succeed();
    }

    private static Vec3 along(int turn) {
        double a = Math.toRadians(45 * turn);
        return new Vec3(Math.cos(a), 0, -Math.sin(a));
    }

    private static boolean solid(ServerLevel level, BlockState s, double x, double y, double z) {
        return s.getCollisionShape(level, BlockPos.ZERO).toAabbs().stream().anyMatch(b -> b.contains(x, y, z));
    }

    static void roundCorners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 170, 0));
        LabyrinthArchCornerBlock arch = McSlimeBlocks.LABYRINTH_SKY_ARCH_CORNER.get();
        // by hand: the opening is on the side without a wall, whichever way the player looks
        for (int eighth = 0; eighth < 8; eighth++) for (int side = -2; side <= 2; side += 4) {
            float yaw = 45 * eighth - 180;
            int look = Math.floorMod(-(eighth - 2), 8), wall = look + side & 7;        // yaw 180 is north, and north is 2 eighths round from east
            arena(level, c);
            Vec3 to = along(wall);
            level.setBlock(c.offset((int) Math.round(to.x), 0, (int) Math.round(to.z)), Blocks.STONE.defaultBlockState(), 3);
            use(helper, arch, c.below(), Direction.UP, yaw);
            BlockState s = level.getBlockState(c);
            if (!s.is(arch) || s.getValue(LabyrinthArchCornerBlock.TURN) != (wall + 4 & 7)) { helper.fail("looking " + yaw + " with a wall at " + wall + " an arch corner became " + s); return; }
        }
        for (int turn = 0; turn < 8; turn++) {
            BlockState s = arch.defaultBlockState().setValue(LabyrinthArchCornerBlock.TURN, turn);
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                int now = s.mirror(m).rotate(r).getValue(LabyrinthArchCornerBlock.TURN);
                if (along(now).dot(turned(along(turn), m, r)) < 0.999) { helper.fail("an arch corner turned " + turn + " is turned " + now + " when it is " + m + " and " + r); return; }
            }
            if (turn % 2 != 0) continue;
            Vec3 open = along(turn).scale(0.45);
            if (!solid(level, s, 0.5 - open.x, 0.1, 0.5 - open.z) || solid(level, s, 0.5 + open.x, 0.5, 0.5 + open.z) || !solid(level, s, 0.5 + open.x, 0.9, 0.5 + open.z)) { helper.fail(s + " is solid in the wrong places"); return; }
        }
        // the arch's leg: the player looks at the opening, the wall is on one side or the other, and the arch's own foot is in no leg's way
        LabyrinthArchPostBlock post = McSlimeBlocks.LABYRINTH_SKY_ARCH_POST.get();
        for (Direction look : Direction.Plane.HORIZONTAL) for (boolean right : new boolean[]{false, true}) {
            Direction side = right ? look.getClockWise() : look.getCounterClockWise();
            arena(level, c);
            level.setBlock(c.relative(side), Blocks.STONE.defaultBlockState(), 3);
            use(helper, post, c.below(), Direction.UP, look.toYRot());
            BlockState s = level.getBlockState(c);
            if (!s.is(post) || s.getValue(LabyrinthArchPostBlock.FACING) != look || s.getValue(LabyrinthArchPostBlock.RIGHT) != right) { helper.fail("looking " + look + " with a wall on the " + side + " a leg became " + s); return; }
            Vec3 in = of(look).add(of(side)).scale(0.4);
            if (!solid(level, s, 0.5 + in.x, 0.5, 0.5 + in.z) || solid(level, s, 0.5 - in.x, 0.5, 0.5 - in.z) || solid(level, s, 0.5, 0.5, 0.5)) { helper.fail(s + " is solid in the wrong places"); return; }
            for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                BlockState now = s.mirror(m).rotate(r);
                Direction to = now.getValue(LabyrinthArchPostBlock.FACING), wall = now.getValue(LabyrinthArchPostBlock.RIGHT) ? to.getClockWise() : to.getCounterClockWise();
                if (of(to).dot(turned(of(look), m, r)) < 0.999 || of(wall).dot(turned(of(side), m, r)) < 0.999) { helper.fail(s + " is " + now + " when it is " + m + " and " + r); return; }
            }
            arena(level, c);
            level.setBlock(c.relative(look).above(), arch.defaultBlockState().setValue(LabyrinthArchCornerBlock.TURN, 1), 3);
            use(helper, post, c.below(), Direction.UP, look.toYRot());
            if (level.getBlockState(c).is(post)) { helper.fail("a leg stands in the arch's own foot"); return; }
        }
        for (LabyrinthRoundCornerBlock block : List.of(McSlimeBlocks.LABYRINTH_SKY_ROUND_CORNER.get(), McSlimeBlocks.LABYRINTH_SKY_ROUND_CORNER_SLAB.get(), McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER.get(), McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_ROUND_CORNER_SLAB.get(),
                McSlimeBlocks.LABYRINTH_SKY_WIDE_ROUND_CORNER.get(), McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER.get(), McSlimeBlocks.LABYRINTH_SKY_COPPER_BAND_WIDE_ROUND_CORNER_SLAB.get())) {
            int n = block.cells(BlockPos.ZERO, Direction.NORTH).size(), size = n == 1 ? 1 : 2;
            for (int q = 0; q < 4; q++) {
                float yaw = 90 * q - 135;
                arena(level, c);
                use(helper, block, c.below(), Direction.UP, yaw);
                Map<BlockPos, BlockState> is = found(level, c, block);
                BlockState s = is.get(c);
                if (is.size() != n || s == null) { helper.fail(block + " should be " + n + " cells, the clicked one among them, and is " + is); return; }
                BlockPos middle = block.middleOf(s, c);
                if (!is.equals(block.cells(middle, s.getValue(LabyrinthRoundCornerBlock.FACING)))) { helper.fail(block + " is not where it says: " + is); return; }
                Vec3 edge = edge(s), look = new Vec3(-Math.sin(Math.toRadians(yaw)), 0, Math.cos(Math.toRadians(yaw)));
                if (edge.dot(look) > -0.999) { helper.fail("looking " + yaw + " the round edge should come towards the player: " + s); return; }
                Vec3 o = Vec3.atBottomCenterOf(middle).subtract(edge.scale(Math.sqrt(0.5)));     // the round's own middle
                for (int a = -35; a <= 35; a += 35) for (double far : new double[]{0.86, 1.14}) {
                    Vec3 p = o.add(edge.yRot((float) Math.toRadians(a)).scale(far * size)).add(0, 0.25, 0);
                    BlockPos cell = BlockPos.containing(p);
                    boolean solid = is.containsKey(cell) && solid(level, is.get(cell), p.x - cell.getX(), p.y - cell.getY(), p.z - cell.getZ());
                    if (solid != far < 1) { helper.fail(block + " looking " + yaw + " is " + (solid ? "" : "not ") + "solid " + far * size + " blocks from its middle"); return; }
                }
                for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
                    Map<BlockPos, BlockState> to = new HashMap<>();
                    is.forEach((p, state) -> {
                        BlockPos d = p.subtract(c);
                        to.put(new BlockPos(m == Mirror.FRONT_BACK ? -d.getX() : d.getX(), 0, m == Mirror.LEFT_RIGHT ? -d.getZ() : d.getZ()).rotate(r), state.mirror(m).rotate(r));
                    });
                    var one = to.entrySet().iterator().next();
                    if (!to.equals(block.cells(block.middleOf(one.getValue(), one.getKey()), one.getValue().getValue(LabyrinthRoundCornerBlock.FACING))) || edge(one.getValue()).dot(turned(edge, m, r)) < 0.999) {
                        helper.fail(s + " falls apart when it is " + m + " and " + r + ": " + to);
                        return;
                    }
                }
                BlockPos hit = List.copyOf(is.keySet()).get(q % n);
                block.playerWillDestroy(level, hit, level.getBlockState(hit), helper.makeMockPlayer(GameType.CREATIVE));
                level.setBlock(hit, Blocks.AIR.defaultBlockState(), 3);
                if (!found(level, c, block).isEmpty()) { helper.fail(block + " should go whole when it is broken"); return; }
            }
        }
        arena(level, c);
        helper.succeed();
    }

    /** Where its round edge points. */
    private static Vec3 edge(BlockState s) {
        Direction facing = s.getValue(LabyrinthRoundCornerBlock.FACING);
        return of(facing).add(of(facing.getClockWise())).normalize();
    }
}
