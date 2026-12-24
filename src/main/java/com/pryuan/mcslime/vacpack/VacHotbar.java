package com.pryuan.mcslime.vacpack;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.entity.chicken.SRChickenEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/**
 * Vacpack storage lives in the vanilla hotbar (design "A"): hotbar slots 6-9 (indices 5-8) are the Vacpack
 * slots. Vacuumed slimes / chickens become <b>marked</b> spawn eggs (custom data {@code mcslime_vac}); they may
 * only sit in slots 6-9 and can't be picked up with the mouse (number keys still swap them). Other vacuumed
 * things are ordinary item stacks put into slots 6-9.
 *
 * Entry ids (as used by the old Vacpack code): {@code slime:<species>[:radiant]}, {@code chicken:<variant>},
 * {@code item:<item id>}.
 */
public final class VacHotbar {
    public static final int FIRST = 5, LAST = 8;          // hotbar indices of slots 6-9
    private static final String MARK = "mcslime_vac";

    public static int firstVacSlot(VacpackInventoryModel vac) {
        return Math.max(3, FIRST - vac.getExtraTankLevel());
    }

    public static boolean isVacSlot(int hotbarIndex) {
        return hotbarIndex >= FIRST && hotbarIndex <= LAST;
    }

    public static boolean isVacSlot(int hotbarIndex, VacpackInventoryModel vac) {
        return hotbarIndex >= firstVacSlot(vac) && hotbarIndex <= LAST;
    }

    /**
     * Hotbar index shown on card {@code card} (0..activeSlotCount-1): page 0 = slots [firstVacSlot..8];
     * page 1 = the remaining hotbar slots not holding the Vacpack itself.
     */
    public static int hotbarIndex(Player player, VacpackInventoryModel vac, int card) {
        int first = firstVacSlot(vac);
        if (vac.getPage() == 0) return Math.min(LAST, first + card);
        Inventory inv = player.getInventory();
        int n = 0;
        for (int i = 0; i < first; i++) {
            if (inv.getItem(i).getItem() instanceof com.pryuan.mcslime.item.VacpackItem && i == inv.getSelectedSlot()) continue;
            if (n++ == card) return i;
        }
        return Math.min(LAST, card);
    }

    public static int selectedHotbarIndex(Player player, VacpackInventoryModel vac) {
        return hotbarIndex(player, vac, Math.min(vac.getActiveSlotCount() - 1, vac.getSelectedSlot()));
    }

    // ------------------------------------------------------------------ entry <-> stack
    public static boolean isMarked(ItemStack st) {
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().getBooleanOr(MARK, false);
    }

    /** A stored animal (slime / chicken): locked to slots 6-9. */
    public static boolean isLocked(ItemStack st) {
        return !st.isEmpty() && isMarked(st);
    }

    public static ItemStack toStack(String entry, int count) {
        Item item = null;
        boolean radiant = false;
        if (entry.startsWith("slime:")) {
            String[] p = entry.split(":");
            item = BuiltInRegistries.ITEM.getValue(McSlimeMod.id(p[1] + "_slime_spawn_egg"));
            radiant = p.length >= 3 && "radiant".equals(p[2]);
        } else if (entry.startsWith("chicken:")) {
            item = McSlimeItems.getChickenSpawnEgg(entry.substring(8));
        } else if (entry.startsWith("item:")) {
            Identifier id = Identifier.tryParse(entry.substring(5));
            item = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
            return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
        }
        if (item == null || item == net.minecraft.world.item.Items.AIR) return ItemStack.EMPTY;
        ItemStack st = new ItemStack(item, count);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(MARK, true);
        if (radiant) tag.putBoolean("radiant", true);
        st.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (radiant) st.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return st;
    }

    /** Entry id of a stack (marked eggs back to slime / chicken entries, anything else = item entry). */
    public static String entryOf(ItemStack st) {
        if (st.isEmpty()) return null;
        String path = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
        if (isMarked(st)) {
            if (path.endsWith("_slime_spawn_egg")) {
                boolean radiant = st.get(DataComponents.CUSTOM_DATA).copyTag().getBooleanOr("radiant", false);
                return "slime:" + path.substring(0, path.length() - "_slime_spawn_egg".length()) + (radiant ? ":radiant" : "");
            }
            if (path.endsWith("_spawn_egg")) return "chicken:" + path.substring(0, path.length() - "_spawn_egg".length());
        }
        return "item:" + BuiltInRegistries.ITEM.getKey(st.getItem());
    }

    // ------------------------------------------------------------------ insert
    private static int cap(Player player, ItemStack proto) {
        return Math.min(99, player.getData(McSlimeAttachments.VACPACK_DATA).getSlotCapacity());
    }

    private static void applyCap(ItemStack stack, int c) {
        if (stack.isEmpty() || stack.getItem().getDefaultMaxStackSize() <= 1) return;
        if (c > stack.getMaxStackSize()) {
            stack.set(DataComponents.MAX_STACK_SIZE, c);
        }
    }

