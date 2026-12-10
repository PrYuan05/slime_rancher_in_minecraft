package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders Partner's SR2 arbitrary-angle Corral Barriers (machines_plan.md §3.1):
 * - At every vertex (or every 30° around a circle): cream base + 16-sided blue/lime corral post + cream cap (height 2.6 blocks)
 * - Between consecutive posts: cream base curb + translucent barrier_glass wall (height 2.0 or 4.0 blocks, double-sided)
 */
public final class CorralZoneRenderer {
    private static final Identifier TEX_POST = McSlimeMod.id("textures/block/corral_post.png");
    private static final Identifier TEX_CREAM = McSlimeMod.id("textures/block/cream_panel.png");
    private static final Identifier TEX_ASH_SIDE = McSlimeMod.id("textures/block/ash_layer_side.png");
    private static final Identifier TEX_ASH_FRINGE = McSlimeMod.id("textures/block/ash_fringe.png");
    private static final Identifier TEX_GLASS = McSlimeMod.id("textures/block/barrier_glass.png");
    /** SR2 roof upgrades (GOAL G5): holographic honeycomb net / violet sun glass, 16x16, one tile per block, world aligned. */
    private static final Identifier TEX_AIR_NET = McSlimeMod.id("textures/block/air_net_hex.png");
    private static final Identifier TEX_SOLAR = McSlimeMod.id("textures/block/solar_shield.png");
    /** Ranch buildings atlas (4x2 like the incinerator atlas): WHITE, BLUE, LAMP, WOOD / STRAW, STONE, SCREEN, NAVY. */
    static final Identifier RANCH_ATLAS = McSlimeMod.id("textures/block/ranch_atlas.png");
    /** Elder Collector TV: 8 frames of 16x16 stacked vertically (hen pecks, lays an egg, ticker scrolls, scan band rolls). */
    static final Identifier RANCH_TV = McSlimeMod.id("textures/block/ranch_tv.png");
    static final int TV_FRAMES = 8;
    static final int R_WHITE = 0, R_BLUE = 1, R_LAMP = 2, R_WOOD = 3, R_STRAW = 4, R_STONE = 5, R_SCREEN = 6, R_NAVY = 7;
    static final int R_LILYPAD = 16, R_TURF_BED = 17, R_POND_SLIME_STONE = 18;
    /** Slate variants B / C (side = top, one region each) and the pond pump drum (wraps around its axis). */
    static final int R_STONE_B = 19, R_STONE_C = 20, R_PUMP_DRUM = 21, R_LEAF = 22;
    private static final int[] STONE_VARIANTS = {R_STONE, R_STONE_B, R_STONE_C};
    /** Per-stone tints (neutral / bluer / greyer) so neighbouring slabs read as separate stones. */
    private static final float[][] STONE_TINTS = {{1.0F, 1.0F, 1.0F}, {0.92F, 0.96F, 1.0F}, {0.98F, 0.97F, 0.95F}};

