package com.pryuan.mcslime.client.dimension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthGeyserBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity;
import com.pryuan.mcslime.client.render.LabyrinthGeyserRenderer;
import com.pryuan.mcslime.client.render.LabyrinthWaterGateRenderer;
import com.pryuan.mcslime.client.render.SlimeBodyMesh;
import com.pryuan.mcslime.client.render.SlimeTraitMeshes;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.network.SyncBeamsPayload;
import com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone;
import com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.feature.QuadParticleFeatureRenderer;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The radiant beam as the player's game keeps and draws it. */
class RadiantBeamDrawingTest {
    private static final BlockPos SOURCE = new BlockPos(1, 70, 1);

    private static BeamSegment leg(int x, End end) {
        BlockPos to = new BlockPos(x, 70, 1);
        return new BeamSegment(SOURCE, to, end, Vec3.atCenterOf(SOURCE), Vec3.atCenterOf(to));
    }

    private static SyncBeamsPayload beams(boolean all, BeamSegment... legs) { return new SyncBeamsPayload(Level.OVERWORLD, all, Map.of(SOURCE, List.of(legs))); }

    @AfterEach
    void leave() { RadiantBeamClient.reset(); }

    @Test
    void aLinkedBeamIsThinInTheMiddleAndAnOpenOneAtItsEnd() {
        assertEquals(0.8D, RadiantBeamRenderer.width(End.LINK, 0), 1e-9);
        assertEquals(0.42D, RadiantBeamRenderer.width(End.LINK, 0.5D), 1e-9);
        assertEquals(0.8D, RadiantBeamRenderer.width(End.LINK, 1), 1e-9);
        for (End end : End.values()) for (int i = 0; i < 100; i++)
            assertEquals(RadiantBeamRenderer.width(end, i / 100.0D), RadiantBeamRenderer.width(end, (i + 1) / 100.0D), 0.02D, "no step in " + end + " at " + i);
        for (int i = 0; i < 100; i++) assertTrue(RadiantBeamRenderer.width(End.AIR, i / 100.0D) >= RadiantBeamRenderer.width(End.AIR, (i + 1) / 100.0D));
    }

    @Test
    void onlyABeamInTheOpenFadesAndOnlyOverItsLastBlocks() {
        assertEquals(1.0D, RadiantBeamRenderer.fadeFrom(End.LINK, 20));
        assertEquals(1.0D, RadiantBeamRenderer.fadeFrom(End.WALL, 20));
        assertEquals(40.0D, RadiantBeamRenderer.fadeFrom(End.AIR, 48) * 48, 1e-9);
        assertEquals(0.5D, RadiantBeamRenderer.fadeFrom(End.AIR, 4));
    }

    @Test
    void aBeamOpensFromTheLensItComesOutOf() {
        for (double length : new double[]{1, 7.3, 48}) {
            assertEquals(RadiantBeamRenderer.OPENING, RadiantBeamRenderer.open(0, length), 1e-9);
            assertEquals(1.0D, RadiantBeamRenderer.open(RadiantBeamRenderer.openBy(length), length), 1e-9);
            assertEquals(1.0D, RadiantBeamRenderer.open(1, length), 1e-9);
            for (int i = 0; i < 100; i++) assertTrue(RadiantBeamRenderer.open(i / 100.0D, length) <= RadiantBeamRenderer.open((i + 1) / 100.0D, length));
        }
        assertEquals(RadiantBeamRenderer.OPENING_BLOCKS, RadiantBeamRenderer.openBy(48) * 48, 1e-9);
    }

    @Test
    void steppingIntoABeamTurnsItIntoAGlowBitByBit() {
        assertEquals(0.0F, RadiantBeamRenderer.beside(0));
        assertEquals(1.0F, RadiantBeamRenderer.beside(RadiantBeamRenderer.BESIDE));
        for (int i = 0; i < 100; i++) {
            float a = RadiantBeamRenderer.beside(i / 100.0D), b = RadiantBeamRenderer.beside((i + 1) / 100.0D);
            assertTrue(b >= a && b - a < 0.04F, "a jump at " + i);
        }
    }

    @Test
    void fewerVerticesThanTheOldNinetySix() {
        for (End end : End.values()) for (double length : new double[]{1, 7.3, 16, 24, 48}) {
            double[] cuts = RadiantBeamRenderer.cuts(end, length);
            assertEquals(0.0D, cuts[0]);
            assertEquals(1.0D, cuts[cuts.length - 1]);
            int vertices = (cuts.length - 1) * 4 + (end.isWall() ? 4 : 0);
            assertTrue(vertices <= 68, end + " " + length + ": " + vertices);
            for (int i = 0; i + 1 < cuts.length; i++) {
                int strip = RadiantBeamRenderer.strip(end, (cuts[i] + cuts[i + 1]) / 2);
                assertTrue(end == End.LINK ? strip >= 0 && strip < 4 : strip >= 4 && strip < 16, end + " strip " + strip);
            }
        }
    }

