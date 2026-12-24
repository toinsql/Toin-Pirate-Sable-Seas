"""Sculpts the giants of the sea. Every piece of a body is a loft of rings ("tube"), painted in 3D and written as one
skinned mesh that the game uses both to draw and to collide, so the hitbox is the body itself.

Model space: +Z ahead, +Y up, +X to the left hand side of the animal. One unit is one block.
"""
import math, struct, os, sys, json, zlib
import numpy as np
from numba import njit, prange
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
OUT = os.path.join(ROOT, 'src/main/resources/assets/sableseas')

# AIR is only drawn: nothing stands on it or hits it.
BONE, TRANSLUCENT, WEAK, ARMOR, AIR = 1, 2, 4, 8, 16


# ------------------------------------------------------------------ noise
def _hash(ix, iy, iz, seed):
    n = (ix.astype(np.int64) * 374761393 + iy.astype(np.int64) * 668265263 + iz.astype(np.int64) * 2147483647 + seed * 144665) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffffff) / float(0xffffff)


def noise(p, freq=1.0, seed=0):
    """Smooth value noise in 0..1 over points shaped (..., 3)."""
    q = np.asarray(p, float) * freq
    i = np.floor(q)
    f = q - i
    f = f * f * (3 - 2 * f)
    i = i.astype(np.int64)
    r = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[..., 0] if dx else 1 - f[..., 0]) * (f[..., 1] if dy else 1 - f[..., 1]) * (f[..., 2] if dz else 1 - f[..., 2])
                r = r + w * _hash(i[..., 0] + dx, i[..., 1] + dy, i[..., 2] + dz, seed)
    return r


def fbm(p, freq=1.0, seed=0, octaves=4):
    r, a, t = 0, 1, 0
    for o in range(octaves):
        r = r + a * noise(p, freq * 2 ** o, seed + o * 17)
        t += a
        a *= .5
    return r / t


def cells(x, y, seed=0, jitter=.8):
    """Voronoi over a plane. Returns distance to the nearest seed, distance to the border and a random id per cell."""
    ix, iy = np.floor(x), np.floor(y)
    d1 = np.full(x.shape, 9.)
    d2 = np.full(x.shape, 9.)
    who = np.zeros(x.shape)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            cx, cy = ix + dx, iy + dy
            jx = _hash(cx, cy, cx * 0, seed)
            jy = _hash(cx, cy, cx * 0 + 1, seed)
            d = np.hypot(cx + .5 + (jx - .5) * jitter - x, cy + .5 + (jy - .5) * jitter - y)
            nearer = d < d1
            d2 = np.where(nearer, d1, np.minimum(d2, d))
            who = np.where(nearer, _hash(cx, cy, cx * 0 + 2, seed), who)
            d1 = np.where(nearer, d, d1)
    return d1, d2 - d1, who


def scales(l, a, size, seed=0, tall=1.0):
    """Overlapping fish scales. Returns 0 at the root..1 at the rim, a random id and the rim mask."""
    y = l / (size * tall)
    x = a / size
    best = np.full(l.shape, 9.)
    who = np.zeros(l.shape)
    row = np.floor(y)
    for dr in (1, 0, -1):
        r = row + dr
        off = np.where(np.mod(r, 2) == 0, 0, .5)
        c = np.floor(x + off)
        cx = c + .5 - off
        d = np.hypot((x - cx) * 1.05, (y - r) * .82)
        inside = (d < .62) & (best > 8)
        best = np.where(inside, d / .62, best)
        who = np.where(inside, _hash(c, r, r * 0, seed), who)
    best = np.minimum(best, 1)
    return best, who, best > .82


def mix(a, b, k):
    """Blends two colours (or colour images) by a mask."""
    k = np.clip(np.asarray(k, float), 0, 1)
    if k.ndim == 2:
        k = k[..., None]
    return np.asarray(a) * (1 - k) + np.asarray(b) * k


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def rgb(h):
    if isinstance(h, str):
        h = int(h.lstrip('#'), 16)
    return np.array([(h >> 16 & 255) / 255, (h >> 8 & 255) / 255, (h & 255) / 255])


