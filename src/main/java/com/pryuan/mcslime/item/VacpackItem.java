package com.pryuan.mcslime.item;

import com.pryuan.mcslime.block.HangingFruitBlock;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.entity.toy.SlimeToyEntity;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeEntities;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
    public VacpackItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel serverLevel) {
            boolean equipped = player.getData(McSlimeAttachments.VACPACK_DATA).isEquipped();
            if (player.isShiftKeyDown() && equipped) {
                // equipped: left click shoots, so Shift + hold right click sucks up the aimed block
                vacuumPulse(serverLevel, player, true);
            } else if (player.isShiftKeyDown()) {
                shootFromVacpack(serverLevel, player);
            } else {
                vacuumPulse(serverLevel, player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    public static void vacuumPulse(ServerLevel level, Player player) {
        vacuumPulse(level, player, false);
    }

    /** @param mineBlocks Shift + suction: tear the aimed block loose into the Vacpack (never during normal vacuuming). */
    public static void vacuumPulse(ServerLevel level, Player player, boolean mineBlocks) {
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 coneEnd = eye.add(look.scale(7.0D));

        // Suction vortex: our own air-streak particles that spiral in around the nozzle line
        Vec3 nozzle = eye.add(look.scale(0.7D)).add(0.0D, -0.25D, 0.0D);
        for (int i = 0; i < 7; i++) {
            double along = 2.0D + level.getRandom().nextDouble() * 4.5D;
            double spread = 0.3D + along * 0.25D;
            Vec3 p = eye.add(look.scale(along)).add((level.getRandom().nextDouble() - 0.5D) * spread,
                    (level.getRandom().nextDouble() - 0.5D) * spread, (level.getRandom().nextDouble() - 0.5D) * spread);
            Vec3 d = nozzle.subtract(p);
            // count 0: (dx, dy, dz) * speed arrives as the particle's "velocity" = displacement to the nozzle
            level.sendParticles(McSlimeParticles.VAC_SWIRL.get(), p.x, p.y, p.z, 0, d.x, d.y, d.z, 1.0D);
        }

        // 1. Check Water Tank refill if looking at water
        BlockHitResult fluidHit = level.clip(new ClipContext(eye, coneEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (fluidHit.getType() == HitResult.Type.BLOCK && vac.hasWaterTank()) {
            BlockState hitState = level.getBlockState(fluidHit.getBlockPos());
            if (hitState.is(Blocks.WATER) || !hitState.getFluidState().isEmpty()) {
                int added = vac.fillWater(5);
                if (added > 0) {
                    player.syncData(McSlimeAttachments.VACPACK_DATA);
                    player.playSound(SoundEvents.BUCKET_FILL, 0.7F, 1.3F);
                    return;
                }
            }
        }

        // 2. Harvest ripe hanging fruits right off fruit trees!
        BlockHitResult blockHit = level.clip(new ClipContext(eye, coneEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof HangingFruitBlock fruitBlock && fruitBlock.isRipe(state)) {
                Item fruitItem = fruitBlock.getFruitItem();
                String entryId = "item:" + BuiltInRegistries.ITEM.getKey(fruitItem);
                if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, entryId, 1) > 0) {
                    level.setBlock(pos, state.setValue(HangingFruitBlock.AGE, 0), 3);
                    player.syncData(McSlimeAttachments.VACPACK_DATA);
                    player.playSound(SoundEvents.ITEM_PICKUP, 0.8F, 1.4F);
                    return;
                }
            }
        }

        // 3. Pull entities in front cone
        AABB searchBox = new AABB(eye, coneEnd).inflate(2.2D);
        List<Entity> targets = level.getEntities(player, searchBox, e -> e.isAlive() && !e.isSpectator());
        boolean changed = false;
        boolean pulledAny = false;

        for (Entity entity : targets) {
            Vec3 toEntity = entity.position().add(0, entity.getBbHeight() * 0.5, 0).subtract(eye);
            double dist = toEntity.length();
            if (dist > 7.5D) continue;
            if (toEntity.normalize().dot(look) < 0.45D) continue;

            // Oversized Largos & Toys get held/pulled toward the nozzle rather than stored inside
            if (entity instanceof LargoSlimeEntity largo) {
                largo.onVacuumPulled();
                Vec3 holdPoint = eye.add(look.scale(2.5D));
                Vec3 pull = holdPoint.subtract(entity.position()).scale(0.35D);
                entity.setDeltaMovement(pull);
                continue;
            }
            if (entity instanceof SlimeToyEntity) {
                Vec3 holdPoint = eye.add(look.scale(2.5D));
                Vec3 pull = holdPoint.subtract(entity.position()).scale(0.35D);
                entity.setDeltaMovement(pull);
                continue;
            }

            // Pull closer first; mark it so clients draw it shrinking / stretching / spinning into the nozzle
            if (entity instanceof BaseSlimeEntity pulledSlime) {
                pulledSlime.onVacuumPulled();
                pulledSlime.markVacPulled(player);
            } else if (entity instanceof SRChickenEntity pulledChicken) {
                pulledChicken.markVacPulled(player);
                if (level.getRandom().nextInt(3) == 0) {   // a loose feather now and then
                    level.sendParticles(McSlimeParticles.FEATHER.get(),
                            entity.getX(), entity.getY() + 0.4D, entity.getZ(), 1, 0.15D, 0.15D, 0.15D, 0.02D);
                }
            } else if (entity instanceof ItemEntity pulledItem) {
                // being sucked into the Vacpack: the player must not grab it into the normal inventory on the way
                pulledItem.setPickUpDelay(10);
                // plorts / fruit leave a short sparkle trail of their own bits
                level.sendParticles(McSlimeParticles.GLOW.get(),
                        entity.getX(), entity.getY() + 0.15D, entity.getZ(), 1, 0.05D, 0.05D, 0.05D, 0.01D);
            }
            Vec3 pull = eye.add(look.scale(1.2D)).subtract(entity.position()).normalize().scale(0.45D);
            entity.setDeltaMovement(pull);
            pulledAny = true;

            if (dist <= 2.4D) {
                if (entity instanceof BaseSlimeEntity slime) {
                    String key = "slime:" + slime.getSpecies().getId() + (slime.isRadiant() ? ":radiant" : "");
                    if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, key, 1) > 0) {
                        unlockSlimepedia(player, "slime_" + slime.getSpecies().getId());
                        if (slime.isRadiant()) unlockSlimepedia(player, "slime_radiant");
                        slime.discard();
                        storePoof(level, player, net.minecraft.core.particles.ColorParticleOption.create(McSlimeParticles.GOO.get(), slime.getSpecies().getOuterColor()), 6);
                        changed = true;
                        player.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.8F, 1.5F);
                    }
                } else if (entity instanceof SRChickenEntity chicken) {
                    String key = "chicken:" + chicken.getVariant();
                    if (com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, key, 1) > 0) {
                        chicken.discard();
                        storePoof(level, player, McSlimeParticles.FEATHER.get(), 6);
                        changed = true;
                        player.playSound(SoundEvents.CHICKEN_EGG, 0.7F, 1.4F);
                    }
                } else if (entity instanceof ItemEntity itemEntity) {
                    ItemStack stack = itemEntity.getItem();
                    Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    String key = "item:" + itemId;
                    int inserted = com.pryuan.mcslime.vacpack.VacHotbar.tryInsert(player, key, stack.getCount());
                    if (inserted > 0) {
                        storePoof(level, player, McSlimeParticles.GLOW.get(), 5);
                        stack.shrink(inserted);
                        if (stack.isEmpty()) itemEntity.discard();
                        changed = true;
                        player.playSound(SoundEvents.ITEM_PICKUP, 0.7F, 1.3F);
                    }
                }
            }
        }

        // 4. Shift + suction with nothing to pull: slowly tear the aimed block loose and store it (shooting puts it back)
        if (mineBlocks && !pulledAny) {
            if (suckBlock(level, player, vac, blockHit)) changed = true;
        } else {
            MINING.remove(player.getUUID());
        }

        if (changed) {
            player.syncData(McSlimeAttachments.VACPACK_DATA);
        }
    }

    private record MiningState(BlockPos pos, float progress) {}
    private static final java.util.Map<java.util.UUID, MiningState> MINING = new java.util.HashMap<>();

    /**
     * Block suction: each pulse adds progress (about as fast as a stone pickaxe); when the block comes loose it
     * goes into the Vacpack as its item. Skips unbreakable blocks, blocks with contents (chests, machines),
     * fluids, and anything the Vacpack has no room for.
     */
    private static boolean suckBlock(ServerLevel level, Player player, VacpackInventoryModel vac, BlockHitResult hit) {
        if (hit.getType() != HitResult.Type.BLOCK || hit.getLocation().distanceTo(player.getEyePosition()) > 5.5D) {
            MINING.remove(player.getUUID());
            return false;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        Item item = state.getBlock().asItem();
        if (state.isAir() || hardness < 0 || level.getBlockEntity(pos) != null || item == net.minecraft.world.item.Items.AIR
                || !player.mayBuild() || !level.mayInteract(player, pos)) {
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
            player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.6F, 0.9F);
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
        player.sendOverlayMessage(Component.translatable("message.mcslime.vacpack.equipped"));
        player.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.7F, 1.2F);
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
                player.sendOverlayMessage(Component.literal("Water Tank empty! Aim at water and right-click to refill."));
                return;
            }
            player.syncData(McSlimeAttachments.VACPACK_DATA);
            player.playSound(SoundEvents.PLAYER_SPLASH, 0.8F, 1.3F);

            Vec3 sprayEnd = eye.add(look.scale(8.0D));
            for (int i = 1; i <= 8; i++) {
                Vec3 p = eye.add(look.scale(i * 0.9D));
                level.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 4, 0.15, 0.15, 0.15, 0.04);
            }
            AABB hitBox = new AABB(eye, sprayEnd).inflate(1.2D);
            for (TarrSlimeEntity tarr : level.getEntitiesOfClass(TarrSlimeEntity.class, hitBox)) {
                tarr.splashWithWater();
            }
            return;
        }

        // 2. Shoot one of whatever sits in the hotbar slot under the selected card (slots 6-9 are the Vacpack's)
        int hb = com.pryuan.mcslime.vacpack.VacHotbar.selectedHotbarIndex(player, vac);
        ItemStack src = player.getInventory().getItem(hb);
        if (src.isEmpty() || src.getItem() instanceof VacpackItem) {
            return;
        }
        ItemStack one = src.split(1);
        player.getInventory().setChanged();
        String entry = com.pryuan.mcslime.vacpack.VacHotbar.entryOf(one);
        Vec3 spawnPos = eye.add(look.scale(1.15D));
        Vec3 velocity = look.scale(0.85D);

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
                level.addFreshEntity(slime);
                player.playSound(SoundEvents.SLIME_JUMP, 0.8F, 1.3F);
            }
        } else if (entry.startsWith("chicken:")) {
            String variant = entry.substring("chicken:".length());
            EntityType<SRChickenEntity> type = McSlimeEntities.getChickenType(variant);
            SRChickenEntity chicken = type.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            if (chicken != null) {
                chicken.setVariant(variant);
                chicken.setPos(spawnPos.x, spawnPos.y - 0.2, spawnPos.z);
                chicken.setDeltaMovement(velocity);
                level.addFreshEntity(chicken);
                player.playSound(SoundEvents.CHICKEN_EGG, 0.8F, 1.2F);
            }
        } else if (entry.startsWith("item:")) {
            String itemIdStr = entry.substring("item:".length());
            // Check if aiming directly at an Interactive Refinery -> auto-deposit!
            BlockHitResult blockHit = level.clip(new ClipContext(eye, eye.add(look.scale(6.0D)),
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (blockHit.getType() == HitResult.Type.BLOCK
                    && level.getBlockEntity(blockHit.getBlockPos()) instanceof RefineryBlockEntity refinery) {
                refinery.depositMaterial(itemIdStr, 1);
                level.sendParticles(ParticleTypes.ENCHANT,
                        blockHit.getBlockPos().getX() + 0.5,
                        blockHit.getBlockPos().getY() + 1.1,
                        blockHit.getBlockPos().getZ() + 0.5,
                        8, 0.3, 0.3, 0.3, 0.05);
                player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F, 1.5F);
                return;
            }

            Identifier itemId = Identifier.parse(itemIdStr);
            Item item = BuiltInRegistries.ITEM.getValue(itemId);
            if (item instanceof net.minecraft.world.item.BlockItem blockItem && !(item instanceof net.minecraft.world.item.SpawnEggItem)) {
                if (placeShotBlock(level, player, blockItem)) {
                    player.playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.6F, 1.6F);
                    return;
                }
            }
            if (item != null) {
                ItemEntity dropped = new ItemEntity(level, spawnPos.x, spawnPos.y - 0.1, spawnPos.z, one);
                dropped.setDeltaMovement(velocity);
                dropped.setPickUpDelay(20);
                level.addFreshEntity(dropped);
                player.playSound(SoundEvents.SNOWBALL_THROW, 0.7F, 1.2F);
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
