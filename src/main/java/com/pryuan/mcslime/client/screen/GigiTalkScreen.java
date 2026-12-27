package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.gigi.GigiWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.dialog.DialogControlSet;
import net.minecraft.client.gui.screens.dialog.MultiButtonDialogScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A talk with Gigi ({@link GigiWindow}): vanilla's dialog, its answers drawn like the choices in SR2's talks with her. Cream pills with dark words; the
 * chosen one is green with a bright rim and a pink pointer. Only one is chosen at a time, by the mouse or the keys, and Enter takes that one.
 * The pictures: docs/art_spec_v7/ui/paint_gigi_answers.py.
 */
public class GigiTalkScreen extends MultiButtonDialogScreen {
    private static final Identifier PLAIN = McSlimeMod.id("gigi/answer"), CHOSEN = McSlimeMod.id("gigi/answer_chosen"), POINTER = McSlimeMod.id("gigi/pointer");
    private static final int WORDS = 0xFF2B4053, WORDS_CHOSEN = 0xFFFBF6EE;
    private static final int HEIGHT = 20, LINE = 9, ROUND = 12, GAP = 4;
    private static final int POINTER_WIDTH = 10, POINTER_HEIGHT = 14;

    private final List<Answer> answers = new ArrayList<>();
    private @Nullable Button warning;

    public GigiTalkScreen(@Nullable Screen previous, MultiActionDialog talk, DialogConnectionAccess access) {
        super(previous, talk, access);
    }

    @Override
    protected void populateBodyElements(LinearLayout body, DialogControlSet controls, MultiActionDialog talk, DialogConnectionAccess access) {
        this.answers.clear();
        LinearLayout list = LinearLayout.vertical().spacing(GAP);
        list.defaultCellSetting().alignHorizontallyCenter();
        for (ActionButton a : talk.actions()) {
            Answer answer = new Answer(controls.createActionButton(a));
            this.answers.add(answer);
            list.addChild(answer);
        }
        body.addChild(list);
    }

    /** Her name alone. Vanilla's warning button, the way off a server from its window, goes to the corner of the screen. */
    @Override
    protected LayoutElement createTitleWithWarningButton() {
        super.createTitleWithWarningButton().visitWidgets(w -> { if (w instanceof Button b) this.warning = b; });
        return new StringWidget(this.title, this.font);
    }

    @Override
    protected void makeSureWarningButtonIsInBounds() {
        if (this.warning != null) this.warning.setPosition(this.width - this.warning.getWidth() - 5, 5);
    }

    /** With the keys one starts at the first answer. */
    @Override
    protected void setInitialFocus() {
        if (this.minecraft.getLastInputType().isKeyboard() && !this.answers.isEmpty()) choose(this.answers.getFirst());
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
        private final List<FormattedCharSequence> lines;

        Answer(Builder from) {
            super(from);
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
