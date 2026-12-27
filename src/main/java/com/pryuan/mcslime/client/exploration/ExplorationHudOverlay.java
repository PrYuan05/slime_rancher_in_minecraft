package com.pryuan.mcslime.client.exploration;

import com.pryuan.mcslime.client.McSlimeClientConfig;
import com.pryuan.mcslime.client.MessagePopup;
import com.pryuan.mcslime.progression.MapNodeTracker.NodeSpec;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Set;

/**
 * The next beacon as a half transparent marker floating where it is, with its distance; at the picture's edge, with an
 * arrow, when it is out of view (user 2026-12-24, instead of the panel at the left). How many nodes are done is on the map.
 * Outside the overworld, where no beacon is, the same marker shows where the Gigi over a projector sends one ({@link GigiMark}).
 */
public final class ExplorationHudOverlay {
    private static final float OPACITY = 0.62F, TEXT_OPACITY = 0.9F;
    private static final int[] COLOURS = {0, 0x2B6137, 0x3E8A4E, 0xFFFDF8};
    private static final int OUTLINE = 0x20301F, TEXT = 0xFFFDF8;
    private static final int[][][] RUNS = new int[9][][];

    /** How often the beacon's own block is looked for, in ticks. */
    private static final float LOOK_EVERY = 20.0F;

    private static BlockPos from;
    private static Set<String> flags;
    /** The beacon that is shown, and the one that should be: the marker fades out at the first before it goes to the second. */
    private static NodeSpec node, wanted;
    private static BlockPos target;
    /** Where the marker is shown: it glides from the listed place to the beacon's own when that is found. */
    private static Vec3 shown = Vec3.ZERO;
    private static float sinceLook;
    private static int blocks = -1;
    private static String label = "";
    private static int labelWidth;
    private static int side;
    private static boolean below;
    private static float fade, freeTicks;
    private static float alpha, atX, atY;

    private ExplorationHudOverlay() {}

    /** For the capture stage: the spot in the world that the marker marks. */
    public static Vec3 shownAt() {
        return shown;
    }

    /** For the capture log. */
    public static String state() {
        return String.format(java.util.Locale.ROOT, "beacon %s at %s, shown %.1f %.1f %.1f, %s blocks, x %.2f, y %.2f, alpha %.2f, fade %.2f, side %d", node == null ? null : node.id(), target, shown.x, shown.y, shown.z, blocks, atX, atY, alpha, fade, side);
    }

    public static void render(GuiGraphicsExtractor gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        alpha = 0.0F;
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) {
            fade = 0.0F;
            return;
        }
        float passed = delta.getGameTimeDeltaTicks();
        find(mc, passed);
        if (target == null) return;

        int w = gui.guiWidth(), h = gui.guiHeight();
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 to = shown.subtract(camera.position());
        Vector3f d = to.toVector3f();
        boolean barsRight = McSlimeClientConfig.VAC_HUD_SIDE.get() == McSlimeClientConfig.Side.RIGHT;
        BeaconMarkerLayout.Frame frame = BeaconMarkerLayout.frame(w, h, labelWidth, barsRight);
        BeaconMarkerLayout.Spot spot = BeaconMarkerLayout.place(-d.dot(camera.leftVector()), d.dot(camera.upVector()), d.dot(camera.forwardVector()),
                camera.getFov(), w, h, frame, side, below);
        // it changes edges behind the player, or goes to the other side of the crosshair: gone here, in again there
        if (side != 0 && (spot.side() != side && spot.ax() != 0 || spot.below() != below && Math.abs(spot.y() - atY) > 12.0F)) fade = 0.0F;
        side = spot.side();
        below = spot.below();

        BeaconMarkerLayout.Box box = BeaconMarkerLayout.box(spot, labelWidth);
        boolean covered = wanted != node || MessagePopup.coversTop(w, box.x0(), box.y0(), box.x1(), box.y1());
        freeTicks = covered ? 0.0F : Math.min(100.0F, freeTicks + passed);
        fade = BeaconMarkerLayout.fade(fade, covered, freeTicks, passed);
        alpha = fade * BeaconMarkerLayout.near(to.length());
        atX = spot.x();
        atY = spot.y();
        if (alpha < 0.03F) return;

