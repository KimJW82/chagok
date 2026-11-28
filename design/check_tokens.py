"""design/tokens.css 와 Android Palette(Theme.kt)의 색이 같은지 확인합니다.
실행: python design/check_tokens.py  (다르면 종료 코드 1)"""
import pathlib, re, sys

root = pathlib.Path(__file__).resolve().parent.parent
css = (root / "design" / "tokens.css").read_text(encoding="utf-8")
kt = (root / "android/app/src/main/java/kr/jwstudio/chagok/ui/Theme.kt").read_text(encoding="utf-8")

light, dark = css.split('[data-theme="dark"]', 1)
def css_vars(block):
    return {k: v.lower() for k, v in re.findall(r"(--cg-[\w-]+):\s*(#[0-9a-fA-F]{6})", block)}
L, D = css_vars(light), css_vars(dark)
kt_colors = {k: "#" + v[2:].lower() for k, v in re.findall(r"val (\w+) = Color\(0x([0-9A-Fa-f]{8})\)", kt)}

pairs = {  # Kotlin 이름 : (라이트/다크, CSS 변수)
    "Bone": (L, "--cg-paper"), "Card": (L, "--cg-surface"), "Ink": (L, "--cg-ink"), "Sub": (L, "--cg-ink-2"),
    "Muted": (L, "--cg-muted"), "Line": (L, "--cg-line"), "Track": (L, "--cg-track"), "Orange": (L, "--cg-accent"),
    "OrangeBright": (L, "--cg-orange-bright"), "OrangeCream": (L, "--cg-orange-cream"),
    "TagBg": (L, "--cg-tag-bg"), "TagInk": (L, "--cg-tag-ink"), "Danger": (L, "--cg-red"), "PersonalTone": (L, "--cg-slate"),
    "Hero1": (L, "--cg-hero-1"), "Hero2": (L, "--cg-hero-2"), "Night": (L, "--cg-night"), "HeroLine": (L, "--cg-hero-line"),
    "HeroSub": (L, "--cg-hero-sub"), "HeroMuted": (L, "--cg-hero-muted"), "DrumGap": (L, "--cg-drum-gap"), "PlateCorp": (L, "--cg-plate-corp"),
    "DBg": (D, "--cg-paper"), "DSurface": (D, "--cg-surface"), "DText": (D, "--cg-ink"), "DSub": (D, "--cg-ink-2"),
    "DLine": (D, "--cg-line"), "DTrack": (D, "--cg-track"), "DOrange": (D, "--cg-accent"),
}
bad = [(k, kt_colors.get(k), src.get(var), var) for k, (src, var) in pairs.items() if kt_colors.get(k) != src.get(var)]
for k, a, b, var in bad:
    print(f"불일치: {k}={a}  vs  {var}={b}")
print("토큰 일치" if not bad else f"{len(bad)}개 불일치")
sys.exit(1 if bad else 0)
