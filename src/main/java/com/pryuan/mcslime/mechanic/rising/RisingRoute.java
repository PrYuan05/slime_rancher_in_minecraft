package com.pryuan.mcslime.mechanic.rising;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A way that its switches open: what each switch unlocks, and what is there, or open, once that is unlocked. The unlocked flags are the
 * world's progress, so the way stays open. {@link RisingRoutes} does the work.
 *
 * @param switches floor buttons and portal switches
 * @param targets  switches that are no block of their own, but part of a wall or a ceiling
 * @param balls    portal switches that are not there until their own {@code flag} is unlocked
 * @param doors    round doors and copper gates, by any of their cells: they open with their own flag, however far off, and with nothing else.
 *                 A switch of a way opens what the way has for it; one that is no way's opens every gate near it that is none's either
 * @param rises    walkways that are not there until their flag is unlocked
 * @param soft     where a fall does not hurt: SR2 has no fall damage, and some of its ways are a jump down
 * @param sinks    platforms that stand too high until their flag is unlocked
 * @param gates    water gates of the Waterworks' tower that stand shut until their flag is unlocked
 * @param slides   platforms that come out of a wall when their flag is unlocked
 * @param all      flags that are unlocked once others are, all of them
 * @param leaves   leaves of doors that are built of blocks, shut until their flag is unlocked
 * @param lifts    pillars that go up or down whole when their flag is unlocked
 * @param aims     light sources that shine somewhere else once their flag is unlocked
 * @param clouds   a sea of clouds over a way, which goes down with its flag
 */
public record RisingRoute(List<Switch> switches, List<Target> targets, List<Ball> balls, List<Door> doors, List<Rise> rises, List<AABB> soft, List<Sink> sinks, List<Gate> gates, List<Slide> slides, List<All> all, List<Leaf> leaves, List<Lift> lifts, List<Aim> aims, List<Clouds> clouds) {
    public RisingRoute(List<Switch> switches, List<Target> targets, List<Ball> balls, List<Door> doors, List<Rise> rises, List<AABB> soft, List<Sink> sinks, List<Gate> gates, List<Slide> slides, List<All> all, List<Leaf> leaves, List<Lift> lifts, List<Aim> aims) {
        this(switches, targets, balls, doors, rises, soft, sinks, gates, slides, all, leaves, lifts, aims, List.of());
    }

    public RisingRoute(List<Switch> switches, List<Target> targets, List<Ball> balls, List<Door> doors, List<Rise> rises, List<AABB> soft, List<Sink> sinks, List<Gate> gates, List<Slide> slides, List<All> all, List<Leaf> leaves, List<Lift> lifts) {
        this(switches, targets, balls, doors, rises, soft, sinks, gates, slides, all, leaves, lifts, List.of());
    }

    public RisingRoute(List<Switch> switches, List<Target> targets, List<Ball> balls, List<Door> doors, List<Rise> rises, List<AABB> soft, List<Sink> sinks, List<Gate> gates, List<Slide> slides, List<All> all, List<Leaf> leaves) {
        this(switches, targets, balls, doors, rises, soft, sinks, gates, slides, all, leaves, List.of());
    }

    public RisingRoute(List<Switch> switches, List<Target> targets, List<Ball> balls, List<Door> doors, List<Rise> rises, List<AABB> soft, List<Sink> sinks, List<Gate> gates, List<Slide> slides) {
        this(switches, targets, balls, doors, rises, soft, sinks, gates, slides, List.of(), List.of());
    }

    public RisingRoute(List<Switch> switches, List<Target> targets, List<Ball> balls, List<Door> doors, List<Rise> rises, List<AABB> soft) {
        this(switches, targets, balls, doors, rises, soft, List.of(), List.of(), List.of());
    }

    /** A way of switches and the doors they open. */
    private static RisingRoute doors(List<Switch> switches, List<Door> doors) {
        return new RisingRoute(switches, List.of(), List.of(), doors, List.of(), List.of());
    }

    /** A door with a leaf of blocks. A statue or a light orb needs no switch here: its own GateId is the leaf's flag. */
    private static RisingRoute leaf(Leaf leaf) {
        return new RisingRoute(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(leaf));
    }

