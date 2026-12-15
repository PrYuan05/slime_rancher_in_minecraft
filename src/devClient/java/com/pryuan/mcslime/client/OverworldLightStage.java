package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 光影 session：主世界柔光＋god rays 對照（MCSLIME_CAPTURE_STAGE=overworld_light，MCSLIME_CAPTURE_SEED=777）。
 * <p>
 * Finds each island biome nearest spawn and shoots it looking west (toward the setting sun), a little up so the sky
 * shows. MCSLIME_OWL_TIME sets the held clock (default 6000), MCSLIME_OWL_TAG names the shots (on / off: run once
 * with MCSLIME_OW_LIGHT=0). MCSLIME_OWL_EXTRA=1 adds the checks: under the slime sea, in rain, at night, in the Nether
 * and in the labyrinth's L6 plaza (the overworld effect must not show in any of those).
 */
final class OverworldLightStage {
    private OverworldLightStage() {}

    private static final int STEP = 220;
    private static final String[] BIOMES = {"rainbow_fields", "slime_sea", "ember_valley_basin", "powderfall_bluffs",
            "starlight_strand_blue"};

    /** One shot: a dimension, where from, where to, and commands to run first (separated by ";", or null). */
    private record Shot(String name, String dim, double x, double y, double z, double tx, double ty, double tz, String before) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static volatile boolean planned;
    private static int start = -1;
    private static int fpsSum, fpsN;
    private static Object[] saved;

