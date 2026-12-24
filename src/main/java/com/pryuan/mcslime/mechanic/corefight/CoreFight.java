package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.block.CoreSlimeIntakeBlock;
import com.pryuan.mcslime.block.CoreSprinklerBlock;
import com.pryuan.mcslime.block.CoreTarrGrowthBlock;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.LargoSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Fed;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Part;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * The last battle in the Prisma Core hall, in SR2's two parts (plan agreed by the user 2026-12-24). First Tarr growths come up at fixed spots and
 * are washed away. Then a barrier of Tarr shuts round the core: six slimes shot into one of two intakes start the sprinkler, and only while that
 * runs does water hurt the barrier. All players in the hall share the battle. It is lost, with nothing taken, once none is left in there.
 * <p>
 * It lives in memory only. The world's file just knows that one was going on, so what it left behind can be cleared away ({@link CoreFightArenas}).
 * {@link CoreFightRules} has the numbers, {@link CoreFightPlaces} the spots. The looks are stand-ins; the barrier is only particles for now.
 */
public final class CoreFight {
    /** On all that a battle brings into the hall. The Tarr's is known to {@code TarrCapManager}, which leaves them out of its count. */
    private static final String TARR_TAG = "purification_tarr", TAG = "core_fight";

    private static final double SPRAY_REACH = 8.0D, SPRAY_STEP = 0.25D;
    private static final int PURPLE_DUST = 0x3A0A4A, RED_DUST = 0xFF3048;

    /** By level, then by hall. */
    private static final Map<ServerLevel, Map<Arena, CoreFight>> RUNNING = new HashMap<>();

