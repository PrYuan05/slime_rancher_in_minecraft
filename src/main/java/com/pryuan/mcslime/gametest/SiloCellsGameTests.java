package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.SiloBlock;
import com.pryuan.mcslime.block.SiloBlockEntity;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The silo of many cells (user 2026-12-26: as large as SR2's): how it comes to stand, what becomes of those from older worlds and of the hoppers at them, and
 * that it goes as one. A test keeps only the chunk it begins in and the ones around it loaded, so everything stands within 16 blocks and several silos stand
 * one over the other.
 */
final class SiloCellsGameTests {
    /** Changes one cell without telling the others, as a structure or a command can. */
    private static final int UNHEARD = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;

    private SiloCellsGameTests() {}

    private static Item pink() {
        return McSlimeItems.PINK_PLORT.get();
    }

    private static Item pogo() {
        return McSlimeItems.POGOFRUIT.get();
    }

    /** 30 pink plorts in the first slot, 12 pogofruit in the third, which is the one in the green frame. */
    private static SiloBlockEntity fill(ServerLevel level, BlockPos core) {
        SiloBlockEntity silo = (SiloBlockEntity) level.getBlockEntity(core);
        silo.insertInto(0, new ItemStack(pink(), 30));
        silo.insertInto(2, new ItemStack(pogo(), 12));
        silo.select(2);
        return silo;
    }

    private static boolean filled(SiloBlockEntity silo) {
        return silo.countAt(0) == 30 && silo.itemAt(0) == pink() && silo.countAt(2) == 12 && silo.itemAt(2) == pogo() && silo.totalStored() == 42 && silo.chosenSlot(0) == 2;
    }

    /** What is wrong with a full-size silo; empty when all its cells are there and belong to it. */
    private static String whole(ServerLevel level, BlockPos core, Direction facing, int ports) {
        BlockState state = level.getBlockState(core);
        if (!SiloBlock.big(state) || state.getValue(SiloBlock.PORTS) != ports || state.getValue(SiloBlock.FACING) != facing) return "the core is " + state;
        List<BlockPos> cells = SiloBlock.cells(level, core);
        if (cells.size() < 38) return "only " + cells.size() + " cells";
        for (BlockPos p : cells) if (!core.equals(SiloBlock.coreOf(level, p))) return level.getBlockState(p) + " at " + p.subtract(core);
        return "";
    }

    private static boolean small(ServerLevel level, BlockPos core) {
        return !SiloBlock.big(level.getBlockState(core)) && core.equals(SiloBlock.coreOf(level, core)) && core.equals(SiloBlock.coreOf(level, core.above()));
    }

    /** How many blocks other than air are left in the room of the largest silo. */
    private static int left(ServerLevel level, BlockPos core) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(core.offset(-2, 0, -2), core.offset(2, 7, 2))) if (!level.getBlockState(p).isAir()) n++;
        return n;
    }

    private static List<ItemEntity> loose(ServerLevel level, BlockPos core) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(core).inflate(9), ItemEntity::isAlive);
    }

    private static int dropped(ServerLevel level, BlockPos core, Item item) {
        return loose(level, core).stream().filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** A small silo grows only when every cell is free: it breaks no block and shuts nobody in, and what it holds stays where it was. */
    static void growsOnceThereIsRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<String> wrong = new ArrayList<>();
        Direction facing = Direction.NORTH;
        for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++, facing = facing.getClockWise()) {
            BlockPos core = helper.absolutePos(new BlockPos(4, 2 + 12 * ports, 4)), high = core.above(ports == 1 ? 3 : ports == 2 ? 5 : 6);
            SiloBlock.placeWhole(level, core, facing, ports);
            SiloBlockEntity silo = fill(level, core);
            for (BlockPos p : List.of(core.offset(1, 0, 1), core.above(2), high, core.relative(facing, 2), core.relative(facing, 2).above(2))) {
                for (Block block : List.of(Blocks.COBBLESTONE, Blocks.SHORT_GRASS, Blocks.WATER)) {
                    level.setBlock(p, block.defaultBlockState(), UNHEARD);
                    SiloBlock.tend(level, core);
                    if (!small(level, core) || !level.getBlockState(p).is(block) || left(level, core) != 3) wrong.add(ports + " ports: " + block + " at " + p.subtract(core) + " should keep it small");
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), UNHEARD);
                }
            }
            var pig = EntityTypes.PIG.create(level, EntitySpawnReason.EVENT);
            pig.snapTo(core.getX() + 1.9, core.getY(), core.getZ() + 0.5, 0, 0);
            level.addFreshEntity(pig);
            SiloBlock.tend(level, core);
            if (!small(level, core)) wrong.add(ports + " ports: it should not shut a pig in");
            pig.discard();
            SiloBlock.tend(level, core);
            String bad = whole(level, core, facing, ports);
            if (!bad.isEmpty()) wrong.add(ports + " ports, with room around it: " + bad);
            if (level.getBlockEntity(core) != silo || !filled(silo)) wrong.add(ports + " ports: what it held should stay as it was");
        }
        RanchMachinesGameTests.end(helper, wrong);
    }

    private static void hopper(ServerLevel level, BlockPos at, Direction to, Item item, int n) {
        level.setBlock(at, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, to), 3);
        if (n > 0) ((Container) level.getBlockEntity(at)).setItem(0, new ItemStack(item, n));
    }

    /** Hoppers that stand at a small silo go on working: those beside and on top of it keep it small, one right under it is no hindrance and draws from the full-size one. */
    static void oldHoppersGoOn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos beside = helper.absolutePos(new BlockPos(4, 4, 4)), above = beside.above(12), under = above.above(12), free = under.above(12);
        for (BlockPos core : List.of(beside, above, under, free)) {
            SiloBlock.placeWhole(level, core, Direction.NORTH, 1);
            fill(level, core);
        }
        hopper(level, beside.east(), Direction.WEST, pink(), 4);
        hopper(level, beside.above().west(), Direction.EAST, pogo(), 4);
        hopper(level, above.above(2), Direction.DOWN, pink(), 4);
        hopper(level, under.below(), Direction.NORTH, pink(), 0);
        helper.runAfterDelay(80, () -> {
            List<String> wrong = new ArrayList<>();
            SiloBlockEntity a = (SiloBlockEntity) level.getBlockEntity(beside), b = (SiloBlockEntity) level.getBlockEntity(above), c = (SiloBlockEntity) level.getBlockEntity(under);
            if (!small(level, beside) || a.countAt(0) != 34 || a.countAt(2) != 16) wrong.add("hoppers beside it: " + level.getBlockState(beside) + " with " + a.countAt(0) + " plorts and " + a.countAt(2) + " pogofruit");
            if (!small(level, above) || b.countAt(0) != 34) wrong.add("a hopper on top: " + level.getBlockState(above) + " with " + b.countAt(0) + " plorts");
            String bad = whole(level, under, Direction.NORTH, 1);
            Container box = (Container) level.getBlockEntity(under.below());
            int out = RanchMachinesGameTests.count(box, pink()) + RanchMachinesGameTests.count(box, pogo());
            if (!bad.isEmpty()) wrong.add("a hopper under it should not keep it from growing: " + bad);
            if (out < 6 || out + c.totalStored() != 42) wrong.add("the hopper under it drew " + out + " and left " + c.totalStored() + " of 42");
            bad = whole(level, free, Direction.NORTH, 1);
            if (!bad.isEmpty()) wrong.add("one with nothing around should have grown by itself: " + bad);
            RanchMachinesGameTests.end(helper, wrong);
        });
    }

    /** Whatever takes away a cell, and whichever: nothing of the silo is left, there is one silo at most, and all that was stored lies there once. */
    static void goesAsOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(4, 6, 4));
        FakePlayer digs = RanchMachinesGameTests.player(level, "Digger"), creates = RanchMachinesGameTests.player(level, "Creator");
        creates.setGameMode(GameType.CREATIVE);
        List<String> wrong = new ArrayList<>();
        record Way(String name, int silos, Consumer<BlockPos> take) {}
        List<Way> ways = List.of(new Way("a player", 1, p -> digs.gameMode.destroyBlock(p)), new Way("a creative player", 0, p -> creates.gameMode.destroyBlock(p)),
                new Way("something that breaks blocks", 1, p -> level.destroyBlock(p, true)), new Way("another block", 0, p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3)),
                new Way("an explosion", 1, p -> level.explode(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, Level.ExplosionInteraction.BLOCK)));
        for (int ports = 0; ports <= SiloBlockEntity.MAX_PORTS; ports += ports == 0 ? 1 : 3) {   // 0: a small one
            List<BlockPos> cells = ports == 0 ? List.of(BlockPos.ZERO, new BlockPos(0, 1, 0))
                    : List.of(BlockPos.ZERO, new BlockPos(1, 0, 1), new BlockPos(0, ports == 1 ? 3 : 7, 0), new BlockPos(-1, 2, 0), new BlockPos(0, 2, -2), new BlockPos(0, 0, -2));
            for (Way way : ways) for (BlockPos cell : cells) {
                if (ports == 0) SiloBlock.placeWhole(level, core, Direction.NORTH, 1); else SiloBlock.placeBig(level, core, Direction.NORTH, ports);
                fill(level, core);
                way.take().accept(core.offset(cell));
                level.setBlock(core.offset(cell), Blocks.AIR.defaultBlockState(), UNHEARD);   // the block that came instead
                int silos = dropped(level, core, McSlimeItems.SILO_ITEM.get()), plorts = dropped(level, core, pink()), fruit = dropped(level, core, pogo()), left = left(level, core);
                if (silos != way.silos() || plorts != 30 || fruit != 12 || left != 0)
                    wrong.add((ports == 0 ? "small" : ports + " ports") + ", " + way.name() + " at " + cell + ": " + left + " cells left, " + silos + " silos, " + plorts + " plorts, " + fruit + " pogofruit");
                loose(level, core).forEach(ItemEntity::discard);
                for (BlockPos p : BlockPos.betweenClosed(core.offset(-2, 0, -2), core.offset(2, 7, 2))) level.setBlock(p, Blocks.AIR.defaultBlockState(), UNHEARD);
            }
        }
        RanchMachinesGameTests.end(helper, wrong);
    }

    /** The clicked cell becomes the front port and the silo stands behind it. Without room for all of it nothing is put down and the silo stays in the hand. */
    static void needsRoomToBePutDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(4, 6, 6)), port = floor.above(), core = port.north(2);   // the player stands to the south and looks north
        level.setBlock(floor, Blocks.STONE.defaultBlockState(), 3);
        FakePlayer p = RanchMachinesGameTests.player(level, "Builder");
        p.snapTo(port.getX() + 0.5, port.getY(), port.getZ() + 3.5, 180, 30);
        ItemStack silo = new ItemStack(McSlimeItems.SILO_ITEM.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, silo);
        Runnable click = () -> p.gameMode.useItemOn(p, level, silo, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(port), Direction.UP, floor, false));
        List<String> wrong = new ArrayList<>();
        for (BlockPos cell : List.of(core, core.offset(-1, 0, -1), core.above(3), port.above(2))) for (Block block : List.of(Blocks.COBBLESTONE, Blocks.WATER)) {
            level.setBlock(cell, block.defaultBlockState(), UNHEARD);
            click.run();
            if (silo.getCount() != 1 || left(level, core) != 1 || !level.getBlockState(cell).is(block)) wrong.add(block + " at " + cell.subtract(core) + " should be in the way: " + silo.getCount() + " in the hand, " + left(level, core) + " blocks");
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), UNHEARD);
        }
        level.setBlock(core.below(), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        level.setBlock(core, Blocks.SHORT_GRASS.defaultBlockState(), 3);
        click.run();
        String bad = whole(level, core, Direction.SOUTH, 1);
        if (!bad.isEmpty() || !silo.isEmpty()) wrong.add("with room, but for some grass, it should stand there: " + bad + ", " + silo.getCount() + " in the hand");
        RanchMachinesGameTests.end(helper, wrong);
    }

    /** A right click on a port of a full-size silo with its core there: px from the middle of the side to the right, px up from the floor. */
    private static void click(FakePlayer p, BlockPos core, Direction side, double right, double up, double out, ItemStack held) {
        Vec3 way = Vec3.atLowerCornerOf(side.getUnitVec3i()), axis = Vec3.atBottomCenterOf(core);
        Vec3 stand = axis.add(way.scale(4.5)), at = axis.add(Vec3.atLowerCornerOf(side.getClockWise().getUnitVec3i()).scale(right / 16)).add(0, up / 16, 0).add(way.scale(out / 16));
        p.snapTo(stand.x, stand.y, stand.z, side.getOpposite().toYRot(), 0);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        p.gameMode.useItemOn(p, p.level(), held, InteractionHand.MAIN_HAND, new BlockHitResult(at, side, BlockPos.containing(at.subtract(way.scale(0.01))), false));
    }

    /** The next port is paid for only when there is room for it and for the taller tank. */
    static void portNeedsRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(4, 6, 4));
        SiloBlock.placeBig(level, core, Direction.SOUTH, 1);
        SiloBlockEntity silo = fill(level, core);
        FakePlayer p = RanchMachinesGameTests.player(level, "Buyer");
        p.setShiftKeyDown(true);
        var pouch = p.getData(McSlimeAttachments.EMERALD_POUCH);
        pouch.deposit(1000);
        List<String> wrong = new ArrayList<>();
        Direction next = Direction.SOUTH;
        for (int ports = 2; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            next = next.getClockWise();
            List<BlockPos> needed = new ArrayList<>(List.of(core.relative(next, 2), core.relative(next, 2).above(2)));
            if (ports < 4) needed.add(core.above(ports == 2 ? 5 : 7));
            for (BlockPos cell : needed) {
                long had = pouch.getBalance();
                level.setBlock(cell, Blocks.COBBLESTONE.defaultBlockState(), UNHEARD);
                click(p, core, Direction.SOUTH, 0, 25, 31, new ItemStack(Items.EMERALD));
                if (pouch.getBalance() != had || silo.ports() != ports - 1 || !level.getBlockState(cell).is(Blocks.COBBLESTONE)) wrong.add("port " + ports + ": cobblestone at " + cell.subtract(core) + " should be in the way, " + (had - pouch.getBalance()) + " were paid");
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), UNHEARD);
            }
            long had = pouch.getBalance();
            click(p, core, Direction.SOUTH, 0, 25, 31, new ItemStack(Items.EMERALD));
            String bad = whole(level, core, Direction.SOUTH, ports);
            if (!bad.isEmpty() || had - pouch.getBalance() != SiloBlockEntity.PORT_COST[ports]) wrong.add("port " + ports + " with room: " + bad + ", " + (had - pouch.getBalance()) + " were paid");
        }
        if (!filled(silo)) wrong.add("what it held should stay as it was");
        RanchMachinesGameTests.end(helper, wrong);
    }

    /** Hoppers and pipes reach the silo through every cell and side, no piston moves one, and each port is worked by clicks on it. */
    static void everyCellAnswers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(4, 6, 4));
        SiloBlock.placeBig(level, core, Direction.NORTH, 4);
        SiloBlockEntity silo = fill(level, core);
        List<String> wrong = new ArrayList<>();
        List<BlockPos> cells = SiloBlock.cells(level, core);
        int put = 0;
        for (BlockPos p : cells) {
            if (SiloBlock.entityAt(level, p) != silo) wrong.add("no silo at " + p.subtract(core));
            for (Direction side : Direction.values()) {
                var in = level.getCapability(Capabilities.Item.BLOCK, p, side);
                if (in == null) { wrong.add("nothing for a hopper at " + p.subtract(core) + " from " + side); continue; }
                if (side == Direction.UP) try (var tx = Transaction.openRoot()) {
                    put += in.insert(ItemResource.of(McSlimeItems.FIRE_PLORT.get()), 1, tx);
                    tx.commit();
                }
                if (PistonBaseBlock.isPushable(level.getBlockState(p), level, p, side, true, side)) wrong.add("a piston could move " + p.subtract(core));
            }
        }
        if (put != cells.size() || silo.totalStored() != 42 + put) wrong.add(put + " of " + cells.size() + " went in, it holds " + silo.totalStored());

        FakePlayer p = RanchMachinesGameTests.player(level, "Farmer");
        silo.insertInto(3, new ItemStack(McSlimeItems.HONEY_PLORT.get(), 9));   // the port to the east, whose first slot is in the frame
        click(p, core, Direction.EAST, 0, 25, 31, ItemStack.EMPTY);
        if (silo.chosenSlot(1) != 4 || silo.countAt(3) != 9) wrong.add("the lowest cell of the port to the east should bring the next slot into its frame and give nothing: " + silo.chosenSlot(1));
        click(p, core, Direction.EAST, 0, 41, 31, ItemStack.EMPTY);
        if (silo.chosenSlot(1) != 3 || silo.chosenSlot(0) != 2) wrong.add("the highest cell should bring it back: " + silo.chosenSlot(1));
        click(p, core, Direction.EAST, 0, 60, 20, ItemStack.EMPTY);
        if (RanchMachinesGameTests.count(p.getInventory(), McSlimeItems.HONEY_PLORT.get()) != 9 || silo.countAt(3) != 0) wrong.add("an empty hand on the tank over that port should take what is in its frame");
        RanchMachinesGameTests.end(helper, wrong);
    }

    /** A silo over the corner of four chunks grows and goes as a whole, too. */
    static void acrossChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = helper.absolutePos(new BlockPos(0, 6, 0)), core = new BlockPos(start.getX() | 15, start.getY(), start.getZ() | 15);
        FakePlayer p = RanchMachinesGameTests.player(level, "Digger");
        List<String> wrong = new ArrayList<>();
        for (BlockPos cell : List.of(new BlockPos(2, 1, 0), new BlockPos(1, 3, 1), new BlockPos(-2, 0, 0))) {
            SiloBlock.placeWhole(level, core, Direction.NORTH, 4);
            fill(level, core);
            SiloBlock.tend(level, core);
            String bad = whole(level, core, Direction.NORTH, 4);
            if (!bad.isEmpty()) wrong.add("over four chunks: " + bad);
            p.gameMode.destroyBlock(core.offset(cell));
            int silos = dropped(level, core, McSlimeItems.SILO_ITEM.get()), stored = dropped(level, core, pink()) + dropped(level, core, pogo());
            if (left(level, core) != 0 || silos != 1 || stored != 42) wrong.add("broken at " + cell + ": " + left(level, core) + " cells left, " + silos + " silos, " + stored + " of 42 stored things");
            loose(level, core).forEach(ItemEntity::discard);
        }
        RanchMachinesGameTests.end(helper, wrong);
    }

    /** What a command or a half-saved world can leave: a hole closes again, a block in a cell makes it small, and cells without a core go. */
    static void mendsItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(4, 6, 4)), hole = core.offset(1, 2, 1);
        SiloBlock.placeBig(level, core, Direction.WEST, 2);
        SiloBlockEntity silo = fill(level, core);
        List<String> wrong = new ArrayList<>();
        level.setBlock(hole, Blocks.AIR.defaultBlockState(), UNHEARD);
        SiloBlock.tend(level, core);
        String bad = whole(level, core, Direction.WEST, 2);
        if (!bad.isEmpty()) wrong.add("a hole should close: " + bad);
        level.setBlock(hole, Blocks.STONE.defaultBlockState(), UNHEARD);
        SiloBlock.tend(level, core);
        if (!small(level, core) || left(level, core) != 3 || !level.getBlockState(hole).is(Blocks.STONE) || !filled(silo)) wrong.add("with a stone in one cell it should be a small one with all it held: " + left(level, core) + " blocks, core " + level.getBlockState(core));
        level.setBlock(hole, Blocks.AIR.defaultBlockState(), UNHEARD);
        SiloBlock.tend(level, core);
        if (!filled(silo) || !whole(level, core, Direction.WEST, 2).isEmpty()) wrong.add("once the stone is gone it should grow again");
        List<BlockPos> cells = SiloBlock.cells(level, core);
        level.setBlock(core, Blocks.AIR.defaultBlockState(), UNHEARD);
        for (BlockPos p : cells) level.getBlockState(p).randomTick(level, p, level.getRandom());
        if (left(level, core) != 0) wrong.add(left(level, core) + " cells are left of a silo without its core");
        RanchMachinesGameTests.end(helper, wrong);
    }
}
