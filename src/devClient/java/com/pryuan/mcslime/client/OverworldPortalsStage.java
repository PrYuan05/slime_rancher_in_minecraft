package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.block.PlortStatuePartBlock;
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
            new Site("saber", -7, -91, "portal:shortcut_saber", "link:pb_saber_return"),
            new Site("ice_cave", -64, -76, "portal:ember_to_powderfall", "gate:ev_waterfall_vault"),
            new Site("ringtail", 58, 54, "portal:shortcut_starlight", "link:ss_ringtail_return"));

    /** The rooms with plort statues, each with the chunk its structure starts in. */
    private record Room(String name, int chunkX, int chunkZ) {}

    private static final List<Room> ROOMS = List.of(new Room("rf_rift", -16, 16), new Room("ss_honey", 94, 56), new Room("ss_flutter", 63, 108), new Room("ev_vault", -64, -76), new Room("ev_rock", -46, -24),
            // the doors that stand out in the open, each a building of its own (StoryDoorSites)
            new Room("door_ev_batty", -46, -30), new Room("door_ev_angler", -59, -17), new Room("door_ss_honey", 57, 45),
            new Room("door_ss_pink", 71, 62), new Room("door_ss_angler", 56, 65), new Room("door_ss_flutter", 85, 86),
            new Room("door_ss_hunter", 75, 81), new Room("door_ss_rock", 39, 51));

    /** A view of the rock country in Ember Valley, Starlight Strand, the Rainbow Fields or Powderfall Bluffs (land_...): the eye, its y counted from the ground where {@code onGround}, and what it looks at. */
    private record View(String name, boolean onGround, double ex, double ey, double ez, double tx, double ty, double tz) {}

    private static final List<View> VIEWS = List.of(
            new View("arch", false, -1119, 84, -258, -1119, 84, -293), new View("drums", false, -1090, 90, -600, -1040, 80, -560),
            new View("way", false, -835, 98, -505, -900, 86, -640), new View("mountain", false, -884, 92, -566, -985, 92, -760),
            new View("bowl", true, -1262, 3, -318, -1296, 74, -350), new View("volcano", false, -1605, 94, -375, -1540, 80, -430),
            new View("tables", true, -1575, 4, -285, -1500, 84, -400), new View("vault_front", false, -1024, 92, -1292, -1024, 100, -1240),
            new View("vault_from_the_way_in", false, -1023.5, 101.5, -1231, -1023.5, 98, -1212), new View("vault_from_behind", false, -1015, 106, -1208, -1026, 97, -1217),
            // Starlight Strand's rock clusters
            new View("ss_far", false, 1000, 75, 640, 1130, 90, 720), new View("ss_cliffs", true, 1060, 5, 800, 1150, 104, 716),
            new View("ss_dome", true, 1112, 3, 742, 1144, 116, 712), new View("ss_air", false, 1290, 140, 900, 1130, 82, 710),
            new View("ss_ridge", false, 1300, 104, 975, 1366, 76, 1035), new View("ss_south", true, 905, 6, 1300, 1000, 98, 1210),
            new View("ss_foot", true, 1140, 3, 830, 1140, 96, 720),
            // the Ringtail's terrace: from the marsh road, from its stair's foot, from the air, its back
            new View("ss_ringtail_road", true, 1000, 3, 892, 942, 78, 876), new View("ss_ringtail_stair", true, 973, 2, 882, 940, 80, 876),
            new View("ss_ringtail_air", false, 984, 100, 915, 938, 76, 876), new View("ss_ringtail_back", true, 888, 6, 846, 938, 78, 876),
            new View("rf_far", true, 95, 24, -150, 250, 98, -275), new View("rf_foot", true, 150, 3, -262, 262, 92, -270),
            new View("rf_ridge", true, 190, 3, -130, 120, 80, -175), new View("rf_south", true, 60, 14, 215, 150, 84, 315),
            new View("rf_east", true, 255, 8, 70, 345, 88, 95), new View("rf_air", false, 60, 150, -90, 260, 80, -280),
            // Powderfall Bluffs' snow terraces and huddles of ice blocks
            new View("pb_west", true, -352, 16, -1428, -404, 80, -1352), new View("pb_blocks", true, -300, 14, -1405, -330, 78, -1384),
            new View("pb_east", true, 300, 5, -1405, 398, 76, -1348), new View("pb_cliff", true, 262, 3, -1555, 330, 76, -1552),
            new View("pb_north", true, -300, 10, -1965, -384, 80, -1900), new View("pb_air", false, 240, 150, -1380, 390, 72, -1490),
            // the arrival's ice cave on the summit: from the open snow before it, from its mouth, and out of it
            new View("pb_cave_front", false, 38, 120, -1666, 6, 114, -1716), new View("pb_cave_mouth", false, 5, 112, -1698, 9, 115, -1726),
            new View("pb_cave_inside", false, -1, 113.5, -1735, 12, 113, -1712),
            // the Saber Gordo's table west of the springs: close by, all of it, from the springs' bank, the path up its north side, the cave with the geyser;
            // then the summit it left, the way down from there, and the map node
            new View("pb_saber_near", false, -94, 100.6, -1430, -109, 102, -1448), new View("pb_saber_table", false, -58, 113, -1392, -104, 97, -1447),
            new View("pb_saber_from_springs", true, 2, 3, -1440, -92, 90, -1440), new View("pb_saber_path", false, 20, 100, -1500, -92, 86, -1440),
            new View("pb_saber_cave", false, -23, 68, -1431, -88, 73, -1428), new View("pb_saber_geyser", false, -62, 79.6, -1424, -88, 85, -1426),
            new View("pb_saber_summit", false, -8, 113, -1672, 9, 113, -1726), new View("pb_saber_way_down", false, -90, 112, -1590, -40, 100, -1660),
            new View("pb_saber_map_node", false, 82, 67, -1402, 95, 63.5, -1391));

    private record Shot(String name, Vec3 eye, Vec3 at, Runnable before) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    /** The places still to be looked at; MCSLIME_CAPTURE_ONLY (a pattern) keeps those whose name, statue_... for the rooms, has it. */
    private static final java.util.Queue<Runnable> TODO = new java.util.ArrayDeque<>();
    private static final String ONLY = System.getenv("MCSLIME_CAPTURE_ONLY");
    private static volatile boolean planned = true;
    private static boolean done;
    private static int at = -1, since, patience;

    /** Whether the client has all the land round the camera, and has drawn it. */
    private static boolean loaded(Minecraft mc) {
        if (mc.player == null || mc.level == null) return false;
        int cx = mc.player.blockPosition().getX() >> 4, cz = mc.player.blockPosition().getZ() >> 4;
        for (int i = -9; i <= 9; i++) for (int j = -9; j <= 9; j++) if (!mc.level.getChunkSource().hasChunk(cx + i, cz + j)) return false;
        return mc.levelRenderer.hasRenderedAllSections();
    }

    private static boolean wanted(String name) {
        return ONLY == null || java.util.regex.Pattern.compile(ONLY).matcher(name).find();
    }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) {
            mc.options.renderDistance().set(12);
            server.execute(() -> run(server, "gamemode spectator @a", "weather clear", "time set 6000", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "gamerule random_tick_speed 0"));
        }
        if (t == 30) {
            // the rooms and views first: the photo of a lit portal opens its flag, which sinks the vault's seal
            for (Room r : ROOMS) if (wanted("statue_" + r.name)) TODO.add(() -> statues(server.overworld(), r));
            for (View v : VIEWS) if (wanted("land_" + v.name)) TODO.add(() -> {
                int gx = (int) Math.floor(v.ex), gz = (int) Math.floor(v.ez);
                server.overworld().getChunk(gx >> 4, gz >> 4);
                double y = v.onGround ? server.overworld().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz) + v.ey : v.ey;
                SHOTS.add(new Shot("land_" + v.name, new Vec3(v.ex, y, v.ez), new Vec3(v.tx, v.ty, v.tz), null));
            });
            for (Site s : SITES) if (wanted(s.name)) TODO.add(() -> look(server.overworld(), s));
        }
        if (t < 120 || !planned || done) return;
        if (at < 0 || since >= 105) {
            if (at + 1 >= SHOTS.size()) {   // the next place: made only now, so that the photos keep coming while the world grows
                Runnable next = TODO.poll();
                if (next == null) {
                    done = true;
                    mc.stop();
                    return;
                }
                planned = false;
                server.execute(() -> {
                    try {
                        next.run();
                    } catch (Throwable e) {
                        McSlimeMod.LOGGER.error("[OP] a place failed", e);
                    }
                    planned = true;
                });
                return;
            }
            at++;
            since = 0;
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
        // a view of the land waits (two minutes at most) for all the land it can see
        if (since == 98 && SHOTS.get(at).name.startsWith("land_") && patience < 2400 && !loaded(mc)) {
            patience++;
            return;
        }
        if (since == 98) patience = 0;
        if (++since == 100) Screenshot.grab(mc.gameDirectory, "op_" + String.format("%02d", at) + "_" + SHOTS.get(at).name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
    }

    /** A chunk's block entities, those too that it still keeps as saved data (a chunk half made near the spawn, saved and read back). */
    private static List<net.minecraft.world.level.block.entity.BlockEntity> blockEntities(ServerLevel level, int cx, int cz) {
        var chunk = level.getChunk(cx, cz);
        List<net.minecraft.world.level.block.entity.BlockEntity> all = new ArrayList<>();
        for (BlockPos p : List.copyOf(chunk.getBlockEntitiesPos())) {
            var be = chunk.getBlockEntity(p);
            if (be != null) all.add(be);
        }
        return all;
    }

    private static void look(ServerLevel level, Site s) {
        long sx = 0, sz = 0;
        int n = 0, py = 0;
        for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++)
            for (var be : blockEntities(level, s.chunkX + i, s.chunkZ + j))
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
        int whole = 0, cells = 0, hollow = 0;
        Map<String, Integer> over = new TreeMap<>(), beside = new TreeMap<>();
        for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++) {
            double d = Math.hypot(dx, dz);
            if (PortalRingShape.used(small, dx, dz)) cells++;
            // the building may be turned, and the ring's gaps with it: count its blocks, not the unturned ring's cells
            if (level.getBlockState(new BlockPos(cx + dx, ry, cz + dz)).getBlock() instanceof PortalRingBlock) {
                whole++;
                BlockState u = level.getBlockState(new BlockPos(cx + dx, ry - 1, cz + dz));
                if (u.isAir() || !u.getFluidState().isEmpty()) hollow++;
            }
            for (int y = ry; y <= ry + 5; y++) {
                BlockState b = level.getBlockState(new BlockPos(cx + dx, y, cz + dz));
                if (b.isAir() || b.getBlock() instanceof PortalRingBlock || d > 11.3) continue;
                (d <= (small ? 6.6 : 8.8) ? over : beside).merge(BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath(), 1, Integer::sum);
            }
        }
        McSlimeMod.LOGGER.info("[OP] site={} small={} at {} {} {} blocks={} of {} nothingUnder={} inTheRing={} beside={}", s.name, small, cx, ry, cz, whole, cells, hollow, over, beside);
        Vec3 mid = new Vec3(cx + 0.5, ry + 0.5, cz + 0.5);
        Vec3 far = clearest(level, mid, 19, 11), near = clearest(level, mid, 13, 2.4), high = mid.add(0.01, 24, 3);
        SHOTS.add(new Shot(s.name + "_asleep", far, mid, null));
        SHOTS.add(new Shot(s.name + "_above", high, mid, null));
        SHOTS.add(new Shot(s.name + "_awake", far, mid.add(0, 3, 0), () -> LinkNodeManager.unlock(level, s.flag)));
        SHOTS.add(new Shot(s.name + "_eye", near, mid.add(0, 2, 0), null));
    }

    /** Each statue of a room: is its body whole, does anything but air touch its front; then seen from the front, and with its door. */
    private static void statues(ServerLevel level, Room room) {
        List<PlortStatueBlockEntity> statues = new ArrayList<>();
        List<PlortDoorBlockEntity> doors = new ArrayList<>();
        for (int i = -4; i <= 4; i++) for (int j = -4; j <= 4; j++)
            for (var be : blockEntities(level, room.chunkX + i, room.chunkZ + j)) {
                if (be instanceof PlortStatueBlockEntity s) statues.add(s);
                if (be instanceof PlortDoorBlockEntity d) doors.add(d);
            }
        if (statues.isEmpty()) McSlimeMod.LOGGER.info("[OS] room={} NO STATUE near chunk {} {}", room.name, room.chunkX, room.chunkZ);
        for (PlortStatueBlockEntity s : statues) {
            BlockPos p = s.getBlockPos();
            var face = s.getBlockState().getValue(PlortStatueBlock.FACING);
            int parts = 0, hollow = 0;
            Map<String, Integer> before = new TreeMap<>();
            for (BlockPos c : BlockPos.betweenClosed(p.offset(-1, 0, -1), p.offset(1, 2, 1))) {
                if (level.getBlockState(c).getBlock() instanceof PlortStatuePartBlock) parts++;
                if (c.getY() == p.getY() && !level.getBlockState(c.below()).isFaceSturdy(level, c.below(), net.minecraft.core.Direction.UP)) hollow++;
                for (int out = 2; out <= 5; out++) {
                    if (Math.abs((c.getX() - p.getX()) * face.getStepX() + (c.getZ() - p.getZ()) * face.getStepZ()) != 0) continue;
                    BlockState b = level.getBlockState(c.relative(face, out));
                    if (!b.isAir()) before.merge(out + " " + BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath(), 1, Integer::sum);
                }
            }
            PlortDoorBlockEntity door = doors.stream().filter(d -> d.getGateId().equals(s.getGateId())).findFirst().orElse(null);
            McSlimeMod.LOGGER.info("[OS] room={} species={} scale={} at {} facing={} parts={} nothingUnder={} before={} door={}", room.name, s.getRequiredSpecies(), s.getScale(),
                    p.toShortString(), face, parts, hollow, before, door == null ? "none" : door.getBlockPos().toShortString());
            Vec3 mid = Vec3.atBottomCenterOf(p).add(0, 1.4, 0);
            String name = "statue_" + room.name + "_" + s.getPartId() + "_" + p.getX();
            SHOTS.add(new Shot(name + "_front", before(level, mid, face.toYRot(), 1.45, 7), mid, null));
            if (door != null) {
                Vec3 both = mid.add(Vec3.atBottomCenterOf(door.getBlockPos()).add(0, 2.5, 0)).scale(0.5);
                SHOTS.add(new Shot(name + "_door", before(level, both, face.toYRot(), 0.3, 12), both, null));
                if (room.name.startsWith("door_")) for (int turn : new int[]{18, 62, 200}) {    // the whole building: from before it, from its side, from behind
                    double a = Math.toRadians(face.toYRot() + turn);
                    Vec3 foot = Vec3.atBottomCenterOf(door.getBlockPos()).add(-face.getStepX() * 5, 0, -face.getStepZ() * 5);
                    SHOTS.add(new Shot(name + "_site" + turn, foot.add(-Math.sin(a) * 36, 13, Math.cos(a) * 36), foot.add(0, 7, 0), null));
                }
            }
        }
    }

    /** The place furthest from {@code mid}, up to {@code out}, near the way {@code yaw} looks, with nothing between. */
    private static Vec3 before(ServerLevel level, Vec3 mid, float yaw, double from, double out) {
        Vec3 best = mid.add(0, 0.5, 0);
        double most = -1;
        for (int turn : new int[]{12, -12, 25, -25, 40, -40, 55, -55}) for (double up : new double[]{0.9, 2.0}) {
            double a = Math.toRadians(yaw + turn);
            Vec3 way = new Vec3(-Math.sin(a), 0, Math.cos(a));
            var hit = level.clip(new ClipContext(mid.add(way.scale(from + 0.4)).add(0, up * 0.4, 0), mid.add(way.scale(out)).add(0, up, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
            double d = hit.getLocation().distanceTo(mid) - Math.abs(turn) * 0.03;
            if (d > most) {
                most = d;
                best = hit.getLocation().subtract(way.scale(0.35));
            }
        }
        return best;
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
