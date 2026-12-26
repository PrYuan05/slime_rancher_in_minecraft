package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.DynamicZoneBlockEntity;
import com.pryuan.mcslime.block.GardenDomeBlockEntity;
import com.pryuan.mcslime.block.SiloBlock;
import com.pryuan.mcslime.block.SiloBlockEntity;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.block.SneakClickBlock;
import com.pryuan.mcslime.economy.RefinerySavedData;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The ranch's machines used by a player, as the user asked for them on 2026-12-26. */
final class RanchMachinesGameTests {
    private RanchMachinesGameTests() {}

    /** Somebody whose hand is the last slot of the hotbar: what comes out of a machine does not end up in it. */
    private static FakePlayer player(ServerLevel level, String name) {
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().setSelectedSlot(8);
        return p;
    }

    /** Puts the player two blocks before a side of the machine, looking at its middle. */
    private static void standBefore(FakePlayer p, BlockPos low, Direction side) {
        p.snapTo(low.getX() + 0.5 + side.getStepX() * 2.5, low.getY(), low.getZ() + 0.5 + side.getStepZ() * 2.5, side.getOpposite().toYRot(), 20);
    }

    /** A right click with this in the hand on a side of a machine: px from the middle of the side to the right, px up from the floor, px out from the middle. */
    private static void click(FakePlayer p, BlockPos low, Direction side, double right, double up, double out, ItemStack held) {
        standBefore(p, low, side);
        Vec3 outward = Vec3.atLowerCornerOf(side.getUnitVec3i());
        Vec3 at = Vec3.atBottomCenterOf(low).add(Vec3.atLowerCornerOf(side.getClockWise().getUnitVec3i()).scale(right / 16)).add(0, up / 16, 0).add(outward.scale(out / 16));
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        p.gameMode.useItemOn(p, p.level(), held, InteractionHand.MAIN_HAND, new BlockHitResult(at, side, BlockPos.containing(at.subtract(outward.scale(0.01))), false));
    }

    private static int count(Container in, Item item) {
        int n = 0;
        for (int i = 0; i < in.getContainerSize(); i++) if (in.getItem(i).is(item)) n += in.getItem(i).getCount();
        return n;
    }

