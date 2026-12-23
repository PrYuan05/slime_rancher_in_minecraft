package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.NullifierBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * MCSLIME_CAPTURE_STAGE=nullifier_look: the Nullifier's looks. By day on a floor of its own (idle from all sides, put down before an unstable
 * wall, close to a wall, in the hand, carried), then in the vault's dark room beside the real unstable wall, at last in the inventory. Pictures
 * nlook_*.png; the films nlook_film_*_000.png … hold one picture for every tick: the game stands still (/tick freeze) until each is drawn, as
 * it could not draw and save twenty a second.
 */
final class NullifierLookStage {
    private NullifierLookStage() {}

    /** One picture, or with {@code frames} over 1 so many ticks of film: what the server does first, how many ticks the camera and the light get, and what happens at {@code at} of the film. */
    private record Shot(String name, boolean vault, int ready, int frames, CameraType camera, boolean hud, Consumer<IntegratedServer> first, int at, Consumer<IntegratedServer> then) {
        Shot(String name, boolean vault, int ready, Consumer<IntegratedServer> first) {
            this(name, vault, ready, 1, CameraType.FIRST_PERSON, false, first, -1, s -> {});
        }
    }

    private static final int Y = 150;
    /** By day: one far from the unstable wall, one two blocks before it, one between it and plain bricks, one with bricks at its side. */
    private static final BlockPos IDLE = new BlockPos(-4, Y, -1), WORKING = new BlockPos(3, Y, -3), TIGHT = new BlockPos(5, Y, -4), CORNER = new BlockPos(-8, Y, -3);
    private static final Vec3 SOUTH = new Vec3(0, 0, 1);
    /** In the vault: the idle one, the one that opens the wall, away from the wall and along it, its middle. */
    private static BlockPos idle, lit;
    private static Vec3 out, side, mid;

    private static final List<Shot> SHOTS = List.of(
            new Shot("01_day_front", false, 130, s -> { build(s); eye(s, IDLE, SOUTH, 2.3D, 1.0D, 0.0D); }),
            new Shot("02_day_askew", false, 25, s -> eye(s, IDLE, SOUTH, 1.8D, 1.4D, -1.6D)),
            new Shot("03_day_back", false, 25, s -> eye(s, IDLE, SOUTH, -2.2D, 1.2D, 0.8D)),
            new Shot("04_day_from_above", false, 25, s -> eye(s, IDLE, SOUTH, 1.0D, 2.9D, -0.6D)),
            new Shot("05_day_brick_beside_it", false, 25, s -> eye(s, CORNER, SOUTH, 1.7D, 1.3D, -1.2D)),
            new Shot("06_day_wall_shut", false, 25, s -> look(player(s), s.overworld(), new Vec3(-0.2, Y + 2.2, 4.6), new Vec3(0.3, Y + 1.0, -3))),
            new Shot("film_1_day", false, 25, 130, CameraType.FIRST_PERSON, false, s -> eye(s, WORKING, SOUTH, 2.6D, 1.5D, 1.5D), 10, s -> put(s.overworld(), WORKING, Direction.SOUTH)),
            new Shot("07_day_working_front", false, 25, s -> eye(s, WORKING, SOUTH, 2.3D, 1.0D, 0.0D)),
            new Shot("08_day_working_from_above", false, 25, s -> eye(s, WORKING, SOUTH, 1.0D, 2.9D, 0.6D)),
            new Shot("09_day_both", false, 25, s -> look(player(s), s.overworld(), new Vec3(-0.2, Y + 2.2, 4.6), new Vec3(0.3, Y + 1.0, -3))),
            new Shot("10_day_8_blocks_off", false, 25, s -> eye(s, WORKING, SOUTH, 8.0D, 1.6D, 1.0D)),
            new Shot("film_2_bricks_behind_it", false, 25, 44, CameraType.FIRST_PERSON, false, s -> { put(s.overworld(), TIGHT, Direction.SOUTH); eye(s, TIGHT, SOUTH, 1.7D, 1.6D, -1.5D); }, -1, s -> {}),
            new Shot("11_day_in_hand", false, 40, 1, CameraType.FIRST_PERSON, true, s -> { hold(s); look(player(s), s.overworld(), new Vec3(-1.0, Y + 1.62, 2.5), new Vec3(-0.6, Y + 1.0, -5)); }, -1, s -> {}),
            new Shot("12_day_carried_front", false, 20, 1, CameraType.THIRD_PERSON_FRONT, false, s -> look(player(s), s.overworld(), new Vec3(-1.0, Y + 1.62, 2.0), new Vec3(-1.0, Y + 1.4, 8)), -1, s -> {}),
            new Shot("13_day_carried_back", false, 20, 1, CameraType.THIRD_PERSON_BACK, false, s -> look(player(s), s.overworld(), new Vec3(-1.0, Y + 1.62, 1.0), new Vec3(-1.0, Y + 1.4, -8)), -1, s -> {}),
            new Shot("20_vault_shut", true, 150, s -> { player(s).getInventory().clearContent(); toWall(s); }),
            new Shot("21_vault_idle", true, 40, s -> { putDown(s); eye(s, idle, out, 1.9D, 1.3D, 1.7D); }),
            new Shot("film_3_vault", true, 25, 90, CameraType.FIRST_PERSON, false, s -> { find(s); eye(s, lit, out, 1.9D, 1.4D, -1.5D); }, 6, s -> put(vault(s), lit, Direction.getApproximateNearest(out))),
            new Shot("22_vault_working_front", true, 25, s -> eye(s, lit, out, 2.6D, 0.9D, 0.0D)),
            new Shot("23_vault_the_open_wall", true, 25, s -> look(player(s), vault(s), Vec3.atBottomCenterOf(lit).add(out.scale(3.3D)).add(side.scale(-0.8D)).add(0, 1.6D, 0), mid.add(0, -0.7D, 0))),
            new Shot("24_vault_both", true, 25, s -> eye(s, idle, out, 3.7D, 1.9D, 1.2D)),
            new Shot("25_vault_with_a_player", true, 25, 1, CameraType.THIRD_PERSON_BACK, false, NullifierLookStage::beside, -1, s -> {}),
            new Shot("26_inventory", true, 40, 1, CameraType.FIRST_PERSON, true, s -> { player(s).setGameMode(GameType.SURVIVAL); hold(s); }, -1, s -> {}));   // in creative the other inventory opens

