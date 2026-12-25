package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.LabyrinthGeyserSmallBlock;
import com.pryuan.mcslime.block.LabyrinthPipeKitBlock;
import com.pryuan.mcslime.block.LabyrinthPipeThinElbowBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** The round pipe's bends and fittings, the clay pots and the planter, put down by hand (sky buildings, 2026-12-23). */
final class PipeKitGameTests {
    private PipeKitGameTests() {}

    private static final int R = 14;

    /** A piece and its cells. */
    private record Piece(Block block, int cells) {}

    private static List<Piece> all() {
        return List.of(new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW.get(), 28), new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_S_LONG.get(), 70),
                new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_S_SHORT.get(), 60), new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW45.get(), 19),
                new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_SLANT.get(), 12), new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_END_CAP.get(), 9),
                new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_ROUND_GRATE.get(), 9), new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_WALL_SEAT.get(), 8),
                new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_ROUND_SUPPORT.get(), 8), new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_TEE.get(), 47),
                new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_WINDOW.get(), 48), new Piece(McSlimeBlocks.LABYRINTH_PIPE_MED_BURST.get(), 24),
                new Piece(McSlimeBlocks.LABYRINTH_PIPE_LARGE_ELBOW.get(), 92), new Piece(McSlimeBlocks.LABYRINTH_PIPE_LARGE_TEE.get(), 119));
    }

    private static void arena(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, R, R))) {
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, -1, R))) {
            level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c, Block block) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, 0, -R), c.offset(R, R, R))) {
            BlockState s = level.getBlockState(p);
            if (s.is(block)) out.put(p.immutable(), s);
        }
        return out;
    }

    /** As a player does it: the block that is clicked has the first say, then the item. */
    private static boolean use(GameTestHelper helper, ItemStack stack, BlockPos on, Direction face, Direction look, float pitch) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = Vec3.atCenterOf(on).relative(look.getOpposite(), 6);
        player.setPos(at.x, at.y - 1.62, at.z);
        player.setYRot(look.toYRot());
        player.setXRot(pitch);
        player.setYHeadRot(look.toYRot());   // the way a player looks is read from the head
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false);
        if (!helper.getLevel().getBlockState(on).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit).consumesAction()) {
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        }
        return player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty();
    }

    private static boolean use(GameTestHelper helper, Block block, BlockPos on, Direction face, Direction look) {
        return use(helper, new ItemStack(block), on, face, look, -10);   // a little up: level, which way is next nearest is chance
    }

    /** The highest cell of {@code block} with nothing over it: once a slanted length goes on from a bend, it covers the middle one of the bend's three highest. */
    private static BlockPos top(ServerLevel level, BlockPos c, Block block) {
        return found(level, c, block).keySet().stream().filter(p -> level.getBlockState(p.above()).isAir()).max(java.util.Comparator.comparingInt(BlockPos::getY)).orElse(c);
    }

    /** An open end: a cell of it, the way it faces, its middle. */
    private record End(BlockPos cell, Direction face, BlockPos mid) {}

    /** The open end of {@code block} with nothing solid before it, or null. */
    private static End free(ServerLevel level, BlockPos c, Block block) {
        for (var e : found(level, c, block).entrySet()) {
            for (Direction d : Direction.values()) {
                BlockPos mid = LabyrinthPipeKitBlock.openEnd(e.getValue(), e.getKey(), d);
                if (mid != null && level.getBlockState(e.getKey().relative(d)).isAir()) return new End(e.getKey(), d, mid);
            }
        }
        return null;
    }

    private static boolean opensOn(ServerLevel level, BlockPos c, Block block, BlockPos mid, Direction face) {
        return found(level, c, block).entrySet().stream().anyMatch(e -> mid.equals(LabyrinthPipeKitBlock.openEnd(e.getValue(), e.getKey(), face)));
    }

    /** Each piece goes down whole on the floor and on a wall, looking all four ways, and breaks whole. */
    static void whole(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 60, 0));
        for (Piece piece : all()) {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                for (boolean wall : new boolean[] {false, true}) {
                    String what = piece.block + (wall ? " on a wall" : " on the floor") + " looking " + look;
                    arena(level, c);
                    BlockPos on = c.below();
                    Direction face = Direction.UP;
                    if (wall) {
                        on = c.above(6).relative(look);
                        face = look.getOpposite();
                        level.setBlock(on, Blocks.STONE.defaultBlockState(), 3);
                    }
                    boolean used = use(helper, piece.block, on, face, look);
                    Map<BlockPos, BlockState> is = found(level, c, piece.block);
                    Set<BlockState> kinds = new HashSet<>(is.values());
                    if (!used || is.size() != piece.cells || kinds.size() != piece.cells
                            || is.values().stream().map(s -> s.getValue(LabyrinthPipeKitBlock.TURN)).distinct().count() != 1) {
                        helper.fail(what + ": used " + used + ", " + is.size() + " cells of " + piece.cells + ", " + kinds.size() + " different");
                        return;
                    }
                    BlockPos hit = is.keySet().iterator().next();
                    piece.block.playerWillDestroy(level, hit, is.get(hit), helper.makeMockPlayer(GameType.CREATIVE));
                    level.removeBlock(hit, false);
                    int left = found(level, c, piece.block).size();
                    if (left != 0) { helper.fail(what + ": breaking one cell should break it all, " + left + " are left"); return; }
                }
            }
        }
        arena(level, c);
        helper.succeed();
    }

    /** Pieces and the straight pipe go on from each other's open ends; a slanted run is closed by a second bend. */
    static void joins(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 84, 0));
        Block elbow = McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW.get(), med = McSlimeBlocks.LABYRINTH_PIPE_MED.get(),
                bend = McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW45.get(), slant = McSlimeBlocks.LABYRINTH_PIPE_MED_SLANT.get();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            for (Piece piece : all()) {
                if (piece.block == elbow || piece.block == slant || LabyrinthPipeKitBlock.halfWidth(piece.block) != 1) continue;
                String what = piece.block + " on a 90 degree bend looking " + look;
                arena(level, c);
                use(helper, elbow, c.below(), Direction.UP, look);
                End end = free(level, c, elbow);
                if (end == null || end.face != look) { helper.fail(what + ": the bend should open to " + look + ", got " + end); return; }
                if (piece.block == McSlimeBlocks.LABYRINTH_PIPE_MED_S_LONG.get()
                        && (use(helper, new ItemStack(piece.block), end.cell, end.face, look, 10) || !found(level, c, piece.block).isEmpty())) {
                    helper.fail(what + ": leaning down into the floor it should not go in at all");
                    return;
                }
                boolean used = use(helper, piece.block, end.cell, end.face, look);
                int n = found(level, c, piece.block).size();
                if (!used || n != piece.cells || !opensOn(level, c, piece.block, end.mid.relative(end.face), end.face.getOpposite())) {
                    helper.fail(what + " should go on from its open end: used " + used + ", " + n + " cells of " + piece.cells);
                    return;
                }
            }
            for (int lengths = 1; lengths <= 3; lengths++) {
                String what = lengths + " slanted lengths looking " + look;
                arena(level, c);
                use(helper, bend, c.below(), Direction.UP, look);
                for (int i = 0; i < lengths; i++) {
                    BlockPos on = top(level, c, bend);
                    if (!use(helper, slant, on, Direction.UP, look)) { helper.fail(what + ": length " + i + " did not go on"); return; }
                    if (found(level, c, slant).size() != 12 * (i + 1)) { helper.fail(what + ": " + found(level, c, slant).size() + " slanted cells after " + (i + 1)); return; }
                }
                BlockPos on = top(level, c, slant);
                if (!use(helper, bend, on, Direction.UP, look) || found(level, c, bend).size() != 38) { helper.fail(what + ": the second bend should close it, " + found(level, c, bend).size() + " bend cells"); return; }
                End end = free(level, c, bend);
                if (end == null) { helper.fail(what + ": closed, it should have one open end"); return; }
                if (!use(helper, med, end.cell, end.face, look) || !opensOn(level, c, med, end.mid.relative(end.face), end.face.getOpposite())) {
                    helper.fail(what + ": the straight pipe should go on in line from " + end);
                    return;
                }
            }
        }
        // whichever cell of the first length is used, the second goes on the same, and whichever cell is broken a whole length goes
        Set<BlockPos> same = null;
        for (int i = 0; i < 12; i++) {
            String what = "the second slanted length, cell " + i + " used";
            arena(level, c);
            use(helper, bend, c.below(), Direction.UP, Direction.NORTH);
            use(helper, slant, found(level, c, bend).keySet().stream().max(BlockPos::compareTo).orElse(c), Direction.UP, Direction.NORTH);
            List<BlockPos> first = found(level, c, slant).keySet().stream().sorted().toList();
            if (first.size() != 12) { helper.fail(what + ": " + first.size() + " cells in the first length"); return; }
            BlockPos on = first.get(i);
            Direction open = Stream.of(Direction.UP, Direction.NORTH, Direction.EAST, Direction.WEST).filter(d -> level.getBlockState(on.relative(d)).isAir()).findFirst().orElse(null);
            if (open == null) { helper.fail(what + ": no open face to use it on"); return; }
            boolean used = use(helper, slant, on, open, Direction.NORTH);
            Map<BlockPos, BlockState> is = found(level, c, slant);
            if (same == null) same = is.keySet();
            if (!used || is.size() != 24 || !is.keySet().equals(same) || found(level, c, bend).size() != 19) {
                helper.fail(what + ": used " + used + ", " + is.size() + " slanted cells, the same as from cell 0: " + is.keySet().equals(same));
                return;
            }
            BlockPos hit = is.keySet().stream().sorted().toList().get(2 * i + i % 2);
            slant.playerWillDestroy(level, hit, is.get(hit), helper.makeMockPlayer(GameType.CREATIVE));
            level.removeBlock(hit, false);
            int left = found(level, c, slant).size();
            if (left != 12) { helper.fail(what + ": breaking one length should leave 12 cells, not " + left); return; }
        }
        String wrong = wide(helper, level, c);
        if (wrong == null) wrong = thin(helper, level, c);
        arena(level, c);
        if (wrong != null) helper.fail(wrong);
        else helper.succeed();
    }

    /** The 5-wide pipe and its bend and T go on from each other's open ends as the 3-wide ones do. What is wrong, or null. */
    private static String wide(GameTestHelper helper, ServerLevel level, BlockPos c) {
        Block elbow = McSlimeBlocks.LABYRINTH_PIPE_LARGE_ELBOW.get(), pipe = McSlimeBlocks.LABYRINTH_PIPE_LARGE.get(), tee = McSlimeBlocks.LABYRINTH_PIPE_LARGE_TEE.get();
        for (Direction look : Direction.Plane.HORIZONTAL) {
            for (Block next : List.of(pipe, elbow, tee)) {
                String what = next + " on a 5 wide bend looking " + look;
                arena(level, c);
                use(helper, elbow, c.below(), Direction.UP, look);
                End end = free(level, c, elbow);
                if (end == null || end.face != look) return what + ": the bend should open to " + look + ", got " + end;
                boolean used = use(helper, next, end.cell, end.face, look);
                int n = found(level, c, next).size(), all = next == pipe ? 16 : next == tee ? 119 : 2 * 92;
                if (!used || n != all || !opensOn(level, c, next, end.mid.relative(end.face), end.face.getOpposite())) return what + " should go on from its open end: used " + used + ", " + n + " cells of " + all;
            }
            String what = "a 5 wide T on the straight pipe looking " + look;
            arena(level, c);
            use(helper, pipe, c.below(), Direction.UP, look);
            BlockPos cell = found(level, c, pipe).keySet().stream().max(BlockPos::compareTo).orElse(c), mid = LabyrinthPipeKitBlock.openEnd(level.getBlockState(cell), cell, Direction.UP);
            if (mid == null || !use(helper, tee, cell, Direction.UP, look) || !opensOn(level, c, tee, mid.above(), Direction.DOWN)) return what + " should stand on its middle, " + mid;
        }
        return null;
    }

    /** The 1-wide bend goes on from the side that was clicked and turns off the way the player looks. What is wrong, or null. */
    private static String thin(GameTestHelper helper, ServerLevel level, BlockPos c) {
        Block bend = McSlimeBlocks.LABYRINTH_PIPE_THIN_ELBOW.get();
        BlockPos at = c.above(6);
        for (Direction face : Direction.values()) {
            for (Direction look : Direction.Plane.HORIZONTAL) {
                if (face.getAxis().isHorizontal() && look != face.getOpposite()) continue;
                arena(level, c);
                level.setBlock(at.relative(face.getOpposite()), Blocks.STONE.defaultBlockState(), 3);
                boolean used = use(helper, bend, at.relative(face.getOpposite()), face, look);      // it looks a little up
                BlockState is = level.getBlockState(at);
                LabyrinthPipeThinElbowBlock.Ends should = LabyrinthPipeThinElbowBlock.Ends.of(face.getOpposite(), face.getAxis() == Direction.Axis.Y ? look : Direction.UP);
                if (!used || !is.is(bend) || is.getValue(LabyrinthPipeThinElbowBlock.ENDS) != should) return bend + " on the " + face + " side looking " + look + " should be " + should + ", not " + is;
            }
        }
        return null;
    }

    /** A pot takes a plant and gives it back; planters side by side join, and part again. */
    static void pots(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 104, 0));
        arena(level, c);
        for (Block pot : List.of(McSlimeBlocks.LABYRINTH_POT_LOW.get(), McSlimeBlocks.LABYRINTH_POT_ROUND.get(), McSlimeBlocks.LABYRINTH_POT_TALL.get(), McSlimeBlocks.LABYRINTH_PLANTER.get())) {
            level.setBlock(c, Blocks.AIR.defaultBlockState(), 3);
            use(helper, pot, c.below(), Direction.UP, Direction.NORTH);
            BlockState empty = level.getBlockState(c);
            if (!empty.is(pot)) { helper.fail(pot + " should stand on the floor"); return; }
            for (Block plant : List.of(McSlimeBlocks.SS_BLUE_TUFT.get(), McSlimeBlocks.SS_PINK_TUFT.get(), McSlimeBlocks.DREAM_TUFT.get())) {
                if (!use(helper, plant, c, Direction.UP, Direction.NORTH) || level.getBlockState(c).equals(empty)) { helper.fail(pot + " should take " + plant); return; }
                Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                level.getBlockState(c).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(c), Direction.UP, c, false));
                if (!level.getBlockState(c).equals(empty) || !player.getInventory().contains(new ItemStack(plant))) { helper.fail(pot + " should give " + plant + " back"); return; }
            }
        }
        Block planter = McSlimeBlocks.LABYRINTH_PLANTER.get();
        use(helper, planter, c.east().below(), Direction.UP, Direction.NORTH);
        if (!level.getBlockState(c).getValue(BlockStateProperties.EAST) || !level.getBlockState(c.east()).getValue(BlockStateProperties.WEST)) { helper.fail("two planters side by side should join"); return; }
        level.destroyBlock(c.east(), false);
        if (level.getBlockState(c).getValue(BlockStateProperties.EAST)) { helper.fail("a planter left alone should close its side"); return; }
        arena(level, c);
        helper.succeed();
    }

    /** The 3-wide geyser goes down and comes up whole, not where a cell is taken, and throws up from its grate but not from its collar. */
    static void smallGeyser(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 124, 0));
        LabyrinthGeyserSmallBlock geyser = McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get();
        arena(level, c);
        level.setBlock(c.offset(1, 0, 1), Blocks.STONE.defaultBlockState(), 3);
        use(helper, geyser, c.below(), Direction.UP, Direction.NORTH);
        if (!found(level, c, geyser).isEmpty()) { helper.fail("a small geyser should not go down where a cell is taken"); return; }
        level.setBlock(c.offset(1, 0, 1), Blocks.AIR.defaultBlockState(), 3);
        boolean used = use(helper, geyser, c.below(), Direction.UP, Direction.NORTH);
        Map<BlockPos, BlockState> is = found(level, c, geyser);
        if (!used || is.size() != 9 || new HashSet<>(is.values()).size() != 9 || !(level.getBlockEntity(c) instanceof LabyrinthGeyserBlockEntity)) {
            helper.fail("a small geyser should be 9 cells round its jet, got " + is.size());
            return;
        }
        for (BlockPos p : is.keySet()) {
            double high = is.get(p).getCollisionShape(level, p).max(Direction.Axis.Y);
            if (high > 0.6) { helper.fail("the small geyser should be walked onto without a jump, it is " + high + " high"); return; }
        }
        double[][] stands = {{0, 0}, {0.7, 0}, {0, -0.7}, {1.2, 0}, {0.9, 0.9}};
        for (int i = 0; i < stands.length; i++) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(c.getX() + 0.5 + stands[i][0], c.getY() + geyser.top(), c.getZ() + 0.5 + stands[i][1]);
            player.setDeltaMovement(Vec3.ZERO);
            BlockPos on = BlockPos.containing(player.getX(), c.getY() + 0.1, player.getZ());
            geyser.stepOn(level, on, level.getBlockState(on), player);
            if ((player.getDeltaMovement().y > 1.0) != (i < 3)) { helper.fail("standing " + stands[i][0] + ", " + stands[i][1] + " off the middle: thrown up at " + player.getDeltaMovement().y); return; }
        }
        level.destroyBlock(c.offset(-1, 0, 0), false);
        int left = found(level, c, geyser).size();
        if (left != 0) { helper.fail("a broken small geyser should go whole, " + left + " cells are left"); return; }
        arena(level, c);
        helper.succeed();
    }

    /**
     * User 2026-12-23 (「不扣血」): whatever a labyrinth geyser throws up comes down unhurt the first time, wherever that is; the next fall
     * from as high hurts again, and so does one that no geyser had a part in. The Gordo geyser is as it was: only its own vent is soft.
     */
    static void firstLanding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(2, 0, 2)), c = floor.above();
        List<ChunkPos> forced = new ArrayList<>();                   // cows only fall where the chunk runs entities
        for (int cx = (floor.getX() - 3) >> 4; cx <= (floor.getX() + 13) >> 4; cx++)
            for (int cz = (floor.getZ() - 3) >> 4; cz <= (floor.getZ() + 7) >> 4; cz++)
                if (level.setChunkForced(cx, cz, true)) forced.add(new ChunkPos(cx, cz));
        PrismaPlortGameTests.makeAround(level, forced);
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(13, 0, 7))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-3, 1, -3), floor.offset(13, 30, 7))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        String[] names = {"small geyser", "large geyser", "gordo geyser", "no geyser"};
        int[] at = {0, 6, 11, 3};
        double[] top = {McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().top(), McSlimeBlocks.LABYRINTH_GEYSER.get().top(), 1, 22};
        use(helper, McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get(), floor, Direction.UP, Direction.NORTH);
        use(helper, McSlimeBlocks.LABYRINTH_GEYSER.get(), floor.east(at[1]), Direction.UP, Direction.NORTH);
        level.setBlock(c.east(at[2]), McSlimeBlocks.GORDO_GEYSER.get().defaultBlockState(), 3);
        Cow[] cows = new Cow[4];
        for (int i = 0; i < 4; i++) {
            cows[i] = EntityTypes.COW.create(level, EntitySpawnReason.TRIGGERED);
            cows[i].goalSelector.removeAllGoals(g -> true);
            cows[i].getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);
            cows[i].setHealth(40);
            cows[i].setPos(c.getX() + at[i] + 0.5, c.getY() + top[i], c.getZ() + (i < 3 ? 0.5 : 5.5));
            level.addFreshEntity(cows[i]);
        }
        int[] stage = {0, 0, 0, 2};                                  // 0 going up, 1 set over the stone, 2 dropped (again), 3 done
        long[] since = new long[4];
        float[][] lost = new float[4][2];
        helper.onEachTick(() -> {
            for (int i = 0; i < 4; i++) {
                Cow cow = cows[i];
                double y = cow.getY() - c.getY();
                if (stage[i] == 0 && y > 10) {
                    cow.setPos(cow.getX(), cow.getY(), c.getZ() + 5.5);
                    stage[i] = 1;
                } else if ((stage[i] == 1 || stage[i] == 2) && cow.onGround() && y < 1 && helper.getTick() > since[i] + 5) {
                    lost[i][stage[i] - 1] = 40 - cow.getHealth();
                    cow.setHealth(40);
                    if (++stage[i] == 2) {
                        cow.setPos(cow.getX(), c.getY() + 22, cow.getZ());
                        cow.setDeltaMovement(Vec3.ZERO);
                        since[i] = helper.getTick();
                    }
                }
            }
        });
        helper.runAfterDelay(200, () -> {
            for (ChunkPos p : forced) level.setChunkForced(p.x(), p.z(), false);
            for (Cow cow : cows) cow.discard();
            for (int i = 0; i < 4; i++) {
                if (stage[i] != 3) { helper.fail(names[i] + ": the cow stopped at stage " + stage[i] + ", " + (cows[i].getY() - c.getY()) + " up"); return; }
                if (i < 2 ? lost[i][0] != 0 : i == 2 && lost[i][0] < 15) { helper.fail(names[i] + ": lost " + lost[i][0] + " when it first came down beside it"); return; }
                if (lost[i][1] < 15) { helper.fail(names[i] + ": lost only " + lost[i][1] + " when it was dropped from 22 up"); return; }
            }
            helper.succeed();
        });
    }

    /**
     * How high a labyrinth geyser throws can be set for one alone (Tower D's balcony is 28 blocks up): one that has no Lift throws as it always
     * did and saves none, the others go as high as theirs says, on both sides after saving and loading, and still come down unhurt.
     */
    static void geyserLift(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(2, 0, 2)), c = floor.above();
        List<ChunkPos> forced = new ArrayList<>();
        for (int cx = (floor.getX() - 3) >> 4; cx <= (floor.getX() + 13) >> 4; cx++)
            for (int cz = (floor.getZ() - 3) >> 4; cz <= (floor.getZ() + 3) >> 4; cz++)
                if (level.setChunkForced(cx, cz, true)) forced.add(new ChunkPos(cx, cz));
        PrismaPlortGameTests.makeAround(level, forced);
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-3, 0, -3), floor.offset(13, 0, 3))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 3);
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-3, 1, -3), floor.offset(13, 36, 3))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        String[] names = {"a large geyser as ever", "a large one set to 31", "a small one set to 12"};
        int[] at = {0, 6, 11}, lift = {0, 31, 12};
        Cow[] cows = new Cow[3];
        for (int i = 0; i < 3; i++) {
            BlockPos mid = c.east(at[i]);
            var block = i < 2 ? McSlimeBlocks.LABYRINTH_GEYSER.get() : McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get();
            use(helper, block, mid.below(), Direction.UP, Direction.NORTH);
            if (!(level.getBlockEntity(mid) instanceof LabyrinthGeyserBlockEntity geyser)) { helper.fail(names[i] + ": it is not there"); return; }
            if (lift[i] > 0) geyser.setLift(lift[i]);
            var saved = geyser.saveWithFullMetadata(level.registryAccess());
            if (saved.contains("Lift") != (lift[i] > 0) || geyser.getUpdateTag(level.registryAccess()).getIntOr("Lift", 0) != lift[i]) { helper.fail(names[i] + ": it is saved as " + saved); return; }
            var again = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(mid, level.getBlockState(mid), saved, level.registryAccess());
            if (!(again instanceof LabyrinthGeyserBlockEntity other) || other.lift() != lift[i]) { helper.fail(names[i] + ": it comes back as " + again); return; }
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setPos(mid.getX() + 0.5, mid.getY() + block.top(), mid.getZ() + 0.5);
            player.setDeltaMovement(Vec3.ZERO);
            block.stepOn(level, mid, level.getBlockState(mid), player);
            if (Math.abs(player.getDeltaMovement().y - LabyrinthGeyserBlockEntity.speedFor(lift[i])) > 1e-9) { helper.fail(names[i] + ": a player is thrown at " + player.getDeltaMovement().y); return; }
            // who falls down the shaft beside it: a set one catches him, the others leave it as it was
            player.setPos(mid.getX() + 3.5, mid.getY() + 9, mid.getZ() + 0.5);
            player.fallDistance = 25;
            if (geyser.catches(player) != (lift[i] > 0) || player.causeFallDamage(25, 1, level.damageSources().fall()) == lift[i] > 0) { helper.fail(names[i] + ": wrong about who falls beside it"); return; }
            player.fallDistance = 1;
            if (geyser.catches(player)) { helper.fail(names[i] + ": it catches one who does not fall"); return; }
            player.setPos(mid.getX() + 11, mid.getY() + 9, mid.getZ() + 0.5);
            player.fallDistance = 25;
            if (geyser.catches(player)) { helper.fail(names[i] + ": it catches one who falls far from it"); return; }
            cows[i] = EntityTypes.COW.create(level, EntitySpawnReason.TRIGGERED);
            cows[i].goalSelector.removeAllGoals(g -> true);
            cows[i].setPos(mid.getX() + 0.5, mid.getY() + block.top(), mid.getZ() + 0.5);
            level.addFreshEntity(cows[i]);
        }
        double[] high = new double[3];
        boolean[] beside = new boolean[3], down = new boolean[3];
        double[] from = {McSlimeBlocks.LABYRINTH_GEYSER.get().top(), McSlimeBlocks.LABYRINTH_GEYSER.get().top(), McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().top()};
        helper.onEachTick(() -> {
            for (int i = 0; i < 3; i++) {
                double y = cows[i].getY() - c.getY();
                if (!beside[i]) high[i] = Math.max(high[i], y - from[i]);
                if (!beside[i] && y > 5 && cows[i].getDeltaMovement().y < 0) {      // over the top: down on the stone beside them, not on the vent again
                    cows[i].setPos(cows[i].getX(), cows[i].getY(), c.getZ() + 3.5);
                    beside[i] = true;
                }
                if (beside[i] && cows[i].onGround() && y < 0.1) down[i] = true;
            }
        });
        helper.runAfterDelay(140, () -> {
            for (ChunkPos p : forced) level.setChunkForced(p.x(), p.z(), false);
            for (Cow cow : cows) cow.discard();
            for (int i = 0; i < 3; i++) {
                double want = lift[i] > 0 ? lift[i] : LabyrinthGeyserBlockEntity.rise(com.pryuan.mcslime.block.GordoGeyserBlock.LAUNCH_VELOCITY_Y);
                if (Math.abs(high[i] - want) > 0.6) { helper.fail(names[i] + ": it throws " + high[i] + " up, not " + want); return; }
                if (!down[i] || cows[i].getHealth() < cows[i].getMaxHealth()) { helper.fail(names[i] + ": down " + down[i] + ", health " + cows[i].getHealth()); return; }
            }
            helper.succeed();
        });
    }
}