def ramp(t, colors, steps=0, jitter=None):
    """Palette lookup. With steps the ramp is cut in flat shades, the way pixel art is painted."""
    t = np.clip(t, 0, 1)
    if steps:
        t = np.clip(np.floor(t * steps + (0 if jitter is None else jitter)), 0, steps - 1) / (steps - 1)
    c = np.array([rgb(x) for x in colors])
    x = t * (len(c) - 1)
    i = np.clip(np.floor(x).astype(int), 0, len(c) - 2)
    f = (x - i)[..., None]
    return c[i] * (1 - f) + c[i + 1] * f


# ------------------------------------------------------------------ occlusion
@njit(parallel=True, fastmath=True, cache=True)
def _occlude(points, normals, dirs, v0, e1, e2, reach):
    out = np.zeros(points.shape[0])
    for i in prange(points.shape[0]):
        hit = 0.
        total = 0.
        px, py, pz = points[i, 0] + normals[i, 0] * .06, points[i, 1] + normals[i, 1] * .06, points[i, 2] + normals[i, 2] * .06
        for k in range(dirs.shape[0]):
            dx, dy, dz = dirs[k, 0], dirs[k, 1], dirs[k, 2]
            c = dx * normals[i, 0] + dy * normals[i, 1] + dz * normals[i, 2]
            if c <= .05:
                continue
            total += c
            near = reach
            for t in range(v0.shape[0]):
                hx = dy * e2[t, 2] - dz * e2[t, 1]
                hy = dz * e2[t, 0] - dx * e2[t, 2]
                hz = dx * e2[t, 1] - dy * e2[t, 0]
                det = e1[t, 0] * hx + e1[t, 1] * hy + e1[t, 2] * hz
                if -1e-9 < det < 1e-9:
                    continue
                inv = 1 / det
                sx, sy, sz = px - v0[t, 0], py - v0[t, 1], pz - v0[t, 2]
                u = (sx * hx + sy * hy + sz * hz) * inv
                if u < 0 or u > 1:
                    continue
                qx = sy * e1[t, 2] - sz * e1[t, 1]
                qy = sz * e1[t, 0] - sx * e1[t, 2]
                qz = sx * e1[t, 1] - sy * e1[t, 0]
                v = (dx * qx + dy * qy + dz * qz) * inv
                if v < 0 or u + v > 1:
                    continue
                d = (e2[t, 0] * qx + e2[t, 1] * qy + e2[t, 2] * qz) * inv
                if 1e-4 < d < near:
                    near = d
            if near < reach:
                hit += c * (1 - near / reach)
        out[i] = 1 - hit / max(total, 1e-6)
    return out


def _sphere(n):
    i = np.arange(n) + .5
    phi = np.arccos(1 - 2 * i / n)
    th = math.pi * (1 + 5 ** .5) * i
    return np.stack([np.cos(th) * np.sin(phi), np.cos(phi), np.sin(th) * np.sin(phi)], 1)


# ------------------------------------------------------------------ profiles
def ellipse(rx, up, down=None, n=12, power=2.0, turn=0.0):
    """Cross-section, first point on top and then towards +X. Up and down can differ; power above 2 squares it off."""
    down = up if down is None else down
    a = np.arange(n) / n * 2 * math.pi + turn
    s, c = np.sin(a), np.cos(a)
    x = np.sign(s) * np.abs(s) ** (2 / power) * rx
    y = np.sign(c) * np.abs(c) ** (2 / power)
    return np.stack([x, np.where(y > 0, y * up, y * down)], 1)


def poly(points):
    return np.array(points, float)


class Ring:
    def __init__(self, c, profile, bone, up=(0, 1, 0), t=None, bone2=None, w=1.0):
        self.c, self.profile, self.bone, self.up, self.t, self.bone2, self.w = np.array(c, float), np.asarray(profile, float), bone, np.array(up, float), t, bone2, w


class Skin:
    """What a painter sees: one patch of the texture, texel by texel."""
    pass


