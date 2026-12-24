package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthBrassRingBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * MCSLIME_CAPTURE_STAGE=round_door: SR2's round door in a courtyard of its own, one in each wall and each wall of another zone's stone: shut,
 * open, by day and by night, from the front and the back, in the hand and in the inventory. Pictures round_door_*.png; the films
 * round_door_film_*_000.png … hold one picture for every tick: the game stands still (/tick freeze) until each is drawn.
 */
final class RoundDoorStage {
    private RoundDoorStage() {}

    /** One picture, or with {@code frames} over 1 so many ticks of film: what the server does first, how many ticks the camera and the light get, and what happens at {@code at} of the film. */
    private record Shot(String name, int ready, int frames, CameraType camera, boolean hud, Consumer<IntegratedServer> first, int at, Consumer<IntegratedServer> then) {
        Shot(String name, Consumer<IntegratedServer> first) {
            this(name, 25, 1, CameraType.FIRST_PERSON, false, first, -1, s -> {});
        }
    }

    /** A door by its front's middle cell; the hole's foot lies two blocks over the floor. */
    private record Door(BlockPos middle, Direction facing) {
        /** So far before the wall, right of the door's middle as one sees it from there, and over it. */
        Vec3 at(double out, double right, double up) {
            return Vec3.atCenterOf(middle).add(Vec3.atLowerCornerOf(facing.getUnitVec3i()).scale(out + 0.5)).add(Vec3.atLowerCornerOf(facing.getCounterClockWise().getUnitVec3i()).scale(right)).add(0, up, 0);
        }
    }

    private static final int Y = 150, HALF = 8, BEFORE = 8, FILM = BEFORE + LabyrinthRoundDoorBlockEntity.SINK + 14;
    private static final BlockPos C = new BlockPos(0, Y, 0);
    private static final Door MAIN = door(Direction.NORTH), WEST = door(Direction.WEST), SOUTH = door(Direction.SOUTH), EAST = door(Direction.EAST);

    private static Door door(Direction wall) {
        return new Door(C.relative(wall, HALF + 1).above(4), wall.getOpposite());
    }

