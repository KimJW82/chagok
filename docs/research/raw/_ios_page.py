import json, sys, urllib.request, time
sys.stdout.reconfigure(encoding='utf-8')
# Apple RSS customerreviews feed returned empty entries (2026-11); fallback: parse review JSON embedded in apps.apple.com page
IDS = {1153965197: ('카택스 비즈', 'core'), 1153964279: ('카택스 oil', 'core'), 1105310530: ('카택스 개인(차량운행일지)', 'core'),
       1465051109: ('비플 운행일지', 'logbook'), 1129130017: ('현대캐피탈 법인오토케어', 'fleet'), 1661603946: ('스마트링크(SK렌터카)', 'fleet'),
       634219148: ('유비칸 차량관제', 'fleet'), 1577902086: ('U+차량관제', 'fleet'), 1077270788: ('스마트 차량관제(지렙스)', 'fleet'),
       6470435751: ('인포카 비즈', 'logbook'), 1273005305: ('비즈플릿', 'fleet'), 585490199: ('DrivrLog', 'logbook')}
UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/130 Safari/537.36'
dec = json.JSONDecoder()
import os
F = r'C:\Hermes\회사 일반사무\카택스앱\research\raw\appstore_reviews.json'
out = json.load(open(F, encoding='utf-8')) if os.path.exists(F) else []
done = {o['pkg'] for o in out}
for tid, (name, grp) in IDS.items():
    if str(tid) in done: continue
    seen = {}
    for suffix in ['?see-all=reviews']:
        h = None
        for attempt in range(3):
            try:
                h = urllib.request.urlopen(urllib.request.Request(f'https://apps.apple.com/kr/app/id{tid}{suffix}', headers={'User-Agent': UA}), timeout=30).read().decode('utf-8'); break
            except Exception as e:
                print('ERR', tid, e); time.sleep(45)
        if h is None: continue
        i = 0
        while True:
            i = h.find('{"$kind":"Review"', i)
            if i < 0: break
            try:
                obj, end = dec.raw_decode(h, i)
                seen[obj['id']] = obj
            except Exception:
                pass
            i += 10
        time.sleep(6)
    for o in seen.values():
        out.append({'src': 'appstore', 'pkg': str(tid), 'app': name, 'group': grp, 'score': o.get('rating'),
                    'title': o.get('title'), 'text': (o.get('title') or '') + ' / ' + (o.get('contents') or ''), 'date': o.get('date')})
    print(tid, name, len(seen))
json.dump(out, open(r'C:\Hermes\회사 일반사무\카택스앱\research\raw\appstore_reviews.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print('total', len(out))