    private final Arena arena;
    private final CoreFightPlaces places;
    private final ProgressionSavedData data;
    private final Function<ServerLevel, List<ServerPlayer>> crowd;
    private final CoreFightScore score = new CoreFightScore();
    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("bossbar.mcslime.core_fight.growths"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    /** For every spot: how many sprays its growth still takes, 0 when there is none; and how long it stays red. */
    private final int[] left, red, since;
    /** Slimes that were just shot, and how long they still count as that. */
    private final Map<UUID, Integer> shot = new HashMap<>();
    /** By player: how many of the battle's own slimes are in the Vacpack, by {@code VacHotbar}'s name for them. */
    private final Map<UUID, Map<String, Integer>> carried = new HashMap<>();
    /** Everyone who has been in it. */
    private final Set<UUID> fought = new HashSet<>();
    private int nextGrowth = CoreFightRules.GROWTH_EVERY[0], nextTarr = CoreFightRules.TARR_EVERY[0], nextSlime, nobody, age;

    private CoreFight(Arena arena, CoreFightPlaces places, ProgressionSavedData data, Function<ServerLevel, List<ServerPlayer>> crowd) {
        this.arena = arena;
        this.places = places;
        this.data = data;
        this.crowd = crowd;
        left = new int[places.growths().size()];
        red = new int[left.length];
        since = new int[left.length];
    }

    public CoreFightScore score() { return score; }

    @VisibleForTesting
    public ServerBossEvent bossBar() { return bar; }

    // --- from the world

    /** Starts the battle in this hall. Who may start one is up to {@link CoreFightTalk}. Null if one is going on there. */
    public static @Nullable CoreFight start(ServerLevel level, Arena arena, ProgressionSavedData data) {
        return start(level, arena, CoreFightPlaces.HALL, data, ServerLevel::players);
    }

    /** {@code crowd}: who may be in the hall; tests bring players that the level does not know. */
    @VisibleForTesting
    public static @Nullable CoreFight start(ServerLevel level, Arena arena, CoreFightPlaces places, ProgressionSavedData data, Function<ServerLevel, List<ServerPlayer>> crowd) {
        Map<Arena, CoreFight> here = RUNNING.computeIfAbsent(level, l -> new HashMap<>());
        if (here.containsKey(arena)) return null;
        if (!arena.practice() && data.isPurificationActive()) data.setPurificationState(false, 0);   // an old save in the middle of the battle of 18 growths
        CoreFight f = new CoreFight(arena, places, data, crowd);
        clear(level, arena, places);
        here.put(arena, f);
        CoreFightArenas.get(level).setFighting(arena, true);
        for (BlockPos p : exitCells(arena, places)) if (level.getBlockState(p).isAir()) level.setBlock(p, McSlimeBlocks.CORE_EXIT_SEAL.get().defaultBlockState(), Block.UPDATE_ALL);
        for (int i = 0; i < CoreFightRules.GROWTHS_AT_START; i++) f.growOne(level);
        f.showBar(f.people(level));
        f.say(level, "start");
        f.sound(level, arena.at(new BlockPos(0, 6, 0)), McSlimeSounds.PRISMA_BARRIER_START.get(), 2.0F, 1.0F);
        return f;
    }

    public static @Nullable CoreFight in(ServerLevel level, Arena arena) {
        return RUNNING.getOrDefault(level, Map.of()).get(arena);
    }

    /** Every tick of a level. */
    public static void tick(ServerLevel level) {
        CoreFightArenas saved = CoreFightArenas.get(level);
        for (Arena a : saved.fighting()) {
            // from an earlier session: it counts as not fought. Its hall is cleared once it is loaded
            if (in(level, a) != null || !loaded(level, a, CoreFightPlaces.HALL)) continue;
            clear(level, a, CoreFightPlaces.HALL);
            saved.setFighting(a, false);
        }
        for (CoreFight f : List.copyOf(RUNNING.getOrDefault(level, Map.of()).values())) f.step(level);
    }

    /** The server has stopped: another world may be opened in the same game. */
    public static void forgetAll() {
        RUNNING.clear();
        CoreFightTalk.forgetAll();
    }

    /** As if the world had been closed in the middle of it. */
    @VisibleForTesting
    public static void forget(ServerLevel level, Arena arena) { RUNNING.getOrDefault(level, new HashMap<>()).remove(arena); }

    /** Stops the battle without a winner and clears its hall. */
    public static void stop(ServerLevel level, Arena arena) {
        CoreFight f = in(level, arena);
        if (f != null) f.end(level);
    }

    /** A player sprays water once: it hits each growth on its way once, and the barrier once. */
    public static void spray(ServerLevel level, @Nullable ServerPlayer by, Vec3 eye, Vec3 look) {
        for (CoreFight f : List.copyOf(RUNNING.getOrDefault(level, Map.of()).values()))
            if (f.arena.holds(f.places.hall(), eye)) f.sprayed(level, by, eye, look);
    }

    /** A Vacpack has taken this slime in, where it is only a number in a stack: one of the battle's own is remembered as {@code entry}. */
    public static void slimeTaken(ServerLevel level, Player by, BaseSlimeEntity slime, String entry) {
        if (!slime.entityTags().contains(TAG)) return;
        for (CoreFight f : RUNNING.getOrDefault(level, Map.of()).values())
            if (f.arena.holds(f.places.hall(), slime.position())) f.carried.computeIfAbsent(by.getUUID(), id -> new HashMap<>()).merge(entry, 1, Integer::sum);
    }

    /**
     * A player has shot this slime: for a moment an intake takes it. It is a new one, so if the Vacpack holds some of the battle's own of its kind
     * it becomes one of them again. Those go first; what is shot beyond their number is the player's own and stays when the battle ends.
     */
    public static void slimeShot(ServerLevel level, Player by, BaseSlimeEntity slime, String entry) {
        for (CoreFight f : RUNNING.getOrDefault(level, Map.of()).values()) {
            if (!f.arena.holds(f.places.hall(), slime.position())) continue;
            f.shot.put(slime.getUUID(), CoreFightRules.SHOT_TICKS);
            Map<String, Integer> own = f.carried.get(by.getUUID());
            if (own == null || !own.containsKey(entry)) continue;
            own.computeIfPresent(entry, (e, n) -> n > 1 ? n - 1 : null);
            slime.addTag(TAG);
        }
    }

    /** A lost battle takes nothing (user 2026-12-24): who is knocked out in it keeps what is in the Vacpack. */
    public static boolean keepsPack(ServerPlayer player) {
        for (CoreFight f : RUNNING.getOrDefault(player.level(), Map.of()).values()) if (f.arena.holds(f.places.hall(), player.position())) return true;
        return false;
    }

    /**
     * What may not come into the level: a Tarr over the battle's limit, also one that a biting Tarr splits off, and what a battle of an earlier
     * session has left.
     */
    public static boolean refuses(ServerLevel level, Entity e) {
        boolean ours = e.entityTags().contains(TAG), tarr = e instanceof TarrSlimeEntity;
        if (!ours && !tarr) return false;
        for (CoreFight f : RUNNING.getOrDefault(level, Map.of()).values())
            if (f.arena.holds(f.places.hall(), e.position())) return tarr && f.tarr(level).stream().filter(t -> t != e).count() >= CoreFightRules.TARR_AT_ONCE;
        return ours;
    }

    // --- its course

    @VisibleForTesting
    public void step(ServerLevel level) {
        List<ServerPlayer> people = people(level);
        showBar(people);
        if (people.isEmpty()) {
            if (++nobody >= CoreFightRules.NOBODY_TICKS) {
                for (UUID id : fought) {
                    ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                    if (p != null) p.sendSystemMessage(Component.translatable("message.mcslime.core_fight.lost"));
                }
                end(level);
            }
            return;
        }
        nobody = 0;
        age++;
        for (ServerPlayer p : people) fought.add(p.getUUID());
        shot.replaceAll((id, ticks) -> ticks - 1);
        shot.values().removeIf(ticks -> ticks <= 0);
        if (--nextTarr <= 0) {
            nextTarr = score.part() == Part.GROWTHS ? CoreFightRules.TARR_EVERY[score.fierceness()] : CoreFightRules.TARR_EVERY_IN_SECOND_PART;
            tarrComes(level);
        }
        if (score.part() == Part.GROWTHS) firstPart(level);
        else secondPart(level);
    }

    private void firstPart(ServerLevel level) {
        for (int i = 0; i < left.length; i++) if (red[i] > 0 && --red[i] == 0 && left[i] > 0) level.setBlock(spot(i), growth(i), Block.UPDATE_ALL);
        for (int i = 0; i < left.length; i++)
            if (left[i] > 0 && size(i) < CoreTarrGrowthBlock.GROWN && ++since[i] % CoreFightRules.GROW_TICKS == 0) level.setBlock(spot(i), growth(i), Block.UPDATE_ALL);
        if (--nextGrowth > 0) return;
        nextGrowth = CoreFightRules.GROWTH_EVERY[score.fierceness()];
        growOne(level);
    }

    private void secondPart(ServerLevel level) {
        if (--nextSlime <= 0) {
            nextSlime = CoreFightRules.SLIME_EVERY;
            slimeComes(level);
        }
        takeSlimes(level);
        if (score.tick()) {
            opened(level, false);
            say(level, "shut");
        }
        if (age % 4 == 0) showBarrier(level);
    }

    /** One more growth at a free spot, if there may be one. */
    private void growOne(ServerLevel level) {
        List<Integer> free = new ArrayList<>();
        int there = 0;
        for (int i = 0; i < left.length; i++) {
            if (left[i] > 0) there++;
            else if (level.getBlockState(spot(i)).isAir() && level.getEntitiesOfClass(ServerPlayer.class, new AABB(spot(i))).isEmpty()) free.add(i);
        }
        if (there >= CoreFightRules.GROWTHS_AT_ONCE || free.isEmpty()) return;
        int i = free.get(level.getRandom().nextInt(free.size()));
        left[i] = CoreFightRules.SPRAYS_PER_GROWTH;
        red[i] = 0;
        since[i] = 0;
        level.setBlock(spot(i), growth(i), Block.UPDATE_ALL);
        puff(level, ParticleTypes.SMOKE, Vec3.atCenterOf(spot(i)), 20, 0.5);
        sound(level, spot(i), McSlimeSounds.TARR_INFECT.get(), 1.0F, 0.8F);
    }

    private void sprayed(ServerLevel level, @Nullable ServerPlayer by, Vec3 eye, Vec3 look) {
        Set<Integer> hit = new HashSet<>();
        boolean barrier = false;
        for (double d = 0.0D; d <= SPRAY_REACH && score.part() != Part.WON; d += SPRAY_STEP) {
            Vec3 p = eye.add(look.scale(d));
            for (int i = 0; i < left.length; i++)
                if (left[i] > 0 && !hit.contains(i) && new AABB(spot(i)).inflate(0.3D).contains(p)) {
                    hit.add(i);
                    growthHit(level, i);
                }
            if (!barrier && score.part() == Part.BARRIER && inBarrier(p)) {
                barrier = true;
                barrierHit(level, by, p);
            }
            BlockPos at = BlockPos.containing(p);
            if (level.getBlockState(at).isCollisionShapeFullBlock(level, at)) return;
        }
    }

    private void growthHit(ServerLevel level, int i) {
        BlockPos at = spot(i);
        if (--left[i] > 0) {
            red[i] = CoreFightRules.RED_TICKS;
            level.setBlock(at, growth(i), Block.UPDATE_ALL);
            puff(level, ParticleTypes.SPLASH, Vec3.atCenterOf(at), 10, 0.4);
            return;
        }
        level.removeBlock(at, false);
        puff(level, ParticleTypes.SPLASH, Vec3.atCenterOf(at), 30, 0.6);
        puff(level, new DustParticleOptions(RED_DUST, 2.0F), Vec3.atCenterOf(at), 20, 0.6);
        sound(level, at, McSlimeSounds.TARR_GROWTH_WASH.get(), 1.0F, 1.0F);
        int before = score.fierceness();
        score.growthBurst();
        if (score.part() == Part.BARRIER) {
            startSecondPart(level);
        } else if (score.fierceness() > before) {
            nextGrowth = Math.min(nextGrowth, CoreFightRules.GROWTH_EVERY[score.fierceness()]);
            nextTarr = Math.min(nextTarr, CoreFightRules.TARR_EVERY[score.fierceness()]);
            say(level, "fierce_" + score.fierceness());
        }
    }

    private void startSecondPart(ServerLevel level) {
        Arrays.fill(left, 0);
        for (int i = 0; i < left.length; i++) removeOwn(level, spot(i), McSlimeBlocks.CORE_TARR_GROWTH.get());
        bar.setName(Component.translatable("bossbar.mcslime.core_fight.barrier"));
        intakes(level);
        say(level, "barrier");
        sound(level, arena.at(new BlockPos(0, 6, 0)), McSlimeSounds.PRISMA_BARRIER_START.get(), 2.0F, 0.7F);
    }

    private void barrierHit(ServerLevel level, @Nullable ServerPlayer by, Vec3 at) {
        if (!score.sprayBarrier()) {
            puff(level, ParticleTypes.SMOKE, at, 6, 0.2);
            if (by != null && by.connection != null) by.sendOverlayMessage(Component.translatable("message.mcslime.core_fight.barrier_shut"));
            return;
        }
        puff(level, ParticleTypes.SPLASH, at, 12, 0.4);
        puff(level, new DustParticleOptions(RED_DUST, 2.0F), at, 8, 0.4);
        if (score.part() == Part.WON) won(level, by);
    }

    /** Slimes that were shot into an intake. A Largo stays outside; Tarr and Gordos are no slimes of this kind. */
    private void takeSlimes(ServerLevel level) {
        if (shot.isEmpty()) return;
        for (int i = 0; i < places.intakes().size(); i++) {
            AABB box = intakeBox(i);
            for (BaseSlimeEntity s : level.getEntitiesOfClass(BaseSlimeEntity.class, box.inflate(0.4D), s -> s.isAlive() && !(s instanceof LargoSlimeEntity) && shot.containsKey(s.getUUID()))) {
                Fed fed = score.feed(i);
                shot.remove(s.getUUID());
                if (fed == Fed.SHUT) continue;
                if (fed == Fed.OTHER_INTAKE) {
                    tellPeople(level, Component.translatable("message.mcslime.core_fight.other_intake"));
                    continue;
                }
                puff(level, ParticleTypes.HAPPY_VILLAGER, s.position(), 12, 0.4);
                sound(level, s.blockPosition(), McSlimeSounds.VAC_HIT_SOFT.get(), 1.0F, 1.2F);
                s.discard();
                if (fed == Fed.OPENED) {
                    opened(level, true);
                    say(level, "open");
                } else {
                    tellPeople(level, Component.translatable("message.mcslime.core_fight.slimes_in", score.slimes(), CoreFightRules.SLIMES_TO_OPEN));
                    intakes(level);
                }
            }
        }
    }

    /** The sprinkler starts or stops. */
    private void opened(ServerLevel level, boolean open) {
        BlockPos at = arena.at(places.sprinkler());
        BlockState st = level.getBlockState(at);
        if (st.is(McSlimeBlocks.CORE_SPRINKLER.get())) level.setBlock(at, st.setValue(CoreSprinklerBlock.ON, open), Block.UPDATE_ALL);
        bar.setColor(open ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
        intakes(level);
        if (open) sound(level, arena.at(new BlockPos(0, 6, 0)), McSlimeSounds.RANCH_SPRINKLER.get(), 2.0F, 0.8F);
    }

    /** Lights the intakes that take slimes now, and shows on the one in use how many it has. */
    private void intakes(ServerLevel level) {
        int fill = Math.min(CoreSlimeIntakeBlock.FULL, score.slimes() * CoreSlimeIntakeBlock.FULL / CoreFightRules.SLIMES_TO_OPEN);
        for (int i = 0; i < places.intakes().size(); i++)
            lightIntake(level, arena, places.intakes().get(i), score.part() == Part.BARRIER && !score.isOpen() && (score.intake() < 0 || score.intake() == i), score.intake() == i ? fill : 0);
    }

    private static void lightIntake(ServerLevel level, Arena arena, CoreFightPlaces.Intake intake, boolean lit, int fill) {
        for (var cell : McSlimeBlocks.CORE_SLIME_INTAKE.get().cells(arena.at(intake.at()), arena.facing(intake.facing()), lit, fill).entrySet())
            if (level.getBlockState(cell.getKey()).is(McSlimeBlocks.CORE_SLIME_INTAKE.get())) level.setBlock(cell.getKey(), cell.getValue(), Block.UPDATE_ALL);
    }

    private void won(ServerLevel level, @Nullable ServerPlayer by) {
        List<ServerPlayer> people = people(level);
        ServerPlayer winner = by != null ? by : people.isEmpty() ? null : people.getFirst();
        say(level, "won");
        end(level);
        if (!arena.practice() && !data.isLabyrinthStabilized()) PurificationBattleManager.completePurification(level, winner, data);
    }

    private void end(ServerLevel level) {
        bar.removeAllPlayers();
        Map<Arena, CoreFight> here = RUNNING.get(level);
        if (here != null) here.remove(arena);
        clear(level, arena, places);
        CoreFightArenas.get(level).setFighting(arena, false);
    }

    // --- what comes into the hall, and goes

    private void tarrComes(ServerLevel level) {
        if (tarr(level).size() >= CoreFightRules.TARR_AT_ONCE) return;
        // beside a growth if there is one, else anywhere on the battle floor
        List<Integer> growths = new ArrayList<>();
        for (int i = 0; i < left.length; i++) if (left[i] > 0) growths.add(i);
        BlockPos at = growths.isEmpty() ? floorSpot(level) : beside(level, spot(growths.get(level.getRandom().nextInt(growths.size()))));
        TarrSlimeEntity t = at == null ? null : McSlimeEntities.TARR_SLIME.get().create(level, EntitySpawnReason.EVENT);
        if (t == null) return;
        t.addTag(TARR_TAG);
        t.addTag(TAG);
        t.setPersistenceRequired();
        t.setPos(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        level.addFreshEntity(t);
    }

    private void slimeComes(ServerLevel level) {
        if (level.getEntitiesOfClass(BaseSlimeEntity.class, box(arena, places), s -> s.isAlive() && s.entityTags().contains(TAG)).size() >= CoreFightRules.SLIMES_AT_ONCE) return;
        BlockPos at = floorSpot(level);
        SlimeSpecies species = CoreFightRules.SLIMES.get(level.getRandom().nextInt(CoreFightRules.SLIMES.size()));
        BaseSlimeEntity s = at == null ? null : McSlimeEntities.getSlimeType(species).create(level, EntitySpawnReason.EVENT);
        if (s == null) return;
        s.setSpecies(species);
        s.addTag(TAG);
        s.setPersistenceRequired();
        s.setPos(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        level.addFreshEntity(s);
        puff(level, ParticleTypes.POOF, s.position(), 8, 0.3);
    }

    private List<TarrSlimeEntity> tarr(ServerLevel level) {
        return level.getEntitiesOfClass(TarrSlimeEntity.class, box(arena, places), t -> t.isAlive() && arena.holds(places.hall(), t.position()));
    }

    private static boolean standable(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.below()).isCollisionShapeFullBlock(level, p.below());
    }

    private static @Nullable BlockPos beside(ServerLevel level, BlockPos p) {
        List<BlockPos> free = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            BlockPos q = p.offset(dx, 0, dz);
            if ((Math.abs(dx) == 2 || Math.abs(dz) == 2) && standable(level, q)) free.add(q);
        }
        return free.isEmpty() ? null : free.get(level.getRandom().nextInt(free.size()));
    }

    private @Nullable BlockPos floorSpot(ServerLevel level) {
        RandomSource rng = level.getRandom();
        CoreFightPlaces.Slimes s = places.slimes();
        for (int i = 0; i < 16; i++) {
            double a = rng.nextDouble() * Math.PI * 2, r = s.from() + rng.nextDouble() * (s.to() - s.from());
            BlockPos p = arena.at(new BlockPos((int) Math.round(Math.cos(a) * r), s.y(), (int) Math.round(Math.sin(a) * r)));
            if (standable(level, p)) return p;
        }
        return null;
    }

    /** Takes away all that a battle brings, whichever battle it was; what belongs to the hall stays and is switched off. */
    @VisibleForTesting
    public static void clear(ServerLevel level, Arena arena, CoreFightPlaces places) {
        for (BlockPos g : places.growths()) removeOwn(level, arena.at(g), McSlimeBlocks.CORE_TARR_GROWTH.get());
        for (BlockPos p : exitCells(arena, places)) removeOwn(level, p, McSlimeBlocks.CORE_EXIT_SEAL.get());
        for (CoreFightPlaces.Intake i : places.intakes()) lightIntake(level, arena, i, false, 0);
        BlockPos top = arena.at(places.sprinkler());
        BlockState st = level.getBlockState(top);
        if (st.is(McSlimeBlocks.CORE_SPRINKLER.get()) && st.getValue(CoreSprinklerBlock.ON)) level.setBlock(top, st.setValue(CoreSprinklerBlock.ON, false), Block.UPDATE_ALL);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box(arena, places), e -> e.entityTags().contains(TAG) || e instanceof TarrSlimeEntity))
            if (arena.holds(places.hall(), e.position())) e.discard();
    }

