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

/** The button room (sr2_bld/strand_exit_courtyard, scripts/sr2/courtyard_70.py): its round door is whole and shut, and its button reaches it. */
class ButtonRoomDoorTest {
    /** The room's origin at 70 % and the door's place in it (the .json beside the structure). */
    private static final BlockPos ORIGIN = new BlockPos(18, 72, 88), DOOR = new BlockPos(38, 112, 115).subtract(ORIGIN);

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theButtonReachesTheWholeShutDoor() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("build.gradle"))) root = root.getParent();
        CompoundTag room;
        try (var in = Files.newInputStream(root.resolve("src/main/resources/data/mcslime/structure/sr2_bld/strand_exit_courtyard.nbt"))) {
            room = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
        ListTag palette = room.getListOrEmpty("palette"), blocks = room.getListOrEmpty("blocks");
        Map<BlockPos, CompoundTag> door = new HashMap<>(), button = new HashMap<>();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i), state = palette.getCompoundOrEmpty(block.getIntOr("state", -1));
            String name = state.getStringOr("Name", "");
            Map<BlockPos, CompoundTag> into = name.equals("mcslime:labyrinth_round_door") ? door : name.equals("mcslime:labyrinth_floor_button") ? button : null;
            if (into == null) continue;
            ListTag at = block.getListOrEmpty("pos");
            into.put(new BlockPos(at.getIntOr(0, 0), at.getIntOr(1, 0), at.getIntOr(2, 0)), state.getCompoundOrEmpty("Properties"));
        }
        assertEquals(50, door.size(), "the door's cells");
        for (int part = 0; part < 50; part++) {
            CompoundTag is = door.get(LabyrinthRoundDoorBlock.cell(DOOR, Direction.SOUTH, part));
            assertTrue(is != null, "no door where part " + part + " belongs");
            assertEquals(String.valueOf(part), is.getStringOr("part", ""), "row by row from the top left");
            assertEquals("south shut", is.getStringOr("facing", "") + " " + is.getStringOr("gate", ""), "part " + part);
        }
        assertEquals(LabyrinthFloorButtonBlock.PARTS, button.size(), "the button's cells");
        BlockPos middle = button.keySet().stream().reduce((a, b) -> BlockPos.min(a, b)).orElseThrow().offset(LabyrinthFloorButtonBlock.WIDE / 2, 0, LabyrinthFloorButtonBlock.WIDE / 2);
        BlockPos foot = LabyrinthRoundDoorBlock.cell(DOOR, Direction.SOUTH, LabyrinthRoundDoorBlock.FOOT);
        assertTrue(foot.closerThan(middle, LabyrinthCopperGateBlock.REACH), "the button at " + middle + " does not reach the door at " + foot);
    }
}
