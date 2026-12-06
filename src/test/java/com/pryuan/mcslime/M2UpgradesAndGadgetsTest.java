package com.pryuan.mcslime;

import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.economy.RefineryRecipeRegistry;
import com.pryuan.mcslime.economy.RefinerySavedData;
import com.pryuan.mcslime.ranch.TeleporterSavedData;
import com.pryuan.mcslime.vacpack.VacHotbar;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for Milestone 2: SR2 Vacpack Upgrades (Heart Module, Regenerator, Dash Boots, Extra Tank)
 * and Science Gadgets (Slime Bait, Hydro Turret, Teleporter, Market Link, Refinery Link + DataGen assets).
 */
class M2UpgradesAndGadgetsTest {
    private static final Path PROJECT_ROOT = findProjectRoot();

    private static Path findProjectRoot() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    @Test
    void heartModuleRegeneratorAndDashBootsClampAndScaleCorrectly() {
        VacpackInventoryModel vac = new VacpackInventoryModel();
        assertEquals(0.0, vac.getMaxHealthBonus(), 1e-6);
        assertEquals(0, vac.getRegenIntervalTicks());
        assertEquals(0.0, vac.getSpeedBonusMultiplier(), 1e-6);

        vac.setHeartModuleLevel(10);
        assertEquals(4, vac.getHeartModuleLevel());
        assertEquals(16.0, vac.getMaxHealthBonus(), 1e-6);

        vac.setRegeneratorLevel(1);
        assertEquals(60, vac.getRegenIntervalTicks());
        vac.setRegeneratorLevel(5);
        assertEquals(2, vac.getRegeneratorLevel());
        assertEquals(30, vac.getRegenIntervalTicks());

        vac.setDashBootsLevel(2);
        assertEquals(0.30, vac.getSpeedBonusMultiplier(), 1e-6);
        vac.setDashBootsLevel(-3);
        assertEquals(0, vac.getDashBootsLevel());
    }

    @Test
    void extraTankExpandsActiveSlotsAndWaterIndexUpToSix() {
        VacpackInventoryModel vac = new VacpackInventoryModel();
        vac.setHasWaterTank(true);
        assertEquals(4, vac.getActiveSlotCount());
        assertEquals(4, vac.getWaterSlotIndex());
        assertEquals(5, VacHotbar.firstVacSlot(vac));

        vac.setExtraTankLevel(1);
        assertEquals(5, vac.getActiveSlotCount());
        assertEquals(5, vac.getWaterSlotIndex());
        assertEquals(4, VacHotbar.firstVacSlot(vac));

        vac.setExtraTankLevel(2);
        assertEquals(6, vac.getActiveSlotCount());
        assertEquals(6, vac.getWaterSlotIndex());
        assertEquals(3, VacHotbar.firstVacSlot(vac));

        vac.setSelectedSlot(6);
        assertTrue(vac.isWaterSlotSelected());
        vac.cycleSlot(1);
        assertEquals(0, vac.getSelectedSlot());
    }

    @Test
    void m2UpgradeAndGadgetRecipesExistAndRespectMaxLevels() {
        String[] upgradeIds = {"vac_heart_module", "vac_regenerator", "vac_dash_boots", "vac_extra_tank"};
        for (String id : upgradeIds) {
            assertNotNull(RefineryRecipeRegistry.byId(id), "Missing M2 upgrade recipe: " + id);
        }
        String[] gadgetIds = {"slime_bait", "hydro_turret", "teleporter", "market_link", "refinery_link"};
        for (String id : gadgetIds) {
            assertNotNull(RefineryRecipeRegistry.byId(id), "Missing M2 gadget recipe: " + id);
        }

        VacpackInventoryModel vac = new VacpackInventoryModel();
        assertFalse(RefineryBlockEntity.alreadyOwned(RefineryRecipeRegistry.byId("vac_heart_module"), vac));
        vac.setHeartModuleLevel(4);
        assertTrue(RefineryBlockEntity.alreadyOwned(RefineryRecipeRegistry.byId("vac_heart_module"), vac));

        vac.setExtraTankLevel(2);
        assertTrue(RefineryBlockEntity.alreadyOwned(RefineryRecipeRegistry.byId("vac_extra_tank"), vac));
    }

    @Test
    void teleporterSavedDataPairsAcrossDimensionsAndUnregistersCleanly() {
        TeleporterSavedData data = new TeleporterSavedData();
        BlockPos a = new BlockPos(10, 64, 20);
        BlockPos b = new BlockPos(-50, 70, 80);

        data.register(2, "minecraft:overworld", a);
        assertTrue(data.findPartner(2, "minecraft:overworld", a).isEmpty());

        data.register(2, "minecraft:the_nether", b);
        var partner = data.findPartner(2, "minecraft:overworld", a);
        assertTrue(partner.isPresent());
        assertEquals("minecraft:the_nether", partner.get().dimensionId());
        assertEquals(b, partner.get().pos());
        assertEquals(2, data.countChannel(2));
        assertEquals(0, data.countChannel(3));

        data.unregister("minecraft:the_nether", b);
        assertTrue(data.findPartner(2, "minecraft:overworld", a).isEmpty());
    }

    @Test
    void refinerySavedDataDepositsAndMergesLegacyStorage() {
        RefinerySavedData data = new RefinerySavedData();
        assertEquals(5, data.deposit("mcslime:pink_plort", 5));
        assertEquals(8, data.deposit("mcslime:pink_plort", 3));
        data.mergeFrom(Map.of("mcslime:pink_plort", 2, "mcslime:honey_plort", 4));
        assertEquals(10, data.getCount("mcslime:pink_plort"));
        assertEquals(4, data.getCount("mcslime:honey_plort"));
    }

    @Test
    void m2GadgetDataGenAssetsAndTexturesExist() {
        Path gen = PROJECT_ROOT.resolve("src/generated/resources");
        Path mainRes = PROJECT_ROOT.resolve("src/main/resources");
        for (String id : new String[]{"slime_bait", "hydro_turret", "teleporter", "market_link", "refinery_link"}) {
            assertTrue(Files.exists(mainRes.resolve("assets/mcslime/textures/block/" + id + ".png")), "Missing texture: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/blockstates/" + id + ".json")), "Missing DataGen blockstate: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/models/block/" + id + ".json")), "Missing DataGen block model: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/models/item/" + id + ".json")), "Missing DataGen item model: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/items/" + id + ".json")), "Missing DataGen client item: " + id);
            assertTrue(Files.exists(gen.resolve("data/mcslime/loot_table/blocks/" + id + ".json")), "Missing DataGen loot table: " + id);
        }
    }

    @Test
    void slimepediaTechTabIncludesAllM2UpgradesAndGadgets() {
        var techIds = com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.build()
                .get(com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Tab.TECH)
                .stream()
                .map(com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog.Entry::id)
                .toList();
        for (String id : new String[]{
                "tech_heart_module", "tech_regenerator", "tech_dash_boots", "tech_extra_tank",
                "tech_slime_bait", "tech_hydro_turret", "tech_teleporter", "tech_market_link", "tech_refinery_link"
        }) {
            assertTrue(techIds.contains(id), "Slimepedia TECH tab missing M2 entry: " + id);
        }
    }
}