    /** One that is told where to shine may be 128 blocks long and run any way: all of it is there from either end, from its middle and from far off. */
    @Test
    void aLongBeamIsDrawnToItsEnd() {
        PoseStack.Pose pose = new PoseStack().last();
        for (Vec3 way : new Vec3[]{new Vec3(18, 0, -69), new Vec3(125, -1, 0), new Vec3(-20, 50, 30), new Vec3(0, 0, 128)}) for (End end : End.values()) {
            BeamSegment beam = new BeamSegment(SOURCE, SOURCE, end, Vec3.atCenterOf(SOURCE), Vec3.atCenterOf(SOURCE).add(way));
            Vec3 aside = way.cross(new Vec3(0, 1, 0)).normalize();
            for (Vec3 eye : new Vec3[]{beam.start().add(aside.scale(2)), beam.tip().add(aside.scale(2)), beam.start().add(way.scale(0.5D)).add(aside.scale(3)), beam.start().add(aside.scale(250))}) {
                Drawn drawn = new Drawn();
                RadiantBeamRenderer.band(drawn, pose, beam, eye, 1, 0, new double[]{0, 1});
                assertEquals((RadiantBeamRenderer.cuts(end, way.length()).length - 1) * 4, drawn.vertices.size(), end + " " + way);
                drawn.assertSame(drawn);
                for (Vec3 at : new Vec3[]{beam.start(), beam.tip()})
                    assertTrue(drawn.vertices.stream().anyMatch(v -> new Vec3(v[0], v[1], v[2]).add(eye).distanceTo(at) < 0.5D), end + " " + way + " does not get to " + at);
                if (end != End.AIR) for (float[] v : drawn.vertices) assertEquals(1.0F, v[5], "it does not fade on the way");
            }
        }
    }

    @Test
    void aNewLegFadesInAndTheOldOneOut() {
        RadiantBeamClient.apply(beams(true, leg(20, End.AIR)), 1000);
        var legs = RadiantBeamClient.legsIn(Level.OVERWORLD, 1000);
        assertEquals(1, legs.size());
        assertEquals(1.0F, legs.get(0).shown(1000), "a player arriving sees the beams that are there at once");

        RadiantBeamClient.apply(beams(false, leg(9, End.LINK)), 2000);
        legs = RadiantBeamClient.legsIn(Level.OVERWORLD, 2075);
        assertEquals(2, legs.size());
        for (var l : legs) assertEquals(0.5F, l.shown(2075), 0.01F);
        assertTrue(legs.get(1).ring, "it took hold of something");
        assertEquals(1, RadiantBeamClient.legsIn(Level.OVERWORLD, 2200).size());

        RadiantBeamClient.apply(beams(false, leg(9, End.LINK)), 3000);
        assertEquals(1.0F, RadiantBeamClient.legsIn(Level.OVERWORLD, 3000).get(0).shown(3000), "the same leg again changes nothing");
    }

    @Test
    void oneLevelsBeamsAreNotInAnother() {
        RadiantBeamClient.apply(beams(true, leg(20, End.LINK)), 1000);
        assertFalse(RadiantBeamClient.legsIn(Level.OVERWORLD, 1000).get(0).ring, "no ring for what was there before");
        assertTrue(RadiantBeamClient.legsIn(Level.NETHER, 1000).isEmpty());
        RadiantBeamClient.apply(new SyncBeamsPayload(Level.OVERWORLD, true, Map.of()), 1100);
        assertTrue(RadiantBeamClient.legsIn(Level.OVERWORLD, 1100).isEmpty());
    }

    @Test
    void theBeamGoesOutWithItsSource() {
        RadiantBeamClient.apply(beams(true, leg(20, End.LINK)), 1000);
        RadiantBeamClient.apply(beams(false), 2000);
        assertEquals(1, RadiantBeamClient.legsIn(Level.OVERWORLD, 2050).size());
        assertTrue(RadiantBeamClient.legsIn(Level.OVERWORLD, 2200).isEmpty());
    }

    private static Vec3 place(Random random, double low, double high) {
        return new Vec3(low + random.nextDouble() * (high - low), low + random.nextDouble() * (high - low), low + random.nextDouble() * (high - low));
    }

