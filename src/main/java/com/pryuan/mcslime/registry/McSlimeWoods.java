package com.pryuan.mcslime.registry;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 樹木做的建材：每種木頭有木板、階梯、半磚、柵欄、柵欄門。模型、配方、標籤、掉落和名稱由 docs/art_spec_v7/wood/build_woods.py 產生，
 * 加一種木頭要兩邊一起加。
 */
public final class McSlimeWoods {
    /** 一種木頭的五樣，和它們的物品（同樣的順序）。 */
    public record Wood(String name, DeferredBlock<Block> planks, DeferredBlock<StairBlock> stairs, DeferredBlock<SlabBlock> slab,
            DeferredBlock<FenceBlock> fence, DeferredBlock<FenceGateBlock> gate, List<DeferredItem<BlockItem>> items) {}

    private static final List<Wood> WOODS = new ArrayList<>();

    static {
        wood("rf_cypress", MapColor.TERRACOTTA_BROWN, SoundType.WOOD, WoodType.OAK);
        wood("ev_amber", MapColor.TERRACOTTA_ORANGE, SoundType.WOOD, WoodType.OAK);
        wood("ss_mangrove", MapColor.TERRACOTTA_WHITE, SoundType.CHERRY_WOOD, WoodType.CHERRY);
        wood("redwood", MapColor.TERRACOTTA_RED, SoundType.WOOD, WoodType.OAK);
        wood("rf_bonsai", MapColor.TERRACOTTA_LIGHT_BLUE, SoundType.CHERRY_WOOD, WoodType.CHERRY);
        wood("ev_charwood", MapColor.TERRACOTTA_GRAY, SoundType.WOOD, WoodType.OAK);
        wood("ev_palm", MapColor.TERRACOTTA_BLUE, SoundType.WOOD, WoodType.OAK);
        wood("crimson_spruce", MapColor.TERRACOTTA_PURPLE, SoundType.WOOD, WoodType.SPRUCE);
        wood("ss_puffball", MapColor.TERRACOTTA_PINK, SoundType.CHERRY_WOOD, WoodType.CHERRY);
        wood("aurora_pine", MapColor.TERRACOTTA_CYAN, SoundType.WOOD, WoodType.SPRUCE);
        wood("pogofruit", MapColor.SAND, SoundType.WOOD, WoodType.OAK);
        wood("mint_mango", MapColor.TERRACOTTA_LIGHT_GREEN, SoundType.WOOD, WoodType.OAK);
        wood("cuberry", MapColor.TERRACOTTA_ORANGE, SoundType.WOOD, WoodType.OAK);
        wood("phase_lemon", MapColor.SAND, SoundType.WOOD, WoodType.BIRCH);
        wood("pomegranite", MapColor.COLOR_MAGENTA, SoundType.WOOD, WoodType.OAK);
        wood("prickle_pear", MapColor.TERRACOTTA_BLACK, SoundType.WOOD, WoodType.DARK_OAK);
        wood("polaricherry", MapColor.TERRACOTTA_RED, SoundType.CHERRY_WOOD, WoodType.CHERRY);
    }

    /** 野外樹的樹苗；星光巨樹和正午樹沒有，它們的葉子掉傘樹或紅樹林的。資料檔由 build_saplings.py 產生。 */
    private static final List<DeferredItem<BlockItem>> SAPLINGS = new ArrayList<>();

    static {
        for (var kind : com.pryuan.mcslime.world.terrain.TreeShapes.Kind.values()) {
            String id = kind.id.replace("_tree", "_sapling");
            if (id.startsWith("ss_great") || id.startsWith("ss_midday")) continue;
            SAPLINGS.add(McSlimeItems.ITEMS.registerSimpleBlockItem(McSlimeBlocks.BLOCKS.registerBlock(id,
                    p -> new com.pryuan.mcslime.block.OutdoorSaplingBlock(kind, p.mapColor(MapColor.PLANT).sound(SoundType.GRASS)))));
        }
    }

    public static List<DeferredItem<BlockItem>> saplings() {
        return List.copyOf(SAPLINGS);
    }

    private McSlimeWoods() {}

    public static List<Wood> all() {
        return List.copyOf(WOODS);
    }

    /** 只是讓這個類別在登錄開始前載入。 */
    public static void init() {}

    private static void wood(String name, MapColor color, SoundType sound, WoodType type) {
        var b = McSlimeBlocks.BLOCKS;
        DeferredBlock<Block> planks = b.registerSimpleBlock(name + "_planks", p -> p.mapColor(color).strength(2.0F, 3.0F).sound(sound));
        DeferredBlock<StairBlock> stairs = b.registerBlock(name + "_stairs",
                p -> new StairBlock(planks.get().defaultBlockState(), p.mapColor(color).strength(2.0F, 3.0F).sound(sound)));
        DeferredBlock<SlabBlock> slab = b.registerBlock(name + "_slab", p -> new SlabBlock(p.mapColor(color).strength(2.0F, 3.0F).sound(sound)));
        DeferredBlock<FenceBlock> fence = b.registerBlock(name + "_fence", p -> new FenceBlock(p.mapColor(color).strength(2.0F, 3.0F).sound(sound)));
        DeferredBlock<FenceGateBlock> gate = b.registerBlock(name + "_fence_gate",
                p -> new FenceGateBlock(type, p.mapColor(color).strength(2.0F, 3.0F).sound(sound)));
        List<DeferredItem<BlockItem>> items = new ArrayList<>();
        for (DeferredBlock<?> block : List.of(planks, stairs, slab, fence, gate)) items.add(McSlimeItems.ITEMS.registerSimpleBlockItem(block));
        WOODS.add(new Wood(name, planks, stairs, slab, fence, gate, List.copyOf(items)));
    }
}
