package com.pryuan.mcslime.client.dimension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.List;

/**
 * Draws the radiant beams like SR2's: one straight band that always faces the player, an orange glow with a yellow core
 * running along it. Between two devices it is wide at both ends and thin in the middle; one that meets no device gets
 * thinner and redder on the way, and glows where it touches a wall, or fades right out over its last blocks in the open.
 * <p>
 * One band only, and nothing written to the depth buffer: glow and core used to be separate bands crossing on the same
 * planes, which hid each other pixel by pixel and flickered (user 2026-12-23).
 */
public final class RadiantBeamRenderer {
    /** 16 strips of 16 pixels: 4 along half a linked beam (end to middle), 12 along an open one. See docs/art_spec_v7/beam. */
    private static final Identifier TEX_BEAM = McSlimeMod.id("textures/environment/radiant_beam.png");
    /** Left half: the ring where a beam takes hold; right half: the glow on a wall. */
    private static final Identifier TEX_SPOTS = McSlimeMod.id("textures/environment/radiant_beam_spots.png");
    private static final int FULL_BRIGHT = 0x00F000F0;

    static final int LINK_PARTS = 8, OPEN_PARTS = 12;
    /** Blocks the pattern takes to repeat, and how fast it runs along the beam, blocks a second. */
    private static final float TILE = 8.0F, FLOW = 3.0F;
    /** The last blocks of a beam in the open, over which it fades out. */
    static final double FADE_BLOCKS = 8.0D;
    /** The first blocks of a beam, over which it opens from the size of the lens it comes out of, and that size. */
    static final double OPENING_BLOCKS = 1.6D, OPENING = 0.62D;
    private static final int OPENING_PARTS = 3;
    /** No beam is wider than this. */
    private static final double WIDEST = 0.84D;
    /** From how far off its middle line a beam is a band in full, and from how near only the glow of one seen from its end. */
    static final double BESIDE = 0.6D, INSIDE = 0.12D;
    private static final double GLOW_RADIUS = 0.55D, FAR = 256.0D;

