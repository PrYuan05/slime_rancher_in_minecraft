package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.ranch.CorralZoneSavedData;

import java.util.Collections;
import java.util.List;

/**
 * Client-side cache of active CorralZones synced from the server via SyncCorralZonesPayload.
 */
public final class CorralZoneClientCache {
    private static volatile List<CorralZoneSavedData.CorralZone> zones = List.of();

    public static List<CorralZoneSavedData.CorralZone> getZones() {
        return zones;
    }

    public static void setZones(List<CorralZoneSavedData.CorralZone> list) {
        zones = list == null ? List.of() : Collections.unmodifiableList(list);
    }

    public static void clear() {
        zones = List.of();
    }

    private CorralZoneClientCache() {}
}
