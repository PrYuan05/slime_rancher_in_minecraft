package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.TreasurePodBlock;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.Holder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.UniformGenerator;

import java.util.List;

/**
 * Generates biome-tiered Treasure Pod loot tables (Green / Blue / Purple) via MC 26.3 DataGen.
 */
public final class McSlimeTreasurePodLoot {
    private McSlimeTreasurePodLoot() {}

    public static void bootstrap(BootstrapContext<LootTable> ctx) {
        ctx.register(TreasurePodBlock.PodTier.GREEN.lootTableKey(), buildPodTable(
                List.of(
                        McSlimeItems.PINK_PLORT.get(),
                        McSlimeItems.COTTON_PLORT.get(),
                        McSlimeItems.TABBY_PLORT.get(),
                        McSlimeItems.HONEY_PLORT.get()
                ),
                2, 4,
                List.of(
                        McSlimeItems.BEACH_BALL.get(),
                        McSlimeItems.YARN_BALL.get(),
                        McSlimeItems.BUZZY_BEE.get(),
                        McSlimeItems.BOUNCY_BALL.get()
                )
        ));

        ctx.register(TreasurePodBlock.PodTier.BLUE.lootTableKey(), buildPodTable(
                List.of(
                        McSlimeItems.ANGLER_PLORT.get(),
                        McSlimeItems.PHOSPHOR_PLORT.get(),
                        McSlimeItems.BATTY_PLORT.get(),
                        McSlimeItems.FLUTTER_PLORT.get(),
                        McSlimeItems.RINGTAIL_PLORT.get()
                ),
                3, 5,
                List.of(
                        McSlimeItems.RUBBER_DUCKY.get(),
                        McSlimeItems.NIGHT_LIGHT.get(),
                        McSlimeItems.CHARCOAL_BRICK.get(),
                        McSlimeItems.STUFFED_CHICKEN.get()
                )
        ));

        ctx.register(TreasurePodBlock.PodTier.PURPLE.lootTableKey(), buildPodTable(
                List.of(
                        McSlimeItems.CRYSTAL_PLORT.get(),
                        McSlimeItems.BOOM_PLORT.get(),
                        McSlimeItems.HUNTER_PLORT.get(),
                        McSlimeItems.DERVISH_PLORT.get(),
                        McSlimeItems.TANGLE_PLORT.get(),
                        McSlimeItems.SABER_PLORT.get()
                ),
                4, 6,
                List.of(
                        McSlimeItems.HAPPY_PLUSH_BREAD_LOAF.get(),
                        McSlimeItems.STEGO_BUDDY.get(),
                        McSlimeItems.ROCKET_SHIP.get(),
                        McSlimeItems.CRYSTAL_BALL.get()
                )
        ));
    }

    private static LootTable buildPodTable(List<Item> plorts, int minPlorts, int maxPlorts, List<Item> toys) {
        Holder<ContextIntProvider> oneRoll = Holder.direct(new ConstantValue(1));
        Holder<ContextIntProvider> plortRange = Holder.direct(new UniformGenerator(
                Holder.direct(new ConstantValue(minPlorts)),
                Holder.direct(new ConstantValue(maxPlorts))));

        LootPool.Builder plortPool = LootPool.lootPool().setRolls(oneRoll);
        for (Item plort : plorts) {
            plortPool.add(LootItem.lootTableItem(plort)
                    .apply(SetItemCountFunction.setCount(plortRange)));
        }

        LootPool.Builder toyPool = LootPool.lootPool().setRolls(oneRoll);
        for (Item toy : toys) {
            toyPool.add(LootItem.lootTableItem(toy));
        }

        return LootTable.lootTable()
                .withPool(plortPool)
                .withPool(toyPool)
                .build();
    }
}
