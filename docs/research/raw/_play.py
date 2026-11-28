import json, sys, time
from google_play_scraper import reviews, Sort, app
sys.stdout.reconfigure(encoding='utf-8')
PK = {
 'com.cartax.vojbiz': ('카택스 비즈', 'core'),
 'com.cartax.vojoil': ('카택스 oil', 'core'),
 'com.cartax.voj': ('카택스 개인(차량운행일지)', 'core'),
 'com.biple.driving.daily': ('비플 운행일지', 'logbook'),
 'kr.wedrive.keyDotFleet.app': ('위드라이브BIZ', 'logbook'),
 'com.clout.companycar': ('회사차', 'logbook'),
 'kr.co.carlog.app': ('카로그', 'logbook'),
 'com.vehiclelog.lifelog': ('드라이브북', 'logbook'),
 'com.lguplus.tracking': ('U+차량관제', 'fleet'),
 'com.cip.skt.remicon': ('스마트 차량관제(지렙스)', 'fleet'),
 'com.ub1st.ubikhans': ('유비칸 차량관제', 'fleet'),
 'com.opensns.gtracmobile': ('gtrac 차량관제', 'fleet'),
 'com.skr.smartlink': ('스마트링크(SK렌터카)', 'fleet'),
 'com.hyundaicapital.fms.and.corp': ('현대캐피탈 법인오토케어', 'fleet'),
 'com.lbsok.motos.startup': ('LBSOK 차량관제', 'fleet'),
 'ai.umosone.fms.pleosfleet': ('Pleos Fleet', 'fleet'),
 'com.loading.groot': ('핸들링(기사용 운행일지)', 'logbook'),
}
allr, meta = [], {}
for pkg, (name, grp) in PK.items():
    try:
        a = app(pkg, lang='ko', country='kr')
        meta[pkg] = {k: a.get(k) for k in ['title','score','ratings','reviews','installs','histogram','updated','version','developer','free','price','containsAds','offersIAP','inAppProductPrice']}
        meta[pkg]['name'] = name; meta[pkg]['group'] = grp
    except Exception as e:
        meta[pkg] = {'name': name, 'group': grp, 'err': str(e)}
    try:
        rs, _ = reviews(pkg, lang='ko', country='kr', sort=Sort.NEWEST, count=1000 if pkg.startswith('com.cartax') else 300)
    except Exception as e:
        rs = []; print('ERR', pkg, e)
    for r in rs:
        allr.append({'src': 'play', 'pkg': pkg, 'app': name, 'group': grp, 'score': r['score'], 'text': r['content'] or '',
                     'date': r['at'].isoformat() if r.get('at') else None, 'thumbs': r.get('thumbsUpCount'), 'version': r.get('reviewCreatedVersion'),
                     'reply': r.get('replyContent'), 'reply_date': r['repliedAt'].isoformat() if r.get('repliedAt') else None})
    print(pkg, name, len(rs), meta[pkg].get('score'), meta[pkg].get('ratings'))
    time.sleep(1)
D = r'C:\Hermes\회사 일반사무\카택스앱\research\raw'
json.dump(allr, open(D + r'\play_reviews.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
json.dump(meta, open(D + r'\play_meta.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1, default=str)
print('total', len(allr))
