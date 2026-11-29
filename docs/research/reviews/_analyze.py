# 리뷰 불만·칭찬 주제 분류 (키워드 규칙 + 직접 읽고 보정한 수동 태그)
# 출력: _review_tags_kr.csv, _topics_kr.csv, _topics_en.csv, _app_summary.csv
import json, re, csv, os, collections, datetime

HERE = os.path.dirname(os.path.abspath(__file__))
CUT = "2025-11-29"  # 최근 12개월 시작

KR_APPS = {
    'com.cartax.voj': '카택스(개인)', 'com.cartax.vojbiz': '카택스 비즈', 'com.cartax.vojoil': '카택스 oil',
    'com.cartax.vojshinsegaefood': '카택스 신세계', 'com.finedigital.finemileagelog': '파인운행기록부',
    'com.biple.driving.daily': '비플 운행일지', 'com.lguplus.fms': 'U+커넥트', 'com.lguplus.tracking': 'U+차량관제',
    'com.hyundaicapital.fms.and.corp': '현대캐피탈 법인오토케어', 'com.skr.smartlink': 'SK 스마트링크',
    'ai.umosone.fms.pleosfleet': 'Pleos Fleet', 'com.clout.companycar': '회사차', 'org.bizcarrecord': '업무용승용차 운행기록부(엑시스)',
    'com.poza07.golog': '오도', 'com.eonsoft.CarNoteV3': '차계부(EONSOFT)', 'com.loading.groot': '핸들링(택시·화물)',
}
EN_APPS = {
    'com.driversnote.driversnote': 'Driversnote', 'com.everlance': 'Everlance', 'com.mobiledatalabs.mileiq': 'MileIQ',
    'pl.gswierczynski.motolog': 'motolog', 'com.bizlog.triplog': 'TripLog',
}

# ---- 불만 주제(1~3점 위주, 4~5점 안의 불만 문장도 포함) ----
KR_NEG = {
    '자동 시작·종료 실패': r'자동(실행|기록|운행|시작|연결|으로 운행시작)?[^.]{0,12}(안\s?되|안됩|안돼|못하|인식\s?못|안 됐|안됐|되지 않)|인식을? 못|수동으로 (켜|기록|해)|자동종료가 전혀|시작과 종료를 인식',
    '배터리 소모': r'배터리|밧데리|베터리',
    '상시 알림·백그라운드(감시 느낌)': r'상단바|퀵패널|상태바|백그라운드|추적당|감시|사찰|족쇄|노예|항상\s?(사용|허용|백그라운드)|위치 항상|상시 허용|위치 추적',
    '과도한 권한 요구': r'권한|생체정보|사진은 왜|연락처|전화번호부|앱위에 그리기',
    '거리 오차': r'km 차이|키로 ?수가 맞지|키로수.*(다릅|안 ?맞)|실거리와|실 주행거리와|오차|0km|0으로 나오|1키로 상승|1km 이하|소숫점|터널|일직선|1185|안맞고',
    '로그인·접속·서버 장애': r'로그인|접속|인터넷 ?연결|전송오류|먹통|연결도 안되|실행이 안되|실행안됨|실행 안됨|안 열려|안열려|시작하기 클릭',
    '데이터 유실': r'사라지|사라졌|사라져|날라갔|날아갔|삭제됨|삭제가 됩|저장기록이 없|저장되지 않|기록이 사라|파일이 없',
    '기기 변경·라이선스·관리자 승인': r'기기\s?변경|기변|폰 교체|전화기 바꾼|폰을 바꾼|휴대폰 변경|라이센스|라이선스|관리자의 승인|관리자 승인',
    '앱 오류·튕김·느림': r'튕|강제종료|멈추|멈춤|오류|에러|버그|크래시|Crash|느리|렉|버벅|응답하지|꺼집|꺼지거나|먹통',
    '인증·비밀번호 정책 불편': r'비밀번호|비번|인증번호|인증이 안|휴대폰인증|휴대폰 인증|인증 넘|인증서',
    '여러 차량·공용차·중복 실행': r'여러 ?대|2대|두대|3대|1대 밖에|여러명|여러 부서|공용|중복으로|다른 사람이 키고|동기화되면|합쳐야',
    '가로 모드·태블릿·폴더블': r'가로\s?모드|가로모드|갤럭시 탭|외부디스플레이|플립',
    '엑셀·운행기록 출력 문제': r'엑[셀젤].{0,10}(튕|안|삭제)|다운로드가 안|운행 기록 다운로드|어디에서 출력|저장해도 파일',
    '주소·지명 오류': r'주소가|흥덕구|이름이 표시 안|주차장 위치',
    '개인 사용 불가·가입 복잡': r'개인은 사용|개인용|회사코드|코드 입력|회원가입은 pc|회원가입 화면|사용자등록요청|카드등록|가입할때부터|공개 회원가입',
    '거슬리는 알림·팝업·음성': r'팝업|음성|소리끄|알림오는|알림이 ?항상|알림을 띄우|알림창|미사용 알림|알림문자|절전모드 해제하라|1초마다',
    '광고': r'광고',
    '연동 기기 미지원(내비·OBD·안드로이드오토)': r'모델|BF\d|Q100|Monst|안드로이드 ?오토|안드로이드올인원|블루링크|커넥티드|커넥트연동|기아차 앱',
    '고객지원 무응답': r'답이전혀|reaction|상담원 휴가|담당자는 출근|대응 엉망|개선할 생각이 없|모니터링 안하',
    '무료 한도(운행 5건 등)': r'5건|5회',
}
# 키워드로 잡기 어려운 리뷰는 직접 읽고 태그를 붙임: (app, at, 앞 12글자) -> 추가 태그
MANUAL = {
    ('com.cartax.vojbiz', '2026-03-21'): ['배터리 소모', '상시 알림·백그라운드(감시 느낌)', '과도한 권한 요구'],
    ('com.cartax.vojbiz', '2025-09-01'): ['상시 알림·백그라운드(감시 느낌)'],
    ('com.cartax.vojbiz', '2024-11-22'): ['데이터 유실'],
    ('com.cartax.voj', '2022-07-09'): ['거리 오차'],
    ('com.cartax.voj', '2023-01-12'): ['자동 시작·종료 실패'],
    ('com.cartax.voj', '2020-11-26'): ['자동 시작·종료 실패'],
    ('com.cartax.voj', '2021-11-29'): ['자동 시작·종료 실패'],
    ('com.cartax.vojbiz', '2026-09-23'): ['자동 시작·종료 실패'],
    ('com.cartax.vojbiz', '2026-10-23'): ['자동 시작·종료 실패'],
    ('com.skr.smartlink', '2025-03-05'): ['앱 오류·튕김·느림'],
}
KR_POS = {
    '자동 기록이 편함(블루투스·시동)': r'자동|블루투스|시동',
    '손으로 안 써도 됨·간편': r'편리|편하|간편|간단|쉽|수기|손으로 안|해방',
    '무료·광고 없음': r'무료|공짜|광고도 없',
    '국세청 엑셀 바로': r'국세청|엑셀',
    '거리 정확·수정 쉬움': r'오차가 거의|정확|수정도 편|수정 가능',
    '친절·빠른 고객지원': r'친절|상담|답변|피드백|고객센터|전화주셔',
    '관리자(회계) 편의·여러 대 관리': r'관리자|회계|여러대|차량관리|정산|배차',
}

