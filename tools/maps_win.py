import sys, os, glob, json, math, numpy as np, anvil
from PIL import Image
AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air','minecraft:barrier','minecraft:light','minecraft:structure_void'}
def blocks_of(sec):
    bs=sec['block_states']; pal=[p['Name'].value for p in bs['palette']]
    if 'data' not in bs or len(pal)==1: return np.zeros(4096,dtype=np.int32),pal
    bits=max(4,(len(pal)-1).bit_length()); per=64//bits; mask=(1<<bits)-1
    arr=np.array([int(v)&0xFFFFFFFFFFFFFFFF for v in bs['data'].value],dtype=np.uint64)
    out=np.zeros((len(arr),per),dtype=np.int32)
    for i in range(per): out[:,i]=((arr>>np.uint64(i*bits))&np.uint64(mask)).astype(np.int32)
    return out.reshape(-1)[:4096],pal
regcache={}
def region(path,rx,rz):
    k=(path,rx,rz)
    if k not in regcache:
        f=f'{path}/region/r.{rx}.{rz}.mca'
        regcache[k]=anvil.Region.from_file(f) if os.path.exists(f) else None
    return regcache[k]
def render(path,cxc,czc,R=16):
    S=(2*R)*16
    top=np.full((S,S),-999,dtype=np.int16); name=np.full((S,S),'',dtype=object)
    for dz in range(-R,R):
        for dx in range(-R,R):
            cx,cz=cxc+dx,czc+dz
            reg=region(path,cx//32,cz//32)
            if reg is None: continue
            try:
                if not reg.chunk_location(cx%32,cz%32)[0]: continue
                ch=anvil.Chunk.from_region(reg,cx%32,cz%32)
            except Exception: continue
            secs=sorted([s for s in ch.data['sections']],key=lambda s:-s['Y'].value)
            tops=np.full((16,16),-999,dtype=np.int16); nm=np.full((16,16),'',dtype=object)
            for s in secs:
                y0=s['Y'].value*16
                idx,pal=blocks_of(s)
                isair=np.array([p in AIR for p in pal])
                solid=(~isair[idx]).reshape(16,16,16)  # y,z,x
                for yy in range(15,-1,-1):
                    m=solid[yy]&(tops==-999)
                    if m.any():
                        tops[m]=y0+yy
                        pn=np.array(pal,dtype=object)[idx.reshape(16,16,16)[yy]]
                        nm[m]=pn[m]
            X=(dx+R)*16; Z=(dz+R)*16
            top[Z:Z+16,X:X+16]=tops; name[Z:Z+16,X:X+16]=nm
    return top,name,(cxc-R)*16,(czc-R)*16
def col(n):
    n=n.split(':')[-1]
    if 'water' in n: return (50,90,200)
    if 'grass' in n: return (96,150,60)
    if 'leaves' in n: return (40,110,40)
    if 'sand' in n and 'stone' not in n: return (215,200,140)
    if 'dirt' in n or 'podzol' in n or 'mud' in n: return (120,85,55)
    if 'planks' in n or 'log' in n or 'fence' in n or 'stairs' in n and 'oak' in n: return (150,105,60)
    if 'glass' in n: return (150,200,230)
    if 'terracotta' in n or 'brick' in n: return (170,95,70)
    if 'concrete' in n: return (150,150,155)
    if 'iron' in n or 'copper' in n: return (190,190,195)
    if n=='': return (0,0,0)
    h=abs(hash(n)); return (70+h%140,70+(h>>8)%140,70+(h>>16)%140)
if __name__=='__main__':
    dens=json.load(open('top/density.json'))
    for mp in sorted(glob.glob('mp/maps/multiplayer/*')):
        nm=os.path.basename(mp); sx,sy,sz=dens[nm]['spawn']
        top,names,x0,z0=render(mp,sx//16,sz//16,16)
        np.savez_compressed(f'top/{nm}.win.npz',top=top,x0=x0,z0=z0)
        json.dump(names.tolist(),open(f'top/{nm}.names.json','w'))
        valid=top>-999
        mn=top[valid].min() if valid.any() else 0; mx=top[valid].max() if valid.any() else 1
        img=Image.new('RGB',top.shape[::-1]); px=img.load()
        for z in range(top.shape[0]):
            for x in range(top.shape[1]):
                if top[z,x]==-999: continue
                c=col(names[z,x]); sh=0.7+0.5*(top[z,x]-mn)/max(1,(mx-mn))
                px[x,z]=tuple(min(255,int(v*sh)) for v in c)
        img.save(f'top/{nm}.win.png')
        print(nm,'window x0,z0=',x0,z0,'valid cols',int(valid.sum()),'y range',mn,mx,flush=True)
