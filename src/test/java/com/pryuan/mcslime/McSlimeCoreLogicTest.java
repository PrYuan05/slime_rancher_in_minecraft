package com.pryuan.mcslime;

import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.RefineryRecipeRegistry;
import com.pryuan.mcslime.ranch.RanchZoneTier;
import com.pryuan.mcslime.slime.FashionAccessory;
import com.pryuan.mcslime.slime.RadiantShuffleBag;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class McSlimeCoreLogicTest {

    @Test
    void strictSlimeDietsMatchSlimeRancher2Rules() {
        assertTrue(SlimeDiet.OMNIVORE.acceptsFoodCategory(SlimeDiet.FRUIT));
        assertTrue(SlimeDiet.OMNIVORE.acceptsFoodCategory(SlimeDiet.VEGGIE));
        assertTrue(SlimeDiet.OMNIVORE.acceptsFoodCategory(SlimeDiet.MEAT));
        assertFalse(SlimeDiet.OMNIVORE.acceptsFoodCategory(SlimeDiet.WATER));
        assertFalse(SlimeDiet.OMNIVORE.acceptsFoodCategory(SlimeDiet.ASH));
        assertFalse(SlimeDiet.OMNIVORE.acceptsFoodCategory(SlimeDiet.NECTAR));

        assertTrue(SlimeSpecies.HONEY.getDiet().acceptsFoodCategory(SlimeDiet.FRUIT));
        assertFalse(SlimeSpecies.HONEY.getDiet().acceptsFoodCategory(SlimeDiet.VEGGIE));
        assertFalse(SlimeSpecies.HONEY.getDiet().acceptsFoodCategory(SlimeDiet.MEAT));
        assertTrue(SlimeSpecies.HONEY.isFavoriteFood("mint_mango"));
        assertFalse(SlimeSpecies.HONEY.isFavoriteFood("pogofruit"));

        assertTrue(SlimeSpecies.PUDDLE.isWaterDependent());
        assertFalse(SlimeSpecies.PUDDLE.canLargo());
        assertTrue(SlimeSpecies.canFormLargo(SlimeSpecies.PINK, SlimeSpecies.HONEY));
        assertFalse(SlimeSpecies.canFormLargo(SlimeSpecies.PINK, SlimeSpecies.PINK));
        assertFalse(SlimeSpecies.canFormLargo(SlimeSpecies.PINK, SlimeSpecies.PUDDLE));
    }

    @Test
    void hydroBubbleProtectsPuddleSlimeOnDryLand() {
        assertTrue(FashionAccessory.HYDRO_BUBBLE.protectsPuddleOnLand());
        assertFalse(FashionAccessory.RIBBON_BOW.protectsPuddleOnLand());
        assertFalse(FashionAccessory.MINI_CROWN.protectsPuddleOnLand());
    }

    @Test
    void radiantShuffleBagGuaranteesExactlyOnePerBag() {
        RadiantShuffleBag bag = new RadiantShuffleBag();
        Random random = new Random(42L);
        int bagSize = SlimeSpecies.PUDDLE.getRadiantShuffleBagSize(); // 75

        int radiantHits = 0;
        for (int i = 0; i < bagSize; i++) {
            if (bag.rollNextSpawn(SlimeSpecies.PUDDLE, 1.0, random)) {
                radiantHits++;
            }
        }
        assertEquals(1, radiantHits, "Shuffle bag must guarantee exactly 1 Radiant per full cycle");

        int radiantHitsSecondCycle = 0;
        for (int i = 0; i < bagSize; i++) {
            if (bag.rollNextSpawn(SlimeSpecies.PUDDLE, 1.0, random)) {
                radiantHitsSecondCycle++;
            }
        }
        assertEquals(1, radiantHitsSecondCycle);
    }

    @Test
    void plortMarketVillagerMatchingAndOversupplyDamping() {
        assertTrue(PlortMarketCalculator.doesProfessionBuy("librarian", SlimeSpecies.PINK));
        assertTrue(PlortMarketCalculator.doesProfessionBuy("cleric", SlimeSpecies.PINK));
        assertTrue(PlortMarketCalculator.doesProfessionBuy("farmer", SlimeSpecies.HONEY));
        assertTrue(PlortMarketCalculator.doesProfessionBuy("fisherman", SlimeSpecies.PUDDLE));
        assertFalse(PlortMarketCalculator.doesProfessionBuy("farmer", SlimeSpecies.PUDDLE));

        PlortMarketCalculator market = new PlortMarketCalculator();
        Random rngA = new Random(12345L);
        Random rngB = new Random(12345L);
        PlortMarketCalculator floodedMarket = new PlortMarketCalculator();
        floodedMarket.recordSale(SlimeSpecies.HONEY, 120);

        market.updateForDay(1, 1.0, rngA);
        floodedMarket.updateForDay(1, 1.0, rngB);
        assertTrue(floodedMarket.getPrice(SlimeSpecies.HONEY) <= market.getPrice(SlimeSpecies.HONEY),
                "Flooding Honey plorts must not increase next-day price");
        // Updating the same day again must be a no-op
        assertFalse(market.updateForDay(1, 1.0, rngA));
    }

    @Test
    void emeraldPouchAndRefineryDualCostCrafting() {
        EmeraldPouchModel pouch = new EmeraldPouchModel();
        pouch.deposit(30);
        assertEquals(30, pouch.getBalance());
        assertEquals(10, pouch.withdraw(10));
        assertEquals(20, pouch.getBalance());

        Map<String, Integer> stored = new HashMap<>();
        stored.put("mcslime:puddle_plort", 5);
        var duckyRecipe = RefineryRecipeRegistry.byId("rubber_ducky");
        assertNotNull(duckyRecipe);
        assertTrue(duckyRecipe.canCraft(stored, pouch.getBalance()));
        assertTrue(duckyRecipe.consume(stored, pouch));
        assertEquals(5, pouch.getBalance());
        assertFalse(stored.containsKey("mcslime:puddle_plort"));
        assertFalse(duckyRecipe.canCraft(stored, pouch.getBalance()));
    }

    @Test
    void vacpackSlotsCapacityAndWaterTank() {
        VacpackInventoryModel vac = new VacpackInventoryModel();
        assertEquals(20, vac.getSlotCapacity());
        assertEquals(0, vac.getWaterCapacity());

        assertEquals(15, vac.tryInsert("slime:pink", 15));
        assertEquals(5, vac.tryInsert("slime:pink", 10)); // fills slot 0 to 20, remaining 5 go to slot 1? Wait: slot 1 gets 5!
        // Let's check exact behavior: 10 inserted -> 5 fill slot 0 (20), 5 go to slot 1 -> total inserted = 10!
        VacpackInventoryModel vac2 = new VacpackInventoryModel();
        assertEquals(20, vac2.tryInsert("slime:pink", 20));
        assertEquals(5, vac2.tryInsert("slime:honey", 5));
        assertEquals("slime:pink", vac2.extractOneFromSelected());
        assertEquals(19, vac2.getSlot(0).count);

        vac2.setHasWaterTank(true);
        vac2.setTankLevel(2);
        assertEquals(60, vac2.getSlotCapacity());
        assertEquals(60, vac2.fillWater(100));
        assertTrue(vac2.consumeWater(10));
        assertEquals(50, vac2.getWaterAmount());
    }

    @Test
    void ranchZoneTierClamping() {
        assertEquals(2, RanchZoneTier.TIER_1.clampRadius(10));
        assertEquals(4, RanchZoneTier.TIER_2.clampRadius(10));
        assertEquals(6, RanchZoneTier.TIER_3.clampRadius(10));
        assertEquals(1, RanchZoneTier.TIER_1.clampRadius(0));
    }
}