EN_NEG = {
    'Missed / not auto-detecting trips': r"(not|n't|stopped|stop|fail\w*|never)\s+(\w+\s+){0,3}(track|detect|record|log|pick|captur)|miss(es|ed|ing)? (trips|drives|a lot)|missing trips|half my trips",
    'Battery drain': r'battery|drain',
    'Inaccurate distance / GPS': r'inaccurat|wrong (distance|mileage)|short(er)? than|miles off|straight line|gps (is|was)? ?(off|wrong|bad)|less miles|fewer miles|underreport|accurac',
    'Phantom/wrong trips (passenger, walking, splits)': r'phantom|passenger|walking|split|broke(n)? (up|into)|ghost|bus|train|not driving|wasn.t driving|merge',
    'Subscription/billing/price': r'subscri|charg|billing|refund|price|pricing|expensive|paid|pay |payment|renew|cancel',
    'Free-tier limit / paywall': r'free (version|plan|tier)|limit|paywall|only \d+ (free )?(trips|drives)|premium',
    'Login/sync/data loss': r'log ?in|sign ?in|sync|lost (all|my)|data (loss|lost|gone)|disappear|deleted|wiped|gone',
    'Bugs/crashes/slow': r'crash|bug|glitch|freez|slow|lag|not working|doesn.t work|does not work|broken',
    'Customer support unresponsive': r'support|customer service|no response|never (heard|respond)|email(ed)?',
    'Persistent notification / privacy': r'notification|privacy|always on location|track(s|ing)? me|spy',
    'Reports/export problems': r'report|export|pdf|csv|excel|spreadsheet',
    'Manual classify burden / UX': r'swip|classif|categor|confusing|interface|ui\b|cumbersome|tedious',
    'Ads': r'\bads?\b|advert',
}


