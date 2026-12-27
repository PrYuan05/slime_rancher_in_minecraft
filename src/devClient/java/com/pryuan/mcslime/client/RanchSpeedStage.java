package com.pryuan.mcslime.client;

import static com.pryuan.mcslime.client.ShotList.look;
import static com.pryuan.mcslime.client.ShotList.player;
import static com.pryuan.mcslime.client.ShotList.run;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.DynamicZoneBlock;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.GardenDomeBlock;
import com.pryuan.mcslime.block.GardenDomeBlockEntity;
import com.pryuan.mcslime.block.PlortIntakeBlock;
import com.pryuan.mcslime.block.PlortMarketDisplayBlockEntity;
import com.pryuan.mcslime.block.PlortPriceSignBlock;
import com.pryuan.mcslime.block.RefineryBlock;
import com.pryuan.mcslime.block.SiloBlock;
import com.pryuan.mcslime.block.SiloBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * How long a picture takes with the ranch's machines in view (MCSLIME_CAPTURE_STAGE=ranch_speed, MCSLIME_CAPTURE_SEED=777): an empty lawn, a ranch of 66
 * machines, then many of them, always seen from the same place. Three rounds; the times are in the log, marked [SPEED]. Only what the older build has too is
 * used here, so the same file measures the machines before and after a change of their models.
 */
final class RanchSpeedStage {
    static final String STAGE = "ranch_speed";
    private static final int GRASS = 120, G = GRASS + 1, HALF = 30, STEP = 4, SETTLE = 120, MEASURE = 160, FIRST = 1200;
    private static final Direction SOUTH = Direction.SOUTH;

    private RanchSpeedStage() {}

    private interface Kind { void put(ServerLevel level, BlockPos at); }

    /** {@code step}: so many blocks from one to the next. */
    private record Scene(String name, int count, List<Kind> kinds, int step) {
        Scene(String name, int count, List<Kind> kinds) { this(name, count, kinds, STEP); }
    }

    private static final List<Kind> TOWERS = List.of(RanchSpeedStage::feeder, RanchSpeedStage::collector, RanchSpeedStage::music);
    private static final List<Kind> LINKS = List.of((level, at) -> level.setBlock(at, McSlimeBlocks.MARKET_LINK.get().defaultBlockState(), 3),
            (level, at) -> level.setBlock(at, McSlimeBlocks.REFINERY_LINK.get().defaultBlockState(), 3));
    private static final List<Kind> SMALL = List.of(RanchSpeedStage::intake, RanchSpeedStage::dome, RanchSpeedStage::harvester, RanchSpeedStage::sign);
    private static final List<Kind> ALL = join(TOWERS, LINKS, SMALL, List.of(RanchSpeedStage::silo, RanchSpeedStage::refinery));

    /** The empty lawn first, so that a slow moment of the computer shows. */
    private static final List<Scene> ROUND = List.of(new Scene("empty", 0, ALL), new Scene("ranch", 66, ALL), new Scene("many", 225, ALL), new Scene("towers", 100, TOWERS),
            new Scene("links", 100, LINKS), new Scene("small", 100, SMALL), new Scene("silos", 100, List.of(RanchSpeedStage::silo)), new Scene("six_silos", 6, List.of(RanchSpeedStage::silo), 8), new Scene("refineries", 100, List.of(RanchSpeedStage::refinery)));
    private static final int ROUNDS = 3;
    /** All rounds one after the other. MCSLIME_SPEED_SCENES=small,six_silos: the empty lawn and only these. */
    private static final List<Scene> SCENES = rounds(System.getenv("MCSLIME_SPEED_SCENES"));

    private static List<Scene> rounds(String only) {
        List<String> names = only == null || only.isBlank() ? List.of() : List.of(only.split(","));
        List<Scene> out = new ArrayList<>();
        for (int i = 0; i < ROUNDS; i++) for (Scene s : ROUND) if (names.isEmpty() || s.count == 0 || names.contains(s.name)) out.add(s);
        return out;
    }

