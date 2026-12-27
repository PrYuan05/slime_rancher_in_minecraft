package com.pryuan.mcslime.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GigiProjectorBlock;
import com.pryuan.mcslime.block.GigiProjectorBlockEntity;
import com.pryuan.mcslime.client.exploration.ExplorationHudOverlay;
import com.pryuan.mcslime.client.screen.GigiTalkScreen;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightTalk;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces;
import com.pryuan.mcslime.mechanic.gigi.GigiProjectorTalk;
import com.pryuan.mcslime.mechanic.gigi.GigiWindow;
import com.pryuan.mcslime.mechanic.nullifier.GigiTalk;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.client.CameraType;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.gui.narration.ScreenNarrationCollector;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=gigi_talk: the talk with the Gigi over a projector, used as a player would, at the Dreamland's garden entrance, which is set
 * down in the labyrinth's dimension far off its map. Her window with each answer, the marker over the balcony, and what comes once one is up there.
 * Then her other windows and one of vanilla's: chosen by the mouse and by the keys, with long answers, at interface sizes 2, 3 and 4, and the warning
 * button; last her window in English. 1920x1080 at size 4. Where nothing is chosen by a step, the real mouse over the window still chooses.
 * Pictures gigi_talk_*.png, log lines [GTALK].
 */
final class GigiTalkStage {
    private GigiTalkStage() {}

    /** From the building's own coordinates to where it stands here. */
    private static final BlockPos BY = new BlockPos(2400, 0, 400), LAMP = GigiPlaces.DREAM.lamp().offset(BY);
    private static final Vec3 BEFORE_HER = new Vec3(-196.4, 144.9, -195.6), HER = new Vec3(-194.4, 144.6, -199.5);

    private static final Component HELLO = Component.translatable("dialogue.mcslime.gigi.projector.hello");

    private static int waited;

