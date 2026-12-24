package com.pryuan.mcslime.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.block.EnergyConduitBlock;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock.BellColor;
import com.pryuan.mcslime.item.VacpackItem;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.LinkNodeManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.vacpack.VacHotbar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** The Labyrinth's great bell: whole or not at all, rung by what the Vacpack shoots, one progress with the small Harmonizers (2026-12-24). */
final class BigBellGameTests {
    private BigBellGameTests() {}

    private static final int R = 9, CELLS = LabyrinthBigBellBlock.WIDE * LabyrinthBigBellBlock.HIGH * LabyrinthBigBellBlock.WIDE;

    private static boolean isBell(BlockState s) {
        return s.is(McSlimeBlocks.LABYRINTH_BIG_BELL.get()) || s.is(McSlimeBlocks.LABYRINTH_BIG_BELL_PART.get());
    }

    private static Map<BlockPos, BlockState> found(ServerLevel level, BlockPos c) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -R, -R), c.offset(R, R, R))) if (isBell(level.getBlockState(p))) out.put(p.immutable(), level.getBlockState(p));
        return out;
    }

    private static void clear(ServerLevel level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -R, -R), c.offset(R, R, R)))
            if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static boolean rung(ServerLevel level, BlockPos main) {
        BlockState s = level.getBlockState(main);
        return s.is(McSlimeBlocks.LABYRINTH_BIG_BELL.get()) && s.getValue(LabyrinthBigBellBlock.ACTIVE);
    }

    private static void lay(ServerLevel level, BlockPos main, BellColor color, int flags) {
        LabyrinthBigBellBlock.cells(main, color, Direction.EAST).forEach((p, s) -> level.setBlock(p, s, flags));
    }

    /** On a floor, a wall and a ceiling, from every side: 54 cells or, with one spot taken, none. Turned as a structure is it stays a bell; without any one cell it is gone. There is room to stand under it. */
    static void byHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 180, 0));
        for (Direction look : Direction.Plane.HORIZONTAL) for (Direction face : new Direction[] {Direction.UP, look.getOpposite(), Direction.DOWN}) {
            String how = "looking " + look + " at the " + face + " side";
            BlockPos main = face == Direction.UP ? c : face == Direction.DOWN ? c.below(5) : c.relative(face);
            for (BlockPos taken : new BlockPos[] {main, main.offset(1, 5, -1), main.offset(-1, 2, 0), null}) {
                clear(level, c);
                level.setBlock(c.relative(face, -1), Blocks.STONE.defaultBlockState(), 3);
                if (taken != null) level.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
                if (taken != null && taken.equals(c)) continue;   // that would be a click on another block
                Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                Vec3 from = Vec3.atBottomCenterOf(c.relative(look, -7));
                player.setPos(from.x, from.y, from.z);
                player.setYRot(look.toYRot());
                player.setYHeadRot(look.toYRot());
                ItemStack stack = new ItemStack(McSlimeItems.bigBell(BellColor.VIOLET));
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                BlockPos on = c.relative(face, -1);
                stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false)));
                Map<BlockPos, BlockState> is = found(level, c);
                helper.assertTrue(taken == null || is.isEmpty(), how + ": with " + taken + " taken nothing may go down, not " + is.size() + " cells");
                helper.assertTrue(taken != null || is.size() == CELLS && is.equals(LabyrinthBigBellBlock.cells(main, BellColor.VIOLET, look.getOpposite())), how + ": not whole, " + is.size() + " cells");
            }
        }
        Map<BlockPos, BlockState> is = found(level, c);
        for (Rotation r : Rotation.values()) for (Mirror m : Mirror.values()) {
            Map<BlockPos, BlockState> to = new HashMap<>();
            BlockPos[] main = {null};
            is.forEach((p, s) -> {
                BlockPos q = p.subtract(c);
                q = new BlockPos(m == Mirror.FRONT_BACK ? -q.getX() : q.getX(), q.getY(), m == Mirror.LEFT_RIGHT ? -q.getZ() : q.getZ()).rotate(r);
                BlockState t = s.mirror(m).rotate(r);
                to.put(q, t);
                if (t.is(McSlimeBlocks.LABYRINTH_BIG_BELL.get())) main[0] = q;
            });
            helper.assertTrue(to.equals(LabyrinthBigBellBlock.cells(main[0], BellColor.VIOLET, to.get(main[0]).getValue(LabyrinthBigBellBlock.FACING))), "it falls apart when it is " + m + " and " + r);
        }
        // someone 1.8 high can stand under it, beside the clapper, and only there
        clear(level, c);
        lay(level, c, BellColor.RED, 3);
        Vec3 axis = Vec3.atBottomCenterOf(c);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            AABB man = AABB.ofSize(axis.relative(d, 1).add(0, 0.9, 0), 0.6, 1.8, 0.6);
            helper.assertTrue(level.noCollision(man), "nobody can stand under it, " + d + " of the clapper");
            helper.assertFalse(level.noCollision(man.move(0, 1.5, 0)), "there is no bell over someone " + d + " of the clapper");
            helper.assertFalse(level.noCollision(man.move(Vec3.ZERO.relative(d, -1))), "the clapper is not solid");
        }
        for (BlockPos gone : LabyrinthBigBellBlock.cells(c, BellColor.RED, Direction.EAST).keySet()) {
            clear(level, c);
            lay(level, c, BellColor.RED, 3);
            helper.assertTrue(found(level, c).size() == CELLS, "laid");
            level.removeBlock(gone, false);
            helper.assertTrue(found(level, c).isEmpty(), "without " + gone.subtract(c).toShortString() + " there are still " + found(level, c).size() + " cells");
        }
        clear(level, c);
        helper.succeed();
    }

    /** Great and small bells count as one, each colour once; no battle starts. */
    static void countsWithTheSmallOnes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 150, 0));
        ProgressionSavedData data = ProgressionSavedData.get(level);
        boolean battle = data.isPurificationActive();
        List<Block> small = List.of(McSlimeBlocks.HARMONIZER_GOLD.get(), McSlimeBlocks.HARMONIZER_BLUE.get(), McSlimeBlocks.HARMONIZER_RED.get(), McSlimeBlocks.HARMONIZER_VIOLET.get(), McSlimeBlocks.HARMONIZER_EMERALD.get());
        for (BellColor color : BellColor.values()) {
            clear(level, c);
            String id = color.getSerializedName();
            HarmonizerBlock old = (HarmonizerBlock) small.get(color.ordinal());
            helper.assertTrue(old.getColorId().equals(id), id + " is the name of a small bell too");
            List<String> before = PurificationBattleManager.missingHarmonizers(data);
            lay(level, c, color, 3);
            level.setBlock(c.offset(4, 0, 0), old.defaultBlockState(), 3);
            if (color.ordinal() % 2 == 0) {
                helper.assertTrue(LabyrinthBigBellBlock.ring(level, c, new Vec3(1, 0, 0), null), "a bell should ring");
                helper.assertFalse(LabyrinthBigBellBlock.ring(level, c, new Vec3(1, 0, 0), null), "struck again at once it should not sound");
                old.ring(level, c.offset(4, 0, 0), level.getBlockState(c.offset(4, 0, 0)), null);
            } else {
                old.ring(level, c.offset(4, 0, 0), level.getBlockState(c.offset(4, 0, 0)), null);
                helper.assertTrue(LabyrinthBigBellBlock.ring(level, c, new Vec3(0, 0, -1), null), "a bell should ring");
            }
            helper.assertTrue(rung(level, c) && LinkNodeManager.isUnlocked(level, PurificationBattleManager.harmonizerFlag(id)), id + " should be lit and counted");
            List<String> after = new java.util.ArrayList<>(before);
            after.remove(id);
            helper.assertTrue(PurificationBattleManager.missingHarmonizers(data).equals(after), id + ": missing " + before + ", then " + PurificationBattleManager.missingHarmonizers(data));
        }
        helper.assertTrue(PurificationBattleManager.missingHarmonizers(data).isEmpty() && data.isPurificationActive() == battle, "all rung, and no battle started");
        clear(level, c);
        helper.succeed();
    }

    /** Laid in a world where its colour had been rung by the small bell, it lights up by itself; another colour's stays dark. */
    static void ofAnOldWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 165, 0));
        ProgressionSavedData data = ProgressionSavedData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"unlocked_flags\":[\"harmonizer:blue\"]}")).getOrThrow();
        for (BellColor color : List.of(BellColor.BLUE, BellColor.RED)) {
            clear(level, c);
            lay(level, c, color, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);   // as a chunk is read: no block is told
            LabyrinthBigBellBlock.recall(level, c, data);
            helper.assertTrue(rung(level, c) == (color == BellColor.BLUE), color + " is " + (rung(level, c) ? "lit" : "dark"));
        }
        helper.assertTrue(PurificationBattleManager.missingHarmonizers(data).size() == 4, "looking must not count anything");
        clear(level, c);
        helper.succeed();
    }

    /** Ringing it lights the conduits in the floor under it, over the edge of a chunk too, and all its cells stand on both sides of that. */
    static void lightsItsConduits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos from = helper.absolutePos(new BlockPos(4, 120, 2));
        BlockPos main = new BlockPos((from.getX() + 15 >> 4) * 16 - 1, from.getY(), from.getZ());   // its middle in the last row of a chunk
        List<BlockPos> line = List.of(main.offset(2, -2, 0), main.offset(3, -2, 1), main.offset(4, -2, 1)), other = List.of(main.offset(-4, -2, 0), main.offset(-5, -2, 0));
        PrismaPlortGameTests.whenLive(helper, helper.relativePos(main), () -> {
            for (List<BlockPos> l : List.of(line, other)) for (BlockPos p : l) level.setBlock(p, McSlimeBlocks.ENERGY_CONDUIT.get().defaultBlockState(), 3);
            lay(level, main, BellColor.GOLD, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
        }, (t, done) -> {
            if (t == 5) {
                helper.assertTrue(found(level, main).size() == CELLS, "all its cells, on both sides of the edge");
                helper.assertTrue(level.getBlockState(line.getFirst()).getValue(EnergyConduitBlock.POWERED) == rung(level, main), "dark before it rings");
                LabyrinthBigBellBlock.ring(level, main, new Vec3(1, 0, 0), null);
            }
            if (t != 12) return;
            for (BlockPos p : line) helper.assertTrue(level.getBlockState(p).getValue(EnergyConduitBlock.POWERED), "conduit " + p.subtract(main).toShortString() + " should be lit");
            for (BlockPos p : other) helper.assertFalse(level.getBlockState(p).getValue(EnergyConduitBlock.POWERED), "a line that does not reach it stays dark");
            level.removeBlock(main.above(3), false);
            for (BlockPos p : line) helper.assertFalse(level.getBlockState(p).getValue(EnergyConduitBlock.POWERED), "its bell is gone");
            for (List<BlockPos> l : List.of(line, other)) for (BlockPos p : l) level.removeBlock(p, false);
            done.run();
        });
    }

    /** What is shot, from the side and from below: each rings it once and falls down, none sticks to it. */
    private static final List<String> SHOTS = List.of("item:minecraft:apple", "item:minecraft:cobblestone", "item:mcslime:beach_ball", "slime:pink", "chicken:hen_hen");
    private static final int EACH = 24;

    static void struckByShots(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = helper.absolutePos(new BlockPos(2, 135, 2));
        BlockPos main = new BlockPos((o.getX() >> 4) * 16 + 7, o.getY(), (o.getZ() >> 4) * 16 + 11);   // it and the shooter in one chunk
        AABB room = new AABB(main).inflate(12);
        FakePlayer p = new FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "BellShooter"));
        int[] heard = {0};
        StringBuilder path = new StringBuilder();   // where the shot was, seen from the bell's main block
        Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> {
            if (e.getLevel() == level && e.getSound() != null && room.contains(e.getPosition())
                    && (e.getSound().value() == McSlimeSounds.LABYRINTH_BELL_ACTIVATE.get() || e.getSound().value() == McSlimeSounds.LABYRINTH_BELL_RING_PRIMARY.get())) heard[0]++;
        };
        Runnable reset = () -> {
            for (Entity e : level.getEntitiesOfClass(Entity.class, room, e -> !(e instanceof Player))) e.discard();
            clear(level, main);
            lay(level, main, BellColor.EMERALD, 3);
            p.getInventory().clearContent();
            heard[0] = 0;
            path.setLength(0);
        };
        PrismaPlortGameTests.whenLive(helper, helper.relativePos(main), () -> { NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, ear); reset.run(); }, (t, done) -> {
            int shot = t / EACH, now = t % EACH, plain = SHOTS.size() * 2;
            boolean past = shot == plain, water = shot == plain + 1, below = shot < plain && shot % 2 == 1;
            String what = past ? "an apple that flies past" : water ? "water" : SHOTS.get(Math.min(shot, plain - 1) / 2) + (below ? " from below" : " from the side");
            if (now == 0) reset.run();
            if (now == 3) {
                p.setPos(main.getX() + (past ? 3.5 : 0.5), main.getY() + (below ? -5 : 1.5), main.getZ() + (below ? 0.5 : -5.5));
                p.setYRot(0);   // south, to the bell
                p.setXRot(below ? -90 : 0);
                if (water) {
                    p.setPos(main.getX() + 0.5, main.getY() + 1.5, main.getZ() - 2.5);
                    var vac = p.getData(McSlimeAttachments.VACPACK_DATA);
                    vac.setHasWaterTank(true);
                    vac.setWaterAmount(10);
                    for (int i = 0; i < 8 && !vac.isWaterSlotSelected(); i++) vac.cycleSlot(1);
                    helper.assertTrue(vac.isWaterSlotSelected(), "could not select the water tank");
                } else {
                    VacHotbar.tryInsert(p, past ? SHOTS.getFirst() : SHOTS.get(shot / 2), 1);
                    helper.assertFalse(p.getInventory().getItem(VacHotbar.FIRST).isEmpty(), what + ": nothing to shoot");
                }
                VacpackItem.shootFromVacpack(level, p);
                for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, room))
                    helper.assertTrue(mob.isPersistenceRequired(), what + ": the game would remove it as soon as its player is far away");
            }
            if (now >= 3 && now < 12) for (Entity e : level.getEntitiesOfClass(Entity.class, room, e -> !(e instanceof Player))) {
                var at = e.position().subtract(main.getX(), main.getY(), main.getZ());
                path.append(String.format(java.util.Locale.ROOT, " %d:%s(%.2f %.2f %.2f)", now, e.getType().toShortString(), at.x, at.y, at.z));
            }
            if (now != EACH - 1) return;
            boolean should = !past && !water;
            helper.assertTrue(heard[0] == (should ? 1 : 0) && rung(level, main) == should, what + ": rang " + heard[0] + " times, " + (rung(level, main) ? "lit" : "dark") + "; its way:" + path);
            helper.assertTrue(found(level, main).size() == CELLS && BlockPos.betweenClosedStream(new AABB(main).inflate(8)).noneMatch(q -> level.getBlockState(q).is(Blocks.COBBLESTONE)), what + " must not stick to it");
            if (!water) helper.assertTrue(p.getInventory().getItem(VacHotbar.FIRST).isEmpty(), what + " was not shot");
            if (should) helper.assertTrue(level.getEntitiesOfClass(Entity.class, room.expandTowards(0, -40, 0), e -> !(e instanceof Player)).size() == 1, what + " should still be there");
            if (!water) return;
            NeoForge.EVENT_BUS.unregister(ear);
            clear(level, main);
            done.run();
        });
    }
}
