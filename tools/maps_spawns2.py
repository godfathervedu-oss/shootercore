import json, math, random, pickle, numpy as np
from scipy import ndimage
from PIL import Image, ImageDraw
import anvil, win
random.seed(11)
BAD=('leaves','water','lava','fence','wall','door','pane','bars','vine','cactus','fire','ice','snow','glass','stairs','slab','carpet','rail','sign','torch','banner','chain','ladder','scaffold','bed','lantern','air','barrier','light','plant','flower','fern','grass','bush','pot')
def okname(n): 
    n=str(n).split(':')[-1]
    return n not in ('grass',) and not any(b in n for b in BAD if b!='grass') 
CFG={ # bbox in window px, axis of the long way between teams, hilly?, flip
 'Nuketown':dict(bb=[172,198,322,352],axis='z',hilly=False,excl=['sand']),
 'Shipment':dict(bb=[112,125,330,420],axis='z',hilly=False),
 'Killhouse':dict(bb=[260,257,342,297],axis='x',hilly=False),
 'Rust':dict(bb=[190,247,308,352],axis='z',hilly=False),
 'Terminal':dict(bb=[45,70,430,470],axis='x',hilly=False,excl=['grass_block']),
 'Raid':dict(bb=[335,345,700,690],axis='z',hilly=True),
 'Summit':dict(bb=[0,105,360,335],axis='x',hilly=True),
 'Vacant':dict(bb=[67,149,388,389],axis='x',hilly=False),
}
def layer_cols(path,x0,z0,bb,g):
    """solid/name at y=g-1 (floor), solid at g, g+1 for window px bbox"""
    S=bb[2]-bb[0]+1,bb[3]-bb[1]+1
    fl=np.zeros((S[1],S[0]),bool); a0=np.zeros_like(fl); a1=np.zeros_like(fl); fn=np.full((S[1],S[0]),'',dtype=object)
    wx0=x0+bb[0]; wz0=z0+bb[1]
    for cz in range((wz0)//16,(wz0+S[1])//16+1):
        for cx in range((wx0)//16,(wx0+S[0])//16+1):
            reg=win.region(path,cx//32,cz//32)
            if reg is None: continue
            try:
                if not reg.chunk_location(cx%32,cz%32)[0]: continue
                ch=anvil.Chunk.from_region(reg,cx%32,cz%32)
            except Exception: continue
            lay={}
            for s in ch.data['sections']:
                sy=s['Y'].value
                for y in (g-1,g,g+1):
                    if y//16==sy:
                        idx,pal=win.blocks_of(s); arr=idx.reshape(16,16,16)[y%16]
                        isair=np.array([p in win.AIR for p in pal]); pn=np.array(pal,dtype=object)
                        lay[y]=(~isair[arr],pn[arr])
            for lz in range(16):
                for lx in range(16):
                    X=cx*16+lx-wx0; Z=cz*16+lz-wz0
                    if 0<=X<S[0] and 0<=Z<S[1]:
                        if (g-1) in lay: fl[Z,X]=lay[g-1][0][lz,lx]; fn[Z,X]=lay[g-1][1][lz,lx]
                        if g in lay: a0[Z,X]=lay[g][0][lz,lx]
                        if (g+1) in lay: a1[Z,X]=lay[g+1][0][lz,lx]
    return fl,a0,a1,fn
def run(nm,cfg):
    d=np.load(f'top/{nm}.win.npz'); top=d['top'].astype(int); x0=int(d['x0']); z0=int(d['z0'])
    names=np.array(json.load(open(f'top/{nm}.names.json')),dtype=object)
    bb=cfg['bb']; bx0,bz0,bx1,bz1=bb; W=bx1-bx0; H=bz1-bz0
    sub=top[bz0:bz1+1,bx0:bx1+1]; sn=names[bz0:bz1+1,bx0:bx1+1]
    mx=ndimage.maximum_filter(sub,size=3); mn=ndimage.minimum_filter(sub,size=3); flat=(mx-mn)<=0
    nb=np.vectorize(okname)(sn)
    cand_mask=flat&nb&(sub>-999)
    if cfg['hilly']:
        locmin=ndimage.minimum_filter(sub,size=25)
        ok=cand_mask&(sub<=locmin+2)
        g=None
    else:
        vals=sub[cand_mask]; g=int(np.bincount(vals-vals.min()).argmax()+vals.min())+1
        fl,a0,a1,fn=layer_cols(f'mp/maps/multiplayer/{nm}',x0,z0,bb,g)
        floorok=np.vectorize(okname)(fn)
        stand=fl&~a0&~a1&floorok
        ok=stand&(ndimage.minimum_filter(stand.astype(int),size=3)==1)&(ndimage.minimum_filter((~a0).astype(int),size=3)==1)
    for e in cfg.get('excl',[]):
        m=np.vectorize(lambda n:e in str(n))(fn if not cfg['hilly'] else sn)
        ok=ok&~m
    zs,xs=np.where(ok); cand=list(zip(xs.tolist(),zs.tolist()))
    horiz=cfg['axis']=='x'
    cx=W/2; cz=H/2
    def t_of(p): return p[0]/max(1,W) if horiz else p[1]/max(1,H)
    def lat_of(p): return abs(p[1]-cz)/max(1,H/2) if horiz else abs(p[0]-cx)/max(1,W/2)
    L=W if horiz else H
    def pick(pts,n,mind):
        pts=list(pts); random.shuffle(pts); out=[]
        for p in pts:
            if all((p[0]-q[0])**2+(p[1]-q[1])**2>=mind*mind for q in out):
                out.append(p)
                if len(out)>=n: break
        return out
    def team(zone,tc):
        if not zone: return [],[]
        c=min(zone,key=lambda p:(abs(t_of(p)-tc)*L)**2+(lat_of(p)*(H if horiz else W)/2)**2)
        near=[p for p in zone if math.hypot(p[0]-c[0],p[1]-c[1])<=12]
        start=pick(sorted(near,key=lambda p:math.hypot(p[0]-c[0],p[1]-c[1]))[:300],6,2.5)
        pool=[p for p in zone if lat_of(p)>=0.35 or math.hypot(p[0]-c[0],p[1]-c[1])<=24]
        return start,pick(pool,20,4)
    zA=[p for p in cand if t_of(p)<=0.25]; zB=[p for p in cand if t_of(p)>=0.75]
    sA,pA=team(zA,0.06); sB,pB=team(zB,0.94)
    ring=[p for p in cand if t_of(p)<=0.22 or t_of(p)>=0.78 or lat_of(p)>=0.65]
    ffa=pick(ring,14,6)
    okm=ok
    hills=[]
    for tt in (0.3,0.42,0.5,0.58,0.7):
        mids=[p for p in cand if abs(t_of(p)-tt)<0.07 and lat_of(p)<0.55]
        best=None;bs=0
        for p in pick(mids,80,2):
            x,z=p; blk=okm[max(0,z-5):z+6,max(0,x-5):x+6]; sc=blk.mean()
            if sc>bs: bs=sc;best=p
        if best and bs>0.45: hills.append(best)
    return dict(nm=nm,g=g,bb=bb,x0=x0,z0=z0,top=top,sub=sub,sA=sA,pA=pA,sB=sB,pB=pB,ffa=ffa,hills=hills,ncand=len(cand),horiz=horiz)
if __name__=='__main__':
    res={}
    for nm,cfg in CFG.items():
        r=run(nm,cfg); res[nm]=r
        print(nm,'g=',r['g'],'cand',r['ncand'],'start',len(r['sA']),len(r['sB']),'pool',len(r['pA']),len(r['pB']),'ffa',len(r['ffa']),'hills',len(r['hills']),flush=True)
        img=Image.open(f'top/{nm}.win.png').convert('RGB'); d=ImageDraw.Draw(img); bx0,bz0,bx1,bz1=r['bb']
        d.rectangle(r['bb'],outline=(255,255,0))
        def P(p): return (p[0]+bx0,p[1]+bz0)
        for p in r['pA']: q=P(p); d.ellipse([q[0]-2,q[1]-2,q[0]+2,q[1]+2],outline=(255,110,110))
        for p in r['pB']: q=P(p); d.ellipse([q[0]-2,q[1]-2,q[0]+2,q[1]+2],outline=(110,150,255))
        for p in r['sA']: q=P(p); d.rectangle([q[0]-2,q[1]-2,q[0]+2,q[1]+2],fill=(255,0,0))
        for p in r['sB']: q=P(p); d.rectangle([q[0]-2,q[1]-2,q[0]+2,q[1]+2],fill=(0,70,255))
        for p in r['hills']: q=P(p); d.ellipse([q[0]-6,q[1]-6,q[0]+6,q[1]+6],outline=(0,255,0))
        img=img.crop((max(0,bx0-20),max(0,bz0-20),min(img.width,bx1+20),min(img.height,bz1+20)))
        img.save(f'top/{nm}.spawns.png')
    pickle.dump({k:{kk:vv for kk,vv in v.items() if kk not in('top',)} for k,v in res.items()},open('top/spawns2.pkl','wb'))
    W=470; sheet=Image.new('RGB',(W*4,W*2),(20,20,20)); dr=ImageDraw.Draw(sheet)
    for i,n in enumerate(['Nuketown','Shipment','Killhouse','Rust','Terminal','Raid','Summit','Vacant']):
        im=Image.open(f'top/{n}.spawns.png'); sc=min(W/im.width,W/im.height); im=im.resize((int(im.width*sc),int(im.height*sc)),Image.NEAREST)
        sheet.paste(im,((i%4)*W,(i//4)*W)); dr.text(((i%4)*W+4,(i//4)*W+4),n,fill=(255,255,0))
    sheet.save('top/sheet3.png')
