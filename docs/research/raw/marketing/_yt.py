# YouTube search scraper (ytInitialData) - no login
import json, re, sys, urllib.request, urllib.parse, time, datetime

KEYWORDS = ["법인차 절세", "연두색 번호판", "운행일지", "개인사업자 차량 비용처리",
            "법인차 리스 렌트", "업무용승용차 비용", "운행기록부", "법인차 운행기록"]
FILTERS = {"all": None, "shorts": "EgIQCQ%3D%3D"}  # type=Shorts
HDR = {"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36",
       "Accept-Language": "ko-KR,ko;q=0.9", "Cookie": "CONSENT=YES+1; PREF=hl=ko&gl=KR"}

def get(url):
    req = urllib.request.Request(url, headers=HDR)
    return urllib.request.urlopen(req, timeout=30).read().decode("utf-8", "replace")

def txt(o):
    if not o: return None
    if isinstance(o, str): return o
    if "simpleText" in o: return o["simpleText"]
    if "runs" in o: return "".join(r.get("text", "") for r in o["runs"])
    if "content" in o: return o["content"]
    return None

def walk(o, out):
    if isinstance(o, dict):
        for k, v in o.items():
            if k == "videoRenderer":
                out.append(("video", v))
            elif k in ("reelItemRenderer",):
                out.append(("reel", v))
            elif k == "shortsLockupViewModel":
                out.append(("shortsvm", v))
            else:
                walk(v, out)
    elif isinstance(o, list):
        for i in o: walk(i, out)

def parse_views(s):
    if not s: return None
    s = s.replace(",", "").replace("조회수", "").replace("회", "").strip()
    m = re.match(r"([\d.]+)\s*(만|천|억)?", s)
    if not m: return None
    n = float(m.group(1)); u = m.group(2)
    mult = {"천": 1e3, "만": 1e4, "억": 1e8}.get(u, 1)
    return int(n * mult)

def norm(kind, v):
    if kind == "video":
        lt = txt(v.get("lengthText"))
        secs = None
        if lt:
            p = [int(x) for x in lt.split(":") if x.isdigit()]
            secs = 0
            for x in p: secs = secs * 60 + x
        nav = v.get("navigationEndpoint", {}).get("commandMetadata", {}).get("webCommandMetadata", {}).get("url", "")
        is_short = nav.startswith("/shorts/")
        return {"videoId": v.get("videoId"), "title": txt(v.get("title")),
                "channel": txt(v.get("ownerText")), "views_text": txt(v.get("viewCountText")),
                "views": parse_views(txt(v.get("viewCountText"))), "published": txt(v.get("publishedTimeText")),
                "length": lt, "seconds": secs,
                "format": "쇼츠" if (is_short or (secs is not None and secs <= 180 and is_short)) else ("롱폼" if (secs or 0) > 60 else "짧은영상(≤60s, 일반URL)"),
                "url": "https://www.youtube.com" + nav if nav else None}
    if kind == "reel":
        return {"videoId": v.get("videoId"), "title": txt(v.get("headline")), "channel": None,
                "views_text": txt(v.get("viewCountText")), "views": parse_views(txt(v.get("viewCountText"))),
                "published": None, "format": "쇼츠", "url": f"https://www.youtube.com/shorts/{v.get('videoId')}"}
    if kind == "shortsvm":
        ov = v.get("overlayMetadata", {})
        title = ov.get("primaryText", {}).get("content")
        vt = ov.get("secondaryText", {}).get("content")
        vid = None
        try:
            vid = v["onTap"]["innertubeCommand"]["reelWatchEndpoint"]["videoId"]
        except Exception:
            m = re.search(r"shorts_(\w{11})|^([\w-]{11})", v.get("entityId", ""))
            vid = v.get("entityId", "").replace("shorts-shelf-item-", "")
        return {"videoId": vid, "title": title, "channel": None, "views_text": vt, "views": parse_views(vt),
                "published": None, "format": "쇼츠", "url": f"https://www.youtube.com/shorts/{vid}"}

def search(q, sp):
    url = "https://www.youtube.com/results?search_query=" + urllib.parse.quote(q) + "&hl=ko&gl=KR"
    if sp: url += "&sp=" + sp
    html = get(url)
    m = re.search(r"var ytInitialData = (\{.*?\});</script>", html, re.S)
    if not m:
        return url, []
    data = json.loads(m.group(1))
    out = []; walk(data, out)
    res, seen = [], set()
    for k, v in out:
        r = norm(k, v)
        if r and r["videoId"] and r["videoId"] not in seen:
            seen.add(r["videoId"]); r["source"] = k; res.append(r)
    return url, res

if __name__ == "__main__":
    result = {"collected_at": datetime.datetime.now().isoformat(timespec="seconds"),
              "method": "youtube.com/results ytInitialData 파싱 (비로그인, hl=ko gl=KR). 'all'=관련성순 기본검색, 'shorts'=sp=EgIQCQ%3D%3D(유형:Shorts)",
              "keywords": {}}
    for q in KEYWORDS:
        result["keywords"][q] = {}
        for fname, sp in FILTERS.items():
            try:
                url, res = search(q, sp)
            except Exception as e:
                url, res = None, []; print("ERR", q, fname, e)
            result["keywords"][q][fname] = {"url": url, "count": len(res[:20]), "items": res[:20]}
            print(q, fname, len(res))
            time.sleep(1.5)
    json.dump(result, open(sys.argv[1], "w", encoding="utf-8"), ensure_ascii=False, indent=1)
