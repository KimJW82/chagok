import type { Flag, Purpose } from "./types";

const TZ = "Asia/Seoul";

export const PURPOSE_LABEL: Record<Purpose, string> = {
  business: "일반업무",
  commute: "출·퇴근",
  personal: "비업무",
  unset: "미선택",
};
export const PURPOSE_ORDER: Purpose[] = ["business", "commute", "personal", "unset"];
export const PURPOSE_COLOR: Record<Purpose, string> = {
  business: "#0B6B4F",
  commute: "#3F8FB5",
  personal: "#7A8794",
  unset: "#F5B700",
};

export const FLAG_LABEL: Record<Flag, string> = {
  odo_gap: "계기판 공백",
  odo_backwards: "계기판 역주행",
  odo_jump: "계기판 급증",
  overlap: "시간 겹침",
  speed: "속도 이상",
  zero_distance: "거리 0",
  unset_purpose: "목적 미선택",
};
export const FLAG_HELP: Record<Flag, string> = {
  odo_gap: "직전 운행이 끝난 계기판 값과 이번 시작 값이 1km 넘게 차이 납니다. 기록하지 않은 운행이 있을 수 있습니다.",
  odo_backwards: "계기판 값이 직전 운행보다 작습니다. 입력 오타일 수 있습니다.",
  odo_jump: "계기판으로 잰 거리가 GPS 거리보다 훨씬 큽니다. 입력 오타일 수 있습니다.",
  overlap: "같은 차량의 다른 운행과 시간이 겹칩니다.",
  speed: "평균 속도가 시속 180km를 넘습니다. GPS 오류일 수 있습니다.",
  zero_distance: "5분 넘게 기록했지만 100m도 움직이지 않았습니다.",
  unset_purpose: "운행 목적을 아직 고르지 않았습니다.",
};

export const issueFlags = (flags: Flag[]) => flags.filter((f) => f !== "unset_purpose");

const nf1 = new Intl.NumberFormat("ko-KR", { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const nf0 = new Intl.NumberFormat("ko-KR");

export const km1 = (n: number | null | undefined) => (n == null ? "—" : nf1.format(n));
export const mToKm = (m: number) => nf1.format(m / 1000);
export const int = (n: number) => nf0.format(n);

const parts = (iso: string) => {
  const f = new Intl.DateTimeFormat("ko-KR", {
    timeZone: TZ,
    year: "numeric",
    month: "numeric",
    day: "numeric",
    weekday: "short",
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(new Date(iso));
  const g = (t: string) => f.find((p) => p.type === t)?.value ?? "";
  return { y: g("year"), m: g("month"), d: g("day"), wd: g("weekday"), hh: g("hour"), mm: g("minute") };
};

export const fmtDate = (iso: string) => {
  const p = parts(iso);
  return `${p.m}월 ${p.d}일 (${p.wd})`;
};
export const fmtTime = (iso: string) => {
  const p = parts(iso);
  return `${p.hh}:${p.mm}`;
};
export const fmtDateTime = (iso: string) => `${fmtDate(iso)} ${fmtTime(iso)}`;
export const fmtYmd = (iso: string) => {
  const p = parts(iso);
  return `${p.y}-${p.m.padStart(2, "0")}-${p.d.padStart(2, "0")}`;
};
export const fmtYmdDot = (iso: string) => {
  const p = parts(iso);
  return `${p.y}.${p.m.padStart(2, "0")}.${p.d.padStart(2, "0")}`;
};
export const weekdayOf = (iso: string) => parts(iso).wd;

export function relTime(iso: string | null): string {
  if (!iso) return "아직 없음";
  const diff = Date.now() - Date.parse(iso);
  const min = Math.round(diff / 60000);
  if (min < 1) return "방금";
  if (min < 60) return `${min}분 전`;
  const h = Math.round(min / 60);
  if (h < 24) return `${h}시간 전`;
  const d = Math.round(h / 24);
  if (d < 31) return `${d}일 전`;
  return fmtYmdDot(iso);
}

export const todayKst = () => fmtYmd(new Date().toISOString());
export const thisMonthKst = () => todayKst().slice(0, 7);

export function monthLabel(month: string) {
  const [y, m] = month.split("-").map(Number);
  return `${y}년 ${m}월`;
}
export function shiftMonth(month: string, delta: number) {
  const [y, m] = month.split("-").map(Number);
  const d = new Date(Date.UTC(y, m - 1 + delta, 1));
  return `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, "0")}`;
}
export function monthRange(month: string): [string, string] {
  const [y, m] = month.split("-").map(Number);
  const last = new Date(Date.UTC(y, m, 0)).getUTCDate();
  return [`${month}-01`, `${month}-${String(last).padStart(2, "0")}`];
}

/** 운행 1건의 주행거리(km): 계기판 값이 둘 다 있으면 계기판, 아니면 GPS */
export function tripKm(t: { odoStartKm: number | null; odoEndKm: number | null; distanceM: number }) {
  if (t.odoStartKm != null && t.odoEndKm != null && t.odoEndKm >= t.odoStartKm) {
    return { km: Math.round((t.odoEndKm - t.odoStartKm) * 10) / 10, source: "odo" as const };
  }
  return { km: Math.round(t.distanceM / 100) / 10, source: "gps" as const };
}
