package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.BrassFrameGeometry;
import com.pryuan.mcslime.block.BrassRingMath;
import com.pryuan.mcslime.block.LabyrinthBrassBandBlock;
import com.pryuan.mcslime.block.LabyrinthBrassRingBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.mojang.math.Quadrant;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

/**
 * The round bronze frames look at what stands beside each of their cells. Where a ring does not go on but runs into something solid (another frame, the band,
 * a wall), the cell also draws the first few px of its next piece, if the end of that is hidden in there: otherwise the arc breaks off along the cell's side.
 * Where a straight leg goes on from a ring's outermost cell, that half of the cell is straight too, as the ring itself bends in again before it reaches the side.
 * <p>The models (docs/art_spec_v7/labyrinth/build_sky_bronze.py) hold those pieces, a short one and a longer one for each end. The tint number of their faces says
 * to which cell the end leads, 3 * (up + 1) + right + 1 as one looks at the front, 9 more for the longer one, and 18 more for the end face that has to be hidden.
 * Nothing of this is in the block states or the map.
 */
public final class BrassRingModels {
    /** The corners of an end face may lie this far outside what hides it, in blocks. */
    private static final double SLACK = 1 / 16.0;

    /** The outermost cells with one half straight, by model and facing. */
    private static final Map<String, StandaloneModelKey<BlockStateModelPart>> STRAIGHT = new LinkedHashMap<>();

    private BrassRingModels() {}

    /** The name of the model of cell (x, y) whose half towards that side is straight, under block/brass_ring/. */
    static String straight(int d, int x, int y, int right, int up) {
        return "labyrinth_brass_ring_d" + d + "_c" + x + "_" + y + "_" + (up < 0 ? "down" : up > 0 ? "up" : right < 0 ? "left" : "right");
    }

    /** How the block states turn the models, which face north. */
    private static ModelState turned(Direction facing) {
        Quadrant x = facing == Direction.UP ? Quadrant.R270 : facing == Direction.DOWN ? Quadrant.R90 : Quadrant.R0;
        Quadrant y = switch (facing) {
            case EAST -> Quadrant.R90;
            case SOUTH -> Quadrant.R180;
            case WEST -> Quadrant.R270;
            default -> Quadrant.R0;
        };
        return new Variant.SimpleModelState(x, y, Quadrant.R0, false).asModelState();
    }

