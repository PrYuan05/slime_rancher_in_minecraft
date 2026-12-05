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
    private static final Identifier TEX_ASH_FRINGE = McSlimeMod.id("textures/block/ash_fringe.png");
    private static final Identifier TEX_GLASS = McSlimeMod.id("textures/block/barrier_glass.png");
    /** Ranch buildings atlas (4x2 like the incinerator atlas): WHITE, BLUE, LAMP, WOOD / STRAW, STONE, SCREEN, NAVY. */
    static final Identifier RANCH_ATLAS = McSlimeMod.id("textures/block/ranch_atlas.png");
    /** Elder Collector TV: 8 frames of 16x16 stacked vertically (hen pecks, lays an egg, ticker scrolls, scan band rolls). */
    static final Identifier RANCH_TV = McSlimeMod.id("textures/block/ranch_tv.png");
    static final int TV_FRAMES = 8;
    static final int R_WHITE = 0, R_BLUE = 1, R_LAMP = 2, R_WOOD = 3, R_STRAW = 4, R_STONE = 5, R_SCREEN = 6, R_NAVY = 7;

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
                if (zone.incinerator() || zone.pond()) continue;   // incinerator spaces get SR2 capsule posts (pass 2b), ponds a stone rim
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
                if (zone.incinerator() || zone.pond()) continue;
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

        // 2b. Incinerator space (SR2 look): glowing ember floor, chunky white/blue curbs with warning plates
        if (zones.stream().anyMatch(CorralZoneSavedData.CorralZone::incinerator)) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.incinerator()) continue;
                    List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                    double[] ys = heights.get(zone);
                    int n = pts.size();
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
                        {
                            java.util.List<float[]> sgs = stepWall(level, a.x(), a.z(), b.x(), b.z(), ya, yb);
                            for (int q = 0; q < sgs.size(); q++) {
                                float[] sg = sgs.get(q);
                                emitIncineratorCurb(pose, vc, sg[0], sg[1], sg[2], sg[3], sg[4], sg[4], i);
                                if (q + 1 < sgs.size() && sgs.get(q + 1)[4] != sg[4])   // height change: close it with a vertical riser
                                    emitCurbRiser(pose, vc, sg[2], sg[3], sg[2] - sg[0], sg[3] - sg[1], Math.min(sg[4], sgs.get(q + 1)[4]), Math.max(sg[4], sgs.get(q + 1)[4]));
                            }
                        }
                    }
                    net.minecraft.core.BlockPos ashAt = incineratorCenter(level, zone);
                    var ashBe = ashAt != null && level.getBlockEntity(ashAt) instanceof com.pryuan.mcslime.block.IncineratorBlockEntity ib ? ib : null;
                    emitEmberFloor(pose, vc, level, zone, ashBe);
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
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(IncineratorRenderer.ATLAS), (pose, vc) -> IncineratorRenderer.emitBody(pose, vc, cl));
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(IncineratorRenderer.ATLAS), (pose, vc) -> IncineratorRenderer.emitHalo(pose, vc, animT));
            poseStack.popPose();
        }

        // 2c. Plort Collector in an incinerator space: glowing lime light rods on every post (unlit, like SR2)
        if (zones.stream().anyMatch(z -> z.incinerator() && hasCollector(level, z))) {
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.incinerator() || !hasCollector(level, zone)) continue;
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
                if (zone.has(CorralZoneSavedData.CorralZone.SPRING_GRASS)) {
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitSpringGrass(pose, vc, c, animT));
                }
                if (zone.has(CorralZoneSavedData.CorralZone.VITAMIZER)) {
                    final int lv = c.light()[1];
                    pushDevice(poseStack, c, 1);
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitVitamizer(pose, vc, lv));
                    collector.submitCustomGeometry(poseStack, RenderTypes.eyes(RANCH_ATLAS), (pose, vc) -> emitVitamizerGlow(pose, vc, animT));
                    poseStack.popPose();
                }
                if (zone.has(CorralZoneSavedData.CorralZone.ELDER_COLLECTOR)) {
                    final int le = c.light()[2];
                    final int stored = zone.elderStored();
                    pushDevice(poseStack, c, 2);
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitElderCollector(pose, vc, le));
                    collector.submitCustomGeometry(poseStack, RenderTypes.eyes(RANCH_ATLAS), (pose, vc) -> emitElderCollectorGlow(pose, vc, stored, animT));
                    final int frame = Math.floorMod((int) (animT * 4.0F), TV_FRAMES);
                    collector.submitCustomGeometry(poseStack, RenderTypes.eyes(RANCH_TV), (pose, vc) -> emitElderTv(pose, vc, frame));
                    poseStack.popPose();
                }
            } else {
                List<CorralZoneSavedData.Vertex2D> pts = snappedPts.get(zone);
                double[] ys = heights.get(zone);
                int[] li = lights.get(zone);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitPondRim(pose, vc, zone, pts, ys, li));
                final int lp = c.light()[1];
                pushDevice(poseStack, c, 1);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitPondPump(pose, vc, lp));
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
                        emitAshFringe(pose, vc, level, zone, ib);
                }
            });
        }

        // 3. Translucent barrier_glass walls (arbitrary angle, sloped with the terrain)
        // entityTranslucentEmissive = translucent WITHOUT depth write: the glass must not hide the slimes'
        // translucent jelly shell and faces behind it (with depth write they vanished seen from outside)
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX_GLASS), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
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
                        } else if (zone.pond()) {   // pond: only a faint laser above the stone rim
                            emitGlassQuadTinted(pose, vc, sg[0], sg[1], sg[2], sg[3], y + 0.3F, y + 0.3F, top0, top1, 0.28F, wallLight, 0.70F, 0.88F, 1.0F);
                        } else {
                            emitGlassQuad(pose, vc, sg[0], sg[1], sg[2], sg[3], y - 1.0F, y - 1.0F, top0, top1, 0.5F, wallLight);
                        }
                    }
                }
                if (zone.airNet()) emitAirNet(pose, vc, zone, pts, ys, h + 0.05F);
                if (zone.solarShield()) emitSolarRoof(pose, vc, zone, pts, ys, h + 0.45F);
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
    private record EmberCache(java.util.List<EmberCell> cells, long at) {}
    private static final java.util.Map<String, EmberCache> EMBER_CACHE = new java.util.HashMap<>();

    /** The corral outline as a polygon (a circle becomes a 64-gon). */
    private static double[][] zoneOutline(CorralZoneSavedData.CorralZone zone) {
        if (zone.circle()) {
            double[][] o = new double[64][];
            for (int i = 0; i < 64; i++) o[i] = new double[]{zone.centerX() + zone.radius() * Math.cos(i * Math.PI / 32), zone.centerZ() + zone.radius() * Math.sin(i * Math.PI / 32)};
            return o;
        }
        double[][] o = new double[zone.vertices().size()][];
        for (int i = 0; i < o.length; i++) o[i] = new double[]{zone.vertices().get(i).x(), zone.vertices().get(i).z()};
        return o;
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
     * Ember floor: every part of the floor that lies inside the corral, cut exactly along the corral outline (so it never
     * pokes out past the curb and never leaves a bare strip beside it), at the ground height of each block (cached ~2 s).
     */
    private static void emitEmberFloor(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.world.level.BlockGetter level,
                                       CorralZoneSavedData.CorralZone zone, com.pryuan.mcslime.block.IncineratorBlockEntity ashBe) {
        long now = System.currentTimeMillis();
        EmberCache c = EMBER_CACHE.get(zone.id());
        if (c == null || now - c.at() > 2000L) {
            net.minecraft.world.phys.AABB bb = com.pryuan.mcslime.ranch.IncineratorSpace.bounds(zone);
            double[][] outline = zoneOutline(zone);
            java.util.List<EmberCell> cells = new ArrayList<>();
            for (int x = (int) Math.floor(bb.minX); x <= (int) Math.floor(bb.maxX); x++) {
                for (int z = (int) Math.floor(bb.minZ); z <= (int) Math.floor(bb.maxZ); z++) {
                    java.util.List<double[]> poly = clipToCell(outline, x, z);
                    if (poly.size() < 3) continue;
                    double area = 0;
                    for (int i = 0; i < poly.size(); i++) { double[] p = poly.get(i), q = poly.get((i + 1) % poly.size()); area += p[0] * q[1] - q[0] * p[1]; }
                    if (Math.abs(area) < 0.02) continue;
                    if (area > 0) java.util.Collections.reverse(poly);   // the quads below face up when the shoelace sum is negative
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
            c = new EmberCache(cells, now);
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
    private static void emitAshFringe(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.client.multiplayer.ClientLevel level,
                                      CorralZoneSavedData.CorralZone zone, com.pryuan.mcslime.block.IncineratorBlockEntity be) {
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
            if (!virt.contains(k)) continue;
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
                if (nb.y() < cell.y() - 0.01F) continue;   // a dirt face drops away below the pile here: its border stays plain
                float y = nbTop + 0.02F;
                // quad ax,az -> bx,bz, then pushed out into the lower cell by w
                float[][] q = {{ax, az, 0F, w}, {bx, bz, 1F, w}, {bx + dx * w, bz + dz * w, 1F, 0F}, {ax + dx * w, az + dz * w, 0F, 0F}};
                float area = 0;
                for (int j = 0; j < 4; j++) { float[] p0 = q[j], p1 = q[(j + 1) % 4]; area += p0[0] * p1[1] - p1[0] * p0[1]; }
                if (area > 0) { float[] t = q[0]; q[0] = q[3]; q[3] = t; t = q[1]; q[1] = q[2]; q[2] = t; }
                for (float[] p : q)
                    vc.addVertex(pose, p[0], y, p[1]).setColor(1f, 1f, 1f, 1f).setUv(p[2], p[3])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
                // and the ragged edge up the side of the pile, where the ash meets the ground / dirt below it
                float lo = Math.max(cell.y(), nbTop), hh = 0.25F;
                float fx = -dx * 0.0025F, fz = -dz * 0.0025F;   // just outside the skirt (which sits 0.005 inside the cell)
                for (int pass = 0; pass < 2; pass++) {
                    float[] A = pass == 0 ? new float[]{ax + fx, az + fz} : new float[]{bx + fx, bz + fz}, B = pass == 0 ? new float[]{bx + fx, bz + fz} : new float[]{ax + fx, az + fz};
                    float uA = pass == 0 ? 0F : 1F, uB = pass == 0 ? 1F : 0F;
                    float[][] v4 = {{A[0], lo - 0.06F, A[1], uA, 0F}, {B[0], lo - 0.06F, B[1], uB, 0F}, {B[0], lo - 0.06F + hh, B[1], uB, 0.25F}, {A[0], lo - 0.06F + hh, A[1], uA, 0.25F}};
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
            // a skirt down to the neighbour wherever it is lower (cell boundaries only; edges along the curb stay hidden under it)
            for (int i = 0; i < n; i++) {
                float ax = cell.pts()[i * 2], az = cell.pts()[i * 2 + 1], bx = cell.pts()[((i + 1) % n) * 2], bz = cell.pts()[((i + 1) % n) * 2 + 1];
                int dx = 0, dz = 0;
                float e = 0.002F;
                if (Math.abs(ax - cell.x()) < e && Math.abs(bx - cell.x()) < e) dx = -1;
                else if (Math.abs(ax - cell.x() - 1) < e && Math.abs(bx - cell.x() - 1) < e) dx = 1;
                else if (Math.abs(az - cell.z()) < e && Math.abs(bz - cell.z()) < e) dz = -1;
                else if (Math.abs(az - cell.z() - 1) < e && Math.abs(bz - cell.z() - 1) < e) dz = 1;
                else continue;
                long nk = cellKey(cx + dx, cz + dz);
                EmberCell nb = byKey.get(nk);
                if (nb == null) continue;   // beyond the corral: that edge is the curb
                float lo = Math.max(cell.y(), nb.y() + top.get(nk));
                if (y - lo < 0.003F) continue;
                float hgt = y - lo;
                float ix = -dx * 0.005F, iz = -dz * 0.005F;   // nudged into this cell: never coplanar with the block face beside it (that flickered)
                for (int pass = 0; pass < 2; pass++) {   // both windings, so it shows whichever way the buffer culls
                    float[] A = pass == 0 ? new float[]{ax + ix, az + iz} : new float[]{bx + ix, bz + iz}, Bp = pass == 0 ? new float[]{bx + ix, bz + iz} : new float[]{ax + ix, az + iz};
                    float[][] q = {{A[0], lo, A[1], su0, sv0 + Math.min(1F, hgt) * (sv1 - sv0)}, {Bp[0], lo, Bp[1], su1, sv0 + Math.min(1F, hgt) * (sv1 - sv0)}, {Bp[0], y, Bp[1], su1, sv0}, {A[0], y, A[1], su0, sv0}};
                    for (float[] p : q)
                        vc.addVertex(pose, p[0], p[1], p[2]).setColor(0.86f, 0.86f, 0.86f, 1f).setUv(p[3], p[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, dx, 0, dz);
                }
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
            int py = (int) Math.floor(ys[i]);
            int pz = (int) Math.floor(p.z());
            CorralZoneSavedData.Vertex2D snapped = p;
            double bestD2 = 1.44; // within 1.2 blocks horizontally
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    net.minecraft.core.BlockPos check = new net.minecraft.core.BlockPos(px + dx, py, pz + dz);
                    var st = level.getBlockState(check);
                    if (st.getBlock() instanceof com.pryuan.mcslime.block.DynamicZoneBlock dzb && dzb.isThreeBlockTower()) {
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

    /** Air Net upgrade: a light-blue rope grid (1-block mesh) spanning the wall tops, following the terrain. */
    private static void emitAirNet(PoseStack.Pose pose, VertexConsumer vc, CorralZoneSavedData.CorralZone zone,
                                   List<CorralZoneSavedData.Vertex2D> pts, double[] ys, float lift) {
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (CorralZoneSavedData.Vertex2D p : pts) {
            minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z()); maxZ = Math.max(maxZ, p.z());
        }
        float w = 0.05F;
        for (double gx = Math.ceil(minX); gx <= maxX; gx += 1.0) {
            for (double gz = Math.floor(minZ); gz < maxZ; gz += 0.5) {
                if (CorralZoneSavedData.isInsideHorizontally(zone, gx, gz) && CorralZoneSavedData.isInsideHorizontally(zone, gx, gz + 0.5)) {
                    float y0 = (float) CorralZoneSavedData.baseAt(zone, ys, gx, gz) + lift;
                    float y1 = (float) CorralZoneSavedData.baseAt(zone, ys, gx, gz + 0.5) + lift;
                    quad(pose, vc, (float) gx - w, y0, (float) gz, (float) gx + w, y0, (float) gz, (float) gx + w, y1, (float) gz + 0.5F,
                            (float) gx - w, y1, (float) gz + 0.5F, 0, 1, 1, 0, 0.75F, 0.92F, 1.0F, 0.75F, 0, 1, 0, wallLight);
                }
            }
        }
        lift += 0.02F;   // ropes along x sit just above the ropes along z, so the crossings don't z-fight
        for (double gz = Math.ceil(minZ); gz <= maxZ; gz += 1.0) {
            for (double gx = Math.floor(minX); gx < maxX; gx += 0.5) {
                if (CorralZoneSavedData.isInsideHorizontally(zone, gx, gz) && CorralZoneSavedData.isInsideHorizontally(zone, gx + 0.5, gz)) {
                    float y0 = (float) CorralZoneSavedData.baseAt(zone, ys, gx, gz) + lift;
                    float y1 = (float) CorralZoneSavedData.baseAt(zone, ys, gx + 0.5, gz) + lift;
                    quad(pose, vc, (float) gx, y0, (float) gz + w, (float) gx + 0.5F, y1, (float) gz + w, (float) gx + 0.5F, y1, (float) gz - w,
                            (float) gx, y0, (float) gz - w, 0, 1, 1, 0, 0.75F, 0.92F, 1.0F, 0.75F, 0, 1, 0, wallLight);
                }
            }
        }
    }

    /** Solar Shield upgrade: a warm translucent canopy resting on every wall top, peaking over the middle. */
    private static void emitSolarRoof(PoseStack.Pose pose, VertexConsumer vc, CorralZoneSavedData.CorralZone zone,
                                      List<CorralZoneSavedData.Vertex2D> pts, double[] ys, float lift) {
        double cx = 0, cz = 0;
        for (CorralZoneSavedData.Vertex2D p : pts) { cx += p.x(); cz += p.z(); }
        cx /= pts.size(); cz /= pts.size();
        float top = (float) CorralZoneSavedData.maxOf(ys) + lift + 0.6F;
        int n = pts.size();
        for (int i = 0; i < n; i++) {
            CorralZoneSavedData.Vertex2D a = pts.get(i), b = pts.get((i + 1) % n);
            float ya = (float) ys[i] + lift, yb = (float) ys[(i + 1) % n] + lift;
            quad(pose, vc, (float) a.x(), ya, (float) a.z(), (float) b.x(), yb, (float) b.z(), (float) cx, top, (float) cz,
                    (float) cx, top, (float) cz, 0, 1, 1, 0, 1.0F, 0.86F, 0.45F, 0.32F, 0, 1, 0, wallLight);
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
    /** ys/light: [mid, device 1, device 2]; dev: x, z, yaw for device 1 and 2; grass: x, y, z, phase, kind. */
    private record RanchCache(float[] ys, float[] dev, float[] grass, int[] light, long at) {}
    private static final java.util.Map<String, RanchCache> RANCH_CACHE = new java.util.HashMap<>();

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
            if (zone.pond()) { px -= nx * 0.8; pz -= nz * 0.8; }               // the pond pump stands outside the rim
            dev[k * 3] = (float) px; dev[k * 3 + 1] = (float) pz; dev[k * 3 + 2] = (float) Math.atan2(nx, nz);
            ys[k + 1] = (float) CorralZoneSavedData.groundY(level, px, pz, zone.baseY());
            li[k + 1] = lightAt(level, px, ys[k + 1], pz);
        }
        List<Float> g = new ArrayList<>();
        if (zone.coop()) {
            for (double gx = mx - 2.4; gx <= mx + 2.4; gx += 0.42) {
                for (double gz = mz - 2.4; gz <= mz + 2.4; gz += 0.42) {
                    int h = Math.floorMod((int) Math.floor(gx * 97.0) * 7349 + (int) Math.floor(gz * 89.0) * 9151, 1000);
                    double tx = gx + (h % 13) / 60.0 - 0.1, tz = gz + (h % 17) / 80.0 - 0.1;
                    double r = Math.hypot(tx - mx, tz - mz);
                    if (r < 0.62 || r > 2.4 || h % 5 == 0) continue;
                    if (!CorralZoneSavedData.isInsideHorizontally(zone, tx, tz)) continue;
                    float gy = (float) CorralZoneSavedData.groundY(level, tx, tz, zone.baseY());
                    int kind = h % 7 == 0 ? 2 : (h % 3 == 0 ? 1 : 0);   // 0 green tuft, 1 golden tuft, 2 pink flower
                    g.add((float) tx); g.add(gy); g.add((float) tz); g.add((float) (h % 360)); g.add((float) kind);
                }
            }
        }
        float[] arr = new float[g.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = g.get(i);
        c = new RanchCache(ys, dev, arr, li, now);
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

    /** Oriented box along the unit direction (ux, uz): half length hl, half width hw, at 16 texels per block. */
    private static void obox(PoseStack.Pose pose, VertexConsumer vc, float cx, float cz, float y0, float y1, float ux, float uz,
                             float hl, float hw, int region, float t, int light) {
        float vx = -uz, vz = ux;
        float[][] p = {
                {cx - ux * hl - vx * hw, cz - uz * hl - vz * hw}, {cx + ux * hl - vx * hw, cz + uz * hl - vz * hw},
                {cx + ux * hl + vx * hw, cz + uz * hl + vz * hw}, {cx - ux * hl + vx * hw, cz - uz * hl + vz * hw}};
        // texture position follows the world along the box, so a row of stones reads as one continuous rim
        float along = cx * ux + cz * uz;
        IncineratorRenderer.dqRaw(pose, vc, new float[]{p[0][0], y1, p[0][1]}, new float[]{p[1][0], y1, p[1][1]},
                new float[]{p[2][0], y1, p[2][1]}, new float[]{p[3][0], y1, p[3][1]},
                along - hl, along + hl, 0.5F - hw, 0.5F + hw, IncineratorRenderer.top(region), t, t, t, 1, 0, 1, 0, light);
        float[][] nrm = {{-vx, -vz}, {ux, uz}, {vx, vz}, {-ux, -uz}};
        float[] len = {2 * hl, 2 * hw, 2 * hl, 2 * hw};
        float[] st = {along - hl, -hw, -(along + hl), hw - 2 * hw};
        for (int i = 0; i < 4; i++) {
            float[] a = p[i], b = p[(i + 1) % 4];
            float s0 = i % 2 == 0 ? st[i] : IncineratorRenderer.centred(len[i]);
            IncineratorRenderer.dqRaw(pose, vc, new float[]{a[0], y0, a[1]}, new float[]{b[0], y0, b[1]}, new float[]{b[0], y1, b[1]},
                    new float[]{a[0], y1, a[1]}, s0, s0 + len[i], y0, y1, region, t * 0.92F, t * 0.92F, t * 0.92F, 1, nrm[i][0], 0, nrm[i][1], light);
        }
    }

    /** SR2 coop nest: wooden stump ring, straw bed, two eggs (local, origin on the ground at the coop middle). */
    private static void emitNest(PoseStack.Pose pose, VertexConsumer vc, int l) {
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 0, 0.55F, 0.50F, 0.24F, R_WOOD, 1, 1, 1, l, false);
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 0.24F, 0.50F, 0.44F, 0.09F, R_STRAW, 1, 1, 1, l, false);
        IncineratorRenderer.disc(pose, vc, 0.30F, 0.45F, true, R_STRAW, 0.92F, l);
        float[][] eggs = {{-0.13F, 0.05F}, {0.14F, -0.07F}};
        for (float[] e : eggs) {
            IncineratorRenderer.cylinderAt(pose, vc, e[0], e[1], 0.30F, 0.075F, 0.09F, 0.07F, R_WHITE, 1.0F, 0.98F, 0.92F, l, false);
            IncineratorRenderer.domeAt(pose, vc, e[0], e[1], 0.37F, 0.09F, R_WHITE, l);
        }
    }

    /** Spring Grass: green and golden tufts with pink flowers around the nest, swaying. */
    private static void emitSpringGrass(PoseStack.Pose pose, VertexConsumer vc, RanchCache c, float animT) {
        float[] g = c.grass();
        int l = c.light()[0];
        for (int i = 0; i < g.length; i += 5) {
            float x = g[i], y = g[i + 1] + 0.01F, z = g[i + 2], ph = g[i + 3];
            int kind = (int) g[i + 4];
            float sway = 0.05F * (float) Math.sin(animT * 1.6F + ph);
            float hgt = (kind == 2 ? 0.40F : 0.30F) + (ph % 5) * 0.03F;
            float cr = kind == 1 ? 0.96F : 0.42F, cg = kind == 1 ? 0.80F : 0.82F, cb = kind == 1 ? 0.30F : 0.28F;
            int blades = kind == 2 ? 2 : 4;
            for (int k = 0; k < blades; k++) {
                float a = (float) Math.toRadians(ph + k * 97), cx = (float) Math.cos(a), cz = (float) Math.sin(a);
                float bh = hgt * (0.75F + 0.25F * ((k * 7 + (int) ph) % 4) / 3.0F);
                float tx = -cz * 0.035F, tz = cx * 0.035F;
                float lean = kind == 2 ? 0.04F : 0.16F;
                float topX = x + cx * lean + sway, topZ = z + cz * lean + sway;
                float sh = k % 2 == 0 ? 1.0F : 0.86F;
                for (int w = -1; w <= 1; w += 2) {
                    IncineratorRenderer.quad(pose, vc, x - tx, y, z - tz, x + tx, y, z + tz, topX + tx * 0.2F, y + bh, topZ + tz * 0.2F, topX - tx * 0.2F, y + bh, topZ - tz * 0.2F,
                            R_WHITE, cr * sh, cg * sh, cb * sh, 1, cz * w, 0.4F, -cx * w, l);
                }
            }
            if (kind == 2) {   // flower head: four pink petals around a yellow middle
                float fx = x + sway, fz = z + sway, fy = y + hgt;
                rbox(pose, vc, fx - 0.10F, fy, fz - 0.04F, fx + 0.10F, fy + 0.05F, fz + 0.04F, R_WHITE, 0.96F, 0.46F, 0.70F, l);
                rbox(pose, vc, fx - 0.04F, fy, fz - 0.10F, fx + 0.04F, fy + 0.05F, fz + 0.10F, R_WHITE, 0.96F, 0.46F, 0.70F, l);
                rbox(pose, vc, fx - 0.035F, fy + 0.01F, fz - 0.035F, fx + 0.035F, fy + 0.065F, fz + 0.035F, R_WHITE, 1.0F, 0.90F, 0.35F, l);
            }
        }
    }

    /** SR2 Vitamizer standing on the coop fence: white twin capsules, central spine, glowing disc, dome cap. */
    private static void emitVitamizer(PoseStack.Pose pose, VertexConsumer vc, int l) {
        rbox(pose, vc, -0.46F, 0, -0.32F, 0.46F, 0.14F, 0.32F, R_WHITE, 0.88F, 0.90F, 0.94F, l);
        rbox(pose, vc, -0.11F, 0.14F, -0.11F, 0.11F, 1.96F, 0.11F, R_WHITE, 0.84F, 0.86F, 0.90F, l);
        for (int s = -1; s <= 1; s += 2) {
            float sx = s * 0.22F;
            IncineratorRenderer.cylinderAt(pose, vc, sx, 0, 0.14F, 0.15F, 0.15F, 0.58F, R_WHITE, 1, 1, 1, l, false);
            IncineratorRenderer.domeAt(pose, vc, sx, 0, 0.72F, 0.15F, R_WHITE, l);
            IncineratorRenderer.cylinderAt(pose, vc, sx, 0, 1.30F, 0.15F, 0.15F, 0.52F, R_WHITE, 1, 1, 1, l, false);
            IncineratorRenderer.domeAt(pose, vc, sx, 0, 1.82F, 0.15F, R_WHITE, l);
        }
        rbox(pose, vc, -0.37F, 0.70F, -0.20F, 0.37F, 1.30F, 0.20F, R_WHITE, 0.96F, 0.97F, 1.0F, l);   // disc housing
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 1.96F, 0.25F, 0.25F, 0.13F, R_BLUE, 1, 1, 1, l, false);
        IncineratorRenderer.domeAt(pose, vc, 0, 0, 2.14F, 0.25F, R_WHITE, l);
    }

    private static void emitVitamizerGlow(PoseStack.Pose pose, VertexConsumer vc, float animT) {
        float p = 0.85F + 0.15F * (float) Math.sin(animT * 2.5F);
        for (int s = -1; s <= 1; s += 2) {
            float sx = s * 0.22F;
            for (int f = -1; f <= 1; f += 2) {   // lamp strips on both faces of each capsule
                fquad(pose, vc, sx - 0.045F, sx + 0.045F, 0.22F, 0.68F, f * 0.152F, R_LAMP, 1, 1, 1, 1, f, FULL_BRIGHT);
                fquad(pose, vc, sx - 0.045F, sx + 0.045F, 1.36F, 1.78F, f * 0.152F, R_LAMP, 1, 1, 1, 1, f, FULL_BRIGHT);
            }
        }
        for (int f = -1; f <= 1; f += 2) {   // the vita-ray disc, front and back
            fquad(pose, vc, -0.29F, 0.29F, 0.77F, 1.23F, f * 0.205F, R_LAMP, p, p, p * 0.92F, 1, f, FULL_BRIGHT);
            fquad(pose, vc, -0.20F, 0.20F, 0.84F, 1.16F, f * 0.207F, R_LAMP, 1, 1, 1, 1, f, FULL_BRIGHT);
        }
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 2.09F, 0.255F, 0.255F, 0.05F, R_LAMP, 1, 1, 1, FULL_BRIGHT, false);
    }

    /** SR2 Elder Collector on the coop fence: white side panels, blue-framed screen, fan, dome cap. */
    private static void emitElderCollector(PoseStack.Pose pose, VertexConsumer vc, int l) {
        rbox(pose, vc, -0.40F, 0, -0.22F, 0.40F, 1.50F, 0.08F, R_WHITE, 0.82F, 0.84F, 0.88F, l);
        for (int s = -1; s <= 1; s += 2) {
            float x0 = s < 0 ? -0.58F : 0.38F, x1 = s < 0 ? -0.38F : 0.58F;
            rbox(pose, vc, x0, 0, -0.24F, x1, 1.70F, 0.22F, R_WHITE, 1, 1, 1, l);
        }
        rbox(pose, vc, -0.42F, 0.60F, 0.08F, 0.42F, 1.40F, 0.17F, R_BLUE, 1, 1, 1, l);
        rbox(pose, vc, -0.21F, 0.10F, 0.08F, 0.21F, 0.52F, 0.14F, R_NAVY, 1, 1, 1, l);
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 1.50F, 0.23F, 0.23F, 0.12F, R_BLUE, 1, 1, 1, l, false);
        IncineratorRenderer.domeAt(pose, vc, 0, 0, 1.67F, 0.23F, R_WHITE, l);
    }

    private static void emitElderCollectorGlow(PoseStack.Pose pose, VertexConsumer vc, int stored, float animT) {
        float spin = 0.75F + 0.25F * (float) Math.sin(animT * 6.0F);
        fquad(pose, vc, -0.14F, 0.14F, 0.17F, 0.45F, 0.145F, R_LAMP, 0.55F * spin, 1.0F * spin, 0.30F * spin, 1, 1, FULL_BRIGHT);
        for (int s = -1; s <= 1; s += 2) {
            float cx = s * 0.48F;
            fquad(pose, vc, cx - 0.03F, cx + 0.03F, 0.20F, 1.55F, 0.225F, R_LAMP, 1, 1, 1, 1, 1, FULL_BRIGHT);
        }
        for (int k = 0; k < 4; k++) {   // one lamp per stored elder
            float lx = -0.27F + k * 0.18F;
            boolean on = k < stored;   // an empty slot is a dim blue-grey lens, not a dark hole in the cap
            fquad(pose, vc, lx - 0.05F, lx + 0.05F, 1.41F, 1.48F, 0.085F, R_LAMP, on ? 1 : 0.46F, on ? 1 : 0.52F, on ? 1 : 0.62F, 1, 1, FULL_BRIGHT);
        }
        IncineratorRenderer.cylinderAt(pose, vc, 0, 0, 1.62F, 0.235F, 0.235F, 0.05F, R_LAMP, 1, 1, 1, FULL_BRIGHT, false);
    }

    /** The animated TV picture (one 16x16 frame of the strip), square, inside the blue frame. */
    private static void emitElderTv(PoseStack.Pose pose, VertexConsumer vc, int frame) {
        float vTop = (float) frame / TV_FRAMES, vBot = (float) (frame + 1) / TV_FRAMES;
        float x0 = -0.36F, x1 = 0.36F, y0 = 0.64F, y1 = 1.36F, z = 0.175F;
        IncineratorRenderer.quad(pose, vc, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, 0, vBot, 1, vTop, 1, 1, 1, 1, 0, 0, 1, FULL_BRIGHT);
    }

    /** SR2 pond rim: chunky blue-grey stones along every edge and a boulder on every corner. */
    private static void emitPondRim(PoseStack.Pose pose, VertexConsumer vc, CorralZoneSavedData.CorralZone zone,
                                    List<CorralZoneSavedData.Vertex2D> pts, double[] ys, int[] li) {
        int n = pts.size();
        for (int i = 0; i < n; i++) {
            var a = pts.get(i);
            var b = pts.get((i + 1) % n);
            float ya = (float) ys[i], yb = (float) ys[(i + 1) % n];
            float ex = (float) (b.x() - a.x()), ez = (float) (b.z() - a.z());
            float len = (float) Math.max(1e-4, Math.hypot(ex, ez));
            float ux = ex / len, uz = ez / len;
            int segs = Math.max(1, Math.round(len / 0.62F));
            for (int j = 0; j < segs; j++) {
                float t = (j + 0.5F) / segs;
                int h = Math.floorMod(i * 31 + j * 17 + zone.id().hashCode(), 97);
                // sit a little inside the wall line so the stones cover the dry strip next to the water
                float in = ((-uz) * (float) (zone.midX() - a.x()) + ux * (float) (zone.midZ() - a.z())) >= 0 ? 0.20F : -0.20F;
                float off = in + ((h % 5) - 2) * 0.02F;
                float cx = (float) a.x() + ex * t + (-uz) * off, cz = (float) a.z() + ez * t + ux * off;
                float y = ya + (yb - ya) * t;
                float top = y + 0.26F + (h % 4) * 0.05F;
                obox(pose, vc, cx, cz, y - 0.15F, top, ux, uz, len / segs * 0.5F + 0.03F, 0.27F + (h % 3) * 0.03F, R_STONE, 0.92F + (h % 3) * 0.04F, li[i]);
            }
            float cy = ya;
            obox(pose, vc, (float) a.x(), (float) a.z(), cy - 0.15F, cy + 0.48F, 0.7071F, 0.7071F, 0.30F, 0.30F, R_STONE, 1.0F, li[i]);
        }
    }

    /** SR2 pond pump next to the rim (local, +Z faces the water). */
    private static void emitPondPump(PoseStack.Pose pose, VertexConsumer vc, int l) {
        rbox(pose, vc, -0.45F, 0, -0.26F, 0.45F, 0.46F, 0.26F, R_BLUE, 1, 1, 1, l);
        for (int s = -1; s <= 1; s += 2) {
            float x0 = s < 0 ? -0.48F : 0.34F, x1 = s < 0 ? -0.34F : 0.48F;
            rbox(pose, vc, x0, 0, -0.28F, x1, 0.50F, 0.28F, R_WHITE, 1, 1, 1, l);
        }
        rbox(pose, vc, -0.24F, 0.08F, 0.26F, 0.24F, 0.24F, 0.30F, R_NAVY, 1, 1, 1, l);
        rbox(pose, vc, -0.07F, 0.30F, 0.26F, 0.07F, 0.42F, 0.86F, R_WHITE, 0.92F, 0.94F, 0.98F, l);
        IncineratorRenderer.cylinderAt(pose, vc, 0, -0.05F, 0.46F, 0.12F, 0.10F, 0.18F, R_WHITE, 1, 1, 1, l, false);
        IncineratorRenderer.domeAt(pose, vc, 0, -0.05F, 0.64F, 0.10F, R_BLUE, l);
    }
    private CorralZoneRenderer() {}
}