    private static int lying(ServerLevel level, BlockPos about, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(about).inflate(5), e -> e.isAlive() && e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void end(GameTestHelper helper, List<String> wrong) {
        if (wrong.isEmpty()) helper.succeed(); else helper.fail(String.join("; ", wrong));
    }

    /** Choosing takes nothing out, each port gives only what is in its own green frame, and a side without a port goes by the last choice. */
    static void siloScreens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos low = helper.absolutePos(new BlockPos(4, 2, 4));
        SiloBlock.placeWhole(level, low, Direction.NORTH, 2);
        if (!(level.getBlockEntity(low) instanceof SiloBlockEntity silo)) { helper.fail("no silo"); return; }
        Item pink = McSlimeItems.PINK_PLORT.get(), pogo = McSlimeItems.POGOFRUIT.get(), fire = McSlimeItems.FIRE_PLORT.get(), honey = McSlimeItems.HONEY_PLORT.get(), crystal = McSlimeItems.CRYSTAL_PLORT.get();
        silo.insertInto(0, new ItemStack(pink, 30));   // the port to the north: 30 pink plorts, nothing, 12 pogofruit
        silo.insertInto(2, new ItemStack(pogo, 12));
        silo.insertInto(3, new ItemStack(fire, 20));   // the port to the east
        silo.insertInto(4, new ItemStack(honey, 5));
        silo.insertInto(5, new ItemStack(crystal, 7));
        FakePlayer p = player(level, "SiloKeeper");
        Direction north = Direction.NORTH, east = Direction.EAST, south = Direction.SOUTH;
        List<String> wrong = new ArrayList<>();
        // after each deed: the slots in the two green frames, how many items the silo holds and how many the player carries
        class Now {
            void is(String what, int... want) {
                int carried = 0;
                for (Item item : List.of(pink, pogo, fire, honey, crystal)) carried += count(p.getInventory(), item) - (p.getMainHandItem().is(item) ? p.getMainHandItem().getCount() : 0);
                int[] have = {silo.chosenSlot(0), silo.chosenSlot(1), silo.totalStored(), carried};
                if (!Arrays.equals(have, want)) wrong.add(what + " " + Arrays.toString(have) + " instead of " + Arrays.toString(want));
            }
        }
        Now now = new Now();
        now.is("at first", 0, 3, 74, 0);
        click(p, low, north, 0, 5, 8, ItemStack.EMPTY);
        now.is("the button brings the next slot and takes nothing out:", 1, 3, 74, 0);
        click(p, low, north, 5.5, 13, 5.1, ItemStack.EMPTY);
        now.is("an empty slot in the frame gives nothing, and nothing from another slot:", 1, 3, 74, 0);
        click(p, low, north, 0, 10, 8, ItemStack.EMPTY);
        now.is("a click on the lower cell brings that one:", 2, 3, 74, 0);
        click(p, low, north, 0, 13, 8, ItemStack.EMPTY);
        now.is("a click on the frame only tells:", 2, 3, 74, 0);
        click(p, low, north, 5.5, 13, 5.1, ItemStack.EMPTY);
        now.is("the tank gives what is in the frame:", 2, 3, 62, 12);
        if (count(p.getInventory(), pogo) != 12) wrong.add("and that is the pogofruit");
        click(p, low, north, 0, 15.5, 8, ItemStack.EMPTY);
        now.is("a click on the upper cell brings the one before:", 1, 3, 62, 12);
        click(p, low, east, 5.5, 13, 5.1, ItemStack.EMPTY);
        now.is("the other port gives from its own frame:", 1, 3, 42, 32);
        if (count(p.getInventory(), fire) != 20) wrong.add("and that is the fire plorts");
        click(p, low, south, 0, 13, 7.5, ItemStack.EMPTY);
        now.is("the side without a port goes by the port chosen last, whose frame is empty:", 1, 3, 42, 32);
        ItemStack vacpack = new ItemStack(McSlimeItems.VACPACK.get());
        click(p, low, east, 0, 5, 8, vacpack);
        now.is("the Vacpack presses the button too:", 1, 4, 42, 32);
        click(p, low, east, 5.5, 13, 5.1, vacpack);
        click(p, low, east, 0, 13, 8, vacpack);
        now.is("the Vacpack stays in the hand:", 1, 4, 42, 32);
        if (!p.getMainHandItem().is(McSlimeItems.VACPACK.get())) wrong.add("the Vacpack is gone");
        click(p, low, south, 0, 13, 7.5, ItemStack.EMPTY);
        now.is("now the last choice was at the other port:", 1, 4, 37, 37);
        if (count(p.getInventory(), honey) != 5) wrong.add("and that is the honey plorts");
        p.setShiftKeyDown(true);
        click(p, low, north, 5.5, 13, 5.1, ItemStack.EMPTY);
        p.setShiftKeyDown(false);
        now.is("a sneaking click brings the next slot:", 2, 4, 37, 37);
        click(p, low, east, 0, 10, 8, new ItemStack(crystal, 10));
        now.is("an item goes into the cell it is clicked on and the choice stays:", 2, 4, 47, 37);
        if (silo.countAt(5) != 17) wrong.add("the cell of the crystal plorts holds " + silo.countAt(5));
        click(p, low, north, 0, 13, 8, new ItemStack(honey, 3));
        now.is("also into the frame:", 2, 4, 50, 37);
        if (silo.itemAt(2) != honey || silo.countAt(2) != 3) wrong.add("the frame holds " + silo.countAt(2) + " " + silo.itemAt(2));

        // the Vacpack sucks out of the frame of the port that it points at
        int before = silo.countAt(5);
        silo.select(5);
        silo.select(0);
        if (!VacpackItem.pullFromSilo(level, p, silo, 1) || silo.countAt(5) != before - VacpackItem.SILO_PULL_PER_PULSE || silo.countAt(0) != 30) wrong.add("the Vacpack should have sucked crystal plorts out of the eastern port");
        if (!VacpackItem.pullFromSilo(level, p, silo, -1) || silo.countAt(0) != 30 - VacpackItem.SILO_PULL_PER_PULSE) wrong.add("on a side without a port it should have taken from the port chosen last");
        silo.select(1);
        int all = silo.totalStored();
        if (VacpackItem.pullFromSilo(level, p, silo, 0) || silo.totalStored() != all) wrong.add("out of an empty frame the Vacpack should get nothing");
        for (Item item : List.of(McSlimeItems.VACPACK.get(), McSlimeItems.SILO_ITEM.get())) if (silo.insert(new ItemStack(item)) + silo.insertInto(1, new ItemStack(item)) != 0) wrong.add("a silo should not take in " + item);
        end(helper, wrong);
    }

