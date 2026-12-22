"""Minimal fast Anvil reader (1.20.1) for the top-down / spawn tools. numpy only."""
import zlib, struct, os, gzip
import numpy as np

def _parse(buf):
    pos = 0
    def rd_name():
        nonlocal pos
        n = struct.unpack_from('>H', buf, pos)[0]; pos += 2
        s = buf[pos:pos+n].decode('utf8', 'replace'); pos += n
        return s
    def rd(t):
        nonlocal pos
        if t == 1: v = struct.unpack_from('>b', buf, pos)[0]; pos += 1; return v
        if t == 2: v = struct.unpack_from('>h', buf, pos)[0]; pos += 2; return v
        if t == 3: v = struct.unpack_from('>i', buf, pos)[0]; pos += 4; return v
        if t == 4: v = struct.unpack_from('>q', buf, pos)[0]; pos += 8; return v
        if t == 5: v = struct.unpack_from('>f', buf, pos)[0]; pos += 4; return v
        if t == 6: v = struct.unpack_from('>d', buf, pos)[0]; pos += 8; return v
        if t == 7:
            n = struct.unpack_from('>i', buf, pos)[0]; pos += 4
            v = np.frombuffer(buf, dtype=np.int8, count=n, offset=pos); pos += n; return v
        if t == 8:
            n = struct.unpack_from('>H', buf, pos)[0]; pos += 2
            s = buf[pos:pos+n].decode('utf8', 'replace'); pos += n; return s
        if t == 9:
            it = buf[pos]; pos += 1
            n = struct.unpack_from('>i', buf, pos)[0]; pos += 4
            return [rd(it) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                tt = buf[pos]; pos += 1
                if tt == 0: return d
                k = rd_name(); d[k] = rd(tt)
        if t == 11:
            n = struct.unpack_from('>i', buf, pos)[0]; pos += 4
            v = np.frombuffer(buf, dtype='>i4', count=n, offset=pos); pos += 4*n; return v
        if t == 12:
            n = struct.unpack_from('>i', buf, pos)[0]; pos += 4
            v = np.frombuffer(buf, dtype='>i8', count=n, offset=pos); pos += 8*n; return v
        raise ValueError('nbt tag %d' % t)
    t = buf[pos]; pos += 1
    rd_name()
    return rd(t)

def level_spawn(world):
    d = _parse(gzip.decompress(open(os.path.join(world, 'level.dat'), 'rb').read()))
    data = d['Data']
    return data['SpawnX'], data['SpawnY'], data['SpawnZ']

def read_chunk(world, cx, cz, cache={}):
    rx, rz = cx >> 5, cz >> 5
    key = (world, rx, rz)
    if key not in cache:
        p = os.path.join(world, 'region', 'r.%d.%d.mca' % (rx, rz))
        cache[key] = open(p, 'rb').read() if os.path.exists(p) else None
    raw = cache[key]
    if raw is None: return None
    i = (cx & 31) + (cz & 31) * 32
    off = struct.unpack('>I', b'\0' + raw[i*4:i*4+3])[0]
    if off == 0: return None
    start = off * 4096
    ln = struct.unpack('>I', raw[start:start+4])[0]
    comp = raw[start+4]
    body = raw[start+5:start+4+ln]
    body = zlib.decompress(body) if comp == 2 else (gzip.decompress(body) if comp == 1 else body)
    return _parse(body)

AIR = ('air', 'cave_air', 'void_air', 'grass', 'short_grass', 'tall_grass', 'fern', 'large_fern', 'dead_bush', 'seagrass',
       'tall_seagrass', 'vine', 'torch', 'wall_torch', 'redstone_torch', 'lever', 'button', 'sign', 'pressure_plate', 'tripwire',
       'rail', 'poppy', 'dandelion', 'tulip', 'orchid', 'allium', 'azure_bluet', 'cornflower', 'lily', 'rose', 'sapling', 'fire',
       'cobweb', 'lantern', 'chain', 'banner', 'carpet', 'snow', 'flower', 'bush', 'roots', 'moss_carpet', 'sweet_berry',
       'ladder', 'wire', 'barrier', 'light', 'structure_void', 'bamboo', 'kelp', 'candle', 'head', 'skull', 'bed')

def classify(name):
    n = name.split(':')[-1]
    if n in ('water', 'lava', 'bubble_column'): return 2
    for a in AIR:
        if a == n or n.endswith('_' + a) or n.startswith(a + '_') or a in n and a not in ('light', 'chain', 'head', 'bed', 'snow', 'rail', 'sign'):
            return 0
    if n.endswith('_sign') or n.endswith('_button') or n.endswith('_pressure_plate') or n.endswith('_carpet'): return 0
    return 1

NAMES = []
_ID = {}
CLSL = []

def gid_of(name):
    g = _ID.get(name)
    if g is None:
        g = len(NAMES); NAMES.append(name); _ID[name] = g; CLSL.append(classify(name))
    return g

def cls_table():
    return np.array(CLSL, dtype=np.uint8)

def section_indices(sec):
    bs = sec['block_states']
    pal = bs['palette']
    n = len(pal)
    if n == 1 or 'data' not in bs:
        return np.zeros(4096, dtype=np.uint16), pal
    bits = max(4, (n - 1).bit_length())
    per = 64 // bits
    data = bs['data'].astype(np.uint64)
    idx = np.arange(4096)
    word = data[idx // per]
    shift = ((idx % per) * bits).astype(np.uint64)
    return ((word >> shift) & np.uint64((1 << bits) - 1)).astype(np.uint16), pal

def chunk_gid(ch):
    """-> (miny, gid[(ny,16,16)] uint16 global block ids) or None"""
    secs = sorted(ch['sections'], key=lambda s: s['Y'])
    if not secs: return None
    miny = secs[0]['Y'] * 16
    ny = (secs[-1]['Y'] - secs[0]['Y'] + 1) * 16
    gid = np.full((ny, 16, 16), gid_of('minecraft:air'), dtype=np.uint16)
    for s in secs:
        idx, pal = section_indices(s)
        lut = np.array([gid_of(p['Name']) for p in pal], dtype=np.uint16)
        y0 = (s['Y'] - secs[0]['Y']) * 16
        gid[y0:y0+16] = lut[idx].reshape(16, 16, 16)
    return miny, gid
