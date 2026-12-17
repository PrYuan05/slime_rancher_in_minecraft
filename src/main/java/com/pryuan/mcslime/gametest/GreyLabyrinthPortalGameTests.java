package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.GreyLabyrinthPortalBlockEntity;
import com.pryuan.mcslime.block.RefineryBlockEntity;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.economy.RefineryBlueprints;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.UUID;

/**
 * 光影 session: SR2's Grey Labyrinth Portal gadget. A fake player is only moved, never across dimensions (see
 * McSlimeGameTests#testHomePortalTeleport), so the dwell test checks it was set down at the Sky landing's coordinates.
 */
final class GreyLabyrinthPortalGameTests {
    private GreyLabyrinthPortalGameTests() {}

    private static FakePlayer player(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        FakePlayer sp = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
        level.addNewPlayer(sp);
        return sp;
    }

    private static void place(GameTestHelper helper, BlockPos abs, FakePlayer sp) {
        var block = McSlimeBlocks.GREY_LABYRINTH_PORTAL.get();
        var state = block.defaultBlockState();
        helper.getLevel().setBlock(abs, state, 3);
        block.setPlacedBy(helper.getLevel(), abs, state, sp, ItemStack.EMPTY);
    }

    /**
     * Standing on it for the dwell sends the player. With a labyrinth level (in game) they are set down on the Sky's
     * portal landing (LabyrinthLayout.PORTAL_LANDING); the GameTest server has none, so there the send is recorded.
     */
    static void dwellSendsToTheSkyLanding(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestGreyPortal");
        BlockPos a = helper.absolutePos(new BlockPos(2, 1, 2));
        place(helper, a, sp);
        com.pryuan.mcslime.world.archipelago.PortalNetwork.reset(sp);
        sp.setPos(a.getX() + 0.5, a.getY() + com.pryuan.mcslime.block.GreyLabyrinthPortalBlock.STAND_Y, a.getZ() + 0.5);
        sp.setNoGravity(true);
        boolean hasLab = helper.getLevel().getServer().getLevel(LabyrinthDimension.LEVEL) != null;
        var real = GreyLabyrinthPortalBlockEntity.send;
        java.util.concurrent.atomic.AtomicInteger sent = new java.util.concurrent.atomic.AtomicInteger();
        if (!hasLab) GreyLabyrinthPortalBlockEntity.send = p -> p == sp ? sent.incrementAndGet() > 0 : real.test(p);
        BlockPos want = LabyrinthDimension.skyLandingPos();
        helper.succeedWhen(() -> {
            if (hasLab) {
                helper.assertTrue(sp.blockPosition().equals(want), "not set down on the Sky landing " + want + " (at " + sp.blockPosition() + ")");
            } else {
                helper.assertTrue(sent.get() == 1, "sent " + sent.get() + " times");
            }
            GreyLabyrinthPortalBlockEntity.send = real;
            helper.getLevel().removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        });
    }

