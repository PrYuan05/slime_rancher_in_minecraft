package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GordoSnareBlock;
import com.pryuan.mcslime.block.GordoSnareBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.slime.SlimeFoodRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import org.jetbrains.annotations.Nullable;

/** What the players' games are told about the food in a Gordo snare: they draw that food on its plate (GordoSnareRenderer). */
final class SnareBaitGameTests {
    private SnareBaitGameTests() {}

    /** Two snares side by side, a different food put into each by hand: each tells of its own, also after the world is loaded again, and of none once it is gone. */
    static void shown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos[] places = {new BlockPos(2, 2, 4), new BlockPos(5, 2, 4)};
        Item[] foods = {food("pogofruit"), food("slime_carrot")};
        helper.setBlock(places[0], McSlimeBlocks.NOVICE_GORDO_SNARE.get());
        helper.setBlock(places[1], McSlimeBlocks.MASTER_GORDO_SNARE.get());
        for (BlockPos place : places) if (told(helper, place) != null) { helper.fail("an empty snare tells of " + told(helper, place)); return; }
        for (int i = 0; i < 2; i++) {
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack held = new ItemStack(foods[i], 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            helper.useBlock(places[i], player);
            if (held.getCount() != 1 || !helper.getBlockState(places[i]).getValue(GordoSnareBlock.BAITED)) { helper.fail("the snare did not take " + foods[i]); return; }
        }
        for (int i = 0; i < 2; i++) {
            if (told(helper, places[i]) != foods[i]) { helper.fail("the snare holds " + foods[i] + " and tells of " + told(helper, places[i])); return; }
            BlockPos at = helper.absolutePos(places[i]);
            CompoundTag saved = snare(helper, places[i]).saveWithFullMetadata(level.registryAccess());
            if (!(BlockEntity.loadStatic(at, level.getBlockState(at), saved, level.registryAccess()) instanceof GordoSnareBlockEntity again) || again.baitItem() != foods[i]) {
                helper.fail("a snare with " + foods[i] + " loses it when the world is loaded again"); return;
            }
        }
        // every food there is, one after the other in the same snare
        for (String path : SlimeFoodRegistry.foodPaths()) {
            if (!GordoSnareBlockEntity.isBait(new ItemStack(food(path)))) { helper.fail(path + " is a food but no bait"); return; }
            snare(helper, places[0]).bait(food(path), level.getGameTime());
            if (told(helper, places[0]) != food(path)) { helper.fail("the snare holds " + path + " and tells of " + told(helper, places[0])); return; }
        }
        // no Gordo a novice snare can lure eats ash: the food is gone and the snare stays, empty
        snare(helper, places[0]).bait(food("ash"), level.getGameTime());
        if (snare(helper, places[0]).spring(level) != null) { helper.fail("ash lured a Gordo into a novice snare"); return; }
        BlockState left = helper.getBlockState(places[0]);
        if (!left.is(McSlimeBlocks.NOVICE_GORDO_SNARE.get()) || left.getValue(GordoSnareBlock.BAITED) || told(helper, places[0]) != null) { helper.fail("after a spring for nothing the plate should be empty: " + left); return; }
        // a Gordo came: nothing is left of the snare
        if (snare(helper, places[1]).spring(level) == null || level.getBlockEntity(helper.absolutePos(places[1])) != null) { helper.fail("a sprung snare is used up"); return; }
        helper.succeed();
    }

    private static Item food(String path) { return BuiltInRegistries.ITEM.getValue(McSlimeMod.id(path)); }

    private static GordoSnareBlockEntity snare(GameTestHelper helper, BlockPos place) { return helper.getBlockEntity(place, GordoSnareBlockEntity.class); }

    /** The food in another game's copy of that snare, filled only with what the server sends. */
    private static @Nullable Item told(GameTestHelper helper, BlockPos place) {
        GordoSnareBlockEntity snare = snare(helper, place);
        if (snare.getUpdatePacket() == null) throw helper.assertionException("a snare sends nothing to the players");
        GordoSnareBlockEntity copy = new GordoSnareBlockEntity(snare.getBlockPos(), snare.getBlockState());
        var registries = helper.getLevel().registryAccess();
        copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, snare.getUpdateTag(registries)));
        return copy.baitItem();
    }
}
