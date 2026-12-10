package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.archkit.ArchRuins;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 夜間檢查 session：故事結構以外的世界生成物自動檢查（MCSLIME_CAPTURE_STAGE=night_audit，MCSLIME_CAPTURE_SEED=777）。
 * <p>
 * Picks a few sample areas in each island zone plus every zone's nearest arch-kit ruins, generates them and looks for
 * things that hang in the air: every block (plants, leaves, stone, fluids) that cannot be reached from the ground
 * through touching blocks. Each floating group is logged with its size, blocks and position, and the biggest ones get
 * a side and a top shot; every ruin gets a front, side and top shot. MCSLIME_AUDIT_TAG names the shots (before / after).
 */
final class NightAuditStage {
    private NightAuditStage() {}

    /** Half-size of a sample area (blocks). */
    private static final int HALF = 40;
    private static final int STEP = 200;

    private record Shot(String name, double x, double y, double z, double tx, double ty, double tz) {}

    /** One floating group: block count, the most common block, a block of it, and how far it hangs over the ground. */
    record Floater(String area, int size, String main, BlockPos at, int gap, String mix) {}

    /** Blocks that only the older (pre-terrain-kit) landmark features or stray vanilla features put on the islands. */
    private static final java.util.Set<String> MARKERS = java.util.Set.of(
            "minecraft:stripped_birch_log", "minecraft:amethyst_block", "minecraft:budding_amethyst", "minecraft:yellow_terracotta",
            "minecraft:calcite", "minecraft:magma_block", "minecraft:lava", "minecraft:mossy_cobblestone", "minecraft:spawner",
            "minecraft:infested_stone", "minecraft:birch_log", "minecraft:oak_log", "minecraft:smooth_quartz", "minecraft:red_sandstone",
            "minecraft:red_sand", "minecraft:packed_ice", "minecraft:blue_ice", "minecraft:obsidian", "minecraft:cobblestone");

