package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.FruitingLeavesBlock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Trees, leaves, wood and small plants (MCSLIME_CAPTURE_STAGE=tree_leaves, MCSLIME_CAPTURE_SEED=777).
 * <p>
 * MCSLIME_TL_PARTS, any of: wild (each wild leaf and flower where the world has most of it), show (a floor in the sky with every
 * tree, plank, sapling, loose leaves, shelf fungus and falling leaves), lab (the same leaves in the labyrinth), perf (frame times
 * at the wild spots), plan (what the file MCSLIME_TL_PLAN says, in the labyrinth: "place template x y z", "set x y z block[state]",
 * "stop name eye x y z at x y z ticks", ticks of timing or 0). MCSLIME_TL_TAG names the shots. MCSLIME_TL_SPOTS is a file: the first run writes the wild spots there and
 * later runs, of other builds too, go to the same ones. Blocks are asked for by name, so the file also runs on an older build.
 */
final class TreeLeavesStage {
    static final String STAGE = "tree_leaves";

    private TreeLeavesStage() {}

    private static final List<String> LEAVES = List.of("rf_cypress_leaves", "rf_bonsai_leaves", "ember_cypress_leaves", "ember_red_shrub", "crimson_spruce_leaves",
            "pb_spire_leaves", "pb_frost_shrub", "aurora_pine_leaves", "starlight_pink_leaves", "starlight_blue_leaves", "starlight_violet_leaves");
    private static final List<String> FLOWERS = List.of("aurora_flower", "pb_frost_flower", "starlight_glow_shroom_blue", "starlight_glow_shroom_pink", "star_bloom_flower",
            "ev_sun_daisy", "ev_ochre_poppy", "ev_teal_bell", "ember_spike_flower", "ss_spiral_shroom");
    private static final List<String> FRUIT = List.of("pogofruit", "mint_mango", "cuberry", "phase_lemon", "pomegranite", "prickle_pear", "polaricherry");
    private static final List<String> WILD = List.of("rf_cypress", "rf_bonsai", "ev_amber", "ev_charwood", "crimson_spruce", "redwood", "aurora_pine", "ss_mangrove", "ss_umbrella");
    private static final List<String> WOODS = List.of("rf_cypress", "rf_bonsai", "ev_amber", "ev_charwood", "ev_palm", "crimson_spruce", "redwood", "aurora_pine", "ss_mangrove",
            "ss_puffball", "pogofruit", "mint_mango", "cuberry", "phase_lemon", "pomegranite", "prickle_pear", "polaricherry");
    private static final String[] BIOMES = {"rainbow_fields", "ember_valley_basin", "ember_valley_volcano", "powderfall_bluffs", "starlight_strand_blue", "starlight_strand_pink"};
    private static final String OVERWORLD = "minecraft:overworld", LABYRINTH = "mcslime:grey_labyrinth";
    private static final int FLOOR = 230, REACH = 5;

    /** One stop: where the eye is, what it looks at, how many ticks to wait, and for how many to time the frames afterwards. */
    private record Stop(String name, String dim, Vec3 eye, Vec3 at, int settle, Runnable before, int measure) {}

    private record Spot(String name, Vec3 eye, Vec3 at) {}

