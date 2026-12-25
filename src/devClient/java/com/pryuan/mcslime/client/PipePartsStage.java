package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.block.LabyrinthPipeKitBlock;
import com.pryuan.mcslime.block.LabyrinthPipeLargeBlock;
import com.pryuan.mcslime.block.LabyrinthPipeMedBlock;
import com.pryuan.mcslime.block.LabyrinthPipeThinBlock;
import com.pryuan.mcslime.block.LabyrinthPipeThinElbowBlock;
import com.pryuan.mcslime.block.LabyrinthPipeThinElbowBlock.Ends;
import com.pryuan.mcslime.block.LabyrinthPipeWaterBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=pipe_parts: the round pipes' T joint, window and torn end, the 5-wide bend and T and the 1-wide bend, each in a run of
 * pipe, from the same places as in sheet 95; then under water, at night and as items. Pictures pipe_parts_*.png, film pipe_parts_film_1_water_000.png …
 */
final class PipePartsStage {
    private PipePartsStage() {}

    /** The middles of the runs; each lies along x, or stands. */
    private static final BlockPos TEE = new BlockPos(0, 103, 0), TEE_UP = new BlockPos(24, 103, 0), WINDOW = new BlockPos(48, 103, 0), WINDOW_UP = new BlockPos(72, 103, 0),
            BURST = new BlockPos(0, 103, 40), BURST_DOWN = new BlockPos(24, 105, 40), THIN = new BlockPos(48, 101, 40), LARGE = new BlockPos(80, 104, 40), LARGE_TEE = new BlockPos(112, 104, 40),
            POOL = new BlockPos(8, 101, 80);

