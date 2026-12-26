package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthArchCornerBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthMoonRingBlock;
import com.pryuan.mcslime.block.ShadowPlortCollectorBlock;
import com.pryuan.mcslime.block.ShadowSundialDoorBlock;
import com.pryuan.mcslime.block.ShadowSundialDoorBlockEntity;
import com.pryuan.mcslime.client.ShotList.Shot;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/**
 * MCSLIME_CAPTURE_STAGE=door_arch: the stone over the round-topped doors ({@code DoorArch}), out in the labyrinth's empty sky: the copper gate, the small and
 * the big vault door, shut and open, in walls of several stones; between two different walls with nothing in the hole's corners, as gates put up earlier
 * stand; with round corner blocks there, as in Tower A; the gate sinking. Then what the labyrinth has of pale bronze beside its copper band, and
 * the beam door of the dream gate. Pictures door_arch_*.png.
 */
final class DoorArchStage {
    private DoorArchStage() {}

    private static final BlockPos DOORS = new BlockPos(3600, 120, 3200), THINGS = new BlockPos(3600, 120, 3250), DREAM = new BlockPos(3700, 66, 3250);
    private static final int STEP = 16;

    private enum Kind {
        GATE(4, 4), SMALL(4, 4), BIG(5, 6);

        private final int wide, high;

        Kind(int wide, int high) {
            this.wide = wide;
            this.high = high;
        }
    }

    /** What stands in the hole's two top corners: the door's own cells, stone of the wall, nothing, or round corner blocks. */
    private enum Corner { DOOR, WALL, EMPTY, BLOCK }

    /** A door in a wall of its own, of one stone west or north of it and another on the other side. */
    private record Place(Kind kind, boolean open, String before, String after, Corner corner, Direction.Axis along) {}

    private static final String ASHLAR = "labyrinth_sky_ashlar", PALE = "labyrinth_pale_brick", GREY = "labyrinth_stone_brick", WINE = "labyrinth_wine_brick", INDIGO = "labyrinth_indigo_brick";
    private static final Direction.Axis X = Direction.Axis.X, Z = Direction.Axis.Z;
    private static final List<Place> PLACES = List.of(
            new Place(Kind.GATE, false, ASHLAR, ASHLAR, Corner.DOOR, X), new Place(Kind.GATE, true, ASHLAR, ASHLAR, Corner.DOOR, X),
            new Place(Kind.GATE, false, WINE, INDIGO, Corner.EMPTY, X), new Place(Kind.GATE, false, ASHLAR, ASHLAR, Corner.BLOCK, X),
            new Place(Kind.SMALL, false, PALE, PALE, Corner.DOOR, X), new Place(Kind.SMALL, true, PALE, PALE, Corner.DOOR, X),
            new Place(Kind.BIG, false, GREY, GREY, Corner.WALL, X), new Place(Kind.BIG, true, PALE, PALE, Corner.DOOR, X),
            new Place(Kind.GATE, false, WINE, ASHLAR, Corner.DOOR, Z), new Place(Kind.BIG, true, PALE, GREY, Corner.DOOR, Z));

    private static final ShotList SHOTS = shots();

    static void tick(Minecraft mc, IntegratedServer server, int now) { SHOTS.tick(mc, server, now); }