    private RadiantBeamRenderer() {}

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        long now = net.minecraft.util.Util.getMillis();
        List<RadiantBeamClient.Leg> legs = RadiantBeamClient.legs(Minecraft.getInstance().level, now);
        if (legs.isEmpty()) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        float flow = (now % 80000L) / 1000.0F * FLOW % TILE;
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(TEX_BEAM, true), (pose, vc) -> {
            for (var leg : legs) band(vc, pose, leg.seg, cam, leg.shown(now), flow);
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.beaconBeam(TEX_SPOTS, true), (pose, vc) -> {
            for (var leg : legs) {
                fromInside(vc, pose, leg.seg, cam, leg.shown(now));
                if (leg.seg.end().isWall()) glow(vc, pose, leg.seg, cam, leg.shown(now));
                else if (leg.seg.end() == End.LINK && leg.ring && now - leg.born < RadiantBeamClient.RING_MS)
                    ring(vc, pose, leg.seg.tip().subtract(cam), (now - leg.born) / (float) RadiantBeamClient.RING_MS);
            }
        });
    }

    /** How wide a beam is, {@code t} of its way along. */
    static double width(End end, double t) {
        if (end == End.LINK) {
            double u = Math.abs(t - 0.5D) * 2.0D;   // 1 at the ends, 0 in the middle
            return u > 0.5D ? 0.55D + (u - 0.5D) * 0.5D : 0.42D + u * 0.26D;
        }
        if (t < 0.25D) return Math.min(WIDEST, 1.0D - t * 1.36D);
        if (t < 0.5D) return 0.66D - (t - 0.25D) * 0.96D;
        return 0.42D - (t - 0.5D) * 0.16D;
    }

    /** How long a beam {@code length} long takes to open, as a part of its way. */
    static double openBy(double length) { return Math.min(OPENING_BLOCKS / length, 0.5D); }

    /** What is open of its width {@code t} of its way along. */
    static double open(double t, double length) {
        double u = Math.min(1.0D, t / openBy(length));
        return OPENING + (1.0D - OPENING) * u * u * (3.0D - 2.0D * u);
    }

    /** Where a beam {@code length} long starts to fade, as a part of its way; 1 if it does not. */
    static double fadeFrom(End end, double length) {
        return end == End.AIR ? Math.max(0.5D, 1.0D - FADE_BLOCKS / length) : 1.0D;
    }

    /**
     * How much of its width a beam keeps for an eye {@code off} blocks from its middle line; the glow of
     * {@link #fromInside} takes over from it. Narrower and not fainter: half-clear yellow on a blue sky is green.
     */
    static float beside(double off) {
        double t = net.minecraft.util.Mth.clamp((off - INSIDE) / (BESIDE - INSIDE), 0.0D, 1.0D);
        return (float) (t * t * (3.0D - 2.0D * t));
    }

    /** The parts a beam is drawn in: evenly long, with more cuts where it opens and one where the fading starts. */
    static double[] cuts(End end, double length) {
        int n = end == End.LINK ? LINK_PARTS : OPEN_PARTS;
        double open = openBy(length), fade = fadeFrom(end, length);
        java.util.TreeSet<Double> cuts = new java.util.TreeSet<>();
        for (int i = 0; i <= n; i++) if (Math.abs(i / (double) n - fade) > 1.0E-3D) cuts.add(i / (double) n);
        for (int i = 1; i <= OPENING_PARTS; i++) cuts.add(open * i / OPENING_PARTS);
        cuts.add(fade);
        return cuts.stream().mapToDouble(Double::doubleValue).toArray();
    }

    /** The strip of the texture for the part around {@code t}. */
    static int strip(End end, double t) {
        return end == End.LINK ? Math.min(3, (int) (Math.min(t, 1.0D - t) * LINK_PARTS)) : 4 + Math.min(OPEN_PARTS - 1, (int) (t * OPEN_PARTS));
    }

    private static void band(VertexConsumer vc, PoseStack.Pose pose, BeamSegment seg, Vec3 cam, float shown, float flow) {
        Vec3 from = seg.start().subtract(cam), way = seg.tip().subtract(seg.start());
        double length = way.length();
        if (length < 0.05D || shown <= 0.0F) return;
        Vec3 along = way.scale(1.0D / length);
        double nearest = net.minecraft.util.Mth.clamp(-from.dot(along), 0.0D, length);
        if (from.add(along.scale(nearest)).lengthSqr() > FAR * FAR) return;
        // square to the beam and to the look at it: the same all along a straight line
        Vec3 side = along.cross(from.scale(-1.0D));
        double narrow = beside(side.length());   // a flat band covers the screen from close by and has no side from the line itself
        if (narrow <= 0.0D) return;
        side = side.normalize();
        double fade = fadeFrom(seg.end(), length);
        double[] cuts = cuts(seg.end(), length);
        for (int i = 0; i + 1 < cuts.length; i++) {
            double t0 = cuts[i], t1 = cuts[i + 1];
            int strip = strip(seg.end(), (t0 + t1) / 2.0D);
            float u0 = strip / 16.0F + 1.0E-4F, u1 = (strip + 1) / 16.0F - 1.0E-4F;
            float v0 = (float) ((t0 * length - flow) / TILE), v1 = (float) ((t1 * length - flow) / TILE);
            float a0 = shown * (t0 <= fade ? 1.0F : (float) ((1.0D - t0) / (1.0D - fade))), a1 = shown * (t1 <= fade ? 1.0F : (float) ((1.0D - t1) / (1.0D - fade)));
            Vec3 p = from.add(along.scale(t0 * length)), q = from.add(along.scale(t1 * length));
            Vec3 w0 = side.scale(narrow * width(seg.end(), t0) * open(t0, length) / 2.0D), w1 = side.scale(narrow * width(seg.end(), t1) * open(t1, length) / 2.0D);
            // counter-clockwise as the camera sees it; the beam's other side can never be seen
            vertex(vc, pose, p.subtract(w0), u0, v0, a0);
            vertex(vc, pose, p.add(w0), u1, v0, a0);
            vertex(vc, pose, q.add(w1), u1, v1, a1);
            vertex(vc, pose, q.subtract(w1), u0, v1, a1);
        }
    }

    /** An eye in the beam, or on the line it runs along: a soft glow a few blocks up and down the beam, where its light comes from. */
    private static void fromInside(VertexConsumer vc, PoseStack.Pose pose, BeamSegment seg, Vec3 cam, float shown) {
        Vec3 from = seg.start().subtract(cam), way = seg.tip().subtract(seg.start());
        double length = way.length();
        if (length < 0.05D) return;
        Vec3 along = way.scale(1.0D / length);
        shown *= 1.0F - beside(along.cross(from).length());
        double eye = -from.dot(along);
        if (shown <= 0.0F || eye < -FAR || eye > length + FAR) return;
        double last = Double.NaN;
        for (int s = -1; s <= 1; s += 2) {
            double at = net.minecraft.util.Mth.clamp(eye + s * 6.0D, 0.0D, length), far = at - eye;
            if (at == last || Math.abs(far) < 0.7D) continue;
            last = at;
            facing(vc, pose, from.add(along.scale(at)), along.scale(-Math.signum(far)), width(seg.end(), at / length), shown * (seg.end() == End.AIR && at / length > fadeFrom(seg.end(), length)
                    ? (float) ((1.0D - at / length) / (1.0D - fadeFrom(seg.end(), length))) : 1.0F));
        }
    }

    /** The glow on the wall a beam ends on, flat against it. */
    private static void glow(VertexConsumer vc, PoseStack.Pose pose, BeamSegment seg, Vec3 cam, float shown) {
        Vec3 way = seg.tip().subtract(seg.start());
        if (way.lengthSqr() < 0.0025D) return;
        Vec3 out = switch (seg.end()) {
            case WALL_X -> new Vec3(-Math.signum(way.x), 0, 0);
            case WALL_Z -> new Vec3(0, 0, -Math.signum(way.z));
            default -> way.normalize().scale(-1.0D);
        };
        Vec3 mid = seg.tip().subtract(cam).add(out.scale(0.03D));
        if (mid.dot(out) >= 0.0D || mid.lengthSqr() > FAR * FAR) return;   // behind the wall
        facing(vc, pose, mid, out, GLOW_RADIUS, shown);
    }

    /** A round glow at {@code mid} that faces the way of {@code out}. */
    private static void facing(VertexConsumer vc, PoseStack.Pose pose, Vec3 mid, Vec3 out, double radius, float alpha) {
        Vec3 right = (Math.abs(out.y) > 0.9D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(out).normalize().scale(radius);
        spot(vc, pose, mid, right, out.cross(right).normalize().scale(radius), 0.5F, alpha);
    }

    /** The ring that opens where a beam takes hold of a device, facing the player. */
    private static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 at, float t) {
        double far = at.length();
        if (far < 0.7D || far > FAR) return;
        Vec3 out = at.scale(-1.0D / far);
        Vec3 right = (Math.abs(out.y) > 0.99D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(out).normalize();
        double r = 0.5D + 1.3D * t;
        spot(vc, pose, at.add(out.scale(0.6D)), right.scale(r), out.cross(right).scale(r), 0.0F, (1.0F - t) * 0.9F);
    }

    private static void spot(VertexConsumer vc, PoseStack.Pose pose, Vec3 mid, Vec3 right, Vec3 up, float u, float alpha) {
        vertex(vc, pose, mid.subtract(right).add(up), u, 0.0F, alpha);
        vertex(vc, pose, mid.subtract(right).subtract(up), u, 1.0F, alpha);
        vertex(vc, pose, mid.add(right).subtract(up), u + 0.5F, 1.0F, alpha);
        vertex(vc, pose, mid.add(right).add(up), u + 0.5F, 0.0F, alpha);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, float alpha) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(1.0F, 1.0F, 1.0F, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
