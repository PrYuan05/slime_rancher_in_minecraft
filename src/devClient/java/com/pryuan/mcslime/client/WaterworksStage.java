package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.PortalSwitchFlow;
import com.pryuan.mcslime.block.ShadowPlortCollectorBlock;
import com.pryuan.mcslime.block.ShadowPlortCollectorBlockEntity;
import com.pryuan.mcslime.block.UnstableWallBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The three Waterworks buildings of scripts/sr2/ww_*_70.py together, before they go into the map (waterworks session 2026-12-23,
 * MCSLIME_CAPTURE_STAGE=waterworks_70): corridor, outer courtyard and main courtyard side by side as in SR2, far out in the labyrinth.
 * <ol>
 * <li>places the structure files and lets all their water flow: which blocks fell off, and is there water outside the pools?</li>
 * <li>adds the mechanisms and the falling water, waits for the light and works it out once more to see whether anything changes;</li>
 * <li>pictures of each building (a second one from 4 cm aside where faces could flicker);</li>
 * <li>works each mechanism; then a player in survival walks from place to place, climbs out of each pool and rides each geyser.</li>
 * </ol>
 * The mechanisms come from structures that are not in the repo. Make them first, for corridor, strand and courtyard:
 * {@code python -I scripts/sr2/ww_corridor_70.py --with-mechs=src/main/resources/data/mcslime/structure/sr2_bld/ww_corridor_preview.nbt}.
 * {@code MCSLIME_WW_ONLY} (place,shoot,devices,walk,swim,fly) runs only those parts. Positions are the "mod" ones of the buildings' lists.
 * {@code MCSLIME_WW_PICK} (a pattern) keeps only the pictures, mechanisms and walks whose name holds it.
 * Every result is a log line with {@code [Waterworks] RESULT}.
 */
final class WaterworksStage {
    static final String STAGE = "waterworks_70";
    private static final String ONLY = System.getenv("MCSLIME_WW_ONLY");
    /** A pattern: only the pictures, mechanisms and walks whose name holds it. */
    private static final String PICK = System.getenv("MCSLIME_WW_PICK");

    /** Where the lists' 0, 0 stands in the world: whole chunks, far from the map. */
    private static final int DX = 3520, DZ = 2880;
    private static final int X0 = -336, X1 = -113, Y0 = 36, Y1 = 128, Z0 = 48, Z1 = 287;
    private static final int NX = X1 - X0 + 1, NY = Y1 - Y0 + 1, NZ = Z1 - Z0 + 1, UP = NX * NZ;

    private record Building(String name, int x, int y, int z) {
        BlockPos at() { return new BlockPos(x + DX, y, z + DZ); }
    }

    private static final List<Building> BUILDINGS = List.of(new Building("ww_corridor", -304, 69, 165), new Building("ww_strand", -325, 36, 61),
            new Building("ww_courtyard", -192, 43, 185));

    private record Shot(String name, double ex, double ey, double ez, double x, double y, double z, boolean twice) {}

    /** The same places as the offline pictures and SR2's model (vertical field of view 75). */
    private static final List<Shot> SHOTS = List.of(
            new Shot("1_corridor_out", -318, 112, 262, -255, 80, 215, false), new Shot("1_corridor_bell", -266.4, 78.7, 228.5, -282, 80, 228.5, true),
            new Shot("1_corridor_quarter", -274.2, 75.7, 192.8, -264, 78, 184, false), new Shot("1_corridor_hall", -218.5, 83.7, 228, -190, 87, 228, true),
            new Shot("2_strand_out", -215, 135, 185, -284, 85, 113, false), new Shot("2_strand_arch", -280, 93, 96, -276.5, 95, 88, true),
            new Shot("2_strand_wide", -276.5, 93.7, 88.5, -283, 87, 125, false), new Shot("2_strand_door", -283.5, 82.7, 139, -283.5, 82.5, 163, true),
            new Shot("2_strand_dish", -283.5, 97, 121, -283.5, 85, 104, true),
            new Shot("3_court_out", -105, 135, 290, -155, 85, 228, false), new Shot("3_court_coral", -176, 85.7, 228.5, -160, 91, 228.5, true),
            new Shot("3_court_east", -148, 85.7, 228.5, -170, 92, 228.5, false), new Shot("3_court_eave", -160, 85.7, 247, -151.5, 88, 264, true),
            new Shot("3_court_arch", -175, 61.5, 228.5, -187, 61.5, 228, true),
            // close by: the foot of a pipe, and two places where a single block stuck out
            new Shot("4_pipe_foot", -270, 76, 191.5, -272, 75.3, 188, true), new Shot("4_sand", -277, 90, 91.5, -270, 88, 96, false), new Shot("4_relay", -133, 108, 230.5, -135, 103, 225, true), new Shot("4_pier", -162, 85.7, 239, -157, 85, 242.5, false),
            // what SR2 does not have: the shelf beside the dish's geyser, the small geyser half way up the round shaft from below and from above
            new Shot("4_shelf", -277.5, 80, 127, -284, 75, 118, true), new Shot("4_relay_below", -136.5, 86.7, 231.5, -134.5, 101, 226.5, false),
            new Shot("4_relay_above", -135.5, 116.5, 231.5, -134.5, 103, 225.5, false),
            // the Sanctuary's door with its wall still standing: from the court and from behind
            new Shot("5_door_court", -179.5, 60.7, 228, -187, 62, 228, true), new Shot("5_door_back", -196, 60.7, 228, -190, 62, 228, true),
            // the pipe that comes down into the sea, from over the water and from in it
            new Shot("5_sea_pipe", -167.5, 52.3, 232.5, -162, 49.8, 236.5, true), new Shot("5_sea_pipe_under", -166.5, 49.2, 233.2, -162.5, 48.8, 236.5, true));

