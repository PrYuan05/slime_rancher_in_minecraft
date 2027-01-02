package com.pryuan.mcslime.item;

import com.pryuan.mcslime.block.HangingFruitBlock;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import com.pryuan.mcslime.mechanic.KeyHint;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.vacpack.VacpackInventoryModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import com.pryuan.mcslime.registry.McSlimeParticles;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The iconic Vacpack with 4 independent vacuum slots + 1 dedicated Water Tank slot!
 * - Right-click: Vacuum suction (slimes, chickens, plorts, crops, ripe hanging fruits, water refill, or hold Largos/Toys)
 * - Sneak + Right-click (or Shoot keybind): Shoot stored slime/item/plort or Water Spray
 */
public class VacpackItem extends Item {
    public static final int MAX_USE_DURATION = 72000;
    /** Client-only hook registered in McSlimeClient to trigger first-person shoot recoil. */
    public static Runnable clientOnShoot = () -> {};
    private static final java.util.Map<java.util.UUID, Integer> JETPACK_FUEL = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Long> PULSE_COOLDOWN = new java.util.HashMap<>();

    public VacpackItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return MAX_USE_DURATION;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        boolean equipped = player.getData(McSlimeAttachments.VACPACK_DATA).isEquipped();
        if (player.isShiftKeyDown() && !equipped) {
            if (level instanceof ServerLevel serverLevel) {
                shootFromVacpack(serverLevel, player);
            } else {
                clientOnShoot.run();
            }
            return InteractionResult.CONSUME;
        }
        // Continuous vacuum hold (right-click, or Shift + right-click while equipped to mine blocks)
        player.startUsingItem(hand);
        if (level instanceof ServerLevel serverLevel) {
            vacuumPulse(serverLevel, player, player.isShiftKeyDown() && equipped);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level instanceof ServerLevel serverLevel && entity instanceof Player player) {
            int elapsed = MAX_USE_DURATION - remainingUseDuration;
            boolean equipped = player.getData(McSlimeAttachments.VACPACK_DATA).isEquipped();
            boolean fullPulse = elapsed > 0 && elapsed % 4 == 0;
            tickSuctionStream(serverLevel, player, fullPulse, player.isShiftKeyDown() && equipped);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeCharged) {
        if (!level.isClientSide()) {
            STREAM_STATES.remove(entity.getUUID());
            MINING.remove(entity.getUUID());
        }
        return false;
    }

    public static void vacuumPulse(ServerLevel level, Player player) {
        vacuumPulse(level, player, false);
    }

    /** @param mineBlocks Shift + suction: tear the aimed block loose into the Vacpack (never during normal vacuuming). */
    public static void vacuumPulse(ServerLevel level, Player player, boolean mineBlocks) {
        tickSuctionStream(level, player, true, mineBlocks);
    }

    /** Angular look-vector delta per tick that triggers a suction-vortex whip fling. */
    public static final double WHIP_TURN_THRESHOLD = 0.26D;

    private static final class StreamState {
        Vec3 lastLook;
        long lastTick;
        long flingCooldownUntil;
        final java.util.Set<Integer> trackedIds = new java.util.HashSet<>();
    }

    private static final java.util.Map<java.util.UUID, StreamState> STREAM_STATES = new java.util.HashMap<>();

    private static String entryKeyFor(Entity entity) {
        if (entity instanceof LargoSlimeEntity) return null;
        if (entity instanceof BaseSlimeEntity slime) {
            return "slime:" + slime.getSpecies().getId() + (slime.isRadiant() ? ":radiant" : "");
        }
        if (entity instanceof SRChickenEntity chicken) {
            return "chicken:" + chicken.getVariant();
        }
        if (entity instanceof SlimeToyEntity toy) {
            Item toyItem = McSlimeItems.getToyItem(toy.getToyId());
            return "item:" + BuiltInRegistries.ITEM.getKey(toyItem);
        }
        if (entity instanceof ItemEntity itemEntity) {
            return "item:" + BuiltInRegistries.ITEM.getKey(itemEntity.getItem().getItem());
        }
        return null;
    }

    private static void hoverEntity(Entity entity, Vec3 eye, Vec3 look, double holdDist, long gt) {
        double bob = Math.sin(gt * 0.25D + entity.getId()) * 0.06D;
        Vec3 holdPoint = eye.add(look.scale(holdDist)).add(0.0D, bob, 0.0D);
        Vec3 center = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        Vec3 delta = holdPoint.subtract(center);
        Vec3 vel = delta.scale(0.32D).add(0.0D, 0.04D, 0.0D);
        double len = vel.length();
        if (len > 0.75D) {
            vel = vel.scale(0.75D / len);
        }
        entity.setDeltaMovement(vel);
        entity.fallDistance = 0.0F;
        entity.needsSync = true;
    }

    private static void tickSuctionStream(ServerLevel level, Player player, boolean fullPulse, boolean mineBlocks) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 coneEnd = eye.add(look.scale(7.0D));
        long gt = level.getGameTime();

        StreamState st = STREAM_STATES.computeIfAbsent(player.getUUID(), k -> new StreamState());

