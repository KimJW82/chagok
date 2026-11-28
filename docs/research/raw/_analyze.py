import json, sys, re, collections, datetime
sys.stdout.reconfigure(encoding='utf-8')
D = r'C:\Hermes\회사 일반사무\카택스앱\research\raw'
rv = json.load(open(D + r'\play_reviews.json', encoding='utf-8')) + json.load(open(D + r'\appstore_reviews.json', encoding='utf-8'))
# dedupe (same app+text)
seen, R = set(), []
for x in rv:
    k = (x['app'], (x['text'] or '').strip())
    if k in seen: continue
    seen.add(k); R.append(x)

TOPICS = {
 'T01 자동기록 누락·시작/종료 오작동': r'자동\s?(운행|실행|시작|연결|기록|일지|주행|종료)|자동으로 (운행|시작|연결)|자동운행을 인식|시작과 종료를 인식|수동으로|기록이 안|저장(이)? ?안|저장기록이 없|0\s?km|0\.2\s?km|0으로 고정|초기화됨|비콘|카\s?플레이|안드로이드\s?오토|위치정보가 업데이트|일직선|출발지, 도착지만|안꺼지|안 꺼지|계속 돌고|운행시간이 흐르|10km|중복으로 켜|자기마음대로 활성화',
 'T02 거리 부정확(GPS 오차·올림)': r'키로수(가|도)? ?(맞지|안 ?맞|차이|반영|0)|키로 ?(상승|차이)|오차|실거리|실 ?주행거리|계기판|누적.{0,8}(차이|안|다름)|터널|소수점|소숫점|1km 이하|500미터|km 차이|거리.{0,12}(차이|안 ?맞|짧|오류|0\s?km)|0\.2\s?km|0\s?km|1177|일직선|거리측정',
 'T03 배터리 소모': r'(배터리|밧데리|베터리)(?!\s?충전)|광탈|절전',
 'T04 상시 위치·백그라운드·감시 불안': r'항상\s?(허용|사용|연결|위치)|위치\s?항상|위치도 항상|상시|백그라운드|추적|감시|사찰|족쇄|사생활|프라이버시|개인정보|불법 요소|노예계약|생체정보|권한',
 'T05 상시 알림·상태바·팝업 거슬림': r'상단바|상태바|퀵패널|알림|알람|팝업|음성|소리|띠리릭|미사용 알림',
 'T06 로그인·인증·기기변경': r'로그인|로그아웃|비밀번호|비번|인증(번호|이 안|서)?|기기\s?변경|기변|폰 교체|핸드폰을 바꾼|전화기 바꾼|휴대폰 변경|폰.{0,6}바꾸|세션|자동\s?로그인|회원가입|가입이? ?안|가입하려',
 'T07 도입·초기설정·관리자 승인 번거로움': r'승인|회사\s?코드|코드 입력|관리자에게|사용자등록|사용자 등록|차량\s?등록|등록 절차|매뉴얼|설명이 없|pc로|복잡|초반부터|처음에는 어려',
 'T08 유료 제한·가격·광고': r'유료|결제|요금|5회|5건|라이[센선]스|무료|광고|프리미엄|카드등록|할인|돈받고|비용지불',
 'T09 엑셀·보고서·데이터 보관/복구': r'엑셀|엑젤|액셀|다운로드|양식|파일|통계|월별|주간별|기록이 사라|기록이? ?삭제|날라|복구|백업|데이터 (도|동기화)|지난운행기록',
 'T10 앱 오류·느림·접속불가': r'오류|에러|버그|튕|팅|먹통|멈[춤추]|멈춰|느리|느려|느림|렉|강제\s?종료|크래시|crash|[Cc]rash|실행(이|조차|도)? ?안|실행안|안 ?열려|안 ?켜|인터넷\s?연결|불안정|접속(이|자체가)? ?안|로딩|응답하지|흰색바탕|중지|작동(이|을)? ?안|작동불가|동작(이)? ?안|안 ?돼요|사용이 안|사용을 못|쓸 수가 없',
 'T11 공용차량·다중 운전자·다중 차량': r'여러\s?명|여러명|공용|다른 사람이|번갈아|2대|두대|여러대|여러 대|3대|동기화|통합되|차량을 여러|중복',
 'T12 고객지원 불만': r'회신\s?없|답이 ?(전혀)?없|연락\s?불통|휴가중|대응 엉망|CS는|고객센터.{0,10}(엉망|불통|모르)|반응이 없|reaction|답변 좀|개선할 생각이 없|개선되는 것이 없|해결 절대안',
 'T13 UI/UX 기능요청(가로모드·일괄수정 등)': r'가로\s?모드|일괄|한번에 바꾸|여러건|운행목적|직접입력|UI|UX|인터페이스|직관적이지|아이패드|태블릿|외부디스플레이|위젯|단축어|지도.{0,8}(확대|보기)',
}
FORCED = r'회사에서 (쓰|강제|앱을 쓰)|강제로 쓰|어쩔\s?수\s?없이|강제노 사용|회사 법인으로 사용|업무(땜|때문)에|회사차량이라|회사 차량 사용시|써야하는거|쓰라고 ?해서|쓰라해서'
ADMIN = r'관리자로|관리자 입장|회계\s?담당|경영지원|총무|근태|법인차 열대|차량 여러대|여러대 차|여러 대|라이[센선]스|결제했|요금|할인|엑셀|다운로드|직원들|직원 부리|직원감시|도입|B2B|b2b|사업자'

