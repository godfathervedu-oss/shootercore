import json,sys,urllib.request,urllib.parse,os,hashlib
UA={'User-Agent':'godfathervedu-oss/shootercore-fetch (github actions)'}
def get(u,raw=False):
    r=urllib.request.Request(u,headers=UA); b=urllib.request.urlopen(r,timeout=90).read(); return b if raw else json.loads(b)
def mr(slug):
    q=urllib.parse.urlencode({'loaders':json.dumps(['forge']),'game_versions':json.dumps(['1.20.1'])})
    vs=get(f'https://api.modrinth.com/v2/project/{slug}/version?{q}')
    if not vs: return None
    vs.sort(key=lambda v:{'release':0,'beta':1,'alpha':2}[v['version_type']])
    v=vs[0]; f=([x for x in v['files'] if x['primary']] or v['files'])[0]
    return dict(slug=slug,source='modrinth',version=v['version_number'],type=v['version_type'],file=f['filename'],url=f['url'],sha1=f['hashes'].get('sha1'),
                page=f"https://modrinth.com/mod/{slug}/version/{v['version_number']}",
                deps=[d['dependency_type']+':'+str(d['project_id']) for d in v['dependencies']],mc=v['game_versions'])
def cf(slug):
    d=get(f'https://api.cfwidget.com/minecraft/mc-mods/{slug}')
    fl=[f for f in d.get('files',[]) if '1.20.1' in f.get('versions',[]) and 'Forge' in f.get('versions',[])]
    if not fl: return None
    f=fl[0]
    return dict(slug=slug,source='curseforge',version=f.get('display') or f.get('name'),type=f.get('type'),file=f.get('name'),
                url=f"https://www.curseforge.com/api/v1/mods/{d['id']}/files/{f['id']}/download",page=f"https://www.curseforge.com/minecraft/mc-mods/{slug}/files/{f['id']}")
os.makedirs('dl',exist_ok=True); man=[]
for line in open(sys.argv[1]):
    line=line.strip()
    if not line or line.startswith('#'): continue
    src,slug=('cf',line[3:]) if line.startswith('cf:') else ('mr',line)
    try:
        m=(cf if src=='cf' else mr)(slug)
        if not m: print('NOT FOUND for 1.20.1 forge:',line); man.append(dict(slug=slug,error='not found')); continue
        name=m['file'] if m['file'].endswith('.jar') else m['file']+'.jar'
        data=get(m['url'],raw=True)
        if data[:2]!=b'PK': raise Exception('not a jar (%d bytes)'%len(data))
        if m.get('sha1') and hashlib.sha1(data).hexdigest()!=m['sha1']: raise Exception('sha1 mismatch')
        open('dl/'+name,'wb').write(data); m['file']=name; m['size']=len(data); man.append(m); print('OK',line,name,len(data))
    except Exception as e:
        print('FAIL',line,e); man.append(dict(slug=slug,error=str(e)))
json.dump(man,open('manifest.json','w'),indent=1)
