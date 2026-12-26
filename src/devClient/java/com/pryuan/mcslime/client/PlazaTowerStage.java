package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthBrassBandBlock;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=plaza_tower: the Strand court's plaza tower as the map lays it, with its three brass hoops: the whole tower, one hoop from
 * near, its corners, from below, from the west, twice from 8 blocks away; then a windmill's hoops. Pictures plaza_tower_*.png.
 */
final class PlazaTowerStage {
    private PlazaTowerStage() {}

    private static final ShotList SHOTS = new ShotList("plaza_tower_",
            still("go", 59, s -> { lay(s); look(s, -177.6, 82.6, 390.6, -190.5, 92.6, 404.5); }), still("wait0", 59, s -> {}), still("wait1", 59, s -> {}), still("wait2", 59, s -> widths(s)),
            still("01_whole", 59, s -> look(s, -177.6, 82.6, 390.6, -190.5, 92.6, 404.5)),
            still("02_hoop", 40, s -> look(s, -183.4, 95.4, 397.6, -190.3, 93.2, 404.3)),
            still("03_corner", 40, s -> look(s, -185.4, 94.7, 400.1, -187.6, 93.35, 401.7)),
            still("04_from_below", 40, s -> look(s, -184.2, 86.6, 398.4, -189.4, 95.4, 402.6)),
            still("05_from_above", 40, s -> look(s, -184.6, 99.6, 398.8, -188.8, 97.2, 402.4)),
            still("06_from_the_west", 40, s -> look(s, -197.6, 95.0, 397.6, -190.7, 93.2, 404.3)),
            still("07_8_blocks_a", 40, s -> look(s, -180.0, 92.0, 399.0, -190.0, 93.4, 404.0)),
            still("08_8_blocks_b", 40, s -> look(s, -179.9, 92.1, 399.1, -190.0, 93.4, 404.0)),
            still("mill_go", 59, s -> look(s, -236.0, 95.0, 409.0, -247.0, 95.5, 400.0)), still("mill_wait", 59, s -> {}),
            still("09_mill", 59, s -> look(s, -236.0, 95.0, 409.0, -247.0, 95.5, 400.0)));

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static void lay(IntegratedServer s) {
        ServerLevel level = s.getLevel(LabyrinthDimension.LEVEL);
        ShotList.run(s, "gamerule spawn_mobs false");
        SlimeWeatherManager.applyWeather(level, SlimeWeatherType.CLEAR, 72000);
        for (int x = -264 >> 4; x <= -168 >> 4; x++) for (int z = 376 >> 4; z <= 424 >> 4; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
    }

    /** The widths that really stand in the world, one line for each height. */
    private static void widths(IntegratedServer s) {
        TreeMap<Integer, TreeSet<Integer>> all = new TreeMap<>();
        BlockPos middle = new BlockPos(LabyrinthLayout.SC_PLAZA[0], 0, LabyrinthLayout.SC_PLAZA[1]);
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-7, 80, -7), middle.offset(7, 106, 7))) {
            BlockState st = s.getLevel(LabyrinthDimension.LEVEL).getBlockState(p);
            if (st.getBlock() instanceof LabyrinthBrassBandBlock) all.computeIfAbsent(p.getY(), y -> new TreeSet<>()).add(st.getValue(LabyrinthBrassBandBlock.WIDTH));
        }
        McSlimeMod.LOGGER.info("[SHOTS] the plaza tower's hoops, height and widths: {}", all);
    }

    private static void look(IntegratedServer s, double x, double y, double z, double toX, double toY, double toZ) {
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.SPECTATOR);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Vec3 d = new Vec3(toX - x, toY - y, toZ - z);
        p.teleportTo(s.getLevel(LabyrinthDimension.LEVEL), x, y - 1.62, z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }
}
