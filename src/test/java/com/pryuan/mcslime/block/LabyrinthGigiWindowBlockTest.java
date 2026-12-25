package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Gigi's big window: its cells are counted as the generated blockstate counts them, and the core's hall has a whole one before its glass. */
class LabyrinthGigiWindowBlockTest {
    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Path resources() {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        return root.resolve("src/main/resources");
    }

    @Test
    void cellsMatchTheGeneratedBlockstate() throws IOException {
        String json = Files.readString(resources().resolve("assets/mcslime/blockstates/labyrinth_gigi_window.json"));
        for (int i = 0; i < LabyrinthGigiWindowBlock.CELLS; i++) {
            int[] place = LabyrinthGigiWindowBlock.place(i);
            String model = "labyrinth_gigi_window_" + (place[0] < 0 ? "l" : "r") + Math.abs(place[0]) + "_" + place[1] + "\"";
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int at = json.indexOf("\"cell=" + i + ",facing=" + facing.getSerializedName() + "\"");
                assertTrue(at >= 0, "no cell " + i + " facing " + facing);
                assertTrue(json.substring(at, json.indexOf('}', at)).contains(model), "cell " + i + " facing " + facing);
            }
        }
        assertEquals(-1, json.indexOf("\"cell=" + LabyrinthGigiWindowBlock.CELLS + ","), "more cells than the block has");
    }

    @Test
    void theCoreHallHasAWholeWindowBeforeItsGlass() throws IOException {
        CompoundTag hall;
        try (var in = Files.newInputStream(resources().resolve("data/mcslime/structure/sr2_bld/core_hall.nbt"))) {
            hall = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
        ListTag palette = hall.getListOrEmpty("palette"), blocks = hall.getListOrEmpty("blocks");
        Map<BlockPos, String> names = new HashMap<>();
        Map<Integer, BlockPos> window = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i), state = palette.getCompoundOrEmpty(block.getIntOr("state", -1));
            ListTag at = block.getListOrEmpty("pos");
            BlockPos pos = new BlockPos(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0));
            names.put(pos, state.getStringOr("Name", ""));
            if (!names.get(pos).equals("mcslime:labyrinth_gigi_window")) continue;
            CompoundTag is = state.getCompoundOrEmpty("Properties");
            assertEquals("east", is.getStringOr("facing", ""));
            assertEquals(null, window.put(Integer.parseInt(is.getStringOr("cell", "")), pos), "a cell twice");
        }
        assertEquals(LabyrinthGigiWindowBlock.CELLS, window.size());
        int[] first = LabyrinthGigiWindowBlock.place(0);
        BlockPos middle = BrassFrameGeometry.offset(window.get(0), Direction.EAST, -first[0], -first[1]);
        window.forEach((i, pos) -> {
            int[] place = LabyrinthGigiWindowBlock.place(i);
            assertEquals(BrassFrameGeometry.offset(middle, Direction.EAST, place[0], place[1]), pos, "cell " + i);
            assertEquals("mcslime:labyrinth_dome_glass", names.getOrDefault(pos.west(), "minecraft:air"), "behind cell " + i);
        });
    }
}
