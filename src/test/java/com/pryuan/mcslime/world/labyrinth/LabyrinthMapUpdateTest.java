package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.ranch.TeleporterSavedData;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a labyrinth laid again keeps of the old one: where its players are put, and progress that no longer fits. */
class LabyrinthMapUpdateTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void playersComeOutOnTheirOwnSideOfTheStatueDoors() {
        for (LabyrinthZone zone : LabyrinthZone.values())
            for (int x = zone.x0; x <= zone.x1; x += 5) for (int z = zone.z0; z <= zone.z1; z += 5) {
                if (LabyrinthZone.at(x, z) != zone) continue;
                LabyrinthZone want = zone == LabyrinthZone.LAVA || zone == LabyrinthZone.WATER ? zone : LabyrinthZone.SKY;
                assertEquals(want, LabyrinthMapUpdate.wayIn(x, z), zone + " at " + x + ", " + z);
            }
        assertEquals(LabyrinthZone.LAVA, LabyrinthMapUpdate.wayIn(LabyrinthLayout.LAVA_ENTRY[0], LabyrinthLayout.LAVA_ENTRY[2]));
        assertEquals(LabyrinthZone.WATER, LabyrinthMapUpdate.wayIn(LabyrinthLayout.WATER_ENTRY[0], LabyrinthLayout.WATER_ENTRY[2]));
        assertEquals(LabyrinthZone.SKY, LabyrinthMapUpdate.wayIn(LabyrinthLayout.PORTAL_LANDING[0], LabyrinthLayout.PORTAL_LANDING[2]));
    }

    @Test
    void statuesThatAreGoneNoLongerCount() {
        String gate = "gate:sky_gem_door";   // Tower D's: Sloomber, Twin and Shadow
        List<LabyrinthMap.Placed> mechs = LabyrinthMap.get().placed();
        Set<String> now = new HashSet<>();
        for (LabyrinthMap.Placed m : mechs)
            if (m.state().getBlock() instanceof PlortStatueBlock && m.data().getStringOr("GateId", "").equals(gate)) now.add(m.data().getStringOr("PartId", ""));
        assertEquals(3, now.size(), now.toString());
        String kept = now.iterator().next();
        ProgressionSavedData data = new ProgressionSavedData();
        for (String part : List.of("not_a_statue_1", "not_a_statue_2", kept)) assertFalse(data.submitGateCondition(gate, part, now));
        data.unlockFlag("labyrinth:lava_sky_shortcut");
        List<LabyrinthMap.Placed> shown = LabyrinthMapUpdate.shownOf(mechs, data);
        assertEquals(Set.of(kept), data.getGateParts(gate));
        assertFalse(data.isFlagUnlocked(gate));
        assertTrue(data.isFlagUnlocked("labyrinth:lava_sky_shortcut"), "an open door stays open");
        for (Class<?> kind : List.of(PlortStatueBlock.class, LabyrinthBigBellBlock.class))
            assertEquals(mechs.stream().filter(m -> kind.isInstance(m.state().getBlock()) && (kind != PlortStatueBlock.class || !m.data().getStringOr("GateId", "").isEmpty())).count(),
                    shown.stream().filter(m -> kind.isInstance(m.state().getBlock())).count(), kind.toString());
    }

    /** The game is cut off after the old labyrinth was moved away but before the list of teleporters was saved: the next start clears it. */
    @Test
    void aCutOffResetStillForgetsTheOldTeleporters(@TempDir Path world) throws IOException {
        String id = LabyrinthDimension.LEVEL.identifier().toString();
        Path lab = world.resolve("dimensions/mcslime/grey_labyrinth"), next = lab.resolveSibling("grey_labyrinth_next");
        for (boolean betweenTheRenames : new boolean[]{true, false}) {
            Files.createDirectories(lab.resolve("region"));
            Files.writeString(lab.resolve("region/r.0.0.mca"), "old chunks");
            Files.deleteIfExists(lab.resolve(LabyrinthMapFiles.MARKER));
            assertEquals(LabyrinthMapFiles.Result.RESET, LabyrinthMapFiles.bring(world, lab, 1, "t" + betweenTheRenames).result());
            if (betweenTheRenames) Files.move(lab, next);   // as it was a moment earlier
            LabyrinthMapFiles.Outcome nextStart = LabyrinthMapFiles.bring(world, lab, 1, "u");
            assertEquals(LabyrinthMapFiles.Result.CURRENT, nextStart.result());
            TeleporterSavedData unsaved = new TeleporterSavedData();
            unsaved.register(1, "minecraft:overworld", new BlockPos(1, 64, 1));
            unsaved.register(1, id, new BlockPos(0, 80, 0));
            assertEquals(1, unsaved.labyrinthIsOn(1, nextStart.replaced(), id));
            assertTrue(unsaved.findPartner(1, "minecraft:overworld", new BlockPos(1, 64, 1)).isEmpty(), "nobody is sent to where the old pad was");
        }
    }

    @Test
    void onlyTheLabyrinthsTeleportersAreForgotten() {
        String lab = LabyrinthDimension.LEVEL.identifier().toString(), ow = "minecraft:overworld";
        TeleporterSavedData data = new TeleporterSavedData();
        data.register(1, ow, new BlockPos(1, 64, 1));
        data.register(1, lab, new BlockPos(0, 80, 0));
        data.register(2, lab, new BlockPos(5, 80, 5));
        assertTrue(data.findPartner(1, ow, new BlockPos(1, 64, 1)).isPresent());
        assertEquals(2, data.labyrinthIsOn(1, true, lab));
        assertTrue(data.findPartner(1, ow, new BlockPos(1, 64, 1)).isEmpty());
        assertEquals(1, data.countChannel(1));
        assertEquals(0, data.labyrinthIsOn(1, true, lab));
        // a pad set in the new labyrinth stays, also when the game reads the list again
        data.know(3, lab, new net.minecraft.core.BlockPos(1, 80, 1));
        data.know(3, lab, new net.minecraft.core.BlockPos(1, 80, 1));
        var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        TeleporterSavedData again = TeleporterSavedData.CODEC.parse(ops, TeleporterSavedData.CODEC.encodeStart(ops, data).getOrThrow()).getOrThrow();
        int pads = again.countChannel(3);
        assertEquals(0, again.labyrinthIsOn(1, true, lab));
        assertEquals(pads, again.countChannel(3));
        assertEquals(1, again.labyrinthIsOn(2, true, lab), "the next map forgets it");
    }
}
