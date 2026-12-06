package com.pryuan.mcslime;

import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.RefineryRecipeRegistry;
import com.pryuan.mcslime.ranch.RanchZoneTier;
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
    void refineryHasNoNonWikiAccessoryRecipes() {
        assertNull(RefineryRecipeRegistry.byId("hydro_bubble"));
        assertNull(RefineryRecipeRegistry.byId("ribbon_bow"));
        assertNull(RefineryRecipeRegistry.byId("mini_crown"));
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
        assertEquals(32, vac.getSlotCapacity());
        assertEquals(0, vac.getWaterCapacity());

        assertEquals(20, vac.tryInsert("slime:pink", 20));
        assertEquals(12, vac.tryInsert("slime:pink", 15));
        VacpackInventoryModel vac2 = new VacpackInventoryModel();
        assertEquals(32, vac2.tryInsert("slime:pink", 32));
        assertEquals(5, vac2.tryInsert("slime:honey", 5));
        assertEquals("slime:pink", vac2.extractOneFromSelected());
        assertEquals(31, vac2.getSlot(0).count);

        vac2.setHasWaterTank(true);
        vac2.setTankLevel(2);
        assertEquals(64, vac2.getSlotCapacity());
        assertEquals(64, vac2.fillWater(100));
        assertTrue(vac2.consumeWater(10));
        assertEquals(54, vac2.getWaterAmount());
    }

    @Test
    void ranchZoneTierClamping() {
        assertEquals(3, RanchZoneTier.TIER_1.clampRadius(10));
        assertEquals(5, RanchZoneTier.TIER_2.clampRadius(10));
        assertEquals(7, RanchZoneTier.TIER_3.clampRadius(10));
        assertEquals(1, RanchZoneTier.TIER_1.clampRadius(0));
    }

    @Test
    void slimeExpressionAndFaceGeometryAlignment() {
        var exprs = com.pryuan.mcslime.slime.SlimeExpression.values();
        var presets = com.pryuan.mcslime.client.render.SlimeFace.Expr.values();
        assertEquals(10, exprs.length);
        assertEquals(exprs.length, presets.length);
        for (int i = 0; i < exprs.length; i++) {
            assertEquals(exprs[i].name(), presets[i].name(), "Ordinal mismatch at " + i);
            assertEquals(exprs[i], com.pryuan.mcslime.slime.SlimeExpression.byId((byte) i));
            var quadsHi = com.pryuan.mcslime.client.render.SlimeFace.build(presets[i].params, false);
            var quadsLo = com.pryuan.mcslime.client.render.SlimeFace.build(presets[i].params, true);
            assertFalse(quadsHi.isEmpty());
            assertFalse(quadsLo.isEmpty());
            for (float[] q : quadsHi) {
                for (float v : q) {
                    assertTrue(Float.isFinite(v), "Non-finite vertex in " + presets[i]);
                }
            }
        }
        // Verify NEUTRAL smirk center (mouthX = +1.3) projects to negative model X (viewer's RIGHT when facing +Z)
        float[] pt = new float[3];
        com.pryuan.mcslime.client.render.SlimeBodyMesh.facePoint(
                com.pryuan.mcslime.client.render.SlimeFace.Expr.NEUTRAL.params.mouthX(),
                com.pryuan.mcslime.client.render.SlimeFace.Expr.NEUTRAL.params.mouthY(),
                0.02f, com.pryuan.mcslime.client.render.SlimeBodyMesh.Params.REST, pt);
        assertTrue(pt[0] < -1.0f, "Smirk must map to negative model X (viewer's RIGHT), got " + pt[0]);
        assertTrue(pt[2] < -5.5f, "Face must project outward along -Z front normal, got " + pt[2]);
    }

    @Test
    void corralZonePolygonAndCircleBarrierPhysics() {
        // Pentagon with diagonal edges
        var pentagon = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(
                java.util.List.of(
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(0, 0),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(6, 0),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(7, 4),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(3, 7),
                        new com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D(-1, 4)
                ), 64.0, 1, false, false, false);
        assertFalse(com.pryuan.mcslime.ranch.CorralZoneSavedData.isSelfIntersecting(pentagon.vertices()));
        assertTrue(com.pryuan.mcslime.ranch.CorralZoneSavedData.polygonArea(pentagon.vertices()) <= 49.0);

        // Slime inside trying to cross bottom wall z=0 -> blocked & bounced inward
        var res = com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceZone(pentagon, 3.0, 64.5, 0.4, 0.1, -0.5, 0.4, false);
        assertTrue(res.blocked(), "Slime must be blocked by polygon wall");
        assertTrue(res.newVz() > 0, "Slime must bounce back inward");

        // Cotton Slime jumping above 2-block wall clears normal corral, but is blocked by 4-block High Walls
        var jumpNormal = com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceZone(pentagon, 3.0, 66.2, 0.4, 0.0, -0.5, 0.4, false);
        assertFalse(jumpNormal.blocked(), "High jump should clear 2-block wall");
        var highPentagon = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.polygon(pentagon.vertices(), 64.0, 1, true, false, false);
        var jumpHigh = com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceZone(highPentagon, 3.0, 66.2, 0.4, 0.0, -0.5, 0.4, false);
        assertTrue(jumpHigh.blocked(), "4-block High Walls must block high jump");

        // VacPack-launched slime passes through during 1s grace window
        var vacShot = com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceZone(pentagon, 3.0, 64.5, 0.4, 0.0, -0.5, 0.4, true);
        assertFalse(vacShot.blocked(), "VacPack-launched slime must pass through wall");

        // Circle corral blocks slime crossing radius
        var circle = com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.circle(0.0, 0.0, 4.0, 64.0, 1, false, false, false);
        var cRes = com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceZone(circle, 3.5, 64.5, 0.0, 0.5, 0.2, 0.4, false);
        assertTrue(cRes.blocked(), "Circle corral must block slime crossing radius");
        assertTrue(cRes.newVx() < 0, "Circle corral must bounce slime inward");
    }

    @Test
    void slimepediaCatalogContainsAllSr2TabsAndCoreEntries() {
        var byTab = com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.build();
        assertEquals(com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Tab.values().length, byTab.size());
        assertEquals(com.pryuan.mcslime.slime.SlimeSpecies.values().length,
                byTab.get(com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Tab.SLIMES).size(),
                "Slimes tab must list every registered SlimeSpecies");
        var allIds = byTab.values().stream()
                .flatMap(java.util.List::stream)
                .map(com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Entry::id)
                .toList();
        assertTrue(allIds.size() >= 100, "Expected full SR2 Slimepedia catalog (>=100 entries)");
        assertTrue(allIds.contains("slime_pink"));
        assertTrue(allIds.contains("ranch_corral"));
        assertTrue(allIds.contains("ranch_garden"));
        assertTrue(allIds.contains("ranch_refinery"));
        assertTrue(allIds.contains("tech_vacpack"));
    }

    @Test
    void allSlimeSpeciesHaveUniqueFavoriteToysAndRefineryRecipes() {
        var toyIds = new java.util.HashSet<String>();
        for (com.pryuan.mcslime.slime.SlimeSpecies species : com.pryuan.mcslime.slime.SlimeSpecies.values()) {
            String toyId = species.getFavoriteToyId();
            if (species == com.pryuan.mcslime.slime.SlimeSpecies.SHADOW || species.isRareWild()) {
                assertNull(toyId, "SR2 Shadow, Gold and Lucky have no favourite toy"); continue;
            }
            assertNotNull(toyId, "Species missing favoriteToyId: " + species);
            assertTrue(toyIds.add(toyId), "Duplicate favoriteToyId across species: " + toyId);
            assertNotNull(RefineryRecipeRegistry.byId(toyId), "Missing refinery recipe for toy: " + toyId);
        }
        assertEquals(com.pryuan.mcslime.slime.SlimeSpecies.values().length - 3, toyIds.size(), "Every species except Shadow, Gold and Lucky (no toy in SR2) must have a distinct favorite toy");
        assertNotNull(RefineryRecipeRegistry.byId("rocket_ship"), "Hyper Rocket Ship toy recipe must exist");
    }

    @Test
    void vanillaChickenReplacementPicksBiomeAppropriateSRChickens() {
        var rng = net.minecraft.util.RandomSource.create(12345L);
        assertEquals("sea_chick", com.pryuan.mcslime.event.McSlimeEvents.pickChickenVariantForBiome("beach", true, rng));
        assertEquals("stony_chick", com.pryuan.mcslime.event.McSlimeEvents.pickChickenVariantForBiome("windswept_hills", true, rng));
        assertEquals("briar_chick", com.pryuan.mcslime.event.McSlimeEvents.pickChickenVariantForBiome("jungle", true, rng));
        assertEquals("painted_chick", com.pryuan.mcslime.event.McSlimeEvents.pickChickenVariantForBiome("badlands", true, rng));
        assertEquals("candied_chick", com.pryuan.mcslime.event.McSlimeEvents.pickChickenVariantForBiome("cherry_grove", true, rng));
        assertEquals("thunder_chick", com.pryuan.mcslime.event.McSlimeEvents.pickChickenVariantForBiome("snowy_plains", true, rng));
        assertEquals("chickadoo", com.pryuan.mcslime.event.McSlimeEvents.pickChickenVariantForBiome("plains", true, rng));
    }
}
