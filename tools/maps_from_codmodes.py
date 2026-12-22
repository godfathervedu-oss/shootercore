#!/usr/bin/env python3
"""Regenerates modes/src/main/resources/shooterhub_maps/<Map>.json from the author's CodModes data.
Needs: SHOOTER_MAPS.zip extracted so that  cm/maps/multiplayer/<Folder>/{shooter_map.json,codmodes_maps/*}  (small files)
and mp/maps/multiplayer/<Folder>/region/*.mca (to validate every point against the real blocks), plus tools/maps_win.py (region helpers).
pip install nbt anvil-parser2.   The .nbt files are UNCOMPRESSED: nbt.nbt.NBTFile(buffer=io.BytesIO(bytes)).
Keys: Pos1X/Y/Z Pos2X/Y/Z (bounds) RedX/Y/Z RedYaw RedRadiusX BlueX.. FFASpawns[{Pos{X,Y,Z},Yaw}] CaptureA/B/C X Y Z Radius.
Output: startRed/startBlue (6 pts around the base), red/blue pools (FFA spawns split by nearest base + base pts), ffa, hills (captures), sites (A and C), border incl. Y."""
import nbt, io, json, glob, math, os, anvil, win
AIR = ('air', 'cave_air', 'void_air')
BADF = ('leaves', 'water', 'lava', 'fence', 'wall', 'door', 'pane', 'bars', 'vine', 'cactus', 'fire', 'ice', 'glass', 'stairs', 'slab', 'carpet',
        'rail', 'sign', 'torch', 'banner', 'chain', 'ladder', 'scaffold', 'bed', 'lantern', 'barrier', 'light', 'plant', 'flower', 'fern', 'pot', 'snow', 'air')
cache = {}

def block(path, x, y, z):
    cx, cz = x // 16, z // 16; k = (path, cx, cz)
    if k not in cache:
        reg = win.region(path, cx // 32, cz // 32); ch = None
        try:
            if reg is not None and reg.chunk_location(cx % 32, cz % 32)[0]: ch = anvil.Chunk.from_region(reg, cx % 32, cz % 32)
        except Exception: pass
        cache[k] = ch
    ch = cache[k]
    if ch is None: return 'void'
    try: return ch.get_block(x % 16, y, z % 16).id
    except Exception: return 'void'

def standable(path, x, y, z):
    f = block(path, x, y - 1, z)
    return f != 'void' and not any(b in f for b in BADF) and block(path, x, y, z) in AIR and block(path, x, y + 1, z) in AIR

def fixy(path, x, y, z):
    for dy in (0, 1, -1, 2, -2, 3, -3):
        if standable(path, x, y + dy, z): return y + dy
    return None

def v(n, k, d=0): return n[k].value if k in n else d

for mf in sorted(glob.glob('cm/maps/multiplayer/*/shooter_map.json')):
    folder = mf.split('/')[3]; name = json.load(open(mf))['name']
    n = nbt.nbt.NBTFile(buffer=io.BytesIO(open(glob.glob(f'cm/maps/multiplayer/{folder}/codmodes_maps/*')[0], 'rb').read()))
    path = f'mp/maps/multiplayer/{folder}'
    def P(x, y, z, yaw):
        yy = fixy(path, int(x), int(y), int(z))
        return None if yy is None else {'x': x + 0.5, 'y': float(yy), 'z': z + 0.5, 'yaw': float(yaw)}
    def team(cx, cy, cz, yaw):
        out = []; offs = [(0, 0)] + [(round(r * math.cos(math.radians(a))), round(r * math.sin(math.radians(a)))) for r in (2, 3, 4, 5) for a in range(0, 360, 45)]
        used = []
        for dx, dz in offs:
            if len(out) >= 6: break
            if any(abs(dx - u[0]) < 2 and abs(dz - u[1]) < 2 for u in used): continue
            p = P(cx + dx, cy, cz + dz, yaw)
            if p: out.append(p); used.append((dx, dz))
        return out
    sred = team(v(n, 'RedX'), v(n, 'RedY'), v(n, 'RedZ'), v(n, 'RedYaw'))
    sblue = team(v(n, 'BlueX'), v(n, 'BlueY'), v(n, 'BlueZ'), v(n, 'BlueYaw'))
    ffa = [p for s in (n['FFASpawns'] if 'FFASpawns' in n else []) for p in [P(s['Pos']['X'].value, s['Pos']['Y'].value, s['Pos']['Z'].value, s['Yaw'].value)] if p]
    rc = (v(n, 'RedX'), v(n, 'RedZ')); bc = (v(n, 'BlueX'), v(n, 'BlueZ'))
    d = lambda p, c: math.hypot(p['x'] - c[0], p['z'] - c[1])
    rp = [p for p in ffa if d(p, rc) <= d(p, bc)]; bp = [p for p in ffa if d(p, bc) < d(p, rc)]
    for pool, c in ((rp, rc), (bp, bc)):
        for p in sorted(ffa, key=lambda q: d(q, c)):
            if len(pool) >= 5: break
            if p not in pool: pool.append(p)
    caps = [{'x': v(n, f'Capture{c}X') + 0.5, 'y': float(v(n, f'Capture{c}Y')), 'z': v(n, f'Capture{c}Z') + 0.5, 'r': float(v(n, f'Capture{c}Radius', 6))} for c in 'ABC' if f'Capture{c}X' in n]
    xs = sorted([v(n, 'Pos1X'), v(n, 'Pos2X')]); zs = sorted([v(n, 'Pos1Z'), v(n, 'Pos2Z')]); ys = sorted([v(n, 'Pos1Y'), v(n, 'Pos2Y')])
    out = {'name': name, 'modes': [], 'border': {'minX': xs[0], 'minZ': zs[0], 'maxX': xs[1], 'maxZ': zs[1], 'minY': ys[0] - 2, 'maxY': ys[1] + 30},
           'startRed': sred, 'startBlue': sblue, 'red': sred + rp, 'blue': sblue + bp, 'ffa': ffa, 'hills': caps,
           'sites': [caps[0], caps[-1]] if len(caps) >= 2 else caps, 'rules': {}}
    json.dump(out, open(f'modes/src/main/resources/shooterhub_maps/{name}.json', 'w'), indent=1)
    print(name, len(sred), len(sblue), len(rp), len(bp), len(ffa))