    /** Once the unstable walls are gone: the same door open, from both sides, looking up, and close to the arch's thin ends. */
    private static final List<Shot> OPENED = List.of(
            new Shot("6_door_court", -179.5, 60.7, 228, -187, 62, 228, true), new Shot("6_door_back", -196, 60.7, 228, -190, 62, 228, true),
            new Shot("6_door_up", -184.6, 60.7, 229.2, -188.4, 64.6, 226.4, true), new Shot("6_door_under", -188.5, 60.7, 228.6, -187.2, 64.4, 226.6, true),
            new Shot("6_door_top_end", -185, 63.2, 228, -187, 64.8, 228, true), new Shot("6_door_side_end", -184.8, 62.6, 228.4, -187, 62.6, 230.9, true));

    /** A mechanism: seen from the shot before and after; {@code work} sets it off, {@code done} says what became of it (null: it worked). */
    private record Device(Shot shot, Consumer<ServerLevel> work, Function<ServerLevel, String> done) {}

    private static final List<Device> DEVICES = List.of(
            wall("wall_1", new Shot("wall_1", -258.2, 78.7, 228.5, -264, 78.5, 228.5, false), new BlockPos(-265, 77, 227), new BlockPos(-264, 79, 229), new BlockPos(-262, 77, 226)),
            wall("wall_2", new Shot("wall_2", -179, 60.7, 228, -188, 61.8, 228, false), new BlockPos(-188, 59, 225), new BlockPos(-188, 64, 230), new BlockPos(-189, 59, 225)),
            new Device(new Shot("gate", -261.2, 78.7, 228.6, -250, 79.8, 228, false), lv -> LabyrinthCopperGateBlock.open(lv, world(-256, 77, 229)), lv -> {
                BlockState s = lv.getBlockState(world(-256, 77, 229));
                return s.getBlock() instanceof LabyrinthCopperGateBlock && s.getValue(LabyrinthCopperGateBlock.GATE) == LabyrinthCopperGateBlock.Gate.OPEN ? null : s.toString();
            }),
            new Device(new Shot("button", -163, 102.7, 254, -164.5, 101.5, 257.5, false), lv -> PortalSwitchFlow.press(lv, world(-165, 101, 257)), lv -> {
                BlockState s = lv.getBlockState(world(-165, 101, 257));
                return s.getBlock() instanceof PortalSwitchBlock && s.getValue(PortalSwitchBlock.ACTIVE) ? null : s.toString();
            }),
            collector("collector_1", new Shot("collector_1", -313, 89.6, 143, -321, 88.5, 145.5, false), -321, 88, 145),
            collector("collector_2", new Shot("collector_2", -156.5, 87, 231, -152.5, 81.5, 228.5, false), -153, 81, 228));

    /** Opened as in the game: a Nullifier is put down beside it, and every block between {@code low} and {@code high} has to open. */
    private static Device wall(String name, Shot shot, BlockPos low, BlockPos high, BlockPos nullifier) {
        BlockPos put = nullifier.offset(DX, 0, DZ);
        return new Device(shot, lv -> lv.setBlockAndUpdate(put, McSlimeBlocks.NULLIFIER.get().defaultBlockState()), lv -> {
            int all = 0, open = 0;
            for (BlockPos p : BlockPos.betweenClosed(low.offset(DX, 0, DZ), high.offset(DX, 0, DZ))) {
                BlockState s = lv.getBlockState(p);
                all++;
                if (s.getBlock() instanceof UnstableWallBlock && s.getValue(UnstableWallBlock.OPEN)) open++;
            }
            say("{}: {} of {} blocks open", name, open, all);
            return open == all ? null : open + " of " + all + " blocks open, at the Nullifier " + lv.getBlockState(put);
        });
    }

