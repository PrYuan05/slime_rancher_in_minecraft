package com.pryuan.mcslime.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LightOrbBlock;
import com.pryuan.mcslime.block.RadiantProjectorBlock;
import com.pryuan.mcslime.block.StoryPortalBlock;
import com.pryuan.mcslime.block.StoryPortalBlockEntity;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.FixedTemplateStructure;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import com.pryuan.mcslime.world.showcase.ShowcaseTeleports;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * MCSLIME_CAPTURE_STAGE=labyrinth_map: the Grey Labyrinth as the map lays it, in a world of its own. The player is put before each thing, but works it
 * as one does: a right click from a place where one can stand and see it, with what it wants in the hand. Log lines [MAP], each check PASS or FAIL.
 * MCSLIME_MAP_PART: {@code flow} (or nothing) from the overworld's gate to the core with every door, switch, puzzle, bell and Gordo on the way;
 * {@code geysers} every geyser once; {@code two} with a second window ({@link LabyrinthGuestStage}), what both players must have of it; {@code views} only pictures, one per line of the file MCSLIME_MAP_VIEWS: {@code name|eye x,y,z|at x,y,z|day or night},
 * and for a picture in the overworld {@code |overworld}, or {@code |strand} to count from the corner of Starlight Strand's gate, or {@code |disrupted|<zone>} while that zone of the labyrinth is; MCSLIME_MAP_UNLOCK names flags to unlock first.
 * Pictures labyrinth_map_*.png.
 */
final class LabyrinthMapStage {
    private LabyrinthMapStage() {}

    private static final String PART = System.getenv().getOrDefault("MCSLIME_MAP_PART", "flow");
    private static final String WATER_DIM = "portal:labyrinth_water_dim", LAVA_DIM = "portal:labyrinth_lava_dim";

    private interface Step { boolean done(int t); }

    private record Named(String name, int limit, Step step) {}

    private static final List<Named> STEPS = new ArrayList<>();
    private static Minecraft mc;
    private static ServerLevel level;
    private static ServerPlayer p;
    private static int step, since, passed, failed, lastTick = -1;
    private static boolean over, set;
    private static final List<String> WRONG = new ArrayList<>();
    /** For how many of its ticks the window has had nothing left to build. */
    private static volatile int quiet;
    /** The same, counted only while the chunks as far as one sees are there too. */
    private static volatile int whole;

    /** Whether the window has every chunk of the circle it draws: until they have come there is nothing to build, and buildings are missing in the picture. */
    private static boolean farChunksAreThere() {
        int r = mc.options.getEffectiveRenderDistance() - 1, cx = mc.player.chunkPosition().x(), cz = mc.player.chunkPosition().z();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (x * x + z * z <= r * r && !mc.level.getChunkSource().hasChunk(cx + x, cz + z)) return false;
        return true;
    }

    static void tick(Minecraft client, IntegratedServer server, int t) {
        if (t < 50 || over) return;
        mc = client;
        if (t == 50) {
            mc.getWindow().setWindowed(1708, 960);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            StageCaptureHelper.setLanguage(mc, "zh_tw");
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            mc.options.fov().set(70);
            mc.options.renderDistance().set("views".equals(PART) ? 16 : 10);
        }
        boolean there = mc.player != null && p != null && mc.level.dimension() == p.level().dimension() && mc.player.position().distanceToSqr(p.position()) < 25;
        quiet = there && mc.levelRenderer.hasRenderedAllSections() ? quiet + 1 : 0;
        whole = quiet > 0 && farChunksAreThere() ? whole + 1 : 0;
        if (t == 100) server.execute(() -> setUp(server));
        if (t > 110) server.execute(LabyrinthMapStage::run);
    }

    private static void run() {
        int tick = p == null ? -1 : p.level().getServer().getTickCount();
        if (over || !set || tick == lastTick) return;   // while the server is behind, the window's ticks wait in a row
        lastTick = tick;
        if (step >= STEPS.size()) { finish(); return; }
        Named s = STEPS.get(step);
        boolean done;
        try {
            done = s.step().done(since++);
            if (!done && since > s.limit()) { check(false, s.name() + ": not over after " + s.limit() + " ticks, at " + p.blockPosition().toShortString()); done = true; }
        } catch (RuntimeException e) {
            McSlimeMod.LOGGER.error("[MAP] {}", s.name(), e);
            check(false, s.name() + ": threw " + e);
            done = true;
        }
        if (!done) return;
        McSlimeMod.LOGGER.info("[MAP] ({}/{}) {} took {} ticks", step + 1, STEPS.size(), s.name(), since);
        step++;
        since = 0;
    }

    private static void finish() {
        over = true;
        McSlimeMod.LOGGER.info("[MAP] END: {} PASS, {} FAIL", passed, failed);
        WRONG.forEach(w -> McSlimeMod.LOGGER.info("[MAP] wrong: {}", w));
        mc.execute(mc::stop);
    }

    private static boolean check(boolean ok, String what) {
        if (ok) passed++; else { failed++; WRONG.add(what); }
        McSlimeMod.LOGGER.info("[MAP] {} {}", ok ? "PASS" : "FAIL", what);
        return ok;
    }

    private static void then(String name, int limit, Step s) { STEPS.add(new Named(name, limit, s)); }

    private static void once(String name, int ticks, Runnable r) { then(name, ticks + 1, t -> { if (t == 0) r.run(); return t >= ticks - 1; }); }

    private static void setUp(IntegratedServer server) {
        p = server.getPlayerList().getPlayers().getFirst();
        for (String c : List.of("time set 6000", "weather clear", "difficulty easy", "gamerule advance_time false", "gamerule advance_weather false")) ShotList.run(server, c);
        level = server.getLevel(LabyrinthDimension.LEVEL);
        p.getInventory().clearContent();
        p.setGameMode(GameType.SURVIVAL);
        safe(true);
        switch (PART) {
            case "views" -> views();
            case "geysers" -> geysers();
            case "two" -> two();
            default -> flow();
        }
        set = true;
    }

    /** What bites or burns does nothing, and one can hover: off for what is about falling. */
    private static void safe(boolean on) {
        p.getAbilities().invulnerable = on;
        p.getAbilities().mayfly = on;
        if (!on) p.getAbilities().flying = false;
        p.onUpdateAbilities();
    }

    // --- pictures

    private static void views() {
        int n = 0;
        String flags = System.getenv("MCSLIME_MAP_UNLOCK");
        if (flags != null) for (String flag : flags.split(",")) com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, flag);
        try {
            for (String line : Files.readAllLines(Path.of(System.getenv("MCSLIME_MAP_VIEWS")), StandardCharsets.UTF_8)) {
                String[] w = line.strip().split("\\|");
                if (w.length < 3) continue;
                boolean night = w.length > 3 && w[3].equals("night");
                String where = w.length > 4 ? w[4] : "";
                Vec3 from = where.equals("strand") ? strandGate() : Vec3.ZERO;
                String zone = where.equals("disrupted") ? "mcslime:labyrinth_" + w[5] : null;
                once("sky of picture " + (n + 1), 1, () -> disrupt(zone));
                view("%03d_%s%s".formatted(++n, w[0], night ? "_night" : ""), vec(w[1]).add(from), vec(w[2]).add(from), night, where.isEmpty() || zone != null ? level : level.getServer().overworld());
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Turns this zone's disruption on and every other one off. */
    private static void disrupt(@org.jspecify.annotations.Nullable String zone) {
        ServerLevel over = level.getServer().overworld();
        var data = com.pryuan.mcslime.progression.ProgressionSavedData.get(over);
        data.setDisruptionState(zone != null, zone == null ? com.pryuan.mcslime.progression.ProgressionSavedData.NO_ZONE : net.minecraft.resources.Identifier.parse(zone), 1_000_000);
        com.pryuan.mcslime.network.SyncDisruptionPayload.broadcastToLabyrinth(over);
    }

    private static Vec3 vec(String s) {
        String[] n = s.split(",");
        return new Vec3(Double.parseDouble(n[0]), Double.parseDouble(n[1]), Double.parseDouble(n[2]));
    }

    /** The low corner of the way from Starlight Strand, which is not in the same place in every world. */
    private static Vec3 strandGate() {
        int chunkX = ArchipelagoTerrain.RIFT_PIVOT_X >> 4, chunkZ = ArchipelagoTerrain.RIFT_PIVOT_Z >> 4;
        int[] off = FixedTemplateStructure.anchorOffset(TerrainKits.StarlightStrand.jigsawRotation(level.getSeed(), chunkX, chunkZ), 32);
        return new Vec3(ArchipelagoTerrain.RIFT_PIVOT_X + off[0] - 198, 30, ArchipelagoTerrain.RIFT_PIVOT_Z + off[1]);
    }

    private static void view(String name, Vec3 eye, Vec3 at, boolean night) { view(name, eye, at, night, level); }

    private static void view(String name, Vec3 eye, Vec3 at, boolean night, ServerLevel in) {
        then(name, 1500, t -> {
            if (t == 0) {
                ShotList.run((IntegratedServer) level.getServer(), "time set " + (night ? 18000 : 6000));
                put(in, eye.add(0, -1.62, 0), at, true);
            }
            if (t < 30 || whole < 12 && t < 1200) return false;
            shot(name);
            BlockPos b = BlockPos.containing(eye);
            BlockState eyes = in.getBlockState(b);
            McSlimeMod.LOGGER.info("[MAP] {} at {}: {} slimes within 48 blocks{}", name, b.toShortString(), in.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.BaseSlimeEntity.class, new AABB(b).inflate(48)).size(), eyes.isAir() ? "" : ", the eye is in " + eyes);
            return true;
        });
        once(name + " taken", 3, () -> {});
    }

    private static void shot(String name) {
        mc.execute(() -> Screenshot.grab(mc.gameDirectory, "labyrinth_map_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[MAP] {}", msg.getString())));
    }

