package com.pryuan.mcslime.client.exploration;

/** Where the floating beacon marker goes and how visible it is: plain numbers, in GUI pixels. */
final class BeaconMarkerLayout {
    /** The round part's radius, the tip below its middle, and the distance's text above it. */
    static final int R = 11, TIP = 16, LABEL_TOP = 23;
    /** The marker's middle is this far above the spot it marks, so walking towards the spot does not put it on the crosshair. */
    static final int LIFT = 34;
    static final int BOB = 2;
    /** Kept free: purse, clock and the first message line at the top; the Vacpack's name label, its cards and the bars at the bottom. */
    private static final int TOP = 46, BOTTOM = 78;
    /** StatBarsHud's bars when they are set to the right side. */
    private static final int BARS_W = 98;
    /** The marker keeps this far from the middle of the screen; beside that it comes down to its own height over SLOPE pixels. */
    private static final int CROSSHAIR = 14, SLOPE = 50;
    private static final double NEAR_GONE = 6, NEAR_FULL = 14;
    private static final double BEHIND = Math.toRadians(170);
    static final float FADE_OUT_TICKS = 4, FADE_IN_TICKS = 6, WAIT_TICKS = 4;

    private BeaconMarkerLayout() {}

    /** Where the marker's middle may be. */
    record Frame(float x0, float y0, float x1, float y1) {}

    /**
     * The marker's middle; ax, ay = the edge it is held at (-1 left/top, 1 right/bottom, 0 none); side = where the beacon is,
     * left or right; below = it is under the crosshair's height, not held above it.
     */
    record Spot(float x, float y, int ax, int ay, int side, boolean below) {
        boolean held() {
            return ax != 0 || ay != 0;
        }
    }

    record Box(float x0, float y0, float x1, float y1) {
        boolean meets(float ox0, float oy0, float ox1, float oy1) {
            return x0 < ox1 && x1 > ox0 && y0 < oy1 && y1 > oy0;
        }
    }

    static Frame frame(int guiWidth, int guiHeight, int labelWidth, boolean barsRight) {
        float half = Math.max(R + 6, labelWidth / 2.0F + 6);
        return new Frame(half, TOP + LABEL_TOP + BOB, guiWidth - half - (barsRight ? BARS_W : 0), guiHeight - BOTTOM - TIP - BOB);
    }

    static Box box(Spot s, int labelWidth) {
        float half = Math.max(R, labelWidth / 2.0F + 1);
        return new Box(s.x - half, s.y - LABEL_TOP - BOB, s.x + half, s.y + TIP + BOB);
    }

    /**
     * right, up, forward = the beacon as the camera sees it. Inside the picture this is the usual perspective. A beacon
     * further to the side is turned about the camera's up axis until it is at the frame's edge: at the edge both give the
     * same place, so the marker slides there without a jump, and one behind the camera stays on the side to turn to.
     * It never covers the crosshair: a beacon on or just under it has its marker above it, one further down below it.
     */
    static Spot place(double right, double up, double forward, double fovDegrees, int guiWidth, int guiHeight, Frame f, int lastSide, boolean lastBelow) {
        double focal = guiHeight / 2.0 / Math.tan(Math.toRadians(Math.clamp(fovDegrees, 1.0, 170.0)) / 2);
        double level = Math.max(1.0E-4, Math.hypot(right, forward));
        double angle = Math.atan2(right, forward);
        int side = angle < 0 ? -1 : 1;
        // straight behind, a small turn would throw it from one edge to the other: it keeps its side until it is clear
        if (Math.abs(angle) > BEHIND && lastSide != 0) {
            side = lastSide;
            angle = side * Math.PI;
        }
        double left = Math.atan((f.x0 - guiWidth / 2.0) / focal), rightmost = Math.atan((f.x1 - guiWidth / 2.0) / focal);
        double a = Math.clamp(angle, left, rightmost);
        double x = guiWidth / 2.0 + focal * Math.tan(a);
        double y = guiHeight / 2.0 - focal * up / (level * Math.cos(a)) - LIFT;
        double lowest = guiHeight / 2.0 - CROSSHAIR - TIP - BOB, highest = guiHeight / 2.0 + CROSSHAIR + LABEL_TOP + BOB;
        boolean below = highest <= f.y1 && y >= highest + (lastBelow ? 0 : 8);
        double bottom = f.y1;
        if (!below) {
            double beside = Math.clamp((Math.abs(x - guiWidth / 2.0) - f.x0 - CROSSHAIR) / SLOPE, 0.0, 1.0);
            bottom = Math.max(f.y0, lowest + (f.y1 - lowest) * beside);
        }
        return new Spot((float) x, (float) Math.clamp(y, f.y0, bottom),
                angle < left ? -1 : angle > rightmost ? 1 : 0, y < f.y0 ? -1 : y > f.y1 ? 1 : 0, side, below);
    }

    /** Close to the beacon it goes, so as not to cover it. */
    static float near(double blocks) {
        return (float) Math.clamp((blocks - NEAR_GONE) / (NEAR_FULL - NEAR_GONE), 0.0, 1.0);
    }

    /** Game ticks, not frames. covered = a message or a card is in its place; freeTicks = how long none has been. */
    static float fade(float now, boolean covered, float freeTicks, float ticksPassed) {
        if (covered) return Math.max(0.0F, now - ticksPassed / FADE_OUT_TICKS);
        return freeTicks < WAIT_TICKS ? now : Math.min(1.0F, now + ticksPassed / FADE_IN_TICKS);
    }

    // ------------------------------------------------------------------ the picture
    static final int EDGE = 1, FILL = 2, MARK = 3;

    /**
     * The marker's pixels as runs {y, x0, x1, colour} around its middle, every pixel once: it is drawn half transparent, and
     * shapes laid over each other would show through. (0, 0) is the pin, the others the disc with an arrow that way.
     */
    static int[][] runs(int ax, int ay) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int y = -R; y <= TIP; y++) {
            int from = 0, colour = 0;
            for (int x = -R; x <= R + 1; x++) {
                int c = x > R ? 0 : pixel(x, y, ax, ay);
                if (c == colour) continue;
                if (colour != 0) out.add(new int[]{y, from, x, colour});
                from = x;
                colour = c;
            }
        }
        return out.toArray(new int[0][]);
    }

    private static int pixel(int x, int y, int ax, int ay) {
        boolean pin = ax == 0 && ay == 0;
        int d = x * x + y * y;
        if (d > R * R + R) return pin && y > 0 && Math.abs(x) <= TIP - y ? EDGE : 0;
        if (d > (R - 1) * (R - 1) + R - 1) return EDGE;
        if (pin) {
            int diamond = Math.abs(x) + Math.abs(y);
            return diamond <= 6 && diamond > 2 ? MARK : FILL;
        }
        double len = Math.hypot(ax, ay), along = (x * ax + y * ay) / len, across = Math.abs(x * ay - y * ax) / len;
        boolean head = along >= -0.2 && along <= 7 && across <= (7 - along) * 0.85, shaft = along < 0 && along >= -6.5 && across <= 1.1;
        return head || shaft ? MARK : FILL;
    }
}