    private static Device collector(String name, Shot shot, int x, int y, int z) {
        BlockPos at = world(x, y, z);
        return new Device(shot, lv -> {
            if (!(lv.getBlockEntity(at) instanceof ShadowPlortCollectorBlockEntity box)) return;
            box.configure("test:waterworks_" + name, 10, "item:minecraft:diamond*3");
            box.deposit(lv, 10);
        }, lv -> {
            BlockState s = lv.getBlockState(at);
            return s.getBlock() instanceof ShadowPlortCollectorBlock && s.getValue(ShadowPlortCollectorBlock.CLAIMED) ? null : s.toString();
        });
    }

    /** A walk between two places, each the nearest spot to stand on; with {@code swim} the way may cross water. */
    private record Leg(String name, BlockPos from, BlockPos to, boolean swim) {
        Leg(String name, BlockPos from, BlockPos to) { this(name, from, to, false); }
    }

    private static final BlockPos HALL = new BlockPos(-200, 82, 228), LEDGE = new BlockPos(-177, 59, 214), PLATFORM = new BlockPos(-284, 81, 140), COURT = new BlockPos(-176, 84, 243);

    private static final List<Leg> LEGS = List.of(new Leg("hall_to_bell", HALL, new BlockPos(-270, 77, 228)), new Leg("bell_to_strand", new BlockPos(-270, 77, 228), PLATFORM),
            new Leg("strand_to_court", PLATFORM, COURT), new Leg("court_to_door5", COURT, new BlockPos(-167, 85, 191)), new Leg("court_to_door6", COURT, new BlockPos(-153, 86, 262)),
            new Leg("court_to_door7", COURT, new BlockPos(-133, 84, 244)), new Leg("court_to_well", COURT, new BlockPos(-141, 84, 228)),
            new Leg("ledge_to_sanctuary", LEDGE, new BlockPos(-190, 59, 228)), new Leg("ledge_to_geyser", LEDGE, new BlockPos(-153, 65, 212), true),
            new Leg("upstairs", new BlockPos(-176, 101, 262), new BlockPos(-132, 101, 261)), new Leg("dish_to_portal", new BlockPos(-284, 86, 96), new BlockPos(-272, 93, 76)));

    /** A water cell of each pool to fall into. */
    private static final Map<String, BlockPos> POOLS = Collections.unmodifiableMap(new java.util.LinkedHashMap<>(Map.of("quarter", new BlockPos(-274, 73, 182), "bell", new BlockPos(-287, 76, 226),
            "trough", new BlockPos(-212, 81, 223), "dish", new BlockPos(-290, 85, 108), "balcony", new BlockPos(-289, 87, 161), "coral", new BlockPos(-174, 83, 226),
            "north_east", new BlockPos(-154, 83, 202), "lower", new BlockPos(-159, 63, 213), "sea", new BlockPos(-172, 50, 232))));

    /** A geyser and where to steer, sprinting or walking, from the middle of it. The round shaft takes two: a big one to the shelf, a small one to the room. */
    private record Flight(String name, BlockPos vent, BlockPos to, boolean sprint) {}

    private static final List<Flight> FLIGHTS = java.util.stream.Stream.of(true, false).flatMap(sprint -> java.util.stream.Stream.of(
            new Flight("under_dish", new BlockPos(-284, 74, 122), new BlockPos(-284, 87, 113), sprint), new Flight("platform", new BlockPos(-284, 64, 132), new BlockPos(-284, 81, 139), sprint),
            new Flight("platform_to_dish_vent", new BlockPos(-284, 64, 132), new BlockPos(-284, 75, 124), sprint), new Flight("north_west", new BlockPos(-298, 96, 96), new BlockPos(-291, 87, 101), sprint),
            new Flight("west_ledge", new BlockPos(-312, 63, 110), new BlockPos(-307, 78, 111), sprint), new Flight("lower_to_court", new BlockPos(-153, 64, 212), new BlockPos(-157, 86, 210), sprint),
            new Flight("round_well", new BlockPos(-136, 84, 228), new BlockPos(-132, 103, 226), sprint), new Flight("round_well_relay", new BlockPos(-135, 103, 225), new BlockPos(-128, 122, 226), sprint),
            new Flight("round_well_out", new BlockPos(-136, 84, 228), new BlockPos(-141, 84, 228), sprint),
            // misses: straight up and down again, and short of the dish on the way down
            new Flight("north_west_miss", new BlockPos(-298, 96, 96), sprint ? new BlockPos(-298, 97, 96) : new BlockPos(-292, 54, 98), sprint),
            // north at once: against the dish from below, down on the shelf beside the mouth
            new Flight("dish_miss", new BlockPos(-284, 74, 122), new BlockPos(-284, 75, 117), sprint))).toList();

