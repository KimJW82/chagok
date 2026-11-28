// 국세청 업무용승용차 운행기록부 (국세청고시 제2025-8호 법인 / 제2025-5호 개인사업자) 항목 ①~⑬
import * as XLSX from "xlsx";
import { APP_NAME } from "@/config";
import type { Company, Trip, User, Vehicle } from "./types";
import { FLAG_LABEL, fmtYmd, issueFlags, tripKm, weekdayOf } from "./format";

export interface LedgerRow {
  tripId: string;
  date: string; // ③ 사용일자(요일)
  dept: string; // ④ 부서
  name: string; // ④ 성명
  odoStart: number | null; // ⑤
  odoEnd: number | null; // ⑥
  km: number; // ⑦
  commuteKm: number; // ⑧
  businessKm: number; // ⑨
  note: string; // ⑩
}

export interface Ledger {
  vehicle: Vehicle;
  rows: LedgerRow[];
  totalKm: number; // ⑪
  businessUseKm: number; // ⑫ = ⑧ + ⑨ 합계
  ratio: number; // ⑬ = ⑫ / ⑪ (0~1)
  unset: number;
  flagged: number;
  gpsOnly: number;
}

const r1 = (n: number) => Math.round(n * 10) / 10;

export function fiscalYear(from: string, startMonth: number): [string, string] {
  const [y, m] = from.split("-").map(Number);
  const sy = m >= startMonth ? y : y - 1;
  const start = new Date(Date.UTC(sy, startMonth - 1, 1));
  const end = new Date(Date.UTC(sy + 1, startMonth - 1, 0));
  const f = (d: Date) => d.toISOString().slice(0, 10);
  return [f(start), f(end)];
}

export function buildLedger(vehicle: Vehicle, trips: Trip[], users: Map<string, User>): Ledger {
  const rows: LedgerRow[] = [];
  let unset = 0;
  let flagged = 0;
  let gpsOnly = 0;
  const list = trips
    .filter((t) => t.vehicleId === vehicle.id && t.endedAt)
    .sort((a, b) => a.startedAt.localeCompare(b.startedAt));
  for (const t of list) {
    const u = users.get(t.driverId);
    const { km, source } = tripKm(t);
    const notes: string[] = [];
    if (t.memo) notes.push(t.memo);
    if (t.purpose === "personal") notes.push("비업무");
    if (t.purpose === "unset") {
      notes.push("목적 미선택");
      unset++;
    }
    if (source === "gps") {
      notes.push("계기판 없음, GPS 거리");
      gpsOnly++;
    }
    const issues = issueFlags(t.flags);
    if (issues.length) {
      flagged++;
      notes.push(`확인 필요: ${issues.map((f) => FLAG_LABEL[f]).join(", ")}`);
    }
    rows.push({
      tripId: t.id,
      date: `${fmtYmd(t.startedAt)}(${weekdayOf(t.startedAt)})`,
      dept: u?.department ?? "",
      name: u?.name ?? "",
      odoStart: t.odoStartKm,
      odoEnd: t.odoEndKm,
      km,
      commuteKm: t.purpose === "commute" ? km : 0,
      businessKm: t.purpose === "business" ? km : 0,
      note: notes.join(" / "),
    });
  }
  const totalKm = r1(rows.reduce((s, r) => s + r.km, 0));
  const businessUseKm = r1(rows.reduce((s, r) => s + r.commuteKm + r.businessKm, 0));
  const ratio = totalKm > 0 ? businessUseKm / totalKm : 0;
  return { vehicle, rows, totalKm, businessUseKm, ratio, unset, flagged, gpsOnly };
}

const NUM = "#,##0.0";

function cell(v: string | number | null, z?: string): XLSX.CellObject {
  if (v == null || v === "") return { t: "s", v: "" };
  if (typeof v === "number") return { t: "n", v, z: z ?? NUM };
  return { t: "s", v };
}

