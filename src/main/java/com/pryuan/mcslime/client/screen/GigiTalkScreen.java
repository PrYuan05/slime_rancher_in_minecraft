package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.gigi.GigiWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.layouts.SpacerElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.dialog.DialogControlSet;
import net.minecraft.client.gui.screens.dialog.MultiButtonDialogScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A talk with Gigi ({@link GigiWindow}), laid out like SR2's talks with her: she stands at the left ({@link GigiLook}), her words are written into the box
 * below, her name on its corner, and then the answers come one by one at the right. A click, Space or Enter first shows all the words; it never takes an
 * answer that was not there yet. The answers are cream pills; the chosen one is green with a bright rim and a pink pointer. Only one is chosen at a time,
 * by the mouse or the keys, and Enter takes that one. The pictures: docs/art_spec_v7/ui/paint_gigi_answers.py and paint_gigi_portrait.py.
 * Words and answers come first: words too long for the box go on another page, answers too many scroll. She is large where there is room, as in SR2;
 * in a narrow window she is small, and in one still narrower she stays away.
 * With the game's distortion effects at 0 nothing slides, waves or blinks.
 */
public class GigiTalkScreen extends MultiButtonDialogScreen {
    private static final Identifier PLAIN = McSlimeMod.id("gigi/answer"), CHOSEN = McSlimeMod.id("gigi/answer_chosen"), POINTER = McSlimeMod.id("gigi/pointer"),
            BOX = McSlimeMod.id("gigi/box"), NAME = McSlimeMod.id("gigi/name"), MORE = McSlimeMod.id("gigi/more");
    private static final int WORDS = 0xFF2B4053, WORDS_CHOSEN = 0xFFFBF6EE;
    private static final int HEIGHT = 20, LINE = 9, ROUND = 12, GAP = 4;
    private static final int POINTER_WIDTH = 10, POINTER_HEIGHT = 14;
    /** From an answer to the right edge of the list: the same room as for the pointer at its left, and the scroll bar's. */
    private static final int BESIDE_ANSWER = POINTER_WIDTH + GAP + 2 + 10;
    /** Milliseconds: a letter, the rest after a comma and after a sentence, her coming in, one answer after another. */
    private static final int LETTER = 26, COMMA = 130, STOP = 260, SLIDE = 280, POP = 90;
    private static final int LARGE_WIDE = 392, SMALL_WIDE = 372, WORDS_LEFT = 14, WORDS_TOP = 15, SPACED = 11, HER_FEET = 10;

    private final List<Answer> answers = new ArrayList<>();
    private final Component says;
    private final GigiLook look;
    /** Her last words were in a window like this one: she is there already. */
    private final boolean goesOn = Minecraft.getInstance().gui.screen() instanceof GigiTalkScreen;
    private final long opened = Util.getMillis();
    private @Nullable Button warning;
    private @Nullable ScrollableLayout list;
    private List<List<FormattedCharSequence>> pages = List.of(List.of());
    private int page, letters, left, boxLeft, boxTop, boxWidth, listRight;
    private GigiLook.@Nullable Size her;
    private long nextLetter, written = -1;
    /** The key that hurried her words is still down: it does not take an answer as well. */
    private boolean keyIsDown;

    public GigiTalkScreen(@Nullable Screen previous, MultiActionDialog talk, DialogConnectionAccess access) {
        super(previous, talk, access);
        Component words = Component.empty();
        for (DialogBody b : talk.common().body()) if (b instanceof PlainMessage m) words = m.contents();
        this.says = words;
        this.look = GigiLook.of(words);
        this.nextLetter = this.opened + (this.goesOn || still() ? 0 : SLIDE);
    }

    private static boolean still() { return Minecraft.getInstance().options.screenEffectScale().get() == 0; }

    /** The narrator reads all of it at once. */
    @Override
    public Component getNarrationMessage() { return CommonComponents.joinForNarration(this.title, this.says); }

    @Override
    protected void populateBodyElements(LinearLayout body, DialogControlSet controls, MultiActionDialog talk, DialogConnectionAccess access) {
        body.removeChildren();   // vanilla's own place for the words
        LinearLayout column = LinearLayout.vertical().spacing(GAP);
        column.defaultCellSetting().paddingHorizontal(POINTER_WIDTH + GAP + 2);
        for (ActionButton a : talk.actions()) {
            Answer answer = new Answer(controls.createActionButton(a).width(a.button().width()));
            answer.visible = false;
            this.answers.add(answer);
            column.addChild(answer);
        }
        this.list = new ScrollableLayout(this.minecraft, column, HEIGHT);
        this.list.visitWidgets(this::addRenderableWidget);
    }