    /** SR2: one per player. Placing a second takes the first up and hands it back. */
    static void onlyOnePerPlayer(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestGreyPortalOne");
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(new BlockPos(1, 1, 1)), b = helper.absolutePos(new BlockPos(5, 1, 5));
        place(helper, a, sp);
        place(helper, b, sp);
        helper.assertTrue(level.getBlockState(a).isAir(), "the first portal still stands");
        helper.assertTrue(level.getBlockState(b).is(McSlimeBlocks.GREY_LABYRINTH_PORTAL.get()), "the second portal is gone");
        helper.assertTrue(sp.getInventory().countItem(McSlimeItems.GREY_LABYRINTH_PORTAL.get()) == 1, "the first portal was not handed back");
        helper.assertTrue(GlobalPos.of(level.dimension(), b).equals(GreyLabyrinthPortalBlockEntity.Placed.get(level).of(sp.getUUID())),
                "the record does not point at the second portal");
        // another player's portal is theirs: placing it leaves this player's alone
        FakePlayer other = player(helper, "TestGreyPortalTwo");
        BlockPos c = helper.absolutePos(new BlockPos(1, 1, 5));
        place(helper, c, other);
        helper.assertTrue(level.getBlockState(b).is(McSlimeBlocks.GREY_LABYRINTH_PORTAL.get()), "another player's portal took this one up");
        level.removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        level.removePlayerImmediately(other, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    /** SR2: anywhere but inside the Grey Labyrinth. */
    static void refusedInsideTheLabyrinth(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestGreyPortalPlace");
        for (int x = 0; x <= 4; x++) {   // solid ground under the 3 x 3, so the click lands on top of it
            for (int z = 0; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE);
                for (int y = 1; y <= 2; y++) helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
            }
        }
        ItemStack stack = new ItemStack(McSlimeItems.GREY_LABYRINTH_PORTAL.get());
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at.below(), false);
        var block = McSlimeBlocks.GREY_LABYRINTH_PORTAL.get();
        helper.assertTrue(block.getStateForPlacement(new BlockPlaceContext(helper.getLevel(), sp, InteractionHand.MAIN_HAND, stack, hit)) != null,
                "refused outside the labyrinth: " + around(helper.getLevel(), at));
        helper.assertFalse(com.pryuan.mcslime.block.GreyLabyrinthPortalBlock.placeableIn(LabyrinthDimension.LEVEL), "placeable inside the labyrinth");
        // the pad's plates cover the 3 x 3 around it: a block beside it, or where the screen stands, refuses it
        helper.setBlock(new BlockPos(3, 1, 3), net.minecraft.world.level.block.Blocks.STONE);
        helper.assertTrue(block.getStateForPlacement(new BlockPlaceContext(helper.getLevel(), sp, InteractionHand.MAIN_HAND, stack, hit)) == null,
                "placed with a block on its plates");
        helper.setBlock(new BlockPos(3, 1, 3), net.minecraft.world.level.block.Blocks.SHORT_GRASS);
        helper.assertTrue(block.getStateForPlacement(new BlockPlaceContext(helper.getLevel(), sp, InteractionHand.MAIN_HAND, stack, hit)) != null,
                "refused over grass, which a block replaces");
        ServerLevel lab = helper.getLevel().getServer().getLevel(LabyrinthDimension.LEVEL);
        if (lab != null) {   // in game; the GameTest server has no labyrinth level
            helper.assertTrue(block.getStateForPlacement(new BlockPlaceContext(lab, sp, InteractionHand.MAIN_HAND, stack, hit)) == null,
                    "placed inside the labyrinth");
        }
        helper.getLevel().removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    private static String around(ServerLevel level, BlockPos at) {
        StringBuilder b = new StringBuilder();
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    var st = level.getBlockState(at.offset(dx, dy, dz));
                    if (!st.isAir()) b.append(dx).append(',').append(dy).append(',').append(dz).append('=').append(st.getBlock().getDescriptionId()).append(' ');
                }
            }
        }
        return b.toString();
    }

    /** The Refinery recipe stays locked until the blueprint is learned; learning uses it up; a second one is kept. */
    static void blueprintUnlocksTheRecipe(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestGreyPortalBlueprint");
        BlockPos refPos = new BlockPos(4, 2, 2);
        helper.setBlock(refPos, McSlimeBlocks.REFINERY.get());
        RefineryBlockEntity ref = helper.getBlockEntity(refPos, RefineryBlockEntity.class);
        for (String m : new String[]{"mcslime:sloomber_plort", "mcslime:tangle_plort", "mcslime:magma_comb", "mcslime:black_indigonium"}) {
            ref.depositMaterial(m, 20);
        }
        sp.getData(McSlimeAttachments.EMERALD_POUCH).deposit(200);
        helper.assertTrue(RefineryBlueprints.locked(sp, "grey_labyrinth_portal"), "unlocked before the blueprint");
        helper.assertFalse(ref.craftRecipe(sp, "grey_labyrinth_portal"), "crafted without the blueprint");
        helper.assertTrue(!RefineryBlueprints.locked(sp, "resource_detector"), "a recipe with no blueprint is locked");

        ItemStack bp = new ItemStack(McSlimeItems.GREY_LABYRINTH_PORTAL_BLUEPRINT.get(), 1);
        sp.setItemInHand(InteractionHand.MAIN_HAND, bp);
        InteractionResult r = bp.use(helper.getLevel(), sp, InteractionHand.MAIN_HAND);
        helper.assertTrue(r.consumesAction(), "learning failed: " + r);
        helper.assertTrue(sp.getMainHandItem().isEmpty(), "the blueprint was not used up");
        helper.assertFalse(RefineryBlueprints.locked(sp, "grey_labyrinth_portal"), "still locked after learning");
        ItemStack again = new ItemStack(McSlimeItems.GREY_LABYRINTH_PORTAL_BLUEPRINT.get(), 1);
        sp.setItemInHand(InteractionHand.MAIN_HAND, again);
        again.use(helper.getLevel(), sp, InteractionHand.MAIN_HAND);
        helper.assertTrue(sp.getMainHandItem().getCount() == 1, "a blueprint already known was used up");

        helper.assertTrue(ref.craftRecipe(sp, "grey_labyrinth_portal"), "could not craft after learning");
        helper.assertTrue(sp.getInventory().countItem(McSlimeItems.GREY_LABYRINTH_PORTAL.get()) >= 1, "no portal from the Refinery");
        helper.getLevel().removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    /** The Shadow plort collector's hand-out: the blueprint item lands in the player's inventory. */
    static void collectorGivesTheBlueprint(GameTestHelper helper) {
        FakePlayer sp = player(helper, "TestGreyPortalGive");
        RefineryBlueprints.giveGreyLabyrinthPortal(sp);
        helper.assertTrue(sp.getInventory().countItem(McSlimeItems.GREY_LABYRINTH_PORTAL_BLUEPRINT.get()) == 1, "no blueprint handed out");
        helper.getLevel().removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    /**
     * #171's right-click item had the same id: a stack saved in a player's inventory or a chest before this change
     * loads as the placeable portal, and placing it puts the block down.
     */
    static void oldItemStacksLoadAsThePortal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CompoundTag saved = new CompoundTag();
        saved.putString("id", "mcslime:grey_labyrinth_portal");
        saved.putInt("count", 1);
        ItemStack loaded = ItemStack.CODEC.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), saved)
                .getOrThrow(e -> new IllegalStateException("old stack did not load: " + e));
        helper.assertTrue(loaded.getItem() instanceof BlockItem bi && bi.getBlock() == McSlimeBlocks.GREY_LABYRINTH_PORTAL.get(),
                "the old item loaded as " + loaded.getItem());
        FakePlayer sp = player(helper, "TestGreyPortalOld");
        sp.setItemInHand(InteractionHand.MAIN_HAND, loaded);
        helper.setBlock(new BlockPos(3, 1, 3), net.minecraft.world.level.block.Blocks.STONE);
        BlockPos floor = helper.absolutePos(new BlockPos(3, 1, 3));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        loaded.useOn(new net.minecraft.world.item.context.UseOnContext(sp, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(level.getBlockState(floor.above()).is(McSlimeBlocks.GREY_LABYRINTH_PORTAL.get()), "placing the old stack put no portal down");
        level.removePlayerImmediately(sp, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }
}