    public static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        for (int d : BrassRingMath.SIZES) for (int[] c : LabyrinthBrassRingBlock.cells(d)) for (int side = 0; side < 4; side++) {
            int right = side < 2 ? 0 : 2 * side - 5, up = side < 2 ? 2 * side - 1 : 0;
            if (BrassRingMath.legTurn(d, c[0], c[1], right, up) < 0) continue;
            String name = straight(d, c[0], c[1], right, up);
            for (Direction facing : Direction.values())
                event.register(STRAIGHT.computeIfAbsent(name + "/" + facing, k -> new StandaloneModelKey<>(() -> McSlimeMod.MODID + ":" + k)),
                        SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/brass_ring/" + name), turned(facing)));
        }
    }

    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        var baked = event.getBakingResult().standaloneModels();
        Map<BakedQuad.MaterialInfo, BakedQuad.MaterialInfo> plain = new HashMap<>();
        for (int d : BrassRingMath.SIZES) {
            LabyrinthBrassRingBlock ring = McSlimeBlocks.labyrinthBrassRing(d);
            List<int[]> cells = LabyrinthBrassRingBlock.cells(d);
            BitSet drawn = new BitSet();                                             // (some cells hold only the ring's edge: the pieces beside them draw that)
            for (BlockState state : ring.getStateDefinition().getPossibleStates())
                if (models.get(state) instanceof BlockStateModel model && !quads(model).isEmpty()) drawn.set(state.getValue(ring.cellProperty()));
            for (BlockState state : ring.getStateDefinition().getPossibleStates()) {
                int[] c = cells.get(state.getValue(ring.cellProperty()));
                Place place = new Place(ring, cells, drawn, c[0], c[1], state.getValue(LabyrinthBrassRingBlock.FACING));
                models.computeIfPresent(state, (s, model) -> cell(model, place, plain, (right, up) -> {
                    var key = STRAIGHT.get(straight(d, place.x, place.y, right, up) + "/" + place.facing);
                    return key == null ? null : baked.get(key);
                }));
            }
        }
    }

    private static List<BakedQuad> quads(BlockStateModel model) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(0), parts);
        return parts.stream().flatMap(p -> p.getQuads(null).stream()).toList();
    }

    @FunctionalInterface
    private interface Halves {
        @Nullable BlockStateModelPart towards(int right, int up);
    }

    /** The model of one cell taken apart: what is always drawn, and how the ring goes on beyond it. */
    @SuppressWarnings("deprecation")
    private static BlockStateModel cell(BlockStateModel model, Place place, Map<BakedQuad.MaterialInfo, BakedQuad.MaterialInfo> plain, Halves halves) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(0), parts);
        if (parts.size() != 1) return model;
        BlockStateModelPart all = parts.getFirst();
        QuadCollection.Builder own = new QuadCollection.Builder();
        Map<Integer, QuadCollection.Builder> on = new TreeMap<>();
        Map<Integer, List<Vec3>> tips = new HashMap<>();
        for (BakedQuad q : all.getQuads(null)) {
            int n = q.materialInfo().tintIndex();
            if (n < 0) {
                own.addUnculledFace(q);
                continue;
            }
            on.computeIfAbsent(n % 18, k -> new QuadCollection.Builder()).addUnculledFace(untinted(q, plain));
            if (n >= 18) tips.put(n % 18, List.of(new Vec3(q.position0()), new Vec3(q.position1()), new Vec3(q.position2()), new Vec3(q.position3())));
        }
        for (Direction side : Direction.values()) for (BakedQuad q : all.getQuads(side)) own.addCulledFace(side, q);
        Map<Integer, List<Piece>> pieces = new TreeMap<>();                          // by the cell that they lead to, the short one first
        on.forEach((n, quads) -> pieces.computeIfAbsent(n % 9, k -> new ArrayList<>())
                .add(new Piece(new SimpleModelWrapper(quads.build(), all.useAmbientOcclusion(), all.particleMaterial()), tips.getOrDefault(n, List.of()))));
        List<End> ends = new ArrayList<>();
        pieces.forEach((n, list) -> {
            int right = n % 3 - 1, up = n / 3 - 1;
            ends.add(new End(right, up, List.copyOf(list), halves.towards(right, up)));
        });
        return new Cell(place, new SimpleModelWrapper(own.build(), all.useAmbientOcclusion(), all.particleMaterial()), List.copyOf(ends), all.materialFlags());
    }

    private static BakedQuad untinted(BakedQuad q, Map<BakedQuad.MaterialInfo, BakedQuad.MaterialInfo> plain) {
        BakedQuad.MaterialInfo look = plain.computeIfAbsent(q.materialInfo(), m -> new BakedQuad.MaterialInfo(m.sprite(), m.layer(), m.itemRenderType(), m.itemGlintRenderType(),
                m.itemGlintSpecialRenderType(), -1, m.shadeDirectionOverride(), m.lightEmission(), m.ambientOcclusion()));
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), look,
                q.bakedNormals(), q.bakedColors());
    }

    /** What comes after the end of a cell's piece of a ring. */
    enum Next { ITS_RING, A_LEG, ANYTHING }

    /** Cell (x, y) of a ring, counted from the lower left as one looks at the front; drawn: the numbers of the cells that draw a piece of it. */
    record Place(LabyrinthBrassRingBlock ring, List<int[]> cells, BitSet drawn, int x, int y, Direction facing) {
        /** Is that a cell of the same ring? */
        private boolean itsRing(BlockState there, BlockPos pos, BlockPos at) {
            if (!there.is(ring) || there.getValue(LabyrinthBrassRingBlock.FACING) != facing) return false;
            int[] c = cells.get(there.getValue(ring.cellProperty()));
            return at.equals(BrassFrameGeometry.offset(pos, facing, c[0] - x, c[1] - y));
        }

        /** What stands in the cell to that side (each -1, 0 or 1), into which this one's piece leads. */
        Next next(BlockGetter level, BlockPos pos, int right, int up) {
            BlockPos at = BrassFrameGeometry.offset(pos, facing, right, up);
            BlockState there = level.getBlockState(at);
            if (itsRing(there, pos, at)) return Next.ITS_RING;
            int turn = BrassRingMath.legTurn(ring.diameter(), x, y, right, up);
            return turn >= 0 && there.getBlock() instanceof LabyrinthBrassBandBlock && there.getValue(LabyrinthBrassBandBlock.FACING) == facing
                    && there.getValue(LabyrinthBrassBandBlock.TURN) == turn ? Next.A_LEG : Next.ANYTHING;
        }

        /** Do all these points, seen from the lower corner of pos, lie inside something else? One looks through leaves. */
        boolean hidden(BlockGetter level, BlockPos pos, List<Vec3> points) {
            for (Vec3 p : points) {
                BlockPos at = BlockPos.containing(pos.getX() + p.x, pos.getY() + p.y, pos.getZ() + p.z);
                BlockState there = level.getBlockState(at);
                if (there.isAir() || there.is(BlockTags.LEAVES)) return false;
                if (itsRing(there, pos, at) && (at.equals(pos) || !drawn.get(there.getValue(ring.cellProperty())))) return false;
                Vec3 inside = p.add(pos.getX() - at.getX(), pos.getY() - at.getY(), pos.getZ() - at.getZ());
                if (there.getCollisionShape(level, at).toAabbs().stream().noneMatch(box -> box.inflate(SLACK).contains(inside))) return false;
            }
            return !points.isEmpty();
        }
    }

    /** A piece beyond the cell, and the corners of its end face. */
    private record Piece(BlockStateModelPart part, List<Vec3> tip) {}

    /**
     * @param right    the cell that the end leads to, as one looks at the front
     * @param up       likewise
     * @param on       how the ring goes on beyond its cell, the short piece first
     * @param straight the whole cell with its half towards this end straight, if a leg can go on there
     */
    private record End(int right, int up, List<Piece> on, @Nullable BlockStateModelPart straight) {}

    private record Cell(Place place, BlockStateModelPart own, List<End> ends, int materialFlags) implements DynamicBlockStateModel {
        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            BlockStateModelPart piece = own;
            for (End end : ends) {
                Next next = place.next(level, pos, end.right, end.up);
                if (next == Next.A_LEG && end.straight != null) piece = end.straight;
                if (next != Next.ANYTHING) continue;
                for (Piece p : end.on) {
                    if (place.hidden(level, pos, p.tip)) {
                        parts.add(p.part);
                        break;
                    }
                }
            }
            parts.add(piece);
        }

        @Override
        public Material.Baked particleMaterial() {
            return own.particleMaterial();
        }
    }
}
