// 날짜 필터와 월 마감은 한국 시간(KST, UTC+9) 기준입니다.
const KST_MS = 9 * 3600 * 1000;

export const nowIso = () => new Date().toISOString();

export function isDateStr(s: string): boolean {
  return /^\d{4}-\d{2}-\d{2}$/.test(s) && !Number.isNaN(Date.parse(`${s}T00:00:00Z`));
}

/** KST 날짜 YYYY-MM-DD의 00:00을 UTC ISO로 */
export function kstDayStartIso(date: string): string {
  return new Date(Date.parse(`${date}T00:00:00Z`) - KST_MS).toISOString();
}

/** KST 날짜 YYYY-MM-DD 다음 날 00:00을 UTC ISO로 (끝 경계, 포함하지 않음) */
export function kstDayEndIso(date: string): string {
  return new Date(Date.parse(`${date}T00:00:00Z`) - KST_MS + 86_400_000).toISOString();
}

/** YYYY-MM → [시작, 끝) UTC ISO */
export function kstMonthRange(month: string): [string, string] {
  const [y, m] = month.split("-").map(Number);
  const start = Date.UTC(y, m - 1, 1) - KST_MS;
  const end = Date.UTC(y, m, 1) - KST_MS;
  return [new Date(start).toISOString(), new Date(end).toISOString()];
}

/** "11월 3일" 형식(KST) */
export function kstMonthDayLabel(iso: string): string {
  const d = new Date(Date.parse(iso) + KST_MS);
  return `${d.getUTCMonth() + 1}월 ${d.getUTCDate()}일`;
}

export function kstHourMinute(iso: string): string {
  const d = new Date(Date.parse(iso) + KST_MS);
  return `${String(d.getUTCHours()).padStart(2, "0")}:${String(d.getUTCMinutes()).padStart(2, "0")}`;
}

export function kstMonthOf(iso: string): string {
  const d = new Date(Date.parse(iso) + KST_MS);
  return `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, "0")}`;
}
