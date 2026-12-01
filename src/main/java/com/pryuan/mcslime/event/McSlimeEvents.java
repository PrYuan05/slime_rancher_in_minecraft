package com.pryuan.mcslime.event;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.economy.PlortMarketCalculator;
import com.pryuan.mcslime.economy.PlortMarketSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Core server gameplay events:
 * 1. Auto-gifts starter Slimepedia guidebook on first join.
 * 2. Updates Villager Floating Plort Market prices daily at dawn.
 * 3. Lets players sell Plorts directly to matching Vanilla Villager professions (Librarian/Cleric -> Pink,
 *    Farmer -> Honey, Fisherman -> Puddle) with Emerald earnings deposited directly into Emerald Coin Pouch!
 */
public final class McSlimeEvents {

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var data = player.getData(McSlimeAttachments.SLIMEPEDIA_DATA);
            if (!data.hasReceivedStarterBook()) {
                data.setReceivedStarterBook(true);
                player.addItem(new ItemStack(McSlimeItems.SLIMEPEDIA.get()));
                player.syncData(McSlimeAttachments.SLIMEPEDIA_DATA);
            }
            player.syncData(McSlimeAttachments.VACPACK_DATA);
            player.syncData(McSlimeAttachments.EMERALD_POUCH);
            com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZonesToPlayer(player);
        }
    }

    @SubscribeEvent
    public void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 5 == 0) {
            com.pryuan.mcslime.item.VacpackItem.tickEquip(player);
            com.pryuan.mcslime.vacpack.VacHotbar.enforce(player);
        }
    }

    /** Stored slimes / chickens (marked eggs in hotbar 6-9) can't be picked up or swapped with the mouse. */
    @SubscribeEvent
    public void onItemStackedOn(net.neoforged.neoforge.event.ItemStackedOnOtherEvent event) {
        if (com.pryuan.mcslime.vacpack.VacHotbar.isLocked(event.getStackedOnItem())
                || com.pryuan.mcslime.vacpack.VacHotbar.isLocked(event.getCarriedItem())) {
            event.cancelWithResult(true);   // true = the click is consumed, nothing moves
        }
    }

    /** A stored slime / chicken dropped out of the hotbar (Q) hops out as the animal, not as an egg item. */
    @SubscribeEvent
    public void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel sl
                && event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity ie
                && com.pryuan.mcslime.vacpack.VacHotbar.isLocked(ie.getItem())) {
            com.pryuan.mcslime.vacpack.VacHotbar.release(sl, ie.position(), ie.getItem());
            event.setCanceled(true);
        }
    }

    /** Corrals hold every mob (not just slimes): only players can walk through the walls. */
    @SubscribeEvent
    public void onEntityTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob && !mob.level().isClientSide()
                && !(mob instanceof com.pryuan.mcslime.entity.slime.BaseSlimeEntity)
                && !(mob instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity)
                && !mob.isPassenger()) {
            com.pryuan.mcslime.ranch.CorralZoneSavedData.enforceForMob(mob, false);
        }
    }

    @SubscribeEvent
    public void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        com.pryuan.mcslime.vacpack.ShotDelivery.tick();
    }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel topUp) com.pryuan.mcslime.world.SlimeTopUpSpawner.tick(topUp);
        if (event.getLevel() instanceof ServerLevel serverLevel
                && serverLevel == serverLevel.getServer().overworld()
                && serverLevel.getGameTime() % 200 == 0) {
            PlortMarketSavedData.get(serverLevel).tickDayCheck(serverLevel);
        }
    }

    @SubscribeEvent
    public void onVillagerPlortTrade(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Villager villager)) return;
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        Identifier itemKey = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!McSlimeMod.MODID.equals(itemKey.getNamespace()) || !itemKey.getPath().endsWith("_plort")) {
            return;
        }
        SlimeSpecies species = SlimeSpecies.byPlortId(itemKey.getPath());
        if (species == null) return;

        // Intercept trade cleanly so holding a plort sells directly to the Villager's Floating Market!
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (!(event.getLevel() instanceof ServerLevel serverLevel) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        String professionPath = villager.getVillagerData().profession().unwrapKey()
                .map(k -> k.identifier().getPath())
                .orElse("none");

        if (!PlortMarketCalculator.doesProfessionBuy(professionPath, species)) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.market.wrong_profession",
                    species.getBuyerProfession(), stack.getHoverName()));
            return;
        }

        PlortMarketSavedData market = PlortMarketSavedData.get(serverLevel);
        market.tickDayCheck(serverLevel);
        int sellCount = player.isShiftKeyDown() ? stack.getCount() : 1;
        int earned = market.sellPlorts(species, sellCount);

        if (!player.getAbilities().instabuild) {
            stack.shrink(sellCount);
        }
        player.getData(McSlimeAttachments.EMERALD_POUCH).deposit(earned);
        player.syncData(McSlimeAttachments.EMERALD_POUCH);

        villager.playSound(SoundEvents.VILLAGER_YES, 0.9F, 1.1F);
        player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 1.3F);
        player.sendOverlayMessage(Component.translatable("message.mcslime.market.sold",
                villager.getName(), sellCount, stack.getHoverName(), earned));
    }

    @SubscribeEvent
    public void onRegisterCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(
                net.minecraft.commands.Commands.literal("mcslime")
                        .then(net.minecraft.commands.Commands.literal("stall")
                                .executes(ctx -> {
                                    var src = ctx.getSource();
                                    ServerPlayer sp = src.getPlayerOrException();
                                    if (sp.level() instanceof ServerLevel sl) {
                                        var facing = sp.getDirection().getOpposite();
                                        var origin = sp.blockPosition().relative(sp.getDirection(), 4);
                                        com.pryuan.mcslime.world.VillagePlortStallBuilder.placeStall(sl, origin, facing);
                                        src.sendSuccess(() -> Component.literal("§a已於前方生成 3×2×4 村莊晶粉市場攤位！"), true);
                                    }
                                    return 1;
                                }))
        );
    }
}