    private static boolean in(double[] parts, double t) {
        for (int i = 0; i < parts.length; i += 2) if (parts[i] <= t && t <= parts[i + 1]) return true;
        return false;
    }

    private static boolean crosses(Vec3 from, Vec3 to, AABB box) {
        double enter = 0, leave = 1;
        for (Direction.Axis axis : Direction.Axis.VALUES) {
            double way = to.get(axis) - from.get(axis), a = (box.min(axis) - from.get(axis)) / way, b = (box.max(axis) - from.get(axis)) / way;
            enter = Math.max(enter, Math.min(a, b));
            leave = Math.min(leave, Math.max(a, b));
        }
        return enter <= leave;
    }

    /** Drawn after the blocks, a beam is gone where something see-through stands before it; drawn before them, it is painted over by what is behind it. */
    @Test
    void whatStandsBeforeABeamIsFoundAndNothingElse() {
        Random random = new Random(7);
        int before = 0, clear = 0;
        for (int scene = 0; scene < 1500; scene++) {
            Vec3 start = place(random, -20, 20), way = place(random, -20, 20), looked = place(random, -25, 25);
            if (scene % 3 == 0) way = new Vec3(0, 0, way.z);   // most beams run straight
            if (scene % 3 == 1) way = new Vec3(way.x, 0, way.x);
            Map<BlockPos, AABB> parts = new HashMap<>();
            for (int i = 0; i < 1 + scene % 5; i++) {   // round the way from the eye to the beam
                BlockPos at = BlockPos.containing(looked.lerp(start.add(way.scale(random.nextDouble())), random.nextDouble() * random.nextDouble()).add(place(random, -4, 3)));
                for (BlockPos cell : BlockPos.betweenClosed(at, at.offset(random.nextInt(3), random.nextInt(3), random.nextInt(3))))
                    parts.put(cell.immutable(), random.nextBoolean() ? RadiantBeamRenderer.WHOLE : new AABB(place(random, -1, 2), place(random, -1, 2)));   // up to a block out of its cell
            }
            Set<Long> sections = new HashSet<>();
            parts.keySet().forEach(cell -> sections.add(SectionPos.asLong(cell)));
            List<AABB> boxes = parts.entrySet().stream().map(part -> part.getValue().move(part.getKey())).toList();

            List<AABB> found = new ArrayList<>();
            RadiantBeamRenderer.addBlocks(found, looked, start, way, (x, y, z) -> !sections.contains(SectionPos.asLong(x, y, z)) ? null
                    : (i, j, k) -> parts.getOrDefault(new BlockPos(x * 16 + i, y * 16 + j, z * 16 + k), RadiantBeamRenderer.NONE));

            // the eye may have moved since; straight out of its plane with the beam is the worst
            Vec3 eye = looked.add((random.nextBoolean() ? way.cross(start.subtract(looked)) : place(random, -1, 1)).normalize().scale(scene % 2 * RadiantBeamRenderer.LOOKS_FROM));
            Vec3 half = way.cross(start.subtract(eye)).normalize().scale(0.42D);
            double[] veiled = RadiantBeamRenderer.veiled(eye, start, way, half, found);
            for (int i = 0; i < 60; i++) {
                double t = random.nextDouble();
                Vec3 middle = start.add(way.scale(t)), edge = middle.add(half.scale(random.nextDouble() * 2 - 1));
                boolean isVeiled = in(veiled, t);
                if (boxes.stream().anyMatch(box -> crosses(eye, edge, box))) {
                    before++;
                    assertTrue(isVeiled, "scene " + scene + ": something stands before the beam at " + t);
                } else if (boxes.stream().noneMatch(box -> crosses(eye, middle, box.inflate(0.43D)))) {
                    clear++;
                    assertFalse(isVeiled, "scene " + scene + ": nothing is near the way to the beam at " + t);
                }
            }
        }
        assertTrue(before > 5000 && clear > 5000, before + " views through something, " + clear + " past everything");
    }

    /** What is drawn: x, y, z, u, v and alpha of each vertex. */
    private static final class Drawn implements VertexConsumer {
        private final List<float[]> vertices = new ArrayList<>();

