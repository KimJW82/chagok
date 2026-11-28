// 국세청 고시 별지 서식 「업무용승용차 운행기록부」의 항목(①~⑬)을 담은 엑셀 양식을 빌드 때 직접 만든다.
// 근거: 국세청고시 제2025-8호(법인), 제2025-5호(개인사업자). 서식의 칸 이름과 작성방법 문구는 고시 원문을 옮겼다.
// 다른 회사의 양식 파일을 복사하지 않는다.
import ExcelJS from 'exceljs';
import { mkdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const site = JSON.parse(readFileSync(join(root, 'site.config.json'), 'utf8'));
const outDir = join(root, 'public', 'downloads');
mkdirSync(outDir, { recursive: true });

const DATA_ROWS = 400;
const FIRST = 13;
const LAST = FIRST + DATA_ROWS - 1;
const SUM_LABEL = LAST + 1;
const SUM_VALUE = LAST + 2;

const C = {
  sign: 'FF0B6B4F',
  tint: 'FFE3F1EC',
  line: 'FFB9C2BD',
  gray: 'FFADADAD',
  paper: 'FFF6F7F5',
  lane: 'FFFFE9A6',
  asphalt: 'FF1E2328',
  road: 'FF5F6873',
};
const FONT = 'Malgun Gothic';
const thin = { style: 'thin', color: { argb: C.line } };
const box = { top: thin, left: thin, bottom: thin, right: thin };
const fill = (argb) => ({ type: 'pattern', pattern: 'solid', fgColor: { argb } });

const VARIANTS = {
  corp: {
    file: 'logbook-corporate.xlsx',
    periodLabel: '사업연도',
    nameLabel: '법인명',
    periodWord: '사업연도',
    notice: '국세청고시 제2025-8호 「업무용승용차 운행기록 방법에 관한 고시」(법인세법) 별지 서식',
    howTo9: '⑨ 업무용 사용거리 중 제조·판매시설 등 해당 법인의 사업장 방문, 거래처·대리점 방문, 회의 참석, 판촉 활동, 업무관련 교육·훈련 등 일반업무용 사용거리를 적습니다.',
  },
  individual: {
    file: 'logbook-individual.xlsx',
    periodLabel: '과세기간',
    nameLabel: '상호명',
    periodWord: '과세기간',
    notice: '국세청고시 제2025-5호 「업무용승용차 운행기록 방법에 관한 고시」(소득세법) 별지 서식',
    howTo9: '⑨ 업무용 사용거리 중 제조·판매시설 등 해당 업체의 사업장 방문, 거래처·대리점 방문, 회의 참석, 판촉 활동, 업무관련 교육·훈련 등 일반업무용 사용거리를 적습니다.',
  },
};

function header(cell, text, opts = {}) {
  cell.value = text;
  cell.font = { name: FONT, bold: true, size: 10, color: { argb: C.asphalt } };
  cell.alignment = { horizontal: 'center', vertical: 'middle', wrapText: true };
  cell.fill = fill(opts.fill ?? C.tint);
  cell.border = box;
}

function buildLogSheet(wb, v) {
  const ws = wb.addWorksheet('운행기록부', {
    views: [{ state: 'frozen', ySplit: 12, xSplit: 1, showGridLines: false }],
    pageSetup: {
      paperSize: 9,
      orientation: 'landscape',
      fitToPage: true,
      fitToWidth: 1,
      fitToHeight: 0,
      printTitlesRow: '10:12',
      margins: { left: 0.4, right: 0.4, top: 0.5, bottom: 0.5, header: 0.2, footer: 0.2 },
    },
    headerFooter: { oddFooter: `&L${site.name} 무료 양식 (세무 자문 아님)&R&P / &N` },
  });
  ws.columns = [
    { width: 17 }, // A ③
    { width: 12 }, // B ④ 부서
    { width: 11 }, // C ④ 성명
    { width: 15 }, // D ⑤
    { width: 15 }, // E ⑥
    { width: 14 }, // F ⑦
    { width: 13 }, // G ⑧
    { width: 13 }, // H ⑨
    { width: 26 }, // I ⑩
  ];

  // 머리
  ws.mergeCells('A1:I1');
  const t = ws.getCell('A1');
  t.value = '업무용승용차 운행기록부';
  t.font = { name: FONT, bold: true, size: 18, color: { argb: C.asphalt } };
  t.alignment = { horizontal: 'center', vertical: 'middle' };
  ws.getRow(1).height = 34;

  const label = (addr, text) => {
    const c = ws.getCell(addr);
    c.value = text;
    c.font = { name: FONT, bold: true, size: 10 };
    c.alignment = { horizontal: 'center', vertical: 'middle' };
    c.fill = fill(C.tint);
    c.border = box;
  };
  const input = (range, note) => {
    ws.mergeCells(range);
    const c = ws.getCell(range.split(':')[0]);
    c.border = box;
    c.alignment = { horizontal: 'center', vertical: 'middle' };
    c.font = { name: FONT, size: 10 };
    if (note) c.note = note;
    for (const a of range.split(':')) ws.getCell(a).border = box;
  };
  label('A2', v.periodLabel);
  input('B2:D2', `예: 2027-01-01 ~ 2027-12-31`);
  label('F2', v.nameLabel);
  input('G2:I2');
  label('F3', '사업자등록번호');
  input('G3:I3');
  ws.getRow(2).height = 22;
  ws.getRow(3).height = 22;

  const section = (addr, text) => {
    const c = ws.getCell(addr);
    c.value = text;
    c.font = { name: FONT, bold: true, size: 11, color: { argb: C.sign } };
  };
  section('A5', '1. 기본정보');
  ws.mergeCells('A6:B6');
  header(ws.getCell('A6'), '①차 종');
  ws.mergeCells('C6:E6');
  header(ws.getCell('C6'), '②자동차등록번호');
  input('A7:B7');
  input('C7:E7');
  ws.getRow(7).height = 22;

  section('A9', '2. 업무용 사용비율 계산');
  const merges = [
    ['A10:A12', '③사용일자\n(요일)'],
    ['B10:C11', '④사용자'],
    ['D10:I10', '운 행 내 역'],
    ['D11:D12', '⑤주행 전\n계기판의 거리(㎞)'],
    ['E11:E12', '⑥주행 후\n계기판의 거리(㎞)'],
    ['F11:F12', '⑦주행거리\n(㎞)'],
    ['G11:H11', '업무용 사용거리(㎞)'],
    ['I11:I12', '⑩비 고'],
  ];
  for (const [range, text] of merges) {
    ws.mergeCells(range);
    header(ws.getCell(range.split(':')[0]), text);
  }
  header(ws.getCell('B12'), '부서');
  header(ws.getCell('C12'), '성명');
  header(ws.getCell('G12'), '⑧출·퇴근용(㎞)');
  header(ws.getCell('H12'), '⑨일반 업무용(㎞)');
  for (let r = 10; r <= 12; r++)
    for (let c = 1; c <= 9; c++) {
      const cell = ws.getCell(r, c);
      cell.border = box;
      if (!cell.fill || cell.fill.type !== 'pattern') cell.fill = fill(C.tint);
    }
  ws.getRow(10).height = 20;
  ws.getRow(11).height = 22;
  ws.getRow(12).height = 30;

  // 운행 기록 줄
  for (let r = FIRST; r <= LAST; r++) {
    const row = ws.getRow(r);
    row.height = 19;
    for (let c = 1; c <= 9; c++) {
      const cell = row.getCell(c);
      cell.border = box;
      cell.font = { name: FONT, size: 10 };
      if (c >= 4 && c <= 8) {
        cell.numFmt = '#,##0.0';
        cell.alignment = { horizontal: 'right' };
        cell.dataValidation = {
          type: 'decimal',
          operator: 'greaterThanOrEqual',
          formulae: [0],
          allowBlank: true,
          showErrorMessage: true,
          errorTitle: '거리 확인',
          error: '0 이상의 km 숫자를 넣으세요.',
        };
      }
    }
    const a = row.getCell(1);
    a.numFmt = 'yyyy-mm-dd (aaa)';
    a.alignment = { horizontal: 'center' };
    a.dataValidation = {
      type: 'date',
      operator: 'greaterThan',
      formulae: [new Date(2000, 0, 1)],
      allowBlank: true,
      showErrorMessage: true,
      errorTitle: '날짜 확인',
      error: '날짜를 2027-01-04 처럼 넣으세요.',
    };
    // ⑦ = ⑥ − ⑤ (둘 다 있을 때). 직접 입력하면 덮어쓴다.
    row.getCell(6).value = { formula: `IF(AND(ISNUMBER(D${r}),ISNUMBER(E${r})),E${r}-D${r},"")` };
    row.getCell(9).alignment = { wrapText: false };
  }
  // ⑧+⑨가 ⑦보다 크면 노란색
  ws.addConditionalFormatting({
    ref: `A${FIRST}:I${LAST}`,
    rules: [
      {
        type: 'expression',
        priority: 1,
        formulae: [`AND(ISNUMBER($F${FIRST}),N($G${FIRST})+N($H${FIRST})>$F${FIRST}+0.0001)`],
        style: { fill: { type: 'pattern', pattern: 'solid', bgColor: { argb: C.lane } } },
      },
    ],
  });

  // 합계 ⑪ ⑫ ⑬
  ws.mergeCells(`A${SUM_LABEL}:C${SUM_VALUE}`);
  ws.getCell(`A${SUM_LABEL}`).fill = fill(C.gray);
  ws.mergeCells(`D${SUM_LABEL}:F${SUM_LABEL}`);
  header(ws.getCell(`D${SUM_LABEL}`), `⑪${v.periodWord} 총주행 거리(㎞)`);
  ws.mergeCells(`G${SUM_LABEL}:H${SUM_LABEL}`);
  header(ws.getCell(`G${SUM_LABEL}`), `⑫${v.periodWord} 업무용 사용거리(㎞)`);
  header(ws.getCell(`I${SUM_LABEL}`), '⑬업무사용비율(⑫/⑪)');

  ws.mergeCells(`D${SUM_VALUE}:F${SUM_VALUE}`);
  ws.mergeCells(`G${SUM_VALUE}:H${SUM_VALUE}`);
  const total = ws.getCell(`D${SUM_VALUE}`);
  total.value = { formula: `SUM(F${FIRST}:F${LAST})` };
  const biz = ws.getCell(`G${SUM_VALUE}`);
  biz.value = { formula: `SUM(G${FIRST}:H${LAST})` };
  const ratio = ws.getCell(`I${SUM_VALUE}`);
  ratio.value = { formula: `IF(D${SUM_VALUE}>0,G${SUM_VALUE}/D${SUM_VALUE},"")` };
  for (const c of [total, biz]) c.numFmt = '#,##0.0';
  ratio.numFmt = '0.00%';
  for (const c of [total, biz, ratio]) {
    c.font = { name: FONT, bold: true, size: 12, color: { argb: C.asphalt } };
    c.alignment = { horizontal: 'center', vertical: 'middle' };
  }
  for (let r = SUM_LABEL; r <= SUM_VALUE; r++) for (let c = 1; c <= 9; c++) ws.getCell(r, c).border = box;
  ws.getRow(SUM_LABEL).height = 24;
  ws.getRow(SUM_VALUE).height = 26;

  ws.getCell(`A${SUM_VALUE + 2}`).value = `${v.notice}의 항목을 담아 ${site.name}에서 만든 무료 양식입니다. 계산 예시이며 세무 자문이 아닙니다.`;
  ws.getCell(`A${SUM_VALUE + 2}`).font = { name: FONT, size: 9, color: { argb: C.road } };
  ws.pageSetup.printArea = `A1:I${SUM_VALUE}`;
  return ws;
}

function buildHowToSheet(wb, v) {
  const ws = wb.addWorksheet('작성방법', { views: [{ showGridLines: false }] });
  ws.columns = [{ width: 6 }, { width: 120 }];
  ws.getCell('A1').value = '작성방법 (고시 별지 서식 뒤쪽)';
  ws.getCell('A1').font = { name: FONT, bold: true, size: 14 };
  const lines = [
    '① 업무용승용차의 차종을 적습니다.',
    '② 업무용승용차의 자동차등록번호를 적습니다.',
    '③ 사용일자를 적습니다.',
    '④ 사용자(운전자가 아닌 차량이용자)의 부서, 성명을 적습니다.',
    '⑤ 주행 전 자동차 계기판의 누적거리를 적습니다.(당일 동일인이 2회 이상 사용하는 경우 ⑤란을 적지 않고 ⑦란에 주행거리의 합만 적을 수 있습니다.)',
    '⑥ 주행 후 자동차 계기판의 누적거리를 적습니다.(당일 동일인이 2회 이상 사용하는 경우 ⑥란을 적지 않고 ⑦란에 주행거리의 합만 적을 수 있습니다.)',
    '⑦ 사용시마다 주행거리(⑥-⑤)를 적거나, 사용자별 주행거리의 합을 적습니다.',
    '⑧ 업무용 사용거리 중 출·퇴근용(원격지 출·퇴근을 포함) 사용거리를 적습니다.',
    v.howTo9,
    `⑪~⑬ 해당 ${v.periodWord}의 주행거리 합계, 업무용 사용거리 합계, 업무사용 비율을 각각 적습니다.`,
  ];
  lines.forEach((text, i) => {
    const r = ws.getRow(3 + i);
    r.getCell(1).value = i + 1;
    r.getCell(2).value = text;
    r.getCell(1).font = { name: FONT, bold: true, size: 10, color: { argb: C.sign } };
    r.getCell(2).font = { name: FONT, size: 10 };
    r.getCell(2).alignment = { wrapText: true, vertical: 'top' };
    r.height = 30;
  });
  ws.getCell('A14').value = `출처: ${v.notice}`;
  ws.getCell('A14').font = { name: FONT, size: 9, color: { argb: C.road } };
  return ws;
}

function buildGuideSheet(wb, v) {
  const ws = wb.addWorksheet('사용 안내', { views: [{ showGridLines: false }] });
  ws.columns = [{ width: 110 }];
  const rows = [
    ['이 양식을 쓰는 법', true],
    ['1. 차량마다 「운행기록부」 시트를 복사해서 씁니다. (시트 이름에서 오른쪽 클릭 → 이동/복사 → 복사본 만들기)'],
    ['2. ⑤ 주행 전, ⑥ 주행 후 계기판 거리를 넣으면 ⑦ 주행거리가 자동으로 계산됩니다. ⑦에 직접 숫자를 넣어도 됩니다.'],
    ['3. ⑧ 출·퇴근용과 ⑨ 일반 업무용 거리를 나눠 적습니다. 업무가 아닌 운행은 ⑧⑨를 비워 둡니다.'],
    ['4. ⑧ + ⑨가 ⑦보다 큰 줄은 노란색으로 표시됩니다. 거리를 다시 확인하세요.'],
    ['5. 맨 아래에서 ⑪ 총주행 거리, ⑫ 업무용 사용거리, ⑬ 업무사용비율이 자동으로 계산됩니다.'],
    [''],
    ['알아둘 것', true],
    [`- 근거: ${v.notice}. 고시 제2조에 따라 차종, 자동차등록번호, 사용일자, 사용자, 운행내역이 들어 있으면 별도 서식으로 작성할 수 있습니다.`],
    ['- 이 양식은 국세청이나 세무사가 인증한 것이 아닙니다. 고시 서식의 항목을 담아 직접 만든 무료 양식입니다.'],
    ['- 계산 예시이며 세무 자문이 아닙니다. 개별 사안은 담당 세무사와 확인하세요.'],
    [`- 기준일: ${site.basisDateLabel}`],
  ];
  rows.forEach(([text, bold], i) => {
    const c = ws.getCell(1 + i, 1);
    c.value = text;
    c.font = { name: FONT, size: bold ? 12 : 10, bold: !!bold, color: { argb: bold ? C.sign : C.asphalt } };
    c.alignment = { wrapText: true, vertical: 'top' };
  });
  return ws;
}

for (const [key, v] of Object.entries(VARIANTS)) {
  const wb = new ExcelJS.Workbook();
  wb.creator = site.name;
  wb.title = `업무용승용차 운행기록부 (${key === 'corp' ? '법인' : '개인사업자'})`;
  wb.created = new Date(`${site.basisDate}T00:00:00+09:00`);
  wb.modified = wb.created;
  wb.calcProperties = { fullCalcOnLoad: true };
  buildLogSheet(wb, v);
  buildHowToSheet(wb, v);
  buildGuideSheet(wb, v);
  await wb.xlsx.writeFile(join(outDir, v.file));
  console.log('wrote', v.file);
}
