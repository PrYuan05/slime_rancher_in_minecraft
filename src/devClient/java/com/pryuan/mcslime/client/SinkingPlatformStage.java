package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LightOrbBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=sinking_platform: the Dreamland's pathway as it is built, and its platform that comes down when the light orb is lit, with a
 * cow on it and one under it. Pictures sinking_platform_*.png, films sinking_platform_film_*_000.png ... Until the pathway's own file
 * (sr2_bld/dream_pathway) is in this checkout, the platform stands by itself.
 */
final class SinkingPlatformStage {
    private SinkingPlatformStage() {}

    /** From the building's own coordinates (origin_mod_y100) to where it stands here. */
    private static final BlockPos BY = new BlockPos(160, 30, 100), ORB = new BlockPos(-100, 113, -29);
    private static final Vec3 SIDE = new Vec3(-94.5, 122.5, -18.5), MIDDLE = new Vec3(-97, 121, -35), BEHIND = new Vec3(-92.5, 122.5, -50.5);
    private static final Cow[] COWS = new Cow[2];

    private static final ShotList SHOTS = new ShotList("sinking_platform_",
            new Shot("01_before_from_the_side", 260, 1, 0, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, SIDE, MIDDLE); }, (s, i) -> {}),
            Shot.late("02_before_from_behind", 60, s -> see(s, BEHIND, MIDDLE)),
            Shot.late("03_before_the_geyser_sleeps", 60, s -> see(s, new Vec3(-92.5, 130.5, -30), new Vec3(-97, 127, -35))),
            new Shot("film_1_sinks", 60, 34, 2, CameraType.FIRST_PERSON, false, s -> { cows(s); see(s, SIDE, MIDDLE.add(0, -1.5, 0)); }, (s, i) -> { if (i == 3) light(s); }),
            Shot.late("04_after_from_the_side", 60, s -> see(s, SIDE, MIDDLE.add(0, -1.5, 0))),
            Shot.late("05_after_from_behind", 60, s -> see(s, BEHIND, MIDDLE.add(0, -2, 0))),
            Shot.late("06_after_the_geyser_spouts", 80, s -> see(s, new Vec3(-92.5, 121.5, -30), new Vec3(-97, 120, -35))),
            Shot.late("07_ridden_down", 170, s -> { raise(s); ride(s); }));

    private static int riding = -1;

    /** With the pictures, how far the player is above the platform in the player's own game while it goes down ([SINKING] in the log). */
    static void tick(Minecraft mc, IntegratedServer server, int now) {
        SHOTS.tick(mc, server, now);
        if (riding < 0 || mc.player == null) return;
        if (riding++ == 80) server.execute(() -> light(server));
        if (riding < 78 || riding > 140) return;
        BlockPos.MutableBlockPos top = mc.player.blockPosition().above(2).mutable();
        while (top.getY() > 100 && mc.level.getBlockState(top).isAir()) top.move(0, -1, 0);
        McSlimeMod.LOGGER.info("[SINKING] {} player {} over the platform {}", riding, "%.2f".formatted(mc.player.getY()), "%.2f".formatted(mc.player.getY() - top.getY() - 1));
    }

    private static void ride(IntegratedServer server) {
        player(server).setGameMode(GameType.SURVIVAL);
        look(server, new Vec3(-94, 128.63, -33.5).add(Vec3.atLowerCornerOf(BY)), new Vec3(-97, 126, -36).add(Vec3.atLowerCornerOf(BY)));
        player(server).getAbilities().flying = false;
        player(server).onUpdateAbilities();
        riding = 0;
    }

    private static void see(IntegratedServer server, Vec3 eye, Vec3 at) {
        look(server, eye.add(Vec3.atLowerCornerOf(BY)), at.add(Vec3.atLowerCornerOf(BY)));
    }

    private static void light(IntegratedServer server) {
        ServerLevel level = server.overworld();
        ((LightOrbBlockEntity) level.getBlockEntity(ORB.offset(BY))).addCharge(level, LightOrbBlockEntity.REQUIRED_CHARGE_TICKS);
    }

    private static void cows(IntegratedServer server) {
        double[][] at = {{-93.8, 127, -33.5}, {-94, 113, -32.6}};
        for (int i = 0; i < 2; i++) {
            Cow cow = COWS[i] = EntityTypes.COW.create(server.overworld(), EntitySpawnReason.EVENT);
            cow.goalSelector.removeAllGoals(g -> true);
            cow.setPos(at[i][0] + BY.getX(), at[i][1] + BY.getY(), at[i][2] + BY.getZ());
            server.overworld().addFreshEntity(cow);
        }
    }

    private static void place(IntegratedServer server, Identifier structure, BlockPos low) {
        ServerLevel level = server.overworld();
        server.getStructureTemplateManager().get(structure).ifPresent(t -> t.placeInWorld(level, low, low, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        raise(server);
    }

    /** The pathway with its platform up, and a flag that was never unlocked. */
    private static void raise(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-101, 114, -39).offset(BY), new BlockPos(-93, 128, -31).offset(BY))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(ORB.offset(BY), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        RisingRoute.Sink there = RisingRoute.DREAM_PATHWAY.moved(BY).sinks().getFirst();
        RisingRoute.Sink sink = new RisingRoute.Sink(there.structure(), there.low(), there.drop(), there.geyser(), "gate:stage_sinking_platform_" + level.getGameTime());
        place(server, McSlimeMod.id("sr2_bld/dream_pathway"), new BlockPos(-156, 43, -97).offset(BY));
        place(server, sink.structure(), sink.low());
        level.setBlock(ORB.offset(BY), McSlimeBlocks.LIGHT_ORB.get().defaultBlockState(), Block.UPDATE_ALL);
        ((LightOrbBlockEntity) level.getBlockEntity(ORB.offset(BY))).setGateId(sink.flag());
        RisingRoutes.TEST.clear();
        RisingRoutes.TEST.add(new RisingRoutes.Trial(level, new RisingRoute(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(sink), List.of(), List.of())));
        McSlimeMod.LOGGER.info("[SINKING] platform at {}", sink.low());
    }
}