    /** Where all of it goes in a window of this size. */
    private void fit() {
        boolean large = this.width >= LARGE_WIDE + 12 && this.height >= 238;
        int wide = large ? LARGE_WIDE : Math.min(SMALL_WIDE, this.width - 12);
        this.her = large ? GigiLook.Size.LARGE : wide >= GigiLook.Size.SMALL.width + 130 ? GigiLook.Size.SMALL : null;
        this.left = (this.width - wide) / 2;
        this.boxLeft = this.left + (large ? 44 : this.her != null ? 32 : 0);
        this.boxWidth = this.left + wide - this.boxLeft;
        List<FormattedCharSequence> lines = this.font.split(this.says, this.boxWidth - 2 * WORDS_LEFT);
        int most = Math.clamp((this.height / 2 - WORDS_TOP - 14) / SPACED, 2, 6), done = this.letters;   // more would cover her face
        for (int i = 0; i < this.page; i++) done += count(this.pages.get(i));
        List<List<FormattedCharSequence>> cut = new ArrayList<>();
        for (int i = 0; i < lines.size(); i += most) cut.add(lines.subList(i, Math.min(lines.size(), i + most)));
        this.pages = cut.isEmpty() ? List.of(List.of()) : cut;
        this.page = this.written >= 0 ? this.pages.size() - 1 : 0;
        while (this.written < 0 && this.page < this.pages.size() - 1 && done > count(this.pages.get(this.page))) done -= count(this.pages.get(this.page++));
        this.letters = this.written >= 0 ? count(this.pages.getLast()) : Math.min(done, count(this.pages.get(this.page)));
        this.boxTop = this.height - 6 - Math.max(large ? 66 : 58, WORDS_TOP + 14 + SPACED * Math.min(most, lines.size()));
        this.listRight = Math.min(this.left + wide + BESIDE_ANSWER, this.width);
        int room = this.listRight - BESIDE_ANSWER - POINTER_WIDTH - GAP - 2 - this.left - (this.her != null ? this.her.width : 0);   // her waving hand reaches that far
        for (Answer a : this.answers) a.fit(room);
    }

    /** Her name stands on the box. Vanilla's warning button, the way off a server from its window, goes to the corner of the screen. */
    @Override
    protected LayoutElement createTitleWithWarningButton() {
        super.createTitleWithWarningButton().visitWidgets(w -> { if (w instanceof Button b) this.warning = b; });
        return SpacerElement.height(9);
    }

    @Override
    protected void repositionElements() {
        super.repositionElements();
        if (this.list == null) return;
        fit();
        this.list.arrangeElements();
        this.list.setMaxHeight(Math.max(HEIGHT, this.boxTop - 34));
        this.list.setX(this.listRight - this.list.getWidth());
        this.list.setY(Math.max(28, this.boxTop - 8 - this.list.getHeight()));
        this.list.arrangeElements();
    }

    @Override
    protected void makeSureWarningButtonIsInBounds() {
        if (this.warning != null) this.warning.setPosition(this.width - this.warning.getWidth() - 5, 5);
    }

    /** With the keys one starts at the first answer, once it is there. */
    @Override
    protected void setInitialFocus() {
        if (this.minecraft.getLastInputType().isKeyboard() && !this.answers.isEmpty() && this.answers.getFirst().visible) choose(this.answers.getFirst());
    }

    // ---- her words

    private static int count(List<FormattedCharSequence> lines) {
        int[] n = {0};
        for (FormattedCharSequence l : lines) l.accept((i, style, letter) -> { n[0]++; return true; });
        return n[0];
    }

    private boolean pageIsWritten() { return this.letters >= count(this.pages.get(this.page)); }

    private boolean isWritten() { return this.page == this.pages.size() - 1 && pageIsWritten(); }

    /** Some of her words are still to come. */
    public boolean isTalking() { return this.written < 0; }

    private void write(long now) {
        if (this.written >= 0) return;
        List<Integer> all = new ArrayList<>();
        for (FormattedCharSequence l : this.pages.get(this.page)) l.accept((i, style, letter) -> all.add(letter));
        while (this.letters < all.size() && now >= this.nextLetter) {
            int letter = all.get(this.letters++);
            this.nextLetter += "。！？.!?…".indexOf(letter) >= 0 ? STOP : "，、；：,;:".indexOf(letter) >= 0 ? COMMA : LETTER;
        }
        if (isWritten()) this.written = now;
    }

    /** All of this page at once; once it is all there, the next one. False when there is nothing more to say. */
    private boolean hurry() {
        if (this.written >= 0) return false;
        if (pageIsWritten()) { this.page++; this.letters = 0; this.nextLetter = Util.getMillis(); }
        else this.letters = count(this.pages.get(this.page));
        if (isWritten()) this.written = Util.getMillis();
        return true;
    }

