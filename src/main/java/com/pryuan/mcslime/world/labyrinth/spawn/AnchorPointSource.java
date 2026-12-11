package com.pryuan.mcslime.world.labyrinth.spawn;

import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import com.pryuan.mcslime.world.labyrinth.SpawnAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Spawn points from L1's {@link SpawnAnchor}s (spec 5.2): the anchors 16-48 blocks from the player, shuffled, with
 * the zone and Dream Land sub-zone the layout gives them. One or two anchors per zone are fixed Yolky points
 * (spec 5.1) and only ever spawn a single Yolky.
 */
public final class AnchorPointSource implements SpawnPointSource {
    /** The {@code allowed} set that marks a fixed Yolky point. */
    public static final Set<SlimeSpecies> YOLKY_ONLY = Set.of(SlimeSpecies.YOLKY);
    /** A zone with at least this many anchors gets a second Yolky point. */
    static final int SECOND_YOLKY_AT = 20;

    private final LabyrinthLayout layout;
    private volatile Set<SpawnAnchor> yolkyPoints;

    public AnchorPointSource() { this(null); }

    /** {@code layout} null = {@link LabyrinthLayout#get()}, read on first use. */
    AnchorPointSource(LabyrinthLayout layout) { this.layout = layout; }

    private LabyrinthLayout layout() { return layout != null ? layout : LabyrinthLayout.get(); }

    @Override
    public List<SpawnPoint> candidates(ServerLevel level, ServerPlayer player, RandomSource r) {
        List<SpawnAnchor> near = new ArrayList<>(layout().spawnAnchorsNear(player.getX(), player.getY(), player.getZ(),
                LabyrinthSpawnRules.MIN_DIST, LabyrinthSpawnRules.MAX_DIST));
        for (int i = near.size() - 1; i > 0; i--) Collections.swap(near, i, r.nextInt(i + 1));
        List<SpawnPoint> out = new ArrayList<>(near.size());
        for (SpawnAnchor a : near) out.add(toPoint(a));
        return out;
    }

    SpawnPoint toPoint(SpawnAnchor a) {
        return new SpawnPoint(new BlockPos(a.x(), a.y(), a.z()), LabyrinthSpawnTable.Zone.of(a.zone()),
                LabyrinthSpawnTable.SubZone.of(a.subzone()), yolkyPoints().contains(a) ? YOLKY_ONLY : Set.of());
    }

    /**
     * The fixed Yolky points: per zone (not the Prismacore), the anchors sorted by position, one picked from the
     * middle, or two spread apart when the zone has {@value #SECOND_YOLKY_AT}+ anchors. Same every run.
     */
    public Set<SpawnAnchor> yolkyPoints() {
        Set<SpawnAnchor> y = yolkyPoints;
        if (y != null) return y;
        Map<LabyrinthZone, List<SpawnAnchor>> byZone = new EnumMap<>(LabyrinthZone.class);
        for (SpawnAnchor a : layout().spawnAnchors()) byZone.computeIfAbsent(a.zone(), k -> new ArrayList<>()).add(a);
        Set<SpawnAnchor> out = new HashSet<>();
        for (var e : byZone.entrySet()) {
            if (e.getKey() == LabyrinthZone.CORE) continue;
            List<SpawnAnchor> l = e.getValue();
            l.sort(Comparator.comparingInt(SpawnAnchor::x).thenComparingInt(SpawnAnchor::z).thenComparingInt(SpawnAnchor::y));
            int n = l.size(), count = n >= SECOND_YOLKY_AT ? 2 : 1;
            for (int i = 0; i < count; i++) out.add(l.get((2 * i + 1) * n / (2 * count)));
        }
        yolkyPoints = Set.copyOf(out);
        return yolkyPoints;
    }
}
