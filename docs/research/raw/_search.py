import json, sys, re, urllib.request, urllib.parse
from google_play_scraper import search, app
sys.stdout.reconfigure(encoding='utf-8')
out = {}
for q in ['차량운행일지', '법인차량', '차량관제', '운행일지', '운행기록 자동']:
    try:
        res = search(q, lang='ko', country='kr', n_hits=15)
        out[q] = [{'appId': r.get('appId'), 'title': r.get('title'), 'developer': r.get('developer'), 'score': r.get('score'), 'installs': r.get('installs')} for r in res]
    except Exception as e:
        # fallback: parse HTML
        url = 'https://play.google.com/store/search?c=apps&hl=ko&gl=KR&q=' + urllib.parse.quote(q)
        html = urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'}), timeout=30).read().decode('utf-8', 'ignore')
        ids = list(dict.fromkeys(re.findall(r'/store/apps/details\?id=([\w\.]+)', html)))
        out[q] = [{'appId': i, 'err': str(e)} for i in ids[:15]]
    print('==', q)
    for r in out[q]:
        print(r)
json.dump(out, open(r'C:\Hermes\회사 일반사무\카택스앱\research\raw\play_search.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