    private static ShotList shots() {
        List<Shot> l = new ArrayList<>();
        l.add(still("go", 59, s -> { build(s); door(s, 0, 0.3, 1.9, -5.2, 0, 2.1, 0.5); }));
        for (int i = 0; i < 4; i++) l.add(still("wait" + i, 59, s -> {}));
        add(l, "01_gate", 0, 0.3, 1.9, -5.2, 0, 2.1, 0.5);
        add(l, "02_gate_corner", 0, -0.6, 2.4, -1.9, 1.5, 3.4, 0.3);
        add(l, "03_gate_from_behind", 0, 0.4, 1.9, 6.0, 0, 2.1, 0.5);
        add(l, "04_gate_open", 1, 0.3, 1.9, -5.2, 0, 2.1, 0.5);
        add(l, "05_gate_open_from_below", 1, 0.7, 1.2, -1.2, -1.3, 3.3, 0.6);
        add(l, "06_gate_between_two_walls", 2, 0.3, 1.9, -5.2, 0, 2.1, 0.5);
        add(l, "07_gate_between_two_walls_corner", 2, 0.4, 2.4, -2.2, 1.5, 3.4, 0.3);
        add(l, "08_gate_with_corner_blocks", 3, 0.3, 1.9, -5.2, 0, 2.1, 0.5);
        add(l, "09_gate_with_corner_blocks_near", 3, -0.6, 2.4, -1.9, 1.5, 3.4, 0.3);
        add(l, "10_small_vault", 4, 0.3, 1.9, -5.2, 0, 2.1, 0.5);
        add(l, "11_small_vault_corner", 4, -0.6, 2.4, -1.9, 1.5, 3.4, 0.3);
        add(l, "12_small_vault_open", 5, 0.3, 1.9, -5.2, 0, 2.1, 0.5);
        add(l, "13_small_vault_open_from_below", 5, 0.7, 1.2, -1.2, -1.3, 3.3, 0.6);
        add(l, "14_big_vault", 6, 0.3, 2.6, -7.0, 0, 3.0, 0.5);
        add(l, "15_big_vault_corner", 6, 0.6, 3.8, -2.4, -1.9, 4.7, 0.3);
        add(l, "16_big_vault_open", 7, 0.3, 2.6, -7.0, 0, 3.0, 0.5);
        add(l, "17_big_vault_open_from_below", 7, 0.9, 1.6, -1.6, -1.9, 4.6, 0.6);
        add(l, "18_gate_north_south", 8, -5.2, 1.9, 0.3, 0.5, 2.1, 0);
        add(l, "19_gate_north_south_corner", 8, -2.0, 2.4, 0.4, 0.3, 3.4, 1.5);
        add(l, "20_big_vault_open_north_south", 9, -7.0, 2.6, 0.3, 0.5, 3.0, 0);
        add(l, "21_gate_8_blocks_a", 0, 0.6, 1.9, -8.0, 0, 2.1, 0.5);
        add(l, "22_gate_8_blocks_b", 0, 0.7, 1.9, -8.1, 0, 2.1, 0.5);
        add(l, "23_big_vault_8_blocks_a", 6, 0.6, 2.6, -8.0, 0, 3.0, 0.5);
        add(l, "24_big_vault_8_blocks_b", 6, 0.7, 2.6, -8.1, 0, 3.0, 0.5);
        l.add(new Shot("film", 40, 10, 8, CameraType.FIRST_PERSON, false, s -> door(s, 0, 0.9, 1.7, -4.2, 0, 2.2, 0.5), (s, frame) -> { if (frame == 1) sink(s, 0); }));
        add(l, "25_gate_sunk", 0, 0.9, 1.7, -4.2, 0, 2.2, 0.5);
        l.add(still("things_go", 59, s -> thing(s, 1, 4.6, -15, 1, 2.4, 0)));
        for (int i = 0; i < 3; i++) l.add(still("things_wait" + i, 59, s -> {}));
        thing(l, "30_things", 1, 4.6, -15, 1, 2.4, 0);
        thing(l, "31_round_door", -8.4, 2.6, -6.5, -8.9, 2.4, 0);
        thing(l, "32_moon_ring_and_planter", -1.6, 2.4, -5.2, -1.2, 1.9, 0);
        thing(l, "33_planter", 2.2, 2.1, -3.8, 1.2, 0.7, -1);
        thing(l, "34_collectors", 7.2, 2.2, -6.6, 7.4, 1.0, -2.5);
        thing(l, "35_geysers", 0.4, 2.6, -13.2, -1.6, 0.4, -8);
        thing(l, "36_ceiling_lamp", 12.0, 3.4, -4.6, 12.5, 4.7, -1.5);
        l.add(still("dream_go", 59, s -> see(s, DREAM, 27.5, 58.5, 31, 27.5, 60.2, 17)));
        for (int i = 0; i < 4; i++) l.add(still("dream_wait" + i, 59, s -> {}));
        l.add(still("37_beam_door", 59, s -> see(s, DREAM, 27.5, 58.5, 31, 27.5, 60.2, 17)));
        l.add(still("38_beam_door_bars", 40, s -> see(s, DREAM, 26.4, 57.4, 21.4, 27.6, 58.4, 16)));
        return new ShotList("door_arch_", l.toArray(new Shot[0]));
    }

    private static Shot still(String name, int ready, Consumer<IntegratedServer> first) {
        return new Shot(name, ready, 1, 0, CameraType.FIRST_PERSON, false, first, (s, i) -> {});
    }

