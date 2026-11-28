package com.pryuan.mcslime.slime;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Pure implementation of Slime Rancher 2's Shuffle Bag algorithm for Radiant (shiny) slimes.
 * Guarantees that every species produces exactly 1 Radiant spawn within its configured bag size,
 * preventing infinite bad-luck streaks while preserving rare excitement.
 */
public class RadiantShuffleBag {
    public static class BagState {
        public int spawnedCount;
        public int radiantIndex;
        public int bagSize;

        public BagState(int spawnedCount, int radiantIndex, int bagSize) {
            this.spawnedCount = spawnedCount;
            this.radiantIndex = radiantIndex;
            this.bagSize = Math.max(1, bagSize);
        }
    }

    private final Map<SlimeSpecies, BagState> bags = new EnumMap<>(SlimeSpecies.class);

    public boolean rollNextSpawn(SlimeSpecies species, double bagSizeMultiplier, Random random) {
        int effectiveSize = Math.max(1, (int) Math.round(species.getRadiantShuffleBagSize() * bagSizeMultiplier));
        BagState state = bags.computeIfAbsent(species, s -> new BagState(0, random.nextInt(effectiveSize), effectiveSize));
        if (state.bagSize != effectiveSize) {
            state.bagSize = effectiveSize;
            if (state.radiantIndex >= effectiveSize) {
                state.radiantIndex = random.nextInt(effectiveSize);
            }
        }

        boolean isRadiant = (state.spawnedCount == state.radiantIndex);
        state.spawnedCount++;
        if (state.spawnedCount >= state.bagSize) {
            state.spawnedCount = 0;
            state.radiantIndex = random.nextInt(state.bagSize);
        }
        return isRadiant;
    }

    public Map<SlimeSpecies, BagState> getBags() {
        return bags;
    }

    public void setBag(SlimeSpecies species, int spawnedCount, int radiantIndex, int bagSize) {
        bags.put(species, new BagState(spawnedCount, radiantIndex, bagSize));
    }
}
