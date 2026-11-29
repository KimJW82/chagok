# 경쟁 앱 메타·리뷰 수집 (Google Play 공개 데이터, google_play_scraper)
# 사용: python _collect.py   (요청 사이 1~2초 대기)
import json, time, os, sys
from google_play_scraper import app, reviews, Sort

HERE = os.path.dirname(os.path.abspath(__file__))

KR = [
    "com.cartax.voj", "com.cartax.vojbiz", "com.cartax.vojoil", "com.cartax.vojshinsegaefood",
    "com.finedigital.finemileagelog", "com.biple.driving.daily", "com.ippp.biple.driving.daily.aos",
    "mureung.obdproject.biz", "com.lguplus.fms", "com.lguplus.tracking",
    "com.hyundaicapital.fms.and.corp", "com.skr.smartlink", "ai.umosone.fms.pleosfleet",
    "kr.wedrive.keyDotFleet.app", "com.clout.companycar", "kr.co.carlog.app",
    "com.vehiclelog.lifelog", "org.bizcarrecord", "com.drivelog2.drivelog", "com.poza07.golog",
    "kr.co.smartgauge", "roadbook.car", "kr.carjung.mobile", "com.eonsoft.CarNoteV3",
    "com.loading.groot", "com.goyo.drivelog", "com.sangho.iter",
    "biz.cloudex.android.mileage_log_pro", "com.rubanlab.chagok", "com.bizlog.app",
]
FOREIGN = [
    "com.driversnote.driversnote", "com.everlance", "com.mobiledatalabs.mileiq",
    "pl.gswierczynski.motolog", "com.bizlog.triplog",
]


def conv(r):
    return {
        "score": r["score"],
        "at": r["at"].strftime("%Y-%m-%d") if r.get("at") else None,
        "text": (r.get("content") or "").strip(),
        "thumbs": r.get("thumbsUpCount", 0),
        "ver": r.get("reviewCreatedVersion"),
        "reply": bool(r.get("replyContent")),
        "reply_text": (r.get("replyContent") or "")[:300] or None,
    }


def all_reviews(appid, lang, country, cap=3000, score=None, per=200):
    out, token = [], None
    while len(out) < cap:
        try:
            if token is None:
                res, token = reviews(appid, lang=lang, country=country, sort=Sort.NEWEST,
                                     count=min(per, cap - len(out)), filter_score_with=score)
            else:
                res, token = reviews(appid, continuation_token=token)
        except Exception as e:
            print("  ERR", appid, e)
            break
        out.extend(res)
        time.sleep(1.2)
        if not res or token is None or not getattr(token, "token", None):
            break
    return out


def meta(appid, lang="ko", country="kr"):
    try:
        a = app(appid, lang=lang, country=country)
    except Exception as e:
        return {"id": appid, "error": str(e)}
    keep = ["title", "developer", "developerWebsite", "score", "ratings", "reviews", "histogram",
            "installs", "realInstalls", "free", "price", "offersIAP", "inAppProductPrice",
            "genre", "released", "lastUpdatedOn", "updated", "version", "containsAds",
            "summary", "description", "contentRating", "url"]
    d = {"id": appid}
    for k in keep:
        v = a.get(k)
        if k == "description" and v:
            v = v[:4000]
        d[k] = v
    return d


if __name__ == "__main__":
    which = sys.argv[1] if len(sys.argv) > 1 else "all"
    metas = {}
    mpath = os.path.join(HERE, "_apps_meta.json")
    if os.path.exists(mpath):
        metas = json.load(open(mpath, encoding="utf-8"))
    if which in ("all", "kr"):
        for aid in KR:
            m = meta(aid); metas[aid] = m; time.sleep(1.0)
            rv = all_reviews(aid, "ko", "kr")
            rows = [conv(r) for r in rv]
            json.dump(rows, open(os.path.join(HERE, f"{aid}.json"), "w", encoding="utf-8"),
                      ensure_ascii=False, indent=0)
            print(aid, "|", m.get("title"), "| ratings", m.get("ratings"), "| reviews saved", len(rows))
            json.dump(metas, open(mpath, "w", encoding="utf-8"), ensure_ascii=False, indent=1, default=str)
    if which in ("all", "foreign"):
        for aid in FOREIGN:
            m = meta(aid, "en", "us"); metas[aid] = m; time.sleep(1.0)
            rows = []
            for sc, n in ((1, 80), (2, 60), (3, 60)):
                rows += [conv(r) for r in all_reviews(aid, "en", "us", cap=n, score=sc, per=n)]
            json.dump(rows, open(os.path.join(HERE, f"{aid}.en.json"), "w", encoding="utf-8"),
                      ensure_ascii=False, indent=0)
            print(aid, "|", m.get("title"), "| ratings", m.get("ratings"), "| low reviews saved", len(rows))
            json.dump(metas, open(mpath, "w", encoding="utf-8"), ensure_ascii=False, indent=1, default=str)