    /** A way of pillars that go up or down together. */
    private static RisingRoute lifting(List<Switch> switches, Lift lift) {
        return new RisingRoute(switches, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(lift));
    }

    /** A way of one platform that sinks. A light orb needs no switch here: its own GateId is the platform's flag. */
    private static RisingRoute sinking(List<Switch> switches, Sink sink) {
        return new RisingRoute(switches, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(sink), List.of(), List.of());
    }

    /** A switch unlocks its flag when it is pressed; {@code at} is the middle of a floor button, or a portal switch's place. */
    public record Switch(BlockPos at, String flag) {}

    /** A switch that is pressed by whatever meets {@code box}: a jet of water, a shot from the Vacpack, a player who jumps against it or uses it. */
    public record Target(AABB box, String flag) {}

    /** The portal switch that comes up at {@code at} with {@code flag}; it shines once {@code pressed}, what it unlocks itself, is. */
    public record Ball(BlockPos at, String flag, String pressed) {}

    public record Door(BlockPos at, String flag) {}

    /** Unlocks {@code flag} once every one of {@code of} is unlocked: a door of two light orbs. */
    public record All(List<String> of, String flag) {}

    /** The structure whose low corner goes to {@code low}. Just unlocked, it comes up row by row {@code towards} its far end, or from its foot {@code UP}. */
    public record Rise(Identifier structure, BlockPos low, String flag, Direction towards) {}

    /**
     * A platform on its pillar that goes {@code drop} blocks down with {@code flag} and stays there. The structure is what stands there before
     * that, its low corner at {@code low}; the building has it in its own file too. What gets below {@code low} is gone in the ground.
     *
     * @param geyser the middle of the small geyser on the platform, before it sinks: it is a floor like any other until the platform is down.
     *               The route puts it there, the map does not. Null if there is none
     * @param then   a flag that is unlocked once it is down, for what has to wait until then. Null if nothing has to
     */
    public record Sink(Identifier structure, BlockPos low, int drop, @Nullable BlockPos geyser, String flag, @Nullable String then) {
        public Sink(Identifier structure, BlockPos low, int drop, @Nullable BlockPos geyser, String flag) {
            this(structure, low, drop, geyser, flag, null);
        }
    }

    /**
     * The light source whose lower half is at {@code source} shines at {@code at} ({@link com.pryuan.mcslime.block.LightSourceBlock.LightSourceBlockEntity#setAim}),
     * and no longer the way it faces, once {@code flag} is unlocked and this route's doors with the same flag stand open: a beam goes through a shut one.
     */
    public record Aim(BlockPos source, BlockPos at, String flag) {}

    /**
     * A platform that comes {@code steps} blocks out of a wall, a floor or a ceiling with {@code flag}, and stays out. The structure is the platform as it stands then,
     * its low corner at {@code low}, without what is in the wall: its side away from {@code towards} is at the wall's face.
     * What of it is to be seen before that, its last rows, stands in the building's own file.
     */
    public record Slide(Identifier structure, BlockPos low, Direction towards, int steps, String flag) {}

    /**
     * The lower leaf of a water gate in the Waterworks' tower ({@link com.pryuan.mcslime.block.LabyrinthTowerGateBlock}). The route puts it into
     * the building's open quarter; {@code at} is that quarter's lowest corner, where the arc's middle is, {@code facing} the way out of the tower.
     */
    public record Gate(BlockPos at, Direction facing, boolean tall, String flag) {}

    /**
     * The leaf of a door that no door block has the shape for: askew, or cut round. The route puts the structure into the building's open hole, its
     * low corner at {@code low}, until {@code flag} is unlocked; then it sinks into the ground, seen in that hole only, and is gone.
     */
    public record Leaf(Identifier structure, BlockPos low, String flag) {}

    /**
     * A pillar, or several together, that goes {@code by} blocks up with {@code flag}, or down if that is less than nothing, and stays there. All of
     * it is seen all the way; a block of something else that is in its way stays. The structure is what stands there before that, its low corner at {@code low}.
     *
     * @param geyser the great geyser on it, before it goes: a floor like any other until it is there. The route puts it there, the map does not
     * @param orb    the light orb on it, before it goes: it goes along, and the route puts it there too
     */
    public record Lift(Identifier structure, BlockPos low, int by, @Nullable Geyser geyser, @Nullable Orb orb, String flag) {}