        @Override public VertexConsumer addVertex(float x, float y, float z) { vertices.add(new float[]{x, y, z, 0, 0, 0}); return this; }
        @Override public VertexConsumer setColor(float r, float g, float b, float a) { vertices.getLast()[5] = a; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setColor(int color) { vertices.getLast()[5] = (color >>> 24) / 255.0F; return this; }
        @Override public VertexConsumer setUv(float u, float v) { vertices.getLast()[3] = u; vertices.getLast()[4] = v; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }

        private AABB box() {
            return vertices.stream().map(v -> new Vec3(v[0], v[1], v[2])).map(at -> new AABB(at, at)).reduce(AABB::minmax).orElseThrow();
        }

        /** Whether it has every corner of the whole beam, and each of its parts starts where the one before it ends. */
        private void assertSame(Drawn whole) {
            for (float[] corner : whole.vertices) assertTrue(vertices.stream().anyMatch(vertex -> Arrays.equals(vertex, corner)), "a corner of the whole beam is missing");
            List<float[][]> parts = new ArrayList<>();
            for (int i = 0; i < vertices.size(); i += 4) parts.add(vertices.subList(i, i + 4).toArray(new float[0][]));
            parts.sort(Comparator.comparingDouble(part -> part[0][4]));
            for (int i = 0; i + 1 < parts.size(); i++) for (int side = 0; side < 2; side++) for (int k = 0; k < 6; k++)
                if (k != 3) assertEquals(parts.get(i)[3 - side][k], parts.get(i + 1)[side][k], "part " + (i + 1) + " does not start where the one before it ends");
        }
    }

    @Test
    void aBeamInPartsHasNoGapAndTheSameShape() {
        Random random = new Random(3);
        PoseStack.Pose pose = new PoseStack().last();
        for (int i = 0; i < 300; i++) {
            End end = End.values()[i % End.values().length];
            BeamSegment beam = new BeamSegment(SOURCE, SOURCE, end, place(random, 0, 5), place(random, 6, 25));
            Vec3 eye = place(random, -9, -5);
            double[] devices = random.doubles(2 * random.nextInt(4)).sorted().toArray(), blocks = random.doubles(2 * random.nextInt(4)).sorted().toArray();
            double[][] parts = RadiantBeamRenderer.parts(devices, blocks);
            Drawn whole = new Drawn(), cut = new Drawn();
            RadiantBeamRenderer.band(whole, pose, beam, eye, 0.8F, 2, new double[]{0, 1});
            for (double[] behind : parts) RadiantBeamRenderer.band(cut, pose, beam, eye, 0.8F, 2, behind);

            assertEquals((RadiantBeamRenderer.cuts(end, beam.start().distanceTo(beam.tip())).length - 1) * 4, whole.vertices.size());
            cut.assertSame(whole);
            for (double t : random.doubles(20).toArray()) {
                int behind = in(devices, t) ? RadiantBeamRenderer.DEVICES : in(blocks, t) ? RadiantBeamRenderer.BLOCKS : RadiantBeamRenderer.NOTHING;
                for (int k = 0; k < parts.length; k++) assertEquals(k == behind, in(parts[k], t), "a part behind a device and a window goes with the device");
            }
        }
    }

    /** A block entity that draws something see-through by itself, and where. */
    private record Device(BlockEntity entity, BlockEntityRenderer<? extends BlockEntity, ?> renderer, AABB seeThrough) {}

    /** Water gates, whose glass stands in their face and goes up as they open, round ones, and geysers. */
    private static List<Device> devices(BlockPos at) throws Exception {
        List<Device> devices = new ArrayList<>();
        AABB shut = glass("gate_upper", 7.5D).minmax(glass("gate_lower", 7.5D)).move(at);
        for (AABB glass : List.of(shut, shut.move(0, LabyrinthWaterGateBlockEntity.TRAVEL, 0)))
            devices.add(new Device(new LabyrinthWaterGateBlockEntity(at, McSlimeBlocks.LABYRINTH_WATER_GATE.get().defaultBlockState()), new LabyrinthWaterGateRenderer(null), glass));
        devices.add(new Device(new LabyrinthWaterGateBlockEntity(at, McSlimeBlocks.LABYRINTH_WATER_DISC.get().defaultBlockState()), new LabyrinthWaterGateRenderer(null), glass("disc", 0.5D).move(at)));
        for (Block geyser : List.of(McSlimeBlocks.LABYRINTH_GEYSER.get(), McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get())) {
            SubmitNodeStorage game = new SubmitNodeStorage();
            spout(game, geyser);
            Drawn water = new Drawn();
            draw(game, 0, water);
            devices.add(new Device(new LabyrinthGeyserBlockEntity(at, geyser.defaultBlockState()), new LabyrinthGeyserRenderer(null), water.box().move(at)));
        }
        return devices;
    }

