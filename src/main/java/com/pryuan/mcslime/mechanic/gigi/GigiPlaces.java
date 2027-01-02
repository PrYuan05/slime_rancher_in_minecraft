package com.pryuan.mcslime.mechanic.gigi;

import com.pryuan.mcslime.block.UnstableWallBlock;
import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.mechanic.nullifier.PurificationBattleManager;
import com.pryuan.mcslime.mechanic.rising.RisingRoute;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Where Gigi's projectors stand and what she sends one to do from there. All places are in the buildings' own coordinates ({@code origin_mod_y100}
 * in their files), and are read from the projector's own: she points right wherever the building is put, as long as it is not turned.
 */
public final class GigiPlaces {
    /** The GateId for the round gem door of tower D and its three statues, once they are on the map. */
    public static final String GEM_DOOR = "gate:sky_gem_door";
    /** The door of light of the Dreamland's garden wing, as its building's file has it. */
    public static final String DREAM_DOOR = "labyrinth:dream_garden";
    /** Gigi in the core's hall. */
    private static final BlockPos CORE = new BlockPos(25, 119, -540);

    /**
     * One thing to do. It is behind one when {@code flag} is unlocked, or when one has come this near while she shows the way, and so are all before
     * it; an unstable wall is while it stands open.
     *
     * @param line  the end of its text's key
     * @param at    where she points: for a wall, one of its blocks
     * @param reach 0: coming near is not enough
     */
    public record Step(String line, BlockPos at, @Nullable String flag, double reach, boolean wall) {
        static Step until(String line, BlockPos at, String flag) { return new Step(line, at, flag, 0, false); }

        static Step to(String line, BlockPos at, @Nullable String flag, double reach) { return new Step(line, at, flag, reach, false); }

        static Step through(String line, BlockPos wall) { return new Step(line, wall, null, 0, true); }

        private boolean reached(BlockPos there, @Nullable Vec3 player) {
            return reach > 0 && player != null && player.closerThan(Vec3.atCenterOf(there), reach);
        }
    }

    /**
     * @param id    what the projector's block entity has as {@code place}
     * @param color the zone's bell; ringing it is the last step
     * @param lamp  where the projector stands
     * @param about whether she talks about herself here
     */
    public record Place(String id, String color, BlockPos lamp, boolean about, List<Step> steps) {
        private BlockPos from(BlockPos lampHere, BlockPos at) { return lampHere.offset(at.subtract(lamp)); }
    }

    public static final Place DREAM = new Place("dream_garden_entrance", "violet", new BlockPos(-194, 143, -200), true, List.of(
            Step.to("dream_garden_entrance.balcony", new BlockPos(-193, 162, -211), null, 6),
            Step.to("dream_garden_entrance.pipe", new BlockPos(-212, 144, -230), DREAM_DOOR, 10),
            Step.through("dream_garden_entrance.wall", new BlockPos(-267, 145, -307)),
            Step.until("bell", new BlockPos(-292, 146, -308), "harmonizer:violet")));
    /** From the gem door to the Golden Bell: the same from everywhere in the sky. */
    private static final Step SKY_DOOR = Step.until("sky_mid_courtyard.gem_door", new BlockPos(63, 115, 19), GEM_DOOR),
            SKY_SWITCH = Step.until("sky_mid_courtyard.switch", new BlockPos(63, 149, -66), RisingRoute.SWITCH_ROOM),
            SKY_BALL = Step.until("switchroom.ball", new BlockPos(63, 118, -115), RisingRoute.CORE_ROAD),
            SKY_BELL = Step.until("sky_mid_courtyard.bell", new BlockPos(62, 79, -50), "harmonizer:gold");
    public static final Place SKY = new Place("sky_mid_courtyard", "gold", new BlockPos(3, 94, 63), false, List.of(
            Step.to("sky_mid_courtyard.stairs", new BlockPos(52, 99, 70), null, 6), SKY_DOOR, SKY_SWITCH, SKY_BALL, SKY_BELL));
    public static final Place WATERWORKS = new Place("ww_corridor", "blue", new BlockPos(-260, 77, 233), false, List.of(
            Step.through("ww_corridor.wall", new BlockPos(-265, 78, 228)),
            Step.until("bell", new BlockPos(-282, 79, 228), "harmonizer:blue")));
    /** From the museum to the emerald bell: the Hunter's door, through the jungle and the ice to the Angler's, and the wall in the gazebo. */
    private static final Step HUNTER = Step.until("terr_museum.hunter", new BlockPos(400, 147, -130), "gate:terr_hunter_door"),
            ANGLER = Step.until("terr_museum.angler", new BlockPos(536, 165, -121), "gate:terr_angler_door"),
            GAZEBO_WALL = Step.through("terr_gazebo.wall", new BlockPos(513, 157, -204)),
            EMERALD = Step.until("bell", new BlockPos(514, 156, -229), "harmonizer:emerald");
    private static final BlockPos DREAM_WALL = new BlockPos(-267, 145, -307);
    private static final Step VIOLET = Step.until("bell", new BlockPos(-292, 146, -308), "harmonizer:violet");
    public static final List<Place> ALL = List.of(DREAM, SKY, WATERWORKS,
            new Place("tower_e", "gold", new BlockPos(-39, 99, 75), false, List.of(
                    Step.until("tower_e.twin", new BlockPos(-38, 117, 70), GEM_DOOR), SKY_SWITCH, SKY_BALL, SKY_BELL)),
            new Place("sky_gigi_path", "gold", new BlockPos(26, 127, -19), false, List.of(SKY_DOOR, SKY_SWITCH, SKY_BALL, SKY_BELL)),
            new Place("strand_exit_courtyard", "gold", new BlockPos(33, 105, 91), false, List.of(SKY_DOOR, SKY_SWITCH, SKY_BALL, SKY_BELL)),
            new Place("switchroom", "gold", new BlockPos(61, 118, -108), false, List.of(SKY_BALL, SKY_BELL)),
            new Place("sky_lava_exit", "gold", new BlockPos(135, 97, 92), false, List.of(
                    Step.to("sky_lava_exit.bridge", new BlockPos(89, 88, 50), null, 10), SKY_DOOR, SKY_SWITCH, SKY_BALL, SKY_BELL)),
            new Place("lava_corridor", "red", new BlockPos(315, 93, 73), false, List.of(
                    Step.to("lava_corridor.falls", new BlockPos(305, 94, 9), null, 8),
                    Step.through("lava_corridor.wall", new BlockPos(326, 99, -29)),
                    Step.until("bell", new BlockPos(328, 99, -40), "harmonizer:red"))),
            new Place("terr_gate", "emerald", new BlockPos(292, 151, -136), false, List.of(
                    Step.to("terr_gate.museum", new BlockPos(395, 152, -167), null, 12), HUNTER, ANGLER, GAZEBO_WALL, EMERALD)),
            new Place("terr_museum", "emerald", new BlockPos(443, 168, -186), false, List.of(HUNTER, ANGLER, GAZEBO_WALL, EMERALD)),
            new Place("terr_secrets", "emerald", new BlockPos(379, 144, -28), false, List.of(ANGLER, GAZEBO_WALL, EMERALD)),
            new Place("terr_gazebo", "emerald", new BlockPos(554, 163, -150), false, List.of(GAZEBO_WALL, EMERALD)),
            new Place("dream_path_b", "violet", new BlockPos(-192, 149, -372), true, List.of(Step.through("dream_path_b.wall", DREAM_WALL), VIOLET)),
            new Place("dream_maze_secret", "violet", new BlockPos(-330, 141, 31), true, List.of(Step.through("dream_maze_secret.wall", DREAM_WALL), VIOLET)));

