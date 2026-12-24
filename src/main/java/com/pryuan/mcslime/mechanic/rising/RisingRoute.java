package com.pryuan.mcslime.mechanic.rising;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * A way that its switches open: what each switch unlocks, and what is there, or open, once that is unlocked. The unlocked flags are the
 * world's progress, so the way stays open. {@link RisingRoutes} does the work.
 *
 * @param switches floor buttons and portal switches
 * @param targets  switches that are no block of their own, but part of a wall or a ceiling
 * @param balls    portal switches that are not there until their own {@code flag} is unlocked
 * @param doors    round doors, by any of their cells; those near a button open by themselves, these however far off they are
 * @param rises    walkways that are not there until their flag is unlocked
 * @param soft     where a fall does not hurt: SR2 has no fall damage, and some of its ways are a jump down
 */
public record RisingRoute(List<Switch> switches, List<Target> targets, List<Ball> balls, List<Door> doors, List<Rise> rises, List<AABB> soft) {
    /** A switch unlocks its flag when it is pressed; {@code at} is the middle of a floor button, or a portal switch's place. */
    public record Switch(BlockPos at, String flag) {}

    /** A switch that is pressed by whatever meets {@code box}: a jet of water, a shot from the Vacpack, a player who jumps against it or uses it. */
    public record Target(AABB box, String flag) {}

    /** The portal switch that comes up at {@code at} with {@code flag}; it shines once {@code pressed}, what it unlocks itself, is. */
    public record Ball(BlockPos at, String flag, String pressed) {}

    public record Door(BlockPos at, String flag) {}

    /** The structure whose low corner goes to {@code low}. Just unlocked, it comes up row by row {@code towards} its far end, or from its foot {@code UP}. */
    public record Rise(Identifier structure, BlockPos low, String flag, Direction towards) {}

    /** The button in the switch room: its round door and the bronze door at the bottom of the well open, and the rainbow ball comes up. */
    public static final String SWITCH_ROOM = "link:laby_switch_room";
    /** The rainbow ball: the road's two stone bridges. The story portal at the road's end takes this flag too, both ends of it. */
    public static final String CORE_ROAD = "switch:laby_core_road";

    /**
     * From the switch room to the core (docs/collab/ARCHITECTURE.md). SR2's order, from the user's recording of 2026-12-20: the button,
     * the well, the ball on the platform outside, the jump down to the islands. In the buildings' own coordinates ({@code origin_mod_y100}
     * in their files); {@link #moved} puts it where the map has them.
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
            List.of(new AABB(48, 66, -145, 80, 118, -117)));

    /**
     * The Waterworks' lower tunnel B: a dark deep pit without a way across, until the button in the middle of the great round lamp over it is
     * hit (SR2's Tunnel_Pathway; user: no way there before). ww_lower_b.nbt's own coordinates; the walkway is what
     * {@code scripts/sr2/ww_lower_b_walkway.py} takes from its mechs file.
     */
    public static final RisingRoute WATERWORKS_PIT = new RisingRoute(List.of(),
            List.of(new Target(new AABB(-80.6, 77.2, 150.4, -78.4, 79, 152.6), "gate:ww_lower_b_walkway")), List.of(), List.of(),
            List.of(new Rise(McSlimeMod.id("sr2_bld/ww_lower_b_walkway"), new BlockPos(-95, 38, 145), "gate:ww_lower_b_walkway", Direction.UP)), List.of());

    public RisingRoute moved(BlockPos by) {
        return new RisingRoute(
                switches.stream().map(s -> new Switch(s.at.offset(by), s.flag)).toList(),
                targets.stream().map(t -> new Target(t.box.move(by), t.flag)).toList(),
                balls.stream().map(b -> new Ball(b.at.offset(by), b.flag, b.pressed)).toList(),
                doors.stream().map(d -> new Door(d.at.offset(by), d.flag)).toList(),
                rises.stream().map(r -> new Rise(r.structure, r.low.offset(by), r.flag, r.towards)).toList(),
                soft.stream().map(b -> b.move(by)).toList());
    }
}
