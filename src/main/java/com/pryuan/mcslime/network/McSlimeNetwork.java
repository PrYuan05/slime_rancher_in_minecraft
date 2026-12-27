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
    // 1. Vacpack Action (0 = prev slot, 1 = next slot, 2 = shoot, 3 = equip / put away, 10..14 = select slot n-10)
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

    // 5. Corral management UI actions: 0 wall up, 1 wall down, 2 toggle air net, 3 toggle solar shield, 4 remove
    public record CorralActionPayload(String zoneId, int action) implements CustomPacketPayload {
        public static final Type<CorralActionPayload> TYPE = new Type<>(McSlimeMod.id("corral_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CorralActionPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.STRING_UTF8, CorralActionPayload::zoneId,
                        ByteBufCodecs.VAR_INT, CorralActionPayload::action,
                        CorralActionPayload::new
                );

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void handleCorralAction(ServerPlayer player, String zoneId, int action) {
        if (!(player.level() instanceof ServerLevel sl)) return;
        var data = com.pryuan.mcslime.ranch.CorralZoneSavedData.get(sl);
        var opt = data.find(zoneId);
        if (opt.isEmpty()) return;
        var zone = opt.get();
        double cx = zone.circle() ? zone.centerX() : zone.vertices().stream().mapToDouble(v -> v.x()).average().orElse(player.getX());
        double cz = zone.circle() ? zone.centerZ() : zone.vertices().stream().mapToDouble(v -> v.z()).average().orElse(player.getZ());
        if (Math.hypot(player.getX() - cx, player.getZ() - cz) > 32.0) return;   // must be near the corral
        EmeraldPouchModel pouch = player.getData(McSlimeAttachments.EMERALD_POUCH);
        java.util.function.IntPredicate pay = cost -> {
            if (player.getAbilities().instabuild) return true;
            if (pouch.getBalance() < cost) {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.corral.no_money", cost));
                return false;
            }
            pouch.withdraw(cost);
            player.syncData(McSlimeAttachments.EMERALD_POUCH);
            return true;
        };
        java.util.function.IntConsumer refund = amount -> {
            if (amount > 0 && !player.getAbilities().instabuild) {
                pouch.deposit(amount);
                player.syncData(McSlimeAttachments.EMERALD_POUCH);
            }
        };
        switch (action) {
            case 0 -> {
                int next = zone.effectiveWallLevel() + 1;
                if (next > com.pryuan.mcslime.ranch.CorralZoneSavedData.MAX_WALL_LEVEL) return;
                if (!pay.test(com.pryuan.mcslime.ranch.CorralZoneSavedData.wallUpgradeCost(next))) return;
                data.replaceZone(zone.withWallLevel(next));
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.75F, 1.08F);
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_PLACE.get(), 0.6F, 1.0F);
            }
            case 1 -> {
                int cur = zone.effectiveWallLevel();
                if (cur <= 1) return;
                refund.accept(com.pryuan.mcslime.ranch.CorralZoneSavedData.wallUpgradeCost(cur) / 2);
                data.replaceZone(zone.withWallLevel(cur - 1));
            }
            case 2 -> {
                if (!zone.airNet()) {
                    if (!pay.test(com.pryuan.mcslime.ranch.CorralZoneSavedData.AIR_NET_COST)) return;
                } else {
                    refund.accept(com.pryuan.mcslime.ranch.CorralZoneSavedData.AIR_NET_COST / 2);
                }
                data.replaceZone(zone.withAirNet(!zone.airNet()));
            }
            case 3 -> {
                if (!zone.solarShield()) {
                    if (!pay.test(com.pryuan.mcslime.ranch.CorralZoneSavedData.SOLAR_SHIELD_COST)) return;
                } else {
                    refund.accept(com.pryuan.mcslime.ranch.CorralZoneSavedData.SOLAR_SHIELD_COST / 2);
                }
                data.replaceZone(zone.withSolarShield(!zone.solarShield()));
            }
            case 5, 6, 7 -> {   // auto feeder / plort collector / music box: install Lv.1 on post -> upgrade Lv.2 -> Lv.3 -> remove
                var kind = switch (action) {
                    case 5 -> com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER;
                    case 6 -> com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR;
                    default -> com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX;
                };
                // with several Plort Collectors the menu row upgrades the lowest-tier one (and removes one once all are max)
                net.minecraft.core.BlockPos have = com.pryuan.mcslime.ranch.CorralDevices.lowestTier(sl, zone, kind);
                if (have == null) {
                    int cost = com.pryuan.mcslime.ranch.CorralDevices.installCost(kind);
                    if (!pay.test(cost)) return;
                    if (!com.pryuan.mcslime.ranch.CorralDevices.place(sl, zone, kind)) {
                        refund.accept(cost);
                        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.ranch.no_room"));
                        return;
                    }
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.75F, 1.08F);
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_PLACE.get(), 0.6F, 1.0F);
                } else {
                    int curLv = com.pryuan.mcslime.ranch.CorralDevices.tierOf(sl, zone, kind);
                    if (curLv < 3) {
                        int nextLv = curLv + 1;
                        int upCost = com.pryuan.mcslime.ranch.CorralDevices.upgradeCost(kind, nextLv);
                        if (!pay.test(upCost)) return;
                        if (com.pryuan.mcslime.ranch.CorralDevices.upgrade(sl, zone, have)) {
                            player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.85F, 1.15F);
                            player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_READY.get(), 0.6F, 1.0F);
                        }
                    } else {
                        com.pryuan.mcslime.ranch.CorralDevices.remove(sl, have);
                        refund.accept(com.pryuan.mcslime.ranch.CorralDevices.installCost(kind) / 2);
                    }
                }
            }
            case 4 -> {
                for (var kind : new com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind[]{
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR,
                        com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.MUSIC_BOX
                }) {
                    for (var dp : com.pryuan.mcslime.ranch.CorralDevices.findAll(sl, zone, kind)) com.pryuan.mcslime.ranch.CorralDevices.remove(sl, dp);
                }
                if (zone.incinerator()) com.pryuan.mcslime.ranch.IncineratorSpace.removeCenter(sl, zone);
                if (zone.pond()) com.pryuan.mcslime.ranch.PondSpace.drain(sl, zone);
                if (zone.coop() && zone.elderStored() > 0) com.pryuan.mcslime.ranch.CoopSpace.releaseElders(sl, player, zone);
                refund.accept(zone.upgradeValue() / 2);
                data.removeZone(zone.id());
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.corral.removed"));
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_REMOVE.get(), 0.7F, 1.0F);
            }
            case 8 -> {   // Incinerator space: central SR2 incinerator + ember floor (toggle)
                var cost = com.pryuan.mcslime.ranch.CorralZoneSavedData.INCINERATOR_COST;
                if (!zone.incinerator()) {
                    if (!zone.isPlainCorral()) return;
                    if (!pay.test(cost)) return;
                    if (!com.pryuan.mcslime.ranch.IncineratorSpace.placeCenter(sl, zone)) {
                        refund.accept(cost);
                        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.ranch.no_room"));
                        return;
                    }
                    data.replaceZone(zone.withIncinerator(true));
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.75F, 1.08F);
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.INCINERATOR_BURN.get(), 0.6F, 1.0F);
                } else {
                    com.pryuan.mcslime.ranch.IncineratorSpace.removeCenter(sl, zone);
                    refund.accept(cost / 2);
                    data.replaceZone(zone.withIncinerator(false));
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_REMOVE.get(), 0.6F, 1.0F);
                }
            }
            case 9 -> {   // Pond: the floor becomes water (toggle)
                int cost = com.pryuan.mcslime.ranch.CorralZoneSavedData.POND_COST;
                if (!zone.pond()) {
                    if (!zone.isPlainCorral() || !pay.test(cost)) return;
                    if (com.pryuan.mcslime.ranch.PondSpace.fill(sl, zone) == 0) {
                        refund.accept(cost);
                        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.ranch.no_room"));
                        return;
                    }
                    data.replaceZone(zone.withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.POND, true));
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.75F, 1.08F);
                } else {
                    com.pryuan.mcslime.ranch.PondSpace.drain(sl, zone);
                    refund.accept(cost / 2);
                    data.replaceZone(zone.withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.POND, false));
                }
            }
            case 10, 11, 12, 13 -> {   // Coop (toggle) and its upgrades: Spring Grass / Vitamizer / Elder Collector
                int flag = switch (action) {
                    case 10 -> com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.COOP;
                    case 11 -> com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.SPRING_GRASS;
                    case 12 -> com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.VITAMIZER;
                    default -> com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.ELDER_COLLECTOR;
                };
                int cost = switch (action) {
                    case 10 -> com.pryuan.mcslime.ranch.CorralZoneSavedData.COOP_COST;
                    case 11 -> com.pryuan.mcslime.ranch.CorralZoneSavedData.SPRING_GRASS_COST;
                    case 12 -> com.pryuan.mcslime.ranch.CorralZoneSavedData.VITAMIZER_COST;
                    default -> com.pryuan.mcslime.ranch.CorralZoneSavedData.ELDER_COLLECTOR_COST;
                };
                if (action == 10 ? !zone.coop() && !zone.isPlainCorral() : !zone.coop()) return;
                if (!zone.has(flag)) {
                    if (!pay.test(cost)) return;
                    data.replaceZone(zone.withFlag(flag, true));
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.75F, 1.08F);
                    player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_PLACE.get(), 0.6F, 1.0F);
                } else {
                    int back = cost / 2;
                    if (action == 10) {   // removing the coop also removes its upgrades and lets the elders out
                        if (zone.elderStored() > 0) com.pryuan.mcslime.ranch.CoopSpace.releaseElders(sl, player, zone);
                        if (zone.has(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.SPRING_GRASS)) back += com.pryuan.mcslime.ranch.CorralZoneSavedData.SPRING_GRASS_COST / 2;
                        if (zone.has(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.VITAMIZER)) back += com.pryuan.mcslime.ranch.CorralZoneSavedData.VITAMIZER_COST / 2;
                        if (zone.has(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.ELDER_COLLECTOR)) back += com.pryuan.mcslime.ranch.CorralZoneSavedData.ELDER_COLLECTOR_COST / 2;
                        zone = data.find(zone.id()).orElse(zone);
                    }
                    refund.accept(back);
                    data.replaceZone(zone.withFlag(flag, false));
                }
            }
            case 14 -> {   // release the elders held by the Elder Collector
                int n = com.pryuan.mcslime.ranch.CoopSpace.releaseElders(sl, player, zone);
                if (n == 0) return;
            }
            case 16 -> {   // another Plort Collector on another free corner (each one keeps 2 plort types)
                var kind = com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.PLORT_COLLECTOR;
                if (com.pryuan.mcslime.ranch.CorralDevices.find(sl, zone, kind) == null) return;
                int cost = com.pryuan.mcslime.ranch.CorralDevices.installCost(kind);
                if (!pay.test(cost)) return;
                if (!com.pryuan.mcslime.ranch.CorralDevices.place(sl, zone, kind)) {
                    refund.accept(cost);
                    player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.ranch.no_corner"));
                    return;
                }
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.75F, 1.08F);
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.RANCH_GADGET_PLACE.get(), 0.6F, 1.0F);
            }
            case 15 -> {   // toggle minimal Decor Mode (hides default walls/rims/fake grass, keeps low-profile boundary markers)
                boolean next = !zone.decorMode();
                data.replaceZone(zone.withFlag(com.pryuan.mcslime.ranch.CorralZoneSavedData.CorralZone.DECOR_MODE, next));
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_UPGRADE_CHIME.get(), 0.55F, next ? 1.18F : 0.92F);
            }
            default -> { return; }
        }
        syncCorralZones(sl);
    }

    // 6. Ranch tool menu actions (C2S) and the drawing draft for the client preview (S2C)
    public record RanchToolPayload(int action) implements CustomPacketPayload {
        public static final Type<RanchToolPayload> TYPE = new Type<>(McSlimeMod.id("ranch_tool"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RanchToolPayload> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(RanchToolPayload::new, RanchToolPayload::action).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record DraftSyncPayload(int mode, java.util.List<com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D> points, double baseY)
            implements CustomPacketPayload {
        public static final Type<DraftSyncPayload> TYPE = new Type<>(McSlimeMod.id("draft_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DraftSyncPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, DraftSyncPayload::mode,
                ByteBufCodecs.fromCodec(com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D.CODEC).apply(ByteBufCodecs.list()), DraftSyncPayload::points,
                ByteBufCodecs.DOUBLE, DraftSyncPayload::baseY,
                DraftSyncPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void sendDraft(ServerPlayer player, int mode, java.util.List<com.pryuan.mcslime.ranch.CorralZoneSavedData.Vertex2D> pts, double baseY) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new DraftSyncPayload(mode, pts, baseY));
    }

    public static void syncCorralZones(ServerLevel level) {
        var payload = new SyncCorralZonesPayload(com.pryuan.mcslime.ranch.CorralZoneSavedData.get(level).getZones());
        for (ServerPlayer sp : level.players()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, payload);
        }
    }

    /** The weather of the zone the player stands in: pattern id, current intensity (0-3) and ticks left. */
    public record SyncWeatherPayload(String weatherId, int intensity, int remainingTicks) implements CustomPacketPayload {
        public static final Type<SyncWeatherPayload> TYPE = new Type<>(McSlimeMod.id("sync_weather"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncWeatherPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, SyncWeatherPayload::weatherId,
                ByteBufCodecs.VAR_INT, SyncWeatherPayload::intensity,
                ByteBufCodecs.VAR_INT, SyncWeatherPayload::remainingTicks,
                SyncWeatherPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** A weather change worth a popup: the message key, the pattern and its intensity (for the icon and arrows). */
    public record WeatherAlertPayload(String messageKey, String weatherId, int intensity) implements CustomPacketPayload {
        public static final Type<WeatherAlertPayload> TYPE = new Type<>(McSlimeMod.id("weather_alert"));
        public static final StreamCodec<RegistryFriendlyByteBuf, WeatherAlertPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, WeatherAlertPayload::messageKey,
                ByteBufCodecs.STRING_UTF8, WeatherAlertPayload::weatherId,
                ByteBufCodecs.VAR_INT, WeatherAlertPayload::intensity,
                WeatherAlertPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void sendWeatherAlert(ServerPlayer player, String messageKey, String weatherId, int intensity) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new WeatherAlertPayload(messageKey, weatherId, intensity));
    }

    public static void syncWeatherToPlayer(ServerPlayer player, String weatherId, int intensity, int remainingTicks) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new SyncWeatherPayload(weatherId, intensity, remainingTicks));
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

        registrar.playToClient(WeatherAlertPayload.TYPE, WeatherAlertPayload.STREAM_CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> com.pryuan.mcslime.client.WeatherAlertClient.show(payload.messageKey(), payload.weatherId(), payload.intensity())));

        registrar.playToClient(SyncWeatherPayload.TYPE, SyncWeatherPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> com.pryuan.mcslime.client.McSlimeHudOverlay.setWeatherHud(payload.weatherId(), payload.intensity(), payload.remainingTicks()));
        });

        registrar.playToServer(RanchToolPayload.TYPE, RanchToolPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp) {
                    com.pryuan.mcslime.item.RanchZoningToolItem.handleToolAction(sp, payload.action());
                }
            });
        });
        registrar.playToClient(DraftSyncPayload.TYPE, DraftSyncPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> com.pryuan.mcslime.client.render.ZoningPreviewRenderer.setDraft(
                    payload.mode(), payload.points(), payload.baseY()));
        });

        registrar.playToServer(CorralActionPayload.TYPE, CorralActionPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp) {
                    handleCorralAction(sp, payload.zoneId(), payload.action());
                }
            });
        });

        registrar.playToServer(VacpackActionPayload.TYPE, VacpackActionPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
                    var vac = sp.getData(McSlimeAttachments.VACPACK_DATA);
                    switch (payload.action()) {
                        case 0 -> {
                            vac.cycleSlot(-1);
                            sp.syncData(McSlimeAttachments.VACPACK_DATA);
                            sp.playSound(com.pryuan.mcslime.registry.McSlimeSounds.VAC_SLOT_SWITCH.get(), 0.55F, 1.0F);
                        }
                        case 1 -> {
                            vac.cycleSlot(1);
                            sp.syncData(McSlimeAttachments.VACPACK_DATA);
                            sp.playSound(com.pryuan.mcslime.registry.McSlimeSounds.VAC_SLOT_SWITCH.get(), 0.55F, 1.10F);
                        }
                        case 2 -> VacpackItem.shootFromVacpack(sl, sp);
                        case 3 -> {
                            VacpackItem.toggleEquip(sp);
                            sp.playSound(com.pryuan.mcslime.registry.McSlimeSounds.VAC_SLOT_SWITCH.get(), 0.65F, 0.90F);
                        }
                        case 6 -> VacpackItem.tickJetpack(sl, sp);
                        case 7 -> VacpackItem.triggerPulseWave(sl, sp);
                        case 4, 5 -> {   // Alt + wheel: next / previous 4 hotbar slots on the cards
                            vac.setPage(vac.getPage() + (payload.action() == 5 ? 1 : -1));
                            sp.syncData(McSlimeAttachments.VACPACK_DATA);
                            sp.playSound(com.pryuan.mcslime.registry.McSlimeSounds.VAC_SLOT_SWITCH.get(), 0.60F, 1.22F);
                        }
                        default -> {
                            if (payload.action() >= 10 && payload.action() <= 14) {
                                vac.setSelectedSlot(payload.action() - 10);
                                sp.syncData(McSlimeAttachments.VACPACK_DATA);
                                sp.playSound(com.pryuan.mcslime.registry.McSlimeSounds.VAC_SLOT_SWITCH.get(), 0.55F, 1.05F);
                            }
                        }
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

        registrar.playToClient(SyncProgressionPayload.TYPE, SyncProgressionPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> com.pryuan.mcslime.client.exploration.ExplorationClientState.update(
                    payload.unlockedFlags(), payload.labyrinthStabilized()));
        });
        registrar.playToClient(SyncDisruptionPayload.TYPE, SyncDisruptionPayload.STREAM_CODEC, (payload, ctx) -> {
            ctx.enqueueWork(() -> com.pryuan.mcslime.client.dimension.LabyrinthAtmosphereState.applySync(
                    payload.active(), payload.zoneId(), payload.remainingTicks()));
            ctx.enqueueWork(() -> com.pryuan.mcslime.client.render.RainbowFlames.burn(payload.active()   // the disrupted area's walls of flames
                    ? com.pryuan.mcslime.mechanic.disruption.FlameWalls.of(payload.zoneId()) : java.util.List.of()));
        });
        com.pryuan.mcslime.world.archipelago.SeaFog.registerPayload(registrar);   // route A M2 sea-fog barrier
        registrar.playToClient(PortalFadePayload.TYPE, PortalFadePayload.STREAM_CODEC,   // story portal travel fade
                (payload, ctx) -> ctx.enqueueWork(() -> com.pryuan.mcslime.client.PortalTravelFx.handle(payload)));
        registrar.playToClient(SyncBeamsPayload.TYPE, SyncBeamsPayload.STREAM_CODEC,   // radiant beams, per level
                (payload, ctx) -> ctx.enqueueWork(() -> com.pryuan.mcslime.client.dimension.RadiantBeamClient.apply(payload)));
        registrar.playToClient(GigiPointPayload.TYPE, GigiPointPayload.STREAM_CODEC,   // where the Gigi over a projector sends the player
                (payload, ctx) -> ctx.enqueueWork(() -> com.pryuan.mcslime.client.exploration.GigiMark.handle(payload)));
        RegionMapPayloads.register(registrar);                                     // the region map (M): raster on request
        com.pryuan.mcslime.block.MapDataNodeBlock.ON_PROGRESSION_CHANGED = SyncProgressionPayload::syncToAll;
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