    private static void removeOwn(ServerLevel level, BlockPos p, Block block) {
        if (level.getBlockState(p).is(block)) level.removeBlock(p, false);
    }

    private static boolean loaded(ServerLevel level, Arena arena, CoreFightPlaces places) {
        AABB b = box(arena, places);
        for (int cx = (int) Math.floor(b.minX) >> 4; cx <= (int) Math.floor(b.maxX) >> 4; cx++)
            for (int cz = (int) Math.floor(b.minZ) >> 4; cz <= (int) Math.floor(b.maxZ) >> 4; cz++) if (!level.hasChunk(cx, cz)) return false;
        return true;
    }

    // --- places in the world

    private BlockPos spot(int growth) { return arena.at(places.growths().get(growth)); }

    private static List<BlockPos> exitCells(Arena arena, CoreFightPlaces places) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(places.exitFrom(), places.exitTo())) out.add(arena.at(p.immutable()));
        return out;
    }

    static AABB box(Arena arena, CoreFightPlaces places) {
        CoreFightPlaces.Hall h = places.hall();
        BlockPos m = arena.middle();
        return new AABB(m.getX() - h.radius(), m.getY() + h.bottom(), m.getZ() - h.radius(), m.getX() + h.radius() + 1, m.getY() + h.top() + 1, m.getZ() + h.radius() + 1);
    }

    private AABB intakeBox(int i) {
        CoreFightPlaces.Intake in = places.intakes().get(i);
        AABB box = null;
        for (BlockPos p : McSlimeBlocks.CORE_SLIME_INTAKE.get().cells(arena.at(in.at()), arena.facing(in.facing()), false, 0).keySet()) box = box == null ? new AABB(p) : box.minmax(new AABB(p));
        return box;
    }

    private boolean inBarrier(Vec3 p) {
        CoreFightPlaces.Barrier b = places.barrier();
        BlockPos m = arena.at(new BlockPos(b.x(), 0, b.z()));
        return Math.hypot(p.x - m.getX() - 0.5D, p.z - m.getZ() - 0.5D) <= b.radius() && p.y >= m.getY() + b.bottom() && p.y <= m.getY() + b.top();
    }

    private int size(int i) { return Math.min(CoreTarrGrowthBlock.GROWN, since[i] / CoreFightRules.GROW_TICKS); }

    private BlockState growth(int i) {
        return McSlimeBlocks.CORE_TARR_GROWTH.get().defaultBlockState().setValue(CoreTarrGrowthBlock.RED, red[i] > 0).setValue(CoreTarrGrowthBlock.SIZE, size(i));
    }

    // --- what the players see and hear

    /** The living in the hall. */
    private List<ServerPlayer> people(ServerLevel level) {
        return crowd.apply(level).stream().filter(p -> p.level() == level && p.isAlive() && !p.isSpectator() && arena.holds(places.hall(), p.position())).toList();
    }

    private void showBar(List<ServerPlayer> people) {
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!people.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : people) if (p.connection != null) bar.addPlayer(p);
        bar.setProgress(Math.clamp(score.bar(), 0.0F, 1.0F));
    }

    /** Stand-in for the barrier of Tarr: a wall of dust round the core, red while it can be hurt, and water from the sprinkler. */
    private void showBarrier(ServerLevel level) {
        CoreFightPlaces.Barrier b = places.barrier();
        BlockPos m = arena.at(new BlockPos(b.x(), 0, b.z()));
        var dust = new DustParticleOptions(score.isOpen() ? RED_DUST : PURPLE_DUST, 4.0F);
        RandomSource rng = level.getRandom();
        double middle = (b.bottom() + b.top()) / 2.0D, half = (b.top() - b.bottom()) / 2.0D;
        for (int i = 0; i < 48; i++) {
            double a = rng.nextDouble() * Math.PI * 2, up = rng.nextDouble() * 2 - 1, r = b.radius() * Math.sqrt(1 - up * up);
            level.sendParticles(dust, true, false, m.getX() + 0.5D + Math.cos(a) * r, m.getY() + middle + up * half, m.getZ() + 0.5D + Math.sin(a) * r, 1, 0.3, 0.3, 0.3, 0.0);
        }
        if (!score.isOpen()) return;
        BlockPos nozzle = arena.at(places.sprinkler()).below(CoreSprinklerBlock.NOZZLE);
        for (int i = 0; i < 24; i++) {
            double a = rng.nextDouble() * Math.PI * 2, r = rng.nextDouble() * b.radius();
            level.sendParticles(ParticleTypes.FALLING_WATER, true, false, nozzle.getX() + 0.5D + Math.cos(a) * r, nozzle.getY() - rng.nextInt(12), nozzle.getZ() + 0.5D + Math.sin(a) * r, 1, 0.2, 0.2, 0.2, 0.0);
        }
    }

    /** A reminder by Gigi, in our own short words and not SR2's lines. */
    private void say(ServerLevel level, String what) {
        for (ServerPlayer p : people(level)) if (p.connection != null && !p.isFakePlayer()) p.sendSystemMessage(Component.translatable("dialogue.mcslime.gigi.core_fight." + what));
    }

    private void tellPeople(ServerLevel level, Component message) {
        for (ServerPlayer p : people(level)) if (p.connection != null && !p.isFakePlayer()) p.sendOverlayMessage(message);
    }

    private static void puff(ServerLevel level, ParticleOptions what, Vec3 at, int n, double spread) {
        level.sendParticles(what, at.x, at.y, at.z, n, spread, spread, spread, 0.05D);
    }

    private static void sound(ServerLevel level, BlockPos at, SoundEvent what, float volume, float pitch) {
        level.playSound(null, at, what, SoundSource.HOSTILE, volume, pitch);
    }
}
