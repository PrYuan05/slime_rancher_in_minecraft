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
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The pipes in water (user 2026-12-23, MCSLIME_CAPTURE_STAGE=pipe_water): a pool six deep with pipes standing in it and pipes
 * lying in it that open through its south wall. Each picture twice from the same place: as before, every pipe cell dry, and
 * waterlogged. After ten seconds the hollows must hold no water.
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
            new Shot("11_elbow_inside", 48.5, 2.5, 12.6, 48.5, 2.6, 8), new Shot("12_lying_from_above", 40, 13, 14, 40, 3, 6));

    private static Set<BlockPos> hollow = Set.of(), pipes = Set.of();
    private static int since;

    private PipeWaterStage() {}

    private static void say(String line, Object... args) { McSlimeMod.LOGGER.info("[PipeWater] " + line, args); }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (mc.player == null || t < 40) return;
        int n = since++, per = 2 * 90;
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
        if (i >= SHOTS.size()) {
            if (local == 0) say("RESULT finished yes");
            if (local == 20) mc.stop();
            return;
        }
        Shot s = SHOTS.get(i);
        if (local == 0) server.execute(() -> { wet(level(server), false); look(server, s); });
        if (local == 85) grab(mc, s.name + "_before");
        if (local == 90) server.execute(() -> wet(level(server), true));
        if (local == 170) grab(mc, s.name + "_after");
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
            if (s.getBlock() instanceof LabyrinthPipeWaterBlock) pipes.add(p.immutable());
            else if (s.isAir() && hollow.contains(p)) lv.setBlock(p, Blocks.LIGHT.defaultBlockState(), QUIET);
            else if (s.isAir() && p.getY() <= O.getY() + TOP && p.getZ() < O.getZ() + NZ) lv.setBlock(p, Blocks.WATER.defaultBlockState(), QUIET);
        }
        wet(lv, true);
        for (BlockPos p : BlockPos.betweenClosed(O, O.offset(NX - 1, TOP, NZ - 1))) if (!lv.getFluidState(p).isEmpty()) lv.scheduleTick(p.immutable(), Fluids.WATER, 1);
        say("{} pipe cells, {} hollow cells", pipes.size(), hollow.size());
    }

    private static void wet(ServerLevel lv, boolean on) {
        for (BlockPos p : pipes) {
            BlockState s = lv.getBlockState(p);
            if (s.getBlock() instanceof LabyrinthPipeWaterBlock) lv.setBlock(p, s.setValue(LabyrinthPipeWaterBlock.WATERLOGGED, on && p.getY() <= O.getY() + TOP && p.getZ() < O.getZ() + NZ), QUIET);
        }
    }

    private static void settled(ServerLevel lv) {
        long in = hollow.stream().filter(p -> !lv.getFluidState(p).isEmpty()).count();
        long above = BlockPos.betweenClosedStream(O.offset(-1, TOP + 1, -1), O.offset(NX, 14, NZ + 8)).filter(p -> !lv.getFluidState(p).isEmpty()).count();
        say("RESULT water in the hollows {}: {} cells; above the pool {} cells", in == 0 && above == 0 ? "yes, none" : "NO", in, above);
    }

    /** Puts a block down the way a player does who looks a little up. */
    private static final class Hand {
        static void use(ServerLevel lv, Block block, BlockPos on, Direction face) {
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(lv);
            Vec3 at = Vec3.atCenterOf(on).relative(face, -6);
            player.setPos(at.x, at.y - 1.62, at.z);
            player.setYRot(face.toYRot());
            player.setYHeadRot(face.toYRot());
            player.setXRot(-10);
            ItemStack stack = new ItemStack(block);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false)));
        }
    }
}
