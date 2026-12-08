package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Runtime cache of registered Overworld archipelago biome {@link Holder}s, bound before
 * level creation on {@code ServerAboutToStartEvent} and cleared on server shutdown.
 */
public final class ArchipelagoBiomeCache {
    private static volatile Map<ResourceKey<Biome>, Holder<Biome>> HOLDERS = Map.of();
    private static volatile Set<Holder<Biome>> HOLDER_SET = Set.of();

    private ArchipelagoBiomeCache() {}

    public static void bind(RegistryAccess access) {
        if (access == null) {
            return;
        }
        Optional<Registry<Biome>> lookupOpt = access.lookup(Registries.BIOME);
        if (lookupOpt.isEmpty()) {
            return;
        }
        Registry<Biome> lookup = lookupOpt.get();
        Map<ResourceKey<Biome>, Holder<Biome>> map = new LinkedHashMap<>();
        Set<Holder<Biome>> set = new LinkedHashSet<>();
        for (ResourceKey<Biome> key : RainbowIslandBiomes.OVERWORLD_ARCHIPELAGO) {
            lookup.get(key).ifPresent(holder -> {
                map.put(key, holder);
                set.add(holder);
            });
        }

        HOLDERS = Collections.unmodifiableMap(map);
        HOLDER_SET = Collections.unmodifiableSet(set);
        // Self-check: a missing holder makes that part of the archipelago silently fall back to vanilla biomes
        com.pryuan.mcslime.McSlimeMod.LOGGER.info("[Archipelago] biome cache bound {} of {} biomes",
                map.size(), RainbowIslandBiomes.OVERWORLD_ARCHIPELAGO.size());
        for (ResourceKey<Biome> key : RainbowIslandBiomes.OVERWORLD_ARCHIPELAGO) {
            if (!map.containsKey(key)) {
                com.pryuan.mcslime.McSlimeMod.LOGGER.warn("[Archipelago] biome {} is not registered", key.identifier());
            }
        }
    }

    public static void clear() {
        HOLDERS = Map.of();
        HOLDER_SET = Set.of();
    }

    /**
     * True for the overworld biome source. TerraBlender swaps in its own clone of the overworld source while
     * chunks fill their biomes, and that clone is not {@code stable(OVERWORLD)}; missing it left every chunk with
     * vanilla biomes (so vanilla surface rules and features, and no archipelago landmarks). The clone is still
     * recognised by carrying vanilla plains, which no Nether, End or Labyrinth biome source contains.
     */
    public static boolean isOverworld(MultiNoiseBiomeSource source) {
        if (source == null) return false;
        if (source.stable(MultiNoiseBiomeSourceParameterLists.OVERWORLD)) return true;
        return containsOverworldMarker(source.possibleBiomes());
    }

    /** Same test on an already-known biome set (used inside possibleBiomes() itself, to avoid recursion). */
    public static boolean containsOverworldMarker(Set<Holder<Biome>> biomes) {
        for (Holder<Biome> h : biomes) {
            if (h.is(net.minecraft.world.level.biome.Biomes.PLAINS)) return true;
        }
        return false;
    }

    public static Holder<Biome> resolve(ResourceKey<Biome> key) {
        return HOLDERS.get(key);
    }

    public static Set<Holder<Biome>> overworldHolders() {
        return HOLDER_SET;
    }
}
