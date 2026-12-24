package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PortalRingBlock;
import com.pryuan.mcslime.block.PortalRingShape;
import com.pryuan.mcslime.block.StoryPortalBlockEntity;
import com.pryuan.mcslime.progression.LinkNodeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * The overworld's zone portals with their great rings (MCSLIME_CAPTURE_STAGE=overworld_portals, MCSLIME_CAPTURE_SEED=777): each site
 * is looked over block by block (is the ring whole, does it lie on ground, does a tree, water or a wall stand in it), then photographed
 * asleep and awake. The findings are the log's [OP] lines.
 */
final class OverworldPortalsStage {
    static final String STAGE = "overworld_portals";
    private static final int R = PortalRingShape.REACH;

    private OverworldPortalsStage() {}

    /** A site: the chunk its structure starts in, the portal's own id and the flag that lights it. */
    private record Site(String name, int chunkX, int chunkZ, String id, String flag) {}

    private static final List<Site> SITES = List.of(
            new Site("rf_to_ember", -14, -12, "portal:overworld_to_ember", "switch:rf_ember_portal"),
            new Site("rf_to_starlight", 14, 14, "portal:overworld_to_starlight", "switch:rf_starlight_portal"),
            new Site("ember_arrival", -52, -30, "portal:ember_from_overworld", "switch:rf_ember_portal"),
            new Site("starlight_arrival", 52, 50, "portal:starlight_from_overworld", "switch:rf_starlight_portal"),
            new Site("tabby", -54, -66, "portal:shortcut_ember_tabby", "link:ev_tabby_return"),
            new Site("powderfall_arrival", 0, -108, "portal:powderfall_to_ember", "gate:ev_waterfall_vault"),
            new Site("saber", 0, -108, "portal:shortcut_saber", "link:pb_saber_return"));

    private record Shot(String name, Vec3 eye, Vec3 at, Runnable before) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static volatile boolean planned;
    private static int at = -1, since;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            mc.options.renderDistance().set(12);
            server.execute(() -> run(server, "gamemode spectator @a", "weather clear", "time set 6000", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "gamerule random_tick_speed 0"));
        }
        if (t == 30) server.execute(() -> {
            for (Site s : SITES) {
                try {
                    look(server.overworld(), s);
                } catch (Throwable e) {
                    McSlimeMod.LOGGER.error("[OP] site=" + s.name + " failed", e);
                }
            }
            planned = true;
        });
        if (t < 120 || !planned) return;
        if (at < 0 || since >= 105) {
            at++;
            since = 0;
            if (at >= SHOTS.size()) {
                mc.stop();
                at = SHOTS.size() - 1;
                since = Integer.MIN_VALUE;
                return;
            }
            Shot s = SHOTS.get(at);
            double dx = s.at.x - s.eye.x, dy = s.at.y - s.eye.y, dz = s.at.z - s.eye.z;
            String go = String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", s.eye.x, s.eye.y - 1.62, s.eye.z,
                    Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
            server.execute(() -> {
                run(server, go);
                if (s.before != null) s.before.run();
            });
            return;
        }
        if (since < 0) return;
        if (++since == 100) Screenshot.grab(mc.gameDirectory, "op_" + String.format("%02d", at) + "_" + SHOTS.get(at).name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
    }

    private static void look(ServerLevel level, Site s) {
        long sx = 0, sz = 0;
        int n = 0, py = 0;
        for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++)
            for (var be : level.getChunk(s.chunkX + i, s.chunkZ + j).getBlockEntities().values())
                if (be instanceof StoryPortalBlockEntity p && p.getLinkId().equals(s.id)) {
                    sx += be.getBlockPos().getX();
                    sz += be.getBlockPos().getZ();
                    py = be.getBlockPos().getY();
                    n++;
                }
        if (n == 0) {
            McSlimeMod.LOGGER.info("[OP] site={} NO PORTAL near chunk {} {}", s.name, s.chunkX, s.chunkZ);
            return;
        }
        int cx = Math.round((float) sx / n), cz = Math.round((float) sz / n), ry = Integer.MIN_VALUE;
        for (int y = py - 2; y <= py + 4; y++) if (level.getBlockState(new BlockPos(cx + 4, y, cz)).getBlock() instanceof PortalRingBlock) ry = y;
        if (ry == Integer.MIN_VALUE) {
            McSlimeMod.LOGGER.info("[OP] site={} pads={} at {} {} {} NO RING", s.name, n, cx, py, cz);
            return;
        }
        boolean small = level.getBlockState(new BlockPos(cx + 4, ry, cz)).getValue(PortalRingBlock.SMALL);
        int whole = 0, missing = 0, hollow = 0;
        Map<String, Integer> over = new TreeMap<>(), beside = new TreeMap<>();
        for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++) {
            double d = Math.hypot(dx, dz);
            boolean ring = PortalRingShape.used(small, dx, dz);
            if (ring) {
                BlockState b = level.getBlockState(new BlockPos(cx + dx, ry, cz + dz));
                if (b.getBlock() instanceof PortalRingBlock) whole++; else missing++;
                BlockState u = level.getBlockState(new BlockPos(cx + dx, ry - 1, cz + dz));
                if (u.isAir() || !u.getFluidState().isEmpty()) hollow++;
            }
            for (int y = ry; y <= ry + 5; y++) {
                BlockState b = level.getBlockState(new BlockPos(cx + dx, y, cz + dz));
                if (b.isAir() || b.getBlock() instanceof PortalRingBlock || d > 11.3) continue;
                (d <= (small ? 6.6 : 8.8) ? over : beside).merge(BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath(), 1, Integer::sum);
            }
        }
        McSlimeMod.LOGGER.info("[OP] site={} small={} at {} {} {} whole={} missing={} nothingUnder={} inTheRing={} beside={}", s.name, small, cx, ry, cz, whole, missing, hollow, over, beside);
        Vec3 mid = new Vec3(cx + 0.5, ry + 0.5, cz + 0.5);
        Vec3 far = clearest(level, mid, 19, 11), near = clearest(level, mid, 13, 2.4), high = mid.add(0.01, 24, 3);
        SHOTS.add(new Shot(s.name + "_asleep", far, mid, null));
        SHOTS.add(new Shot(s.name + "_above", high, mid, null));
        SHOTS.add(new Shot(s.name + "_awake", far, mid.add(0, 3, 0), () -> LinkNodeManager.unlock(level, s.flag)));
        SHOTS.add(new Shot(s.name + "_eye", near, mid.add(0, 2, 0), null));
    }

    /** Of sixteen places {@code out} away and {@code up} over the middle, the one that sees most of the ring. */
    private static Vec3 clearest(ServerLevel level, Vec3 mid, double out, double up) {
        Vec3 best = mid.add(0, up, out);
        double most = -1;
        for (int k = 0; k < 16; k++) {
            double a = Math.PI * k / 8;
            Vec3 e = mid.add(Math.sin(a) * out, up, Math.cos(a) * out);
            if (!level.getBlockState(BlockPos.containing(e)).isAir()) continue;
            double seen = 0;
            for (int j = 0; j < 12; j++) {
                Vec3 to = mid.add(Math.sin(j * Math.PI / 6) * 7, 1, Math.cos(j * Math.PI / 6) * 7);
                var hit = level.clip(new ClipContext(e, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty()));
                if (hit.getLocation().distanceTo(to) < 0.8) seen++;
            }
            if (seen > most) {
                most = seen;
                best = e;
            }
        }
        return best;
    }

    private static void run(IntegratedServer server, String... commands) {
        for (String c : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
    }
}
