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
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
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
 * down in the labyrinth's dimension far off its map. She comes in and says her first line at her own pace (gigi_talk_roll_*, every tenth of a second);
 * then her window with each answer, the marker over the balcony, and what comes once one is up there.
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

    private static int waited, talked, early;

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
        if (t > 400 && t <= 470 && t % 2 == 0) shot(mc, String.format("roll_%02d", (t - 400) / 2));
        if (t > 400 && t < 614 && mc.gui.screen() instanceof GigiTalkScreen s && s.isTalking()) { talked++; if (shown(mc) > 0) early++; }
        if (t == 613) check(talked > 20 && early == 0, "no answer is there while she talks: talking in " + talked + " ticks, too early in " + early);
        if (t == 472) { check(shown(mc) == 4, "her line written by itself, all answers are there: " + shown(mc)); point(mc, 1); }
        if (t == 474) shot(mc, "1_hello");
        for (int i = 0; i < ASKED.size(); i++) {
            int from = 476 + i * 34;
            String name = (i + 2) + "_" + ASKED.get(i);
            if (t == from) click(mc, ASKED.get(i));
            if (t == from + 16) shot(mc, name + "_says");
            if (t == from + 17) hurry(mc);
            if (t == from + 30) shot(mc, name);
        }
        if (t == 614) click(mc, "leave");
        if (t == 620 && mc.gui.screen() != null) stop("her window is still open after the goodbye");
        if (t == 624) server.execute(() -> look(server, new Vec3(-197.5, 145.2, -190.5), new Vec3(-194.5, 154, -208)));
        if (t == 670) shot(mc, "6_marker");
        if (t == 675) server.execute(() -> look(server, new Vec3(-191.6, 163.7, -208.5), new Vec3(-197, 163.5, -212.5)));
        if (t == 715) { shot(mc, "7_next"); server.execute(() -> look(server, new Vec3(-211, 145.6, -227.5), new Vec3(-205, 147, -244))); }
        if (t == 755) shot(mc, "8_in_the_hall");
        for (int i = 0; i < WINDOWS.size(); i++) {
            Window w = WINDOWS.get(i);
            if (t == 760 + i * 28) w.open.accept(mc);
            if (t == 774 + i * 28) w.then.accept(mc);
            if (t == 780 + i * 28) { shot(mc, w.name); tell(mc); }
        }
        int after = 760 + WINDOWS.size() * 28;
        if (t == after) {
            mc.gui.setScreen(null);
            StageCaptureHelper.setLanguage(mc, "en_us");
            server.execute(() -> look(server, BEFORE_HER, HER));
        }
        if (t == after + 130) server.execute(() -> talk(server));
        if (t == after + 136) hurry(mc);
        if (t == after + 150) click(mc, "go");
        if (t == after + 156) hurry(mc);
        if (t == after + 170) { shot(mc, "9_english"); say(mc, CoreFightTalk.question(CoreFightTalk.Talk.READY)); }
        if (t == after + 184) { shot(mc, "24_last_battle_english"); mc.getWindow().setWindowed(1278, 720); mc.options.guiScale().set(3); }
        if (t == after + 210) { shot(mc, "27_426x240"); tell(mc); mc.getWindow().setWindowed(960, 720); }   // what a 2560x1440 or 4K screen gives at "auto"
        if (t == after + 236) { shot(mc, "25_smallest_window"); tell(mc); }
        if (t == after + 242) {
            mc.options.guiScale().set(0);
            mc.stop();
        }
    }

    private static final List<String> ASKED = List.of("here", "about", "more", "go");

    /** Opened, with all her words at once; then, with the answers there, what is done in it. */
    private record Window(String name, Consumer<Minecraft> open, Consumer<Minecraft> then) {}

    private static final String LAMP_LINE = "dialogue.mcslime.gigi.projector.";

    private static MultiActionDialog lamp(String line) { return GigiProjectorTalk.window(GigiPlaces.DREAM, Component.translatable(LAMP_LINE + line), 0); }

    /** Opened on the player's own screen, as the server's packet does. */
    private static final List<Window> WINDOWS = List.of(
            new Window("10_clicked_while_she_talks", mc -> {
                mc.getSingleplayerServer().execute(() -> look(mc.getSingleplayerServer(), BEFORE_HER, HER));
                open(mc, lamp("hello"));
            }, mc -> {
                var before = mc.gui.screen();
                Button b = answers(mc).getFirst();
                before.mouseClicked(new MouseButtonEvent(b.getX() + 20, b.getY() + 8, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
                check(mc.gui.screen() == before && shown(mc) == 0, "a click where an answer will be only shows her words");
            }),
            new Window("11_keys", mc -> { mc.setLastInputType(InputType.KEYBOARD_ARROW); say(mc, lamp("hello")); }, mc -> {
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
            new Window("12_mouse_takes_over", mc -> {}, mc -> point(mc, 0)),
            new Window("13_last_battle", mc -> {
                open(mc, CoreFightTalk.question(CoreFightTalk.Talk.READY));
                for (int i = 0; i < 5; i++) press(mc, InputConstants.KEY_RETURN);   // held down
            }, mc -> {
                check(mc.gui.screen() instanceof GigiTalkScreen && shown(mc) == 2, "enter held down takes no answer");
                press(mc, InputConstants.KEY_RETURN);
                check(mc.gui.screen() instanceof GigiTalkScreen, "nor once the answers are there");
                mc.gui.screen().keyReleased(event(InputConstants.KEY_RETURN));
                point(mc, 0);
            }),
            new Window("14_at_the_core", mc -> say(mc, GigiTalk.question()), mc -> point(mc, 1)),
            new Window("15_long_answers", mc -> say(mc, longOne(Component.translatable(GigiWindow.NAME), HELLO)), mc -> point(mc, 1)),
            new Window("16_size_3", mc -> { mc.options.guiScale().set(3); say(mc, lamp("hello")); }, mc -> point(mc, 1)),
            new Window("17_size_2", mc -> mc.options.guiScale().set(2), mc -> { check(shown(mc) == 4, "another size keeps the answers"); point(mc, 1); }),
            new Window("18_vanilla", mc -> { mc.options.guiScale().set(4); open(mc, longOne(Component.literal("Not Gigi"), HELLO)); }, mc -> {}),
            new Window("19_glad", mc -> say(mc, lamp("here.calm")), mc -> point(mc, 0)),
            new Window("20_first_page", mc -> say(mc, longOne(Component.translatable(GigiWindow.NAME), everything())), mc -> check(shown(mc) == 0, "words over one page: no answers yet")),
            new Window("21_last_page", mc -> { for (int i = 0; i < 12; i++) hurry(mc); }, mc -> check(shown(mc) == 3, "the answers come after the last page: " + shown(mc))),
            new Window("26_effects_at_0", mc -> {
                mc.options.screenEffectScale().set(0.0);
                mc.gui.setScreen(null);
                say(mc, lamp("hello"));
            }, mc -> { check(shown(mc) == 4, "with the effects at 0 all is there too"); mc.options.screenEffectScale().set(1.0); }),
            new Window("22_back_from_the_warning", mc -> {   // in one step: vanilla's warning stops the game, and this stage with it
                say(mc, GigiTalk.question());
                buttons((ContainerEventHandler) mc.gui.screen()).stream().filter(ImageButton.class::isInstance).findFirst().orElseThrow().onPress(event(InputConstants.KEY_RETURN));
                check(mc.gui.screen() instanceof DialogScreen.WarningScreen, "the warning button opens vanilla's warning: " + mc.gui.screen());
                buttons((ContainerEventHandler) mc.gui.screen()).getLast().onPress(event(InputConstants.KEY_RETURN));
                check(mc.gui.screen() instanceof GigiTalkScreen, "back from it to her window: " + mc.gui.screen());
            }, mc -> check(shown(mc) == 2, "her answers are there again")),
            new Window("23_taken_with_enter", mc -> { mc.setLastInputType(InputType.KEYBOARD_ARROW); say(mc, CoreFightTalk.question(CoreFightTalk.Talk.READY)); }, mc -> {
                press(mc, InputConstants.KEY_DOWN);
                expect(mc, 1, "down to \"not now\"");
                press(mc, InputConstants.KEY_RETURN);
                check(mc.gui.screen() == null, "enter on \"not now\" closes the window: " + mc.gui.screen());
            }));

    private static void say(Minecraft mc, MultiActionDialog window) { open(mc, window); hurry(mc); }

    /** Enter, pressed and let go: all her words at once. */
    private static void hurry(Minecraft mc) {
        mc.gui.screen().keyPressed(event(InputConstants.KEY_RETURN));
        mc.gui.screen().keyReleased(event(InputConstants.KEY_RETURN));
    }

    private static long shown(Minecraft mc) { return mc.gui.screen() == null ? 0 : answers(mc).stream().filter(b -> b.visible).count(); }

    private static Component everything() {
        var all = Component.empty();
        for (String line : List.of("about.1", "about.2", "about.3", "about.4", "go.nullifier", "here.dream_garden_entrance", "go.bell", "go.core")) all.append(Component.translatable(LAMP_LINE + line));
        return all;
    }

    private static void open(Minecraft mc, MultiActionDialog window) {
        mc.player.connection.showDialog(Holder.direct(window), null);
    }

    private static MultiActionDialog longOne(Component title, Component words) {
        List<ActionButton> answers = new ArrayList<>();
        for (String s : List.of("好", "如果我現在就下去找不穩定的牆，路上要先準備什麼東西比較好？",
                "If I go down to the unstable wall right now, what should I bring with me on the way?"))
            answers.add(new ActionButton(new CommonButtonData(Component.literal(s), 200), Optional.empty()));
        return new MultiActionDialog(new CommonDialogData(title, Optional.empty(), true, false, DialogAction.CLOSE, List.of(new PlainMessage(words, 260)), List.of()),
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
        McSlimeMod.LOGGER.info("[GTALK]   the narrator reads: {}", mc.gui.screen().getNarrationMessage().getString().replace('\n', ' '));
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
