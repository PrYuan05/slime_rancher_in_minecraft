package com.pryuan.mcslime.block;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeDiet;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class IncineratorBlockEntity extends BlockEntity {
    /** Ash made from one chicken (SR2 chickens burn into more ash than a single crop). */
    public static final int ASH_PER_CHICKEN = 2;

    public IncineratorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.INCINERATOR.get(), pos, state);
    }

    /** Ash produced by burning one of this item: 1 for SR2 fruit/veggies/meat, 0 for plorts, -1 = won't burn. */
    public static int ashFor(ItemStack stack) {
        if (stack.isEmpty()) return -1;
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!McSlimeMod.MODID.equals(key.getNamespace())) return -1;
        if (key.getPath().endsWith("_plort")) return 0;
        SlimeDiet cat = SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath());
        if (cat == SlimeDiet.FRUIT || cat == SlimeDiet.VEGGIE || cat == SlimeDiet.MEAT) return 1;
        return -1;
    }

    public static void serverTick(ServerLevel level, BlockPos pos) {
        if ((level.getGameTime() + pos.asLong()) % 5 != 0) return;
        burnContents(level, pos);
        var zone = com.pryuan.mcslime.ranch.CorralZoneSavedData.incineratorZoneAt(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (zone != null) com.pryuan.mcslime.ranch.IncineratorSpace.tick(level, pos, zone);
    }

    /** Burns everything burnable sitting in the bowl right now. */
    public static void burnContents(ServerLevel level, BlockPos pos) {
        // anything touching the column (body + flame tube, ~3 blocks tall)
        AABB inside = new AABB(pos.getX() - 0.05, pos.getY() + 0.2, pos.getZ() - 0.05,
                pos.getX() + 1.05, pos.getY() + 3.0, pos.getZ() + 1.05);
        int ash = 0;
        boolean burned = false;
        for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, inside)) {
            int per = ashFor(it.getItem());
            if (per < 0) continue;
            ash += per * it.getItem().getCount();
            it.discard();
            burned = true;
        }
        for (SRChickenEntity c : level.getEntitiesOfClass(SRChickenEntity.class, inside)) {
            ash += ASH_PER_CHICKEN;
            c.discard();
            burned = true;
        }
        if (burned) {
            burnEffects(level, pos);
            if (ash > 0) outputAsh(level, pos, ash);
        }
    }

    public static void burnEffects(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.7F, 1.2F);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, 12, 0.25, 0.2, 0.25, 0.03);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 3.0, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.02);
    }

    /** Pours ash into the nearest Ash Trough beside (or below) the incinerator; leftovers pop out on top. */
    public static void outputAsh(ServerLevel level, BlockPos pos, int amount) {
        for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN}) {
            if (amount <= 0) break;
            for (BlockPos p : new BlockPos[]{pos.relative(d), pos.relative(d).below()}) {
                if (amount > 0 && level.getBlockEntity(p) instanceof AshTroughBlockEntity trough) {
                    amount -= trough.addAsh(amount);
                    level.sendParticles(ParticleTypes.ASH, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 12, 0.3, 0.1, 0.3, 0.0);
                }
            }
        }
        while (amount > 0) {
            int n = Math.min(64, amount);
            amount -= n;
            double ang = level.getRandom().nextDouble() * Math.PI * 2;
            ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5 + Math.cos(ang) * 0.9, pos.getY() + 0.4,
                    pos.getZ() + 0.5 + Math.sin(ang) * 0.9, new ItemStack(McSlimeItems.ASH.get(), n));
            drop.setDeltaMovement(Math.cos(ang) * 0.12, 0.2, Math.sin(ang) * 0.12);
            drop.setPickUpDelay(10);
            level.addFreshEntity(drop);
        }
    }
}
