"""엑셀 양식에 예시 값을 넣고 LibreOffice로 실제 재계산해 ⑦·⑪·⑫·⑬ 결과를 확인한다."""
import csv
import shutil
import subprocess
import sys
import tempfile
from datetime import date
from pathlib import Path

import openpyxl

ROOT = Path(__file__).resolve().parent.parent
SOFFICE = r"C:\Program Files\LibreOffice\program\soffice.exe"
rows = [  # 날짜, 부서, 성명, ⑤, ⑥, ⑦(직접), ⑧, ⑨, ⑩
    (date(2027, 1, 4), "영업팀", "홍길동", 12400, 12438, None, 0, 38, "거래처 방문"),
    (date(2027, 1, 5), "영업팀", "홍길동", 12438, 12462, None, 24, 0, ""),
    (date(2027, 1, 9), "영업팀", "홍길동", 12462, 12477, None, 0, 0, "개인 용무"),
    (date(2027, 1, 11), "영업팀", "김철수", None, None, 41.5, 0, 41.5, "같은 날 2회, ⑦에 합계만"),
    (date(2027, 1, 12), "영업팀", "김철수", 12518.5, 12530, None, 0, 20, "⑧+⑨>⑦ 확인용"),
]
ok = True
for name in ["logbook-corporate.xlsx", "logbook-individual.xlsx"]:
    tmp = Path(tempfile.mkdtemp())
    src = tmp / name
    shutil.copy(ROOT / "dist" / "downloads" / name, src)
    wb = openpyxl.load_workbook(src)
    ws = wb["운행기록부"]
    for i, (d, dept, who, s, e, direct, c, g, memo) in enumerate(rows):
        r = 13 + i
        ws.cell(r, 1, d); ws.cell(r, 2, dept); ws.cell(r, 3, who)
        if s is not None: ws.cell(r, 4, s)
        if e is not None: ws.cell(r, 5, e)
        if direct is not None: ws.cell(r, 6, direct)
        ws.cell(r, 7, c); ws.cell(r, 8, g); ws.cell(r, 9, memo)
    wb.save(src)
    subprocess.run([SOFFICE, "--headless", "--convert-to", "csv:Text - txt - csv (StarCalc):44,34,76,1,,0,false,true,false,false,false,1", "--outdir", str(tmp), str(src)],
                   check=True, capture_output=True, timeout=120)
    out = next(tmp.glob("*운행기록부*.csv"), None) or next(tmp.glob("*.csv"))
    data = list(csv.reader(open(out, encoding="utf-8")))
    seventh = [data[12 + i][5] for i in range(len(rows))]
    total, biz, ratio = data[413][3], data[413][6], data[413][8]
    dates = [data[12 + i][0] for i in range(2)]
    print(f"== {name}\n  ③ 표시: {dates}\n  ⑦: {seventh}\n  ⑪={total} ⑫={biz} ⑬={ratio}")
    # 손계산: ⑦ = 38, 24, 15, 41.5, 11.5 → ⑪ 130.0, ⑫ = 38+24+0+41.5+20 = 123.5, ⑬ = 95.00%
    num = lambda s: float(s.replace(",", "").replace("%", "")) / (100 if s.endswith("%") else 1)
    exp_ok = abs(num(total) - 130) < 1e-9 and abs(num(biz) - 123.5) < 1e-9 and abs(num(ratio) - 0.95) < 1e-9 and seventh == ["38", "24", "15", "41.5", "11.5"]
    print("  손계산(⑪ 130.0, ⑫ 123.5, ⑬ 95.00%)과 일치:", exp_ok)
    ok &= exp_ok
print("ALL OK" if ok else "FAIL")
sys.exit(0 if ok else 1)