class Beast:
    def __init__(self, name, density=8, atlas=1024, glow=True, ao=1.0, reach=9.0):
        self.name, self.density, self.atlas, self.ao, self.reach = name, density, atlas, ao, reach
        self.bones, self.index = [], {}
        self.hunks, self.verts, self.quads, self.hidden = [], [], [], []
        self.patches = []
        self.shared = {}
        self.cuts = 0
        self.flesh = None

    def bone(self, name, parent, pos):
        self.index[name] = len(self.bones)
        self.bones.append((name, self.index[parent] if parent is not None else -1, tuple(float(x) for x in pos)))
        return name

    def at(self, name):
        return np.array(self.bones[self.index[name]][2])

    def cut(self):
        self.cuts += 1
        return self.cuts - 1

    # ---- the only primitive
    def tube(self, part, rings, paint, cut=None, flags=0, share=None, ends=(True, True), density=None, split=1, mirror=False, ribs=None,
             hard=False, closed=True):
        """Lofts the rings. Each stretch between two rings is one convex hunk. cut: a number, or a list with one per stretch."""
        d = density or self.density
        n = len(rings[0].profile)
        m = len(rings)
        grid = np.zeros((m, n, 3))
        for i, r in enumerate(rings):
            t = r.t
            if t is None:
                a, b = rings[max(0, i - 1)].c, rings[min(m - 1, i + 1)].c
                t = b - a
            t = np.asarray(t, float)
            t = t / max(np.linalg.norm(t), 1e-9)
            up = r.up - t * np.dot(r.up, t)
            if np.linalg.norm(up) < 1e-6:
                up = np.array([0, 0, 1.]) - t * t[2]
            up /= np.linalg.norm(up)
            side = np.cross(up, t)
            grid[i] = r.c + r.profile[:, :1] * side + r.profile[:, 1:] * up
        key = share
        if key is not None and key in self.shared:
            patch = self.shared[key]
        else:
            patch = self._patch(grid, rings, d, paint, part, mirror)
            if key is not None:
                self.shared[key] = patch
        base = len(self.verts)
        for i, r in enumerate(rings):
            b0 = self.index[r.bone]
            b1 = self.index[r.bone2] if r.bone2 else b0
            for k in range(n):
                self.verts.append((grid[i, k], b0, b1, r.w))
        centers = []
        for i, r in enumerate(rings):
            centers.append(len(self.verts))
            self.verts.append((grid[i].mean(0), self.index[r.bone], self.index[r.bone2] if r.bone2 else self.index[r.bone], r.w))
        flip = self._inward(grid)
        first = len(self.hunks)
        for i in range(m - 1):
            c = cut[i] if isinstance(cut, (list, tuple, np.ndarray)) else (cut if cut is not None else -1)
            quads, hidden = [], []
            for k in range(n):
                k2 = (k + 1) % n
                q = [(base + i * n + k, k, i), (base + i * n + k2, k + 1, i), (base + (i + 1) * n + k2, k + 1, i + 1), (base + (i + 1) * n + k, k, i + 1)]
                if flip:
                    q = q[::-1]
                quads.append((q, patch))
            for end, ring in ((0, i), (1, i + 1)):
                outer = (end == 0 and i == 0 and ends[0]) or (end == 1 and i == m - 2 and ends[1])
                span = np.abs(grid[ring] - grid[ring].mean(0)).max()
                if span < 1e-4:
                    continue
                for k in range(0, n, 2):
                    k2, k3 = (k + 1) % n, (k + 2) % n
                    q = [(centers[ring], None, ring), (base + ring * n + k, k, ring), (base + ring * n + k2, k + 1, ring), (base + ring * n + k3, k + 2, ring)]
                    v = [self.verts[x[0]][0] for x in q]
                    if np.dot(np.cross(v[2] - v[0], v[3] - v[1]), grid[ring].mean(0) - grid[i + 1 - end].mean(0)) < 0:
                        q = q[::-1]
                    (quads if outer else hidden).append((q, patch if outer else 'flesh'))
            hunk = dict(part=part, flags=flags, cut=c, verts=list(range(base + i * n, base + (i + 2) * n)) + [centers[i], centers[i + 1]], quads=quads, hidden=hidden, hard=hard,
                        grid=(grid[i], grid[i + 1]), rings=(rings[i], rings[i + 1]))
            self.hunks.append(hunk)
        if ribs:
            for i in range(m - 1):
                self._ribs(self.hunks[first + i], ribs)
        return self.hunks[first:]

    def ball(self, part, c, r, bone, paint, to=(0, 0, 1), n=10, m=7, cut=None, share=None, density=None, flags=0, up=(0, 1, 0)):
        """A ball whose last ring is the pole that points along "to"."""
        to = np.array(to, float) / np.linalg.norm(to)
        rs = []
        for i in range(m):
            q = -math.cos(math.pi * i / (m - 1))
            k = math.sqrt(max(0, 1 - q * q)) * r
            rs.append(Ring(np.array(c, float) + to * q * r, ellipse(k, k, n=n), bone, t=to, up=up))
        return self.tube(part, rs, paint, cut=cut, share=share, density=density, flags=flags)

    def spike(self, part, a, b, r, bone, paint, n=6, cut=None, share=None, bend=(0, 0, 0), density=None, flat=1.0, up=(0, 1, 0), flags=0, steps=3, tip=0.0, bone2=None, w=1.0):
        """Tooth, horn, thorn: a cone from a to b that may lean along the way."""
        a, b, bend = np.array(a, float), np.array(b, float), np.array(bend, float)
        rs = []
        for i in range(steps + 1):
            q = i / steps
            k = r * ((1 - q) ** .8) + tip
            rs.append(Ring(a + (b - a) * q + bend * math.sin(math.pi * q), ellipse(k, k * flat, n=n), bone, up=up, bone2=bone2, w=w))
        return self.tube(part, rs, paint, cut=cut, share=share, density=density, flags=flags)

    @staticmethod
    def _inward(grid):
        a, b = grid[0], grid[1]
        k = int(np.argmax(np.linalg.norm(b - b.mean(0), axis=1)))
        n = grid.shape[1]
        e1, e2 = b[(k + 1) % n] - b[k - 1], b[k] - a[k]
        if np.linalg.norm(e2) < 1e-6:
            e2 = b.mean(0) - a.mean(0)
        nrm = np.cross(e1, e2)
        # Quads run k, k+1, next ring: outward when (p1-p0)x(p3-p0) points away from the axis.
        return np.dot(nrm, b[k] - (a.mean(0) + b.mean(0)) / 2) < 0

    def _patch(self, grid, rings, d, paint, part, mirror):
        m, n, _ = grid.shape
        around = np.linalg.norm(np.roll(grid, -1, 1) - grid, axis=2).sum(1).max()
        kx = max(1, int(round(around * d / n)))
        along = [np.linalg.norm(grid[i + 1] - grid[i], axis=1).mean() for i in range(m - 1)]
        ky = [max(1, int(round(x * d))) for x in along]
        w, h = kx * n, sum(ky)
        p = dict(grid=grid, w=w, h=h, kx=kx, ky=ky, paint=paint, part=part, d=d, mirror=mirror, along=along, around=around, x=0, y=0)
        self.patches.append(p)
        return p

    def _ribs(self, hunk, spec):
        """A vertebra and a pair of ribs inside one stretch, seen once the meat is off."""
        a, b = hunk['grid']
        ra, rb = hunk['rings']
        n = len(a)
        c0, c1 = a.mean(0), b.mean(0)
        thick = spec.get('thick', .5)
        size = max(np.abs(a - c0).max(), np.abs(b - c1).max())
        if size < 1e-3:
            return
        t = max(.12, thick * size * .16)
        top0, top1 = a[0], b[0]
        spine0, spine1 = c0 + (top0 - c0) * .55, c1 + (top1 - c1) * .55
        L = np.linalg.norm(spine1 - spine0)
        if L < 1e-3:
            return
        ax = (spine1 - spine0) / L
        up = (top0 - c0)
        if np.linalg.norm(up) < 1e-6:
            up = np.array([0, 1., 0])
        up = up / np.linalg.norm(up)
        box = lambda s, u: np.array([[-s, u], [s, u], [s, -u], [-s, -u]], float)[[1, 2, 3, 0]]
        r0 = lambda c, s, u, r: Ring(c, box(s, u), r.bone, up=up, t=ax, bone2=r.bone2, w=r.w)
        self.tube('bone', [r0(spine0 + ax * L * .08, t, t, ra), r0(spine0 + ax * L * .5, t * 1.5, t * 1.7, ra), r0(spine0 + ax * L * .92, t, t, rb)], paint_bone, cut=hunk['cut'], flags=BONE, share='bone', density=4)
        if spec.get('ribs', True) and size > .6:
            mid = (a + b) / 2
            cm = mid.mean(0)
            reach = spec.get('reach', .72)
            for side in (1, -1):
                idx = [0, max(1, n // 6), n // 4, int(n * .25 + n * reach * .25)]
                pts = []
                for q in idx:
                    k = (side * q) % n
                    pts.append(cm + (mid[k] - cm) * .84)
                rs = []
                for j, q in enumerate(pts):
                    g = t * (.62 - .1 * j)
                    tt = pts[min(j + 1, 3)] - pts[max(j - 1, 0)]
                    rs.append(Ring(q, box(g * 1.5, g), ra.bone if ra.w >= .5 else rb.bone, up=(q - cm) if np.linalg.norm(q - cm) > 1e-6 else up, t=tt, bone2=rb.bone, w=.5))
                self.tube('bone', rs, paint_bone, cut=hunk['cut'], flags=BONE, share='rib', density=4)

    # ---- texture
    def _layout(self):
        flesh = dict(w=32, h=32, x=0, y=0, flesh=True)
        items = sorted(self.patches, key=lambda p: -p['h']) + [flesh]
        self.fleshpatch = flesh
        W = self.atlas
        x = y = 1
        row = 0
        for p in items:
            if p['w'] + 2 > W:
                raise SystemExit(f"{self.name}: patch {p['part']} is {p['w']} wide, the atlas {W}")
            if x + p['w'] + 1 > W:
                x, y, row = 1, y + row + 2, 0
            p['x'], p['y'] = x, y
            x += p['w'] + 2
            row = max(row, p['h'])
        H = 64
        while H < y + row + 1:
            H *= 2
        self.W, self.H = W, H

    def _shade(self):
        """Occlusion per vertex of every patch grid, against the whole body."""
        tris = []
        P = np.array([v[0] for v in self.verts])
        for h in self.hunks:
            if h['flags'] & BONE:
                continue
            for q, _ in h['quads']:
                v = [P[c[0]] for c in q]
                tris.append((v[0], v[1], v[2]))
                tris.append((v[0], v[2], v[3]))
        T = np.array(tris)
        e1, e2 = T[:, 1] - T[:, 0], T[:, 2] - T[:, 0]
        good = np.linalg.norm(np.cross(e1, e2), axis=1) > 1e-7
        T, e1, e2 = T[good], e1[good], e2[good]
        dirs = _sphere(96)
        for p in self.patches:
            g = p['grid']
            m, n, _ = g.shape
            nr = self._normals(g)
            p['nr'] = nr
            if p['part'] == 'bone' or not self.ao:
                p['occ'] = np.ones((m, n))
                continue
            occ = _occlude(g.reshape(-1, 3).copy(), nr.reshape(-1, 3).copy(), dirs, T[:, 0].copy(), e1.copy(), e2.copy(), self.reach)
            p['occ'] = occ.reshape(m, n)

    def _normals(self, g):
        m, n, _ = g.shape
        du = np.roll(g, -1, 1) - np.roll(g, 1, 1)
        dv = np.zeros_like(g)
        dv[1:-1] = g[2:] - g[:-2]
        dv[0], dv[-1] = g[1] - g[0], g[-1] - g[-2]
        # A ring closed to a point borrows the direction of its neighbour.
        for i in (0, m - 1):
            if np.abs(g[i] - g[i].mean(0)).max() < 1e-4:
                du[i] = du[1 if i == 0 else m - 2]
        nr = np.cross(du, dv)
        if self._inward(g):
            nr = -nr
        l = np.linalg.norm(nr, axis=2, keepdims=True)
        return nr / np.maximum(l, 1e-9)

    def texture(self):
        self._layout()
        self._shade()
        tex = np.zeros((self.H, self.W, 4))
        glow = np.zeros((self.H, self.W, 3))
        for p in self.patches:
            g, n = p['grid'], p['grid'].shape[1]
            m = g.shape[0]
            u = (np.arange(p['w']) + .5) / p['kx']
            v = np.concatenate([(np.arange(k) + .5) / k + i for i, k in enumerate(p['ky'])])
            iu, iv = np.floor(u).astype(int), np.floor(v).astype(int)
            fu, fv = u - iu, v - iv
            def lerp(f):
                a = f[iv][:, iu % n] * (1 - fu)[None, :, None] + f[iv][:, (iu + 1) % n] * fu[None, :, None]
                b = f[iv + 1][:, iu % n] * (1 - fu)[None, :, None] + f[iv + 1][:, (iu + 1) % n] * fu[None, :, None]
                return a * (1 - fv)[:, None, None] + b * fv[:, None, None]
            k = Skin()
            k.p = lerp(g)
            nr = lerp(p['nr'])
            k.n = nr / np.maximum(np.linalg.norm(nr, axis=2, keepdims=True), 1e-9)
            k.ao = lerp(p['occ'][..., None])[..., 0]
            k.s = np.broadcast_to((v / (m - 1))[:, None], k.ao.shape).copy()
            k.a = np.broadcast_to((u / n)[None], k.ao.shape).copy()
            run = np.concatenate([[0], np.cumsum(p['along'])])
            k.l = np.broadcast_to(np.interp(v, np.arange(m), run)[:, None], k.ao.shape).copy()
            k.L = run[-1]
            k.arc = k.a * p['around']
            k.around = p['around']
            k.d = p['d']
            k.ring = np.broadcast_to(v[:, None], k.ao.shape).copy()
            k.h, k.w = p['h'], p['w']
            k.px = np.broadcast_to(np.arange(p['w'])[None], k.ao.shape)
            k.py = np.broadcast_to(np.arange(p['h'])[:, None], k.ao.shape)
            k.r = np.random.default_rng(zlib.crc32(p['part'].encode()) % 9999 + 7).random(k.ao.shape)
            out = p['paint'](k)
            c = out[0] if isinstance(out, tuple) else out
            e = out[1] if isinstance(out, tuple) and len(out) > 1 else None
            al = out[2] if isinstance(out, tuple) and len(out) > 2 else None
            shade = 1 - self.ao * (1 - np.clip(k.ao, 0, 1)) * .75
            c = np.clip(c, 0, 1) * np.array([1, 1, 1]) * (shade[..., None] ** np.array([1.12, 1.0, .9]))
            y, x = p['y'], p['x']
            block = np.concatenate([np.clip(c, 0, 1), (np.ones(k.ao.shape) if al is None else np.clip(al, 0, 1))[..., None]], 2)
            self._blit(tex, block, x, y)
            if e is not None:
                block[..., :3] *= 1 - .62 * np.clip(e, 0, 1).max(2, keepdims=True)
                self._blit(tex, block, x, y)
                self._blit(glow, np.clip(e, 0, 1), x, y)
        f = self.fleshpatch
        self._blit(tex, paint_flesh(32), f['x'], f['y'])
        q = (np.clip(tex, 0, 1) * 255 + .5).astype(np.uint8)
        os.makedirs(OUT + '/textures/giants', exist_ok=True)
        Image.fromarray(q, 'RGBA').save(f'{OUT}/textures/giants/{self.name}.png', optimize=True)
        Image.fromarray((np.clip(glow, 0, 1) * 255 + .5).astype(np.uint8), 'RGB').save(f'{OUT}/textures/giants/{self.name}_glow.png', optimize=True)
        self.tex, self.glowtex = q, glow

    @staticmethod
    def _blit(dst, src, x, y):
        h, w = src.shape[:2]
        pad = np.pad(src, ((1, 1), (1, 1), (0, 0)), 'edge')
        dst[y - 1:y + h + 1, x - 1:x + w + 1] = pad

    # ---- file
    def write(self):
        P = np.array([v[0] for v in self.verts])
        smoothn = {}
        for h in self.hunks:
            for q, _ in h['quads']:
                v = [P[c[0]] for c in q]
                nrm = np.cross(v[2] - v[0], v[3] - v[1])
                for c in q:
                    smoothn.setdefault(c[0], []).append(nrm)
        def corner(c, face):
            ns = smoothn.get(c[0])
            if ns is None:
                return face
            keep = sum((x for x in ns if np.dot(x, face) > .45 * np.linalg.norm(x) * np.linalg.norm(face)), np.zeros(3))
            l = np.linalg.norm(keep)
            return keep / l if l > 1e-9 else face
        run = {id(p): np.concatenate([[0], np.cumsum(p['ky'])]) for p in self.patches}
        def uv(c, patch):
            if patch == 'flesh':
                f = self.fleshpatch
                return None
            k, r = c[1], c[2]
            return ((patch['x'] + k * patch['kx']) / self.W, (patch['y'] + run[id(patch)][r]) / self.H)
        path = f'{OUT}/giants/{self.name}.body'
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'wb') as f:
            w = lambda fmt, *a: f.write(struct.pack('>' + fmt, *a))
            def s(t):
                b = t.encode()
                w('H', len(b)); f.write(b)
            w('i', 0x47494131)
            w('H', len(self.bones))
            for name, parent, pos in self.bones:
                s(name); w('h', parent); w('fff', *pos)
            w('i', len(self.verts))
            for p, b0, b1, we in self.verts:
                w('fff', *p); w('hh', b0, b1); w('B', int(round(we * 255)))
            w('H', self.cuts)
            w('H', len(self.hunks))
            for h in self.hunks:
                s(h['part']); w('B', h['flags']); w('h', h['cut'])
                w('H', len(h['verts']))
                for v in h['verts']:
                    w('i', v)
                for group in (h['quads'], h['hidden']):
                    w('H', len(group))
                    for q, patch in group:
                        v = [P[c[0]] for c in q]
                        face = np.cross(v[2] - v[0], v[3] - v[1])
                        l = np.linalg.norm(face)
                        face = face / l if l > 1e-9 else np.array([0, 1., 0])
                        mid = None
                        for c in q:
                            if patch == 'flesh':
                                fl = self.fleshpatch
                                ring = [x for x in q if x[1] is not None]
                                if c[1] is None:
                                    t = (.5, .5)
                                else:
                                    n = len(h['grid'][0])
                                    a = c[1] / n * 2 * math.pi
                                    t = (.5 + .48 * math.sin(a), .5 - .48 * math.cos(a))
                                uvc = ((fl['x'] + t[0] * 32) / self.W, (fl['y'] + t[1] * 32) / self.H)
                            elif c[1] is None:
                                ks = [x[1] for x in q if x[1] is not None]
                                uvc = uv((0, sum(ks) / len(ks), c[2]), patch)
                            else:
                                uvc = uv(c, patch)
                            nn = face if h['hard'] or patch == 'flesh' else corner(c, face)
                            w('i', c[0]); w('ff', *uvc)
                            w('bbb', *[int(np.clip(round(x * 127), -127, 127)) for x in nn])
        self.path = path
        alive = [h for h in self.hunks if not h['flags'] & BONE]
        nq = sum(len(h['quads']) for h in alive)
        lo, hi = P.min(0), P.max(0)
        print(f"{self.name}: {len(self.bones)} ossos, {len(alive)} pedaços, {nq} faces, {self.cuts} cortes, textura {self.W}x{self.H}, tamanho {hi[0]-lo[0]:.0f} x {hi[1]-lo[1]:.0f} x {hi[2]-lo[2]:.0f}")

    def build(self):
        self.texture()
        self.write()
        return self


# ------------------------------------------------------------------ shared materials
def paint_bone(k):
    t = .62 + .5 * (fbm(k.p, 1.3, 3) - .5) + .25 * (k.r - .5)
    c = ramp(t, ['#6e5f46', '#a8966f', '#d8cba4', '#efe6c8'], 6)
    crack = np.abs(noise(k.p * np.array([1, 1, .3]), 3.1, 9) - .5) < .035
    return mix(c, rgb('#7d6b4c'), crack * .8)


def paint_flesh(n):
    y, x = np.mgrid[0:n, 0:n]
    q = np.stack([(x + .5) / n * 2 - 1, (y + .5) / n * 2 - 1, np.zeros((n, n))], 2)
    r = np.hypot(q[..., 0], q[..., 1])
    j = np.random.default_rng(5).random((n, n))
    meat = ramp(.5 + .7 * (fbm(q, 5, 1) - .5) + .2 * (j - .5), ['#5a1420', '#8e2430', '#b83c42', '#d4635c'], 5)
    a = np.arctan2(q[..., 1], q[..., 0])
    grain = (np.sin(a * 14 + r * 9) > .72) & (r > .25)
    meat = mix(meat, rgb('#e08a7c'), grain * .55)
    fat = ramp(.5 + .5 * (j - .5), ['#d9b49a', '#efd6bd', '#f8e8d4'], 3)
    c = mix(meat, fat, r > .8)
    c = mix(c, rgb('#e8ddbc'), r < .2)
    c = mix(c, rgb('#7e2a30'), (r > .2) & (r < .27))
    return np.concatenate([c, np.ones((n, n, 1))], 2)


def eye(iris, pupil='#050608', slit=False, glow=.6, rings=3):
    """Painter for a ball whose pole looks out: s runs from the back to the front."""
    iris_c = rgb(iris)
    def paint(k):
        r = (1 - k.s) * 1.25
        a = k.a * 2 * math.pi
        base = mix(rgb('#e8e2cf'), rgb('#8a7f6d'), smooth(.55, .9, r))
        lum = .75 + .5 * (k.r - .5) + .35 * np.cos(a * 9 + 3 * np.sin(a * 4)) * .5
        c = mix(base, iris_c * lum[..., None], r < .55)
        c = mix(c, iris_c * .35, (r > .49) & (r < .56))
        p = (np.abs(np.sin(a)) * r < .09) & (r < .46) if slit else r < .24
        c = mix(c, rgb(pupil), p)
        e = np.where(((r < .5) & ~p)[..., None], c * glow, 0)
        return c, e
    return paint


# ------------------------------------------------------------------ bodies along a spine
def along(keys, zs, joints, n=14, axis='z'):
    """Rings of a body along Z. keys: (z, y, half width, up, down, power), joints: (bone, z) from the front to the back."""
    from scipy.interpolate import PchipInterpolator
    k = np.array(sorted(keys), float)
    f = [PchipInterpolator(k[:, 0], k[:, i]) for i in range(1, 6)]
    zs = sorted(zs, reverse=True)
    out = []
    for z in zs:
        y, rx, up, dn, pw = [float(g(z)) for g in f]
        b, b2, w = joint(joints, z)
        out.append(Ring((0, y, z), ellipse(max(rx, 0), max(up, 0), max(dn, 0), n=n, power=pw), b, t=None, bone2=b2, w=w))
    return out


def joint(joints, z):
    """Which two bones hold a point of the spine. A bone reaches from its own joint to the next one, towards the tail."""
    js = sorted(joints, key=lambda j: -j[1])
    if z >= js[0][1]:
        return js[0][0], js[0][0], 1.0
    for i, (name, at) in enumerate(js):
        end = js[i + 1][1] if i + 1 < len(js) else None
        if end is None:
            t = min((at - z) / max(js[i - 1][1] - at, 1e-6), 1.0) if i else 1
            if t < .5 and i:
                return name, js[i - 1][0], .5 + t
            return name, name, 1.0
        if z >= end:
            t = (at - z) / (at - end)
            if t < .5:
                return (name, js[i - 1][0], .5 + t) if i else (name, name, 1.0)
            return name, js[i + 1][0], 1.5 - t
    return js[-1][0], js[-1][0], 1.0


def blade(points, chords, thick, bone_of, up=(0, 1, 0), n=8, lead=None):
    """Fin, flipper, wing: a flattened tube through points. chords: half widths, thick: half heights."""
    rs = []
    for i, p in enumerate(points):
        b = bone_of(i) if callable(bone_of) else (bone_of, None, 1.0)
        rs.append(Ring(p, ellipse(chords[i], thick[i], n=n), b[0], up=up, bone2=b[1], w=b[2]))
    return rs


def barnacles(k, amount=.5, size=.55, seed=3, where=1.0):
    """Mask, shade and pit of clustered barnacles."""
    d, e, who = cells(k.l / size, k.arc / size, seed)
    patch = smooth(1 - amount * .55, 1 - amount * .55 + .08, fbm(k.p, .19, seed + 5, 2) + .22 * where)
    on = (d < .42) & (who < patch * 1.1) & (patch > .02)
    return on, 1 - d / .42, d < .13


def marks(k, size, seed, density=.2, stretch=1.0):
    """Long scratches: scars of older fights."""
    a = np.arctan2(1, stretch)
    u = (k.l * np.cos(a) + k.arc * np.sin(a)) / size
    v = (-k.l * np.sin(a) + k.arc * np.cos(a)) / (size * .16)
    i, j = np.floor(u), np.floor(v)
    r = _hash(i, j, i * 0, seed)
    fu, fv = u - i, v - j
    return (r < density) & (np.abs(fv - .5 - .25 * np.sin(fu * 3 + r * 9)) < .16 * np.sin(np.pi * fu))