def cls(t):
    return [k for k, p in TOPICS.items() if re.search(p, t)]

now = datetime.datetime(2026, 11, 28)
cut = now - datetime.timedelta(days=365)
def dt(x):
    try:
        return datetime.datetime.fromisoformat((x['date'] or '')[:19])
    except Exception:
        return None

for x in R:
    t = x['text'] or ''
    x['topics'] = cls(t) if (x['score'] or 5) <= 3 or re.search(r'안[되돼]|불편|오류|개선|해주세요|부탁|짜증|문제|왜', t) else []
    x['forced'] = bool(re.search(FORCED, t))
    x['role'] = 'admin' if re.search(ADMIN, t) else 'driver'
    d = dt(x); x['recent'] = bool(d and d >= cut); x['year'] = d.year if d else None
json.dump(R, open(D + r'\reviews_classified.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)

out = {}
def table(sub, label):
    print(f'\n### {label}: n={len(sub)}  complaints(>=1 topic)={sum(1 for x in sub if x["topics"])}')
    c = collections.Counter(t for x in sub for t in x['topics'])
    cr = collections.Counter(t for x in sub if x['recent'] for t in x['topics'])
    cl = collections.Counter(t for x in sub if (x['score'] or 5) <= 2 for t in x['topics'])
    rows = []
    for k in TOPICS:
        rows.append((k, c[k], cl[k], cr[k]))
        print(f'{k:40s} total={c[k]:3d}  (1-2점 {cl[k]:3d})  최근1년={cr[k]:3d}')
    return rows

groups = {'카택스 3종(core)': [x for x in R if x['group'] == 'core'],
          '카택스 비즈만': [x for x in R if x['app'] == '카택스 비즈'],
          '경쟁 운행일지(logbook)': [x for x in R if x['group'] == 'logbook'],
          '경쟁 관제/렌탈(fleet)': [x for x in R if x['group'] == 'fleet'],
          '전체': R}
for g, sub in groups.items():
    out[g] = table(sub, g)

print('\n### 앱별 수집수/평균별점/별점분포/최근1년')
apps = collections.defaultdict(list)
for x in R: apps[(x['group'], x['app'])].append(x)
appstat = []
for (g, a), xs in sorted(apps.items()):
    sc = [x['score'] for x in xs if x['score']]
    dist = collections.Counter(sc)
    rec = [x for x in xs if x['recent']]
    rs = [x['score'] for x in rec if x['score']]
    row = dict(group=g, app=a, n=len(xs), play=sum(1 for x in xs if x['src']=='play'), ios=sum(1 for x in xs if x['src']=='appstore'),
               avg=round(sum(sc)/len(sc), 2) if sc else None, dist={i: dist[i] for i in range(1, 6)},
               recent_n=len(rec), recent_avg=round(sum(rs)/len(rs), 2) if rs else None,
               low_share=round(sum(1 for s in sc if s <= 2)/len(sc)*100) if sc else None,
               forced=sum(1 for x in xs if x['forced']))
    appstat.append(row); print(row)
out['apps'] = appstat

print('\n### 카택스 비즈 연도별')
biz = groups['카택스 비즈만']
yr = collections.defaultdict(list)
for x in biz: yr[x['year']].append(x)
yrs = []
for y in sorted(k for k in yr if k):
    xs = yr[y]; sc = [x['score'] for x in xs]
    tc = collections.Counter(t for x in xs for t in x['topics'])
    row = dict(year=y, n=len(xs), avg=round(sum(sc)/len(sc), 2), low=sum(1 for s in sc if s <= 2), top=tc.most_common(3))
    yrs.append(row); print(row)
out['core_years'] = yrs

print('\n### 역할별 (core, 불만 리뷰)')
for role in ['driver', 'admin']:
    xs = [x for x in R if x['role'] == role and x['topics']]
    c = collections.Counter(t for x in xs for t in x['topics'])
    print(role, len(xs), c.most_common())
    out['role_' + role] = [len(xs), c.most_common()]
print('forced-use 리뷰:', sum(1 for x in R if x['forced']), '평균별점', round(sum(x['score'] for x in R if x['forced'])/max(1, sum(1 for x in R if x['forced'])), 2))
out['forced'] = [sum(1 for x in R if x['forced'])]
json.dump(out, open(D + r'\analysis_summary.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
print('total reviews', len(R))

print('### core 3종 연도별')
yr = collections.defaultdict(list)
for x in groups['카택스 3종(core)']: yr[x['year']].append(x)
cy=[]
for y in sorted(k for k in yr if k):
    xs = yr[y]; sc = [x['score'] for x in xs]
    row = dict(year=y, n=len(xs), avg=round(sum(sc)/len(sc), 2), low=sum(1 for s in sc if s <= 2))
    cy.append(row); print(row)
out['core3_years']=cy
json.dump(out, open(D + r'\analysis_summary.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
