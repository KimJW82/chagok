# Enrich youtube.json with channel / exact upload date / exact views via watch page playerResponse
import json, re, sys, urllib.request
from concurrent.futures import ThreadPoolExecutor
sys.path.insert(0, ".")
from _yt import HDR

path = sys.argv[1]
d = json.load(open(path, encoding="utf-8"))
ids = set()
for q, fs in d["keywords"].items():
    for f, blk in fs.items():
        for it in blk["items"]:
            ids.add(it["videoId"])
print("unique", len(ids))

def fetch(vid):
    try:
        req = urllib.request.Request(f"https://www.youtube.com/watch?v={vid}&hl=ko&gl=KR", headers=HDR)
        html = urllib.request.urlopen(req, timeout=30).read().decode("utf-8", "replace")
        m = re.search(r"var ytInitialPlayerResponse = (\{.*?\});(?:var|</script>)", html, re.S)
        pr = json.loads(m.group(1))
        vd = pr.get("videoDetails", {}); mf = pr.get("microformat", {}).get("playerMicroformatRenderer", {})
        return vid, {"channel": vd.get("author"), "channelId": vd.get("channelId"),
                     "views_exact": int(vd["viewCount"]) if vd.get("viewCount") else None,
                     "lengthSeconds": int(vd["lengthSeconds"]) if vd.get("lengthSeconds") else None,
                     "uploadDate": (mf.get("publishDate") or mf.get("uploadDate") or "")[:10],
                     "channelHandle": mf.get("ownerProfileUrl")}
    except Exception as e:
        return vid, {"err": str(e)[:100]}

with ThreadPoolExecutor(8) as ex:
    meta = dict(ex.map(fetch, sorted(ids)))
print("errors", sum(1 for v in meta.values() if "err" in v))
for q, fs in d["keywords"].items():
    for f, blk in fs.items():
        for it in blk["items"]:
            m = meta.get(it["videoId"], {})
            if "err" in m: it["enrich_error"] = m["err"]; continue
            it["channel"] = m["channel"] or it.get("channel")
            it["channelId"] = m["channelId"]; it["channelHandle"] = m["channelHandle"]
            if m["views_exact"] is not None: it["views"] = m["views_exact"]
            it["uploadDate"] = m["uploadDate"]; it["seconds"] = m["lengthSeconds"]
            if it["source"] == "video" and "/shorts/" not in (it.get("url") or ""):
                it["format"] = "롱폼" if (m["lengthSeconds"] or 0) > 180 else "짧은 일반영상"
            else:
                it["format"] = "쇼츠"
d["enriched"] = "각 영상 watch 페이지의 ytInitialPlayerResponse(videoDetails.viewCount, microformat.publishDate)로 채널·정확 조회수·업로드일 보강"
json.dump(d, open(path, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
