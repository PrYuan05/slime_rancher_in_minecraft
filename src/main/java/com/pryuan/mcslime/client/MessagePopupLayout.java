package com.pryuan.mcslime.client;

/** Where the message card goes and which text colours it uses: plain numbers, in GUI pixels. */
final class MessagePopupLayout {
    /** The height of a line, and that of every line of a message with key pictures in it. */
    static final int LINE = 10, KEY_LINE = 15, PAD = 8, BADGE = 20;
    static final int TOP = 6, GAP = 5, SLIDE_TICKS = 8;
    static final int CARD = 0xF6EBCB;

    /** TargetInfoHud's purse and clock (right 112 px, to y 44). */
    private static final int CORNER_W = 112, CORNER_Y1 = 46;
    private static final int MAX_W = 240, MIN_W = 160, EDGE = 6;
    /** Half the width of the widest of the weather card, the target card and the boss bars, and some air around a card. */
    private static final int CARDS_HALF = 108, AIR = 3;
    /** The crosshair's arms and a little air. */
    private static final int CROSSHAIR = 10;
    /** The game's own notices in the top right corner (an advancement, a recipe): how wide they are, and how high each place there is. */
    static final int TOAST_W = 160, TOAST_SLOT = 32;
    /** How long there have to be fewer notices before the card goes up again (ticks). */
    static final int CALM = 20;

    private MessagePopupLayout() {}

    record Box(int x0, int y0, int x1, int y1) {}

    static int textWidth(int guiWidth) {
        return Math.min(guiWidth - 2 * EDGE, Math.clamp(guiWidth - 2 * CORNER_W, MIN_W, MAX_W)) - 2 * PAD - BADGE;
    }

    /** For a text too long for the normal card: almost the whole width. */
    static int wideTextWidth(int guiWidth) {
        return guiWidth - 2 * EDGE - 2 * PAD - BADGE;
    }

    static int height(int lines, boolean keys) {
        return Math.max(24, keys ? lines * KEY_LINE + 8 : lines * LINE + 10);
    }

    static boolean tooTall(int lines, boolean keys, int guiHeight) {
        return TOP + height(lines, keys) > guiHeight / 2 - CROSSHAIR;
    }

    /**
     * The card at rest. under = the lowest edge of what is already at the top middle (weather card, target card, boss
     * bars), 0 when nothing is. It never reaches the crosshair, even if it then has to cover one of those.
     */
    static Box place(int guiWidth, int guiHeight, int textWidth, int lines, boolean keys, int under) {
        int w = textWidth + 2 * PAD + BADGE, h = height(lines, keys);
        int y0 = under > 0 ? Math.max(TOP, under + GAP) : TOP;
        int x0 = (guiWidth - w) / 2;
        if (x0 + w > guiWidth - CORNER_W) y0 = Math.max(y0, CORNER_Y1);   // so wide that it would reach the clock: below it
        y0 = Math.max(TOP, Math.min(y0, guiHeight / 2 - CROSSHAIR - h));
        return new Box(x0, y0, x0 + w, y0 + h);
    }

    /** Whether a card has room below so many notices, clear of the crosshair. */
    static boolean room(int guiHeight, int lines, boolean keys, int notices) {
        return notices * TOAST_SLOT + GAP + height(lines, keys) <= guiHeight / 2 - CROSSHAIR;
    }

    /** The card at rest: in its usual place or, if notices in the corner would lie on it there and it has room below them, below them. */
    static Box place(int guiWidth, int guiHeight, int textWidth, int lines, boolean keys, int under, int notices) {
        Box usual = place(guiWidth, guiHeight, textWidth, lines, keys, under);
        int y0 = notices * TOAST_SLOT + GAP;
        if (notices <= 0 || usual.x1() + AIR <= guiWidth - TOAST_W || usual.y0() >= y0 || !room(guiHeight, lines, keys, notices)) return usual;
        return new Box(usual.x0(), y0, usual.x1(), y0 + usual.y1() - usual.y0());
    }