    private static void add(List<Shot> l, String name, int place, double... v) {
        l.add(still(name, name.contains("corner") || name.contains("below") ? 40 : 59, s -> door(s, place, v)));
    }

    private static void thing(List<Shot> l, String name, double... v) { l.add(still(name, 59, s -> thing(s, v))); }

    /** The eye and what it looks at, from the middle of a doorway's foot. */
    private static void door(IntegratedServer s, int place, double... v) {
        Place p = PLACES.get(place);
        double half = p.kind.wide / 2.0, x = STEP * place + (p.along == X ? half : 0), z = p.along == X ? 0 : half;
        see(s, DOORS, x + v[0], v[1], z + v[2], x + v[3], v[4], z + v[5]);
    }

    private static void thing(IntegratedServer s, double... v) { see(s, THINGS, v); }

    private static void see(IntegratedServer s, BlockPos from, double... v) {
        ServerPlayer p = ShotList.player(s);
        p.setGameMode(GameType.SPECTATOR);                     // the new world starts in survival, where the eye would fall
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Vec3 o = Vec3.atLowerCornerOf(from), eye = o.add(v[0], v[1], v[2]), d = o.add(v[3], v[4], v[5]).subtract(eye);
        p.teleportTo(s.getLevel(LabyrinthDimension.LEVEL), eye.x, eye.y - 1.62, eye.z, Set.of(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
                (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), true);
    }

    private static BlockState block(String name) { return BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(name)).defaultBlockState(); }

    private static void load(ServerLevel level, BlockPos from, BlockPos to) {
        for (int x = from.getX() >> 4; x <= to.getX() >> 4; x++) for (int z = from.getZ() >> 4; z <= to.getZ() >> 4; z++) {
            level.setChunkForced(x, z, true);
            level.getChunk(x, z);
        }
    }

    private static BlockPos at(int place, int column, int row, int deep) {
        BlockPos foot = DOORS.offset(STEP * place, 0, 0);
        return PLACES.get(place).along == X ? foot.offset(column, row, deep) : foot.offset(deep, row, column);
    }