    /** Where the glass of a water gate is by its model, which is drawn 8 times as big, {@code up} over the gate's block and at the back of it. */
    private static AABB glass(String model, double up) throws Exception {
        AABB all = null;
        try (var in = new InputStreamReader(RadiantBeamDrawingTest.class.getResourceAsStream("/assets/mcslime/models/part/labyrinth_water_" + model + "_glass.json"), StandardCharsets.UTF_8)) {
            for (JsonElement pane : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("elements")) {
                AABB box = new AABB(corner(pane.getAsJsonObject(), "from"), corner(pane.getAsJsonObject(), "to"));
                all = all == null ? box : all.minmax(box);
            }
        }
        return all.move(0.5D, up, 1);
    }

    private static Vec3 corner(JsonObject pane, String which) {
        JsonArray at = pane.getAsJsonArray(which);
        return new Vec3(at.get(0).getAsDouble(), at.get(1).getAsDouble(), at.get(2).getAsDouble()).scale(8 / 16.0D);
    }

    /** Draws what the game was given in an order. */
    private static void draw(SubmitNodeStorage game, int order, Drawn to) {
        game.order(order).translucentCustomGeometry.sortInto((node, strict) -> ((CustomFeatureRenderer.Submit) node).customGeometryRenderer().render(((CustomFeatureRenderer.Submit) node).pose(), to));
    }

    private static void spout(SubmitNodeStorage game, Block geyser) {
        LabyrinthGeyserRenderer renderer = new LabyrinthGeyserRenderer(null);
        LabyrinthGeyserRenderer.RenderState spouting = renderer.createRenderState();
        spouting.height = 1;
        spouting.scale = (float) ((LabyrinthGeyserBlock) geyser).scale();
        renderer.submit(spouting, new PoseStack(), game, new CameraRenderState());
    }

    @SuppressWarnings("unchecked")
    private static double[] behind(Device device, Vec3 eye, Vec3 start, Vec3 way) {
        List<AABB> found = new ArrayList<>();
        ChunkPos chunk = ChunkPos.containing(device.entity.getBlockPos());
        RadiantBeamRenderer.addDevices(found, eye, start, way, (x, z) -> x == chunk.x() && z == chunk.z() ? List.of(device.entity) : List.of(),
                entity -> (BlockEntityRenderer<BlockEntity, ?>) device.renderer);
        return RadiantBeamRenderer.veiled(eye, start, way, way.cross(start.subtract(eye)).normalize().scale(0.42D), found);
    }

    /** They are drawn before the see-through blocks and write depth: a beam behind them that comes after the blocks is gone. */
    @Test
    void aGatesGlassAndAGeysersWaterStandBeforeABeam() throws Exception {
        for (int i = 0; i < 16; i++) for (Device device : devices(new BlockPos(96 + i, 70, 96 + i * 5 % 16))) {   // wherever in a chunk they are
            AABB glass = device.seeThrough;
            Vec3 middle = glass.getCenter(), corner = new Vec3(glass.maxX, glass.maxY, middle.z).subtract(middle), eye = middle.add(corner.x + 1, 2, -14);
            // the ways from the eye to a beam run through these: through one corner of the glass only, and from far left of it to far right
            for (Vec3[] through : new Vec3[][]{{middle.add(corner.scale(0.8D)), middle.add(corner.scale(0.95D))}, {middle.add(-60, 1, 0), middle.add(60, -1, 0)}}) {
                Vec3 start = eye.lerp(through[0], 1.3D), way = eye.lerp(through[1], 1.3D).subtract(start);
                double[] behind = behind(device, eye, start, way);
                String what = device.entity.getBlockState() + " at " + glass + ": ";
                assertEquals(2, behind.length, what + "found once");
                int seenThrough = 0;
                for (int k = 0; k <= 4000; k++) {
                    double t = k / 4000.0D;
                    if (!crosses(eye, start.add(way.scale(t)), glass)) continue;
                    seenThrough++;
                    assertTrue(behind[0] <= t && t <= behind[1], what + "stands before the beam at " + t);
                }
                if (Math.abs(way.x) < 40) assertEquals(4001, seenThrough, what + "all of the short beam is seen through it");
                else assertTrue(seenThrough > 0 && behind[0] > 0.02D && behind[1] < 0.98D, what + "does not reach the ends of the long one");
            }
            assertEquals(0, behind(device, eye, eye.lerp(middle.add(-5, 0, 0), 0.8D), new Vec3(8, 0, 0)).length, device.entity.getBlockState() + " stands behind a beam 3 blocks before it");
            Vec3 front = middle.add(0, 0, -14), beside = new Vec3(glass.maxX + 0.5D, middle.y, middle.z);
            assertEquals(0, behind(device, front, front.lerp(beside, 1.3D), new Vec3(8, 0, 0)).length, device.entity.getBlockState() + " does not stand before a beam beside it");
            Vec3 away = middle.add(0, 0, -device.renderer.getViewDistance() - 20);
            assertEquals(0, behind(device, away, middle.add(-5, 0, 4), new Vec3(10, 0, 0)).length, device.entity.getBlockState() + " is not drawn for an eye so far away");
        }
    }

