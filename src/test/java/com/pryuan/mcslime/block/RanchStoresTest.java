package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.Test;

/** The slot in the green frame of each of a silo's ports. Without item stacks, which need a running game: the rest is in RanchMachinesGameTests. */
class RanchStoresTest {
    private static final BlockPos AT = new BlockPos(3, 64, -5);
    private static final HolderLookup.Provider NOTHING = HolderLookup.Provider.create(java.util.stream.Stream.empty());

    private static SiloBlockEntity silo(int ports) {
        return new SiloBlockEntity(AT, McSlimeBlocks.SILO.get().defaultBlockState().setValue(SiloBlock.PORTS, ports));
    }

    /** The slots that a port's screen shows from the top. */
    private static List<Integer> rows(SiloBlockEntity silo, int port) {
        return List.of(silo.slotInRow(port, 0), silo.slotInRow(port, 1), silo.slotInRow(port, 2));
    }

    /** A silo with something else in every slot: 10 items in the first, 11 in the second and so on. */
    private static SiloBlockEntity filled(int ports) {
        List<Item> goods = List.of(McSlimeItems.PINK_PLORT.get(), McSlimeItems.HONEY_PLORT.get(), McSlimeItems.CRYSTAL_PLORT.get(), McSlimeItems.FIRE_PLORT.get(), McSlimeItems.POGOFRUIT.get());
        StringBuilder slots = new StringBuilder();
        for (int slot = 0; slot < ports * SiloBlockEntity.SLOTS_PER_PORT; slot++) slots.append(slot == 0 ? "" : ";").append(slot).append('=').append(BuiltInRegistries.ITEM.getKey(goods.get(slot % goods.size()))).append('*').append(10 + slot);
        CompoundTag save = new CompoundTag();
        save.putString("Slots", slots.toString());
        SiloBlockEntity silo = loaded(ports, save);
        for (int slot = 0; slot < silo.slotCount(); slot++) assertEquals(10 + slot, silo.countAt(slot));
        return silo;
    }

    private static SiloBlockEntity loaded(int ports, CompoundTag save) {
        SiloBlockEntity silo = silo(ports);
        silo.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, NOTHING, save));
        return silo;
    }

    private static void sameContents(SiloBlockEntity want, SiloBlockEntity have, String what) {
        for (int slot = 0; slot < want.slotCount(); slot++) {
            assertEquals(want.itemAt(slot), have.itemAt(slot), what + ", slot " + slot);
            assertEquals(want.countAt(slot), have.countAt(slot), what + ", slot " + slot);
        }
    }

    @Test
    void theChosenSlotIsAlwaysInTheMiddle() {
        for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) for (int port = 0; port < ports; port++) {
            SiloBlockEntity silo = filled(ports);
            int a = port * SiloBlockEntity.SLOTS_PER_PORT;
            for (List<Integer> want : List.of(List.of(a + 2, a, a + 1), List.of(a, a + 1, a + 2), List.of(a + 1, a + 2, a), List.of(a + 2, a, a + 1))) {
                assertEquals(want, rows(silo, port));
                assertEquals(want.get(1), silo.chosenSlot(port));
                silo.select(silo.slotInRow(port, 2));   // the button, or a click on the lower cell
                assertEquals(port, silo.lastPort());
            }
            silo.select(silo.slotInRow(port, 0));   // a click on the upper cell
            assertEquals(a, silo.chosenSlot(port));
            for (int other = 0; other < ports; other++) if (other != port) assertEquals(other * SiloBlockEntity.SLOTS_PER_PORT, silo.chosenSlot(other), "another port keeps its own choice");
            sameContents(filled(ports), silo, "choosing takes nothing out");
        }
    }

    @Test
    void aSavedSiloKeepsWhatEveryPortHasChosen() {
        SiloBlockEntity silo = filled(4);
        for (int slot : new int[]{2, 4, 11, 6, 5}) silo.select(slot);
        SiloBlockEntity back = loaded(4, silo.saveWithoutMetadata(NOTHING));
        sameContents(silo, back, "after loading");
        assertEquals(List.of(2, 5, 6, 11), List.of(back.chosenSlot(0), back.chosenSlot(1), back.chosenSlot(2), back.chosenSlot(3)));
        assertEquals(1, back.lastPort());
    }

    /** Worlds from before 2026-12-27 hold one selected slot for the whole silo. */
    @Test
    void anOldSilosSelectedSlotIsTheOneItsPortHasChosen() {
        for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) for (int selected = -1; selected < SiloBlockEntity.MAX_PORTS * SiloBlockEntity.SLOTS_PER_PORT; selected++) {
            SiloBlockEntity was = filled(ports);
            CompoundTag old = was.saveWithoutMetadata(NOTHING);
            assertTrue(old.contains("Chosen"));
            old.remove("Chosen");
            old.putInt("Selected", selected);
            SiloBlockEntity back = loaded(ports, old);
            sameContents(was, back, "an old silo with " + ports + " ports");
            boolean known = selected >= 0 && selected < back.slotCount();
            for (int port = 0; port < ports; port++) {
                int first = port * SiloBlockEntity.SLOTS_PER_PORT;
                assertEquals(known && selected / SiloBlockEntity.SLOTS_PER_PORT == port ? selected : first, back.chosenSlot(port), ports + " ports, " + selected + " selected, port " + port);
            }
            assertTrue(back.lastPort() >= 0 && back.lastPort() < ports);
            if (known) assertEquals(selected, back.chosenSlot(back.lastPort()));
        }
    }
}
