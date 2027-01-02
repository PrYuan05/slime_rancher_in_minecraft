package com.pryuan.mcslime.client.dimension;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.exploration.ExplorationClientState;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.mechanic.rising.CloudSea;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;

/**
 * Draws the sea of clouds over the road to the Prisma Core ({@link CloudSea}) and lets it go down when the rainbow ball has been pressed: one surface of
 * round heads, without holes, so that nothing of the road is seen through it. Far off it is coarser. Inside it there is only white.
 */
public final class LabyrinthRoadClouds {
    private LabyrinthRoadClouds() {}

    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/labyrinth_road_clouds"))
            .withVertexShader(McSlimeMod.id("core/road_clouds"))
            .withFragmentShader(McSlimeMod.id("core/road_clouds"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build();
    private static @Nullable RenderType type;

    private static RenderType type() {
        if (type == null) type = RenderType.create("mcslime_labyrinth_road_clouds", RenderSetup.builder(PIPELINE).createRenderSetup());
        return type;
    }

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) { event.registerPipeline(PIPELINE); }

    /** SR2's own, before and after the press: almost white, a little pink, on the side of the light, blue lilac down between the heads. */
    private static final float[] LIT = {1.0F, 0.945F, 0.975F}, SHADE = {0.52F, 0.55F, 0.80F}, WITHIN = {0.90F, 0.87F, 0.95F};
    /** Cells of a tile's side, and how far off a tile is drawn with every second and every fourth height only. */
    private static final int TILE = 16;
    private static final double HALF = 100.0D, QUARTER = 210.0D;
    /** Nobody sees farther than the chunks go. */
    private static final double FAR = 420.0D;
    private static final float SKIRT = 5.0F;

    /** Ticks since the press; none before it. Who comes into a world where it was pressed long ago finds the clouds down. */
    private static int ticks;
    private static boolean wasUp;

    private static RisingRoute.@Nullable Clouds here() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null || mc.player == null || !LabyrinthDimension.isLabyrinth(mc.level) ? null : RisingRoutes.clouds();
    }

    public static void clientTick() {
        RisingRoute.Clouds c = here();
        if (c == null) {
            ticks = 0;
            wasUp = false;
            return;
        }
        if (!Minecraft.getInstance().level.tickRateManager().runsNormally()) return;
        if (!ExplorationClientState.isUnlocked(c.flag())) {
            ticks = 0;
            wasUp = Minecraft.getInstance().player.tickCount > 60;   // the flags come a little after the player does
        } else ticks = wasUp ? Math.min(ticks + 1, CloudSea.TICKS) : CloudSea.TICKS;
    }