    private static void restore(Minecraft mc) {
        if (saved == null) return;
        mc.options.inactivityFpsLimit().set((net.minecraft.client.InactivityFpsLimit) saved[0]);
        mc.options.framerateLimit().set((Integer) saved[1]);
        mc.options.enableVsync().set((Boolean) saved[2]);
        mc.options.cloudStatus().set((net.minecraft.client.CloudStatus) saved[3]);
        mc.options.renderDistance().set((Integer) saved[4]);
        saved = null;
    }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        String time = System.getenv().getOrDefault("MCSLIME_OWL_TIME", "6000").trim();
        if (t == 5) {   // the player's own settings, put back before the game closes (they must not reach options.txt)
            saved = new Object[]{mc.options.inactivityFpsLimit().get(), mc.options.framerateLimit().get(),
                    mc.options.enableVsync().get(), mc.options.cloudStatus().get(), mc.options.renderDistance().get()};
        }
        if (t == 5 && "1".equals(System.getenv("MCSLIME_OWL_LOW"))) {
            // low settings check: fast clouds, short view
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.FAST);
            mc.options.renderDistance().set(6);
        }
        if (t == 6) {   // FPS is logged with each shot: no AFK frame cap, no frame limit
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
        }
        if (t == 5) server.execute(() -> {
            run(server, "gamemode spectator @a");
            run(server, "weather " + System.getenv().getOrDefault("MCSLIME_OWL_WEATHER", "clear").trim());   // rain: the sky checks
            run(server, "time set " + time);
            run(server, "gamerule advance_time false");
            run(server, "gamerule advance_weather false");
        });
        if (t == 30) server.execute(() -> {
            try {
                plan(server.overworld(), time);
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[OWL] plan failed", e);
            }
            planned = true;
        });
        if (t < 300 || !planned) return;
        if (start < 0) start = t;
        int i = (t - start) / STEP, local = (t - start) % STEP;
        if (i >= SHOTS.size()) {
            if (local == 0) {
                restore(mc);
                mc.stop();
            }
            return;
        }
        Shot s = SHOTS.get(i);
        if (local == 0) {
            if (s.before != null) server.execute(() -> {
                for (String c : s.before.split(";")) run(server, c.trim());
            });
            float yaw = (float) Math.toDegrees(Math.atan2(-(s.tx - s.x), s.tz - s.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(s.ty - s.y, Math.hypot(s.tx - s.x, s.tz - s.z)));
            server.execute(() -> run(server, String.format(Locale.ROOT, "execute in %s run tp @a %.2f %.2f %.2f %.1f %.1f",
                    s.dim, s.x, s.y, s.z, yaw, pitch)));
        }
        if (local == STEP - 120) fpsSum = fpsN = 0;
        if (local > STEP - 120 && local < STEP - 20 && local % 5 == 0) {
            fpsSum += mc.getFps();
            fpsN++;
        }
        if (local == STEP - 20) {
            String tag = System.getenv().getOrDefault("MCSLIME_OWL_TAG", "on");
            String file = "owl_" + tag + "_" + time + "_" + String.format("%02d", i + 1) + "_" + s.name + ".png";
            McSlimeMod.LOGGER.info("[OWL] shot {} in {} at {} {} {} ({} fps)", file, s.dim, (int) s.x, (int) s.y, (int) s.z, fpsN == 0 ? mc.getFps() : fpsSum / fpsN);
            Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
        }
    }

    private static void plan(ServerLevel level, String time) {
        BlockPos sea = null;
        for (String b : BIOMES) {
            var key = ResourceKey.create(Registries.BIOME, McSlimeMod.id(b));
            var found = level.findClosestBiome3d(h -> h.is(key), BlockPos.ZERO.atY(64), 6400, 32, 64);
            if (found == null) {
                McSlimeMod.LOGGER.warn("[OWL] {} not found", b);
                continue;
            }
            BlockPos p = found.getFirst();
            int x = p.getX(), z = p.getZ();
            level.getChunk((x + 24) >> 4, z >> 4);
            level.getChunk(x >> 4, z >> 4);
            int ground = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + 24, z), level.getSeaLevel());
            int far = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), level.getSeaLevel());
            // from 24 east of the biome's spot, eye 6 over the ground, looking west and a little up over it
            if (b.equals("slime_sea")) {
                // out on the sea: look toward the Rainbow Fields island at spawn (the setting sun stays in view, to the left)
                double d = Math.hypot(x, z);
                SHOTS.add(new Shot(b, "minecraft:overworld", x + 0.5, level.getSeaLevel() + 5, z + 0.5, x - x / d * 80, level.getSeaLevel() + 6, z - z / d * 80, null));
            } else {
                SHOTS.add(new Shot(b, "minecraft:overworld", x + 24.5, ground + 6, z + 0.5, x - 40.5, Math.max(ground, far) + 9, z + 0.5, null));
            }
            if (b.equals("slime_sea")) sea = new BlockPos(x, level.getSeaLevel(), z);
            McSlimeMod.LOGGER.info("[OWL] {} at {} ground {} far {}", b, p, ground, far);
        }
        if (!"1".equals(System.getenv("MCSLIME_OWL_EXTRA"))) return;
        Shot rf = SHOTS.isEmpty() ? null : SHOTS.getFirst();
        if (sea != null)
            SHOTS.add(new Shot("check_under_sea", "minecraft:overworld", sea.getX() + 0.5, sea.getY() - 3.5, sea.getZ() + 0.5,
                    sea.getX() - 30.5, sea.getY() - 2, sea.getZ() + 0.5, null));
        if (rf != null) {
            SHOTS.add(new Shot("check_rain", rf.dim, rf.x, rf.y, rf.z, rf.tx, rf.ty, rf.tz, "weather rain"));
            SHOTS.add(new Shot("check_night", rf.dim, rf.x, rf.y, rf.z, rf.tx, rf.ty, rf.tz, "weather clear;time set 18000"));
        }
        SHOTS.add(new Shot("check_nether", "minecraft:the_nether", 0.5, 70, 0.5, -30.5, 72, 0.5, null));
        SHOTS.add(new Shot("check_labyrinth", "mcslime:grey_labyrinth", 40.5, 82.62, 30.5, -3, 91, 15.5, "time set " + time));
    }

    private static void run(IntegratedServer server, String cmd) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
    }
}
