package com.pryuan.mcslime.block;

import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * SR2 Market Link gadget: remotely sells plorts at current Plort Market prices and deposits
 * Emeralds directly into the player's Emerald Pouch.
 */
public class MarketLinkBlock extends Block implements SneakClickBlock {
    public MarketLinkBlock(Properties properties) {
        super(properties.strength(2.0F).lightLevel(s -> 6).noOcclusion());
    }

    /** Lets daylight through: the machine is much smaller than its outline. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return speciesOf(stack) != null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (sellPlortStack(sl, pos, player, stack, player.isShiftKeyDown())) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** The slime whose plort this is, or null for anything that is not for sale. */
    private static SlimeSpecies speciesOf(ItemStack stack) {
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!"mcslime".equals(key.getNamespace()) || !key.getPath().endsWith("_plort")) return null;
        SlimeSpecies species = SlimeSpecies.byId(key.getPath().substring(0, key.getPath().length() - "_plort".length()));
        return species != null && species.hasPlort() ? species : null;
    }

    public static boolean sellPlortStack(ServerLevel sl, BlockPos pos, Player player, ItemStack stack, boolean sellAll) {
        SlimeSpecies species = speciesOf(stack);
        if (species == null) return false;

        int count = sellAll ? stack.getCount() : 1;
        Component name = stack.getHoverName();   // a stack that is used up has none
        PlortMarketSavedData market = PlortMarketSavedData.get(sl);
        market.tickDayCheck(sl);
        int earned = market.sellPlorts(species, count);

        if (!player.getAbilities().instabuild) {
            stack.shrink(count);
        }
        player.getData(McSlimeAttachments.EMERALD_POUCH).deposit(earned);
        player.syncData(McSlimeAttachments.EMERALD_POUCH);

        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                10, 0.25, 0.25, 0.25, 0.04);
        sl.playSound(null, pos, McSlimeSounds.UI_SELL_CHIME.get(), SoundSource.BLOCKS, 0.85F, 1.05F);
        player.sendOverlayMessage(Component.translatable("message.mcslime.market_link.sold",
                count, name, earned));
        return true;
    }
}
