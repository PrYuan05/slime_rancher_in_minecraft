package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Villager Plort Market Board displaying today's live floating Emerald prices, trends,
 * and which Vanilla Villager profession buys each plort!
 */
public class PlortMarketBoardBlock extends Block {
    public PlortMarketBoardBlock(Properties properties) {
        super(properties.strength(2.0F));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
            market.tickDayCheck(serverLevel);
            player.sendSystemMessage(Component.literal("§6=== Villager Floating Plort Market ==="));
            for (SlimeSpecies species : SlimeSpecies.values()) {
                int price = market.getCalculator().getPrice(species);
                PlortMarketCalculator.Trend trend = market.getCalculator().getTrend(species);
                String arrow = switch (trend) {
                    case UP -> "§a▲";
                    case DOWN -> "§c▼";
                    case STABLE -> "§e—";
                };
                player.sendSystemMessage(Component.literal(
                        "  §f" + species.getId().toUpperCase() + " Plort: §a" + price + " Emeralds " + arrow
                                + " §7(Buyer: " + species.getBuyerProfession() + ")"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