    private static float gone() {
        float part = ticks > 0 && ticks < CloudSea.TICKS ? Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false) : 0;
        return (float) CloudSea.gone(ticks + part);
    }

    // --- within them

    private static float within(Vec3 cam) {
        RisingRoute.Clouds c = here();
        if (c == null) return 0;
        double top = CloudSea.CORE_ROAD.top(cam.x - c.by().getX(), cam.z - c.by().getZ(), gone());
        return top <= CloudSea.UNDER + 3 ? 0 : (float) Mth.clamp((top + c.by().getY() - cam.y + 0.5D) / 3.0D, 0.0D, 1.0D);
    }

    static float[] fog(float[] rgb, Vec3 cam, float night) {
        float w = within(cam);
        if (w <= 0) return rgb;
        float[] tint = LabyrinthNight.cloudTint(night);
        return new float[] {Mth.lerp(w, rgb[0], WITHIN[0] * tint[0]), Mth.lerp(w, rgb[1], WITHIN[1] * tint[1]), Mth.lerp(w, rgb[2], WITHIN[2] * tint[2])};
    }

    static float near(float near, Vec3 cam) { return Mth.lerp(within(cam), near, 0.5F); }

    static float far(float far, Vec3 cam) { return Mth.lerp(within(cam), far, 9.0F); }

    // --- their surface

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        RisingRoute.Clouds c = here();
        if (c == null) return;
        var camera = event.getLevelRenderState().cameraRenderState;
        CloudSea sea = CloudSea.CORE_ROAD;
        double cx = camera.pos.x - c.by().getX(), cy = camera.pos.y - c.by().getY(), cz = camera.pos.z - c.by().getZ();
        if (cx < sea.lowX - FAR || cz < sea.lowZ - FAR || cx > sea.lowX + sea.wide * sea.step + FAR || cz > sea.lowZ + sea.deep * sea.step + FAR) return;
        float gone = gone();
        float[] tint = LabyrinthNight.cloudTint(LabyrinthNight.current());
        Frustum seen = camera.cullFrustum;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cx, -cy, -cz);
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        collector.order(0).submitCustomGeometry(pose, type(), (at, to) -> {
            Sheet sheet = new Sheet(sea, gone, tint, at, to);
            for (int i = 0; i < sea.wide; i += TILE) {
                for (int k = 0; k < sea.deep; k += TILE) {
                    int every = every(sea, i, k, cx, cz);
                    if (every == 0) continue;
                    AABB box = new AABB(sea.lowX + i * sea.step, CloudSea.UNDER - SKIRT, sea.lowZ + k * sea.step, sea.lowX + (i + TILE + 1) * sea.step, 180, sea.lowZ + (k + TILE + 1) * sea.step);
                    if (!seen.isVisible(box.move(c.by()))) continue;
                    sheet.tile(i, k, every);
                    // where the next tile is of another measure their edges do not meet: a strip hangs down from each
                    if (every(sea, i - TILE, k, cx, cz) != every) sheet.skirt(i, k, 0, every);
                    if (every(sea, i + TILE, k, cx, cz) != every) sheet.skirt(i + TILE, k, 0, every);
                    if (every(sea, i, k - TILE, cx, cz) != every) sheet.skirt(i, k, 1, every);
                    if (every(sea, i, k + TILE, cx, cz) != every) sheet.skirt(i, k + TILE, 1, every);
                }
            }
        });
        pose.popPose();
    }

    /** Which heights of a tile are drawn: every one, every second, every fourth; 0 if it is too far off. */
    private static int every(CloudSea sea, int i, int k, double cx, double cz) {
        double d = Math.hypot(sea.lowX + (i + TILE / 2) * sea.step - cx, sea.lowZ + (k + TILE / 2) * sea.step - cz);
        return d < HALF ? 1 : d < QUARTER ? 2 : d < FAR ? 4 : 0;
    }

    private record Sheet(CloudSea sea, float gone, float[] tint, PoseStack.Pose at, VertexConsumer to) {
        private float y(int i, int k) { return Math.max(sea.top(i, k, gone), CloudSea.UNDER); }

        private void corner(int i, int k, float down) {
            float l = sea.light(i, k, gone);
            to.addVertex(at, sea.lowX + (i + 0.5F) * sea.step, y(i, k) - down, sea.lowZ + (k + 0.5F) * sea.step)
                    .setColor(Mth.lerp(l, SHADE[0], LIT[0]) * tint[0], Mth.lerp(l, SHADE[1], LIT[1]) * tint[1], Mth.lerp(l, SHADE[2], LIT[2]) * tint[2], 1.0F);
        }

        void tile(int i0, int k0, int n) {
            for (int i = i0; i < i0 + TILE; i += n) {
                for (int k = k0; k < k0 + TILE; k += n) {
                    if (y(i, k) <= CloudSea.UNDER && y(i + n, k) <= CloudSea.UNDER && y(i, k + n) <= CloudSea.UNDER && y(i + n, k + n) <= CloudSea.UNDER) continue;
                    // along the crease, not across it: a quad is two triangles
                    boolean turned = Math.abs(y(i, k) - y(i + n, k + n)) > Math.abs(y(i + n, k) - y(i, k + n));
                    if (turned) corner(i + n, k, 0);
                    corner(i, k, 0);
                    corner(i, k + n, 0);
                    corner(i + n, k + n, 0);
                    if (!turned) corner(i + n, k, 0);
                }
            }
        }

        void skirt(int i, int k, int alongX, int n) {
            for (int s = 0; s < TILE; s += n) {
                int i0 = i + alongX * s, k0 = k + (1 - alongX) * s, i1 = i0 + alongX * n, k1 = k0 + (1 - alongX) * n;
                if (y(i0, k0) <= CloudSea.UNDER && y(i1, k1) <= CloudSea.UNDER) continue;   // no cloud, no strip: it showed as a white bar on the clouds below
                corner(i0, k0, 0);
                corner(i1, k1, 0);
                corner(i1, k1, SKIRT);
                corner(i0, k0, SKIRT);
            }
        }
    }
}