    private static final int FULL_BRIGHT = 0x00F000F0;
    /**
     * Light for the wall part being emitted: the real world light at that post, so walls show their true colours by day
     * and only darken at night (set inside the deferred emit loops, which run one after another on the render thread).
     */
    private static int wallLight = FULL_BRIGHT;
    private static final int CYL_SIDES = 16;

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        List<CorralZoneSavedData.CorralZone> zones = CorralZoneClientCache.getZones();
        if (zones.isEmpty()) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) { poseStack.popPose(); return; }
        // every post stands on the ground where it is; walls slope between neighbouring posts.
        // If a corral device tower (Auto-Feeder / Plort Collector / Music Box) is mounted on a post,
        // snap that post vertex to the tower's exact block center (bx + 0.5, bz + 0.5) so the post & glass align dead-center!
        java.util.Map<CorralZoneSavedData.CorralZone, double[]> heights = new java.util.HashMap<>();
        java.util.Map<CorralZoneSavedData.CorralZone, List<CorralZoneSavedData.Vertex2D>> snappedPts = new java.util.HashMap<>();
        java.util.Map<CorralZoneSavedData.CorralZone, int[]> lights = new java.util.HashMap<>();
        for (CorralZoneSavedData.CorralZone zone : zones) {
            double[] ys = CorralZoneSavedData.postBaseYs(level, zone);
            heights.put(zone, ys);
            List<CorralZoneSavedData.Vertex2D> sp = resolveSnappedPostPoints(level, zone, ys);
            snappedPts.put(zone, sp);
            int[] li = new int[sp.size()];
            for (int i = 0; i < li.length; i++) li[i] = lightAt(level, sp.get(i).x(), ys[i], sp.get(i).z());
            lights.put(zone, li);
        }

        // 1. Opaque 16-sided blue+lime posts
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX_POST), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                double[] ys = heights.get(zone);
                if (zone.incinerator() || zone.pond() || zone.decorMode()) continue;   // decorMode uses minimal corner markers
                for (int i = 0; i < pts.size(); i++) {
                    CorralZoneSavedData.Vertex2D p = pts.get(i);
                    wallLight = lights.get(zone)[i];
                    float y0 = (float) ys[i];
                    float postTop = y0 + (float) zone.wallHeight() + 0.35F;
                    emitCylinder(pose, vc, (float) p.x(), y0 - 1.0F, (float) p.z(), 0.145F, postTop - (y0 - 1.0F), wallLight);
                }
            }
        });

        // 2. Opaque cream post bases, caps, and wall bottom curbs
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX_CREAM), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                if (zone.incinerator() || zone.pond() || zone.decorMode()) continue;
                List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                double[] ys = heights.get(zone);
                int n = pts.size();
                for (int i = 0; i < n; i++) {
                    CorralZoneSavedData.Vertex2D a = pts.get(i);
                    CorralZoneSavedData.Vertex2D b = pts.get((i + 1) % n);
                    wallLight = lights.get(zone)[i];
                    float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
                    float postTop = ya + (float) zone.wallHeight() + 0.35F;
                    emitBox(pose, vc, (float) a.x() - 0.19F, ya, (float) a.z() - 0.19F,
                            (float) a.x() + 0.19F, ya + 0.25F, (float) a.z() + 0.19F, wallLight);
                    emitBox(pose, vc, (float) a.x() - 0.17F, postTop, (float) a.z() - 0.17F,
                            (float) a.x() + 0.17F, postTop + 0.22F, (float) a.z() + 0.17F, wallLight);
                    java.util.List<float[]> sgs = stepWall(level, a.x(), a.z(), b.x(), b.z(), ya, yb);
                    for (int q = 0; q < sgs.size(); q++) {
                        float[] sg = sgs.get(q);
                        emitWallStrip(pose, vc, sg[0], sg[1], sg[2], sg[3], sg[4], sg[4], 0.18F, 0.06F, 1.0F, 1.0F, 1.0F, 1.0F, wallLight);
                        if (q + 1 < sgs.size() && sgs.get(q + 1)[4] != sg[4]) {   // height change: vertical riser joining the two curbs
                            float lo = Math.min(sg[4], sgs.get(q + 1)[4]), hi = Math.max(sg[4], sgs.get(q + 1)[4]);
                            emitBox(pose, vc, sg[2] - 0.066F, lo - 0.01F, sg[3] - 0.066F, sg[2] + 0.066F, hi + 0.184F, sg[3] + 0.066F, wallLight);   // a hair bigger than the strips: no coplanar faces, no flicker
                        }
                    }
                }
            }
        });

        // 2b. Incinerator space (SR2 look): glowing ember floor + virtual ash always preserved;
        //     full mode draws tall posts + chunky white/blue curbs, minimal decor mode wraps the edge with a low-profile dark-slate curb.
        if (zones.stream().anyMatch(CorralZoneSavedData.CorralZone::incinerator)) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.incinerator()) continue;
                    List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                    double[] ys = heights.get(zone);
                    int n = pts.size();
                    if (!zone.decorMode()) {
                        for (int i = 0; i < n; i++) {
                            CorralZoneSavedData.Vertex2D a = pts.get(i);
                            CorralZoneSavedData.Vertex2D b = pts.get((i + 1) % n);
                            wallLight = lights.get(zone)[i];
                            float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
                            float postTop = ya + (float) zone.wallHeight() + 0.35F;
                            // SR2 incinerator post: square blue foot, blue lower capsule, white upper with a white dome
                            float ax = (float) a.x(), az = (float) a.z();
                            IncineratorRenderer.box(pose, vc, ax - 0.27F, ya, az - 0.27F, ax + 0.27F, ya + 0.22F, az + 0.27F, IncineratorRenderer.BLUE, 1.0F, wallLight);
                            float split = ya + 0.22F + (postTop - ya) * 0.42F;
                            IncineratorRenderer.cylinderAt(pose, vc, ax, az, ya - 0.3F, 0.21F, 0.21F, split - (ya - 0.3F), IncineratorRenderer.BLUE, 1, 1, 1, wallLight, false);
                            IncineratorRenderer.cylinderAt(pose, vc, ax, az, split, 0.21F, 0.21F, postTop - split, IncineratorRenderer.WHITE, 1, 1, 1, wallLight, false);
                            IncineratorRenderer.domeAt(pose, vc, ax, az, postTop, 0.21F, IncineratorRenderer.WHITE, wallLight);
                            java.util.List<float[]> sgs = stepWall(level, a.x(), a.z(), b.x(), b.z(), ya, yb);
                            for (int q = 0; q < sgs.size(); q++) {
                                float[] sg = sgs.get(q);
                                emitIncineratorCurb(pose, vc, sg[0], sg[1], sg[2], sg[3], sg[4], sg[4], i);
                                if (q + 1 < sgs.size() && sgs.get(q + 1)[4] != sg[4])   // height change: close it with a vertical riser
                                    emitCurbRiser(pose, vc, sg[2], sg[3], sg[2] - sg[0], sg[3] - sg[1], Math.min(sg[4], sgs.get(q + 1)[4]), Math.max(sg[4], sgs.get(q + 1)[4]));
                            }
                        }
                    } else {
                        for (int i = 0; i < n; i++) {
                            CorralZoneSavedData.Vertex2D a = pts.get(i);
                            CorralZoneSavedData.Vertex2D b = pts.get((i + 1) % n);
                            wallLight = lights.get(zone)[i];
                            float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
                            float ax = (float) a.x(), az = (float) a.z();
                            // Low-profile dark-slate corner cap joining the wrapped ash edge cleanly
                            if (!hasPlayerDecorBlock(level, ax, ya, az)) {
                                IncineratorRenderer.box(pose, vc, ax - 0.18F, ya - 0.10F, az - 0.18F, ax + 0.18F, ya + 0.32F, az + 0.18F,
                                        IncineratorRenderer.DOME, 1.0F, wallLight);
                            }
                            java.util.List<float[]> sgs = stepWall(level, a.x(), a.z(), b.x(), b.z(), ya, yb);
                            for (float[] sg : sgs) {
                                emitIncineratorMinimalCurb(pose, vc, level, sg[0], sg[1], sg[2], sg[3], sg[4], sg[4]);
                            }
                        }
                    }
                    net.minecraft.core.BlockPos ashAt = incineratorCenter(level, zone);
                    var ashBe = ashAt != null && level.getBlockEntity(ashAt) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ib ? ib : null;
                    emitEmberFloor(pose, vc, level, zone, pts, ashBe);
                }
            });
        }

        // 2b'. The central incinerator column of each incinerator space, drawn from the synced zone data every frame
        // (block-entity renderers only come from section rebuilds, which sometimes miss a block placed right next to the player)
        float animT = (float) ((level.getGameTime() % 24000L) + net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)) / 20.0F;
        for (CorralZoneSavedData.CorralZone zone : zones) {
            if (!zone.incinerator()) continue;
            net.minecraft.core.BlockPos c = incineratorCenter(level, zone);
            if (c == null) continue;
            int cl = lightAt(level, c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
            poseStack.pushPose();
            poseStack.translate(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
            IncineratorRenderer.submitColumn(poseStack, collector, cl);
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(IncineratorRenderer.ATLAS), (pose, vc) -> IncineratorRenderer.emitHalo(pose, vc, animT));
            poseStack.popPose();
        }

        // 2c. Plort Collector in an incinerator space: glowing lime light rods on every post (unlit, like SR2)
        if (zones.stream().anyMatch(z -> z.incinerator() && !z.decorMode() && hasCollector(level, z))) {
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.incinerator() || zone.decorMode() || !hasCollector(level, zone)) continue;
                    List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                    double[] ys = heights.get(zone);
                    double mx = zone.midX(), mz = zone.midZ();
                    for (int i = 0; i < pts.size(); i++) {
                        CorralZoneSavedData.Vertex2D a = pts.get(i);
                        float ya = (float) ys[i];
                        float postTop = ya + (float) zone.wallHeight() + 0.35F;
                        double dx = mx - a.x(), dz = mz - a.z(), len = Math.max(1e-4, Math.hypot(dx, dz));
                        float nx = (float) (dx / len), nz = (float) (dz / len);
                        float y0 = ya + 0.22F + (postTop - ya) * 0.42F + 0.08F, y1 = postTop - 0.12F;
                        for (int side = -1; side <= 1; side += 2) {   // inward and outward faces of the post
                            float fx = (float) a.x() + nx * 0.215F * side, fz = (float) a.z() + nz * 0.215F * side;
                            float tx = -nz * 0.045F, tz = nx * 0.045F;
                            for (int w = -1; w <= 1; w += 2) {          // double-sided strip
                                float sw = 0.09F, s0 = IncineratorRenderer.centred(sw);
                                IncineratorRenderer.dqRaw(pose, vc, new float[]{fx - tx, y0, fz - tz}, new float[]{fx + tx, y0, fz + tz},
                                        new float[]{fx + tx, y1, fz + tz}, new float[]{fx - tx, y1, fz - tz}, s0, s0 + sw, y0, y1,
                                        IncineratorRenderer.LIME, 1.0F, 1.0F, 1.0F, 1.0F, nx * side * w, 0, nz * side * w, FULL_BRIGHT);
                            }
                        }
                    }
                }
            });
        }

        // 2d. Coop / pond (SR2 look, ranch atlas): coop nest + spring grass, Vitamizer and Elder Collector standing
        //     on the fence line; pond stone rim with a pump on one side
        for (CorralZoneSavedData.CorralZone zone : zones) {
            if (!zone.coop() && !zone.pond()) continue;
            RanchCache c = ranchCache(level, zone);
            if (zone.coop()) {
                final int lm = c.light()[0];
                poseStack.pushPose();
                poseStack.translate(zone.midX(), c.ys()[0], zone.midZ());
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitNest(pose, vc, lm));
                poseStack.popPose();
                if (zone.has(CorralZoneSavedData.CorralZone.SPRING_GRASS) && !zone.decorMode()) {
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitSpringGrass(pose, vc, c, animT));
                }
                if (zone.has(CorralZoneSavedData.CorralZone.VITAMIZER)) {
                    final int lv = c.light()[1];
                    pushDevice(poseStack, c, 1);
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitVitamizer(pose, vc, lv, c.dev()[2]));
                    collector.submitCustomGeometry(poseStack, RenderTypes.eyes(RANCH_ATLAS), (pose, vc) -> emitVitamizerGlow(pose, vc, animT));
                    poseStack.popPose();
                }
                if (zone.has(CorralZoneSavedData.CorralZone.ELDER_COLLECTOR)) {
                    final int le = c.light()[2];
                    final int stored = zone.elderStored();
                    pushDevice(poseStack, c, 2);
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitElderCollector(pose, vc, le, c.dev()[5]));
                    collector.submitCustomGeometry(poseStack, RenderTypes.eyes(RANCH_ATLAS), (pose, vc) -> emitElderCollectorGlow(pose, vc, stored, animT));
                    final int frame = Math.floorMod((int) (animT * 4.0F), TV_FRAMES);
                    collector.submitCustomGeometry(poseStack, RenderTypes.eyes(RANCH_TV), (pose, vc) -> emitElderTv(pose, vc, frame));
                    poseStack.popPose();
                }
            } else {
                List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                double[] ys = heights.get(zone);
                int[] li = lights.get(zone);
                if (!zone.decorMode()) {
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> {
                        emitPondRim(pose, vc, level, zone, pts, ys, li, hasCollector(level, zone));
                        emitPondInterior(pose, vc, level, zone, c, animT);
                    });
                }
                final int lp = c.light()[1];
                pushDevice(poseStack, c, 1);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitPondPump(pose, vc, lp, c.dev()[2]));
                poseStack.popPose();
            }
        }

        // 2c. Ash fringe along the foot of every height change of the virtual ash (the same connected-edge texture the ash blocks use)
        if (zones.stream().anyMatch(CorralZoneSavedData.CorralZone::incinerator)) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX_ASH_FRINGE), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.incinerator()) continue;
                    net.minecraft.core.BlockPos at = incineratorCenter(level, zone);
                    if (at != null && level.getBlockEntity(at) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ib && ib.getAshLayers() > 0)
                        emitAshEdges(pose, vc, level, zone, ib, 0);
                }
            });
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX_ASH_SIDE), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.incinerator()) continue;
                    net.minecraft.core.BlockPos at = incineratorCenter(level, zone);
                    if (at != null && level.getBlockEntity(at) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ib && ib.getAshLayers() > 0)
                        emitAshEdges(pose, vc, level, zone, ib, 1);
                }
            });
        }

        // 2e. Minimal Decor Mode: subtle low-profile corner pins + ground-hugging border strip for corral/pond/coop
        //     (incinerator minimal mode renders its own low-profile dark-slate ash-wrapping curb in 2b)
        if (zones.stream().anyMatch(z -> z.decorMode() && !z.incinerator())) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.decorMode() || zone.incinerator()) continue;
                    emitMinimalBoundaryMarkers(pose, vc, snappedPts.get(zone), heights.get(zone), lights.get(zone));
                }
            });
        }

        // 2e. Pond with a Plort Collector: the corner pillars' lime light strips (unlit)
        if (zones.stream().anyMatch(z -> z.pond() && !z.decorMode() && hasCollector(level, z))) {
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.pond() || zone.decorMode() || !hasCollector(level, zone)) continue;
                    emitPondPillarGlow(pose, vc, zone, snappedPts.get(zone), heights.get(zone));
                }
            });
        }

        // 3. Translucent barrier_glass walls (arbitrary angle, sloped with the terrain)
        // entityTranslucentEmissive = translucent WITHOUT depth write: the glass must not hide the slimes'
        // translucent jelly shell and faces behind it (with depth write they vanished seen from outside)
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX_GLASS), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                if (zone.pond() || zone.decorMode()) continue;   // pond uses aqua shimmer; decorMode hides tall glass walls
                List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                double[] ys = heights.get(zone);
                float h = (float) zone.wallHeight();
                int n = pts.size();
                for (int i = 0; i < n; i++) {
                    CorralZoneSavedData.Vertex2D a = pts.get(i);
                    CorralZoneSavedData.Vertex2D b = pts.get((i + 1) % n);
                    wallLight = lights.get(zone)[i];
                    float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
                    // glass runs 1 block into the ground (visible where the ground is dug away); flat right-angle steps, no slopes
                    boolean laser = zone.incinerator() && hasCollector(level, zone);
                    for (float[] sg : stepWall(level, a.x(), a.z(), b.x(), b.z(), ya, yb)) {
                        float y = sg[4];
                        // the bottom follows the ground in right-angle steps, the top edge keeps the slope between the two posts
                        double elen = Math.hypot(b.x() - a.x(), b.z() - a.z());
                        float t0 = elen < 1e-4 ? 0 : (float) (Math.hypot(sg[0] - a.x(), sg[1] - a.z()) / elen);
                        float t1 = elen < 1e-4 ? 1 : (float) (Math.hypot(sg[2] - a.x(), sg[3] - a.z()) / elen);
                        float top0 = Math.max(ya + (yb - ya) * t0 + h, y + 1.0F), top1 = Math.max(ya + (yb - ya) * t1 + h, y + 1.0F);
                        if (laser) {   // SR2 green laser walls with the Plort Collector
                            emitGlassQuadTinted(pose, vc, sg[0], sg[1], sg[2], sg[3], y - 1.0F, y - 1.0F, top0, top1, 0.55F, wallLight, 0.70F, 1.0F, 0.55F);
                        } else {
                            emitGlassQuad(pose, vc, sg[0], sg[1], sg[2], sg[3], y - 1.0F, y - 1.0F, top0, top1, 0.5F, wallLight);
                        }
                    }
                }
            }
        });
        // 3a. SR2 roof upgrades, each on its own 16x16 tile: honeycomb air net, violet solar roof. The air net wraps only a
        // short skirt (ROOF_SKIRT) down over the top of the walls (user 2026-12-10); the solar shield covers the whole wall
        // with a darker shade of its tile (user 2026-12-10: "let solar shield cover the wall with darker texture").
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX_AIR_NET), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                if (zone.pond() || zone.decorMode() || !zone.airNet()) continue;
                List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                double[] ys = heights.get(zone);
                float h = (float) zone.wallHeight();
                wallLight = lights.get(zone)[0];
                emitRoofTiles(pose, vc, zone, pts, ys, h + 0.05F, 1.0F, 1.0F, 1.0F, 1.0F);
                int n = pts.size();
                for (int i = 0; i < n; i++) {
                    wallLight = lights.get(zone)[i];
                    emitWallTiles(pose, vc, pts, ys, i, h, ROOF_SKIRT, 1.0F, 0.55F);
                }
            }
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX_SOLAR), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                if (zone.pond() || zone.decorMode() || !zone.solarShield()) continue;
                double[] ys = heights.get(zone);
                wallLight = lights.get(zone)[0];
                float h = (float) zone.wallHeight();
                emitRoofTiles(pose, vc, zone, snappedPts.get(zone), ys, h + 0.12F, 1.0F, 1.0F, 1.0F, 1.0F);
                int n = snappedPts.get(zone).size();
                for (int i = 0; i < n; i++) {
                    wallLight = lights.get(zone)[i];
                    emitWallTiles(pose, vc, snappedPts.get(zone), ys, i, h + 0.12F, h + 0.12F, SOLAR_WALL_SHADE, 0.85F);
                }
            }
        });
        // 3b. Soft coastal aqua water-barrier shimmer for ponds (no lime stripe)
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(RANCH_ATLAS), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                if (!zone.pond() || zone.decorMode()) continue;
                List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                double[] ys = heights.get(zone);
                float h = (float) zone.wallHeight();
                int n = pts.size();
                for (int i = 0; i < n; i++) {
                    var a = pts.get(i);
                    var b = pts.get((i + 1) % n);
                    float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
                    emitPondShimmerWall(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                            ya + 0.34F, yb + 0.34F, ya + h, yb + h, lights.get(zone)[i], hasCollector(level, zone));
                }
            }
        });

        poseStack.popPose();
    }

    /**
     * Splits one wall edge into flat, right-angle steps: one piece per block the edge crosses, each standing on that
     * block's own ground (the highest of the block and its two sides, so a raised neighbour never pokes through).
     * Replaces the old slope between posts, which left air gaps and let blocks cut through the wall at height changes.
     * Each piece is {x0, z0, x1, z1, baseY}; neighbours at the same height are merged.
     */
    static java.util.List<float[]> stepWall(net.minecraft.world.level.BlockGetter level, double ax, double az, double bx, double bz,
                                            float ya, float yb) {
        double dx = bx - ax, dz = bz - az, len = Math.hypot(dx, dz);
        java.util.List<float[]> out = new java.util.ArrayList<>();
        if (len < 1e-4) return out;
        java.util.TreeSet<Double> ts = new java.util.TreeSet<>();
        ts.add(0.0D); ts.add(1.0D);
        if (Math.abs(dx) > 1e-6) for (int k = (int) Math.floor(Math.min(ax, bx)) + 1; k <= (int) Math.floor(Math.max(ax, bx)); k++) { double t = (k - ax) / dx; if (t > 1e-4 && t < 1 - 1e-4) ts.add(t); }
        if (Math.abs(dz) > 1e-6) for (int k = (int) Math.floor(Math.min(az, bz)) + 1; k <= (int) Math.floor(Math.max(az, bz)); k++) { double t = (k - az) / dz; if (t > 1e-4 && t < 1 - 1e-4) ts.add(t); }
        double nx = -dz / len * 0.05, nz = dx / len * 0.05;   // only blocks the wall line actually touches lift it
        Double prev = null;
        for (double t : ts) {
            if (prev != null) {
                double tm = (prev + t) * 0.5, mx = ax + dx * tm, mz = az + dz * tm;
                double ref = ya + (yb - ya) * tm;
                double g = Math.max(CorralZoneSavedData.groundY(level, mx, mz, ref),
                        Math.max(CorralZoneSavedData.groundY(level, mx + nx, mz + nz, ref), CorralZoneSavedData.groundY(level, mx - nx, mz - nz, ref)));
                float y = (float) g;
                float[] last = out.isEmpty() ? null : out.get(out.size() - 1);
                if (last != null && last[4] == y) { last[2] = (float) (ax + dx * t); last[3] = (float) (az + dz * t); }
                else out.add(new float[]{(float) (ax + dx * prev), (float) (az + dz * prev), (float) (ax + dx * t), (float) (az + dz * t), y});
            }
            prev = t;
        }
        return out;
    }

    /** World light (block + sky) just above the ground at a post. */
    private static int lightAt(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z) {
        net.minecraft.core.BlockPos p = net.minecraft.core.BlockPos.containing(x, y + 0.5, z);
        int block = 0, sky = 0;
        for (int dy = 0; dy <= 2; dy++) {
            net.minecraft.core.BlockPos q = p.above(dy);
            block = Math.max(block, level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, q));
            sky = Math.max(sky, level.getBrightness(net.minecraft.world.level.LightLayer.SKY, q));
        }
        return net.minecraft.util.LightCoordsUtil.pack(block, sky);
    }

    /** The incinerator block standing at this incinerator space's middle (client view), or null. */
    static net.minecraft.core.BlockPos incineratorCenter(net.minecraft.client.multiplayer.ClientLevel level, CorralZoneSavedData.CorralZone zone) {
        net.minecraft.core.BlockPos p = CorralZoneSavedData.incineratorPos(level, zone);
        for (int dy = 0; dy >= -1; dy--) {
            if (level.getBlockState(p.above(dy)).getBlock() instanceof com.pryuan.mcslime.block.IncineratorBlock) return p.above(dy);
        }
        return null;
    }

    private record CollectorCache(boolean has, long at) {}
    private static final java.util.Map<String, CollectorCache> COLLECTOR_CACHE = new java.util.HashMap<>();

    /** Whether a Plort Collector tower is mounted on this corral (cached 0.5 s). */
    private static boolean hasCollector(net.minecraft.client.multiplayer.ClientLevel level, CorralZoneSavedData.CorralZone zone) {
        long now = System.currentTimeMillis();
        CollectorCache c = COLLECTOR_CACHE.get(zone.id());
        if (c == null || now - c.at() > 500L) {
            boolean has = com.pryuan.mcslime.ranch.CorralDevices.find(level, zone,
                    com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR) != null;
            c = new CollectorCache(has, now);
            COLLECTOR_CACHE.put(zone.id(), c);
        }
        return c.has();
    }

    /** One ember patch: the part of a block cell that lies inside the corral, as a polygon (x, z pairs) at the cell's ground height. */
    private record EmberCell(float x, float y, float z, float[] pts) {}
    private record EmberCache(java.util.List<EmberCell> cells, int outlineHash, long at) {}
    private static final java.util.Map<String, EmberCache> EMBER_CACHE = new java.util.HashMap<>();

    /** The corral outline as a polygon matching the exact rendered (snapped) post vertices. */
    private static double[][] snappedOutline(List<CorralZoneSavedData.Vertex2D> snappedPts) {
        double[][] o = new double[snappedPts.size()][2];
        for (int i = 0; i < o.length; i++) {
            o[i][0] = snappedPts.get(i).x();
            o[i][1] = snappedPts.get(i).z();
        }
        return o;
    }

    private static int outlineHash(List<CorralZoneSavedData.Vertex2D> snappedPts) {
        int h = snappedPts.size();
        for (var p : snappedPts) {
            h = h * 31 + (int) Math.round(p.x() * 100.0);
            h = h * 31 + (int) Math.round(p.z() * 100.0);
        }
        return h;
    }

    /** Sutherland-Hodgman: the corral outline clipped to the cell square [x, x+1] x [z, z+1]. */
    private static java.util.List<double[]> clipToCell(double[][] poly, double x, double z) {
        java.util.List<double[]> cur = new ArrayList<>(java.util.Arrays.asList(poly));
        for (int edge = 0; edge < 4 && !cur.isEmpty(); edge++) {
            java.util.List<double[]> out = new ArrayList<>();
            for (int i = 0; i < cur.size(); i++) {
                double[] p = cur.get(i), q = cur.get((i + 1) % cur.size());
                double dp = edgeDist(edge, p, x, z), dq = edgeDist(edge, q, x, z);
                if (dp >= 0) out.add(p);
                if ((dp >= 0) != (dq >= 0)) {
                    double t = dp / (dp - dq);
                    out.add(new double[]{p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t});
                }
            }
            cur = out;
        }
        return cur;
    }

    private static double edgeDist(int edge, double[] p, double x, double z) {
        return switch (edge) { case 0 -> p[0] - x; case 1 -> x + 1 - p[0]; case 2 -> p[1] - z; default -> z + 1 - p[1]; };
    }

    /**
     * Ember floor: every part of the floor that lies inside the corral, cut exactly along the snapped corral outline
     * (so it stays aligned with posts snapped by Plort Collectors / Auto Feeders and never pokes past the curb).
     */
    private static void emitEmberFloor(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.world.level.BlockGetter level,
                                       CorralZoneSavedData.CorralZone zone, List<CorralZoneSavedData.Vertex2D> snappedPts,
                                       com.pryuan.mcslime.block.IncineratorBlockEntity ashBe) {
        long now = System.currentTimeMillis();
        int oHash = outlineHash(snappedPts);
        EmberCache c = EMBER_CACHE.get(zone.id());
        if (c == null || c.outlineHash() != oHash || now - c.at() > 2000L) {
            double[][] outline = snappedOutline(snappedPts);
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (double[] p : outline) {
                if (p[0] < minX) minX = p[0];
                if (p[0] > maxX) maxX = p[0];
                if (p[1] < minZ) minZ = p[1];
                if (p[1] > maxZ) maxZ = p[1];
            }
            java.util.List<EmberCell> cells = new ArrayList<>();
            for (int x = (int) Math.floor(minX); x <= (int) Math.floor(maxX); x++) {
                for (int z = (int) Math.floor(minZ); z <= (int) Math.floor(maxZ); z++) {
                    java.util.List<double[]> poly = clipToCell(outline, x, z);
                    if (poly.size() < 3) continue;
                    double area = 0;
                    for (int i = 0; i < poly.size(); i++) { double[] p = poly.get(i), q = poly.get((i + 1) % poly.size()); area += p[0] * q[1] - q[0] * p[1]; }
                    if (Math.abs(area) < 0.02) continue;
                    if (area > 0) java.util.Collections.reverse(poly);   // the quads below face up when the shoelace sum is negative
                    // If a snapped post created a reflex vertex inside this cell, rotate it to index 0 so the triangle fan stays strictly inside
                    int pn = poly.size();
                    if (pn >= 4) {
                        for (int i = 0; i < pn; i++) {
                            double[] prev = poly.get((i + pn - 1) % pn), cur = poly.get(i), next = poly.get((i + 1) % pn);
                            double cross = (cur[0] - prev[0]) * (next[1] - cur[1]) - (cur[1] - prev[1]) * (next[0] - cur[0]);
                            if (cross > 1e-6) { // reflex vertex in negative-shoelace winding
                                java.util.Collections.rotate(poly, -i);
                                break;
                            }
                        }
                    }
                    // a cell's centre may lie outside an L/slanted corral: take the ground at the centre of the clipped patch
                    double cx = 0, cz = 0;
                    for (double[] p : poly) { cx += p[0]; cz += p[1]; }
                    cx /= poly.size(); cz /= poly.size();
                    double gy = CorralZoneSavedData.groundY(level, Math.floor(cx) + 0.5, Math.floor(cz) + 0.5, zone.baseY());
                    var below = net.minecraft.core.BlockPos.containing(x, gy - 1, z);
                    if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) continue;
                    float[] pts = new float[poly.size() * 2];
                    for (int i = 0; i < poly.size(); i++) { pts[i * 2] = (float) poly.get(i)[0]; pts[i * 2 + 1] = (float) poly.get(i)[1]; }
                    cells.add(new EmberCell(x, (float) gy, z, pts));
                }
            }
            c = new EmberCache(cells, oHash, now);
            EMBER_CACHE.put(zone.id(), c);
        }
        int er = IncineratorRenderer.top(IncineratorRenderer.EMBER);
        float u0 = IncineratorRenderer.u0(er), u1 = u0 + IncineratorRenderer.RW, v0 = IncineratorRenderer.v0(er), v1 = v0 + IncineratorRenderer.RH;
        for (EmberCell cell : c.cells()) {
            float y = cell.y() + 0.012F;
            // vary the tile orientation by cell so the speckles don't line up
            int rot = Math.floorMod((int) cell.x() * 31 + (int) cell.z() * 17, 4);
            int n = cell.pts().length / 2;
            float[][] v = new float[n][5];
            for (int i = 0; i < n; i++) {
                float px = cell.pts()[i * 2], pz = cell.pts()[i * 2 + 1];
                float s = px - cell.x(), t = 1F - (pz - cell.z());
                for (int r = 0; r < rot; r++) { float ns = 1F - t, nt = s; s = ns; t = nt; }
                v[i] = new float[]{px, pz, u0 + s * (u1 - u0), v0 + t * (v1 - v0)};
            }
            for (int i = 1; i + 1 < n; i++) {   // fan of triangles written as quads with a repeated vertex
                float[][] tri = {v[0], v[i], v[i + 1], v[i + 1]};
                for (float[] q : tri)
                    vc.addVertex(pose, q[0], y, q[1]).setColor(1f, 1f, 1f, 1f).setUv(q[2], q[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            }
        }
        // the ash itself is real Ash Layer blocks placed by IncineratorSpace.syncAsh; where no block fits (the strip along the curb,
        // cells cut by the edge) a low "virtual" ash layer, 4-6 sixteenths high and cut to the corral outline, joins the pile to the curb
        int layers = ashBe == null ? 0 : ashBe.getAshLayers();
        if (layers > 0) emitVirtualAsh(pose, vc, level, c.cells(), ashBe, layers, u0, v0, u1, v1);
    }

    private static long cellKey(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }

    /** Soft ash edge (the ash blocks' fringe texture) laid on the floor at the foot of each virtual-ash height change. */
    private static void emitAshEdges(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.client.multiplayer.ClientLevel level,
                                      CorralZoneSavedData.CorralZone zone, com.pryuan.mcslime.block.IncineratorBlockEntity be, int mode) {
        EmberCache c = EMBER_CACHE.get(zone.id());
        if (c == null) return;
        var layerBlock = com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get();
        int layers = be.getAshLayers();
        java.util.Map<Long, EmberCell> byKey = new java.util.HashMap<>();
        java.util.Map<Long, Float> top = new java.util.HashMap<>();
        java.util.Set<Long> virt = new java.util.HashSet<>();
        for (EmberCell cell : c.cells()) {
            int cx = (int) cell.x(), cz = (int) cell.z();
            long k = cellKey(cx, cz);
            var bp = new net.minecraft.core.BlockPos(cx, Math.round(cell.y()), cz);
            byKey.put(k, cell);
            var st = level.getBlockState(bp);
            if (st.is(layerBlock)) top.put(k, st.getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS) / 16F);
            else if (be.isDug(bp)) top.put(k, 0F);
            else { top.put(k, Math.min(layers, 4 + (int) (com.pryuan.mcslime.ranch.IncineratorSpace.cellNoise(cx, cz, 3) * 2.999F)) / 16F); virt.add(k); }
        }
        float w = 0.25F;
        for (EmberCell cell : c.cells()) {
            int cx = (int) cell.x(), cz = (int) cell.z();
            long k = cellKey(cx, cz);
            boolean isVirt = virt.contains(k);
            if (mode == 1 && !isVirt || top.get(k) <= 0F) continue;   // real Ash Layer blocks have their own sides
            float myTop = cell.y() + top.get(k);
            int n = cell.pts().length / 2;
            for (int i = 0; i < n; i++) {
                float ax = cell.pts()[i * 2], az = cell.pts()[i * 2 + 1], bx = cell.pts()[((i + 1) % n) * 2], bz = cell.pts()[((i + 1) % n) * 2 + 1];
                int dx = 0, dz = 0;
                float e = 0.002F;
                if (Math.abs(ax - cx) < e && Math.abs(bx - cx) < e) dx = -1;
                else if (Math.abs(ax - cx - 1) < e && Math.abs(bx - cx - 1) < e) dx = 1;
                else if (Math.abs(az - cz) < e && Math.abs(bz - cz) < e) dz = -1;
                else if (Math.abs(az - cz - 1) < e && Math.abs(bz - cz - 1) < e) dz = 1;
                else continue;
                long nk = cellKey(cx + dx, cz + dz);
                EmberCell nb = byKey.get(nk);
                if (nb == null) continue;
                float nbTop = nb.y() + top.get(nk);
                if (myTop - nbTop < 0.003F) continue;   // only where the pile is higher than what is beside it
                float lo = Math.max(cell.y(), nbTop);
                // outward-facing quad along the edge, wound so its front faces the neighbour (one face, no coplanar duplicates)
                boolean fwd = (-(bz - az) * dx + (bx - ax) * dz) >= 0;
                float[] A = fwd ? new float[]{ax, az} : new float[]{bx, bz}, B = fwd ? new float[]{bx, bz} : new float[]{ax, az};
                float uA = fwd ? 0F : 1F, uB = fwd ? 1F : 0F;
                if (mode == 1) {   // the side of the pile: its own side texture (a standalone file, so no atlas bleeding), 16 texels to the block
                    float ix = -dx * 0.006F, iz = -dz * 0.006F, hgt = Math.min(1F, myTop - lo);
                    float[][] q4 = {{A[0] + ix, lo, A[1] + iz, uA, hgt}, {B[0] + ix, lo, B[1] + iz, uB, hgt}, {B[0] + ix, myTop, B[1] + iz, uB, 0F}, {A[0] + ix, myTop, A[1] + iz, uA, 0F}};
                    for (float[] p : q4)
                        vc.addVertex(pose, p[0], p[1], p[2]).setColor(0.86f, 0.86f, 0.86f, 1f).setUv(p[3], p[4])
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, dx, 0, dz);
                    continue;
                }
                // fringe on the floor at the foot of the pile (real ash blocks already carry their own floor fringe)
                float y = nbTop + 0.02F;
                if (isVirt) {
                float[][] q = {{ax, az, 0F, w}, {bx, bz, 1F, w}, {bx + dx * w, bz + dz * w, 1F, 0F}, {ax + dx * w, az + dz * w, 0F, 0F}};
                float area = 0;
                for (int j = 0; j < 4; j++) { float[] p0 = q[j], p1 = q[(j + 1) % 4]; area += p0[0] * p1[1] - p1[0] * p0[1]; }
                if (area > 0) { float[] t = q[0]; q[0] = q[3]; q[3] = t; t = q[1]; q[1] = q[2]; q[2] = t; }
                for (float[] p : q)
                    vc.addVertex(pose, p[0], y, p[1]).setColor(1f, 1f, 1f, 1f).setUv(p[2], p[3])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                }
                // and the ragged edge hanging down the dirt face below the pile (only where the ground really drops away here)
                if (cell.y() - nb.y() >= 0.5F) {
                    float ox = dx * 0.004F, oz = dz * 0.004F, top0 = cell.y(), bot = top0 - 0.25F;
                    float[][] v4 = {{A[0] + ox, bot, A[1] + oz, uA, 0F}, {B[0] + ox, bot, B[1] + oz, uB, 0F}, {B[0] + ox, top0, B[1] + oz, uB, 0.25F}, {A[0] + ox, top0, A[1] + oz, uA, 0.25F}};
                    for (float[] p : v4)
                        vc.addVertex(pose, p[0], p[1], p[2]).setColor(1f, 1f, 1f, 1f).setUv(p[3], p[4])
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, dx, 0, dz);
                }
            }
        }
    }

    private static void emitVirtualAsh(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.world.level.BlockGetter level, java.util.List<EmberCell> cells,
                                       com.pryuan.mcslime.block.IncineratorBlockEntity be, int layers, float eu0, float ev0, float eu1, float ev1) {
        var layerBlock = com.pryuan.mcslime.registry.McSlimeBlocks.ASH_LAYER.get();
        int ar = IncineratorRenderer.top(IncineratorRenderer.ASH);
        float u0 = IncineratorRenderer.u0(ar), u1 = u0 + IncineratorRenderer.RW, v0 = IncineratorRenderer.v0(ar), v1 = v0 + IncineratorRenderer.RH;
        // the side of the pile uses the ash's own side tile, kept half a texel clear of the tile edge (no bleeding / hatching),
        // and shows each texel at its true size: 16 texels to the block, never stretched
        int sr = IncineratorRenderer.ASH;
        float inU = IncineratorRenderer.RW / 32F, inV = IncineratorRenderer.RH / 32F;
        float su0 = IncineratorRenderer.u0(sr) + inU, su1 = IncineratorRenderer.u0(sr) + IncineratorRenderer.RW - inU;
        float sv0 = IncineratorRenderer.v0(sr) + inV, sv1 = IncineratorRenderer.v0(sr) + IncineratorRenderer.RH - inV;
        java.util.Map<Long, EmberCell> byKey = new java.util.HashMap<>();
        java.util.Map<Long, Float> top = new java.util.HashMap<>();   // height of the pile in each cell: real block or virtual layer
        java.util.List<EmberCell> virt = new ArrayList<>();
        for (EmberCell cell : cells) {
            int cx = (int) cell.x(), cz = (int) cell.z();
            var bp = new net.minecraft.core.BlockPos(cx, Math.round(cell.y()), cz);
            byKey.put(cellKey(cx, cz), cell);
            var st = level.getBlockState(bp);
            if (st.is(layerBlock)) top.put(cellKey(cx, cz), st.getValue(com.pryuan.mcslime.block.AshLayerBlock.LAYERS) / 16F);
            else if (be.isDug(bp)) top.put(cellKey(cx, cz), 0F);
            else {
                float vv = Math.min(layers, 4 + (int) (com.pryuan.mcslime.ranch.IncineratorSpace.cellNoise(cx, cz, 3) * 2.999F)) / 16F;   // 4..6 sixteenths
                top.put(cellKey(cx, cz), vv);
                virt.add(cell);
            }
        }
        for (EmberCell cell : virt) {
            int cx = (int) cell.x(), cz = (int) cell.z();
            float vv = top.get(cellKey(cx, cz)), y = cell.y() + vv;
            int rot = Math.floorMod(cx * 31 + cz * 17 + 1, 4);
            int n = cell.pts().length / 2;
            float[][] v = new float[n][4];
            for (int i = 0; i < n; i++) {
                float px = cell.pts()[i * 2], pz = cell.pts()[i * 2 + 1];
                float s = px - cell.x(), t = 1F - (pz - cell.z());
                for (int r = 0; r < rot; r++) { float ns = 1F - t, nt = s; s = ns; t = nt; }
                v[i] = new float[]{px, pz, u0 + s * (u1 - u0), v0 + t * (v1 - v0)};
            }
            for (int i = 1; i + 1 < n; i++) {
                float[][] tri = {v[0], v[i], v[i + 1], v[i + 1]};
                for (float[] q : tri)
                    vc.addVertex(pose, q[0], y, q[1]).setColor(1f, 1f, 1f, 1f).setUv(q[2], q[3]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            }
        }
    }

    /**
     * Chunky SR2 incinerator curb: white panel over a blue band and a dark vent, every other wall gets a warning plate.
     * Mapped at 16 texels per block along the wall (the texture runs on from one block to the next), the warning plate
     * is a decal centred on its block, the top uses the curb's own top texture.
     */
    /** Vertical end cap closing the incinerator curb where the wall steps up or down (edge direction ex, ez). */
    private static void emitCurbRiser(PoseStack.Pose pose, VertexConsumer vc, float x, float z, float ex, float ez, float lo, float hi) {
        float len = (float) Math.hypot(ex, ez);
        if (len < 1e-4F) return;
        float ht = 0.134F, h = 0.424F, sink = 0.104F;
        float nx = (-ez / len) * ht, nz = (ex / len) * ht, ux = ex / len * 0.001F, uz = ez / len * 0.001F;
        float yb = lo - sink, yt = hi + h, v0 = Math.max(0.0F, 1.0F - (yt - yb));
        for (int side = -1; side <= 1; side += 2) {   // both faces of the riser, so it shows from either side
            float ox = ux * side * 6, oz = uz * side * 6;   // 0.006 clear of the curb ends
            IncineratorRenderer.dq(pose, vc, new float[]{x - nx + ox, yb, z - nz + oz}, new float[]{x + nx + ox, yb, z + nz + oz},
                    new float[]{x + nx + ox, yt, z + nz + oz}, new float[]{x - nx + ox, yt, z - nz + oz},
                    0, ht * 2, v0, 1.0F, IncineratorRenderer.CURB, 1, 1, 1, 1, ex / len * side, 0, ez / len * side, wallLight);
        }
    }

    private static void emitIncineratorCurb(PoseStack.Pose pose, VertexConsumer vc, float x0, float z0, float x1, float z1,
                                            float ya, float yb, int index) {
        float dx = x1 - x0, dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float ht = 0.13F, h = 0.42F, sink = 0.1F, th = h + sink;
        float nx = (-dz / len) * ht, nz = (dx / len) * ht;
        int segs = Math.max(1, Math.round(len));
        float t0 = 1.0F - th;   // bottom of the face sits so its top edge meets the texture's top row
        for (int k = 0; k < segs; k++) {
            float t0f = (float) k / segs, t1f = (float) (k + 1) / segs;
            float ax = x0 + dx * t0f, az = z0 + dz * t0f, bx = x0 + dx * t1f, bz = z0 + dz * t1f;
            float yA = ya + (yb - ya) * t0f, yB = ya + (yb - ya) * t1f;
            float sA = len * t0f, sB = len * t1f;
            boolean plate = index % 2 == 0 && k == segs / 2;
            int side = plate ? IncineratorRenderer.PLATE : IncineratorRenderer.CURB;
            float ps0 = plate ? IncineratorRenderer.centred(sB - sA) : sA, ps1 = plate ? ps0 + (sB - sA) : sB;
            IncineratorRenderer.dq(pose, vc, new float[]{ax + nx, yA - sink, az + nz}, new float[]{bx + nx, yB - sink, bz + nz},
                    new float[]{bx + nx, yB + h, bz + nz}, new float[]{ax + nx, yA + h, az + nz},
                    ps0, ps1, t0, 1.0F, side, 1, 1, 1, 1, nx, 0, nz, wallLight);
            IncineratorRenderer.dq(pose, vc, new float[]{bx - nx, yB - sink, bz - nz}, new float[]{ax - nx, yA - sink, az - nz},
                    new float[]{ax - nx, yA + h, az - nz}, new float[]{bx - nx, yB + h, bz - nz},
                    len - sB, len - sA, t0, 1.0F, IncineratorRenderer.CURB, 1, 1, 1, 1, -nx, 0, -nz, wallLight);
            IncineratorRenderer.dq(pose, vc, new float[]{ax + nx, yA + h, az + nz}, new float[]{bx + nx, yB + h, bz + nz},
                    new float[]{bx - nx, yB + h, bz - nz}, new float[]{ax - nx, yA + h, az - nz},
                    sA, sB, 0.5F - ht, 0.5F + ht, IncineratorRenderer.top(IncineratorRenderer.CURB), 1, 1, 1, 1, 0, 1, 0, wallLight);
        }
    }

    /** Returns true if the player placed a solid custom block (ignoring ash layers & incinerator blocks) so minimal edging auto-yields. */
    private static boolean hasPlayerDecorBlock(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z) {
        CHECK_POS.set(net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(y + 0.15), net.minecraft.util.Mth.floor(z));
        var st = level.getBlockState(CHECK_POS);
        if (st.isAir() || st.is(net.minecraft.world.level.block.Blocks.WATER)) return false;
        var blk = st.getBlock();
        if (blk instanceof com.pryuan.mcslime.block.AshLayerBlock
                || blk instanceof com.pryuan.mcslime.block.IncineratorBlock
                || blk instanceof com.pryuan.mcslime.block.DynamicZoneBlock) {
            return false;
        }
        return st.isFaceSturdy(level, CHECK_POS, net.minecraft.core.Direction.UP);
    }

    /**
     * Low-profile dark-slate border curb for Incinerator Minimal Decor Mode: cleanly wraps the glowing ember floor
     * and ash layers along the perimeter without tall posts, warning plates, or glass walls, and auto-yields to player blocks.
     */
    private static void emitIncineratorMinimalCurb(PoseStack.Pose pose, VertexConsumer vc,
                                                   net.minecraft.client.multiplayer.ClientLevel level,
                                                   float x0, float z0, float x1, float z1, float ya, float yb) {
        float dx = x1 - x0, dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float ht = 0.16F, h = 0.30F, sink = 0.12F, th = h + sink;
        float nx = (-dz / len) * ht, nz = (dx / len) * ht;
        int segs = Math.max(1, Math.round(len));
        float t0 = 1.0F - th;
        int side = IncineratorRenderer.DOME;
        int topTex = IncineratorRenderer.top(IncineratorRenderer.DOME);
        for (int k = 0; k < segs; k++) {
            float t0f = (float) k / segs, t1f = (float) (k + 1) / segs;
            float ax = x0 + dx * t0f, az = z0 + dz * t0f, bx = x0 + dx * t1f, bz = z0 + dz * t1f;
            float yA = ya + (yb - ya) * t0f, yB = ya + (yb - ya) * t1f;
            if (hasPlayerDecorBlock(level, (ax + bx) * 0.5F, (yA + yB) * 0.5F, (az + bz) * 0.5F)) continue;
            float sA = len * t0f, sB = len * t1f;
            IncineratorRenderer.dq(pose, vc, new float[]{ax + nx, yA - sink, az + nz}, new float[]{bx + nx, yB - sink, bz + nz},
                    new float[]{bx + nx, yB + h, bz + nz}, new float[]{ax + nx, yA + h, az + nz},
                    sA, sB, t0, 1.0F, side, 1, 1, 1, 1, nx, 0, nz, wallLight);
            IncineratorRenderer.dq(pose, vc, new float[]{bx - nx, yB - sink, bz - nz}, new float[]{ax - nx, yA - sink, az - nz},
                    new float[]{ax - nx, yA + h, az - nz}, new float[]{bx - nx, yB + h, bz - nz},
                    len - sB, len - sA, t0, 1.0F, side, 1, 1, 1, 1, -nx, 0, -nz, wallLight);
            IncineratorRenderer.dq(pose, vc, new float[]{ax + nx, yA + h, az + nz}, new float[]{bx + nx, yB + h, bz + nz},
                    new float[]{bx - nx, yB + h, bz - nz}, new float[]{ax - nx, yA + h, az - nz},
                    sA, sB, 0.5F - ht, 0.5F + ht, topTex, 1, 1, 1, 1, 0, 1, 0, wallLight);
        }
    }

    private static List<CorralZoneSavedData.Vertex2D> resolveSnappedPostPoints(
            net.minecraft.world.level.BlockGetter level,
            CorralZoneSavedData.CorralZone zone,
            double[] ys
    ) {
        List<CorralZoneSavedData.Vertex2D> raw = CorralZoneSavedData.postPoints(zone);
        List<CorralZoneSavedData.Vertex2D> out = new java.util.ArrayList<>(raw.size());
        for (int i = 0; i < raw.size(); i++) {
            CorralZoneSavedData.Vertex2D p = raw.get(i);
            int px = (int) Math.floor(p.x());
            int py = (int) Math.ceil(ys[i] - 1e-4);   // a post on a slab stands at x.5: the tower block above it is the next block up
            int pz = (int) Math.floor(p.z());
            CorralZoneSavedData.Vertex2D snapped = p;
            double bestD2 = 1.44; // within 1.2 blocks horizontally
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    net.minecraft.core.BlockPos check = new net.minecraft.core.BlockPos(px + dx, py, pz + dz);
                    var st = level.getBlockState(check);
                    if (st.getBlock() instanceof com.pryuan.mcslime.block.DynamicZoneBlock dzb && dzb.isThreeBlockTower()
                            && !dzb.mountsOutsidePost()) {
                        double cx = check.getX() + 0.5;
                        double cz = check.getZ() + 0.5;
                        double d2 = (cx - p.x()) * (cx - p.x()) + (cz - p.z()) * (cz - p.z());
                        if (d2 < bestD2) {
                            bestD2 = d2;
                            snapped = new CorralZoneSavedData.Vertex2D(cx, cz);
                        }
                    }
                }
            }
            out.add(snapped);
        }
        // Devices mounted OUTSIDE a post (the twin-capsule Plort Collector, see CorralMount) hug the post with a clamp:
        // that post is drawn at the centre of the block right behind the device. Each device claims only its nearest post.
        java.util.Set<net.minecraft.core.BlockPos> seen = new java.util.HashSet<>();
        for (int i = 0; i < raw.size(); i++) {
            CorralZoneSavedData.Vertex2D p = raw.get(i);
            int px = (int) Math.floor(p.x());
            int py = (int) Math.ceil(ys[i] - 1e-4);
            int pz = (int) Math.floor(p.z());
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        net.minecraft.core.BlockPos check = new net.minecraft.core.BlockPos(px + dx, py + dy, pz + dz);
                        var st = level.getBlockState(check);
                        if (!(st.getBlock() instanceof com.pryuan.mcslime.block.DynamicZoneBlock dzb) || !dzb.mountsOutsidePost()
                                || st.getValue(com.pryuan.mcslime.block.DynamicZoneBlock.PART) != com.pryuan.mcslime.block.DynamicZoneBlock.TowerPart.LOWER
                                || !seen.add(check)) {
                            continue;
                        }
                        // one block straight behind; on a corner (diag) one block diagonally behind: the clamp is
                        // modelled 1 block behind the device's centre, so the post is drawn 1 block back along its facing
                        double[] o = com.pryuan.mcslime.block.DynamicZoneBlock.outward(st);
                        double sx = check.getX() + 0.5 - o[0];
                        double sz = check.getZ() + 0.5 - o[1];
                        int best = -1;
                        double bestD2 = 1.8 * 1.8;
                        for (int k = 0; k < raw.size(); k++) {
                            double d2 = (raw.get(k).x() - sx) * (raw.get(k).x() - sx) + (raw.get(k).z() - sz) * (raw.get(k).z() - sz);
                            if (d2 < bestD2) { bestD2 = d2; best = k; }
                        }
                        if (best >= 0) out.set(best, new CorralZoneSavedData.Vertex2D(sx, sz));
                    }
                }
            }
        }
        return out;
    }

    /**
     * Round corral post on corral_post.png (its own texture, so UVs past 1 repeat): 16 texels per block around the
     * post and up it, with the circumference rounded to a whole block so the wrap closes cleanly.
     */
    private static void emitCylinder(PoseStack.Pose pose, VertexConsumer vc, float cx, float y0, float cz, float r, float h, int light) {
        float y1 = y0 + h;
        float wrap = Math.max(1, Math.round((float) (2 * Math.PI * r)));
        for (int i = 0; i < CYL_SIDES; i++) {
            double a0 = (2.0 * Math.PI * i) / CYL_SIDES;
            double a1 = (2.0 * Math.PI * (i + 1)) / CYL_SIDES;
            float x0 = cx + (float) Math.cos(a0) * r;
            float z0 = cz + (float) Math.sin(a0) * r;
            float x1 = cx + (float) Math.cos(a1) * r;
            float z1 = cz + (float) Math.sin(a1) * r;
            float nx = (float) Math.cos((a0 + a1) * 0.5);
            float nz = (float) Math.sin((a0 + a1) * 0.5);
            float u0 = wrap * i / CYL_SIDES;
            float u1 = wrap * (i + 1) / CYL_SIDES;
            quad(pose, vc, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, u0, -y0, u1, -y1, 1, 1, 1, 1, nx, 0, nz, light);
        }
    }

    /**
     * SR2 roof upgrades (air net, solar shield): one textured quad per block cell whose centre is inside the corral,
     * its corners on the terrain-following roof height (wall top + lift). UV 0..1 per cell = 16 texels per block,
     * and the tiles wrap, so the pattern runs on across cells (world aligned).
     */
    private static void emitRoofTiles(PoseStack.Pose pose, VertexConsumer vc, CorralZoneSavedData.CorralZone zone,
                                      List<CorralZoneSavedData.Vertex2D> pts, double[] ys, float lift, float r, float g, float b, float a) {
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (CorralZoneSavedData.Vertex2D p : pts) {
            minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z()); maxZ = Math.max(maxZ, p.z());
        }
        for (int gx = (int) Math.floor(minX); gx < maxX; gx++) {
            for (int gz = (int) Math.floor(minZ); gz < maxZ; gz++) {
                if (!CorralZoneSavedData.isInsideHorizontally(zone, gx + 0.5, gz + 0.5)) continue;
                float x0 = Math.max(gx, (float) minX), x1 = Math.min(gx + 1, (float) maxX);
                float z0 = Math.max(gz, (float) minZ), z1 = Math.min(gz + 1, (float) maxZ);
                float y00 = (float) CorralZoneSavedData.baseAt(zone, ys, x0, z0) + lift;
                float y10 = (float) CorralZoneSavedData.baseAt(zone, ys, x1, z0) + lift;
                float y11 = (float) CorralZoneSavedData.baseAt(zone, ys, x1, z1) + lift;
                float y01 = (float) CorralZoneSavedData.baseAt(zone, ys, x0, z1) + lift;
                quad(pose, vc, x0, y00, z0, x0, y01, z1, x1, y11, z1, x1, y10, z0,
                        x0 - gx, z0 - gz, x1 - gx, z1 - gz, r, g, b, a, 0, 1, 0, wallLight);
            }
        }
    }

    /** How far the air net wraps down over the top of the walls (blocks). */
    private static final float ROOF_SKIRT = 0.5F;
    /** Solar-shield walls use the roof tile darkened to this brightness. */
    private static final float SOLAR_WALL_SHADE = 0.55F;

    /** Roof-upgrade cover on one wall: a {@code drop}-tall band of the roof tile hanging from the wall top (height h),
     *  1x1-block tiles along the wall, nudged 0.02 inward, the tile's top row meeting the roof; {@code shade} darkens it. */
    private static void emitWallTiles(PoseStack.Pose pose, VertexConsumer vc, List<CorralZoneSavedData.Vertex2D> pts,
                                      double[] ys, int i, float h, float drop, float shade, float alpha) {
        int n = pts.size();
        CorralZoneSavedData.Vertex2D a = pts.get(i), b = pts.get((i + 1) % n);
        double cx = 0, cz = 0;
        for (CorralZoneSavedData.Vertex2D p : pts) { cx += p.x(); cz += p.z(); }
        cx /= n; cz /= n;
        double dx = b.x() - a.x(), dz = b.z() - a.z();
        double len = Math.hypot(dx, dz);
        if (len < 1e-4) return;
        double nx = -dz / len, nz = dx / len;
        double mx = (a.x() + b.x()) / 2 - cx, mz = (a.z() + b.z()) / 2 - cz;
        if (nx * mx + nz * mz > 0) { nx = -nx; nz = -nz; }   // point inward
        float ox = (float) (nx * 0.02), oz = (float) (nz * 0.02);
        float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
        int segs = (int) Math.ceil(len - 1e-4);
        for (int s = 0; s < segs; s++) {
            float t0 = (float) (s / len), t1 = (float) Math.min(1.0, (s + 1) / len);
            float x0 = (float) (a.x() + dx * t0) + ox, z0 = (float) (a.z() + dz * t0) + oz;
            float x1 = (float) (a.x() + dx * t1) + ox, z1 = (float) (a.z() + dz * t1) + oz;
            float b0 = ya + (yb - ya) * t0, b1 = ya + (yb - ya) * t1;
            float u1 = (float) ((t1 - t0) * len);
            float lo = Math.max(0.0F, h - drop);
            for (float k1 = h; k1 > lo + 1e-3F; k1 -= 1.0F) {
                float k = Math.max(lo, k1 - 1.0F);
                quad(pose, vc, x0, b0 + k, z0, x1, b1 + k, z1, x1, b1 + k1, z1, x0, b0 + k1, z0,
                        0.0F, k1 - k, u1, 0.0F, shade, shade, shade, alpha, (float) nx, 0, (float) nz, wallLight);
            }
        }
    }

    private static void emitGlassQuad(PoseStack.Pose pose, VertexConsumer vc,
                                      float x0, float z0, float x1, float z1,
                                      float yb0, float yb1, float yt0, float yt1, float alpha, int light) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float nx = -dz / len;
        float nz = dx / len;
        float uMax = Math.max(1.0F, Math.round(len));
        // One quad only: the translucent render type does not cull, so it already shows from both sides.
        // (A second, back-facing copy in the same plane z-fought with it and made the walls flicker.)
        quad(pose, vc, x0, yb0, z0, x1, yb1, z1, x1, yt1, z1, x0, yt0, z0, 0.0F, 1.0F, uMax, 0.0F, 1, 1, 1, alpha, nx, 0, nz, light);
    }

    private static void emitGlassQuadTinted(PoseStack.Pose pose, VertexConsumer vc,
                                            float x0, float z0, float x1, float z1,
                                            float yb0, float yb1, float yt0, float yt1, float alpha, int light,
                                            float r, float g, float b) {
        float dx = x1 - x0, dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float uMax = Math.max(1.0F, Math.round(len));
        quad(pose, vc, x0, yb0, z0, x1, yb1, z1, x1, yt1, z1, x0, yt0, z0, 0.0F, 1.0F, uMax, 0.0F, r, g, b, alpha, -dz / len, 0, dx / len, light);
    }

    /** Low curb along a wall: bottoms at ya / yb (the two posts' ground), height h. */
    private static void emitWallStrip(PoseStack.Pose pose, VertexConsumer vc,
                                      float x0, float z0, float x1, float z1,
                                      float ya, float yb, float h, float halfThick,
                                      float r, float g, float b, float a, int light) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float nx = (-dz / len) * halfThick;
        float nz = (dx / len) * halfThick;
        // Two sides + top, 16 texels per block (cream_panel repeats along the wall; the strip shows its top rows)
        float tw = halfThick * 2.0F;
        quad(pose, vc, x0 + nx, ya, z0 + nz, x1 + nx, yb, z1 + nz, x1 + nx, yb + h, z1 + nz, x0 + nx, ya + h, z0 + nz,
                0, h, len, 0, r, g, b, a, nx, 0, nz, light);
        quad(pose, vc, x1 - nx, yb, z1 - nz, x0 - nx, ya, z0 - nz, x0 - nx, ya + h, z0 - nz, x1 - nx, yb + h, z1 - nz,
                0, h, len, 0, r, g, b, a, -nx, 0, -nz, light);
        quad(pose, vc, x0 - nx, ya + h, z0 - nz, x1 - nx, yb + h, z1 - nz, x1 + nx, yb + h, z1 + nz, x0 + nx, ya + h, z0 + nz,
                0, 0.5F + tw * 0.5F, len, 0.5F - tw * 0.5F, r, g, b, a, 0, 1, 0, light);
    }

    /** Cream post foot / cap on cream_panel.png at 16 texels per block (world-aligned, like a Blockbench cube). */
    private static void emitBox(PoseStack.Pose pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        // Top
        quad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, x0, z1, x1, z0, 1, 1, 1, 1, 0, 1, 0, light);
        // (no bottom face: boxes stand on the ground and it would z-fight with the block top)
        // North (-Z)
        quad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, -x1, -y0, -x0, -y1, 1, 1, 1, 1, 0, 0, -1, light);
        // South (+Z)
        quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, -y0, x1, -y1, 1, 1, 1, 1, 0, 0, 1, light);
        // West (-X)
        quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, z0, -y0, z1, -y1, 1, 1, 1, 1, -1, 0, 0, light);
        // East (+X)
        quad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, -z1, -y0, -z0, -y1, 1, 1, 1, 1, 1, 0, 0, light);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3,
                             float u0, float v0, float u1, float v1,
                             float r, float g, float b, float a,
                             float nx, float ny, float nz, int light) {
        // Walls keep their true colours: no directional entity shading (it greyed the sides out in daylight).
        // A soft baked shade keeps the round posts readable; the normal points up so the shader lights every face fully.
        float shade = shadeFor(nx, ny, nz);
        r *= shade; g *= shade; b *= shade;
        if (windsAgainst(x0, y0, z0, x1, y1, z1, x3, y3, z3, nx, ny, nz)) {
            // the shader lights both sides and flips the normal on back faces: keep every face front-facing outward
            vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            return;
        }
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** True when the quad's vertex order faces opposite to its intended (outward) normal. */
    static boolean windsAgainst(float x0, float y0, float z0, float x1, float y1, float z1, float x3, float y3, float z3,
                                float nx, float ny, float nz) {
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0, bx = x3 - x0, by = y3 - y0, bz = z3 - z0;
        float cx = ay * bz - az * by, cy = az * bx - ax * bz, cz = ax * by - ay * bx;
        return cx * nx + cy * ny + cz * nz < 0;
    }

    /** Gentle baked shade: tops 1.0, sides 0.90..1.0 depending on facing (never the dark grey of entity lighting). */
    static float shadeFor(float nx, float ny, float nz) {
        if (ny > 0.5F) return 1.0F;
        float len = (float) Math.sqrt(nx * nx + nz * nz);
        if (len < 1e-4F) return 0.95F;
        return 0.90F + 0.10F * (0.5F + 0.5F * ((nx * 0.6F - nz * 0.8F) / len));
    }


    // ------------------------------------------------------------------ coop / pond (ranch atlas)
    /**
     * ys/light: [mid, device 1, device 2]; dev: x, z, yaw for device 1 and 2;
     * grass: 6 floats per tuft [x, y, z, phase, kind, onGrass(0/1)];
     * beds: 6 floats per organic bedding patch or pond lily pad [x, y, z, radius, angleRad, phaseOrFlag].
     */
    private record RanchCache(float[] ys, float[] dev, float[] grass, float[] beds, int[] light, long at) {}
    private static final java.util.Map<String, RanchCache> RANCH_CACHE = new java.util.HashMap<>();

    private static boolean isGrassLikeGround(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z) {
        var pos = net.minecraft.core.BlockPos.containing(x, y - 0.15, z);
        var state = level.getBlockState(pos);
        return state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.MOSS_BLOCK)
                || state.is(net.minecraft.world.level.block.Blocks.PODZOL)
                || state.is(net.minecraft.world.level.block.Blocks.MYCELIUM)
                || state.is(net.minecraft.world.level.block.Blocks.FARMLAND)
                || state.is(net.minecraft.tags.BlockTags.DIRT);
    }

    private static RanchCache ranchCache(net.minecraft.client.multiplayer.ClientLevel level, CorralZoneSavedData.CorralZone zone) {
        long now = System.currentTimeMillis();
        RanchCache c = RANCH_CACHE.get(zone.id());
        if (c != null && now - c.at() <= 1000L) return c;
        double mx = zone.midX(), mz = zone.midZ();
        List<CorralZoneSavedData.Vertex2D> pts = CorralZoneSavedData.postPoints(zone);
        int n = Math.max(1, pts.size());
        float[] dev = new float[6];
        float[] ys = new float[3];
        int[] li = new int[3];
        ys[0] = (float) CorralZoneSavedData.groundY(level, mx, mz, zone.baseY());
        li[0] = lightAt(level, mx, ys[0], mz);
        int[] edges = {0, n / 2};
        for (int k = 0; k < 2; k++) {
            if (pts.size() < 2) break;
            var a = pts.get(edges[k] % n);
            var b = pts.get((edges[k] + 1) % n);
            double ex = b.x() - a.x(), ez = b.z() - a.z(), len = Math.max(1e-4, Math.hypot(ex, ez));
            double nx = -ez / len, nz = ex / len;
            double px = (a.x() + b.x()) * 0.5, pz = (a.z() + b.z()) * 0.5;
            if (nx * (mx - px) + nz * (mz - pz) < 0) { nx = -nx; nz = -nz; }   // point inward
            if (zone.pond()) { px -= nx * 0.56; pz -= nz * 0.56; }             // pond pump sits snug against the white curb
            dev[k * 3] = (float) px; dev[k * 3 + 1] = (float) pz; dev[k * 3 + 2] = (float) Math.atan2(nx, nz);
            ys[k + 1] = (float) CorralZoneSavedData.groundY(level, px, pz, zone.baseY());
            li[k + 1] = lightAt(level, px, ys[k + 1], pz);
        }
        List<Float> g = new ArrayList<>();
        List<Float> b = new ArrayList<>();
        if (zone.coop()) {
            // 1) Soft straw/turf bedding collar right around the central wooden nest (always grounds the nest naturally)
            float nestGrass = isGrassLikeGround(level, mx, ys[0], mz) ? 1.0F : 0.0F;
            if (nestGrass < 0.5F) {
                b.add((float) mx); b.add(ys[0]); b.add((float) mz); b.add(0.95F); b.add(0.25F); b.add(0.0F);
            }
            // 2) Organic meadow clumps (12 clusters at varied angles/distances, never a stiff uniform grid!)
            int seed = zone.id().hashCode();
            for (int cl = 0; cl < 13; cl++) {
                int h = Math.floorMod(seed * 31 + cl * 1973 + 419, 10000);
                double ang = (cl / 13.0) * Math.PI * 2.0 + ((h % 29) - 14) * 0.024;
                double dist = 1.02 + (cl % 3) * 0.48 + ((h / 29) % 17) * 0.025;
                double cx = mx + Math.cos(ang) * dist, cz = mz + Math.sin(ang) * dist;
                if (!CorralZoneSavedData.isInsideHorizontally(zone, cx, cz)) continue;
                float cy = (float) CorralZoneSavedData.groundY(level, cx, cz, zone.baseY());
                boolean onGrass = isGrassLikeGround(level, cx, cy, cz);
                // On non-grass floors (sand, stone, wood), place an organic feathered bedding/turf pad underneath each clump
                if (!onGrass) {
                    float rad = 0.52F + (h % 5) * 0.085F;
                    b.add((float) cx); b.add(cy); b.add((float) cz); b.add(rad); b.add((float) ((h % 360) * Math.PI / 180.0)); b.add(0.0F);
                }
                int tufts = 3 + (h % 3);
                for (int t = 0; t < tufts; t++) {
                    int th = Math.floorMod(h * 13 + t * 541, 1000);
                    double ta = (t / (double) tufts) * Math.PI * 2.0 + (th % 19) * 0.14;
                    double tr = t == 0 ? 0.05 : 0.16 + (th % 7) * 0.04;
                    double tx = cx + Math.cos(ta) * tr, tz = cz + Math.sin(ta) * tr;
                    if (!CorralZoneSavedData.isInsideHorizontally(zone, tx, tz)) continue;
                    float ty = (float) CorralZoneSavedData.groundY(level, tx, tz, zone.baseY());
                    boolean tuftGrass = isGrassLikeGround(level, tx, ty, tz);
                    // On non-grass floors, raise golden oat-straw ratio (~50%) so grass blends warmly instead of jarring pure green
                    int kind;
                    if (t == 0 && (cl % 3 == 0)) {
                        kind = 2; // delicate wildflower (pink or cream-buttercup)
                    } else if (!tuftGrass) {
                        kind = (th % 2 == 0) ? 1 : 0; // 50% golden oat-straw, 50% muted warm sage
                    } else {
                        kind = (th % 3 == 0) ? 1 : 0; // 33% golden oat, 67% spring meadow green
                    }
                    g.add((float) tx); g.add(ty); g.add((float) tz);
                    g.add((float) (th % 360)); g.add((float) kind); g.add(tuftGrass ? 1.0F : 0.0F);
                }
            }
        } else if (zone.pond()) {
            // Deterministic floating lily pads inside the pond water surface
            int seed = zone.id().hashCode();
            for (int k = 0; k < 6; k++) {
                int h = Math.floorMod(seed * 23 + k * 887 + 131, 10000);
                double ang = (k / 6.0) * Math.PI * 2.0 + ((h % 23) - 11) * 0.04;
                double dist = 1.25 + (k % 2) * 0.55 + ((h / 23) % 9) * 0.05;
                double lx = mx + Math.cos(ang) * dist, lz = mz + Math.sin(ang) * dist;
                if (!CorralZoneSavedData.isInsideHorizontally(zone, lx, lz)) continue;
                float ly = (float) zone.baseY() - 0.088F;
                float rad = 0.24F + (h % 4) * 0.055F;
                b.add((float) lx); b.add(ly); b.add((float) lz);
                b.add(rad); b.add((float) ((h % 360) * Math.PI / 180.0)); b.add((float) (h % 360));
            }
        }
        float[] gArr = new float[g.size()];
        for (int i = 0; i < gArr.length; i++) gArr[i] = g.get(i);
        float[] bArr = new float[b.size()];
        for (int i = 0; i < bArr.length; i++) bArr[i] = b.get(i);
        c = new RanchCache(ys, dev, gArr, bArr, li, now);
        RANCH_CACHE.put(zone.id(), c);
        return c;
    }

    /** Moves the pose to fence device k (1 or 2): local +Z faces into the coop / pond, the fence runs along X. */
    private static void pushDevice(PoseStack poseStack, RanchCache c, int k) {
        poseStack.pushPose();
        poseStack.translate(c.dev()[(k - 1) * 3], c.ys()[k], c.dev()[(k - 1) * 3 + 1]);
        poseStack.mulPose(new org.joml.Matrix4f().rotateY(c.dev()[(k - 1) * 3 + 2]));
    }

    /** Axis-aligned box (local frame) on an atlas region, tinted, at 16 texels per block (top uses the TOP region). */
    private static void rbox(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                             int region, float r, float g, float b, int light) {
        IncineratorRenderer.box(pose, vc, x0, y0, z0, x1, y1, z1, region, r, g, b, light);
    }

    /** Flat panel facing +Z (nz = 1) or -Z (nz = -1) at depth z, at 16 texels per block (centred on its region). */
    private static void fquad(PoseStack.Pose pose, VertexConsumer vc, float x0, float x1, float y0, float y1, float z,
                              int region, float r, float g, float b, float a, float nz, int light) {
        float w = x1 - x0, h = y1 - y0, s0 = IncineratorRenderer.centred(w), t0 = IncineratorRenderer.centred(h);
        IncineratorRenderer.dqRaw(pose, vc, new float[]{x0, y0, z}, new float[]{x1, y0, z}, new float[]{x1, y1, z}, new float[]{x0, y1, z},
                s0, s0 + w, t0, t0 + h, region, r, g, b, a, 0, 0, nz, light);
    }

    /** Rotated horizontal square decal (e.g. lily pad, feathered turf bedding, stone medallion) sampling a full atlas region. */
    private static void emitFlatRegionQuad(PoseStack.Pose pose, VertexConsumer vc, float cx, float y, float cz,
                                           float rad, float angleRad, int region, float r, float g, float b, float a, int light) {
        float c = (float) Math.cos(angleRad), s = (float) Math.sin(angleRad);
        float rx = c * rad, rz = s * rad;
        float tx = -s * rad, tz = c * rad;
        float u0 = IncineratorRenderer.u0(region) + 0.0008F, u1 = u0 + IncineratorRenderer.RW - 0.0016F;
        float v0 = IncineratorRenderer.v0(region) + 0.0008F, v1 = v0 + IncineratorRenderer.RH - 0.0016F;
        IncineratorRenderer.quad(pose, vc,
                cx - rx - tx, y, cz - rz - tz,
                cx + rx - tx, y, cz + rz - tz,
                cx + rx + tx, y, cz + rz + tz,
                cx - rx + tx, y, cz - rz + tz,
                u0, v1, u1, v0, r, g, b, a, 0, 1, 0, light);
    }

    /** Vertical-gradient grass blade (cool/dark root to sunlit warm tip, single quad under no-cull entityCutout to prevent Z-fighting). */
    private static void emitGradientBlade(PoseStack.Pose pose, VertexConsumer vc,
                                          float bx0, float by, float bz0, float bx1, float bz1,
                                          float tx0, float ty, float tz0, float tx1, float tz1,
                                          float rBot, float gBot, float bBot, float rTop, float gTop, float bTop,
                                          float nx, float ny, float nz, int light) {
        float u0 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.25F;
        float u1 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.75F;
        float v0 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.25F;
        float v1 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.75F;
        // RenderTypes.entityCutout is already no-cull in MC 26.3; emitting 1 quad with an upward-biased normal avoids coplanar Z-fighting
        float lnx = nx * 0.28F, lny = 0.96F, lnz = nz * 0.28F;
        vc.addVertex(pose, bx0, by, bz0).setColor(rBot, gBot, bBot, 1.0F).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, lnx, lny, lnz);
        vc.addVertex(pose, bx1, by, bz1).setColor(rBot, gBot, bBot, 1.0F).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, lnx, lny, lnz);
        vc.addVertex(pose, tx1, ty, tz1).setColor(rTop, gTop, bTop, 1.0F).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, lnx, lny, lnz);
        vc.addVertex(pose, tx0, ty, tz0).setColor(rTop, gTop, bTop, 1.0F).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, lnx, lny, lnz);
    }

    /** Oriented box along unit direction (ux, uz): half length hl, half width hw, at 16 texels per block.
     *  All 4 side faces align pixel-for-pixel along the shared 3D creases with the top face (unfolded cube-net UV). */
    private static void obox(PoseStack.Pose pose, VertexConsumer vc, float cx, float cz, float y0, float y1, float ux, float uz,
                             float hl, float hw, int region, float t, int light) {
        float vx = -uz, vz = ux;
        float[][] p = {
                {cx - ux * hl - vx * hw, cz - uz * hl - vz * hw}, {cx + ux * hl - vx * hw, cz + uz * hl - vz * hw},
                {cx + ux * hl + vx * hw, cz + uz * hl + vz * hw}, {cx - ux * hl + vx * hw, cz - uz * hl + vz * hw}};
        // Top face: continuous world-aligned s along the rim, t centered across width
        float along = cx * ux + cz * uz;
        float sA = along - hl, sB = along + hl;
        float tA = 0.5F - hw, tB = 0.5F + hw;
        IncineratorRenderer.dqRaw(pose, vc, new float[]{p[0][0], y1, p[0][1]}, new float[]{p[1][0], y1, p[1][1]},
                new float[]{p[2][0], y1, p[2][1]}, new float[]{p[3][0], y1, p[3][1]},
                sA, sB, tA, tB, IncineratorRenderer.top(region), t, t, t, 1, 0, 1, 0, light);
        float[][] nrm = {{-vx, -vz}, {ux, uz}, {vx, vz}, {-ux, -uz}};
        float h = y1 - y0;
        boolean unfold = isStone(region);
        // Each side face shares the EXACT same U coordinates as the Top face edge it meets, and unfolds V smoothly over the 90-degree bevel
        float[] s0Arr = {sA, tA, sB, tB};
        float[] s1Arr = {sB, tB, sA, tA};
        float[] vBot  = unfold ? new float[]{tA - h, sB + h, tB + h, sA - h} : new float[]{1.0F - h, 1.0F - h, 1.0F - h, 1.0F - h};
        float[] vTop  = unfold ? new float[]{tA,     sB,     tB,     sA}     : new float[]{1.0F,     1.0F,     1.0F,     1.0F};
        for (int i = 0; i < 4; i++) {
            float[] a = p[i], b = p[(i + 1) % 4];
            IncineratorRenderer.dqRaw(pose, vc, new float[]{a[0], y0, a[1]}, new float[]{b[0], y0, b[1]}, new float[]{b[0], y1, b[1]},
                    new float[]{a[0], y1, a[1]}, s0Arr[i], s1Arr[i], vBot[i], vTop[i],
                    region, t * 0.92F, t * 0.92F, t * 0.92F, 1, nrm[i][0], 0, nrm[i][1], light);
        }
    }

    static boolean isStone(int region) { return region == R_STONE || region == R_STONE_B || region == R_STONE_C; }

    /**
     * Vanilla-style face shade from a WORLD normal: top 1.0, north/south 0.8, east/west 0.6, bottom 0.5, blended for
     * slanted faces. 使用者 2026-12-10：「亮面在哪暗面在哪也可以修一下」→ stones and pump use this instead of the flat 0.92.
     */
    static float worldShade(float nx, float ny, float nz) {
        float hl = nx * nx + nz * nz;
        float side = hl < 1e-6F ? 0.7F : 0.6F + 0.2F * (nz * nz / hl);
        return ny >= 0 ? side + (1.0F - side) * ny : side + (0.5F - side) * -ny;
    }

    /**
     * One rim slab: an oriented body with a 0.05-block inset cap on top (the step reads as a bevel, so each stone is a
     * separate rounded slab, as in SR2), shaded per face with {@link #worldShade}. The texture variant, a UV offset and
     * a small tint all come from the stone's hash, so neighbouring stones never repeat the same pixels.
     */
    private static void slab(PoseStack.Pose pose, VertexConsumer vc, float cx, float cz, float y0, float y1, float ux, float uz,
                             float hl, float hw, int hash, float bright, int light) {
        int region = STONE_VARIANTS[Math.floorMod(hash, 3)];
        float[] tint = STONE_TINTS[Math.floorMod(hash / 3, 3)];
        float so = Math.floorMod(hash * 7, 16) / 16.0F, to = Math.floorMod(hash * 11 + 5, 16) / 16.0F;
        float r = tint[0] * bright, g = tint[1] * bright, b = tint[2] * bright;
        float cap = Math.min(0.06F, (y1 - y0) * 0.3F), inset = 0.05F;
        shadedObox(pose, vc, cx, cz, y0, y1 - cap, ux, uz, hl, hw, region, r, g, b, so, to, light);
        shadedObox(pose, vc, cx, cz, y1 - cap, y1, ux, uz, Math.max(0.04F, hl - inset), Math.max(0.04F, hw - inset),
                region, r, g, b, so, to, light);
    }

    /** {@link #obox} with world-normal face shading, a tint colour and a UV offset (s/t in blocks); same unfolded UV. */
    private static void shadedObox(PoseStack.Pose pose, VertexConsumer vc, float cx, float cz, float y0, float y1, float ux, float uz,
                                   float hl, float hw, int region, float r, float g, float b, float so, float to, int light) {
        float vx = -uz, vz = ux;
        float[][] p = {
                {cx - ux * hl - vx * hw, cz - uz * hl - vz * hw}, {cx + ux * hl - vx * hw, cz + uz * hl - vz * hw},
                {cx + ux * hl + vx * hw, cz + uz * hl + vz * hw}, {cx - ux * hl + vx * hw, cz - uz * hl + vz * hw}};
        float along = cx * ux + cz * uz + so;
        float sA = along - hl, sB = along + hl;
        float tA = 0.5F - hw + to, tB = 0.5F + hw + to;
        IncineratorRenderer.dqRaw(pose, vc, new float[]{p[0][0], y1, p[0][1]}, new float[]{p[1][0], y1, p[1][1]},
                new float[]{p[2][0], y1, p[2][1]}, new float[]{p[3][0], y1, p[3][1]},
                sA, sB, tA, tB, IncineratorRenderer.top(region), r, g, b, 1, 0, 1, 0, light);
        float[][] nrm = {{-vx, -vz}, {ux, uz}, {vx, vz}, {-ux, -uz}};
        float h = y1 - y0;
        float[] s0Arr = {sA, tA, sB, tB};
        float[] s1Arr = {sB, tB, sA, tA};
        float[] vBot = {tA - h, sB + h, tB + h, sA - h};
        float[] vTop = {tA, sB, tB, sA};
        for (int i = 0; i < 4; i++) {
            float[] a = p[i], bb = p[(i + 1) % 4];
            float sh = worldShade(nrm[i][0], 0, nrm[i][1]);
            IncineratorRenderer.dqRaw(pose, vc, new float[]{a[0], y0, a[1]}, new float[]{bb[0], y0, bb[1]}, new float[]{bb[0], y1, bb[1]},
                    new float[]{a[0], y1, a[1]}, s0Arr[i], s1Arr[i], vBot[i], vTop[i],
                    region, r * sh, g * sh, b * sh, 1, nrm[i][0], 0, nrm[i][1], light);
        }
    }

    /**
     * SR2 coop nest (fandom_SR2CoopDefault.jpg): a shallow woven straw bowl flaring outwards, a lighter rolled rim,
     * a darker hollow, and a ring of fallen red-brown leaves on the ground around it (local, origin on the ground at the
     * coop middle). 使用者 2026-12-10 GOAL G2：照 SR2 重做雞窩（原本是木樁圈＋兩顆蛋）。
     */
    private static void emitNest(PoseStack.Pose pose, VertexConsumer vc, int l) {
        for (int k = 0; k < 7; k++) {                                                        // leaf litter ring
            double ang = k * (Math.PI * 2 / 7) + 0.4;
            float d = 0.62F + (k % 3) * 0.10F;
            emitFlatRegionQuad(pose, vc, (float) Math.cos(ang) * d, 0.012F + k * 0.0015F, (float) Math.sin(ang) * d,
                    0.5F, (float) ang * 1.7F, R_LEAF, 1, 1, 1, 1, l);
        }
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 0, 0.40F, 0.52F, 0.14F, R_STRAW, 0.92F, 0.90F, 0.86F, l, false);   // bowl, flaring
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 0.14F, 0.56F, 0.52F, 0.08F, R_STRAW, 1.0F, 0.98F, 0.94F, l, false); // rolled rim
        IncineratorRenderer.disc(pose, vc, 0.22F, 0.52F, true, R_STRAW, 1.0F, l);                                         // rim top
        IncineratorRenderer.disc(pose, vc, 0.225F, 0.40F, true, R_STRAW, 0.80F, l);                                       // hollow (darker)
    }

    /**
     * Substrate-aware Spring Grass: organic feathered straw/turf bedding pads on non-grass floors + clustered swaying
     * meadow tufts with vertical root-to-tip hue-shifted gradients + delicate wildflowers.
     */
    private static void emitSpringGrass(PoseStack.Pose pose, VertexConsumer vc, RanchCache c, float animT) {
        int l = c.light()[0];
        // 1. Feathered organic straw/moss-soil bedding pads underneath clumps on non-grass floors (prevents jarring grass-on-sand look)
        float[] beds = c.beds();
        for (int i = 0; i < beds.length; i += 6) {
            int idx = i / 6;
            float bx = beds[i], by = beds[i + 1] + 0.012F + ((idx * 7) % 24) * 0.0018F, bz = beds[i + 2];
            float rad = beds[i + 3], ang = beds[i + 4];
            emitFlatRegionQuad(pose, vc, bx, by, bz, rad, ang, R_TURF_BED, 0.98F, 0.96F, 0.92F, 1.0F, l);
        }
        // 2. Clustered hue-shifted grass & golden oat blades + delicate wildflowers
        float[] g = c.grass();
        for (int i = 0; i < g.length; i += 6) {
            float x = g[i], y = g[i + 1] + 0.012F, z = g[i + 2], ph = g[i + 3];
            int kind = (int) g[i + 4];
            boolean onGrass = g[i + 5] > 0.5F;
            float sway = 0.042F * (float) Math.sin(animT * 1.55F + ph * 0.08F);
            float hgt = (kind == 2 ? 0.31F : 0.24F) + (ph % 5) * 0.028F;

            // Substrate-aware hue-shifted root -> tip gradient (Saint11 Color Relativity)
            float rBot, gBot, bBot, rTop, gTop, bTop;
            if (kind == 1) { // Warm golden oat / straw tuft
                rBot = 0.72F; gBot = 0.58F; bBot = 0.28F;
                rTop = 0.95F; gTop = 0.85F; bTop = 0.48F;
            } else if (!onGrass) { // Non-grass floor: desaturated warm olive-sage (blends naturally with sand/stone/wood!)
                rBot = 0.40F; gBot = 0.48F; bBot = 0.26F;
                rTop = 0.65F; gTop = 0.73F; bTop = 0.37F;
            } else { // Grass/soil floor: lush natural spring meadow green (cool-olive root -> sunlit warm yellow-green tip)
                rBot = 0.29F; gBot = 0.45F; bBot = 0.23F;
                rTop = 0.62F; gTop = 0.78F; bTop = 0.33F;
            }

            int blades = kind == 2 ? 3 : 5;
            for (int k = 0; k < blades; k++) {
                float a = (float) Math.toRadians(ph + k * 73), cx = (float) Math.cos(a), cz = (float) Math.sin(a);
                float bh = hgt * (0.68F + 0.34F * ((k * 7 + (int) ph) % 4) / 3.0F);
                float bw = kind == 1 ? 0.032F : 0.038F;
                float tx = -cz * bw, tz = cx * bw;
                float lean = kind == 2 ? 0.055F : (0.14F + (k % 2) * 0.06F);
                float topX = x + cx * lean + sway, topZ = z + cz * lean + sway;
                float sh = k % 2 == 0 ? 1.0F : 0.88F;
                emitGradientBlade(pose, vc,
                        x - tx, y, z - tz, x + tx, z + tz,
                        topX - tx * 0.16F, y + bh, topZ - tz * 0.16F, topX + tx * 0.16F, topZ + tz * 0.16F,
                        rBot * sh, gBot * sh, bBot * sh, rTop * sh, gTop * sh, bTop * sh,
                        cz, 0.45F, -cx, l);
            }
            if (kind == 2) {   // Delicate meadow wildflower (alternates warm coral-pink & cream-buttercup)
                float fx = x + sway, fz = z + sway, fy = y + hgt * 0.96F;
                boolean cream = ((int) ph % 2) == 0;
                float pr = cream ? 0.98F : 0.95F, pg = cream ? 0.93F : 0.56F, pb = cream ? 0.76F : 0.72F;
                rbox(pose, vc, fx - 0.075F, fy, fz - 0.028F, fx + 0.075F, fy + 0.032F, fz + 0.028F, R_WHITE, pr, pg, pb, l);
                rbox(pose, vc, fx - 0.028F, fy, fz - 0.075F, fx + 0.028F, fy + 0.032F, fz + 0.075F, R_WHITE, pr, pg, pb, l);
                rbox(pose, vc, fx - 0.026F, fy + 0.008F, fz - 0.026F, fx + 0.026F, fy + 0.044F, fz + 0.026F, R_WHITE, 0.99F, 0.86F, 0.34F, l);
            }
        }
    }

    /**
     * SR2 Vitamizer (fandom_CoopFullUpgradesSR2.jpg, front-left): a tall blue tank with two dark straps on a dark
     * plinth and white foot, a white collar and rounded white cap with a lime light ring, and a lime window strip.
     * 使用者 2026-12-10 GOAL G2：原本是白色雙膠囊＋圓盤，改成 SR2 的藍色綁帶儲槽。
     */
    private static void emitVitamizer(PoseStack.Pose pose, VertexConsumer vc, int l, float yaw) {
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 0, 0.38F, 0.36F, 0.10F, R_WHITE, 0.97F, 0.98F, 1.0F, l, false);  // white foot
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 0.10F, 0.30F, 0.30F, 0.14F, R_NAVY, 1, 1, 1, l, false);          // dark plinth
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 0.24F, 0.28F, 0.28F, 1.38F, R_BLUE, 1, 1, 1, l, false);          // tank
        for (float sy : new float[]{0.58F, 1.08F}) {                                                                   // straps
            IncineratorRenderer.cylinderAt(pose, vc, 0, 0, sy, 0.295F, 0.295F, 0.09F, R_NAVY, 1, 1, 1, l, false);
        }
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 1.62F, 0.31F, 0.31F, 0.08F, R_WHITE, 0.97F, 0.98F, 1.0F, l, false); // collar
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 1.76F, 0.29F, 0.29F, 0.06F, R_WHITE, 0.97F, 0.98F, 1.0F, l, false); // cap rim
        IncineratorRenderer.domeAt(pose, vc, 0, 0, 1.82F, 0.29F, R_WHITE, l);
    }

    private static void emitVitamizerGlow(PoseStack.Pose pose, VertexConsumer vc, float animT) {
        float p = 0.85F + 0.15F * (float) Math.sin(animT * 2.5F);
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 1.70F, 0.302F, 0.302F, 0.06F, R_LAMP, 0.80F * p, 1.0F * p, 0.42F * p, FULL_BRIGHT, false);
        for (int f = -1; f <= 1; f += 2) {                                                                             // window strip, front and back
            fquad(pose, vc, -0.05F, 0.05F, 0.70F, 1.02F, f * 0.287F, R_LAMP, 0.80F * p, 1.0F * p, 0.42F * p, 1, f, FULL_BRIGHT);
        }
    }

    /**
     * SR2 Elder Collector (fandom_CoopFullUpgradesSR2.jpg, back-left): two white pillars with rounded tops framing a
     * blue-rimmed screen (the chicken TV), a white top bar, and a round lens below with a spinning lime glow.
     * 使用者 2026-12-10 GOAL G2：拿掉頂上的圓頂，下方方形風扇改成圓形鏡頭，每面依世界法線打光。
     */
    private static void emitElderCollector(PoseStack.Pose pose, VertexConsumer vc, int l, float yaw) {
        sbox(pose, vc, -0.40F, 0, -0.22F, 0.40F, 1.50F, 0.08F, R_WHITE, 0.86F, 0.88F, 0.92F, yaw, l);                  // back panel
        for (int s = -1; s <= 1; s += 2) {                                                                              // side pillars
            float x0 = s < 0 ? -0.58F : 0.38F, x1 = s < 0 ? -0.38F : 0.58F;
            sbox(pose, vc, x0, 0, -0.24F, x1, 1.62F, 0.22F, R_WHITE, 1, 1, 1, yaw, l);
            IncineratorRenderer.cylinderAt(pose, vc, (x0 + x1) * 0.5F, -0.01F, 1.62F, 0.10F, 0.10F, 0.04F, R_WHITE, 1, 1, 1, l, false);
            IncineratorRenderer.domeAt(pose, vc, (x0 + x1) * 0.5F, -0.01F, 1.66F, 0.10F, R_WHITE, l);
        }
        sbox(pose, vc, -0.40F, 1.42F, -0.18F, 0.40F, 1.56F, 0.12F, R_WHITE, 1, 1, 1, yaw, l);                         // top bar
        sbox(pose, vc, -0.42F, 0.60F, 0.08F, 0.42F, 1.40F, 0.17F, R_BLUE, 1, 1, 1, yaw, l);                            // screen frame
        zDisc(pose, vc, 0, 0.31F, 0.09F, 0.21F, top(R_WHITE), 1.0F, l);                                                // lens ring
        zDisc(pose, vc, 0, 0.31F, 0.10F, 0.15F, top(R_NAVY), 1.0F, l);                                                 // lens
    }

    /** Flat 12-gon facing +Z at depth z (centre cx, cy), UV planar in blocks. */
    private static void zDisc(PoseStack.Pose pose, VertexConsumer vc, float cx, float cy, float z, float rad, int region, float tint, int l) {
        int n = 12;
        for (int k = 0; k < n; k++) {
            double a0 = k * 2 * Math.PI / n, a1 = (k + 1) * 2 * Math.PI / n;
            float x0 = cx + rad * (float) Math.cos(a0), y0 = cy + rad * (float) Math.sin(a0);
            float x1 = cx + rad * (float) Math.cos(a1), y1 = cy + rad * (float) Math.sin(a1);
            IncineratorRenderer.dqRaw(pose, vc, v(cx, cy, z), v(x0, y0, z), v(x1, y1, z), v(cx, cy, z),
                    0.5F, 0.5F + rad, 0.5F, 0.5F + rad, region, tint, tint, tint, 1, 0, 0, 1, l);
        }
    }

    private static void emitElderCollectorGlow(PoseStack.Pose pose, VertexConsumer vc, int stored, float animT) {
        float spin = animT * 3.0F;
        for (int k = 0; k < 3; k++) {                                                                                  // spinning lime vanes in the lens
            double a = spin + k * (Math.PI * 2 / 3);
            float c = (float) Math.cos(a), s = (float) Math.sin(a), w = 0.025F, r0 = 0.03F, r1 = 0.13F;
            float px = -s * w, py = c * w;
            IncineratorRenderer.dqRaw(pose, vc, v(c * r0 - px, 0.31F + s * r0 - py, 0.105F), v(c * r1 - px, 0.31F + s * r1 - py, 0.105F),
                    v(c * r1 + px, 0.31F + s * r1 + py, 0.105F), v(c * r0 + px, 0.31F + s * r0 + py, 0.105F),
                    0.4F, 0.5F, 0.4F, 0.5F, R_LAMP, 0.62F, 1.0F, 0.35F, 1, 0, 0, 1, FULL_BRIGHT);
        }
        for (int s = -1; s <= 1; s += 2) {                                                                             // lime strips on the pillars
            float cx = s * 0.48F;
            fquad(pose, vc, cx - 0.03F, cx + 0.03F, 0.20F, 1.40F, 0.225F, R_LAMP, 0.80F, 1.0F, 0.42F, 1, 1, FULL_BRIGHT);
        }
        for (int k = 0; k < 4; k++) {                                                                                  // one lamp per stored elder
            float lx = -0.27F + k * 0.18F;
            boolean on = k < stored;
            fquad(pose, vc, lx - 0.05F, lx + 0.05F, 1.45F, 1.52F, 0.125F, R_LAMP, on ? 1 : 0.46F, on ? 1 : 0.52F, on ? 1 : 0.62F, 1, 1, FULL_BRIGHT);
        }
    }

    /** The animated TV picture (one 16x16 frame of the strip), square, inside the blue frame. */
    private static void emitElderTv(PoseStack.Pose pose, VertexConsumer vc, int frame) {
        float vTop = (float) frame / TV_FRAMES, vBot = (float) (frame + 1) / TV_FRAMES;
        float x0 = -0.36F, x1 = 0.36F, y0 = 0.64F, y1 = 1.36F, z = 0.175F;
        IncineratorRenderer.quad(pose, vc, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, 0, vBot, 1, vTop, 1, 1, 1, 1, 0, 0, 1, FULL_BRIGHT);
    }

    private static final net.minecraft.core.BlockPos.MutableBlockPos CHECK_POS = new net.minecraft.core.BlockPos.MutableBlockPos();

    /** Returns true if the player has placed a non-air, non-water block at (x, y, z) so default pond decor yields cleanly. */
    private static boolean hasPlayerBlock(net.minecraft.client.multiplayer.ClientLevel level, double x, double y, double z) {
        CHECK_POS.set(net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(y), net.minecraft.util.Mth.floor(z));
        var st = level.getBlockState(CHECK_POS);
        return !st.isAir() && !st.is(net.minecraft.world.level.block.Blocks.WATER);
    }

    /**
     * SR2 pond rim using Vanilla Cobblestone (1:1 seamless with player-placed cobblestone/mossy cobblestone)
     * plus sleek white outer curb & corner pads. Automatically yields any rim stone where the player places blocks!
     */
    private static void emitPondRim(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.client.multiplayer.ClientLevel level,
                                    CorralZoneSavedData.CorralZone zone, List<CorralZoneSavedData.Vertex2D> pts, double[] ys, int[] li,
                                    boolean collector) {
        int n = pts.size();
        for (int i = 0; i < n; i++) {
            var a = pts.get(i);
            var b = pts.get((i + 1) % n);
            float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
            float ex = (float) (b.x() - a.x()), ez = (float) (b.z() - a.z());
            float len = (float) Math.max(1e-4, Math.hypot(ex, ez));
            float ux = ex / len, uz = ez / len;
            float inSign = ((-uz) * (float) (zone.midX() - a.x()) + ux * (float) (zone.midZ() - a.z())) >= 0 ? 1.0F : -1.0F;
            float midX = (float) (a.x() + b.x()) * 0.5F, midZ = (float) (a.z() + b.z()) * 0.5F;
            float midY = (ya + yb) * 0.5F;

            // Sleek SR2 white ranch outer curb grounding the pond stones cleanly onto any floor
            obox(pose, vc, midX - (-uz) * inSign * 0.12F, midZ - ux * inSign * 0.12F,
                    midY - 0.14F, midY + 0.13F, ux, uz, len * 0.5F + 0.10F, 0.26F, R_WHITE, 0.96F, li[i]);

            // Vanilla cobblestone river stones overlapping inward over the water edge (auto-yields to player blocks!)
            int segs = Math.max(2, Math.round(len / 0.64F));
            for (int j = 0; j < segs; j++) {
                float t = (j + 0.5F) / segs;
                int h = Math.floorMod(i * 31 + j * 17 + zone.id().hashCode(), 97);
                float off = inSign * (0.24F + ((h % 5) - 2) * 0.025F);
                float cx = (float) a.x() + ex * t + (-uz) * off, cz = (float) a.z() + ez * t + ux * off;
                float y = ya + (yb - ya) * t;
                if (hasPlayerBlock(level, cx, y + 0.15F, cz)) continue;
                float top = y + 0.27F + (h % 4) * 0.055F;
                slab(pose, vc, cx, cz, y - 0.20F, top, ux, uz, len / segs * 0.52F + 0.05F, 0.32F + (h % 3) * 0.03F,
                        h, 0.94F + (h % 3) * 0.03F, li[i]);
            }

            // Corner SR2 white rounded anchor pad + two-tier slate boulder (auto-yields if player decorates corner!)
            float ax = (float) a.x(), az = (float) a.z();
            IncineratorRenderer.cylinderAt(pose, vc, ax - (-uz) * inSign * 0.16F, az - ux * inSign * 0.16F,
                    ya - 0.12F, 0.46F, 0.40F, 0.18F, R_WHITE, 0.96F, 0.97F, 1.0F, li[i], false);
            // SR2: a small blue dome on each white corner foot, out past the corner (bisector of the two edges' outward normals)
            var pv = pts.get((i - 1 + n) % n);
            float pex = (float) (a.x() - pv.x()), pez = (float) (a.z() - pv.z());
            float plen = (float) Math.max(1e-4, Math.hypot(pex, pez));
            float pux = pex / plen, puz = pez / plen;
            float pSign = ((-puz) * (float) (zone.midX() - pv.x()) + pux * (float) (zone.midZ() - pv.z())) >= 0 ? 1.0F : -1.0F;
            float ox = -((-uz) * inSign + (-puz) * pSign), oz = -(ux * inSign + pux * pSign);
            float olen = (float) Math.max(1e-4, Math.hypot(ox, oz));
            float px = ax + ox / olen * 0.36F, pz = az + oz / olen * 0.36F;
            if (collector) {
                // SR2 pond + Plort Collector (fandom_SR2PondPlortCollector.jpg): a blue corner pillar with white collar
                // and rounded white cap; its lime light strips are drawn unlit in emitPondPillarGlow
                IncineratorRenderer.cylinderAt(pose, vc, px, pz, ya + 0.04F, 0.20F, 0.19F, 0.12F, R_WHITE, 0.97F, 0.98F, 1.0F, li[i], false);
                IncineratorRenderer.cylinderAt(pose, vc, px, pz, ya + 0.16F, 0.15F, 0.15F, POND_PILLAR_H - 0.24F, R_BLUE, 1, 1, 1, li[i], false);
                IncineratorRenderer.cylinderAt(pose, vc, px, pz, ya + POND_PILLAR_H - 0.08F, 0.18F, 0.18F, 0.08F, R_WHITE, 0.97F, 0.98F, 1.0F, li[i], false);
                IncineratorRenderer.domeAt(pose, vc, px, pz, ya + POND_PILLAR_H, 0.17F, R_WHITE, li[i]);
            } else {
                IncineratorRenderer.domeAt(pose, vc, px, pz, ya + 0.06F, 0.12F, R_BLUE, li[i]);
            }
            if (!hasPlayerBlock(level, ax + (-uz) * inSign * 0.12F, ya + 0.15F, az + ux * inSign * 0.12F)) {
                int hc = Math.floorMod(i * 13 + zone.id().hashCode(), 97);
                slab(pose, vc, ax + (-uz) * inSign * 0.12F, az + ux * inSign * 0.12F,
                        ya - 0.20F, ya + 0.42F, 0.7071F, 0.7071F, 0.36F, 0.36F, hc, 0.99F, li[i]);
                slab(pose, vc, ax + (-uz) * inSign * 0.16F, az + ux * inSign * 0.16F,
                        ya + 0.38F, ya + 0.54F, 0.3827F, 0.9239F, 0.22F, 0.20F, hc + 1, 0.99F, li[i]);
            }
        }
    }

    /** Height of the pond corner pillars shown with a Plort Collector (above the corner's ground). */
    private static final float POND_PILLAR_H = 1.30F;

    /** Corner pillar position of pond corner i: out past the corner on the bisector of the two edges' outward normals. */
    static float[] pondPillarAt(CorralZoneSavedData.CorralZone zone, List<CorralZoneSavedData.Vertex2D> pts, int i) {
        int n = pts.size();
        var a = pts.get(i);
        var b = pts.get((i + 1) % n);
        var pv = pts.get((i - 1 + n) % n);
        float ux, uz, pux, puz;
        float len = (float) Math.max(1e-4, Math.hypot(b.x() - a.x(), b.z() - a.z()));
        ux = (float) (b.x() - a.x()) / len; uz = (float) (b.z() - a.z()) / len;
        float plen = (float) Math.max(1e-4, Math.hypot(a.x() - pv.x(), a.z() - pv.z()));
        pux = (float) (a.x() - pv.x()) / plen; puz = (float) (a.z() - pv.z()) / plen;
        float inSign = ((-uz) * (float) (zone.midX() - a.x()) + ux * (float) (zone.midZ() - a.z())) >= 0 ? 1.0F : -1.0F;
        float pSign = ((-puz) * (float) (zone.midX() - pv.x()) + pux * (float) (zone.midZ() - pv.z())) >= 0 ? 1.0F : -1.0F;
        float ox = -((-uz) * inSign + (-puz) * pSign), oz = -(ux * inSign + pux * pSign);
        float olen = (float) Math.max(1e-4, Math.hypot(ox, oz));
        return new float[]{(float) a.x() + ox / olen * 0.36F, (float) a.z() + oz / olen * 0.36F, ox / olen, oz / olen};
    }

    /** The pond pillars' lime light strips (unlit, like the incinerator's collector rods): one on the outer and one on the inner face. */
    private static void emitPondPillarGlow(PoseStack.Pose pose, VertexConsumer vc, CorralZoneSavedData.CorralZone zone,
                                           List<CorralZoneSavedData.Vertex2D> pts, double[] ys) {
        for (int i = 0; i < pts.size(); i++) {
            float[] p = pondPillarAt(zone, pts, i);
            float ya = (float) ys[i];
            float y0 = ya + 0.42F, y1 = ya + POND_PILLAR_H - 0.16F;
            for (int side = -1; side <= 1; side += 2) {
                float nx = p[2] * side, nz = p[3] * side;
                float fx = p[0] + nx * 0.155F, fz = p[1] + nz * 0.155F;
                float tx = -nz * 0.045F, tz = nx * 0.045F;
                for (int w = -1; w <= 1; w += 2) {
                    float sw = 0.09F, s0 = IncineratorRenderer.centred(sw);
                    IncineratorRenderer.dqRaw(pose, vc, new float[]{fx - tx, y0, fz - tz}, new float[]{fx + tx, y0, fz + tz},
                            new float[]{fx + tx, y1, fz + tz}, new float[]{fx - tx, y1, fz - tz}, s0, s0 + sw, y0, y1,
                            IncineratorRenderer.LIME, 1.0F, 1.0F, 1.0F, 1.0F, nx * w, 0, nz * w, FULL_BRIGHT);
                }
            }
        }
    }

    /** SR2 pond interior details: submerged smiling slime stone medallion + floating lily pads (auto-yields to player decor!). */
    private static void emitPondInterior(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.client.multiplayer.ClientLevel level,
                                         CorralZoneSavedData.CorralZone zone, RanchCache c, float animT) {
        int l = c.light()[0];
        float mx = (float) zone.midX(), mz = (float) zone.midZ();
        float floorY = (float) zone.baseY() - 0.96F;
        // Only draw default center stone medallion if the player hasn't placed their own centerpiece block there
        if (!hasPlayerBlock(level, mx, zone.baseY() - 0.5F, mz)) {
            IncineratorRenderer.cylinderAt(pose, vc, mx, mz, floorY, 0.92F, 0.84F, 0.22F, R_STONE, 0.88F, 0.92F, 0.96F, l, false);
            emitFlatRegionQuad(pose, vc, mx, floorY + 0.228F, mz, 0.82F, (float) Math.PI, R_POND_SLIME_STONE, 0.90F, 0.94F, 0.98F, 1.0F, l);
        }

        // Floating lily pads bobbing gently on top of the water surface (auto-yields if player places lily pads/sea pickles/etc.)
        float[] pads = c.beds();
        for (int i = 0; i < pads.length; i += 6) {
            float lx = pads[i], ly = pads[i + 1], lz = pads[i + 2];
            if (hasPlayerBlock(level, lx, zone.baseY() - 0.5F, lz) || hasPlayerBlock(level, lx, zone.baseY() + 0.1F, lz)) continue;
            float rad = pads[i + 3], ang = pads[i + 4], ph = pads[i + 5];
            float bob = 0.008F * (float) Math.sin(animT * 1.8F + ph * 0.1F);
            emitFlatRegionQuad(pose, vc, lx, ly + bob, lz, rad, ang, R_LILYPAD, 0.98F, 1.0F, 0.96F, 1.0F, l);
        }
    }

    /** Subtle translucent coastal aqua shimmer above the pond rim (replaces green-topped corral glass). */
    private static void emitPondShimmerWall(PoseStack.Pose pose, VertexConsumer vc, float x0, float z0, float x1, float z1,
                                            float y0a, float y0b, float y1a, float y1b, int light, boolean lime) {
        // with a Plort Collector the barrier turns SR2's green laser tint (like the corral's laser walls)
        float br = lime ? 0.62F : 0.50F, bg = lime ? 1.00F : 0.88F, bb = lime ? 0.52F : 0.98F, ba = lime ? 0.30F : 0.22F;
        float tr = lime ? 0.80F : 0.72F, tg = lime ? 1.00F : 0.96F, tb = lime ? 0.70F : 1.00F;
        float u0 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.25F;
        float u1 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.75F;
        float v0 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.25F;
        float v1 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.75F;
        for (int side = -1; side <= 1; side += 2) {
            float ax = side > 0 ? x0 : x1, az = side > 0 ? z0 : z1, ay0 = side > 0 ? y0a : y0b, ay1 = side > 0 ? y1a : y1b;
            float bx = side > 0 ? x1 : x0, bz = side > 0 ? z1 : z0, by0 = side > 0 ? y0b : y0a, by1 = side > 0 ? y1b : y1a;
            vc.addVertex(pose, ax, ay0, az).setColor(br, bg, bb, ba).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, bx, by0, bz).setColor(br, bg, bb, ba).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, bx, by1, bz).setColor(tr, tg, tb, 0.08F).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, ax, ay1, az).setColor(tr, tg, tb, 0.08F).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        }
    }

    /**
     * SR2 pond pump (local, +Z faces into the water): a blue drum lying along the rim on a white plate with white
     * cradles, end caps and hoops, vent slits on the outer side, and two dark pipes over the stones into the water.
     * 使用者 2026-12-10 池塘照 SR2 重做：原本直立的方盒改成橫躺圓筒（fandom_SR2PondDefault.jpg）。
     * 「幫浦的材質面也記得檢查連續性」→ the drum is a real 12-sided cylinder whose texture runs continuously around it
     * (seam underneath, on the cradles) and along it; every face is shaded from its world normal (yaw = the device's turn).
     */
    private static void emitPondPump(PoseStack.Pose pose, VertexConsumer vc, int l, float yaw) {
        float cy = 0.36F, cz = -0.04F, rad = 0.24F;
        sbox(pose, vc, -0.58F, 0.0F, -0.32F, 0.58F, 0.10F, 0.22F, R_WHITE, 0.97F, 0.98F, 1.0F, yaw, l);          // base plate
        for (int s = -1; s <= 1; s += 2) {                                                                       // cradles
            float cx = s * 0.30F;
            sbox(pose, vc, cx - 0.07F, 0.10F, -0.24F, cx + 0.07F, 0.20F, 0.16F, R_WHITE, 1, 1, 1, yaw, l);
        }
        xCylinder(pose, vc, -0.44F, 0.44F, cy, cz, rad, R_PUMP_DRUM, 1, 1, 1, yaw, l, true);                      // drum
        for (int s = -1; s <= 1; s += 2) {
            float x0 = s < 0 ? -0.52F : 0.44F, x1 = s < 0 ? -0.44F : 0.52F;
            xCylinder(pose, vc, x0, x1, cy, cz, rad + 0.02F, top(R_WHITE), 0.97F, 0.98F, 1.0F, yaw, l, true);      // end caps
            float hx = s * 0.30F;
            xCylinder(pose, vc, hx - 0.035F, hx + 0.035F, cy, cz, rad + 0.012F, top(R_WHITE), 1, 1, 1, yaw, l, false); // hoops
        }
        for (int k = 0; k < 4; k++) {                                                                            // vent slits (outer side)
            float sx = -0.20F + k * 0.08F;
            sbox(pose, vc, sx - 0.02F, 0.28F, -0.29F, sx + 0.02F, 0.44F, -0.26F, R_NAVY, 1, 1, 1, yaw, l);
        }
        for (int s = -1; s <= 1; s += 2) {                                                                       // pipes over the rim
            float px = s * 0.14F;
            sbox(pose, vc, px - 0.055F, 0.54F, -0.04F, px + 0.055F, 0.65F, 1.12F, R_NAVY, 1, 1, 1, yaw, l);
            sbox(pose, vc, px - 0.055F, -0.16F, 1.01F, px + 0.055F, 0.54F, 1.12F, R_NAVY, 1, 1, 1, yaw, l);
        }
        sbox(pose, vc, 0.24F, 0.58F, -0.12F, 0.34F, 0.64F, -0.02F, R_WHITE, 1, 1, 1, yaw, l);                    // valve cap on top
    }

    private static int top(int region) { return IncineratorRenderer.top(region); }

    /** Turn a local normal by the device yaw (Matrix4f.rotateY) and shade it like a vanilla face. */
    private static float yawShade(float nx, float ny, float nz, float yaw) {
        float c = (float) Math.cos(yaw), s = (float) Math.sin(yaw);
        return worldShade(nx * c + nz * s, ny, -nx * s + nz * c);
    }

    /** {@link IncineratorRenderer#box} (same world-aligned UV) with every face shaded from its turned normal. */
    private static void sbox(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                             int region, float r, float g, float b, float yaw, int l) {
        int tr = top(region);
        float sh;
        IncineratorRenderer.dqRaw(pose, vc, v(x0, y1, z1), v(x1, y1, z1), v(x1, y1, z0), v(x0, y1, z0), x0, x1, -z1, -z0, tr, r, g, b, 1, 0, 1, 0, l);
        sh = yawShade(0, 0, -1, yaw);
        IncineratorRenderer.dqRaw(pose, vc, v(x1, y0, z0), v(x0, y0, z0), v(x0, y1, z0), v(x1, y1, z0), x1, x0, y0, y1, region, r * sh, g * sh, b * sh, 1, 0, 0, -1, l);
        sh = yawShade(0, 0, 1, yaw);
        IncineratorRenderer.dqRaw(pose, vc, v(x0, y0, z1), v(x1, y0, z1), v(x1, y1, z1), v(x0, y1, z1), x0, x1, y0, y1, region, r * sh, g * sh, b * sh, 1, 0, 0, 1, l);
        sh = yawShade(-1, 0, 0, yaw);
        IncineratorRenderer.dqRaw(pose, vc, v(x0, y0, z0), v(x0, y0, z1), v(x0, y1, z1), v(x0, y1, z0), z0, z1, y0, y1, region, r * sh, g * sh, b * sh, 1, -1, 0, 0, l);
        sh = yawShade(1, 0, 0, yaw);
        IncineratorRenderer.dqRaw(pose, vc, v(x1, y0, z1), v(x1, y0, z0), v(x1, y1, z0), v(x1, y1, z1), z1, z0, y0, y1, region, r * sh, g * sh, b * sh, 1, 1, 0, 0, l);
    }

    private static float[] v(float x, float y, float z) { return new float[]{x, y, z}; }

    /**
     * Cylinder lying along local X (12 facets). u runs along the axis (x in blocks) and v around it as arc length
     * from the bottom, so the texture is continuous across every facet edge; the only seam sits underneath. Optional
     * flat 12-gon ends. Each facet is shaded from its turned normal.
     */
    private static void xCylinder(PoseStack.Pose pose, VertexConsumer vc, float x0, float x1, float cy, float cz, float rad,
                                  int region, float r, float g, float b, float yaw, int l, boolean ends) {
        int n = 12;
        for (int k = 0; k < n; k++) {
            double a0 = k * 2 * Math.PI / n, a1 = (k + 1) * 2 * Math.PI / n, am = (a0 + a1) * 0.5;
            float y0 = cy - rad * (float) Math.cos(a0), z0 = cz + rad * (float) Math.sin(a0);
            float y1 = cy - rad * (float) Math.cos(a1), z1 = cz + rad * (float) Math.sin(a1);
            float ny = -(float) Math.cos(am), nz = (float) Math.sin(am);
            float sh = yawShade(0, ny, nz, yaw);
            IncineratorRenderer.dqRaw(pose, vc, v(x0, y0, z0), v(x1, y0, z0), v(x1, y1, z1), v(x0, y1, z1),
                    x0, x1, rad * (float) a0, rad * (float) a1, region, r * sh, g * sh, b * sh, 1, 0, ny, nz, l);
            if (ends) {
                for (int e = 0; e < 2; e++) {
                    float x = e == 0 ? x0 : x1, nx = e == 0 ? -1 : 1, she = yawShade(nx, 0, 0, yaw);
                    IncineratorRenderer.dqRaw(pose, vc, v(x, cy, cz), v(x, y0, z0), v(x, y1, z1), v(x, cy, cz),
                            0, rad, 0, rad, region, r * she, g * she, b * she, 1, nx, 0, 0, l);
                }
            }
        }
    }

    /** Subtle low-profile corner pins + ground-hugging border strip used in Minimal Decor Mode across all corral types. */
    private static void emitMinimalBoundaryMarkers(PoseStack.Pose pose, VertexConsumer vc,
                                                   List<CorralZoneSavedData.Vertex2D> pts, double[] ys, int[] li) {
        int n = pts.size();
        for (int i = 0; i < n; i++) {
            var a = pts.get(i);
            var b = pts.get((i + 1) % n);
            float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
            float ax = (float) a.x(), az = (float) a.z();
            float bx = (float) b.x(), bz = (float) b.z();
            // Sleek low-profile corner pin (only 0.14 blocks tall)
            rbox(pose, vc, ax - 0.08F, ya, az - 0.08F, ax + 0.08F, ya + 0.08F, az + 0.08F, R_WHITE, 0.90F, 0.92F, 0.96F, li[i]);
            rbox(pose, vc, ax - 0.05F, ya + 0.08F, az - 0.05F, ax + 0.05F, ya + 0.14F, az + 0.05F, R_BLUE, 0.85F, 0.92F, 1.0F, li[i]);
            // Razor-thin ground-hugging perimeter border strip between corners
            float ex = bx - ax, ez = bz - az;
            float len = (float) Math.max(1e-4, Math.hypot(ex, ez));
            float ux = ex / len, uz = ez / len;
            obox(pose, vc, (ax + bx) * 0.5F, (az + bz) * 0.5F, (ya + yb) * 0.5F + 0.004F, (ya + yb) * 0.5F + 0.032F,
                    ux, uz, len * 0.5F, 0.025F, R_WHITE, 0.88F, li[i]);
        }
    }

    private CorralZoneRenderer() {}
}