    @Test
    void aGateMayStandEitherWay() {
        BlockPos at = new BlockPos(100, 70, 100);
        Device gate = new Device(new LabyrinthWaterGateBlockEntity(at, McSlimeBlocks.LABYRINTH_WATER_GATE.get().defaultBlockState().setValue(LabyrinthWaterGateBlock.FACING, Direction.EAST)), new LabyrinthWaterGateRenderer(null), null);
        Vec3 middle = Vec3.atCenterOf(at).add(0, 4, 0), eye = middle.add(12, 0, 0), way = new Vec3(0, 0, 80);
        double[] behind = behind(gate, eye, middle.add(-3, 0, -40), way);
        assertTrue(behind.length == 2 && behind[0] > 0.4D && behind[1] < 0.6D, "it stands before the beam behind it, as wide as its glass: " + Arrays.toString(behind));
        assertEquals(0, behind(gate, eye, middle.add(3, 0, -40), way).length, "but not before the one on this side");
    }

    /** It is wider than the slime's body, moves, and no block entity draws it. */
    @Test
    void theMistAboutAShadowSlimeIsFoundWhereItIsDrawn() {
        Drawn mist = new Drawn();
        for (int i = 0; i < 120; i++) {
            SubmitNodeStorage game = new SubmitNodeStorage();
            SlimeTraitMeshes.submitAll(game, new PoseStack(), SlimeSpecies.SHADOW, null, false, i % 2 == 0, SlimeBodyMesh.Params.REST, 0, i * 0.37F, 0, 0);
            draw(game, 15, mist);
        }
        List<Vec3> seen = new ArrayList<>();
        for (int i = 0; i < mist.vertices.size(); i += 4) for (int k = 0; k < 25; k++) {
            float[] at = new float[6];
            for (int c = 0; c < 6; c++) at[c] = Mth.lerp2(k % 5 / 4.0F, k / 5 / 4.0F, mist.vertices.get(i)[c], mist.vertices.get(i + 1)[c], mist.vertices.get(i + 3)[c], mist.vertices.get(i + 2)[c]);
            if (at[5] >= 0.1F) seen.add(new Vec3(at[0], at[1], at[2]).scale(1 / 16.0D));   // the game leaves out what is fainter
        }
        double wide = seen.stream().mapToDouble(at -> Math.max(Math.abs(at.x), Math.abs(at.z))).max().orElseThrow();   // whichever way one looks at it
        AABB drawn = seen.stream().map(at -> new AABB(-wide, at.y, -wide, wide, at.y, wide)).reduce(AABB::minmax).orElseThrow();
        for (var slime : List.of(McSlimeEntities.SHADOW_SLIME.get(), McSlimeEntities.LARGO_SLIME.get())) for (Vec3 back : List.of(Vec3.ZERO, new Vec3(-0.4D, 0.3D, 0.2D))) {
            AABB body = slime.getDimensions().makeBoundingBox(Vec3.ZERO), found = RadiantBeamRenderer.mist(body, back), all = drawn.minmax(drawn.move(back));
            assertEquals(all.minmax(found), found, slime + ": all of " + all);
            assertEquals(all.inflate(0.12D).minmax(found), all.inflate(0.12D), slime + ": and little more, not " + found);
        }
    }

