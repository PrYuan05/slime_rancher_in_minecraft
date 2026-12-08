package com.pryuan.mcslime.progression;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

/**
 * Server-authoritative dispatcher connecting progression triggers (Gordo bursts,
 * Plort Statues, Light Orbs, Harmonizers, Map Data Nodes, Gigi rewards) with world
 * responders (Plort Doors, Geysers, Story Portals, Energy Conduits, client HUD sync).
 */
public final class LinkNodeManager {
    private static final List<BiConsumer<ServerLevel, String>> UNLOCK_LISTENERS = new CopyOnWriteArrayList<>();

    private LinkNodeManager() {}

    public static void addUnlockListener(BiConsumer<ServerLevel, String> listener) {
        if (listener != null) {
            UNLOCK_LISTENERS.add(listener);
        }
    }

    public static boolean unlock(ServerLevel level, String linkId) {
        if (level == null || linkId == null || linkId.isBlank()) {
            return false;
        }
        ProgressionSavedData data = ProgressionSavedData.get(level);
        boolean newlyUnlocked = data.unlockFlag(linkId);
        if (newlyUnlocked) {
            notifyListeners(level, linkId);
        }
        return newlyUnlocked;
    }

    public static boolean isUnlocked(ServerLevel level, String linkId) {
        if (level == null || linkId == null || linkId.isBlank()) {
            return false;
        }
        return ProgressionSavedData.get(level).isFlagUnlocked(linkId);
    }

    public static boolean isUnlocked(ServerLevel level, Identifier id) {
        return level != null && id != null && ProgressionSavedData.get(level).isFlagUnlocked(id);
    }

    public static boolean submitStatueCondition(
            ServerLevel level,
            String gateId,
            String partId,
            Set<String> requiredParts
    ) {
        if (level == null || gateId == null || gateId.isBlank()) {
            return false;
        }
        ProgressionSavedData data = ProgressionSavedData.get(level);
        boolean wasUnlocked = data.isFlagUnlocked(gateId);
        boolean unlockedNow = data.submitGateCondition(gateId, partId, requiredParts);
        if (!wasUnlocked && unlockedNow) {
            notifyListeners(level, gateId);
        }
        return unlockedNow;
    }

    public static boolean registerAnchor(ServerLevel level, String anchorId, GlobalPos pos) {
        if (level == null) {
            return false;
        }
        return ProgressionSavedData.get(level).recordAnchor(anchorId, pos);
    }

    public static Optional<GlobalPos> getAnchor(ServerLevel level, String anchorId) {
        if (level == null) {
            return Optional.empty();
        }
        return ProgressionSavedData.get(level).getAnchor(anchorId);
    }

    private static void notifyListeners(ServerLevel level, String linkId) {
        for (BiConsumer<ServerLevel, String> listener : UNLOCK_LISTENERS) {
            listener.accept(level, linkId);
        }
    }
}