    /** Puts the player's feet there and lets it look at a place. */
    private static void put(Vec3 feet, Vec3 at, boolean fly) { put(level, feet, at, fly); }

    private static void put(ServerLevel in, Vec3 feet, Vec3 at, boolean fly) {
        Vec3 d = at.subtract(feet.add(0, 1.62D, 0));
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        if (fly && !p.getAbilities().mayfly) safe(true);
        p.getAbilities().flying = fly;
        p.onUpdateAbilities();
        p.teleportTo(in, feet.x, feet.y, feet.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    // --- where one stands, and what one clicks

    private record Stand(Vec3 feet, BlockHitResult hit) {}

    private static String path(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(); }

    /** The height of the ground in this cell if a player can stand in it, or NaN. */
    private static double ground(BlockPos b) {
        VoxelShape in = level.getBlockState(b).getCollisionShape(level, b), under = level.getBlockState(b.below()).getCollisionShape(level, b.below());
        double y = !in.isEmpty() ? in.max(Direction.Axis.Y) <= 0.6 ? b.getY() + in.max(Direction.Axis.Y) : Double.NaN
                : !under.isEmpty() && under.max(Direction.Axis.Y) >= 0.4 ? b.getY() - 1 + under.max(Direction.Axis.Y) : Double.NaN;
        if (Double.isNaN(y) || !level.getFluidState(b).isEmpty()) return Double.NaN;
        return level.noBlockCollision(p, new AABB(b.getX() + 0.2, y + 0.01, b.getZ() + 0.2, b.getX() + 0.8, y + 1.81, b.getZ() + 0.8)) ? y : Double.NaN;
    }

    /** The nearest place to stand from which the crosshair can be on something {@code good}, within {@code reach} of the eye. */
    private static Stand stand(BlockPos around, List<Vec3> aims, double reach, Predicate<BlockHitResult> good) {
        int r = (int) Math.ceil(reach) + 1;
        List<BlockPos> cells = new ArrayList<>();
        BlockPos.betweenClosed(around.offset(-r, -r, -r), around.offset(r, r, r)).forEach(b -> cells.add(b.immutable()));
        cells.sort(Comparator.comparingDouble(b -> Math.abs(b.distSqr(around) - 9)));
        for (BlockPos b : cells) {
            double y = ground(b);
            if (Double.isNaN(y)) continue;
            Vec3 feet = new Vec3(b.getX() + 0.5, y, b.getZ() + 0.5), eye = feet.add(0, 1.62, 0);
            for (Vec3 at : aims) {
                if (eye.distanceTo(at) > reach) continue;
                BlockHitResult hit = level.clip(new ClipContext(eye, at.add(at.subtract(eye).normalize().scale(0.3)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getLocation().distanceTo(eye) <= reach && good.test(hit)) return new Stand(feet, hit);
            }
        }
        return null;
    }

    /** Where one stands to click the thing whose main block is {@code at}, or any part of it. */
    private static Stand before(BlockPos at) {
        String own = path(level.getBlockState(at));
        List<Vec3> aims = new ArrayList<>();
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-5, -5, -5), at.offset(5, 5, 5))) {
            BlockState s = level.getBlockState(b);
            if (path(s).startsWith(own) && !s.getShape(level, b).isEmpty()) aims.add(s.getShape(level, b).bounds().getCenter().add(Vec3.atLowerCornerOf(b)));
        }
        return stand(at, aims, 4.5, h -> path(level.getBlockState(h.getBlockPos())).startsWith(own));
    }

    private static void click(Stand s, ItemStack with) {
        p.setItemInHand(InteractionHand.MAIN_HAND, with);
        p.gameMode.useItemOn(p, level, p.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, s.hit());
    }

    // --- doors

    /** Cells of a doorway: x0, y0, z0, x1, y1, z1. A slanted one has a seventh number. */
    private static int blocked(int[] d) {
        int n = 0;
        for (BlockPos b : BlockPos.betweenClosed(d[0], d[1], d[2], d[3], d[4], d[5])) if (!level.getBlockState(b).getCollisionShape(level, b).isEmpty()) n++;
        return n;
    }

    /** Whether a player fits through it somewhere: two free cells over each other, all the way through its thickness. */
    private static boolean free(int[] d) {
        boolean alongX = d[3] - d[0] <= d[5] - d[2];
        for (int w = alongX ? d[2] : d[0]; w <= (alongX ? d[5] : d[3]); w++) for (int y = d[1]; y < d[4]; y++) {
            boolean all = true;
            for (int k = alongX ? d[0] : d[2]; k <= (alongX ? d[3] : d[5]) && all; k++) {
                BlockPos b = alongX ? new BlockPos(k, y, w) : new BlockPos(w, y, k);
                all = level.noBlockCollision(p, new AABB(b.getX() + 0.2, y + 0.55, b.getZ() + 0.2, b.getX() + 0.8, y + 1.8, b.getZ() + 0.8));
            }
            if (all) return true;
        }
        return false;
    }

    private static boolean open(int[] d, int was) { return d.length > 6 ? was - blocked(d) >= 6 : free(d); }

    private static Vec3 middle(int[] d) { return new Vec3((d[0] + d[3] + 1) / 2.0, (d[1] + d[4] + 1) / 2.0, (d[2] + d[5] + 1) / 2.0); }

    /** The doorway from seven blocks before it, where there is room to look from; {@code from} says which side is tried first. */
    private static void look(String name, int[] d, Vec3 from) {
        then("picture of " + name, 400, t -> {
            if (t == 0) {
                Vec3 m = middle(d);
                boolean alongX = d.length > 6 || d[3] - d[0] <= d[5] - d[2];
                Vec3 best = null;
                for (double far : new double[] {7, 5.5, 4.5, 9}) for (int side : from.subtract(m).dot(alongX ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1)) >= 0 ? new int[] {1, -1} : new int[] {-1, 1}) {
                    Vec3 eye = m.add(alongX ? side * far : 0.3, 0.4, alongX ? 0.3 : side * far);
                    if (best == null && level.getBlockState(BlockPos.containing(eye)).isAir() && level.noBlockCollision(p, new AABB(eye, eye).inflate(0.4))
                            && level.clip(new ClipContext(eye, m.add(alongX ? side * 1.2 : 0, 0, alongX ? 0 : side * 1.2), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) best = eye;
                }
                if (best == null) { McSlimeMod.LOGGER.info("[MAP] no room for a picture of {}", name); return true; }
                put(best.add(0, -1.62, 0), m, true);
            }
            if (t < 20 || quiet < 8 && t < 300) return false;
            if (t >= 20) shot("door_" + name);
            return true;
        });
        once("", 2, () -> {});
    }

    /** Waits until what is round the player is there and alive. True once it is. */
    private static boolean alive(BlockPos at, int t) {
        return t > 15 && level.isPositionEntityTicking(at) && level.isLoaded(at);
    }

    /**
     * Works one thing and looks at what it opens. {@code times} clicks with {@code with}, then up to 240 ticks for the doorways {@code ways} to be open and
     * {@code also} to be true.
     */
    private static void work(String name, BlockPos at, Item with, int times, BooleanSupplier then, int[]... ways) {
        BooleanSupplier also = then != null || ways.length > 0 ? then : () -> level.getBlockState(at).getValueOrElse(com.pryuan.mcslime.block.PlortStatueBlock.ACTIVATED, false);
        int[] began = {-1}, was = new int[ways.length];
        Vec3[] from = {Vec3.ZERO};
        then(name, 1200, t -> {
            if (t == 0) { level.getChunk(at); put(Vec3.atBottomCenterOf(at).add(0, 4, 0), Vec3.atCenterOf(at), true); return false; }
            if (began[0] < 0) {
                if (!alive(at, t)) return false;
                for (int i = 0; i < ways.length; i++) {
                    was[i] = blocked(ways[i]);
                    check(ways[i].length > 6 ? was[i] > 3 : !free(ways[i]), name + ": shut before, doorway " + (i + 1) + " of " + ways.length);
                }
                if (also != null) check(!also.getAsBoolean(), name + ": not done before");
                Stand s = before(at);
                if (!check(s != null, name + ": one can stand and click it, " + at.toShortString())) return true;
                from[0] = s.feet();
                put(s.feet(), s.hit().getLocation(), false);
                began[0] = t;
                return false;
            }
            int k = t - began[0];
            if (k >= 8 && (k - 8) % 6 == 0 && (k - 8) / 6 < times) {
                Stand s = before(at);
                if (s != null) click(s, with == null ? ItemStack.EMPTY : new ItemStack(with, Math.min(with.getDefaultMaxStackSize(), 32)));
            }
            if (k < 10 + 6 * times) return false;
            boolean all = also == null || also.getAsBoolean();
            for (int i = 0; i < ways.length; i++) all &= open(ways[i], was[i]);
            if (!all && k < 600 + 6 * times) return false;   // the far end of a long beam is still being made, the first time one is there
            for (int i = 0; i < ways.length; i++) check(open(ways[i], was[i]), name + ": opens doorway " + (i + 1) + " of " + ways.length);
            if (also != null) check(also.getAsBoolean(), name + ": does what it is for");
            return true;
        });
        for (int i = 0; i < ways.length; i++) {
            int n = i;
            look(name.replace(' ', '_') + (ways.length > 1 ? "_" + (n + 1) : ""), ways[n], middle(ways[n]).add(0.1, 0, 0.1));
        }
    }

    private static BooleanSupplier flag(String f) { return () -> LinkNodeManager.isUnlocked(level, f); }

    private record Projector(BlockPos at, Direction facing, boolean diagonal) {}

    private static Projector ray(int x, int y, int z, Direction facing, boolean diagonal) { return new Projector(new BlockPos(x, y, z), facing, diagonal); }

    /** A light puzzle: puts the projectors down one after the other, turns each by clicks, and waits for what the orb's flag opens. */
    private static void puzzle(String name, BlockPos orb, String f, List<Projector> rays, int[]... ways) {
        for (int i = 0; i < rays.size(); i++) {
            Projector r = rays.get(i);
            int n = i + 1, last = rays.size();
            int[] began = {-1, 0};
            then(name + " projector " + n, 900, t -> {
                if (t == 0) { level.getChunk(r.at()); put(Vec3.atBottomCenterOf(r.at()).add(0, 3, 0), Vec3.atCenterOf(r.at()), true); return false; }
                if (began[0] < 0) {
                    if (!alive(r.at(), t)) return false;
                    if (n == last) check(!LinkNodeManager.isUnlocked(level, f), name + ": not solved before the last projector");
                    BlockPos under = r.at().below();
                    double top = level.getBlockState(under).getShape(level, under).isEmpty() ? 1 : level.getBlockState(under).getShape(level, under).max(Direction.Axis.Y);
                    Vec3 mid = new Vec3(r.at().getX() + 0.5, under.getY() + top, r.at().getZ() + 0.5);
                    Stand s = stand(r.at(), List.of(mid, mid.add(0.3, 0, 0), mid.add(-0.3, 0, 0), mid.add(0, 0, 0.3), mid.add(0, 0, -0.3)), 4.5,
                            h -> h.getBlockPos().equals(under) && h.getDirection() == Direction.UP || h.getBlockPos().equals(r.at()) && level.getBlockState(r.at()).canBeReplaced());
                    if (!check(s != null, name + ": one can put projector " + n + " at " + r.at().toShortString() + ", there is " + path(level.getBlockState(r.at())) + " on " + path(level.getBlockState(under)))) return true;
                    put(s.feet(), s.hit().getLocation(), false);
                    click(s, new ItemStack(McSlimeItems.RADIANT_PROJECTOR_ITEM.get(), 3));
                    began[0] = t;
                    return false;
                }
                BlockState is = level.getBlockState(r.at());
                if (!(is.getBlock() instanceof RadiantProjectorBlock)) { check(false, name + ": projector " + n + " does not stand, but " + is); return true; }
                if (is.getValue(RadiantProjectorBlock.FACING) == r.facing() && is.getValue(RadiantProjectorBlock.DIAGONAL) == r.diagonal()) return t > began[0] + 15;
                if ((t - began[0]) % 4 == 0 && began[1]++ < 9) { Stand s = before(r.at()); if (s != null) click(s, ItemStack.EMPTY); }
                return false;
            });
        }
        int[] was = new int[ways.length];
        then(name + " solved", 400, t -> {
            if (t == 0) for (int i = 0; i < ways.length; i++) was[i] = blocked(ways[i]);
            boolean all = LinkNodeManager.isUnlocked(level, f);
            for (int[] w : ways) all &= free(w);
            if (!all && t < 360) return false;
            check(LinkNodeManager.isUnlocked(level, f), name + ": the light is in the orb, " + orb.toShortString() + " " + level.getBlockState(orb).getValueOrElse(LightOrbBlock.ACTIVATED, false));
            for (int i = 0; i < ways.length; i++) check(open(ways[i], was[i]), name + ": opens doorway " + (i + 1));
            return true;
        });
        for (int i = 0; i < ways.length; i++) look(name.replace(' ', '_') + (i > 0 ? "_" + (i + 1) : ""), ways[i], middle(ways[i]).add(0.1, 0, 0.1));
    }

    /** An unstable wall: a Nullifier on the floor before it. */
    private static void wall(String name, int... d) {
        int[] began = {-1};
        then(name, 900, t -> {
            BlockPos mid = BlockPos.containing(middle(d));
            if (t == 0) { level.getChunk(mid); put(middle(d).add(d[3] - d[0] < d[5] - d[2] ? 4 : 0, 0, d[3] - d[0] < d[5] - d[2] ? 0 : 4), middle(d), true); return false; }
            if (began[0] < 0) {
                if (!alive(mid, t)) return false;
                check(!free(d), name + ": shut before");
                boolean alongX = d[3] - d[0] < d[5] - d[2];
                for (int y = d[1]; y >= d[1] - 1; y--) for (int off = 1; off <= 2; off++) for (int side : new int[] {1, -1}) for (int w = 0; w <= (alongX ? d[5] - d[2] : d[3] - d[0]); w++) {
                    BlockPos b = alongX ? new BlockPos(side > 0 ? d[3] + off : d[0] - off, y, d[2] + w) : new BlockPos(d[0] + w, y, side > 0 ? d[5] + off : d[2] - off), under = b.below();
                    if (!level.getBlockState(b).canBeReplaced() || !level.getBlockState(under).isFaceSturdy(level, under, Direction.UP)) continue;
                    Stand s = stand(b, List.of(Vec3.atBottomCenterOf(b)), 4.5, h -> h.getBlockPos().equals(under) && h.getDirection() == Direction.UP || h.getBlockPos().equals(b));
                    if (s == null) continue;
                    put(s.feet(), s.hit().getLocation(), false);
                    click(s, new ItemStack(McSlimeItems.NULLIFIER.get()));
                    if (!path(level.getBlockState(b)).equals("nullifier")) continue;
                    began[0] = t;
                    return false;
                }
                check(false, name + ": no place for a Nullifier before it");
                return true;
            }
            if (!free(d) && t - began[0] < 100) return false;
            check(free(d), name + ": a Nullifier opens it");
            return true;
        });
        look(name.replace(' ', '_'), d, middle(d).add(0.1, 0, 0.1));
    }

    /** Lets the player fall from here, with nothing that guards it but what the place has. */
    private static void fall(String name, Vec3 from, AABB into) {
        int[] still = {0};
        double[] y = {0};
        then(name, 900, t -> {
            if (t == 0) { level.getChunk(BlockPos.containing(from)); put(from, from.add(0, -5, 0.5), true); return false; }
            if (t < 60 || t < 300 && quiet < 5) return false;
            if (p.getAbilities().mayfly) { safe(false); p.setHealth(p.getMaxHealth()); p.getFoodData().setFoodLevel(20); y[0] = p.getY(); return false; }
            still[0] = Math.abs(p.getY() - y[0]) < 0.02 ? still[0] + 1 : 0;
            y[0] = p.getY();
            if (still[0] < 15 && !(p.isInWater() && t > 500)) return false;
            check(into.contains(p.position()) && p.getHealth() >= p.getMaxHealth(), name + ": lands unhurt at " + p.blockPosition().toShortString() + ", health " + p.getHealth());
            shot("fall_" + name.replace(' ', '_'));
            safe(true);
            return true;
        });
    }

    /** Drops the player on a bounce bloom: it must throw them over the edge of the next disc. */
    private static void bounce(String name, Vec3 on, double edge) {
        double[] top = {-999};
        then(name, 600, t -> {
            if (t == 0) { level.getChunk(BlockPos.containing(on)); put(on.add(0, 2, 0), on, true); return false; }
            if (t < 60 || t < 300 && quiet < 5) return false;
            if (p.getAbilities().mayfly) { safe(false); return false; }
            if (p.getY() > on.y + 2.1) top[0] = Math.max(top[0], p.getY());
            if (top[0] < 0 && t < 500 || p.getY() > top[0] - 1 && t < 500) return false;
            check(top[0] >= edge + 1, name + ": throws one to " + Math.round(top[0] * 10) / 10.0 + ", the next floor is at " + edge);
            safe(true);
            return true;
        });
    }

    /** Stands on a pad until it has taken the player away, and looks at where that is. */
    private static void travel(String name, ServerLevel in, BlockPos hidden, Predicate<ServerPlayer> there) {
        int[] began = {-1};
        then(name, 1500, t -> {
            BlockPos pad = in.getBlockState(hidden.above()).getBlock() instanceof StoryPortalBlock ? hidden.above() : hidden;   // a Gordo's pad comes up one block
            if (t == 0) { in.getChunk(pad); put(in, Vec3.atBottomCenterOf(pad).add(0, 2.5, 0), Vec3.atBottomCenterOf(pad).add(3, 2.5, 0), true); return false; }
            if (began[0] < 0 && p.level() != in) { put((ServerLevel) p.level(), p.position(), p.position().add(4, 1.6, 0), false); began[0] = t; return false; }   // hovering over the pad was enough for it
            if (began[0] < 0) {
                if (t < 30 || !in.isPositionEntityTicking(pad)) return false;
                BlockState s = in.getBlockState(pad);
                if (!check(s.getBlock() instanceof StoryPortalBlock && in.getBlockEntity(pad) instanceof StoryPortalBlockEntity be && be.isPortalUnlocked(in), name + ": the pad is there and open, " + s)) return true;
                put(in, Vec3.atBottomCenterOf(pad).add(0, s.getShape(in, pad).max(Direction.Axis.Y), 0), Vec3.atBottomCenterOf(pad).add(3, 1.6, 0), false);
                began[0] = t;
                return false;
            }
            if (p.level() == in && p.position().distanceTo(Vec3.atBottomCenterOf(pad)) < 8 && t - began[0] < 400) return false;
            if (!check(there.test(p), name + ": arrives at " + p.level().dimension().identifier() + " " + p.blockPosition().toShortString())) return true;
            return true;
        });
        once(name + " arrived", 60, () -> {});
        then(name + " seen", 400, t -> { if (t < 20 || quiet < 8 && t < 300) return false; shot("arrive_" + name.replace(' ', '_')); check(p.onGround() || p.isInWater(), name + ": stands on the ground there, " + p.blockPosition().toShortString()); return true; });
    }

    private static boolean near(ServerPlayer who, BlockPos at, double far) { return who.level() == level && who.position().distanceTo(Vec3.atBottomCenterOf(at)) < far; }

    // --- the course

    private static JsonObject map() {
        try (InputStream in = LabyrinthMap.class.getResourceAsStream("/data/mcslime/labyrinth/map.json")) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BlockPos at(JsonElement e) { var a = e.getAsJsonArray(); return new BlockPos(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()); }

    /** From the overworld's story gate through to the labyrinth: the real gate of this world, wherever it was generated. */
    private static void gate(String name, String structure, String link, String way) {
        then(name + " gate", 1200, t -> {
            ServerLevel over = level.getServer().overworld();
            if (t == 0) { safe(true); return !check(ShowcaseTeleports.teleport(p, "story/" + structure), name + ": the overworld has its gate"); }
            if (t < 60) return false;
            BlockPos[] pad = {null};
            BlockPos c = p.blockPosition();
            var box = new net.minecraft.world.level.levelgen.structure.BoundingBox(c);   // the whole structure: the Waterworks' gate is 236 blocks long
            for (int dx = -14; dx <= 14; dx++) for (int dz = -14; dz <= 14; dz++)
                over.getChunk((c.getX() >> 4) + dx, (c.getZ() >> 4) + dz, net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS).getAllStarts().forEach((s, start) -> {
                    var key = over.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(s);
                    if (start.isValid() && key != null && key.getPath().equals("story_" + structure)) box.encapsulate(start.getBoundingBox());
                });
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++)
                List.copyOf(over.getChunk(cx, cz).getBlockEntitiesPos()).forEach(b -> { if (over.getBlockEntity(b) instanceof StoryPortalBlockEntity s && s.getTargetLinkId().equals(link) && (pad[0] == null || over.getBlockState(b).getValue(StoryPortalBlock.PART).beam())) pad[0] = b.immutable(); });
            if (!check(pad[0] != null, name + ": its pad stands within " + box)) return true;
            StoryPortalBlockEntity be = (StoryPortalBlockEntity) over.getBlockEntity(pad[0]);
            if (!be.getUnlockFlag().isEmpty() && !be.isPortalUnlocked(over)) { McSlimeMod.LOGGER.info("[MAP] {} is locked by {}: unlocked for this run", name, be.getUnlockFlag()); LinkNodeManager.unlock(over, be.getUnlockFlag()); }
            LabyrinthMap.Arrival a = LabyrinthMap.get().arrival(way);
            List<Named> rest = new ArrayList<>(STEPS.subList(step + 1, STEPS.size()));
            STEPS.subList(step + 1, STEPS.size()).clear();
            travel(name, over, pad[0], who -> near(who, a.at(), 3));
            STEPS.addAll(rest);
            return true;
        });
    }

    // --- two players

    /** Does something with the guest in the place of this window's own player. */
    private static void guest(java.util.function.Consumer<ServerPlayer> what) {
        ServerPlayer own = p, g = own.level().getServer().getPlayerList().getPlayers().stream().filter(o -> o != own).findFirst().orElseThrow();
        p = g;
        try { what.accept(g); } finally { p = own; }
    }

    private static boolean guestIsThere() { return p.level().getServer().getPlayerList().getPlayers().size() == 2; }

    /** The guest stands there, and {@code then} comes true within half a minute. */
    private static void withGuest(String name, Vec3 feet, Vec3 at, boolean fly, int wait, Runnable begin, BooleanSupplier then) {
        then(name, 1500, t -> {
            if (t == 0) { level.getChunk(BlockPos.containing(feet)); guest(g -> { safe(true); put(level, feet, at, fly); }); put(feet.add(0, 3, 0), at, true); return false; }
            if (t < wait || !level.isPositionEntityTicking(BlockPos.containing(feet))) return false;
            if (t == wait && begin != null) begin.run();
            if (t < wait + 20 || !then.getAsBoolean() && t < wait + 620) return false;
            return check(then.getAsBoolean(), name) || true;
        });
        once("", 60, () -> {});   // the other window sees it too
    }

    /** With the window of MCSLIME_CAPTURE_STAGE=labyrinth_guest ({@link LabyrinthGuestStage}), which joins this one: what one works, both must have. */
    private static void two() {
        var server = level.getServer();
        then("the guest comes", 12000, t -> {
            if (t == 0) {
                server.setUsesAuthentication(false);   // both are this computer's test players; nobody else can reach it
                try { server.getConnection().startTcpServerListener(java.net.InetAddress.getByAddress(new byte[] {127, 0, 0, 1}), LabyrinthGuestStage.PORT); } catch (IOException e) { throw new IllegalStateException(e); }
                McSlimeMod.LOGGER.info("[MAP] open for the guest");
            }
            if (t % 400 == 399) McSlimeMod.LOGGER.info("[MAP] (waiting)");
            if (t == 7000 && !guestIsThere()) { check(false, "the guest does not come"); STEPS.subList(step + 1, STEPS.size()).clear(); return true; }
            return guestIsThere();
        });
        then("the guest goes through the gate", 2400, t -> {
            ServerLevel over = server.overworld();
            if (t == 0) { guest(g -> { safe(true); check(ShowcaseTeleports.teleport(g, "story/ev_labyrinth_gate"), "the overworld has its gate"); }); return false; }
            if (t < 80) return false;
            BlockPos pad = new BlockPos(-1800, 94, -630);
            BlockPos on = BlockPos.betweenClosedStream(pad.offset(-8, -6, -8), pad.offset(8, 12, 8)).map(BlockPos::immutable).filter(b -> over.getBlockEntity(b) instanceof StoryPortalBlockEntity s && s.getTargetLinkId().equals(LAVA_DIM)).findFirst().orElse(null);
            if (t == 80) {
                if (!check(on != null, "the gate's pad")) return true;
                LinkNodeManager.unlock(over, ((StoryPortalBlockEntity) over.getBlockEntity(on)).getUnlockFlag());
            }
            if (t == 120) guest(g -> put(over, Vec3.atBottomCenterOf(on).add(0, 0.1, 0), Vec3.atCenterOf(on).add(4, 1, 0), false));
            boolean[] there = {false};
            guest(g -> there[0] = g.level() == level);
            return there[0] && t > 120 && check(true, "the guest is in the labyrinth");
        });
        once("", 60, () -> guest(g -> put(g.position().add(3, 3, 0), g.position(), true)));
        once("", 60, () -> { Vec3[] at = {null}; guest(g -> at[0] = g.position()); put(at[0].add(0, 2, 3), at[0], true); });
        withGuest("one feeds the statue, the other stands at its door", new Vec3(375.5, 94, 53.5), new Vec3(379, 94.5, 53.5), true, 60, null, () -> true);
        work("boom statue to the golden tunnel", new BlockPos(374, 98, 52), plort(SlimeSpecies.BOOM), 1, flag("gate:lava_gold_tunnel"), new int[] {377, 93, 53, 381, 97, 54});
        then("the guest walks through the steel gate", 900, t -> {
            if (t == 0) { guest(g -> { safe(true); put(level, new Vec3(-243.5, 80.5, 228.5), new Vec3(-256, 80.5, 228.5), true); }); put(new Vec3(-240.5, 81, 228.5), new Vec3(-256, 78, 228.5), true); return false; }
            if (t == 120) guest(g -> { g.getAbilities().flying = false; g.onUpdateAbilities(); put(level, new Vec3(-247.5, 77.1, 228.5), new Vec3(-262, 77.1 + 1.62, 228.5), false); });
            if (t < 140) return false;
            boolean[] through = {false};
            guest(g -> through[0] = g.getX() < -258.5);
            return through[0] && check(true, "the guest is through the steel gate at last");
        });
        once("", 40, () -> {});
        withGuest("the guest presses the golden bell's button itself", new Vec3(62.5, 79.1, -48.2), new Vec3(62.5, 79, -50), false, 60, null, () -> level.getBlockState(LabyrinthGuestStage.BELL).getBlock() instanceof LabyrinthBigBellBlock);
        withGuest("this player rings the bell beside the guest", new Vec3(62.5, 79.1, -48.2), new Vec3(63, 80, -56), false, 60, () -> check(LabyrinthBigBellBlock.ring(level, LabyrinthGuestStage.BELL, new Vec3(1, 0, 0), p), "the bell rings"), flag("harmonizer:gold"));
        withGuest("this player turns a map device on beside the guest", new Vec3(65.5, 116, 85), new Vec3(65.5, 114, 82), true, 60, () -> com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, "node:laby_hub"), flag("node:laby_hub"));
        BlockPos jar = LabyrinthMap.get().placed().stream().filter(b -> b.state().getBlock() instanceof com.pryuan.mcslime.block.LabyrinthJarBlock && !b.state().getValue(com.pryuan.mcslime.block.LabyrinthJarBlock.AFLOAT)
                && level.getBlockState(b.at().east()).isAir()).map(LabyrinthMap.Placed::at).findFirst().orElseThrow();
        withGuest("the guest breaks a jar with its own hand", Vec3.atBottomCenterOf(jar).add(1.3, 0.3, 0), Vec3.atCenterOf(jar), true, 60, null, () -> level.getBlockState(jar).getValueOrElse(com.pryuan.mcslime.block.LabyrinthJarBlock.BROKEN, false));
        withGuest("the guest rides the platform that this player lets down", new Vec3(-99.5, 127.1, -37.5), new Vec3(-97, 128, -35), false, 80, () -> com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, "gate:dream_pathway_platform"), () -> {
            boolean[] low = {false};
            guest(g -> low[0] = g.getY() < 118.6 && g.getY() > 117.4);
            return low[0];
        });
        withGuest("the guest's zone is disrupted", new Vec3(244, 97, 85), new Vec3(244, 93, 93), true, 60, () -> disrupt("mcslime:labyrinth_lava_depths"), () -> true);
        once("", 60, () -> disrupt(null));
        then("one falls into the clouds, the other does not", 900, t -> {
            if (t == 0) { guest(g -> { safe(false); put(level, new Vec3(14.5, 94.1, 57.5), new Vec3(14, 95, 50), false); }); put(new Vec3(17.5, 97, 57.5), new Vec3(14, 95, 50), true); return false; }
            if (t == 80) guest(g -> put(level, new Vec3(14.5, 40, 300.5), new Vec3(14, 30, 310), false));
            if (t < 120) return false;
            boolean[] up = {false};
            guest(g -> up[0] = g.getY() > 60 && g.isAlive());
            if (!up[0] && t < 700) return false;
            check(up[0] && p.getY() > 90, "the guest that falls into the clouds is put back, and only it");
            guest(g -> safe(true));
            return true;
        });
        battle();
        then("the guest leaves and comes back", 2400, t -> {
            if (t == 0) { guest(g -> put(level, new Vec3(62.5, 79.1, -48.2), new Vec3(63, 80, -56), false)); put(new Vec3(62.5, 82, -47), new Vec3(63, 80, -56), true); return false; }
            if (t == 60) com.pryuan.mcslime.progression.LinkNodeManager.unlock(level, LabyrinthGuestStage.LEAVE);
            if (t == 61) gone[0] = false;
            if (t < 61) return false;
            if (!guestIsThere()) { gone[0] = true; return false; }
            if (!gone[0]) return false;
            guest(g -> check(g.level() == level && g.position().distanceTo(new Vec3(62.5, 79.1, -48.2)) < 4, "the guest comes back where it left, at " + g.blockPosition().toShortString()));
            return true;
        });
        once("", 200, () -> {});
    }

