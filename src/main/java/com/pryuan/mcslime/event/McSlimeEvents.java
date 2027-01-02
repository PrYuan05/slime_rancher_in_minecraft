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

    /**
     * Grey Labyrinth spec 5.1: the Dream Land biome lists Candied Hens, but they belong to its north and west
     * sub-zones only, which a biome spawner can't express; natural spawns elsewhere in the labyrinth are refused.
     */
    @SubscribeEvent
    public void onSpawnPlacementCheck(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck event) {
        if (!isNaturalSpawn(event.getSpawnType())) return;
        if (!(event.getLevel().getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !com.pryuan.mcslime.dimension.LabyrinthDimension.isLabyrinth(level)) return;
        if (!"candied_hen".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntityType()).getPath())) return;
        if (!com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.CANDIED_HEN_SUBZONES.contains(
                com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.SubZone.at(event.getPos().getX(), event.getPos().getZ()))) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    private static boolean isNaturalSpawn(net.minecraft.world.entity.EntitySpawnReason r) {
        return r == net.minecraft.world.entity.EntitySpawnReason.NATURAL || r == net.minecraft.world.entity.EntitySpawnReason.CHUNK_GENERATION;
    }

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
            com.pryuan.mcslime.vacpack.VacpackUpgrades.applyAttributes(player);
            com.pryuan.mcslime.network.McSlimeNetwork.syncCorralZonesToPlayer(player);
            com.pryuan.mcslime.world.SlimeWeatherManager.syncToPlayer(player);
            com.pryuan.mcslime.network.SyncProgressionPayload.syncToPlayer(player);
            com.pryuan.mcslime.network.SyncDisruptionPayload.syncToPlayer(player);
            com.pryuan.mcslime.world.archipelago.SeaFog.syncTo(player);   // route A M2 sea-fog barrier switch
            player.syncData(McSlimeAttachments.JETPACK_BOOSTED);

            // First-spawn Conservatory Hub arrival (Overworld non-flat, non-GameTest, real players only)
            if (!Boolean.TRUE.equals(player.getData(McSlimeAttachments.FIRST_SPAWN_TELEPORTED))
                    && player.connection != null && !player.isFakePlayer()
                    && player.level() instanceof ServerLevel sl
                    && sl == sl.getServer().overworld()
                    && !(sl.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource)
                    && !(sl.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) {
                player.setData(McSlimeAttachments.FIRST_SPAWN_TELEPORTED, Boolean.TRUE);
                sl.getChunk(0, 0);
                sl.getChunk(0, 1);
                int y = Math.max(72, sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 18));
                player.teleportTo(sl, 0.5, y + 0.5, 18.5, java.util.Set.of(), 180.0F, 0.0F, false);
            }
        }
    }

    private static final java.util.Map<java.util.UUID, Integer> SLOOMBER_HOLD = new java.util.concurrent.ConcurrentHashMap<>();

    @SubscribeEvent
    public void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (player.tickCount % 5 == 0) {
                com.pryuan.mcslime.item.VacpackItem.tickEquip(player);
                com.pryuan.mcslime.vacpack.VacHotbar.enforce(player);
            }
            if (player.tickCount % 20 == 0) {
                com.pryuan.mcslime.vacpack.VacpackUpgrades.applyAttributes(player);
            }
            com.pryuan.mcslime.vacpack.VacpackUpgrades.tickRegenerator(player);
            com.pryuan.mcslime.mechanic.safety.SlimeSeaHandler.onPlayerTick(player);
            com.pryuan.mcslime.mechanic.safety.CloudSeaSafetyHandler.onPlayerTick(player);
            // Grey Labyrinth only: lamp blooms open as a player comes near; warp pads send whoever stands on one
            if (player.level() instanceof ServerLevel sl && sl.dimension().equals(com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL)
                    && !player.isSpectator()) {
                if (player.tickCount % 10 == 0) com.pryuan.mcslime.block.LabyrinthLampBloomBlock.wakeAround(sl, player.blockPosition());
                com.pryuan.mcslime.block.LabyrinthWarpPadBlock.playerTick(sl, player);
            }
        }
        // SR2: handling a Sloomber Plort makes you drowsy (every 2 s in hand: slowness and a brief darkness)
        if (event.getEntity() instanceof ServerPlayer sp && sp.tickCount % 40 == 0 && !sp.isCreative() && !sp.isSpectator()) {
            boolean holding = sp.getMainHandItem().is(com.pryuan.mcslime.registry.McSlimeItems.SLOOMBER_PLORT.get())
                    || sp.getOffhandItem().is(com.pryuan.mcslime.registry.McSlimeItems.SLOOMBER_PLORT.get());
            int n = holding ? SLOOMBER_HOLD.merge(sp.getUUID(), 1, Integer::sum) : 0;
            if (!holding) SLOOMBER_HOLD.remove(sp.getUUID());
            if (holding && n >= 4) {
                // SR2: holding one too long -> deep sleep (cannot move, cannot see) for 8 s
                SLOOMBER_HOLD.put(sp.getUUID(), 0);
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 160, 6, false, false));
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS, 160, 0, false, false));
                sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.sloomber_plort_asleep"));
            } else if (holding) {
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 100, 1, false, false));
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DARKNESS, 60, 0, false, false));
                sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.mcslime.sloomber_plort_drowsy"));
            }
        }
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL.equals(event.getTo())) {
                com.pryuan.mcslime.network.SyncDisruptionPayload.syncToPlayer(player);
            } else if (com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL.equals(event.getFrom())) {
                com.pryuan.mcslime.network.SyncDisruptionPayload.syncClearToPlayer(player);
            }
        }
    }

    @SubscribeEvent
    public void onWeatherTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel sl) {
            com.pryuan.mcslime.world.SlimeWeatherManager.tick(sl);
            com.pryuan.mcslime.world.SlimeDensityManager.tick(sl);
            com.pryuan.mcslime.world.SunSapHandler.tick(sl);
            com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.tickServer(sl);
            com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager.tick(sl);
            com.pryuan.mcslime.mechanic.corefight.CoreFight.tick(sl);
            com.pryuan.mcslime.block.StabilizingGateBlock.tick(sl);
        }
    }

    @SubscribeEvent
    public void onLivingDamaged(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel sl) {
            com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.ejectUnstableOnDamage(sl, sp);
        }
    }

    @SubscribeEvent
    public void onProjectileImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        if (event.getProjectile().level() instanceof ServerLevel sl
                && event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult ehr
                && ehr.getEntity() instanceof com.pryuan.mcslime.entity.slime.BaseSlimeEntity slime) {
            com.pryuan.mcslime.mechanic.ShadowProjectileHandler.onHitShadowSlime(sl, slime, event.getProjectile());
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

    /**
     * 1) A stored slime / chicken dropped out of the hotbar (Q) hops out as the animal, not as an egg item.
     * 2) Any vanilla minecraft:chicken spawning in the world is replaced with a biome-appropriate SR2 chicken.
     */
    @SubscribeEvent
    public void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity ie
                && com.pryuan.mcslime.vacpack.VacHotbar.isLocked(ie.getItem())) {
            com.pryuan.mcslime.vacpack.VacHotbar.release(sl, ie.position(), ie.getItem());
            event.setCanceled(true);
            return;
        }
        if (com.pryuan.mcslime.mechanic.corefight.CoreFight.refuses(sl, event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity tarr
                && com.pryuan.mcslime.mechanic.safety.TarrCapManager.shouldCancelJoin(sl, tarr)) {
            event.setCanceled(true);
            return;
        }
        Identifier entKey = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if ("minecraft".equals(entKey.getNamespace()) && "chicken".equals(entKey.getPath())) {
            var vanilla = event.getEntity();
            boolean isBaby = vanilla instanceof net.minecraft.world.entity.AgeableMob ageable && ageable.isBaby();
            String biomePath = sl.getBiome(vanilla.blockPosition()).unwrapKey()
                    .map(k -> k.identifier().getPath())
                    .orElse("plains");
            String variant = pickChickenVariantForBiome(biomePath, isBaby, sl.getRandom());
            var customName = vanilla.getCustomName();
            boolean stays = vanilla instanceof net.minecraft.world.entity.Mob mob && mob.isPersistenceRequired();
            double x = vanilla.getX(), y = vanilla.getY(), z = vanilla.getZ();
            float yRot = vanilla.getYRot(), xRot = vanilla.getXRot();
            event.setCanceled(true);
            sl.getServer().execute(() -> {
                var sr = com.pryuan.mcslime.registry.McSlimeEntities.getChickenType(variant)
                        .create(sl, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                if (sr != null) {
                    sr.setVariant(variant);
                    sr.snapTo(x, y, z, yRot, xRot);
                    if (customName != null) sr.setCustomName(customName);
                    if (stays) sr.setPersistenceRequired();
                    sl.addFreshEntity(sr);
                }
            });
        }
    }

    /** Maps a Minecraft biome path to an authentic SR2 chicken variant (hen, rooster, elder, or chick). */
    public static String pickChickenVariantForBiome(String biomePath, boolean baby, net.minecraft.util.RandomSource rng) {
        String b = biomePath == null ? "plains" : biomePath.toLowerCase(java.util.Locale.ROOT);
        com.pryuan.mcslime.entity.chicken.SRChickenBreed breed;
        if (b.contains("beach") || b.contains("ocean") || b.contains("river") || b.contains("swamp")) {
            breed = com.pryuan.mcslime.entity.chicken.SRChickenBreed.SEA;
        } else if (b.contains("mountain") || b.contains("peak") || b.contains("stony") || b.contains("hill") || b.contains("windswept")) {
            breed = com.pryuan.mcslime.entity.chicken.SRChickenBreed.STONY;
        } else if (b.contains("jungle") || b.contains("dark_forest") || b.contains("taiga") || b.contains("starlight")) {
            breed = com.pryuan.mcslime.entity.chicken.SRChickenBreed.BRIAR;
        } else if (b.contains("desert") || b.contains("badlands") || b.contains("savanna")) {
            breed = com.pryuan.mcslime.entity.chicken.SRChickenBreed.PAINTED;
        } else if (b.contains("cherry") || b.contains("flower") || b.contains("mushroom")) {
            breed = com.pryuan.mcslime.entity.chicken.SRChickenBreed.CANDIED;
        } else if (b.contains("snow") || b.contains("frozen") || b.contains("ice") || b.contains("grove")) {
            breed = com.pryuan.mcslime.entity.chicken.SRChickenBreed.THUNDER;
        } else {
            breed = com.pryuan.mcslime.entity.chicken.SRChickenBreed.HEN_HEN;
        }

        if (baby && breed.chick != null) {
            return breed.chick;
        }
        float roll = rng.nextFloat();
        if (roll < 0.04F) {
            return rng.nextBoolean() ? "elder_hen" : "elder_roostro";
        }
        if (roll < 0.22F) {
            return "roostro";
        }
        return breed.hen;
    }

    /** Corrals hold every mob (not just slimes): only players can walk through the walls. */
    @SubscribeEvent
    public void onEntityTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (event.getEntity().level() instanceof ServerLevel sl) {
            if (event.getEntity() instanceof com.pryuan.mcslime.entity.slime.TarrSlimeEntity tarr) {
                com.pryuan.mcslime.mechanic.safety.TarrCapManager.tickTarrLifetime(sl, tarr, 1);
            } else if (event.getEntity() instanceof com.pryuan.mcslime.entity.slime.BaseSlimeEntity slime) {
                if (slime.getSpecies() == SlimeSpecies.SHADOW) {
                    com.pryuan.mcslime.mechanic.ShadowProjectileHandler.tickFleeingShadow(sl, slime, 1);
                    com.pryuan.mcslime.mechanic.ShadowProjectileHandler.tickCalmLifetime(sl, slime);
                }
                com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.tickUnstable(sl, slime);
            }
        }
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
        com.pryuan.mcslime.vacpack.ShotImpact.tick();
    }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel topUp) com.pryuan.mcslime.world.SlimeTopUpSpawner.tick(topUp);
        if (event.getLevel() instanceof ServerLevel lab) com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.tick(lab);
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
        player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.UI_SELL_CHIME.get(), 0.85F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.mcslime.market.sold",
                villager.getName(), sellCount, stack.getHoverName(), earned));
    }

    @SubscribeEvent
    public void onPlayerDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.PLAYER_KNOCKED_OUT.get(), 0.9F, 1.0F);
        if (!com.pryuan.mcslime.McSlimeConfig.ENABLE_KNOCKOUT.get()) return;
        if (player.isCreative() || player.isSpectator()) return;

        // SR2-style Knockout: cancel vanilla death, clear Vacpack tank contents (keeping upgrades & Emerald Pouch),
        // restore full health, and return player to their respawn point.
        event.setCanceled(true);
        player.setHealth(player.getMaxHealth());
        player.clearFire();
        player.removeAllEffects();
        player.fallDistance = 0.0F;

        // the last battle takes nothing from who loses it (user 2026-12-24)
        int lost = com.pryuan.mcslime.mechanic.corefight.CoreFight.keepsPack(player) ? 0 : player.getData(McSlimeAttachments.VACPACK_DATA).clearVacSlots();
        player.syncData(McSlimeAttachments.VACPACK_DATA);

        net.minecraft.world.level.portal.TeleportTransition respawn =
                player.findRespawnPositionAndUseSpawnBlock(true, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING);
        player.teleport(respawn);
        player.sendOverlayMessage(Component.translatable("message.mcslime.knocked_out", lost));
    }

    @SubscribeEvent
    public void onRegisterCommands(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(
                net.minecraft.commands.Commands.literal("mcslime")
                        // the region map: /mcslime map reveal <node id | all> unlocks map data nodes (tests and captures)
                        .then(net.minecraft.commands.Commands.literal("map")
                                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
                                .then(net.minecraft.commands.Commands.literal("reveal")
                                        .then(net.minecraft.commands.Commands.argument("node", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        java.util.stream.Stream.concat(java.util.stream.Stream.of("all"),
                                                                com.pryuan.mcslime.progression.MapNodeTracker.ALL_NODES.stream().map(n -> n.id())), b))
                                                .executes(ctx -> {
                                                    String which = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "node");
                                                    ServerLevel sl = ctx.getSource().getServer().overworld();
                                                    int n = 0;
                                                    for (var spec : com.pryuan.mcslime.progression.MapNodeTracker.ALL_NODES)
                                                        if (which.equals("all") || which.equals(spec.id()))
                                                            if (com.pryuan.mcslime.progression.MapNodeTracker.unlockNode(sl, spec.id())) n++;
                                                    com.pryuan.mcslime.network.SyncProgressionPayload.syncToAll(sl);
                                                    int fn = n;
                                                    ctx.getSource().sendSuccess(() -> Component.literal("map nodes revealed: " + fn), true);
                                                    return n;
                                                }))))
                        .then(net.minecraft.commands.Commands.literal("stall")
                                .executes(ctx -> {
                                    var src = ctx.getSource();
                                    ServerPlayer sp = src.getPlayerOrException();
                                    if (sp.level() instanceof ServerLevel sl) {
                                        var facing = sp.getDirection().getOpposite();
                                        var ahead = sp.blockPosition().relative(sp.getDirection(), 4);
                                        int groundY = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ahead.getX(), ahead.getZ());
                                        var origin = ahead.atY(groundY);
                                        com.pryuan.mcslime.world.VillagePlortStallBuilder.placeStall(sl, origin, facing);
                                        src.sendSuccess(() -> Component.literal("§a已於前方生成 3×2 看板村莊結晶市場攤位！"), true);
                                    }
                                    return 1;
                                }))
                        .then(net.minecraft.commands.Commands.literal("weather")
                                .then(net.minecraft.commands.Commands.literal("status")
                                        .executes(ctx -> {
                                            ServerLevel sl = ctx.getSource().getLevel();
                                            var data = com.pryuan.mcslime.world.SlimeWeatherSavedData.get(sl.getServer().overworld());
                                            StringBuilder sb = new StringBuilder("SR2 Weather:");
                                            for (String z : com.pryuan.mcslime.world.IslandZone.WEATHER_ZONES) {
                                                var w = data.zone(z);
                                                sb.append("\n ").append(z).append(": ").append(w.type.getId())
                                                        .append(" lv").append(com.pryuan.mcslime.world.SlimeWeatherManager.currentIntensity(w))
                                                        .append("/").append(w.intensity)
                                                        .append(" (").append(w.remainingTicks / 20).append("s left)");
                                            }
                                            ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
                                            return 1;
                                        }))
                                .then(net.minecraft.commands.Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                java.util.Arrays.stream(com.pryuan.mcslime.world.SlimeWeatherType.values())
                                                        .map(com.pryuan.mcslime.world.SlimeWeatherType::getId),
                                                builder))
                                        .executes(ctx -> setZoneWeatherCommand(ctx, 3))
                                        .then(net.minecraft.commands.Commands.argument("intensity", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 3))
                                                .executes(ctx -> setZoneWeatherCommand(ctx,
                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "intensity"))))))
                        .then(net.minecraft.commands.Commands.literal("terrainkit")
                                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
                                .then(net.minecraft.commands.Commands.argument("zone", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((ctx, b) -> {
                                            for (var z : com.pryuan.mcslime.world.terrain.TerrainKits.Zone.values()) b.suggest(z.id());
                                            return b.buildFuture();
                                        })
                                        .executes(ctx -> buildTerrainKit(ctx.getSource(),
                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "zone"), 64, null))
                                        .then(net.minecraft.commands.Commands.argument("radius", com.mojang.brigadier.arguments.IntegerArgumentType.integer(16, 128))
                                                .executes(ctx -> buildTerrainKit(ctx.getSource(),
                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "zone"),
                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius"), null))
                                                .then(net.minecraft.commands.Commands.argument("seed", com.mojang.brigadier.arguments.LongArgumentType.longArg())
                                                        .executes(ctx -> buildTerrainKit(ctx.getSource(),
                                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "zone"),
                                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius"),
                                                                com.mojang.brigadier.arguments.LongArgumentType.getLong(ctx, "seed")))))))
                        // route A M2 (terrain session): the sea-fog barrier switch (the sea fog lamp does the same)
                        .then(net.minecraft.commands.Commands.literal("seafog")
                                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
                                .executes(ctx -> {
                                    boolean on = com.pryuan.mcslime.world.archipelago.SeaFog.isEnabled(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.translatable(on ? "message.mcslime.sea_fog.on" : "message.mcslime.sea_fog.off"), false);
                                    return on ? 1 : 0;
                                })
                                .then(net.minecraft.commands.Commands.literal("on").executes(ctx -> {
                                    com.pryuan.mcslime.world.archipelago.SeaFog.set(ctx.getSource().getServer(), true);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("message.mcslime.sea_fog.on"), true);
                                    return 1;
                                }))
                                .then(net.minecraft.commands.Commands.literal("off").executes(ctx -> {
                                    com.pryuan.mcslime.world.archipelago.SeaFog.set(ctx.getSource().getServer(), false);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("message.mcslime.sea_fog.off"), true);
                                    return 1;
                                })))
                        .then(net.minecraft.commands.Commands.literal("island")
                                .executes(ctx -> teleportToRainbowBiome(ctx.getSource(), null))
                                .then(net.minecraft.commands.Commands.argument("biome", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                java.util.List.of(
                                                        "rainbow_fields", "slime_sea",
                                                        "ember_valley_basin", "ember_valley_volcano",
                                                        "starlight_strand_blue", "starlight_strand_pink",
                                                        "powderfall_bluffs"),
                                                builder))
                                        .executes(ctx -> teleportToRainbowBiome(
                                                ctx.getSource(),
                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "biome")))))
                        .then(net.minecraft.commands.Commands.literal("checkslimes")
                                .executes(ctx -> checkSlimesCommand(ctx.getSource(), false))
                                .then(net.minecraft.commands.Commands.argument("mode", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                java.util.List.of("check", "clean"), builder))
                                        .executes(ctx -> checkSlimesCommand(ctx.getSource(),
                                                "clean".equalsIgnoreCase(com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "mode"))))))
        );
    }

    /** Phase 0 terrain kit preview: sculpts one zone's sample patch around the player (test worlds only). */
    private static int buildTerrainKit(net.minecraft.commands.CommandSourceStack src, String zoneId, int radius, Long seed)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        var zone = com.pryuan.mcslime.world.terrain.TerrainKits.Zone.byId(zoneId);
        if (zone == null) {
            src.sendFailure(Component.literal("Unknown zone: " + zoneId));
            return 0;
        }
        ServerLevel sl = (ServerLevel) sp.level();
        // default seed = world seed, so repeated builds anywhere continue the same landscape
        long s = seed != null ? seed : sl.getSeed() ^ zone.ordinal();
        var res = com.pryuan.mcslime.world.terrain.TerrainKitBuilder.build(sl, zone, s,
                sp.blockPosition().getX(), sp.blockPosition().getZ(), radius, 0, 0);
        sp.teleportTo(res.standOn().getX() + 0.5, res.standOn().getY(), res.standOn().getZ() + 0.5);
        src.sendSuccess(() -> Component.literal("terrainkit " + zone.id() + " r=" + radius + " seed=" + s
                + " (" + res.changed() + " blocks, " + res.millis() + " ms)"), true);
        return 1;
    }

    private static int checkSlimesCommand(net.minecraft.commands.CommandSourceStack src, boolean clean)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        if (sp.level() instanceof ServerLevel sl) {
            var report = com.pryuan.mcslime.world.SlimeDensityManager.inspectAndOptionalTrim(sl, sp.blockPosition(), 64.0D, clean);
            StringBuilder sb = new StringBuilder();
            sb.append("§e[史萊姆密度檢測 r=64] §f總計: ").append(report.totalSlimes())
              .append("（野生: ").append(report.wildSlimes())
              .append("，牧場/命名: ").append(report.corralSlimes()).append("）");
            if (!report.byBiome().isEmpty()) {
                sb.append("\n§7生態域分布: ");
                int idx = 0;
                for (var e : report.byBiome().entrySet()) {
                    if (idx++ > 0) sb.append(", ");
                    sb.append(com.pryuan.mcslime.world.SlimeDensityManager.shortBiome(e.getKey()))
                      .append("=").append(e.getValue());
                }
            }
            if (clean) {
                sb.append("\n§a已清理過多野生史萊姆: ").append(report.trimmed()).append(" 隻");
            } else if (report.wildSlimes() >= com.pryuan.mcslime.world.SlimeDensityManager.AUTO_TRIM_THRESHOLD_64) {
                sb.append("\n§c野生史萊姆過多！可執行 /mcslime checkslimes clean 清理");
            }
            src.sendSuccess(() -> Component.literal(sb.toString()), true);
        }
        return 1;
    }

    private static int teleportToRainbowBiome(net.minecraft.commands.CommandSourceStack src, String biomeName)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        ServerLevel overworld = sp.level().getServer().overworld();
        java.util.function.Predicate<net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>> predicate;
        if (biomeName == null || biomeName.isBlank()) {
            predicate = holder -> holder.unwrapKey()
                    .map(k -> McSlimeMod.MODID.equals(k.identifier().getNamespace()))
                    .orElse(false);
        } else {
            String target = biomeName.contains(":") ? biomeName : (McSlimeMod.MODID + ":" + biomeName);
            predicate = holder -> holder.unwrapKey()
                    .map(k -> k.identifier().toString().equals(target))
                    .orElse(false);
        }

        var found = overworld.findClosestBiome3d(predicate, sp.blockPosition(), 6400, 32, 64);
        if (found == null) {
            src.sendFailure(Component.literal("No matching Rainbow Island biome found within 6400 blocks. Try creating a new world with TerraBlender active!"));
            return 0;
        }
        net.minecraft.core.BlockPos pos = found.getFirst();
        String foundId = found.getSecond().unwrapKey().map(k -> k.identifier().toString()).orElse("mcslime:rainbow_fields");
        overworld.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        int y = overworld.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        sp.teleportTo(overworld, pos.getX() + 0.5, Math.max(66, y + 1), pos.getZ() + 0.5,
                java.util.Set.of(), sp.getYRot(), sp.getXRot(), false);
        src.sendSuccess(() -> Component.literal("Warped to Overworld Rainbow Island biome: " + foundId + " (" + pos.getX() + ", " + y + ", " + pos.getZ() + ")"), true);
        return 1;
    }

    /** Breaking any vanilla flower has a chance to drop Moondew Nectar (50% at night, 20% during day). */
    @SubscribeEvent
    public void onFlowerBreakMoondewDrop(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        ServerLevel sl = event.getLevel();
        if (!event.getState().is(net.minecraft.tags.BlockTags.FLOWERS)) return;
        float chance = sl.isDarkOutside() ? 0.50F : 0.20F;
        if (sl.getRandom().nextFloat() < chance) {
            net.minecraft.core.BlockPos p = event.getPos();
            var drop = new net.minecraft.world.entity.item.ItemEntity(
                    sl, p.getX() + 0.5D, p.getY() + 0.45D, p.getZ() + 0.5D,
                    new ItemStack(McSlimeItems.MOONDEW_NECTAR.get()));
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
    }

    /** At night, Moondew Nectar naturally condenses above nearby flowers (just like Slime Rancher 2). */
    @SubscribeEvent
    public void onPlayerTickMoondewBloom(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(player.level() instanceof ServerLevel sl)) return;
        if (player.tickCount % 200 != 0 || !sl.isDarkOutside()) return;
        if (sl.getRandom().nextFloat() > 0.40F) return;

        var nearbyNectar = sl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                player.getBoundingBox().inflate(20.0D),
                e -> e.getItem().is(McSlimeItems.MOONDEW_NECTAR.get()));
        if (nearbyNectar.size() >= 6) return;

        net.minecraft.core.BlockPos center = player.blockPosition();
        for (int tries = 0; tries < 24; tries++) {
            int dx = sl.getRandom().nextInt(33) - 16;
            int dz = sl.getRandom().nextInt(33) - 16;
            int dy = sl.getRandom().nextInt(7) - 3;
            net.minecraft.core.BlockPos pos = center.offset(dx, dy, dz);
            if (sl.getBlockState(pos).is(net.minecraft.tags.BlockTags.FLOWERS) && sl.getBlockState(pos.above()).isAir()) {
                var nectar = new net.minecraft.world.entity.item.ItemEntity(
                        sl, pos.getX() + 0.5D, pos.getY() + 0.85D, pos.getZ() + 0.5D,
                        new ItemStack(McSlimeItems.MOONDEW_NECTAR.get()));
                nectar.setDeltaMovement(0.0D, 0.06D, 0.0D);
                sl.addFreshEntity(nectar);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        pos.getX() + 0.5D, pos.getY() + 0.85D, pos.getZ() + 0.5D,
                        6, 0.2D, 0.2D, 0.2D, 0.02D);
                break;
            }
        }
    }

    /** /mcslime weather &lt;type&gt; [intensity]: sets the caller's zone (Rainbow Fields from the console). */
    private static int setZoneWeatherCommand(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx, int intensity) {
        ServerLevel sl = ctx.getSource().getLevel().getServer().overworld();
        String raw = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "type");
        var type = com.pryuan.mcslime.world.SlimeWeatherType.byId(raw);
        String zone = ctx.getSource().getEntity() instanceof ServerPlayer sp && sp.level() == sl
                ? com.pryuan.mcslime.world.SlimeWeatherManager.weatherZoneOf(sp) : null;
        if (zone == null) zone = com.pryuan.mcslime.world.IslandZone.RAINBOW_FIELDS;
        com.pryuan.mcslime.world.SlimeWeatherManager.applyZoneWeather(sl, zone, type, intensity, 4800);
        String z = zone;
        ctx.getSource().sendSuccess(() -> Component.literal("Set SR2 Weather in " + z + " to " + type.getId() + " lv" + intensity), true);
        return 1;
    }

    /** 使用者「Boom 很容易震驚」：原版爆炸（苦力怕、TNT）波及到的 Boom 會嚇一跳。 */
    @SubscribeEvent
    public void onExplosionShockBoom(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
        for (net.minecraft.world.entity.Entity e : event.getAffectedEntities()) {
            if (e instanceof com.pryuan.mcslime.entity.slime.BaseSlimeEntity s && s.hasSpecies(com.pryuan.mcslime.slime.SlimeSpecies.BOOM))
                level.broadcastEntityEvent(s, com.pryuan.mcslime.entity.slime.BaseSlimeEntity.EVENT_SLIME_SHOCK);
        }
    }

    /** Test showcase: /mcslime showcase [home | tp <id> | ai on|off] (world/showcase/ShowcaseCommand). */
    @SubscribeEvent
    public void onRegisterShowcaseCommand(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        com.pryuan.mcslime.world.showcase.ShowcaseCommand.register(event.getDispatcher());
    }

    /** A plort a rancher throws away on purpose may vanish; what falls out of a full inventory has no thrower and stays. */
    @SubscribeEvent
    public void onPlortThrown(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
        if (event.getEntity().getOwner() != null) com.pryuan.mcslime.item.PlortDecay.loose(event.getEntity());
    }

    /** Overworld monsters: none spawn by themselves on the spawn plateau, and Magma Cubes need the dark (OverworldMonsterRules). */
    @SubscribeEvent
    public void onOverworldMonsterSpawnCheck(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck event) {
        if (com.pryuan.mcslime.world.OverworldMonsterRules.refuses(event.getEntityType(), event.getLevel(), event.getSpawnType(), event.getPos(), event.getRandom())) {
            event.setResult(net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    /** An answer to Gigi (mechanic/nullifier/GigiTalk). */
    @SubscribeEvent
    public void onAnswerToGigi(net.neoforged.neoforge.event.entity.player.CustomClickActionEvent event) {
        if (event.getPlayer() != null && com.pryuan.mcslime.mechanic.nullifier.GigiTalk.onClick(event.getPlayer(), event.getIdentifier())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onLogoutForgetGigi(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) com.pryuan.mcslime.mechanic.nullifier.GigiTalk.forget(player);
    }

    // --- the last battle in SR2's form (mechanic/corefight)

    @SubscribeEvent
    public void onAnswerToGigiInHall(net.neoforged.neoforge.event.entity.player.CustomClickActionEvent event) {
        if (event.getPlayer() != null && com.pryuan.mcslime.mechanic.corefight.CoreFightTalk.onClick(event.getPlayer(), event.getIdentifier())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onLogoutForgetGigiInHall(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) com.pryuan.mcslime.mechanic.corefight.CoreFightTalk.forget(player);
    }

    @SubscribeEvent
    public void onServerStoppedForgetCoreFight(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        com.pryuan.mcslime.mechanic.corefight.CoreFight.forgetAll();
    }

    @SubscribeEvent
    public void onRegisterCoreFightCommand(net.neoforged.neoforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("mcslime").then(com.pryuan.mcslime.mechanic.corefight.CoreFightGround.command()));
    }

    /** An answer to the Gigi over a projector (mechanic/gigi). */
    @SubscribeEvent
    public void onAnswerToGigiOverProjector(net.neoforged.neoforge.event.entity.player.CustomClickActionEvent event) {
        if (event.getPlayer() != null && com.pryuan.mcslime.mechanic.gigi.GigiProjectorTalk.onClick(event.getPlayer(), event.getIdentifier())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onServerTickGigiShowsTheWay(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        com.pryuan.mcslime.mechanic.gigi.GigiProjectorTalk.tick(event.getServer());
    }

    @SubscribeEvent
    public void onLogoutForgetGigiOverProjector(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) com.pryuan.mcslime.mechanic.gigi.GigiProjectorTalk.forget(player);
    }

    @SubscribeEvent
    public void onServerStoppedForgetGigiOverProjector(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        com.pryuan.mcslime.mechanic.gigi.GigiProjectorTalk.forgetAll();
    }

    /** Gigi talks through the window of her room in the Prisma Core hall. */
    @SubscribeEvent
    public void onWordThroughGigisWindow(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || event.getEntity().isSpectator()) return;
        if (!com.pryuan.mcslime.mechanic.corefight.CoreFightHall.talk(event.getEntity(), event.getHitVec())) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
    }
}
