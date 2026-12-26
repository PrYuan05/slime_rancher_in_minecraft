package com.pryuan.mcslime.client;

import com.pryuan.mcslime.client.MessagePopupLayout.Box;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.junit.jupiter.api.Test;

import java.util.BitSet;

import static org.junit.jupiter.api.Assertions.*;

/** The message card stays on the screen, off the crosshair and clear of the other cards, and its text can be read. */
class MessagePopupLayoutTest {
    /** 1080p at GUI scale 4, 854x480 at 2, 1440p at 4, 1080p at 3, the smallest window Minecraft allows. */
    private static final int[][] SCREENS = {{480, 270}, {427, 240}, {640, 360}, {640, 360}, {320, 240}};
    /** Nothing, the target card, the weather card, one and three boss bars. */
    private static final int[] UNDER = {0, 40, 50, 17, 55};

    @Test
    void staysOnTheScreenAndOffTheCrosshair() {
        for (int[] s : SCREENS) for (int under : UNDER) for (int lines = 1; lines <= 4; lines++) {
            Box b = MessagePopupLayout.place(s[0], s[1], MessagePopupLayout.textWidth(s[0]), lines, false, under);
            String at = s[0] + "x" + s[1] + " under " + under + ", " + lines + " lines: " + b;
            assertTrue(b.x0() >= 0 && b.x1() <= s[0] && b.y0() >= 0, at);
            assertTrue(b.y1() <= s[1] / 2 - 10, "covers the crosshair, " + at);
        }
    }

    @Test
    void goesBelowWhatIsAlreadyThere() {
        for (int under : new int[]{17, 40, 50}) {
            assertTrue(MessagePopupLayout.place(480, 270, 200, 3, false, under).y0() > under);
        }
    }

    @Test
    void keepsToTheMiddleAndClearOfTheClock() {
        for (int[] s : new int[][]{{480, 270}, {427, 240}, {640, 360}}) for (int under : UNDER) for (int lines = 1; lines <= 4; lines++) {
            Box b = MessagePopupLayout.place(s[0], s[1], MessagePopupLayout.textWidth(s[0]), lines, false, under);
            assertTrue(Math.abs(b.x0() + b.x1() - s[0]) <= 1, "not in the middle: " + b);
            if (b.y0() < 42) assertTrue(b.x1() <= s[0] - 108, "on the purse or the clock: " + b);
        }
    }

    @Test
    void coversOnlyWhatIsUnderACard() {
        for (int[] s : SCREENS) {
            int mid = s[0] / 2;
            for (int cards : new int[]{17, 40, 50, 55}) {   // boss bar, target card, weather card, three boss bars
                assertTrue(MessagePopupLayout.covers(s[0], cards, null, mid - 20, cards - 5, mid + 20, cards + 30));
                assertFalse(MessagePopupLayout.covers(s[0], cards, null, mid - 20, cards + 5, mid + 20, cards + 40), "below the card");
                assertFalse(MessagePopupLayout.covers(s[0], cards, null, mid + 110, cards - 5, mid + 150, cards + 30), "beside the card");
                Box message = MessagePopupLayout.place(s[0], s[1], MessagePopupLayout.textWidth(s[0]), 2, false, cards);
                assertTrue(MessagePopupLayout.covers(s[0], cards, message, mid - 20, message.y1() - 5, mid + 20, message.y1() + 30));
            }
            assertFalse(MessagePopupLayout.covers(s[0], 0, null, mid - 20, 2, mid + 20, 40), "nothing is there");
        }
    }

    /** Where the card was, and how it slid, before it knew of notices (2026-12-26). */
    @Test
    void nothingChangesWhenNothingIsThere() {
        assertEquals(new Box(166, 6, 314, 30), MessagePopupLayout.place(480, 270, 112, 1, false, 0, 0));
        assertEquals(new Box(120, 6, 360, 36), MessagePopupLayout.place(480, 270, 204, 2, false, 0, 0));
        assertEquals(new Box(139, 6, 287, 30), MessagePopupLayout.place(427, 240, 112, 1, true, 0, 0));
        assertEquals(new Box(166, 22, 314, 46), MessagePopupLayout.place(480, 270, 112, 1, false, 17, 0));
        for (int[] s : SCREENS) for (int text : new int[]{40, 112, 204}) for (int lines = 1; lines <= 4; lines++) for (int under : UNDER)
            assertEquals(MessagePopupLayout.place(s[0], s[1], text, lines, false, under), MessagePopupLayout.place(s[0], s[1], text, lines, false, under, 0));
        Box b = MessagePopupLayout.place(480, 270, 112, 1, false, 0, 0);
        assertEquals(0, MessagePopupLayout.edge(b, 0, 0));
        for (float slide = 0; slide <= 1; slide += 0.125F)
            assertEquals(6 - (6 + 24 + 4) * (1 - slide) * (1 - slide) * (1 - slide), MessagePopupLayout.slideY(6, 24, 0, slide), 1e-4F);
    }