    /** Sneaking with an item in the hand: a machine that has an answer to it gets the whole stack, any other item goes past it. */
    static void sneakingClicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer p = player(level, "Sneaker");
        var pouch = p.getData(McSlimeAttachments.EMERALD_POUCH);
        List<String> wrong = new ArrayList<>();
        Item pink = McSlimeItems.PINK_PLORT.get();
        BlockPos market = helper.absolutePos(new BlockPos(1, 2, 1)), refinery = helper.absolutePos(new BlockPos(4, 2, 1)), intake = helper.absolutePos(new BlockPos(7, 2, 1));
        BlockPos fire = helper.absolutePos(new BlockPos(1, 2, 5)), silo = helper.absolutePos(new BlockPos(4, 2, 5));
        level.setBlock(market, McSlimeBlocks.MARKET_LINK.get().defaultBlockState(), 3);
        level.setBlock(refinery, McSlimeBlocks.REFINERY_LINK.get().defaultBlockState(), 3);
        level.setBlock(intake, McSlimeBlocks.PLORT_INTAKE.get().defaultBlockState(), 3);
        level.setBlock(fire, McSlimeBlocks.INCINERATOR.get().defaultBlockState(), 3);
        SiloBlock.placeWhole(level, silo, Direction.SOUTH, 1);

        ItemStack one = new ItemStack(pink, 9);
        long had = pouch.getBalance();
        click(p, market, Direction.SOUTH, 0, 8, 8, one);
        if (one.getCount() != 8 || pouch.getBalance() <= had) wrong.add("a plain click should sell one plort, " + one.getCount() + " of 9 are left");
        p.setShiftKeyDown(true);
        had = pouch.getBalance();
        click(p, market, Direction.SOUTH, 0, 8, 8, one);
        if (!one.isEmpty() || pouch.getBalance() <= had) wrong.add("the market link left " + one.getCount() + " plorts");
        String key = "mcslime:pink_plort";
        int stored = RefinerySavedData.get(level).getCount(key);
        ItemStack deposit = new ItemStack(pink, 9);
        click(p, refinery, Direction.SOUTH, 0, 8, 8, deposit);
        if (!deposit.isEmpty() || RefinerySavedData.get(level).getCount(key) < stored + 9) wrong.add("the refinery link left " + deposit.getCount() + " plorts");
        ItemStack sold = new ItemStack(pink, 9);
        click(p, intake, Direction.SOUTH, 0, 8, 8, sold);
        if (!sold.isEmpty() || count(p.getInventory(), Items.EMERALD) == 0) wrong.add("the intake left " + sold.getCount() + " plorts and paid " + count(p.getInventory(), Items.EMERALD));
        ItemStack food = new ItemStack(McSlimeItems.POGOFRUIT.get(), 9);
        click(p, fire, Direction.NORTH, 0, 8, 5, food);
        if (!food.isEmpty()) wrong.add("the incinerator left " + food.getCount() + " pogofruit");
        pouch.deposit(1000);
        had = pouch.getBalance();
        click(p, silo, Direction.SOUTH, 5.5, 13, 5.1, new ItemStack(Items.EMERALD));
        if (level.getBlockState(silo).getValue(SiloBlock.PORTS) != 2 || pouch.getBalance() >= had) wrong.add("an emerald should buy the silo its second port");

        // every machine that answers, what it takes and what goes past it
        for (var block : List.of(McSlimeBlocks.MARKET_LINK, McSlimeBlocks.REFINERY_LINK, McSlimeBlocks.PLORT_INTAKE, McSlimeBlocks.REFINERY, McSlimeBlocks.REFINERY_BASE, McSlimeBlocks.REFINERY_CASING)) {
            if (!answers(block.get(), pink) || answers(block.get(), Items.DIRT)) wrong.add(block.getId() + " should take a plort and no dirt");
        }
        if (!answers(McSlimeBlocks.SILO.get(), Items.EMERALD) || answers(McSlimeBlocks.SILO.get(), pink)) wrong.add("the silo should answer to an emerald and to no plort");
        for (var block : List.of(McSlimeBlocks.GARDEN_DOME, McSlimeBlocks.INCINERATOR)) {
            if (!answers(block.get(), McSlimeItems.POGOFRUIT.get()) || answers(block.get(), Items.DIRT)) wrong.add(block.getId() + " should take a fruit and no dirt");
        }