    private static final boolean[] gone = {false};

    /** Both in the hall when the battle begins; it goes on while one of them is there, and ends when both are away. */
    private static void battle() {
        var arena = new com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena[1];
        withGuest("both are in the core's hall", new Vec3(70.5, 116, -540), new Vec3(60, 118, -540), true, 100, null, () -> (arena[0] = com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.get(level).at(p.position())) != null);
        withGuest("the battle begins with both", new Vec3(70.5, 116, -540), new Vec3(60, 118, -540), true, 60, () -> com.pryuan.mcslime.mechanic.corefight.CoreFight.start(level, arena[0], com.pryuan.mcslime.progression.ProgressionSavedData.get(level.getServer().overworld())), () -> {
            var f = com.pryuan.mcslime.mechanic.corefight.CoreFight.in(level, arena[0]);
            return f != null && f.bossBar().getPlayers().size() == 2;
        });
        then("this player leaves the hall, the guest stays", 900, t -> {
            if (t == 0) { put(new Vec3(14.5, 97, 57.5), new Vec3(14, 95, 50), true); return false; }
            if (t < 260) return false;
            var f = com.pryuan.mcslime.mechanic.corefight.CoreFight.in(level, arena[0]);
            check(f != null && f.bossBar().getPlayers().size() == 1, "the battle goes on for the one who is still there");
            return true;
        });
        then("the guest leaves it too", 900, t -> {
            if (t == 0) { guest(g -> put(level, new Vec3(16.5, 97, 57.5), new Vec3(14, 95, 50), true)); return false; }
            if (com.pryuan.mcslime.mechanic.corefight.CoreFight.in(level, arena[0]) != null && t < 600) return false;
            return check(com.pryuan.mcslime.mechanic.corefight.CoreFight.in(level, arena[0]) == null, "with nobody left the battle is over") || true;
        });
    }

