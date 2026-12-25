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

/** The plate with the sleeping slime's face: its cells are counted as the generated blockstate counts them, and the Dreamland's gate has a whole one. */
class LabyrinthSlimeFaceBlockTest {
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
        String json = Files.readString(resources().resolve("assets/mcslime/blockstates/labyrinth_slime_face.json"));
        assertEquals(45, LabyrinthSlimeFaceBlock.CELLS.size());
        for (int i = 0; i < LabyrinthSlimeFaceBlock.CELLS.size(); i++) {
            int[] cell = LabyrinthSlimeFaceBlock.CELLS.get(i);
            for (Direction facing : Direction.values()) {
                int at = json.indexOf("\"cell=" + i + ",facing=" + facing.getSerializedName() + "\"");
                assertTrue(at >= 0, "no cell " + i + " facing " + facing);
                assertTrue(json.substring(at, json.indexOf('}', at)).contains("labyrinth_slime_face_c" + cell[0] + "_" + cell[1] + "\""), "cell " + i + " facing " + facing);
            }
        }
    }

    @Test
    void theDreamlandGateHasAWholePlateAgainstItsWall() throws IOException {
        CompoundTag gate;
        try (var in = Files.newInputStream(resources().resolve("data/mcslime/structure/sr2_bld/dream_gate.nbt"))) {
            gate = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
        ListTag palette = gate.getListOrEmpty("palette"), blocks = gate.getListOrEmpty("blocks");
        Map<BlockPos, String> names = new HashMap<>();
        Map<Integer, BlockPos> plate = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i), state = palette.getCompoundOrEmpty(block.getIntOr("state", -1));
            ListTag at = block.getListOrEmpty("pos");
            BlockPos pos = new BlockPos(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0));
            names.put(pos, state.getStringOr("Name", ""));
            if (!names.get(pos).equals("mcslime:labyrinth_slime_face")) continue;
            CompoundTag is = state.getCompoundOrEmpty("Properties");
            assertEquals("south", is.getStringOr("facing", ""));
            assertEquals(null, plate.put(Integer.parseInt(is.getStringOr("cell", "")), pos), "a cell twice");
        }
        assertEquals(LabyrinthSlimeFaceBlock.CELLS.size(), plate.size());
        BlockPos corner = plate.get(0).relative(BrassFrameGeometry.right(Direction.SOUTH), -LabyrinthSlimeFaceBlock.CELLS.getFirst()[0]);
        plate.forEach((i, pos) -> {
            int[] cell = LabyrinthSlimeFaceBlock.CELLS.get(i);
            assertEquals(BrassFrameGeometry.offset(corner, Direction.SOUTH, cell[0], cell[1]), pos, "cell " + i);
            String behind = names.getOrDefault(pos.north(), "minecraft:air");
            assertTrue(behind.equals("mcslime:labyrinth_sky_copper_band") || behind.equals("mcslime:labyrinth_brass_ring_d17"), "cell " + i + " has " + behind + " behind it");
        });
    }
}
