package com.pryuan.mcslime.client.dimension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity;
import com.pryuan.mcslime.client.render.CorralZoneClientCache;
import com.pryuan.mcslime.client.render.RainbowFlames;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.mechanic.disruption.FlameWall;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Draws the radiant beams like SR2's: one straight band that always faces the player, an orange glow with a yellow core
 * running along it. Between two devices it is wide at both ends and thin in the middle; one that meets no device gets
 * thinner and redder on the way, and glows where it touches a wall, or fades right out over its last blocks in the open.
 * <p>
 * One band only, and nothing written to the depth buffer: glow and core used to be separate bands crossing on the same
 * planes, which hid each other pixel by pixel and flickered (user 2026-12-23).
 * <p>
 * Without "improved transparency" the game draws what is see-through in steps, whatever stands before what: devices and flames, slimes, the
 * see-through blocks, the cloud sea, particles. Most of it writes depth. A beam drawn before a step is painted over by what is behind it, one drawn
 * after it is hidden by what is before it. So a beam is drawn after the cloud sea, but its parts behind a window before the blocks ({@link #BLOCKS})
 * and those behind something a device draws, or the mist about a slime, before the devices ({@link #DEVICES}).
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

    /** What a part of a beam stands behind: something that devices, flames or corrals draw, or a slime's mist; only see-through blocks or the cloud sea; nothing. */
    static final int DEVICES = 0, BLOCKS = 1, NOTHING = 2;
    /** An order after those of everything else, up to the see-through blocks. A slime takes up to 16. */
    static final int LAST = 100;
    /** What may stand before a beam is looked up again when the eye has moved so many blocks, and after so many ms. */
    static final double LOOKS_FROM = 1.0D;
    private static final long LOOKS_AFTER = 250L;
    /** No farther than this does the view bob from the eye of a walking player. */
    private static final double BOBS = 0.12D;
    /** The walls of flames and the tick each was last seen burning; one that is put out dies down for a while, a little less than so many ticks. */
    private static final Map<FlameWall, Long> FLAMES = new HashMap<>();
    private static final int FLAMES_DIE = 70;
    /** So far below its posts may the ground under a corral's wall lie. */
    private static final double GROUND = 8.0D;
    /** So far from its own chunk may a block entity still draw. */
    private static final double DEVICE_REACH = 16.0D;
    /** So far to each side of its middle reaches the glass of a water gate, of the rectangular one and of the round one. */
    private static final double GATE_GLASS = 5.7D, DISC_GLASS = 7.0D;
    /** So far may a slime get before what stands before a beam is looked up again. */
    private static final double SLIMES_GET = 4.0D;
    private static final Vec3 ABOUT = new Vec3(WIDEST, WIDEST, WIDEST);
    /** Past the ends of every level. */
    private static final double OUTSIDE = 3.0E7D;
    /** The sheets of the labyrinth's cloud sea, which are no blocks: from the lower plain one to the tops of the Sky's puffs. */
    private static final AABB CLOUDS = new AABB(-OUTSIDE, 28.0D, -OUTSIDE,
            OUTSIDE, LabyrinthSkyLighting.CLOUD_SURFACE_Y + LabyrinthCloudLight.sliceOffset(LabyrinthCloudLight.SLICES - 1), OUTSIDE);
    /** The see-through part of a block by its state, as the models {@link #readFrom} have it: none, all of its cell, or a box in or about it. */
    private static final Map<BlockState, AABB> SEE_THROUGH = new IdentityHashMap<>();
    static final AABB NONE = new AABB(0, 0, 0, 0, 0, 0), WHOLE = new AABB(0, 0, 0, 1, 1, 1);
    private static @Nullable Object readFrom;

    private RadiantBeamRenderer() {}

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        long now = net.minecraft.util.Util.getMillis();
        Minecraft mc = Minecraft.getInstance();
        List<RadiantBeamClient.Leg> legs = RadiantBeamClient.legs(mc.level, now);
        if (legs.isEmpty()) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        boolean inSteps = !mc.gameRenderer.useImprovedTransparency() && event.getSubmitNodeCollector() instanceof SubmitNodeStorage;
        for (var leg : legs) look(inSteps ? mc.level : null, leg, cam, now);
        submit(event.getSubmitNodeCollector(), event.getPoseStack(), legs, cam, now, inSteps);
    }

    static void submit(SubmitNodeCollector collector, PoseStack poseStack, List<RadiantBeamClient.Leg> legs, Vec3 cam, long now, boolean inSteps) {
        float flow = (now % 80000L) / 1000.0F * FLOW % TILE;
        RenderType band = RenderTypes.beaconBeam(TEX_BEAM, true), spots = RenderTypes.beaconBeam(TEX_SPOTS, true);
        IntFunction<SubmitNodeCollector.CustomGeometryRenderer> bands = behind -> (pose, vc) -> bands(vc, pose, legs, cam, now, flow, behind),
                glows = behind -> (pose, vc) -> spots(vc, pose, legs, cam, now, behind);
        if (!inSteps) {
            collector.submitCustomGeometry(poseStack, band, bands.apply(NOTHING));
            collector.submitCustomGeometry(poseStack, spots, glows.apply(NOTHING));
            return;
        }
        SubmitNodeStorage storage = (SubmitNodeStorage) collector;
        if (legs.stream().anyMatch(leg -> !leg.devices.isEmpty())) {
            // devices share one order without an order among them, so these go with the names and texts right before: after shadows, players and names
            storage.order(0).nameTags.submit(new CustomFeatureRenderer.Submit(poseStack.last().copy(), band, bands.apply(DEVICES)));
            storage.order(0).texts.submit(new CustomFeatureRenderer.Submit(poseStack.last().copy(), spots, glows.apply(DEVICES)));
        }
        if (legs.stream().anyMatch(leg -> !leg.blocks.isEmpty())) {
            storage.order(LAST).submitCustomGeometry(poseStack, band, bands.apply(BLOCKS));
            storage.order(LAST + 1).submitCustomGeometry(poseStack, spots, glows.apply(BLOCKS));
        }
        LabyrinthSkyAndFogRenderer.submitAfterTerrain(collector, LabyrinthSkyAndFogRenderer.BEAMS, poseStack, band, bands.apply(NOTHING));
        LabyrinthSkyAndFogRenderer.submitAfterTerrain(collector, LabyrinthSkyAndFogRenderer.BEAM_SPOTS, poseStack, spots, glows.apply(NOTHING));
    }

    /** The bands of all beams, the parts that stand behind the one or the other. */
    private static void bands(VertexConsumer vc, PoseStack.Pose pose, List<RadiantBeamClient.Leg> legs, Vec3 cam, long now, float flow, int behind) {
        for (var leg : legs) band(vc, pose, leg.seg, cam, leg.shown(now), flow, leg.parts[behind]);
    }

    private static void spots(VertexConsumer vc, PoseStack.Pose pose, List<RadiantBeamClient.Leg> legs, Vec3 cam, long now, int behind) {
        for (var leg : legs) {
            Spots to = new Spots(vc, pose, cam, leg, behind);
            fromInside(to, leg.seg, cam, leg.shown(now));
            if (leg.seg.end().isWall()) glow(to, leg.seg, cam, leg.shown(now));
            else if (leg.seg.end() == End.LINK && leg.ring && now - leg.born < RadiantBeamClient.RING_MS)
                ring(to, leg.seg.tip().subtract(cam), (now - leg.born) / (float) RadiantBeamClient.RING_MS);
        }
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

    /** Draws these parts of a beam: from, to, from, to. A cut between two of them does not change its shape. */
    static void band(VertexConsumer vc, PoseStack.Pose pose, BeamSegment seg, Vec3 cam, float shown, float flow, double[] parts) {
        Vec3 from = seg.start().subtract(cam), way = seg.tip().subtract(seg.start());
        double length = way.length();
        if (length < 0.05D || shown <= 0.0F) return;
        Vec3 along = way.scale(1.0D / length);
        if (isFar(from, along, length)) return;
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
            double half0 = narrow * width(seg.end(), t0) * open(t0, length) / 2.0D, half1 = narrow * width(seg.end(), t1) * open(t1, length) / 2.0D;
            for (int j = 0; j < parts.length; j += 2) {
                double s0 = Math.max(t0, parts[j]), s1 = Math.min(t1, parts[j + 1]);
                if (s0 >= s1) continue;
                float v0 = (float) ((s0 * length - flow) / TILE), v1 = (float) ((s1 * length - flow) / TILE);
                float a0 = shown * (s0 <= fade ? 1.0F : (float) ((1.0D - s0) / (1.0D - fade))), a1 = shown * (s1 <= fade ? 1.0F : (float) ((1.0D - s1) / (1.0D - fade)));
                Vec3 p = from.add(along.scale(s0 * length)), q = from.add(along.scale(s1 * length));
                Vec3 w0 = side.scale(s0 == t0 ? half0 : Mth.map(s0, t0, t1, half0, half1)), w1 = side.scale(s1 == t1 ? half1 : Mth.map(s1, t0, t1, half0, half1));
                // counter-clockwise as the camera sees it; the beam's other side can never be seen
                vertex(vc, pose, p.subtract(w0), u0, v0, a0);
                vertex(vc, pose, p.add(w0), u1, v0, a0);
                vertex(vc, pose, q.add(w1), u1, v1, a1);
                vertex(vc, pose, q.subtract(w1), u0, v1, a1);
            }
        }
    }

    /** Whether a beam is too far from an eye at the origin to be drawn. */
    private static boolean isFar(Vec3 from, Vec3 along, double length) {
        return from.add(along.scale(Mth.clamp(-from.dot(along), 0.0D, length))).lengthSqr() > FAR * FAR;
    }

    /** An eye in the beam, or on the line it runs along: a soft glow a few blocks up and down the beam, where its light comes from. */
    private static void fromInside(Spots to, BeamSegment seg, Vec3 cam, float shown) {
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
            facing(to, from.add(along.scale(at)), along.scale(-Math.signum(far)), width(seg.end(), at / length), shown * (seg.end() == End.AIR && at / length > fadeFrom(seg.end(), length)
                    ? (float) ((1.0D - at / length) / (1.0D - fadeFrom(seg.end(), length))) : 1.0F));
        }
    }

    /** The glow on the wall a beam ends on, flat against it. */
    private static void glow(Spots to, BeamSegment seg, Vec3 cam, float shown) {
        Vec3 way = seg.tip().subtract(seg.start());
        if (way.lengthSqr() < 0.0025D) return;
        Vec3 out = switch (seg.end()) {
            case WALL_X -> new Vec3(-Math.signum(way.x), 0, 0);
            case WALL_Z -> new Vec3(0, 0, -Math.signum(way.z));
            default -> way.normalize().scale(-1.0D);
        };
        Vec3 mid = seg.tip().subtract(cam).add(out.scale(0.03D));
        if (mid.dot(out) >= 0.0D || mid.lengthSqr() > FAR * FAR) return;   // behind the wall
        facing(to, mid, out, GLOW_RADIUS, shown);
    }

    /** A round glow at {@code mid} that faces the way of {@code out}. */
    private static void facing(Spots to, Vec3 mid, Vec3 out, double radius, float alpha) {
        Vec3 right = (Math.abs(out.y) > 0.9D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(out).normalize().scale(radius);
        to.spot(mid, right, out.cross(right).normalize().scale(radius), 0.5F, alpha);
    }

    /** The ring that opens where a beam takes hold of a device, facing the player. */
    private static void ring(Spots to, Vec3 at, float t) {
        double far = at.length();
        if (far < 0.7D || far > FAR) return;
        Vec3 out = at.scale(-1.0D / far);
        Vec3 right = (Math.abs(out.y) > 0.99D ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(out).normalize();
        double r = 0.5D + 1.3D * t;
        to.spot(at.add(out.scale(0.6D)), right.scale(r), out.cross(right).scale(r), 0.0F, (1.0F - t) * 0.9F);
    }

    /** Takes the spots of one beam, those that stand behind the one or the other. */
    private record Spots(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, RadiantBeamClient.Leg leg, int part) {
        void spot(Vec3 mid, Vec3 right, Vec3 up, float u, float alpha) {
            Vec3 from = cam.add(mid).subtract(right);
            Predicate<AABB> stands = box -> behind(cam, BOBS, from, right.scale(2.0D), up, box) != null;
            if ((leg.devices.stream().anyMatch(stands) ? DEVICES : leg.blocks.stream().anyMatch(stands) ? BLOCKS : NOTHING) != part) return;
            vertex(vc, pose, mid.subtract(right).add(up), u, 0.0F, alpha);
            vertex(vc, pose, mid.subtract(right).subtract(up), u, 1.0F, alpha);
            vertex(vc, pose, mid.add(right).subtract(up), u + 0.5F, 1.0F, alpha);
            vertex(vc, pose, mid.add(right).add(up), u + 0.5F, 0.0F, alpha);
        }
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, float alpha) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(1.0F, 1.0F, 1.0F, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    /** Finds the parts of a beam that stand behind something see-through; none without a level. The blocks are only gone through now and then. */
    private static void look(@Nullable ClientLevel level, RadiantBeamClient.Leg leg, Vec3 eye, long now) {
        Vec3 start = leg.seg.start(), way = leg.seg.tip().subtract(start), from = start.subtract(eye);
        double length = way.length();
        if (level == null || length < 0.05D || isFar(from, way.scale(1.0D / length), length)) {
            leg.still = leg.blocks = List.of();
            leg.shadows = List.of();
            leg.lookedFrom = null;
        } else if (leg.lookedFrom == null || leg.lookedFrom.distanceToSqr(eye) > LOOKS_FROM * LOOKS_FROM || now - leg.lookedAt > LOOKS_AFTER) {
            leg.still = devices(level, eye, start, way);
            leg.blocks = blocks(level, eye, start, way);
            leg.shadows = level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(eye, start).minmax(new AABB(start, start.add(way))).inflate(SLIMES_GET),
                    slime -> slime.hasSpecies(SlimeSpecies.SHADOW));
            leg.lookedFrom = eye;
            leg.lookedAt = now;
        }
        leg.devices = leg.shadows.isEmpty() ? leg.still : Stream.concat(leg.still.stream(),
                leg.shadows.stream().map(slime -> mist(slime.getBoundingBox(), slime.oldPosition().subtract(slime.position())))).toList();
        Vec3 half = way.cross(from).normalize().scale(WIDEST / 2.0D);
        leg.parts = parts(veiled(eye, start, way, half, leg.devices), veiled(eye, start, way, half, leg.blocks));
    }

    /** The parts of a beam by what they stand behind, from those behind devices and those behind see-through blocks: one behind both goes with the devices. */
    static double[][] parts(double[] devices, double[] blocks) {
        double[] open = rest(devices);
        return new double[][]{devices, both(open, blocks), both(open, rest(blocks))};
    }

    /** What is drawn with the devices and may stand before a beam, as long as the eye stays within {@link #LOOKS_FROM} of this one. */
    private static List<AABB> devices(ClientLevel level, Vec3 eye, Vec3 start, Vec3 way) {
        List<AABB> veils = new ArrayList<>();
        long tick = level.getGameTime();
        for (FlameWall wall : RainbowFlames.burning()) FLAMES.put(wall, tick);
        FLAMES.values().removeIf(seen -> Math.abs(tick - seen) > FLAMES_DIE);
        for (FlameWall wall : FLAMES.keySet()) {
            add(veils, eye, start, way, IntStream.rangeClosed(-4, 4).mapToObj(i -> new AABB(wall.at(wall.width() * i / 8, 0, 0), wall.at(wall.width() * i / 8, 0, wall.height())))
                    .reduce(AABB::minmax).orElseThrow().inflate(0.5D));
        }
        for (var zone : CorralZoneClientCache.getZones()) addCorral(veils, eye, start, way, zone, CorralZoneSavedData.postBaseYs(level, zone));
        addDevices(veils, eye, start, way, (x, z) -> {
            LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
            return chunk == null ? List.of() : chunk.getBlockEntities().values();
        }, Minecraft.getInstance().getBlockEntityRenderDispatcher()::getRenderer);
        return veils;
    }

    /**
     * The mist about a Shadow slime and the smoke over it, by the box of its body. The slime is drawn somewhere between where it is and where it was a
     * tick ago, {@code back} from here.
     */
    static AABB mist(AABB body, Vec3 back) {
        return body.minmax(body.move(back)).inflate(body.getXsize() * 0.12D).expandTowards(0.0D, body.getYsize() * 0.25D, 0.0D);
    }

    /** The see-through blocks and the cloud sea, as {@link #devices}. */
    private static List<AABB> blocks(ClientLevel level, Vec3 eye, Vec3 start, Vec3 way) {
        ModelManager models = Minecraft.getInstance().getModelManager();
        if (readFrom != models.getBlockStateModelSet()) {   // new ones since the resources were loaded again
            SEE_THROUGH.clear();
            readFrom = models.getBlockStateModelSet();
        }
        List<AABB> veils = new ArrayList<>();
        if (LabyrinthDimension.isLabyrinth(level)) add(veils, eye, start, way, CLOUDS);
        addBlocks(veils, eye, start, way, (x, y, z) -> {
            LevelChunk chunk = y < level.getMinSectionY() || y > level.getMaxSectionY() ? null : level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
            LevelChunkSection section = chunk == null ? null : chunk.getSection(level.getSectionIndexFromSectionY(y));
            if (section == null || section.hasOnlyAir() || !section.maybeHas(state -> seeThrough(state) != NONE)) return null;
            return (i, j, k) -> seeThrough(section.getBlockState(i, j, k));
        });
        return veils;
    }

    /** Adds the walls and the roof of a corral, which are no block entities; {@code ground} is the height each of its posts stands at. */
    static void addCorral(List<AABB> veils, Vec3 eye, Vec3 start, Vec3 way, CorralZoneSavedData.CorralZone zone, double[] ground) {
        if (zone.decorMode()) return;   // has neither
        var posts = CorralZoneSavedData.postPoints(zone);
        AABB all = null;
        for (int i = 0; i < ground.length; i++) {
            int next = (i + 1) % ground.length;
            // a wall follows the ground between its posts, and a post may stand up to half a block off, in the middle of a device
            AABB wall = new AABB(posts.get(i).x(), Math.min(ground[i], ground[next]) - GROUND, posts.get(i).z(),
                    posts.get(next).x(), Math.max(ground[i], ground[next]) + zone.wallHeight(), posts.get(next).z()).inflate(0.5D);
            add(veils, eye, start, way, wall);
            all = all == null ? wall : all.minmax(wall);
        }
        if (all != null && (zone.airNet() || zone.solarShield())) add(veils, eye, start, way, all.setMinY(CorralZoneSavedData.minOf(ground) + zone.wallHeight() - 0.5D));
    }

    /** The block entities of a level by their chunk. */
    interface Devices { Collection<BlockEntity> in(int x, int z); }

    /**
     * Adds what block entities draw themselves, like a gate's glass or a geyser's water. Which of it is see-through cannot be asked, so all of it
     * counts; behind something solid the beam does not show either way.
     */
    static void addDevices(List<AABB> veils, Vec3 eye, Vec3 start, Vec3 way, Devices devices,
                           Function<BlockEntity, @Nullable BlockEntityRenderer<BlockEntity, ?>> renderers) {
        AABB all = new AABB(eye, start).minmax(new AABB(start, start.add(way))).inflate(DEVICE_REACH);
        for (int x = Mth.floor(all.minX) >> 4; x <= Mth.floor(all.maxX) >> 4; x++) for (int z = Mth.floor(all.minZ) >> 4; z <= Mth.floor(all.maxZ) >> 4; z++) {
            AABB column = new AABB(x << 4, -OUTSIDE, z << 4, x + 1 << 4, OUTSIDE, z + 1 << 4).inflate(DEVICE_REACH);
            if (behind(eye, LOOKS_FROM + BOBS, start, way, ABOUT, column) == null) continue;
            for (BlockEntity device : devices.in(x, z)) {
                BlockEntityRenderer<BlockEntity, ?> renderer = renderers.apply(device);
                if (renderer == null || !renderer.shouldRender(device, eye)) continue;   // too far away to be drawn
                AABB box = renderer.getRenderBoundingBox(device);
                if (device instanceof LabyrinthWaterGateBlockEntity) {   // 19 blocks wide and deep, but its glass is no thicker than its block
                    BlockState gate = device.getBlockState();
                    boolean sideways = gate.getValueOrElse(LabyrinthWaterGateBlock.FACING, Direction.NORTH).getAxis() == Direction.Axis.X;
                    double wide = (gate.getBlock() instanceof LabyrinthWaterGateBlock block && block.isDisc() ? DISC_GLASS : GATE_GLASS) - 0.5D;
                    box = box.intersect(new AABB(device.getBlockPos()).inflate(sideways ? 0 : wide, OUTSIDE, sideways ? wide : 0));
                }
                if (device instanceof LabyrinthGeyserBlockEntity) box = box.intersect(new AABB(device.getBlockPos()).inflate(0, OUTSIDE, 0));   // 3 blocks wide, but its water is no wider than its block
                if (!box.isInfinite()) add(veils, eye, start, way, box);
            }
        }
    }

    private static void add(List<AABB> veils, Vec3 eye, Vec3 start, Vec3 way, AABB box) {
        if (behind(eye, LOOKS_FROM + BOBS, start, way, ABOUT, box) != null) veils.add(box);
    }

    /** The see-through parts of the cells in a section of 16 x 16 x 16. */
    interface Section { AABB part(int x, int y, int z); }

    /** The sections of a level by their place; null where nothing is see-through. */
    interface Sections { @Nullable Section at(int x, int y, int z); }

    /** Adds the blocks. They are gone through in rows along the beam, and whole ones in a row are one box. */
    static void addBlocks(List<AABB> veils, Vec3 eye, Vec3 start, Vec3 way, Sections sections) {
        double reach = 1.0D + Math.max(LOOKS_FROM + BOBS, WIDEST);   // a see-through part may reach a block out of its cell
        AABB all = new AABB(eye, start).minmax(new AABB(start, start.add(way))).inflate(reach);
        int[] low = {Mth.floor(all.minX), Mth.floor(all.minY), Mth.floor(all.minZ)}, high = {Mth.floor(all.maxX), Mth.floor(all.maxY), Mth.floor(all.maxZ)};
        int row = Math.abs(way.y) > Math.max(Math.abs(way.x), Math.abs(way.z)) ? 1 : Math.abs(way.x) >= Math.abs(way.z) ? 0 : 2, a = (row + 1) % 3, b = (row + 2) % 3;
        Vec3 step = new Vec3(row == 0 ? 1 : 0, row == 1 ? 1 : 0, row == 2 ? 1 : 0);
        // only cells near the plane of the eye and the beam count
        Vec3 plane = way.cross(start.subtract(eye)).normalize();
        double near = (Math.abs(plane.x) + Math.abs(plane.y) + Math.abs(plane.z)) * (0.5D + reach);
        int[] from = new int[3], to = new int[3], at = new int[3];
        for (int cx = low[0] >> 4; cx <= high[0] >> 4; cx++) for (int cy = low[1] >> 4; cy <= high[1] >> 4; cy++) for (int cz = low[2] >> 4; cz <= high[2] >> 4; cz++) {
            AABB cube = new AABB(cx << 4, cy << 4, cz << 4, cx + 1 << 4, cy + 1 << 4, cz + 1 << 4).inflate(1.0D);
            Section section = behind(eye, LOOKS_FROM + BOBS, start, way, ABOUT, cube) == null ? null : sections.at(cx, cy, cz);
            if (section == null) continue;
            for (int i = 0; i < 3; i++) {
                int corner = (i == 0 ? cx : i == 1 ? cy : cz) << 4;
                from[i] = Math.max(low[i], corner);
                to[i] = Math.min(high[i], corner + 15);
            }
            for (at[a] = from[a]; at[a] <= to[a]; at[a]++) for (at[b] = from[b]; at[b] <= to[b]; at[b]++) {
                at[row] = from[row];
                double first = off(plane, eye, at);
                at[row] = to[row];
                double last = off(plane, eye, at);
                if (Math.min(first, last) > near || Math.max(first, last) < -near) continue;
                int whole = 0;   // so many whole ones lie right before this cell
                for (at[row] = from[row]; at[row] <= to[row] + 1; at[row]++) {
                    AABB part = at[row] > to[row] ? NONE : section.part(at[0] & 15, at[1] & 15, at[2] & 15);
                    if (part == WHOLE) {
                        whole++;
                        continue;
                    }
                    if (whole > 0) add(veils, eye, start, way, WHOLE.move(at[0], at[1], at[2]).move(step.scale(-1)).expandTowards(step.scale(1 - whole)));
                    whole = 0;
                    if (part != NONE) add(veils, eye, start, way, part.move(at[0], at[1], at[2]));
                }
            }
        }
    }

    /** How far the middle of a cell lies from a plane through the eye. */
    private static double off(Vec3 plane, Vec3 eye, int[] cell) {
        return plane.x * (cell[0] + 0.5D - eye.x) + plane.y * (cell[1] + 0.5D - eye.y) + plane.z * (cell[2] + 0.5D - eye.z);
    }

    private static AABB seeThrough(BlockState state) {
        AABB part = SEE_THROUGH.get(state);
        if (part == null) SEE_THROUGH.put(state, part = readModel(state));
        return part;
    }

    /** The part of a cell that the see-through faces of its block or fluid take up. */
    private static AABB readModel(BlockState state) {
        ModelManager models = Minecraft.getInstance().getModelManager();
        if (!state.getFluidState().isEmpty() && models.getFluidStateModelSet().get(state.getFluidState()).layer().translucent()) return WHOLE;
        BlockStateModel model = models.getBlockStateModelSet().get(state);
        if (state.getRenderShape() != RenderShape.MODEL || !model.hasMaterialFlag(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, BakedQuad.FLAG_TRANSLUCENT)) return NONE;
        List<BlockStateModelPart> parts = new ArrayList<>();
        RandomSource random = RandomSource.create(0L);
        for (int i = 0; i < 8; i++) model.collectParts(BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, random, parts);   // some blocks have several models to pick from
        AABB all = null;
        for (BlockStateModelPart part : parts) for (int side = -1; side < 6; side++) for (BakedQuad quad : part.getQuads(side < 0 ? null : Direction.from3DDataValue(side))) {
            if (quad.materialInfo().layer().translucent()) for (int i = 0; i < BakedQuad.VERTEX_COUNT; i++) {
                Vec3 corner = new Vec3(quad.position(i).x(), quad.position(i).y(), quad.position(i).z());
                all = all == null ? new AABB(corner, corner) : all.minmax(new AABB(corner, corner));
            }
        }
        return all == null ? NONE : all.equals(WHOLE) ? WHOLE : all;
    }

    /** The parts of a strip that stand behind any of these boxes, in order and apart from each other: from, to, from, to. */
    static double[] veiled(Vec3 eye, Vec3 start, Vec3 way, Vec3 half, List<AABB> veils) {
        List<double[]> found = new ArrayList<>();
        for (AABB veil : veils) {
            double[] part = behind(eye, BOBS, start, way, half, veil);
            if (part != null) found.add(part);
        }
        found.sort(Comparator.comparingDouble(part -> part[0]));
        double[] parts = new double[found.size() * 2];
        int n = 0;
        for (double[] part : found) {
            if (n == 0 || part[0] > parts[n - 1] + 1.0E-4D) {
                parts[n++] = part[0];
                parts[n++] = part[1];
            } else parts[n - 1] = Math.max(parts[n - 1], part[1]);
        }
        return Arrays.copyOf(parts, n);
    }

    /** What two lists of parts have in common. */
    static double[] both(double[] a, double[] b) {
        double[] both = new double[a.length + b.length];
        int n = 0;
        for (int i = 0, j = 0; i < a.length && j < b.length; ) {
            double from = Math.max(a[i], b[j]), to = Math.min(a[i + 1], b[j + 1]);
            if (from < to) {
                both[n++] = from;
                both[n++] = to;
            }
            if (a[i + 1] < b[j + 1]) i += 2;
            else j += 2;
        }
        return Arrays.copyOf(both, n);
    }

    /** What these parts leave of the whole; a part without length, where one reaches an end, draws nothing. */
    static double[] rest(double[] parts) {
        double[] rest = new double[parts.length + 2];
        System.arraycopy(parts, 0, rest, 1, parts.length);
        rest[rest.length - 1] = 1.0D;
        return rest;
    }

    /**
     * The part of a strip that stands behind a box, or in it, as an eye sees it: {from, to}, or null. The strip runs from {@code start} along
     * {@code way} and reaches {@code half} to both sides; the eye may be up to {@code moves} off along each axis.
     * <p>
     * A place between the eye and the strip is eye + p (start - eye) + q way, with q between 0 and p, give or take p half and (1 - p) moves. All
     * places in the box make a polygon in p and q, and q / p is how far along the strip one looks through them.
     */
    static double @Nullable [] behind(Vec3 eye, double moves, Vec3 start, Vec3 way, Vec3 half, AABB box) {
        Vec3 plane = way.cross(start.subtract(eye));   // of the eye and the strip: most boxes are off it
        double off = 0.0D, near = 0.0D;
        for (Direction.Axis axis : Direction.Axis.VALUES) {
            off += plane.get(axis) * ((box.min(axis) + box.max(axis)) / 2.0D - eye.get(axis));
            near += Math.abs(plane.get(axis)) * ((box.max(axis) - box.min(axis)) / 2.0D + Math.max(Math.abs(half.get(axis)), moves));
        }
        if (Math.abs(off) > near) return null;
        double[] p = new double[9], q = new double[9], pp = new double[9], qq = new double[9];
        p[1] = p[2] = q[2] = 1.0D;
        int n = 3;
        for (Direction.Axis axis : Direction.Axis.VALUES) for (int face = -1; face <= 1; face += 2) {
            // inside of this face is where c + a p + b q is not negative
            double c = face * ((face < 0 ? box.min(axis) : box.max(axis)) - eye.get(axis)) + moves;
            double a = Math.abs(half.get(axis)) - moves - face * (start.get(axis) - eye.get(axis)), b = -face * way.get(axis);
            int m = 0;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                double here = c + a * p[i] + b * q[i], next = c + a * p[j] + b * q[j];
                if (here >= 0.0D) {
                    pp[m] = p[i];
                    qq[m++] = q[i];
                }
                if (here >= 0.0D != next >= 0.0D) {
                    pp[m] = Mth.lerp(here / (here - next), p[i], p[j]);
                    qq[m++] = Mth.lerp(here / (here - next), q[i], q[j]);
                }
            }
            if (m == 0) return null;
            double[] swap = p; p = pp; pp = swap;
            swap = q; q = qq; qq = swap;
            n = m;
        }
        double from = 1.0D, to = 0.0D;
        for (int i = 0; i < n; i++) {
            if (p[i] < 1.0E-6D) return new double[]{0.0D, 1.0D};   // the eye is in the box
            from = Math.min(from, q[i] / p[i]);
            to = Math.max(to, q[i] / p[i]);
        }
        return new double[]{from, to};
    }
}
