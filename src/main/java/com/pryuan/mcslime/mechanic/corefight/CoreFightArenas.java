package com.pryuan.mcslime.mechanic.corefight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The halls of a level in which the last battle can be fought, and how each battle stands that is going on, so that it goes on after the world
 * was closed (user 2026-12-24). The labyrinth has no such hall until its new core hall is on the map; until then its Gigi goes on with the
 * battle of 18 growths ({@code PurificationBattleManager}).
 */
public final class CoreFightArenas extends SavedData {
    /** {@code middle}: the hall's 0, 0, 0. {@code practice}: a test ground, where a win counts for nothing and no Harmonizer has to be rung. */
    public record Arena(BlockPos middle, Rotation turn, boolean practice) {
        static final Codec<Arena> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("middle").forGetter(Arena::middle),
                Rotation.CODEC.optionalFieldOf("turn", Rotation.NONE).forGetter(Arena::turn),
                Codec.BOOL.optionalFieldOf("practice", false).forGetter(Arena::practice)
        ).apply(i, Arena::new));

        public BlockPos at(BlockPos inHall) { return middle.offset(inHall.rotate(turn)); }

        public Direction facing(Direction inHall) { return turn.rotate(inHall); }

        public boolean holds(CoreFightPlaces.Hall hall, Vec3 p) {
            double up = p.y - middle.getY();
            return up >= hall.bottom() && up <= hall.top() && Math.hypot(p.x - middle.getX() - 0.5D, p.z - middle.getZ() - 0.5D) <= hall.radius();
        }
    }

    /** {@code how} is empty when the file does not say it in a way that can be read: the hall has to be cleared then. */
    private record Battle(Arena arena, Optional<CoreFight.State> how) {
        static final Codec<Battle> CODEC = RecordCodecBuilder.create(i -> i.group(
                Arena.CODEC.fieldOf("arena").forGetter(Battle::arena),
                CoreFight.State.CODEC.lenientOptionalFieldOf("how").forGetter(Battle::how)
        ).apply(i, Battle::new));
    }

    @VisibleForTesting
    public static final Codec<CoreFightArenas> CODEC = RecordCodecBuilder.create(i -> i.group(
            Arena.CODEC.listOf().optionalFieldOf("arenas", List.of()).forGetter(d -> List.copyOf(d.arenas)),
            Battle.CODEC.listOf().lenientOptionalFieldOf("battles", List.of()).forGetter(CoreFightArenas::snapshot)
    ).apply(i, (arenas, battles) -> {
        CoreFightArenas d = new CoreFightArenas();
        d.arenas.addAll(arenas);
        for (Battle b : battles) d.battles.put(b.arena(), b::how);
        return d;
    }));

    public static final SavedDataType<CoreFightArenas> TYPE = new SavedDataType<>(McSlimeMod.id("core_fight_arenas"), CoreFightArenas::new, CODEC);

    private final List<Arena> arenas = new ArrayList<>();
    /** Asked only when the file is written, so a battle need not tell of every change. */
    private final Map<Arena, Supplier<Optional<CoreFight.State>>> battles = new LinkedHashMap<>();

    public static CoreFightArenas get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }

    private List<Battle> snapshot() { return battles.entrySet().stream().map(e -> new Battle(e.getKey(), e.getValue().get())).toList(); }

    public List<Arena> arenas() { return List.copyOf(arenas); }

    /** The hall this spot is in. */
    public @Nullable Arena at(Vec3 p) {
        for (Arena a : arenas) if (a.holds(CoreFightPlaces.HALL.hall(), p)) return a;
        return null;
    }

    public void add(Arena a) {
        if (arenas.contains(a)) return;
        arenas.add(a);
        setDirty();
    }

    public void remove(Arena a) {
        if (arenas.remove(a) | battles.remove(a) != null) setDirty();
    }

    /** Those with a battle going on. */
    public List<Arena> fighting() { return List.copyOf(battles.keySet()); }

    /** How the battle in this hall stands; empty if there is none, or none that can be read. */
    public Optional<CoreFight.State> battle(Arena a) { return battles.containsKey(a) ? battles.get(a).get() : Optional.empty(); }

    void setBattle(Arena a, Supplier<CoreFight.State> how) {
        battles.put(a, () -> Optional.of(how.get()));
        setDirty();
    }

    void endBattle(Arena a) {
        if (battles.remove(a) != null) setDirty();
    }
}