    /** Refreshes MAX_STACK_SIZE on existing stacks in slots 6-9 after Tank Booster upgrades. */
    public static void refreshSlotCaps(Player player) {
        int c = Math.min(99, player.getData(McSlimeAttachments.VACPACK_DATA).getSlotCapacity());
        Inventory inv = player.getInventory();
        boolean changed = false;
        for (int i = FIRST; i <= LAST; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.getItem().getDefaultMaxStackSize() > 1 && c > s.getMaxStackSize()) {
                s.set(DataComponents.MAX_STACK_SIZE, c);
                changed = true;
            }
        }
        if (changed) inv.setChanged();
    }

    /** {@code expiry}: the unstable mark of what goes in, or null. Unstable and ordinary things never share a slot. */
    private static boolean sameKind(ItemStack in, String entry, @Nullable Long expiry) {
        return entry.equals(entryOf(in)) && PrismaDisruptionManager.isUnstable(in) == (expiry != null);
    }

    public static boolean canInsert(Player player, String entry) {
        return canInsert(player, entry, null);
    }

    public static boolean canInsert(Player player, String entry, @Nullable Long expiry) {
        ItemStack proto = toStack(entry, 1);
        if (proto.isEmpty()) return false;
        int c = cap(player, proto);
        Inventory inv = player.getInventory();
        for (int i = FIRST; i <= LAST; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) return true;
            if (sameKind(s, entry, expiry) && s.getCount() < c) return true;
        }
        return false;
    }

    /** Put up to {@code n} of {@code entry} into slots 6-9 (matching stack first, then an empty slot). */
    public static int tryInsert(Player player, String entry, int n) {
        return tryInsert(player, entry, n, null);
    }

    /**
     * Same, keeping the unstable mark ({@code expiry}, or null). Unstable things share a slot; the slot's time left is
     * the average of what is in it, so topping it up neither saves nor wastes time.
     */
    public static int tryInsert(Player player, String entry, int n, @Nullable Long expiry) {
        ItemStack proto = toStack(entry, 1);
        if (proto.isEmpty() || n <= 0) return 0;
        Inventory inv = player.getInventory();
        int c = cap(player, proto), left = n;
        for (int i = FIRST; i <= LAST && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && sameKind(s, entry, expiry) && s.getCount() < c) {
                applyCap(s, c);
                int add = Math.min(left, c - s.getCount());
                if (expiry != null) {
                    long old = PrismaDisruptionManager.expiryOf(s);
                    PrismaDisruptionManager.setExpiry(s, (old * s.getCount() + expiry * add) / (s.getCount() + add));
                }
                s.grow(add);
                left -= add;
            }
        }
        for (int i = FIRST; i <= LAST && left > 0; i++) {
            if (inv.getItem(i).isEmpty()) {
                int add = Math.min(left, c);
                ItemStack st = toStack(entry, add);
                if (expiry != null) PrismaDisruptionManager.setExpiry(st, expiry);
                applyCap(st, c);
                inv.setItem(i, st);
                left -= add;
            }
        }
        if (left != n) inv.setChanged();
        return n - left;
    }

    // ------------------------------------------------------------------ release
    /** Spawn a stored animal back into the world (used when it can't stay in slots 6-9, or is dropped). */
    public static void release(ServerLevel level, Vec3 at, ItemStack stack) {
        release(level, at, stack, Vec3.ZERO);
    }

    public static void release(ServerLevel level, Vec3 at, ItemStack stack, Vec3 motion) {
        String entry = entryOf(stack);
        for (int k = 0; k < stack.getCount(); k++) {
            if (entry.startsWith("slime:")) {
                String[] p = entry.split(":");
                BaseSlimeEntity s = McSlimeEntities.getSlimeType(SlimeSpecies.byId(p[1])).create(level, EntitySpawnReason.SPAWN_ITEM_USE);
                if (s == null) continue;
                s.setSpecies(SlimeSpecies.byId(p[1]));
                s.setRadiant(p.length >= 3);
                s.setPos(at.x, at.y, at.z);
                s.setDeltaMovement(motion);
                level.addFreshEntity(s);
            } else if (entry.startsWith("chicken:")) {
                String v = entry.substring(8);
                SRChickenEntity c = McSlimeEntities.getChickenType(v).create(level, EntitySpawnReason.SPAWN_ITEM_USE);
                if (c == null) continue;
                c.setVariant(v);
                c.setRanch();
                c.setPos(at.x, at.y, at.z);
                c.setDeltaMovement(motion);
                c.setUnstableUntil(PrismaDisruptionManager.expiryOf(stack));
                level.addFreshEntity(c);
            }
        }
    }

    /**
     * Server tick: stored animals outside slots 6-9 (shift-click, creative inventory...) go back into a free
     * slot 6-9, or hop out into the world if there's no room. Also moves an old-style Vacpack's contents
     * (attachment slots) into the hotbar once.
     */
    public static void enforce(net.minecraft.server.level.ServerPlayer player) {
        Inventory inv = player.getInventory();
        boolean changed = false;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (isVacSlot(i)) continue;
            ItemStack s = inv.getItem(i);
            if (!isLocked(s)) continue;
            String entry = entryOf(s);
            int moved = tryInsert(player, entry, s.getCount(), PrismaDisruptionManager.expiryOf(s));
            ItemStack rest = s.copyWithCount(s.getCount() - moved);
            inv.setItem(i, ItemStack.EMPTY);
            if (!rest.isEmpty()) release(player.level(), player.position(), rest);
            changed = true;
        }
        VacpackInventoryModel vac = player.getData(McSlimeAttachments.VACPACK_DATA);
        for (VacpackInventoryModel.VacSlot old : vac.getSlots()) {
            if (old.isEmpty()) continue;
            int moved = tryInsert(player, old.entryId, old.count);
            int rest = old.count - moved;
            if (rest > 0) {
                ItemStack st = toStack(old.entryId, rest);
                if (isLocked(st)) release(player.level(), player.position(), st);
                else player.level().addFreshEntity(new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), st));
            }
            old.clear();
            changed = true;
        }
        if (changed) {
            inv.setChanged();
            player.syncData(McSlimeAttachments.VACPACK_DATA);
        }
    }

    private VacHotbar() {}
}