    /** A great geyser: its middle block, how many blocks it throws one up, and whether its middle is that block's south-east corner (on a pillar of even width). */
    public record Geyser(BlockPos at, int push, boolean onCorner) {}

    /** A light orb: its lower half, and what it unlocks (GateId). */
    public record Orb(BlockPos at, String gate) {}

    /**
     * {@link CloudSea#CORE_ROAD}, {@code by} so much beside where its own coordinates have it. Whoever falls into it before {@code flag} is unlocked is
     * brought back to where they stood: the way below is not to be had yet.
     */
    public record Clouds(BlockPos by, String flag) {}

    /** The button in the switch room: its round door and the bronze door at the bottom of the well open, and the rainbow ball comes up. */
    public static final String SWITCH_ROOM = "link:laby_switch_room";
    /** The rainbow ball: the clouds go down from the road, and its two stone bridges stand. The story portal at the road's end takes this flag too, both ends of it. */
    public static final String CORE_ROAD = "switch:laby_core_road";

    /**
     * From the switch room to the core (docs/collab/ARCHITECTURE.md). SR2's order, from the user's recording of 2026-12-20: the button,
     * the well, the ball on the platform outside, the jump down to the islands. Before the ball is pressed the road lies under the sea of clouds and only
     * ruins are to be seen (user 2027-01-01). In SR2 the bridges are always there; here they come up in the first two seconds, while the clouds still hide
     * them, so that the road is not to be had before. In the buildings' own coordinates ({@code origin_mod_y100} in their files); {@link #moved} puts it
     * where the map has them.
     */
    public static final RisingRoute FROM_SWITCH_ROOM_TO_CORE = new RisingRoute(
            List.of(new Switch(new BlockPos(63, 149, -66), SWITCH_ROOM), new Switch(new BlockPos(63, 118, -115), CORE_ROAD)),
            List.of(),
            List.of(new Ball(new BlockPos(63, 118, -115), SWITCH_ROOM, CORE_ROAD)),
            // the button's own round door, and the bronze door in the hole at the bottom of the well, which faces north
            List.of(new Door(new BlockPos(63, 155, -78), SWITCH_ROOM), new Door(new BlockPos(63, 120, -112), SWITCH_ROOM)),
            List.of(new Rise(McSlimeMod.id("sr2_bld/core_road_bridge1"), new BlockPos(61, 68, -233), CORE_ROAD, Direction.NORTH),
                    new Rise(McSlimeMod.id("sr2_bld/core_road_bridge2"), new BlockPos(59, 70, -309), CORE_ROAD, Direction.NORTH)),
            // from the edge of the platform, 45 blocks over the islands, as far as a running jump carries
            List.of(new AABB(48, 66, -145, 80, 118, -117)),
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(new Clouds(BlockPos.ZERO, CORE_ROAD)));

    public static final String BELL_SWITCH = "switch:core_road_bell";
    /**
     * The Golden Bell in the tower under the switch room: it lies in the pool until the button in the floor beside it is pressed, and comes up 11 blocks out
     * of the water (SR2's MovingBell_DOWN and _UP and labySwitchSimple_GoldenBell). The map lays it down there; its file, by golden_bell_70.py, is the same.
     */
    public static final RisingRoute GOLDEN_BELL = lifting(List.of(new Switch(new BlockPos(62, 79, -50), BELL_SWITCH)),
            new Lift(McSlimeMod.id("sr2_bld/core_road_bell"), new BlockPos(62, 67, -58), 11, null, null, BELL_SWITCH));

    /**
     * The Waterworks' lower tunnel B: a dark deep pit without a way across, until the button in the middle of the great round lamp over it is
     * hit (SR2's Tunnel_Pathway; user: no way there before). ww_lower_b.nbt's own coordinates; the walkway is what
     * {@code scripts/sr2/ww_lower_b_walkway.py} takes from its mechs file.
     */
    public static final RisingRoute WATERWORKS_PIT = new RisingRoute(List.of(),
            List.of(new Target(new AABB(-80.6, 77.2, 150.4, -78.4, 79, 152.6), "gate:ww_lower_b_walkway")), List.of(), List.of(),
            List.of(new Rise(McSlimeMod.id("sr2_bld/ww_lower_b_walkway"), new BlockPos(-95, 38, 145), "gate:ww_lower_b_walkway", Direction.UP)), List.of());