    private static final ShotList SHOTS = new ShotList("pipe_parts_",
            Shot.late("01_tee", 200, s -> { build(s); see(s, TEE, 4.5, 5.5, 11, .5, 0, 1); }),
            new Shot("02_tee_into_the_branch", s -> see(s, TEE, 1.6, 1.4, 7.5, .5, .3, 1)),
            new Shot("03_tee_up", s -> see(s, TEE_UP, 3.5, 5, 9, .5, 1.2, .5)),
            new Shot("04_window", s -> see(s, WINDOW, 3.6, 3, 9.6, 1, .2, .5)),
            new Shot("05_window_near", s -> see(s, WINDOW, 3.4, 1.7, 4.2, 1.4, .5, 1.2)),
            new Shot("06_window_up", s -> see(s, WINDOW_UP, 3, 5.5, 7, .5, .8, .5)),
            new Shot("07_burst", s -> see(s, BURST, 3.4, 2.6, 6.5, -.6, .2, .5)),
            new Shot("08_burst_mouth", s -> see(s, BURST, 6.6, 1.8, 2.8, -.6, .3, .5)),
            new Shot("09_burst_down", s -> see(s, BURST_DOWN, 3.4, -2.2, 6, .5, 0, .5)),
            new Shot("10_thin", s -> see(s, THIN, 4.5, 4.5, 7.5, .3, 1.7, .8)),
            new Shot("11_thin_near", s -> see(s, THIN, 2.2, 1.6, 2.6, .5, .6, .5)),
            new Shot("12_large", s -> see(s, LARGE, 12, 10, 17, -.5, 0, 2)),
            new Shot("13_large_tee", s -> see(s, LARGE_TEE, 8, 9, 18, .5, 0, 1)),
            new Shot("14_large_tee_into_the_branch", s -> see(s, LARGE_TEE, 1.4, 1.2, 9, .5, .3, 1)),
            Shot.late("15_in_water_from_above", 60, s -> see(s, POOL, 2, 6.5, 8.5, 1, 0, .5)),
            new Shot("16_in_water", s -> see(s, POOL, 4.4, 1.2, 4.6, 1, 0, .6)),
            Shot.late("17_window_at_night", 60, s -> { run(s, "time set 18000"); see(s, WINDOW, 3.6, 3, 9.6, 1, .2, .5); }),
            new Shot("film_1_water", 60, 72, 1, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); see(s, WINDOW, 3.4, 1.7, 4.2, 1.4, .5, 1.2); }, (s, i) -> {}),
            new Shot("film_2_drips", 60, 60, 1, CameraType.FIRST_PERSON, false, s -> see(s, BURST, 4.4, 0.6, 4.4, .6, -1.2, .5), (s, i) -> {}),
            new Shot("18_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> { give(s); see(s, TEE, 4.5, 5.5, 11, .5, 0, 1); }, (s, i) -> {}),
            new Shot("19_inventory", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    /** The eye so far from a run's middle cell (its low corner), looking at another such place. */
    private static void see(IntegratedServer s, BlockPos run, double x, double y, double z, double atX, double atY, double atZ) {
        Vec3 o = Vec3.atLowerCornerOf(run);
        look(s, o.add(x, y, z), o.add(atX, atY, atZ));
    }

    private static void give(IntegratedServer s) {
        int slot = 0;
        for (Block b : List.of(McSlimeBlocks.LABYRINTH_PIPE_MED_TEE.get(), McSlimeBlocks.LABYRINTH_PIPE_MED_WINDOW.get(), McSlimeBlocks.LABYRINTH_PIPE_MED_BURST.get(),
                McSlimeBlocks.LABYRINTH_PIPE_THIN_ELBOW.get(), McSlimeBlocks.LABYRINTH_PIPE_LARGE_ELBOW.get(), McSlimeBlocks.LABYRINTH_PIPE_LARGE_TEE.get())) {
            player(s).getInventory().setItem(slot++, new ItemStack(b));
        }
    }

    private static void build(IntegratedServer s) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(s, c);
        player(s).setGameMode(GameType.CREATIVE);
        player(s).getInventory().clearContent();
        ServerLevel level = s.overworld();
        for (BlockPos p : List.of(TEE, TEE_UP, WINDOW, WINDOW_UP, BURST, BURST_DOWN, THIN, LARGE, LARGE_TEE, POOL)) {
            for (BlockPos q : BlockPos.betweenClosed(p.getX() - 11, 99, p.getZ() - 11, p.getX() + 12, 99, p.getZ() + 12)) level.setBlock(q, McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState(), 2);
        }
        LabyrinthPipeKitBlock tee = McSlimeBlocks.LABYRINTH_PIPE_MED_TEE.get(), window = McSlimeBlocks.LABYRINTH_PIPE_MED_WINDOW.get(), burst = McSlimeBlocks.LABYRINTH_PIPE_MED_BURST.get();
        med(level, TEE, Direction.Axis.X, -7, -2, 0);
        tee.place(level, TEE.west(2), Direction.SOUTH, Direction.EAST);
        med(level, TEE, Direction.Axis.X, 3, 8, 5);
        med(level, TEE_UP, Direction.Axis.X, -7, -2, 0);
        tee.place(level, TEE_UP.west(2), Direction.UP, Direction.EAST);
        med(level, TEE_UP, Direction.Axis.X, 3, 8, 0);
        med(level, TEE_UP, Direction.Axis.Y, 3, 5, 0);
        for (BlockPos p : List.of(WINDOW, WINDOW_UP)) {
            med(level, p, Direction.Axis.X, -7, -2, 0);
            window.place(level, p.west(2), p == WINDOW ? Direction.SOUTH : Direction.UP, Direction.EAST);
            med(level, p, Direction.Axis.X, 4, 9, 6);
        }
        med(level, BURST, Direction.Axis.X, -7, -2, -5);
        burst.place(level, BURST.west(2), Direction.UP, Direction.EAST);
        med(level, BURST_DOWN, Direction.Axis.Y, 1, 6, 4);
        burst.place(level, BURST_DOWN, Direction.SOUTH, Direction.DOWN);

        for (int x = -4; x < 0; x++) thin(level, THIN.east(x), Direction.Axis.X, false);
        bend(level, THIN, Ends.UP_WEST, false);
        thin(level, THIN.above(), Direction.Axis.Y, false);
        thin(level, THIN.above(2), Direction.Axis.Y, true);
        bend(level, THIN.above(3), Ends.DOWN_EAST, true);
        thin(level, THIN.offset(1, 3, 0), Direction.Axis.X, false);
        bend(level, THIN.offset(2, 3, 0), Ends.SOUTH_WEST, false);
        thin(level, THIN.offset(2, 3, 1), Direction.Axis.Z, false);
        bend(level, THIN.offset(2, 3, 2), Ends.DOWN_NORTH, true);
        for (int y = 2; y >= -1; y--) thin(level, THIN.offset(2, y, 2), Direction.Axis.Y, false);

        large(level, LARGE, Direction.Axis.X, -9, -3, -6);
        McSlimeBlocks.LABYRINTH_PIPE_LARGE_ELBOW.get().place(level, LARGE.west(3), Direction.SOUTH, Direction.EAST);
        large(level, LARGE, Direction.Axis.Z, 4, 8, 0);
        large(level, LARGE_TEE, Direction.Axis.X, -9, -3, -6);
        McSlimeBlocks.LABYRINTH_PIPE_LARGE_TEE.get().place(level, LARGE_TEE.west(3), Direction.SOUTH, Direction.EAST);
        large(level, LARGE_TEE, Direction.Axis.X, 4, 9, 0);

        // a window and a torn end in a pool two deep, so that the upper row of cells is out of it
        for (BlockPos q : BlockPos.betweenClosed(POOL.offset(-9, -1, -5), POOL.offset(9, 0, 6))) {
            boolean rim = Math.abs(q.getX() - POOL.getX()) == 9 || q.getZ() - POOL.getZ() == -5 || q.getZ() - POOL.getZ() == 6;
            level.setBlock(q, rim ? McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState() : Blocks.WATER.defaultBlockState(), 2);
        }
        med(level, POOL, Direction.Axis.X, -8, -2, 0);
        window.place(level, POOL.west(2), Direction.SOUTH, Direction.EAST);
        burst.place(level, POOL.east(4), Direction.UP, Direction.EAST);
        for (BlockPos q : BlockPos.betweenClosed(POOL.offset(-8, -1, -1), POOL.offset(8, 1, 1))) {
            BlockState is = level.getBlockState(q);
            if (is.getBlock() instanceof LabyrinthPipeWaterBlock) level.setBlock(q, is.setValue(LabyrinthPipeWaterBlock.WATERLOGGED, q.getY() <= POOL.getY()), 2);
            else if (q.getX() < POOL.getX() + 7) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);        // dry within
        }
    }

    /** Straight 3-wide pipe from {@code from} up to {@code to} along {@code axis} of the run's middle, with a ring at {@code ring} if that is not 0. */
    private static void med(ServerLevel level, BlockPos run, Direction.Axis axis, int from, int to, int ring) {
        BlockPos low = run.offset(axis == Direction.Axis.X ? 0 : -1, axis == Direction.Axis.Y ? 0 : -1, axis == Direction.Axis.Z ? 0 : -1);
        for (int i = from; i < to; i++) LabyrinthPipeMedBlock.placeSlice(level, low.relative(axis, i), axis, ring != 0 && i == ring);
    }

    private static void large(ServerLevel level, BlockPos run, Direction.Axis axis, int from, int to, int ring) {
        BlockPos low = run.offset(axis == Direction.Axis.X ? 0 : -2, axis == Direction.Axis.Y ? 0 : -2, axis == Direction.Axis.Z ? 0 : -2);
        for (int i = from; i < to; i++) LabyrinthPipeLargeBlock.placeSlice(level, low.relative(axis, i), axis, ring != 0 && i == ring);
    }

    private static void thin(ServerLevel level, BlockPos at, Direction.Axis axis, boolean ring) {
        level.setBlock(at, McSlimeBlocks.LABYRINTH_PIPE_THIN.get().defaultBlockState().setValue(LabyrinthPipeThinBlock.AXIS, axis).setValue(LabyrinthPipeThinBlock.RING, ring), 2);
    }

    private static void bend(ServerLevel level, BlockPos at, Ends ends, boolean ring) {
        level.setBlock(at, McSlimeBlocks.LABYRINTH_PIPE_THIN_ELBOW.get().defaultBlockState().setValue(LabyrinthPipeThinElbowBlock.ENDS, ends).setValue(LabyrinthPipeThinElbowBlock.RING, ring), 2);
    }
}
