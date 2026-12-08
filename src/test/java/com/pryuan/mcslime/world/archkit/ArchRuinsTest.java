package com.pryuan.mcslime.world.archkit;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Overworld ruin planning: the Rainbow Fields ravine gets its arch bridge, and every zone gets some ruins. */
class ArchRuinsTest {
    @Test
    void ravineBridgeIsPlannedForSeveralSeeds() {
        int found = 0;
        for (long seed : new long[]{20261208L, 1L, 42L, -7L, 123456789L}) {
            ArchipelagoTerrain.bind(seed);
            var rf = ArchipelagoTerrain.rainbow();
            double[] b = rf.ruinBridgeSite();
            ArchRuins.Site s = b == null ? null : ArchRuins.bridge(seed, b);
            System.out.println("[probe] seed " + seed + " ravine " + (b == null ? "none" : (int) b[0] + "," + (int) b[1]) + " -> " + (s == null ? null : s.x() + "," + s.y() + "," + s.z() + " " + s.front()));
            if (s != null) found++;
        }
        assertTrue(found >= 4, "bridge planned for only " + found + " of 5 seeds");
    }

    @Test
    void ruinsArePlannedAcrossTheZones() {
        long seed = 20261208L;
        ArchipelagoTerrain.bind(seed);
        Map<ArchRuins.Kind, Integer> kinds = new EnumMap<>(ArchRuins.Kind.class);
        int total = 0;
        for (int[] c : new int[][]{{0, 0}, {-280, -280}, {-700, -500}, {-1100, -800}, {900, 900}, {0, -1500}}) {
            var sites = ArchRuins.sitesAround(seed, c[0], c[1], 3);
            System.out.println("[probe] around " + c[0] + "," + c[1] + ": " + sites.size());
            for (var s : sites) kinds.merge(s.kind(), 1, Integer::sum);
            total += sites.size();
        }
        System.out.println("[probe] kinds " + kinds);
        assertTrue(total >= 12 && kinds.containsKey(ArchRuins.Kind.BRIDGE), "only " + total + " ruins planned");
    }
}
