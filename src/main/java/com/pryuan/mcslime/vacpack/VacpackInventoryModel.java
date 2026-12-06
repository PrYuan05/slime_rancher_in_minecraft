package com.pryuan.mcslime.vacpack;

import java.util.Arrays;

/**
 * Pure domain model for the Vacpack's 4 independent vacuum slots + 1 dedicated water tank slot.
 * Each slot holds only one type of stored entry (item or captured slime species id) up to the current tank capacity.
 */
public class VacpackInventoryModel {
    public static final int VAC_SLOT_COUNT = 4;
    public static final int WATER_SLOT_INDEX = 4;
    public static final int TOTAL_SLOTS = 5;

    public static class VacSlot {
        public String entryId = ""; // e.g. "item:mcslime:pink_plort" or "slime:pink" or "slime:pink:radiant"
        public int count = 0;

        public boolean isEmpty() {
            return count <= 0 || entryId == null || entryId.isEmpty();
        }

        public void clear() {
            entryId = "";
            count = 0;
        }
    }

    private final VacSlot[] slots = new VacSlot[VAC_SLOT_COUNT];
    private int waterAmount = 0;
    private int selectedSlot = 0;

    // Upgrade progression
    private int tankLevel = 0; // 0 -> 20, 1 -> 40, 2 -> 60, 3 -> 100
    private boolean hasWaterTank = false;
    private boolean hasJetpack = false;
    private boolean hasPulseWave = false;
    private boolean hasCompanionWhistle = false;
    /** Equipped (SR2 style): the Vacpack stays in hand and its slots replace the hotbar. */
    private boolean equipped = false;

    public VacpackInventoryModel() {
        for (int i = 0; i < VAC_SLOT_COUNT; i++) {
            slots[i] = new VacSlot();
        }
    }

    public int getSlotCapacity() {
        return switch (tankLevel) {
            case 1 -> 48;
            case 2 -> 64;
            case 3 -> 99;   // Minecraft Item.ABSOLUTE_MAX_STACK_SIZE = 99
            default -> 32;
        };
    }

    public int getWaterCapacity() {
        if (!hasWaterTank) return 0;
        return switch (tankLevel) {
            case 1 -> 48;
            case 2 -> 64;
            case 3 -> 128;
            default -> 32;
        };
    }

    public VacSlot getSlot(int index) {
        return slots[Math.max(0, Math.min(VAC_SLOT_COUNT - 1, index))];
    }

    public VacSlot[] getSlots() {
        return slots;
    }

    /** Clears all 4 normal vacuum tank slots (used on SR2 Knockout), preserving upgrades and water tank. */
    public int clearVacSlots() {
        int lost = 0;
        for (VacSlot slot : slots) {
            if (!slot.isEmpty()) {
                lost += slot.count;
                slot.clear();
            }
        }
        return lost;
    }

    public int getSelectedSlot() {
        return selectedSlot;
    }

    public void setSelectedSlot(int slot) {
        int maxIdx = hasWaterTank ? WATER_SLOT_INDEX : (VAC_SLOT_COUNT - 1);
        if (slot < 0) {
            this.selectedSlot = maxIdx;
        } else if (slot > maxIdx) {
            this.selectedSlot = 0;
        } else {
            this.selectedSlot = slot;
        }
    }

    public void cycleSlot(int delta) {
        int count = hasWaterTank ? TOTAL_SLOTS : VAC_SLOT_COUNT;
        this.selectedSlot = Math.floorMod(this.selectedSlot + delta, count);
    }

    public boolean isWaterSlotSelected() {
        return hasWaterTank && selectedSlot == WATER_SLOT_INDEX;
    }