    /**
     * The Dreamland's pathway: the light in the orb lets the platform with the geyser down from 127 to 118 (feet), where one gets on it from the
     * garden; the geyser throws one up to the gate (SR2's DreamlandEntryBooster; user 2026-12-25: as SR2 has it). dream_pathway.nbt's own coordinates.
     */
    public static final RisingRoute DREAM_PATHWAY = sinking(List.of(),
            new Sink(McSlimeMod.id("sr2_bld/dream_pathway_platform"), new BlockPos(-101, 113, -39), 9, new BlockPos(-97, 127, -35), "gate:dream_pathway_platform"));

    /**
     * The lighthouse gate: the button in the hut beside it lets the platform with the geyser down from 156 to 150 (SR2's Platform_A), and the
     * light in both orbs, one on either side of the way up, opens the gate between them. That it takes both is a guess: SR2's files name the two
     * receivers and the gate, but not what opens it. The orbs' GateIds are the two flags. dream_lighthouse_gate.nbt's own coordinates.
     */
    public static final RisingRoute DREAM_LIGHTHOUSE_GATE = new RisingRoute(
            List.of(new Switch(new BlockPos(-200, 150, -134), "switch:dream_lighthouse_platform")), List.of(), List.of(),
            List.of(new Door(new BlockPos(-238, 152, -105), "gate:dream_lighthouse_gate")), List.of(), List.of(),
            List.of(new Sink(McSlimeMod.id("sr2_bld/dream_lighthouse_gate_platform"), new BlockPos(-224, 149, -114), 6, new BlockPos(-221, 156, -111), "switch:dream_lighthouse_platform")),
            List.of(), List.of(), List.of(new All(List.of("gate:dream_lighthouse_orb_west", "gate:dream_lighthouse_orb_east"), "gate:dream_lighthouse_gate")), List.of());

    /**
     * From the lighthouse landing to the rotunda south of it: the button in the landing's pavilion opens the rotunda's arched bronze door, 47 blocks
     * off. A guess too: they are the only button and the only door in SR2's scene of the landing. In the coordinates both buildings share.
     */
    public static final RisingRoute DREAM_ROTUNDA = doors(List.of(new Switch(new BlockPos(-349, 154, -121), "switch:dream_rotunda")),
            List.of(new Door(new BlockPos(-339, 151, -75), "switch:dream_rotunda")));

    /** The lower maze's one switch opens both bronze doors of the hidden hallway (SR2's cellLostHallwaySwitches); the far one is 42 blocks off. In the coordinates the buildings share. */
    public static final RisingRoute LAVA_MAZE = doors(List.of(new Switch(new BlockPos(267, 90, 14), "switch:lava_maze")),
            List.of(new Door(new BlockPos(275, 92, 17), "switch:lava_maze"), new Door(new BlockPos(309, 84, 24), "switch:lava_maze")));

    /**
     * The switch beside the glass floor opens the barred gate next to it, and the one in the copper ring at the bottom of the hole under that floor, 29 blocks
     * off, or whoever jumps down could not go on. That the lower one is this switch's too is a guess: SR2's files name none for it.
     */
    public static final RisingRoute LAVA_FLOOR_SWITCH = doors(List.of(new Switch(new BlockPos(300, 101, 55), "switch:lava_floor_switch")),
            List.of(new Door(new BlockPos(306, 102, 55), "switch:lava_floor_switch"), new Door(new BlockPos(320, 85, 71), "switch:lava_floor_switch")));

    /**
     * The steel door of the lava corridor opens as soon as somebody comes near it, from either side, and stays open (user 2026-12-29: 「走進自動開」; how
     * SR2 opens it is not known). The box is the corridor, five blocks before the door and behind it.
     */
    public static final RisingRoute LAVA_STEEL_DOOR = new RisingRoute(List.of(), List.of(new Target(new AABB(318, 93, 64, 322, 97, 75), "switch:lava_steel_door")), List.of(),
            List.of(new Door(new BlockPos(320, 93, 69), "switch:lava_steel_door")), List.of(), List.of());

