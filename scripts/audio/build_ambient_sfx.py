"""Grey Labyrinth ambient sounds and the second lot of mechanism sounds, all from SR2's own clips.

usage: SR2_SFX=<sr2_resource/Assets/Audio/SFX> python scripts/audio/build_ambient_sfx.py <out folder> [name ...]

Loops: the whole clip, its last 2 s crossfaded over its first (equal power), below 30 Hz removed. One-shots as in
build_mechanism_sfx.py. Loudness is perceived (LUFS, BS.1770 weighting), since most of these are low hums whose plain
RMS says little: the mechanisms sit at -18 to -23, the ambience at -30, so it never covers them.
"""
import os, sys
import numpy as np
from build_mechanism_sfx import SR, load, save, trim, fades

AMBIENT, MECH = -30, -20


def high_pass(a, hz=30.0):
    f, q = np.fft.rfft(a), np.fft.rfftfreq(len(a), 1 / SR)
    return np.fft.irfft(f * (q / hz) ** 4 / (1 + (q / hz) ** 4), len(a))


def k_weight(a):
    """BS.1770's two filters (coefficients for 48 kHz, close enough at 44.1), as a frequency response."""
    q = np.fft.rfftfreq(len(a) + SR, 1 / SR)
    z = np.exp(-2j * np.pi * q / 48000)
    h = (1.53512485958697 - 2.69169618940638 * z + 1.19839281085285 * z ** 2) / (1 - 1.69065929318241 * z + 0.73248077421585 * z ** 2)
    h *= (1 - 2 * z + z ** 2) / (1 - 1.99004745483398 * z + 0.99007225036621 * z ** 2)
    return np.fft.irfft(np.fft.rfft(a, len(a) + SR) * h, len(a) + SR)[:len(a)]


def lufs(a):
    k, n = k_weight(a), int(0.4 * SR)
    p = np.array([np.mean(k[i:i + n] ** 2) for i in range(0, max(len(k) - n, 0) + 1, n // 4)])
    gate = np.mean(p[p > 1e-7]) * 0.1
    return -0.691 + 10 * np.log10(np.mean(p[p > max(gate, 1e-7)]))


def loud(a, target):
    a = a * 10 ** ((target - lufs(a)) / 20)
    over = np.abs(a) > 0.6      # bend only the peaks
    if np.abs(a).max() > 0.89:
        a[over] = np.sign(a[over]) * (0.6 + 0.29 * np.tanh((np.abs(a[over]) - 0.6) / 0.29))
    return a


def loop(name, cross=2.0):
    a = high_pass(trim(load(name)))
    n = int(cross * SR)
    t = np.linspace(0, np.pi / 2, n)
    return np.concatenate([a[-n:] * np.cos(t) + a[:n] * np.sin(t), a[n:-n]])


def shot(name):
    return fades(trim(high_pass(load(name))))


# file: (kind, SR2 clip, loudness)
SOUNDS = {
    'labyrinth_fountain_loop': (loop, 'environment_waterfall_02', AMBIENT),
    'labyrinth_trough_loop_a': (loop, 'environment_fountain_02', AMBIENT),
    'labyrinth_trough_loop_b': (loop, 'environment_fountain_03', AMBIENT),
    'labyrinth_pipe_loop_a': (loop, 'environment_lab_pipes_ambient_01', AMBIENT),
    'labyrinth_pipe_loop_b': (loop, 'environment_lab_pipes_ambient_02', AMBIENT),
    'labyrinth_pipe_thin_loop': (loop, 'environment_lab_pipes_bright_01', AMBIENT),
    'labyrinth_pipe_grate_loop_a': (loop, 'environment_lab_pipes_grate_ambient_01', AMBIENT),
    'labyrinth_pipe_grate_loop_b': (loop, 'environment_lab_pipes_grate_ambient_02', AMBIENT),
    'labyrinth_aquarium_loop_a': (loop, 'environment_lab_aquarium_01', AMBIENT),
    'labyrinth_aquarium_loop_b': (loop, 'environment_lab_aquarium_02', AMBIENT),
    'labyrinth_lamp_hum_loop_a': (loop, 'env_laby_electricity_lamp_01', AMBIENT - 5),
    'labyrinth_lamp_hum_loop_b': (loop, 'env_laby_electricity_lamp_02', AMBIENT - 5),
    'labyrinth_waterworks_platform_01': (shot, 'door_laby_waterworks_platform_release_01', MECH),
    'labyrinth_bell_switch_a': (shot, 'discordantbell_switch_waterworks_01', MECH),
    'labyrinth_bell_switch_b': (shot, 'discordantbell_switch_waterworks_02', MECH),
    'labyrinth_bell_switch_c': (shot, 'discordantbell_switch_waterworks_03', MECH),
    'labyrinth_bell_activate_01': (shot, 'discordantbell_activate_01', MECH),
}
SOUNDS |= {f'labyrinth_lamp_swing_large_{i:02}': (shot, f'env_lamphangingmetal_large_{i:02}', AMBIENT) for i in range(1, 7)}
SOUNDS |= {f'labyrinth_lamp_swing_small_{i:02}': (shot, f'env_lamphangingmetal_small_{i:02}', AMBIENT) for i in range(1, 6)}
SOUNDS |= {f'labyrinth_bell_ring_{p}_{i:02}': (shot, f'discordantbell_ring{p}_{i:02}a', MECH - 2)
           for p in ('primary', 'secondary') for i in range(1, 6)}

if __name__ == '__main__':
    for n in sys.argv[2:] or list(SOUNDS):
        make, clip, db = SOUNDS[n]
        save(os.path.join(sys.argv[1], n + '.ogg'), loud(make(clip), db))
