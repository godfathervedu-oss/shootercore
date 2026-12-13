import json,urllib.request,urllib.parse
UA={'User-Agent':'godfathervedu-oss/shootercore-fetch (github actions)'}
def search(query,limit=15,ver=True):
    fac=[["versions:1.20.1"],["project_type:mod"]]
    q=urllib.parse.urlencode({'facets':json.dumps(fac),'limit':limit,'index':'relevance','query':query})
    r=urllib.request.Request('https://api.modrinth.com/v2/search?'+q,headers=UA)
    return [(h['slug'],h['title'],h['downloads'],'forge' in h.get('categories',[]) or 'forge' in ' '.join(h.get('display_categories',[])),h['description'][:100]) for h in json.loads(urllib.request.urlopen(r,timeout=60).read())['hits']]
out={}
for qry in ['tacz third person','tacz animation','tacz arm','gun third person pose','tacz epic fight','epic fight tacz compat','parcool epic fight','player animation arm ik','first person model third person arms','tacz addon','playeranimator gun','tacz parkour','tactical sprint','slide dive prone','epic fight animation player','bending arms elbow']:
    try: out[qry]=search(qry)
    except Exception as e: out[qry]=str(e)
json.dump(out,open('search.json','w'),indent=1)
