package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Route A's portal links (blueprint 3.3, reworked to SR2's flow: docs/collab/portal_flow.md) and the dwell rule every
 * story / home portal pad follows.
 *
 * <p>The spawn plateau starts with no working portal: the way to Ember and Starlight is on foot to a Gordo, then past
 * it to a portal switch that wakes that zone's portal ({@link com.pryuan.mcslime.block.PortalSwitchBlock}). Each
 * link's two pads send you to each other, so you come back to where you left. The plateau keeps its three rim
 * niches, the home ends of the Gordo shortcuts: each one's far pad stands in its Gordo's cave, behind the Gordo,
 * and both ends open when that Gordo bursts.
 *
 * <p>Dwell: standing on a pad for {@link #DWELL_TICKS} ticks sends you (particles thicken, the screen fades to white
 * over the last {@link #FADE_TICKS}); after arriving, a pad will not send you anywhere until you have stepped off it
 * and {@link #ARRIVAL_COOLDOWN} ticks have passed.
 */
public final class PortalNetwork {
    public static final int DWELL_TICKS = 30;
    /** The last half second of the dwell fades the screen to white (client overlay, {@code PortalFadePayload}). */
    public static final int FADE_TICKS = 19;   // the swirl is whitest 0.95 s in (TeleportTransition.PEAK): the player goes then
    public static final int ARRIVAL_COOLDOWN = 60;

    /** Unlock flag meaning "this player owns the jetpack" (checked per player, not world-wide). */
    public static final String PLAYER_JETPACK = "player:jetpack";

    // ---- portal switch flags: the switch's flag is its portal's unlock flag (Gordos no longer open portals)
    public static final String SWITCH_EMBER = "switch:rf_ember_portal";
    public static final String SWITCH_STARLIGHT = "switch:rf_starlight_portal";
    /** Beam doors (two Radiant Projectors bounce the lamp's beam onto the receiver): the door and the portal behind. */
    public static final String BEAM_EMBER_LABYRINTH = "gate:ev_labyrinth_beam";
    public static final String BEAM_STARLIGHT_LABYRINTH = "gate:ss_labyrinth_beam";

    /** One pad of a link: its own anchor id, unlock flag, the anchor it sends you to and a fallback spot. */
    public record Pad(String linkId, String unlockFlag, String targetLinkId, BlockPos fallback) {}

    // ---- the spawn plateau's pads (placed by SpawnPlateau): rim niches A, B, C, the Gordo shortcuts' home ends
    public static final Pad NICHE_EMBER_ROCK = new Pad("portal:niche_ember_rock", "link:ev_rock_geyser", "portal:shortcut_ember_rock", new BlockPos(-728, 74, -376));
    public static final Pad NICHE_STARLIGHT = new Pad("portal:niche_starlight", "link:ss_ringtail_return", "portal:shortcut_starlight", new BlockPos(936, 66, 872));
    public static final Pad NICHE_SABER = new Pad("portal:niche_saber", "link:pb_saber_return", "portal:shortcut_saber", new BlockPos(8, 110, -1706));
    /** Plateau pads in rim order: niche A, niche B, niche C. */
    public static final List<Pad> PLATEAU_PADS = List.of(NICHE_EMBER_ROCK, NICHE_STARLIGHT, NICHE_SABER);

    /** The links (both ends' anchor ids), for the GameTest, portal_flow.md and the dev capture. */
    public static final List<String[]> LINKS = List.of(
            new String[]{"portal:overworld_to_ember", "portal:ember_from_overworld"},       // 1 Pink Gordo's switch: Rainbow <-> Ember
            new String[]{"portal:overworld_to_starlight", "portal:starlight_from_overworld"}, // 2 Cotton Gordo's switch: Rainbow <-> Starlight
            new String[]{"portal:ember_to_powderfall", "portal:powderfall_to_ember"},       // 3 vault statues: Ember <-> Powderfall
            new String[]{"portal:shortcut_ember_rock", "portal:niche_ember_rock"},          // 4 Rock Gordo shortcut <-> niche A
            new String[]{"portal:shortcut_starlight", "portal:niche_starlight"},            // 5 Ringtail Gordo shortcut <-> niche B
            new String[]{"portal:shortcut_saber", "portal:niche_saber"},                    // 6 Saber Gordo shortcut <-> niche C
            new String[]{"portal:labyrinth_water_overworld", "portal:labyrinth_water_dim"}, // 7 Starlight beam door <-> labyrinth
            new String[]{"portal:labyrinth_lava_overworld", "portal:labyrinth_lava_dim"});  // 8 Ember beam door <-> labyrinth

    private PortalNetwork() {}

    /** {@link #PLAYER_JETPACK} is per player; every other flag is the world-wide progression flag. */
    public static boolean unlockedFor(ServerPlayer player, String flag, boolean worldUnlocked) {
        if (PLAYER_JETPACK.equals(flag)) return player != null && player.getData(McSlimeAttachments.VACPACK_DATA).hasJetpack();
        return worldUnlocked;
    }

    // ------------------------------------------------------------------ dwell

    private record Dwell(String pad, int ticks, long last, boolean arrived, long since) {}

    private static final Map<UUID, Dwell> DWELL = new ConcurrentHashMap<>();

    /**
     * Counts one tick of {@code player} standing on pad {@code pad} (several blocks of one pad may report the same
     * tick: only the first counts). Returns the dwell progress 0..{@link #DWELL_TICKS}; reaching it means "send".
     */
    public static int step(ServerPlayer player, String pad, long now) {
        UUID id = player.getUUID();
        Dwell d = DWELL.get(id);
        if (d != null && d.last == now) return d.ticks;
        boolean continuous = d != null && now - d.last <= 2;
        if (d != null && d.arrived && (continuous || now < d.since + ARRIVAL_COOLDOWN)) {
            DWELL.put(id, new Dwell(pad, 0, now, true, d.since));   // still on the arrival pad, or cooling down
            return 0;
        }
        int ticks = continuous && !d.arrived && d.pad.equals(pad) ? d.ticks + 1 : 1;
        DWELL.put(id, new Dwell(pad, ticks, now, false, now));
        return ticks;
    }

    /** Marks a player as just arrived: the pad under them stays quiet until they step off. */
    public static void arrived(ServerPlayer player, long now) {
        DWELL.put(player.getUUID(), new Dwell("", 0, now, true, now));
    }

    /** Forgets a player's dwell (log-out, tests). */
    public static void reset(ServerPlayer player) {
        DWELL.remove(player.getUUID());
    }
}
