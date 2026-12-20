"""Radiant Projector model without z-fighting, plus its 45-degree twin (2026-12-20).

The projector's base and lenses were stacked crossing boxes whose faces shared planes (flicker). Each element here
keeps only the part of its volume no earlier element already fills; the pieces' outer faces take the matching
sub-rectangle of the element's original UV, so the texture and look are unchanged (1 model unit = 1 px, cuts on whole
units). The diagonal model is every piece turned -45 degrees about the block's vertical centre line (north ->
north-east), no rescale, so its texel density stays 16.

    python -I docs/art_spec_v7/gadgets/split_radiant_projector.py        (from the project folder; idempotent)
"""
import json

MODELS = 'src/main/resources/assets/mcslime/models/block/'
SRC = MODELS + 'radiant_projector.json'

# per face: (u axis, u reversed, v axis, v reversed), the vanilla/Blockbench orientation
ORIENT = {'north': (0, True, 1, True), 'south': (0, False, 1, True), 'west': (2, False, 1, True),
          'east': (2, True, 1, True), 'up': (0, False, 2, False), 'down': (0, False, 2, True)}
PLANE = {'north': (2, 0), 'south': (2, 1), 'west': (0, 0), 'east': (0, 1), 'down': (1, 0), 'up': (1, 1)}


def overlaps(a, b):
    return all(min(a[1][i], b[1][i]) - max(a[0][i], b[0][i]) > 1e-9 for i in range(3))


def subtract(box, cut):
    """box minus cut, as up to six boxes (slabs along x, then y, then z)."""
    if not overlaps(box, cut):
        return [box]
    out, lo, hi = [], list(box[0]), list(box[1])
    for ax in range(3):
        if cut[0][ax] > lo[ax]:
            a, b = lo[:], hi[:]
            b[ax] = cut[0][ax]
            out.append((a, b))
            lo[ax] = cut[0][ax]
        if cut[1][ax] < hi[ax]:
            a, b = lo[:], hi[:]
            a[ax] = cut[1][ax]
            out.append((a, b))
            hi[ax] = cut[1][ax]
    return out


def sub_uv(el, face, piece):
    uax, urev, vax, vrev = ORIENT[face]
    u1, v1, u2, v2 = el['faces'][face]['uv']

    def span(ax, rev, a, b):
        f, t = el['from'][ax], el['to'][ax]
        ts = [((t - c) if rev else (c - f)) / (t - f) for c in (a, b)]
        return min(ts), max(ts)

    tu = span(uax, urev, piece[0][uax], piece[1][uax])
    tv = span(vax, vrev, piece[0][vax], piece[1][vax])
    r = lambda x: round(x, 6)
    return [r(u1 + (u2 - u1) * tu[0]), r(v1 + (v2 - v1) * tv[0]), r(u1 + (u2 - u1) * tu[1]), r(v1 + (v2 - v1) * tv[1])]


def split(elements):
    out, done = [], []
    for el in elements:
        box = (list(el['from']), list(el['to']))
        pieces = [box]
        for prev in done:
            pieces = [q for p in pieces for q in subtract(p, prev)]
        done.append(box)
        for p in pieces:
            if any(p[1][i] - p[0][i] < 1e-9 for i in range(3)):
                continue
            faces = {}
            for face, f in el['faces'].items():
                ax, side = PLANE[face]
                if abs(p[side][ax] - box[side][ax]) > 1e-9:
                    continue   # a cut inside the element: hidden against its other pieces or an earlier element
                faces[face] = dict(f, uv=sub_uv(el, face, p))
            if faces:
                out.append({'from': p[0], 'to': p[1], 'faces': faces})
    return out


def write(path, data, crlf):
    text = json.dumps(data, indent=2)
    if crlf:
        text = text.replace('\n', '\r\n')
    with open(path, 'w', encoding='utf-8', newline='') as f:
        f.write(text + ('\r\n' if crlf else '\n'))


def main():
    raw = open(SRC, encoding='utf-8', newline='').read()
    crlf = '\r\n' in raw
    model = json.loads(raw)
    model['elements'] = split(model['elements'])
    write(SRC, model, crlf)
    diag = dict(model, elements=[dict(e, rotation={'angle': -45, 'axis': 'y', 'origin': [8, 0, 8]}) for e in model['elements']])
    write(MODELS + 'radiant_projector_diagonal.json', diag, crlf)
    print(len(model['elements']), 'elements')


if __name__ == '__main__':
    main()