    private static final List<Stop> STOPS = new ArrayList<>();
    private static final List<Long> FRAMES = new ArrayList<>();
    private static final String TAG = System.getenv().getOrDefault("MCSLIME_TL_TAG", "new");
    private static volatile boolean planned, timing;
    private static long lastFrame;
    private static int at = -1, since;

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        List<String> parts = Arrays.asList(System.getenv().getOrDefault("MCSLIME_TL_PARTS", "wild,show,lab").split(","));
        if (t == 5) {
            mc.options.renderDistance().set(12);
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> {
                long now = System.nanoTime();
                if (timing) FRAMES.add(now - lastFrame);
                lastFrame = now;
            });
            server.execute(() -> run(server, "gamemode spectator @a", "weather clear", "time set 6000", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "gamerule random_tick_speed 0"));
        }
        if (t == 30) server.execute(() -> {
            try {
                if (parts.contains("wild") || parts.contains("perf")) wild(server, parts);
                if (parts.contains("show")) show(server);
                if (parts.contains("lab")) labyrinth(server);
                if (parts.contains("plan")) plan(server);
            } catch (Throwable e) {
                McSlimeMod.LOGGER.error("[TL] plan failed", e);
            }
            planned = true;
        });
        if (t < 200 || !planned) return;
        if (at < 0 || since >= STOPS.get(at).settle + STOPS.get(at).measure + 5) {
            at++;
            since = 0;
            if (at >= STOPS.size()) {
                mc.stop();
                at = STOPS.size() - 1;
                since = Integer.MIN_VALUE;
                return;
            }
            Stop s = STOPS.get(at);
            double dx = s.at.x - s.eye.x, dy = s.at.y - s.eye.y, dz = s.at.z - s.eye.z;
            String go = String.format(Locale.ROOT, "execute in %s run tp @a %.2f %.2f %.2f %.1f %.1f", s.dim, s.eye.x, s.eye.y - 1.62, s.eye.z,
                    Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
            server.execute(() -> {
                if (s.before != null) s.before.run();
                run(server, go);
            });
            return;
        }
        if (since < 0) return;
        Stop s = STOPS.get(at);
        since++;
        if (since == s.settle) {
            String file = "tl_" + TAG + "_" + String.format("%02d", at) + "_" + s.name + ".png";
            Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
            FRAMES.clear();
        }
        if (s.measure > 0 && since == s.settle + 3) timing = true;
        if (s.measure > 0 && since == s.settle + s.measure) {
            timing = false;
            long[] f = FRAMES.stream().mapToLong(Long::longValue).sorted().toArray();
            double sum = Arrays.stream(f).sum() / 1e6;
            McSlimeMod.LOGGER.info(String.format(Locale.ROOT, "[TL] perf tag=%s spot=%s frames=%d mean=%.3f p50=%.3f p95=%.3f p99=%.3f fps=%.1f", TAG, s.name, f.length,
                    sum / f.length, f[f.length / 2] / 1e6, f[(int) (f.length * 0.95)] / 1e6, f[(int) (f.length * 0.99)] / 1e6, f.length / sum * 1000));
        }
    }

    private static void stop(String name, String dim, Vec3 eye, Vec3 at, int settle, Runnable before) {
        STOPS.add(new Stop(name, dim, eye, at, settle, before, 0));
    }

    // ------------------------------------------------------------------------------------------------ out in the world

    private static void wild(IntegratedServer server, List<String> parts) throws Exception {
        Path file = Path.of(System.getenv().getOrDefault("MCSLIME_TL_SPOTS", "tl_spots.txt"));
        List<Spot> spots = new ArrayList<>();
        if (Files.exists(file)) {
            for (String line : Files.readAllLines(file)) {
                String[] w = line.split(" ");
                double[] v = new double[6];
                for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(w[i + 1]);
                spots.add(new Spot(w[0], new Vec3(v[0], v[1], v[2]), new Vec3(v[3], v[4], v[5])));
            }
        } else {
            spots = find(server.overworld());
            StringBuilder out = new StringBuilder();
            for (Spot s : spots) out.append(String.format(Locale.ROOT, "%s %.2f %.2f %.2f %.2f %.2f %.2f%n", s.name, s.eye.x, s.eye.y, s.eye.z, s.at.x, s.at.y, s.at.z));
            Files.writeString(file, out);
        }
        if (parts.contains("wild")) for (Spot s : spots) stop("wild_" + s.name, OVERWORLD, s.eye, s.at, 260, null);
        // three rounds, so that a slow moment of the machine shows
        if (parts.contains("perf")) for (int round = 1; round <= 3; round++) for (Spot s : spots) {
            STOPS.add(new Stop("perf_" + s.name + "_" + round, OVERWORLD, s.eye, s.at, round == 1 ? 260 : 200,
                    () -> run(server, "tick unfreeze", "kill @e[type=!minecraft:player]", "tick freeze"), 160));
        }
    }

    /** Round one point of each island: the chunk with most of each leaf and flower, and a clear place to look at it from. */
    private static List<Spot> find(ServerLevel level) {
        record Best(int n, Vec3 mid) {}
        Map<String, Best> best = new HashMap<>();
        Map<Block, String> names = new HashMap<>();
        for (String n : LEAVES) names.put(block(n), n);
        for (String n : FLOWERS) names.put(block(n), n);
        names.remove(Blocks.AIR);
        for (String b : BIOMES) {
            var key = ResourceKey.create(Registries.BIOME, McSlimeMod.id(b));
            var found = level.findClosestBiome3d(h -> h.is(key), BlockPos.ZERO.atY(64), 6400, 32, 64);
            if (found == null) continue;
            int cx = found.getFirst().getX() >> 4, cz = found.getFirst().getZ() >> 4;
            for (int i = -REACH; i <= REACH; i++) for (int j = -REACH; j <= REACH; j++) {
                var chunk = level.getChunk(cx + i, cz + j);
                Map<String, double[]> here = new HashMap<>();
                for (int y = 40; y < 200; y++) {
                    if (chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) {
                        y |= 15;
                        continue;
                    }
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                        String n = names.get(chunk.getBlockState(new BlockPos(x, y, z)).getBlock());
                        if (n == null) continue;
                        double[] sum = here.computeIfAbsent(n, k -> new double[4]);
                        sum[0]++;
                        sum[1] += chunk.getPos().getMinBlockX() + x + 0.5;
                        sum[2] += y + 0.5;
                        sum[3] += chunk.getPos().getMinBlockZ() + z + 0.5;
                    }
                }
                here.forEach((n, s) -> {
                    Best was = best.get(n);
                    if (was == null || s[0] > was.n) best.put(n, new Best((int) s[0], new Vec3(s[1] / s[0], s[2] / s[0], s[3] / s[0])));
                });
            }
        }
        List<Spot> spots = new ArrayList<>();
        for (List<String> kind : List.of(LEAVES, FLOWERS)) for (String n : kind) {
            Best b = best.get(n);
            McSlimeMod.LOGGER.info("[TL] {}: {}", n, b);
            if (b != null) spots.add(new Spot(n, eye(level, b.mid, kind == LEAVES), b.mid));
        }
        return spots;
    }

    private static Vec3 eye(ServerLevel level, Vec3 mid, boolean tree) {
        Vec3 best = mid.add(tree ? 14 : 5, 5, 0);
        double clear = -1;
        for (double far : tree ? new double[] {17, 13, 22} : new double[] {5, 7}) for (double up : tree ? new double[] {-2, 2, 6, 12} : new double[] {2, 3.5}) for (int a = 0; a < 16; a++) {
            Vec3 e = mid.add(Math.cos(a * Math.PI / 8) * far, up, Math.sin(a * Math.PI / 8) * far);
            BlockPos p = BlockPos.containing(e);
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).isAir()) continue;
            BlockHitResult hit = level.clip(new ClipContext(e, mid, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty()));
            double seen = Math.min(1, hit.getLocation().distanceTo(e) / Math.max(1, far - (tree ? 6 : 1.5)));
            if (seen > clear + 0.02) {
                clear = seen;
                best = e;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------------------------------------ a floor in the sky

    private static void show(IntegratedServer server) {
        ServerLevel level = server.overworld();
        for (int x = -8; x <= 96; x++) for (int z = -16; z <= 72; z++) set(level, x, FLOOR - 1, z, Blocks.GRASS_BLOCK.defaultBlockState());
        Runnable day = () -> run(server, "time set 6000"), night = () -> run(server, "time set 18000");
        // fruit trees, 10 apart; behind them one crown at each of the four fruit stages
        for (int i = 0; i < FRUIT.size(); i++) {
            BlockPos p = new BlockPos(i * 10, FLOOR, 0);
            fruitTree(level, FRUIT.get(i), p, i);
            stop("fruit_" + FRUIT.get(i), OVERWORLD, new Vec3(i * 10 + 3.5, FLOOR + 2.6, 6.8), new Vec3(i * 10 + 0.5, FLOOR + 3.2, 0.5), i == 0 ? 260 : 40, null);
        }
        stop("fruit_row", OVERWORLD, new Vec3(30.5, FLOOR + 7, 28), new Vec3(30.5, FLOOR + 2, 0), 60, null);
        stop("fruit_row_night", OVERWORLD, new Vec3(30.5, FLOOR + 4, 16), new Vec3(30.5, FLOOR + 3, 0), 60, night);
        for (int age = 0; age < 4; age++) {
            BlockPos p = new BlockPos(age * 9 + 70, FLOOR, 0);
            fruitTree(level, "mint_mango", p, 3);
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-4, 0, -4), p.offset(4, 9, 4))) {
                BlockState s = level.getBlockState(q);
                if (s.hasProperty(FruitingLeavesBlock.AGE)) level.setBlock(q, s.setValue(FruitingLeavesBlock.AGE, age), 2);
            }
        }
        stop("fruit_stages", OVERWORLD, new Vec3(84, FLOOR + 3.2, 16), new Vec3(84, FLOOR + 3, 0), 60, day);
        // the wild trees as their saplings grow them, 14 apart
        for (int i = 0; i < WILD.size(); i++) {
            BlockPos p = new BlockPos(i * 11, FLOOR, 22);
            sapling(level, WILD.get(i), p, 7 + i);
            stop("tree_" + WILD.get(i), OVERWORLD, new Vec3(p.getX() + 6, FLOOR + 3.5, 36), new Vec3(p.getX() + 0.5, FLOOR + 5, 22.5), 40, null);
        }
        stop("trees_night", OVERWORLD, new Vec3(44, FLOOR + 8, 56), new Vec3(44, FLOOR + 4, 22), 60, night);
        // leaves put down by hand: one, a row of three, a hedge of twelve
        for (int i = 0; i < LEAVES.size() + 1; i++) {
            BlockState leaf = i < LEAVES.size() ? block(LEAVES.get(i)).defaultBlockState() : block("mint_mango_leaves").defaultBlockState();
            int x = i * 5;
            set(level, x, FLOOR, 44, leaf);
            for (int k = 0; k < 3; k++) set(level, x + k, FLOOR, 41, leaf);
            for (int k = 0; k < 12; k++) set(level, x + k % 3, FLOOR + k / 6, 37 + k / 3 % 2, leaf);
        }
        for (int i = 0; i < 3; i++) stop("loose_" + (i + 1), OVERWORLD, new Vec3(i * 20 + 11, FLOOR + 5, 53), new Vec3(i * 20 + 8.5, FLOOR, 41), 40, i == 0 ? day : null);
        // planks, stairs, slab, fence, gate of each wood
        for (int i = 0; i < WOODS.size(); i++) {
            int x = i % 9 * 6, z = 56 + i / 9 * 6;
            String w = WOODS.get(i);
            for (int k = 0; k < 4; k++) set(level, x + k % 2, FLOOR + k / 2, z, block(w + "_planks").defaultBlockState());
            set(level, x + 2, FLOOR, z, with(block(w + "_stairs").defaultBlockState(), "facing", "west"));
            set(level, x + 2, FLOOR + 1, z, block(w + "_slab").defaultBlockState());
            BlockState fence = block(w + "_fence").defaultBlockState();
            set(level, x + 3, FLOOR, z, with(fence, "east", "true"));
            set(level, x + 4, FLOOR, z, with(with(block(w + "_fence_gate").defaultBlockState(), "facing", "south"), "in_wall", "false"));
        }
        for (int i = 0; i < 3; i++) stop("wood_" + (i + 1), OVERWORLD, new Vec3(i * 18 + 9, FLOOR + 5.5, 70), new Vec3(i * 18 + 8, FLOOR, 58), 40, null);
        // saplings, flowers, shelf fungus
        List<String> saplings = new ArrayList<>(FRUIT);
        saplings.addAll(WILD);
        saplings.add("ev_palm");
        saplings.add("magma_palm");
        saplings.add("kookadoba");
        for (int i = 0; i < saplings.size(); i++) set(level, i * 2 + 60, FLOOR, 60, block(saplings.get(i) + "_sapling").defaultBlockState());
        for (int i = 0; i < 2; i++) stop("saplings_" + (i + 1), OVERWORLD, new Vec3(i * 19 + 69, FLOOR + 3, 67), new Vec3(i * 19 + 69, FLOOR, 60), 40, null);
        for (int i = 0; i < FLOWERS.size(); i++) for (int k = 0; k < 6; k++) set(level, i % 5 * 5 + 62 + k % 3, FLOOR, 44 + i / 5 * 5 + k / 3, block(FLOWERS.get(i)).defaultBlockState());
        for (int i = 0; i < 2; i++) stop("flowers_" + (i + 1), OVERWORLD, new Vec3(74, FLOOR + 3.2, 49 + i * 5), new Vec3(74, FLOOR, 44.5 + i * 5), 60, null);
        BlockState shelf = block("labyrinth_shelf_fungus").defaultBlockState();
        for (int y = 0; y < 3; y++) set(level, 90, FLOOR + y, 46, Blocks.STONE.defaultBlockState());
        for (Direction d : Direction.Plane.HORIZONTAL) set(level, 90 + d.getStepX(), FLOOR + 1, 46 + d.getStepZ(), with(shelf, "facing", d.getName()));
        for (Direction d : Direction.Plane.HORIZONTAL) stop("shelf_" + d.getName(), OVERWORLD, new Vec3(90.5 + d.getStepX() * 2.6 + 0.8, FLOOR + 2.1, 46.5 + d.getStepZ() * 2.6 + 0.8),
                new Vec3(90.5 + d.getStepX() * 0.6, FLOOR + 1.4, 46.5 + d.getStepZ() * 0.6), 40, null);
        // a trunk cut away: the leaves fall
        BlockPos cut = new BlockPos(40, FLOOR, -11);
        sapling(level, "rf_bonsai", cut, 2);
        Vec3 eye = new Vec3(48, FLOOR + 4, -1), look = new Vec3(40.5, FLOOR + 3, -10.5);
        stop("fall_0_before", OVERWORLD, eye, look, 60, null);
        stop("fall_1_cut", OVERWORLD, eye, look, 30, () -> {
            for (BlockPos q : BlockPos.betweenClosed(cut.offset(-8, 0, -5), cut.offset(8, 14, 5)))
                if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(q).getBlock()).getPath().equals("rf_bonsai_tree")) level.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
            run(server, "gamerule random_tick_speed 60");
        });
        for (int i = 2; i < 6; i++) stop("fall_" + i, OVERWORLD, eye, look, 60, null);
        stop("fall_end", OVERWORLD, eye, look, 40, () -> run(server, "gamerule random_tick_speed 0"));
    }

    // ------------------------------------------------------------------------------------------------ the labyrinth

    private static void labyrinth(IntegratedServer server) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, McSlimeMod.id("grey_labyrinth")));
        if (level == null) return;
        int x0 = 4000, z0 = 4000, y0 = 150;
        for (int x = -4; x <= 60; x++) for (int z = -12; z <= 8; z++) set(level, x0 + x, y0 - 1, z0 + z, Blocks.STONE.defaultBlockState());
        for (int i = 0; i < LEAVES.size(); i++) {
            BlockState leaf = block(LEAVES.get(i)).defaultBlockState();
            for (int k = 0; k < 27; k++) if (k != 0 && k != 26) set(level, x0 + i * 5 + k % 3, y0 + k / 9, z0 - 4 + k / 3 % 3, leaf);
            set(level, x0 + i * 5 + 1, y0, z0 + 3, leaf);
        }
        for (int i = 0; i < 3; i++) stop("lab_" + (i + 1), LABYRINTH, new Vec3(x0 + i * 20 + 9, y0 + 5, z0 + 11), new Vec3(x0 + i * 20 + 8, y0 + 0.5, z0 - 2), i == 0 ? 300 : 40, null);
    }

    /** Buildings and trees put down away from the labyrinth itself, so that a building's new trees can be seen before they are in its file. */
    private static void plan(IntegratedServer server) throws Exception {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, McSlimeMod.id("grey_labyrinth")));
        int set = 0;
        for (String line : Files.readAllLines(Path.of(System.getenv("MCSLIME_TL_PLAN")))) {
            String[] w = line.split(" ");
            if (w[0].equals("place")) {
                BlockPos p = new BlockPos(Integer.parseInt(w[2]), Integer.parseInt(w[3]), Integer.parseInt(w[4]));
                var building = server.getStructureTemplateManager().get(net.minecraft.resources.Identifier.parse(w[1])).orElseThrow();
                building.placeInWorld(level, p, p, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true),
                        RandomSource.create(1), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                McSlimeMod.LOGGER.info("[TL] {} at {}, {}", w[1], p, building.getSize());
            } else if (w[0].equals("set")) {
                set(level, Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]),
                        net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, w[4], false).blockState());
                set++;
            } else if (w[0].equals("stop")) {
                double[] v = new double[6];
                for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(w[i + 2]);
                STOPS.add(new Stop(w[1], LABYRINTH, new Vec3(v[0], v[1], v[2]), new Vec3(v[3], v[4], v[5]), STOPS.isEmpty() ? 500 : 120, null, Integer.parseInt(w[8])));
            }
        }
        McSlimeMod.LOGGER.info("[TL] plan: {} blocks set, {} stops", set, STOPS.size());
    }

    // ------------------------------------------------------------------------------------------------ small things

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(McSlimeMod.id(name)).orElse(Blocks.AIR);
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static BlockState with(BlockState state, String property, String value) {
        for (Property<?> p : state.getProperties()) if (p.getName().equals(property)) return with(state, p, value);
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    private static void fruitTree(ServerLevel level, String name, BlockPos foot, int seed) {
        if (block(name + "_sapling") instanceof FruitTreeSaplingBlock s) s.growTree(level, foot, RandomSource.create(seed));
    }

    private static void sapling(ServerLevel level, String name, BlockPos foot, int seed) {
        BlockState s = block(name + "_sapling").defaultBlockState();
        if (!(s.getBlock() instanceof BonemealableBlock grows)) return;
        set(level, foot.getX(), foot.getY(), foot.getZ(), s);
        grows.performBonemeal(level, RandomSource.create(seed), foot, s, null);
    }

    private static void run(IntegratedServer server, String... commands) {
        for (String c : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
    }
}