    private enum Phase { PLACE, SHOOT, DEVICES, OPENED, SURVEY, WALK, SWIM, FLY, DONE }

    private static Phase phase = Phase.PLACE;
    private static int since, step, next, still, until, stuck;
    private static volatile boolean busy;
    private static volatile String failed;
    private static byte[] cells;                    // 1 a body can be here, 2 feet can stand here, 4 water
    private static int[] before;
    private static final Map<String, List<BlockPos>> PATHS = new HashMap<>();
    private static final Map<BlockPos, BlockState> MEANT = new HashMap<>();
    private static final Map<BlockPos, Integer> LIGHT = new HashMap<>();

    private WaterworksStage() {}

    private static BlockPos world(int x, int y, int z) { return new BlockPos(x + DX, y, z + DZ); }

    private static void say(String line, Object... args) { McSlimeMod.LOGGER.info("[Waterworks] " + line, args); }

    private static String fmt(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    private static ServerLevel level(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void command(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void go(Phase to) {
        phase = to;
        since = step = 0;
        say("{}", to);
    }

    private static <T> List<T> picked(List<T> all, Function<T, String> name) {
        return PICK == null || PICK.isBlank() ? all : all.stream().filter(e -> java.util.regex.Pattern.compile(PICK.trim()).matcher(name.apply(e)).find()).toList();
    }

    private static boolean wanted(String part) { return ONLY == null || ONLY.isBlank() || Arrays.asList(ONLY.trim().split(",")).contains(part); }

    /** Runs {@code job} on the server and waits for it and then for {@code after} game ticks. */
    private static void run(IntegratedServer server, int after, Consumer<ServerLevel> job) {
        busy = true;
        server.execute(() -> {
            try {
                job.accept(level(server));
            } catch (RuntimeException e) {
                McSlimeMod.LOGGER.error("[Waterworks] a job failed", e);
                failed = e.toString();
            }
            until = server.getTickCount() + after;
            busy = false;
        });
    }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (mc.player == null || t < 40 || busy || server.getTickCount() < until) return;
        if (failed != null && phase != Phase.DONE) { say("RESULT failed {}", failed); go(Phase.DONE); }
        int n = since++;
        switch (phase) {
            case PLACE -> place(mc, server);
            case SHOOT -> {
                int i = n / 100, local = n % 100;
                List<Shot> shots = picked(SHOTS, Shot::name);
                if (!wanted("shoot") || i >= shots.size()) { go(Phase.DEVICES); break; }
                shoot(mc, server, shots.get(i), local);
            }
            case DEVICES -> {
                int i = n / 160, local = n % 160;
                List<Device> devices = picked(DEVICES, d -> d.shot.name);
                if (!wanted("devices") || i >= devices.size()) { go(Phase.OPENED); break; }
                device(mc, server, devices.get(i), local);
            }
            case OPENED -> {
                int i = n / 100, local = n % 100;
                List<Shot> shots = picked(OPENED, Shot::name);
                if (!wanted("shoot") || !wanted("devices") || i >= shots.size()) { go(Phase.SURVEY); break; }
                shoot(mc, server, shots.get(i), local);
            }
            case SURVEY -> {
                if (n == 0) run(server, 5, WaterworksStage::survey);
                else go(Phase.WALK);
            }
            case WALK -> {
                List<Leg> legs = picked(LEGS, Leg::name);
                if (!wanted("walk") || step >= legs.size()) { go(Phase.SWIM); break; }
                foot(mc, server, "walk_" + legs.get(step).name, n);
            }
            case SWIM -> {
                List<String> names = POOLS.keySet().stream().sorted().toList();
                if (!wanted("swim") || step >= names.size()) { go(Phase.FLY); break; }
                foot(mc, server, "swim_" + names.get(step), n);
            }
            case FLY -> {
                int i = n / 150, local = n % 150;
                if (!wanted("fly") || i >= FLIGHTS.size()) { go(Phase.DONE); break; }
                fly(mc, server, FLIGHTS.get(i), local);
            }
            case DONE -> {
                if (n == 0) { keys(mc, false, false, false); say("RESULT finished {}", failed == null ? "yes" : "NO"); }
                if (n == 10) mc.stop();
            }
        }
    }

    // ------------------------------------------------------------------ the buildings

    private static void place(Minecraft mc, IntegratedServer server) {
        int i = step++;
        if (i == 0) {
            mc.options.fov().set(75);
            mc.options.bobView().set(false);
            mc.options.renderDistance().set(16);
            run(server, 20, lv -> {
                for (String line : List.of("gamemode spectator @a", "difficulty peaceful", "weather clear", "time set 6000", "gamerule advance_time false")) command(server, line);
                for (int cx = X0 + DX >> 4; cx <= X1 + DX >> 4; cx++) for (int cz = Z0 + DZ >> 4; cz <= Z1 + DZ >> 4; cz++) {
                    lv.setChunkForced(cx, cz, true);
                    lv.getChunk(cx, cz);
                }
            });
        } else if (i <= BUILDINGS.size()) {
            run(server, i == BUILDINGS.size() ? 300 : 20, lv -> put(lv, BUILDINGS.get(i - 1), "", new StructurePlaceSettings(), Block.UPDATE_CLIENTS));
        } else if (i == BUILDINGS.size() + 1) {
            run(server, 5, WaterworksStage::stood);
        } else if (i <= 2 * BUILDINGS.size() + 1) {
            // the falling water has no spring: nothing may tell it to flow
            run(server, i == 2 * BUILDINGS.size() + 1 ? 100 : 5, lv -> put(lv, BUILDINGS.get(i - BUILDINGS.size() - 2), "_preview", new StructurePlaceSettings().setKnownShape(true),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE));
        } else if (i == 2 * BUILDINGS.size() + 2) {
            run(server, 10, lv -> {
                stuck = lv.getLightEngine().hasLightWork() ? stuck + 1 : 0;
                if (stuck > 0 && stuck < 60) step--;       // once more in half a second
                else say("light worked out: {}", stuck == 0 ? "yes" : "NO");
            });
        } else if (i == 2 * BUILDINGS.size() + 3) {
            run(server, 200, lv -> look(server, SHOTS.get(1), 0));
        } else if (i == 2 * BUILDINGS.size() + 4) {
            run(server, 200, WaterworksStage::relight);
        } else if (i == 2 * BUILDINGS.size() + 5) {
            for (BlockPos p : MEANT.keySet()) mc.level.getLightEngine().checkBlock(p);      // the server does not send light that changes near a player
            run(server, 100, WaterworksStage::relit);
        } else go(Phase.SHOOT);
    }

    private static StructureTemplate template(ServerLevel lv, String name) {
        return lv.getServer().getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + name)).orElseThrow(() -> new IllegalStateException("no structure sr2_bld/" + name));
    }

