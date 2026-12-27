package com.pryuan.mcslime.client.screen;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;

import java.util.Map;

/**
 * How Gigi looks while she says a line: how she stands and her face. Which line gets which is our own choice, not SR2's; a line that is not in the table
 * gets {@link #CALM}. The picture and where its parts lie: docs/art_spec_v7/ui/paint_gigi_portrait.py.
 */
public record GigiLook(Body body, Eyes eyes, Brow brow, Mouth mouth) {
    public enum Body { CALM, WAVE, THINK, FIX }
    public enum Eyes { OPEN, SIDE, WIDE, SHUT, HAPPY }
    public enum Brow { CALM, UP, THINK, GLAD }
    public enum Mouth { LINE, TALK, O, SLANT, GRIN }

    /** Two pictures of her, each painted at its own size: a texel is a cell of the interface in both. The face's corner: with her head straight, and turned. */
    enum Size {
        SMALL("gigi_portrait", 512, 118, 186, 32, 24, 38, 39, 36, 40), LARGE("gigi_portrait_large", 1024, 164, 258, 44, 32, 53, 55, 51, 57);

        final Identifier picture;
        final int side, width, height, faceWidth, faceHeight, frontX, frontY, turnedX, turnedY;

        Size(String picture, int side, int width, int height, int faceWidth, int faceHeight, int frontX, int frontY, int turnedX, int turnedY) {
            this.picture = McSlimeMod.id("textures/gui/" + picture + ".png");
            this.side = side;
            this.width = width;
            this.height = height;
            this.faceWidth = faceWidth;
            this.faceHeight = faceHeight;
            this.frontX = frontX;
            this.frontY = frontY;
            this.turnedX = turnedX;
            this.turnedY = turnedY;
        }

        private void part(GuiGraphicsExtractor g, int x, int y, int u, int v, int w, int h) {
            g.blit(RenderPipelines.GUI_TEXTURED, this.picture, x, y, u, v, w, h, w, h, this.side, this.side);
        }
    }

    /** The frames of her wave, there and back. */
    private static final int[] WAVE = {1, 2, 3, 2};

    public static final GigiLook CALM = new GigiLook(Body.CALM, Eyes.OPEN, Brow.CALM, Mouth.LINE);
    private static final GigiLook HELLO = new GigiLook(Body.WAVE, Eyes.HAPPY, Brow.GLAD, Mouth.GRIN), THINKS = new GigiLook(Body.THINK, Eyes.SIDE, Brow.THINK, Mouth.SLANT),
            ALARMED = new GigiLook(Body.FIX, Eyes.WIDE, Brow.UP, Mouth.O), GLAD = new GigiLook(Body.CALM, Eyes.HAPPY, Brow.GLAD, Mouth.GRIN),
            EXPLAINS = new GigiLook(Body.FIX, Eyes.OPEN, Brow.CALM, Mouth.LINE), WORRIED = new GigiLook(Body.CALM, Eyes.OPEN, Brow.THINK, Mouth.SLANT);

    private static final String TALK = "dialogue.mcslime.gigi.", LAMP = TALK + "projector.";
    static final Map<String, GigiLook> LOOKS = Map.ofEntries(
            Map.entry(LAMP + "hello", HELLO),
            Map.entry(LAMP + "here.dream_garden_entrance", ALARMED),
            Map.entry(LAMP + "here.sky_mid_courtyard", WORRIED),
            Map.entry(LAMP + "here.ww_corridor", WORRIED),
            Map.entry(LAMP + "here.rung", GLAD),
            Map.entry(LAMP + "here.calm", GLAD),
            Map.entry(LAMP + "go.nullifier", EXPLAINS),
            Map.entry(LAMP + "go.others", THINKS),
            Map.entry(LAMP + "go.core", EXPLAINS),
            Map.entry(LAMP + "go.calm", GLAD),
            Map.entry(LAMP + "about.1", THINKS),
            Map.entry(LAMP + "about.2", WORRIED),
            Map.entry(LAMP + "about.3", THINKS),
            Map.entry(LAMP + "about.4", GLAD),
            Map.entry(TALK + "ready", WORRIED),
            Map.entry(TALK + "core_fight.ready", WORRIED),
            Map.entry(TALK + "core_fight.ready_again", GLAD));

    public static GigiLook of(Component words) {
        return words.getContents() instanceof TranslatableContents t ? LOOKS.getOrDefault(t.getKey(), CALM) : CALM;
    }

    /** @param time milliseconds since she took this look; @param speaks her mouth moves; @param still no blinking and waving */
    void draw(GuiGraphicsExtractor g, Size size, int x, int y, long time, boolean speaks, boolean still) {
        int frame = switch (this.body) { case CALM -> 0; case WAVE -> still ? 1 : WAVE[(int) (time / 180 % WAVE.length)]; case THINK -> 4; case FIX -> 5; };
        boolean front = this.body == Body.CALM || this.body == Body.THINK;
        size.part(g, x, y, frame % 4 * size.width, frame / 4 * size.height, size.width, size.height);
        int fx = x + (front ? size.frontX : size.turnedX), fy = y + (front ? size.frontY : size.turnedY), w = size.faceWidth, h = size.faceHeight, row = 2 * size.height + (front ? 0 : h);
        boolean blinks = !still && this.eyes != Eyes.HAPPY && time % 3700 > 3570;
        Mouth m = speaks && !still ? (time / 110 % 2 == 0 ? Mouth.TALK : this.mouth == Mouth.O ? Mouth.O : Mouth.LINE) : this.mouth;
        size.part(g, fx, fy, (blinks ? Eyes.SHUT : this.eyes).ordinal() * w, row, w, h);
        size.part(g, fx, fy, (5 + this.brow.ordinal()) * w, row, w, h);
        size.part(g, fx, fy, (9 + m.ordinal()) * w, row, w, h);
        if (frame >= 4) size.part(g, x, y, (frame - 2) * size.width, size.height, size.width, size.height);   // the hand before her face
    }
}
