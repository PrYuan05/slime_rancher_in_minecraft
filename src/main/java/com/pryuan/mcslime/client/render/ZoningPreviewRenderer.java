package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.item.RanchZoningToolItem;
import com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Live preview while holding the Ranch Zoning Tool: the posts and edges placed so far, a dashed edge to
 * where you are aiming (and back to the first post once it can close), the circle that the next click
 * would make, or the 9x9 garden plot footprint. Colours: cyan = ok, green = will close / valid,
 * red = too small or too big.
 */
public final class ZoningPreviewRenderer {
    private static int mode = 0;
    private static List<Vertex2D> draft = List.of();
    private static double baseY = 0;

    public static void setDraft(int m, List<Vertex2D> pts, double y) {
        mode = m;
        draft = new ArrayList<>(pts);
        baseY = y;
    }

    public static int mode() { return mode; }

    public static boolean hasDraft() { return !draft.isEmpty(); }

    private static final int FULL = 0x00F000F0;

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getMainHandItem().getItem() instanceof RanchZoningToolItem)) return;
        Vec3 cursor = null;
        double cursorY = baseY;
        if (mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
            Vec3 l = bh.getLocation();
            double x = l.x, z = l.z;
            if (!mc.player.isShiftKeyDown()) {
                x = Math.round(x * 2.0) / 2.0;
                z = Math.round(z * 2.0) / 2.0;
            }
            cursor = new Vec3(x, bh.getBlockPos().getY() + 1.0, z);
            cursorY = cursor.y;
            if (draft.isEmpty()) baseY = cursorY;
        }
        final Vec3 cur = cursor;
        final double y0 = draft.isEmpty() ? cursorY : baseY;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        event.getSubmitNodeCollector().submitCustomGeometry(ps, RenderTypes.entityTranslucentEmissive(SlimeBodyMesh.WHITE), (pose, vc) -> {
            float t = (System.currentTimeMillis() % 1000L) / 1000f;
            if (mode == RanchZoningToolItem.DrawMode.GARDEN.ordinal()) {
                if (mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
                    int bx = bh.getBlockPos().getX(), by = bh.getBlockPos().getY(), bz = bh.getBlockPos().getZ();
                    float yy = by + 1.02f;
                    flat(pose, vc, bx - 3, bz - 3, bx + 4, bz + 4, yy, 0.47f, 0.29f, 0.16f, 0.45f);      // 7x7 soil bed
                    frame(pose, vc, bx - 4, bz - 4, bx + 5, bz + 5, yy, 0.12f, 0.97f, 0.95f, 0.9f, 0.85f);
                    frame(pose, vc, bx - 3, bz - 3, bx + 4, bz + 4, yy + 0.01f, 0.06f, 0.6f, 0.9f, 0.5f, 0.8f);
                }
                return;
            }
            List<Vertex2D> pts = draft;
            float py = (float) y0;
            for (int i = 0; i < pts.size(); i++) {
                Vertex2D p = pts.get(i);
                boolean firstHot = i == 0 && pts.size() >= 3 && cur != null && Math.hypot(cur.x - p.x(), cur.z - p.z()) <= 1.25;
                post(pose, vc, (float) p.x(), py, (float) p.z(), firstHot ? 0.45f : 0.35f, firstHot ? 1.0f : 0.95f, firstHot ? 0.5f : 1.0f);
            }
            if (mode == RanchZoningToolItem.DrawMode.CIRCLE.ordinal()) {
                if (!pts.isEmpty() && cur != null) {
                    Vertex2D c = pts.get(0);
                    double r = Math.hypot(cur.x - c.x(), cur.z - c.z());
                    boolean ok = r >= 2.0 && r <= 8.5;
                    int n = 40;
                    for (int i = 0; i < n; i++) {
                        double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n;
                        wall(pose, vc, (float) (c.x() + Math.cos(a0) * r), (float) (c.z() + Math.sin(a0) * r),
                                (float) (c.x() + Math.cos(a1) * r), (float) (c.z() + Math.sin(a1) * r), py, 1.4f,
                                ok ? 0.45f : 1.0f, ok ? 0.95f : 0.35f, ok ? 0.85f : 0.35f, 0.35f);
                    }
                } else if (cur != null) {
                    post(pose, vc, (float) cur.x, (float) cur.y, (float) cur.z, 0.6f, 0.9f, 1.0f);
                }
                return;
            }
            // polygon: placed edges, edge to the cursor, closing edge
            for (int i = 0; i + 1 < pts.size(); i++) {
                Vertex2D a = pts.get(i), b = pts.get(i + 1);
                wall(pose, vc, (float) a.x(), (float) a.z(), (float) b.x(), (float) b.z(), py, 1.4f, 0.45f, 0.85f, 1.0f, 0.45f);
            }
            if (cur != null) {
                if (!pts.isEmpty()) {
                    Vertex2D last = pts.get(pts.size() - 1);
                    dashed(pose, vc, last.x(), last.z(), cur.x, cur.z, py, t, 0.7f, 0.95f, 1.0f);
                    if (pts.size() >= 2) {
                        Vertex2D first = pts.get(0);
                        dashed(pose, vc, cur.x, cur.z, first.x(), first.z(), py, t, 0.5f, 1.0f, 0.55f);
                    }
                } else {
                    post(pose, vc, (float) cur.x, (float) cur.y, (float) cur.z, 0.6f, 0.9f, 1.0f);
                }
            }
        });
        ps.popPose();
    }

    private static void dashed(PoseStack.Pose pose, VertexConsumer vc, double x0, double z0, double x1, double z1,
                               float y, float t, float r, float g, float b) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        int n = Math.max(1, (int) (len / 0.5));
        for (int i = 0; i < n; i++) {
            if ((i + (int) (t * 4)) % 2 == 1) continue;
            double a = (double) i / n, c = (double) (i + 1) / n;
            wall(pose, vc, (float) (x0 + (x1 - x0) * a), (float) (z0 + (z1 - z0) * a),
                    (float) (x0 + (x1 - x0) * c), (float) (z0 + (z1 - z0) * c), y, 0.9f, r, g, b, 0.55f);
        }
    }

    private static void post(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float r, float g, float b) {
        float s = 0.12f, h = 1.8f;
        box(pose, vc, x - s, y, z - s, x + s, y + h, z + s, r, g, b, 0.9f);
        box(pose, vc, x - s * 1.6f, y + h, z - s * 1.6f, x + s * 1.6f, y + h + 0.2f, z + s * 1.6f, 0.98f, 0.95f, 0.85f, 0.95f);
    }

    private static void wall(PoseStack.Pose pose, VertexConsumer vc, float x0, float z0, float x1, float z1, float y, float h,
                             float r, float g, float b, float a) {
        float dx = x1 - x0, dz = z1 - z0;
        float l = (float) Math.hypot(dx, dz);
        if (l < 1e-4f) return;
        float nx = -dz / l, nz = dx / l;
        q(pose, vc, x0, y, z0, x1, y, z1, x1, y + h, z1, x0, y + h, z0, r, g, b, a, nx, 0, nz);
        // single quad: entityTranslucent does not cull, a coplanar back copy would z-fight (flicker)
    }

    private static void flat(PoseStack.Pose pose, VertexConsumer vc, float x0, float z0, float x1, float z1, float y,
                             float r, float g, float b, float a) {
        q(pose, vc, x0, y, z1, x1, y, z1, x1, y, z0, x0, y, z0, r, g, b, a, 0, 1, 0);
    }

    private static void frame(PoseStack.Pose pose, VertexConsumer vc, float x0, float z0, float x1, float z1, float y, float w,
                              float r, float g, float b, float a) {
        flat(pose, vc, x0, z0, x1, z0 + w, y, r, g, b, a);
        flat(pose, vc, x0, z1 - w, x1, z1, y, r, g, b, a);
        flat(pose, vc, x0, z0, x0 + w, z1, y, r, g, b, a);
        flat(pose, vc, x1 - w, z0, x1, z1, y, r, g, b, a);
    }

    private static void box(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                            float r, float g, float b, float a) {
        q(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a, 0, 1, 0);
        q(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a, 0, 0, -1);
        q(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a, 0, 0, 1);
        q(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a, -1, 0, 0);
        q(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a, 1, 0, 0);
    }

    private static void q(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                          float x2, float y2, float z2, float x3, float y3, float z3, float r, float g, float b, float a,
                          float nx, float ny, float nz) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(pose, nx, ny, nz);
    }

    private ZoningPreviewRenderer() {}
}