    private static void put(ServerLevel lv, Building b, String suffix, StructurePlaceSettings settings, int flags) {
        StructureTemplate tpl = template(lv, b.name + suffix);
        boolean ok = tpl.placeInWorld(lv, b.at(), b.at(), settings, lv.getRandom(), flags);
        CompoundTag tag = tpl.save(new CompoundTag());
        ListTag palette = tag.getListOrEmpty("palette"), blocks = tag.getListOrEmpty("blocks");
        BlockState[] states = new BlockState[palette.size()];
        for (int i = 0; i < states.length; i++) states[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, palette.getCompoundOrEmpty(i));
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag c = blocks.getCompoundOrEmpty(i);
            ListTag at = c.getListOrEmpty("pos");
            BlockState s = states[c.getIntOr("state", 0)];
            if (!s.isAir()) MEANT.put(b.at().offset(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)), s);
        }
        say("RESULT placed {}{} {}: size {}, {} blocks", b.name, suffix, ok ? "yes" : "NO", tpl.getSize(), blocks.size());
    }

    private static String shown(BlockPos p) { return (p.getX() - DX) + " " + p.getY() + " " + (p.getZ() - DZ); }

    /** Fifteen seconds after the buildings were placed: what is not as in the files, and where water is that should not be. */
    private static void stood(ServerLevel lv) {
        int other = 0, turned = 0, leaks = 0;
        List<String> what = new ArrayList<>(), wet = new ArrayList<>();
        for (var e : MEANT.entrySet()) {
            BlockState now = lv.getBlockState(e.getKey());
            if (now == e.getValue()) continue;
            if (now.getBlock() == e.getValue().getBlock()) { turned++; continue; }
            if (other++ < 12) what.add(shown(e.getKey()) + " " + e.getValue() + " is " + now);
        }
        for (BlockPos p : BlockPos.betweenClosed(world(X0, 0, Z0), world(X1, Y1, Z1))) {
            if (lv.getFluidState(p).isEmpty()) continue;
            BlockState meant = MEANT.get(p);
            if (meant != null && !meant.getFluidState().isEmpty()) continue;
            if (leaks++ < 12) wet.add(shown(p));
        }
        say("RESULT blocks as in the files {}: {} became something else {}, {} changed only their state", other == 0 ? "yes" : "NO", other, what, turned);
        say("RESULT water stays in its pools {}: {} cells outside {}", leaks == 0 ? "yes" : "NO", leaks, wet);
    }

    /** Every third free cell's light, then the whole place's light again. */
    private static void relight(ServerLevel lv) {
        for (BlockPos p : BlockPos.betweenClosed(world(X0, Y0, Z0), world(X1, Y1, Z1)))
            if (Math.floorMod(p.getX() + p.getY() + p.getZ(), 3) == 0 && lv.getBlockState(p).isAir()) LIGHT.put(p.immutable(), light(lv, p));
        for (BlockPos p : MEANT.keySet()) lv.getLightEngine().checkBlock(p);
    }

    private static int light(Level lv, BlockPos p) { return lv.getBrightness(LightLayer.BLOCK, p) * 16 + lv.getBrightness(LightLayer.SKY, p); }

    private static void relit(ServerLevel lv) {
        int changed = 0;
        List<String> where = new ArrayList<>();
        for (var e : LIGHT.entrySet()) {
            int now = light(lv, e.getKey());
            if (now == e.getValue()) continue;
            if (changed++ < 8) where.add(shown(e.getKey()) + " " + e.getValue() / 16 + "/" + e.getValue() % 16 + " to " + now / 16 + "/" + now % 16);
        }
        say("RESULT light was right {}: {} of {} cells changed {}", changed == 0 ? "yes" : "NO", changed, LIGHT.size(), where);
        LIGHT.clear();
    }

    // ------------------------------------------------------------------ pictures and mechanisms

    private static void look(IntegratedServer server, Shot s, double aside) {
        ServerPlayer p = player(server);
        p.setGameMode(GameType.SPECTATOR);
        double dx = s.x - s.ex, dy = s.y - s.ey, dz = s.z - s.ez, flat = Math.hypot(dx, dz);
        p.teleportTo(level(server), s.ex + DX - dz / flat * aside, s.ey - p.getEyeHeight(), s.ez + DZ + dx / flat * aside, Set.of(),
                (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, flat)), false);
    }

    private static void shoot(Minecraft mc, IntegratedServer server, Shot s, int local) {
        if (local == 0) server.execute(() -> look(server, s, 0));
        if (local == 75) grab(mc, s.name);
        if (local == 78 && s.twice) server.execute(() -> look(server, s, .04));
        if (local == 95 && s.twice) grab(mc, s.name + "_aside");
    }

    private static void device(Minecraft mc, IntegratedServer server, Device d, int local) {
        if (local == 0) server.execute(() -> look(server, d.shot, 0));
        if (local == 60) grab(mc, "device_" + d.shot.name + "_1_before");
        if (local == 65) server.execute(() -> d.work.accept(level(server)));
        if (local == 80) grab(mc, "device_" + d.shot.name + "_2_working");
        if (local == 140) server.execute(() -> {
            String wrong = d.done.apply(level(server));
            say("RESULT device {} {} {}", d.shot.name, wrong == null ? "yes" : "NO", wrong == null ? "" : wrong);
        });
        if (local == 145) grab(mc, "device_" + d.shot.name + "_3_after");
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "waterworks_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> say("{}", msg.getString()));
    }

    // ------------------------------------------------------------------ the ways, from the real blocks' shapes

    private static int index(int x, int y, int z) { return x - X0 + NX * (z - Z0 + NZ * (y - Y0)); }

    private static BlockPos at(int i) { return new BlockPos(i % NX + X0, i / UP + Y0, i / NX % NZ + Z0); }

    private static boolean has(int i, int bit) { return i >= 0 && i < cells.length && (cells[i] & bit) != 0; }

    private static void survey(ServerLevel lv) {
        cells = new byte[UP * NY];
        before = new int[cells.length];
        float[] top = new float[cells.length];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < top.length; i++) {
            BlockPos at = at(i);
            BlockState s = lv.getBlockState(p.set(at.getX() + DX, at.getY(), at.getZ() + DZ));
            if (s.isAir()) continue;
            VoxelShape shape = s.getCollisionShape(lv, p);
            top[i] = shape.isEmpty() ? 0 : (float) shape.max(Direction.Axis.Y);
            if (shape.isEmpty() && !s.getFluidState().isEmpty()) cells[i] |= 4;
        }
        for (int i = 0; i < cells.length - UP; i++) {
            if (top[i] > .5F || cells[i] != 0) continue;
            cells[i] |= 1;
            if (i >= UP && top[i + UP] == 0 && (top[i] > .1F || top[i - UP] >= .8F && top[i - UP] <= 1)) cells[i] |= 2;
        }
        for (Leg g : LEGS) {
            int from = nearest(g.from), to = nearest(g.to);
            boolean[] seen = flood(from, g.swim);
            route("walk_" + g.name, from, seen[to] ? to : -1, seen);
        }
        for (var pool : POOLS.entrySet()) {
            int from = index(pool.getValue().getX(), pool.getValue().getY(), pool.getValue().getZ()), to = -1;
            if (!has(from, 4)) { say("RESULT way swim_{} NO: {} is no water", pool.getKey(), pool.getValue().toShortString()); continue; }
            while (has(from + UP, 4)) from += UP;
            boolean[] seen = flood(from, true);
            int[] way = before.clone();              // the floods from the shore write over it
            List<Integer> dry = new ArrayList<>();
            for (int i = 0; i < seen.length; i++) if (seen[i] && has(i, 2)) dry.add(i);
            int start = from;
            dry.sort(java.util.Comparator.comparingInt(i -> steps(way, start, i)));
            boolean[] small = new boolean[seen.length];
            for (int i : dry) {                      // the nearest shore with some room, not a stone in the water
                if (small[i]) continue;
                boolean[] shore = flood(i, false);
                int room = 0;
                for (boolean b : shore) if (b) room++;
                if (room >= 40) { to = i; break; }
                for (int k = 0; k < shore.length; k++) small[k] |= shore[k];
            }
            before = way;
            route("swim_" + pool.getKey(), from, to, seen);
        }
    }

    private static int steps(int[] way, int from, int i) {
        int n = 0;
        for (int c = i; c != from; c = way[c]) n++;
        return n;
    }

    /** The nearest cell to stand in, within 4 blocks. */
    private static int nearest(BlockPos g) {
        int best = -1;
        double far = 99;
        for (BlockPos p : BlockPos.betweenClosed(g.offset(-4, -2, -4), g.offset(4, 2, 4))) {
            if (p.getX() < X0 || p.getX() > X1 || p.getZ() < Z0 || p.getZ() > Z1 || !has(index(p.getX(), p.getY(), p.getZ()), 2)) continue;
            double d = p.distSqr(g);
            if (d < far) { far = d; best = index(p.getX(), p.getY(), p.getZ()); }
        }
        if (best < 0) throw new IllegalStateException("nowhere to stand near " + g.toShortString());
        return best;
    }

    private static boolean surface(int i) { return has(i, 4) && has(i + UP, 1); }

    /** The project's rules for a player on foot (LabyrinthLayoutTest): one block up with head room, three down. A swimmer keeps to the water's surface as well. */
    private static boolean[] flood(int start, boolean swim) {
        boolean[] seen = new boolean[cells.length];
        ArrayDeque<Integer> open = new ArrayDeque<>();
        seen[start] = true;
        open.add(start);
        int[] around = {1, -1, NX, -NX};
        while (!open.isEmpty()) {
            int c = open.poll(), x = c % NX, z = c / NX % NZ;
            for (int k = 0; k < 4; k++) {
                if (k == 0 && x == NX - 1 || k == 1 && x == 0 || k == 2 && z == NZ - 1 || k == 3 && z == 0) continue;
                for (int dy : new int[]{0, 1, -1, -2, -3}) {
                    int to = c + around[k] + dy * UP;
                    if (!has(to, 2) && !(swim && to >= 0 && surface(to)) || dy == 1 && !has(c + 2 * UP, 1) || dy < 0 && !(has(c + around[k], 1) && has(c + around[k] + UP, 1))) continue;
                    if (!seen[to]) { seen[to] = true; before[to] = c; open.add(to); }
                    break;
                }
            }
        }
        return seen;
    }

    private static void route(String name, int from, int to, boolean[] seen) {
        int n = 0;
        for (boolean b : seen) if (b) n++;
        if (to < 0) { say("RESULT way {} NO ({} cells reached from {})", name, n, at(from).toShortString()); return; }
        List<BlockPos> path = new ArrayList<>();
        for (int c = to; c != from; c = before[c]) path.add(at(c));
        path.add(at(from));
        Collections.reverse(path);
        PATHS.put(name, path);
        say("RESULT way {} yes: {} steps, {} to {}", name, path.size(), at(from).toShortString(), at(to).toShortString());
    }

    // ------------------------------------------------------------------ on foot

    private static void keys(Minecraft mc, boolean forward, boolean jump, boolean sprint) {
        mc.options.keyUp.setDown(forward);
        mc.options.keyJump.setDown(jump);
        mc.options.keySprint.setDown(sprint);
    }

    /** A survival player in full health with their feet at x, y, z. */
    private static void stand(IntegratedServer server, double x, double y, double z) {
        ServerPlayer p = player(server);
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.setHealth(p.getMaxHealth());
        p.setDeltaMovement(0, 0, 0);
        p.teleportTo(level(server), x + DX, y, z + DZ, Set.of(), 0, 0, false);
        p.fallDistance = 0;
    }

    /** Follows a path with the walking and jumping keys, then a picture; the next path starts afresh. */
    private static void foot(Minecraft mc, IntegratedServer server, String name, int n) {
        List<BlockPos> path = PATHS.get(name);
        if (path == null) { step++; since = 0; return; }
        if (n == 0) {
            next = 1;
            still = 0;
            stuck = 0;
            BlockPos from = path.getFirst();
            server.execute(() -> stand(server, from.getX() + .5, from.getY() + .1, from.getZ() + .5));
        }
        if (n < 40) return;
        if (stuck != 0) {
            if (stuck++ == 15) grab(mc, name + (next >= path.size() ? "" : "_STUCK"));
            if (stuck > 20) { step++; since = 0; }
            return;
        }
        double x = mc.player.getX() - DX, y = mc.player.getY(), z = mc.player.getZ() - DZ;
        int was = next;
        for (int i = Math.min(path.size() - 1, next + 2); i >= next; i--) {
            BlockPos p = path.get(i);
            if (Math.hypot(p.getX() + .5 - x, p.getZ() + .5 - z) < .45 && Math.abs(p.getY() - y) < 1.2) { next = i + 1; break; }
        }
        still = next > was ? 0 : still + 1;
        if (was <= path.size() / 2 && next > path.size() / 2 && path.size() > 30) grab(mc, name + "_midway");
        if (next >= path.size() || still > 160) {
            keys(mc, false, false, false);
            say("RESULT {} {}: step {} of {} at {} {} {}, health {}", name, next >= path.size() ? "yes" : "STUCK", next, path.size(), fmt(x), fmt(y), fmt(z), mc.player.getHealth());
            stuck = 1;
            return;
        }
        BlockPos to = path.get(next);
        mc.player.setYRot((float) Math.toDegrees(Math.atan2(-(to.getX() + .5 - x), to.getZ() + .5 - z)));
        mc.player.setXRot(10);
        keys(mc, true, mc.player.isInWater() || to.getY() > y + .55 && mc.player.horizontalCollision || still > 40 && still % 20 == 0, false);
    }

    // ------------------------------------------------------------------ on the geysers

    private static double highest;
    private static boolean up, down, again;

    private static void fly(Minecraft mc, IntegratedServer server, Flight f, int local) {
        double x = mc.player.getX() - DX, y = mc.player.getY(), z = mc.player.getZ() - DZ, vy = mc.player.getDeltaMovement().y;
        if (local == 0) {
            up = down = again = false;
            highest = -999;
            keys(mc, false, false, false);
            server.execute(() -> stand(server, f.vent.getX() + .5, f.vent.getY() + 1.2, f.vent.getZ() + .5));
        }
        if (local < 5) return;
        if (!up && vy > 1 && y > f.vent.getY() + 2) up = true;
        if (down && vy > 1) again = true;          // back on the geyser: it throws them once more
        if (up && !down) {
            if (highest > y && highest < 900 && vy < 0 && vy > -.1) grab(mc, "geyser_" + f.name + (f.sprint ? "" : "_walk") + "_top");
            highest = Math.max(highest, y);
            // to where they would drift to a stop, so that they brake in time
            double tx = f.to.getX() + .5 - x - 10 * mc.player.getDeltaMovement().x, tz = f.to.getZ() + .5 - z - 10 * mc.player.getDeltaMovement().z;
            boolean steer = Math.hypot(tx, tz) > .15;
            if (steer) mc.player.setYRot((float) Math.toDegrees(Math.atan2(-tx, tz)));
            mc.player.setXRot(25);
            keys(mc, steer, false, steer && f.sprint);
            if (vy <= 0 && mc.player.onGround()) {
                down = true;
                keys(mc, false, false, false);
                say("RESULT geyser {} {} {}: rose {} to {}, came down at {} {} {} on {}, meant {}, health {}", f.name, f.sprint ? "sprinting" : "walking", Math.abs(y - f.to.getY()) <= 2.5 ? "yes" : "NO", fmt(highest - f.vent.getY() - 1), fmt(highest), fmt(x), fmt(y), fmt(z),
                        mc.level.getBlockState(mc.player.getOnPos()).getBlock().getName().getString(), f.to.toShortString(), mc.player.getHealth());
            }
        }
        if (local == 140) {
            grab(mc, "geyser_" + f.name + (f.sprint ? "" : "_walk") + "_end");
            if (down) say("RESULT geyser {} after landing: thrown again {}, now {} {} {}, health {}", f.name, again ? "yes" : "no", fmt(x), fmt(y), fmt(z), mc.player.getHealth());
            if (!down) say("RESULT geyser {} {}: highest {}, now {} {} {}", f.name, up ? "NOT DOWN" : "NO", fmt(highest), fmt(x), fmt(y), fmt(z));
            keys(mc, false, false, false);
        }
    }
}
