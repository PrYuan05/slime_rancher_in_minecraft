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
    private static final Identifier TEX_GLASS = McSlimeMod.id("textures/block/barrier_glass.png");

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
                if (zone.incinerator()) continue;   // incinerator spaces get SR2 capsule posts (pass 2b)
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
                if (zone.incinerator()) continue;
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
                    emitWallStrip(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                            ya, yb, 0.18F, 0.06F, 1.0F, 1.0F, 1.0F, 1.0F, wallLight);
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
                        emitIncineratorCurb(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(), ya, yb, i);
                    }
                    emitEmberFloor(pose, vc, level, zone);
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
                                IncineratorRenderer.quad(pose, vc, fx - tx, y0, fz - tz, fx + tx, y0, fz + tz, fx + tx, y1, fz + tz, fx - tx, y1, fz - tz,
                                        IncineratorRenderer.FLAME, 0.62F, 1.0F, 0.30F, 1.0F, nx * side * w, 0, nz * side * w, FULL_BRIGHT);
                            }
                        }
                    }
                }
            });
        }

        // 2d. Coop (SR2): straw-roofed nest hut and a perch; Vitamizer lamp, Elder Collector box, Spring Grass tufts
        if (zones.stream().anyMatch(CorralZoneSavedData.CorralZone::coop)) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (zone.coop()) emitCoop(pose, vc, level, zone, animT);
                }
            });
            collector.submitCustomGeometry(poseStack, RenderTypes.eyes(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.coop() || !zone.has(CorralZoneSavedData.CorralZone.VITAMIZER)) continue;
                    CoopCache c = coopCache(level, zone);
                    float x = (float) zone.midX(), z = (float) zone.midZ(), y = c.ys()[0] + 1.25F;
                    float pulse = 0.80F + 0.20F * (float) Math.sin(animT * 2.0F);
                    // glowing violet bulb (unlit) just over the lit bulb, with a brighter core band
                    IncineratorRenderer.cylinderAt(pose, vc, x, z, y - 0.03F, 0.31F, 0.31F, 0.51F, IncineratorRenderer.WHITE, 0.78F * pulse, 0.50F * pulse, 1.0F * pulse, FULL_BRIGHT, false);
                    IncineratorRenderer.cylinderAt(pose, vc, x, z, y + 0.12F, 0.315F, 0.315F, 0.18F, IncineratorRenderer.WHITE, 0.95F, 0.85F, 1.0F, FULL_BRIGHT, false);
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
                    // glass runs 1 block into the ground (visible where the ground is dug away)
                    if (zone.incinerator() && hasCollector(level, zone)) {   // SR2 green laser walls with the Plort Collector
                        emitGlassQuadTinted(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                                ya - 1.0F, yb - 1.0F, ya + h, yb + h, 0.55F, wallLight, 0.70F, 1.0F, 0.55F);
                    } else if (zone.pond()) {   // pond: cool blue glass
                        emitGlassQuadTinted(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                                ya - 1.0F, yb - 1.0F, ya + h, yb + h, 0.5F, wallLight, 0.70F, 0.88F, 1.0F);
                    } else if (zone.coop()) {   // coop: warm straw-tinted glass
                        emitGlassQuadTinted(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                                ya - 1.0F, yb - 1.0F, ya + h, yb + h, 0.5F, wallLight, 1.0F, 0.92F, 0.70F);
                    } else
                    emitGlassQuad(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                            ya - 1.0F, yb - 1.0F, ya + h, yb + h, 0.5F, wallLight);
                }
                if (zone.airNet()) emitAirNet(pose, vc, zone, pts, ys, h + 0.05F);
                if (zone.solarShield()) emitSolarRoof(pose, vc, zone, pts, ys, h + 0.45F);
            }
        });

        poseStack.popPose();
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

    private record EmberCache(float[] cells, long at) {}
    private static final java.util.Map<String, EmberCache> EMBER_CACHE = new java.util.HashMap<>();

    /** Ember floor: one glowing quad on top of the ground in every block cell inside the corral (heights cached ~2 s). */
    private static void emitEmberFloor(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.world.level.BlockGetter level,
                                       CorralZoneSavedData.CorralZone zone) {
        long now = System.currentTimeMillis();
        EmberCache c = EMBER_CACHE.get(zone.id());
        if (c == null || now - c.at() > 2000L) {
            net.minecraft.world.phys.AABB bb = com.pryuan.mcslime.ranch.IncineratorSpace.bounds(zone);
            List<Float> cells = new ArrayList<>();
            for (int x = (int) Math.floor(bb.minX); x <= (int) Math.floor(bb.maxX); x++) {
                for (int z = (int) Math.floor(bb.minZ); z <= (int) Math.floor(bb.maxZ); z++) {
                    if (!CorralZoneSavedData.isInsideHorizontally(zone, x + 0.5, z + 0.5)) continue;
                    double gy = CorralZoneSavedData.groundY(level, x + 0.5, z + 0.5, zone.baseY());
                    var below = net.minecraft.core.BlockPos.containing(x, gy - 1, z);
                    if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) continue;
                    cells.add((float) x); cells.add((float) gy); cells.add((float) z);
                }
            }
            float[] arr = new float[cells.size()];
            for (int i = 0; i < arr.length; i++) arr[i] = cells.get(i);
            c = new EmberCache(arr, now);
            EMBER_CACHE.put(zone.id(), c);
        }
        float[] a = c.cells();
        for (int i = 0; i < a.length; i += 3) {
            float x = a[i], y = a[i + 1] + 0.012F, z = a[i + 2];
            // vary the tile orientation by cell so the speckles don't line up
            int rot = Math.floorMod((int) x * 31 + (int) z * 17, 4);
            float u0 = 0.25F, u1 = 0.5F, v0 = 0.5F, v1 = 1.0F;
            float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
            float[] p0 = uv[rot], p1 = uv[(rot + 1) % 4], p2 = uv[(rot + 2) % 4], p3 = uv[(rot + 3) % 4];
            vc.addVertex(pose, x, y, z + 1).setColor(1f, 1f, 1f, 1f).setUv(p0[0], p0[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x + 1, y, z + 1).setColor(1f, 1f, 1f, 1f).setUv(p1[0], p1[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x + 1, y, z).setColor(1f, 1f, 1f, 1f).setUv(p2[0], p2[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x, y, z).setColor(1f, 1f, 1f, 1f).setUv(p3[0], p3[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
    }

    /** Chunky SR2 incinerator curb: white panel over a blue band and a dark vent, every other wall gets a warning plate. */
    private static void emitIncineratorCurb(PoseStack.Pose pose, VertexConsumer vc, float x0, float z0, float x1, float z1,
                                            float ya, float yb, int index) {
        float dx = x1 - x0, dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float ht = 0.13F, h = 0.42F;
        float nx = (-dz / len) * ht, nz = (dx / len) * ht;
        int segs = Math.max(1, Math.round(len));
        for (int k = 0; k < segs; k++) {
            float t0 = (float) k / segs, t1 = (float) (k + 1) / segs;
            float ax = x0 + dx * t0, az = z0 + dz * t0, bx = x0 + dx * t1, bz = z0 + dz * t1;
            float yA = ya + (yb - ya) * t0, yB = ya + (yb - ya) * t1;
            int side = (index % 2 == 0 && k == segs / 2) ? IncineratorRenderer.PLATE : IncineratorRenderer.CURB;
            IncineratorRenderer.quad(pose, vc, ax + nx, yA - 0.1F, az + nz, bx + nx, yB - 0.1F, bz + nz, bx + nx, yB + h, bz + nz, ax + nx, yA + h, az + nz,
                    side, 1, 1, 1, 1, nx, 0, nz, wallLight);
            IncineratorRenderer.quad(pose, vc, bx - nx, yB - 0.1F, bz - nz, ax - nx, yA - 0.1F, az - nz, ax - nx, yA + h, az - nz, bx - nx, yB + h, bz - nz,
                    IncineratorRenderer.CURB, 1, 1, 1, 1, -nx, 0, -nz, wallLight);
            IncineratorRenderer.quad(pose, vc, ax - nx, yA + h, az - nz, bx - nx, yB + h, bz - nz, bx + nx, yB + h, bz + nz, ax + nx, yA + h, az + nz,
                    IncineratorRenderer.WHITE, 1, 1, 1, 1, 0, 1, 0, wallLight);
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

    private static void emitCylinder(PoseStack.Pose pose, VertexConsumer vc, float cx, float y0, float cz, float r, float h, int light) {
        float y1 = y0 + h;
        for (int i = 0; i < CYL_SIDES; i++) {
            double a0 = (2.0 * Math.PI * i) / CYL_SIDES;
            double a1 = (2.0 * Math.PI * (i + 1)) / CYL_SIDES;
            float x0 = cx + (float) Math.cos(a0) * r;
            float z0 = cz + (float) Math.sin(a0) * r;
            float x1 = cx + (float) Math.cos(a1) * r;
            float z1 = cz + (float) Math.sin(a1) * r;
            float nx = (float) Math.cos((a0 + a1) * 0.5);
            float nz = (float) Math.sin((a0 + a1) * 0.5);
            float u0 = (float) i / CYL_SIDES;
            float u1 = (float) (i + 1) / CYL_SIDES;
            quad(pose, vc, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, u0, 1.0F, u1, 0.0F, 1, 1, 1, 1, nx, 0, nz, light);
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
        // Two sides + top
        quad(pose, vc, x0 + nx, ya, z0 + nz, x1 + nx, yb, z1 + nz, x1 + nx, yb + h, z1 + nz, x0 + nx, ya + h, z0 + nz,
                0, 1, 1, 0, r, g, b, a, nx, 0, nz, light);
        quad(pose, vc, x1 - nx, yb, z1 - nz, x0 - nx, ya, z0 - nz, x0 - nx, ya + h, z0 - nz, x1 - nx, yb + h, z1 - nz,
                0, 1, 1, 0, r, g, b, a, -nx, 0, -nz, light);
        quad(pose, vc, x0 - nx, ya + h, z0 - nz, x1 - nx, yb + h, z1 - nz, x1 + nx, yb + h, z1 + nz, x0 + nx, ya + h, z0 + nz,
                0, 1, 1, 0, r, g, b, a, 0, 1, 0, light);
    }

    private static void emitBox(PoseStack.Pose pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        // Top
        quad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 0, light);
        // (no bottom face: boxes stand on the ground and it would z-fight with the block top)
        // North (-Z)
        quad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 0, -1, light);
        // South (+Z)
        quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 1, 1, 0, 1, 1, 1, 1, 0, 0, 1, light);
        // West (-X)
        quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0, 1, 1, 0, 1, 1, 1, 1, -1, 0, 0, light);
        // East (+X)
        quad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0, 1, 1, 0, 1, 1, 1, 1, 1, 0, 0, light);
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


    // ------------------------------------------------------------------ coop furniture
    private record CoopCache(float[] ys, float[] grass, int[] light, long at) {}
    private static final java.util.Map<String, CoopCache> COOP_CACHE = new java.util.HashMap<>();

    /** Ground heights for the coop furniture (mid, hut, collector, perch) plus Spring Grass tuft spots (cached 1 s). */
    private static CoopCache coopCache(net.minecraft.client.multiplayer.ClientLevel level, CorralZoneSavedData.CorralZone zone) {
        long now = System.currentTimeMillis();
        CoopCache c = COOP_CACHE.get(zone.id());
        if (c != null && now - c.at() <= 1000L) return c;
        double mx = zone.midX(), mz = zone.midZ();
        double[][] spots = {{mx, mz}, {mx + 1.6, mz}, {mx - 1.6, mz}, {mx, mz + 1.6}};
        float[] ys = new float[spots.length];
        int[] li = new int[spots.length];
        for (int i = 0; i < spots.length; i++) {
            ys[i] = (float) CorralZoneSavedData.groundY(level, spots[i][0], spots[i][1], zone.baseY());
            li[i] = lightAt(level, spots[i][0], ys[i], spots[i][1]);
        }
        List<Float> g = new ArrayList<>();
        net.minecraft.world.phys.AABB bb = com.pryuan.mcslime.ranch.IncineratorSpace.bounds(zone);
        for (int x = (int) Math.floor(bb.minX); x <= (int) Math.floor(bb.maxX); x++) {
            for (int z = (int) Math.floor(bb.minZ); z <= (int) Math.floor(bb.maxZ); z++) {
                int hsh = Math.floorMod(x * 734287 + z * 912931, 1000);
                if (hsh % 3 != 0) continue;   // about a third of the cells get a tuft
                double tx = x + 0.2 + (hsh % 7) / 10.0, tz = z + 0.2 + (hsh % 11) / 18.0;
                if (!CorralZoneSavedData.isInsideHorizontally(zone, tx, tz)) continue;
                if (Math.abs(tx - mx) < 0.7 && Math.abs(tz - mz) < 0.7) continue;
                float gy = (float) CorralZoneSavedData.groundY(level, tx, tz, zone.baseY());
                var below = net.minecraft.core.BlockPos.containing(tx, gy - 1, tz);
                if (!level.getFluidState(below).isEmpty()) continue;
                g.add((float) tx); g.add(gy); g.add((float) tz); g.add((float) (hsh % 360));
            }
        }
        float[] arr = new float[g.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = g.get(i);
        c = new CoopCache(ys, arr, li, now);
        COOP_CACHE.put(zone.id(), c);
        return c;
    }

    /** Atlas box tinted with an arbitrary colour (wood / straw parts). */
    private static void tbox(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                             float r, float g, float b, int light) {
        int W = IncineratorRenderer.WHITE;
        IncineratorRenderer.quad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, W, r, g, b, 1, 0, 1, 0, light);
        IncineratorRenderer.quad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, W, r, g, b, 1, 0, 0, -1, light);
        IncineratorRenderer.quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, W, r, g, b, 1, 0, 0, 1, light);
        IncineratorRenderer.quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, W, r, g, b, 1, -1, 0, 0, light);
        IncineratorRenderer.quad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, W, r, g, b, 1, 1, 0, 0, light);
    }

    private static void emitCoop(PoseStack.Pose pose, VertexConsumer vc, net.minecraft.client.multiplayer.ClientLevel level,
                                 CorralZoneSavedData.CorralZone zone, float animT) {
        CoopCache c = coopCache(level, zone);
        float mx = (float) zone.midX(), mz = (float) zone.midZ();
        int W = IncineratorRenderer.WHITE;
        // nest hut: plank walls, dark doorway, straw gable roof
        {
            float x = mx + 1.6F, z = mz, y = c.ys()[1]; int l = c.light()[1];
            tbox(pose, vc, x - 0.45F, y, z - 0.35F, x + 0.45F, y + 0.55F, z + 0.35F, 0.66F, 0.43F, 0.24F, l);
            for (int k = 1; k <= 2; k++)
                tbox(pose, vc, x - 0.455F, y + k * 0.18F, z - 0.355F, x + 0.455F, y + k * 0.18F + 0.02F, z + 0.355F, 0.50F, 0.31F, 0.16F, l);
            tbox(pose, vc, x - 0.47F, y + 0.06F, z - 0.15F, x - 0.44F, y + 0.40F, z + 0.15F, 0.22F, 0.13F, 0.08F, l);
            tbox(pose, vc, x - 0.46F, y + 0.06F, z - 0.10F, x - 0.43F, y + 0.24F, z + 0.10F, 0.97F, 0.95F, 0.88F, l);   // an egg in the doorway
            float ry = y + 0.55F, rt = y + 0.92F;
            IncineratorRenderer.quad(pose, vc, x - 0.55F, ry, z - 0.47F, x + 0.55F, ry, z - 0.47F, x + 0.55F, rt, z, x - 0.55F, rt, z,
                    W, 0.93F, 0.78F, 0.36F, 1, 0, 0.7F, -0.7F, l);
            IncineratorRenderer.quad(pose, vc, x + 0.55F, ry, z + 0.47F, x - 0.55F, ry, z + 0.47F, x - 0.55F, rt, z, x + 0.55F, rt, z,
                    W, 0.93F, 0.78F, 0.36F, 1, 0, 0.7F, 0.7F, l);
            for (int s = -1; s <= 1; s += 2) {   // gable ends
                float gx = x + s * 0.45F;
                IncineratorRenderer.quad(pose, vc, gx, ry, z - 0.35F, gx, ry, z + 0.35F, gx, rt - 0.05F, z, gx, rt - 0.05F, z,
                        W, 0.66F, 0.43F, 0.24F, 1, s, 0, 0, l);
            }
        }
        // perch: two posts and a round bar
        {
            float x = mx, z = mz + 1.6F, y = c.ys()[3]; int l = c.light()[3];
            for (int s = -1; s <= 1; s += 2)
                IncineratorRenderer.cylinderAt(pose, vc, x + s * 0.55F, z, y, 0.06F, 0.06F, 0.62F, W, 0.60F, 0.39F, 0.21F, l, false);
            tbox(pose, vc, x - 0.62F, y + 0.58F, z - 0.045F, x + 0.62F, y + 0.66F, z + 0.045F, 0.70F, 0.47F, 0.27F, l);
        }
        // Vitamizer: blue foot, white column, violet bulb under a white cap
        if (zone.has(CorralZoneSavedData.CorralZone.VITAMIZER)) {
            float y = c.ys()[0]; int l = c.light()[0];
            IncineratorRenderer.box(pose, vc, mx - 0.32F, y, mz - 0.32F, mx + 0.32F, y + 0.16F, mz + 0.32F, IncineratorRenderer.BLUE, 1.0F, l);
            IncineratorRenderer.cylinderAt(pose, vc, mx, mz, y + 0.16F, 0.17F, 0.13F, 1.05F, W, 1, 1, 1, l, false);
            IncineratorRenderer.cylinderAt(pose, vc, mx, mz, y + 0.70F, 0.18F, 0.18F, 0.08F, IncineratorRenderer.BLUE, 1, 1, 1, l, false);
            IncineratorRenderer.cylinderAt(pose, vc, mx, mz, y + 1.21F, 0.30F, 0.30F, 0.50F, W, 0.80F, 0.55F, 1.0F, FULL_BRIGHT, false);
            IncineratorRenderer.cylinderAt(pose, vc, mx, mz, y + 1.71F, 0.33F, 0.33F, 0.08F, W, 1, 1, 1, l, false);
            IncineratorRenderer.domeAt(pose, vc, mx, mz, y + 1.79F, 0.24F, W, l);
        }
        // Elder Collector: blue bin with a white lid, a lamp per stored elder (up to 4)
        if (zone.has(CorralZoneSavedData.CorralZone.ELDER_COLLECTOR)) {
            float x = mx - 1.6F, z = mz, y = c.ys()[2]; int l = c.light()[2];
            IncineratorRenderer.box(pose, vc, x - 0.42F, y, z - 0.42F, x + 0.42F, y + 0.62F, z + 0.42F, IncineratorRenderer.BLUE, 1.0F, l);
            IncineratorRenderer.box(pose, vc, x - 0.46F, y + 0.62F, z - 0.46F, x + 0.46F, y + 0.74F, z + 0.46F, W, 1.0F, l);
            IncineratorRenderer.cylinderAt(pose, vc, x, z, y + 0.74F, 0.20F, 0.12F, 0.18F, W, 0.92F, 0.92F, 0.95F, l, false);
            int stored = Math.min(4, zone.elderStored());
            for (int k = 0; k < 4; k++) {
                float lx = x - 0.27F + k * 0.18F;
                boolean on = k < stored;
                tbox(pose, vc, lx - 0.05F, y + 0.40F, z + 0.425F, lx + 0.05F, y + 0.50F, z + 0.44F,
                        on ? 1.0F : 0.25F, on ? 0.85F : 0.28F, on ? 0.30F : 0.35F, on ? FULL_BRIGHT : l);
            }
        }
        // Spring Grass: bright crossed tufts that sway in the wind
        if (zone.has(CorralZoneSavedData.CorralZone.SPRING_GRASS)) {
            float[] g = c.grass();
            int l = c.light()[0];
            for (int i = 0; i < g.length; i += 4) {
                float x = g[i], y = g[i + 1] + 0.01F, z = g[i + 2], ph = g[i + 3];
                float sway = 0.05F * (float) Math.sin(animT * 1.6F + ph);
                float hgt = 0.32F + (ph % 5) * 0.04F;
                float tint = 0.85F + (ph % 3) * 0.07F;
                for (int k = 0; k < 4; k++) {   // four thin blades leaning out from the tuft
                    float a = (float) Math.toRadians(ph + k * 97), cx = (float) Math.cos(a), cz = (float) Math.sin(a);
                    float bh = hgt * (0.75F + 0.25F * ((k * 7 + (int) ph) % 4) / 3.0F);
                    float tx = -cz * 0.035F, tz = cx * 0.035F;
                    float topX = x + cx * 0.16F + sway, topZ = z + cz * 0.16F + sway;
                    float lt = tint * (k % 2 == 0 ? 1.0F : 0.9F);
                    for (int w = -1; w <= 1; w += 2) {
                        IncineratorRenderer.quad(pose, vc, x - tx, y, z - tz, x + tx, y, z + tz, topX + tx * 0.2F, y + bh, topZ + tz * 0.2F, topX - tx * 0.2F, y + bh, topZ - tz * 0.2F,
                                W, 0.52F * lt, 0.92F * lt, 0.36F * lt, 1, cz * w, 0.4F, -cx * w, l);
                    }
                }
            }
        }
    }

    private CorralZoneRenderer() {}
}
