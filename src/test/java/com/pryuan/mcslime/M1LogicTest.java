package com.pryuan.mcslime;

import com.pryuan.mcslime.block.GiantEggBlock;
import com.pryuan.mcslime.block.TreasurePodBlock;
import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-Java unit tests added in Milestone 1 covering Treasure Pods, Knockout Vacpack clearing,
 * Vacpack slot invariants, Emerald Pouch edge cases, Plort Market bounds, and Corral geometry.
 */
class M1LogicTest {

    @Test
    void treasurePodTierForBiomeCoversGreenBluePurple() {
        assertEquals(TreasurePodBlock.PodTier.GREEN, TreasurePodBlock.tierForBiome("rainbow_fields"));
        assertEquals(TreasurePodBlock.PodTier.GREEN, TreasurePodBlock.tierForBiome("plains"));
        assertEquals(TreasurePodBlock.PodTier.GREEN, TreasurePodBlock.tierForBiome(null));

        assertEquals(TreasurePodBlock.PodTier.BLUE, TreasurePodBlock.tierForBiome("starlight_strand"));
        assertEquals(TreasurePodBlock.PodTier.BLUE, TreasurePodBlock.tierForBiome("warm_ocean"));
        assertEquals(TreasurePodBlock.PodTier.BLUE, TreasurePodBlock.tierForBiome("jungle"));

        assertEquals(TreasurePodBlock.PodTier.PURPLE, TreasurePodBlock.tierForBiome("ember_valley"));
        assertEquals(TreasurePodBlock.PodTier.PURPLE, TreasurePodBlock.tierForBiome("powderfall_bluffs"));
        assertEquals(TreasurePodBlock.PodTier.PURPLE, TreasurePodBlock.tierForBiome("badlands"));
        assertEquals(TreasurePodBlock.PodTier.PURPLE, TreasurePodBlock.tierForBiome("snowy_peaks"));
    }

    @Test
    void treasurePodTierRewardsScaleMonotonically() {
        assertTrue(TreasurePodBlock.PodTier.GREEN.minEmeralds < TreasurePodBlock.PodTier.BLUE.minEmeralds);
        assertTrue(TreasurePodBlock.PodTier.BLUE.minEmeralds < TreasurePodBlock.PodTier.PURPLE.minEmeralds);
        assertEquals("chests/treasure_pod_green", TreasurePodBlock.PodTier.GREEN.lootTableKey().identifier().getPath());
        assertEquals("chests/treasure_pod_blue", TreasurePodBlock.PodTier.BLUE.lootTableKey().identifier().getPath());
        assertEquals("chests/treasure_pod_purple", TreasurePodBlock.PodTier.PURPLE.lootTableKey().identifier().getPath());
    }

    @Test
    void vacpackClearVacSlotsClearsTanksButPreservesUpgradesAndWater() {
        VacpackInventoryModel vac = new VacpackInventoryModel();
        vac.setTankLevel(2);
        vac.setHasWaterTank(true);
        vac.setHasJetpack(true);
        vac.setHasPulseWave(true);
        vac.fillWater(25);
        vac.tryInsert("item:mcslime:pink_plort", 10);
        vac.tryInsert("slime:honey", 3);

        int lost = vac.clearVacSlots();
        assertEquals(13, lost);
        for (VacpackInventoryModel.VacSlot slot : vac.getSlots()) {
            assertTrue(slot.isEmpty());
        }
        assertEquals(2, vac.getTankLevel());
        assertTrue(vac.hasWaterTank());
        assertTrue(vac.hasJetpack());
        assertTrue(vac.hasPulseWave());
        assertEquals(25, vac.getWaterAmount());
    }

    @Test
    void vacpackCanInsertRespectsCapacityAndFourSlots() {
        VacpackInventoryModel vac = new VacpackInventoryModel();
        int cap = vac.getSlotCapacity();
        assertEquals(cap, vac.tryInsert("item:mcslime:pink_plort", cap + 10));
        assertFalse(vac.canInsert("item:mcslime:pink_plort"), "Full slot for same item should reject more");
        assertTrue(vac.canInsert("item:mcslime:honey_plort"), "Empty slots should accept other items");

        vac.tryInsert("item:mcslime:honey_plort", 1);
        vac.tryInsert("item:mcslime:tabby_plort", 1);
        vac.tryInsert("item:mcslime:rock_plort", 1);
        assertFalse(vac.canInsert("item:mcslime:cotton_plort"), "All 4 slots occupied by other items");
        assertTrue(vac.canInsert("item:mcslime:honey_plort"), "Existing partially filled slot still accepts");
    }

