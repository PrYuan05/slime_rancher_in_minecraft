package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.CorePlortIntakeBlock;
import com.pryuan.mcslime.block.CoreSprinklerBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=core_looks: what of the last battle is made for it, each by itself high over the overworld, with nothing in front: the Tarr
 * growths, the stand of water, the machine for plorts with its gauge, the shower and the barrier. Pictures core_looks_*.png.
 */
final class CoreLooksStage {
    private CoreLooksStage() {}

    private static final BlockPos TAR = new BlockPos(0, 201, 150), ROW = new BlockPos(0, 201, 180), HALL = new BlockPos(0, 201, 250), SHOWER = HALL.above(12 + CoreSprinklerBlock.CORE);

    private static final ShotList SHOTS = new ShotList("core_looks_",
            still("go", 59, s -> { build(s); look(s, TAR, 1.5, 4.0, 12, 1.5, 0.8, 0); }), still("wait", 60, s -> {}),
            still("01_growths", 60, s -> look(s, TAR, 1.5, 4.0, 12, 1.5, 0.8, 0)),
            still("02_growth", 40, s -> look(s, TAR, 3.5, 2.1, 6.3, 3.5, 1.1, 0.5)),
            still("03_growth_askew", 40, s -> look(s, TAR, 7.4, 2.6, 4.6, 3.6, 1.0, 0.5)),
            still("04_growth_hit", 40, s -> look(s, TAR, 9.5, 2.1, 6.3, 9.5, 1.1, 0.5)),
            film("film_growth", 75, 1, s -> { put(s, TAR.offset(-15, 0, 0), 0, false); look(s, TAR, -13.2, 2.4, 6.2, -14.5, 1.1, 0.5); }, CoreLooksStage::grow),
            still("11_row", 60, s -> look(s, ROW, 0.5, 3.6, 11.5, 0.5, 1.6, 0)),
            still("12_stand", 40, s -> look(s, ROW, -4.4, 2.4, 4.6, -6.5, 1.1, 0.5)),
            still("13_machine", 40, s -> look(s, ROW, 3.4, 2.2, 5.4, 1.4, 1.7, 0.5)),
            still("14_machine_off", 40, s -> look(s, ROW, 9.4, 2.2, 5.4, 7.4, 1.7, 0.5)),
            still("21_barrier", 60, s -> { shower(s, false, true); look(s, HALL, 27, 8, 30, 0.5, 11, 0.5); }),
            still("22_barrier_near", 40, s -> look(s, HALL, 11, 3.2, 17, 2, 9, 2)),
            still("23_barrier_red", 60, s -> { shower(s, true, true); look(s, HALL, 27, 8, 30, 0.5, 11, 0.5); }),
            still("24_barrier_red_near", 40, s -> look(s, HALL, 11, 3.2, 17, 2, 9, 2)),
            still("25_shower_runs", 40, s -> look(s, SHOWER, 7.5, -8.5, 8.5, 0.5, -4.5, 0.5)),
            still("26_shower", 60, s -> { shower(s, false, false); look(s, SHOWER, 5.5, -7.5, 6.5, 0.5, -3.0, 0.5); }),
            film("film_barrier", 80, 2, s -> look(s, HALL, 27, 8, 30, 0.5, 11, 0.5), CoreLooksStage::turn));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static Shot film(String name, int frames, int ticks, Consumer<IntegratedServer> first, ShotList.Film at) {
        return new Shot(name, 40, frames, ticks, CameraType.FIRST_PERSON, false, first, at);
    }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.overworld();
        ShotList.run(s, "time set noon");
        ShotList.run(s, "gamerule spawn_mobs false");   // nor slimes in front of them
        SlimeWeatherManager.applyWeather(level, SlimeWeatherType.CLEAR, 72000);   // no storm over the pictures
        BlockState paving = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id("labyrinth_sky_paving")).defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(TAR.offset(-19, -1, -5), TAR.offset(14, -1, 9))) level.setBlock(p, paving, 2);
        for (BlockPos p : BlockPos.betweenClosed(ROW.offset(-11, -1, -5), ROW.offset(12, -1, 9))) level.setBlock(p, paving, 2);
        for (int x = -22; x <= 22; x++) for (int z = -22; z <= 22; z++) if (x * x + z * z < 22.5 * 22.5) level.setBlock(HALL.offset(x, -1, z), paving, 2);
        for (BlockPos p : BlockPos.betweenClosed(SHOWER.offset(-2, 1, -2), SHOWER.offset(2, 1, 2))) level.setBlock(p, paving, 2);
        put(s, TAR.offset(-5, 0, 0), 0, false);
        put(s, TAR.offset(-1, 0, 0), 1, false);
        put(s, TAR.offset(3, 0, 0), 2, false);
        put(s, TAR.offset(9, 0, 0), 2, true);
        place(level, McSlimeBlocks.CORE_WATER_STAND.get().cells(ROW.offset(-7, 0, 0)));
        machine(level, ROW.offset(0, 0, 0), true, 3);
        machine(level, ROW.offset(6, 0, 0), false, 0);
        shower(s, false, false);
    }

    private static void machine(ServerLevel level, BlockPos at, boolean lit, int fill) {
        place(level, McSlimeBlocks.CORE_PLORT_INTAKE.get().cells(at, Direction.SOUTH, lit, lit ? CorePlortIntakeBlock.Want.of(SlimeSpecies.PINK) : CorePlortIntakeBlock.Want.NONE));
        place(level, McSlimeBlocks.CORE_PLORT_GAUGE.get().cells(CorePlortIntakeBlock.gaugeOf(at, Direction.SOUTH), Direction.SOUTH, fill));
    }

    private static void put(IntegratedServer s, BlockPos at, int size, boolean red) {
        place(s.overworld(), McSlimeBlocks.CORE_TARR_GROWTH.get().cells(at, size, red));
    }

    private static void shower(IntegratedServer s, boolean on, boolean barrier) {
        s.overworld().setBlock(SHOWER, McSlimeBlocks.CORE_SPRINKLER.get().defaultBlockState().setValue(CoreSprinklerBlock.ON, on).setValue(CoreSprinklerBlock.BARRIER, barrier), 2);
    }

    private static void place(ServerLevel level, Map<BlockPos, BlockState> cells) { cells.forEach((p, st) -> level.setBlock(p, st, 2)); }

    /** Small, middling, large; then water hits it twice. */
    private static void grow(IntegratedServer s, int frame) {
        BlockPos at = TAR.offset(-15, 0, 0);
        if (frame == 8) put(s, at, 1, false);
        if (frame == 32) put(s, at, 2, false);
        if (frame == 58 || frame == 66) put(s, at, 2, true);
        if (frame == 62 || frame == 70) put(s, at, 2, false);
    }

    /** The barrier comes out of the core; the shower runs and it turns red; it is gone. */
    private static void turn(IntegratedServer s, int frame) {
        if (frame == 4) shower(s, false, true);
        if (frame == 34) shower(s, true, true);
        if (frame == 66) shower(s, false, false);
    }

    /** The eye and what it looks at, in blocks from a place's corner: along x, up, along z. */
    private static void look(IntegratedServer s, BlockPos of, double x, double y, double z, double atX, double atY, double atZ) {
        if (ShotList.player(s).gameMode() != GameType.SPECTATOR) ShotList.player(s).setGameMode(GameType.SPECTATOR);
        Vec3 corner = Vec3.atLowerCornerOf(of);
        ShotList.look(s, corner.add(x, y, z), corner.add(atX, atY, atZ));
    }
}