    private static final java.util.Set<String> PHOTO_MARKERS = java.util.Set.of(
            "minecraft:stripped_birch_log", "minecraft:amethyst_block", "minecraft:yellow_terracotta",
            "minecraft:birch_log", "minecraft:smooth_quartz");

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static volatile boolean planned;
    private static int start = -1;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (t == 5) server.execute(() -> {
            var src = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(src, "gamemode spectator @a");
            server.getCommands().performPrefixedCommand(src, "weather clear");
            server.getCommands().performPrefixedCommand(src, "time set 6000");
            server.getCommands().performPrefixedCommand(src, "gamerule advance_time false");
        });
        if (t == 6) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        if (t == 30) server.execute(() -> {
            try {
                plan(server.overworld());
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[AUDIT] scan failed", e);
            }
            planned = true;
        });
        if (t < 400 || !planned) return;
        if (start < 0) start = t;   // the scan can outlast tick 400: count shots from when it is done
        int i = (t - start) / STEP, local = (t - start) % STEP;
        if (i >= SHOTS.size()) {
            if (local == 0) mc.stop();
            return;
        }
        Shot s = SHOTS.get(i);
        if (local == 0) aim(server, s.x, s.y, s.z, s.tx, s.ty, s.tz);
        String tag = System.getenv().getOrDefault("MCSLIME_AUDIT_TAG", "before");
        if (local == STEP - 20) {
            String file = "audit_" + tag + "_" + String.format("%02d", i + 1) + "_" + s.name + ".png";
            McSlimeMod.LOGGER.info("[AUDIT] shot {} at {} {} {} -> {} {} {}", file, (int) s.x, (int) s.y, (int) s.z, (int) s.tx, (int) s.ty, (int) s.tz);
            Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
        }
    }

    private static void aim(IntegratedServer server, double x, double y, double z, double tx, double ty, double tz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(ty - y, Math.hypot(tx - x, tz - z)));
        server.execute(() -> {
            if (server.getPlayerList().getPlayers().isEmpty()) return;
            ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(x, y, z);
            p.setYRot(yaw);
            p.setXRot(pitch);
            p.connection.teleport(x, y, z, yaw, pitch);
        });
    }

    private static void plan(ServerLevel lv) {
        long seed = lv.getSeed();
        McSlimeMod.LOGGER.info("[AUDIT] seed {}", seed);
        // sample areas: on a 96-block grid over the archipelago, the land points of each zone, three per zone spread out
        Map<TerrainKits.Zone, List<int[]>> land = new TreeMap<>();
        for (int x = -2300; x <= 2300; x += 96)
            for (int z = -2300; z <= 2300; z += 96) {
                TerrainKits.Zone zone = ArchipelagoTerrain.kitZone(x, z);
                if (zone == null) continue;
                int g = ArchipelagoTerrain.kitGround(x, z);
                if (g == Integer.MIN_VALUE || g < 64) continue;
                if (Math.hypot(x, z) < 90) continue;   // the spawn plateau is the story session's
                land.computeIfAbsent(zone, k -> new ArrayList<>()).add(new int[]{x, z});
            }
        List<Floater> all = new ArrayList<>();
        for (var e : land.entrySet()) {
            List<int[]> pts = e.getValue();
            McSlimeMod.LOGGER.info("[AUDIT] zone {}: {} land grid points", e.getKey(), pts.size());
            for (int k = 0; k < 3 && !pts.isEmpty(); k++) {
                int[] p = pts.get((int) ((k + 0.5) * pts.size() / 3));
                String name = e.getKey().name().toLowerCase(java.util.Locale.ROOT) + "_" + (k + 1);
                all.addAll(scan(lv, name, p[0], p[1]));
                int g = lv.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p[0], p[1]);
                SHOTS.add(new Shot(name + "_aerial", p[0] + 46.5, g + 34, p[1] + 46.5, p[0] + 0.5, g, p[1] + 0.5));
            }
        }
        // arch-kit ruins: the two nearest the middle of each zone (all kinds), front / side / top
        Map<TerrainKits.Zone, Integer> perZone = new TreeMap<>();
        List<ArchRuins.Site> sites = new ArrayList<>(ArchRuins.sitesAround(seed, 0, 0, 18));
        sites.sort(java.util.Comparator.comparingDouble(s -> Math.hypot(s.x() - 600, s.z() + 300)));
        for (ArchRuins.Site site : sites) {
            TerrainKits.Zone zone = ArchipelagoTerrain.kitZone(site.x(), site.z());
            if (zone == null || perZone.getOrDefault(zone, 0) >= 2) continue;
            perZone.merge(zone, 1, Integer::sum);
            String name = "ruin_" + zone.name().toLowerCase(java.util.Locale.ROOT) + "_" + site.kind().name().toLowerCase(java.util.Locale.ROOT);
            McSlimeMod.LOGGER.info("[AUDIT] ruin {} at {} {} {} front {} palette {}", name, site.x(), site.y(), site.z(), site.front(), site.palette().name());
            all.addAll(scan(lv, name, site.x(), site.z()));
            var fr = site.front();
            var sd = fr.getClockWise();
            double r = site.reach() + 12;
            SHOTS.add(new Shot(name + "_front", site.x() + 0.5 + fr.getStepX() * r + sd.getStepX() * r * 0.4, site.y() + 9,
                    site.z() + 0.5 + fr.getStepZ() * r + sd.getStepZ() * r * 0.4, site.x() + 0.5, site.y() + 1, site.z() + 0.5));
            SHOTS.add(new Shot(name + "_side", site.x() + 0.5 + sd.getStepX() * r, site.y() + 4, site.z() + 0.5 + sd.getStepZ() * r,
                    site.x() + 0.5, site.y() - 1, site.z() + 0.5));
            SHOTS.add(new Shot(name + "_top", site.x() + 0.5, site.y() + 48, site.z() + 0.5, site.x() + 0.6, site.y(), site.z() + 0.6));
        }
        // the floating groups: biggest first, at most two of a kind of block, ten in all
        all.sort((a, b) -> Integer.compare(b.size(), a.size()));
        Map<String, Integer> byMain = new TreeMap<>();
        Map<String, int[]> census = new TreeMap<>();
        for (Floater f : all) {
            int[] c = census.computeIfAbsent(f.main(), k -> new int[2]);
            c[0]++;
            c[1] += f.size();
        }
        census.forEach((k, v) -> McSlimeMod.LOGGER.info("[AUDIT] floating census {}: {} groups, {} blocks", k, v[0], v[1]));
        int shots = 0;
        for (Floater f : all) {
            McSlimeMod.LOGGER.info("[AUDIT] floater {} size {} main {} at {} gap {} mix {}", f.area(), f.size(), f.main(), f.at().toShortString(), f.gap(), f.mix());
            if (shots >= 10 || byMain.getOrDefault(f.main(), 0) >= 2) continue;
            byMain.merge(f.main(), 1, Integer::sum);
            shots++;
            BlockPos p = f.at();
            String tag = "float_" + f.main().replace("minecraft:", "").replace("mcslime:", "");
            SHOTS.add(new Shot(tag + "_side", p.getX() + 11.5, p.getY() + 3, p.getZ() + 7.5, p.getX() + 0.5, p.getY() - 1, p.getZ() + 0.5));
            SHOTS.add(new Shot(tag + "_top", p.getX() + 0.5, p.getY() + 22, p.getZ() + 4.5, p.getX() + 0.5, p.getY(), p.getZ() + 0.5));
        }
        // MCSLIME_AUDIT_REPLAY: a file of "name x y z tx ty tz" lines (an earlier run's shots) to shoot again, same angles
        String replay = System.getenv("MCSLIME_AUDIT_REPLAY");
        if (replay != null && !replay.isBlank()) {
            try {
                for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(replay.trim()))) {
                    String[] f = line.trim().split("\s+");
                    if (f.length != 7) continue;
                    SHOTS.add(new Shot("again_" + f[0], Double.parseDouble(f[1]) + 0.5, Double.parseDouble(f[2]), Double.parseDouble(f[3]) + 0.5,
                            Double.parseDouble(f[4]) + 0.5, Double.parseDouble(f[5]), Double.parseDouble(f[6]) + 0.5));
                }
            } catch (java.io.IOException e) {
                McSlimeMod.LOGGER.error("[AUDIT] replay list unreadable", e);
            }
        }
        McSlimeMod.LOGGER.info("[AUDIT] {} floating groups in all, {} shots planned", all.size(), SHOTS.size());
    }

    /** Generates the area around (cx, cz) and returns every group of blocks not joined to the ground. */
    static List<Floater> scan(ServerLevel lv, String area, int cx, int cz) {
        int x0 = cx - HALF, z0 = cz - HALF, w = 2 * HALF + 1;
        for (int x = x0 - 16; x <= x0 + w + 16; x += 16)
            for (int z = z0 - 16; z <= z0 + w + 16; z += 16) lv.getChunk(x >> 4, z >> 4);
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < w; dz++) {
                lo = Math.min(lo, lv.getHeight(Heightmap.Types.OCEAN_FLOOR, x0 + dx, z0 + dz));
                hi = Math.max(hi, lv.getHeight(Heightmap.Types.WORLD_SURFACE, x0 + dx, z0 + dz));
            }
        lo = Math.max(lv.getMinY() + 1, lo - 8);
        int h = hi - lo + 1;
        BitSet filled = new BitSet(w * w * h), reached = new BitSet(w * w * h);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        Map<String, Integer> markers = new TreeMap<>();
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < w; dz++)
                for (int y = 0; y < h; y++)
                {
                    BlockState st = lv.getBlockState(m.set(x0 + dx, lo + y, z0 + dz));
                    if (st.isAir() || st.is(net.minecraft.world.level.block.Blocks.LIGHT)) continue;   // hidden cave lights are meant to float
                    filled.set((y * w + dz) * w + dx);
                    String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
                    if (MARKERS.contains(id) && markers.merge(id, 1, Integer::sum) == 1 && PHOTO_MARKERS.contains(id) && y > 4) {
                        int ax = x0 + dx, ay = lo + y, az = z0 + dz;
                        SHOTS.add(new Shot("mark_" + area + "_" + id.substring(id.indexOf(':') + 1), ax + 14.5, ay + 8, az + 10.5, ax + 0.5, ay + 2, az + 0.5));
                    }
                }
        // the ground: the bottom layer and the area's sides (what lies past them is not known here)
        java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
        for (int i = filled.nextSetBit(0); i >= 0; i = filled.nextSetBit(i + 1)) {
            int dx = i % w, dz = (i / w) % w, y = i / (w * w);
            if (y == 0 || dx == 0 || dz == 0 || dx == w - 1 || dz == w - 1) {
                reached.set(i);
                q.add(i);
            }
        }
        flood(q, filled, reached, w, h);
        BitSet loose = (BitSet) filled.clone();
        loose.andNot(reached);
        List<Floater> out = new ArrayList<>();
        BitSet seen = new BitSet(w * w * h);
        for (int i = loose.nextSetBit(0); i >= 0; i = loose.nextSetBit(i + 1)) {
            if (seen.get(i)) continue;
            List<Integer> group = new ArrayList<>();
            q.add(i);
            seen.set(i);
            while (!q.isEmpty()) {
                int c = q.poll();
                group.add(c);
                for (int n : neighbours(c, w, h)) if (n >= 0 && loose.get(n) && !seen.get(n)) { seen.set(n); q.add(n); }
            }
            Map<String, Integer> kinds = new TreeMap<>();
            int best = group.getFirst(), lowest = Integer.MAX_VALUE;
            for (int c : group) {
                int dx = c % w, dz = (c / w) % w, y = c / (w * w);
                BlockState st = lv.getBlockState(m.set(x0 + dx, lo + y, z0 + dz));
                kinds.merge(BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), 1, Integer::sum);
                if (y < lowest) { lowest = y; best = c; }
            }
            String main = kinds.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
            int dx = best % w, dz = (best / w) % w, y = best / (w * w);
            BlockPos at = new BlockPos(x0 + dx, lo + y, z0 + dz);
            int gap = 0;
            while (gap < 40 && lv.getBlockState(m.set(at.getX(), at.getY() - gap - 1, at.getZ())).isAir()) gap++;
            out.add(new Floater(area, group.size(), main, at, gap, kinds.toString()));
        }
        McSlimeMod.LOGGER.info("[AUDIT] area {} centre {} {} y {}..{}: {} floating groups; markers {}", area, cx, cz, lo, hi, out.size(), markers);
        return out;
    }

    private static void flood(java.util.ArrayDeque<Integer> q, BitSet filled, BitSet reached, int w, int h) {
        while (!q.isEmpty()) {
            int c = q.poll();
            for (int n : neighbours(c, w, h)) if (n >= 0 && filled.get(n) && !reached.get(n)) { reached.set(n); q.add(n); }
        }
    }

    private static int[] neighbours(int c, int w, int h) {
        int dx = c % w, dz = (c / w) % w, y = c / (w * w);
        return new int[]{
                dx > 0 ? c - 1 : -1, dx < w - 1 ? c + 1 : -1,
                dz > 0 ? c - w : -1, dz < w - 1 ? c + w : -1,
                y > 0 ? c - w * w : -1, y < h - 1 ? c + w * w : -1};
    }
}
