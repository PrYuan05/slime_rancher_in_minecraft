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
import java.util.List;

/**
 * The halls of a level in which the last battle can be fought, and in which of them one was going on when the world was saved: such a battle
 * counts as not fought, and what it left behind is cleared away (user 2026-12-24). The labyrinth has none until its new core hall is on the
 * map; until then its Gigi goes on with the battle of 18 growths ({@code PurificationBattleManager}).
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

    @VisibleForTesting
    public static final Codec<CoreFightArenas> CODEC = RecordCodecBuilder.create(i -> i.group(
            Arena.CODEC.listOf().optionalFieldOf("arenas", List.of()).forGetter(d -> List.copyOf(d.arenas)),
            Arena.CODEC.listOf().optionalFieldOf("fighting", List.of()).forGetter(d -> List.copyOf(d.fighting))
    ).apply(i, (arenas, fighting) -> {
        CoreFightArenas d = new CoreFightArenas();
        d.arenas.addAll(arenas);
        d.fighting.addAll(fighting);
        return d;
    }));

    public static final SavedDataType<CoreFightArenas> TYPE = new SavedDataType<>(McSlimeMod.id("core_fight_arenas"), CoreFightArenas::new, CODEC);

    private final List<Arena> arenas = new ArrayList<>(), fighting = new ArrayList<>();

    public static CoreFightArenas get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }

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
        if (arenas.remove(a) | fighting.remove(a)) setDirty();
    }

    /** Those with a battle in this world's file. */
    public List<Arena> fighting() { return List.copyOf(fighting); }

    public void setFighting(Arena a, boolean on) {
        if (fighting.contains(a) == on) return;
        if (on) fighting.add(a);
        else fighting.remove(a);
        setDirty();
    }
}