    /** The walls of a corral are drawn with the devices, but by no block entity. */
    @Test
    void aCorralsWallsAndRoofStandBeforeABeam() {
        CorralZone corral = new CorralZone("corral", false, List.of(new Vertex2D(0, 0), new Vertex2D(10, 0), new Vertex2D(10, 10), new Vertex2D(0, 10)), 5, 5, 0, 64, true, false, false, 1, 3);
        Vec3 way = new Vec3(60, 0, 0), beside = new Vec3(5, 66, -8), above = new Vec3(5, 75, -3);
        double[] behind = behind(corral, beside, new Vec3(-25, 66, 14), way);
        assertTrue(in(behind, 0.5D) && !in(behind, 0.02D) && !in(behind, 0.98D), "behind the whole corral, but not beside it");
        assertTrue(in(behind(corral, beside, new Vec3(-25, 66, 5), way), 0.5D), "behind the near wall");
        assertEquals(0, behind(corral, beside, new Vec3(-25, 66, -3), way).length, "before the corral");
        assertFalse(in(behind(corral, above, new Vec3(-25, 66, 5), way), 0.5D), "seen over the near wall");
        assertTrue(in(behind(corral.withAirNet(true), above, new Vec3(-25, 66, 5), way), 0.5D), "seen through the roof");
        assertEquals(0, behind(corral.withAirNet(true).withFlag(CorralZone.DECOR_MODE, true), beside, new Vec3(-25, 66, 14), way).length, "it has no walls");
    }

    private static double[] behind(CorralZone corral, Vec3 eye, Vec3 start, Vec3 way) {
        List<AABB> found = new ArrayList<>();
        RadiantBeamRenderer.addCorral(found, eye, start, way, corral, new double[]{64, 64, 64, 64});
        return RadiantBeamRenderer.veiled(eye, start, way, new Vec3(0, 0.42D, 0), found);
    }

    /** What the game draws within one step comes in this order, in which it sets them up (FeatureRenderDispatcher). */
    private static final List<FeatureRendererType<?>> KINDS = List.of(ShadowFeatureRenderer.TYPE, ModelFeatureRenderer.TYPE, TextFeatureRenderer.TYPE, CustomFeatureRenderer.TYPE, QuadParticleFeatureRenderer.TYPE);

    /** Adds a step of the game's drawing to these; what comes in no order of its own is one, with a +. The parts of beams are drawn. */
    private static void step(FeatureRenderPhase<?> phase, List<String> steps, Map<String, List<Drawn>> beams) {
        Map<Integer, Set<String>> step = new TreeMap<>();
        phase.sortInto((node, strict) -> {
            String what = node.featureType().toString();
            if (node instanceof CustomFeatureRenderer.Submit submit) {
                String type = submit.renderType().toString();
                what = Stream.of("sky_band", "cloud_floor", "cloud_slice", "cloud_sea", "radiant_beam_spots", "radiant_beam", "floor_light", "gate_glass", "slime_body", "slime_halo").filter(type::contains).findFirst().orElse("water");
                if (what.startsWith("radiant_beam")) {
                    beams.computeIfAbsent(what, w -> new ArrayList<>()).add(new Drawn());
                    submit.customGeometryRenderer().render(submit.pose(), beams.get(what).getLast());
                }
            }
            step.computeIfAbsent(KINDS.indexOf(node.featureType()), kind -> new TreeSet<>()).add(what);
        });
        step.values().forEach(kind -> steps.add(String.join(" + ", kind)));
    }

    private static RenderType seeThrough(String name) { return RenderTypes.entityTranslucent(McSlimeMod.id(name)); }

