package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthPipeBlock;
import com.pryuan.mcslime.block.LabyrinthPipeKitBlock;
import com.pryuan.mcslime.block.LabyrinthPipeLargeBlock;
import com.pryuan.mcslime.block.LabyrinthPipeMedBlock;
import com.pryuan.mcslime.block.LabyrinthPipeWaterBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The pipes in water (user 2026-12-23, MCSLIME_CAPTURE_STAGE=pipe_water): a pool six deep with pipes standing in it and pipes
 * lying in it that open through its south wall. Each picture twice from the same place: as before, every pipe cell dry, and
 * waterlogged. After ten seconds the hollows must hold no water. Then the nine pieces, each under water in a box of its own with a
 * dry room before its mouth to look in from; and one put down by hand in shallow water, before and after a bucket.
 */
final class PipeWaterStage {
    static final String STAGE = "pipe_water";
    private static final BlockPos O = new BlockPos(4200, 100, 2880);
    private static final int NX = 52, NZ = 12, TOP = 5, QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private record Shot(String name, double ex, double ey, double ez, double x, double y, double z) {}

    private static final List<Shot> SHOTS = List.of(
            new Shot("1_standing_above", 7, 10.5, 15, 7, 4, 5.5), new Shot("2_standing_below", 6.5, 2.5, 11, 6, 2, 5),
            new Shot("3_med_mouth", 3.5, 11.6, 6.5, 3.6, 3, 6.4), new Shot("4_med_inside", 3.5, 7.4, 6.5, 3.6, 4, 6.4),
            new Shot("5_large_mouth", 10.5, 12, 7.9, 10.5, 4.5, 5), new Shot("6_large_inside", 10.5, 7.6, 7.6, 10.5, 4.6, 4),
            new Shot("7_med_lying_outside", 33.5, 2.9, 15.5, 33.5, 2.5, 10), new Shot("8_med_lying_inside", 33.5, 2.5, 12.6, 33.5, 2.5, 4),
            new Shot("9_large_lying_outside", 40.5, 3.2, 17, 40.5, 2.6, 10), new Shot("10_large_lying_inside", 40.5, 2.6, 11.5, 39, 2.2, 3),
            new Shot("11_elbow_inside", 48.5, 2.5, 12.6, 48.5, 2.6, 8), new Shot("12_lying_from_above", 40, 13, 14, 40, 3, 6),
            new Shot("13_lying_under_water", 28.5, 4.2, 9.5, 34, 2.4, 6));
    private static final int BAY = 18, HIGH = 16;
    private static final String HAND = "23_by_hand";
    /** The pieces' pictures, once {@link #build} has put them there. */
    private static volatile List<Shot> pieces = List.of();

    private static Set<BlockPos> hollow = Set.of(), pipes = Set.of();       // pipes: the cells that stand in water
    private static int since;

    private PipeWaterStage() {}

