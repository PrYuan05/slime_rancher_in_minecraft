package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthFloorButtonBlock;
import com.pryuan.mcslime.block.LightSourceBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=sinking_dream: the pillar with the light source at the Dreamland's gate, and the central tower's bent bridge with its geyser,
 * up, on their way down, and down. Needs sr2_bld/dream_gate, dream_pathway and dream_central_tower. Pictures and films sinking_dream_*.png.
 */
final class SinkingDreamStage {
    private SinkingDreamStage() {}

    /** From the buildings' own coordinates to where they stand here. */
    private static final BlockPos BY = new BlockPos(160, 30, 140), LIGHT = new BlockPos(-91, 147, -61);
    private static final Vec3 PILLAR = new Vec3(-90.5, 143, -60.5), BY_THE_PILLAR = new Vec3(-96.7, 145, -37.3);
    private static final Vec3 BRIDGE = new Vec3(-115.5, 165, -143), BY_THE_BRIDGE = new Vec3(-97.5, 168, -126);
    private static String pillar, bridge;

    private static final ShotList SHOTS = new ShotList("sinking_dream_",
            new Shot("01_pillar_before", 320, 1, 0, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, BY_THE_PILLAR, PILLAR); }, (s, i) -> {}),
            new Shot("film_1_pillar", 60, 32, 2, CameraType.FIRST_PERSON, false, s -> see(s, BY_THE_PILLAR, PILLAR), (s, i) -> { if (i == 3) LinkNodeManager.unlock(s.overworld(), pillar); }),
            Shot.late("02_pillar_after", 60, s -> see(s, BY_THE_PILLAR, PILLAR)),
            Shot.late("03_bridge_before", 200, s -> { cows(s); see(s, BY_THE_BRIDGE, BRIDGE); }),
            new Shot("film_2_bridge", 60, 32, 2, CameraType.FIRST_PERSON, false, s -> see(s, BY_THE_BRIDGE, BRIDGE), (s, i) -> { if (i == 3) press(s); }),
            Shot.late("04_bridge_after", 80, s -> see(s, BY_THE_BRIDGE, BRIDGE)));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static void see(IntegratedServer server, Vec3 eye, Vec3 at) {
        look(server, eye.add(Vec3.atLowerCornerOf(BY)), at.add(Vec3.atLowerCornerOf(BY)));
    }

    private static void press(IntegratedServer server) {
        McSlimeMod.LOGGER.info("[SDREAM] pressed: {}", LabyrinthFloorButtonBlock.press(server.overworld(), RisingRoute.DREAM_CENTRAL_TOWER.moved(BY).switches().getFirst().at()));
    }

    /** One on the disc and one on the bridge. */
    private static void cows(IntegratedServer server) {
        for (Vec3 at : List.of(new Vec3(-111, 169, -148.5), new Vec3(-113.5, 169, -141.5))) {
            var cow = EntityTypes.COW.create(server.overworld(), EntitySpawnReason.EVENT);
            cow.goalSelector.removeAllGoals(g -> true);
            cow.setPos(at.add(Vec3.atLowerCornerOf(BY)));
            server.overworld().addFreshEntity(cow);
        }
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        place(server, "dream_pathway", new BlockPos(-156, 43, -97));
        place(server, "dream_gate", new BlockPos(-104, 83, -97));
        place(server, "dream_central_tower", new BlockPos(-183, 137, -206));
        level.setBlock(LIGHT.offset(BY), McSlimeBlocks.LIGHT_SOURCE.get().defaultBlockState().setValue(LightSourceBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        RisingRoutes.TEST.clear();
        pillar = trial(level, RisingRoute.DREAM_GATE);
        bridge = trial(level, RisingRoute.DREAM_CENTRAL_TOWER);
        RisingRoute.DREAM_CENTRAL_TOWER.moved(BY).switches().forEach(b -> McSlimeBlocks.LABYRINTH_FLOOR_BUTTON.get().cells(b.at(), Direction.NORTH, false).forEach((p, s) -> level.setBlock(p, s, 3)));
        McSlimeMod.LOGGER.info("[SDREAM] {} {}", pillar, bridge);
    }

    /** The route as it is, with a flag that was never unlocked. */
    private static String trial(ServerLevel level, RisingRoute real) {
        RisingRoute there = real.moved(BY);
        RisingRoute.Sink s = there.sinks().getFirst();
        String flag = s.flag() + "_stage_" + level.getGameTime();
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, new RisingRoute(there.switches().stream().map(b -> new RisingRoute.Switch(b.at(), flag)).toList(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(new RisingRoute.Sink(s.structure(), s.low(), s.drop(), s.geyser(), flag)), List.of(), List.of())));
        return flag;
    }

    private static void place(IntegratedServer server, String name, BlockPos low) {
        ServerLevel level = server.overworld();
        BlockPos at = low.offset(BY);
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + name)).ifPresentOrElse(
                t -> t.placeInWorld(level, at, at, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE),
                () -> McSlimeMod.LOGGER.warn("[SDREAM] no sr2_bld/{} here", name));
    }
}
