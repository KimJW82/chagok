import json, re, sys, urllib.request
sys.path.insert(0, ".")
from _yt import HDR
def get(u): return urllib.request.urlopen(urllib.request.Request(u, headers=HDR), timeout=30).read().decode("utf-8","replace")
html = get("https://www.youtube.com/@cartaxbiz/videos?hl=ko&gl=KR")
data = json.loads(re.search(r"var ytInitialData = (\{.*?\});</script>", html, re.S).group(1))
found=[]
def w(o):
    if isinstance(o, dict):
        if "lockupViewModel" in o:
            v=o["lockupViewModel"]; md=v.get("metadata",{}).get("lockupMetadataViewModel",{})
            title=md.get("title",{}).get("content")
            rows=[]
            for r in md.get("metadata",{}).get("contentMetadataViewModel",{}).get("metadataRows",[]):
                for p in r.get("metadataParts",[]): rows.append(p.get("text",{}).get("content"))
            found.append({"videoId":v.get("contentId"),"title":title,"meta":rows})
        else:
            for x in o.values(): w(x)
    elif isinstance(o, list):
        for x in o: w(x)
w(data)
c=json.load(open("cartax_channel.json",encoding="utf-8")); c["tabs"]["videos"]=found
json.dump(c, open("cartax_channel.json","w",encoding="utf-8"), ensure_ascii=False, indent=1)
for f in found: print(f)
# dates for shorts
def pr(vid):
    h=get(f"https://www.youtube.com/watch?v={vid}&hl=ko")
    m=re.search(r'"publishDate":"([^"]+)"',h); v=re.search(r'"viewCount":"(\d+)"',h)
    return (m.group(1)[:10] if m else None, v.group(1) if v else None)
for s in c["tabs"]["shorts"]:
    s["uploadDate"], s["views_exact"] = pr(s["videoId"])
json.dump(c, open("cartax_channel.json","w",encoding="utf-8"), ensure_ascii=False, indent=1)
for s in c["tabs"]["shorts"]: print(s["uploadDate"], s["views_exact"], s["title"][:50])
