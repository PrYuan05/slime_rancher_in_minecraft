"""Holes in SR2's buildings (2026-12-21): which of the walls SR2 built (the converter's watertight shell) are open in
the result, where, how big, and which step opened them.

Run: python -I sr2_hole_check.py <area>_grid.npz [<area>_stages.npz] [out dir] [java solid mask .npz]
  grid.npz   : sr2_area_model.py's output (grid, shell, nav, origin)
  stages.npz : SR2_STAGES=1's snapshots (raw, head, smooth, loose, net); says which step removed each hole's blocks
  java mask  : LabyrinthLayout's final blocks over the same box (solid = 1), from the layout's own dump, to check what
               the mod opens on top
Prints a summary and writes <out>/holes.json and <out>/holes_plan.png (top-down: holes red, by size).
A hole is a group (26-connected) of shell blocks left air. One in the 2 of headroom over a walkable floor is no hole when
the wall still closes beside it (a solid side neighbour off the floor).
"""
import sys, os, json
import numpy as np
from scipy import ndimage
from PIL import Image

gz = np.load(sys.argv[1])
st = np.load(sys.argv[2]) if len(sys.argv) > 2 and sys.argv[2] not in ('', '-') else None
out = sys.argv[3] if len(sys.argv) > 3 else os.path.dirname(sys.argv[1])
jm = np.load(sys.argv[4])['solid'] if len(sys.argv) > 4 else None
grid, shell, nav, org = gz['grid'], gz['shell'], gz['nav'], gz['origin']
final = grid != 0
if jm is not None:
    final = jm.astype(bool)
# headroom: the two blocks over a walkable floor
head = np.zeros_like(shell)
ix, iy, iz = np.nonzero(nav)
for dy in (1, 2):
    ok = iy + dy < grid.shape[1]
    head[ix[ok], iy[ok] + dy, iz[ok]] = True
missing = shell & ~final
# a building block taken for the headroom over a floor is no hole if the wall still closes beside it (a doorway's jamb,
# or the block moved a step off the floor): some side neighbour off the floor is solid
covered = np.zeros_like(missing)
for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
    nb = np.roll(np.roll(final & ~head, dx, 0), dz, 2)
    covered |= nb
# and one with no building over it (within 3, past the headroom) is the crust of a floor tile's bevel, not a wall
over = np.zeros_like(missing)
for k in (1, 2, 3):
    over[:, :-k, :] |= (shell & final & ~head)[:, k:, :]
holes = missing & ~(head & (covered | ~over))
lab, n = ndimage.label(holes, np.ones((3, 3, 3), bool))
sizes = np.bincount(lab.ravel())[1:] if n else np.array([], int)
steps = ['raw', 'head', 'smooth', 'loose', 'net']
cause = {}
if st is not None:
    prev = None
    for s in steps:
        g = st[s] != 0
        if prev is not None:
            cause[s] = prev & ~g
        prev = g
    cause['raw'] = shell & ~(st['raw'] != 0)
    if jm is not None:
        cause['java'] = (grid != 0) & ~final
objs = ndimage.find_objects(lab)
rows = []
for i, sl in enumerate(objs):
    m = lab[sl] == i + 1
    c = np.argwhere(m).mean(0) + [sl[0].start, sl[1].start, sl[2].start] + org
    why = {k: int((v[sl] & m).sum()) for k, v in cause.items() if (v[sl] & m).any()}
    rows.append({'size': int(m.sum()), 'at': [round(float(t)) for t in c],
                 'box': [int(sl[0].start + org[0]), int(sl[1].start + org[1]), int(sl[2].start + org[2]),
                         int(sl[0].stop - 1 + org[0]), int(sl[1].stop - 1 + org[1]), int(sl[2].stop - 1 + org[2])],
                 'removed_by': why})
rows.sort(key=lambda r: -r['size'])
by = {}
for r in rows:
    for k, v in r['removed_by'].items():
        by[k] = by.get(k, 0) + v
summary = {'shell': int(shell.sum()), 'open': int(missing.sum()), 'headroom': int((missing & head & (covered | ~over)).sum()),
           'holes_blocks': int(holes.sum()), 'holes': int(n), 'holes_4plus': int((sizes >= 4).sum()),
           'open_pct': round(100.0 * holes.sum() / max(1, shell.sum()), 3), 'removed_by': by}
print(json.dumps(summary, ensure_ascii=False))
for r in rows[:15]:
    print(r)
os.makedirs(out, exist_ok=True)
json.dump({'summary': summary, 'holes': rows[:500]}, open(os.path.join(out, 'holes.json'), 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
# plan: shell grey, holes red (darker = bigger column of holes)
top = shell.any(1)
hc = holes.sum(1)
img = np.full(top.shape + (3,), 245, np.uint8)
img[top] = (150, 150, 150)
img[hc > 0] = np.stack([np.full(int((hc > 0).sum()), 255), np.clip(200 - hc[hc > 0] * 40, 0, 200), np.clip(200 - hc[hc > 0] * 40, 0, 200)], 1)
im = Image.fromarray(np.transpose(img, (1, 0, 2))).resize((top.shape[0] * 3, top.shape[1] * 3), Image.NEAREST)
im.save(os.path.join(out, 'holes_plan.png'))
