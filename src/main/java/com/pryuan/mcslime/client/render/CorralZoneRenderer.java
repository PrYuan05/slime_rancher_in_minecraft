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
    private static final int CYL_SIDES = 16;

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        List<CorralZoneSavedData.CorralZone> zones = CorralZoneClientCache.getZones();
        if (zones.isEmpty()) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        // 1. Opaque 16-sided blue+lime posts
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX_POST), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                List<CorralZoneSavedData.Vertex2D> pts = resolvePostPoints(zone);
                float y0 = (float) zone.baseY();
                float postTop = y0 + (float) zone.wallHeight() + 0.35F;
                for (CorralZoneSavedData.Vertex2D p : pts) {
                    emitCylinder(pose, vc, (float) p.x(), y0 + 0.25F, (float) p.z(), 0.145F, postTop - (y0 + 0.25F), FULL_BRIGHT);
                }
            }
        });

        // 2. Opaque cream post bases, caps, and wall bottom curbs
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEX_CREAM), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                List<CorralZoneSavedData.Vertex2D> pts = resolvePostPoints(zone);
                float y0 = (float) zone.baseY();
                float postTop = y0 + (float) zone.wallHeight() + 0.35F;
                int n = pts.size();
                for (int i = 0; i < n; i++) {
                    CorralZoneSavedData.Vertex2D a = pts.get(i);
                    CorralZoneSavedData.Vertex2D b = pts.get((i + 1) % n);
                    emitBox(pose, vc, (float) a.x() - 0.19F, y0, (float) a.z() - 0.19F,
                            (float) a.x() + 0.19F, y0 + 0.25F, (float) a.z() + 0.19F, FULL_BRIGHT);
                    emitBox(pose, vc, (float) a.x() - 0.17F, postTop, (float) a.z() - 0.17F,
                            (float) a.x() + 0.17F, postTop + 0.22F, (float) a.z() + 0.17F, FULL_BRIGHT);
                    emitWallStrip(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                            y0, y0 + 0.18F, 0.06F, 1.0F, 1.0F, 1.0F, 1.0F, FULL_BRIGHT);
                }
            }
        });

        // 3. Translucent barrier_glass walls (arbitrary angle!)
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(TEX_GLASS), (pose, vc) -> {
            for (CorralZoneSavedData.CorralZone zone : zones) {
                List<CorralZoneSavedData.Vertex2D> pts = resolvePostPoints(zone);
                float y0 = (float) zone.baseY() + 0.18F;
                float y1 = (float) (zone.baseY() + zone.wallHeight());
                int n = pts.size();
                for (int i = 0; i < n; i++) {
                    CorralZoneSavedData.Vertex2D a = pts.get(i);
                    CorralZoneSavedData.Vertex2D b = pts.get((i + 1) % n);
                    emitDoubleSidedGlassQuad(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(),
                            y0, y1, 0.85F, FULL_BRIGHT);
                }
                if (zone.airNet()) emitAirNet(pose, vc, zone, pts, y1 + 0.05F);
                if (zone.solarShield()) emitSolarRoof(pose, vc, zone, pts, y1 + 0.45F);
            }
        });

        poseStack.popPose();
    }

    private static List<CorralZoneSavedData.Vertex2D> resolvePostPoints(CorralZoneSavedData.CorralZone zone) {
        if (!zone.circle()) {
            return zone.vertices();
        }
        int count = Math.max(10, Math.min(20, (int) Math.ceil(2.0 * Math.PI * zone.radius() / 2.2)));
        List<CorralZoneSavedData.Vertex2D> pts = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double ang = (2.0 * Math.PI * i) / count;
            pts.add(new CorralZoneSavedData.Vertex2D(
                    zone.centerX() + Math.cos(ang) * zone.radius(),
                    zone.centerZ() + Math.sin(ang) * zone.radius()));
        }
        return pts;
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

    /** Air Net upgrade: a light-blue rope grid (1-block mesh) spanning the top of the walls. */
    private static void emitAirNet(PoseStack.Pose pose, VertexConsumer vc, CorralZoneSavedData.CorralZone zone,
                                   List<CorralZoneSavedData.Vertex2D> pts, float y) {
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (CorralZoneSavedData.Vertex2D p : pts) {
            minX = Math.min(minX, p.x()); maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z()); maxZ = Math.max(maxZ, p.z());
        }
        float w = 0.05F;
        for (double gx = Math.ceil(minX); gx <= maxX; gx += 1.0) {
            for (double gz = Math.floor(minZ); gz < maxZ; gz += 0.5) {
                if (CorralZoneSavedData.isInsideHorizontally(zone, gx, gz) && CorralZoneSavedData.isInsideHorizontally(zone, gx, gz + 0.5)) {
                    quad(pose, vc, (float) gx - w, y, (float) gz, (float) gx + w, y, (float) gz, (float) gx + w, y, (float) gz + 0.5F,
                            (float) gx - w, y, (float) gz + 0.5F, 0, 1, 1, 0, 0.75F, 0.92F, 1.0F, 0.75F, 0, 1, 0, FULL_BRIGHT);
                    quad(pose, vc, (float) gx - w, y, (float) gz + 0.5F, (float) gx + w, y, (float) gz + 0.5F, (float) gx + w, y, (float) gz,
                            (float) gx - w, y, (float) gz, 0, 1, 1, 0, 0.75F, 0.92F, 1.0F, 0.75F, 0, -1, 0, FULL_BRIGHT);
                }
            }
        }
        for (double gz = Math.ceil(minZ); gz <= maxZ; gz += 1.0) {
            for (double gx = Math.floor(minX); gx < maxX; gx += 0.5) {
                if (CorralZoneSavedData.isInsideHorizontally(zone, gx, gz) && CorralZoneSavedData.isInsideHorizontally(zone, gx + 0.5, gz)) {
                    quad(pose, vc, (float) gx, y, (float) gz + w, (float) gx + 0.5F, y, (float) gz + w, (float) gx + 0.5F, y, (float) gz - w,
                            (float) gx, y, (float) gz - w, 0, 1, 1, 0, 0.75F, 0.92F, 1.0F, 0.75F, 0, 1, 0, FULL_BRIGHT);
                    quad(pose, vc, (float) gx, y, (float) gz - w, (float) gx + 0.5F, y, (float) gz - w, (float) gx + 0.5F, y, (float) gz + w,
                            (float) gx, y, (float) gz + w, 0, 1, 1, 0, 0.75F, 0.92F, 1.0F, 0.75F, 0, -1, 0, FULL_BRIGHT);
                }
            }
        }
    }

    /** Solar Shield upgrade: a warm translucent canopy over the corral. */
    private static void emitSolarRoof(PoseStack.Pose pose, VertexConsumer vc, CorralZoneSavedData.CorralZone zone,
                                      List<CorralZoneSavedData.Vertex2D> pts, float y) {
        double cx = 0, cz = 0;
        for (CorralZoneSavedData.Vertex2D p : pts) { cx += p.x(); cz += p.z(); }
        cx /= pts.size(); cz /= pts.size();
        float top = y + 0.6F;
        int n = pts.size();
        for (int i = 0; i < n; i++) {
            CorralZoneSavedData.Vertex2D a = pts.get(i), b = pts.get((i + 1) % n);
            quad(pose, vc, (float) a.x(), y, (float) a.z(), (float) b.x(), y, (float) b.z(), (float) cx, top, (float) cz,
                    (float) cx, top, (float) cz, 0, 1, 1, 0, 1.0F, 0.86F, 0.45F, 0.32F, 0, 1, 0, FULL_BRIGHT);
            quad(pose, vc, (float) b.x(), y, (float) b.z(), (float) a.x(), y, (float) a.z(), (float) cx, top, (float) cz,
                    (float) cx, top, (float) cz, 0, 1, 1, 0, 1.0F, 0.86F, 0.45F, 0.32F, 0, -1, 0, FULL_BRIGHT);
        }
    }

    private static void emitDoubleSidedGlassQuad(PoseStack.Pose pose, VertexConsumer vc,
                                                 float x0, float z0, float x1, float z1,
                                                 float y0, float y1, float alpha, int light) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float nx = -dz / len;
        float nz = dx / len;
        float uMax = Math.max(1.0F, Math.round(len));
        quad(pose, vc, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0, 0.0F, 1.0F, uMax, 0.0F, 1, 1, 1, alpha, nx, 0, nz, light);
        quad(pose, vc, x1, y0, z1, x0, y0, z0, x0, y1, z0, x1, y1, z1, 0.0F, 1.0F, uMax, 0.0F, 1, 1, 1, alpha, -nx, 0, -nz, light);
    }

    private static void emitWallStrip(PoseStack.Pose pose, VertexConsumer vc,
                                      float x0, float z0, float x1, float z1,
                                      float y0, float y1, float halfThick,
                                      float r, float g, float b, float a, int light) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = (float) Math.hypot(dx, dz);
        if (len < 1e-4F) return;
        float nx = (-dz / len) * halfThick;
        float nz = (dx / len) * halfThick;
        // Two sides + top
        quad(pose, vc, x0 + nx, y0, z0 + nz, x1 + nx, y0, z1 + nz, x1 + nx, y1, z1 + nz, x0 + nx, y1, z0 + nz,
                0, 1, 1, 0, r, g, b, a, nx, 0, nz, light);
        quad(pose, vc, x1 - nx, y0, z1 - nz, x0 - nx, y0, z0 - nz, x0 - nx, y1, z0 - nz, x1 - nx, y1, z1 - nz,
                0, 1, 1, 0, r, g, b, a, -nx, 0, -nz, light);
        quad(pose, vc, x0 - nx, y1, z0 - nz, x1 - nx, y1, z1 - nz, x1 + nx, y1, z1 + nz, x0 + nx, y1, z0 + nz,
                0, 1, 1, 0, r, g, b, a, 0, 1, 0, light);
    }

    private static void emitBox(PoseStack.Pose pose, VertexConsumer vc,
                                float x0, float y0, float z0, float x1, float y1, float z1, int light) {
        // Top
        quad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 0, light);
        // Bottom
        quad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, 1, 1, 0, 1, 1, 1, 1, 0, -1, 0, light);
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
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private CorralZoneRenderer() {}
}