    static void tick(Minecraft mc, IntegratedServer server, int now) {
        if (now > 50 && (mc.level == null || mc.level.dimension() != LabyrinthDimension.LEVEL || mc.gui.screen() != null && !(mc.gui.screen() instanceof DialogScreen<?>) || mc.gui.overlay() != null)) { waited++; return; }
        int t = now - waited;
        if (t == 50) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            StageCaptureHelper.setLanguage(mc, "zh_tw");
            mc.getWindow().setWindowed(1920, 1080);
            mc.options.guiScale().set(4);
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            server.execute(() -> build(server));
        }
        if (t == 360) server.execute(() -> look(server, BEFORE_HER, HER));
        if (t == 400) server.execute(() -> talk(server));
        if (t == 406) point(mc, 1);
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
        for (int i = 0; i < WINDOWS.size(); i++) {
            if (t == 610 + i * 20) WINDOWS.get(i).open.accept(mc);
            if (t == 625 + i * 20) { shot(mc, WINDOWS.get(i).name); tell(mc); }
        }
        int after = 610 + WINDOWS.size() * 20;
        if (t == after) {
            mc.gui.setScreen(null);
            StageCaptureHelper.setLanguage(mc, "en_us");
            server.execute(() -> look(server, BEFORE_HER, HER));
        }
        if (t == after + 130) server.execute(() -> talk(server));
        if (t == after + 142) click(mc, "go");
        if (t == after + 154) shot(mc, "9_english");
        if (t == after + 160) {
            mc.options.guiScale().set(0);
            mc.stop();
        }
    }

    private record Window(String name, Consumer<Minecraft> open) {}

    /** Opened on the player's own screen, as the server's packet does. */
    private static final List<Window> WINDOWS = List.of(
            new Window("10_window", mc -> { mc.getSingleplayerServer().execute(() -> look(mc.getSingleplayerServer(), BEFORE_HER, HER)); open(mc, GigiProjectorTalk.window(GigiPlaces.DREAM, HELLO, 0)); }),
            new Window("11_keys", mc -> {
                mc.setLastInputType(InputType.KEYBOARD_ARROW);
                open(mc, GigiProjectorTalk.window(GigiPlaces.DREAM, HELLO, 0));
                expect(mc, 0, "opened with the keys");
                press(mc, InputConstants.KEY_DOWN);
                press(mc, InputConstants.KEY_DOWN);
                expect(mc, 2, "down twice");
                press(mc, InputConstants.KEY_UP);
                expect(mc, 1, "up");
                press(mc, InputConstants.KEY_TAB);
                press(mc, InputConstants.KEY_TAB);
                expect(mc, 3, "tab twice");
            }),
            new Window("12_mouse_takes_over", mc -> point(mc, 0)),
            new Window("13_last_battle", mc -> { open(mc, CoreFightTalk.question(CoreFightTalk.Talk.READY)); point(mc, 0); }),
            new Window("14_at_the_core", mc -> { open(mc, GigiTalk.question()); point(mc, 1); }),
            new Window("15_long_answers", mc -> { open(mc, longOne(Component.translatable(GigiWindow.NAME))); point(mc, 1); }),
            new Window("16_size_3", mc -> { mc.options.guiScale().set(3); open(mc, GigiProjectorTalk.window(GigiPlaces.DREAM, HELLO, 0)); point(mc, 1); }),
            new Window("17_size_2", mc -> { mc.options.guiScale().set(2); point(mc, 1); }),
            new Window("18_vanilla", mc -> { mc.options.guiScale().set(4); open(mc, longOne(Component.literal("Not Gigi"))); }),
            new Window("19_back_from_the_warning", mc -> {   // in one step: vanilla's warning stops the game, and this stage with it
                open(mc, GigiTalk.question());
                buttons((ContainerEventHandler) mc.gui.screen()).stream().filter(ImageButton.class::isInstance).findFirst().orElseThrow().onPress(event(InputConstants.KEY_RETURN));
                check(mc.gui.screen() instanceof DialogScreen.WarningScreen, "the warning button opens vanilla's warning: " + mc.gui.screen());
                buttons((ContainerEventHandler) mc.gui.screen()).getLast().onPress(event(InputConstants.KEY_RETURN));
                check(mc.gui.screen() instanceof GigiTalkScreen, "back from it to her window: " + mc.gui.screen());
            }),
            new Window("20_taken_with_enter", mc -> {
                open(mc, CoreFightTalk.question(CoreFightTalk.Talk.READY));
                press(mc, InputConstants.KEY_DOWN);
                press(mc, InputConstants.KEY_DOWN);
                expect(mc, 1, "down to \"not now\"");
                press(mc, InputConstants.KEY_RETURN);
                check(mc.gui.screen() == null, "enter on \"not now\" closes the window: " + mc.gui.screen());
            }));

    private static void open(Minecraft mc, MultiActionDialog window) {
        mc.player.connection.showDialog(Holder.direct(window), null);
    }

    private static MultiActionDialog longOne(Component title) {
        List<ActionButton> answers = new ArrayList<>();
        for (String s : List.of("好", "如果我現在就下去找不穩定的牆，路上要先準備什麼東西比較好？",
                "If I go down to the unstable wall right now, what should I bring with me on the way?"))
            answers.add(new ActionButton(new CommonButtonData(Component.literal(s), 200), Optional.empty()));
        return new MultiActionDialog(new CommonDialogData(title, Optional.empty(), true, false, DialogAction.CLOSE, List.of(new PlainMessage(HELLO, 260)), List.of()),
                answers, Optional.empty(), 1);
    }

    private static List<Button> answers(Minecraft mc) {
        return buttons((ContainerEventHandler) mc.gui.screen()).stream().filter(b -> !(b instanceof ImageButton)).toList();
    }

    /** Moves the mouse onto an answer, as far as her window is told. */
    private static void point(Minecraft mc, int answer) {
        Button b = answers(mc).get(answer);
        mc.gui.screen().mouseMoved(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0);
    }

    /** A key as the keyboard sends it: where it lies, and what it means. */
    private static KeyEvent event(int key) {
        return new KeyEvent(key, key == InputConstants.KEY_TAB ? 9 : key == InputConstants.KEY_RETURN ? 13 : 1 << 30 | key, 0);
    }

    private static void press(Minecraft mc, int key) {
        mc.setLastInputType(InputType.KEYBOARD_ARROW);
        mc.gui.screen().keyPressed(event(key));
    }

    private static void expect(Minecraft mc, int answer, String after) {
        List<Button> all = answers(mc);
        check(IntStream.range(0, all.size()).filter(i -> all.get(i).isFocused()).boxed().toList().equals(List.of(answer)), after + ": answer " + answer + " and no other is chosen");
    }

    private static void check(boolean right, String what) { McSlimeMod.LOGGER.info("[GTALK] {} {}", right ? "PASS" : "FAIL", what); }

    /** Which answer is chosen, how high each is, and what the narrator reads of the chosen one. */
    private static void tell(Minecraft mc) {
        if (mc.gui.screen() == null) return;
        for (Button b : answers(mc)) {
            ScreenNarrationCollector voice = new ScreenNarrationCollector();
            voice.update(b::updateNarration, NarrationTrigger.KEYBOARD);
            McSlimeMod.LOGGER.info("[GTALK]   {} {} {}x{} at {},{}{}", b.getClass().getSimpleName(), b.getMessage().getString(), b.getWidth(), b.getHeight(), b.getX(), b.getY(),
                    b.isFocused() ? " CHOSEN, narrator: " + voice.collectNarrationText(true).replace('\n', ' ') : "");
        }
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
        if (mc.gui.screen() instanceof DialogScreen<?> s) for (Button b : buttons(s)) if (b.getMessage().getString().equals(label)) { b.onPress(event(InputConstants.KEY_RETURN)); return; }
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
