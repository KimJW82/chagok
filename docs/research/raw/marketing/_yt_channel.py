import json, re, sys, urllib.request
sys.path.insert(0, ".")
from _yt import HDR, walk, norm, txt
def get(u):
    return urllib.request.urlopen(urllib.request.Request(u, headers=HDR), timeout=30).read().decode("utf-8","replace")
handle = sys.argv[1]; outp = sys.argv[2]
res = {"handle": handle, "tabs": {}}
for tab in ["shorts", "videos"]:
    html = get(f"https://www.youtube.com/{handle}/{tab}?hl=ko&gl=KR")
    data = json.loads(re.search(r"var ytInitialData = (\{.*?\});</script>", html, re.S).group(1))
    if tab == "shorts":
        hdr = json.dumps(data.get("header", {}), ensure_ascii=False)
        res["subscribers"] = (re.findall(r"구독자 [^\"]+?명", hdr) or [None])[0]
        res["video_count"] = (re.findall(r"동영상 [^\"]+?개", hdr) or [None])[0]
        res["title"] = data.get("metadata", {}).get("channelMetadataRenderer", {}).get("title")
        res["description"] = data.get("metadata", {}).get("channelMetadataRenderer", {}).get("description")
    out = []; walk(data, out)
    items = []
    for k, v in out:
        r = norm(k, v)
        if r: items.append(r)
    # richItem videos on /videos use videoRenderer or lockupViewModel
    if tab == "videos" and not items:
        for m in re.finditer(r'"lockupViewModel".*?"contentId":"([\w-]{11})"', html): pass
    res["tabs"][tab] = items
    print(tab, len(items))
json.dump(res, open(outp, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(res["title"], res["subscribers"], res["video_count"])