    /**
     * Tries to insert {@code amount} of {@code entryId} into matching existing slot first,
     * then into the currently selected empty slot, then into the first empty slot.
     *
     * @return how many items/slimes were actually stored.
     */
    /** True if at least one more of {@code entryId} would fit (matching slot with room, or any empty slot). */
    public boolean canInsert(String entryId) {
        int cap = getSlotCapacity();
        for (VacSlot slot : slots) {
            if (entryId.equals(slot.entryId)) return slot.count < cap;
        }
        for (VacSlot slot : slots) {
            if (slot.isEmpty()) return true;
        }
        return false;
    }

    public int tryInsert(String entryId, int amount) {
        if (entryId == null || entryId.isEmpty() || amount <= 0) return 0;
        int cap = getSlotCapacity();
        int remaining = amount;

        // 1. Existing matching slot (each distinct entry type only ever occupies one Vacpack slot)
        for (VacSlot slot : slots) {
            if (entryId.equals(slot.entryId)) {
                int add = Math.min(remaining, Math.max(0, cap - slot.count));
                slot.count += add;
                return add;
            }
        }
        // 2. Selected slot if empty
        if (!isWaterSlotSelected()) {
            VacSlot sel = slots[selectedSlot];
            if (sel.isEmpty()) {
                int add = Math.min(remaining, cap);
                sel.entryId = entryId;
                sel.count = add;
                return add;
            }
        }
        // 3. First empty slot
        for (VacSlot slot : slots) {
            if (slot.isEmpty()) {
                int add = Math.min(remaining, cap);
                slot.entryId = entryId;
                slot.count = add;
                return add;
            }
        }
        return 0;
    }

    /**
     * Extracts 1 unit from the currently selected vac slot. Returns the entryId or null if empty/water slot.
     */
    public String extractOneFromSelected() {
        if (isWaterSlotSelected()) return null;
        VacSlot sel = slots[selectedSlot];
        if (sel.isEmpty()) return null;
        String id = sel.entryId;
        sel.count--;
        if (sel.count <= 0) {
            sel.clear();
        }
        return id;
    }

    public int fillWater(int amount) {
        if (!hasWaterTank || amount <= 0) return 0;
        int cap = getWaterCapacity();
        int added = Math.min(amount, cap - waterAmount);
        waterAmount += added;
        return added;
    }

    public boolean consumeWater(int amount) {
        if (!hasWaterTank || amount <= 0 || waterAmount < amount) return false;
        waterAmount -= amount;
        return true;
    }

    public int getWaterAmount() { return waterAmount; }
    public void setWaterAmount(int waterAmount) { this.waterAmount = Math.max(0, waterAmount); }
    public int getTankLevel() { return tankLevel; }
    public void setTankLevel(int tankLevel) { this.tankLevel = Math.max(0, Math.min(3, tankLevel)); }
    public boolean hasWaterTank() { return hasWaterTank; }
    public void setHasWaterTank(boolean hasWaterTank) { this.hasWaterTank = hasWaterTank; }
    public boolean hasJetpack() { return hasJetpack; }
    public void setHasJetpack(boolean hasJetpack) { this.hasJetpack = hasJetpack; }
    public boolean hasPulseWave() { return hasPulseWave; }
    public void setHasPulseWave(boolean hasPulseWave) { this.hasPulseWave = hasPulseWave; }
    public boolean hasCompanionWhistle() { return hasCompanionWhistle; }
    public void setHasCompanionWhistle(boolean hasCompanionWhistle) { this.hasCompanionWhistle = hasCompanionWhistle; }

    /** Which 4 hotbar slots the equipped Vacpack shows: page 0 = slots 6-9, page 1 = the other four (not the Vacpack's). */
    private int page = 0;
    public static final int PAGES = 2;
    public int getPage() { return page; }
    public void setPage(int page) { this.page = Math.floorMod(page, PAGES); }

    public boolean isEquipped() { return equipped; }
    public void setEquipped(boolean equipped) { this.equipped = equipped; }

    public int getTotalStoredCount() {
        return Arrays.stream(slots).mapToInt(s -> s.count).sum();
    }
}
