package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.EnergyConduitBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * MCSLIME_CAPTURE_STAGE=core_console: the Prisma Core's bells, their conduits and the console, used as a player would: silent, one bell rung,
 * all five, the battle started and pressed again. Shots core_console_*.png, log lines [CORE].
 */
final class CoreConsoleStage {
    private CoreConsoleStage() {}

    private static int waited;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || mc.gui.screen() != null || mc.gui.overlay() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);   // its box lies over the popups
            StageCaptureHelper.setLanguage(mc, "zh_tw");
            hud(mc, false);
            mc.options.fov().set(100);
            time(server, 6000);
            server.execute(() -> above(server));
        }
        if (t == 200) server.execute(() -> { above(server); report(server, "silent", 0, false); });
        if (t == 220) { shot(mc, "core_console_1_dark_day"); time(server, 18000); }
        if (t == 240) { shot(mc, "core_console_1_dark_night"); time(server, 6000); }
        if (t == 243) { mc.options.fov().set(70); hud(mc, true); server.execute(() -> { atConsole(server); }); }
        if (t == 263) server.execute(() -> press(server));
        if (t == 273) shot(mc, "core_console_2_missing");
        if (t == 276) server.execute(() -> atBell(server, 0));
        if (t == 330) server.execute(() -> ring(server, 0));
        if (t == 340) { shot(mc, "core_console_3_one_rung"); server.execute(() -> report(server, "one rung", 1, false)); }
        if (t == 345) server.execute(() -> { for (int i = 1; i < 4; i++) ring(server, i); atBell(server, 4); });
        if (t == 420) server.execute(() -> ring(server, 4));
        if (t == 430) { shot(mc, "core_console_4_all_rung"); server.execute(() -> report(server, "all rung", 5, false)); }
        if (t == 435) { hud(mc, false); mc.options.fov().set(100); server.execute(() -> above(server)); }
        if (t == 460) { shot(mc, "core_console_5_lit_day"); time(server, 18000); }
        if (t == 480) { shot(mc, "core_console_5_lit_night"); time(server, 6000); }
        if (t == 483) { hud(mc, true); mc.options.fov().set(70); server.execute(() -> atConsole(server)); }
        if (t == 503) server.execute(() -> press(server));
        if (t == 513) { shot(mc, "core_console_6_battle"); server.execute(() -> report(server, "started", 5, true)); }
        if (t == 520) server.execute(() -> press(server));
        if (t == 530) shot(mc, "core_console_7_pressed_again");
        if (t == 550) mc.stop();
    }

    private static void hud(Minecraft mc, boolean shown) { if (mc.gui.hud.isHidden() == shown) mc.gui.hud.toggle(); }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void time(IntegratedServer server, int time) {
        server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set " + time));
    }

    private static ServerLevel lab(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    private static List<Mech> mechs(MechKind kind) { return LabyrinthLayout.get().mechs().stream().filter(m -> m.kind() == kind).toList(); }

    private static BlockPos pos(Mech m) { return new BlockPos(m.x(), m.y(), m.z()); }

    private static void look(IntegratedServer server, Vec3 eye, Vec3 at) {
        ServerPlayer p = player(server);
        p.setGameMode(GameType.CREATIVE);
        Vec3 d = at.subtract(eye);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(lab(server), eye.x, eye.y - 1.62D, eye.z, Set.of(),
                (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    /** From under the dome, straight down on the floor with its five lines. */
    private static void above(IntegratedServer server) {
        Vec3 mid = new Vec3(LabyrinthLayout.CX + 0.5D, LabyrinthLayout.CORE_FLOOR + 1, LabyrinthLayout.CZ + 0.5D);
        look(server, mid.add(0, 21, 0.1D), mid);
    }

    private static void atConsole(IntegratedServer server) {
        Vec3 c = Vec3.atCenterOf(pos(mechs(MechKind.CONSOLE).getFirst()));
        look(server, c.add(0, 1.2D, 4), c);
    }

    /** Before a bell, a little to the side, its whole line in view. */
    private static void atBell(IntegratedServer server, int i) {
        Vec3 bell = Vec3.atCenterOf(pos(mechs(MechKind.HARMONIZER).get(i)));
        Vec3 in = new Vec3(LabyrinthLayout.CX + 0.5D - bell.x, 0, LabyrinthLayout.CZ + 0.5D - bell.z).normalize();
        Vec3 side = new Vec3(-in.z, 0, in.x);
        look(server, bell.add(in.scale(13)).add(side.scale(4)).add(0, 3, 0), bell.add(in.scale(4)));
    }

    private static void use(IntegratedServer server, BlockPos at) {
        lab(server).getBlockState(at).useWithoutItem(lab(server), player(server), new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
    }

    private static void press(IntegratedServer server) { use(server, pos(mechs(MechKind.CONSOLE).getFirst())); }

    private static void ring(IntegratedServer server, int i) { use(server, pos(mechs(MechKind.HARMONIZER).get(i))); }

    /** Says how things stand, and stops with the reason when they are not as they should be. */
    private static void report(IntegratedServer server, String when, int rung, boolean battle) {
        ProgressionSavedData data = ProgressionSavedData.get(lab(server));
        int missing = PurificationBattleManager.missingHarmonizers(data).size();
        long lit = 0, wrong = 0;
        for (Mech m : mechs(MechKind.CONDUIT)) {
            var s = lab(server).getBlockState(pos(m));
            boolean on = s.getBlock() instanceof EnergyConduitBlock && s.getValue(EnergyConduitBlock.POWERED);
            if (on) lit++;
            if (on == PurificationBattleManager.missingHarmonizers(data).contains(m.id())) wrong++;
        }
        McSlimeMod.LOGGER.info("[CORE] {}: {} bells rung, {} of {} conduits lit, {} wrong, battle {}", when, 5 - missing, lit, mechs(MechKind.CONDUIT).size(), wrong, data.isPurificationActive());
        if (5 - missing == rung && wrong == 0 && data.isPurificationActive() == battle) return;
        McSlimeMod.LOGGER.error("[CORE] STOPPED: {} is not as it should be", when);
        Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[CORE] {}", msg.getString()));
    }
}
