package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.render.SlimeBodyRenderer;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.RadiantFx;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * 光輝特效的短片（MCSLIME_CAPTURE_STAGE=radiant_fx）：棉兔和虎斑在圍欄裡跳、像真空槍那樣射出去撞牆、出生的閃光，最後晚上再來一次。
 * 每 1 刻存一張 radiant_fx_<場景>_<張數>.png，之後以每秒 20 張接成影片。電腦一邊存圖一邊跑滿 20 刻會來不及畫，好幾張會是同一個畫面，
 * 所以拍的時候遊戲是停住的（/tick freeze）：走一刻、等它畫出來、存一張，再走下一刻。身體晃動的動畫看的是真實時間，也改成一刻只走 0.05 秒。
 */
final class RadiantFxStage {
    private RadiantFxStage() {}

    private static final int Y = 150, START = 120, REST = 30;
    private static final List<SlimeSpecies> TWO = List.of(SlimeSpecies.COTTON, SlimeSpecies.TABBY);

    /** 名稱、張數（一張一刻）、時間、鏡頭位置、看的點。每個場景開始前有 REST 刻給鏡頭和光線就位。 */
    private record Scene(String name, int ticks, int time, Vec3 eye, Vec3 at) {}
    private static final Vec3 PEN_EYE = new Vec3(0.5, 1.7, 5.4), PEN = new Vec3(0.5, 0.95, 0.5), WALL_EYE = new Vec3(-3.5, 2.2, 7.5), WALL = new Vec3(3, 1.4, -0.5);
    private static final List<Scene> SCENES = List.of(
            new Scene("hop_day", 110, 6000, PEN_EYE, PEN),
            new Scene("shot_day", 80, 6000, WALL_EYE, WALL),
            new Scene("born_day", 56, 6000, new Vec3(0, 1.5, 4.2), new Vec3(0, 0.6, 0)),
            new Scene("hop_night", 80, 18000, PEN_EYE, PEN),
            new Scene("shot_night", 80, 18000, WALL_EYE, WALL));

