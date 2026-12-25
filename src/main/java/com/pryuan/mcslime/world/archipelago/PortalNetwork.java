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
 * <p>SR2's two kinds of portal, by direction (docs/collab/portal_flow.md):
 * <ul>
 *   <li>Type A, the way out: a Gordo blocks the way to a switch (Pink, Cotton) or to a beam puzzle (Boom, Flutter);
 *   pressing the switch, or lighting the receiver, lights the portal there and its far end.</li>
 *   <li>Type B, the way home: the Gordo sits on a hidden 3 x 3 portal (Tabby in Ember, Ringtail, Saber); when it
 *   bursts the portal rises where it sat, and its far end, a niche on the spawn plateau's rim, lights with it.</li>
 * </ul>
 * Both ends of every link share one unlock flag, so neither shows a beam or sends anyone until it is unlocked; the one
 * exception is Powderfall's way back, which shares the vault statues' flag (whoever got there opened it). The spawn
 * plateau has no other portal: SR2 walks you out.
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

    /** The Saber Gordo's link. It sits by Powderfall's hot springs; worlds from before that hold it on the summit, or in both places. */
    public static final String SABER_RETURN = "link:pb_saber_return";

    /** One pad of a link: its own anchor id, unlock flag, the anchor it sends you to and a fallback spot. */
    public record Pad(String linkId, String unlockFlag, String targetLinkId, BlockPos fallback) {}

    /** Where the switch portals come out (story_ev_ember_arrival, story_ss_starlight_arrival): the far pads' fallback spots. */
    public static final BlockPos EMBER_ARRIVAL = new BlockPos(-824, 84, -472), STARLIGHT_ARRIVAL = new BlockPos(840, 70, 808);

    // ---- the spawn plateau's pads (placed by SpawnPlateau): rim niches A, B, C, the type B returns' home ends
    public static final Pad NICHE_EMBER = new Pad("portal:niche_ember", "link:ev_tabby_return", "portal:shortcut_ember_tabby", new BlockPos(-856, 106, -1048));
    public static final Pad NICHE_STARLIGHT = new Pad("portal:niche_starlight", "link:ss_ringtail_return", "portal:shortcut_starlight", new BlockPos(944, 72, 876));
    public static final Pad NICHE_SABER = new Pad("portal:niche_saber", "link:pb_saber_return", "portal:shortcut_saber", new BlockPos(-107, 98, -1445));
    /** Plateau pads in rim order: niche A, niche B, niche C. */
    public static final List<Pad> PLATEAU_PADS = List.of(NICHE_EMBER, NICHE_STARLIGHT, NICHE_SABER);

    /** One link: both ends' anchor ids, the flag they share, and its type (A switch or beam, B Gordo return, S statues). */
    public record Link(String a, String b, String flag, char type) {}

    /** The links, for the GameTests, portal_flow.md and the dev capture. */
    public static final List<Link> LINKS = List.of(
            new Link("portal:overworld_to_ember", "portal:ember_from_overworld", SWITCH_EMBER, 'A'),          // Pink -> switch
            new Link("portal:overworld_to_starlight", "portal:starlight_from_overworld", SWITCH_STARLIGHT, 'A'), // Cotton -> switch
            new Link("portal:labyrinth_lava_overworld", "portal:labyrinth_lava_dim", BEAM_EMBER_LABYRINTH, 'A'),  // Boom -> beam
            new Link("portal:labyrinth_water_overworld", "portal:labyrinth_water_dim", BEAM_STARLIGHT_LABYRINTH, 'A'), // Flutter -> beam
            new Link("portal:ember_to_powderfall", "portal:powderfall_to_ember", "gate:ev_waterfall_vault", 'S'), // vault statues
            new Link("portal:shortcut_ember_tabby", "portal:niche_ember", "link:ev_tabby_return", 'B'),        // Tabby, Ember's way home
            new Link("portal:shortcut_starlight", "portal:niche_starlight", "link:ss_ringtail_return", 'B'),   // Ringtail
            new Link("portal:shortcut_saber", "portal:niche_saber", "link:pb_saber_return", 'B'));             // Saber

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
        if (com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.blocksTravel(player)) {
            DWELL.put(id, new Dwell(pad, 0, now, false, now));   // SR2: not with unstable things; the count starts once they are gone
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