    /** The answers come one by one. */
    private void bringAnswers(long now) {
        if (this.written < 0) return;
        for (int i = 0; i < this.answers.size(); i++) {
            Answer a = this.answers.get(i);
            if (a.visible || !still() && now < this.written + (i + 1L) * POP) continue;
            a.visible = true;
            if (i == 0) setInitialFocus();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if ((this.warning == null || !this.warning.isMouseOver(event.x(), event.y())) && hurry()) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isSelection() && !(this.warning != null && this.warning.isFocused())) {
            if (this.keyIsDown) return true;
            if (hurry()) { this.keyIsDown = true; return true; }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.isSelection()) this.keyIsDown = false;
        return super.keyReleased(event);
    }

    // ---- the picture

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis(), time = now - this.opened;
        write(now);
        bringAnswers(now);
        boolean still = still();
        float away = this.goesOn || still ? 0 : Math.max(0, 1 - time / (float) SLIDE);
        away *= away;
        int breath = !still && now % 2400 > 1200 ? 1 : 0, down = Math.round(away * (this.height - this.boxTop + 12));
        boolean speaks = this.written < 0 && !pageIsWritten() && now >= this.opened && this.nextLetter - now < COMMA;
        if (this.her != null) this.look.draw(g, this.her, this.left - Math.round(away * (this.left + this.her.width)), Math.max(this.height + HER_FEET - this.her.height, -3) + breath, time, speaks, still);
        int x = this.boxLeft, y = this.boxTop + down;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, BOX, x, y, this.boxWidth, this.height - 6 - this.boxTop);
        int name = this.font.width(this.title), tag = Math.max(48, name + 20), tx = x - (this.her != null ? 10 : 0);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, NAME, tx, y - 9, tag, 17);
        g.text(this.font, this.title, tx + (tag - name) / 2, y - 4, WORDS_CHOSEN, false);
        int rest = this.letters, ty = y + WORDS_TOP;
        for (FormattedCharSequence line : this.pages.get(this.page)) {
            if (rest <= 0) break;
            int most = rest, n = count(List.of(line));
            g.text(this.font, n <= most ? line : sink -> { int[] i = {0}; return line.accept((at, style, letter) -> i[0]++ < most && sink.accept(at, style, letter)); }, x + WORDS_LEFT, ty, WORDS, false);
            rest -= n;
            ty += SPACED;
        }
        if (pageIsWritten() && (this.written < 0 || this.answers.isEmpty()))
            g.blitSprite(RenderPipelines.GUI_TEXTURED, MORE, x + this.boxWidth - 20, this.height - 6 - 13 + (!still && now / 300 % 2 == 0 ? 1 : 0), 9, 6);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    /** What the mouse moves onto is chosen, and stays so when it moves off. */
    @Override
    public void mouseMoved(double x, double y) {
        super.mouseMoved(x, y);
        for (Answer a : this.answers) if (!a.isFocused() && a.isMouseOver(x, y)) choose(a);
    }

    private void choose(Answer a) {
        for (var c : this.children())
            if (c instanceof ContainerEventHandler list && list.children().contains(a)) { this.changeFocus(ComponentPath.path(a, list, this)); return; }
    }

    private boolean isChosen(Answer a) {
        return a.isFocused() || a.isHovered() && this.answers.stream().noneMatch(Answer::isFocused);
    }

    /** One answer. Words too long for a line go on the next, and the pill grows. */
    private class Answer extends Button {
        private final int widest;
        private List<FormattedCharSequence> lines = List.of();

        Answer(Builder from) {
            super(from);
            this.widest = this.getWidth();
        }

        void fit(int room) {
            this.setWidth(Math.min(this.widest, room));
            this.lines = GigiTalkScreen.this.font.split(this.getMessage(), this.getWidth() - 2 * ROUND);
            this.setHeight(HEIGHT + LINE * (Math.max(1, this.lines.size()) - 1));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
            boolean chosen = isChosen(this);
            int see = ARGB.white(this.alpha);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, chosen ? CHOSEN : PLAIN, this.getX(), this.getY(), this.getWidth(), this.getHeight(), see);
            if (chosen) g.blitSprite(RenderPipelines.GUI_TEXTURED, POINTER, this.getX() - POINTER_WIDTH - GAP, this.getY() + (this.getHeight() - POINTER_HEIGHT) / 2, POINTER_WIDTH, POINTER_HEIGHT, see);
            Font font = Minecraft.getInstance().font;
            int y = this.getY() + (this.getHeight() - LINE * this.lines.size()) / 2 + 1;
            for (FormattedCharSequence line : this.lines) {
                g.text(font, line, this.getX() + (this.getWidth() - font.width(line)) / 2, y, ARGB.color(this.alpha, chosen ? WORDS_CHOSEN : WORDS), false);
                y += LINE;
            }
        }
    }
}
