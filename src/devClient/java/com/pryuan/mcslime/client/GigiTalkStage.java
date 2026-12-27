package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GigiProjectorBlock;
import com.pryuan.mcslime.block.GigiProjectorBlockEntity;
import com.pryuan.mcslime.client.exploration.ExplorationHudOverlay;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=gigi_talk: the talk with the Gigi over a projector, used as a player would, at the Dreamland's garden entrance, which is set
 * down in the labyrinth's dimension far off its map. Her window with each answer, the marker over the balcony, and what comes once one is up there;
 * then her window in English. Pictures gigi_talk_*.png, log lines [GTALK].
 */
final class GigiTalkStage {
    private GigiTalkStage() {}

    /** From the building's own coordinates to where it stands here. */
    private static final BlockPos BY = new BlockPos(2400, 0, 400), LAMP = GigiPlaces.DREAM.lamp().offset(BY);
    private static final Vec3 BEFORE_HER = new Vec3(-196.4, 144.9, -195.6), HER = new Vec3(-194.4, 144.6, -199.5);

    private static int waited;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || mc.gui.screen() != null && !(mc.gui.screen() instanceof DialogScreen<?>) || mc.gui.overlay() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            StageCaptureHelper.setLanguage(mc, "zh_tw");
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            server.execute(() -> build(server));
        }
        if (t == 360) server.execute(() -> look(server, BEFORE_HER, HER));
        if (t == 400) server.execute(() -> talk(server));
        if (t == 412) { shot(mc, "1_hello"); click(mc, "here"); }
        if (t == 424) { shot(mc, "2_here"); click(mc, "about"); }
        if (t == 436) { shot(mc, "3_about"); click(mc, "more"); }
        if (t == 448) { shot(mc, "4_more"); click(mc, "go"); }
        if (t == 460) { shot(mc, "5_go"); click(mc, "leave"); }
        if (t == 466 && mc.gui.screen() != null) stop("her window is still open after the goodbye");
        if (t == 470) server.execute(() -> look(server, new Vec3(-197.5, 145.2, -190.5), new Vec3(-194.5, 154, -208)));
        if (t == 520) shot(mc, "6_marker");
        if (t == 525) server.execute(() -> look(server, new Vec3(-191.6, 163.7, -208.5), new Vec3(-197, 163.5, -212.5)));
        if (t == 565) { shot(mc, "7_next"); server.execute(() -> look(server, new Vec3(-211, 145.6, -227.5), new Vec3(-205, 147, -244))); }
        if (t == 605) shot(mc, "8_in_the_hall");
        if (t == 610) { StageCaptureHelper.setLanguage(mc, "en_us"); server.execute(() -> look(server, BEFORE_HER, HER)); }
        if (t == 740) server.execute(() -> talk(server));
        if (t == 752) click(mc, "go");
        if (t == 764) shot(mc, "9_english");
        if (t == 780) mc.stop();
    }

    private static ServerPlayer player(IntegratedServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static ServerLevel lab(IntegratedServer server) { return server.getLevel(LabyrinthDimension.LEVEL); }

    private static void build(IntegratedServer server) {
        for (String c : List.of("time set 6000", "weather clear", "gamerule advance_time false", "gamerule spawn_mobs false")) ShotList.run(server, c);
        ServerLevel level = lab(server);
        LinkNodeManager.unlock(level, GigiEntity.FLAG_NULLIFIER_UNLOCKED);
        look(server, BEFORE_HER, HER);
        BlockPos at = new BlockPos(-232, 63, -248).offset(BY);
        server.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/dream_garden_entrance")).ifPresentOrElse(
                s -> s.placeInWorld(level, at, at, new StructurePlaceSettings().setKnownShape(true), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE),
                () -> stop("no such building"));
        level.setBlock(LAMP, McSlimeBlocks.GIGI_PROJECTOR.get().defaultBlockState().setValue(GigiProjectorBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        ((GigiProjectorBlockEntity) level.getBlockEntity(LAMP)).setPlace(GigiPlaces.DREAM.id());
    }

    private static void look(IntegratedServer server, Vec3 eye, Vec3 at) {
        ServerPlayer p = player(server);
        p.setGameMode(GameType.CREATIVE);
        p.getInventory().clearContent();
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Vec3 d = at.subtract(eye), to = eye.add(Vec3.atLowerCornerOf(BY));
        p.teleportTo(lab(server), to.x, to.y - 1.62D, to.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    /** As a right click on her lamp does. */
    private static void talk(IntegratedServer server) {
        var used = lab(server).getBlockState(LAMP).useWithoutItem(lab(server), player(server), new BlockHitResult(Vec3.atCenterOf(LAMP), Direction.UP, LAMP, false));
        McSlimeMod.LOGGER.info("[GTALK] lamp {}, click {}", lab(server).getBlockState(LAMP), used);
    }

    /** Presses one of her buttons on the player's own screen. */
    private static void click(Minecraft mc, String answer) {
        String label = Component.translatable("dialogue.mcslime.gigi.projector.answer." + answer).getString();
        if (mc.gui.screen() instanceof DialogScreen<?> s) for (Button b : buttons(s)) if (b.getMessage().getString().equals(label)) { b.onPress(new KeyEvent(257, 0, 0)); return; }
        stop("no button " + label + " on " + mc.gui.screen());
    }

    private static List<Button> buttons(ContainerEventHandler in) {
        List<Button> out = new ArrayList<>();
        for (var c : in.children()) {
            if (c instanceof Button b) out.add(b);
            else if (c instanceof ContainerEventHandler more) out.addAll(buttons(more));
        }
        return out;
    }

    private static void shot(Minecraft mc, String name) {
        McSlimeMod.LOGGER.info("[GTALK] {}: screen {}, {}", name, mc.gui.screen() == null ? null : mc.gui.screen().getClass().getSimpleName(), ExplorationHudOverlay.state());
        Screenshot.grab(mc.gameDirectory, "gigi_talk_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, msg -> McSlimeMod.LOGGER.info("[SHOTS] {}", msg.getString()));
    }

    private static void stop(String why) {
        McSlimeMod.LOGGER.error("[GTALK] stopped: {}", why);
        Minecraft.getInstance().execute(Minecraft.getInstance()::stop);
    }
}
