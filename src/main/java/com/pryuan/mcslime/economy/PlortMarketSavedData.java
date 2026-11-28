package com.pryuan.mcslime.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Per-world SavedData persisting daily Villager Floating Plort Market prices and supply counters.
 */
public class PlortMarketSavedData extends SavedData {
    private record EntryRecord(String speciesId, int currentPrice, int previousPrice, int soldToday) {
        static final Codec<EntryRecord> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("species").forGetter(EntryRecord::speciesId),
                Codec.INT.fieldOf("current").forGetter(EntryRecord::currentPrice),
                Codec.INT.fieldOf("previous").forGetter(EntryRecord::previousPrice),
                Codec.INT.fieldOf("sold_today").forGetter(EntryRecord::soldToday)
        ).apply(inst, EntryRecord::new));
    }

    public static final Codec<PlortMarketSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.LONG.fieldOf("last_day").forGetter(d -> d.calculator.getLastUpdatedDay()),
            EntryRecord.CODEC.listOf().fieldOf("entries").forGetter(d -> {
                List<EntryRecord> list = new ArrayList<>();
                d.calculator.getAllEntries().forEach((species, e) ->
                        list.add(new EntryRecord(species.getId(), e.currentPrice, e.previousPrice, e.soldToday)));
                return list;
            })
    ).apply(inst, (lastDay, entries) -> {
        PlortMarketSavedData data = new PlortMarketSavedData();
        data.calculator.setLastUpdatedDay(lastDay);
        for (EntryRecord r : entries) {
            var entry = data.calculator.getEntry(SlimeSpecies.byId(r.speciesId()));
            entry.currentPrice = r.currentPrice();
            entry.previousPrice = r.previousPrice();
            entry.soldToday = r.soldToday();
        }
        return data;
    }));

    public static final SavedDataType<PlortMarketSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("plort_market"),
            PlortMarketSavedData::new,
            CODEC
    );

    private final PlortMarketCalculator calculator = new PlortMarketCalculator();
    private final Random random = new Random();

    public static PlortMarketSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public PlortMarketCalculator getCalculator() {
        return calculator;
    }

    public void tickDayCheck(ServerLevel level) {
        long day = level.getOverworldClockTime() / 24000L;
        if (calculator.updateForDay(day, McSlimeConfig.MARKET_VOLATILITY.getAsDouble(), random)) {
            setDirty();
        }
    }

    public int sellPlorts(SlimeSpecies species, int count) {
        int price = calculator.getPrice(species);
        calculator.recordSale(species, count);
        setDirty();
        return price * count;
    }
}
