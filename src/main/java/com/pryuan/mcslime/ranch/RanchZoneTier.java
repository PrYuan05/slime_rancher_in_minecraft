package com.pryuan.mcslime.ranch;

/**
 * Tier definitions for Create-style dynamically resizable ranch devices.
 * Higher tiers unlock wider selectable bounding zones and enhanced device abilities.
 */
public enum RanchZoneTier {
    TIER_1(1, 2, 1.0f, 9),   // up to 5x5 (radius 2 from center)
    TIER_2(2, 4, 1.3f, 18),  // up to 9x9 (radius 4)
    TIER_3(3, 6, 1.6f, 27);  // up to 13x13 (radius 6)

    private final int level;
    private final int maxRadius;
    private final float efficiencyMultiplier;
    private final int storageSlots;

    RanchZoneTier(int level, int maxRadius, float efficiencyMultiplier, int storageSlots) {
        this.level = level;
        this.maxRadius = maxRadius;
        this.efficiencyMultiplier = efficiencyMultiplier;
        this.storageSlots = storageSlots;
    }

    public int getLevel() { return level; }
    public int getMaxRadius() { return maxRadius; }
    public float getEfficiencyMultiplier() { return efficiencyMultiplier; }
    public int getStorageSlots() { return storageSlots; }

    public int clampRadius(int requested) {
        return Math.max(1, Math.min(maxRadius, requested));
    }

    public RanchZoneTier next() {
        return switch (this) {
            case TIER_1 -> TIER_2;
            case TIER_2, TIER_3 -> TIER_3;
        };
    }

    public static RanchZoneTier byLevel(int level) {
        return switch (level) {
            case 2 -> TIER_2;
            case 3 -> TIER_3;
            default -> TIER_1;
        };
    }
}
