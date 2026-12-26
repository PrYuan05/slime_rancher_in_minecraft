"""Glass with a round edge that shows no steps: every cell the round goes through is cut in strips of 2 px, upright where the round lies flat and level
where it stands, so that no strip's end is more than about 2 px off. A ring in front hides that. The same way as pane_over in ww_lower_c_70.py (PR 364).

    cut(wide, high, (cu, cv), r, inside=True)    the glass inside a round window
    cut(wide, high, (cu, cv), r, inside=False)   the glass around an arch or a gate: only what is outside the round

wide, high: cells. cu, cv, r: px (16 to a cell). It gives {(cell u, cell v): [(u0, v0, u1, v1), ...]}, px inside the cell, 0 to 16; whole numbers, nothing
overlaps, and all of one window lie in one plane. Each rectangle is one element of a model, 1 px thick, with one tone of glass (uv of 1 px) on both faces."""
import math


def cut(wide, high, c, r, inside=True, step=2):
    out = {}
    half = lambda d: math.sqrt(max(0, r * r - d * d))
    clip = lambda x: min(16, max(0, int(round(x))))
    for i in range(wide):
        for j in range(high):
            u, v = i * 16 - c[0], j * 16 - c[1]                              # the cell's corner, seen from the middle of the round
            near = math.hypot(max(u, 0, -u - 16), max(v, 0, -v - 16)); far = math.hypot(max(abs(u), abs(u + 16)), max(abs(v), abs(v + 16)))
            if far <= r or near >= r:
                if inside == (far <= r):
                    out[i, j] = [(0, 0, 16, 16)]
                continue
            flat = abs(v + 8) >= abs(u + 8); a, b = (u, v) if flat else (v, u)       # the strips stand along b
            got = []
            for s in range(0, 16, step):
                h = half(a + s + step / 2); lo, hi = clip(-h - b), clip(h - b)
                for p, q in ([(lo, hi)] if inside else [(0, lo), (hi, 16)]):
                    if q > p:
                        got.append((s, p, s + step, q) if flat else (p, s, q, s + step))
            if got:
                out[i, j] = got
    return out