    private static void say(String line, Object... args) { McSlimeMod.LOGGER.info("[PipeWater] " + line, args); }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (mc.player == null || t < 40) return;
        int n = since++, per = 2 * 50;
        if (n == 0) {
            mc.options.fov().set(75);
            mc.options.bobView().set(false);
            server.execute(() -> {
                for (String line : List.of("gamemode spectator @a", "difficulty peaceful", "weather clear", "time set 6000", "gamerule advance_time false")) {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
                }
                look(server, SHOTS.getFirst());
            });
        }
        if (n == 60) server.execute(() -> build(level(server)));
        if (n == 160) server.execute(() -> settled(level(server)));
        if (n < 400) {
            if (n == 380) server.execute(() -> settled(level(server)));
            return;
        }
        int i = (n - 400) / per, local = (n - 400) % per;
        List<Shot> after = pieces;
        if (i >= SHOTS.size() + after.size()) {
            if (local == 0) say("RESULT finished yes");
            if (local == 20) mc.stop();
            return;
        }
        Shot s = i < SHOTS.size() ? SHOTS.get(i) : after.get(i - SHOTS.size());
        boolean hand = s.name.equals(HAND);
        if (local == 0) server.execute(() -> { if (hand) byHand(level(server)); else wet(level(server), false); look(server, s); });
        if (local == 47) grab(mc, s.name + "_before");
        if (local == 50) server.execute(() -> { if (hand) bucket(level(server)); else wet(level(server), true); });
        if (local == 97) grab(mc, s.name + "_after");
    }

    private static ServerLevel level(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    private static void look(IntegratedServer server, Shot s) {
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        p.setGameMode(GameType.SPECTATOR);
        double dx = s.x - s.ex, dy = s.y - s.ey, dz = s.z - s.ez;
        p.teleportTo(level(server), O.getX() + s.ex, O.getY() + s.ey - p.getEyeHeight(), O.getZ() + s.ez, Set.of(),
                (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))), false);
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "pipe_water_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> say("{}", msg.getString()));
    }

    // --- the pool

    private static void build(ServerLevel lv) {
        for (int cx = O.getX() - 16 >> 4; cx <= O.getX() + NX + 16 >> 4; cx++) for (int cz = O.getZ() - 16 >> 4; cz <= O.getZ() + 32 >> 4; cz++) {
            lv.setChunkForced(cx, cz, true);
            lv.getChunk(cx, cz);
        }
        BlockState wall = McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(O.offset(-1, -1, -1), O.offset(NX, 14, NZ + 8))) {
            int x = p.getX() - O.getX(), y = p.getY() - O.getY(), z = p.getZ() - O.getZ();
            boolean stone = y == -1 || y <= TOP && z <= NZ && (x < 0 || x == NX || z < 0 || z == NZ);
            lv.setBlock(p, !stone ? Blocks.AIR.defaultBlockState() : y == -1 && x % 4 == 1 && z % 4 == 1 ? Blocks.SEA_LANTERN.defaultBlockState() : wall, QUIET);
        }
        for (int y = 0; y < 10; y++) {                      // standing: 3, 5 and 2 wide, their ends open over the water
            LabyrinthPipeMedBlock.placeSlice(lv, O.offset(2, y, 5), Direction.Axis.Y, y == 7);
            LabyrinthPipeLargeBlock.placeSlice(lv, O.offset(8, y, 3), Direction.Axis.Y, y == 7);
            for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                lv.setBlock(O.offset(16 + a, y, 5 + b), LabyrinthPipeBlock.state(McSlimeBlocks.LABYRINTH_PIPE.get(), Direction.Axis.Y, a, b), QUIET);
            }
        }
        for (int z = 2; z <= NZ; z++) {                     // lying, their mouths in the south wall
            LabyrinthPipeMedBlock.placeSlice(lv, O.offset(32, 1, z), Direction.Axis.Z, z == 7);
            LabyrinthPipeLargeBlock.placeSlice(lv, O.offset(38, 0, z), Direction.Axis.Z, z == 7);
            if (z >= NZ - 1) LabyrinthPipeMedBlock.placeSlice(lv, O.offset(47, 1, z), Direction.Axis.Z, false);
        }
        for (BlockPos p : BlockPos.betweenClosed(O.offset(32, 1, 1), O.offset(34, 3, 1))) lv.setBlock(p, wall, QUIET);
        for (BlockPos p : BlockPos.betweenClosed(O.offset(38, 0, 1), O.offset(42, 4, 1))) lv.setBlock(p, wall, QUIET);
        for (BlockPos p : List.of(O.offset(33, 2, NZ), O.offset(48, 2, NZ))) lv.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);
        for (BlockPos p : BlockPos.betweenClosed(O.offset(39, 1, NZ), O.offset(41, 3, NZ))) lv.setBlock(p, Blocks.AIR.defaultBlockState(), QUIET);

        // a bend put on by hand, up out of the water
        Hand.use(lv, McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW.get(), O.offset(48, 3, NZ - 1), Direction.NORTH);
        BlockPos open = null;
        for (BlockPos p : BlockPos.betweenClosed(O.offset(44, 0, 0), O.offset(51, 9, NZ - 2))) {
            BlockPos mid = LabyrinthPipeKitBlock.openEnd(lv.getBlockState(p), p, Direction.UP);
            if (mid != null) open = mid;
        }
        say("RESULT bend placed {} {}", open == null ? "NO" : "yes", open == null ? "" : open.subtract(O));
        if (open != null) for (int y = open.getY() + 1; y < O.getY() + 10; y++) LabyrinthPipeMedBlock.placeSlice(lv, new BlockPos(open.getX() - 1, y, open.getZ() - 1), Direction.Axis.Y, false);

        // the hollows, from their mouths; then water everywhere else
        pipes = new HashSet<>();
        hollow = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>(List.of(O.offset(3, 5, 6), O.offset(10, 5, 5), O.offset(33, 2, 8), O.offset(40, 2, 8), O.offset(48, 2, NZ - 1)));
        while (!todo.isEmpty()) {
            BlockPos p = todo.pop();
            if (p.getY() > O.getY() + 9 || p.getZ() > O.getZ() + NZ || !lv.getBlockState(p).isAir() || !hollow.add(p)) continue;
            for (Direction d : Direction.values()) todo.add(p.relative(d));
        }
        for (BlockPos p : BlockPos.betweenClosed(O, O.offset(NX - 1, 9, NZ))) {
            BlockState s = lv.getBlockState(p);
            if (s.getBlock() instanceof LabyrinthPipeWaterBlock) { if (p.getY() <= O.getY() + TOP && p.getZ() < O.getZ() + NZ) pipes.add(p.immutable()); }
            else if (s.isAir() && hollow.contains(p)) lv.setBlock(p, Blocks.LIGHT.defaultBlockState(), QUIET);
            else if (s.isAir() && p.getY() <= O.getY() + TOP && p.getZ() < O.getZ() + NZ) lv.setBlock(p, Blocks.WATER.defaultBlockState(), QUIET);
        }
        List<Shot> shots = new ArrayList<>();
        List<Block> kit = BuiltInRegistries.BLOCK.stream().filter(b -> b instanceof LabyrinthPipeKitBlock).limit(9).toList();      // the later ones: PipePartsStage
        for (int i = 0; i < kit.size(); i++) bay(lv, kit.get(i), i, shots);
        shots.add(new Shot(HAND, spot(9).getX() - O.getX() + 9.5, 6.6, spot(9).getZ() - O.getZ() + 13.5, spot(9).getX() - O.getX() + 9.5, 1.6, spot(9).getZ() - O.getZ() + 9));
        pieces = List.copyOf(shots);
        wet(lv, true);
        for (BlockPos p : BlockPos.betweenClosed(spot(0), spot(9).offset(BAY, HIGH, BAY))) if (!lv.getFluidState(p).isEmpty()) lv.scheduleTick(p.immutable(), Fluids.WATER, 1);
        for (BlockPos p : BlockPos.betweenClosed(O, O.offset(NX - 1, TOP, NZ - 1))) if (!lv.getFluidState(p).isEmpty()) lv.scheduleTick(p.immutable(), Fluids.WATER, 1);
        say("{} pipe cells, {} hollow cells", pipes.size(), hollow.size());
    }

    private static void wet(ServerLevel lv, boolean on) {
        for (BlockPos p : pipes) {
            BlockState s = lv.getBlockState(p);
            if (s.getBlock() instanceof LabyrinthPipeWaterBlock) lv.setBlock(p, s.setValue(LabyrinthPipeWaterBlock.WATERLOGGED, on), QUIET);
        }
    }

    private static void settled(ServerLevel lv) {
        long in = hollow.stream().filter(p -> !lv.getFluidState(p).isEmpty()).count();
        long above = BlockPos.betweenClosedStream(O.offset(-1, TOP + 1, -1), O.offset(NX, 14, NZ + 8)).filter(p -> !lv.getFluidState(p).isEmpty()).count();
        say("RESULT water in the hollows {}: {} cells; above the pool {} cells", in == 0 && above == 0 ? "yes, none" : "NO", in, above);
    }

    // --- the nine pieces

    private static BlockPos spot(int i) { return O.offset(i % 4 * BAY, 0, 40 + i / 4 * BAY); }

    private static void cube(ServerLevel lv, BlockPos mid, Direction out, int r, BlockState s) {
        int x = out.getAxis() == Direction.Axis.X ? 0 : r, y = out.getAxis() == Direction.Axis.Y ? 0 : r, z = out.getAxis() == Direction.Axis.Z ? 0 : r;
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-x, -y, -z), mid.offset(x, y, z))) if (!(lv.getBlockState(p).getBlock() instanceof LabyrinthPipeWaterBlock)) lv.setBlock(p, s, QUIET);
    }

    private static BlockPos top(ServerLevel lv, BlockPos b, Block block) {
        return BlockPos.betweenClosedStream(b, b.offset(BAY, HIGH, BAY)).map(BlockPos::immutable).filter(p -> lv.getBlockState(p).is(block) && lv.getBlockState(p.above()).isAir())
                .max(Comparator.comparingInt(BlockPos::getY)).orElseThrow();
    }

    private record End(BlockPos mid, Direction out) {}

    private static void bay(ServerLevel lv, Block block, int i, List<Shot> shots) {
        BlockState wall = McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        BlockPos b = spot(i), c = b.offset(9, 5, 9);
        for (int cx = b.getX() >> 4; cx <= b.getX() + BAY >> 4; cx++) for (int cz = b.getZ() >> 4; cz <= b.getZ() + BAY >> 4; cz++) { lv.setChunkForced(cx, cz, true); lv.getChunk(cx, cz); }
        for (BlockPos p : BlockPos.betweenClosed(b, b.offset(BAY - 1, HIGH, BAY - 1))) {
            int x = p.getX() - b.getX(), y = p.getY() - b.getY(), z = p.getZ() - b.getZ();
            lv.setBlock(p, x == 0 || x == BAY - 1 || z == 0 || z == BAY - 1 || y == 0 ? wall : air, QUIET);
        }
        lv.setBlock(c.below(), wall, QUIET);
        Block bend = McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW45.get(), slant = McSlimeBlocks.LABYRINTH_PIPE_MED_SLANT.get();
        if (block == slant) {
            Hand.on(lv, bend, c.below(), Direction.UP, Direction.NORTH);
            Hand.on(lv, slant, top(lv, b, bend), Direction.UP, Direction.NORTH);
            Hand.on(lv, slant, top(lv, b, slant), Direction.UP, Direction.NORTH);
            Hand.on(lv, bend, top(lv, b, slant), Direction.UP, Direction.NORTH);
        } else {
            Hand.on(lv, block, c.below(), Direction.UP, Direction.NORTH);
        }
        lv.setBlock(c.below(), air, QUIET);
        Set<BlockPos> cells = new HashSet<>();
        Set<End> ends = new HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(b, b.offset(BAY - 1, HIGH, BAY - 1))) {
            BlockState s = lv.getBlockState(p);
            if (!(s.getBlock() instanceof LabyrinthPipeWaterBlock)) continue;
            cells.add(p.immutable());
            for (Direction d : Direction.values()) {
                BlockPos mid = LabyrinthPipeKitBlock.openEnd(s, p, d);
                if (mid != null) ends.add(new End(mid.immutable(), d));
            }
        }
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath().replace("labyrinth_pipe_med_", "");
        End in = ends.stream().max(Comparator.comparingInt(e -> e.out.getAxis().isHorizontal() ? 2 : e.out == Direction.UP ? 1 : 0)).orElse(null);
        if (in == null) { say("RESULT piece {} NO: {} cells, no mouth", name, cells.size()); return; }
        Direction.Axis axis = in.out.getAxis();             // a length of straight pipe on its mouth, whose far end stands in the room's wall
        BlockPos mouth = in.mid.relative(in.out);
        LabyrinthPipeMedBlock.placeSlice(lv, mouth.offset(axis == Direction.Axis.X ? 0 : -1, axis == Direction.Axis.Y ? 0 : -1, axis == Direction.Axis.Z ? 0 : -1), axis, false);
        for (End e : ends) if (!e.equals(in)) cube(lv, e.mid.relative(e.out), e.out, 1, wall);
        if (block == bend) {                                // its other end is aslant: stopped up all round
            Set<BlockPos> inner = new HashSet<>();
            for (BlockPos p : cells) for (Direction d : Direction.values()) {
                BlockState s = lv.getBlockState(p);
                if ((((LabyrinthPipeWaterBlock) s.getBlock()).inward(s) & LabyrinthPipeWaterBlock.bit(d)) != 0) inner.add(p.relative(d));
            }
            for (BlockPos p : inner) for (Direction d : Direction.values()) if (!p.equals(in.mid) && lv.getBlockState(p.relative(d)).isAir() && !inner.contains(p.relative(d))) lv.setBlock(p.relative(d), wall, QUIET);
        }
        for (int k = 1; k <= 4; k++) {                      // the dry room before the mouth
            cube(lv, mouth.relative(in.out, k), in.out, 2, wall);
            if (k < 4) cube(lv, mouth.relative(in.out, k), in.out, 1, air);
        }
        Set<BlockPos> dry = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>(List.of(mouth.relative(in.out)));
        while (!todo.isEmpty() && dry.size() < 300) {
            BlockPos p = todo.pop();
            if (!lv.getBlockState(p).isAir() || !dry.add(p)) continue;
            for (Direction d : Direction.values()) todo.add(p.relative(d));
        }
        say("RESULT piece {} {}: {} cells, mouth {}, {} dry cells", name, dry.size() < 300 ? "yes" : "NO", cells.size(), in.out, dry.size());
        for (BlockPos p : BlockPos.betweenClosed(b, b.offset(BAY - 1, HIGH - 1, BAY - 1))) if (lv.getBlockState(p).isAir()) lv.setBlock(p, (dry.contains(p) ? Blocks.LIGHT : Blocks.WATER).defaultBlockState(), QUIET);
        hollow.addAll(dry);
        pipes.addAll(cells);
        Vec3 m = Vec3.atCenterOf(mouth), eye = m.relative(in.out, 2.6), at = m.relative(in.out, -1);
        shots.add(new Shot(14 + i + "_" + name, eye.x - O.getX(), eye.y - O.getY(), eye.z - O.getZ(), at.x - O.getX(), at.y - O.getY(), at.z - O.getZ() + (in.out.getAxis() == Direction.Axis.Y ? 0.01 : 0)));
    }

    // --- one put down by hand in water two deep, and a bucket

    private static void byHand(ServerLevel lv) {
        BlockPos b = spot(9);
        for (int cx = b.getX() >> 4; cx <= b.getX() + BAY >> 4; cx++) for (int cz = b.getZ() >> 4; cz <= b.getZ() + BAY >> 4; cz++) lv.setChunkForced(cx, cz, true);
        for (BlockPos p : BlockPos.betweenClosed(b, b.offset(BAY - 1, HIGH, BAY - 1))) {
            int x = p.getX() - b.getX(), y = p.getY() - b.getY(), z = p.getZ() - b.getZ();
            boolean shell = y == 0 || y < 4 && (x == 0 || x == BAY - 1 || z == 0 || z == BAY - 1);
            lv.setBlock(p, (shell ? McSlimeBlocks.LABYRINTH_PALE_BRICK.get() : y < 3 ? Blocks.WATER : Blocks.AIR).defaultBlockState(), QUIET);
        }
        Hand.on(lv, McSlimeBlocks.LABYRINTH_PIPE_MED_ELBOW.get(), b.offset(9, 0, 9), Direction.UP, Direction.NORTH);
        say("RESULT by hand: {}", count(lv, b));
    }

    /** An empty bucket on the cell nearest the camera at the water's surface. */
    private static void bucket(ServerLevel lv) {
        BlockPos b = spot(9);
        BlockPos at = BlockPos.betweenClosedStream(b.offset(1, 2, 1), b.offset(BAY - 2, 2, BAY - 2)).map(BlockPos::immutable).filter(p -> lv.getBlockState(p).getBlock() instanceof LabyrinthPipeWaterBlock)
                .max(Comparator.comparingInt(BlockPos::getZ)).orElseThrow();
        ItemStack got = ((LabyrinthPipeWaterBlock) lv.getBlockState(at).getBlock()).pickupBlock(null, lv, at, lv.getBlockState(at));
        say("RESULT bucket at {} gives {}: {}", at.subtract(b), got, count(lv, b));
    }

    private static String count(ServerLevel lv, BlockPos b) {
        int[] n = new int[2];
        for (BlockPos p : BlockPos.betweenClosed(b, b.offset(BAY - 1, HIGH, BAY - 1))) {
            BlockState s = lv.getBlockState(p);
            if (s.getBlock() instanceof LabyrinthPipeWaterBlock) n[s.getValue(LabyrinthPipeWaterBlock.WATERLOGGED) ? 0 : 1]++;
        }
        return n[0] + " cells in water, " + n[1] + " dry";
    }

    /** Puts a block down the way a player does who looks a little up. */
    private static final class Hand {
        static void use(ServerLevel lv, Block block, BlockPos on, Direction face) { on(lv, block, on, face, face); }

        static void on(ServerLevel lv, Block block, BlockPos on, Direction face, Direction look) {
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(lv);
            Vec3 at = Vec3.atCenterOf(on).relative(look, -6);
            player.setPos(at.x, at.y - 1.62, at.z);
            player.setYRot(look.toYRot());
            player.setYHeadRot(look.toYRot());
            player.setXRot(-10);
            ItemStack stack = new ItemStack(block);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false)));
        }
    }
}
