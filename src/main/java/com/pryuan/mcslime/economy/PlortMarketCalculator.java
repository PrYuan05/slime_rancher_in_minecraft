package com.pryuan.mcslime.economy;

import com.pryuan.mcslime.slime.SlimeSpecies;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Daily floating Plort Market price engine tied to vanilla Villager professions.
 * Selling too many of a single plort depresses next-day prices, encouraging diverse ranching.
 */
public class PlortMarketCalculator {
    public enum Trend {
        UP,
        STABLE,
        DOWN
    }

    public static class MarketEntry {
        public int currentPrice;
        public int previousPrice;
        public int soldToday;

        public MarketEntry(int currentPrice, int previousPrice, int soldToday) {
            this.currentPrice = currentPrice;
            this.previousPrice = previousPrice;
            this.soldToday = soldToday;
        }

        public Trend getTrend() {
            if (currentPrice > previousPrice) return Trend.UP;
            if (currentPrice < previousPrice) return Trend.DOWN;
            return Trend.STABLE;
        }
    }

    private final Map<SlimeSpecies, MarketEntry> entries = new EnumMap<>(SlimeSpecies.class);
    private long lastUpdatedDay = -1L;

    public PlortMarketCalculator() {
        for (SlimeSpecies species : SlimeSpecies.sellable()) {
            int base = species.getBaseEmeraldPrice();
            entries.put(species, new MarketEntry(base, base, 0));
        }
    }

    public int getPrice(SlimeSpecies species) {
        return entries.computeIfAbsent(species, s -> new MarketEntry(s.getBaseEmeraldPrice(), s.getBaseEmeraldPrice(), 0)).currentPrice;
    }

    public Trend getTrend(SlimeSpecies species) {
        return entries.computeIfAbsent(species, s -> new MarketEntry(s.getBaseEmeraldPrice(), s.getBaseEmeraldPrice(), 0)).getTrend();
    }

    public MarketEntry getEntry(SlimeSpecies species) {
        return entries.computeIfAbsent(species, s -> new MarketEntry(s.getBaseEmeraldPrice(), s.getBaseEmeraldPrice(), 0));
    }

    public void recordSale(SlimeSpecies species, int quantity) {
        if (quantity <= 0) return;
        getEntry(species).soldToday += quantity;
    }

    /**
     * Checks whether a given vanilla Villager profession buys the specified plort species.
     */
    public static boolean doesProfessionBuy(String villagerProfessionPath, SlimeSpecies species) {
        if (villagerProfessionPath == null || species == null) return false;
        // Librarians & Clerics both research Pink plorts; other professions match species definition
        if (species == SlimeSpecies.PINK && ("librarian".equals(villagerProfessionPath) || "cleric".equals(villagerProfessionPath))) {
            return true;
        }
        return species.getBuyerProfession().equals(villagerProfessionPath);
    }

    /**
     * Recalculates all plort prices once per Minecraft day based on market randomness + oversupply damping.
     */
    public boolean updateForDay(long currentDay, double volatility, Random random) {
        if (currentDay <= lastUpdatedDay && lastUpdatedDay >= 0) {
            return false;
        }
        lastUpdatedDay = currentDay;
        double clampedVol = Math.max(0.25, Math.min(2.5, volatility));

        for (SlimeSpecies species : SlimeSpecies.sellable()) {
            MarketEntry entry = getEntry(species);
            entry.previousPrice = entry.currentPrice;

            double base = species.getBaseEmeraldPrice();
            // Random swing between 0.70x and 1.45x scaled by volatility
            double swing = 1.0 + ((random.nextDouble() * 0.75 - 0.30) * clampedVol);
            // Oversupply penalty: selling 32+ of a single plort depresses next-day price up to -35%
            double supplyPenalty = Math.min(0.35, (entry.soldToday / 90.0) * 0.35);
            double next = base * Math.max(0.55, swing - supplyPenalty);

            int minPrice = Math.max(1, (int) Math.floor(base * 0.5));
            int maxPrice = Math.max(minPrice + 1, (int) Math.ceil(base * 1.8));
            entry.currentPrice = Math.max(minPrice, Math.min(maxPrice, (int) Math.round(next)));
            entry.soldToday = 0;
        }
        return true;
    }

    public long getLastUpdatedDay() {
        return lastUpdatedDay;
    }

    public void setLastUpdatedDay(long lastUpdatedDay) {
        this.lastUpdatedDay = lastUpdatedDay;
    }

    public Map<SlimeSpecies, MarketEntry> getAllEntries() {
        return entries;
    }
}
