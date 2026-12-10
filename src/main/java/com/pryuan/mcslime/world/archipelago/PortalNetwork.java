package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.registry.McSlimeAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Route A's eight two-way portal links (blueprint 3.3) and the dwell rule every story / home portal pad follows.
 *
 * <p>Links that the story structures already carry keep their pads (Ember vault - Powderfall, the two labyrinth
 * gates). The spawn plateau's pads are new (the Conservatory that held them is gone): two in the rim gaps, three in
 * the rim niches for the Gordo shortcuts. A shortcut's far pad appears outside its Gordo cave once that Gordo
 * bursts ({@link #SHORTCUT_SITES}). Arrival pads in the structures were aimed at the old Conservatory portals; they
 * are pointed back at the plateau pads here ({@link #retarget}) so every link really goes both ways.
 *
 * <p>Dwell: standing on a pad for {@link #DWELL_TICKS} ticks sends you (particles thicken meanwhile); after arriving,
 * a pad will not send you anywhere until you have stepped off it and {@link #ARRIVAL_COOLDOWN} ticks have passed.
 */
public final class PortalNetwork {
    public static final int DWELL_TICKS = 30;
    public static final int ARRIVAL_COOLDOWN = 60;

    /** Unlock flag meaning "this player owns the jetpack" (checked per player, not world-wide). */
    public static final String PLAYER_JETPACK = "player:jetpack";

    /** One pad of a link: its own anchor id, unlock flag, the anchor it sends you to and a fallback spot. */
    public record Pad(String linkId, String unlockFlag, String targetLinkId, BlockPos fallback) {}

    // ---- the spawn plateau's pads (placed by SpawnPlateau): rim gaps (#1, #2) and rim niches A, B, C (#4, #5, #6)
    public static final Pad PLATEAU_EMBER = new Pad("portal:plateau_ember", "", "portal:ember_from_overworld", new BlockPos(-728, 73, -376));
    public static final Pad PLATEAU_STARLIGHT = new Pad("portal:plateau_starlight", PLAYER_JETPACK, "portal:starlight_from_overworld", new BlockPos(936, 78, 872));
    public static final Pad NICHE_EMBER_ROCK = new Pad("portal:niche_ember_rock", "link:ev_rock_geyser", "portal:shortcut_ember_rock", new BlockPos(-728, 74, -350));
    public static final Pad NICHE_STARLIGHT = new Pad("portal:niche_starlight", "link:ss_ringtail_return", "portal:shortcut_starlight", new BlockPos(936, 80, 898));
    public static final Pad NICHE_SABER = new Pad("portal:niche_saber", "link:pb_saber_return", "portal:shortcut_saber", new BlockPos(8, 110, -1694));
    /** Plateau pads in rim order: NW gap, S gap, niche A, niche B, niche C. */
    public static final List<Pad> PLATEAU_PADS = List.of(PLATEAU_EMBER, PLATEAU_STARLIGHT, NICHE_EMBER_ROCK, NICHE_STARLIGHT, NICHE_SABER);

    /**
     * Gordo shortcut far pads: built on open ground 26 blocks south of the Gordo cave once its Gordo bursts. Starlight's
     * opens with the Ringtail Gordo, the one Gordo left in the Gordo caves (Honey has a cave of its own now).
     */
    public record ShortcutSite(Pad pad, int x, int z) {}
    public static final List<ShortcutSite> SHORTCUT_SITES = List.of(
            new ShortcutSite(new Pad("portal:shortcut_ember_rock", "link:ev_rock_geyser", "portal:niche_ember_rock", BlockPos.ZERO), -46 * 16 + 8, -24 * 16 + 8 + 26),
            new ShortcutSite(new Pad("portal:shortcut_starlight", "link:ss_ringtail_return", "portal:niche_starlight", BlockPos.ZERO), 58 * 16 + 8, 54 * 16 + 8 + 26),
            new ShortcutSite(new Pad("portal:shortcut_saber", "link:pb_saber_return", "portal:niche_saber", BlockPos.ZERO), 8, -1720 + 26));

    /** The eight links (both ends' anchor ids), for the GameTest and the dev capture. */
    public static final List<String[]> LINKS = List.of(
            new String[]{"portal:plateau_ember", "portal:ember_from_overworld"},            // 1 plateau <-> Ember (open)
            new String[]{"portal:plateau_starlight", "portal:starlight_from_overworld"},    // 2 plateau <-> Starlight (jetpack)
            new String[]{"portal:ember_to_powderfall", "portal:powderfall_to_ember"},       // 3 Ember vault <-> Powderfall
            new String[]{"portal:shortcut_ember_rock", "portal:niche_ember_rock"},          // 4 Rock Gordo shortcut <-> niche A
            new String[]{"portal:shortcut_starlight", "portal:niche_starlight"},            // 5 Starlight Gordo shortcut <-> niche B
            new String[]{"portal:shortcut_saber", "portal:niche_saber"},                    // 6 Saber return <-> niche C
            new String[]{"portal:labyrinth_water_overworld", "portal:labyrinth_water_dim"}, // 7 Starlight rift <-> labyrinth
            new String[]{"portal:labyrinth_lava_overworld", "portal:labyrinth_lava_dim"});  // 8 Ember lava gate <-> labyrinth

    /** Structure arrival pads that used to point at the Conservatory: they now return to the plateau pads. */
    private static final Map<String, String> RETARGET = Map.of(
            "portal:ember_from_overworld", "portal:plateau_ember",
            "portal:starlight_from_overworld", "portal:plateau_starlight");

    private PortalNetwork() {}

    /** The anchor a pad with this link id really sends you to (its own target unless re-pointed above). */
    public static String retarget(String linkId, String targetLinkId) {
        return RETARGET.getOrDefault(linkId, targetLinkId);
    }

    /** True for a structure pad whose target was re-pointed at the plateau. */
    public static boolean retargeted(String linkId) {
        return RETARGET.containsKey(linkId);
    }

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
