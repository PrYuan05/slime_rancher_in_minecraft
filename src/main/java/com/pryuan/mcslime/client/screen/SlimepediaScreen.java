package com.pryuan.mcslime.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.pryuan.mcslime.client.SrDraw;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog;
import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Entry;
import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Tab;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.pryuan.mcslime.client.SrDraw.*;

/**
 * SR2-style Slimepedia: category tabs on top, an icon grid with page pips on the left, a detail card on the right
 * (big icon, name, intro, quick facts, scrolling sections) and a floating card when hovering an icon.
 */
public class SlimepediaScreen extends Screen {
    private static final int COLS = 4, CELL = 26;
    private static final int TEXT_SOFT = 0xFF7A6A50, HINT = 0xFFB8A57A;
    private static final Tab[] TABS = Tab.values();

    // remembered between openings
    private static Tab lastTab = Tab.SLIMES;
    private static final int[] lastSel = new int[TABS.length];

    private Map<Tab, List<Entry>> data;
    private Tab tab = lastTab;
    private int page;
    private double scroll;
    private boolean draggingScroll;
    private long lastSliderSoundMs;

    // layout
    private int L, T, W, H, tabY, gx, gy, gridW, rows, perPage, dx, dy, dw, bottom;
    private final int[] tabX0 = new int[TABS.length], tabX1 = new int[TABS.length];

    // cached detail layout of the selected entry
    private Entry cached;
    private Component cachedName;
    private float nameScale;
    private List<FormattedCharSequence> introLines = List.of();
    private String[] factLabel = new String[0], factValue = new String[0];
    private int factsY1, viewY0, contentH;
    private final List<Line> lines = new ArrayList<>();

    // cached hover card
    private Entry hoverCached;
    private final List<FormattedCharSequence> hoverLines = new ArrayList<>();
    private int hoverW, hoverH;
    private String hoverName = "";

    private record Line(FormattedCharSequence text, boolean title, int y, int w) {}

    public SlimepediaScreen() {
        super(Component.translatable("pedia.mcslime.ui.title"));
    }

    /** Opens on a given tab (and its first entry). */
    public SlimepediaScreen(Tab start) {
        this();
        tab = lastTab = start;
        lastSel[start.ordinal()] = 0;
    }

    @Override
    protected void init() {
        super.init();
        boolean firstOpen = (data == null);
        if (firstOpen) data = SlimepediaEntryCatalog.build();
        layout();
        page = sel() / perPage;
        cached = null;
        hoverCached = null;
        if (firstOpen) playUiSound(McSlimeSounds.SLIMEPEDIA_OPEN.get(), 1.0F);
    }

    @Override
    public void onClose() {
        playUiSound(McSlimeSounds.SLIMEPEDIA_CLOSE.get(), 1.0F);
        super.onClose();
    }

