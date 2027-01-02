package com.pryuan.mcslime.mechanic.rising;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The switches and doors of the Lava zone stand where their routes have them. */
class LavaDoorsTest {
    private static Path root() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        return root;
    }

    /** The blocks of a building, in the coordinates that the buildings share ({@code origin_mod_y100}). */
    private static Map<BlockPos, String> building(String name) throws IOException {
        Path file = root().resolve("src/main/resources/data/mcslime/structure/sr2_bld/" + name);
        var origin = com.google.gson.JsonParser.parseString(Files.readString(Path.of(file + "_mechs.json"))).getAsJsonObject().getAsJsonArray("origin_mod_y100");
        CompoundTag tag;
        try (var in = Files.newInputStream(Path.of(file + ".nbt"))) {
            tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
        var palette = tag.getListOrEmpty("palette");
        Map<BlockPos, String> out = new HashMap<>();
        for (var b : tag.getListOrEmpty("blocks")) {
            CompoundTag c = (CompoundTag) b;
            var at = c.getListOrEmpty("pos");
            out.put(new BlockPos(origin.get(0).getAsInt() + at.getIntOr(0, 0), origin.get(1).getAsInt() + at.getIntOr(1, 0), origin.get(2).getAsInt() + at.getIntOr(2, 0)),
                    palette.getCompoundOrEmpty(c.getIntOr("state", 0)).getStringOr("Name", ""));
        }
        return out;
    }

    private static void stands(RisingRoute route, List<String> buildings, String door, int cells) throws IOException {
        Map<BlockPos, String> all = new HashMap<>();
        for (String b : buildings) building(b).forEach((p, is) -> { if (is.startsWith("mcslime:labyrinth_")) all.merge(p, is, (x, y) -> x.equals(door) ? x : y); });
        for (RisingRoute.Switch s : route.switches()) assertEquals("mcslime:labyrinth_portal_switch", all.get(s.at()), "the switch at " + s.at());
        for (RisingRoute.Door d : route.doors()) {
            assertEquals(door, all.get(d.at()), "the door at " + d.at());
            assertEquals(route.switches().getFirst().flag(), d.flag());
            assertEquals(cells, all.entrySet().stream().filter(e -> e.getValue().equals(door) && e.getKey().closerThan(d.at(), 6)).count(), "cells of the door at " + d.at());
        }
        assertEquals(2, route.doors().size());
    }

    /** Whoever walks up to the steel door meets its box before they meet the door, from both sides. */
    @Test
    void theSteelDoorOpensForWhoeverComesNear() throws IOException {
        RisingRoute route = RisingRoute.LAVA_STEEL_DOOR;
        RisingRoute.Door door = route.doors().getFirst();
        var box = route.targets().getFirst();
        assertEquals("mcslime:waterworks_gate_small", building("lava_corridor").get(door.at()));
        assertEquals(door.flag(), box.flag());
        for (int side : new int[] {-5, 5}) assertTrue(box.box().contains(net.minecraft.world.phys.Vec3.atCenterOf(door.at().offset(0, 1, side))), "on the side " + side);
        assertTrue(RisingRoutes.ON_THE_MAP.contains(route));
    }

    /** The Waterworks' one of the same kind: its leaf stands on the map, whole, and its box reaches out on both sides too. */
    @Test
    void soDoesTheWaterworksOne() {
        RisingRoute route = RisingRoute.WATERWORKS_STEEL_DOOR;
        RisingRoute.Door door = route.doors().getFirst();
        var box = route.targets().getFirst();
        var there = new java.util.HashMap<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var b : com.pryuan.mcslime.world.labyrinth.LabyrinthMap.get().placed())
            if (b.state().getBlock() instanceof com.pryuan.mcslime.block.WaterworksGateBlock) there.put(b.at(), b.state());
        var whole = ((com.pryuan.mcslime.block.WaterworksGateBlock) there.get(door.at()).getBlock()).cells(door.at(), net.minecraft.core.Direction.Axis.Z);
        assertEquals(whole, there);
        assertEquals(door.flag(), box.flag());
        for (int side : new int[] {-5, 5}) assertTrue(box.box().contains(net.minecraft.world.phys.Vec3.atCenterOf(door.at().offset(side, 1, 0))), "on the side " + side);
        assertTrue(RisingRoutes.ON_THE_MAP.contains(route));
    }

    @Test
    void theMazeSwitchHasBothBronzeDoors() throws IOException {
        stands(RisingRoute.LAVA_MAZE, List.of("lava_maze", "lava_hidden_hall"), "mcslime:labyrinth_bronze_door", 50);
    }

    @Test
    void theFloorSwitchHasBothGates() throws IOException {
        stands(RisingRoute.LAVA_FLOOR_SWITCH, List.of("lava_floor_switch", "lava_tiers"), "mcslime:labyrinth_copper_gate", 16);
    }
}