    @Test
    void keepsBelowTheNoticesThatWouldLieOnIt() {
        int below = 0, stays = 0;
        for (int[] s : SCREENS) for (int text : new int[]{40, 112, MessagePopupLayout.textWidth(s[0])}) for (int lines = 1; lines <= 4; lines++) for (int under : UNDER) for (int notices = 1; notices <= 5; notices++) {
            Box usual = MessagePopupLayout.place(s[0], s[1], text, lines, false, under), b = MessagePopupLayout.place(s[0], s[1], text, lines, false, under, notices);
            String at = s[0] + "x" + s[1] + ", " + notices + " notices, under " + under + ": " + b;
            assertTrue(b.x0() == usual.x0() && b.x1() == usual.x1() && b.y0() >= 0 && b.y1() <= s[1] / 2 - 10, at);
            boolean clear = b.x1() <= s[0] - MessagePopupLayout.TOAST_W || b.y0() >= notices * MessagePopupLayout.TOAST_SLOT;
            if (!b.equals(usual)) { below++; assertTrue(clear && b.y0() > usual.y0(), at); }
            else if (!clear) { stays++; assertFalse(MessagePopupLayout.room(s[1], lines, false, notices), "it had room below, " + at); }
        }
        assertTrue(below > 0 && stays > 0);
    }

    @Test
    void slidesOutFromUnderWhatItRestsBelow() {
        for (int[] s : SCREENS) for (int under : UNDER) for (int notices = 0; notices <= 3; notices++) {
            Box b = MessagePopupLayout.place(s[0], s[1], 180, 2, false, under, notices);
            int h = b.y1() - b.y0(), edge = MessagePopupLayout.edge(b, under, notices);
            assertTrue(edge >= 0 && edge <= b.y0(), "a card at rest is cut: " + b + ", " + edge);
            assertTrue(MessagePopupLayout.slideY(b.y0(), h, edge, 0) + h < edge || edge == 0, "some of it shows at first");
            assertEquals(b.y0(), MessagePopupLayout.slideY(b.y0(), h, edge, 1));
        }
        assertEquals(17, MessagePopupLayout.edge(MessagePopupLayout.place(480, 270, 112, 1, false, 17, 0), 17, 0), "the boss bar's lower edge");
    }

    /** Notices that come and go all the time move the card down once, and up once when they have been gone for a while. */
    @Test
    void doesNotGoUpAndDownWithTheNotices() {
        var n = new MessagePopupLayout.Notices();
        assertEquals(0, n.seen(0, true, 1));
        for (int i = 0; i < 10; i++) {
            assertEquals(1, n.seen(1, true, 1));
            for (int t = 0; t < MessagePopupLayout.CALM - 1; t++) assertEquals(1, n.seen(0, true, 1), "up again too soon");
        }
        assertEquals(0, n.seen(0, true, 1));
        assertEquals(2, n.seen(2, true, 1));
        for (int t = 0; t < 100; t++) assertEquals(2, n.seen(4, false, 1), "no room below four: it stays where it is");
        n.clear();
        assertEquals(0, n.seen(4, false, 1));
    }

    /** MessagePopup reads this and does without it if it is gone; after an update of the game that should not pass unseen. */
    @Test
    void theGameStillKeepsItsNoticesThere() throws ReflectiveOperationException {
        assertEquals(BitSet.class, ToastManager.class.getDeclaredField("occupiedSlots").getType());
    }

    @Test
    void slidesInOnceAndOutAtTheEnd() {
        float s = 0;
        for (int t = 60; t > 50; t--) s = MessagePopupLayout.slide(s, t, 1);
        assertEquals(1.0F, s);
        for (int i = 0; i < 100; i++) s = MessagePopupLayout.slide(s, 60, 1);   // sent again every tick
        assertEquals(1.0F, s, "a refreshed message moves");
        for (int t = 8; t > 4; t--) s = MessagePopupLayout.slide(s, t, 1);
        float leaving = s;
        assertTrue(leaving > 0 && leaving < 1);
        assertTrue(MessagePopupLayout.slide(s, 60, 1) > leaving, "a refresh while it leaves does not bring it back");
        for (int t = 4; t > 0; t--) s = MessagePopupLayout.slide(s, t, 1);
        assertEquals(0.0F, s, 1e-4F);
    }

    @Test
    void everyColourCanBeReadOnTheCard() {
        int[] legacy = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF,
                0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
        for (int c : legacy) check(c);
        for (int c : new int[]{0xF78FA7, 0x5EC8E0, 0xF6EBCB, 0xFFFFFE, 0x12FF34}) check(c);
        int red = MessagePopupLayout.ink(0xFF5555), green = MessagePopupLayout.ink(0x55FF55);
        assertTrue((red >> 16 & 255) > 2 * (red >> 8 & 255), "red is no longer red");
        assertTrue((green >> 8 & 255) > 2 * (green >> 16 & 255), "green is no longer green");
    }

    private static void check(int c) {
        int ink = MessagePopupLayout.ink(c);
        double contrast = MessagePopupLayout.contrast(ink, MessagePopupLayout.CARD);
        assertTrue(contrast >= 4.5, String.format("%06X -> %06X: contrast %.2f", c, ink, contrast));
    }
}
