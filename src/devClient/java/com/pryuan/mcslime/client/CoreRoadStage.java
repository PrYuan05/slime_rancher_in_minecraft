package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=core_road: the long road to the core before the rainbow ball is pressed, when only ruins stand out of the sea of clouds, while
 * the clouds go down, and after that, from the places that the user's recording of SR2 shows it from. Pictures core_road_*.png.
 */
final class CoreRoadStage {
    private CoreRoadStage() {}

    private static final BlockPos BY = CoreHallStage.BY;
    /** The buildings' low corners in their own coordinates (origin_mod_y100). The two bridges come by themselves. */
    private static final Map<String, BlockPos> BUILT = Map.of("core_road", new BlockPos(-60, 20, -447), "core_road_scenery", new BlockPos(-60, 20, -560), "switchroom", new BlockPos(30, 66, -118));
    private static final Vec3 PLATFORM = new Vec3(62, 119.9, -116.4), AHEAD = new Vec3(61, 112, -400), DOWN = new Vec3(62, 78, -190);

    private static final ShotList SHOTS = new ShotList("core_road_",
            Shot.late("01_before_ahead", 500, s -> { build(s); look(s, PLATFORM, AHEAD); }),
            new Shot("02_before_down", s -> look(s, PLATFORM, DOWN)),
            new Shot("03_before_side", s -> look(s, new Vec3(150, 128, -150), new Vec3(60, 76, -215))),
            new Shot("04_before_night", s -> { run(s, "time set 18000"); look(s, PLATFORM, DOWN); }),
            new Shot("05_ball", 40, 1, 0, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); look(s, PLATFORM, DOWN); }, (s, i) -> {}),
            new Shot("06_sinks", 2, 8, 30, CameraType.FIRST_PERSON, false, s -> LinkNodeManager.unlock(labyrinth(s), RisingRoute.CORE_ROAD), (s, i) -> {}),
            new Shot("07_after_down", s -> look(s, PLATFORM, DOWN)),
            new Shot("08_after_ahead", s -> look(s, PLATFORM, AHEAD)),
            new Shot("09_after_side", s -> look(s, new Vec3(150, 128, -150), new Vec3(60, 76, -215))),
            Shot.late("10_on_the_bridge", 80, s -> look(s, new Vec3(72, 82, -188), new Vec3(68, 78, -240))),
            Shot.late("11_looking_back", 80, s -> look(s, new Vec3(66, 92, -262), new Vec3(66, 84, -170))),
            Shot.late("12_last_hill", 80, s -> look(s, new Vec3(62, 100, -312), new Vec3(60, 112, -420))),
            new Shot("13_after_night", s -> { run(s, "time set 18000"); look(s, PLATFORM, DOWN); }));

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now == 1) mc.options.renderDistance().set(20);
        SHOTS.tick(mc, server, now);
    }

    private static ServerLevel labyrinth(IntegratedServer server) { return server.getLevel(ResourceKey.create(Registries.DIMENSION, McSlimeMod.id("grey_labyrinth"))); }

    private static void look(IntegratedServer server, Vec3 from, Vec3 to) { CoreHallStage.look(server, from, to); }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = labyrinth(server);
        if (LinkNodeManager.isUnlocked(level, RisingRoute.CORE_ROAD)) McSlimeMod.LOGGER.warn("[SHOTS] the ball has been pressed in this world: there is no before");
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, RisingRoute.FROM_SWITCH_ROOM_TO_CORE.moved(BY)));
        for (var b : BUILT.entrySet()) {
            BlockPos at = b.getValue().offset(BY);
            server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + b.getKey())).orElseThrow()
                    .placeInWorld(level, at, at, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        LinkNodeManager.unlock(level, RisingRoute.SWITCH_ROOM);   // the ball is there
        var biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, McSlimeMod.id("labyrinth_prismacore")));
        List<ChunkAccess> chunks = new ArrayList<>();
        for (int cx = BY.getX() - 80 >> 4; cx <= BY.getX() + 200 >> 4; cx++) {
            for (int cz = BY.getZ() - 560 >> 4; cz <= BY.getZ() + 16 >> 4; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz);
                chunk.fillBiomesFromNoise((x, y, z) -> biome);
                chunk.markUnsaved();
                chunks.add(chunk);
            }
        }
        level.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
    }
}