    private static final List<Shot> SHOTS = List.of(
            new Shot("01_shut_front", 130, 1, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, MAIN, 8.0, 0, -0.9); }, -1, s -> {}),
            new Shot("02_shut_near", s -> see(s, MAIN, 3.6, -1.2, -0.3)),
            new Shot("03_shut_askew", s -> see(s, MAIN, 4.6, 4.8, -0.6)),
            new Shot("04_shut_edge", s -> look(player(s), s.overworld(), MAIN.at(1.6, -2.2, 0.4), MAIN.at(0, -4.2, 1.2))),
            new Shot("05_shut_back", s -> see(s, MAIN, -8.0, 0.8, -0.6)),
            new Shot("06_shut_west_indigo", s -> see(s, WEST, 8.0, 0, -0.9)),
            new Shot("07_shut_south_wine", s -> see(s, SOUTH, 8.0, 0, -0.9)),
            new Shot("08_shut_east_pale", s -> see(s, EAST, 8.0, 0, -0.9)),
            new Shot("09_shut_night", s -> { run(s, "time set 18000"); see(s, MAIN, 8.0, 0, -0.9); }),
            new Shot("10_shut_night_near", s -> see(s, MAIN, 3.8, 2.4, -0.4)),
            new Shot("film_1_front", 25, FILM, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); see(s, MAIN, 7.2, 1.6, -0.7); }, BEFORE, s -> open(s, MAIN)),
            new Shot("film_2_near", 25, FILM, CameraType.FIRST_PERSON, false, s -> see(s, EAST, 3.4, -1.4, 0.2), BEFORE, s -> open(s, EAST)),
            new Shot("film_3_back", 25, FILM, CameraType.FIRST_PERSON, false, s -> see(s, WEST, -7.0, 2.0, -0.2), BEFORE, s -> open(s, WEST)),
            new Shot("11_open_front", s -> see(s, MAIN, 8.0, 0, -0.9)),
            new Shot("12_open_near", s -> see(s, MAIN, 3.6, -1.2, -0.3)),
            new Shot("13_open_askew", s -> see(s, MAIN, 4.6, 4.8, -0.6)),
            new Shot("14_open_back", s -> see(s, MAIN, -8.0, 0.8, -0.6)),
            new Shot("15_open_in_the_tube", s -> look(player(s), s.overworld(), MAIN.at(-1.6, 0, -0.8), MAIN.at(8, 0.6, -1.6))),
            new Shot("16_open_8_blocks_a", s -> see(s, EAST, 7.9, 0.6, -0.9)),
            new Shot("17_open_8_blocks_b", s -> see(s, EAST, 8.0, 0.7, -0.9)),
            new Shot("18_open_with_a_player", 25, 1, CameraType.THIRD_PERSON_BACK, false, s -> look(player(s), s.overworld(), MAIN.at(0.6, 0.8, -0.88), MAIN.at(-8, 0, -0.9)), -1, s -> {}),
            new Shot("19_open_night", s -> { run(s, "time set 18000"); see(s, MAIN, 8.0, 0, -0.9); }),
            new Shot("20_in_the_hand", 40, 1, CameraType.FIRST_PERSON, true, s -> { run(s, "time set 6000"); hold(s); see(s, SOUTH, 8.0, 0, -0.9); }, -1, s -> {}),
            new Shot("21_carried_front", 20, 1, CameraType.THIRD_PERSON_FRONT, false, s -> look(player(s), s.overworld(), Vec3.atBottomCenterOf(C).add(0, 1.62, 0), Vec3.atBottomCenterOf(C).add(0, 1.4, 8)), -1, s -> {}),
            new Shot("22_carried_back", 20, 1, CameraType.THIRD_PERSON_BACK, false, s -> look(player(s), s.overworld(), Vec3.atBottomCenterOf(C).add(0, 1.62, 0), Vec3.atBottomCenterOf(C).add(0, 1.4, -8)), -1, s -> {}),
            new Shot("23_inventory", 40, 1, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), -1, s -> {}));                     // in creative the other inventory opens

    private static int next, waited, frame;
    private static boolean started, inventory, still, stepping;
    /** How many frames were drawn; and when the tick of this picture was over (-1: not yet). */
    private static long frames, drawn = -1;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now < 5 || mc.level == null || mc.player == null) return;
        if (!started) {
            started = true;
            mc.getWindow().setWindowed(1708, 960);
            mc.options.fov().set(70);
            mc.getTutorial().setStep(TutorialSteps.NONE);
            NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> frames++);
        }
        if (next == SHOTS.size()) {
            if (waited++ == 20) mc.stop();
            return;
        }
        if (!inventory && mc.gui.screen() != null) return;       // on the way there
        Shot s = SHOTS.get(next);
        if (waited == 0) {
            mc.options.setCameraType(s.camera);
            if (mc.gui.hud.isHidden() == s.hud) mc.gui.hud.toggle();
            server.execute(() -> s.first.accept(server));
        }
        if (next == 0 && waited == 60) server.execute(() -> relight(server.overworld()));                   // the light is worked out once more with the player there, on both sides
        if (next == 0 && waited == 90) relight(mc.level);
        if (waited == s.ready - 15 && s.name.endsWith("inventory")) {
            inventory = true;
            mc.gui.setScreen(new InventoryScreen(mc.player));
        }
        if (waited < s.ready) { waited++; return; }
        if (s.frames > 1) { film(mc, server, s); return; }
        save(mc, "round_door_" + s.name);
        next++;
        waited = 0;
    }

    /** Holds the game, then for every picture: one tick, two frames drawn, the picture. */
    private static void film(Minecraft mc, IntegratedServer server, Shot s) {
        if (!still) {
            still = true;
            server.execute(() -> run(server, "tick freeze"));
        } else if (!stepping) {
            if (!mc.level.tickRateManager().isFrozen() || mc.level.tickRateManager().runsNormally()) return;   // not standing still yet
            boolean then = frame == s.at;
            stepping = true;
            server.execute(() -> {
                if (then) s.then.accept(server);
                run(server, "tick step 1");
            });
        } else if (drawn < 0) {
            if (mc.level.tickRateManager().runsNormally()) drawn = frames;
        } else if (frames >= drawn + 2) {
            save(mc, "round_door_%s_%03d".formatted(s.name, frame));
            stepping = false;
            drawn = -1;
            if (++frame < s.frames) return;
            server.execute(() -> run(server, "tick unfreeze"));
            still = false;
            frame = waited = 0;
            next++;
        }
    }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void run(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void look(ServerPlayer p, ServerLevel level, Vec3 eye, Vec3 at) {
        Vec3 d = at.subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(level, eye.x, eye.y - 1.62D, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    /** The eye so far before the wall, right of the door's middle and over it; it looks at the middle. */
    private static void see(IntegratedServer server, Door d, double out, double right, double up) {
        look(player(server), server.overworld(), d.at(out, right, up), d.at(out < 0 ? -2 : 0, 0, 0));
    }

    private static void open(IntegratedServer server, Door d) {
        McSlimeMod.LOGGER.info("[RDOOR] opens: {}", LabyrinthRoundDoorBlock.open(server.overworld(), d.middle));
    }

    private static void hold(IntegratedServer server) {
        ServerPlayer p = player(server);
        p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
        int slot = 0;
        for (String name : List.of("labyrinth_round_door", "labyrinth_copper_gate", "labyrinth_floor_button", "portal_switch", "labyrinth_arch_lamp"))
            p.getInventory().setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(McSlimeMod.id(name))));
        p.getInventory().setSelectedSlot(0);
    }

    private static void relight(Level level) {
        for (BlockPos p : BlockPos.betweenClosed(C.offset(-HALF - 3, -1, -HALF - 14), C.offset(HALF + 3, 10, HALF + 3)))
            if (!level.getBlockState(p).isAir()) level.getLightEngine().checkBlock(p);
    }

    /** A courtyard open to the sky, 17 by 17; each wall two blocks thick with a round door in a hole 5 by 5 and the gold ring round it. Behind the northern one lies a room without a roof. */
    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        BlockState paving = McSlimeBlocks.LABYRINTH_SKY_PAVING.get().defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(C.offset(-HALF - 2, -1, -HALF - 13), C.offset(HALF + 2, -1, HALF + 2))) level.setBlock(p, paving, 2);
        List<Door> doors = List.of(MAIN, WEST, SOUTH, EAST);
        List<String> stones = List.of("labyrinth_sky_smooth", "labyrinth_indigo_brick", "labyrinth_wine_brick", "labyrinth_pale_brick");
        for (int i = 0; i < 4; i++) {
            Door d = doors.get(i);
            BlockState stone = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(stones.get(i))).defaultBlockState();
            for (int deep = 0; deep < 2; deep++) for (int a = -HALF - (i % 2 == 0 ? 2 : 0); a <= HALF + (i % 2 == 0 ? 2 : 0); a++) for (int y = -4; y <= 5; y++) {
                if (Math.abs(a) > 2 || Math.abs(y) > 2) level.setBlock(d.middle.relative(d.facing, -deep).relative(d.facing.getCounterClockWise(), a).above(y), stone, 2);
            }
            LabyrinthBrassRingBlock ring = McSlimeBlocks.labyrinthBrassRing(9);
            LabyrinthBrassRingBlock.place(level, LabyrinthBrassRingBlock.bottomLeftFromBottomMiddle(d.middle.relative(d.facing).below(4), d.facing, 9), d.facing, ring, Block.UPDATE_CLIENTS);
            McSlimeBlocks.LABYRINTH_ROUND_DOOR.get().cells(d.middle, d.facing).forEach((p, s) -> level.setBlock(p, s, 3));
            McSlimeMod.LOGGER.info("[RDOOR] {} in {}: {}", d, stones.get(i), level.getBlockEntity(d.middle.below(2)));
        }
        BlockState step = McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState();
        BlockState half = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id("labyrinth_sky_smooth_slab")).defaultBlockState();
        for (int i = 0; i < 4; i++) for (int x = -4; x <= 4; x++) {                                     // half a block a step up to the hole's foot
            BlockPos p = new BlockPos(x, Y, -HALF + i);
            int halves = 4 - i;
            for (int h = 0; h < 2; h++) level.setBlock(p.above(h), halves >= 2 * h + 2 ? step : halves == 2 * h + 1 ? half : Blocks.AIR.defaultBlockState(), 2);
        }
        BlockState inside = McSlimeBlocks.LABYRINTH_INDIGO_BRICK.get().defaultBlockState();
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF - 13; z <= -HALF - 3; z++) {
            for (int y = 0; y < 2; y++) level.setBlock(new BlockPos(x, Y + y, z), paving, 2);
            if (Math.abs(x) == HALF || z == -HALF - 13) for (int y = 2; y < 10; y++) level.setBlock(new BlockPos(x, Y + y, z), inside, 2);
        }
    }

    private static void save(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[RDOOR] {}", msg.getString()));
    }
}
