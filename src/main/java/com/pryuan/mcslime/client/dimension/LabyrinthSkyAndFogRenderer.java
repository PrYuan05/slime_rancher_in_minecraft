package com.pryuan.mcslime.client.dimension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Renders the Grey Labyrinth's 3-layer fog, 24-segment animated 360-degree Prisma sky band,
 * and dual-layer seamless parallax cloud sea (MC 26.3 OIT-compatible via {@link SubmitCustomGeometryEvent}).
 */
public final class LabyrinthSkyAndFogRenderer {
    private static final Identifier TEX_CLOUD_SEA = McSlimeMod.id("textures/environment/labyrinth_cloud_sea.png");
    private static final Identifier TEX_SKY_BAND = McSlimeMod.id("textures/environment/prisma_sky_band.png");
    private static final int FULL_BRIGHT = 0x00F000F0;

    private LabyrinthSkyAndFogRenderer() {}

    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !LabyrinthDimension.isLabyrinth(mc.level)) return;

        var camPos = event.getCamera().position();
        double camY = camPos.y;
        float blend = LabyrinthAtmosphereState.smoothBlend();
        float phase = (LabyrinthAtmosphereState.getAnimTicks() % 240L) / 240.0F;
        // each zone has its own sky colour (spec 2), blended across zone borders; the Prisma Core cycles a rainbow
        float corePhase = (LabyrinthAtmosphereState.getAnimTicks() % 600L) / 600.0F;
        float[] zone = LabyrinthAtmosphereState.zoneFogRgb(camPos.x, camPos.y, camPos.z, corePhase);
        float[] base = {
                Mth.lerp(0.75F, event.getRed(), zone[0]),
                Mth.lerp(0.75F, event.getGreen(), zone[1]),
                Mth.lerp(0.75F, event.getBlue(), zone[2])
        };
        // the Impossible Sky's deeper blue-violet haze, lavender up high (0 in every other zone: their fog is untouched)
        float skyShare = LabyrinthSkyLighting.skyShare(camPos.x, camPos.y, camPos.z);
        base = LabyrinthSkyLighting.blendFog(base, camY, skyShare);
        float[] rgb = LabyrinthAtmosphereState.computeFogRgb(base[0], base[1], base[2], camY, blend, phase, skyShare);
        // night (the Rainbow Island clock): every zone's fog, its plain sky and the cloud-dive mist cool to its indigo;
        // a Prisma disruption keeps half its rainbow
        rgb = LabyrinthNight.fog(rgb, camPos.x, camPos.y, camPos.z, LabyrinthNight.current() * (1.0F - 0.5F * blend));
        rgb = LabyrinthRoadClouds.fog(rgb, camPos, LabyrinthNight.current());
        event.setRed(rgb[0]);
        event.setGreen(rgb[1]);
        event.setBlue(rgb[2]);
    }

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !LabyrinthDimension.isLabyrinth(mc.level)) return;

        var camPos = event.getCamera().position();
        double camY = camPos.y;
        float renderDist = Math.max(32.0F, event.getFarPlaneDistance());
        float skyShare = LabyrinthSkyLighting.skyShare(camPos.x, camPos.y, camPos.z);
        float[] dists = LabyrinthAtmosphereState.computeFogDistances(renderDist, camY, LabyrinthAtmosphereState.smoothBlend(), skyShare);
        // the Dream Land's fog thins at night, so its lamps and purple grass carry
        float stretch = LabyrinthNight.fogStretch(camPos.x, camPos.y, camPos.z, LabyrinthNight.current());
        event.setNearPlaneDistance(LabyrinthRoadClouds.near(dists[0] * stretch, camPos));
        event.setFarPlaneDistance(LabyrinthRoadClouds.far(LabyrinthAtmosphereState.hideOtherZones(dists[1], LabyrinthSoftLight.zoneWeights(camPos.x, camPos.y, camPos.z)) * stretch, camPos));
        // the Sky's haze stops short of full, so far walls keep a trace of their own colour (other zones: alpha untouched)
        if (skyShare > 0.0F) {
            float cover = LabyrinthAtmosphereState.cloudCoverWeight(camY, skyShare) / 0.92F;   // in the clouds: full fog again
            float alpha = LabyrinthSkyLighting.fogAlpha(skyShare * (1.0F - cover) * (1.0F - LabyrinthAtmosphereState.smoothBlend()));
            event.getFogData().color.w = event.getFogData().color.w * alpha;
        }
    }

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !LabyrinthDimension.isLabyrinth(mc.level)) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        float blend = LabyrinthAtmosphereState.smoothBlend();
        float timeSec = LabyrinthAtmosphereState.getAnimTicks() / 20.0F;

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        // 1. Dual-layer parallax cloud sea (8x8 grid with quadratic radial fade from 55% to 100%). Over the Impossible
        // Sky it is drawn without the world fog (its deep haze would turn the whole sea violet) and fades toward a light
        // blue-violet instead; skyShare 0 (every other zone) keeps the plain fogged layers.
        float skyShare = LabyrinthSkyLighting.skyShare(cam.x, cam.y, cam.z);
        if (skyShare > 0.0F) renderSkyCloudFloor(collector, poseStack, cam.x, cam.y, cam.z, skyShare * (1.0F - blend));
        // over the Sky's floor a stack of thin lit slices makes soft, rounded puffs (LabyrinthCloudLight); every other
        // zone keeps its two plain layers at 28 and 31.5
        if (skyShare < 1.0F) {
            float plain = 1.0F - skyShare;
            renderCloudLayer(collector, plainCloudOrder(LOW_CLOUDS, cam.y), poseStack, cam.x, cam.z, LOW_CLOUDS, 240.0F, 96.0F, 0.90F * plain, timeSec * 0.012F, timeSec * 0.008F, blend);
            renderCloudLayer(collector, plainCloudOrder(HIGH_CLOUDS, cam.y), poseStack, cam.x, cam.z, HIGH_CLOUDS, 220.0F, 64.0F, 0.48F * plain, -timeSec * 0.018F, timeSec * 0.011F, blend);
        }
        if (skyShare > 0.0F) {
            if (!NO_SHEETS) {
                LabyrinthCloudTops.update(mc.level, cam.x, cam.z);
                renderSkyCloudStack(collector, poseStack, cam.x, cam.y, cam.z, LabyrinthCloudTops.FADE_END + 2.0F, LabyrinthCloudLight.TILE,
                        skyShare, timeSec * 0.012F, timeSec * 0.008F, blend);
            }
        }

        // 2. 24-segment 360-degree Prisma sky ribbon (visible when disruption blends in)
        if (blend > 0.02F) {
            renderSkyRainbowBand(collector, poseStack, (float) cam.x, (float) cam.y + 42.0F, (float) cam.z, 200.0F, blend, timeSec);
        }

        poseStack.popPose();
    }

    private static final float FLOOR_RADIUS = 300.0F;   // a 30 x 30 grid of 20-block cells
    private static final int FLOOR_GRID = 30;

    /**
     * The Impossible Sky's cloud sea as SR2 shows it (104/105): a bright white-blue floor just over the cloud blocks,
     * drawn without world fog so the deep haze never reaches it. White-blue close by, easing into the horizon's light
     * blue-lavender by the rim, where the sky dome's own floor carries on. Pillars and walkways stand in front of it
     * (depth-tested); the puff layers draw over it. From inside the clouds the cloud-dive mist takes over.
     */
    static void renderSkyCloudFloor(SubmitNodeCollector collector, PoseStack poseStack, double cx, double cy, double cz, float share) {
        float y = LabyrinthSkyLighting.CLOUD_SURFACE_Y;
        float dy = (float) (y - cy);
        if (dy > -0.5F) return;   // at or under the cloud tops
        float alpha = 0.97F * share * (1.0F - LabyrinthAtmosphereState.cloudCoverWeight(cy, share) / 0.92F);
        if (alpha <= 0.005F) return;
        float step = (FLOOR_RADIUS * 2.0F) / FLOOR_GRID;
        float x0 = (float) cx - FLOOR_RADIUS, z0 = (float) cz - FLOOR_RADIUS;
        submitAfterTerrain(collector, FLOOR, poseStack, LabyrinthSkyDome.floorType(), (pose, vc) -> {
            for (int gx = 0; gx < FLOOR_GRID; gx++) {
                for (int gz = 0; gz < FLOOR_GRID; gz++) {
                    float xa = x0 + gx * step, xb = xa + step, za = z0 + gz * step, zb = za + step;
                    floorVertex(vc, pose, xa, y, za, cx, cy, cz, alpha);
                    floorVertex(vc, pose, xa, y, zb, cx, cy, cz, alpha);
                    floorVertex(vc, pose, xb, y, zb, cx, cy, cz, alpha);
                    floorVertex(vc, pose, xb, y, za, cx, cy, cz, alpha);
                }
            }
        });
    }

    private static void floorVertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, double cx, double cy, double cz, float alpha) {
        float rx = (float) (x - cx), ry = (float) (y - cy), rz = (float) (z - cz);
        float flat = Mth.sqrt(rx * rx + rz * rz);
        float dist = Mth.sqrt(flat * flat + ry * ry);
        float[] c = LabyrinthSkyLighting.cloudFloorRgb(cy, dist);
        // the square's corners fade out past the radius, onto the dome's floor of the same colour
        float edge = Mth.clamp((FLOOR_RADIUS - flat) / (FLOOR_RADIUS * 0.12F), 0.0F, 1.0F);
        vc.addVertex(pose, x, y, z).setColor(c[0], c[1], c[2], alpha * edge * LabyrinthSkyLighting.cloudFloorAlpha(dist));
    }

    /**
     * The orders of the rainbow band in the sky and of the plain clouds. They write depth and everything else see-through is nearer than they are,
     * so they come before all of it: sharing order 0 with gates and geysers, they came before them or after them, differently each time the game starts.
     */
    static final int SKY_BAND = -7, FAR_CLOUDS = -6, NEAR_CLOUDS = -5;
    static final float LOW_CLOUDS = 28.0F, HIGH_CLOUDS = 31.5F;

    /**
     * The layer farther from the eye comes first, each with an order of its own. In one order the game sorts the cells of both by distance, and as the
     * cells differ in size some of the nearer layer came first there and, writing depth, cut strips out of the farther one: a grid of lines on the sea.
     */
    static int plainCloudOrder(float y, double eyeY) {
        return (y == LOW_CLOUDS) == (eyeY > (LOW_CLOUDS + HIGH_CLOUDS) / 2) ? FAR_CLOUDS : NEAR_CLOUDS;
    }

    /** The orders of what {@link #submitAfterTerrain} queues: the cloud sea, then the radiant beams over it. Particles are at 0, after them. */
    static final int FLOOR = -4, SLICES = -3, BEAMS = -2, BEAM_SPOTS = -1;

    /**
     * Queues custom geometry in vanilla's after-translucent-terrain phase (where particles draw), not the translucent
     * custom-geometry phase before it: the cloud blocks are translucent terrain, so anything drawn before them over
     * the sea is painted over. With improved transparency (OIT) every phase is the same, so the plain submit is kept.
     * The lower order draws first. No two of these may share one: within an order the game takes the render types as its
     * hash map holds them, differently each time it starts.
     */
    static void submitAfterTerrain(SubmitNodeCollector collector, int order, PoseStack poseStack, net.minecraft.client.renderer.rendertype.RenderType type,
                                           SubmitNodeCollector.CustomGeometryRenderer renderer) {
        if (collector instanceof net.minecraft.client.renderer.SubmitNodeStorage storage) {
            storage.order(order).afterTerrain.submit(new net.minecraft.client.renderer.feature.CustomFeatureRenderer.Submit(poseStack.last().copy(), type, renderer));
        } else {
            collector.order(order).submitCustomGeometry(poseStack, type, renderer);
        }
    }

    /**
     * The Impossible Sky's cloud sea: {@link LabyrinthCloudLight#SLICES} thin sheets over the floor, all on one density
     * field (the same texture mapping and drift), so the shader's rising thresholds stack them into rounded puffs. No
     * world fog: each sheet fades to {@link LabyrinthSkyLighting#cloudHazeRgb} far out (SR2 105: white underfoot, blue
     * toward the arches). One submit, so the sheets are depth-sorted together. Only over the cloud blocks' mounds
     * ({@link LabyrinthCloudTops}), so the sheets cover just the window around the camera that it maps.
     */
    static void renderSkyCloudStack(SubmitNodeCollector collector, PoseStack poseStack, double cx, double cy, double cz,
                                            float radius, float tileSize, float share, float uScroll, float vScroll, float blend) {
        float[] tint = cloudTint(uScroll, blend);
        float[] haze = LabyrinthSkyLighting.cloudHazeRgb(cy);
        float day = 1.0F - LabyrinthNight.current();
        int grid = 4;
        float step = (radius * 2.0F) / grid;
        float x0 = (float) cx - radius;
        float z0 = (float) cz - radius;
        submitAfterTerrain(collector, SLICES, poseStack, LabyrinthSkyDome.cloudSliceType(TEX_CLOUD_SEA), (pose, vc) -> {
            for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
                float h = LabyrinthCloudLight.sliceH(i);
                float y = LabyrinthSkyLighting.CLOUD_SURFACE_Y + LabyrinthCloudLight.sliceOffset(i);
                float dy = (float) (y - cy);
                float minTop = LabyrinthCloudTops.encodeMinTop(LabyrinthCloudTops.minTop(y));
                float[] own = DEBUG_SHEETS ? debugHue(h) : LabyrinthCloudLight.sliceRgb(h);
                float[] col = {tint[0] * own[0], tint[1] * own[1], tint[2] * own[2]};
                float maxAlpha = (DEBUG_SHEETS ? 0.6F : LabyrinthCloudLight.sliceAlpha(h)) * share;
                for (int gx = 0; gx < grid; gx++) {
                    for (int gz = 0; gz < grid; gz++) {
                        float xa = x0 + gx * step, xb = xa + step, za = z0 + gz * step, zb = za + step;
                        // flat opacity: the shader fades the sheets out toward the edge of the mound-top map
                        float a00 = maxAlpha, a10 = maxAlpha, a11 = maxAlpha, a01 = maxAlpha;
                        float ua = xa / tileSize + uScroll, ub = xb / tileSize + uScroll;
                        float va = za / tileSize + vScroll, vb = zb / tileSize + vScroll;
                        sliceVertex(vc, pose, xa, y, za, ua, va, a00, col, haze, xa - (float) cx, dy, za - (float) cz, h, day, minTop);
                        sliceVertex(vc, pose, xa, y, zb, ua, vb, a01, col, haze, xa - (float) cx, dy, zb - (float) cz, h, day, minTop);
                        sliceVertex(vc, pose, xb, y, zb, ub, vb, a11, col, haze, xb - (float) cx, dy, zb - (float) cz, h, day, minTop);
                        sliceVertex(vc, pose, xb, y, za, ub, va, a10, col, haze, xb - (float) cx, dy, za - (float) cz, h, day, minTop);
                    }
                }
            }
        });
    }

    /** Review aid, {@code MCSLIME_CLOUD_SHEETS=0}: no cloud sheets, only the cloud blocks (before/after in one build). */
    private static final boolean NO_SHEETS = "0".equals(System.getenv("MCSLIME_CLOUD_SHEETS"));

    /** Review aid, {@code MCSLIME_CLOUD_DEBUG=1}: each sheet a strong hue by its height (red low .. violet high). */
    private static final boolean DEBUG_SHEETS = "1".equals(System.getenv("MCSLIME_CLOUD_DEBUG"));

    private static float[] debugHue(float h) {
        int c = java.awt.Color.HSBtoRGB(0.8F * h, 0.9F, 1.0F);
        return new float[]{((c >> 16) & 255) / 255.0F, ((c >> 8) & 255) / 255.0F, (c & 255) / 255.0F};
    }

    private static void sliceVertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, float alpha,
                                    float[] col, float[] haze, float rx, float ry, float rz, float h, float day, float minTop) {
        float f = LabyrinthSkyLighting.cloudHazeAmount(Mth.sqrt(rx * rx + ry * ry + rz * rz));
        vc.addVertex(pose, x, y, z).setUv(u, v).setColor(Mth.lerp(f, col[0], haze[0]), Mth.lerp(f, col[1], haze[1]),
                Mth.lerp(f, col[2], haze[2]), alpha).setNormal(h, day, minTop);
    }

    private static float[] cloudTint(float uScroll, float blend) {
        float[] tint = LabyrinthNight.cloudTint(LabyrinthNight.current());
        if (blend > 0.01F) {
            float[] rainbow = LabyrinthAtmosphereState.sampleDisruptionRainbow((uScroll * 2.0F) % 1.0F);
            float w = blend * 0.35F;
            tint[0] = Mth.lerp(w, tint[0], rainbow[0] * tint[0]);
            tint[1] = Mth.lerp(w, tint[1], rainbow[1] * tint[1]);
            tint[2] = Mth.lerp(w, tint[2], rainbow[2] * tint[2]);
        }
        return tint;
    }

    static void renderCloudLayer(SubmitNodeCollector collector, int order, PoseStack poseStack,
                                         double cx, double cz, float y, float radius, float tileSize,
                                         float maxAlpha, float uScroll, float vScroll, float blend) {
        float[] tint = cloudTint(uScroll, blend);   // white (dim blue-violet at night), a rainbow touch in a disruption

        int grid = 8;
        float step = (radius * 2.0F) / grid;
        float x0 = (float) cx - radius;
        float z0 = (float) cz - radius;

        collector.order(order).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEX_CLOUD_SEA), (pose, vc) -> {
            for (int gx = 0; gx < grid; gx++) {
                for (int gz = 0; gz < grid; gz++) {
                    float xa = x0 + gx * step;
                    float xb = xa + step;
                    float za = z0 + gz * step;
                    float zb = za + step;

                    float a00 = cloudVertexAlpha(xa - (float) cx, za - (float) cz, radius, maxAlpha);
                    float a10 = cloudVertexAlpha(xb - (float) cx, za - (float) cz, radius, maxAlpha);
                    float a11 = cloudVertexAlpha(xb - (float) cx, zb - (float) cz, radius, maxAlpha);
                    float a01 = cloudVertexAlpha(xa - (float) cx, zb - (float) cz, radius, maxAlpha);
                    if (a00 <= 0.005F && a10 <= 0.005F && a11 <= 0.005F && a01 <= 0.005F) continue;

                    float ua = xa / tileSize + uScroll;
                    float ub = xb / tileSize + uScroll;
                    float va = za / tileSize + vScroll;
                    float vb = zb / tileSize + vScroll;

                    emitQuad(vc, pose,
                            xa, y, za, ua, va, tint[0], tint[1], tint[2], a00,
                            xa, y, zb, ua, vb, tint[0], tint[1], tint[2], a01,
                            xb, y, zb, ub, vb, tint[0], tint[1], tint[2], a11,
                            xb, y, za, ub, va, tint[0], tint[1], tint[2], a10);
                }
            }
        });
    }

    private static float cloudVertexAlpha(float dx, float dz, float radius, float maxAlpha) {
        float frac = Mth.sqrt(dx * dx + dz * dz) / radius;
        if (frac >= 1.0F) return 0.0F;
        if (frac <= 0.55F) return maxAlpha;
        float t = 1.0F - (frac - 0.55F) / 0.45F;
        return maxAlpha * t * t;
    }

    static void renderSkyRainbowBand(SubmitNodeCollector collector, PoseStack poseStack,
                                             float cx, float y, float cz, float radius, float blend, float timeSec) {
        int segs = 24;
        float bandHeight = 22.0F;
        collector.order(SKY_BAND).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEX_SKY_BAND), (pose, vc) -> {
            for (int i = 0; i < segs; i++) {
                float a0 = (float) (i * Math.PI * 2.0 / segs);
                float a1 = (float) ((i + 1) * Math.PI * 2.0 / segs);
                float x0 = cx + Mth.cos(a0) * radius;
                float z0 = cz + Mth.sin(a0) * radius;
                float x1 = cx + Mth.cos(a1) * radius;
                float z1 = cz + Mth.sin(a1) * radius;

                float phase0 = (i / (float) segs + timeSec * 0.05F) % 1.0F;
                float phase1 = ((i + 1) / (float) segs + timeSec * 0.05F) % 1.0F;
                float[] c0 = LabyrinthAtmosphereState.sampleDisruptionRainbow(phase0);
                float[] c1 = LabyrinthAtmosphereState.sampleDisruptionRainbow(phase1);
                float alpha = blend * 0.72F;

                emitQuad(vc, pose,
                        x0, y, z0, 0.0F, 0.0F, c0[0], c0[1], c0[2], alpha,
                        x0, y + bandHeight, z0, 0.0F, 1.0F, c0[0], c0[1], c0[2], 0.05F * blend,
                        x1, y + bandHeight, z1, 1.0F, 1.0F, c1[0], c1[1], c1[2], 0.05F * blend,
                        x1, y, z1, 1.0F, 0.0F, c1[0], c1[1], c1[2], alpha);
            }
        });
    }

    private static void emitQuad(VertexConsumer vc, PoseStack.Pose pose,
                                 float x0, float y0, float z0, float u0, float v0, float r0, float g0, float b0, float a0,
                                 float x1, float y1, float z1, float u1, float v1, float r1, float g1, float b1, float a1,
                                 float x2, float y2, float z2, float u2, float v2, float r2, float g2, float b2, float a2,
                                 float x3, float y3, float z3, float u3, float v3, float r3, float g3, float b3, float a3) {
        vc.addVertex(pose, x0, y0, z0).setColor(r0, g0, b0, a0).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r1, g1, b1, a1).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(r2, g2, b2, a2).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(r3, g3, b3, a3).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }
}
