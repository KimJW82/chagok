"""차곡 마크·스플래시 리소스 생성기.
마크: 차곡차곡 쌓인 기록 3줄(아래 흰 44 · 가운데 흰 34 · 위 주황 22, 왼쪽 x=31 정렬, 높이 9, 간격 5) — 108 단위 뷰포트.
스플래시 AVD의 낙하 키프레임은 ui/Intro.kt 의 dropY()/dropAlpha() 와 같은 식에서 뽑는다(인트로가 같은 시간축으로 이어받음).
실행: python android/scripts/gen_splash.py
"""
import math, pathlib

RES = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res"
BARS = [  # (name, x, y, w, color)
    ("b1", 31, 63, 44, "#FFFFFF"),
    ("b2", 31, 49, 34, "#FFFFFF"),
    ("b3", 31, 35, 22, "#FF7A3D"),
]
H = 9
START = [0, 120, 240]
DUR = 420
FROM = -46.0


def drop_y(x):
    if x < 0.5:
        return FROM * (1 - (x / 0.5) ** 2)
    u = (x - 0.5) / 0.5
    return -14 * math.exp(-3.5 * u) * abs(math.sin(2 * math.pi * u))


def pill(x, y, w, h=H):
    r = h / 2
    return (f"M{x + r:g},{y:g}h{w - 2 * r:g}a{r:g},{r:g} 0 0 1 0,{h:g}h{-(w - 2 * r):g}"
            f"a{r:g},{r:g} 0 0 1 0,{-h:g}z")


def write(rel, text):
    p = RES / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text, encoding="utf-8")
    print("wrote", p.relative_to(RES))


# 정지 마크(스플래시 AVD 대상): 처음엔 위로 올라가 있고 투명
groups = "\n".join(
    f'    <group android:name="{n}" android:translateY="{FROM:g}">\n'
    f'        <path android:name="{n}p" android:fillColor="{c}" android:fillAlpha="0" android:pathData="{pill(x, y, w)}"/>\n'
    f'    </group>' for n, x, y, w, c in BARS)
write("drawable/splash_mark.xml", f'''<?xml version="1.0" encoding="utf-8"?>
<!-- 스플래시 마크: 차곡차곡 쌓이는 기록 3줄. scripts/gen_splash.py 가 만든 파일 -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
{groups}
</vector>
''')

N = 20
targets = []
for i, (n, x, y, w, c) in enumerate(BARS):
    kf = "\n".join(
        f'                    <keyframe android:fraction="{k / N:.2f}" android:value="{drop_y(k / N):.2f}"/>' for k in range(N + 1))
    targets.append(f'''    <target android:name="{n}">
        <aapt:attr name="android:animation">
            <objectAnimator android:duration="{DUR}" android:startOffset="{START[i]}" android:interpolator="@android:interpolator/linear">
                <propertyValuesHolder android:propertyName="translateY">
{kf}
                </propertyValuesHolder>
            </objectAnimator>
        </aapt:attr>
    </target>
    <target android:name="{n}p">
        <aapt:attr name="android:animation">
            <objectAnimator android:propertyName="fillAlpha" android:valueFrom="0" android:valueTo="1"
                android:startOffset="{START[i]}" android:duration="{int(DUR * 0.25)}" android:interpolator="@android:interpolator/linear"/>
        </aapt:attr>
    </target>''')
write("drawable/splash_mark_anim.xml", '''<?xml version="1.0" encoding="utf-8"?>
<!-- 기록 3줄이 아래부터 하나씩 떨어져 쌓인다(흰·흰·주황, 660ms). scripts/gen_splash.py 가 만든 파일 -->
<animated-vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt" android:drawable="@drawable/splash_mark">
''' + "\n".join(targets) + "\n</animated-vector>\n")

# 앱 아이콘 전경(정지) + 단색(테마 아이콘)
paths = "\n".join(f'    <path android:fillColor="{c}" android:pathData="{pill(x, y, w)}"/>' for n, x, y, w, c in BARS)
write("drawable/ic_launcher_foreground.xml", f'''<?xml version="1.0" encoding="utf-8"?>
<!-- 앱 아이콘: 차콜 바탕 위 쌓인 기록 3줄(흰·흰·주황) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
{paths}
</vector>
''')
mono = "\n".join(f'    <path android:fillColor="#FFFFFFFF" android:pathData="{pill(x, y, w)}"/>' for n, x, y, w, c in BARS)
write("drawable/ic_launcher_monochrome.xml", f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
{mono}
</vector>
''')
write("drawable/ic_launcher_background.xml", '''<?xml version="1.0" encoding="utf-8"?>
<!-- 앱 아이콘 바탕: 차콜(스플래시와 같은 색) -->
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="@color/night" />
</shape>
''')
# 상태 표시줄 아이콘(24dp): 같은 3줄을 24 단위로
s = 24 / 108 * 1.9
cx = 54
stat = []
for n, x, y, w, c in BARS:
    X = 12 + (x - cx) * s
    Y = 12 + (y + H / 2 - 53.5) * s - H * s / 2
    stat.append(pill(round(X, 2), round(Y, 2), round(w * s, 2), round(H * s, 2)))
write("drawable/ic_stat_tracking.xml", f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FFFFFFFF" android:pathData="{' '.join(stat)}"/>
</vector>
''')
