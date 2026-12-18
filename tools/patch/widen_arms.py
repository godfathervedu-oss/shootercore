"""Rotates the upper arms of one Epic Fight animation outward (parachute pose: arms up and out, not in).
usage: widen_arms.py <epic-fight jar> <anim json in> <anim json out> [degrees outward lean, default 28]"""
import zipfile, json, sys, numpy as np
ef, src, dst = sys.argv[1:4]
lean = float(sys.argv[4]) if len(sys.argv) > 4 else 28.0
arm = json.loads(zipfile.ZipFile(ef).read('assets/epicfight/animmodels/entity/biped.json'))['armature']
M = lambda t: np.array(t).reshape(4, 4)
par, rest = {}, {}
def walk(j, p):
    par[j['name']] = p; rest[j['name']] = M(j['transform'])
    for c in j.get('children', []): walk(c, j['name'])
for r in arm['hierarchy']: walk(r, None)
anim = json.load(open(src))
tracks = {j['name']: j for j in anim['animation']}
def local(name, f):
    t = tracks.get(name)
    return M(t['transform'][min(f, len(t['transform']) - 1)]) if t else rest[name]
def world(name, f):
    w = local(name, f)
    return w if par[name] is None else world(par[name], f) @ w
def rot_y(deg):
    a = np.radians(deg); c, s = np.cos(a), np.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])      # about the front-back axis (model x = sideways, z = up)
def lean_deg(side, f):
    s, e = world('Arm_' + side, f)[:3, 3], world('Elbow_' + side, f)[:3, 3]
    out = (e[0] - s[0]) * (1 if side == 'R' else -1)             # + = elbow further from the body than the shoulder
    return np.degrees(np.arctan2(out, e[2] - s[2]))
frames = max(len(t['transform']) for t in anim['animation'])
for f in range(frames):
    for side in 'RL':
        name = 'Arm_' + side
        if name not in tracks: continue
        now = lean_deg(side, f)
        wp = world(par[name], f)[:3, :3]
        best = None
        orig = local(name, f).copy()
        for sign in (1, -1):                                    # pick the turn direction that moves the elbow outward
            d = rot_y(sign * (lean - now))
            L = orig.copy(); L[:3, :3] = wp.T @ d @ wp @ L[:3, :3]
            tracks[name]['transform'][min(f, len(tracks[name]['transform']) - 1)] = L.flatten().tolist()
            got = lean_deg(side, f)
            if best is None or abs(got - lean) < abs(best[0] - lean): best = (got, L)
        tracks[name]['transform'][min(f, len(tracks[name]['transform']) - 1)] = best[1].flatten().tolist()
        if f == 0: print(side, 'lean before %.0f deg after %.0f deg' % (now, best[0]))
json.dump(anim, open(dst, 'w'))
