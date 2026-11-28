import json, sys, re, html as H, urllib.request, time
sys.stdout.reconfigure(encoding='utf-8')
UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130 Safari/537.36'
urls = sys.argv[1:] or json.load(open('_urls.json', encoding='utf-8'))
F = r'C:\Hermes\회사 일반사무\카택스앱\research\raw\community_pages.json'
try:
    pages = json.load(open(F, encoding='utf-8'))
except Exception:
    pages = {}
def text(h):
    h = re.sub(r'(?is)<(script|style|noscript|svg)[^>]*>.*?</\1>', ' ', h)
    h = re.sub(r'(?i)<br\s*/?>|</p>|</div>|</li>|</h\d>', '\n', h)
    h = re.sub(r'<[^>]+>', ' ', h)
    h = H.unescape(h)
    h = re.sub(r'[ \t\u200b\xa0]+', ' ', h)
    return re.sub(r'\n\s*\n+', '\n', h).strip()
for u in urls:
    try:
        raw = urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': UA, 'Accept-Language': 'ko-KR,ko'}), timeout=30).read()
        for enc in ('utf-8', 'euc-kr', 'cp949'):
            try:
                h = raw.decode(enc); break
            except Exception:
                continue
        t = text(h)
        pages[u] = {'content': t[:30000], 'error': None}
        print('OK', len(t), u)
    except Exception as e:
        pages[u] = {'content': None, 'error': str(e)}
        print('ERR', e, u)
    time.sleep(1)
json.dump(pages, open(F, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