    /** A steel door is shut until somebody walks up to it. */
    private static void steel(String name, Vec3 far, Vec3 near, int... door) {
        then(name, 500, t -> {
            if (t == 0) { level.getChunk(BlockPos.containing(far)); put(far, middle(door), true); return false; }
            if (t == 100) { check(!free(door), name + ": shut while nobody is near"); put(near, middle(door), false); }
            if (t < 120 || !free(door) && t < 300) return false;
            check(free(door), name + ": opens by itself");
            return true;
        });
    }

    private static void flow() {
        LabyrinthMap map = LabyrinthMap.get();
        gate("lava entrance", "ev_labyrinth_gate", LAVA_DIM, "lava");
        // --- the lava zone
        work("boom statue to the golden tunnel", new BlockPos(374, 98, 52), plort(SlimeSpecies.BOOM), 1, flag("gate:lava_gold_tunnel"), new int[] {377, 93, 53, 381, 97, 54});
        steel("steel door", new Vec3(320, 94, 80), new Vec3(320, 93.1, 72.3), 318, 93, 69, 321, 96, 69);
        work("rock statue, east door", new BlockPos(299, 94, 78), plort(SlimeSpecies.ROCK), 1, flag("gate:lava_plort_hall_east"), new int[] {304, 95, 84, 305, 99, 88});
        work("rock statue, middle door", new BlockPos(303, 84, 96), plort(SlimeSpecies.ROCK), 1, flag("gate:lava_plort_hall_middle"), new int[] {285, 95, 84, 286, 99, 88});
        work("rock statue, west door", new BlockPos(266, 104, 86), plort(SlimeSpecies.ROCK), 1, flag("gate:lava_plort_hall_west"), new int[] {271, 95, 84, 272, 99, 88});
        work("lava exit switch", new BlockPos(174, 101, 87), null, 1, null, new int[] {166, 101, 85, 167, 105, 89});
        work("lava floor switch", new BlockPos(300, 101, 55), null, 1, flag("switch:lava_floor_switch"), new int[] {306, 101, 53, 306, 104, 56}, new int[] {319, 84, 71, 322, 87, 71});
        work("boom statue at the river", new BlockPos(386, 83, 13), plort(SlimeSpecies.BOOM), 1, flag("gate:lava_river_gem"), new int[] {318, 84, 43, 322, 88, 44});
        work("lava maze switch", new BlockPos(267, 90, 14), null, 1, flag("switch:lava_maze"), new int[] {275, 90, 15, 276, 94, 19}, new int[] {308, 82, 22, 309, 86, 26});
        // --- the sky: the towers' three statues, the gem door, the switch room, the road
        work("garden exit button", new BlockPos(38, 108, 125), null, 1, null, new int[] {36, 110, 114, 40, 114, 115});
        work("tower A button", new BlockPos(62, 111, 88), null, 1, null, new int[] {61, 112, 74, 64, 115, 74}, new int[] {51, 112, 92, 53, 115, 94});
        work("tower B shadow door", new BlockPos(5, 94, 65), McSlimeItems.SHADOW_PLORT.get(), 1, null, new int[] {4, 94, 65, 7, 97, 65});
        int[] gem = {61, 111, 18, 65, 115, 19};
        work("sloomber statue", new BlockPos(62, 137, 47), plort(SlimeSpecies.SLOOMBER), 1, null);
        work("shadow statue", new BlockPos(-3, 129, 16), plort(SlimeSpecies.SHADOW), 1, null);
        then("gem door with two plorts", 300, t -> { if (t == 0) { level.getChunk(new BlockPos(63, 113, 15)); put(new Vec3(63, 112, 12), middle(gem), true); } if (t < 60) return false; check(!free(gem) && !LinkNodeManager.isUnlocked(level, "gate:sky_gem_door"), "gem door: two of the three statues are not enough"); return true; });
        work("twin statue", new BlockPos(-38, 117, 70), plort(SlimeSpecies.TWIN), 1, flag("gate:sky_gem_door"));
        then("gem door", 500, t -> { if (t == 0) { level.getChunk(new BlockPos(63, 113, 15)); put(new Vec3(63, 112, 12), middle(gem), true); } if (t < 60 || !free(gem) && t < 300) return false; check(free(gem), "gem door: open after the third statue"); return true; });
        look("gem_door", gem, new Vec3(63, 113, 0));
        then("no ball yet", 300, t -> { BlockPos b = new BlockPos(63, 118, -115); if (t == 0) { level.getChunk(b); put(new Vec3(63.5, 120, -110), Vec3.atCenterOf(b), true); } if (t < 60) return false; check(!path(level.getBlockState(b)).startsWith("portal_switch"), "the rainbow ball is not there before the switch room's button"); return true; });
        work("switch room button", new BlockPos(63, 149, -66), null, 1, flag(RisingRoute.SWITCH_ROOM), new int[] {61, 153, -79, 65, 157, -78}, new int[] {61, 118, -112, 65, 122, -111});
        once("the ball comes", 40, () -> put(new Vec3(63.5, 120, -110), new Vec3(63.5, 118, -115), true));
        view("road_before", new Vec3(62, 119.9, -116.4), new Vec3(62, 78, -190), false);
        work("rainbow ball", new BlockPos(63, 118, -115), null, 1, flag(RisingRoute.CORE_ROAD));
        once("the clouds go down", 260, () -> put(new Vec3(62, 118.3, -116.4), new Vec3(62, 78, -190), true));
        view("road_after", new Vec3(62, 119.9, -116.4), new Vec3(62, 78, -190), false);
        fall("jump to the road", new Vec3(62.5, 117, -129.5), new AABB(40, 60, -150, 90, 100, -110));
        BlockPos toHall = pad("portal:laby_core_road"), toRoad = pad("portal:laby_core_hall");
        travel("road to the core", level, toHall, who -> who.level() == level && who.getZ() < -505 && who.getZ() > -530);
        then("the hall knows itself", 600, t -> {
            if (t == 0) put(new Vec3(60.5, 116, -520), new Vec3(60.5, 118, -545), true);
            CoreFightArenas.Arena arena = CoreFightArenas.get(level).at(new Vec3(60.5, 116, -530));
            int gigis = level.getEntitiesOfClass(GigiEntity.class, new AABB(60, 112, -540, 61, 113, -539).inflate(44, 47, 44)).size();
            if (t < 60 || (arena == null || gigis != 1) && t < 500) return false;
            check(arena != null && !arena.practice() && gigis == 1, "the core's hall is a battle ground with one Gigi in it: " + arena + ", " + gigis);
            return true;
        });
        view("hall", new Vec3(78.5, 125, -519), new Vec3(58.5, 121, -546), false);
        travel("core back to the road", level, toRoad, who -> who.level() == level && who.getZ() > -445 && who.getZ() < -425);
        // --- the light puzzles from the sky to the Terrarium
        puzzle("puzzle tower", new BlockPos(110, 127, 3), RisingRoute.PUZZLE_TOWER, List.of(ray(113, 127, -19, Direction.EAST, false), ray(121, 127, -19, Direction.SOUTH, false), ray(121, 127, -8, Direction.SOUTH, true)),
                new int[] {115, 115, -28, 119, 119, -27});
        then("the pillars rise", 900, t -> {
            BlockPos top = new BlockPos(141, 115, -88);
            if (t == 0) { level.getChunk(top); put(new Vec3(128, 124, -60), new Vec3(141, 110, -95), true); }
            boolean up = !level.getBlockState(top).getCollisionShape(level, top).isEmpty() && path(level.getBlockState(new BlockPos(153, 116, -102))).equals("light_orb");
            if (t < 60 || !up && t < 800) return false;
            check(up, "the four pillars stand, with the orb on the fourth");
            return true;
        });
        view("pillars", new Vec3(122, 128, -50), new Vec3(150, 112, -105), false);
        puzzle("the four pillars", new BlockPos(153, 116, -102), RisingRoute.BEAM_DOOR, List.of(ray(131, 116, -78, Direction.NORTH, true), ray(141, 116, -88, Direction.NORTH, false), ray(141, 116, -102, Direction.EAST, false)),
                new int[] {166, 110, -130, 169, 116, -125});
        // --- the Terrarium
        work("hunter statue", new BlockPos(400, 147, -130), plort(SlimeSpecies.HUNTER), 1, flag("gate:terr_hunter_door"), new int[] {399, 148, -124, 401, 151, -122, 1});
        work("museum's hanging switch", new BlockPos(390, 169, -167), null, 1, flag("gate:terr_beam_gazebo"), new int[] {475, 155, -169, 475, 159, -165});
        view("pool_emitter", new Vec3(432, 161, -150), new Vec3(413, 161, -167), false);
        view("gazebo_orb", new Vec3(545.5, 169, -163.5), new Vec3(538.5, 168.3, -166.5), false);
        gordo(map.gordos().stream().filter(g -> g.species() == SlimeSpecies.HYPER).findFirst().orElseThrow());
        work("the switch under the Hyper Gordo", new BlockPos(556, 172, -167), null, 1, flag("gate:terr_beam_museum"), new int[] {450, 155, -169, 450, 159, -165});
        view("ceiling_emitter", new Vec3(497, 176, -181), new Vec3(511, 175, -167), false);
        view("museum_orb", new Vec3(402, 174, -177), new Vec3(390, 173, -167.5), false);
        work("angler statue", new BlockPos(536, 165, -121), plort(SlimeSpecies.ANGLER), 1, flag("gate:terr_angler_door"), new int[] {534, 157, -122, 539, 162, -122});
        work("jungle button A", new BlockPos(438, 153, -82), null, 1, flag("switch:terr_jungle_a"), new int[] {434, 144, -67, 438, 147, -63, 1});
        work("jungle button B", new BlockPos(447, 161, -29), null, 1, flag("switch:terr_jungle_b"), new int[] {416, 144, -35, 420, 147, -31, 1});
        work("jungle button C", new BlockPos(463, 152, -34), null, 1, flag("switch:terr_jungle_c"), new int[] {438, 144, -46, 441, 147, -46});
        work("jungle button D", new BlockPos(451, 153, -53), null, 1, flag("switch:terr_jungle_d"), new int[] {449, 144, -54, 449, 147, -51});
        work("jungle button E", new BlockPos(431, 144, -59), null, 1, flag("switch:terr_jungle_e"), new int[] {424, 144, -55, 428, 147, -51, 1});
        work("gold room shadow door", new BlockPos(383, 145, -25), McSlimeItems.SHADOW_PLORT.get(), 1, null, new int[] {381, 144, -25, 385, 148, -25});
        view("gold_room_shadow_door", new Vec3(383.5, 146, -16), new Vec3(383.5, 147, -25), false);
        work("golden room button", new BlockPos(384, 144, -18), null, 1, () -> LinkNodeManager.isUnlocked(level, "switch:terr_gold_pillar") && level.getBlockState(new BlockPos(383, 142, -12)).isAir());
        // --- the Dreamland
        puzzle("dream pathway", new BlockPos(-100, 113, -29), "gate:dream_pathway_platform", List.of(ray(-113, 113, -16, Direction.NORTH, true)));
        once("the gate's pillar goes down", 260, () -> { level.getChunk(new BlockPos(-90, 138, -60)); put(new Vec3(-84, 142, -62), new Vec3(-91, 140, -61), true); });
        puzzle("dream gate", new BlockPos(-68, 139, -73), "labyrinth:dream_gate", List.of(ray(-77, 135, -64, Direction.NORTH, true)), new int[] {-79, 138, -82, -75, 142, -82});
        work("central tower button", new BlockPos(-123, 162, -140), null, 1, flag("switch:dream_central_tower_bridge"));
        work("lighthouse platform button", new BlockPos(-200, 150, -134), null, 1, flag("switch:dream_lighthouse_platform"));
        puzzle("lighthouse west", new BlockPos(-229, 143, -122), "gate:dream_lighthouse_orb_west", List.of(ray(-222, 143, -130, Direction.SOUTH, true)));
        puzzle("lighthouse east", new BlockPos(-214, 143, -103), "gate:dream_lighthouse_orb_east", List.of(ray(-219, 143, -98, Direction.NORTH, true)), new int[] {-238, 152, -107, -238, 155, -104});
        puzzle("dream garden", new BlockPos(-197, 143, -208), "labyrinth:dream_garden", List.of(ray(-216, 143, -238, Direction.EAST, false), ray(-201, 143, -238, Direction.SOUTH, false), ray(-201, 143, -222, Direction.SOUTH, false)),
                new int[] {-206, 143, -204, -202, 147, -204});
        puzzle("wind farm", new BlockPos(-435, 179, -415), "labyrinth:dream_windfarm", List.of(ray(-415, 171, -395, Direction.WEST, true), ray(-425, 175, -405, Direction.WEST, true)), new int[] {-442, 189, -423, -442, 193, -419});
        work("rotunda button", new BlockPos(-349, 154, -121), null, 1, flag("switch:dream_rotunda"), new int[] {-341, 149, -75, -337, 153, -74});
        work("maze shadow door", new BlockPos(-377, 153, 22), McSlimeItems.SHADOW_PLORT.get(), 1, null, new int[] {-379, 153, 22, -376, 156, 22});
        fall("down the shaft to the Waterworks", new Vec3(-302.5, 131, 77.5), new AABB(-330, 74, 50, -270, 92, 110));
        // --- the Waterworks
        steel("steel gate to the bell room", new Vec3(-243.5, 79, 228), new Vec3(-252.5, 77.1, 228), -257, 77, 226, -255, 80, 229);
        bounce("first bloom of the jump route", new Vec3(-298, 87.4, 116), 90.9);
        bounce("second bloom of the jump route", new Vec3(-303, 91.4, 114), 94.9);
        bounce("third bloom of the jump route", new Vec3(-308, 95.4, 112), 98.9);
        then("treasure pod over the jump route", 400, t -> {
            BlockPos pod = new BlockPos(-318, 99, 111);
            if (t == 0) { level.getChunk(pod); put(new Vec3(-315.5, 99, 112.5), Vec3.atCenterOf(pod), false); return false; }
            if (t < 60) return false;
            check(level.getBlockState(pod).getBlock() instanceof com.pryuan.mcslime.block.TreasurePodBlock && Math.abs(p.getY() - 99) < 0.1, "treasure pod over the jump route: one stands before it at " + p.blockPosition().toShortString());
            return true;
        });
        work("rock statue in the courtyard", new BlockPos(-153, 93, 269), plort(SlimeSpecies.ROCK), 1, flag("gate:ww_courtyard_rock"), new int[] {-155, 86, 263, -151, 90, 263});
        work("boom statue at the pavilion", new BlockPos(-115, 70, 188), plort(SlimeSpecies.BOOM), 1, null);
        work("angler statue at the pavilion", new BlockPos(-105, 70, 188), plort(SlimeSpecies.ANGLER), 1, flag("gate:ww_lower_a_pavilion"), new int[] {-112, 69, 192, -108, 73, 192});
        work("rune button", new BlockPos(-117, 79, 242), null, 1, null, new int[] {-127, 84, 241, -127, 90, 246});
        then("the pit's lamp", 900, t -> {
            BlockPos lamp = new BlockPos(-80, 78, 151);
            if (t == 0) { level.getChunk(lamp); put(new Vec3(-79.5, 70, 151.5), new Vec3(-79.5, 78, 151.5), true); return false; }
            if (!alive(lamp, t) || t < 60) return false;
            if (!LinkNodeManager.isUnlocked(level, "gate:ww_lower_b_walkway")) {
                Vec3 mid = new Vec3(-79.5, 77.9, 151.5);
                for (BlockPos b : BlockPos.betweenClosed(-100, 50, 138, -60, 80, 166)) {
                    double y = ground(b);
                    if (Double.isNaN(y)) continue;
                    Vec3 feet = new Vec3(b.getX() + 0.5, y, b.getZ() + 0.5), eye = feet.add(0, 1.62, 0);
                    if (eye.distanceTo(mid) > 24 || !RisingRoutes.jet(level, p, eye, mid.subtract(eye).normalize())) continue;
                    put(feet, mid, false);
                    check(true, "the pit's lamp: the Vacpack's water hits it from " + b.toShortString());
                    return false;
                }
                check(false, "the pit's lamp: nowhere to stand from which the Vacpack's water hits it");
                return true;
            }
            return t > 260;
        });
        view("pit", new Vec3(-94, 56, 159), new Vec3(-76, 50, 148), false);
        gates("tower dish button", new BlockPos(-18, 86, 284), "switch:ww_tower_dish");
        gates("tower lower button", new BlockPos(-44, 81, 284), "switch:ww_tower_lower");
        gates("tower upper button", new BlockPos(-44, 105, 284), "switch:ww_tower_upper", new int[] {6, 113, 281, 7, 117, 285});
        // --- the unstable walls: the core's Gigi gives the Nullifier, so they come after it
        int[][] walls = {{-265, 77, 227, -264, 79, 229}, {-188, 59, 225, -188, 64, 230}, {-44, 69, 201, -44, 74, 206}, {325, 98, -29, 328, 101, -29}, {-381, 153, -32, -381, 158, -28}, {-374, 153, -33, -374, 158, -29},
                {-267, 143, -310, -266, 149, -304}, {-307, 130, -420, -303, 134, -419}, {-463, 189, -424, -462, 195, -418}, {460, 155, -162, 465, 160, -162}, {345, 151, -172, 350, 156, -172}, {510, 155, -204, 517, 165, -204},
                {371, 147, -101, 371, 152, -96}, {403, 155, -11, 403, 160, -6}, {-19, 84, 320, -14, 93, 320}, {40, 90, 10, 40, 96, 13}, {344, 91, 34, 344, 95, 39}};
        for (int i = 0; i < walls.length; i++) wall("unstable wall " + (i + 1), walls[i]);
        // --- bells, Gordos, collectors
        for (var n : com.pryuan.mcslime.progression.MapNodeTracker.LABYRINTH_NODES)
            work("map device " + n.id(), n.pos(), null, 1, () -> level.getBlockState(n.pos()).getValue(com.pryuan.mcslime.block.MapDataNodeBlock.UNLOCKED));
        view("golden_bell_in_its_pool", new Vec3(69.5, 81.5, -56.5), new Vec3(63, 76, -57), false);
        work("golden bell's button", new BlockPos(62, 79, -50), null, 1, () -> level.getBlockState(new BlockPos(63, 78, -57)).getBlock() instanceof LabyrinthBigBellBlock);
        view("golden_bell_up", new Vec3(71, 80.5, -56.5), new Vec3(63, 80, -57), false);
        for (LabyrinthMap.Bell b : map.bells()) {
            String colour = b.color().getSerializedName();
            work("bell " + colour, b.at(), null, 1, flag(PurificationBattleManager.harmonizerFlag(colour)));
        }
        once("all bells", 2, () -> check(PurificationBattleManager.missingHarmonizers(ProgressionSavedData.get(level)).isEmpty(), "all five bells are rung: nothing keeps the battle from starting but the water tank"));
        for (LabyrinthMap.Gordo g : map.gordos()) if (g.species() != SlimeSpecies.HYPER) gordo(g);   // that one was fed for its switch
        travel("out by the Twin pad", level, pad("portal:laby_twin"), who -> who.level().dimension() == Level.OVERWORLD);
        travel("out by the Sloomber pad", level, pad("portal:laby_sloomber"), who -> who.level().dimension() == Level.OVERWORLD);
        travel("out by the Terrarium hall", level, pad("portal:laby_terr_hall"), who -> who.level().dimension() == Level.OVERWORLD);
        collectors();
        // --- the other entrance, and both ways out
        gate("water entrance", "ss_labyrinth_rift", WATER_DIM, "water");
        travel("out of the Waterworks", level, pad("portal:laby_water_return"), who -> who.level().dimension() == Level.OVERWORLD);
        travel("out of the lava zone", level, pad("portal:laby_lava_return"), who -> who.level().dimension() == Level.OVERWORLD);
        once("the sky landing", 120, () -> check(LabyrinthDimension.teleportToSkyLanding(p) && p.level() == level, "the player-built portal lands at " + p.blockPosition().toShortString()));
        then("the sky landing seen", 400, t -> { if (t < 20 || quiet < 8 && t < 300) return false; shot("arrive_sky"); check(p.onGround(), "the player-built portal: stands on the ground, " + p.blockPosition().toShortString()); return true; });
    }

