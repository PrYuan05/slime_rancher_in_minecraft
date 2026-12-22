"""Grey Labyrinth mechanism sounds, all from SR2's own clips (sr2_resource/Assets/Audio/SFX, not in git).

usage: SR2_SFX=<that folder> python scripts/audio/build_mechanism_sfx.py <out folder> [name ...]
       (the mod's folder is src/main/resources/assets/mcslime/sounds/world)

One-shots: leading silence cut, 1.5 ms / 0.3 s fades, no clicks. The geyser loop: tail crossfaded over the head (equal
power). The water gate: SR2's 4 s clip is start clunk + rumble + closing thud, our gate takes 10 s, so the rumble is
drawn out with overlapping grains (never a plain repeat) and follows the gate's speed; the thud lands as it stops.
Every sound is brought to the loudness given in SOUNDS (RMS of its audible part), peaks kept under 0.89.
"""
import os, subprocess, sys
import numpy as np

SR = 44100
GATE_MOVE_S = 10.0      # LabyrinthWaterGateBlock.MOVE = 200 ticks


def load(name):
    src = os.path.join(os.environ['SR2_SFX'], name + '.ogg')
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', src, '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).astype(np.float64)


def save(path, a):
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '5',
                    '-fflags', '+bitexact', '-flags:a', '+bitexact', path], input=a.astype(np.float32).tobytes(), check=True)


def trim(a, floor=-60):
    nz = np.where(np.abs(a) > 10 ** (floor / 20))[0]
    return a[nz[0]:nz[-1] + 1]


def fades(a, head=0.0015, tail=0.3):
    a = a.copy()
    h, t = int(head * SR), min(int(tail * SR), len(a) // 4)
    a[:h] *= np.linspace(0, 1, h)
    a[-t:] *= np.linspace(1, 0, t) ** 2
    return a


def loud(a, target):
    act = a[np.abs(a) > np.abs(a).max() * 0.05]
    a = a * 10 ** (target / 20) / np.sqrt(np.mean(act ** 2))
    peak = np.abs(a).max()
    if peak > 0.89:     # bend only what is over 0.6, so the body keeps its loudness
        over = np.abs(a) > 0.6
        a[over] = np.sign(a[over]) * (0.6 + 0.29 * np.tanh((np.abs(a[over]) - 0.6) / 0.29))
    return a


def oneshot(name):
    return fades(trim(load(name)))


def loop(name, a0, a1, cross):
    """Seconds a0..a1 of the clip (its steady part), the last `cross` seconds laid over the first."""
    a = load(name)[int(a0 * SR):int(a1 * SR)]
    n = int(cross * SR)
    t = np.linspace(0, np.pi / 2, n)
    return np.concatenate([a[-n:] * np.cos(t) + a[:n] * np.sin(t), a[n:-n]])


def water_gate(name):
    src = trim(load(name))
    body0, body1 = 0.75, 2.40           # the rumble between the start clunk and the thud
    body, rng = src[int(body0 * SR):int(body1 * SR)], np.random.default_rng(7)
    total = int(GATE_MOVE_S * SR)
    out = np.zeros(total + len(src))
    g = int(0.7 * SR); hop = g // 2
    win = np.sin(np.linspace(0, np.pi, g))      # sin^2 + cos^2 = 1: equal power
    last = -1
    for at in range(int(0.4 * SR), total - g + hop, hop):
        while True:
            k = int(rng.integers(0, len(body) - g))
            if last < 0 or abs(k - last) > 0.2 * SR: break
        last = k
        f = min(1.0, (at + g / 2) / total)
        out[at:at + g] += body[k:k + g] * win * (0.45 + 0.55 * 4 * f * (1 - f))   # speed of a smoothstep move
    def lay(piece, at, head, tail):
        p = piece.copy(); h, t = int(head * SR), int(tail * SR)
        p[:h] *= np.sin(np.linspace(0, np.pi / 2, h)); p[-t:] *= np.cos(np.linspace(0, np.pi / 2, t))
        out[at:at + len(p)] += p
    lay(src[:int(1.1 * SR)], 0, 0.0015, 0.7)
    thud = src[int(body1 * SR):]
    lay(thud, total - int(0.35 * SR), 0.35, 0.3)
    return fades(trim(out))


# file: (what makes it, loudness in dB)
SOUNDS = {
    'labyrinth_switch_press_01': (lambda: oneshot('door_laby_switch_simple_press_01'), -15),
    'labyrinth_water_gate_move_01': (lambda: water_gate('door_laby_watergate_open_01'), -18),
    'labyrinth_wheel_door_open_01': (lambda: oneshot('door_laby_glass_dissolve_open_01'), -15),
    'labyrinth_grate_door_move_01': (lambda: oneshot('door_laby_heavy_open_01'), -15),
    'geyser_spout_loop': (lambda: loop('geyser_continuous_01', 0.12, 4.12, 1.0), -19),
    'geyser_spout_end_01': (lambda: oneshot('geyser_end_01'), -18),
}
# only for the user to compare with
CHOICES = {
    'wheel_ornate': (lambda: oneshot('door_laby_ornate_open_01'), -15),
    'wheel_runes': (lambda: oneshot('door_laby_runes_open_01'), -15),
    'grate_lavagrate': (lambda: oneshot('door_laby_lavagrate_open_01'), -15),
    'grate_ornate': (lambda: oneshot('door_laby_ornate_open_01'), -15),
}

if __name__ == '__main__':
    todo = sys.argv[2:] or list(SOUNDS)
    for n in todo:
        make, db = {**SOUNDS, **CHOICES}[n]
        save(os.path.join(sys.argv[1], n + '.ogg'), loud(make(), db))
        print(n)