    private static void build(IntegratedServer s) {
        ServerLevel level = s.getLevel(LabyrinthDimension.LEVEL);
        ShotList.run(s, "gamerule spawn_mobs false");
        SlimeWeatherManager.applyWeather(level, SlimeWeatherType.CLEAR, 72000);
        load(level, DOORS.offset(-24, 0, -24), DOORS.offset(STEP * PLACES.size() + 8, 0, 24));
        load(level, THINGS.offset(-32, 0, -32), THINGS.offset(32, 0, 16));
        BlockState paving = block("labyrinth_sky_paving");
        for (int x = -7; x <= STEP * PLACES.size(); x++) for (int z = -9; z <= 12; z++) level.setBlock(DOORS.offset(x, -1, z), paving, 2);
        for (int i = 0; i < PLACES.size(); i++) put(level, i);
        things(level, paving);
        s.getStructureTemplateManager().get(McSlimeMod.id("sr2_bld/dream_gate")).ifPresent(t -> {
            load(level, DREAM, DREAM.offset(t.getSize()));
            t.placeInWorld(level, DREAM, DREAM, new StructurePlaceSettings(), level.getRandom(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
    }

    private static void put(ServerLevel level, int place) {
        Place p = PLACES.get(place);
        int wide = p.kind.wide, high = p.kind.high;
        for (int c = -4; c < wide + 4; c++) for (int r = 0; r < high + 3; r++) {
            if (c < 0 || c >= wide || r >= high) level.setBlock(at(place, c, r, 0), block(2 * c < wide ? p.before : p.after), 2);
        }
        for (int c = 0; c < wide; c++) for (int r = 0; r < high; r++) {
            BlockPos to = at(place, c, r, 0);
            if (r == high - 1 && (c == 0 || c == wide - 1) && p.corner != Corner.DOOR) {
                if (p.corner == Corner.WALL) level.setBlock(to, block(c == 0 ? p.before : p.after), 2);
                if (p.corner == Corner.BLOCK) level.setBlock(to, McSlimeBlocks.LABYRINTH_SKY_ARCH_CORNER.get().defaultBlockState().setValue(LabyrinthArchCornerBlock.TURN, c == 0 ? 0 : 4), 2);
                continue;
            }
            level.setBlock(to, p.kind == Kind.GATE
                    ? McSlimeBlocks.LABYRINTH_COPPER_GATE.get().defaultBlockState().setValue(LabyrinthCopperGateBlock.TURN, p.along == X ? 0 : 2)
                            .setValue(LabyrinthCopperGateBlock.PART, 4 * r + (p.along == X ? c : 3 - c))
                    : McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get().defaultBlockState().setValue(ShadowSundialDoorBlock.AXIS, p.along)
                            .setValue(ShadowSundialDoorBlock.STYLE, p.kind == Kind.BIG ? ShadowSundialDoorBlock.Style.VAULT : ShadowSundialDoorBlock.Style.VAULT_SMALL)
                            .setValue(ShadowSundialDoorBlock.PART, (high - 1 - r) * wide + c + 1), 3);
            if (level.getBlockEntity(to) instanceof ShadowSundialDoorBlockEntity cell) cell.configure("labyrinth:shot_vault_" + place, 1);
        }
        if (p.open && p.kind == Kind.GATE) LabyrinthCopperGateBlock.open(level, at(place, 1, 0, 0));
        else if (p.open && level.getBlockEntity(at(place, 1, 0, 0)) instanceof ShadowSundialDoorBlockEntity cell) cell.depositShadowPlorts(level, 1);
    }

    private static void sink(IntegratedServer s, int place) {
        McSlimeMod.LOGGER.info("[SHOTS] the gate sinks: {}", LabyrinthCopperGateBlock.open(s.getLevel(LabyrinthDimension.LEVEL), at(place, 1, 0, 0)));
    }

    /** Before a wall with the copper band: the round door, the moon ring, a planter, both collectors, both geysers and the ceiling lamp. */
    private static void things(ServerLevel level, BlockState paving) {
        for (int x = -16; x <= 16; x++) {
            for (int z = -18; z <= 4; z++) level.setBlock(THINGS.offset(x, -1, z), paving, 2);
            for (int y = 0; y < 8; y++) for (int z = 0; z < 2; z++) level.setBlock(THINGS.offset(x, y, z), block(y == 6 ? "labyrinth_sky_copper_band" : ASHLAR), 2);
        }
        McSlimeBlocks.LABYRINTH_ROUND_DOOR.get().cells(THINGS.offset(-9, 2, 0), Direction.NORTH).forEach((p, state) -> level.setBlock(p, state, 3));
        for (int part = 0; part < 4; part++) {
            level.setBlock(LabyrinthMoonRingBlock.partPos(THINGS.offset(-3, 0, -1), Direction.NORTH, part), McSlimeBlocks.LABYRINTH_MOON_RING.get().defaultBlockState()
                    .setValue(LabyrinthMoonRingBlock.FACING, Direction.NORTH).setValue(LabyrinthMoonRingBlock.PART, part), 2);
        }
        for (int again = 0; again < 2; again++) for (int x = 0; x < 4; x++) for (int z = -2; z < 0; z++) {
            BlockPos p = THINGS.offset(x, 0, z);
            level.setBlock(p, again == 0 ? McSlimeBlocks.LABYRINTH_PLANTER.get().defaultBlockState() : Block.updateFromNeighbourShapes(level.getBlockState(p), level, p), 2);
        }
        BlockState collector = McSlimeBlocks.SHADOW_PLORT_COLLECTOR.get().defaultBlockState();
        level.setBlock(THINGS.offset(6, 0, -3), collector, 3);
        level.setBlock(THINGS.offset(9, 0, -3), collector.setValue(ShadowPlortCollectorBlock.SMALL, true), 3);
        McSlimeBlocks.LABYRINTH_GEYSER.get().cells(THINGS.offset(-5, 0, -9)).forEach((p, state) -> level.setBlock(p, state, 2));
        McSlimeBlocks.LABYRINTH_GEYSER_SMALL.get().cells(THINGS.offset(1, 0, -9)).forEach((p, state) -> level.setBlock(p, state, 2));
        level.setBlock(THINGS.offset(12, 6, -2), block(ASHLAR), 2);
        level.setBlock(THINGS.offset(12, 6, -1), block(ASHLAR), 2);
        level.setBlock(THINGS.offset(12, 5, -2), McSlimeBlocks.LABYRINTH_CEILING_LAMP.get().defaultBlockState(), 3);
    }
}