    private static Item plort(SlimeSpecies s) { return McSlimeItems.getPlortItem(s); }

    private static BlockPos pad(String link) {
        for (JsonElement row : map().getAsJsonObject("blocks").getAsJsonArray("story_portal")) {
            JsonObject r = row.getAsJsonObject();
            if (r.get("data").getAsString().contains("{LinkId:\"" + link + "\"")) return at(r.getAsJsonArray("at").get(r.getAsJsonArray("at").size() / 2));
        }
        throw new IllegalStateException("no pad " + link);
    }

    /** A button of the Waterworks' tower: its water gates are blocks that go out of the way. */
    private static void gates(String name, BlockPos at, String f, int[]... ways) {
        List<BlockPos> shut = new ArrayList<>();
        RisingRoute.WATERWORKS_TOWER.gates().stream().filter(g -> g.flag().equals(f)).forEach(g -> shut.add(g.at()));
        BlockState[] was = new BlockState[shut.size()];
        once(name + " before", 40, () -> { level.getChunk(at); put(Vec3.atBottomCenterOf(at).add(0, 4, 0), Vec3.atCenterOf(at), true); });
        once(name + " gates", 2, () -> { for (int i = 0; i < was.length; i++) was[i] = level.getBlockState(shut.get(i)); });
        work(name, at, null, 1, flag(f), ways);
        once(name + " after", 60, () -> {});
        once(name + " gates after", 2, () -> { for (int i = 0; i < was.length; i++) check(!was[i].isAir() && level.getBlockState(shut.get(i)) != was[i], name + ": water gate at " + shut.get(i).toShortString() + " goes from " + was[i] + " to " + level.getBlockState(shut.get(i))); });
    }

