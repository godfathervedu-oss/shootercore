import json,urllib.request,urllib.parse
UA={'User-Agent':'godfathervedu-oss/shootercore-fetch (github actions)'}
def search(cat,query='',limit=40):
    fac=[["versions:1.20.1"],["categories:forge"],["project_type:mod"]]
    if cat: fac.append(["categories:"+cat])
    q=urllib.parse.urlencode({'facets':json.dumps(fac),'limit':limit,'index':'downloads','query':query})
    r=urllib.request.Request('https://api.modrinth.com/v2/search?'+q,headers=UA)
    return [(h['slug'],h['title'],h['downloads'],h['description'][:90]) for h in json.loads(urllib.request.urlopen(r,timeout=60).read())['hits']]
out={}
for key,(cat,qry) in {'optimization':('optimization',''),'movement':('','parkour movement animation'),'animation':('','player animation first person arms'),'ui':('','hud menu keybind controls'),'perf2':('','fps performance render culling'),'weapons':('','tacz gun addon')}.items():
    try: out[key]=search(cat,qry)
    except Exception as e: out[key]=str(e)
json.dump(out,open('search.json','w'),indent=1)
