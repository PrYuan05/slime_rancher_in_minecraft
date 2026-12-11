package com.pryuan.mcslime.world.labyrinth;

import java.util.List;

/**
 * A spot slimes may spawn on (spec 5.2): each room, hall, island and landing of {@link LabyrinthLayout} registers one
 * to three. {@code (x, y, z)} is the block a slime stands in: the block below supports it and the two above are free
 * (checked by LabyrinthLayoutTest). {@code species} are the zone table's species allowed in this sub-zone; the spawner
 * still checks the per-species conditions (night, water, lava, darkness) from {@link LabyrinthZone#spawnTable()}.
 *
 * @param room      the module the anchor belongs to, e.g. "lava_hub" (for logs and the per-room cap)
 * @param nearWater water within a few blocks (for Puddle)
 * @param nearLava  lava within a few blocks (for Fire)
 */
public record SpawnAnchor(int x, int y, int z, LabyrinthZone zone, LabyrinthZone.Subzone subzone, List<String> species,
                          String room, boolean nearWater, boolean nearLava) {

    public double distanceSq(double px, double py, double pz) {
        double dx = px - (x + 0.5), dy = py - y, dz = pz - (z + 0.5);
        return dx * dx + dy * dy + dz * dz;
    }
}
