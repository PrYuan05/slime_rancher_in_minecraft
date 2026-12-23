package com.pryuan.mcslime.mechanic.disruption;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.vacpack.VacHotbar;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Turning Unstable Plorts into Prisma Plorts (user 2026-12-23, as SR2): a Stabilizing Gate always gives one per plort,
 * an unstable portal sometimes two. Shared by {@code StabilizingGateBlock} and {@code UnstablePortalBlock}.
 */
public final class PrismaStabilizing {
    /** Chance of a second Prisma Plort per plort in an unstable portal. The wiki gives no number: a provisional one. */
    public static final float PORTAL_DOUBLE_CHANCE = 0.25F;

    private PrismaStabilizing() {}

    /** Any plort with the unstable mark (or the old Unstable Prisma Matter item). */
    public static boolean isUnstablePlort(ItemStack stack) {
        if (stack.is(McSlimeItems.UNSTABLE_PRISMA_MATTER.get())) return true;
        if (!PrismaDisruptionManager.isUnstable(stack)) return false;
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return McSlimeMod.MODID.equals(id.getNamespace()) && id.getPath().endsWith("_plort");
    }

    /** Prisma Plorts given for {@code plorts} Unstable Plorts. */
    public static int prismaFor(int plorts, float doubleChance, RandomSource random) {
        int n = plorts;
        if (doubleChance > 0F) for (int i = 0; i < plorts; i++) if (random.nextFloat() < doubleChance) n++;
        return n;
    }

    /** A drop passing through: plorts become Prisma Plorts, any other unstable thing just turns ordinary. */
    public static boolean stabilize(ServerLevel level, ItemEntity drop, float doubleChance) {
        ItemStack stack = drop.getItem();
        if (isUnstablePlort(stack)) {
            int n = prismaFor(stack.getCount(), doubleChance, level.getRandom());
            int max = McSlimeItems.PRISMA_PLORT.get().getDefaultMaxStackSize();
            drop.setItem(new ItemStack(McSlimeItems.PRISMA_PLORT.get(), Math.min(n, max)));
            for (int left = n - max; left > 0; left -= max) {
                ItemEntity more = new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(),
                        new ItemStack(McSlimeItems.PRISMA_PLORT.get(), Math.min(left, max)));
                more.setDeltaMovement(drop.getDeltaMovement());
                level.addFreshEntity(more);
            }
        } else if (PrismaDisruptionManager.isUnstable(stack)) {
            ItemStack copy = stack.copy();
            PrismaDisruptionManager.clearUnstable(copy);
            drop.setItem(copy);
        } else {
            return false;
        }
        effects(level, drop);
        return true;
    }

    /** A player crossing: every Unstable Plort they carry is converted at once; what doesn't fit pops out. */
    public static boolean stabilize(ServerLevel level, Player player, float doubleChance) {
        Inventory inv = player.getInventory();
        int plorts = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!isUnstablePlort(s)) continue;
            plorts += s.getCount();
            inv.setItem(i, ItemStack.EMPTY);
        }
        if (plorts == 0) return false;
        int left = prismaFor(plorts, doubleChance, level.getRandom());
        left -= VacHotbar.tryInsert(player, "item:" + BuiltInRegistries.ITEM.getKey(McSlimeItems.PRISMA_PLORT.get()), left);
        int max = McSlimeItems.PRISMA_PLORT.get().getDefaultMaxStackSize();
        while (left > 0) {
            int n = Math.min(left, max);
            left -= n;
            ItemStack rest = new ItemStack(McSlimeItems.PRISMA_PLORT.get(), n);
            if (!inv.add(rest) && !rest.isEmpty()) {   // an entity of our own: popResource gives nothing when block drops are off
                level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5D, player.getZ(), rest));
            }
        }
        inv.setChanged();
        effects(level, player);
        return true;
    }

    private static void effects(ServerLevel level, Entity at) {
        level.playSound(null, at.blockPosition(), McSlimeSounds.STABILIZING_GATE_STABILIZE.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
        level.sendParticles(ParticleTypes.END_ROD, at.getX(), at.getY() + 0.3, at.getZ(), 14, 0.25, 0.25, 0.25, 0.05);
    }
}
