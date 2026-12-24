package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.disruption.UnstablePortals;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * MCSLIME_CAPTURE_STAGE=unstable_wall: the unstable walls' film where walls stand: the Waterworks courtyard's 6 x 6 and the corridor's 3 x 3 of two
 * layers, both in the real buildings, and one 3 wide and 5 high with a round top; and the unstable portal's golden ball before two of them. Pictures unstable_wall_*.png; of the films
 * unstable_wall_film_*_000.png … each picture is drawn while the game stands still (/tick freeze).
 */
final class UnstableWallStage {
    private UnstableWallStage() {}

    /** One picture, or {@code frames} of a film with so many ticks between two; {@code at} each frame the server may do something first. */
    private record Shot(String name, int ready, int frames, int ticks, CameraType camera, boolean hud, Consumer<IntegratedServer> first, Film at) {
        Shot(String name, Consumer<IntegratedServer> first) {
            this(name, 25, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
        }
    }

    private interface Film {
        void at(IntegratedServer server, int frame);
    }

    /** A wall by its lowest corner and its size; one looks at it along x, from the side of the higher coordinates. */
    private record Wall(BlockPos low, int deep, int high, int wide) {
        /** So far before its front, right of its middle and over it. */
        Vec3 at(double out, double right, double up) {
            return new Vec3(low.getX() + deep + out, low.getY() + high / 2.0 + up, low.getZ() + wide / 2.0 - right);
        }
    }

    // both buildings' own coordinates (origin_mod_y100 in their *_mechs.json), moved so that the courtyard's wall is at 0, 100, -3
    private static final BlockPos YARD = new BlockPos(-192, 43, 185).offset(188, 41, -228), HALL = new BlockPos(-304, 69, 165).offset(145, 23, -228);
    private static final Wall COURT = new Wall(new BlockPos(0, 100, -3), 1, 6, 6), CORRIDOR = new Wall(new BlockPos(-120, 100, -1), 2, 3, 3), ROUND = new Wall(new BlockPos(100, 100, 0), 2, 5, 3);
    private static final BlockPos NULLIFIER = COURT.low.offset(1, 0, 1);
    /** The portal's two cells and the one over them, before the courtyard's wall and beside the round one. */
    private static final Wall PORTAL = new Wall(new BlockPos(4, 100, 0), 1, 3, 1), DARK = new Wall(new BlockPos(105, 100, -3), 1, 3, 1);

    private static final List<Shot> SHOTS = List.of(
            new Shot("01_courtyard_front", 160, 1, 0, CameraType.FIRST_PERSON, false, s -> { build(s); see(s, COURT, 9, 0, -1.2); }, (s, i) -> {}),
            new Shot("02_courtyard_near", s -> see(s, COURT, 3.4, -1.0, -1.2)),
            new Shot("03_courtyard_askew", s -> see(s, COURT, 4.6, 5.0, -1.2)),
            new Shot("04_courtyard_back", s -> see(s, COURT, -4.6, 0.6, -1.2)),
            new Shot("05_courtyard_8_blocks_a", s -> see(s, COURT, 8.0, 0.6, -1.2)),
            new Shot("06_courtyard_8_blocks_b", s -> see(s, COURT, 8.1, 0.7, -1.2)),
            new Shot("07_corridor_front", 60, 1, 0, CameraType.FIRST_PERSON, false, s -> see(s, CORRIDOR, 4.5, 0, 0.3), (s, i) -> {}),
            new Shot("08_corridor_near", s -> see(s, CORRIDOR, 2.2, 0.9, 0.3)),
            new Shot("09_corridor_back", s -> see(s, CORRIDOR, -7.0, 0.6, 0.3)),
            new Shot("10_round_front", 60, 1, 0, CameraType.FIRST_PERSON, false, s -> see(s, ROUND, 6.5, 0, -0.6), (s, i) -> {}),
            new Shot("11_round_askew", s -> see(s, ROUND, 3.6, 3.2, -0.6)),
            new Shot("12_round_night", s -> { run(s, "time set 18000"); see(s, ROUND, 6.5, 1.0, -0.6); }),
            new Shot("film_1_flow", 40, 108, 5, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); see(s, COURT, 7.4, 1.4, -1.2); }, (s, i) -> {}),
            new Shot("film_2_opens", 25, 60, 1, CameraType.FIRST_PERSON, false, s -> see(s, COURT, 7.4, 1.4, -1.2), (s, i) -> {
                if (i == 12) s.overworld().setBlock(NULLIFIER, McSlimeBlocks.NULLIFIER.get().defaultBlockState(), 3);
                if (i == 36) s.overworld().setBlock(NULLIFIER, Blocks.AIR.defaultBlockState(), 3);
            }),
            new Shot("13_portal_front", 40, 1, 0, CameraType.FIRST_PERSON, false, s -> { portal(s, PORTAL); see(s, PORTAL, 4.6, 0, 0.1); }, (s, i) -> {}),
            new Shot("14_portal_askew", s -> { portal(s, PORTAL); see(s, PORTAL, 3.0, 3.2, 0.1); }),
            new Shot("15_portal_near", s -> { portal(s, PORTAL); see(s, PORTAL, 1.6, 0.3, 0.1); }),
            new Shot("16_portal_from_above", s -> { portal(s, PORTAL); see(s, PORTAL, 2.6, 0.4, 3.0); }),
            new Shot("17_portal_8_blocks_a", s -> { portal(s, PORTAL); see(s, PORTAL, 8.0, 0.6, 0.1); }),
            new Shot("18_portal_8_blocks_b", s -> { portal(s, PORTAL); see(s, PORTAL, 8.1, 0.7, 0.1); }),
            new Shot("19_portal_dark", 60, 1, 0, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 18000"); portal(s, DARK); see(s, DARK, 4.6, -1.0, 0.1); }, (s, i) -> {}),
            new Shot("film_3_portal", 40, 96, 2, CameraType.FIRST_PERSON, false, s -> { run(s, "time set 6000"); portal(s, PORTAL); see(s, PORTAL, 4.6, 0, 0.1); }, (s, i) -> {}),
            new Shot("film_4_portal_opens", 25, 24, 1, CameraType.FIRST_PERSON, false, s -> { clear(s, PORTAL); see(s, PORTAL, 4.6, 0, 0.1); }, (s, i) -> { if (i == 4) portal(s, PORTAL); }),
            new Shot("20_in_the_hand", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> { hold(s); see(s, ROUND, 6.5, 0, -0.6); }, (s, i) -> {}),
            new Shot("21_inventory", 40, 1, 0, CameraType.FIRST_PERSON, true, s -> player(s).setGameMode(GameType.SURVIVAL), (s, i) -> {}));              // in creative the other inventory opens

