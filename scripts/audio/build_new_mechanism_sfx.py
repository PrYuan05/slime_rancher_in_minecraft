"""The Grey Labyrinth's newest mechanisms and the last battle, all from SR2's own clips: the third lot, as the user chose it.

usage: SR2_SFX=<sr2_resource/Assets/Audio/SFX> python scripts/audio/build_new_mechanism_sfx.py <out folder> [name ...]
       (the mod's folder is src/main/resources/assets/mcslime/sounds)

docs/collab/mechanism_sounds/MECHANISM_SOUNDS.md, third lot, says what each is for, and what else there was to choose from. The loudness
and the way a loop is closed are build_ambient_sfx.py's. Whatever takes a set time gets one clip of just that length, so that nothing has
to be stopped: SR2's door is shortened, a bridge has the start, the grinding and the thud of one of SR2's pillars.
"""
import os, sys
import numpy as np
from build_mechanism_sfx import SR, load, save, trim, fades
from build_ambient_sfx import AMBIENT, MECH, high_pass, lufs, loud, shot


def seamless(a, cross):
    """The last `cross` seconds laid over the first (equal power)."""
    n = int(cross * SR)
    t = np.linspace(0, np.pi / 2, n)
    return np.concatenate([a[-n:] * np.cos(t) + a[:n] * np.sin(t), a[n:-n]])


def loop(name, cross=2.0):
    return seamless(high_pass(trim(load(name))), cross)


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


def rises(seconds):
    """Something of stone that goes up for so long: the pillar's start (0 to 1.1 s of the clip), its grinding (1.2 to 7.2 s) and its thud (7.55 s)."""
    a = trim(high_pass(load('door_laby_pillar_dreamlands_release')))
    a *= 10 ** ((MECH - lufs(a)) / 20)
    start, grind, thud = fades(a[:int(1.1 * SR)], tail=0.5), seamless(a[int(1.2 * SR):int(7.2 * SR)], 1.2), fades(a[int(7.55 * SR):], head=0.03, tail=0.5)
    begin, stop = int(0.35 * SR), int((seconds - 0.12) * SR)
    out = np.zeros(stop + len(thud))
    out[:len(start)] += start
    grind = fades(np.resize(grind, stop - begin + int(0.2 * SR)), head=0.35, tail=0.25)
    out[begin:begin + len(grind)] += grind
    out[stop:] += thud
    return peaks(out)


def runs(name, seconds, db):
    """A loop played for so long, coming on and going off."""
    return lambda: loud(fades(np.resize(loop(name, 1.0), int(seconds * SR)), head=0.4, tail=0.8), db)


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


W, T = 'world/', 'block/tarr_growth/'
SOUNDS = {
    W + 'labyrinth_bronze_door_open_01': lambda: loud(short_door('door_laby_heavy_open_01', 1.95, 3.28, 2.2), MECH),    # sinks for 46 ticks
    W + 'portal_switch_rise_01': one('door_laby_pillar_quickrise_01'),
    W + 'portal_switch_sink_01': one('puzzle_switch_activate_close_02'),
    W + 'labyrinth_bridge_rise_01': lambda: rises(2.2),         # the core road's two take 40 and 46 ticks
    W + 'labyrinth_walkway_rise_01': lambda: rises(3.1),        # the Waterworks' takes 62
    **lot(T + 'spawn', 'tarrgrowth_spawn', (1, 2)),             # tarrgrowth_hit is in the mod already: wash_01 to 07
    **lot(T + 'large_hit', 'tarrgrowth_large_hit', range(1, 10)),
    **lot(W + 'core_intake_accept', 'core_hydroshower_filled', (1, 2, 3)),
    W + 'core_intake_reject_01': one('gadget_hydroshower_error'),
    **lot(W + 'core_sprinkler_start', 'hydro_shower_activate', (1, 2)),
    W + 'core_sprinkler_run_01': runs('hydro_shower_loop_01', 10.0, MECH - 4),      # on for 200 ticks
    W + 'core_barrier_rise_01': one('tarrgrowth_large_shield_up_01'),
    **lot(W + 'core_barrier_block', 'tarrgrowth_large_shield_reflect', (1, 2)),
    W + 'core_barrier_open_01': one('tarrgrowth_large_shield_down_01'),
    W + 'core_fight_won_01': one('laby_core_boss_victory_fanfare', MECH + 2),
    W + 'unstable_wall_loop': hum('discordantwall_idle_01'),
    W + 'unstable_wall_open_01': one('discordantwall_harmonize_01'),
    W + 'unstable_wall_close_01': one('discordantwall_discord_01'),
    W + 'stabilizing_gate_loop': hum('stabilizinggate_idle_01'),
    W + 'light_beam_loop': hum('energybeam_laser_active_01'),
    W + 'energybeam_disconnect_01': one('energybeam_disconnect_01'),
    W + 'rainbow_flames_loop': hum('prisma_barrier_loop', AMBIENT + 4, 1.0),        # its start is in the mod already: prisma_barrier_start
    W + 'rainbow_flames_end_01': one('prisma_barrier_end'),
    **lot(W + 'rainbow_flames_burn', 'player_damage_prisma', (1, 2, 3)),
}

if __name__ == '__main__':
    for n in sys.argv[2:] or list(SOUNDS):
        save(os.path.join(sys.argv[1], n + '.ogg'), SOUNDS[n]())