        float time = mc.level.getGameTime() % 24000L + delta.getGameTimeDeltaPartialTick(false);
        float scale = mc.getWindow().getGuiScale();   // whole screen pixels, so that the edges stay sharp and nothing shimmers
        float x = Math.round(spot.x() * scale) / scale;
        float y = Math.round((spot.y() + Mth.sin(time * Mth.TWO_PI / 60.0F) * BeaconMarkerLayout.BOB) * scale) / scale;
        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        draw(gui, mc, spot);
        gui.pose().popMatrix();
    }

    private static void draw(GuiGraphicsExtractor gui, Minecraft mc, BeaconMarkerLayout.Spot spot) {
        int shape = (spot.ay() + 1) * 3 + spot.ax() + 1;
        if (RUNS[shape] == null) RUNS[shape] = BeaconMarkerLayout.runs(spot.ax(), spot.ay());
        for (int[] r : RUNS[shape]) gui.fill(r[1], r[0], r[2], r[0] + 1, argb(COLOURS[r[3]], alpha * OPACITY));
        int tx = -labelWidth / 2, ty = -BeaconMarkerLayout.LABEL_TOP + 1;
        int outline = argb(OUTLINE, alpha * TEXT_OPACITY * 0.6F);
        gui.text(mc.font, label, tx - 1, ty, outline, false);
        gui.text(mc.font, label, tx + 1, ty, outline, false);
        gui.text(mc.font, label, tx, ty - 1, outline, false);
        gui.text(mc.font, label, tx, ty + 1, outline, false);
        gui.text(mc.font, label, tx, ty, argb(TEXT, alpha * TEXT_OPACITY), false);
    }

    private static int argb(int rgb, float a) {
        return Math.round(a * 255.0F) << 24 | rgb;
    }

    /** Again only when the player is on another block, the progress has changed or the beacon has been found; the text only when the distance has. */
    private static void find(Minecraft mc, float passed) {
        boolean entered = BeaconTargets.entered(mc.level);
        BlockPos now = mc.player.blockPosition();
        Set<String> unlocked = ExplorationClientState.getUnlockedFlags();
        // the beacons are all in the overworld: a direction from another dimension would be wrong
        boolean beacons = mc.level.dimension() == Level.OVERWORLD;
        NodeSpec gigis = beacons ? null : GigiMark.in(mc.level.dimension());
        if (entered || !now.equals(from) || unlocked != flags || !beacons && wanted != gigis) {
            from = now;
            flags = unlocked;
            wanted = beacons ? BeaconTargets.nearest(now, unlocked) : gigis;
            measure(mc);
        }
        if (entered || wanted != node && (node == null || fade <= 0.0F)) {
            node = wanted;
            target = node == null ? null : BeaconTargets.place(node);
            if (target != null) shown = above(target);
            sinceLook = LOOK_EVERY;
            fade = 0.0F;
            side = 0;
            measure(mc);
        }
        if (node == null) return;
        sinceLook += passed;
        if (sinceLook >= LOOK_EVERY) {
            sinceLook = 0.0F;
            if (beacons) BeaconTargets.look(mc.level, node);
            BlockPos place = BeaconTargets.place(node);
            if (!place.equals(target)) {
                target = place;
                measure(mc);
            }
        }
        shown = shown.lerp(above(target), Math.min(1.0F, passed * 0.15F));
    }

    private static Vec3 above(BlockPos beacon) {
        return Vec3.atCenterOf(beacon).add(0.0, 1.5, 0.0);
    }

    private static void measure(Minecraft mc) {
        if (target == null) return;
        int far = (int) Math.round(Math.sqrt(from.distSqr(target)));
        if (far == blocks) return;
        blocks = far;
        label = Component.translatable("hud.mcslime.beacon_distance", blocks).getString();
        labelWidth = mc.font.width(label);
    }
}
