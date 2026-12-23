package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Does a world stand up to a new labyrinth map (buildings session 2026-12-23, MCSLIME_CAPTURE_STAGE=sky_save_check)? The labyrinth is
 * laid when a chunk is made, so a saved world keeps the old Sky where a player has been and gets the new one beside it.
 * <ul>
 * <li>{@code MCSLIME_SSC_MODE=new}: a fresh world; through the portal, then on foot to the foot of each of the five bridges.</li>
 * <li>{@code make}: a fresh world that only sees what a player sees from the portal's landing (view distance {@code MCSLIME_SSC_VIEW}),
 * saved under {@code MCSLIME_SSC_WORLD}. Run it from the old version.</li>
 * <li>{@code open}: opens that saved world (a copy, in this worktree's run folder) and does what {@code new} does.</li>
 * <li>{@code keep}: the same with a copy that is already marked as today's map, so that it is not laid again (LabyrinthMapFiles).</li>
 * </ul>
 * The {@code make} world is also given the flags in {@code MCSLIME_SSC_FLAG} (with commas), things in the player's hands, money, upgrades,
 * a fed statue, a chest and a teleporter in either level; the saved modes report what is left of them. {@code MCSLIME_SSC_UNTIL} ends a saved
 * mode early: {@code opened} after the look at where the player is, {@code cut} there too but without saving (as if the game was killed),
 * {@code survey} before the walks.
 * Everything found goes to the log on lines that start with [SkySaveCheck]; scripts/capture/sky_save_check.sh reads them.
 */
final class SkySaveCheckStage {
    static final String STAGE = "sky_save_check";
    private static final String MODE = env("MCSLIME_SSC_MODE", "new"), WORLD = env("MCSLIME_SSC_WORLD", "ssc_" + MODE), FLAG = env("MCSLIME_SSC_FLAG", ""), UNTIL = env("MCSLIME_SSC_UNTIL", "all");
    private static final boolean SAVED = "open".equals(MODE) || "keep".equals(MODE);
    private static final int VIEW = Integer.parseInt(env("MCSLIME_SSC_VIEW", "10"));

    /** The Sky and the ends of its bridges: whole chunks, and the heights a player can be at. */
    private static final int X0 = -144, X1 = 175, Z0 = -128, Z1 = 159, Y0 = 54, Y1 = 134, NX = X1 - X0 + 1, NZ = Z1 - Z0 + 1, NY = Y1 - Y0 + 1, UP = NX * NZ;

    /** A place to walk to (any standing place within {@code r} of x, z and between the heights) and where to look from there. */
    private record Goal(String name, int x, int z, int r, int low, int high, float yaw) {}

    /** The foot of each bridge, at a spot both maps have. */
    private static final List<Goal> BRIDGES = List.of(new Goal("core", 0, -106, 3, 78, 97, 180), new Goal("lava", 138, 20, 3, 78, 97, -90),
            new Goal("dream", -118, 20, 3, 78, 97, 90), new Goal("water", -10, 138, 3, 78, 97, 0), new Goal("terrarium", 150, -32, 3, 78, 97, 180));
    /** The plaza's way home stands across x = 0: its two sides. */
    private static final Goal GATE_EAST = new Goal("gate", 3, 20, 1, 80, 84, 90);

    private enum Phase { ARRIVE, LAND, LOAD, SURVEY, PROGRESS, WALK, SEAM, MAP, GATE, KEEP, DONE }

    private static Phase phase = Phase.ARRIVE;
    private static int since, shot, leg, next, still;
    private static boolean midway;
    private static volatile boolean ready;
    private static BlockPos landing;
    private static final byte[] CELLS = new byte[UP * NY];   // 1 a body can be here, 2 feet can stand here
    private static int[] before;
    private static final Map<String, List<BlockPos>> PATHS = new TreeMap<>();
    private static final Map<String, BlockPos> NEAREST = new TreeMap<>();
    private static final List<Goal> SEAMS = new ArrayList<>();

    private SkySaveCheckStage() {}

    private static String env(String key, String otherwise) {
        String v = System.getenv(key);
        return v == null || v.isBlank() ? otherwise : v.trim();
    }

    // ------------------------------------------------------------------ the title screen

    /** The name the fresh world is saved under, or null when this is another stage. */
    static String freshName(String stage) { return STAGE.equals(stage) ? WORLD : null; }

    /** On the title screen: opens the saved world and returns true, or returns false when a fresh one is wanted. */
    static boolean opensSaved(Minecraft mc, String stage) {
        if (!STAGE.equals(stage) || !SAVED) return false;
        say("opening the saved world {}", WORLD);
        mc.createWorldOpenFlows().openWorld(WORLD, () -> { say("RESULT opened NO"); mc.stop(); });
        return true;
    }

    private static Screen answered;

    /** A saved world with a custom dimension asks for a backup first: go on without one (it is a copy). */
    static void answer(Object screen, String stage) {
        if (!STAGE.equals(stage) || screen == answered || !(screen instanceof BackupConfirmScreen ask)) return;
        answered = ask;
        try {
            var field = BackupConfirmScreen.class.getDeclaredField("onProceed");
            field.setAccessible(true);
            ((BackupConfirmScreen.Listener) field.get(ask)).proceed(false, false);
        } catch (ReflectiveOperationException e) {
            McSlimeMod.LOGGER.error("[SkySaveCheck] could not answer the backup question", e);
        }
    }

    // ------------------------------------------------------------------ the run

    private static void say(String line, Object... args) { McSlimeMod.LOGGER.info("[SkySaveCheck] " + line, args); }

    private static void go(Phase to) { phase = to; since = 0; }

    static void tick(Minecraft mc, IntegratedServer server, int t) {
        if (mc.player == null || t < 0) return;
        int n = since++;
        switch (phase) {
            case ARRIVE -> {
                if (n == 0) mc.options.renderDistance().set(VIEW);
                if (n == 20 && SAVED) server.execute(() -> opened(server));
                if (n == 30 && SAVED) grab(mc, "opened");
                if ("opened".equals(UNTIL) || "cut".equals(UNTIL)) {
                    if (n == 130) server.execute(() -> stands(server));
                    if (n == 140) grab(mc, "stands");
                    if (n == 160 && "cut".equals(UNTIL)) { say("RESULT cut off"); Runtime.getRuntime().halt(9); }
                    if (n == 160) go(Phase.DONE);
                    break;
                }
                if (n == 40) server.execute(() -> arrive(server));   // once the server has taken the view distance over
                if (n > 60 && ready && mc.level != null && LabyrinthDimension.LEVEL.equals(mc.level.dimension())) go("make".equals(MODE) ? Phase.KEEP : Phase.LAND);
                if (n > 2400) { say("RESULT arrived NO"); go(Phase.DONE); }
            }
            case LAND -> {
                if (n == 100) server.execute(() -> landed(server));
                int i = (n - 120) / 40, local = (n - 120) % 40;
                if (n >= 120 && i < 4 && local == 0) turn(mc, 90F * i, 8);
                if (n >= 120 && i < 4 && local == 30) grab(mc, "landing_" + "swne".charAt(i));
                if (n == 290) go(Phase.LOAD);
            }
            case LOAD -> {
                if (n == 0) { ready = false; server.execute(() -> hold(server)); }
                if (n % 40 == 39) server.execute(() -> loaded(server));
                if (ready || n > 6000) { say("chunks ready {} after {} ticks", ready, n); go(Phase.SURVEY); }
            }
            case SURVEY -> {
                if (n == 0) { ready = false; server.execute(() -> survey(server)); }
                if (n > 0 && ready) go(Phase.PROGRESS);
            }
            case PROGRESS -> {
                if (n == 0) { ready = false; server.execute(() -> watch(server)); }
                if (n == 200) server.execute(() -> progress(server));
                if (n > 200 && ready) { leg = 0; go("survey".equals(UNTIL) ? Phase.DONE : Phase.WALK); }
            }
            case WALK -> walk(mc, server, n);
            case SEAM -> {
                int i = n / 100, local = n % 100;
                if (i >= SEAMS.size()) { go(Phase.MAP); break; }
                Goal g = SEAMS.get(i);
                if (local == 0) server.execute(() -> seam(server, g, 1.62, 0, 0));
                if (local == 40) grab(mc, "seam_" + g.name + "_walker");
                if (local == 45) server.execute(() -> seam(server, g, 26, 22, 14));
                if (local == 95) grab(mc, "seam_" + g.name + "_above");
            }
            case MAP -> {
                if (n == 0) server.execute(() -> command(server, "gamemode adventure @a"));
                if (n == 5) mc.gui.setScreen(new com.pryuan.mcslime.client.map.RegionMapScreen());
                if (n == 105) grab(mc, "region_map");
                if (n == 110) { mc.gui.setScreen(null); go(Phase.GATE); }
            }
            case GATE -> gate(mc, server, n);
            case KEEP -> {
                if (n == 0) { ready = false; server.execute(() -> stock(server)); }
                if (n % 100 == 99) server.execute(() -> settled(server));
                if (n == 200) grab(mc, "made");
                if (n > 200 && ready || n > 6000) go(Phase.DONE);
            }
            case DONE -> {
                if (n == 0) { ready = false; server.execute(() -> { command(server, "tick rate 20"); server.saveEverything(false, true, true); say("saved"); ready = true; }); }
                if (n > 20 && ready) { say("RESULT finished yes"); mc.stop(); }
            }
        }
    }

    private static ServerLevel sky(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void command(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    /** A saved world, one second after it was opened: where its player is, and what became of its labyrinth. */
    private static void opened(IntegratedServer server) {
        ServerPlayer p = player(server);
        say("RESULT opened in {} at {} (the portal's landing is {})", p.level().dimension().identifier(), p.blockPosition().toShortString(), LabyrinthDimension.skyLandingPos().toShortString());
        belongings(server);
        java.nio.file.Path world = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        try {
            java.nio.file.Path marker = world.resolve("dimensions/mcslime/grey_labyrinth/mcslime_map_version.txt"), backups = world.resolve("mcslime_backups");
            say("RESULT map marker {}", java.nio.file.Files.exists(marker) ? java.nio.file.Files.readAllLines(marker) : "none");
            if (!java.nio.file.Files.isDirectory(backups)) { say("RESULT backups none"); return; }
            try (var files = java.nio.file.Files.walk(backups)) { say("RESULT backups {} region files", files.filter(f -> f.toString().endsWith(".mca") && f.getParent().endsWith("region")).count()); }
        } catch (java.io.IOException e) {
            say("RESULT map marker unreadable: {}", e.toString());
        }
    }

    private static final String OLD_GATE = "labyrinth:water_sky_shortcut";

    /** Gives the world to be saved something of everything that a reset must keep, and something in the labyrinth that it cannot. */
    private static void stock(IntegratedServer server) {
        ServerPlayer p = player(server);
        for (String flag : FLAG.split(",")) if (!flag.isBlank()) say("unlocked {}: {}", flag, com.pryuan.mcslime.progression.LinkNodeManager.unlock(sky(server), flag.trim()));
        for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs())   // the first statue of the water door, as this version has it
            if (m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.PLORT_STATUE && m.id().equals(OLD_GATE)) {
                String[] d = m.data().split("\\|", -1);
                com.pryuan.mcslime.progression.LinkNodeManager.submitStatueCondition(sky(server), m.id(), d[1], java.util.Set.of(d[2].split(",")));
                break;
            }
        command(server, "give @a minecraft:diamond 7");
        command(server, "give @a mcslime:pink_plort 23");
        p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).setBalance(4321);
        var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        vac.setTankLevel(2); vac.setHeartModuleLevel(3); vac.setDashBootsLevel(1);
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getRespawnData().pos();
        overworld.getChunk(spawn);
        BlockPos home = overworld.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, spawn.offset(3, 0, 0)), here = p.blockPosition().offset(2, 0, 0);
        for (var at : Map.of(overworld, home, sky(server), here).entrySet()) {
            at.getKey().setBlockAndUpdate(at.getValue(), com.pryuan.mcslime.registry.McSlimeBlocks.TELEPORTER.get().defaultBlockState().setValue(com.pryuan.mcslime.block.TeleporterBlock.CHANNEL, 3));
            BlockPos chest = at.getValue().above(2);
            at.getKey().setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            if (at.getKey().getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box) box.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 11));
        }
        belongings(server);
    }

    /** What the player and the overworld have; the same line before and after a reset. */
    private static void belongings(IntegratedServer server) {
        ServerPlayer p = player(server);
        Map<String, Integer> items = new TreeMap<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            var stack = p.getInventory().getItem(i);
            if (!stack.isEmpty()) items.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Integer::sum);
        }
        var vac = p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.VACPACK_DATA);
        var data = com.pryuan.mcslime.progression.ProgressionSavedData.get(server.overworld());
        say("RESULT belongings: items {}, money {}, tank {}, heart {}, boots {}", items, p.getData(com.pryuan.mcslime.registry.McSlimeAttachments.EMERALD_POUCH).getBalance(),
                vac.getTankLevel(), vac.getHeartModuleLevel(), vac.getDashBootsLevel());
        say("RESULT progress: flags {}, water door fed {}, teleporters on channel 3: {}", new TreeSet<>(data.getUnlockedFlags().stream().map(Object::toString).toList()), data.getGateParts(OLD_GATE),
                com.pryuan.mcslime.ranch.TeleporterSavedData.get(server.overworld()).countChannel(3));
    }

    /** Five seconds after a world was opened, without anything done: is the player on firm ground and clear of blocks? */
    private static void stands(IntegratedServer server) {
        ServerPlayer p = player(server);
        say("RESULT stands in {} at {} {} {}: on the ground {}, clear of blocks {}, on {}", p.level().dimension().identifier(), fmt(p.getX()), fmt(p.getY()), fmt(p.getZ()), p.onGround(), p.level().noCollision(p),
                p.level().getBlockState(p.getOnPos()).getBlock().getName().getString());
    }

    /** The devices whose looks follow the progress. */
    private static List<com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech> followers() {
        TreeSet<String> flags = new TreeSet<>(List.of(FLAG.split(",")));
        return com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs().stream().filter(m -> switch (m.kind()) {
            case HARMONIZER -> true;
            case PLORT_STATUE -> !m.id().isEmpty();
            case SUNDIAL_DOOR, PLORT_DOOR, SHADOW_COLLECTOR, RETURN_PAD -> flags.contains(m.id()) || m.id().equals(OLD_GATE);
            default -> false;
        }).toList();
    }

    private static void watch(IntegratedServer server) {
        for (var m : followers()) command(server, "execute in mcslime:grey_labyrinth run forceload add " + m.x() + " " + m.z());
    }

    private static void progress(IntegratedServer server) {
        Map<String, Integer> looks = new TreeMap<>();
        for (var m : followers()) {
            String state = sky(server).getBlockState(new BlockPos(m.x(), m.y(), m.z())).toString().replaceAll("Block\\{mcslime:|Block\\{minecraft:|\\}|facing=\\w+,?|part=\\w+,?|waterlogged=\\w+,?", "");
            looks.merge(m.kind() + " " + m.id() + (m.kind() == com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.PLORT_STATUE ? " " + m.data().split("\\|", -1)[1] : "") + " is " + state, 1, Integer::sum);
        }
        for (var l : looks.entrySet()) say("RESULT look: {} x {}", l.getValue(), l.getKey());
        belongings(server);
        ready = true;
    }

    /** The way the portal block sends a player: the same call. */
    private static void arrive(IntegratedServer server) {
        for (String line : List.of("difficulty peaceful", "gamemode adventure @a", "effect give @a minecraft:resistance infinite 4 true", "weather clear", "time set 6000"))
            command(server, line);
        say("mode {}, world {}, view {}, the player was in {} at {}", MODE, WORLD, VIEW, player(server).level().dimension().identifier(), player(server).blockPosition().toShortString());
        say("RESULT portal {}", LabyrinthDimension.teleportToSkyLanding(player(server)) ? "yes" : "NO");
        ready = true;
    }

    /** Five seconds after the portal: where the player stands, on what, and whether they are clear of blocks. */
    private static void landed(IntegratedServer server) {
        ServerPlayer p = player(server);
        ServerLevel level = sky(server);
        landing = p.blockPosition();
        BlockPos meant = LabyrinthDimension.skyLandingPos();
        boolean stands = p.onGround() && Math.abs(p.getY() - meant.getY()) < 1.1 && landing.getX() == meant.getX() && landing.getZ() == meant.getZ();
        say("RESULT landing {} at {} {} {} (meant {}), on {}, clear of blocks {}", stands ? "yes" : "NO", fmt(p.getX()), fmt(p.getY()), fmt(p.getZ()), meant.toShortString(),
                level.getBlockState(p.getOnPos()).getBlock().getName().getString(), level.noCollision(p));
    }

    private static String fmt(double v) { return String.format(Locale.ROOT, "%.2f", v); }

    // ------------------------------------------------------------------ the chunks

    /** Keeps the whole Sky loaded, so that the game makes the chunks that are missing (from the new map) beside the saved ones. */
    private static void hold(IntegratedServer server) {
        int mid = (X0 + X1 + 1) / 2;
        for (int[] x : new int[][]{{X0, mid - 1}, {mid, X1}})
            command(server, "execute in mcslime:grey_labyrinth run forceload add " + x[0] + " " + Z0 + " " + x[1] + " " + Z1);
    }

    private static void loaded(IntegratedServer server) {
        ServerLevel level = sky(server);
        int missing = 0;
        for (int cx = X0 >> 4; cx <= X1 >> 4; cx++) for (int cz = Z0 >> 4; cz <= Z1 >> 4; cz++)
            if (level.getChunkSource().getChunkNow(cx, cz) == null || !level.areEntitiesLoaded(ChunkPos.pack(cx, cz))) missing++;
        if (missing == 0) ready = true;
        else say("waiting for {} chunks", missing);
    }

    private static int lastCount = -1;

    /** Everything within view of the landing has been made once the number of loaded chunks stops growing. */
    private static void settled(IntegratedServer server) {
        ServerLevel level = sky(server);
        BlockPos at = player(server).blockPosition();
        int have = 0;
        for (int dx = -VIEW; dx <= VIEW; dx++) for (int dz = -VIEW; dz <= VIEW; dz++)
            if (level.getChunkSource().getChunkNow((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz) != null) have++;
        say("made {} chunks round {}", have, at.toShortString());
        ready = have == lastCount && have > 100;
        lastCount = have;
    }

    // ------------------------------------------------------------------ what is there

    private static int index(int x, int y, int z) { return (x - X0) + NX * ((z - Z0) + NZ * (y - Y0)); }

    private static BlockPos at(int i) { return new BlockPos(i % NX + X0, i / UP + Y0, i / NX % NZ + Z0); }

    /** Reads the real blocks' shapes, walks them, and counts the Gordos, Shadow doors and statues. */
    private static void survey(IntegratedServer server) {
        ServerLevel level = sky(server);
        float[] top = new float[UP * NY];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        Map<String, Integer> doors = new TreeMap<>();
        Map<String, TreeSet<String>> parts = new TreeMap<>(), needs = new TreeMap<>();
        for (int cx = X0 >> 4; cx <= X1 >> 4; cx++) for (int cz = Z0 >> 4; cz <= Z1 >> 4; cz++) {
            LevelChunk chunk = level.getChunk(cx, cz);
            for (int y = Y0; y <= Y1; y++) for (int z = cz << 4; z < (cz + 1) << 4; z++) for (int x = cx << 4; x < (cx + 1) << 4; x++) {
                BlockState st = chunk.getBlockState(p.set(x, y, z));
                if (st.isAir()) continue;
                VoxelShape shape = st.getCollisionShape(level, p);
                top[index(x, y, z)] = shape.isEmpty() ? st.getFluidState().isEmpty() ? 0 : -1 : (float) shape.max(Direction.Axis.Y);
            }
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (be instanceof ShadowSundialDoorBlockEntity d) doors.merge(d.getDoorId(), 1, Integer::sum);
                if (be instanceof PlortStatueBlockEntity s && !s.getGateId().isEmpty()) {
                    parts.computeIfAbsent(s.getGateId(), k -> new TreeSet<>()).add(s.getPartId());
                    needs.computeIfAbsent(s.getGateId(), k -> new TreeSet<>()).addAll(s.getRequiredParts());
                }
            }
        }
        for (var d : doors.entrySet()) say("RESULT door {} {} cells", d.getKey(), d.getValue());
        for (var s : parts.entrySet()) say("statues {} has {} needs {}", s.getKey(), s.getValue(), needs.get(s.getKey()));
        int gordos = 0;
        for (Entity e : level.getAllEntities()) if (e instanceof GordoSlimeEntity g) { gordos++; say("RESULT gordo {} at {}", g.getSpecies().getId(), g.blockPosition().toShortString()); }
        say("RESULT gordos {}", gordos);
        int up = 0, padCells = 0;
        for (var m : com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.get().mechs()) {
            if (m.kind() != com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind.RETURN_PAD || !m.id().equals(com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.TWIN_RETURN_FLAG)) continue;
            BlockState st = level.getBlockState(new BlockPos(m.x(), m.y(), m.z()));
            padCells++;
            if (st.getBlock() instanceof com.pryuan.mcslime.block.StoryPortalBlock && st.getValue(com.pryuan.mcslime.block.StoryPortalBlock.ACTIVE)) up++;
        }
        say("RESULT twin's return portal {} of {} cells open", up, padCells);

        // a body needs two free cells; feet stand on a block up to its full height, or on a low shape (a slab, a carpet) in their own cell
        Arrays.fill(CELLS, (byte) 0);
        for (int i = 0; i < CELLS.length - UP; i++) {
            if (top[i] < 0 || top[i] > 0.5F) continue;
            CELLS[i] |= 1;
            if (i >= UP && top[i + UP] == 0 && (top[i] > 0.1F || top[i - UP] >= 0.8F && top[i - UP] <= 1.0F)) CELLS[i] |= 2;
        }
        before = new int[CELLS.length];
        boolean[] seen = flood(index(landing.getX(), landing.getY(), landing.getZ()));
        int cells = 0;
        for (boolean b : seen) if (b) cells++;
        say("RESULT walkable {} cells from the landing", cells);
        for (Goal g : BRIDGES) route(seen, g);
        route(seen, GATE_EAST);
        for (Goal g : BRIDGES) if (!PATHS.containsKey(g.name)) SEAMS.add(g);
        ready = true;
    }

    private static boolean pass(int i) { return i >= 0 && i < CELLS.length && (CELLS[i] & 1) != 0; }

    private static boolean stand(int i) { return i >= 0 && i < CELLS.length && (CELLS[i] & 2) != 0; }

    /** The project's own rules for a player on foot (LabyrinthLayoutTest): one block up with head room, three down. */
    private static boolean[] flood(int start) {
        boolean[] seen = new boolean[CELLS.length];
        ArrayDeque<Integer> open = new ArrayDeque<>();
        seen[start] = true;
        open.add(start);
        int[] step = {1, -1, NX, -NX};
        while (!open.isEmpty()) {
            int c = open.poll(), x = c % NX, z = c / NX % NZ;
            for (int k = 0; k < 4; k++) {
                if (k == 0 && x == NX - 1 || k == 1 && x == 0 || k == 2 && z == NZ - 1 || k == 3 && z == 0) continue;
                for (int dy : new int[]{0, 1, -1, -2, -3}) {
                    int to = c + step[k] + dy * UP;
                    if (!stand(to) || dy == 1 && !pass(c + 2 * UP) || dy < 0 && !(pass(c + step[k]) && pass(c + step[k] + UP))) continue;
                    if (!seen[to]) { seen[to] = true; before[to] = c; open.add(to); }
                    break;
                }
            }
        }
        return seen;
    }

    private static void route(boolean[] seen, Goal g) {
        int start = index(landing.getX(), landing.getY(), landing.getZ()), end = -1, near = start;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < seen.length; i++) {
            if (!seen[i]) continue;
            BlockPos p = at(i);
            double d = Math.hypot(p.getX() - g.x, p.getZ() - g.z);
            if (d < best) { best = d; near = i; }
            if (end < 0 && Math.abs(p.getX() - g.x) <= g.r && Math.abs(p.getZ() - g.z) <= g.r && p.getY() >= g.low && p.getY() <= g.high) end = i;
        }
        NEAREST.put(g.name, at(near));
        if (end < 0) { say("RESULT way {} NO, nearest {} ({} blocks off)", g.name, at(near).toShortString(), Math.round(best)); return; }
        List<BlockPos> path = new ArrayList<>();
        for (int c = end; c != start; c = before[c]) path.add(at(c));
        java.util.Collections.reverse(path);
        PATHS.put(g.name, path);
        say("RESULT way {} yes, {} steps", g.name, path.size());
    }

    // ------------------------------------------------------------------ on foot

    private static void turn(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
    }

    private static void keys(Minecraft mc, boolean forward, boolean jump) {
        mc.options.keyUp.setDown(forward);
        mc.options.keyJump.setDown(jump);
    }

    private static void start(IntegratedServer server) {
        command(server, "tick rate 40");   // the same steps, twice as fast
        player(server).connection.teleport(landing.getX() + 0.5, landing.getY() + 0.1, landing.getZ() + 0.5, 0, 0);
    }

    /** One tick of following a path with the walking and jumping keys. 0 on the way, 1 there, -1 stuck. */
    private static int follow(Minecraft mc, List<BlockPos> path) {
        double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
        int was = next;
        for (int i = Math.min(path.size() - 1, next + 3); i >= next; i--) {
            BlockPos p = path.get(i);
            if (Math.hypot(p.getX() + 0.5 - x, p.getZ() + 0.5 - z) < 0.45 && Math.abs(p.getY() - y) < 1.2) { next = i + 1; break; }
        }
        if (next >= path.size()) { keys(mc, false, false); return 1; }
        still = next > was ? 0 : still + 1;
        BlockPos to = path.get(next);
        turn(mc, (float) Math.toDegrees(Math.atan2(-(to.getX() + 0.5 - x), to.getZ() + 0.5 - z)), 12);
        keys(mc, true, to.getY() > y + 0.6 && mc.player.horizontalCollision || still > 40 && still % 20 == 0);
        return still > 200 ? -1 : 0;
    }

    private static void walk(Minecraft mc, IntegratedServer server, int n) {
        if (leg >= BRIDGES.size()) { server.execute(() -> command(server, "tick rate 20")); go(Phase.SEAM); return; }
        Goal g = BRIDGES.get(leg);
        List<BlockPos> path = PATHS.get(g.name);
        if (path == null) { leg++; since = 0; return; }
        if (n == 0) { next = still = shot = 0; midway = false; server.execute(() -> start(server)); }
        if (n < 40) return;
        if (shot > 0) {   // there: look along the bridge, then the next one
            if (shot++ == 1) turn(mc, g.yaw, 6);
            if (shot == 30) grab(mc, "bridge_" + g.name);
            if (shot > 40) { leg++; since = 0; }
            return;
        }
        int now = follow(mc, path);
        if (!midway && next > path.size() / 2) { midway = true; grab(mc, "way_" + g.name); }
        if (now == 0) return;
        say("RESULT walked {} {}, step {} of {} at {}", g.name, now > 0 ? "yes" : "STUCK", next, path.size(), mc.player.blockPosition().toShortString());
        keys(mc, false, false);
        if (now < 0) grab(mc, "stuck_" + g.name);
        shot = now > 0 ? 1 : 31;
    }

    /** From the last place a walker reaches towards a bridge they cannot reach: at eye height, or from above and behind. */
    private static void seam(IntegratedServer server, Goal g, double up, double back, double pitch) {
        BlockPos from = NEAREST.get(g.name);
        double dx = g.x - from.getX(), dz = g.z - from.getZ(), far = Math.max(1, Math.hypot(dx, dz));
        command(server, "gamemode spectator @a");
        ServerPlayer p = player(server);
        p.connection.teleport(from.getX() + 0.5 - dx / far * back, from.getY() + up - p.getEyeHeight(), from.getZ() + 0.5 - dz / far * back,
                (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) (pitch > 0 ? 40 : 10));
    }

    /** Through the plaza's gate from the east: the Twin's way home must still lead out of the labyrinth. */
    private static void gate(Minecraft mc, IntegratedServer server, int n) {
        List<BlockPos> path = PATHS.get(GATE_EAST.name);
        if (path == null) { go(Phase.DONE); return; }
        if (n == 0) { next = still = 0; server.execute(() -> start(server)); }
        if (n < 40 || n < 100 && next >= path.size()) return;
        if (next < path.size()) {
            if (follow(mc, path) < 0) { say("RESULT gate STUCK at {}", mc.player.blockPosition().toShortString()); keys(mc, false, false); go(Phase.DONE); }
            return;
        }
        boolean out = !LabyrinthDimension.LEVEL.equals(mc.level.dimension());
        still++;
        if (still == 5) grab(mc, "gate");
        turn(mc, 90, 5);
        keys(mc, !out, mc.player.horizontalCollision);
        if (out || still > 200) {
            say("RESULT gate {} into {}", out ? "yes" : "NO", mc.level.dimension().identifier());
            keys(mc, false, false);
            go(Phase.DONE);
        }
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "sky_save_" + MODE + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> say("{}", msg.getString()));
    }
}
