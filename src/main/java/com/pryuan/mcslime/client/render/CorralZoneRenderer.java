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
    /** Ranch buildings atlas (4x2 like the incinerator atlas): WHITE, BLUE, LAMP, WOOD / STRAW, STONE, SCREEN, NAVY. */
    static final Identifier RANCH_ATLAS = McSlimeMod.id("textures/block/ranch_atlas.png");
    /** Elder Collector TV: 8 frames of 16x16 stacked vertically (hen pecks, lays an egg, ticker scrolls, scan band rolls). */
    static final Identifier RANCH_TV = McSlimeMod.id("textures/block/ranch_tv.png");
    static final int TV_FRAMES = 8;
    static final int R_WHITE = 0, R_BLUE = 1, R_LAMP = 2, R_WOOD = 3, R_STRAW = 4, R_STONE = 5, R_SCREEN = 6, R_NAVY = 7;
    static final int R_LILYPAD = 16, R_TURF_BED = 17, R_POND_SLIME_STONE = 18;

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
                    emitWallStrip(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                            ya, yb, 0.18F, 0.06F, 1.0F, 1.0F, 1.0F, 1.0F, wallLight);
                }
            }
        });

        // 2b. Incinerator space (SR2 look): glowing ember floor, chunky white/blue curbs with warning plates
        if (zones.stream().anyMatch(z -> z.incinerator() && !z.decorMode())) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(IncineratorRenderer.ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.incinerator() || zone.decorMode()) continue;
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
                if (!zone.decorMode()) {
                    collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> {
                        emitPondRim(pose, vc, level, zone, pts, ys, li);
                        emitPondInterior(pose, vc, level, zone, c, animT);
                    });
                }
                final int lp = c.light()[1];
                pushDevice(poseStack, c, 1);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> emitPondPump(pose, vc, lp));
                poseStack.popPose();
            }
        }

        // 2e. Minimal Decor Mode: subtle low-profile corner pins + ground-hugging border strip for ANY corral/pond/coop/incinerator
        if (zones.stream().anyMatch(CorralZoneSavedData.CorralZone::decorMode)) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(RANCH_ATLAS), (pose, vc) -> {
                for (CorralZoneSavedData.CorralZone zone : zones) {
                    if (!zone.decorMode()) continue;
                    emitMinimalBoundaryMarkers(pose, vc, snappedPts.get(zone), heights.get(zone), lights.get(zone));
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
                    // glass runs 1 block into the ground (visible where the ground is dug away)
                    if (zone.incinerator() && hasCollector(level, zone)) {   // SR2 green laser walls with the Plort Collector
                        emitGlassQuadTinted(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                                ya - 1.0F, yb - 1.0F, ya + h, yb + h, 0.55F, wallLight, 0.70F, 1.0F, 0.55F);
                    } else
                    emitGlassQuad(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                            ya - 1.0F, yb - 1.0F, ya + h, yb + h, 0.5F, wallLight);
                }
                if (zone.airNet()) emitAirNet(pose, vc, zone, pts, ys, h + 0.05F);
                if (zone.solarShield()) emitSolarRoof(pose, vc, zone, pts, ys, h + 0.45F);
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
                            ya + 0.34F, yb + 0.34F, ya + h, yb + h, lights.get(zone)[i]);
                }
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
            int er = IncineratorRenderer.top(IncineratorRenderer.EMBER);
            float u0 = IncineratorRenderer.u0(er), u1 = u0 + IncineratorRenderer.RW, v0 = IncineratorRenderer.v0(er), v1 = v0 + IncineratorRenderer.RH;
            float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
            float[] p0 = uv[rot], p1 = uv[(rot + 1) % 4], p2 = uv[(rot + 2) % 4], p3 = uv[(rot + 3) % 4];
            vc.addVertex(pose, x, y, z + 1).setColor(1f, 1f, 1f, 1f).setUv(p0[0], p0[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x + 1, y, z + 1).setColor(1f, 1f, 1f, 1f).setUv(p1[0], p1[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x + 1, y, z).setColor(1f, 1f, 1f, 1f).setUv(p2[0], p2[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x, y, z).setColor(1f, 1f, 1f, 1f).setUv(p3[0], p3[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        }
        // drifts of grey ash on the embers: thick around the column, scattered further out
        net.minecraft.world.phys.AABB bb = com.pryuan.mcslime.ranch.IncineratorSpace.bounds(zone);
        float cx = (float) ((bb.minX + bb.maxX) * 0.5), cz = (float) ((bb.minZ + bb.maxZ) * 0.5);
        int ash = IncineratorRenderer.ASH;
        for (int i = 0; i < a.length; i += 3) {
            float x = a[i], y = a[i + 1] + 0.02F, z = a[i + 2];
            int hh = (int) x * 0x27d4eb2d + (int) z * 0x165667b1;
            hh ^= hh >>> 15; hh *= 0x2c1b3c6d; hh ^= hh >>> 12;
            int hsh = Math.floorMod(hh, 1000);
            float d = (float) Math.hypot(x + 0.5F - cx, z + 0.5F - cz);
            boolean near = d < 1.6F;
            if (!(near ? hsh < 650 : hsh < 110)) continue;
            // a small drift inside the cell, sampled at 16 texels per block so it doesn't stretch
            float size = near ? 0.45F + (hsh % 5) * 0.06F : 0.28F + (hsh % 4) * 0.06F;
            float ox = ((hsh / 5) % 10) / 10F * (1 - size), oz = ((hsh / 50) % 10) / 10F * (1 - size);
            float xa = x + ox, xb = xa + size, za = z + oz, zb = za + size;
            float g = 0.66F;
            IncineratorRenderer.dqRaw(pose, vc, new float[]{xa, y, zb}, new float[]{xb, y, zb}, new float[]{xb, y, za}, new float[]{xa, y, za},
                    xa - x, xb - x, 1 - (zb - z), 1 - (za - z), ash, g, g, g, 1F, 0, 1, 0, FULL_BRIGHT);
        }
    }

    /**
     * Chunky SR2 incinerator curb: white panel over a blue band and a dark vent, every other wall gets a warning plate.
     * Mapped at 16 texels per block along the wall (the texture runs on from one block to the next), the warning plate
     * is a decal centred on its block, the top uses the curb's own top texture.
     */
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

    /** Vertical-gradient grass blade (cool/dark root to sunlit warm tip, double-sided, zero per-frame allocations). */
    private static void emitGradientBlade(PoseStack.Pose pose, VertexConsumer vc,
                                          float bx0, float by, float bz0, float bx1, float bz1,
                                          float tx0, float ty, float tz0, float tx1, float tz1,
                                          float rBot, float gBot, float bBot, float rTop, float gTop, float bTop,
                                          float nx, float ny, float nz, int light) {
        float u0 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.25F;
        float u1 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.75F;
        float v0 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.25F;
        float v1 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.75F;
        for (int side = -1; side <= 1; side += 2) {
            if (side > 0) {
                vc.addVertex(pose, bx0, by, bz0).setColor(rBot, gBot, bBot, 1.0F).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, bx1, by, bz1).setColor(rBot, gBot, bBot, 1.0F).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, tx1, ty, tz1).setColor(rTop, gTop, bTop, 1.0F).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
                vc.addVertex(pose, tx0, ty, tz0).setColor(rTop, gTop, bTop, 1.0F).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
            } else {
                vc.addVertex(pose, bx1, by, bz1).setColor(rBot, gBot, bBot, 1.0F).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -nx, ny, -nz);
                vc.addVertex(pose, bx0, by, bz0).setColor(rBot, gBot, bBot, 1.0F).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -nx, ny, -nz);
                vc.addVertex(pose, tx0, ty, tz0).setColor(rTop, gTop, bTop, 1.0F).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -nx, ny, -nz);
                vc.addVertex(pose, tx1, ty, tz1).setColor(rTop, gTop, bTop, 1.0F).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, -nx, ny, -nz);
            }
        }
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
        boolean unfold = (region == R_STONE);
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

    /**
     * Substrate-aware Spring Grass: organic feathered straw/turf bedding pads on non-grass floors + clustered swaying
     * meadow tufts with vertical root-to-tip hue-shifted gradients + delicate wildflowers.
     */
    private static void emitSpringGrass(PoseStack.Pose pose, VertexConsumer vc, RanchCache c, float animT) {
        int l = c.light()[0];
        // 1. Feathered organic straw/moss-soil bedding pads underneath clumps on non-grass floors (prevents jarring grass-on-sand look)
        float[] beds = c.beds();
        for (int i = 0; i < beds.length; i += 6) {
            float bx = beds[i], by = beds[i + 1] + 0.008F + (i % 3) * 0.0012F, bz = beds[i + 2];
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
                                    CorralZoneSavedData.CorralZone zone, List<CorralZoneSavedData.Vertex2D> pts, double[] ys, int[] li) {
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
                obox(pose, vc, cx, cz, y - 0.20F, top, ux, uz, len / segs * 0.52F + 0.05F, 0.32F + (h % 3) * 0.03F,
                        R_STONE, 0.94F + (h % 3) * 0.03F, li[i]);
            }

            // Corner SR2 white rounded anchor pad + two-tier cobblestone boulder (auto-yields if player decorates corner!)
            float ax = (float) a.x(), az = (float) a.z();
            IncineratorRenderer.cylinderAt(pose, vc, ax - (-uz) * inSign * 0.16F, az - ux * inSign * 0.16F,
                    ya - 0.12F, 0.46F, 0.40F, 0.18F, R_WHITE, 0.96F, 0.97F, 1.0F, li[i], false);
            if (!hasPlayerBlock(level, ax + (-uz) * inSign * 0.12F, ya + 0.15F, az + ux * inSign * 0.12F)) {
                obox(pose, vc, ax + (-uz) * inSign * 0.12F, az + ux * inSign * 0.12F,
                        ya - 0.20F, ya + 0.42F, 0.7071F, 0.7071F, 0.36F, 0.36F, R_STONE, 0.99F, li[i]);
                obox(pose, vc, ax + (-uz) * inSign * 0.16F, az + ux * inSign * 0.16F,
                        ya + 0.38F, ya + 0.54F, 0.3827F, 0.9239F, 0.22F, 0.20F, R_STONE, 0.99F, li[i]);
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
                                            float y0a, float y0b, float y1a, float y1b, int light) {
        float u0 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.25F;
        float u1 = IncineratorRenderer.u0(R_WHITE) + IncineratorRenderer.RW * 0.75F;
        float v0 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.25F;
        float v1 = IncineratorRenderer.v0(R_WHITE) + IncineratorRenderer.RH * 0.75F;
        for (int side = -1; side <= 1; side += 2) {
            float ax = side > 0 ? x0 : x1, az = side > 0 ? z0 : z1, ay0 = side > 0 ? y0a : y0b, ay1 = side > 0 ? y1a : y1b;
            float bx = side > 0 ? x1 : x0, bz = side > 0 ? z1 : z0, by0 = side > 0 ? y0b : y0a, by1 = side > 0 ? y1b : y1a;
            vc.addVertex(pose, ax, ay0, az).setColor(0.50F, 0.88F, 0.98F, 0.22F).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, bx, by0, bz).setColor(0.50F, 0.88F, 0.98F, 0.22F).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, bx, by1, bz).setColor(0.72F, 0.96F, 1.00F, 0.08F).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, ax, ay1, az).setColor(0.72F, 0.96F, 1.00F, 0.08F).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        }
    }

    /** SR2 pond pump snug against the white curb & stone rim (local, +Z faces into the water). */
    private static void emitPondPump(PoseStack.Pose pose, VertexConsumer vc, int l) {
        // White mounting platform & side braces
        rbox(pose, vc, -0.54F, 0.0F, -0.34F, 0.54F, 0.14F, 0.34F, R_WHITE, 0.95F, 0.96F, 0.99F, l);
        for (int s = -1; s <= 1; s += 2) {
            float x0 = s < 0 ? -0.52F : 0.36F, x1 = s < 0 ? -0.36F : 0.52F;
            rbox(pose, vc, x0, 0.14F, -0.30F, x1, 0.56F, 0.30F, R_WHITE, 1, 1, 1, l);
        }
        // Main ribbed SR2 blue pump drum + dark vent slats
        rbox(pose, vc, -0.38F, 0.14F, -0.26F, 0.38F, 0.52F, 0.26F, R_BLUE, 1, 1, 1, l);
        rbox(pose, vc, -0.30F, 0.52F, -0.20F, 0.30F, 0.60F, 0.20F, R_BLUE, 0.94F, 0.96F, 1.0F, l);
        for (int rib = -1; rib <= 1; rib++) {
            float rx = rib * 0.16F;
            rbox(pose, vc, rx - 0.03F, 0.22F, -0.275F, rx + 0.03F, 0.46F, -0.255F, R_NAVY, 1, 1, 1, l);
        }
        // Twin dark intake pipes bridging cleanly across the stone rim into the pond water
        for (int s = -1; s <= 1; s += 2) {
            float px = s * 0.16F;
            rbox(pose, vc, px - 0.055F, 0.20F, 0.24F, px + 0.055F, 0.32F, 0.78F, R_NAVY, 1, 1, 1, l);
            rbox(pose, vc, px - 0.055F, -0.10F, 0.68F, px + 0.055F, 0.30F, 0.78F, R_NAVY, 0.90F, 0.92F, 0.96F, l);
        }
        // Top pressure gauge dome + clean white spout nozzle pouring toward the pond
        rbox(pose, vc, -0.075F, 0.38F, 0.24F, 0.075F, 0.50F, 0.90F, R_WHITE, 0.94F, 0.96F, 1.0F, l);
        IncineratorRenderer.cylinderAt(pose, vc, 0, -0.02F, 0.58F, 0.13F, 0.11F, 0.16F, R_WHITE, 1, 1, 1, l, false);
        IncineratorRenderer.domeAt(pose, vc, 0, -0.02F, 0.74F, 0.11F, R_BLUE, l);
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