    private static void gordo(LabyrinthMap.Gordo g) {
        int[] fed = {0};
        then(g.species().getId() + " Gordo", 2400, t -> {
            if (t == 0) { level.getChunk(g.at()); put(Vec3.atBottomCenterOf(g.at()).add(0, 5, 0), Vec3.atCenterOf(g.at()), true); return false; }
            if (!alive(g.at(), t) || t < 60) return false;
            GordoSlimeEntity it = level.getEntitiesOfClass(GordoSlimeEntity.class, new AABB(g.at()).inflate(6)).stream().filter(e -> e.getSpecies() == g.species()).findFirst().orElse(null);
            if (t == 60) {
                if (!check(it != null, g.species().getId() + " Gordo: stands at " + g.at().toShortString())) return true;
                shot("gordo_" + g.species().getId());
            }
            if (it == null) {
                check(fed[0] > 0, g.species().getId() + " Gordo: burst after " + fed[0] + " foods");
                if (!g.link().isEmpty()) check(LinkNodeManager.isUnlocked(level, g.link()), g.species().getId() + " Gordo: opens its way out, " + g.link());
                return true;
            }
            if (t % 3 == 0 && fed[0] < 120 && it.getFedCount() < it.getFedGoal()) {
                if (g.species().getDiet() == com.pryuan.mcslime.slime.SlimeDiet.MEAT) {   // chickens, as the Vacpack shoots them
                    if (t % 12 != 0) return false;
                    var hen = com.pryuan.mcslime.registry.McSlimeEntities.getChickenType("hen_hen").create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
                    hen.setPos(it.position().add(2, 1, 0));
                    level.addFreshEntity(hen);
                    fed[0]++;
                    return false;
                }
                Item food = BuiltInRegistries.ITEM.stream().filter(i -> { var k = BuiltInRegistries.ITEM.getKey(i); return k.getNamespace().equals(McSlimeMod.MODID) && SlimeFoodRegistry.isSlimeEdibleItem(g.species().getDiet(), k.getNamespace(), k.getPath()); }).findFirst().orElseThrow();
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food));
                p.interactOn(it, InteractionHand.MAIN_HAND, it.position());
                fed[0]++;
            }
            return false;
        });
        once(g.species().getId() + " Gordo burst", 60, () -> {});
    }

    private static void collectors() {
        for (JsonElement row : map().getAsJsonObject("blocks").getAsJsonArray("shadow_plort_collector")) {
            JsonObject r = row.getAsJsonObject();
            BlockPos at = at(r.getAsJsonArray("at").get(0));
            String data = r.get("data").getAsString(), id = data.replaceAll(".*collector_(\\w+).*", "$1");
            int need = Integer.parseInt(data.replaceAll(".*RequiredCount:(\\d+).*", "$1"));
            int[] had = {0};
            BooleanSupplier got = () -> had[0] > 0 && (p.getInventory().getNonEquipmentItems().stream().anyMatch(i -> !i.isEmpty() && !i.is(McSlimeItems.SHADOW_PLORT.get()))
                    || !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(at).inflate(6), e -> !e.getItem().is(McSlimeItems.SHADOW_PLORT.get())).isEmpty());
            once("collector " + id + " first", 1, () -> { p.getInventory().clearContent(); had[0] = 0; });
            Direction front = Direction.byName(r.get("state").getAsString().replaceAll(".*facing=(\\w+).*", "$1"));
            boolean low = id.equals("ww_courtyard");             // it stands down in a round hole: from above its rim
            view("collector_" + id, Vec3.atCenterOf(at).relative(front, low ? 4 : 4.5).add(front.getClockWise().getStepX() * 1.5, low ? 4.5 : 1, front.getClockWise().getStepZ() * 1.5), Vec3.atCenterOf(at), false);
            work("collector " + id, at, McSlimeItems.SHADOW_PLORT.get(), need, () -> { boolean g = got.getAsBoolean(); had[0] = 1; return g; });
        }
    }

    // --- geysers

    private static void geysers() {
        JsonObject blocks = map().getAsJsonObject("blocks");
        for (String kind : List.of("labyrinth_geyser", "labyrinth_geyser_small")) for (JsonElement row : blocks.getAsJsonArray(kind)) {
            JsonObject r = row.getAsJsonObject();
            String state = r.get("state").getAsString();
            for (JsonElement e : r.getAsJsonArray("at")) {
                BlockPos at = at(e);
                if (level.getBlockState(at).isAir()) level.getChunk(at);
                if (!(level.getBlockEntity(at) instanceof com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity g)) continue;
                geyser(kind.replace("labyrinth_", "") + " " + at.toShortString(), at, state);
            }
        }
    }

    private static void geyser(String name, BlockPos at, String state) {
        double[] top = {-999, 0};
        then(name, 900, t -> {
            if (t == 0) { level.getChunk(at); put(Vec3.atBottomCenterOf(at).add(0, 3, 0), Vec3.atBottomCenterOf(at), true); return false; }
            if (!alive(at, t) || t < 60) return false;
            if (p.getAbilities().mayfly) { safe(false); p.setHealth(p.getMaxHealth()); top[1] = at.getY() + 1; put(Vec3.atBottomCenterOf(at).add(0, 1.3, 0), Vec3.atBottomCenterOf(at).add(4, 2, 0), false); return false; }
            if (p.getY() > top[0]) { top[0] = p.getY(); return false; }
            if (top[0] - top[1] < 6 && t < 700) return false;
            if (p.getY() > top[0] - 1.5 && t < 800) return false;
            int room = 0;                                       // some stand under a ceiling: they carry one up to it
            while (room < 40 && level.getBlockState(at.above(room + 1)).getCollisionShape(level, at.above(room + 1)).isEmpty()) room++;
            double want = Math.min(15, room - 3);
            check(top[0] - top[1] >= want, name + ": throws one " + Math.round(top[0] - top[1]) + " blocks up, " + (room < 40 ? "the ceiling is " + room + " up, " : "") + state);
            safe(true);
            return true;
        });
    }
}
