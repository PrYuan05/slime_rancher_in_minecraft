package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.player;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PrismaCoreBlock;
import com.pryuan.mcslime.block.PrismaCoreBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * MCSLIME_CAPTURE_STAGE=core_body: the Prisma Core in its hall, before the labyrinth is purified and after: from the balcony, from the floor and close by, from Gigi's room,
 * twice over from nearly the same place (a flicker would differ), and a film of the one becoming the other. Between them it is timed how long a frame takes with it and
 * without it (as it was with unseen barriers in its place): {@code [CORE BODY]} in the log. Pictures core_body_*.png.
 */
final class CoreBodyStage {
    private CoreBodyStage() {}

    private static final int ROUNDS = 3;
    /** Seconds of a timed view that go by before its frames count, and until which they do. */
    private static final double FROM = 2.6, TO = 6.3;

    private static final ShotList SHOTS = new ShotList("core_body_", shots());

    private static Shot[] shots() {
        List<Shot> shots = new ArrayList<>();
        shots.add(Shot.late("01_before_balcony", 500, s -> { purified(s, false); CoreHallStage.build(s); balcony(s, 0); }));
        shots.add(Shot.late("02_before_floor", 100, s -> { lights(s); floor(s, 0); }));
        shots.add(new Shot("03_before_near_a", s -> near(s, 0)));
        shots.add(new Shot("03_before_near_b", s -> near(s, 0.04)));
        shots.add(new Shot("04_before_far_a", s -> balcony(s, 0.1)));
        shots.add(new Shot("04_before_far_b", s -> balcony(s, 0.2)));
        shots.add(new Shot("05_before_side", s -> look(s, -4, 8.6, 24, 1, 8, 0)));
        shots.add(Shot.late("06_before_gigi", 60, CoreBodyStage::gigi));
        speed(shots, "07_before");
        shots.add(new Shot("08_change", 40, 13, 4, CameraType.FIRST_PERSON, false, s -> balcony(s, 0), (s, frame) -> { if (frame == 0) change(s); }));
        shots.add(Shot.late("09_after_balcony", 160, s -> { CoreHallStage.place(s, "core_hall_after"); balcony(s, 0); }));
        shots.add(Shot.late("10_after_floor", 100, s -> { lights(s); floor(s, 0); }));
        shots.add(new Shot("11_after_near_a", s -> under(s, 0)));
        shots.add(new Shot("11_after_near_b", s -> under(s, 0.04)));
        shots.add(new Shot("12_after_far_a", s -> balcony(s, 0.1)));
        shots.add(new Shot("12_after_far_b", s -> balcony(s, 0.2)));
        shots.add(new Shot("13_after_side", s -> look(s, -4, 8.6, 24, 1, 10.5, 0)));
        shots.add(Shot.late("14_after_gigi", 60, CoreBodyStage::gigi));
        speed(shots, "15_after");
        return shots.toArray(Shot[]::new);
    }

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now == 5) {
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            NeoForge.EVENT_BUS.addListener(CoreBodyStage::onFrame);
        }
        SHOTS.tick(mc, server, now);
    }

    // --- where one stands, in the hall's own measures: x towards the way in, y from 2 at the floor of the battle, z towards Gigi's room, all from the hall's middle

    private static void look(IntegratedServer server, double x, double y, double z, double toX, double toY, double toZ) {
        CoreHallStage.look(server, new Vec3(61 - z, 112 + y, -540 + x), new Vec3(61 - toZ, 112 + toY, -540 + toX));
    }

    private static void balcony(IntegratedServer server, double aside) { look(server, 23, 14.5, 0.5 + aside, -5, 6, 0.5); }

    private static void floor(IntegratedServer server, double aside) { look(server, 20.5, 3.62, -1.4 + aside, 1, 9.2, -0.6); }

    private static void near(IntegratedServer server, double aside) { look(server, 12.6, 3.62, 3.6 + aside, 6.4, 5.2, -0.6); }

    private static void under(IntegratedServer server, double aside) { look(server, 8.5, 3.62, 5 + aside, 1, 11.5, 0.3); }

    /** Through the panes of her window. */
    private static void gigi(IntegratedServer server) { look(server, 0.5, 9.4, 42.4, 1, 9.5, 0); }

    // --- the core

    private static ServerLevel level(IntegratedServer server) { return player(server).level(); }

    private static BlockPos heart() { return CoreHallStage.LOW.offset(CoreHallStage.BY).offset(61, 13, 56); }

    private static void purified(IntegratedServer server, boolean is) { ProgressionSavedData.get(server.overworld()).setLabyrinthStabilized(is); }

    private static void change(IntegratedServer server) {
        purified(server, true);
        if (level(server).getBlockEntity(heart()) instanceof PrismaCoreBlockEntity heart) {
            long begun = System.nanoTime();
            heart.tend(level(server));
            long changed = System.nanoTime();
            for (int i = 0; i < 20; i++) heart.tend(level(server));
            McSlimeMod.LOGGER.info(String.format(Locale.ROOT, "[CORE BODY] the server took %.2f ms to change it, and takes %.3f ms a second to look after it; it is %s",
                    (changed - begun) / 1e6, (System.nanoTime() - changed) / 20e6, level(server).getBlockState(heart())));
        } else McSlimeMod.LOGGER.error("[CORE BODY] FAIL no heart at {}: {}", heart(), level(server).getBlockState(heart()));
    }

    /** The hidden lights once more, now that somebody is there: a scene built from afar can be left with the wrong light. */
    private static void lights(IntegratedServer server) {
        ServerLevel level = level(server);
        for (BlockPos p : BlockPos.betweenClosed(heart().offset(-10, -13, -20), heart().offset(20, 14, 10))) if (level.getBlockState(p).getLightEmission() > 0) level.getLightEngine().checkBlock(p);
    }

    /** With the heart, and without it: then the unseen skin stays, as the barriers were that stood for it. */
    private static void heart(IntegratedServer server, boolean there, boolean calm) {
        BlockState heart = McSlimeBlocks.PRISMA_CORE.get().defaultBlockState().setValue(PrismaCoreBlock.FACING, Direction.SOUTH).setValue(PrismaCoreBlock.CALM, calm);
        level(server).setBlock(heart(), there ? heart : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    // --- how long a frame takes

    private static volatile String next;
    private static String timed;
    private static long begun, last;
    private static final List<Long> FRAMES = new ArrayList<>();
    private static final Map<String, List<Double>> ALL = new TreeMap<>();

    private static void speed(List<Shot> shots, String when) {
        boolean calm = when.endsWith("after");
        for (int round = 1; round <= ROUNDS; round++) for (String from : List.of("balcony", "near")) for (boolean there : new boolean[]{false, true}) {
            String what = when + "_" + from + (there ? "_with" : "_without");
            shots.add(new Shot("speed_" + what + "_" + round, 130, 1, 0, CameraType.FIRST_PERSON, false, s -> {
                heart(s, there, calm);
                if (from.equals("balcony")) balcony(s, 0);
                else if (calm) under(s, 0);
                else near(s, 0);
                next = what;
            }, (s, i) -> {}));
        }
    }

    private static void onFrame(RenderFrameEvent.Pre event) {
        long now = System.nanoTime();
        if (next != null) {
            timed = next;
            next = null;
            begun = now;
            FRAMES.clear();
        }
        if (timed != null) {
            double seconds = (now - begun) / 1e9;
            if (seconds > FROM) FRAMES.add(now - last);
            if (seconds > TO) {
                long[] f = FRAMES.stream().mapToLong(Long::longValue).sorted().toArray();
                double mean = FRAMES.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6, middle = f[f.length / 2] / 1e6;
                List<Double> all = ALL.computeIfAbsent(timed, k -> new ArrayList<>());
                all.add(middle);
                McSlimeMod.LOGGER.info(String.format(Locale.ROOT, "[CORE BODY] speed %s frames=%d mean=%.3f p50=%.3f p95=%.3f p99=%.3f ms; the rounds' middle so far %.3f", timed, f.length, mean, middle,
                        f[(int) (f.length * 0.95)] / 1e6, f[(int) (f.length * 0.99)] / 1e6, all.stream().sorted().toList().get(all.size() / 2)));
                timed = null;
            }
        }
        last = now;
    }
}
