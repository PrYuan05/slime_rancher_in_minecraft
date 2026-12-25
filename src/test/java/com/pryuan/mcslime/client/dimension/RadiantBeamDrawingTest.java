package com.pryuan.mcslime.client.dimension;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.block.LabyrinthGeyserBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity;
import com.pryuan.mcslime.client.render.LabyrinthGeyserRenderer;
import com.pryuan.mcslime.client.render.LabyrinthWaterGateRenderer;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import com.pryuan.mcslime.network.SyncBeamsPayload;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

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
                boolean isVeiled = false;
                for (int j = 0; j < veiled.length; j += 2) isVeiled |= veiled[j] <= t && t <= veiled[j + 1];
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
        @Override public VertexConsumer setColor(int color) { return this; }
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
            double[] parts = random.doubles(2 * random.nextInt(4)).sorted().toArray();
            Drawn whole = new Drawn(), cut = new Drawn();
            RadiantBeamRenderer.band(whole, pose, beam, eye, 0.8F, 2, new double[]{0, 1});
            RadiantBeamRenderer.band(cut, pose, beam, eye, 0.8F, 2, parts);
            RadiantBeamRenderer.band(cut, pose, beam, eye, 0.8F, 2, RadiantBeamRenderer.rest(parts));

            assertEquals((RadiantBeamRenderer.cuts(end, beam.start().distanceTo(beam.tip())).length - 1) * 4, whole.vertices.size());
            cut.assertSame(whole);
        }
    }

    /** A block entity that draws something see-through by itself, and where. */
    private record Device(BlockEntity entity, BlockEntityRenderer<? extends BlockEntity, ?> renderer, AABB seeThrough) {}

    /** Water gates, whose glass stands in their face and goes up as they open, and geysers. */
    private static List<Device> devices(BlockPos at) {
        List<Device> devices = new ArrayList<>();
        for (int up = 0; up <= LabyrinthWaterGateBlockEntity.TRAVEL; up += (int) LabyrinthWaterGateBlockEntity.TRAVEL) {
            devices.add(new Device(new LabyrinthWaterGateBlockEntity(at, McSlimeBlocks.LABYRINTH_WATER_GATE.get().defaultBlockState()), new LabyrinthWaterGateRenderer(null),
                    new AABB(at).inflate(LabyrinthWaterGateBlockEntity.HALF, 0, 0).expandTowards(0, LabyrinthWaterGateBlockEntity.HEIGHT - 1, 0).move(0, up, 0)));
        }
        for (Block geyser : List.of(McSlimeBlocks.LABYRINTH_GEYSER.get(), McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get())) {
            LabyrinthGeyserRenderer renderer = new LabyrinthGeyserRenderer(null);
            LabyrinthGeyserRenderer.RenderState spouting = renderer.createRenderState();
            spouting.height = 1;
            spouting.scale = (float) ((LabyrinthGeyserBlock) geyser).scale();
            SubmitNodeStorage game = new SubmitNodeStorage();
            renderer.submit(spouting, new PoseStack(), game, new CameraRenderState());
            Drawn water = new Drawn();
            game.order(0).translucentCustomGeometry.sortInto((node, strict) -> ((CustomFeatureRenderer.Submit) node).customGeometryRenderer().render(((CustomFeatureRenderer.Submit) node).pose(), water));
            devices.add(new Device(new LabyrinthGeyserBlockEntity(at, geyser.defaultBlockState()), renderer, water.box().move(at)));
        }
        return devices;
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
    void aGatesGlassAndAGeysersWaterStandBeforeABeam() {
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
                for (int k = 0; k <= 400; k++) {
                    double t = k / 400.0D;
                    if (!crosses(eye, start.add(way.scale(t)), glass)) continue;
                    seenThrough++;
                    assertTrue(behind[0] <= t && t <= behind[1], what + "stands before the beam at " + t);
                }
                if (Math.abs(way.x) < 40) assertEquals(401, seenThrough, what + "all of the short beam is seen through it");
                else assertTrue(seenThrough > 0 && behind[0] > 0.02D && behind[1] < 0.98D, what + "does not reach the ends of the long one");
            }
            Vec3 away = middle.add(0, 0, -device.renderer.getViewDistance() - 20);
            assertEquals(0, behind(device, away, middle.add(-5, 0, 4), new Vec3(10, 0, 0)).length, device.entity.getBlockState() + " is not drawn for an eye so far away");
        }
    }

    private static void drawnIn(FeatureRenderPhase<?> phase, List<String> order, Map<String, Drawn> drawn) {
        phase.sortInto((node, strict) -> {
            String what = !(node instanceof CustomFeatureRenderer.Submit submit) ? "particles" : submit.renderType() == LabyrinthSkyDome.floorType() ? "floor"
                    : submit.renderType().toString().contains("radiant_beam_spots") ? "spots" : submit.renderType().toString().contains("radiant_beam") ? "band" : "puffs";
            order.add(what);
            if (what.equals("band") || what.equals("spots")) ((CustomFeatureRenderer.Submit) node).customGeometryRenderer().render(((CustomFeatureRenderer.Submit) node).pose(), drawn.computeIfAbsent(what, w -> new Drawn()));
        });
    }

    /** The clouds are see-through blocks, their floor and puffs come after those, and a beam has to come after all of them. */
    @Test
    void theBeamsAreDrawnOverTheCloudSea() {
        RadiantBeamClient.Leg leg = new RadiantBeamClient.Leg(leg(20, End.WALL), 0, false);
        Vec3 eye = new Vec3(10, 80, 12), start = leg.seg.start(), way = leg.seg.tip().subtract(start);
        Map<String, Drawn> whole = new HashMap<>();
        for (AABB pane : new AABB[]{null, new AABB(6, 60, 8, 9, 90, 9), new AABB(12, 60, 8, 40, 90, 9)}) for (boolean improved : new boolean[]{true, false}) {
            leg.veils = pane == null || improved ? List.of() : List.of(pane);
            leg.veiled = RadiantBeamRenderer.veiled(eye, start, way, Vec3.ZERO, leg.veils);
            SubmitNodeStorage game = new SubmitNodeStorage();
            game.setUseImprovedTransparency(improved);
            PoseStack pose = new PoseStack();
            game.submitQuadParticleGroup(new QuadParticleRenderState());   // the game's own come first
            RadiantBeamRenderer.submit(game, pose, List.of(leg), eye, 1000, !improved);
            if (!improved) {
                LabyrinthSkyAndFogRenderer.renderSkyCloudStack(game, pose, eye.x, eye.y, eye.z, 100, 16, 1, 0, 0, 0);
                LabyrinthSkyAndFogRenderer.renderSkyCloudFloor(game, pose, eye.x, eye.y, eye.z, 1);
            }

            List<String> first = new ArrayList<>(), afterBlocks = new ArrayList<>();
            Map<String, Drawn> drawn = new HashMap<>();
            for (var order : game.getSubmitsPerOrder().values()) drawnIn(improved ? order.oitTranslucent : order.translucentCustomGeometry, first, drawn);
            if (!improved) for (var order : game.getSubmitsPerOrder().values()) drawnIn(order.afterTerrain, afterBlocks, drawn);
            first.sort(null);   // these two do not lie over each other
            if (improved) {
                assertEquals(List.of("band", "particles", "spots"), first, "all as one, the game sorts it");
                whole = drawn;
            } else {
                assertEquals(pane == null ? List.of() : List.of("band", "spots"), first, "only what stands behind something see-through comes before the blocks");
                assertEquals(List.of("floor", "puffs", "band", "spots", "particles"), afterBlocks);
                assertEquals(whole.get("spots").vertices.size(), drawn.get("spots").vertices.size(), "the glow on the wall is drawn once");
                drawn.get("band").assertSame(whole.get("band"));
            }
        }
    }
}
