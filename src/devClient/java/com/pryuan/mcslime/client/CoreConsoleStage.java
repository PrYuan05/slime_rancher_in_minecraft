package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.EnergyConduitBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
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
 * MCSLIME_CAPTURE_STAGE=core_console: the Prisma Core's bells, their conduits and the talk with Gigi, used as a player would: silent, one bell
 * rung, all five, her question, "not now", the battle started by its button, a talk during it, and the console before the purification. Shots core_console_*.png, log lines [CORE].
 */
final class CoreConsoleStage {
    private CoreConsoleStage() {}

    private static int waited;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || mc.gui.screen() != null && !(mc.gui.screen() instanceof DialogScreen<?>) || mc.gui.overlay() != null)) { waited++; return; }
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
        if (t == 243) { mc.options.fov().set(70); hud(mc, true); server.execute(() -> { com.pryuan.mcslime.progression.LinkNodeManager.unlock(lab(server), GigiEntity.FLAG_NULLIFIER_UNLOCKED); atGigi(server); }); }
        if (t == 263) server.execute(() -> talk(server));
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
        if (t == 483) { hud(mc, true); mc.options.fov().set(70); server.execute(() -> atGigi(server)); }
        if (t == 503) server.execute(() -> talk(server));
        if (t == 515) { shot(mc, "core_console_6_question"); server.execute(() -> report(server, "asked", 5, false)); }
        if (t == 520) click(mc, "not_yet");
        if (t == 530) server.execute(() -> { report(server, "not now", 5, false); talk(server); });
        if (t == 542) click(mc, "start");
        if (t == 554) { shot(mc, "core_console_7_battle"); server.execute(() -> report(server, "started", 5, true)); }
        if (t == 560) server.execute(() -> talk(server));
        if (t == 570) shot(mc, "core_console_8_talk_in_battle");
        if (t == 575) server.execute(() -> { ProgressionSavedData.get(lab(server)).setPurificationState(false, 0); use(server, pos(mechs(MechKind.CONSOLE).getFirst())); report(server, "console before", 5, false); });
        if (t == 585) shot(mc, "core_console_9_console_before");
        if (t == 600) mc.stop();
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

    private static void atGigi(IntegratedServer server) {
        Vec3 c = Vec3.atCenterOf(pos(mechs(MechKind.GIGI).getFirst()));
        look(server, c.add(0, 1.2D, 4), c.add(0, 0.4D, 0));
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

    /** As a right click on her does; without a Gigi on her dais the run stops. */
    private static void talk(IntegratedServer server) {
        BlockPos at = pos(mechs(MechKind.GIGI).getFirst());
        var there = lab(server).getEntitiesOfClass(GigiEntity.class, new net.minecraft.world.phys.AABB(at).inflate(1.5D));
        if (there.size() == 1) { player(server).interactOn(there.getFirst(), net.minecraft.world.InteractionHand.MAIN_HAND, there.getFirst().position()); return; }
        stop("found " + there.size() + " Gigis at " + at.toShortString());
    }

    /** Presses one of her buttons on the player's own screen. */
    private static void click(Minecraft mc, String answer) {
        String label = net.minecraft.network.chat.Component.translatable("dialogue.mcslime.gigi.answer." + answer).getString();
        if (mc.gui.screen() instanceof DialogScreen<?> s)
            for (var w : allButtons(s)) if (w.getMessage().getString().equals(label)) { w.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0)); return; }
        stop("no button " + label + " on " + mc.gui.screen());
    }

    private static List<net.minecraft.client.gui.components.Button> allButtons(net.minecraft.client.gui.components.events.ContainerEventHandler in) {
        List<net.minecraft.client.gui.components.Button> out = new java.util.ArrayList<>();
        for (var c : in.children()) {
            if (c instanceof net.minecraft.client.gui.components.Button b) out.add(b);
            else if (c instanceof net.minecraft.client.gui.components.events.ContainerEventHandler more) out.addAll(allButtons(more));
        }
        return out;
    }

    private static void stop(String why) {
        McSlimeMod.LOGGER.error("[CORE] STOPPED: {}", why);
        Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
    }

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
        stop(when + " is not as it should be");
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[CORE] {}", msg.getString()));
    }
}