    /**
     * The small steel gate from the Waterworks' corridor to the bell room is the same door of SR2's (labyDoorSimple_steel), and what opens it is not in its
     * files either: it goes by the same rule.
     */
    public static final RisingRoute WATERWORKS_STEEL_DOOR = new RisingRoute(List.of(), List.of(new Target(new AABB(-262, 77, 225, -250, 81, 231), "switch:ww_steel_door")), List.of(),
            List.of(new Door(new BlockPos(-256, 77, 228), "switch:ww_steel_door")), List.of(), List.of());

    /**
     * The Dreamland's gate: the pillar with the light source sinks from 147 to 138 (feet), where its light can be led to the gate. The orb of the
     * pathway does that too: SR2's files do not say, but in the recording the pillar comes down nine seconds after it, with nothing else in between
     * (user 2026-12-25: as SR2 has it). The light source is placed with the gate's other mechanisms, at the top. dream_gate.nbt's own coordinates.
     */
    public static final RisingRoute DREAM_GATE = sinking(List.of(),
            new Sink(McSlimeMod.id("sr2_bld/dream_gate_lift_raised"), new BlockPos(-94, 135, -64), 9, null, "gate:dream_pathway_platform"));

    /**
     * The Dreamland's central tower: its button lets the bent bridge with the geyser down from 169 to 162. The bridge hangs free, so all of it stays
     * to be seen (SR2's CenterTower_Geyser; that this button does it is a guess). dream_central_tower.nbt's own coordinates.
     */
    public static final RisingRoute DREAM_CENTRAL_TOWER = sinking(List.of(new Switch(new BlockPos(-123, 162, -140), "switch:dream_central_tower_bridge")),
            new Sink(McSlimeMod.id("sr2_bld/dream_central_tower_lift_raised"), new BlockPos(-122, 159, -151), 7, new BlockPos(-114, 169, -148), "switch:dream_central_tower_bridge"));

    /**
     * The Waterworks' tower, as the user's recording of 2026-12-20 has it (300 to 334 s): the button on the hanging dish opens the lower east gate
     * and lets the platform before the round door out, the one on the lower floor opens the west gates, the one on the upper floor the upper east
     * gate and the round door to the sky. ww_tower.nbt's own coordinates; the platform's file, sr2_bld/ww_tower_platform, comes with that building.
     */
    public static final RisingRoute WATERWORKS_TOWER = new RisingRoute(
            List.of(new Switch(new BlockPos(-18, 86, 284), "switch:ww_tower_dish"), new Switch(new BlockPos(-44, 81, 284), "switch:ww_tower_lower"),
                    new Switch(new BlockPos(-44, 105, 284), "switch:ww_tower_upper")),
            List.of(), List.of(), List.of(new Door(new BlockPos(6, 115, 283), "switch:ww_tower_upper")), List.of(), List.of(), List.of(),
            List.of(new Gate(new BlockPos(-38, 81, 288), Direction.EAST, false, "switch:ww_tower_dish"), new Gate(new BlockPos(-51, 81, 278), Direction.WEST, false, "switch:ww_tower_lower"),
                    new Gate(new BlockPos(-51, 105, 278), Direction.WEST, true, "switch:ww_tower_lower"), new Gate(new BlockPos(-38, 105, 288), Direction.EAST, true, "switch:ww_tower_upper")),
            List.of(new Slide(McSlimeMod.id("sr2_bld/ww_tower_platform"), new BlockPos(-6, 107, 277), Direction.WEST, 11, "switch:ww_tower_dish")));

