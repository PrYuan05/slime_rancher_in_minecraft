package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.disruption.FlameWall;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the walls of rainbow flames. {@link #burn} says which burn now; a new one rises out of the floor and one that is no longer named sinks into
 * it. A wall is two sheets one behind the other, crumbs of colour that rise from it and its light on the floor round it, all painted by
 * {@code rainbow_flames.fsh}; the world's blocks are only looked at for the floor.
 */
public final class RainbowFlames {
    private static final RenderPipeline.Snippet SNIPPET = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withVertexShader(McSlimeMod.id("core/rainbow_flames"))
            .withFragmentShader(McSlimeMod.id("core/rainbow_flames"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withCull(false)
            .buildSnippet();
    /** The shader's colours are already weighed by their alpha, so one draw can both cover and add light. */
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(SNIPPET)
            .withLocation(McSlimeMod.id("pipeline/rainbow_flames"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();
    private static final OitPipelineSet OIT = OitPipelineSet.builder(McSlimeMod.id("rainbow_flames"), RenderPipeline.builder(SNIPPET)).build();
    private static final RenderType TYPE = RenderType.create("mcslime_rainbow_flames",
            RenderSetup.builder(PIPELINE).setOitPipelines(OIT).sortOnUpload().createRenderSetup());

    /** As in the shader: what tells the front sheet and the floor from the rest. */
    private static final float FRONT = 64.0F, FLOOR = -128.0F;
    /** The front sheet is lower than the back one, and so far before it. */
    private static final float LOWER = 0.88F, APART = 0.45F;
    /**
     * How many ticks a wall takes until it burns as it should, and until it is out; and how many pass before its floor is looked at again.
     * Timed from the user's SR2 recording: crumbs and light for 1 s, up to its top in 0.9 s, and then it cools from fire to its colours.
     */
    private static final int KINDLES = 70, DIES = 60, LOOKS = 40;
    /** Of kindling: until then there are only crumbs and light, as in the shader. */
    private static final float SPARKS = 0.29F;
    /** How far its light reaches on the floor; and from how far walls, and their crumbs and floor, are still drawn. */
    private static final double REACH = 4.2, FAR = 160, NEAR = 64;
    /** As high as a crumb climbs. */
    private static final double CLIMB = 7;

    /** How far a wall is kindled, 0 to 1, now and a tick ago, and the floor round it as runs of cells along x: {from, to, z}. */
    private static final class Fire {
        private float kindled, before;
        private boolean burns;
        private int age;
        private List<int[]> floor = List.of();
    }

    record Shown(FlameWall wall, float kindled, List<int[]> floor, boolean near) {}

    private static final Map<FlameWall, Fire> FIRES = new LinkedHashMap<>();

    private RainbowFlames() {}

    /** Client thread: these walls burn from now on, and no others. */
    public static void burn(Collection<FlameWall> walls) {
        FIRES.values().forEach(fire -> fire.burns = false);
        for (FlameWall wall : walls) FIRES.computeIfAbsent(wall, w -> new Fire()).burns = true;
    }

    /** Client thread: the walls that burn now, without those that are dying down. */
    public static List<FlameWall> burning() {
        return FIRES.entrySet().stream().filter(e -> e.getValue().burns).map(Map.Entry::getKey).toList();
    }

    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
        event.registerOitPipelineSet(OIT);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (FIRES.isEmpty() || level == null || mc.player == null || mc.isPaused() || !level.tickRateManager().runsNormally()) return;
        FIRES.values().removeIf(fire -> !fire.burns && fire.kindled == 0);
        FIRES.forEach((wall, fire) -> {
            fire.before = fire.kindled;
            fire.kindled = Mth.clamp(fire.kindled + (fire.burns ? 1.0F / KINDLES : -1.0F / DIES), 0.0F, 1.0F);
            if (fire.age++ % LOOKS == 0 && mc.player.distanceToSqr(wall.x(), wall.y(), wall.z()) < NEAR * NEAR) fire.floor = floor(wall, pos -> lies(level, pos));
        });
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) FIRES.clear();
    }

    /** Whether light can lie on the floor of a cell: something flat under it, and nothing in it that would hide it. */
    private static boolean lies(ClientLevel level, BlockPos pos) {
        return !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** The cells round a wall's foot that its light reaches. */
    static List<int[]> floor(FlameWall wall, Predicate<BlockPos> lies) {
        List<Vec3> foot = new ArrayList<>();
        int parts = Mth.ceil(wall.width() * 2);
        for (int i = 0; i <= parts; i++) foot.add(wall.at(wall.width() * ((double) i / parts - 0.5), 0, 0));
        double reach = REACH + 0.75;   // from a cell's middle
        int west = Mth.floor(foot.stream().mapToDouble(Vec3::x).min().orElseThrow() - REACH), east = Mth.floor(foot.stream().mapToDouble(Vec3::x).max().orElseThrow() + REACH);
        int north = Mth.floor(foot.stream().mapToDouble(Vec3::z).min().orElseThrow() - REACH), south = Mth.floor(foot.stream().mapToDouble(Vec3::z).max().orElseThrow() + REACH);
        int y = (int) Math.round(wall.y());
        List<int[]> runs = new ArrayList<>();
        for (int z = north; z <= south; z++) {
            int from = Integer.MIN_VALUE;
            for (int x = west; x <= east + 1; x++) {
                double mx = x + 0.5, mz = z + 0.5;
                boolean lit = x <= east && foot.stream().anyMatch(p -> Mth.lengthSquared(p.x - mx, p.z - mz) < reach * reach) && lies.test(new BlockPos(x, y, z));
                if (lit && from == Integer.MIN_VALUE) from = x;
                else if (!lit && from != Integer.MIN_VALUE) {
                    runs.add(new int[]{from, x, z});
                    from = Integer.MIN_VALUE;
                }
            }
        }
        return runs;
    }

    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        if (FIRES.isEmpty()) return;
        LevelRenderState level = event.getLevelRenderState();
        Vec3 eye = level.cameraRenderState.pos;
        Quaternionf facing = new Quaternionf(level.cameraRenderState.orientation);
        List<Shown> shown = new ArrayList<>();
        FIRES.forEach((wall, fire) -> {
            float kindled = Mth.lerp(level.worldPartialTicks, fire.before, fire.kindled);
            double far = eye.distanceTo(new Vec3(wall.x(), wall.y(), wall.z()));
            if (kindled > 0 && far < FAR) shown.add(new Shown(wall, kindled, fire.floor, far < NEAR));
        });
        if (shown.isEmpty()) return;
        double time = (level.gameTime % 24000 + level.worldPartialTicks) / 24000.0;   // as the shader has it: 0 to 1 in twenty minutes
        event.getSubmitNodeCollector().order(-1).submitCustomGeometry(event.getPoseStack(), TYPE, (pose, vc) -> shown.forEach(fire -> light(pose, vc, eye, fire)));   // the floor lies behind the flames from wherever one looks
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), TYPE, (pose, vc) -> shown.forEach(fire -> flames(pose, vc, eye, facing, time, fire)));
    }

    static void flames(PoseStack.Pose pose, VertexConsumer vc, Vec3 eye, Quaternionf facing, double time, Shown fire) {
        sheet(pose, vc, eye, fire, -APART, fire.wall.height(), fire.wall.seed() + 3, 0);
        sheet(pose, vc, eye, fire, 0, Math.round(fire.wall.height() * LOWER * 8) / 8F, fire.wall.seed(), FRONT);
        if (fire.near) crumbs(pose, vc, eye, fire, facing, time);
    }

    private static void sheet(PoseStack.Pose pose, VertexConsumer vc, Vec3 eye, Shown fire, float before, float high, int seed, float which) {
        FlameWall wall = fire.wall;
        int parts = wall.radius() > 0 ? Mth.ceil(wall.width()) : 1, wide = Math.round(wall.width() * 8), tall = Math.round(high * 8), kindled = Math.round(fire.kindled * 255);
        for (int i = 0; i < parts; i++) {
            float s = wall.width() * i / parts, e = wall.width() * (i + 1) / parts;
            Vec3 left = wall.at(s - wall.width() / 2, before, 0).subtract(eye), right = wall.at(e - wall.width() / 2, before, 0).subtract(eye);
            vc.addVertex(pose, (float) left.x, (float) left.y, (float) left.z).setUv(which + s, 0).setColor(wide, tall, seed, kindled);
            vc.addVertex(pose, (float) right.x, (float) right.y, (float) right.z).setUv(which + e, 0).setColor(wide, tall, seed, kindled);
            vc.addVertex(pose, (float) right.x, (float) right.y + high, (float) right.z).setUv(which + e, high).setColor(wide, tall, seed, kindled);
            vc.addVertex(pose, (float) left.x, (float) left.y + high, (float) left.z).setUv(which + s, high).setColor(wide, tall, seed, kindled);
        }
    }

    /** Squares two texels wide that climb slowly, each on its own way; they grow where they start and shrink where they end. */
    private static void crumbs(PoseStack.Pose pose, VertexConsumer vc, Vec3 eye, Shown fire, Quaternionf facing, double time) {
        FlameWall wall = fire.wall;
        int count = Math.round(wall.width() * 3.5F);
        for (int k = 0; k < count; k++) {
            double life = Mth.frac((75 + 7 * (k % 16)) * time + chance(k, 0, wall.seed())), sways = 0.1 * Math.sin(Mth.TWO_PI * Mth.frac(172 * time + chance(k, 1, wall.seed())));
            float half = 0.0625F * (float) Math.min(1, 10 * Math.min(life, 1 - life)) * Math.min(fire.kindled / SPARKS, 1);
            Vec3 at = wall.at((chance(k, 2, wall.seed()) - 0.5) * (wall.width() - 0.4) + sways, 1.4 * chance(k, 3, wall.seed()) - 0.5, 0.3 + life * Math.min(wall.height(), CLIMB)).subtract(eye);
            for (int c = 0; c < 4; c++) {
                Vector3f to = facing.transform(new Vector3f(c == 0 || c == 3 ? -half : half, c < 2 ? -half : half, 0));
                vc.addVertex(pose, (float) at.x + to.x, (float) at.y + to.y, (float) at.z + to.z).setUv(-1, 0).setColor(0, 0, k % 17, 255);
            }
        }
    }

    static void light(PoseStack.Pose pose, VertexConsumer vc, Vec3 eye, Shown fire) {
        if (!fire.near) return;
        FlameWall wall = fire.wall;
        int wide = Math.round(wall.width() * 8), about = Math.round(wall.radius() * 8), kindled = Math.round(fire.kindled * 255);
        float y = (float) (Math.round(wall.y()) + 0.02 - eye.y);
        for (int[] run : fire.floor) for (int c = 0; c < 4; c++) {
            int x = run[c == 0 || c == 3 ? 0 : 1], z = run[2] + (c < 2 ? 1 : 0);
            vc.addVertex(pose, (float) (x - eye.x), y, (float) (z - eye.z)).setUv((float) (x - wall.x()), (float) (z - wall.z()) + FLOOR).setColor(wide, wall.turn(), about, kindled);
        }
    }

    /** 0 to 1, always the same for the same numbers; the shader's own way to it. */
    private static float chance(int a, int b, int seed) {
        int h = a * 374761393 + b * 668265263 + seed * 1442695041;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0F;
    }
}