    private static int scene, rest, shot;
    /** 那一刻走完時已經畫過幾幀（-1 = 還沒走完）。 */
    private static long drawn = -1, frames;
    private static boolean filming, stepping;
    private static volatile boolean advance;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            server.execute(() -> build(server));
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> holdBodies());
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> frames++);
        }
        if (t < START) return;
        if (scene == SCENES.size()) {
            if (rest++ == 0) server.execute(() -> run(server, "tick unfreeze"));
            if (rest == 20) mc.stop();
            return;
        }
        Scene s = SCENES.get(scene);
        if (rest < REST) {
            int now = rest++;
            if (now == 0) {
                filming = false;
                server.execute(() -> run(server, "tick unfreeze"));
            }
            if (now == 0 || now == 15) server.execute(() -> look(server, s));
            if (now >= 10) server.execute(() -> act(server.overworld(), s, now - REST));
            if (now == REST - 1) {
                filming = true;
                server.execute(() -> run(server, "tick freeze"));
            }
        } else if (!stepping) {
            if (!mc.level.tickRateManager().isFrozen() || mc.level.tickRateManager().runsNormally()) return;   // 還沒停住
            int k = shot;
            stepping = true;
            server.execute(() -> {
                act(server.overworld(), s, k);
                run(server, "tick step 1");
            });
        } else if (drawn < 0) {
            if (!mc.level.tickRateManager().runsNormally()) return;
            advance = true;
            drawn = frames;
        } else if (frames >= drawn + 2) {
            Screenshot.grab(mc.gameDirectory, String.format(Locale.ROOT, "radiant_fx_%d_%s_%03d.png", scene + 1, s.name, shot), mc.gameRenderer.mainRenderTarget(), 1, msg -> {});
            stepping = false;
            drawn = -1;
            if (++shot == s.ticks) {
                shot = rest = 0;
                scene++;
            }
        }
    }

    /** The bodies' own animation runs by the clock on the wall: while the game stands still so do they, and a step of the game is 0.05 s for them. */
    private static void holdBodies() {
        if (!filming) return;
        long at = System.nanoTime() - (advance ? 50_000_000L : 0L);
        advance = false;
        try {
            Field all = SlimeBodyRenderer.class.getDeclaredField("ANIMS");
            all.setAccessible(true);
            for (Object holder : ((Map<?, ?>) all.get(null)).values()) {
                Field last = holder.getClass().getDeclaredField("lastNanos");
                last.setAccessible(true);
                if (last.getLong(holder) >= 0) last.setLong(holder, at);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("SlimeBodyRenderer keeps its animation clocks elsewhere now", e);
        }
    }

    private static void act(ServerLevel level, Scene s, int at) {
        if (at == -20) clear(level);
        for (int i = 0; i < 2; i++) {
            SlimeSpecies sp = TWO.get(i);
            if (s.name.startsWith("hop")) {
                pen(level, at == -18 ? Blocks.BARRIER.defaultBlockState() : null);
                if (at == -10) slime(level, sp, new Vec3(i * 2 - 0.5, Y, 0.5), Vec3.ZERO);
                // the hops come from here, so that the film does not have to wait for them
                if (at >= 0 && at % 40 == 8 + 14 * i) for (BaseSlimeEntity e : level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(-4, Y - 1, -4, 4, Y + 4, 4)))
                    if (e.getSpecies() == sp && e.onGround()) {
                        e.setDeltaMovement(0, 0.46, 0);
                        e.needsSync = true;
                    }
            } else {
                pen(level, at == -18 ? Blocks.AIR.defaultBlockState() : null);
                if (s.name.startsWith("shot") && at == 2 + 38 * i) clear(level);
                if (s.name.startsWith("shot") && at == 4 + 38 * i) slime(level, sp, new Vec3(-4.5, Y + 1.1, 0), new Vec3(1.385, 0.371, 0));   // as fast as VacpackItem shoots them, aimed 15 degrees up: it hits the wall 1.6 blocks above the ground
                if (s.name.startsWith("born") && at == 6 + 24 * i) RadiantFx.born(level, slime(level, sp, new Vec3(i * 2.2 - 1.1, Y, 0), Vec3.ZERO));
            }
        }
    }

    private static void clear(ServerLevel level) {
        level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(-40, Y - 20, -40, 40, Y + 20, 40)).forEach(BaseSlimeEntity::discard);
    }

    private static BaseSlimeEntity slime(ServerLevel level, SlimeSpecies sp, Vec3 at, Vec3 speed) {
        BaseSlimeEntity s = McSlimeEntities.getSlimeType(sp).create(level, EntitySpawnReason.COMMAND);
        s.setSpecies(sp);
        s.setRadiant(true);
        s.setPos(at.x, at.y, at.z);
        s.setDeltaMovement(speed);
        s.setPersistenceRequired();
        s.needsSync = true;
        level.addFreshEntity(s);
        return s;
    }

    /** Two unseen pens, so that the slimes stay in the picture. */
    private static void pen(ServerLevel level, BlockState with) {
        if (with == null) return;
        for (int x = -2; x <= 2; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 3; y++)
            if (z != 0 || x % 2 == 0) level.setBlock(new BlockPos(x, Y + y, z), with, 2);
    }

    private static void run(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void look(IntegratedServer server, Scene s) {
        Vec3 d = s.at.subtract(s.eye);
        run(server, "time set " + s.time);
        run(server, String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f %.2f %.2f", s.eye.x, Y + s.eye.y - 1.62, s.eye.z,
                Math.toDegrees(Math.atan2(-d.x, d.z)), -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)))));
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("gamemode spectator @a", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        ServerLevel level = server.overworld();
        for (int x = -12; x <= 9; x++) for (int z = -7; z <= 10; z++) level.setBlock(new BlockPos(x, Y - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        for (int y = 0; y < 5; y++) {
            for (int z = -3; z <= 3; z++) level.setBlock(new BlockPos(6, Y + y, z), McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState(), 2);
            for (int x = -12; x <= 6; x++) level.setBlock(new BlockPos(x, Y + y, -4), Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
        }
        McSlimeMod.LOGGER.info("[RadiantFx] stage built");
    }
}