export function ledgerSheet(l: Ledger, company: Company, period: { from: string; to: string }): XLSX.WorkSheet {
  const [fyStart, fyEnd] = fiscalYear(period.from, company.fiscalStartMonth || 1);
  const dot = (s: string) => s.replaceAll("-", ".");
  const aoa: Array<Array<XLSX.CellObject>> = [];
  const push = (...cells: Array<string | number | null | XLSX.CellObject>) =>
    aoa.push(cells.map((c) => (c != null && typeof c === "object" ? c : cell(c as string | number | null))));

  push("업무용승용차 운행기록부");
  push(
    "사업연도",
    `${dot(fyStart)} ~ ${dot(fyEnd)}`,
    "",
    "법인명(상호)",
    company.name,
    "",
    "사업자등록번호",
    company.bizNo || "",
    "",
  );
  push("기록 기간", `${dot(period.from)} ~ ${dot(period.to)}`);
  push();
  push("1. 기본정보");
  push("①차종", l.vehicle.model, "", "②자동차등록번호", l.vehicle.plate);
  push();
  push("2. 업무용 사용비율 계산");
  const H = aoa.length; // 표 머리 첫 줄(0-based)
  push("③사용일자(요일)", "④사용자", "", "운행내역", "", "", "", "", "⑩비고");
  push(
    "",
    "부서",
    "성명",
    "⑤주행 전 계기판의 거리(㎞)",
    "⑥주행 후 계기판의 거리(㎞)",
    "⑦주행거리(㎞)",
    "업무용 사용거리(㎞)",
    "",
    "",
  );
  push("", "", "", "", "", "", "⑧출·퇴근용(㎞)", "⑨일반 업무용(㎞)", "");
  for (const r of l.rows) {
    push(r.date, r.dept, r.name, r.odoStart, r.odoEnd, r.km, r.commuteKm || null, r.businessKm || null, r.note);
  }
  if (!l.rows.length) push("이 기간에 기록된 운행이 없습니다.");
  push();
  const T = aoa.length;
  push("⑪사업연도 총주행 거리(㎞)", "", "", "⑫사업연도 업무용 사용거리(㎞)", "", "", "⑬업무사용비율(⑫/⑪)", "", "");
  push(
    cell(l.totalKm),
    "",
    "",
    cell(l.businessUseKm),
    "",
    "",
    { t: "n", v: Math.round(l.ratio * 10000) / 10000, z: "0.0%" },
    "",
    "",
  );
  push();
  push(
    `${APP_NAME}에서 만든 운행기록부입니다. ⑦은 계기판 값으로 계산하고, 계기판 값이 없는 운행은 GPS 거리로 적었습니다(⑩비고).`,
  );
  push("⑫는 ⑧출·퇴근용과 ⑨일반 업무용의 합계입니다. 비업무·목적 미선택 운행은 업무용 사용거리에 넣지 않았습니다.");

  const ws = XLSX.utils.aoa_to_sheet([]);
  XLSX.utils.sheet_add_aoa(ws, aoa as unknown as XLSX.CellObject[][]);
  const m = (r1: number, c1: number, r2: number, c2: number) => ({ s: { r: r1, c: c1 }, e: { r: r2, c: c2 } });
  ws["!merges"] = [
    m(0, 0, 0, 8),
    m(1, 1, 1, 2),
    m(1, 4, 1, 5),
    m(1, 7, 1, 8),
    m(2, 1, 2, 3),
    m(5, 1, 5, 2),
    m(5, 4, 5, 5),
    m(H, 0, H + 2, 0), // ③
    m(H, 1, H, 2), // ④
    m(H + 1, 1, H + 2, 1),
    m(H + 1, 2, H + 2, 2),
    m(H, 3, H, 7), // 운행내역
    m(H + 1, 3, H + 2, 3),
    m(H + 1, 4, H + 2, 4),
    m(H + 1, 5, H + 2, 5),
    m(H + 1, 6, H + 1, 7), // 업무용 사용거리
    m(H, 8, H + 2, 8), // ⑩
    m(T, 0, T, 2),
    m(T, 3, T, 5),
    m(T, 6, T, 8),
    m(T + 1, 0, T + 1, 2),
    m(T + 1, 3, T + 1, 5),
    m(T + 1, 6, T + 1, 8),
  ];
  ws["!cols"] = [
    { wch: 17 },
    { wch: 10 },
    { wch: 10 },
    { wch: 16 },
    { wch: 16 },
    { wch: 12 },
    { wch: 14 },
    { wch: 14 },
    { wch: 40 },
  ];
  return ws;
}

export function buildWorkbook(ledgers: Ledger[], company: Company, period: { from: string; to: string }) {
  const wb = XLSX.utils.book_new();
  const used = new Set<string>();
  for (const l of ledgers) {
    let name = l.vehicle.plate.replace(/[\\/?*:[\]]/g, "").slice(0, 28) || "차량";
    while (used.has(name)) name += "_";
    used.add(name);
    XLSX.utils.book_append_sheet(wb, ledgerSheet(l, company, period), name);
  }
  wb.Props = { Title: "업무용승용차 운행기록부", Company: company.name };
  return wb;
}

export function downloadWorkbook(wb: XLSX.WorkBook, fileName: string) {
  XLSX.writeFile(wb, fileName, { compression: true });
}
