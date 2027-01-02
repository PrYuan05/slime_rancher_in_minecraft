package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.block.CorePlortIntakeBlock;
import com.pryuan.mcslime.block.CoreSprinklerBlock;
import com.pryuan.mcslime.block.CoreTarrGrowthBlock;
import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import com.pryuan.mcslime.mechanic.corefight.CoreFightArenas.Arena;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Fed;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Part;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import com.pryuan.mcslime.slime.SlimeSpecies;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * The last battle in the Prisma Core hall, in SR2's two parts (plan agreed by the user 2026-12-24). First Tarr growths come up at fixed spots and
 * are washed away. Then a barrier of Tarr shuts round the core: six plorts of the kind asked for, shot into one of two intakes, start the
 * sprinkler, and only while that runs does water hurt the barrier. All players in the hall share the battle. It is lost, with nothing taken, once
 * none is left in there.
 * <p>
 * {@link CoreFightArenas} keeps how it stands in the world's file. Opened again, it waits until a player is in the hall and then goes on.
 * {@link CoreFightRules} has the numbers, {@link CoreFightPlaces} the spots. client/render/CoreFightRenderer draws what moves of it.
 */
public final class CoreFight {
    /** How a battle stands, for the world's file. Its Tarr, slimes and plorts are saved with the world itself. */
    public record State(CoreFightScore.State score, List<Integer> left, List<Integer> red, List<Integer> since, int nextGrowth, int nextTarr, int nextSlime,
                        int nextPlort, int age, List<UUID> fought, Map<UUID, Map<String, Integer>> carried) {
        public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                CoreFightScore.State.CODEC.fieldOf("score").forGetter(State::score),
                Codec.INT.listOf().fieldOf("left").forGetter(State::left),
                Codec.INT.listOf().fieldOf("red").forGetter(State::red),
                Codec.INT.listOf().fieldOf("since").forGetter(State::since),
                Codec.INT.fieldOf("next_growth").forGetter(State::nextGrowth),
                Codec.INT.fieldOf("next_tarr").forGetter(State::nextTarr),
                Codec.INT.fieldOf("next_slime").forGetter(State::nextSlime),
                Codec.INT.fieldOf("next_plort").forGetter(State::nextPlort),
                Codec.INT.fieldOf("age").forGetter(State::age),
                UUIDUtil.CODEC.listOf().optionalFieldOf("fought", List.of()).forGetter(State::fought),
                Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, Codec.INT)).optionalFieldOf("carried", Map.of()).forGetter(State::carried)
        ).apply(i, State::new));

        /** Whether a battle in this hall can stand like this. */
        boolean fits(CoreFightPlaces places) {
            int spots = places.growths().size();
            return score.fits(places.intakes().size()) && left.size() == spots && red.size() == spots && since.size() == spots
                    && left.stream().allMatch(n -> n >= 0 && n <= CoreFightRules.SPRAYS_PER_GROWTH && (n == 0 || score.part() == Part.GROWTHS))
                    && red.stream().allMatch(n -> n >= 0 && n <= CoreFightRules.RED_TICKS) && since.stream().allMatch(n -> n >= 0);
        }
    }

    private record Shot(UUID by, int ticks) {}

    /** On all that a battle brings into the hall. The Tarr's is known to {@code TarrCapManager}, which leaves them out of its count. */
    private static final String TARR_TAG = "purification_tarr", TAG = "core_fight";

    private static final double SPRAY_REACH = 8.0D, SPRAY_STEP = 0.25D;
    /** A card shows for 60 ticks: sent anew every {@link #SAY_AGAIN}, Gigi's words stay for seven seconds. */
    private static final int SAY_AGAIN = 40, SAY_LONGER = 2 * SAY_AGAIN;
    private static final int RED_DUST = 0xFF3048;
    /** Water hits without a pause: the sound of it comes again only after so many ticks. */
    private static final int HIT_AGAIN = 6, BLOCK_AGAIN = 8;
    /** How fast the barrier throws out who is in it, in blocks a tick. */
    private static final double THROWS = 0.55D;

    /** By level, then by hall. */
    private static final Map<ServerLevel, Map<Arena, CoreFight>> RUNNING = new HashMap<>();

    private final Arena arena;
    private final CoreFightPlaces places;
    private final ProgressionSavedData data;
    private final Function<ServerLevel, List<ServerPlayer>> crowd;
    private final CoreFightScore score;
    private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("bossbar.mcslime.core_fight.growths"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    /** For every spot: how many sprays its growth still takes, 0 when there is none; and how long it stays red. */
    private final int[] left, red, since;
    /** When each growth, and last the barrier, was heard being hit. */
    private final long[] heard;
    /** What was just shot, by whom, and how long it still counts as that. */
    private final Map<UUID, Shot> shot = new HashMap<>();
    /** By player: how many of the battle's own slimes and plorts are in the Vacpack, by {@code VacHotbar}'s name for them. */
    private final Map<UUID, Map<String, Integer>> carried = new HashMap<>();
    /** Everyone who has been in it. */
    private final Set<UUID> fought = new HashSet<>();
    private int nextGrowth = CoreFightRules.GROWTH_EVERY[0], nextTarr = CoreFightRules.TARR_EVERY[0], nextSlime, nextPlort = CoreFightRules.PLORT_EVERY, nobody, age;
    /** What Gigi said last stays on the card at the top of the screen so many ticks longer. */
    private @Nullable Component said;
    private int sayLeft;
    /** Opened again with the world: nothing happens until a player is in the hall. */
    private boolean waiting;

    private CoreFight(Arena arena, CoreFightPlaces places, ProgressionSavedData data, Function<ServerLevel, List<ServerPlayer>> crowd, CoreFightScore score) {
        this.arena = arena;
        this.places = places;
        this.data = data;
        this.crowd = crowd;
        this.score = score;
        left = new int[places.growths().size()];
        red = new int[left.length];
        since = new int[left.length];
        heard = new long[left.length + 1];
        bar.setPlayBossMusic(true);   // client/ZoneMusicClient
    }

    public CoreFightScore score() { return score; }

    @VisibleForTesting
    public State state() {
        Map<UUID, Map<String, Integer>> packs = new HashMap<>();
        carried.forEach((id, own) -> { if (!own.isEmpty()) packs.put(id, Map.copyOf(own)); });
        return new State(score.state(), Arrays.stream(left).boxed().toList(), Arrays.stream(red).boxed().toList(), Arrays.stream(since).boxed().toList(),
                nextGrowth, nextTarr, nextSlime, nextPlort, age, List.copyOf(fought), packs);
    }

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
        Map<Arena, CoreFight> here = here(level);
        if (here.containsKey(arena)) return null;
        if (!arena.practice() && data.isPurificationActive()) data.setPurificationState(false, 0);   // an old save in the middle of the battle of 18 growths
        CoreFight f = new CoreFight(arena, places, data, crowd, new CoreFightScore(level.getRandom()));
        clear(level, arena, places);
        here.put(arena, f);
        CoreFightArenas.get(level).setBattle(arena, f::state);
        f.bringIn(f.people(level));
        f.sealExit(level);
        for (int i = 0; i < CoreFightRules.GROWTHS_AT_START; i++) f.growOne(level);
        f.showBar(f.people(level));
        f.say(level, "start");
        f.sound(level, arena.at(new BlockPos(0, 6, 0)), McSlimeSounds.PRISMA_BARRIER_START.get(), 2.0F, 1.0F);
        return f;
    }

    /** A battle as the world's file has it, waiting for a player. Null if it cannot have stood like that. */
    @VisibleForTesting
    public static @Nullable CoreFight resume(ServerLevel level, Arena arena, CoreFightPlaces places, ProgressionSavedData data, Function<ServerLevel, List<ServerPlayer>> crowd, State how) {
        if (!how.fits(places)) return null;
        CoreFight f = new CoreFight(arena, places, data, crowd, new CoreFightScore(level.getRandom(), how.score()));
        for (int i = 0; i < f.left.length; i++) {
            f.left[i] = how.left().get(i);
            f.red[i] = how.red().get(i);
            f.since[i] = how.since().get(i);
        }
        f.nextGrowth = how.nextGrowth();
        f.nextTarr = how.nextTarr();
        f.nextSlime = how.nextSlime();
        f.nextPlort = how.nextPlort();
        f.age = how.age();
        f.fought.addAll(how.fought());
        how.carried().forEach((id, own) -> f.carried.put(id, new HashMap<>(own)));
        f.waiting = true;
        f.nameBar();
        RUNNING.computeIfAbsent(level, l -> new HashMap<>()).put(arena, f);
        CoreFightArenas.get(level).setBattle(arena, f::state);
        return f;
    }

    /** The battles of a level. Asked for the first time, it takes up those that were going on when the world was closed. */
    private static Map<Arena, CoreFight> here(ServerLevel level) {
        Map<Arena, CoreFight> here = RUNNING.get(level);
        if (here != null) return here;
        RUNNING.put(level, here = new HashMap<>());
        CoreFightArenas saved = CoreFightArenas.get(level);
        for (Arena a : saved.fighting())
            saved.battle(a).ifPresent(how -> resume(level, a, CoreFightPlaces.HALL, ProgressionSavedData.get(level), ServerLevel::players, how));
        return here;
    }

    public static @Nullable CoreFight in(ServerLevel level, Arena arena) { return here(level).get(arena); }

    /** Every tick of a level. */
    public static void tick(ServerLevel level) {
        Map<Arena, CoreFight> here = here(level);
        CoreFightArenas saved = CoreFightArenas.get(level);
        // a battle that the file does not tell in a way that can be: its hall is cleared once it is loaded, and Gigi offers it anew
        for (Arena a : saved.fighting()) if (!here.containsKey(a) && loaded(level, a, CoreFightPlaces.HALL)) {
            clear(level, a, CoreFightPlaces.HALL);
            saved.endBattle(a);
        }
        // the same if the file has forgotten the battle altogether: nobody may be shut in
        if (level.getGameTime() % 40 == 0) for (Arena a : saved.arenas()) if (!here.containsKey(a) && level.isLoaded(a.at(CoreFightPlaces.HALL.exitFrom()))
                && level.getBlockState(a.at(CoreFightPlaces.HALL.exitFrom())).is(McSlimeBlocks.CORE_EXIT_SEAL.get()) && loaded(level, a, CoreFightPlaces.HALL)) clear(level, a, CoreFightPlaces.HALL);
        for (CoreFight f : List.copyOf(here.values())) f.step(level);
    }

    /** The server has stopped: another world may be opened in the same game. */
    public static void forgetAll() {
        RUNNING.clear();
        CoreFightTalk.forgetAll();
    }

    /** As if the world had been closed in the middle of it. */
    @VisibleForTesting
    public static void forget(ServerLevel level, Arena arena) {
        CoreFight f = here(level).remove(arena);
        if (f != null) f.bar.removeAllPlayers();
    }

    /** Stops the battle without a winner and clears its hall. */
    public static void stop(ServerLevel level, Arena arena) {
        CoreFight f = in(level, arena);
        if (f != null) f.end(level);
    }

    /** A player sprays water once: it hits each growth on its way once, and the barrier once. */
    public static void spray(ServerLevel level, @Nullable ServerPlayer by, Vec3 eye, Vec3 look) {
        for (CoreFight f : List.copyOf(here(level).values()))
            if (f.arena.holds(f.places.hall(), eye)) f.sprayed(level, by, eye, look);
    }

    /** Whether a battle has brought this slime or plort: such a slime eats no plorts, and such a plort never joins a pile. */
    public static boolean brought(Entity e) { return e.entityTags().contains(TAG); }

    /** A Vacpack has taken {@code n} of this in, where it is only a number in a stack: the battle's own are remembered as {@code entry}. */
    public static void taken(ServerLevel level, Player by, Entity what, String entry, int n) {
        if (!brought(what)) return;
        for (CoreFight f : here(level).values())
            if (f.arena.holds(f.places.hall(), what.position())) f.carried.computeIfAbsent(by.getUUID(), id -> new HashMap<>()).merge(entry, n, Integer::sum);
    }

    /**
     * A player has shot this: for a moment an intake takes it, or throws it back. It is a new one, so if the Vacpack holds some of the battle's own
     * of its kind it becomes one of them again. Those go first; what is shot beyond their number is the player's own and stays when the battle ends.
     */
    public static void shot(ServerLevel level, Player by, Entity what, String entry) {
        for (CoreFight f : here(level).values()) {
            if (!f.arena.holds(f.places.hall(), what.position())) continue;
            f.shot.put(what.getUUID(), new Shot(by.getUUID(), CoreFightRules.SHOT_TICKS));
            Map<String, Integer> own = f.carried.get(by.getUUID());
            if (own == null || !own.containsKey(entry)) continue;
            own.computeIfPresent(entry, (e, n) -> n > 1 ? n - 1 : null);
            what.addTag(TAG);
        }
    }

    /** Two drops of which one is the battle's own, or on its way to an intake: they must not become one pile. */
    public static boolean apart(ItemEntity a, ItemEntity b) {
        if (brought(a) || brought(b)) return true;
        if (!(a.level() instanceof ServerLevel level)) return false;
        for (CoreFight f : RUNNING.getOrDefault(level, Map.of()).values()) if (f.shot.containsKey(a.getUUID()) || f.shot.containsKey(b.getUUID())) return true;
        return false;
    }

    /** A lost battle takes nothing (user 2026-12-24): who is knocked out in it keeps what is in the Vacpack. */
    public static boolean keepsPack(ServerPlayer player) {
        for (CoreFight f : here(player.level()).values()) if (f.arena.holds(f.places.hall(), player.position())) return true;
        return false;
    }

    /**
     * What may not come into the level: a Tarr over the battle's limit, also one that a biting Tarr splits off, and what a battle that is over
     * has left.
     */
    public static boolean refuses(ServerLevel level, Entity e) {
        boolean ours = brought(e), tarr = e instanceof TarrSlimeEntity;
        if (!ours && !tarr) return false;
        for (CoreFight f : here(level).values())
            if (f.arena.holds(f.places.hall(), e.position())) return tarr && f.tarr(level).stream().filter(t -> t != e).count() >= CoreFightRules.TARR_AT_ONCE;
        return ours;
    }

    // --- its course

    @VisibleForTesting
    public void step(ServerLevel level) {
        List<ServerPlayer> people = people(level);
        if (waiting) {
            if (people.isEmpty()) return;
            waiting = false;
            bringIn(people);
            putBack(level);
        }
        bringIn(people);
        CoreFightArenas.get(level).setDirty();
        showBar(people);
        if (people.isEmpty()) {
            if (++nobody >= CoreFightRules.NOBODY_TICKS) {
                for (UUID id : fought) {
                    ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                    if (p == null) continue;
                    p.sendSystemMessage(Component.translatable("message.mcslime.core_fight.lost"));
                    p.sendOverlayMessage(Component.translatable("message.mcslime.core_fight.lost"));
                }
                end(level);
            }
            return;
        }
        nobody = 0;
        age++;
        for (ServerPlayer p : people) fought.add(p.getUUID());
        if (sayLeft > 0 && --sayLeft % SAY_AGAIN == 0) for (ServerPlayer p : people) card(p, said);
        shot.replaceAll((id, s) -> new Shot(s.by(), s.ticks() - 1));
        shot.values().removeIf(s -> s.ticks() <= 0);
        if (--nextTarr <= 0) {
            nextTarr = score.part() == Part.GROWTHS ? CoreFightRules.TARR_EVERY[score.fierceness()] : CoreFightRules.TARR_EVERY_IN_SECOND_PART;
            tarrComes(level);
        }
        if (score.part() == Part.GROWTHS) firstPart(level);
        else secondPart(level);
    }

    private void firstPart(ServerLevel level) {
        for (int i = 0; i < left.length; i++) {
            if (left[i] <= 0) continue;
            boolean pales = red[i] > 0 && --red[i] == 0;
            int was = size(i);
            since[i]++;
            if (size(i) > was && inTheWay(level, i, size(i))) since[i]--;   // it waits rather than shut a player in
            if (pales || size(i) > was) putGrowth(level, i);
        }
        if (--nextGrowth > 0) return;
        nextGrowth = CoreFightRules.GROWTH_EVERY[score.fierceness()];
        growOne(level);
    }

    /** Nobody of the battle is left beyond the way out that it shut. */
    private void bringIn(List<ServerPlayer> people) {
        for (ServerPlayer p : people) {
            Vec3 in = places.insideTheExit(arena.inHall(p.position()));
            if (in == null) continue;
            Vec3 to = arena.inWorld(in);
            p.teleportTo(to.x, to.y, to.z);
        }
    }

    /** The barrier lets nobody stay in it: it would be a place where no Tarr comes and no aim is needed. */
    private void throwOut(ServerLevel level) {
        BlockPos m = arena.at(new BlockPos(places.barrier().x(), 0, places.barrier().z()));
        for (ServerPlayer p : people(level)) {
            if (!inBarrier(p.position()) || p.getAbilities().flying) continue;
            Vec3 out = new Vec3(p.getX() - m.getX() - 0.5D, 0, p.getZ() - m.getZ() - 0.5D);
            out = out.lengthSqr() < 1.0E-4D ? arena.facing(Direction.EAST).getUnitVec3() : out.normalize();
            p.setDeltaMovement(out.x * THROWS, Math.max(p.getDeltaMovement().y, p.onGround() ? 0.2D : -0.3D), out.z * THROWS);
            p.syncVelocity = true;
            if (age % 5 == 0) puff(level, ParticleTypes.SMOKE, p.position().add(0, 1, 0), 6, 0.3);
        }
    }

    private void secondPart(ServerLevel level) {
        throwOut(level);
        if (--nextSlime <= 0) {
            nextSlime = CoreFightRules.SLIME_EVERY;
            slimeComes(level);
        }
        if (score.want() != null && --nextPlort <= 0 && plortComes(level)) nextPlort = CoreFightRules.PLORT_EVERY;
        takeShots(level);
        if (score.tick()) {
            opened(level, false);
            say(level, "shut", plort(score.want()));
        }
        if (age % 4 == 0 && score.isOpen()) rain(level);
    }

    /** One more growth at a free spot, if there may be one. */
    private void growOne(ServerLevel level) {
        List<Integer> free = new ArrayList<>();
        int there = 0;
        for (int i = 0; i < left.length; i++) {
            if (left[i] > 0) there++;
            else if (cells(i, 0).keySet().stream().allMatch(p -> level.getBlockState(p).isAir()) && !inTheWay(level, i, 0)) free.add(i);
        }
        if (there >= CoreFightRules.GROWTHS_AT_ONCE || free.isEmpty()) return;
        int i = free.get(level.getRandom().nextInt(free.size()));
        left[i] = CoreFightRules.SPRAYS_PER_GROWTH;
        red[i] = 0;
        since[i] = 0;
        putGrowth(level, i);
        puff(level, ParticleTypes.SMOKE, Vec3.atCenterOf(spot(i)), 20, 0.5);
        sound(level, spot(i), McSlimeSounds.TARR_GROWTH_SPAWN.get(), 1.5F, 1.0F);
    }

    private void sprayed(ServerLevel level, @Nullable ServerPlayer by, Vec3 eye, Vec3 look) {
        Set<Integer> hit = new HashSet<>();
        boolean barrier = false;
        for (double d = 0.0D; d <= SPRAY_REACH && score.part() != Part.WON; d += SPRAY_STEP) {
            Vec3 p = eye.add(look.scale(d));
            for (int i = 0; i < left.length; i++)
                if (left[i] > 0 && !hit.contains(i) && body(i, size(i)).inflate(0.3D).contains(p)) {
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
            putGrowth(level, i);
            puff(level, ParticleTypes.SPLASH, body(i, size(i)).getCenter(), 10, 0.5);
            if (hearsAgain(level, i, HIT_AGAIN)) sound(level, at, McSlimeSounds.TARR_GROWTH_HIT.get(), 1.0F, 1.0F);
            return;
        }
        removeGrowth(level, at);
        puff(level, ParticleTypes.SPLASH, Vec3.atCenterOf(at), 30, 0.8);
        puff(level, new DustParticleOptions(RED_DUST, 2.0F), Vec3.atCenterOf(at), 20, 0.8);
        sound(level, at, McSlimeSounds.TARR_GROWTH_WASH.get(), 1.5F, 1.0F);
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
        for (int i = 0; i < left.length; i++) removeGrowth(level, spot(i));
        nameBar();
        runSprinkler(level, arena, places, true, false);
        intakes(level);
        say(level, "barrier", plort(score.want()));
        allHear(level, McSlimeSounds.CORE_BARRIER_RISE.get());
    }

    /** Whether so many ticks have gone by since this was last heard; then it is heard now. */
    private boolean hearsAgain(ServerLevel level, int what, int after) {
        long now = level.getGameTime();
        if (now >= heard[what] && now - heard[what] < after) return false;
        heard[what] = now;
        return true;
    }

    /** From the middle of the hall, to its farthest corner. */
    private void allHear(ServerLevel level, SoundEvent what) { sound(level, arena.at(new BlockPos(0, 6, 0)), what, 3.0F, 1.0F); }

    private void barrierHit(ServerLevel level, @Nullable ServerPlayer by, Vec3 at) {
        if (!score.sprayBarrier()) {
            puff(level, ParticleTypes.SMOKE, at, 6, 0.2);
            if (hearsAgain(level, left.length, BLOCK_AGAIN)) sound(level, BlockPos.containing(at), McSlimeSounds.CORE_BARRIER_BLOCK.get(), 1.0F, 1.0F);
            if (by != null && sayLeft == 0) card(by, Component.translatable("message.mcslime.core_fight.barrier_shut"));   // not over what Gigi just said
            return;
        }
        puff(level, ParticleTypes.SPLASH, at, 12, 0.4);
        puff(level, new DustParticleOptions(RED_DUST, 2.0F), at, 8, 0.4);
        if (hearsAgain(level, left.length, HIT_AGAIN)) sound(level, BlockPos.containing(at), McSlimeSounds.TARR_GROWTH_WASH.get(), 1.0F, 1.0F);
        if (score.part() == Part.WON) won(level);
    }

    /** What was shot against the front of an intake: the plorts it asks for go in, all else comes back. */
    private void takeShots(ServerLevel level) {
        if (shot.isEmpty()) return;
        for (int i = 0; i < places.intakes().size(); i++) {
            Vec3 front = arena.facing(places.intakes().get(i).facing()).getUnitVec3();
            for (Entity e : level.getEntitiesOfClass(Entity.class, mouth(i), e -> e.isAlive() && shot.containsKey(e.getUUID()))) {
                Shot s = shot.remove(e.getUUID());
                ItemStack stack = e instanceof ItemEntity item ? item.getItem() : ItemStack.EMPTY;
                Fed fed = score.feed(i, kindOf(stack));
                if (fed == Fed.IN || fed == Fed.OPENED) {
                    puff(level, ParticleTypes.HAPPY_VILLAGER, e.position(), 12, 0.4);
                    sound(level, e.blockPosition(), McSlimeSounds.CORE_INTAKE_ACCEPT.get(), 1.0F, 1.0F);
                    if (stack.getCount() > 1) ((ItemEntity) e).setItem(stack.copyWithCount(stack.getCount() - 1));
                    else e.discard();
                }
                if (fed == Fed.OPENED) {
                    opened(level, true);
                    say(level, "open");
                } else if (fed == Fed.IN) {
                    tellPeople(level, Component.translatable("message.mcslime.core_fight.plorts_in", plort(score.want()), score.plorts(), CoreFightRules.PLORTS_TO_OPEN));
                    intakes(level);
                }
                if (!e.isAlive()) continue;
                e.setDeltaMovement(front.scale(0.35D).add(0.0D, 0.25D, 0.0D));
                e.needsSync = true;
                if (fed != Fed.IN && fed != Fed.OPENED) sound(level, e.blockPosition(), McSlimeSounds.CORE_INTAKE_REJECT.get(), 1.0F, 1.0F);
                ServerPlayer by = level.getServer().getPlayerList().getPlayer(s.by());
                if (by == null || fed == Fed.IN) continue;
                sayLeft = 0;
                by.sendOverlayMessage(switch (fed) {
                    case WRONG_KIND -> Component.translatable("message.mcslime.core_fight.wrong_kind", plort(score.want()));
                    case OTHER_INTAKE -> Component.translatable("message.mcslime.core_fight.other_intake");
                    default -> Component.translatable("message.mcslime.core_fight.intake_full");
                });
            }
        }
    }

    /** Whose plort this is; null for all else. */
    private static @Nullable SlimeSpecies kindOf(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "mcslime".equals(id.getNamespace()) ? SlimeSpecies.byPlortId(id.getPath()) : null;
    }

    private static Component plort(@Nullable SlimeSpecies kind) { return kind == null ? Component.empty() : McSlimeItems.getPlortItem(kind).getDefaultInstance().getHoverName(); }

    /** The sprinkler starts or stops. */
    private void opened(ServerLevel level, boolean open) {
        runSprinkler(level, arena, places, true, open);
        nameBar();
        intakes(level);
        if (!open) return;
        allHear(level, McSlimeSounds.CORE_SPRINKLER_START.get());
        allHear(level, McSlimeSounds.CORE_SPRINKLER_RUN.get());
        allHear(level, McSlimeSounds.CORE_BARRIER_OPEN.get());
    }

    /** Lights the intakes that take plorts now, and shows on the screens which kind, and on the one in use how many it has. */
    private void intakes(ServerLevel level) {
        for (int i = 0; i < places.intakes().size(); i++)
            showIntake(level, arena, places.intakes().get(i), score.want() != null && (score.intake() < 0 || score.intake() == i), score.want(), score.intake() == i ? score.plorts() : 0);
    }

    private static void showIntake(ServerLevel level, Arena arena, CoreFightPlaces.Intake intake, boolean lit, @Nullable SlimeSpecies want, int fill) {
        for (var cell : CoreFightGround.intake(arena, intake, lit, want, fill).entrySet())
            if (level.getBlockState(cell.getKey()).is(cell.getValue().getBlock())) level.setBlock(cell.getKey(), cell.getValue(), Block.UPDATE_ALL);
    }

    /** Whether the barrier is there, which is drawn from the sprinkler's block, and whether the sprinkler runs. */
    private static void runSprinkler(ServerLevel level, Arena arena, CoreFightPlaces places, boolean barrier, boolean on) {
        BlockPos at = arena.at(places.sprinkler());
        BlockState st = level.getBlockState(at);
        if (!st.is(McSlimeBlocks.CORE_SPRINKLER.get())) return;
        BlockState to = st.setValue(CoreSprinklerBlock.BARRIER, barrier).setValue(CoreSprinklerBlock.ON, on);
        if (to != st) level.setBlock(at, to, Block.UPDATE_ALL);
    }

    private void sealExit(ServerLevel level) {
        for (BlockPos p : exitCells(arena, places)) if (level.getBlockState(p).isAir()) level.setBlock(p, McSlimeBlocks.CORE_EXIT_SEAL.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    /** The hall as this battle has it, whatever the blocks say that were saved with the world. */
    private void putBack(ServerLevel level) {
        for (int i = 0; i < left.length; i++) {
            removeGrowth(level, spot(i));
            if (left[i] > 0) putGrowth(level, i);
        }
        sealExit(level);
        runSprinkler(level, arena, places, score.part() == Part.BARRIER, score.isOpen());
        intakes(level);
    }

    /** All in the hall have won it together: the first time each of them gets a trophy. */
    private void won(ServerLevel level) {
        List<ServerPlayer> people = people(level);
        say(level, "won");
        allHear(level, McSlimeSounds.CORE_FIGHT_WON.get());
        end(level);
        if (!arena.practice() && !data.isLabyrinthStabilized()) PurificationBattleManager.completePurification(level, people, data);
    }

    private void end(ServerLevel level) {
        bar.removeAllPlayers();
        Map<Arena, CoreFight> here = RUNNING.get(level);
        if (here != null) here.remove(arena);
        clear(level, arena, places);
        CoreFightArenas.get(level).endBattle(arena);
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

    /** One more slime; some of the kind whose plorts are asked for are always there, if need be in place of another. */
    private void slimeComes(ServerLevel level) {
        List<BaseSlimeEntity> own = own(level, BaseSlimeEntity.class);
        SlimeSpecies want = score.want();
        boolean wanted = want != null && own.stream().filter(s -> s.getSpecies() == want).count() < CoreFightRules.WANTED_AT_LEAST;
        if (own.size() >= CoreFightRules.SLIMES_AT_ONCE && !wanted) return;
        BlockPos at = floorSpot(level);
        SlimeSpecies species = wanted ? want : CoreFightRules.KINDS.get(level.getRandom().nextInt(CoreFightRules.KINDS.size()));
        BaseSlimeEntity s = at == null ? null : McSlimeEntities.getSlimeType(species).create(level, EntitySpawnReason.EVENT);
        if (s == null) return;
        if (own.size() >= CoreFightRules.SLIMES_AT_ONCE) own.stream().filter(o -> o.getSpecies() != want).findFirst().ifPresent(o -> {
            puff(level, ParticleTypes.POOF, o.position(), 8, 0.3);
            o.discard();
        });
        s.setSpecies(species);
        s.addTag(TAG);
        s.setPersistenceRequired();
        s.setPos(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D);
        level.addFreshEntity(s);
        puff(level, ParticleTypes.POOF, s.position(), 8, 0.3);
    }

    /** One of the slimes asked for drops a plort; false if there is none, or enough of its plorts lie about. */
    private boolean plortComes(ServerLevel level) {
        SlimeSpecies want = score.want();
        List<BaseSlimeEntity> from = own(level, BaseSlimeEntity.class).stream().filter(s -> s.getSpecies() == want).toList();
        if (from.isEmpty()) return false;
        List<ItemEntity> lying = own(level, ItemEntity.class);
        if (lying.size() >= CoreFightRules.PLORTS_AT_ONCE) {
            var other = lying.stream().filter(i -> kindOf(i.getItem()) != want).max(Comparator.comparingInt(i -> i.tickCount));
            if (other.isEmpty()) return false;
            other.get().discard();
        }
        BaseSlimeEntity s = from.get(level.getRandom().nextInt(from.size()));
        RandomSource rng = level.getRandom();
        ItemEntity drop = new ItemEntity(level, s.getX(), s.getY() + s.getBbHeight() * 0.6D, s.getZ(), new ItemStack(McSlimeItems.getPlortItem(want)),
                (rng.nextDouble() - 0.5D) * 0.2D, 0.28D, (rng.nextDouble() - 0.5D) * 0.2D);
        drop.addTag(TAG);
        drop.setPickUpDelay(10);
        level.addFreshEntity(drop);
        sound(level, s.blockPosition(), McSlimeSounds.SLIME_PLORT_POP.get(), 0.8F, 1.0F);
        return true;
    }

    private <T extends Entity> List<T> own(ServerLevel level, Class<T> what) {
        return level.getEntitiesOfClass(what, box(arena, places), e -> e.isAlive() && brought(e) && arena.holds(places.hall(), e.position()));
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
        for (BlockPos g : places.growths()) removeGrowth(level, arena.at(g));
        for (BlockPos p : exitCells(arena, places)) removeOwn(level, p, McSlimeBlocks.CORE_EXIT_SEAL.get());
        for (CoreFightPlaces.Intake i : places.intakes()) showIntake(level, arena, i, false, null, 0);
        runSprinkler(level, arena, places, false, false);
        for (Entity e : level.getEntitiesOfClass(Entity.class, box(arena, places), e -> brought(e) || e instanceof TarrSlimeEntity))
            if (arena.holds(places.hall(), e.position())) e.discard();
    }

    private static void removeOwn(ServerLevel level, BlockPos p, Block block) {
        if (level.getBlockState(p).is(block)) level.removeBlock(p, false);
    }

    private static void removeGrowth(ServerLevel level, BlockPos main) {
        for (BlockPos p : McSlimeBlocks.CORE_TARR_GROWTH.get().cells(main, 0, false).keySet()) removeOwn(level, p, McSlimeBlocks.CORE_TARR_GROWTH.get());
    }

    static boolean loaded(ServerLevel level, Arena arena, CoreFightPlaces places) {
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

    /** Right in front of an intake, not of its gauge. */
    private AABB mouth(int i) {
        CoreFightPlaces.Intake in = places.intakes().get(i);
        BlockPos at = arena.at(in.at());
        var facing = arena.facing(in.facing());
        AABB box = new AABB(at).minmax(new AABB(at.relative(facing.getCounterClockWise(), CorePlortIntakeBlock.WIDE - 1).above(CorePlortIntakeBlock.HIGH - 1)));
        return box.move(facing.getUnitVec3().scale(0.4D));
    }

    private boolean inBarrier(Vec3 p) {
        CoreFightPlaces.Barrier b = places.barrier();
        BlockPos m = arena.at(new BlockPos(b.x(), 0, b.z()));
        return Math.hypot(p.x - m.getX() - 0.5D, p.z - m.getZ() - 0.5D) <= b.radius() && p.y >= m.getY() + b.bottom() && p.y <= m.getY() + b.top();
    }

    private int size(int i) { return Math.min(CoreTarrGrowthBlock.GROWN, since[i] / CoreFightRules.GROW_TICKS); }

    private Map<BlockPos, BlockState> cells(int i, int size) { return McSlimeBlocks.CORE_TARR_GROWTH.get().cells(spot(i), size, red[i] > 0); }

    /** Only where nothing else stands. */
    private void putGrowth(ServerLevel level, int i) {
        cells(i, size(i)).forEach((p, st) -> {
            BlockState there = level.getBlockState(p);
            if (there.isAir() || there.is(st.getBlock())) level.setBlock(p, st, Block.UPDATE_ALL);
        });
    }

    private AABB body(int i, int size) { return CoreTarrGrowthBlock.body(size).move(spot(i)); }

    private boolean inTheWay(ServerLevel level, int i, int size) {
        AABB body = body(i, size);
        return people(level).stream().anyMatch(p -> p.getBoundingBox().intersects(body));
    }

    // --- what the players see and hear

    /** The living in the hall. */
    private List<ServerPlayer> people(ServerLevel level) {
        return crowd.apply(level).stream().filter(p -> p.level() == level && p.isAlive() && !p.isSpectator() && arena.holds(places.hall(), p.position())).toList();
    }

    private void nameBar() {
        bar.setName(Component.translatable("bossbar.mcslime.core_fight." + (score.part() == Part.GROWTHS ? "growths" : "barrier")));
        bar.setColor(score.isOpen() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
    }

    private void showBar(List<ServerPlayer> people) {
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!people.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : people) if (p.connection != null) bar.addPlayer(p);
        bar.setProgress(Math.clamp(score.bar(), 0.0F, 1.0F));
    }

    /** Water from the sprinkler, all over the barrier. */
    private void rain(ServerLevel level) {
        CoreFightPlaces.Barrier b = places.barrier();
        RandomSource rng = level.getRandom();
        BlockPos nozzle = arena.at(places.sprinkler()).below(CoreSprinklerBlock.NOZZLE);
        for (int i = 0; i < 24; i++) {
            double a = rng.nextDouble() * Math.PI * 2, r = rng.nextDouble() * b.radius();
            level.sendParticles(ParticleTypes.FALLING_WATER, true, false, nozzle.getX() + 0.5D + Math.cos(a) * r, nozzle.getY() - rng.nextInt(12), nozzle.getZ() + 0.5D + Math.sin(a) * r, 1, 0.2, 0.2, 0.2, 0.0);
        }
    }

    /** A reminder by Gigi, in our own short words and not SR2's lines: in the chat, which the Vacpack's cards cover, and on the card at the top. */
    private void say(ServerLevel level, String what, Object... with) {
        said = Component.translatable("dialogue.mcslime.gigi.core_fight." + what, with);
        sayLeft = SAY_LONGER;
        for (ServerPlayer p : people(level)) {
            if (p.connection != null && !p.isFakePlayer()) p.sendSystemMessage(said);
            card(p, said);
        }
    }

    private static void card(ServerPlayer p, @Nullable Component message) {
        if (message != null && p.connection != null && !p.isFakePlayer()) p.sendOverlayMessage(message);
    }

    private void tellPeople(ServerLevel level, Component message) {
        sayLeft = 0;
        for (ServerPlayer p : people(level)) card(p, message);
    }

    private static void puff(ServerLevel level, ParticleOptions what, Vec3 at, int n, double spread) {
        level.sendParticles(what, at.x, at.y, at.z, n, spread, spread, spread, 0.05D);
    }

    private static void sound(ServerLevel level, BlockPos at, SoundEvent what, float volume, float pitch) {
        level.playSound(null, at, what, SoundSource.HOSTILE, volume, pitch);
    }
}
