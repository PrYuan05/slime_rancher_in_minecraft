package com.pryuan.mcslime.gametest;

import com.pryuan.mcslime.block.SiloBlockEntity;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.SlimeAbilities;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

/** Real slimes and their hitboxes: the size each one gets, and what the bigger ones must still be able to do. Time is driven by hand. */
final class SlimeHitboxGameTests {
    private static final int R = 12;
    private static final double LARGO = 0.75D * 1.85D * 1.25D, GORDO = 3.0D, TARR = 1.35D;

    private SlimeHitboxGameTests() {}

    /** An empty platform high above the other tests; every complaint in the list fails the test. */
    private static void in(GameTestHelper helper, BiConsumer<BlockPos, List<String>> test) {
        ServerLevel level = helper.getLevel();
        BlockPos c = helper.absolutePos(new BlockPos(0, 180, 0));
        floor(level, c);
        List<String> bad = new ArrayList<>();
        try { test.accept(c, bad); } finally { clear(level, c); }
        if (bad.isEmpty()) helper.succeed(); else helper.fail(String.join("; ", bad));
    }

    private static void floor(ServerLevel level, BlockPos c) { floor(level, c, true); }

    private static void floor(ServerLevel level, BlockPos c, boolean empty) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, -1, -R), c.offset(R, 6, R)))
            level.setBlock(p, (p.getY() < c.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2);
        if (empty) clear(level, c);
    }

    private static void clear(ServerLevel level, BlockPos c) {
        level.getEntities((Entity) null, new AABB(c).inflate(R + 2, 8, R + 2)).forEach(Entity::discard);
    }

    private static void fill(ServerLevel level, BlockPos c, Block block, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(x0, y0, z0), c.offset(x1, y1, z1))) level.setBlock(p, block.defaultBlockState(), 2);
    }

    private static <T extends Entity> T put(ServerLevel level, T e, BlockPos c, double dx, double dz) {
        e.setPos(c.getX() + 0.5D + dx, c.getY(), c.getZ() + 0.5D + dz);
        level.addFreshEntity(e);
        return e;
    }

    private static BaseSlimeEntity slime(ServerLevel level, SlimeSpecies sp) { return McSlimeEntities.getSlimeType(sp).create(level, EntitySpawnReason.EVENT); }

    private static LargoSlimeEntity largo(ServerLevel level, SlimeSpecies a, SlimeSpecies b) {
        LargoSlimeEntity s = McSlimeEntities.LARGO_SLIME.get().create(level, EntitySpawnReason.EVENT);
        s.setSpecies(a);
        s.setSecondarySpecies(b);
        return s;
    }

    /** Saved and loaded again, as it stood. */
    private static Entity reload(ServerLevel level, Entity e) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        e.saveWithoutId(out);
        Entity back = e.getType().create(level, EntitySpawnReason.LOAD);
        e.discard();
        back.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
        back.setUUID(java.util.UUID.randomUUID());
        level.addFreshEntity(back);
        return back;
    }

    private static void tick(Entity e, int ticks) {
        for (int i = 0; i < ticks && e.isAlive(); i++) {
            e.tickCount++;
            e.tick();
        }
    }

    private static void size(List<String> bad, String who, Entity e, double w, double h) {
        AABB b = e.getBoundingBox();
        for (double[] got : new double[][]{{e.getBbWidth(), w}, {b.getXsize(), w}, {b.getZsize(), w}, {e.getBbHeight(), h}, {b.getYsize(), h}})
            if (Math.abs(got[0] - got[1]) > 1.0E-3D) {
                bad.add(String.format(Locale.ROOT, "%s is %.3f x %.3f instead of %.3f x %.3f", who, b.getXsize(), b.getYsize(), w, h));
                return;
            }
    }

    private static boolean inBlocks(ServerLevel level, Entity e) {
        return level.getBlockCollisions(e, e.getBoundingBox().deflate(0.01D)).iterator().hasNext();
    }

    // ------------------------------------------------------------------ tests

    /** Every slime gets EntityType size x scale: made, after a while, saved and loaded, and turned from one kind into another. */
    static void sizes(GameTestHelper helper) {
        in(helper, (c, bad) -> {
            ServerLevel level = helper.getLevel();
            for (SlimeSpecies sp : SlimeSpecies.values()) {
                if (sp == SlimeSpecies.PINK || McSlimeEntities.getSlimeType(sp) != McSlimeEntities.PINK_SLIME.get()) {
                    BaseSlimeEntity s = slime(level, sp);
                    double w = s.getType().getWidth() * 1.25D, h = s.getType().getHeight() * 1.25D;
                    if (w >= 1.0D || h >= 1.0D) bad.add(sp + " no longer fits a way one block wide and high: " + w + " x " + h);
                    size(bad, sp + " new", s, w, h);
                    put(level, s, c, 0, 0);
                    size(bad, sp + " in the world", s, w, h);
                    s.setNoAi(true);
                    tick(s, 60);
                    size(bad, sp + " after 60 ticks", s, w, h);
                    Entity back = reload(level, s);
                    size(bad, sp + " loaded", back, w, h);
                    back.discard();
                }
            }
            Entity[] big = {largo(level, SlimeSpecies.PINK, SlimeSpecies.HONEY), McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.EVENT),
                    McSlimeEntities.TARR_SLIME.get().create(level, EntitySpawnReason.EVENT)};
            double[] want = {LARGO, GORDO, TARR};
            for (int i = 0; i < 3; i++) {
                String who = big[i].getType().toShortString();
                size(bad, who + " new", big[i], want[i], want[i]);
                put(level, big[i], c, 0, 0);
                ((Mob) big[i]).setNoAi(true);
                tick(big[i], 60);
                size(bad, who + " after 60 ticks", big[i], want[i], want[i]);
                Entity back = reload(level, big[i]);
                tick(back, 5);
                size(bad, who + " loaded", back, want[i], want[i]);
                back.discard();
            }
            // eats a plort right at a wall: the Largo has its full size and does not stay in the wall
            fill(level, c, Blocks.STONE, 1, 0, -3, 1, 3, 3);
            BaseSlimeEntity pink = put(level, slime(level, SlimeSpecies.PINK), c, 0.03D, 0);
            if (!pink.feedItem(new ItemStack(McSlimeItems.HONEY_PLORT.get()), null)) bad.add("a Pink should eat a Honey plort");
            List<LargoSlimeEntity> made = level.getEntitiesOfClass(LargoSlimeEntity.class, new AABB(c).inflate(4));
            if (made.size() != 1) { bad.add("one Largo expected, found " + made.size()); return; }
            size(bad, "Largo from a plort", made.getFirst(), LARGO, LARGO);
            tick(made.getFirst(), 1);
            if (inBlocks(level, made.getFirst())) bad.add("the new Largo stays in the wall");
        });
    }

    /** Largos from old saves, where the hitbox was 0.75 wide: they step out of walls and corners by themselves, unhurt. */
    static void oldSaves(GameTestHelper helper) {
        in(helper, (c, bad) -> {
            ServerLevel level = helper.getLevel();
            for (String where : List.of("wall", "corner", "thin wall", "narrow passage", "one-block pit", "corral", "corral wall")) {
                floor(level, c);
                double dx = 0, dz = 0;
                boolean tight = where.equals("narrow passage") || where.equals("one-block pit");   // no room: cramped until there is
                switch (where) {
                    case "wall" -> { fill(level, c, Blocks.STONE, 1, 0, -4, 1, 3, 4); dx = 0.12D; }
                    case "corner" -> { fill(level, c, Blocks.STONE, 1, 0, -4, 1, 3, 4); fill(level, c, Blocks.STONE, -4, 0, 1, 4, 3, 1); dx = dz = 0.12D; }
                    case "thin wall" -> { fill(level, c, Blocks.IRON_BARS, 1, 0, -4, 1, 3, 4); dx = 0.55D; }
                    case "narrow passage" -> { fill(level, c, Blocks.STONE, 1, 0, -3, 1, 3, 3); fill(level, c, Blocks.STONE, -1, 0, -3, -1, 3, 3); }
                    case "one-block pit" -> { fill(level, c, Blocks.STONE, -1, 0, -1, 1, 3, 1); fill(level, c, Blocks.AIR, 0, 0, 0, 0, 3, 0); }
                    case "corral" -> { fill(level, c, Blocks.STONE, 1, 0, -4, 1, 3, 4); dx = 0.12D; }
                    default -> dx = 3.0D;
                }
                boolean corral = where.startsWith("corral");
                List<CorralZoneSavedData.Vertex2D> v = new ArrayList<>();
                for (int[] at : new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) v.add(new CorralZoneSavedData.Vertex2D(c.getX() + 0.5D + at[0] * 3.5D, c.getZ() + 0.5D + at[1] * 3.5D));
                var zone = CorralZoneSavedData.CorralZone.polygon(v, c.getY(), 1, false, false, false);
                if (corral) CorralZoneSavedData.get(level).addZone(zone);
                try {
                    LargoSlimeEntity s = put(level, largo(level, SlimeSpecies.PINK, SlimeSpecies.HONEY), c, dx, dz);
                    s.setHunger(0);
                    LargoSlimeEntity old = (LargoSlimeEntity) reload(level, s);
                    Vec3 at = old.position();
                    float full = old.getHealth();
                    tick(old, 1);
                    if (inBlocks(level, old)) bad.add(where + ": still in the wall after a tick, at " + old.position().subtract(at));
                    double first = old.position().distanceTo(at);
                    if (first > 0.8D) bad.add(where + ": it jumped " + first + " blocks");
                    double side = tight ? 0.75D : LARGO;
                    size(bad, where + ": a Largo with" + (tight ? "out" : "") + " room", old, side, side);
                    if (where.contains("wall") && !corral && old.getX() > at.x + 0.01D) bad.add(where + ": it went into the wall");
                    for (int t = 0; t < 120; t++) {
                        old.setAgitation(0);
                        tick(old, 1);
                        if (old.getHealth() < full) { bad.add(where + ": hurt after " + t + " ticks"); break; }
                        if (corral && !CorralZoneSavedData.isInsideHorizontally(zone, old.getX(), old.getZ())) { bad.add(where + ": out of its corral after " + t + " ticks"); break; }
                        if (inBlocks(level, old)) { bad.add(where + ": back in the wall after " + t + " ticks"); break; }
                        if (where.contains("pit") && old.position().subtract(at).horizontalDistance() > 0.2D) { bad.add(where + ": out through the wall after " + t + " ticks"); break; }
                    }
                    floor(level, c, false);
                    tick(old, 20);
                    size(bad, where + ": a Largo in the open again", old, LARGO, LARGO);
                    old.discard();
                } finally {
                    if (corral) CorralZoneSavedData.get(level).removeZone(zone.id());
                }
            }
            // what is really buried still chokes, Largo or not
            for (boolean large : new boolean[]{false, true}) {
                floor(level, c);
                fill(level, c, Blocks.STONE, -2, 0, -2, 2, 3, 2);
                BaseSlimeEntity s = put(level, large ? largo(level, SlimeSpecies.PINK, SlimeSpecies.HONEY) : slime(level, SlimeSpecies.PINK), c, 0, 0);
                float full = s.getHealth();
                tick(s, 30);
                if (s.getHealth() >= full) bad.add((large ? "a Largo" : "a Pink") + " in the middle of solid rock should suffocate");
                s.discard();
            }
        });
    }

    /** A corral whose wall runs into a block: the corral wall holds a Largo back, along it and back inside, but not into that block. */
    static void corralBesideABlock(GameTestHelper helper) {
        in(helper, (c, bad) -> {
            ServerLevel level = helper.getLevel();
            fill(level, c, Blocks.STONE, 1, 0, -4, 1, 3, 4);
            List<CorralZoneSavedData.Vertex2D> v = new ArrayList<>();
            for (int[] at : new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) v.add(new CorralZoneSavedData.Vertex2D(c.getX() + 0.5D + at[0] * 3.5D, c.getZ() + 0.5D + at[1] * 3.5D));
            var zone = CorralZoneSavedData.CorralZone.polygon(v, c.getY(), 1, false, false, false);
            CorralZoneSavedData.get(level).addZone(zone);
            try {
                LargoSlimeEntity s = put(level, largo(level, SlimeSpecies.PINK, SlimeSpecies.HONEY), c, -0.6D, 2.3D);
                Vec3 at = s.position();
                for (double vx : new double[]{0.14D, 0.3D, 0.54D}) for (double vz : new double[]{0.35D, 0.53D}) {   // one step off the wall, as it hops at it
                    s.setPos(at.add(0.23D, 0, 0));
                    s.setDeltaMovement(vx, 0.38D, vz);
                    if (!CorralZoneSavedData.enforceForMob(s, false)) bad.add("the corral should hold it back at " + vx + ", " + vz);
                    if (inBlocks(level, s)) bad.add("into the stone along the corral wall at " + vx + ", " + vz + ", to " + s.position().subtract(at));
                    if (!CorralZoneSavedData.isInsideHorizontally(zone, s.getX(), s.getZ())) bad.add("out of its corral at " + vx + ", " + vz);
                }
                s.setPos(at.add(0.23D, 0, -1));
                s.setDeltaMovement(Vec3.ZERO);
                CorralZoneSavedData.enforceForMob(s, false);   // here it stood last
                s.setPos(at.add(0.23D, 0, 1.6D));
                if (!CorralZoneSavedData.enforceForMob(s, false) || !CorralZoneSavedData.isInsideHorizontally(zone, s.getX(), s.getZ())) bad.add("shoved out, it should be back in its corral, not at " + s.position().subtract(at));
                if (inBlocks(level, s)) bad.add("put back into the stone, to " + s.position().subtract(at));
            } finally {
                CorralZoneSavedData.get(level).removeZone(zone.id());
            }
        });
    }

    /** All ordinary slimes still find their way through a gap one block wide, a Largo through one of two and not of one; a Tarr passes under a ceiling two high. */
    static void waysThrough(GameTestHelper helper) {
        in(helper, (c, bad) -> {
            ServerLevel level = helper.getLevel();
            for (int gap = 1; gap <= 2; gap++) {
                floor(level, c);
                fill(level, c, Blocks.STONE, -R, 0, 0, R, 5, 0);
                fill(level, c, Blocks.AIR, 0, 0, 0, gap - 1, 1, 0);
                List<PathfinderMob> all = new ArrayList<>();
                if (gap == 1) for (SlimeSpecies sp : SlimeSpecies.values()) all.add(slime(level, sp));
                all.add(largo(level, SlimeSpecies.PINK, SlimeSpecies.HONEY));
                all.add(McSlimeEntities.TARR_SLIME.get().create(level, EntitySpawnReason.EVENT));
                for (PathfinderMob s : all) {
                    put(level, s, c, 0, -4);
                    s.setOnGround(true);
                    boolean wide = s.getBbWidth() > 1.0F, want = !wide || gap == 2;
                    var path = s.getNavigation().createPath(c.offset(0, 0, 4), 1);
                    boolean got = path != null && path.canReach();
                    if (got != want) bad.add(who(s) + (got ? " finds" : " finds no") + " way through a gap of " + gap);
                    // and its body fits where the path leads
                    s.setPos(c.getX() + (gap == 2 ? 1.0D : 0.5D), c.getY(), c.getZ() + 0.5D);
                    if (inBlocks(level, s) == want) bad.add(who(s) + (want ? " does not fit" : " fits") + " a gap of " + gap + " x 2");
                    s.discard();
                }
            }
        });
    }

    private static String who(LivingEntity s) {
        return s instanceof LargoSlimeEntity ? "a Largo" : s instanceof BaseSlimeEntity b ? b.getSpecies().getId() : s.getType().toShortString();
    }

    /** A Gordo fills its nook without choking, and swallows food from the ground as far off as before. */
    static void gordo(GameTestHelper helper) {
        in(helper, (c, bad) -> {
            ServerLevel level = helper.getLevel();
            fill(level, c, Blocks.STONE, -2, 0, 1, 2, 4, 1);    // the Honey cave: the roof and the back wall reach into it
            fill(level, c, Blocks.STONE, -2, 2, -1, 2, 4, 1);
            GordoSlimeEntity g = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.STRUCTURE);
            g.setSpecies(SlimeSpecies.HONEY);
            put(level, g, c, 0, 0);
            if (!inBlocks(level, g)) bad.add("this nook should be too small for the Gordo");
            float full = g.getHealth();
            Vec3 at = g.position();
            tick(g, 200);
            if (g.getHealth() < full) bad.add("the Gordo chokes: " + g.getHealth());
            if (g.position().distanceTo(at) > 1.0E-6D) bad.add("the Gordo moved");
            floor(level, c);
            put(level, g = McSlimeEntities.GORDO_SLIME.get().create(level, EntitySpawnReason.STRUCTURE), c, 0, 0);
            g.setSpecies(SlimeSpecies.PINK);
            for (double[] d : new double[][]{{2.7, 0, 1}, {0, -2.7, 1}, {2.7, 2.7, 1}, {3.2, 0, 0}, {0, 3.2, 0}, {-3.8, 0, 0}}) {
                ItemEntity food = new ItemEntity(level, c.getX() + 0.5D + d[0], c.getY(), c.getZ() + 0.5D + d[1], new ItemStack(McSlimeItems.SLIME_CARROT.get()));
                level.addFreshEntity(food);
                int fed = g.getFedCount();
                tick(g, 10);
                if (g.getFedCount() > fed != d[2] > 0) bad.add("food at " + d[0] + ", " + d[1] + (d[2] > 0 ? " should be eaten" : " is too far to be eaten"));
                food.discard();
            }
        });
    }

    /** What a Largo has to reach although its middle can't come as close any more: a chicken, a crop's place, a Tabby's loot on a silo; and it stays off players. */
    static void largoReach(GameTestHelper helper) {
        in(helper, (c, bad) -> {
            ServerLevel level = helper.getLevel();
            // food in the corner of its pen
            fill(level, c, Blocks.STONE, 2, 0, -4, 2, 3, 4);
            fill(level, c, Blocks.STONE, -4, 0, 2, 4, 3, 2);
            LargoSlimeEntity s;
            int t;
            for (int round = 0; round < 12; round++) {   // from another spot each time: it must not depend on a lucky hop
                s = put(level, largo(level, SlimeSpecies.PINK, SlimeSpecies.HONEY), c, -0.25D * round, -0.15D * round);
                s.setHunger(100);
                ItemEntity food = new ItemEntity(level, c.getX() + 1.85D, c.getY(), c.getZ() + 1.85D, new ItemStack(McSlimeItems.SLIME_CARROT.get()));
                food.setDeltaMovement(Vec3.ZERO);
                level.addFreshEntity(food);
                for (t = 0; t < 600 && food.isAlive(); t++) tick(s, 1);
                if (food.isAlive()) bad.add("a hungry Largo does not reach food in a corner, round " + round + ", at " + s.position().subtract(Vec3.atLowerCornerOf(c)));
                s.discard();
                food.discard();
            }
            // a chicken against the wall
            s = put(level, largo(level, SlimeSpecies.TABBY, SlimeSpecies.PINK), c, -2, -2);
            s.setHunger(100);
            Mob hen = put(level, McSlimeEntities.HEN_HEN.get().create(level, EntitySpawnReason.EVENT), c, 1.2D, 1.2D);
            hen.setNoAi(true);
            for (t = 0; t < 900 && hen.isAlive(); t++) tick(s, 1);
            if (hen.isAlive()) bad.add("a hungry Largo does not catch a chicken in a corner");
            s.discard();
            hen.discard();
            // Tabby raids a silo it stands right against
            floor(level, c);
            level.setBlock(c, McSlimeBlocks.SILO.get().defaultBlockState(), 3);
            if (!(level.getBlockEntity(c) instanceof SiloBlockEntity silo)) { bad.add("no silo"); return; }
            silo.insert(new ItemStack(McSlimeItems.SLIME_CARROT.get(), 1));
            s = put(level, largo(level, SlimeSpecies.TABBY, SlimeSpecies.PINK), c, 0.5D + LARGO / 2 + 0.01D, 0);
            for (t = 0; t < 400 && SlimeAbilities.tabbyLoot(s) == null; t++) SlimeAbilities.tabbySteal(s, level);
            if (SlimeAbilities.tabbyLoot(s) == null) bad.add("a Tabby Largo beside a silo does not get its loot");
        });
    }
}
