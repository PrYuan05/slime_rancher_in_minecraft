package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Silo: 1 to 4 ports, each port holds 3 slots of up to 100 items of one kind.
 * Items shot (or thrown) into it are stored; right-click takes the selected slot out.
 */
public class SiloBlockEntity extends BlockEntity {
    public static final int SLOTS_PER_PORT = 3;
    public static final int SLOT_CAPACITY = 100;
    public static final int MAX_PORTS = 4;
    /** Ranch-pouch price of port 2, 3 and 4 (SR2: 500 / 575 / 650 newbucks, scaled like the other ranch upgrades). */
    public static final int[] PORT_COST = {0, 0, 50, 58, 65};

    private final Item[] items = new Item[MAX_PORTS * SLOTS_PER_PORT];
    private final int[] counts = new int[MAX_PORTS * SLOTS_PER_PORT];
    private int selected = 0;

    public SiloBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.SILO.get(), pos, state);
        java.util.Arrays.fill(items, Items.AIR);
    }

    public int ports() {
        BlockState st = getBlockState();
        return st.hasProperty(SiloBlock.PORTS) ? st.getValue(SiloBlock.PORTS) : 1;
    }

    public int slotCount() { return ports() * SLOTS_PER_PORT; }
    public int selected() { return Math.min(selected, slotCount() - 1); }
    public Item itemAt(int slot) { return items[slot]; }
    public int countAt(int slot) { return counts[slot]; }

    public int totalStored() {
        int n = 0;
        for (int i = 0; i < slotCount(); i++) n += counts[i];
        return n;
    }

    /** Stores as much of the stack as fits (same kind first, then an empty slot); returns how many were stored. */
    public int insert(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof SiloBlock) return 0;
        if (!stack.getComponentsPatch().isEmpty()) return 0;   // only plain items (plorts, food, resources): no named / enchanted gear
        int left = stack.getCount();
        Item it = stack.getItem();
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < slotCount() && left > 0; i++) {
                boolean match = pass == 0 ? (counts[i] > 0 && items[i] == it) : counts[i] == 0;
                if (!match) continue;
                int n = Math.min(left, SLOT_CAPACITY - counts[i]);
                if (n <= 0) continue;
                items[i] = it;
                counts[i] += n;
                left -= n;
            }
        }
        int stored = stack.getCount() - left;
        if (stored > 0) changed();
        return stored;
    }

    /** Stores what fits into one slot (a clicked port button): only when it is empty or holds the same kind. */
    public int insertInto(int slot, ItemStack stack) {
        if (slot < 0 || slot >= slotCount() || stack.isEmpty() || !stack.getComponentsPatch().isEmpty()) return 0;
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof SiloBlock) return 0;
        if (counts[slot] > 0 && items[slot] != stack.getItem()) return 0;
        int n = Math.min(stack.getCount(), SLOT_CAPACITY - counts[slot]);
        if (n <= 0) return 0;
        items[slot] = stack.getItem();
        counts[slot] += n;
        changed();
        return n;
    }

    /** Picks a slot (a clicked port button). */
    public void select(int slot) {
        if (slot < 0 || slot >= slotCount() || slot == selected) return;
        selected = slot;
        changed();
    }

    /** Takes up to one stack out of the slot. */
    public ItemStack extract(int slot, int max) {
        if (slot < 0 || slot >= slotCount() || counts[slot] <= 0) return ItemStack.EMPTY;
        int n = Math.min(Math.min(max, counts[slot]), items[slot].getDefaultMaxStackSize());
        ItemStack out = new ItemStack(items[slot], n);
        counts[slot] -= n;
        if (counts[slot] <= 0) { counts[slot] = 0; items[slot] = Items.AIR; }
        changed();
        return out;
    }

    /** The slot the Vacpack pulls from: the selected one, or the first slot that holds something. */
    public int vacSlot() {
        if (counts[selected()] > 0) return selected();
        for (int i = 0; i < slotCount(); i++) if (counts[i] > 0) return i;
        return -1;
    }

    /** Removes n items from a slot (the caller already moved them elsewhere). */
    public void take(int slot, int n) {
        if (slot < 0 || slot >= slotCount() || n <= 0) return;
        counts[slot] = Math.max(0, counts[slot] - n);
        if (counts[slot] == 0) items[slot] = Items.AIR;
        changed();
    }

    // ---- hoppers / pipes: NeoForge item capability (transactional, same kind first like a Vacpack shot)
    private final Handler handler = new Handler();
    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> handler() { return handler; }

    private static boolean storable(net.neoforged.neoforge.transfer.item.ItemResource res) {
        return !res.isEmpty() && res.isComponentsPatchEmpty()
                && !(res.getItem() instanceof net.minecraft.world.item.BlockItem bi && bi.getBlock() instanceof SiloBlock);
    }

    private record Snap(Item[] items, int[] counts) {}

    private final class Handler extends net.neoforged.neoforge.transfer.transaction.SnapshotJournal<Snap>
            implements net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> {
        @Override protected Snap createSnapshot() { return new Snap(items.clone(), counts.clone()); }
        @Override protected void revertToSnapshot(Snap s) {
            System.arraycopy(s.items(), 0, items, 0, items.length);
            System.arraycopy(s.counts(), 0, counts, 0, counts.length);
        }
        @Override protected void onRootCommit(Snap original) { changed(); }

        @Override public int size() { return slotCount(); }
        @Override public net.neoforged.neoforge.transfer.item.ItemResource getResource(int slot) {
            return slot < slotCount() && counts[slot] > 0 ? net.neoforged.neoforge.transfer.item.ItemResource.of(items[slot]) : net.neoforged.neoforge.transfer.item.ItemResource.EMPTY;
        }
        @Override public long getAmountAsLong(int slot) { return slot < slotCount() ? counts[slot] : 0; }
        @Override public long getCapacityAsLong(int slot, net.neoforged.neoforge.transfer.item.ItemResource res) { return SLOT_CAPACITY; }
        @Override public boolean isValid(int slot, net.neoforged.neoforge.transfer.item.ItemResource res) {
            return slot < slotCount() && storable(res) && (counts[slot] == 0 || items[slot] == res.getItem());
        }
        @Override public int insert(int slot, net.neoforged.neoforge.transfer.item.ItemResource res, int amount,
                                    net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
            if (amount <= 0 || !isValid(slot, res)) return 0;
            int n = Math.min(amount, SLOT_CAPACITY - counts[slot]);
            if (n <= 0) return 0;
            updateSnapshots(tx);
            items[slot] = res.getItem();
            counts[slot] += n;
            return n;
        }
        @Override public int insert(net.neoforged.neoforge.transfer.item.ItemResource res, int amount,
                                    net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
            int left = amount;
            for (int pass = 0; pass < 2 && left > 0; pass++)
                for (int i = 0; i < slotCount() && left > 0; i++)
                    if (pass == 0 ? (counts[i] > 0 && items[i] == res.getItem()) : counts[i] == 0) left -= insert(i, res, left, tx);
            return amount - left;
        }
        @Override public int extract(int slot, net.neoforged.neoforge.transfer.item.ItemResource res, int amount,
                                     net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
            if (amount <= 0 || slot >= slotCount() || counts[slot] <= 0 || items[slot] != res.getItem() || !res.isComponentsPatchEmpty()) return 0;
            int n = Math.min(amount, counts[slot]);
            updateSnapshots(tx);
            counts[slot] -= n;
            if (counts[slot] == 0) items[slot] = Items.AIR;
            return n;
        }
    }

    /** Next slot that holds something (or simply the next slot when all are empty). */
    public void cycleSelected() {
        int n = slotCount();
        for (int k = 1; k <= n; k++) {
            int i = (selected() + k) % n;
            if (counts[i] > 0) { selected = i; changed(); return; }
        }
        selected = (selected() + 1) % n;
        changed();
    }

    /** Items lying on / against the silo (Vacpack shots) are pulled in. */
    void serverTick(ServerLevel level) {
        if ((level.getGameTime() + worldPosition.asLong()) % 4 != 0) return;
        absorbItems(level);
    }

    /** Pulls in every item entity touching the silo; returns how many items were stored. */
    public int absorbItems(ServerLevel level) {
        int total = 0;
        AABB box = new AABB(worldPosition).inflate(0.45D);
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, box, ItemEntity::isAlive)) {
            ItemStack st = e.getItem();
            int n = insert(st);
            if (n <= 0) continue;
            st.shrink(n);
            if (st.isEmpty()) e.discard(); else e.setItem(st);
            total += n;
            level.playSound(null, worldPosition, com.pryuan.mcslime.registry.McSlimeSounds.SILO_DEPOSIT.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, 1.0F);
        }
        return total;
    }

    /** Drops everything (silo broken). */
    public void dropAll(ServerLevel level) {
        for (int i = 0; i < items.length; i++) {
            while (counts[i] > 0) {
                int n = Math.min(counts[i], items[i].getDefaultMaxStackSize());
                net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, new ItemStack(items[i], n));
                counts[i] -= n;
            }
            items[i] = Items.AIR;
        }
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private String encode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.length; i++) {
            if (counts[i] <= 0) continue;
            if (!sb.isEmpty()) sb.append(';');
            sb.append(i).append('=').append(BuiltInRegistries.ITEM.getKey(items[i])).append('*').append(counts[i]);
        }
        return sb.toString();
    }

    private void decode(String s) {
        java.util.Arrays.fill(items, Items.AIR);
        java.util.Arrays.fill(counts, 0);
        if (s == null || s.isEmpty()) return;
        for (String part : s.split(";")) {
            try {
                int eq = part.indexOf('='), star = part.lastIndexOf('*');
                int idx = Integer.parseInt(part.substring(0, eq));
                Identifier id = Identifier.parse(part.substring(eq + 1, star));
                int n = Integer.parseInt(part.substring(star + 1));
                if (idx < 0 || idx >= items.length) continue;
                Item it = BuiltInRegistries.ITEM.getValue(id);
                if (it == Items.AIR) continue;
                items[idx] = it;
                counts[idx] = Math.min(SLOT_CAPACITY, n);
            } catch (RuntimeException ignored) {
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("Slots", encode());
        out.putInt("Selected", selected);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        decode(in.getStringOr("Slots", ""));
        selected = in.getIntOr("Selected", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