    private static int next, waited, frame;
    private static boolean started, inventory, still, stepping;
    /** How many frames were drawn; and when the ticks of this picture were over (-1: not yet). */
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
        if (waited == 30 && s.ready >= 60) server.execute(() -> relight(server.overworld(), server.getPlayerList().getPlayers().getFirst().blockPosition()));   // the light is worked out once more with the player there, on both sides
        if (waited == 45 && s.ready >= 60) relight(mc.level, mc.player.blockPosition());
        if (waited == s.ready - 15 && s.name.endsWith("inventory")) {
            inventory = true;
            mc.gui.setScreen(new InventoryScreen(mc.player));
        }
        if (waited < s.ready) { waited++; return; }
        if (s.frames > 1) { film(mc, server, s); return; }
        save(mc, "unstable_wall_" + s.name);
        next++;
        waited = 0;
    }

    /** Holds the game, then for every picture: its ticks, two frames drawn, the picture. */
    private static void film(Minecraft mc, IntegratedServer server, Shot s) {
        if (!still) {
            still = true;
            server.execute(() -> run(server, "tick freeze"));
        } else if (!stepping) {
            if (!mc.level.tickRateManager().isFrozen() || mc.level.tickRateManager().runsNormally()) return;   // not standing still yet
            int now = frame;
            stepping = true;
            server.execute(() -> {
                s.at.at(server, now);
                run(server, "tick step " + s.ticks);
            });
        } else if (drawn < 0) {
            if (mc.level.tickRateManager().runsNormally()) drawn = frames + 2 * s.ticks;
        } else if (frames >= drawn + 2 && !mc.level.tickRateManager().runsNormally()) {
            save(mc, "unstable_wall_%s_%03d".formatted(s.name, frame));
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

    /** The eye so far before the wall, right of its middle and over it; it looks at the middle. */
    private static void see(IntegratedServer server, Wall w, double out, double right, double up) {
        ServerPlayer p = player(server);
        Vec3 eye = w.at(out, right, up), d = w.at(0, 0, 0).subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(server.overworld(), eye.x, eye.y - 1.62D, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    /** A new portal, with all its time before it. */
    private static void portal(IntegratedServer server, Wall w) {
        clear(server, w);
        UnstablePortals.open(server.overworld(), w.low);
    }

    private static void clear(IntegratedServer server, Wall w) {
        for (int y = 0; y < 2; y++) server.overworld().setBlock(w.low.above(y), Blocks.AIR.defaultBlockState(), 3);
    }

    private static void hold(IntegratedServer server) {
        ServerPlayer p = player(server);
        p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
        p.getInventory().setItem(0, new ItemStack(McSlimeBlocks.UNSTABLE_WALL.get()));
        p.getInventory().setItem(1, new ItemStack(McSlimeBlocks.UNSTABLE_PORTAL.get()));
        p.getInventory().setItem(2, new ItemStack(McSlimeBlocks.NULLIFIER.get()));
        p.getInventory().setSelectedSlot(0);
    }

    private static void relight(Level level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-14, -4, -14), at.offset(14, 10, 14))) if (!level.getBlockState(p).isAir()) level.getLightEngine().checkBlock(p);
    }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        for (var e : List.of(java.util.Map.entry("ww_courtyard", YARD), java.util.Map.entry("ww_corridor", HALL))) {
            var building = server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/" + e.getKey())).orElseThrow();
            building.placeInWorld(level, e.getValue(), e.getValue(), new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        BlockState stone = McSlimeBlocks.LABYRINTH_INDIGO_BRICK.get().defaultBlockState();
        for (int y = -1; y < 9; y++) for (int z = -6; z < 9; z++) for (int x = 0; x < (y < 0 ? 12 : 2); x++) level.setBlock(ROUND.low.offset(x, y, z), stone, 2);
        for (Wall w : List.of(COURT, CORRIDOR, ROUND)) for (int x = 0; x < w.deep; x++) for (int y = 0; y < w.high; y++) for (int z = 0; z < w.wide; z++)
            if (w != ROUND || y < 4 || z == 1) level.setBlock(w.low.offset(x, y, z), McSlimeBlocks.UNSTABLE_WALL.get().defaultBlockState(), 2);
        McSlimeMod.LOGGER.info("[UWALL] courtyard at {}, corridor at {}", YARD, HALL);
    }

    private static void save(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[UWALL] {}", msg.getString()));
    }
}
