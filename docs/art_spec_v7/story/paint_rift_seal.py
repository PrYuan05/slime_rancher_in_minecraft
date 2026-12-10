"""Paints the rift seal: the white light of the rift behind the Flutter Gordo (after SR2, where a glowing white,
portal-like streak splits the wall behind it).

ss_rift_seal_ctm.png is one 64x64 texture spread over 4x4 blocks (mcslime:position_tiled), so a wall of seal stones
shows one continuous pattern; it is seamless on the 64 px torus and animated (32 frames, a loop of ~5 s): wandering
threads of white light run up through pale blue-lavender glow, pulses flowing along them, the glow slowly rolling.
Its tile models (ctm/rift4_*) are lit full bright (light_emission 15).
Every spatial frequency is a whole number of cycles per 64 px and every time term a whole number of cycles per loop,
so both the tiling and the loop close exactly. ss_rift_seal.png (the item and the particle) is its top-left block.
Run: python -I docs/art_spec_v7/story/paint_rift_seal.py <textures/block dir>
"""
import math, sys, json, os
from PIL import Image

N, F, T = 64, 32, 3   # size, frames, ticks per frame
PAL = {'deep': (190, 196, 242), 'base': (206, 212, 248), 'mid': (220, 226, 252), 'hi': (232, 236, 254),
       'edge': (240, 242, 255), 'thread': (244, 245, 255), 'glow': (248, 248, 255), 'core': (252, 251, 255)}
TAU = 2 * math.pi

def pixel(u, v, t):
    # the threads: two per 64 px across, wandering unevenly as they run up, drifting upward over the loop
    w = (u + 0.11 * math.sin(TAU * (v + t)) + 0.07 * math.sin(TAU * (2 * v - u + 2 * t))
         + 0.045 * math.sin(TAU * (3 * v + 2 * u - t)))
    q = abs(math.sin(TAU * w))                   # 0 on a thread
    width = 0.17 + 0.09 * math.sin(TAU * (v - u + t))   # each thread swells and thins along its run
    vein = max(0.0, 1 - q / width)
    pulse = 0.5 + 0.5 * math.sin(TAU * (2 * v + 2 * t + u))   # glow flowing up along them
    lit = vein * (0.3 + 0.7 * pulse)
    if lit > 0.78: return 'core'
    if lit > 0.52: return 'glow'
    if lit > 0.27: return 'thread'
    if vein > 0.0 or q < width * 1.6: return 'edge'
    # the dark: slow rolling shades, with a fixed fine grain
    L = 0.22 * math.sin(TAU * (u + 2 * v - t)) + 0.18 * math.sin(TAU * (3 * u - v + t)) + 0.09 * math.sin(TAU * (5 * u + 3 * v))
    return 'hi' if L > 0.24 else 'mid' if L > -0.02 else 'base' if L > -0.26 else 'deep'

def frame(t):
    im = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            im.putpixel((x, y), PAL[pixel(x / N, y / N, t)] + (255,))
    return im

def main(out):
    frames = [frame(i / F) for i in range(F)]
    strip = Image.new('RGBA', (N, N * F))
    small = Image.new('RGBA', (16, 16 * F))
    for i, f in enumerate(frames):
        strip.paste(f, (0, i * N))
        small.paste(f.crop((0, 0, 16, 16)), (0, i * 16))
    meta = {'animation': {'frametime': T, 'interpolate': True}}
    for name, im in (('ss_rift_seal_ctm', strip), ('ss_rift_seal', small)):
        im.save(os.path.join(out, name + '.png'))
        with open(os.path.join(out, name + '.png.mcmeta'), 'w') as fh:
            json.dump(meta, fh, indent=2)

if __name__ == '__main__':
    main(sys.argv[1])