    private static final List<Long> FRAMES = new ArrayList<>();
    private static long lastFrame;
    private static boolean started, timing, vsync, over, hidden;
    /** A scene is measured once more if the window was minimised meanwhile: the game draws no more than ten pictures a second then. So often at most. */
    private static int again = 40;
    private static int distance, limit, next = -1, since, quiet;
    private static InactivityFpsLimit idle;
    private static volatile boolean placed;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now < 5 || mc.level == null || mc.player == null || over) return;
        if (!started) {
            started = true;
            begin(mc, server);
            return;
        }
        if (!placed) return;
        since++;
        hidden |= mc.getWindow().isIconified();
        if (next < 0) {                                          // the country round the lawn has to be there before anything is measured
            quiet = mc.levelRenderer.hasRenderedAllSections() ? quiet + 1 : 0;
            if (since < 300 || quiet < 60 && since < FIRST) return;
            McSlimeMod.LOGGER.info("[SPEED] all drawn after {} ticks", since);
            go(server, 0);
            return;
        }
        if (since == SETTLE) {
            FRAMES.clear();
            timing = true;
        } else if (since == SETTLE + MEASURE) {
            timing = false;
            if (hidden && again-- > 0) go(server, next);
            else tell(mc, SCENES.get(next));
        } else if (since == SETTLE + MEASURE + 5) {
            if (next + 1 < SCENES.size()) go(server, next + 1);
            else end(mc);
        }
    }

    private static void begin(Minecraft mc, IntegratedServer server) {
        distance = mc.options.renderDistance().get();
        limit = mc.options.framerateLimit().get();
        vsync = mc.options.enableVsync().get();
        idle = mc.options.inactivityFpsLimit().get();
        mc.options.renderDistance().set(8);
        mc.options.framerateLimit().set(260);
        mc.options.enableVsync().set(false);
        mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        mc.options.fov().set(70);
        mc.getWindow().setWindowed(1708, 960);
        mc.getTutorial().setStep(TutorialSteps.NONE);
        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> {
            long now = System.nanoTime();
            if (timing) FRAMES.add(now - lastFrame);
            lastFrame = now;
        });
        server.execute(() -> {
            ServerLevel level = server.overworld();
            run(server, "gamerule spawn_mobs false");
            run(server, "gamerule advance_time false");
            run(server, "time set 6000");
            SlimeWeatherManager.applyWeather(level, SlimeWeatherType.CLEAR, 72000);
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
            for (int x = -HALF - 2; x <= HALF + 2; x++) for (int z = -HALF - 2; z <= HALF + 2; z++) {
                level.setBlock(new BlockPos(x, GRASS - 1, z), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(new BlockPos(x, GRASS, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = G; y < G + 6; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
            }
            player(server).setGameMode(GameType.SPECTATOR);
            look(server, new Vec3(0.5, G + 22, 54), new Vec3(0.5, G, 2));
            placed = true;
        });
    }

    private static void go(IntegratedServer server, int scene) {
        next = scene;
        since = 0;
        placed = hidden = false;
        server.execute(() -> {
            try {
                build(server.overworld(), SCENES.get(scene));
                run(server, "kill @e[type=item]");
            } catch (RuntimeException e) {
                McSlimeMod.LOGGER.error("[SPEED] {} was not built", SCENES.get(scene).name, e);
            } finally {
                placed = true;
            }
        });
    }

    private static void build(ServerLevel level, Scene scene) {
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) for (int y = G; y < G + 9; y++) {
            BlockPos p = new BlockPos(x, y, z);
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
        }
        List<BlockPos> places = new ArrayList<>();
        for (int x = -HALF + 2; x <= HALF - 2; x += scene.step) for (int z = -HALF + 2; z <= HALF - 2; z += scene.step) places.add(new BlockPos(x, G, z));
        places.sort(Comparator.comparingInt((BlockPos p) -> p.getX() * p.getX() + p.getZ() * p.getZ()).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        for (int i = 0; i < scene.count; i++) scene.kinds.get(i % scene.kinds.size()).put(level, places.get(i));
    }

    private static void tell(Minecraft mc, Scene scene) {
        long[] f = FRAMES.stream().mapToLong(Long::longValue).sorted().toArray();
        double sum = Arrays.stream(f).sum() / 1e6;
        int round = next / (SCENES.size() / ROUNDS) + 1;
        McSlimeMod.LOGGER.info(String.format(Locale.ROOT, "[SPEED] round %d %s machines %d: frames %d, mean %.3f ms, middle %.3f ms, 95 of 100 under %.3f ms%s", round, scene.name, scene.count,
                f.length, sum / f.length, f[f.length / 2] / 1e6, f[(int) (f.length * 0.95)] / 1e6, hidden ? " (minimised)" : ""));
        Screenshot.grab(mc.gameDirectory, "ranch_speed_" + round + "_" + scene.name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
    }

    private static void end(Minecraft mc) {
        over = true;
        mc.options.renderDistance().set(distance);
        mc.options.framerateLimit().set(limit);
        mc.options.enableVsync().set(vsync);
        mc.options.inactivityFpsLimit().set(idle);
        mc.options.save();
        mc.stop();
    }

    // ------------------------------------------------------------------------------------------------ one of each

    private static void feeder(ServerLevel level, BlockPos at) {
        DynamicZoneBlock.placeTower(level, at, McSlimeBlocks.AUTO_FEEDER.get(), SOUTH);
        if (level.getBlockEntity(at) instanceof DynamicZoneBlockEntity be) be.insertFood(new ItemStack(McSlimeItems.SLIME_CARROT.get(), 40));
    }

    private static void collector(ServerLevel level, BlockPos at) {
        DynamicZoneBlock.placeTower(level, at, McSlimeBlocks.PLORT_COLLECTOR.get(), SOUTH);
        if (level.getBlockEntity(at) instanceof DynamicZoneBlockEntity be) {
            be.setItem(0, new ItemStack(McSlimeItems.PINK_PLORT.get(), 7));
            be.setItem(1, new ItemStack(McSlimeItems.HONEY_PLORT.get(), 24));
            be.syncToClients();
        }
    }

    private static void music(ServerLevel level, BlockPos at) { DynamicZoneBlock.placeTower(level, at, McSlimeBlocks.SLIME_MUSIC_BOX.get(), SOUTH); }

    private static void intake(ServerLevel level, BlockPos at) { level.setBlock(at, McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState().setValue(PlortIntakeBlock.FACING, SOUTH), 3); }

    private static void dome(ServerLevel level, BlockPos at) {
        level.setBlock(at, McSlimeBlocks.GARDEN_DOME.get().defaultBlockState().setValue(GardenDomeBlock.FACING, SOUTH), 3);
        if (level.getBlockEntity(at) instanceof GardenDomeBlockEntity be) be.updateDisplay(new ItemStack(McSlimeItems.SLIME_CARROT.get()), 16, 49);
    }

    private static void harvester(ServerLevel level, BlockPos at) { level.setBlock(at, McSlimeBlocks.HARVESTER.get().defaultBlockState().setValue(DynamicZoneBlock.FACING, SOUTH), 3); }

    private static void sign(ServerLevel level, BlockPos at) {
        level.setBlock(at, McSlimeBlocks.PLORT_PRICE_SIGN.get().defaultBlockState().setValue(PlortPriceSignBlock.FACING, SOUTH), 3);
        if (level.getBlockEntity(at) instanceof PlortMarketDisplayBlockEntity be) be.setDisplaySnapshot("pink", 3, -1);
    }

    private static void silo(ServerLevel level, BlockPos at) {
        SiloBlock.placeWhole(level, at, SOUTH, 4);
        if (level.getBlockEntity(at) instanceof SiloBlockEntity be) for (int slot = 0; slot < be.slotCount(); slot += 2) be.insertInto(slot, new ItemStack(McSlimeItems.PINK_PLORT.get(), 7 + slot));
    }

    private static void refinery(ServerLevel level, BlockPos at) {
        BlockPos middle = at.above();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            level.setBlock(middle.offset(x, -1, z), McSlimeBlocks.REFINERY_BASE.get().defaultBlockState(), 3);
            if (x != 0 || z != 0) level.setBlock(middle.offset(x, 0, z), McSlimeBlocks.REFINERY_CASING.get().defaultBlockState(), 3);
            if (Math.abs(x) + Math.abs(z) <= 1) level.setBlock(middle.offset(x, 1, z), McSlimeBlocks.REFINERY_CASING.get().defaultBlockState(), 3);
        }
        level.setBlock(middle.south(), McSlimeBlocks.REFINERY.get().defaultBlockState().setValue(RefineryBlock.FACING, SOUTH), 3);
        RefineryBlock.formStructure(level, middle.south(), SOUTH);
    }

    @SafeVarargs
    private static List<Kind> join(List<Kind>... parts) { return Arrays.stream(parts).flatMap(List::stream).toList(); }
}
