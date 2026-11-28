package com.pryuan.mcslime.registry;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.DynamicZoneBlock;
import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.HangingFruitBlock;
import com.pryuan.mcslime.block.NutrientSoilBlock;
import com.pryuan.mcslime.block.PlortMarketBoardBlock;
import com.pryuan.mcslime.block.RefineryBlock;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.block.TreasurePodBlock;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class McSlimeBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(McSlimeMod.MODID);

    // Economy & Tech
    public static final DeferredBlock<RefineryBlock> REFINERY =
            BLOCKS.registerBlock("refinery", RefineryBlock::new);
    public static final DeferredBlock<PlortMarketBoardBlock> PLORT_MARKET_BOARD =
            BLOCKS.registerBlock("plort_market_board", PlortMarketBoardBlock::new);

    // Create-style Dynamic Zoning Ranch Devices
    public static final DeferredBlock<DynamicZoneBlock> SPRINKLER =
            BLOCKS.registerBlock("sprinkler", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.SPRINKLER, p));
    public static final DeferredBlock<NutrientSoilBlock> NUTRIENT_SOIL =
            BLOCKS.registerBlock("nutrient_soil", NutrientSoilBlock::new);
    public static final DeferredBlock<DynamicZoneBlock> AIR_NET_PROJECTOR =
            BLOCKS.registerBlock("air_net_projector", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.AIR_NET, p));
    public static final DeferredBlock<DynamicZoneBlock> PLORT_COLLECTOR =
            BLOCKS.registerBlock("plort_collector", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR, p));
    public static final DeferredBlock<DynamicZoneBlock> AUTO_FEEDER =
            BLOCKS.registerBlock("auto_feeder", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER, p));
    public static final DeferredBlock<DynamicZoneBlock> SLIME_MUSIC_BOX =
            BLOCKS.registerBlock("slime_music_box", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX, p));
    public static final DeferredBlock<DynamicZoneBlock> SOLAR_SHIELD =
            BLOCKS.registerBlock("solar_shield", p -> new DynamicZoneBlock(DynamicZoneBlockEntity.DeviceKind.SOLAR_SHIELD, p));

    // Exploration
    public static final DeferredBlock<TreasurePodBlock> TREASURE_POD =
            BLOCKS.registerBlock("treasure_pod", TreasurePodBlock::new);

    // Hanging Fruit Trees & Multi-Drop SR2 Crops
    public static final DeferredBlock<HangingFruitBlock> HANGING_POGOFRUIT =
            BLOCKS.registerBlock("hanging_pogofruit", p -> new HangingFruitBlock(McSlimeItems.POGOFRUIT, p));
    public static final DeferredBlock<HangingFruitBlock> HANGING_MINT_MANGO =
            BLOCKS.registerBlock("hanging_mint_mango", p -> new HangingFruitBlock(McSlimeItems.MINT_MANGO, p));

    public static final DeferredBlock<FruitTreeSaplingBlock> POGOFRUIT_SAPLING =
            BLOCKS.registerBlock("pogofruit_sapling",
                    p -> new FruitTreeSaplingBlock(() -> Blocks.OAK_LOG, () -> Blocks.OAK_LEAVES, HANGING_POGOFRUIT, p));
    public static final DeferredBlock<FruitTreeSaplingBlock> MINT_MANGO_SAPLING =
            BLOCKS.registerBlock("mint_mango_sapling",
                    p -> new FruitTreeSaplingBlock(() -> Blocks.BIRCH_LOG, () -> Blocks.CHERRY_LEAVES, HANGING_MINT_MANGO, p));

    public static final DeferredBlock<SlimeCropBlock> SLIME_CARROT_CROP =
            BLOCKS.registerBlock("slime_carrot_crop", p -> new SlimeCropBlock(() -> McSlimeItems.SLIME_CARROT.get(), p));
    public static final DeferredBlock<SlimeCropBlock> WATER_LETTUCE_CROP =
            BLOCKS.registerBlock("water_lettuce_crop", p -> new SlimeCropBlock(() -> McSlimeItems.WATER_LETTUCE.get(), p));

    private McSlimeBlocks() {}
}