        // a block is still put down against the machine
        ItemStack cobble = new ItemStack(Items.COBBLESTONE, 2);
        click(p, market, Direction.SOUTH, 0, 8, 8, cobble);
        if (cobble.getCount() != 1 || !level.getBlockState(market.south()).is(Blocks.COBBLESTONE)) wrong.add("sneaking should put a block down beside the market link");
        end(helper, wrong);
    }

    private static boolean answers(Block block, Item item) {
        return ((SneakClickBlock) block).answersSneaking(new ItemStack(item));
    }

    /** Sneaking with another plant at the garden's dome: the garden is cleared and planted anew. */
    static void domeReplants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos dome = helper.absolutePos(new BlockPos(2, 2, 4));
        level.setBlock(dome.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(dome, McSlimeBlocks.GARDEN_DOME.get().defaultBlockState(), 3);
        List<BlockPos> beds = new ArrayList<>();
        for (int x = 1; x <= 3; x++) for (int z = -1; z <= 1; z++) beds.add(dome.offset(x, 0, z));
        for (BlockPos bed : beds) {
            level.setBlock(bed.below(), McSlimeBlocks.NUTRIENT_SOIL.get().defaultBlockState(), 3);
            level.setBlock(bed, McSlimeBlocks.SLIME_CARROT_CROP.get().defaultBlockState(), 3);
        }
        FakePlayer p = player(level, "Gardener");
        ItemStack beets = new ItemStack(McSlimeItems.HEART_BEET.get(), 9);
        click(p, dome, Direction.WEST, 0, 8, 5, beets);
        List<String> wrong = new ArrayList<>();
        if (beets.getCount() != 9 || beds.stream().anyMatch(b -> !level.getBlockState(b).is(McSlimeBlocks.SLIME_CARROT_CROP.get()))) wrong.add("a plain click should leave a full garden alone");
        p.setShiftKeyDown(true);
        click(p, dome, Direction.WEST, 0, 8, 5, beets);
        long now = beds.stream().filter(b -> level.getBlockState(b).is(McSlimeBlocks.HEART_BEET_CROP.get())).count();
        if (now != 9 || !beets.isEmpty()) wrong.add("a sneaking click should replant all 9 beds, it did " + now + " and left " + beets.getCount() + " beets");
        if (!(level.getBlockEntity(dome) instanceof GardenDomeBlockEntity shown) || !shown.getPlantedIcon().is(McSlimeItems.HEART_BEET.get())) wrong.add("the dome should show the beets, also when none is left in the hand");
        end(helper, wrong);
    }

    /**
     * Something that has lain there for a second, which is what a harvester waits for. The time is counted here: a test keeps only the chunk it
     * begins in loaded, and in the next one, where part of a test may stand, blocks work but nothing that lies about gets any older.
     */
    private static void loose(ServerLevel level, BlockPos at, Item item, int n) {
        ItemEntity drop = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, new ItemStack(item, n));
        drop.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(drop);
        for (int i = 0; i < 20; i++) drop.tick();
    }

    private static void ripe(ServerLevel level, BlockPos at, Block crop) {
        level.setBlock(at.below(), Blocks.DIRT.defaultBlockState(), 3);   // on dirt a ripe plant waits; on Nutrient Soil it would drop its fruit by itself
        level.setBlock(at, crop.defaultBlockState().setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE), 3);
    }

    private static DynamicZoneBlockEntity harvester(ServerLevel level, BlockPos at) {
        for (BlockPos floor : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, -1, 1))) level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(at, McSlimeBlocks.HARVESTER.get().defaultBlockState(), 3);
        DynamicZoneBlockEntity device = (DynamicZoneBlockEntity) level.getBlockEntity(at);
        device.upgradeTier();   // at the second level it picks ripe plants
        device.setZoneRadii(1, 1);
        return device;
    }

    /** One kind of crop at a time: what else is ripe, lies about or waits in a hopper stays there until the harvester is empty. One with several kinds from an old world loses none of them. */
    static void harvesterTakesOneKind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Item carrot = McSlimeItems.SLIME_CARROT.get(), beet = McSlimeItems.HEART_BEET.get();
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 4)), old = at.east(4);
        DynamicZoneBlockEntity fresh = harvester(level, at), mixed = harvester(level, old);
        BlockPos firstCrop = at.west(), otherCrop = at.east();   // it goes through the garden from the west
        ripe(level, firstCrop, McSlimeBlocks.SLIME_CARROT_CROP.get());
        ripe(level, otherCrop, McSlimeBlocks.HEART_BEET_CROP.get());
        mixed.setItem(0, new ItemStack(carrot, 5));
        mixed.setItem(1, new ItemStack(beet, 3));
        loose(level, old.south(), carrot, 2);
        loose(level, old.north(), beet, 2);
        level.setBlock(old.above(), Blocks.HOPPER.defaultBlockState(), 3);
        ((Container) level.getBlockEntity(old.above())).setItem(0, new ItemStack(beet, 4));
        FakePlayer p = player(level, "Farmer");
        List<String> wrong = new ArrayList<>();
        ItemStack oneCarrot = new ItemStack(carrot), oneBeet = new ItemStack(beet);
        if (!fresh.canPlaceItem(0, oneCarrot) || !fresh.canPlaceItem(0, oneBeet)) wrong.add("an empty harvester should take anything");
        if (mixed.canPlaceItem(2, oneCarrot) || mixed.canPlaceItem(2, oneBeet)) wrong.add("two kinds from an old world: nothing more should go in until one is left");
        helper.runAfterDelay(44, () -> {
            if (count(fresh, carrot) != 1 || count(fresh, beet) != 0) wrong.add("the harvester should have picked the carrot alone, it holds " + fresh.getDisplayEntries());
            BlockState beets = level.getBlockState(otherCrop);
            if (!(beets.getBlock() instanceof SlimeCropBlock crop) || !crop.isRipe(beets)) wrong.add("the beet should have been left ripe");
            if (count(mixed, carrot) != 5 || count(mixed, beet) != 3 || lying(level, old, carrot) != 2 || lying(level, old, beet) != 2) wrong.add("an old mixed store should be left as it is: " + mixed.getDisplayEntries());
            click(p, at, Direction.NORTH, 0, 8, 5, ItemStack.EMPTY);
            click(p, old, Direction.NORTH, 0, 8, 5, ItemStack.EMPTY);
            if (!fresh.isEmpty()) wrong.add("an empty hand should empty the harvester");
            if (count(mixed, carrot) != 0 || count(mixed, beet) != 3 || count(p.getInventory(), carrot) != 6) wrong.add("an empty hand should take the kind on the screen out of the old store: " + mixed.getDisplayEntries());
        });
        helper.runAfterDelay(90, () -> {
            if (count(fresh, beet) != 1) wrong.add("once empty the harvester should have picked the beet, it holds " + fresh.getDisplayEntries());
            int beets = count(fresh, beet) + count(mixed, beet) + count((Container) level.getBlockEntity(old.above()), beet) + lying(level, old, beet);
            if (beets != 10) wrong.add("3 beets inside, 2 on the ground, 4 in the hopper and 1 on the plant make 10, not " + beets);
            if (count(mixed, beet) != 9 || count(mixed, carrot) != 0 || lying(level, old, carrot) != 2) wrong.add("with one kind left the old store should take beets again, 2 from the ground and 4 from the hopper: " + mixed.getDisplayEntries());
            end(helper, wrong);
        });
    }

    /** With hardly any room in the inventory nothing gets lost: the rest stays in the machine. */
    static void fullInventoryLosesNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        Map<Block, Item> stores = Map.of(McSlimeBlocks.HARVESTER.get(), McSlimeItems.SLIME_CARROT.get(), McSlimeBlocks.PLORT_COLLECTOR.get(), McSlimeItems.PINK_PLORT.get());
        int x = 1;
        for (var store : stores.entrySet()) {
            BlockPos at = helper.absolutePos(new BlockPos(x, 2, 2));
            x += 5;
            Item item = store.getValue();
            level.setBlock(at, store.getKey().defaultBlockState(), 3);
            DynamicZoneBlockEntity device = (DynamicZoneBlockEntity) level.getBlockEntity(at);
            int stack = item.getDefaultMaxStackSize();
            for (int slot = 0; slot < 3; slot++) device.setItem(slot, new ItemStack(item, stack));
            FakePlayer p = packed(level, item);
            Direction front = level.getBlockState(at).getValue(com.pryuan.mcslime.block.DynamicZoneBlock.FACING);
            click(p, at, front, 0, 8, 5, ItemStack.EMPTY);
            int kept = count(device, item), got = count(p.getInventory(), item);
            if (got != 2 * stack || kept != 2 * stack - 4) wrong.add(store.getKey() + ": three stacks inside, room for one and 4 more, afterwards " + kept + " inside and " + got + " carried");
        }
        end(helper, wrong);
    }

    /** A player with four less than a stack of this item, nothing in the hand and cobblestone in every other slot. */
    private static FakePlayer packed(ServerLevel level, Item item) {
        FakePlayer p = player(level, "Packed");
        for (int slot = 0; slot < 36; slot++) p.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        p.getInventory().setItem(20, new ItemStack(item, item.getDefaultMaxStackSize() - 4));
        return p;
    }
}
