package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.GigiProjectorBlockEntity;
import com.pryuan.mcslime.block.UnstableWallBlock;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces;
import com.pryuan.mcslime.mechanic.gigi.GigiPlaces.Place;
import com.pryuan.mcslime.mechanic.gigi.GigiProjectorTalk;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.UUID;

/** The Gigi over a projector that knows where it stands: what she says there, and the way she shows (2026-12-27). */
final class GigiGuideGameTests {
    private GigiGuideGameTests() {}

    private static GigiProjectorBlockEntity lamp(ServerLevel level, BlockPos p, String place) {
        for (BlockPos q : BlockPos.betweenClosed(p, p.above(3))) level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(p.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(p, McSlimeBlocks.GIGI_PROJECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        GigiProjectorBlockEntity lamp = (GigiProjectorBlockEntity) level.getBlockEntity(p);
        lamp.setPlace(place);
        return lamp;
    }

    private static FakePlayer player(ServerLevel level, BlockPos lamp, String name) {
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
        p.setPos(Vec3.atBottomCenterOf(lamp).add(2, 0, 0));
        return p;
    }

    private static String key(Component c) {
        return c == null ? null : c.getContents() instanceof TranslatableContents t ? t.getKey().replace("dialogue.mcslime.gigi.projector.", "") : c.toString();
    }

    private static void says(GameTestHelper helper, Component what, String expected) {
        helper.assertTrue(expected == null ? what == null : expected.equals(key(what)), "she should say " + expected + ", not " + key(what));
    }

    private static void points(GameTestHelper helper, FakePlayer p, ProgressionSavedData data, BlockPos expected, String when) {
        BlockPos at = GigiProjectorTalk.look(p, data);
        helper.assertTrue(expected == null ? at == null : expected.equals(at), when + " she should point at " + expected + ", not " + at);
    }

    private static BlockPos there(Place place, BlockPos lamp, int x, int y, int z) {
        return lamp.offset(new BlockPos(x, y, z).subtract(place.lamp()));
    }

    /** The whole way from one projector: blueprint, wall, bell, the other zones, the core, and then no more. */
    static void showsTheWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Place ww = GigiPlaces.WATERWORKS;
        BlockPos p = helper.absolutePos(new BlockPos(6, 210, 6)), wall = there(ww, p, -265, 78, 228), core = there(ww, p, 25, 119, -540);
        GigiProjectorBlockEntity lamp = lamp(level, p, ww.id());
        level.setBlock(wall, McSlimeBlocks.UNSTABLE_WALL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        FakePlayer sp = player(level, p, "TestGigiWay");
        ProgressionSavedData data = new ProgressionSavedData();
        try {
            helper.assertTrue(GigiProjectorTalk.talk(level, sp, lamp), "she knows this place, so there is a talk");
            says(helper, GigiProjectorTalk.answer(sp, "here", data), "here.ww_corridor");
            points(helper, sp, data, null, "before she is asked for the way");
            says(helper, GigiProjectorTalk.answer(sp, "go", data), "go.nullifier");
            points(helper, sp, data, core, "without the blueprint");
            data.unlockFlag(GigiEntity.FLAG_NULLIFIER_UNLOCKED);
            points(helper, sp, data, wall, "with the blueprint");
            level.setBlock(wall, level.getBlockState(wall).setValue(UnstableWallBlock.OPEN, true), Block.UPDATE_CLIENTS);
            BlockPos bell = there(ww, p, -282, 79, 228);
            points(helper, sp, data, bell, "once the wall is open");
            level.setBlock(wall, level.getBlockState(wall).setValue(UnstableWallBlock.OPEN, false), Block.UPDATE_CLIENTS);
            points(helper, sp, data, bell, "when the wall shuts behind the player");
            says(helper, GigiProjectorTalk.answer(sp, "go", data), "go.ww_corridor.wall");   // asked anew, before the shut wall
            data.unlockFlag("harmonizer:blue");
            points(helper, sp, data, null, "with this zone's bell rung");
            says(helper, GigiProjectorTalk.answer(sp, "here", data), "here.rung");
            says(helper, GigiProjectorTalk.answer(sp, "go", data), "go.others");
            for (String c : PurificationBattleManager.HARMONIZER_COLORS) data.unlockFlag("harmonizer:" + c);
            points(helper, sp, data, core, "with all the bells rung");
            data.setLabyrinthStabilized(true);
            points(helper, sp, data, null, "when all is done");
            says(helper, GigiProjectorTalk.answer(sp, "here", data), "here.calm");
            says(helper, GigiProjectorTalk.answer(sp, "go", data), "go.calm");
            says(helper, GigiProjectorTalk.answer(sp, "leave", data), null);
            says(helper, GigiProjectorTalk.answer(sp, "here", data), null);
        } finally {
            GigiProjectorTalk.forget(sp);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(wall, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.succeed();
    }

    /** The other two: a step is behind one who has come there, and one whose later step is done; and she tells about herself only in the Dreamland. */
    static void knowsHerPlaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos p = helper.absolutePos(new BlockPos(2, 218, 2));
        Place dream = GigiPlaces.DREAM, sky = GigiPlaces.SKY;
        FakePlayer sp = player(level, p, "TestGigiPlaces");
        ProgressionSavedData data = new ProgressionSavedData();
        data.unlockFlag(GigiEntity.FLAG_NULLIFIER_UNLOCKED);
        try {
            GigiProjectorTalk.talk(level, sp, lamp(level, p, dream.id()));
            says(helper, GigiProjectorTalk.answer(sp, "go", data), "go.dream_garden_entrance.balcony");
            BlockPos balcony = there(dream, p, -193, 162, -211), hall = there(dream, p, -212, 144, -230), wall = there(dream, p, -267, 145, -307);
            points(helper, sp, data, balcony, "in the Dreamland");
            for (int i = 1; i <= 4; i++) says(helper, GigiProjectorTalk.answer(sp, "about", data), "about." + i);
            helper.assertTrue(GigiProjectorTalk.window(dream, Component.empty(), 4).actions().size() == 3, "with nothing more to tell there should be no button for it");
            sp.setPos(Vec3.atBottomCenterOf(balcony));
            points(helper, sp, data, hall, "from the balcony on");
            sp.setPos(Vec3.atBottomCenterOf(p));
            points(helper, sp, data, hall, "back at the projector");
            sp.setPos(Vec3.atBottomCenterOf(hall));
            points(helper, sp, data, wall, "in the hall");
            sp.setPos(Vec3.atBottomCenterOf(p));
            says(helper, GigiProjectorTalk.answer(sp, "go", data), "go.dream_garden_entrance.balcony");
            sp.setPos(Vec3.atBottomCenterOf(hall));
            points(helper, sp, data, wall, "to one who took another way in");
            sp.setPos(Vec3.atBottomCenterOf(p));
            says(helper, GigiProjectorTalk.answer(sp, "go", data), "go.dream_garden_entrance.balcony");
            data.unlockFlag(GigiPlaces.DREAM_DOOR);
            points(helper, sp, data, wall, "with the door of light open");

            GigiProjectorTalk.talk(level, sp, lamp(level, p, sky.id()));
            says(helper, GigiProjectorTalk.answer(sp, "go", new ProgressionSavedData()), "go.sky_mid_courtyard.stairs");   // no unstable wall on this way
            data.unlockFlag(RisingRoute.SWITCH_ROOM);
            points(helper, sp, data, there(sky, p, 63, 118, -115), "with the switch room's button pressed");
            data.unlockFlag(RisingRoute.CORE_ROAD);
            points(helper, sp, data, there(sky, p, 62, 79, -50), "with the road to be seen");
            says(helper, GigiProjectorTalk.answer(sp, "about", data), null);

            GigiProjectorTalk.talk(level, sp, lamp(level, p, sky.id()));
            sp.setPos(Vec3.atBottomCenterOf(p).add(11, 0, 0));
            says(helper, GigiProjectorTalk.answer(sp, "go", data), null);
        } finally {
            GigiProjectorTalk.forget(sp);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.succeed();
    }

    /** The place is saved with the lamp, one without a place talks as before, and her window can be sent. */
    static void placeIsSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos p = helper.absolutePos(new BlockPos(2, 226, 2));
        FakePlayer sp = player(level, p, "TestGigiSaved");
        GigiProjectorBlockEntity lamp = lamp(level, p, GigiPlaces.SKY.id());
        var saved = lamp.saveWithFullMetadata(level.registryAccess());
        helper.assertTrue(BlockEntity.loadStatic(p, level.getBlockState(p), saved, level.registryAccess()) instanceof GigiProjectorBlockEntity again && again.place().equals(GigiPlaces.SKY.id()), "the place is lost: " + saved);
        lamp.shine(level, true);
        ProgressionSavedData data = new ProgressionSavedData();
        lamp.shown().interactWithPlayer(level, sp, ItemStack.EMPTY, data);
        says(helper, GigiProjectorTalk.answer(sp, "here", data), "here.sky_mid_courtyard");
        GigiProjectorTalk.forget(sp);
        for (String none : new String[]{"", "nowhere"}) {
            lamp.setPlace(none);
            helper.assertFalse(GigiProjectorTalk.talk(level, sp, lamp), "a lamp that stands \"" + none + "\" has no talk of its own");
        }
        helper.assertFalse(lamp.saveWithFullMetadata(level.registryAccess()).toString().contains("\"\""), "no place is not written down");
        helper.assertTrue(GigiProjectorTalk.onClick(sp, McSlimeMod.id("gigi/projector/go")), "that is an answer to her, though she has not asked");
        points(helper, sp, data, null, "without a talk");
        helper.assertFalse(GigiProjectorTalk.onClick(sp, McSlimeMod.id("gigi/start")), "that is none");

        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        for (Place place : GigiPlaces.ALL) {
            Dialog window = GigiProjectorTalk.window(place, Component.empty(), 0);
            var written = Dialog.DIRECT_CODEC.encodeStart(ops, window).getOrThrow();
            Dialog back = Dialog.DIRECT_CODEC.parse(ops, written).getOrThrow();
            helper.assertTrue(((MultiActionDialog) back).actions().size() == (place.about() ? 4 : 3) && !back.common().pause(), "her window came back changed: " + written);
        }
        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeed();
    }
}
