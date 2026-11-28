"""다운로드 엑셀 양식 점검: 국세청 서식 항목 ①~⑬, 머리 칸, 합계 수식, 실제 값 넣고 계산 확인(LibreOffice 없이 수식 문자열과 파이썬 계산으로 대조)."""
import sys
from pathlib import Path
import openpyxl

ROOT = Path(__file__).resolve().parent.parent
DL = ROOT / "dist" / "downloads"
EXPECT_COMMON = ["①차 종", "②자동차등록번호", "③사용일자\n(요일)", "④사용자", "부서", "성명", "⑤주행 전\n계기판의 거리(㎞)",
                 "⑥주행 후\n계기판의 거리(㎞)", "⑦주행거리\n(㎞)", "업무용 사용거리(㎞)", "⑧출·퇴근용(㎞)", "⑨일반 업무용(㎞)", "⑩비 고", "⑬업무사용비율(⑫/⑪)"]
VARIANT = {
    "logbook-corporate.xlsx": ["사업연도", "법인명", "사업자등록번호", "⑪사업연도 총주행 거리(㎞)", "⑫사업연도 업무용 사용거리(㎞)"],
    "logbook-individual.xlsx": ["과세기간", "상호명", "사업자등록번호", "⑪과세기간 총주행 거리(㎞)", "⑫과세기간 업무용 사용거리(㎞)"],
}
ok = True
for name, extra in VARIANT.items():
    wb = openpyxl.load_workbook(DL / name)
    print(f"== {name}: sheets={wb.sheetnames}")
    ws = wb["운행기록부"]
    texts = {str(c.value) for row in ws.iter_rows(min_row=1, max_row=ws.max_row) for c in row if isinstance(c.value, str)}
    missing = [t for t in EXPECT_COMMON + extra if t not in texts]
    print("  missing labels:", missing or "없음")
    ok &= not missing
    # 수식
    f13 = ws["F13"].value
    last = 13 + 400 - 1
    sum_row = last + 2
    total, biz, ratio = ws[f"D{sum_row}"].value, ws[f"G{sum_row}"].value, ws[f"I{sum_row}"].value
    print("  F13:", f13)
    print(f"  ⑪ D{sum_row}:", total, "| ⑫ G{0}:".format(sum_row), biz, "| ⑬ I{0}:".format(sum_row), ratio, ws[f"I{sum_row}"].number_format)
    exp = [
        f13 == '=IF(AND(ISNUMBER(D13),ISNUMBER(E13)),E13-D13,"")',
        total == f"=SUM(F13:F{last})",
        biz == f"=SUM(G13:H{last})",
        ratio == f'=IF(D{sum_row}>0,G{sum_row}/D{sum_row},"")',
        ws[f"F{last}"].value == f'=IF(AND(ISNUMBER(D{last}),ISNUMBER(E{last})),E{last}-D{last},"")',
        ws["A13"].number_format == "yyyy-mm-dd (aaa)",
    ]
    print("  formula checks:", exp)
    ok &= all(exp)
    print("  freeze:", ws.freeze_panes, "| print titles:", ws.print_title_rows, "| cond fmt:", [str(r.sqref) for r in ws.conditional_formatting])
    how = wb["작성방법"]
    lines = [how.cell(r, 2).value for r in range(3, 13)]
    print("  작성방법 10줄:", len([l for l in lines if l]), "| 9번:", lines[8][:40])

    # 예시 값 넣고 파이썬으로 같은 식 계산 (Excel 재계산 대신)
    rows = [(12400, 12438, 0, 38), (12438, 12462, 24, 0), (12462, 12477, 0, 0)]
    f = [e - s for s, e, _, _ in rows]
    t = sum(f); b = sum(c + g for _, _, c, g in rows)
    print(f"  예시 3줄: ⑦={f} ⑪={t} ⑫={b} ⑬={b/t:.4%}")
print("ALL OK" if ok else "FAIL")
sys.exit(0 if ok else 1)
