package com.pryuan.mcslime.client.exploration;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Isolated client-side state mirror for Rainbow Island & Grey Labyrinth exploration progress.
 */
public final class ExplorationClientState {
    private static volatile Set<String> unlockedFlags = Set.of();
    private static volatile boolean labyrinthStabilized = false;

    private ExplorationClientState() {}

    public static void update(List<String> flags, boolean stabilized) {
        unlockedFlags = Collections.unmodifiableSet(new LinkedHashSet<>(flags));
        labyrinthStabilized = stabilized;
    }

    public static Set<String> getUnlockedFlags() {
        return unlockedFlags;
    }

    public static boolean isUnlocked(String flag) {
        return unlockedFlags.contains(flag);
    }

    public static boolean isLabyrinthStabilized() {
        return labyrinthStabilized;
    }
}
