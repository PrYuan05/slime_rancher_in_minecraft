package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.ShotList.Shot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * MCSLIME_CAPTURE_STAGE=slime_face: the bronze plate with the sleeping slime's face over the door of the Dreamland's gate, from the terrace, near,
 * askew from below, along the wall, by night, and a few steps to the side twice over (a flicker would differ). Pictures slime_face_*.png.
 */
final class SlimeFaceStage {
    private SlimeFaceStage() {}

    /** From the building's own coordinates to where it stands here; and the middle of the plate. */
    private static final BlockPos BY = new BlockPos(160, 30, 140), LOW = new BlockPos(-104, 83, -97);
    private static final Vec3 FACE = new Vec3(-76.5, 151.5, -78.7);

    private static final ShotList SHOTS = new ShotList("slime_face_",
            Shot.late("01_gate", 320, s -> { build(s); see(s, -9, -6, 34, FACE.add(0, 1, 0)); }),
            Shot.late("02_front", 60, s -> see(s, 0, -1, 9, FACE)),
            new Shot("03_terrace", s -> see(s, 2, -6.5, 12, FACE.add(0, -2, 0))),
            new Shot("04_near_askew", s -> see(s, 3.4, -2.6, 3.6, FACE)),
            new Shot("05_from_below", s -> see(s, -1.5, -6.5, 2.6, FACE)),
            new Shot("06_along_the_wall", s -> see(s, 6.5, 0.4, 1.6, FACE)),
            new Shot("07_near_a", s -> see(s, -3, 0.5, 5, FACE)),
            new Shot("07_near_b", s -> see(s, -3.05, 0.52, 5, FACE)),
            new Shot("08_far_a", s -> see(s, 6, -3, 16, FACE)),
            new Shot("08_far_b", s -> see(s, 6.1, -3, 16, FACE)),
            Shot.late("09_night", 60, s -> { run(s, "time set 18000"); see(s, 1.5, -3, 9, FACE); }));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    /** The eye so far right of the plate's middle, over it and before it. */
    private static void see(IntegratedServer server, double x, double y, double z, Vec3 at) {
        Vec3 by = Vec3.atLowerCornerOf(BY);
        look(server, FACE.add(x, y, z).add(by), at.add(by));
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        BlockPos at = LOW.offset(BY);
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/dream_gate")).orElseThrow()
                .placeInWorld(server.overworld(), at, at, new StructurePlaceSettings().setKnownShape(true), server.overworld().getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
