package com.pryuan.mcslime.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Overworld-anchored SavedData persisting all cross-region story progression flags,
 * multi-statue gate components, cross-region/cross-dimension anchor coordinates,
 * and Grey Labyrinth Prism Disruption & Purification battle state.
 */
public class ProgressionSavedData extends SavedData {
    public static final Identifier NO_ZONE = McSlimeMod.id("none");

    public static final Codec<ProgressionSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Identifier.CODEC.listOf().optionalFieldOf("unlocked_flags", List.of())
                    .forGetter(d -> List.copyOf(d.unlockedFlags)),
            Codec.unboundedMap(Codec.STRING, GlobalPos.CODEC).optionalFieldOf("anchor_positions", Map.of())
                    .forGetter(d -> Map.copyOf(d.anchorPositions)),
            Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("gate_conditions", Map.of())
                    .forGetter(d -> {
                        Map<String, List<String>> out = new LinkedHashMap<>();
                        d.gateConditions.forEach((k, v) -> out.put(k, new ArrayList<>(v)));
                        return out;
                    }),
            Codec.BOOL.optionalFieldOf("disruption_active", false).forGetter(ProgressionSavedData::isDisruptionActive),
            Identifier.CODEC.optionalFieldOf("active_zone_id", NO_ZONE).forGetter(ProgressionSavedData::getActiveZoneId),
            Identifier.CODEC.optionalFieldOf("last_zone_id", NO_ZONE).forGetter(ProgressionSavedData::getLastZoneId),
            Codec.INT.optionalFieldOf("state_timer_ticks", 12000).forGetter(ProgressionSavedData::getStateTimerTicks),
            Codec.BOOL.optionalFieldOf("labyrinth_stabilized", false).forGetter(ProgressionSavedData::isLabyrinthStabilized),
            Codec.BOOL.optionalFieldOf("manual_replay_disruption", false).forGetter(ProgressionSavedData::isManualReplayDisruption),
            Codec.BOOL.optionalFieldOf("purification_active", false).forGetter(ProgressionSavedData::isPurificationActive),
            Codec.INT.optionalFieldOf("purification_clears", 0).forGetter(ProgressionSavedData::getPurificationClears)
    ).apply(inst, ProgressionSavedData::fromCodec));

    public static final SavedDataType<ProgressionSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("progression"),
            ProgressionSavedData::new,
            CODEC
    );

    private final Set<Identifier> unlockedFlags = new LinkedHashSet<>();
    private final Map<String, GlobalPos> anchorPositions = new LinkedHashMap<>();
    private final Map<String, Set<String>> gateConditions = new LinkedHashMap<>();

    private boolean isDisruptionActive = false;
    private Identifier activeZoneId = NO_ZONE;
    private Identifier lastZoneId = NO_ZONE;
    private int stateTimerTicks = 12000;
    private boolean labyrinthStabilized = false;
    private boolean manualReplayDisruption = false;
    private boolean purificationActive = false;
    private int purificationClears = 0;

    public ProgressionSavedData() {}

    private static ProgressionSavedData fromCodec(
            List<Identifier> flags,
            Map<String, GlobalPos> anchors,
            Map<String, List<String>> gates,
            boolean disruptionActive,
            Identifier activeZone,
            Identifier lastZone,
            int timerTicks,
            boolean stabilized,
            boolean manualReplay,
            boolean purificationActive,
            int purificationClears
    ) {
        ProgressionSavedData d = new ProgressionSavedData();
        d.unlockedFlags.addAll(flags);
        d.anchorPositions.putAll(anchors);
        gates.forEach((k, v) -> d.gateConditions.put(k, new LinkedHashSet<>(v)));
        d.isDisruptionActive = disruptionActive;
        d.activeZoneId = activeZone == null ? NO_ZONE : activeZone;
        d.lastZoneId = lastZone == null ? NO_ZONE : lastZone;
        d.stateTimerTicks = Math.max(0, timerTicks);
        d.labyrinthStabilized = stabilized;
        d.manualReplayDisruption = manualReplay;
        d.purificationActive = purificationActive;
        d.purificationClears = Math.max(0, purificationClears);
        return d;
    }

    public static ProgressionSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static Identifier normalizeId(String raw) {
        if (raw == null || raw.isBlank()) {
            return NO_ZONE;
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        if (colon >= 0) {
            String ns = sanitizeNamespace(lower.substring(0, colon));
            String path = sanitizePath(lower.substring(colon + 1));
            return Identifier.fromNamespaceAndPath(ns.isEmpty() ? McSlimeMod.MODID : ns, path.isEmpty() ? "none" : path);
        }
        return McSlimeMod.id(sanitizePath(lower));
    }

    private static String sanitizeNamespace(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String sanitizePath(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.' || c == '/') {
                sb.append(c);
            } else if (c == ':') {
                sb.append('/');
            }
        }
        return sb.toString();
    }

    public boolean unlockFlag(String rawId) {
        return unlockFlag(normalizeId(rawId));
    }

    public boolean unlockFlag(Identifier id) {
        if (id == null || NO_ZONE.equals(id)) {
            return false;
        }
        if (unlockedFlags.add(id)) {
            setDirty();
            return true;
        }
        return false;
    }

    public boolean isFlagUnlocked(String rawId) {
        return isFlagUnlocked(normalizeId(rawId));
    }

    public boolean isFlagUnlocked(Identifier id) {
        return id != null && unlockedFlags.contains(id);
    }

    public Set<Identifier> getUnlockedFlags() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(unlockedFlags));
    }

    public boolean recordAnchor(String anchorId, GlobalPos pos) {
        if (anchorId == null || anchorId.isBlank() || pos == null) {
            return false;
        }
        String key = anchorId.trim().toLowerCase(Locale.ROOT);
        GlobalPos existing = anchorPositions.get(key);
        if (pos.equals(existing)) {
            return false;
        }
        anchorPositions.put(key, pos);
        setDirty();
        return true;
    }

    public Optional<GlobalPos> getAnchor(String anchorId) {
        if (anchorId == null || anchorId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(anchorPositions.get(anchorId.trim().toLowerCase(Locale.ROOT)));
    }

    public Map<String, GlobalPos> getAnchorPositions() {
        return Collections.unmodifiableMap(new HashMap<>(anchorPositions));
    }

    /**
     * Records one piece of a multi-part gate (such as the Boom + Tabby + Batty statues
     * behind the Ember Valley waterfall vault) and unlocks {@code gateId} once all
     * {@code requiredParts} have been contributed.
     */
    public boolean submitGateCondition(String gateId, String partId, Set<String> requiredParts) {
        if (gateId == null || gateId.isBlank() || partId == null || partId.isBlank()) {
            return false;
        }
        String normalizedGate = gateId.trim().toLowerCase(Locale.ROOT);
        String normalizedPart = partId.trim().toLowerCase(Locale.ROOT);
        Set<String> current = gateConditions.computeIfAbsent(normalizedGate, k -> new LinkedHashSet<>());
        boolean added = current.add(normalizedPart);
        boolean complete = requiredParts == null || requiredParts.isEmpty()
                || requiredParts.stream().map(s -> s.toLowerCase(Locale.ROOT)).allMatch(current::contains);
        if (complete) {
            unlockFlag(normalizedGate);
        }
        if (added) {
            setDirty();
        }
        return complete;
    }

    /** Forgets the pieces of a gate that are not among {@code parts}: its statues are others since its map changed. */
    public void retainGateParts(String gateId, Set<String> parts) {
        Set<String> current = gateId == null ? null : gateConditions.get(gateId.trim().toLowerCase(Locale.ROOT));
        if (current != null && current.retainAll(parts)) {
            setDirty();
        }
    }

    public Set<String> getGateParts(String gateId) {
        if (gateId == null) {
            return Set.of();
        }
        Set<String> set = gateConditions.get(gateId.trim().toLowerCase(Locale.ROOT));
        return set == null ? Set.of() : Collections.unmodifiableSet(new HashSet<>(set));
    }

    public boolean isDisruptionActive() {
        return isDisruptionActive;
    }

    public Identifier getActiveZoneId() {
        return activeZoneId;
    }

    public Identifier getLastZoneId() {
        return lastZoneId;
    }

    public int getStateTimerTicks() {
        return stateTimerTicks;
    }

    public boolean isLabyrinthStabilized() {
        return labyrinthStabilized;
    }

    public boolean isManualReplayDisruption() {
        return manualReplayDisruption;
    }

    public boolean isPurificationActive() {
        return purificationActive;
    }

    public int getPurificationClears() {
        return purificationClears;
    }

    public void setDisruptionState(boolean active, Identifier zoneId, int remainingTicks) {
        this.isDisruptionActive = active;
        this.activeZoneId = zoneId == null ? NO_ZONE : zoneId;
        this.stateTimerTicks = Math.max(0, remainingTicks);
        setDirty();
    }

    public void setLastZoneId(Identifier lastZoneId) {
        this.lastZoneId = lastZoneId == null ? NO_ZONE : lastZoneId;
        setDirty();
    }

    public boolean advanceDisruptionTimer(int step) {
        this.stateTimerTicks = Math.max(0, this.stateTimerTicks - Math.max(0, step));
        setDirty();
        return this.stateTimerTicks <= 0;
    }

    public void setLabyrinthStabilized(boolean stabilized) {
        this.labyrinthStabilized = stabilized;
        setDirty();
    }

    public void setManualReplayDisruption(boolean manualReplay) {
        this.manualReplayDisruption = manualReplay;
        setDirty();
    }

    public void setPurificationState(boolean active, int clears) {
        this.purificationActive = active;
        this.purificationClears = Math.max(0, clears);
        setDirty();
    }
}
