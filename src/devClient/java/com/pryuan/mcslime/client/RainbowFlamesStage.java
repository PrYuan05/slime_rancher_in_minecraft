package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.client.render.RainbowFlames;
import com.pryuan.mcslime.mechanic.disruption.FlameWall;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=rainbow_flames: the walls of rainbow flames in tower C, at the five places SR2 has them there, and on a plain floor the other
 * sizes and one that runs round a point. Pictures rainbow_flames_*.png, films rainbow_flames_film_*_000.png …
 */
final class RainbowFlamesStage {
    private RainbowFlamesStage() {}

    private static final BlockPos TOWER = new BlockPos(-51, 59, -16);
    private static final List<FlameWall> IN_TOWER = List.of(
            new FlameWall(-1.32, 101, 4.45, 90, 5.67F, 3.4F, 0, 0), new FlameWall(13.43, 101, 13.87, 90, 4.72F, 3.4F, 0, 40), new FlameWall(7.62, 101, 0.28, 135, 8.69F, 3.4F, 0, 80),
            new FlameWall(-20.93, 101, 30.01, 46.4F, 5.29F, 3.4F, 0, 120), new FlameWall(-27.54, 101, 14.98, 92.4F, 5.29F, 3.4F, 0, 160));
    private static final List<FlameWall> ON_FLOOR = List.of(
            new FlameWall(204, 100, 0, 0, 9, 3.4F, 0, 10), new FlameWall(214, 100, 0, 0, 5.25F, 2.5F, 0, 20), new FlameWall(220, 100, 0, 0, 3.75F, 1.25F, 0, 30),
            new FlameWall(230, 100, 0, 0, 8.3F, 3.4F, 7.5F, 50));

    /** The first wall in the tower: its middle, and the eye 8 blocks before it and where the films are taken. */
    private static final Vec3 FOOT = new Vec3(-1.3, 102.4, 4.2), FAR = new Vec3(-8.6, 102.62, 1.2), FILM = new Vec3(-6.4, 102.62, 0.2);

    private static final ShotList SHOTS = new ShotList("rainbow_flames_",
            Shot.late("01_tower", 200, s -> { build(s); burn(IN_TOWER); look(s, FAR, FOOT); }),
            new Shot("02_near", s -> look(s, new Vec3(-4.6, 102.62, 2.2), FOOT)),
            new Shot("03_askew", s -> look(s, new Vec3(-4.6, 102.62, -0.2), new Vec3(-1.3, 102.4, 5.0))),
            new Shot("04_other_side", s -> look(s, new Vec3(2.4, 102.62, 5.6), FOOT)),
            new Shot("05_a_step_on", s -> look(s, FAR.add(0.1, 0, 0.1), FOOT)),
            new Shot("06_the_widest", s -> look(s, new Vec3(2.6, 102.62, -3.9), new Vec3(7.6, 102.6, 0.3))),
            new Shot("07_from_above", s -> look(s, new Vec3(-7, 106.4, 2), new Vec3(-1.3, 101.2, 4.2))),
            Shot.late("08_gap_in_the_parapet", 60, s -> look(s, new Vec3(-18, 102.62, 25.5), new Vec3(-20.9, 102.4, 30))),
            new Shot("09_terrace", s -> look(s, new Vec3(-23.5, 102.62, 12.5), new Vec3(-27.5, 102.4, 15))),
            Shot.late("10_improved_transparency", 60, s -> { improved(true); look(s, FAR, FOOT); }),
            new Shot("11_improved_near", s -> look(s, new Vec3(-4.6, 102.62, 2.2), FOOT)),
            Shot.late("12_night", 60, s -> { improved(false); run(s, "time set 18000"); look(s, FAR, FOOT); }),
            new Shot("13_night_from_above", s -> look(s, new Vec3(-7, 106.4, 2), new Vec3(-1.3, 101.2, 4.2))),
            new Shot("film_1_burns", 60, 96, 2, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); look(s, FILM, FOOT); }, (s, i) -> {}),
            new Shot("film_2_sinks_and_rises", 25, 72, 2, CameraType.FIRST_PERSON, false, s -> look(s, FILM, FOOT), (s, i) -> {
                if (i == 4) burn(List.of());
                if (i == 42) burn(IN_TOWER);
            }),
            Shot.late("14_sizes", 100, s -> { burn(ON_FLOOR); look(s, new Vec3(211.5, 103, 10.5), new Vec3(211.5, 101.3, 0)); }),
            new Shot("15_round_a_point", s -> look(s, new Vec3(234, 103.5, 9), new Vec3(230, 101.2, 0))),
            new Shot("16_round_from_above", s -> look(s, new Vec3(230, 107, 6.5), new Vec3(230, 100.6, -0.5))));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    /** What burns is the client's own matter. */
    private static void burn(List<FlameWall> walls) {
        Minecraft.getInstance().execute(() -> RainbowFlames.burn(walls));
    }

    private static void improved(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.options.improvedTransparency().set(on));
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/tower_c")).orElseThrow()
                .placeInWorld(level, TOWER, TOWER, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        for (int x = 194; x < 246; x++) for (int z = -14; z < 14; z++) for (int y = 99; y < (z < -12 ? 108 : 100); y++)
            level.setBlock(new BlockPos(x, y, z), (y < 100 ? McSlimeBlocks.LABYRINTH_SKY_PAVING : McSlimeBlocks.LABYRINTH_CREAM_BRICK).get().defaultBlockState(), 2);
    }
}