    private static void playUiSound(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    private void playSliderTick() {
        long now = System.currentTimeMillis();
        if (now - lastSliderSoundMs >= 65L) {
            lastSliderSoundMs = now;
            playUiSound(McSlimeSounds.SLIMEPEDIA_SLIDER.get(), 1.05F);
        }
    }

    private List<Entry> entries() { return data.get(tab); }
    private int sel() { return Mth.clamp(lastSel[tab.ordinal()], 0, Math.max(0, entries().size() - 1)); }
    private int pages() { return Math.max(1, (entries().size() + perPage - 1) / perPage); }

    private void layout() {
        W = Math.min(420, this.width - 12);
        H = Math.min(244, this.height - 18);
        L = (this.width - W) / 2;
        T = (this.height - H) / 2 + 4;
        tabY = T + 12;
        int top = T + 38;
        bottom = T + H - 14;
        gx = L + 10;
        gy = top;
        gridW = COLS * CELL + 6;
        rows = Math.max(2, (bottom - top - 22) / CELL);
        perPage = rows * COLS;
        dx = gx + gridW + 8;
        dw = L + W - 10 - dx;
        dy = top;
        layoutTabs();
    }

    private void layoutTabs() {
        int x = L + 10;
        for (int i = 0; i < TABS.length; i++) {
            int w = TABS[i] == tab ? 30 + this.font.width(TABS[i].label()) : 24;
            tabX0[i] = x;
            tabX1[i] = x + w;
            x += w + 3;
        }
    }

    // ------------------------------------------------------------------ state changes
    private void setTab(Tab t) {
        if (t == tab) return;
        tab = lastTab = t;
        layoutTabs();
        page = sel() / perPage;
        scroll = 0;
        cached = null;
        playUiSound(McSlimeSounds.UI_CLICK.get(), 1.08F);
    }

    private void select(int index) {
        int n = entries().size();
        if (n == 0) return;
        index = Math.floorMod(index, n);
        lastSel[tab.ordinal()] = index;
        page = index / perPage;
        scroll = 0;
        cached = null;
        playUiSound(McSlimeSounds.UI_CLICK.get(), 1.0F);
    }

    private void setPage(int p) {
        int next = Math.floorMod(p, pages());
        if (next != page) {
            page = next;
            playUiSound(McSlimeSounds.UI_CLICK.get(), 0.95F);
        }
    }

    // ------------------------------------------------------------------ detail layout cache
    private void cacheDetail(Entry e) {
        cached = e;
        cachedName = e.name().copy().withStyle(ChatFormatting.BOLD);
        int textX = dx + 50, textW = dx + dw - 8 - textX;
        nameScale = this.font.width(cachedName) * 1.5F <= textW ? 1.5F : 1.0F;
        introLines = this.font.split(e.intro(), textW);
        if (introLines.size() > 2) introLines = introLines.subList(0, 2);

        int n = e.facts().size();
        factLabel = new String[n];
        factValue = new String[n];
        int colW = n == 1 ? dw - 16 : (dw - 16) / 2;
        for (int i = 0; i < n; i++) {
            String lab = e.facts().get(i).label().getString() + ": ";
            factLabel[i] = lab;
            factValue[i] = ellipsize(e.facts().get(i).value().getString(), colW - this.font.width(lab) - 4);
        }
        factsY1 = dy + 50 + ((n + 1) / 2) * 11 + 3;
        viewY0 = n == 0 ? dy + 50 : factsY1 + 4;

        lines.clear();
        int y = 2, bodyW = dw - 20;
        for (SlimepediaEntryCatalog.Section s : e.sections()) {
            FormattedCharSequence title = s.title().getVisualOrderText();
            lines.add(new Line(title, true, y, this.font.width(title)));
            y += 14;
            for (FormattedCharSequence l : this.font.split(s.body(), bodyW)) {
                lines.add(new Line(l, false, y, 0));
                y += 10;
            }
            y += 5;
        }
        contentH = y;
        clampScroll();
    }

    private String ellipsize(String s, int w) {
        if (this.font.width(s) <= w) return s;
        return this.font.plainSubstrByWidth(s, Math.max(0, w - this.font.width("…"))) + "…";
    }

    private int viewH() { return bottom - 4 - viewY0; }

    private void clampScroll() {
        scroll = Mth.clamp(scroll, 0, Math.max(0, contentH - viewH()));
    }

    private void cacheHover(Entry e) {
        hoverCached = e;
        hoverLines.clear();
        hoverW = 150;
        hoverName = ellipsize(e.name().getString(), hoverW - 30);
        hoverLines.addAll(this.font.split(e.intro(), hoverW - 12));
        while (hoverLines.size() > 3) hoverLines.remove(hoverLines.size() - 1);
        for (int i = 0; i < Math.min(2, e.facts().size()); i++) {
            var f = e.facts().get(i);
            String s = ellipsize(f.label().getString() + ": " + f.value().getString(), hoverW - 12);
            hoverLines.add(Component.literal(s).withStyle(s2 -> s2.withColor(TEXT_SOFT & 0xFFFFFF)).getVisualOrderText());
        }
        hoverH = 26 + hoverLines.size() * 10;
    }

    // ------------------------------------------------------------------ input
    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_A) { select(sel() - 1); return true; }
        if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_D) { select(sel() + 1); return true; }
        if (k == InputConstants.KEY_UP || k == InputConstants.KEY_W) {
            double before = scroll;
            scroll -= 12;
            clampScroll();
            if (scroll != before) playSliderTick();
            return true;
        }
        if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_S) {
            double before = scroll;
            scroll += 12;
            clampScroll();
            if (scroll != before) playSliderTick();
            return true;
        }
        if (k == InputConstants.KEY_PAGEUP) { setPage(page - 1); return true; }
        if (k == InputConstants.KEY_PAGEDOWN) { setPage(page + 1); return true; }
        if (k == InputConstants.KEY_TAB) {
            setTab(TABS[Math.floorMod(tab.ordinal() + (e.hasShiftDown() ? -1 : 1), TABS.length)]);
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
        double mx = e.x(), my = e.y();
        if (mx >= L + W - 40 && mx <= L + W - 10 && my >= T - 7 && my <= T + 7) { onClose(); return true; }
        for (int i = 0; i < TABS.length; i++) {
            if (mx >= tabX0[i] && mx < tabX1[i] && my >= tabY && my < tabY + 20) { setTab(TABS[i]); return true; }
        }
        int cell = cellAt(mx, my);
        if (cell >= 0) { select(cell); return true; }
        int py = pagerY();
        if (my >= py - 6 && my <= py + 6) {
            if (mx >= gx && mx <= gx + 14) { setPage(page - 1); return true; }
            if (mx >= gx + gridW - 14 && mx <= gx + gridW) { setPage(page + 1); return true; }
            int pages = pages(), px0 = gx + gridW / 2 - (pages * 9) / 2;
            for (int p = 0; p < pages; p++) {
                if (mx >= px0 + p * 9 - 1 && mx < px0 + p * 9 + 8) { setPage(p); return true; }
            }
        }
        int viewH = viewH();
        if (contentH > viewH && mx >= dx + dw - 10 && mx <= dx + dw && my >= viewY0 && my <= bottom - 4) {
            draggingScroll = true;
            updateScrollFromMouse(my);
            playSliderTick();
            return true;
        }
        return super.mouseClicked(e, dbl);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dxMouse, double dyMouse) {
        if (draggingScroll && contentH > viewH()) {
            double before = scroll;
            updateScrollFromMouse(e.y());
            if (Math.abs(scroll - before) >= 1.5) playSliderTick();
            return true;
        }
        return super.mouseDragged(e, dxMouse, dyMouse);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        draggingScroll = false;
        return super.mouseReleased(e);
    }

    private void updateScrollFromMouse(double my) {
        int vy0 = viewY0;
        int vy1 = bottom - 4;
        int viewH = vy1 - vy0;
        if (contentH <= viewH || viewH <= 0) return;
        double ratio = Mth.clamp((my - vy0) / (double) viewH, 0.0, 1.0);
        scroll = ratio * (contentH - viewH);
        clampScroll();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= dx && mx <= dx + dw && my >= dy && my <= bottom) {
            double before = scroll;
            scroll -= sy * 14;
            clampScroll();
            if (scroll != before) playSliderTick();
            return true;
        }
        if (mx >= gx && mx <= gx + gridW && my >= gy && my <= pagerY() + 6) {
            setPage(page - (int) Math.signum(sy));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private int pagerY() { return gy + rows * CELL + 14; }

    /** Index (into the tab's entries) of the grid cell under the mouse, or -1. */
    private int cellAt(double mx, double my) {
        int cx = (int) Math.floor((mx - gx - 3) / CELL), cy = (int) Math.floor((my - gy - 3) / CELL);
        if (mx < gx + 3 || my < gy + 3 || cx < 0 || cx >= COLS || cy < 0 || cy >= rows) return -1;
        int idx = page * perPage + cy * COLS + cx;
        return idx < entries().size() ? idx : -1;
    }

    /** GUI position of the centre of grid cell i on the current page (used by the screenshot stage). */
    public int[] cellCenter(int i) {
        return new int[]{gx + 3 + (i % COLS) * CELL + CELL / 2, gy + 3 + (i / COLS) * CELL + CELL / 2};
    }

    // ------------------------------------------------------------------ drawing
    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float pt) {
        super.extractRenderState(g, mouseX, mouseY, pt);
        List<Entry> list = entries();
        Entry cur = list.isEmpty() ? null : list.get(sel());
        if (cur != null && cur != cached) cacheDetail(cur);

        // panel
        card(g, L, T, L + W, T + H, 12, CREAM_D, CREAM);
        // title + ESC pills floating on the top edge
        int tw = this.font.width(this.title) + 26;
        pill(g, L + W / 2 - tw / 2, T - 9, L + W / 2 + tw / 2, T + 8, TEAL);
        g.text(this.font, this.title, L + W / 2 - this.font.width(this.title) / 2, T - 4, WHITE, false);
        boolean escHover = mouseX >= L + W - 40 && mouseX <= L + W - 10 && mouseY >= T - 7 && mouseY <= T + 7;
        pill(g, L + W - 40, T - 7, L + W - 10, T + 7, escHover ? 0xFFFFFFFF : 0xFFE8E4EE);
        g.text(this.font, "ESC", L + W - 34, T - 3, INK, false);

        int hoverTab = drawTabs(g, mouseX, mouseY);
        int hoverCell = drawGrid(g, list, mouseX, mouseY);
        drawDetail(g, cur);

        Component hint = Component.translatable("pedia.mcslime.ui.hint");
        g.text(this.font, hint, L + W / 2 - this.font.width(hint) / 2, T + H - 11, HINT, false);

        // floating layer
        if (hoverCell >= 0) {
            g.nextStratum();
            drawHoverCard(g, list.get(hoverCell), mouseX, mouseY);
        } else if (hoverTab >= 0 && TABS[hoverTab] != tab) {
            g.nextStratum();
            Component lab = TABS[hoverTab].label();
            int w = this.font.width(lab) + 12, x = (tabX0[hoverTab] + tabX1[hoverTab]) / 2 - w / 2;
            card(g, x, tabY + 22, x + w, tabY + 35, 6, TABS[hoverTab].accent, WHITE);
            g.text(this.font, lab, x + 6, tabY + 25, darken(TABS[hoverTab].accent, 0.7F), false);
        }
    }

    private int drawTabs(GuiGraphicsExtractor g, int mx, int my) {
        int hover = -1;
        for (int i = 0; i < TABS.length; i++) {
            Tab t = TABS[i];
            int x0 = tabX0[i], x1 = tabX1[i];
            boolean on = t == tab, hov = mx >= x0 && mx < x1 && my >= tabY && my < tabY + 20;
            if (hov) hover = i;
            int y = tabY - (on ? 1 : 0);
            pill(g, x0, y + 1, x1, y + 21, darken(on ? t.accent : CREAM_D, 0.85F));   // little 3D lip
            pill(g, x0, y, x1, y + 20, on ? t.accent : hov ? mix(CREAM_M, t.accent, 0.35F) : CREAM_M);
            disc(g, x0 + 11, y + 10, 9, on ? WHITE : CREAM);
            icon(g, t.icon, x0 + 3, y + 2, 16);
            if (on) g.text(this.font, t.label(), x0 + 24, y + 6, WHITE, false);
        }
        // entry count, right-aligned in the tab row
        Component cnt = Component.translatable("pedia.mcslime.ui.entries", entries().size());
        int cw = this.font.width(cnt);
        if (tabX1[TABS.length - 1] + 8 + cw < L + W - 10) g.text(this.font, cnt, L + W - 10 - cw, tabY + 6, HINT, false);
        return hover;
    }

    private int drawGrid(GuiGraphicsExtractor g, List<Entry> list, int mx, int my) {
        int gh = rows * CELL + 6;
        card(g, gx, gy, gx + gridW, gy + gh, 8, CREAM_D, WHITE);
        int hover = cellAt(mx, my), sel = sel();
        int start = page * perPage;
        for (int i = start; i < Math.min(list.size(), start + perPage); i++) {
            Entry e = list.get(i);
            int r = (i - start) / COLS, c = (i - start) % COLS;
            int cx = gx + 3 + c * CELL + CELL / 2, cy = gy + 3 + r * CELL + CELL / 2;
            boolean on = i == sel, hov = i == hover;
            if (on) {
                disc(g, cx, cy, 12, e.accent());
                disc(g, cx, cy, 10, mix(WHITE, e.accent(), 0.25F));
            } else {
                disc(g, cx, cy, 11, hov ? TEAL_L : CREAM_D);
                disc(g, cx, cy, 10, hov ? WHITE : CREAM);
            }
            icon(g, e.icon(), cx - 8, cy - 8 - (hov ? 1 : 0), 16);
        }
        // pager: ◀ pips ▶
        int py = pagerY(), pages = pages();
        boolean many = pages > 1;
        int arrowCol = many ? PINK : CREAM_D;
        arrow(g, gx + 7, py, -1, 5, arrowCol);
        arrow(g, gx + gridW - 7, py, 1, 5, arrowCol);
        int px0 = gx + gridW / 2 - (pages * 9) / 2;
        for (int p = 0; p < pages; p++) {
            boolean on = p == page;
            pill(g, px0 + p * 9, py - 3, px0 + p * 9 + 7, py + 4, on ? tab.accent : CREAM_D);
        }
        return hover;
    }

    private void drawDetail(GuiGraphicsExtractor g, Entry e) {
        card(g, dx, dy, dx + dw, bottom, 8, CREAM_D, WHITE);
        if (e == null) {
            Component m = Component.translatable("pedia.mcslime.ui.empty");
            g.text(this.font, m, dx + dw / 2 - this.font.width(m) / 2, dy + 30, TEXT_SOFT, false);
            return;
        }
        int acc = e.accent();
        // header: big icon disc + name + intro
        int icx = dx + 25, icy = dy + 24;
        disc(g, icx, icy, 20, acc);
        disc(g, icx, icy, 18, mix(WHITE, acc, 0.2F));
        icon(g, e.icon(), icx - 16, icy - 16, 32);
        int nx = dx + 50, ny = dy + 7;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(nx, ny);
        pose.scale(nameScale, nameScale);
        g.text(this.font, cachedName, 0, 0, darken(acc, 0.7F), false);
        pose.popMatrix();
        int iy = ny + Math.round(9 * nameScale) + 3;
        for (FormattedCharSequence l : introLines) {
            g.text(this.font, l, nx, iy, TEXT_SOFT, false);
            iy += 10;
        }
        // quick facts strip
        int n = factLabel.length;
        if (n > 0) {
            roundBox(g, dx + 5, dy + 47, dx + dw - 5, factsY1, 4, mix(CREAM, acc, 0.10F));
            int colW = n == 1 ? dw - 16 : (dw - 16) / 2;
            for (int i = 0; i < n; i++) {
                int fx = dx + 9 + (i % 2) * colW, fy = dy + 50 + (i / 2) * 11;
                g.text(this.font, factLabel[i], fx, fy, TEXT_SOFT, false);
                g.text(this.font, factValue[i], fx + this.font.width(factLabel[i]), fy, BROWN, false);
            }
        }
        // scrolling sections
        int vx0 = dx + 6, vx1 = dx + dw - 8, vy0 = viewY0, vy1 = bottom - 4;
        g.enableScissor(vx0, vy0, vx1, vy1);
        int off = (int) Math.round(scroll);
        for (Line l : lines) {
            int y = vy0 + l.y() - off;
            if (y > vy1 || y < vy0 - 14) continue;
            if (l.title()) {
                pill(g, vx0 + 2, y - 2, vx0 + 2 + l.w() + 12, y + 9, acc);
                g.text(this.font, l.text(), vx0 + 8, y, WHITE, false);
            } else {
                g.text(this.font, l.text(), vx0 + 6, y, BROWN, false);
            }
        }
        g.disableScissor();
        // scrollbar
        int viewH = vy1 - vy0;
        if (contentH > viewH) {
            int tx = dx + dw - 6;
            pill(g, tx, vy0, tx + 3, vy1, CREAM);
            int th = Math.max(12, viewH * viewH / contentH);
            int ty = vy0 + (int) ((viewH - th) * (scroll / (contentH - viewH)));
            pill(g, tx, ty, tx + 3, ty + th, acc);
        }
    }

    private void drawHoverCard(GuiGraphicsExtractor g, Entry e, int mx, int my) {
        if (e != hoverCached) cacheHover(e);
        int x = mx + 12, y = my + 4;
        if (x + hoverW > this.width - 4) x = mx - 12 - hoverW;
        if (y + hoverH > this.height - 4) y = this.height - 4 - hoverH;
        int acc = e.accent();
        card(g, x, y, x + hoverW, y + hoverH, 6, acc, WHITE);
        roundBox(g, x + 1, y + 1, x + hoverW - 1, y + 20, 5, mix(WHITE, acc, 0.22F));
        icon(g, e.icon(), x + 4, y + 3, 16);
        g.text(this.font, hoverName, x + 24, y + 7, darken(acc, 0.65F), false);
        int ly = y + 24;
        for (FormattedCharSequence l : hoverLines) {
            g.text(this.font, l, x + 6, ly, BROWN, false);
            ly += 10;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