    private static int next, waited, frame;
    private static boolean started, inventory, still, stepping;
    /** How many frames were drawn; and when the tick of this picture was over (-1: not yet). */
    private static long frames, drawn = -1;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now < 5) return;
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
        Shot s = SHOTS.get(next);
        if (mc.level == null || !inventory && mc.gui.screen() != null || waited > 0 && s.vault != (mc.level.dimension() == LabyrinthDimension.LEVEL)) return;   // on the way there
        if (waited == 0) {
            mc.options.setCameraType(s.camera);
            if (mc.gui.hud.isHidden() == s.hud) mc.gui.hud.toggle();
            server.execute(() -> s.first.accept(server));
        }
        if (waited == s.ready - 15 && s.name.endsWith("inventory")) {
            inventory = true;
            mc.gui.setScreen(new InventoryScreen(mc.player));
        }
        if (waited < s.ready) { waited++; return; }
        if (s.frames > 1) { film(mc, server, s); return; }
        save(mc, "nlook_" + s.name);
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
            save(mc, "nlook_%s_%03d".formatted(s.name, frame));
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

    private static ServerLevel vault(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    private static void run(IntegratedServer server, String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void look(ServerPlayer p, ServerLevel level, Vec3 eye, Vec3 at) {
        Vec3 d = at.subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(level, eye.x, eye.y - 1.62D, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    /** The eye so far before the Nullifier at {@code pos} (its front looks along {@code front}), so high over its floor and so far to its right hand; it looks at its middle. */
    private static void eye(IntegratedServer server, BlockPos pos, Vec3 front, double far, double high, double aside) {
        Vec3 foot = Vec3.atBottomCenterOf(pos), right = new Vec3(-front.z, 0, front.x);
        ServerPlayer p = player(server);
        look(p, front == SOUTH ? server.overworld() : vault(server), foot.add(front.scale(far)).add(right.scale(aside)).add(0, high, 0), foot.add(0, 0.95D, 0));
    }

    private static void put(ServerLevel level, BlockPos pos, Direction front) {
        level.setBlock(pos, McSlimeBlocks.NULLIFIER.get().defaultBlockState().setValue(NullifierBlock.FACING, front), 3);
        McSlimeMod.LOGGER.info("[NLOOK] at {}: {}, over it {}", pos.toShortString(), level.getBlockState(pos), level.getBlockState(pos.above()));
    }

    private static void hold(IntegratedServer server) {
        ServerPlayer p = player(server);
        p.getAbilities().mayBuild = false;   // a click into the window puts nothing down
        p.getInventory().setItem(p.getInventory().getSelectedSlot(), new ItemStack(McSlimeItems.NULLIFIER.get()));
    }

    /** Two rooms of labyrinth bricks high over the land, open to the sky, with an unstable wall of 4 by 4 between them. */
    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) run(server, c);
        player(server).setGameMode(GameType.CREATIVE);
        player(server).getInventory().clearContent();
        ServerLevel level = server.overworld();
        BlockState floor = McSlimeBlocks.LABYRINTH_LILAC_BRICK.get().defaultBlockState(), wall = McSlimeBlocks.LABYRINTH_INDIGO_BRICK.get().defaultBlockState();
        for (int x = -9; x <= 9; x++) for (int z = -13; z <= 9; z++) {
            level.setBlock(new BlockPos(x, Y - 1, z), floor, 2);
            for (int y = 0; y < 6; y++) {
                boolean unstable = z == -5 && x >= 1 && x <= 4 && y < 4;
                if (z == -5 || z == -13 || x == -9 && z <= -1) level.setBlock(new BlockPos(x, Y + y, z), unstable ? McSlimeBlocks.UNSTABLE_WALL.get().defaultBlockState() : wall, 2);
            }
        }
        put(level, IDLE, Direction.SOUTH);
        put(level, CORNER, Direction.SOUTH);
    }

    /** Before the middle of the vault's unstable wall, on whichever side has more room. */
    private static void toWall(IntegratedServer server) {
        ServerLevel lab = vault(server);
        List<Mech> cells = LabyrinthLayout.get().mechs().stream().filter(m -> m.kind() == MechKind.UNSTABLE_WALL).toList();
        mid = new Vec3(cells.stream().mapToInt(Mech::x).average().orElseThrow() + 0.5D, cells.stream().mapToInt(Mech::y).average().orElseThrow() + 0.5D, cells.stream().mapToInt(Mech::z).average().orElseThrow() + 0.5D);
        boolean acrossX = cells.stream().mapToInt(Mech::x).distinct().count() < cells.stream().mapToInt(Mech::z).distinct().count();
        int best = -1;
        for (int s : new int[]{1, -1}) {
            Vec3 way = acrossX ? new Vec3(s, 0, 0) : new Vec3(0, 0, s);
            int open = 0;
            while (open < 12 && !lab.getChunkAt(BlockPos.containing(mid.add(way.scale(open + 2)))).getBlockState(BlockPos.containing(mid.add(way.scale(open + 2)))).isSolidRender()) open++;
            if (open > best) { best = open; out = way; }
        }
        side = new Vec3(-out.z, 0, out.x);
        McSlimeMod.LOGGER.info("[NLOOK] wall round {}, {} blocks of room to {}", mid, best, out);
        look(player(server), lab, mid.add(out.scale(5.0D)), mid);
    }

    /** The cell over the floor under {@code at}. */
    private static BlockPos floor(ServerLevel lab, Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        while (p.getY() > lab.getMinY() && lab.getBlockState(p.below()).getCollisionShape(lab, p.below()).isEmpty()) p.move(Direction.DOWN);
        return p.immutable();
    }

    /** One idle, five blocks before the wall, its front to where the camera will be. */
    private static void putDown(IntegratedServer server) {
        idle = floor(vault(server), mid.add(out.scale(5.0D)).add(side.scale(-1.0D)));
        put(vault(server), idle, Direction.getApproximateNearest(out));
    }

    /** Where the one goes that opens the wall. */
    private static void find(IntegratedServer server) {
        lit = floor(vault(server), mid.add(out.scale(1.6D)).add(side.scale(1.0D)));
    }

    /** The player on the floor beside the working one, looking at the opened wall. */
    private static void beside(IntegratedServer server) {
        Vec3 foot = Vec3.atBottomCenterOf(lit).add(side.scale(-1.6D)).add(out.scale(0.6D)).add(0, 1.62D, 0);
        look(player(server), vault(server), foot, foot.subtract(out.scale(5.0D)).add(side.scale(1.2D)).add(0, -0.4D, 0));
    }

    private static void save(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[NLOOK] {}", msg.getString()));
    }
}
