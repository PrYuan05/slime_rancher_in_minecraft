package com.pryuan.mcslime.network;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.economy.EmeraldPouchModel;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Custom C2S payloads powering Vacpack slot cycling/shooting, Emerald Pouch 1:1 deposit/withdraw,
 * and Interactive Refinery dual-cost crafting.
 */
public final class McSlimeNetwork {
    // 1. Vacpack Action (action: 0 = prev slot, 1 = next slot, 2 = shoot)
    public record VacpackActionPayload(int action) implements CustomPacketPayload {
        public static final Type<VacpackActionPayload> TYPE = new Type<>(McSlimeMod.id("vacpack_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, VacpackActionPayload> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(VacpackActionPayload::new, VacpackActionPayload::action).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // 2. Emerald Pouch Action (withdraw=true -> withdraw Emeralds; withdraw=false -> deposit Emeralds)
    public record EmeraldPouchActionPayload(boolean withdraw, int amount) implements CustomPacketPayload {
        public static final Type<EmeraldPouchActionPayload> TYPE = new Type<>(McSlimeMod.id("emerald_pouch_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EmeraldPouchActionPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL, EmeraldPouchActionPayload::withdraw,
                        ByteBufCodecs.VAR_INT, EmeraldPouchActionPayload::amount,
                        EmeraldPouchActionPayload::new
                );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // 3. Refinery Craft Request
    public record RefineryCraftPayload(BlockPos refineryPos, String recipeId) implements CustomPacketPayload {
        public static final Type<RefineryCraftPayload> TYPE = new Type<>(McSlimeMod.id("refinery_craft"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RefineryCraftPayload> STREAM_CODEC =
                StreamCodec.composite(
                        BlockPos.STREAM_CODEC, RefineryCraftPayload::refineryPos,
                        ByteBufCodecs.STRING_UTF8, RefineryCraftPayload::recipeId,
                        RefineryCraftPayload::new
                );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // 4. S2C Sync Corral Zones (Polygon & Circle barrier walls)
    public record SyncCorralZonesPayload(java.util.List<com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone> zones) implements CustomPacketPayload {
        public static final Type<SyncCorralZonesPayload> TYPE = new Type<>(McSlimeMod.id("sync_corral_zones"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncCorralZonesPayload> STREAM_CODEC =
                ByteBufCodecs.fromCodec(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.CODEC)
                        .apply(ByteBufCodecs.list())
                        .map(SyncCorralZonesPayload::new, SyncCorralZonesPayload::zones)
                        .cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void syncCorralZones(ServerLevel level) {
        var payload = new SyncCorralZonesPayload(com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level).getZones());
        for (ServerPlayer sp : level.players()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, payload);
        }
    }

    public static void syncCorralZonesToPlayer(ServerPlayer player) {
        if (player.level() instanceof ServerLevel sl) {
            var payload = new SyncCorralZonesPayload(com.pryuan.mcslime.ranch.CorralZoneSavedData.get(sl).getZones());
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToClient(SyncCorralZonesPayload.TYPE, SyncCorralZonesPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> com.pryuan.mcslime.client.render.CorralZoneClientCache.setZones(payload.zones()));
        });

        registrar.playToServer(VacpackActionPayload.TYPE, VacpackActionPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
                    var vac = sp.getData(McSlimeAttachments.VACPACK_DATA);
                    switch (payload.action()) {
                        case 0 -> {
                            vac.cycleSlot(-1);
                            sp.syncData(McSlimeAttachments.VACPACK_DATA);
                        }
                        case 1 -> {
                            vac.cycleSlot(1);
                            sp.syncData(McSlimeAttachments.VACPACK_DATA);
                        }
                        case 2 -> VacpackItem.shootFromVacpack(sl, sp);
                    }
                }
            });
        });

        registrar.playToServer(EmeraldPouchActionPayload.TYPE, EmeraldPouchActionPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp) {
                    handlePouchTransaction(sp, payload.withdraw(), payload.amount());
                }
            });
        });

        registrar.playToServer(RefineryCraftPayload.TYPE, RefineryCraftPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp
                        && sp.level().getBlockEntity(payload.refineryPos()) instanceof RefineryBlockEntity refinery) {
                    refinery.craftRecipe(sp, payload.recipeId());
                }
            });
        });
    }

    public static void handlePouchTransaction(ServerPlayer player, boolean withdraw, int amount) {
        if (amount <= 0) return;
        EmeraldPouchModel pouch = player.getData(McSlimeAttachments.EMERALD_POUCH);
        if (withdraw) {
            int taken = pouch.withdraw(amount);
            if (taken > 0) {
                ItemStack emeralds = new ItemStack(Items.EMERALD, taken);
                if (!player.addItem(emeralds)) {
                    player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
                            player.level(), player.getX(), player.getY() + 0.5, player.getZ(), emeralds));
                }
                player.syncData(McSlimeAttachments.EMERALD_POUCH);
            }
        } else {
            int toDeposit = 0;
            for (int i = 0; i < player.getInventory().getContainerSize() && toDeposit < amount; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.is(Items.EMERALD)) {
                    int take = Math.min(amount - toDeposit, stack.getCount());
                    stack.shrink(take);
                    toDeposit += take;
                }
            }
            if (toDeposit > 0) {
                pouch.deposit(toDeposit);
                player.syncData(McSlimeAttachments.EMERALD_POUCH);
            }
        }
    }

    private McSlimeNetwork() {}
}