    @Test
    void vacpackSlotCyclingWrapsWithAndWithoutWaterTank() {
        VacpackInventoryModel vac = new VacpackInventoryModel();
        vac.setSelectedSlot(0);
        vac.cycleSlot(-1);
        assertEquals(3, vac.getSelectedSlot());
        assertFalse(vac.isWaterSlotSelected());

        vac.setHasWaterTank(true);
        vac.setSelectedSlot(4);
        assertTrue(vac.isWaterSlotSelected());
        vac.cycleSlot(1);
        assertEquals(0, vac.getSelectedSlot());
    }

    @Test
    void emeraldPouchDepositWithdrawNeverGoesNegative() {
        EmeraldPouchModel pouch = new EmeraldPouchModel();
        pouch.deposit(-100);
        assertEquals(0, pouch.getBalance());
        pouch.deposit(50);
        assertEquals(50, pouch.getBalance());
        assertEquals(30, pouch.withdraw(30));
        assertEquals(20, pouch.getBalance());
        assertEquals(20, pouch.withdraw(999));
        assertEquals(0, pouch.getBalance());
    }

    @Test
    void plortMarketOversupplyDampsWithinReasonableBounds() {
        PlortMarketCalculator fresh = new PlortMarketCalculator();
        PlortMarketCalculator saturated = new PlortMarketCalculator();
        saturated.recordSale(SlimeSpecies.HONEY, 200);
        fresh.updateForDay(10L, 1.0, new java.util.Random(42L));
        saturated.updateForDay(10L, 1.0, new java.util.Random(42L));

        int freshPrice = fresh.getPrice(SlimeSpecies.HONEY);
        int saturatedPrice = saturated.getPrice(SlimeSpecies.HONEY);
        assertTrue(freshPrice >= 1, "Market price must stay positive");
        assertTrue(saturatedPrice >= 1, "Saturated price must stay positive");
        assertTrue(saturatedPrice <= freshPrice, "Heavy oversupply must dampen price");
    }

    @Test
    void corralZoneGeometryChecksInsideAndWallDistance() {
        var square = CorralZoneSavedData.CorralZone.polygon(
                List.of(
                        new CorralZoneSavedData.Vertex2D(0, 0),
                        new CorralZoneSavedData.Vertex2D(6, 0),
                        new CorralZoneSavedData.Vertex2D(6, 6),
                        new CorralZoneSavedData.Vertex2D(0, 6)
                ),
                64.0, 1, false, false, false);
        assertTrue(CorralZoneSavedData.isInsideHorizontally(square, 3.0, 3.0));
        assertFalse(CorralZoneSavedData.isInsideHorizontally(square, 8.0, 3.0));
        assertEquals(2.0, CorralZoneSavedData.distanceToWall(square, 8.0, 3.0), 1e-6);

        var circle = CorralZoneSavedData.CorralZone.circle(0.0, 0.0, 5.0, 64.0, 1, false, false, false);
        assertTrue(CorralZoneSavedData.isInsideHorizontally(circle, 2.0, 2.0));
        assertFalse(CorralZoneSavedData.isInsideHorizontally(circle, 6.0, 0.0));
    }

    @Test
    void slimeSpeciesHaveUniqueIdsAndValidColors() {
        Set<String> ids = new HashSet<>();
        for (SlimeSpecies sp : SlimeSpecies.values()) {
            assertNotNull(sp.getId());
            assertFalse(sp.getId().isBlank());
            assertTrue(ids.add(sp.getId()), "Duplicate species id: " + sp.getId());
            assertTrue(sp.getOuterColor() >= 0 && sp.getOuterColor() <= 0xFFFFFF);
        }
        assertEquals(28, ids.size(), "Expected all 28 registered SlimeSpecies");
    }

    @Test
    void fireAndYolkyFavoriteToysMatchM1BonusConstants() {
        assertEquals("charcoal_brick", SlimeSpecies.FIRE.getFavoriteToyId());
        assertEquals(GiantEggBlock.YOLKY_FAVORITE_TOY_ID, SlimeSpecies.YOLKY.getFavoriteToyId());
        assertEquals(3600, GiantEggBlock.STALE_AFTER_TICKS);
    }
}