def load(aid, en=False):
    p = os.path.join(HERE, f"{aid}{'.en' if en else ''}.json")
    return json.load(open(p, encoding='utf-8')) if os.path.exists(p) else []


def tag(text, rules):
    return [k for k, p in rules.items() if re.search(p, text, re.I)]


def main():
    rows, topic_cnt, topic_recent, topic_apps = [], collections.Counter(), collections.Counter(), collections.defaultdict(collections.Counter)
    pos_cnt, pos_apps = collections.Counter(), collections.defaultdict(collections.Counter)
    app_sum = []
    for aid, name in KR_APPS.items():
        d = load(aid)
        if not d:
            continue
        lowrec = [r for r in d if r['at'] >= CUT]
        app_sum.append({
            'app': name, 'id': aid, 'reviews': len(d),
            'avg_all': round(sum(r['score'] for r in d) / len(d), 2),
            'n_last12m': len(lowrec),
            'avg_last12m': round(sum(r['score'] for r in lowrec) / len(lowrec), 2) if lowrec else '',
            'low_1_2': sum(1 for r in d if r['score'] <= 2),
            'reply_rate_low': f"{sum(1 for r in d if r['score']<=2 and r['reply'])}/{sum(1 for r in d if r['score']<=2)}",
            'last_reply': max([r['at'] for r in d if r['reply']] or ['-']),
            'first': min(r['at'] for r in d), 'last': max(r['at'] for r in d),
        })
        for r in d:
            t = r['text']
            neg = tag(t, KR_NEG) if r['score'] <= 4 else [k for k in tag(t, KR_NEG) if k in ('자동 시작·종료 실패', '거리 오차', '데이터 유실', '배터리 소모')
                                                         and re.search(r'안\s?되|안돼|못|차이|사라|닳', t)]
            neg = sorted(set(neg + MANUAL.get((aid, r['at']), [])))
            pos = tag(t, KR_POS) if r['score'] >= 4 else []
            rows.append({'app': name, 'id': aid, 'score': r['score'], 'at': r['at'], 'neg': '|'.join(neg), 'pos': '|'.join(pos), 'text': t})
            for k in neg:
                topic_cnt[k] += 1; topic_apps[k][name] += 1
                if r['at'] >= CUT:
                    topic_recent[k] += 1
            for k in pos:
                pos_cnt[k] += 1; pos_apps[k][name] += 1
    with open(os.path.join(HERE, '_review_tags_kr.csv'), 'w', encoding='utf-8-sig', newline='') as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0].keys())); w.writeheader(); w.writerows(rows)
    with open(os.path.join(HERE, '_topics_kr.csv'), 'w', encoding='utf-8-sig', newline='') as f:
        w = csv.writer(f); w.writerow(['구분', '주제', '전체 건수', '최근12개월', '앱별'])
        for k, v in topic_cnt.most_common():
            w.writerow(['불만', k, v, topic_recent[k], '; '.join(f'{a} {n}' for a, n in topic_apps[k].most_common())])
        for k, v in pos_cnt.most_common():
            w.writerow(['칭찬', k, v, '', '; '.join(f'{a} {n}' for a, n in pos_apps[k].most_common())])
    with open(os.path.join(HERE, '_app_summary.csv'), 'w', encoding='utf-8-sig', newline='') as f:
        w = csv.DictWriter(f, fieldnames=list(app_sum[0].keys())); w.writeheader(); w.writerows(app_sum)
    # 영어
    en_cnt, en_apps, en_rows = collections.Counter(), collections.defaultdict(collections.Counter), 0
    for aid, name in EN_APPS.items():
        for r in load(aid, True):
            en_rows += 1
            for k in tag(r['text'], EN_NEG):
                en_cnt[k] += 1; en_apps[k][name] += 1
    with open(os.path.join(HERE, '_topics_en.csv'), 'w', encoding='utf-8-sig', newline='') as f:
        w = csv.writer(f); w.writerow(['topic', 'count(of %d low reviews)' % en_rows, 'by app'])
        for k, v in en_cnt.most_common():
            w.writerow([k, v, '; '.join(f'{a} {n}' for a, n in en_apps[k].most_common())])
    print('KR rows', len(rows), 'EN rows', en_rows)
    for k, v in topic_cnt.most_common():
        print('NEG', v, topic_recent[k], k, dict(topic_apps[k].most_common(4)))
    for k, v in pos_cnt.most_common():
        print('POS', v, k, dict(pos_apps[k].most_common(4)))
    for k, v in en_cnt.most_common():
        print('EN', v, k, dict(en_apps[k]))
    for a in app_sum:
        print(a)


if __name__ == '__main__':
    main()