    /**
     * The Terrarium's jungle: five barred gates round its rooms, each with a button of its own that opens no other (SR2's labySwitchSimple_A to _E
     * and labyDoorSimple_bronze_A to _E). E stands in the round room, the others in the jungle's playroom (A) and in the laboratory (B, C, D). In the
     * coordinates the three buildings share.
     */
    public static final RisingRoute TERRARIUM_JUNGLE = doors(
            List.of(new Switch(new BlockPos(438, 153, -82), "switch:terr_jungle_a"), new Switch(new BlockPos(447, 161, -29), "switch:terr_jungle_b"),
                    new Switch(new BlockPos(463, 152, -34), "switch:terr_jungle_c"), new Switch(new BlockPos(451, 153, -53), "switch:terr_jungle_d"),
                    new Switch(new BlockPos(431, 144, -59), "switch:terr_jungle_e")),
            List.of(new Door(new BlockPos(436, 144, -65), "switch:terr_jungle_a"), new Door(new BlockPos(418, 144, -33), "switch:terr_jungle_b"),
                    new Door(new BlockPos(440, 144, -46), "switch:terr_jungle_c"), new Door(new BlockPos(449, 144, -52), "switch:terr_jungle_d"),
                    new Door(new BlockPos(426, 144, -54), "switch:terr_jungle_e")));

    /** The round doors that the Hunter statue in the museum and the Angler statue over the ice hall's end open, each when it is fed: the statue's GateId is the flag. */
    public static final RisingRoute TERRARIUM_HUNTER_DOOR = leaf(new Leaf(McSlimeMod.id("sr2_bld/terr_hunter_door"), new BlockPos(399, 148, -124), "gate:terr_hunter_door"));
    public static final RisingRoute TERRARIUM_ANGLER_DOOR = leaf(new Leaf(McSlimeMod.id("sr2_bld/terr_angler_door"), new BlockPos(535, 158, -122), "gate:terr_angler_door"));

    /** What the light orb on the fourth pillar unlocks: the beam door in the Terrarium's outer wall. */
    public static final String BEAM_DOOR = "gate:terr_beam_door";
    public static final RisingRoute TERRARIUM_BEAM_DOOR = leaf(new Leaf(McSlimeMod.id("sr2_bld/terr_wall_beam_door"), new BlockPos(166, 110, -129), BEAM_DOOR));

    /** What brings the four pillars up: the GateId of the light orb in the sky's beam puzzle tower (sky_puzzle_tower_mechs.json). */
    public static final String PUZZLE_TOWER = "gate:sky_puzzle_tower";
    /** The four pillars before the Terrarium come up out of the clouds, from 75 to 116 (feet), with the light orb on the fourth. */
    public static final RisingRoute TERRARIUM_PILLARS = lifting(List.of(),
            new Lift(McSlimeMod.id("sr2_bld/terr_pillars"), new BlockPos(125, 11, -107), 41, null, new Orb(new BlockPos(153, 75, -102), BEAM_DOOR), PUZZLE_TOWER));

    /** Unlocked once the column in the beam puzzle tower is down: its bronze door, and the way its light goes then. */
    public static final String PUZZLE_TOWER_DOWN = "gate:sky_puzzle_tower_down";
    /**
     * The sky's beam puzzle tower: the light in the orb on its top floor lets the column with the light source down into the hall, from 127 to 116
     * (feet); then the bronze door in the north opens, and the light goes out through it to the first of the four pillars, 71 blocks off. What SR2's
     * files name; that one waits for the other is a guess: the column stands in the light's way until it is down. The shaft it leaves in the
     * top floor is a soft place. The orb's GateId is {@link #PUZZLE_TOWER}. sky_puzzle_tower.nbt's own coordinates.
     */
    public static final RisingRoute SKY_PUZZLE_TOWER = new RisingRoute(List.of(), List.of(), List.of(), List.of(new Door(new BlockPos(117, 117, -28), PUZZLE_TOWER_DOWN)), List.of(),
            List.of(new AABB(111, 115, -11, 116, 127, -6)),
            List.of(new Sink(McSlimeMod.id("sr2_bld/sky_puzzle_tower_lift_raised"), new BlockPos(111, 115, -11), 11, null, PUZZLE_TOWER, PUZZLE_TOWER_DOWN)),
            List.of(), List.of(), List.of(), List.of(), List.of(), List.of(new Aim(new BlockPos(113, 116, -9), new BlockPos(131, 117, -78), PUZZLE_TOWER_DOWN)));

    /** The golden room's button lets the pillar in the middle down its shaft, 40 blocks, to the cave under it. The geyser on it throws one back up. */
    public static final RisingRoute TERRARIUM_GOLD_PILLAR = lifting(List.of(new Switch(new BlockPos(384, 144, -18), "switch:terr_gold_pillar")),
            new Lift(McSlimeMod.id("sr2_bld/terr_gold_pillar"), new BlockPos(381, 143, -14), -40, new Geyser(new BlockPos(383, 149, -12), 42, true), null, "switch:terr_gold_pillar"));

