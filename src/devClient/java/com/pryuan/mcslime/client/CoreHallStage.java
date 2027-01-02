package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.ShotList.Shot;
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
import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=core_hall: the Prisma Core's hall in the labyrinth's own light, for Gigi's window: from the front, its joints close by, askew,
 * from her room, a few steps to the side twice over (a flicker would differ), and once the core is purified. Pictures core_hall_*.png.
 */
final class CoreHallStage {
    private CoreHallStage() {}

    /** Where the hall's lowest corner is on the map, and how far from there it stands here. */
    /** With MCSLIME_CORE_ON_MAP=1 it is the hall that the labyrinth's own map has, and nothing is built. */
    static final boolean ON_MAP = System.getenv("MCSLIME_CORE_ON_MAP") != null;
    static final BlockPos LOW = new BlockPos(-2, 110, -596), BY = ON_MAP ? BlockPos.ZERO : new BlockPos(3000, 0, 3000);

    private static final ShotList SHOTS = new ShotList("core_hall_",
            Shot.late("01_window", 400, s -> { build(s); window(s, 0, 9, 12, 0, 10, -3); }),
            Shot.late("02_joint", 100, s -> window(s, -4.6, 11.2, 4.2, -6.5, 12.1, 0.7)),
            Shot.late("03_foot", 60, s -> window(s, -8, 9.6, 6, -9.3, 9.2, 0)),
            new Shot("04_s_bend", s -> window(s, -1.8, 12, 4.4, -5, 12.8, 0.4)),
            new Shot("05_askew", s -> window(s, 9, 8.9, 5, 4.5, 13.2, 0.4)),
            new Shot("06_joint_right", s -> window(s, 5.2, 10.6, 3.4, 6.6, 12.1, 0.7)),
            new Shot("07_near_a", s -> window(s, 0, 10.5, 6, -4, 13, 0)),
            new Shot("07_near_b", s -> window(s, 0.05, 10.52, 6, -4, 13, 0)),
            new Shot("08_far_a", s -> window(s, 5, 10.5, 9, 0, 12, 0)),
            new Shot("08_far_b", s -> window(s, 5.1, 10.5, 9, 0, 12, 0)),
            Shot.late("09_from_her_room", 60, s -> window(s, 0, 9.4, -10.4, 0, 10.6, 0)),
            Shot.late("10_purified_window", 160, s -> { place(s, "core_hall_after"); window(s, 0, 9, 12, 0, 10, -3); }),
            Shot.late("11_purified_hall", 60, s -> look(s, new Vec3(60.5, 126.5, -517), new Vec3(60.5, 118, -545))));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    /** Both places are counted from the window: blocks to the viewer's right of its middle, height (the floor is 7), out of the glass. */
    private static void window(IntegratedServer server, double x, double y, double z, double toX, double toY, double toZ) {
        look(server, new Vec3(29 + z, 112 + y, -539.5 - x), new Vec3(29 + toZ, 112 + toY, -539.5 - toX));
    }

    static void look(IntegratedServer server, Vec3 from, Vec3 to) {
        var p = player(server);
        Vec3 eye = from.add(Vec3.atLowerCornerOf(BY)), d = to.subtract(from);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(labyrinth(server), eye.x, eye.y - 1.62D, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    private static ServerLevel labyrinth(IntegratedServer server) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, McSlimeMod.id("grey_labyrinth")));
    }

    static void place(IntegratedServer server, String name) {
        ServerLevel level = labyrinth(server);
        BlockPos at = LOW.offset(BY);
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + name)).orElseThrow()
                .placeInWorld(level, at, at, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        if (ON_MAP) return;
        place(server, "core_hall");
        place(server, "core_hall_core");
        ServerLevel level = labyrinth(server);
        BlockPos at = LOW.offset(BY);
        var size = server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/core_hall")).orElseThrow().getSize();
        var biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, McSlimeMod.id("labyrinth_prismacore")));
        List<ChunkAccess> chunks = new ArrayList<>();
        for (int cx = (at.getX() >> 4) - 1; cx <= (at.getX() + size.getX() >> 4) + 1; cx++) {
            for (int cz = (at.getZ() >> 4) - 1; cz <= (at.getZ() + size.getZ() >> 4) + 1; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz);
                chunk.fillBiomesFromNoise((x, y, z) -> biome);
                chunk.markUnsaved();
                chunks.add(chunk);
            }
        }
        level.getChunkSource().chunkMap.resendBiomesForChunks(chunks);
    }
}