        // 0. Detect fast camera turn: whip/fling all entities currently riding the suction vortex!
        if (st.lastLook != null && gt > st.lastTick && (gt - st.lastTick) <= 2 && !st.trackedIds.isEmpty()) {
            Vec3 deltaLook = look.subtract(st.lastLook);
            double turnSpeed = deltaLook.length();
            if (turnSpeed >= WHIP_TURN_THRESHOLD) {
                Vec3 whipDir = deltaLook.normalize();
                double speed = Math.min(1.75D, 0.75D + turnSpeed * 1.45D);
                boolean flungAny = false;
                for (int id : st.trackedIds) {
                    Entity e = level.getEntity(id);
                    if (e == null || !e.isAlive()) continue;
                    Vec3 toE = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
                    if (toE.length() > 8.5D) continue;
                    if (turnSpeed >= 0.36D || toE.normalize().dot(look) < 0.88D) {
                        Vec3 fling = whipDir.scale(speed).add(look.scale(0.30D)).add(0.0D, 0.26D, 0.0D);
                        e.setDeltaMovement(fling);
                        e.needsSync = true;
                        level.sendParticles(McSlimeParticles.WIND.get(), e.getX(), e.getY() + 0.3D, e.getZ(), 4, 0.15, 0.15, 0.15, 0.08);
                        flungAny = true;
                    }
                }
                if (flungAny) {
                    level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.WIND_CHARGE_THROW,
                            net.minecraft.sounds.SoundSource.PLAYERS, 0.65F, 1.3F);
                    st.trackedIds.clear();
                    st.flingCooldownUntil = gt + 6;
                    st.lastLook = look;
                    st.lastTick = gt;
                    return;
                }
            }
        }
        st.lastLook = look;
        st.lastTick = gt;

        // Suction vortex particles & sound (throttled to every 4 ticks so it stays crisp and smooth)
        if (fullPulse) {
            Vec3 nozzle = eye.add(look.scale(0.7D)).add(0.0D, -0.25D, 0.0D);
            Vec3 side = look.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
            side = side.normalize();
            Vec3 up = side.cross(look).normalize();
            // Sustained suction hum is handled seamlessly on the client by ContinuousLoopSound (stops instantly on release).
            for (int ring = 0; ring < 3; ring++) {
                double along = 1.6D + ((gt / 4 + ring * 2) % 6) * 0.9D;
                double rad = 0.25D + along * 0.2D;
                int n = 10;
                for (int k = 0; k < n; k++) {
                    double ang = (k / (double) n) * Math.PI * 2 + gt * 0.35D + ring;
                    Vec3 p = eye.add(look.scale(along)).add(side.scale(Math.cos(ang) * rad)).add(up.scale(Math.sin(ang) * rad));
                    Vec3 d = nozzle.subtract(p);
                    level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), p.x, p.y, p.z, 0, d.x, d.y, d.z, 1.0D);
                }
            }

            // 1. Check Water Tank refill if looking at water
            if (vac.hasWaterTank() && waterAhead(level, player, eye, coneEnd)) {
                int added = vac.fillWater(5);
                if (added > 0) {
                    player.syncData(McSlimeAttachments.VACPACK_DATA);
                    level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), com.pryuan.mcslime.registry.McSlimeSounds.VAC_WATER_SPLASH.get(),
                            net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 0.75F);
                    return;
                }
            }

            // 2. Harvest ripe hanging fruits right off fruit trees!
            BlockHitResult blockHit = level.clip(new ClipContext(eye, coneEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            // 2-. SR2 corner Plort Collector: its capsules reach past its own block, so aiming at either capsule (its
            //     front porthole is the "mouth") pulls out that capsule's plort type
            CollectorHit twin = twinCollectorOnRay(level, eye,
                    blockHit.getType() == HitResult.Type.BLOCK ? blockHit.getLocation() : coneEnd);
            if (twin != null && twin.device().firstFilledSlot() >= 0) {
                if (pullFromDevice(level, player, twin.device(), twin.capsule())) player.syncData(McSlimeAttachments.VACPACK_DATA);
                return;
            }
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = blockHit.getBlockPos();
                BlockState state = level.getBlockState(pos);
                // 2a. SR2 silo: vacuuming at it pulls the items in the green frame of the port one stands before straight into the Vacpack
                if (com.pryuan.mcslime.block.SiloBlock.entityAt(level, pos) instanceof com.pryuan.mcslime.block.SiloBlockEntity silo) {
                    if (fullPulse && pullFromSilo(level, player, silo, com.pryuan.mcslime.block.SiloBlock.spotAt(level, blockHit, eye).port()))
                        player.syncData(McSlimeAttachments.VACPACK_DATA);
                    return;
                }
                // 2b. Plort Collector / Harvester: pull their stored contents out the same way
                if (level.getBlockEntity(pos) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity dev && dev.isVacPullable()) {
                    if (fullPulse && pullFromDevice(level, player, dev)) player.syncData(McSlimeAttachments.VACPACK_DATA);
                    return;
                }
                // 2c. Ripe tree/bush fruit and fully grown veggies come straight off the plant
                if (fullPulse && harvestBySuction(level, player, pos, state)) {
                    player.syncData(McSlimeAttachments.VACPACK_DATA);
                    return;
                }
                if (state.getBlock() instanceof HangingFruitBlock fruitBlock && fruitBlock.isRipe(state)) {
                    Item fruitItem = fruitBlock.getFruitItem();
                    String entryId = "item:" + BuiltInRegistries.ITEM.getKey(fruitItem);
                    Long expiry = com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.expiryOf(com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(fruitItem)));
                    if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, entryId, 1, expiry) > 0) {
                        level.setBlock(pos, state.setValue(HangingFruitBlock.AGE, 0), 3);
                        player.syncData(McSlimeAttachments.VACPACK_DATA);
                        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.65F);
                        return;
                    }
                }
            }
        }

        // Brief grace period after flinging entities so they fly away cleanly instead of being re-grabbed
        if (gt < st.flingCooldownUntil) {
            return;
        }

        // 3. Pull or hover entities in front cone (runs every tick for silky-smooth hovering!)
        AABB searchBox = new AABB(eye, coneEnd).inflate(2.2D);
        List<Entity> targets = level.getEntities(player, searchBox, e -> e.isAlive() && !e.isSpectator());
        boolean changed = false;
        boolean pulledAny = false;
        java.util.Set<Integer> nextTracked = new java.util.HashSet<>();

        for (Entity entity : targets) {
            Vec3 toEntity = entity.position().add(0, entity.getBbHeight() * 0.5, 0).subtract(eye);
            double dist = toEntity.length();
            if (dist > 7.5D) continue;
            if (toEntity.normalize().dot(look) < 0.45D) continue;
            // Gold and Lucky slimes are too slippery to vacuum (SR2): the suction startles them instead
            if (entity instanceof BaseSlimeEntity rare && rare.getSpecies().isRareWild()) {
                com.pryuan.mcslime.entity.slime.SlimeAbilities.rareSpotted(rare, level);
                continue;
            }
            // Shadow slimes can't be vacuumed (SR2): the suction only startles them into vanishing
            if (entity instanceof BaseSlimeEntity shadow && shadow.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.SHADOW) {
                com.pryuan.mcslime.mechanic.ShadowProjectileHandler.disturb(level, shadow, player);
                continue;
            }
            // A Tangle's ripe pod comes off the flower first (then gets vacuumed like any food)
            if (entity instanceof BaseSlimeEntity tangle && tangle.getTangleBud() > 0) {
                tangle.popTangleBud(level);
            }

            nextTracked.add(entity.getId());
            pulledAny = true;

            String entryKey = entryKeyFor(entity);
            Long expiry = entity instanceof ItemEntity ie ? com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.expiryOf(ie.getItem())
                    : entity instanceof SRChickenEntity hen ? hen.unstableUntil() : null;
            boolean canStore = entryKey != null && com.pryuan.mcslime.vacpack.VacHotbar.canInsert(player, entryKey, expiry);

            // Anything that cannot be stored (Largos, or when Vacpack slots are full) hovers steadily in front of the nozzle!
            if (!canStore) {
                if (entity instanceof BaseSlimeEntity s) {
                    s.onVacuumPulled();
                } else if (entity instanceof ItemEntity pulledItem) {
                    pulledItem.setPickUpDelay(10);
                }
                double holdDist = (entity instanceof LargoSlimeEntity) ? 2.65D : 2.35D;
                hoverEntity(entity, eye, look, holdDist, gt);
                continue;
            }

            // Storable: pull smoothly toward nozzle & mark for shrink/spin animation
            if (entity instanceof BaseSlimeEntity pulledSlime) {
                pulledSlime.onVacuumPulled();
                pulledSlime.markVacPulled(player);
            } else if (entity instanceof SRChickenEntity pulledChicken) {
                pulledChicken.markVacPulled(player);
                if (fullPulse && level.getRandom().nextInt(3) == 0) {   // a loose feather now and then
                    level.sendParticles(McSlimeParticles.FEATHER.get(),
                            entity.getX(), entity.getY() + 0.4D, entity.getZ(), 1, 0.15D, 0.15D, 0.15D, 0.02D);
                }
            } else if (entity instanceof ItemEntity pulledItem) {
                pulledItem.setPickUpDelay(10);
                if (fullPulse) {
                    level.sendParticles(McSlimeParticles.GLOW.get(),
                            entity.getX(), entity.getY() + 0.15D, entity.getZ(), 1, 0.05D, 0.05D, 0.05D, 0.01D);
                }
            }
            Vec3 pull = eye.add(look.scale(1.2D)).subtract(entity.position()).normalize().scale(0.45D);
            entity.setDeltaMovement(pull);
            entity.needsSync = true;

            if (dist <= 2.4D) {
                if (entity instanceof BaseSlimeEntity slime) {
                    if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, entryKey, 1) > 0) {
                        com.pryuan.mcslime.mechanic.corefight.CoreFight.taken(level, player, slime, entryKey, 1);
                        unlockSlimepedia(player, "slime_" + slime.getSpecies().getId());
                        if (slime.isRadiant()) unlockSlimepedia(player, "slime_radiant");
                        slime.discard();
                        nextTracked.remove(entity.getId());
                        storePoof(level, player, net.minecraft.core.particles.ColorParticleOption.create(McSlimeParticles.GOO.get(), slime.getSpecies().getOuterColor()), 6);
                        changed = true;
                        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.6F);
                    }
                } else if (entity instanceof SRChickenEntity chicken) {
                    if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, entryKey, 1, expiry) > 0) {
                        chicken.discard();
                        nextTracked.remove(entity.getId());
                        storePoof(level, player, McSlimeParticles.FEATHER.get(), 6);
                        changed = true;
                        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), com.pryuan.mcslime.registry.McSlimeSounds.CHICKEN_FLAP.get(),
                                net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.1F);
                        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.6F);
                    }
                } else if (entity instanceof SlimeToyEntity toy) {
                    if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, entryKey, 1) > 0) {
                        toy.discard();
                        nextTracked.remove(entity.getId());
                        storePoof(level, player, McSlimeParticles.GLOW.get(), 6);
                        changed = true;
                        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.6F);
                    }
                } else if (entity instanceof ItemEntity itemEntity) {
                    ItemStack stack = itemEntity.getItem();
                    int inserted = com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, entryKey, stack.getCount(), expiry);
                    if (inserted > 0) {
                        storePoof(level, player, McSlimeParticles.GLOW.get(), 5);
                        com.pryuan.mcslime.mechanic.corefight.CoreFight.taken(level, player, itemEntity, entryKey, inserted);
                        stack.shrink(inserted);
                        if (stack.isEmpty()) {
                            itemEntity.discard();
                            nextTracked.remove(entity.getId());
                        }
                        changed = true;
                        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.6F);
                    }
                }
            }
        }
        st.trackedIds.clear();
        st.trackedIds.addAll(nextTracked);

        // 4. Shift + suction with nothing to pull: slowly tear the aimed block loose and store it (shooting puts it back)
        if (fullPulse) {
            BlockHitResult blockHit = level.clip(new ClipContext(eye, coneEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (mineBlocks && !pulledAny) {
                if (suckBlock(level, player, vac, blockHit)) changed = true;
            } else {
                MINING.remove(player.getUUID());
            }
        }

        if (changed) {
            player.syncData(McSlimeAttachments.VACPACK_DATA);
        }
    }

    /** Whether there is water to draw where one points: as the block looks, else past whatever one can walk through. High grass before a water stand does not hold it back. */
    @org.jetbrains.annotations.VisibleForTesting
    public static boolean waterAhead(ServerLevel level, Player player, Vec3 eye, Vec3 end) {
        for (ClipContext.Block shape : new ClipContext.Block[] {ClipContext.Block.OUTLINE, ClipContext.Block.COLLIDER}) {
            BlockHitResult hit = level.clip(new ClipContext(eye, end, shape, ClipContext.Fluid.SOURCE_ONLY, player));
            if (com.pryuan.mcslime.block.CoreWaterStandBlock.ballBetween(level, eye, hit.getLocation())) return true;
            if (hit.getType() != HitResult.Type.BLOCK) continue;
            BlockState state = level.getBlockState(hit.getBlockPos());
            if (state.is(Blocks.WATER) || !state.getFluidState().isEmpty() || state.getBlock() instanceof com.pryuan.mcslime.block.CoreWaterStandBlock) return true;
        }
        return false;
    }

    /** Items per suction pulse taken out of a silo (a pulse every 4 ticks: 10 items a second). */
    public static final int SILO_PULL_PER_PULSE = 2;

    /** Moves up to SILO_PULL_PER_PULSE items from the silo's port that was used last into the Vacpack; false when nothing moved. */
    public static boolean pullFromSilo(ServerLevel level, Player player, com.pryuan.mcslime.block.SiloBlockEntity silo) {
        return pullFromSilo(level, player, silo, -1);
    }

    /** {@code port}: the port one stands before, or -1 on a side without one. Only the slot in its green frame gives, and an empty one gives nothing. */
    public static boolean pullFromSilo(ServerLevel level, Player player, com.pryuan.mcslime.block.SiloBlockEntity silo, int port) {
        int slot = silo.chosenSlot(port < 0 ? silo.lastPort() : port);
        if (silo.countAt(slot) <= 0) return false;
        Item it = silo.itemAt(slot);
        String key = "item:" + BuiltInRegistries.ITEM.getKey(it);
        int n = com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, key, Math.min(SILO_PULL_PER_PULSE, silo.countAt(slot)));
        if (n <= 0) return false;
        silo.take(slot, n);
        Vec3 from = silo.outside(player.position(), 0.8);
        Vec3 d = player.getEyePosition().subtract(from.add(0, -0.3, 0));
        level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), from.x, from.y, from.z, 0, d.x, d.y, d.z, 1.0D);
        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.55F);
        return true;
    }

    /**
     * The corner Plort Collector capsule the ray from {@code from} to {@code to} passes through, or null.
     * In the device's frame (r = its right-hand side, w = its facing, from its block centre; 2.4 tall):
     * capsule A u -0.4..0.4, w -0.65..0.22; capsule B u 0.35..1.22, w -1.4..-0.6 (see CorralMount.Shape.CORNER).
     */
    public record CollectorHit(com.pryuan.mcslime.block.DynamicZoneBlockEntity device, int capsule) {}

    @org.jetbrains.annotations.Nullable
    public static CollectorHit twinCollectorOnRay(Level level, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        if (len < 1e-4) return null;
        Vec3 step = d.scale(0.2 / len);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        Vec3 pt = from;
        for (double t = 0; t <= len; t += 0.2, pt = pt.add(step)) {
            int px = net.minecraft.util.Mth.floor(pt.x), py = net.minecraft.util.Mth.floor(pt.y), pz = net.minecraft.util.Mth.floor(pt.z);
            for (int by = py - 2; by <= py; by++) {
                for (int bx = px - 1; bx <= px + 1; bx++) {
                    for (int bz = pz - 1; bz <= pz + 1; bz++) {
                        BlockState st = level.getBlockState(m.set(bx, by, bz));
                        if (!(st.getBlock() instanceof com.pryuan.mcslime.block.DynamicZoneBlock dzb) || !dzb.mountsOutsidePost()
                                || st.getValue(com.pryuan.mcslime.block.DynamicZoneBlock.PART) != com.pryuan.mcslime.block.DynamicZoneBlock.TowerPart.LOWER) {
                            continue;
                        }
                        net.minecraft.core.Direction f = st.getValue(com.pryuan.mcslime.block.DynamicZoneBlock.FACING);
                        double dx = pt.x - (bx + 0.5), dz = pt.z - (bz + 0.5), h = pt.y - by;
                        double w = dx * f.getStepX() + dz * f.getStepZ();
                        double u = dx * f.getStepZ() - dz * f.getStepX();   // along the right-hand side (dirZ, -dirX)
                        if (h < 0 || h > 2.4) continue;
                        int capsule;
                        if (st.getValue(com.pryuan.mcslime.block.DynamicZoneBlock.TWIN)) {   // side by side: left = 0, right = 1
                            capsule = Math.abs(u) <= 0.95 && w >= -0.7 && w <= 0.2 ? (u < 0 ? 0 : 1) : -1;
                        } else {
                            capsule = u >= -0.4 && u <= 0.4 && w >= -0.65 && w <= 0.22 ? 0
                                    : u >= 0.35 && u <= 1.22 && w >= -1.4 && w <= -0.6 ? 1 : -1;
                        }
                        if (capsule >= 0 && level.getBlockEntity(m) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity be && be.isVacPullable()) {
                            return new CollectorHit(be, capsule);
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Moves up to SILO_PULL_PER_PULSE items from a Plort Collector or Harvester into the Vacpack. */
    public static boolean pullFromDevice(ServerLevel level, Player player, com.pryuan.mcslime.block.DynamicZoneBlockEntity dev) {
        return pullFromDevice(level, player, dev, -1);
    }

    /** {@code typeIndex}: the collector capsule aimed at (its plort type), or -1 for any. */
    public static boolean pullFromDevice(ServerLevel level, Player player, com.pryuan.mcslime.block.DynamicZoneBlockEntity dev, int typeIndex) {
        int slot = typeIndex >= 0 ? dev.firstSlotOfType(typeIndex) : dev.firstFilledSlot();
        if (slot < 0) return false;
        ItemStack st = dev.getItem(slot);
        String key = com.pryuan.mcslime.vacpack.VacHotbar.entryOf(st);
        int n = com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, key, Math.min(SILO_PULL_PER_PULSE, st.getCount()),
                com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.expiryOf(st));
        if (n <= 0) return false;
        dev.removeItem(slot, n);
        dev.syncToClients();
        net.minecraft.core.BlockPos p = dev.getBlockPos();
        Vec3 d = player.getEyePosition().subtract(Vec3.atCenterOf(p));
        level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 0, d.x, d.y, d.z, 1.0D);
        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.55F);
        return true;
    }

    /**
     * Vacuuming a ripe plant picks it: fruiting leaves/bushes give 1-2 fruit, grown veggie crops 2-3
     * (one more on Nutrient Soil), and the plant resets like a hand harvest. Nothing happens if the Vacpack is full.
     */
    public static boolean harvestBySuction(ServerLevel level, Player player, BlockPos pos, BlockState state) {
        Item item;
        int n;
        BlockState after;
        if (state.getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock leaves
                && state.getValue(com.pryuan.mcslime.block.FruitingLeavesBlock.AGE) >= com.pryuan.mcslime.block.FruitingLeavesBlock.MAX_AGE) {
            item = leaves.getFruitItem();
            n = 1 + level.getRandom().nextInt(2);
            after = state.setValue(com.pryuan.mcslime.block.FruitingLeavesBlock.AGE, leaves.isBush() ? 1 : 0);
        } else if (state.getBlock() instanceof com.pryuan.mcslime.block.SlimeCropBlock crop && crop.isRipe(state)) {
            item = crop.getHarvestItem();
            boolean rich = level.getBlockState(pos.below()).getBlock() instanceof com.pryuan.mcslime.block.NutrientSoilBlock;
            n = 2 + level.getRandom().nextInt(2) + (rich ? 1 : 0);
            after = state.setValue(com.pryuan.mcslime.block.SlimeCropBlock.AGE, 0);
        } else {
            return false;
        }
        int got = com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, "item:" + BuiltInRegistries.ITEM.getKey(item), n,
                com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.expiryOf(com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(item))));
        if (got <= 0) return false;
        level.setBlock(pos, after, 3);
        Vec3 d = player.getEyePosition().subtract(Vec3.atCenterOf(pos));
        level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0, d.x, d.y, d.z, 1.0D);
        net.minecraft.sounds.SoundEvent harvestSfx = (state.getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock)
                ? com.pryuan.mcslime.registry.McSlimeSounds.FRUIT_TREE_RUSTLE.get()
                : com.pryuan.mcslime.registry.McSlimeSounds.CROP_PLUCK.get();
        level.playSound(null, pos, harvestSfx, net.minecraft.sounds.SoundSource.BLOCKS, 0.65F, 1.0F);
        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE, com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.55F);
        return true;
    }

    private record MiningState(BlockPos pos, float progress) {}
    private static final java.util.Map<java.util.UUID, MiningState> MINING = new java.util.HashMap<>();

    /**
     * Block suction: each pulse adds progress (about as fast as a stone pickaxe); when the block comes loose it
     * goes into the Vacpack as its item. Skips unbreakable blocks, blocks with contents (chests, machines),
     * fluids, and anything the Vacpack has no room for.
     */
    @org.jetbrains.annotations.VisibleForTesting
    public static boolean suckBlock(ServerLevel level, Player player, VacpackInventoryModel vac, BlockHitResult hit) {
        if (hit.getType() != HitResult.Type.BLOCK || hit.getLocation().distanceTo(player.getEyePosition()) > 5.5D) {
            MINING.remove(player.getUUID());
            return false;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        Item item = state.getBlock().asItem();
        if (state.isAir() || hardness < 0 || level.getBlockEntity(pos) != null || item == net.minecraft.world.item.Items.AIR
                || state.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                        com.pryuan.mcslime.McSlimeMod.id("vacpack_unmineable")))
                || !player.mayBuild() || !level.mayInteract(player, pos) || com.pryuan.mcslime.mechanic.KeptPlaces.keeps(level, pos, player)) {
            MINING.remove(player.getUUID());
            return false;
        }
        String key = "item:" + BuiltInRegistries.ITEM.getKey(item);
        if (!com.pryuan.mcslime.vacpack.VacHotbar.canInsert(player, key)) return false;
        MiningState m = MINING.get(player.getUUID());
        if (m == null || !m.pos().equals(pos)) m = new MiningState(pos, 0F);
        float need = Math.max(4F, hardness * 12F);           // ticks of suction
        float progress = m.progress() + 4F / need;            // ~one pulse every 4 ticks
        int id = -1 - player.getId();
        if (progress < 1F) {
            MINING.put(player.getUUID(), new MiningState(pos, progress));
            level.destroyBlockProgress(id, pos, (int) (progress * 10F));
            return false;
        }
        MINING.remove(player.getUUID());
        level.destroyBlockProgress(id, pos, -1);
        if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, key, 1) <= 0) return false;
        level.levelEvent(2001, pos, net.minecraft.world.level.block.Block.getId(state));   // break particles + sound
        level.removeBlock(pos, false);
        storePoof(level, player, McSlimeParticles.GLOW.get(), 4);
        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.INTAKE,
                com.pryuan.mcslime.registry.McSlimeSounds.VAC_ITEM_ACQUIRE.get(), 0.55F);
        return true;
    }

    /**
     * SR2-style equip: puts the Vacpack in the selected hotbar slot (swapping with whatever was there) and
     * marks it equipped -- its slots then replace the hotbar, number keys / wheel pick vac slots, left click
     * shoots. Pressing again puts it away (normal hotbar back).
     */
    public static void toggleEquip(net.minecraft.server.level.ServerPlayer player) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        if (vac.isEquipped()) {
            vac.setEquipped(false);
            player.syncData(McSlimeAttachments.VACPACK_DATA);
            player.sendOverlayMessage(Component.translatable("message.mcslime.vacpack.put_away"));
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), com.pryuan.mcslime.registry.McSlimeSounds.VAC_GADGET_CLOSE.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 1.0F);
            return;
        }
        var inv = player.getInventory();
        int sel = inv.getSelectedSlot();
        if (com.pryuan.mcslime.vacpack.VacHotbar.isVacSlot(sel)) {
            // slots 6-9 hold the Vacpack's contents: the Vacpack itself goes to a slot 1-5
            int free = -1;
            for (int i = 0; i < com.pryuan.mcslime.vacpack.VacHotbar.FIRST; i++) {
                if (inv.getItem(i).getItem() instanceof VacpackItem) { free = i; break; }
            }
            if (free < 0) for (int i = 0; i < com.pryuan.mcslime.vacpack.VacHotbar.FIRST; i++) {
                if (inv.getItem(i).isEmpty()) { free = i; break; }
            }
            sel = free < 0 ? 0 : free;
            inv.setSelectedSlot(sel);
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(sel));
        }
        int found = -1;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).getItem() instanceof VacpackItem) { found = i; break; }
        }
        if (found < 0) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.vacpack.none"));
            return;
        }
        if (found != sel) {
            ItemStack vacStack = inv.getItem(found);
            ItemStack other = inv.getItem(sel);
            inv.setItem(sel, vacStack);
            inv.setItem(found, other);
        }
        vac.setEquipped(true);
        vac.setPage(0);            // equipping always shows the Vacpack slots 6-9 first
        vac.setSelectedSlot(0);
        player.syncData(McSlimeAttachments.VACPACK_DATA);
        player.sendOverlayMessage(Component.translatable("message.mcslime.vacpack.equipped", KeyHint.wheel(), KeyHint.vacPage(), KeyHint.wheel(),
                KeyHint.attack(), KeyHint.use(), KeyHint.sneak(), KeyHint.use()));
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), com.pryuan.mcslime.registry.McSlimeSounds.VAC_GADGET_OPEN.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.75F, 1.0F);
    }

    /** Server tick: an equipped Vacpack must stay in the main hand, otherwise it is unequipped. */
    public static void tickEquip(net.minecraft.server.level.ServerPlayer player) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        if (vac.isEquipped() && !(player.getMainHandItem().getItem() instanceof VacpackItem)) {
            vac.setEquipped(false);
            player.syncData(McSlimeAttachments.VACPACK_DATA);
        }
    }

    /**
     * Shooting a stored vanilla block (or any block item) places it where the player is aiming
     * (up to 10 blocks), with the suction stream running from the nozzle to the spot.
     */
    private static boolean placeShotBlock(ServerLevel level, Player player, net.minecraft.world.item.BlockItem blockItem) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(10.0D));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        if (com.pryuan.mcslime.block.LabyrinthBigBellBlock.mainAt(level, hit.getBlockPos()) != null) return false;   // it flies there, rings the bell and drops
        ItemStack temp = new ItemStack(blockItem);
        var ctx = new net.minecraft.world.item.context.BlockPlaceContext(player, InteractionHand.MAIN_HAND, temp, hit);
        InteractionResult res = blockItem.place(ctx);
        if (!res.consumesAction()) return false;
        BlockPos placed = ctx.getClickedPos();
        Vec3 nozzle = eye.add(player.getLookAngle().scale(0.7D)).add(0.0D, -0.25D, 0.0D);
        Vec3 target = Vec3.atCenterOf(placed);
        for (int i = 0; i < 6; i++) {
            Vec3 p = nozzle.add(target.subtract(nozzle).scale(i / 6.0D));
            level.sendParticles(McSlimeParticles.GLOW.get(), p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
        level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), target.x, target.y, target.z, 6, 0.4, 0.4, 0.4, 0.0);
        return true;
    }

    /** A small burst at the nozzle when something is stored. */
    private static void storePoof(ServerLevel level, Player player, net.minecraft.core.particles.ParticleOptions particle, int count) {
        Vec3 n = player.getEyePosition().add(player.getLookAngle().scale(1.3D)).add(0.0D, -0.35D, 0.0D);
        level.sendParticles(particle, n.x, n.y, n.z, Math.max(2, count / 2), 0.06D, 0.06D, 0.06D, 0.03D);
    }

    public static void shootFromVacpack(ServerLevel level, Player player) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();

        // 1. Water Tank Spray Mode
        if (vac.isWaterSlotSelected()) {
            if (!vac.consumeWater(1)) {
                player.sendOverlayMessage(Component.translatable("message.mcslime.vacpack.water_empty", KeyHint.use()));
                return;
            }
            player.syncData(McSlimeAttachments.VACPACK_DATA);
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), com.pryuan.mcslime.registry.McSlimeSounds.VAC_WATER_SPLASH.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.85F, 1.05F + level.getRandom().nextFloat() * 0.1F);

            Vec3 sprayEnd = eye.add(look.scale(8.0D));
            com.pryuan.mcslime.mechanic.rising.RisingRoutes.jet(level, player, eye, look);
            for (int i = 1; i <= 16; i++) {          // dense spray cone of our own droplet clumps
                Vec3 p = eye.add(look.scale(0.8D + i * 0.45D)).add(0, -0.2D, 0);
                double spread = 0.06D + i * 0.025D;
                level.sendParticles(McSlimeParticles.WATER_SPRAY.get(), p.x, p.y, p.z, 5, spread, spread, spread, 0.03D);
                if (i % 3 == 0) {
                    Vec3 v = look.scale(0.35D);
                    level.sendParticles(McSlimeParticles.WATER_SPRAY.get(), p.x, p.y, p.z, 0, v.x, v.y + 0.05D, v.z, 1.0D);
                }
            }
            com.pryuan.mcslime.mechanic.corefight.CoreFight.spray(level, player instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null, eye, look);
            // 水柱沿途擊碎 Crystal 晶簇（含落點下方一格）
            for (int i = 1; i <= 16; i++) {
                Vec3 p = eye.add(look.scale(i * 0.5D));
                BlockPos bp = BlockPos.containing(p);
                if (com.pryuan.mcslime.block.CrystalSpikeBlock.shatter(level, bp)
                        | com.pryuan.mcslime.block.CrystalSpikeBlock.shatter(level, bp.below())) continue;
                if (com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager.tryWashTarrGrowth(
                        level, bp, player instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null)) continue;
                if (level.getBlockState(bp).isCollisionShapeFullBlock(level, bp)) break;
            }
            AABB hitBox = new AABB(eye, sprayEnd).inflate(1.5D);
            for (Entity entity : level.getEntities(player, hitBox, e -> e.isAlive() && !e.isSpectator())) {
                Vec3 toEntity = entity.position().add(0, entity.getBbHeight() * 0.5, 0).subtract(eye);
                double dist = toEntity.length();
                if (dist > 8.5D || (dist > 0.05D && toEntity.normalize().dot(look) < 0.45D)) {
                    continue;
                }
                if (entity instanceof TarrSlimeEntity tarr) {
                    tarr.splashWithWater();
                } else if (entity instanceof com.pryuan.mcslime.entity.slime.GordoSlimeEntity gordo) {
                    gordo.feedWater(player, 2);
                } else if (entity instanceof BaseSlimeEntity wet) {
                    wet.splashWithWater();
                }
                if (entity.isOnFire()) {
                    entity.clearFire();
                }
                double falloff = Math.max(0.45D, 1.0D - (dist / 12.0D));
                if (entity instanceof ItemEntity) {
                    entity.setDeltaMovement(entity.getDeltaMovement().add(look.x * 0.88D * falloff, 0.28D, look.z * 0.88D * falloff));
                } else {
                    entity.setDeltaMovement(entity.getDeltaMovement().add(look.x * 1.05D * falloff, 0.34D, look.z * 1.05D * falloff));
                    entity.needsSync = true;
                }
            }
            return;
        }

        // 2. Shoot one of whatever sits in the hotbar slot under the selected card (slots 6-9 are the Vacpack's)
        int hb = com.pryuan.mcslime.vacpack.VacHotbar.selectedHotbarIndex(player, vac);
        ItemStack src = player.getInventory().getItem(hb);
        if (src.isEmpty() || src.getItem() instanceof VacpackItem) {
            if (level.getGameTime() % 8 == 0) {
                level.playSound(null, eye.x, eye.y, eye.z,
                        com.pryuan.mcslime.registry.McSlimeSounds.VAC_EMPTYSHOT.get(),
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.55F, 1.0F);
            }
            return;
        }
        ItemStack one = src.split(1);
        player.getInventory().setChanged();
        String entry = com.pryuan.mcslime.vacpack.VacHotbar.entryOf(one);
        shootSpiral(level, player, eye, look);
        Vec3 spawnPos = eye.add(look.scale(1.15D));
        Vec3 velocity = look.scale(1.38D).add(0.0D, 0.14D, 0.0D);

        if (entry.startsWith("slime:")) {
            String[] parts = entry.split(":");
            SlimeSpecies species = SlimeSpecies.byId(parts[1]);
            boolean radiant = parts.length >= 3 && "radiant".equals(parts[2]);
            EntityType<BaseSlimeEntity> type = McSlimeEntities.getSlimeType(species);
            BaseSlimeEntity slime = type.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            if (slime != null) {
                slime.setSpecies(species);
                slime.setRadiant(radiant);
                slime.setPos(spawnPos.x, spawnPos.y - 0.2, spawnPos.z);
                slime.setDeltaMovement(velocity);
                slime.needsSync = true;
                level.addFreshEntity(slime);
                com.pryuan.mcslime.vacpack.ShotImpact.track(slime, null, player);
                com.pryuan.mcslime.mechanic.corefight.CoreFight.shot(level, player, slime, entry);
                player.playSound(com.pryuan.mcslime.registry.McSlimeSounds.SLIME_BOUNCE.get(), 0.75F, 1.05F);
            }
        } else if (entry.startsWith("chicken:")) {
            String variant = entry.substring("chicken:".length());
            EntityType<SRChickenEntity> type = McSlimeEntities.getChickenType(variant);
            SRChickenEntity chicken = type.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            if (chicken != null) {
                chicken.setVariant(variant);
                chicken.setRanch();
                chicken.setUnstableUntil(com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.expiryOf(one));
                chicken.setPos(spawnPos.x, spawnPos.y - 0.2, spawnPos.z);
                chicken.setDeltaMovement(velocity);
                chicken.needsSync = true;
                chicken.setPersistenceRequired();   // the player's own, as a slime: else the game removes it once they are far away
                level.addFreshEntity(chicken);
                com.pryuan.mcslime.vacpack.ShotImpact.track(chicken, com.pryuan.mcslime.registry.McSlimeSounds.VAC_HIT_CHICKEN::get, player);
                com.pryuan.mcslime.mechanic.corefight.CoreFight.shot(level, player, chicken, entry);
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), com.pryuan.mcslime.registry.McSlimeSounds.CHICKEN_FLAP.get(),
                        net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.2F);
            }
        } else if (entry.startsWith("item:")) {
            String itemIdStr = entry.substring("item:".length());
            // Check if aiming directly at an Interactive Refinery -> auto-deposit!
            BlockHitResult blockHit = level.clip(new ClipContext(eye, eye.add(look.scale(6.0D)),
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (blockHit.getType() == HitResult.Type.BLOCK
                    && level.getBlockEntity(blockHit.getBlockPos()) instanceof RefineryBlockEntity refinery) {
                // the plort flies into the refinery's opening, then counts as deposited
                Vec3 hole = blockHit.getLocation();
                com.pryuan.mcslime.vacpack.ShotDelivery.launch(level, spawnPos, hole, one, st -> {
                    refinery.depositMaterial(itemIdStr, st.getCount());
                    level.sendParticles(ParticleTypes.ENCHANT, hole.x, hole.y, hole.z, 10, 0.25, 0.25, 0.25, 0.05);
                    level.playSound(null, refinery.getBlockPos(), com.pryuan.mcslime.registry.McSlimeSounds.UI_SELL_CHIME.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 1.0F);
                });
                return;
            }
            if (blockHit.getType() == HitResult.Type.BLOCK
                    && level.getBlockState(blockHit.getBlockPos()).getBlock() instanceof com.pryuan.mcslime.block.PlortIntakeBlock
                    && itemIdStr.startsWith("mcslime:") && itemIdStr.endsWith("_plort")) {
                // shot into the market intake: flies into the hole on top, then sells
                BlockPos ip = blockHit.getBlockPos();
                Vec3 hole = new Vec3(ip.getX() + 0.5D, ip.getY() + 0.9D, ip.getZ() + 0.5D);
                SlimeSpecies sp = SlimeSpecies.byPlortId(itemIdStr.substring("mcslime:".length()));
                String nm = one.getHoverName().getString();
                com.pryuan.mcslime.vacpack.ShotDelivery.launch(level, spawnPos, hole, one, st -> {
                    if (sp != null) com.pryuan.mcslime.block.PlortIntakeBlock.sell(level, ip, player, sp, st.getCount(), nm);
                });
                return;
            }

            Identifier itemId = Identifier.parse(itemIdStr);
            Item item = BuiltInRegistries.ITEM.getValue(itemId);
            if (blockHit.getType() == HitResult.Type.BLOCK && item != null && shootIntoTarget(level, player, blockHit, spawnPos, one, item)) {
                return;
            }
            if (item instanceof SlimeToyItem toyItem) {
                SlimeToyEntity toy = McSlimeEntities.SLIME_TOY.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
                if (toy != null) {
                    toy.setToyId(toyItem.getToyId());
                    toy.setPos(spawnPos.x, spawnPos.y - 0.2, spawnPos.z);
                    toy.setDeltaMovement(velocity);
                    toy.needsSync = true;
                    level.addFreshEntity(toy);
                    String toyId = toyItem.getToyId();
                    com.pryuan.mcslime.vacpack.ShotImpact.track(toy, () -> com.pryuan.mcslime.registry.McSlimeSounds.toyHit(toyId), player);
                    return;
                }
            }
            if (item instanceof net.minecraft.world.item.BlockItem blockItem && !(item instanceof net.minecraft.world.item.SpawnEggItem)) {
                if (placeShotBlock(level, player, blockItem)) {
                    return;
                }
            }
            if (item != null) {
                ItemEntity dropped = new ItemEntity(level, spawnPos.x, spawnPos.y - 0.1, spawnPos.z, one);
                dropped.setDeltaMovement(velocity);
                dropped.setPickUpDelay(20);
                PlortDecay.loose(dropped);
                level.addFreshEntity(dropped);
                com.pryuan.mcslime.vacpack.ShotImpact.track(dropped, com.pryuan.mcslime.vacpack.ShotImpact.soundForItem(item), player);
                com.pryuan.mcslime.mechanic.corefight.CoreFight.shot(level, player, dropped, entry);
            }
        }
    }

    /**
     * Shot targets that take food: an Auto Feeder stores it, a Garden Dome plants it in its bed, and bare
     * Nutrient Soil / Farmland plants that tile. The item flies there first; if the target no longer takes
     * it on arrival (full, already planted), it drops on top instead of vanishing.
     */
    public static boolean shootIntoTarget(ServerLevel level, Player player, BlockHitResult hit, Vec3 from, ItemStack one, Item item) {
        BlockPos bp = hit.getBlockPos();
        java.util.function.Predicate<ItemStack> accept;
        if (level.getBlockEntity(bp) instanceof com.pryuan.mcslime.block.DynamicZoneBlockEntity dev
                && dev.getDeviceKind() == com.pryuan.mcslime.block.DynamicZoneBlockEntity.DeviceKind.AUTO_FEEDER
                && isSlimeFood(item)) {
            accept = st -> dev.insertFood(st.copy());
        } else if (level.getBlockState(bp).getBlock() instanceof com.pryuan.mcslime.block.GardenDomeBlock
                && com.pryuan.mcslime.block.GardenDomeBlock.resolvePlantBlock(item) != null) {
            accept = st -> com.pryuan.mcslime.block.GardenDomeBlock.plantShot(level, bp, item);
        } else if (hit.getDirection() == net.minecraft.core.Direction.UP && level.isEmptyBlock(bp.above())
                && com.pryuan.mcslime.block.GardenDomeBlock.resolvePlantBlock(item) instanceof com.pryuan.mcslime.block.SlimeCropBlock
                && (level.getBlockState(bp).getBlock() instanceof com.pryuan.mcslime.block.NutrientSoilBlock
                    || level.getBlockState(bp).is(net.minecraft.world.level.block.Blocks.FARMLAND))) {
            accept = st -> com.pryuan.mcslime.block.GardenDomeBlock.plantOnSoil(level, bp, item);
        } else {
            return false;
        }
        Vec3 to = Vec3.atCenterOf(bp).add(0, 0.55D, 0);
        com.pryuan.mcslime.vacpack.ShotDelivery.launch(level, from, to, one, st -> {
            if (accept.test(st)) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, to.x, to.y, to.z, 6, 0.3, 0.2, 0.3, 0.02);
            } else {
                ItemEntity drop = new ItemEntity(level, to.x, to.y + 0.3D, to.z, st);
                drop.setPickUpDelay(10);
                level.addFreshEntity(drop);
            }
        });
        return true;
    }

    /** Whatever the Auto Feeder itself would dispense (SR2 fruit, veggies, meat). */
    private static boolean isSlimeFood(Item item) {
        Identifier k = BuiltInRegistries.ITEM.getKey(item);
        return com.pryuan.mcslime.slime.SlimeFoodRegistry.getFoodCategory(k.getNamespace(), k.getPath()) != null;
    }

    /** Shooting: a corkscrew of air streaks wound around the shot's path; rapid shots climb in pitch. */
    private static void shootSpiral(ServerLevel level, Player player, Vec3 eye, Vec3 look) {
        com.pryuan.mcslime.vacpack.VacPitchChain.play(level, player, com.pryuan.mcslime.vacpack.VacPitchChain.Kind.SHOOT, com.pryuan.mcslime.registry.McSlimeSounds.VAC_SHOOT_POP.get(), 0.95F);
        Vec3 side = look.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(look).normalize();
        for (int i = 0; i < 24; i++) {
            double t = 0.9D + i * 0.20D;
            double ang = i * 0.9D;
            double rad = 0.12D + i * 0.014D;
            Vec3 p = eye.add(look.scale(t)).add(0, -0.2D, 0).add(side.scale(Math.cos(ang) * rad)).add(up.scale(Math.sin(ang) * rad));
            Vec3 d = look.scale(1.25D).add(side.scale(Math.cos(ang + 1.2D) * 0.30D)).add(up.scale(Math.sin(ang + 1.2D) * 0.30D));
            level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), p.x, p.y, p.z, 0, d.x, d.y, d.z, 1.0D);
        }
    }

    /** Jetpack thrust (Refinery upgrade): server FX/sound + fall-damage protection (24-block climb cap enforced on client). */
    public static void tickJetpack(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        if (!vac.hasJetpack() || player.onGround() || player.isInWater()) return;
        player.resetFallDistance();
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.15, player.getZ(), 2, 0.2, 0.05, 0.2, 0.02);
        level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.1, player.getZ(), 1, 0.12, 0.02, 0.12, 0.01);
        // Jetpack start/loop/end/warning audio is handled seamlessly on the client by VacpackEquipClient.
    }

    /** Pulse Wave (Refinery upgrade, default key G): radial shockwave knocking back nearby slimes/mobs. */
    public static void triggerPulseWave(ServerLevel level, net.minecraft.server.level.ServerPlayer player) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        if (!vac.hasPulseWave()) {
            player.sendOverlayMessage(Component.translatable("message.mcslime.vacpack.need_pulse"));
            return;
        }
        long now = level.getGameTime();
        long readyAt = PULSE_COOLDOWN.getOrDefault(player.getUUID(), 0L);
        if (now < readyAt && !player.getAbilities().instabuild) {
            return;
        }
        PULSE_COOLDOWN.put(player.getUUID(), now + 50L);

        Vec3 center = player.position().add(0.0D, 0.8D, 0.0D);
        level.sendParticles(com.pryuan.mcslime.registry.McSlimeParticles.SHOCKWAVE.get(),
                center.x, center.y, center.z, 12, 0.8D, 0.25D, 0.8D, 0.15D);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 18, 1.4D, 0.4D, 1.4D, 0.08D);
        level.playSound(null, center.x, center.y, center.z,
                com.pryuan.mcslime.registry.McSlimeSounds.VAC_PULSE_WAVE.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.0F);
        level.playSound(null, center.x, center.y, center.z,
                SoundEvents.WIND_CHARGE_BURST.value(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.85F, 1.05F);

        AABB box = player.getBoundingBox().inflate(6.5D);
        for (Entity e : level.getEntities(player, box, ent -> ent.isAlive() && !ent.isSpectator())) {
            Vec3 away = e.position().subtract(player.position());
            double dist = away.length();
            if (dist > 6.5D) continue;
            Vec3 dir = dist > 0.05D ? away.scale(1.0D / dist) : new Vec3(1.0D, 0.0D, 0.0D);
            double strength = (e instanceof ItemEntity ? 0.85D : 1.35D) * Math.max(0.45D, 1.0D - dist / 8.0D);
            e.setDeltaMovement(dir.x * strength, 0.42D, dir.z * strength);
            e.needsSync = true;
            if (e instanceof BaseSlimeEntity slime) {
                slime.calmDown(12);
            }
        }
    }

    public static void unlockSlimepedia(Player player, String entryId) {
        var data = player.getData(McSlimeAttachments.SLIMEPEDIA_DATA);
        if (data.unlock(entryId)) {
            player.syncData(McSlimeAttachments.SLIMEPEDIA_DATA);
        }
    }
}