    /** The lower edge of what the card rests below, 0 for nothing: it slides out from under that and back, not over it. */
    static int edge(Box rest, int under, int notices) {
        int corner = notices * TOAST_SLOT;
        return Math.min(rest.y0(), corner > under && rest.y0() >= corner ? corner : under);
    }

    /** The card's top while it slides: all of it above the edge at slide 0, in its place at 1. */
    static float slideY(float y, int height, int edge, float slide) {
        float away = 1.0F - slide;
        return y - (y - edge + height + 4) * away * away * away;
    }

    /** The places taken by notices as the card sees them: more at once, fewer only after a while, so that it does not go up and down as they come and go. */
    static final class Notices {
        private int places;
        private float calm;

        /** room = the card would fit below that many; if not, it stays where it is. */
        int seen(int now, boolean room, float ticksPassed) {
            if (!room) calm = 0.0F;
            else if (now >= places || (calm += ticksPassed) >= CALM) {
                places = now;
                calm = 0.0F;
            }
            return places;
        }

        void clear() {
            places = 0;
            calm = 0.0F;
        }
    }

    /** cards = the lowest edge of the cards above the message, 0 for none; message = its card at rest, null for none. */
    static boolean covers(int guiWidth, int cards, Box message, float x0, float y0, float x1, float y1) {
        int mid = guiWidth / 2;
        if (cards > 0 && y0 < cards + AIR && x0 < mid + CARDS_HALF && x1 > mid - CARDS_HALF) return true;
        return message != null && y0 < message.y1() + AIR && x0 < message.x1() + AIR && x1 > message.x0() - AIR;
    }

    /** 0 = above the screen, 1 = in place. In while the message has time left, out in its last ticks; a refresh turns it round. */
    static float slide(float now, float ticksLeft, float ticksPassed) {
        float step = ticksPassed / SLIDE_TICKS;
        return Math.clamp(ticksLeft > SLIDE_TICKS ? now + step : now - step, 0.0F, 1.0F);
    }

    /** A message's own colour, made dark enough for the cream card; red stays red, green stays green. */
    static int ink(int rgb) {
        return switch (rgb & 0xFFFFFF) {
            case 0xFFFFFF -> 0x4A3A28;   // white: the card's normal text
            case 0xAAAAAA -> 0x6B5D45;   // gray
            case 0xFF5555 -> 0xB3261E;   // red
            case 0xAA0000 -> 0x8E1414;   // dark red
            case 0x55FF55 -> 0x25702B;   // green
            case 0x00AA00 -> 0x1B5922;   // dark green
            case 0xFFFF55 -> 0x855600;   // yellow
            case 0xFFAA00 -> 0x994800;   // gold
            case 0x55FFFF -> 0x0C6573;   // aqua
            case 0x00AAAA -> 0x0A535E;   // dark aqua
            case 0x5555FF -> 0x3D3DC4;   // blue
            case 0xFF55FF -> 0x9A2A9A;   // light purple
            case 0xAA00AA -> 0x7F127F;   // dark purple
            default -> darkened(rgb & 0xFFFFFF);
        };
    }

    private static int darkened(int rgb) {
        int c = rgb;
        while (contrast(c, CARD) < 4.5) {
            c = (c >> 16 & 255) * 9 / 10 << 16 | (c >> 8 & 255) * 9 / 10 << 8 | (c & 255) * 9 / 10;
        }
        return c;
    }

    /** WCAG contrast ratio of two colours (1-21; 4.5 is the usual floor for text). */
    static double contrast(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(int c) {
        return 0.2126 * linear(c >> 16 & 255) + 0.7152 * linear(c >> 8 & 255) + 0.0722 * linear(c & 255);
    }

    private static double linear(int v) {
        double s = v / 255.0;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}
