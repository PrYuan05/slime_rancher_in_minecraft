package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=tower_gates: the Waterworks' tower with its four water gates shut, and each let down by its button, seen as in the user's
 * recording of 2026-12-20 (300 to 334 s). Needs sr2_bld/ww_tower and the lining parts it is built of. Pictures and films tower_gates_*.png.
 */
final class TowerGatesStage {
    private TowerGatesStage() {}

    /** From the building's own coordinates to where it stands here. */
    private static final BlockPos BY = new BlockPos(120, 60, -200), LOW = new BlockPos(-79, 40, 245);
    private static final BlockPos DISH = new BlockPos(-18, 86, 284), LOWER = new BlockPos(-44, 81, 284), UPPER = new BlockPos(-44, 105, 284);
    private static final Vec3 FROM_THE_DISH = new Vec3(-24, 87.6, 281.5), IN_THE_UPPER = new Vec3(-47.5, 107.2, 280.5), IN_THE_LOWER = new Vec3(-41.2, 83.2, 286.5);
    private static final Vec3 EAST_LOW = new Vec3(-38, 84, 284), EAST_HIGH = new Vec3(-38, 109, 284.5), WEST_LOW = new Vec3(-51, 84, 282);
    private static final Vec3 BEFORE_THE_DOOR = new Vec3(-17, 116.5, 276), DOOR = new Vec3(4, 112.5, 284);

    private static final ShotList SHOTS = new ShotList("tower_gates_",
            new Shot("01_from_the_dish", 300, 1, 0, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, FROM_THE_DISH, EAST_LOW); }, (s, i) -> {}),
            Shot.late("02_in_the_upper_floor", 100, s -> see(s, IN_THE_UPPER, EAST_HIGH)),
            Shot.late("03_in_the_lower_floor", 100, s -> see(s, IN_THE_LOWER, WEST_LOW)),
            film("film_1_dish", FROM_THE_DISH, EAST_LOW, DISH), film("film_2_upper", IN_THE_UPPER, EAST_HIGH, UPPER), film("film_3_lower", IN_THE_LOWER, WEST_LOW, LOWER),
            Shot.late("04_platform_before", 60, s -> { build(s); see(s, BEFORE_THE_DOOR, DOOR); }), film("film_4_platform", BEFORE_THE_DOOR, DOOR, DISH), film("film_5_door", BEFORE_THE_DOOR, DOOR, UPPER),
            Shot.late("05_platform_and_door_after", 60, s -> see(s, BEFORE_THE_DOOR, DOOR)));

    private static Shot film(String name, Vec3 eye, Vec3 at, BlockPos button) {
        return new Shot(name, 60, 28, 2, CameraType.FIRST_PERSON, false, s -> see(s, eye, at), (s, i) -> {
            if (i == 3) McSlimeMod.LOGGER.info("[TGATES] {} pressed: {}", name, LabyrinthFloorButtonBlock.press(s.overworld(), button.offset(BY)));
        });
    }

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static void see(IntegratedServer server, Vec3 eye, Vec3 at) {
        look(server, eye.add(Vec3.atLowerCornerOf(BY)), at.add(Vec3.atLowerCornerOf(BY)));
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        BlockPos low = LOW.offset(BY);
        // the platform of the time before: the building has nothing in these places, so placing it again leaves them
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-6, 107, 277).offset(BY), new BlockPos(4, 111, 289).offset(BY))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/ww_tower")).ifPresentOrElse(
                t -> t.placeInWorld(level, low, low, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE),
                () -> McSlimeMod.LOGGER.warn("[TGATES] no sr2_bld/ww_tower here"));
        for (BlockPos b : List.of(DISH, LOWER, UPPER)) McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(b.offset(BY), Direction.NORTH, false).forEach((p, s) -> level.setBlock(p, s, 3));
        String now = "_stage_" + level.getGameTime();                                    // flags that were never unlocked
        RisingRoute way = RisingRoute.WATERWORKS_TOWER.moved(BY);
        RisingRoutes.TEST.clear();
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, new RisingRoute(way.switches().stream().map(s -> new RisingRoute.Switch(s.at(), s.flag() + now)).toList(), List.of(), List.of(),
                way.doors().stream().map(d -> new RisingRoute.Door(d.at(), d.flag() + now)).toList(), List.of(), List.of(), List.of(),
                way.gates().stream().map(g -> new RisingRoute.Gate(g.at(), g.facing(), g.tall(), g.flag() + now)).toList(),
                way.slides().stream().map(s -> new RisingRoute.Slide(s.structure(), s.low(), s.towards(), s.steps(), s.flag() + now)).toList())));
    }
}
