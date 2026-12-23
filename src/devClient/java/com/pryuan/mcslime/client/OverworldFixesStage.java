package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.FruitingLeavesBlock;
import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.terrain.IceSculpture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * 主世界小修 session：四個生態域小修的改前改後鏡頭（MCSLIME_CAPTURE_STAGE=overworld_fixes，MCSLIME_CAPTURE_SEED=777）。
 * <p>
 * The first run (before) finds each subject in the real world and writes every camera to
 * {@code overworld_fixes_shots.txt} in the game folder. The next run (after) gets that file in MCSLIME_OWF_REPLAY and
 * shoots the same cameras again; things that only exist after the fix (hanging hives, cave icicles) are looked for in
 * both runs and named {@code new_*}. MCSLIME_OWF_TAG names the pictures (before / after), MCSLIME_OWF_ONLY is a
 * regular expression on the shot names.
 */
final class OverworldFixesStage {
    private OverworldFixesStage() {}

    /** Ticks for one shot: from high up a much wider land has to load. */
    private static int step(Shot s) {
        return s.name.startsWith("top_") ? 700 : 240;
    }

    private static int index;

    /** {@code lab}: in the Grey Labyrinth, else the overworld. */
    private record Shot(String name, boolean lab, double x, double y, double z, float yaw, float pitch) {}

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static volatile boolean planned;
    private static int start = -1;
    private static final List<Long> FRAMES = new ArrayList<>();   // nanoseconds from frame to frame
    private static boolean timing;
    private static long lastFrame;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            run(server, "gamemode spectator @a");
            run(server, "weather clear");
            run(server, "time set 6000");
            run(server, "gamerule advance_time false");
            run(server, "gamerule advance_weather false");
        });
        if (t == 6) {
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Pre e) -> {
                long now = System.nanoTime();
                if (timing && lastFrame != 0) FRAMES.add(now - lastFrame);
                lastFrame = now;
            });
        }
        if (t == 30) server.execute(() -> {
            try {
                plan(server);
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[OWF] plan failed", e);
            }
            planned = true;
        });
        if (t < 200 || !planned) return;
        if (start < 0) start = t;   // the search can outlast tick 200: count from when it is done
        if (index < SHOTS.size() && t - start >= step(SHOTS.get(index))) {
            start = t;
            index++;
        }
        if (index >= SHOTS.size()) {
            if (t == start) mc.stop();
            return;
        }
        Shot s = SHOTS.get(index);
        final int STEP = step(s), local = t - start;
        if (local == 0) {
            timing = false;
            FRAMES.clear();
            if (s.name.equals("ss_beam_open")) server.execute(() -> com.pryuan.mcslime.progression.ProgressionSavedData.get(server.overworld())
                    .unlockFlag(com.pryuan.mcslime.world.archipelago.PortalNetwork.BEAM_STARLIGHT_LABYRINTH));
        }
        if (local > 10 && mc.player != null) {   // a moved mouse turns the player: hold the camera
            mc.player.setYRot(s.yaw);
            mc.player.setXRot(s.pitch);
            mc.player.yRotO = s.yaw;
            mc.player.xRotO = s.pitch;
            mc.player.setYHeadRot(s.yaw);
        }
        if (local == STEP - 120) timing = true;   // five seconds of frames, once the chunks are in
        if (local == STEP - 21) {
            timing = false;
            long[] f = FRAMES.stream().mapToLong(Long::longValue).sorted().toArray();
            if (f.length > 0) McSlimeMod.LOGGER.info("[OWF] frames {} n {} mean {} ms p50 {} p95 {}", s.name, f.length,
                    String.format(Locale.ROOT, "%.2f", java.util.Arrays.stream(f).average().orElse(0) / 1e6),
                    String.format(Locale.ROOT, "%.2f", f[f.length / 2] / 1e6), String.format(Locale.ROOT, "%.2f", f[f.length * 95 / 100] / 1e6));
        }
        if (local == 0) server.execute(() -> run(server, s.name.endsWith("_night") ? "time set 18000" : "time set 6000"));   // the search is long: without this the last photos are at dusk
        if (local == 0) server.execute(() -> run(server, String.format(Locale.ROOT, "execute in %s run tp @a %.2f %.2f %.2f %.1f %.1f",
                s.lab ? "mcslime:grey_labyrinth" : "minecraft:overworld", s.x, s.y, s.z, s.yaw, s.pitch)));
        if (local == STEP - 20) {
            String file = "owf_" + System.getenv().getOrDefault("MCSLIME_OWF_TAG", "before") + "_" + s.name + ".png";
            McSlimeMod.LOGGER.info("[OWF] shot {} at {} {} {} yaw {} pitch {}", file, s.x, s.y, s.z, s.yaw, s.pitch);
            Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
        }
    }

    private static void run(IntegratedServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    // ------------------------------------------------------------------ the cameras

    private static void plan(IntegratedServer server) {
        String replay = System.getenv("MCSLIME_OWF_REPLAY");
        ServerLevel lv = server.overworld();
        if (replay != null && !replay.isBlank()) {
            read(Path.of(replay.trim()));
        } else if ("plan".equals(System.getenv("MCSLIME_OWF_SET"))) {   // the tree plan, the great tree by day and night, the Strand's gate
            plannedLand(lv);
            write(Path.of("overworld_plan_shots.txt"));
        } else if ("tree_.*".equals(System.getenv("MCSLIME_OWF_ONLY"))) {   // only the trees: no search for the rest
            trees(lv);
            write(Path.of("overworld_tree_shots.txt"));
        } else {
            view(lv, "rf_slope", -150, -150);
            oblique("ev_volcano", -1560, -980);
            view(lv, "ev_volcano_ground", -1560, -980);
            view(lv, "ev_north_seam", -900, -1350);
            view(lv, "ss_gold_north", 1100, 300);
            view(lv, "pb_snowfield", -260, -1640);
            fruitTree(lv);
            snowyTree(lv);
            ravineWall(lv);
            groundHive(lv);
            iceWave(lv);
            // sizes: a wild fruit tree, a pink bonsai, and a ring gate in the Strand's giant wall (gate 24: x 1058, z 1926)
            subject(lv, "size_fruit_tree", new int[][]{{-300, -300}, {250, 200}}, 5, s -> s.is(McSlimeBlocks.CUBERRY_LOG.get()), 18, 4);
            subject(lv, "size_bonsai", new int[][]{{-300, -300}, {-400, -400}}, 6, s -> s.is(McSlimeBlocks.RF_BONSAI_TREE.get()), 24, 6);
            int gy = top(lv, 1058, 1888);
            aim("size_ring_gate", false, 1058.5, gy + 3, 1880.5, 1058.5, gy + 12, 1919.5);
            // the Ember labyrinth gate at SR2's 70 % (EmberGate; its wall's face at z -736, the cave running south under the hill)
            aim("ember_gate_wall", false, -1808.5, 97.5, -758.5, -1799.5, 96, -736);
            aim("ember_gate_hill", false, -1840.5, 125, -760.5, -1799.5, 98, -700);
            aim("ember_gate_tunnel", false, -1799.5, 92.7, -730, -1799.5, 95, -696);
            aim("ember_gate_room", false, -1802.5, 95.7, -707, -1799.5, 96.5, -684);
            aim("ember_gate_hall", false, -1799.5, 95.7, -682, -1799.5, 94, -646);
            aim("ember_gate_platforms", false, -1789.5, 102, -678, -1805.5, 90, -648);
            aim("ember_gate_portal", false, -1799.5, 95.7, -649, -1799.5, 100, -630);
            trees(lv);
            beamDoor();
            iceCave();
            labyrinthGrass(server.getLevel(LabyrinthDimension.LEVEL));
            write(Path.of("overworld_fixes_shots.txt"));
        }
        // only there after the fix: looked for in every run, so the "before" log shows there were none
        if (!"plan".equals(System.getenv("MCSLIME_OWF_SET")) && !"tree_.*".equals(System.getenv("MCSLIME_OWF_ONLY"))) subject(lv, "new_hanging_hive", new int[][]{{820, 1320}, {1240, 900}, {1300, 900}, {1075, 1700}}, 5,
                s -> s.is(McSlimeBlocks.RESOURCE_NODE_HIVE.get()) && s.getValue(ResourceNodeBlock.HANGING), 6, -1);
        String only = System.getenv("MCSLIME_OWF_ONLY");
        if (only != null && !only.isBlank()) SHOTS.removeIf(s -> !s.name.matches(only.trim()));
        McSlimeMod.LOGGER.info("[OWF] {} shots planned", SHOTS.size());
    }

    private static int top(ServerLevel lv, int x, int z) {
        lv.getChunk(x >> 4, z >> 4);
        return lv.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Eye level just above the ground, looking north across the spot (the archipelago_terrain stage's "eye" shot). */
    private static void view(ServerLevel lv, String name, int x, int z) {
        int gy = 63;
        for (int dz = 24; dz <= 40; dz += 4) gy = Math.max(gy, top(lv, x, z + dz));
        SHOTS.add(new Shot(name, false, x + 0.5, gy + 3.0, z + 40.5, 180.0F, 6.0F));
    }

    private static void oblique(String name, int x, int z) {
        SHOTS.add(new Shot(name, false, x + 0.5, 125.0, z + 70.5, 180.0F, 28.0F));
    }

    private static void aim(String name, boolean lab, double x, double y, double z, double tx, double ty, double tz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - y - 1.62, Math.hypot(tx - x, tz - z)));   // the eye is 1.62 up
        SHOTS.add(new Shot(name, lab, x, y, z, yaw, pitch));
    }

    /** The first block that matches near one of the spots (chunk rings outwards), or null. */
    private static BlockPos find(ServerLevel lv, int[][] spots, int rings, Predicate<BlockState> what) {
        for (int[] s : spots) {
            for (int r = 0; r <= rings; r++) for (int cx = -r; cx <= r; cx++) for (int cz = -r; cz <= r; cz++) {
                if (Math.max(Math.abs(cx), Math.abs(cz)) != r) continue;
                var chunk = lv.getChunk((s[0] >> 4) + cx, (s[1] >> 4) + cz);
                for (int si = 0; si < chunk.getSectionsCount(); si++) {
                    var sec = chunk.getSection(si);
                    if (sec.hasOnlyAir() || !sec.maybeHas(what)) continue;
                    int y0 = chunk.getSectionYFromSectionIndex(si) << 4;
                    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                        if (what.test(sec.getBlockState(x, y, z)))
                            return new BlockPos(chunk.getPos().getMinBlockX() + x, y0 + y, chunk.getPos().getMinBlockZ() + z);
                    }
                }
            }
        }
        return null;
    }

    /** Looks at the found block from the side with the most open air, {@code dist} blocks off and {@code up} above it. */
    private static void subject(ServerLevel lv, String name, int[][] spots, int rings, Predicate<BlockState> what, int dist, double up) {
        BlockPos p = find(lv, spots, rings, what);
        McSlimeMod.LOGGER.info("[OWF] {} -> {}", name, p == null ? "none" : p.toShortString());
        if (p != null) lookAt(lv, name, p, dist, up);
    }

    private static void lookAt(ServerLevel lv, String name, BlockPos p, int dist, double up) {
        double best = -1, ba = 0;
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8;
            int open = 0;
            for (int d = 1; d <= dist; d++) {
                BlockPos q = BlockPos.containing(p.getX() + 0.5 + Math.cos(a) * d, p.getY() + 0.5 + up * d / dist, p.getZ() + 0.5 + Math.sin(a) * d);
                if (!lv.getBlockState(q).isSolidRender() && lv.getBlockState(q).getCollisionShape(lv, q).isEmpty()) open++;
                else if (d > 1) break;
            }
            if (open > best) { best = open; ba = a; }
        }
        aim(name, false, p.getX() + 0.5 + Math.cos(ba) * dist, p.getY() + up - 1.1, p.getZ() + 0.5 + Math.sin(ba) * dist, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
    }

    /** A Rainbow Fields fruit tree from the side, and from under its crown looking up. */
    private static void fruitTree(ServerLevel lv) {
        BlockPos p = find(lv, new int[][]{{0, -250}, {-150, -150}, {-300, -300}}, 5, s -> s.getBlock() instanceof FruitingLeavesBlock f && !f.isBush());
        if (p == null) { McSlimeMod.LOGGER.info("[OWF] no fruit tree"); return; }
        int n = 0, sx = 0, sy = 0, sz = 0, lo = p.getY();
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-5, -4, -5), p.offset(5, 7, 5))) {
            if (!(lv.getBlockState(q).getBlock() instanceof FruitingLeavesBlock)) continue;
            n++; sx += q.getX(); sy += q.getY(); sz += q.getZ();
            lo = Math.min(lo, q.getY());
        }
        BlockPos c = new BlockPos(Math.floorDiv(sx, n), Math.floorDiv(sy, n), Math.floorDiv(sz, n));
        McSlimeMod.LOGGER.info("[OWF] fruit tree crown {} ({} leaves)", c.toShortString(), n);
        lookAt(lv, "rf_fruit_tree_side", c, 8, 0.5);
        aim("rf_fruit_tree_under", false, c.getX() + 2.5, lo - 3.2, c.getZ() + 2.5, c.getX(), c.getY() + 0.5, c.getZ());
    }

    /** A Powderfall tree whose leaves carry snow layers. */
    private static void snowyTree(ServerLevel lv) {
        BlockPos p = null;
        search:
        for (int[] s : new int[][]{{-260, -1640}, {0, -1300}, {8, -1640}}) {
            for (int dx = -64; dx <= 64; dx += 1) for (int dz = -64; dz <= 64; dz += 1) {
                int x = s[0] + dx, z = s[1] + dz;
                lv.getChunk(x >> 4, z >> 4);
                BlockPos q = new BlockPos(x, lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
                if (lv.getBlockState(q).is(Blocks.SNOW) && lv.getBlockState(q.below()).is(McSlimeBlocks.CRIMSON_SPRUCE_LEAVES.get())) { p = q; break search; }
            }
        }
        McSlimeMod.LOGGER.info("[OWF] snowy tree -> {}", p == null ? "none" : p.toShortString());
        if (p != null) lookAt(lv, "pb_tree_snow", p, 11, 1.5);
    }

    /** Rainbow Fields' ravine: from its floor under the arch bridge, at the nearest high rock face. */
    private static void ravineWall(ServerLevel lv) {
        int x = -147, z = -100, y = top(lv, x, z), bx = x, bz = z, best = 0;
        for (int cx = -165; cx <= -129; cx += 4) for (int cz = -118; cz <= -82; cz += 4) for (int k = 0; k < 16; k++) for (int d = 8; d <= 22; d += 2) {
            int px = cx + (int) Math.round(Math.cos(k * Math.PI / 8) * d), pz = cz + (int) Math.round(Math.sin(k * Math.PI / 8) * d), cy = top(lv, cx, cz);
            int score = Math.min(16, top(lv, px, pz) - cy) * 4 - d;
            if (score <= best || !sees(lv, cx + 0.5, cz + 0.5, px + 0.5, cy + 6, pz + 0.5, d - 3)) continue;
            best = score; x = cx; z = cz; y = cy; bx = px; bz = pz;
        }
        aim("rf_ravine_wall", false, x + 0.5, y + 2, z + 0.5, bx + 0.5, y + 6, bz + 0.5);
    }

    /** Nothing for {@code dist} blocks from the eye of someone standing at x, z towards the target, nor round the head. */
    private static boolean sees(ServerLevel lv, double x, double z, double tx, double ty, double tz, double dist) {
        double y = top(lv, (int) x, (int) z) + 3.6, len = Math.sqrt((tx - x) * (tx - x) + (ty - y) * (ty - y) + (tz - z) * (tz - z));
        for (double spread : new double[]{0, -0.25, 0.25}) for (double d = 0; d < dist; d += 0.5) {
            double dx = (tx - x) / len, dz = (tz - z) / len;
            if (!lv.getBlockState(BlockPos.containing(x + (dx - dz * spread) * d, y + (ty - y) / len * d, z + (dz + dx * spread) * d)).isAir()) return false;
        }
        return true;
    }

    private static void groundHive(ServerLevel lv) {
        subject(lv, "ss_hive", new int[][]{{820, 1320}, {1240, 900}, {1300, 900}, {1075, 1700}}, 5,
                s -> s.is(McSlimeBlocks.RESOURCE_NODE_HIVE.get()) && !s.getValue(ResourceNodeBlock.HANGING), 6, 1.5);
    }

    /** The big ice wave from the ground east of it, whole and close up. */
    private static void iceWave(ServerLevel lv) {
        for (IceSculpture s : ArchipelagoTerrain.glacierSkyline()) {
            if (!s.name().equals("wave_arch")) continue;
            double mx = (s.minX + s.maxX) * 0.5, mz = (s.minZ + s.maxZ) * 0.5, mid = ArchipelagoTerrain.BASE_Y + (s.minY + s.maxY) * 0.5;
            McSlimeMod.LOGGER.info("[OWF] wave x {}..{} z {}..{}", s.minX, s.maxX, s.minZ, s.maxZ);
            double x = s.maxX + 45, z = mz + 20;
            search:
            for (int d = 45; d >= 25; d -= 5) for (int dz : new int[]{20, 10, 30, 0, 40, -10, -20, -30}) {   // a spot no tree or hill stands in front of
                if (!sees(lv, s.maxX + d, mz + dz, mx, mid, mz, d - 4)) continue;
                x = s.maxX + d;
                z = mz + dz;
                break search;
            }
            aim("pb_wave_whole", false, x, top(lv, (int) x, (int) z) + 2, z, mx, mid, mz);
            for (int side = -1; side <= 1; side += 2) {
                x = s.minX - 14;
                z = mz + side * 22;
                double g = top(lv, (int) x, (int) z) + 2;
                aim(side < 0 ? "pb_wave_back_north" : "pb_wave_back_south", false, x, g, z, mx - 6, g + 28, mz + side * 6);
            }
        }
    }

    /** The zones' trees from straight above and across, the great tree by day and night, both sides of the Strand's gate. */
    private static void plannedLand(ServerLevel lv) {
        String[] zone = {"rf", "ev", "ss", "pb"};
        int[][] at = {{-290, -250}, {-1130, -980}, {1200, 900}, {60, -1500}};
        for (int i = 0; i < 4; i++) {
            int g = top(lv, at[i][0], at[i][1]);
            SHOTS.add(new Shot("top_" + zone[i], false, at[i][0] + 0.5, g + 130, at[i][1] + 0.5, 180.0F, 90.0F));
            SHOTS.add(new Shot("over_" + zone[i], false, at[i][0] + 0.5, g + 42, at[i][1] + 60.5, 180.0F, 32.0F));
        }
        // the gate stands at x 1536..1567 with its wall at z 1576; its garden lies north of it
        int g = top(lv, 1552, 1540);
        SHOTS.add(new Shot("top_ss_gate", false, 1540.5, g + 110, 1530.5, 180.0F, 90.0F));
        aim("ss_gate_from_road", false, 1512.5, top(lv, 1512, 1516) + 5, 1516.5, 1552, g + 6, 1576);
        aim("ss_gate_from_above", false, 1535.5, g + 34, 1488.5, 1550, g + 4, 1560);
        aim("ss_gate_looking_out", false, 1552.5, g + 12, 1566.5, 1545, g, 1520);
        trees(lv);
        int gx = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.STARLIGHT_TREE_X, gz = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.STARLIGHT_TREE_Z;
        int gy = top(lv, gx + 26, gz + 10);
        aim("tree_ss_great_far_night", false, gx + 58, gy + 14, gz + 40, gx, gy + 24, gz);
        aim("tree_ss_great_under_night", false, gx + 26, gy + 1, gz + 10, gx, gy + 10, gz);
        aim("tree_ss_great_ground", false, gx - 30, gy + 9, gz + 24, gx - 6, gy, gz + 6);
        aim("tree_ss_great_ground_night", false, gx - 30, gy + 9, gz + 24, gx - 6, gy, gz + 6);
        aim("tree_ss_great_bark", false, gx + 15, gy + 3, gz + 17, gx + 5, gy + 5, gz + 5);
        beamDoor();
        iceWave(lv);
        ravineWall(lv);
    }

    /** Each kind of outdoor tree, looked for in its zone (seed 777); a "before" run replays the cameras written here. */
    private static void trees(ServerLevel lv) {
        tree(lv, "tree_rf_bonsai", McSlimeBlocks.RF_BONSAI_TREE.get(), new int[][]{{-290, -190}, {-300, -300}}, 13, 5);
        tree(lv, "tree_rf_cypress", McSlimeBlocks.RF_CYPRESS_TREE.get(), new int[][]{{-290, -190}, {-300, -300}}, 13, 6);
        tree(lv, "tree_ev_charwood", McSlimeBlocks.EV_CHARWOOD_TREE.get(), new int[][]{{-1260, -1080}}, 16, 7);
        tree(lv, "tree_ev_amber", McSlimeBlocks.EV_AMBER_TREE.get(), new int[][]{{-1000, -900}}, 14, 6);
        tree(lv, "tree_ev_palm", McSlimeBlocks.EV_PALM_TREE.get(), new int[][]{{-1200, -1095}}, 14, 6);
        tree(lv, "tree_ss_umbrella", McSlimeBlocks.SS_UMBRELLA_TREE.get(), new int[][]{{1200, 980}}, 15, 6);
        // the Strand's great tree: its trunk and crown from the marsh, and the shade under it (user, 2026-12-23: 下方太暗)
        int gx = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.STARLIGHT_TREE_X, gz = com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.STARLIGHT_TREE_Z;
        int gy = lv.getChunk(gx + 26 >> 4, gz + 10 >> 4).getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx + 26 & 15, gz + 10 & 15);
        aim("tree_ss_great", false, gx + 58, gy + 14, gz + 40, gx, gy + 24, gz);
        aim("tree_ss_great_under", false, gx + 26, gy + 1, gz + 10, gx, gy + 10, gz);
        tree(lv, "tree_ss_midday", McSlimeBlocks.SS_MIDDAY_TREE.get(), new int[][]{{1389, 1280}}, 26, 11);
        tree(lv, "tree_ss_mangrove", McSlimeBlocks.SS_MANGROVE_TREE.get(), new int[][]{{1240, 1024}}, 22, 9);
        tree(lv, "tree_pb_spruce", McSlimeBlocks.CRIMSON_SPRUCE_TREE.get(), new int[][]{{150, -1800}}, 15, 6);
        tree(lv, "tree_pb_magma_palm", McSlimeBlocks.MAGMA_PALM_TREE.get(), new int[][]{{0, -1450}}, 14, 5);
        tree(lv, "tree_pb_redwood", McSlimeBlocks.REDWOOD_TREE.get(), new int[][]{{150, -1800}}, 14, 6);
        tree(lv, "tree_pb_aurora_pine", McSlimeBlocks.AURORA_PINE_TREE.get(), new int[][]{{150, -1800}}, 15, 6);
    }

    /** The lowest wood of the tree with the clearest view round it, of up to a few chunks' trees; aims at half its height. */
    private static void tree(ServerLevel lv, String name, net.minecraft.world.level.block.Block wood, int[][] spots, int dist, int mid) {
        BlockPos best = null;
        double bestOpen = -1, bestAngle = 0;
        for (int[] s : spots) for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) {
            var chunk = lv.getChunk((s[0] >> 4) + cx, (s[1] >> 4) + cz);
            BlockPos p = null;
            for (int si = 0; si < chunk.getSectionsCount() && p == null; si++) {
                var sec = chunk.getSection(si);
                if (sec.hasOnlyAir() || !sec.maybeHas(b -> b.is(wood))) continue;
                int y0 = chunk.getSectionYFromSectionIndex(si) << 4;
                for (int i = 0; i < 4096 && p == null; i++)
                    if (sec.getBlockState(i & 15, i >> 8, i >> 4 & 15).is(wood))
                        p = new BlockPos(chunk.getPos().getMinBlockX() + (i & 15), y0 + (i >> 8), chunk.getPos().getMinBlockZ() + (i >> 4 & 15));
            }
            if (p == null) continue;
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 8, open = 0;
                for (int h = 1; h <= mid * 2; h += 3) for (double d = 6; d <= dist + 1; d++) {   // rays from the camera to the trunk, low to high
                    double f = d / dist;
                    BlockPos q = BlockPos.containing(p.getX() + 0.5 + Math.cos(a) * d, p.getY() + h + (mid - 1 - h) * f, p.getZ() + 0.5 + Math.sin(a) * d);
                    var st = lv.getBlockState(q);
                    if (!st.isAir() && !st.getCollisionShape(lv, q).isEmpty()) break;
                    open++;
                }
                if (open > bestOpen) { bestOpen = open; bestAngle = a; best = p; }
            }
        }
        McSlimeMod.LOGGER.info("[OWF] {} -> {}", name, best == null ? "none" : best.toShortString());
        if (best != null) aim(name, false, best.getX() + 0.5 + Math.cos(bestAngle) * dist, best.getY() + mid - 1 - 1.62, best.getZ() + 0.5 + Math.sin(bestAngle) * dist,
                best.getX() + 0.5, best.getY() + mid, best.getZ() + 0.5);
        if (best != null) close(lv, name, wood, best, bestAngle);
    }

    /** The same tree's bark from near, three of its log blocks stacked beside it; and a palm as in the user's picture and where its leaves grow. */
    private static void close(ServerLevel lv, String name, net.minecraft.world.level.block.Block wood, BlockPos p, double a) {
        double x = p.getX() + 0.5, z = p.getZ() + 0.5;
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(wood).getPath();
        var log = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(id.startsWith("ss_") ? "ss_mangrove_wood" : id.replace("_tree", "_log")));
        BlockPos side = BlockPos.containing(x + Math.cos(a + 1.0) * 2.4, p.getY(), z + Math.sin(a + 1.0) * 2.4);
        for (int i = 0; i < 4; i++) lv.setBlock(side.above(i), log.defaultBlockState(), 2);
        aim(name + "_bark", false, x + Math.cos(a) * 5, p.getY() + 3.2 - 1.62, z + Math.sin(a) * 5, x + Math.cos(a + 1.0), p.getY() + 2.2, z + Math.sin(a + 1.0));
        if (!id.endsWith("palm_tree")) return;
        aim(name + "_like_picture", false, x + Math.cos(a) * 17, p.getY() + 3 - 1.62, z + Math.sin(a) * 17, x, p.getY() + 5.5, z);
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-7, 1, -7), p.offset(7, 16, 7))) {
            var st = lv.getBlockState(q);
            if (!(st.getBlock() instanceof com.pryuan.mcslime.block.OutdoorTreeBlock t) || !t.holdsLeaves(st)) continue;
            aim(name + "_roots_below", false, q.getX() + 0.5 + Math.cos(a) * 3, q.getY() - 2.5 - 1.62, q.getZ() + 0.5 + Math.sin(a) * 3, q.getX() + 0.5, q.getY() + 0.8, q.getZ() + 0.5);
            aim(name + "_roots_above", false, q.getX() + 0.5 + Math.cos(a) * 3, q.getY() + 4.5 - 1.62, q.getZ() + 0.5 + Math.sin(a) * 3, q.getX() + 0.5, q.getY() + 0.8, q.getZ() + 0.5);
            return;
        }
    }

    /** The Strand's round beam door in its hall, shut, then open (StrandGate's cells, as ss_reshape's beam_hall). */
    private static void beamDoor() {
        double fy = ArchipelagoTerrain.RIFT_FLOOR_Y - 56;
        double[] cam = ArchipelagoTerrain.starlight().riftWorld(15.5 - 92, 41.5), p = ArchipelagoTerrain.starlight().riftWorld(15.5 - 115, 40.5);
        for (String n : new String[]{"ss_beam_shut", "ss_beam_open"}) aim(n, false, cam[0], fy + 21.7 - 1.62, cam[1], p[0], fy + 25, p[1]);
    }

    /** Inside a Powderfall ice cave: along its floor, and up at its roof. */
    private static void iceCave() {
        double[] c = ArchipelagoTerrain.powderfallIceCave();
        if (c == null) { McSlimeMod.LOGGER.info("[OWF] no ice cave"); return; }
        double x = c[0] + 0.5 - c[3] * 2, y = ArchipelagoTerrain.BASE_Y + c[1], z = c[2] + 0.5 - c[4] * 2;
        float yaw = (float) Math.toDegrees(Math.atan2(-c[3], c[4]));
        SHOTS.add(new Shot("pb_cave_along", false, x, y, z, yaw, -8.0F));
        SHOTS.add(new Shot("pb_cave_roof", false, x, y, z, yaw, -38.0F));
    }

    /** The Terrarium hill's stepped lawn in the Grey Labyrinth: the same grass block as Rainbow Fields. */
    private static void labyrinthGrass(ServerLevel lab) {
        if (lab == null) return;
        BlockPos best = null;
        int most = 0;
        // 9 x 9 windows over the Terrarium: the one with the most one-block grass steps in the open
        for (int x = 190; x <= 350; x += 8) for (int z = -310; z <= -140; z += 8) {
            int steps = 0;
            BlockPos at = null;
            for (int dx = 0; dx < 9; dx++) for (int dz = 0; dz < 9; dz++) {
                BlockPos g = new BlockPos(x + dx, top(lab, x + dx, z + dz) - 1, z + dz);
                if (!lab.getBlockState(g).is(McSlimeBlocks.RAINBOW_GRASS_BLOCK.get())) continue;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    if (lab.getBlockState(g.relative(d)).getCollisionShape(lab, g.relative(d)).isEmpty()) { steps++; at = g; }
                }
            }
            if (steps > most) { most = steps; best = at; }
        }
        McSlimeMod.LOGGER.info("[OWF] labyrinth grass steps {} at {}", most, best == null ? "none" : best.toShortString());
        if (best == null) return;
        double ba = 0, bs = -1;
        for (int k = 0; k < 16; k++) {   // from the open, lower side
            double a = k * Math.PI / 8;
            int open = 0;
            for (int d = 1; d <= 12; d++) {
                BlockPos q = BlockPos.containing(best.getX() + 0.5 + Math.cos(a) * d, best.getY() + 1.5 + d * 0.25, best.getZ() + 0.5 + Math.sin(a) * d);
                if (lab.getBlockState(q).getCollisionShape(lab, q).isEmpty()) open++; else break;
            }
            double s = open - 0.5 * (top(lab, best.getX() + (int) (Math.cos(a) * 8), best.getZ() + (int) (Math.sin(a) * 8)) - best.getY());
            if (s > bs) { bs = s; ba = a; }
        }
        aim("lab_grass_steps", true, best.getX() + 0.5 + Math.cos(ba) * 10, best.getY() + 2.5, best.getZ() + 0.5 + Math.sin(ba) * 10,
                best.getX() + 0.5, best.getY() + 0.5, best.getZ() + 0.5);
    }

    // ------------------------------------------------------------------ the camera list between the two runs

    private static void write(Path file) {
        List<String> out = new ArrayList<>();
        for (Shot s : SHOTS) out.add(String.format(Locale.ROOT, "%s %d %.2f %.2f %.2f %.1f %.1f", s.name, s.lab ? 1 : 0, s.x, s.y, s.z, s.yaw, s.pitch));
        try {
            Files.write(file, out);
        } catch (IOException e) {
            McSlimeMod.LOGGER.error("[OWF] camera list not written", e);
        }
    }

    private static void read(Path file) {
        try {
            for (String line : Files.readAllLines(file)) {
                String[] f = line.trim().split(" +");
                if (f.length == 7) SHOTS.add(new Shot(f[0], f[1].equals("1"), Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                        Double.parseDouble(f[4]), Float.parseFloat(f[5]), Float.parseFloat(f[6])));
            }
        } catch (IOException e) {
            McSlimeMod.LOGGER.error("[OWF] camera list unreadable", e);
        }
    }
}
