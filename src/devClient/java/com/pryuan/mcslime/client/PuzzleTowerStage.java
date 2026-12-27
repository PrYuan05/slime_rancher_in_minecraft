package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=puzzle_tower: the sky's beam puzzle tower with the four pillars before the Terrarium. The top floor before, then the light is
 * led to the orb and the column comes down, seen from there. The door has opened while one goes to the hall, so it is shut once more for the second
 * film, and opens for the light again. Then from outside, both ways. Pictures and films puzzle_tower_*.png, log lines [PTOWER].
 */
final class PuzzleTowerStage {
    private PuzzleTowerStage() {}

    /** From the buildings' own coordinates to where they stand here. */
    private static final BlockPos BY = new BlockPos(160, 40, 140), PILLAR = new BlockPos(131, 116, -78);
    private static final Vec3 HALL = new Vec3(109.5, 119, -11.5), IN_THE_HALL = new Vec3(117, 117.3, -27), TOP = new Vec3(117.5, 130.4, -16.5), ON_TOP = new Vec3(112.3, 127, -5);

    private static final ShotList SHOTS = new ShotList("puzzle_tower_",
            new Shot("01_top_before", 320, 1, 0, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, TOP, ON_TOP); }, (s, i) -> {}),
            new Shot("film_1_column", 60, 26, 3, CameraType.FIRST_PERSON, false, s -> see(s, TOP, ON_TOP), (s, i) -> { if (i == 1) solve(s); }),
            Shot.late("02_top_after", 60, s -> see(s, TOP, ON_TOP)),
            Shot.late("03_column_in_the_hall", 60, s -> see(s, new Vec3(107.5, 119.5, -17.5), new Vec3(113.5, 117.3, -8.5))),
            new Shot("film_2_door", 120, 30, 3, CameraType.FIRST_PERSON, false, s -> { shut(s); see(s, HALL, IN_THE_HALL); }, (s, i) -> { if (i == 1) again(s); }),
            Shot.late("04_light_goes_out", 60, s -> { say(s); see(s, HALL, IN_THE_HALL); }),
            Shot.late("06_door_from_outside", 60, s -> see(s, new Vec3(127, 121.5, -46), new Vec3(118, 116.5, -28))),
            Shot.late("07_to_the_pillar", 60, s -> { say(s); see(s, new Vec3(110, 124, -31), new Vec3(131, 113, -78)); }));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static void see(IntegratedServer server, Vec3 eye, Vec3 at) {
        look(server, eye.add(Vec3.atLowerCornerOf(BY)), at.add(Vec3.atLowerCornerOf(BY)));
    }

    private static void say(IntegratedServer server) {
        McSlimeMod.LOGGER.info("[PTOWER] beams {}", RadiantBeamNetwork.activeIn(server.overworld()));
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        RisingRoute tower = RisingRoute.SKY_PUZZLE_TOWER.moved(BY), pillars = RisingRoute.TERRARIUM_PILLARS.moved(BY);
        place(server, "sky_puzzle_tower", new BlockPos(89, 67, -43));
        place(server, "terr_pillars", RisingRoute.TERRARIUM_PILLARS.lifts().getFirst().low());
        McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get().cells(tower.doors().getFirst().at(), Direction.NORTH).forEach((p, s) -> level.setBlock(p, s, Block.UPDATE_CLIENTS));
        put(level, new BlockPos(113, 127, -9), McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, Direction.NORTH));
        put(level, new BlockPos(110, 127, 3), McSlimeBlocks.LIGHT_ORB.get().defaultBlockState());
        ((LightOrbBlockEntity) level.getBlockEntity(new BlockPos(110, 127, 3).offset(BY))).setGateId(RisingRoute.PUZZLE_TOWER);
        put(level, new BlockPos(113, 127, -19), projector(Direction.EAST, false));
        put(level, new BlockPos(121, 127, -19), projector(Direction.SOUTH, false));
        RisingRoutes.TEST.clear();
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, tower));
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, pillars));
        say(server);
    }

    /** The third projector of the puzzle, and the one that waits on the first pillar when that has come up. */
    private static void solve(IntegratedServer server) {
        put(server.overworld(), new BlockPos(121, 127, -8), projector(Direction.SOUTH, true));
        put(server.overworld(), PILLAR, projector(Direction.NORTH, true));
    }

    /** The door and the light source as they are when the column has just arrived, and no route to go on with it. */
    private static void shut(IntegratedServer server) {
        ServerLevel level = server.overworld();
        RisingRoute tower = RisingRoute.SKY_PUZZLE_TOWER.moved(BY);
        RisingRoutes.TEST.removeIf(t -> !t.route().aims().isEmpty());
        McSlimeBlocks.LABYRINTH_BRONZE_DOOR.get().cells(tower.doors().getFirst().at(), Direction.NORTH).forEach((p, s) -> level.setBlock(p, s, Block.UPDATE_CLIENTS));
        if (level.getBlockEntity(tower.aims().getFirst().source()) instanceof LightSourceBlock.LightSourceBlockEntity source) source.setAim(null);
    }

    private static void again(IntegratedServer server) {
        RisingRoutes.TEST.add(new RisingRoutes.Trial(server.overworld(), RisingRoute.SKY_PUZZLE_TOWER.moved(BY)));
    }

    private static BlockState projector(Direction facing, boolean diagonal) {
        return McSlimeBlocks.RADIANT_PROJECTOR.get().defaultBlockState().setValue(RadiantProjectorBlock.FACING, facing).setValue(RadiantProjectorBlock.DIAGONAL, diagonal);
    }

    private static void put(ServerLevel level, BlockPos at, BlockState state) {
        level.setBlock(at.offset(BY), state, Block.UPDATE_ALL);
    }

    private static void place(IntegratedServer server, String name, BlockPos low) {
        ServerLevel level = server.overworld();
        BlockPos at = low.offset(BY);
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + name)).ifPresentOrElse(
                t -> t.placeInWorld(level, at, at, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE),
                () -> McSlimeMod.LOGGER.warn("[PTOWER] no sr2_bld/{} here", name));
    }
}
