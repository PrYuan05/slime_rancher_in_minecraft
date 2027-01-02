package com.pryuan.mcslime.mechanic.disruption;

import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMapTest;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The walls of rainbow flames where the Labyrinth's map has them ({@code scripts/sr2/flame_walls.py}). */
class FlameWallsTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyBuildingWithFlamesIsOnTheMap() {
        Set<String> laid = LabyrinthMap.get().buildings().stream().map(LabyrinthMap.Building::name).collect(Collectors.toSet());
        for (String name : FlameWalls.ON_THE_MAP) assertTrue(laid.contains(name), name + " is not on the map");
    }

    @Test
    void everyZoneThatCanBeDisruptedHasSomeAndNoOtherDoes() {
        Set<Identifier> zones = new HashSet<>();
        int all = 0;
        for (Identifier zone : PrismaDisruptionManager.ELIGIBLE_ZONES) {
            List<FlameWall> walls = FlameWalls.of(zone);
            assertFalse(walls.isEmpty(), "no flames in " + zone);
            zones.add(zone);
            all += walls.size();
        }
        assertEquals(FlameWalls.PLACES.size(), all);
        for (FlameWalls.Place p : FlameWalls.PLACES) assertTrue(zones.contains(p.zone()), p.building() + " is in " + p.zone());
    }

    /** Under more than half of its width, or it would burn in the open air. */
    @Test
    void theyStandOnAFloor() {
        List<String> wrong = new ArrayList<>();
        for (FlameWalls.Place p : FlameWalls.PLACES) {
            FlameWall w = p.wall();
            int on = 0, of = 0;
            for (double a = -w.width() / 2 + 0.25; a < w.width() / 2; a += 0.5, of++) if (floor(w.at(a, 0, 0))) on++;
            if (on * 2 < of) wrong.add(p.building() + " " + w + ": " + on + " of " + of);
        }
        assertEquals(List.of(), wrong);
    }

    /** Something to stand on at its foot, or a little higher: over a step it burns from the lower side. */
    private static boolean floor(Vec3 foot) {
        for (double y = foot.y + 2.5; y > foot.y - 1.6; y -= 0.5)
            if (!LabyrinthMapTest.at((int) Math.floor(foot.x), (int) Math.floor(y), (int) Math.floor(foot.z)).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) return true;
        return false;
    }
}
