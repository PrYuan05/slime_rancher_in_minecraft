package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.ShadowPotBlock;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.mechanic.ShadowProjectileHandler;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnRules;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable;
import com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSpawnTable.Zone;
import com.pryuan.mcslime.world.labyrinth.spawn.SpawnPointSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GameTests for the Grey Labyrinth slime spawner (GREY_LABYRINTH_SPEC 5.2 / 5.3). The GameTest server has no
 * labyrinth dimension, so these drive {@link LabyrinthSlimeSpawner#topUp} with a fixed {@link SpawnPointSource}
 * that stands in for the labyrinth biomes (one stone pad per zone).
 */
final class LabyrinthSpawnGameTests {

    /** Relative pad offsets from the player: all 16-48 blocks away and outside the forward (+Z) view cone. */
    private static final int[][] PADS = {{24, 0}, {-24, 0}, {0, -24}, {17, -17}, {-17, -17}};
    private static final Zone[] PAD_ZONES = {Zone.LAVA_DEPTHS, Zone.WATERWORKS, Zone.IMPOSSIBLE_SKY, Zone.DREAM_LAND, Zone.TERRARIUM};

    /** Eight 15 s top-up cycles around a player: slimes appear, every one belongs to its pad's zone table. */
    static void spawnerTwoMinutes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // 120 blocks up, so the slimes of the other tests running beside this one don't count towards the player's 8
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1)).above(120);
        var player = new net.neoforged.neoforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "LabSpawnTest"));
        player.snapTo(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5, 0F, 0F);   // yaw 0 looks +Z
        List<BlockPos> pads = new ArrayList<>();
        for (int[] o : PADS) {
            BlockPos c = origin.offset(o[0], 0, o[1]);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                level.setBlockAndUpdate(c.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(c.offset(dx, 1, dz), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(c.offset(dx, 2, dz), Blocks.AIR.defaultBlockState());
            }
            pads.add(c.above());
        }
        int[] cycle = {0};
        SpawnPointSource fixed = (lvl, p, r) -> {
            List<SpawnPointSource.SpawnPoint> out = new ArrayList<>();
            for (int i = 0; i < pads.size(); i++) {
                int k = (i + cycle[0]) % pads.size();
                out.add(new SpawnPointSource.SpawnPoint(pads.get(k), PAD_ZONES[k], LabyrinthSpawnTable.SubZone.NONE));
            }
            return out;
        };
        SpawnPointSource previous = LabyrinthSlimeSpawner.pointSource();
        LabyrinthSlimeSpawner.setPointSource(fixed);
        Map<Zone, Set<SlimeSpecies>> seen = new EnumMap<>(Zone.class);
        int[] total = {0};
        for (int c = 0; c < 8; c++) {
            final int cc = c;
            helper.runAfterDelay(1 + c * LabyrinthSpawnRules.INTERVAL_TICKS, () -> {
                cycle[0] = cc;
                if (cc == 0) {
                    for (var pt : fixed.candidates(level, player, level.getRandom())) {
                        com.pryuan.mcslime.McSlimeMod.LOGGER.info("[L2] pad {} {} -> {}", pt.zone(), pt.pos(),
                                java.util.Objects.requireNonNullElse(LabyrinthSlimeSpawner.rejectReason(level, player, pt), "ok"));
                    }
                }
                int got = LabyrinthSlimeSpawner.topUp(level, player, level.getRandom());
                total[0] += got;
                com.pryuan.mcslime.McSlimeMod.LOGGER.info("[L2] cycle {} spawned {} (last failure: {}) near={} player={}", cc, got, LabyrinthSlimeSpawner.lastFailure, level.getEntitiesOfClass(BaseSlimeEntity.class, player.getBoundingBox().inflate(48)).size(), player.position());
                // every slime next to a pad must come from that pad's zone table; Shadows only where it is dark
                for (int i = 0; i < pads.size(); i++) {
                    Set<SlimeSpecies> allowed = new HashSet<>();
                    for (var e : LabyrinthSpawnTable.entries(PAD_ZONES[i])) allowed.add(e.species());
                    allowed.add(SlimeSpecies.GOLD);
                    allowed.add(SlimeSpecies.LUCKY);
                    for (BaseSlimeEntity s : level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(pads.get(i)).inflate(6))) {
                        if (!allowed.contains(s.getSpecies())) {
                            helper.fail(s.getSpecies() + " spawned in " + PAD_ZONES[i] + ", which isn't in its table");
                            return;
                        }
                        seen.computeIfAbsent(PAD_ZONES[i], z -> new HashSet<>()).add(s.getSpecies());
                    }
                }
            });
        }
        helper.runAfterDelay(2 + 8 * LabyrinthSpawnRules.INTERVAL_TICKS, () -> {
            LabyrinthSlimeSpawner.setPointSource(previous);
            if (total[0] == 0) { helper.fail("No slimes spawned in 2 minutes of labyrinth top-ups (last: " + LabyrinthSlimeSpawner.lastFailure + ")"); return; }
            int near = level.getEntitiesOfClass(BaseSlimeEntity.class, player.getBoundingBox().inflate(LabyrinthSpawnRules.COUNT_RADIUS)).size();
            if (near > LabyrinthSpawnRules.WANTED_NEAR_PLAYER + 3) {
                helper.fail("Top-ups overshot: " + near + " slimes near the player");
                return;
            }
            for (BaseSlimeEntity s : level.getEntitiesOfClass(BaseSlimeEntity.class, player.getBoundingBox().inflate(60))) s.discard();
            com.pryuan.mcslime.McSlimeMod.LOGGER.info("[L2] labyrinth spawner 2 min: {} slimes, by zone {}", total[0], seen);
            helper.succeed();
        });
    }

    /** Shadow comes out only in the dark (light <= 7): a sealed stone cell yes, an open lit pad no. */
    static void shadowDarkOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // lit pad: open floor with a lantern beside it
        BlockPos lit = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(lit.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(lit.east(), Blocks.GLOWSTONE.defaultBlockState());
        // dark cell: 1x2 air pocket sealed in stone
        BlockPos dark = helper.absolutePos(new BlockPos(5, 2, 5));
        for (BlockPos p : BlockPos.betweenClosed(dark.offset(-1, -1, -1), dark.offset(1, 2, 1))) {
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(dark, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(dark.above(), Blocks.AIR.defaultBlockState());
        helper.runAfterDelay(5, () -> {
            if (LabyrinthSlimeSpawner.isDark(level, lit)) { helper.fail("lit pad reads as dark"); return; }
            if (!LabyrinthSlimeSpawner.isDark(level, dark)) { helper.fail("sealed cell reads as lit: " + level.getMaxLocalRawBrightness(dark)); return; }
            // spawn audit A: the labyrinth has no sky light, so an unlit open-air floor reads light 0; only a roof makes a dark corner
            if (LabyrinthSlimeSpawner.underRoof(level, lit)) { helper.fail("the open pad reads as under a roof"); return; }
            if (!LabyrinthSlimeSpawner.underRoof(level, dark)) { helper.fail("the sealed cell reads as open sky"); return; }
            var shadowOnly = Set.of(SlimeSpecies.SHADOW);
            int litMade = 0, darkMade = 0;
            for (int i = 0; i < 40; i++) {
                litMade += LabyrinthSlimeSpawner.spawnAt(level, new SpawnPointSource.SpawnPoint(lit, Zone.LAVA_DEPTHS,
                        LabyrinthSpawnTable.SubZone.NONE, shadowOnly), 0, level.getRandom());
            }
            for (int i = 0; i < 40 && darkMade == 0; i++) {
                darkMade += LabyrinthSlimeSpawner.spawnAt(level, new SpawnPointSource.SpawnPoint(dark, Zone.LAVA_DEPTHS,
                        LabyrinthSpawnTable.SubZone.NONE, shadowOnly), 0, level.getRandom());
            }
            for (BaseSlimeEntity s : level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(lit).inflate(12))) s.discard();
            if (litMade != 0) { helper.fail("Shadow spawned on a lit pad (" + litMade + ")"); return; }
            if (darkMade == 0) { helper.fail("Shadow never spawned in the dark cell"); return; }
            // the Prismacore has no natural spawns at all
            var none = LabyrinthSlimeSpawner.spawnAt(level, new SpawnPointSource.SpawnPoint(dark, Zone.PRISMACORE,
                    LabyrinthSpawnTable.SubZone.NONE), 0, level.getRandom());
            if (none != 0) { helper.fail("Prismacore spawned " + none); return; }
            helper.succeed();
        });
    }

    /** Breaking a shadow pot lets out 5-8 Shadows; a calm Shadow fades after 3 minutes; a disturbed one vanishes. */
    static void shadowPotAndLifetime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos potRel = new BlockPos(3, 2, 3);
        helper.setBlock(potRel.below(), Blocks.STONE);
        helper.setBlock(potRel, McSlimeBlocks.SHADOW_POT.get());
        BlockPos pot = helper.absolutePos(potRel);
        int made = ShadowPotBlock.release(level, pot, null);
        level.destroyBlock(pot, false);
        if (made < ShadowPotBlock.MIN_SHADOWS || made > ShadowPotBlock.MAX_SHADOWS) {
            helper.fail("shadow_pot released " + made + " Shadows, wanted 5-8");
            return;
        }
        List<BaseSlimeEntity> out = level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(pot).inflate(3),
                s -> s.getSpecies() == SlimeSpecies.SHADOW);
        if (out.size() != made) { helper.fail("expected " + made + " Shadows around the pot, found " + out.size()); return; }
        for (BaseSlimeEntity s : out) {
            if (!ShadowProjectileHandler.isFleeing(s.getUUID())) { helper.fail("pot Shadows should scatter laughing"); return; }
            s.discard();
        }
        // a calm Shadow fades once it has been left alone for 3 minutes
        BaseSlimeEntity calm = McSlimeEntities.SHADOW_SLIME.get().create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
        BlockPos calmAt = helper.absolutePos(new BlockPos(6, 2, 6));
        calm.snapTo(calmAt.getX() + 0.5, calmAt.getY(), calmAt.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(calm);
        if (ShadowProjectileHandler.tickCalmLifetime(level, calm)) { helper.fail("fresh Shadow vanished early"); return; }
        // 3 minutes have passed by saved game time, but tickCount is 0 as if the world was just reloaded
        calm.setData(com.pryuan.mcslime.registry.McSlimeAttachments.SLIME_BORN_AT,
                level.getGameTime() - ShadowProjectileHandler.CALM_LIFETIME_TICKS);
        calm.tickCount = 0;
        if (!ShadowProjectileHandler.tickCalmLifetime(level, calm) || calm.isAlive()) {
            helper.fail("calm Shadow should fade after 3 minutes by saved game time, even after a reload");
            return;
        }
        // an unstable slime's life runs on saved game time, so a fresh tickCount (after a reload) can't reset it
        BaseSlimeEntity wobbly = McSlimeEntities.PINK_SLIME.get().create(level, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
        wobbly.snapTo(calmAt.getX() + 0.5, calmAt.getY(), calmAt.getZ() + 0.5, 0F, 0F);
        LabyrinthSlimeSpawner.makeUnstable(level, wobbly);
        level.addFreshEntity(wobbly);
        LabyrinthSlimeSpawner.tickUnstable(level, wobbly);
        if (!wobbly.isAlive()) { helper.fail("fresh unstable slime vanished early"); return; }
        wobbly.setData(com.pryuan.mcslime.registry.McSlimeAttachments.SLIME_BORN_AT,
                level.getGameTime() - LabyrinthSlimeSpawner.UNSTABLE_LIFE_TICKS);
        wobbly.tickCount = 0; // as if just reloaded
        LabyrinthSlimeSpawner.tickUnstable(level, wobbly);
        if (wobbly.isAlive()) { helper.fail("unstable slime should fade by saved game time even after a reload"); return; }
        // Tarr won't eat Shadows, and they can't become Largos
        if (SlimeSpecies.SHADOW.canLargo()) { helper.fail("Shadow must not form Largos"); return; }
        helper.succeed();
    }

    private LabyrinthSpawnGameTests() {}
}