    /** What the switch under the museum's west niche moves, and the one that comes up where the Hyper Gordo sat. */
    public static final String MUSEUM_SWITCH = "switch:terr_pool_emitter", GORDO_SWITCH = "switch:terr_ceiling_emitter";
    /**
     * The Terrarium's main beam (SR2's MainEnergyBeamPuzzle). The switch that hangs in the museum's west niche brings the light source up out of the pool,
     * 20 blocks; its light goes through the windows of both walls to the orb in the gazebo, and that one opens the gazebo's door (its own GateId). Where the
     * Hyper Gordo burst a switch comes up, which brings the light source in the gazebo's ceiling down, 13 blocks; its light goes back to the orb over the
     * museum's niche, and the museum's door opens. Which of them does which SR2's files do not say: that is after their names and the user's recording of
     * 2026-12-20. Until then the gazebo is to be had by way of the jungle and the ice hall. In the coordinates the three buildings share; everything is
     * made by {@code scripts/sr2/terr_beam_70.py}.
     */
    public static final RisingRoute TERRARIUM_MAIN_BEAM = new RisingRoute(
            List.of(new Switch(new BlockPos(556, 172, -167), GORDO_SWITCH)),
            List.of(new Target(new AABB(389.9, 168.9, -167.1, 391.1, 170.1, -165.9), MUSEUM_SWITCH)),
            List.of(new Ball(new BlockPos(556, 172, -167), "link:laby_hyper", GORDO_SWITCH)),
            List.of(), List.of(), List.of(), List.of(), List.of(),
            List.of(new Slide(McSlimeMod.id("sr2_bld/terr_pool_emitter"), new BlockPos(410, 145, -170), Direction.UP, 20, MUSEUM_SWITCH),
                    new Slide(McSlimeMod.id("sr2_bld/terr_ceiling_emitter"), new BlockPos(510, 171, -168), Direction.DOWN, 13, GORDO_SWITCH)),
            List.of(), List.of(), List.of(),
            List.of(new Aim(new BlockPos(413, 167, -167), new BlockPos(538, 168, -167), MUSEUM_SWITCH),
                    new Aim(new BlockPos(511, 172, -167), new BlockPos(390, 175, -168), GORDO_SWITCH)));

    public RisingRoute moved(BlockPos by) {
        return new RisingRoute(
                switches.stream().map(s -> new Switch(s.at.offset(by), s.flag)).toList(),
                targets.stream().map(t -> new Target(t.box.move(by), t.flag)).toList(),
                balls.stream().map(b -> new Ball(b.at.offset(by), b.flag, b.pressed)).toList(),
                doors.stream().map(d -> new Door(d.at.offset(by), d.flag)).toList(),
                rises.stream().map(r -> new Rise(r.structure, r.low.offset(by), r.flag, r.towards)).toList(),
                soft.stream().map(b -> b.move(by)).toList(),
                sinks.stream().map(s -> new Sink(s.structure, s.low.offset(by), s.drop, s.geyser == null ? null : s.geyser.offset(by), s.flag, s.then)).toList(),
                gates.stream().map(g -> new Gate(g.at.offset(by), g.facing, g.tall, g.flag)).toList(),
                slides.stream().map(s -> new Slide(s.structure, s.low.offset(by), s.towards, s.steps, s.flag)).toList(),
                all,
                leaves.stream().map(l -> new Leaf(l.structure, l.low.offset(by), l.flag)).toList(),
                lifts.stream().map(l -> new Lift(l.structure, l.low.offset(by), l.by, l.geyser == null ? null : new Geyser(l.geyser.at.offset(by), l.geyser.push, l.geyser.onCorner),
                        l.orb == null ? null : new Orb(l.orb.at.offset(by), l.orb.gate), l.flag)).toList(),
                aims.stream().map(a -> new Aim(a.source.offset(by), a.at.offset(by), a.flag)).toList(),
                clouds.stream().map(c -> new Clouds(c.by.offset(by), c.flag)).toList());
    }
}
