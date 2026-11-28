import json, sys, urllib.request, urllib.parse, time
sys.stdout.reconfigure(encoding='utf-8')
def get(url):
    return json.loads(urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'}), timeout=30).read().decode('utf-8'))
ids = {}
for q in ['카택스', '차량운행일지', '운행일지', '법인차량', '차량관제', '비플 운행일지', '법인오토케어', '스마트링크']:
    try:
        d = get('https://itunes.apple.com/search?' + urllib.parse.urlencode({'term': q, 'country': 'kr', 'entity': 'software', 'limit': 10}))
        for r in d['results']:
            print(q, '|', r['trackId'], r['trackName'], '|', r.get('sellerName'), r.get('userRatingCount'), r.get('averageUserRating'))
            ids[r['trackId']] = r['trackName']
    except Exception as e:
        print('ERR', q, e)
json.dump(ids, open(r'C:\Hermes\회사 일반사무\카택스앱\research\raw\appstore_search.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
