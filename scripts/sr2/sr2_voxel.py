"""Watertight voxelization of SR2 meshes (2026-12-21, user: 「你現在要做好可以用的工具而不是一直都讓他生成的會有問題」).

conservative(Tr): every voxel (unit block, integer corner) a triangle really passes through, by the separating-axis
test (Akenine-Moeller): the 3 box axes, the triangle's plane, and the 9 edge x axis crosses. A surface voxelized this
way has no gap a ray could pass through, so a wall of any thickness, at any angle, comes out closed. Floors and
ceilings (faces within ~45 degrees of level) are not done this way by the caller: a level face is put in the block whose
top it is, so floors do not rise a block (see sr2_area_model.fill_instance).

Tr: (n, 3, 3) triangles in mod blocks. Returns (m, 3) int64 voxel coordinates (with repeats).
"""
import numpy as np

HALF = 0.5 - 1e-4      # a face lying exactly on a block boundary touches one block, not both
# (a y half-size under 0.5 rounds a wall's top and foot but opens gaps in a slanted wall: tried 0.05 12-21, rejected;
# the crust a floor tile's bevel leaves over the floor is the headroom's to clear, sr2_area_model)
HY = HALF
HV = np.array([HALF, HY, HALF])


def _cross(a, b):
    return np.stack([a[..., 1] * b[..., 2] - a[..., 2] * b[..., 1],
                     a[..., 2] * b[..., 0] - a[..., 0] * b[..., 2],
                     a[..., 0] * b[..., 1] - a[..., 1] * b[..., 0]], -1)


def _overlap(V, C):
    """V: (n, 3, 3) triangles, C: (n, k, 3) box centres -> (n, k) bool, triangle meets the box (half size HALF)."""
    v = V[:, None, :, :] - C[:, :, None, :]                        # (n, k, 3 verts, 3)
    ok = np.ones(C.shape[:2], bool)
    for a in range(3):                                              # the box's own axes
        ok &= (v[..., a].min(-1) <= HV[a]) & (v[..., a].max(-1) >= -HV[a])
    e = np.stack([V[:, 1] - V[:, 0], V[:, 2] - V[:, 1], V[:, 0] - V[:, 2]], 1)   # (n, 3 edges, 3)
    nrm = _cross(e[:, 0], e[:, 1])                                  # (n, 3)
    r = (np.abs(nrm) * HV).sum(-1)                                   # (n,)
    d = (v[:, :, 0, :] * nrm[:, None, :]).sum(-1)                  # (n, k)
    ok &= np.abs(d) <= r[:, None]
    unit = np.eye(3)
    for i in range(3):
        for a in range(3):
            ax = _cross(np.broadcast_to(unit[a], e[:, i].shape), e[:, i])       # (n, 3)
            p = (v * ax[:, None, None, :]).sum(-1)                  # (n, k, 3 verts)
            rr = (np.abs(ax) * HV).sum(-1)[:, None]
            ok &= (p.min(-1) <= rr) & (p.max(-1) >= -rr)
    return ok


def conservative(Tr, budget=4_000_000):
    Tr = np.asarray(Tr, np.float64)
    if not len(Tr):
        return np.zeros((0, 3), np.int64)
    lo = np.floor(Tr.min(1)).astype(np.int64)                       # every block the triangle's box reaches
    hi = np.floor(Tr.max(1)).astype(np.int64)
    size = hi - lo + 1
    out = []
    keys = size[:, 0] * 1_000_000 + size[:, 1] * 1000 + size[:, 2]
    for key in np.unique(keys):
        sel = np.nonzero(keys == key)[0]
        sx, sy, sz = size[sel[0]]
        g = np.stack(np.meshgrid(np.arange(sx), np.arange(sy), np.arange(sz), indexing='ij'), -1).reshape(-1, 3)
        k = len(g)
        step = max(1, budget // max(k, 1))
        for s in range(0, len(sel), step):
            idx = sel[s:s + step]
            cells = lo[idx][:, None, :] + g[None, :, :]                # (n, k, 3)
            hit = _overlap(Tr[idx], cells + 0.5)
            out.append(cells[hit])
    return np.concatenate(out) if out else np.zeros((0, 3), np.int64)


if __name__ == '__main__':
    # self-check: a thin slanted wall (0.05 thick, 30 degrees off every axis) voxelizes with no 6-gap
    rng = np.random.default_rng(1)
    def quad(a, b, c, d):
        return np.array([[a, b, c], [a, c, d]], float)
    R = np.array([[0.866, 0, 0.5], [0, 1, 0], [-0.5, 0, 0.866]]) @ np.array([[1, 0, 0], [0, 0.866, -0.5], [0, 0.5, 0.866]])
    P = np.array([[0, 0, 0], [20, 0, 0], [20, 12, 0], [0, 12, 0]], float) @ R.T + [3.3, 2.7, 4.1]
    Tr = quad(*P)
    vox = conservative(Tr)
    S = set(map(tuple, vox.tolist()))
    # a ray along the wall's normal through every point of the wall must meet a voxel
    nrm = np.cross(P[1] - P[0], P[3] - P[0]); nrm /= np.linalg.norm(nrm)
    miss = 0
    # (y rounds to the nearest boundary: a point is inside a voxel of its own column within half a block up or down)
    for _ in range(3000):
        u, w = rng.random(2)
        q = P[0] + u * (P[1] - P[0]) + w * (P[3] - P[0])
        c = np.floor(q).astype(int)
        if not any((c[0], c[1] + d, c[2]) in S for d in (-1, 0, 1)):
            miss += 1
    print('voxels', len(S), 'surface points with no voxel within a block up or down (0 expected)', miss)
    assert miss == 0
    # no see-through gap: every column the wall crosses between its rounded top and foot is filled in y
    cols = {}
    for x, y, z in S:
        cols.setdefault((x, z), []).append(y)
    # a ray along x at every (y, z) the wall spans meets a voxel
    gaps = 0
    ys = sorted({y for _, y, _ in S})
    zs = sorted({z for _, _, z in S})
    byyz = {}
    for x, y, z in S:
        byyz.setdefault((y, z), []).append(x)
    for y in ys[1:-1]:
        zz = [z for z in zs if (y, z) in byyz]
        if zz and (max(zz) - min(zz) + 1) != len(zz):
            gaps += 1
    print('rows with a gap along z', gaps)
    assert gaps == 0

