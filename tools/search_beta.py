import json,urllib.request,urllib.parse
UA={'User-Agent':'godfathervedu-oss/shootercore-fetch (github actions)'}
def search(query,limit=8):
    fac=[["versions:1.20.1"],["project_type:mod"]]
    q=urllib.parse.urlencode({'facets':json.dumps(fac),'limit':limit,'index':'relevance','query':query})
    r=urllib.request.Request('https://api.modrinth.com/v2/search?'+q,headers=UA)
    return [(h['slug'],h['title'],h['author'],h['downloads'],'forge' in h.get('categories',[]) or 'forge' in ' '.join(h.get('display_categories',[]))) for h in json.loads(urllib.request.urlopen(r,timeout=60).read())['hits']]
out={}
for qry in ['entity sound features','sounds','sounds mod improved sounds','playerrevive','playerrevive tacz','first-person model','ambientsounds']:
    try: out[qry]=search(qry)
    except Exception as e: out[qry]=str(e)
json.dump(out,open('search.json','w'),indent=1)
