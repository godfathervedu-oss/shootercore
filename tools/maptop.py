"""Top-down renders + ground analysis of the converted CoD maps (SHOOTER_MAPS.zip). usage: maptop.py <maps_root> <out_dir> [Map ...]"""
import sys, os, glob, struct, hashlib, json, time
sys.path.insert(0, os.path.dirname(__file__))
import numpy as np
from PIL import Image
import mapread as mr

def colour(name):
    n = name.split(':')[-1]
    table = [('grass_block',(95,150,60)),('water',(50,90,200)),('sand',(220,205,150)),('dirt',(120,85,55)),('gravel',(130,125,120)),
             ('stone',(125,125,125)),('asphalt',(60,60,65)),('planks',(170,130,80)),('log',(110,85,50)),('leaves',(50,110,40)),
             ('glass',(170,210,230)),('snow',(240,245,250)),('brick',(150,80,70)),('iron',(190,190,190)),('copper',(190,110,70)),
             ('deepslate',(70,70,75)),('terracotta',(160,95,70)),('concrete',None),('wool',None),('lava',(230,100,20))]
    for k, c in table:
        if k in n:
            if c: return c
    if 'white' in n: return (235,235,235)
    if 'black' in n: return (25,25,28)
    if 'gray' in n: return (110,110,115)
    if 'red' in n: return (190,50,50)
    if 'blue' in n: return (50,80,190)
    if 'green' in n: return (60,150,60)
    if 'yellow' in n: return (220,200,60)
    if 'orange' in n: return (220,130,40)
    h = hashlib.md5(n.encode()).digest()
    return (80 + h[0] % 120, 80 + h[1] % 120, 80 + h[2] % 120)

def load_map(world, bbox=None):
    """-> dict: arrays over the chunk bounding box. top = highest non-air gid, solid_top = highest solid y, cls grid kept per chunk"""
    xs, zs = [], []
    for f in glob.glob(os.path.join(world, 'region', 'r.*.mca')):
        _, rx, rz, _ = os.path.basename(f).split('.'); rx = int(rx); rz = int(rz)
        d = open(f, 'rb').read(4096)
        for i in range(1024):
            if struct.unpack('>I', b'\0' + d[i*4:i*4+3])[0]:
                xs.append(rx * 32 + i % 32); zs.append(rz * 32 + i // 32)
    cx0, cx1, cz0, cz1 = min(xs), max(xs), min(zs), max(zs)
    if bbox: cx0, cx1, cz0, cz1 = bbox
    W, H = (cx1 - cx0 + 1) * 16, (cz1 - cz0 + 1) * 16
    top_gid = np.zeros((H, W), dtype=np.uint16)
    top_y = np.full((H, W), -999, dtype=np.int16)
    chunks = {}
    for cz in range(cz0, cz1 + 1):
        for cx in range(cx0, cx1 + 1):
            ch = mr.read_chunk(world, cx, cz)
            if ch is None: continue
            r = mr.chunk_gid(ch)
            if not r: continue
            miny, gid = r
            chunks[(cx, cz)] = (miny, gid)
    CLS = mr.cls_table()
    for (cx, cz), (miny, gid) in chunks.items():
        cls = CLS[gid]
        ny = gid.shape[0]
        rev = (cls > 0)[::-1]
        has = rev.any(axis=0)
        t = ny - 1 - rev.argmax(axis=0)
        ox, oz = (cx - cx0) * 16, (cz - cz0) * 16
        zz, xx = np.meshgrid(np.arange(16), np.arange(16), indexing='ij')
        top_gid[oz:oz+16, ox:ox+16] = np.where(has, gid[t, zz, xx], 0)
        top_y[oz:oz+16, ox:ox+16] = np.where(has, t + miny, -999)
    return dict(cx0=cx0, cz0=cz0, W=W, H=H, top_gid=top_gid, top_y=top_y, chunks=chunks)

def render(d, path, y0=None):
    CLSN = mr.NAMES
    lut = np.zeros((len(CLSN) + 1, 3), dtype=np.uint8)
    for i, n in enumerate(CLSN): lut[i] = colour(n)
    img = lut[d['top_gid']].astype(np.float32)
    ty = d['top_y'].astype(np.float32)
    valid = ty > -900
    base = np.median(ty[valid]) if valid.any() else 0
    shade = 0.75 + np.clip((ty - base) / 40.0, -0.3, 0.45)
    img = np.clip(img * shade[..., None], 0, 255)
    img[~valid] = (12, 12, 16)
    Image.fromarray(img.astype(np.uint8)).save(path)

if __name__ == '__main__':
    root, out = sys.argv[1], sys.argv[2]
    names = sys.argv[3:] or sorted(os.listdir(root))
    os.makedirs(out, exist_ok=True)
    for m in names:
        t0 = time.time()
        d = load_map(os.path.join(root, m))
        valid = d['top_y'] > -900
        # find the 'built' area: columns whose top is not the common ground level
        ys = d['top_y'][valid]
        vals, cnt = np.unique(ys, return_counts=True)
        ground = vals[cnt.argmax()]
        built = valid & (d['top_y'] != ground)
        zs, xs = np.nonzero(built)
        print(m, 'full', d['W'], d['H'], 'ground y', int(ground), 'built bbox x %d..%d z %d..%d' % (xs.min() + d['cx0'] * 16, xs.max() + d['cx0'] * 16, zs.min() + d['cz0'] * 16, zs.max() + d['cz0'] * 16), round(time.time() - t0, 1), 's', flush=True)
        render(d, os.path.join(out, m + '_full.png'))
