package com.pryuan.mcslime.economy;

import com.mojang.serialization.Codec;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * World-level global Refinery material storage (SR1/SR2 style), shared across all Refinery multiblocks
 * and remote Refinery Links.
 */
public class RefinerySavedData extends SavedData {
    public static final Codec<RefinerySavedData> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
            .xmap(map -> {
                RefinerySavedData data = new RefinerySavedData();
                map.forEach((k, v) -> {
                    if (v != null && v > 0) data.add(k, v);
                });
                return data;
            }, data -> new LinkedHashMap<>(data.storedMaterials));

    public static final SavedDataType<RefinerySavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("refinery_storage"),
            RefinerySavedData::new,
            CODEC
    );

    public static final String MATRIX = "mcslime:nullifier_matrix";
    public static final int MATRIX_WORTH = 3;

    private final Map<String, Integer> storedMaterials = new LinkedHashMap<>();

    public static RefinerySavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * Older worlds may hold a Nullifier Matrix, once the Nullifier's one-off part. It cost Gigi's 3 Prisma Plorts and no
     * recipe takes it any more, so it counts as those (nobody can get another one).
     */
    private int add(String itemId, int count) {
        if (MATRIX.equals(itemId)) return storedMaterials.merge("mcslime:prisma_plort", count * MATRIX_WORTH, Integer::sum);
        return storedMaterials.merge(itemId, count, Integer::sum);
    }

    public int deposit(String itemId, int count) {
        if (itemId == null || itemId.isEmpty() || count <= 0) return 0;
        int total = add(itemId, count);
        setDirty();
        return total;
    }

    public Map<String, Integer> mutableMaterials() {
        return storedMaterials;
    }

    public Map<String, Integer> getStoredMaterials() {
        return Collections.unmodifiableMap(storedMaterials);
    }

    public int getCount(String itemId) {
        return storedMaterials.getOrDefault(itemId, 0);
    }

    public void mergeFrom(Map<String, Integer> legacy) {
        if (legacy == null || legacy.isEmpty()) return;
        boolean changed = false;
        for (var e : legacy.entrySet()) {
            if (e.getValue() != null && e.getValue() > 0) {
                add(e.getKey(), e.getValue());
                changed = true;
            }
        }
        if (changed) setDirty();
    }
}