    /** What to do now. {@code number} tells one from the next; {@code at}: null when there is nothing to point at; {@code over}: nothing comes after it. */
    public record Goal(int number, Component says, @Nullable BlockPos at, boolean over) {}

    /** Not a step of its own: without the Nullifier's blueprint, which she only gives at the core, no unstable wall opens. */
    static final int NULLIFIER = -1;

    private GigiPlaces() {}

    /** Null for a projector that stands nowhere in particular. */
    public static @Nullable Place byId(String id) {
        for (Place p : ALL) if (p.id.equals(id)) return p;
        return null;
    }

    /**
     * @param lamp   where the place's projector really stands
     * @param from   the step she has sent the player to already: she does not send anybody back
     * @param player where the player is; null while they still stand before her
     */
    public static Goal goal(ServerLevel level, ProgressionSavedData data, Place place, BlockPos lamp, int from, @Nullable Vec3 player) {
        List<Step> steps = place.steps;
        int last = steps.size() - 1;
        if (data.isLabyrinthStabilized()) return new Goal(last + 3, text("go.calm"), null, true);
        if (rung(data, place)) {
            List<String> missing = PurificationBattleManager.missingHarmonizers(data);
            return missing.isEmpty() ? new Goal(last + 2, text("go.core"), place.from(lamp, CORE), false)
                    : new Goal(last + 1, text("go.others", missing.size(), names(missing)), null, false);
        }
        if (!data.isFlagUnlocked(GigiEntity.FLAG_NULLIFIER_UNLOCKED))
            for (Step s : steps) if (s.wall && !open(level, place.from(lamp, s.at))) return new Goal(NULLIFIER, text("go.nullifier"), place.from(lamp, CORE), false);
        int i = Math.clamp(from, 0, last);
        for (int k = last - 1; k >= i; k--) {
            Step s = steps.get(k);
            if (s.flag != null && data.isFlagUnlocked(s.flag) || s.reached(place.from(lamp, s.at), player)) {
                i = k + 1;
                break;
            }
        }
        while (i < last && steps.get(i).wall && open(level, place.from(lamp, steps.get(i).at))) i++;
        Step now = steps.get(i);
        return new Goal(i, text("go." + now.line), place.from(lamp, now.at), false);
    }

    /** What is the matter there. */
    static Component here(ProgressionSavedData data, Place place) {
        if (data.isLabyrinthStabilized()) return text("here.calm");
        return rung(data, place) ? text("here.rung", Component.translatable("block.mcslime.labyrinth_big_bell_" + place.color)) : text("here." + place.id);
    }

    static Component text(String key, Object... with) {
        return Component.translatable("dialogue.mcslime.gigi.projector." + key, with);
    }

    private static Component names(List<String> colors) {
        MutableComponent all = Component.empty();
        for (String c : colors) {
            if (c != colors.getFirst()) all.append(Component.translatable("message.mcslime.list_separator"));
            all.append(Component.translatable("harmonizer.mcslime." + c));
        }
        return all;
    }

    private static boolean rung(ProgressionSavedData data, Place place) {
        return !PurificationBattleManager.missingHarmonizers(data).contains(place.color);
    }

    private static boolean open(ServerLevel level, BlockPos wall) {
        if (!level.isLoaded(wall)) return false;
        BlockState s = level.getBlockState(wall);
        return s.getBlock() instanceof UnstableWallBlock && s.getValue(UnstableWallBlock.OPEN);
    }
}
