import glob, os, struct, json, gzip, io
from PIL import Image
import nbt
res={}
for path in sorted(glob.glob('mp/maps/multiplayer/*')):
    name=os.path.basename(path)
    cells={}
    for rf in glob.glob(path+'/region/r.*.mca'):
        _,rx,rz,_=os.path.basename(rf).split('.'); rx=int(rx); rz=int(rz)
        with open(rf,'rb') as f: hdr=f.read(4096)
        for i in range(1024):
            e=struct.unpack('>I',hdr[i*4:i*4+4])[0]
            if e: cells[(rx*32+i%32, rz*32+i//32)]=e&0xFF   # sector count
    xs=[c[0] for c in cells]; zs=[c[1] for c in cells]
    x0,x1,z0,z1=min(xs),max(xs),min(zs),max(zs)
    img=Image.new('RGB',(x1-x0+1,z1-z0+1),(0,0,0)); px=img.load()
    for (cx,cz),s in cells.items():
        v=min(255,s*12); px[cx-x0,cz-z0]=(v,v,v)
    img=img.resize((img.width*4,img.height*4),Image.NEAREST); img.save(f'top/{name}.density.png')
    # spawn
    try:
        lv=nbt.nbt.NBTFile(path+'/level.dat'); d=lv['Data']; sp=(int(d['SpawnX'].value),int(d['SpawnY'].value),int(d['SpawnZ'].value))
    except Exception as e: sp=None
    # heavy chunks: sector count >= 6 ~ buildings
    heavy=[c for c,s in cells.items() if s>=7]
    hx=[c[0] for c in heavy] or [0]; hz=[c[1] for c in heavy] or [0]
    res[name]={'chunks':len(cells),'bbox_chunks':[x0,z0,x1,z1],'spawn':sp,'heavy_chunks':len(heavy),'heavy_bbox':[min(hx),min(hz),max(hx),max(hz)]}
    print(name,res[name])
json.dump(res,open('top/density.json','w'),indent=1)
