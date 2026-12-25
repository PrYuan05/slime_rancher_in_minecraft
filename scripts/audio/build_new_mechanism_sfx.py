"""The Grey Labyrinth's newest mechanisms and the last battle: sounds to choose from, all from SR2's own clips.

usage: SR2_SFX=<sr2_resource/Assets/Audio/SFX> python scripts/audio/build_new_mechanism_sfx.py <out folder> [name ...]

None of these is in the mod yet: docs/collab/mechanism_sounds/MECHANISM_SOUNDS.md, third lot, says what each is for. The loudness
and the way a loop is closed are build_ambient_sfx.py's. What goes up in the Labyrinth comes in three pieces cut from one clip, so that
they fit together at any length: the start, the grinding (a loop) and the thud as it arrives.
"""
import os, sys
import numpy as np
from build_mechanism_sfx import SR, load, save, trim, fades
from build_ambient_sfx import AMBIENT, MECH, high_pass, lufs, loud, shot


def loop(name, cross=2.0, a0=0.0, a1=None):
    """Seconds a0 to a1 of a clip, its last `cross` seconds laid over its first (equal power)."""
    a = high_pass(trim(load(name)))[int(a0 * SR):None if a1 is None else int(a1 * SR)]
    n = int(cross * SR)
    t = np.linspace(0, np.pi / 2, n)
    return np.concatenate([a[-n:] * np.cos(t) + a[:n] * np.sin(t), a[n:-n]])


def short_door(name, cut, thud, at, over=0.12):
    """The door's clip without its middle: it moves until `cut`, and the thud (at `thud` in the clip) comes `at` seconds in."""
    a = trim(high_pass(load(name)))
    n, t = int(over * SR), np.linspace(0, np.pi / 2, int(over * SR))
    head, rest = a[:int(cut * SR)].copy(), a[int((thud - (at - cut) - over) * SR):].copy()
    head[-n:] *= np.cos(t)
    rest[:n] *= np.sin(t)
    out = np.zeros(len(head) - n + len(rest))
    out[:len(head)] += head
    out[len(head) - n:] += rest
    return fades(out)


# what rises: the clip, and where in it (seconds) the start, the grinding and the thud are
RISERS = {'a': ('door_laby_pillar_dreamlands_release', (0.0, 1.1), (1.2, 7.2), 7.55), 'b': ('door_laby_terrarium_goldroom_pillar_01', (2.05, 3.4), (4.0, 14.0), 15.25)}


def riser(which, piece):
    name, start, grind, thud = RISERS[which]
    a = trim(high_pass(load(name)))
    a *= 10 ** ((MECH - lufs(a)) / 20)      # the whole clip's loudness, so that the pieces keep theirs against each other
    if piece == 'loop': return loop_of(a[int(grind[0] * SR):int(grind[1] * SR)], 1.2)
    cut = a[int(start[0] * SR):int(start[1] * SR)] if piece == 'start' else a[int(thud * SR):]
    return peaks(fades(cut, head=0.0015 if piece == 'start' and start[0] == 0 else 0.03, tail=0.5))


def loop_of(a, cross):
    n = int(cross * SR)
    t = np.linspace(0, np.pi / 2, n)
    return peaks(np.concatenate([a[-n:] * np.cos(t) + a[:n] * np.sin(t), a[n:-n]]))


def peaks(a):
    a, over = a.copy(), np.abs(a) > 0.6
    if np.abs(a).max() > 0.89: a[over] = np.sign(a[over]) * (0.6 + 0.29 * np.tanh((np.abs(a[over]) - 0.6) / 0.29))
    return a


def one(name, db=MECH):
    return lambda: loud(shot(name), db)


def hum(name, db=AMBIENT, cross=2.0):
    return lambda: loud(loop(name, cross), db)


def lot(to, clip, ids, db=MECH):
    return {f'{to}_{i:02}': one(f'{clip}_{i:02}', db) for i in ids}


SOUNDS = {
    'bronze_door_a': one('door_laby_heavy_open_01'),
    'bronze_door_b': lambda: loud(short_door('door_laby_heavy_open_01', 1.95, 3.28, 2.2), MECH),
    'portal_switch_rise_a': one('door_laby_pillar_quickrise_01'),
    'portal_switch_rise_b': one('puzzle_switch_door_slide_01'),
    'portal_switch_sink_a': one('puzzle_switch_activate_close_02'),
    **{f'riser_{p}_{w}': (lambda w=w, p=p: riser(w, p)) for w in 'ab' for p in ('start', 'loop', 'stop')},
    'cloud_reveal': one('door_laby_cloudreveal_01'),
    **lot('tarr_growth_spawn', 'tarrgrowth_spawn', (1, 2)),
    **lot('tarr_growth_hit', 'tarrgrowth_hit', range(1, 8), MECH - 2),
    **lot('tarr_large_hit', 'tarrgrowth_large_hit', range(1, 10)),
    **lot('intake_right', 'core_hydroshower_filled', (1, 2, 3)),
    'intake_wrong': one('gadget_hydroshower_error'),
    **lot('sprinkler_on_a', 'hydro_shower_activate', (1, 2)),
    'sprinkler_on_b': one('gadget_hydroshower_activate'),
    'sprinkler_loop_a': hum('hydro_shower_loop_01', MECH - 4, 1.0),
    'sprinkler_loop_b': hum('hydro_shower_loop_02', MECH - 4, 1.0),
    'barrier_up': one('tarrgrowth_large_shield_up_01'),
    **lot('barrier_reflect', 'tarrgrowth_large_shield_reflect', (1, 2)),
    'barrier_down': one('tarrgrowth_large_shield_down_01'),
    'victory_fanfare': one('laby_core_boss_victory_fanfare', MECH + 2),
    'core_stabilize': one('core_stabilize_01'),
    'unstable_wall_loop_a': hum('discordantwall_idle_01'),
    'unstable_wall_loop_b': hum('discordantwall_idle_02'),
    'unstable_wall_open': one('discordantwall_harmonize_01'),
    'unstable_wall_close': one('discordantwall_discord_01'),
    'stabilizing_gate_loop_a': hum('stabilizinggate_idle_01'),
    'stabilizing_gate_loop_b': hum('stabilizinggate_idle_03'),
    'beam_connect': one('energybeam_connect_01'),
    'beam_disconnect': one('energybeam_disconnect_01'),
    'beam_laser_loop': hum('energybeam_laser_active_01'),
    'beam_node_loop': hum('energybeam_node_active_01'),
    'flame_start': one('prisma_barrier_start'),
    'flame_loop': hum('prisma_barrier_loop', AMBIENT + 4, 1.0),
    'flame_end': one('prisma_barrier_end'),
    **lot('flame_bounce', 'player_damage_prisma', (1, 2, 3)),
}

if __name__ == '__main__':
    for n in sys.argv[2:] or list(SOUNDS):
        save(os.path.join(sys.argv[1], n + '.ogg'), SOUNDS[n]())