    /**
     * Everything see-through that the labyrinth has, as the game draws it without "improved transparency": the sky first, and a beam after all of it,
     * but its parts behind a window before the blocks, and those behind a device before the devices. No beam shares a step with anything.
     */
    @Test
    void theBeamsAreDrawnOverWhatIsBehindThemAndUnderWhatIsBeforeThem() {
        RadiantBeamClient.Leg leg = new RadiantBeamClient.Leg(leg(20, End.WALL), 0, false);
        Vec3 eye = new Vec3(10, 80, 12), start = leg.seg.start(), way = leg.seg.tip().subtract(start);
        PoseStack pose = new PoseStack();
        SubmitNodeStorage improved = new SubmitNodeStorage();
        improved.setUseImprovedTransparency(true);
        RadiantBeamRenderer.submit(improved, pose, List.of(leg), eye, 1000, false);
        Map<String, List<Drawn>> whole = new HashMap<>();
        List<String> all = new ArrayList<>();
        step(improved.order(0).oitTranslucent, all, whole);
        assertEquals(List.of("radiant_beam + radiant_beam_spots"), all, "all as one, the game sorts it");

        AABB left = new AABB(6, 60, 8, 9, 90, 9), right = new AABB(12, 60, 8, 40, 90, 9);
        for (int scene = 0; scene < 9; scene++) {
            leg.devices = scene % 3 == 0 ? List.of() : List.of(scene % 3 == 1 ? left : right);
            leg.blocks = scene / 3 == 0 ? List.of() : List.of(scene / 3 == 1 ? left : right);
            leg.parts = RadiantBeamRenderer.parts(RadiantBeamRenderer.veiled(eye, start, way, Vec3.ZERO, leg.devices), RadiantBeamRenderer.veiled(eye, start, way, Vec3.ZERO, leg.blocks));
            SubmitNodeStorage game = new SubmitNodeStorage();
            game.submitQuadParticleGroup(new QuadParticleRenderState());
            RadiantBeamRenderer.submit(game, pose, List.of(leg), eye, 1000, true);
            LabyrinthSkyAndFogRenderer.renderSkyCloudStack(game, pose, eye.x, eye.y, eye.z, 100, 16, 1, 0, 0, 0);
            LabyrinthSkyAndFogRenderer.renderSkyCloudFloor(game, pose, eye.x, eye.y, eye.z, 1);
            LabyrinthSkyAndFogRenderer.renderCloudLayer(game, LabyrinthSkyAndFogRenderer.plainCloudOrder(28, eye.y), pose, eye.x, eye.z, 28, 240, 96, 1, 0, 0, 0);
            LabyrinthSkyAndFogRenderer.renderSkyRainbowBand(game, pose, 10, 120, 12, 200, 1, 0);
            spout(game, McSlimeBlocks.LABYRINTH_GEYSER.get());
            game.submitCustomGeometry(pose, seeThrough("gate_glass"), (at, vc) -> {});
            game.order(-1).submitCustomGeometry(pose, seeThrough("floor_light"), (at, vc) -> {});   // of the rainbow flames
            game.order(1).submitCustomGeometry(pose, seeThrough("slime_body"), (at, vc) -> {});
            game.order(16).submitCustomGeometry(pose, seeThrough("slime_halo"), (at, vc) -> {});   // the last of a slime
            game.submitShadow(pose, 0.5F, List.of());
            game.order(0).translucentModels.submit(new ModelFeatureRenderer.Submit<>(seeThrough("player"), pose.last().copy(), new Model.Simple(new ModelPart(List.of(), Map.of()), RenderTypes::entityTranslucent),
                    Unit.INSTANCE, 0, 0, -1, null, null));
            TextFeatureRenderer.Content text = new TextFeatureRenderer.Content.StandaloneBackground(0, 0, 1, 1, 0x40000000);
            for (var phase : List.of(game.order(0).nameTags, game.order(0).texts)) phase.submit(new TextFeatureRenderer.Submit(new Matrix4f(), Font.DisplayMode.NORMAL, 0, text));

            List<String> steps = new ArrayList<>();
            Map<String, List<Drawn>> beams = new HashMap<>();
            for (var order : game.getSubmitsPerOrder().values())
                for (var phase : List.of(order.shadows, order.translucentModels, order.nameTags, order.texts, order.translucentCustomGeometry)) step(phase, steps, beams);
            steps.add("the see-through blocks");
            for (var order : game.getSubmitsPerOrder().values()) step(order.afterTerrain, steps, beams);

            List<String> expected = new ArrayList<>(List.of("sky_band", "cloud_sea", "floor_light", "Shadow", "Entity Model", "Text", "radiant_beam", "Text", "radiant_beam_spots", "gate_glass + water", "slime_body", "slime_halo",
                    "radiant_beam", "radiant_beam_spots", "the see-through blocks", "cloud_floor", "cloud_slice", "radiant_beam", "radiant_beam_spots", "Particle"));
            if (leg.blocks.isEmpty()) expected.subList(12, 14).clear();
            if (leg.devices.isEmpty()) {
                expected.remove(8);
                expected.remove(6);
            }
            assertEquals(expected, steps);

            List<Drawn> bands = beams.get("radiant_beam");
            for (int k = 0, i = 0; k < leg.parts.length; k++) {
                if (k == RadiantBeamRenderer.DEVICES && leg.devices.isEmpty() || k == RadiantBeamRenderer.BLOCKS && leg.blocks.isEmpty()) continue;
                double[] part = leg.parts[k];
                Drawn drawn = bands.get(i++);
                if (part.length == 0) assertTrue(drawn.vertices.isEmpty(), "behind both it goes with the device");
                else assertEquals(start.x + way.x * part[0], eye.x + drawn.box().minX, 1.0E-4D, "each step draws its own parts");
            }
            Drawn band = new Drawn();
            bands.forEach(part -> band.vertices.addAll(part.vertices));
            band.assertSame(whole.get("radiant_beam").getFirst());
            assertEquals(whole.get("radiant_beam_spots").getFirst().vertices.size(), beams.get("radiant_beam_spots").stream().mapToInt(part -> part.vertices.size()).sum(), "the glow on the wall is drawn once");
        }
    }
}
