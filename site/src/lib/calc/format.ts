export type Rounding = 'round' | 'floor';

/** 원 단위로 맞춘다. 음수 0(-0)이 나오지 않게 한다. */
export function toWon(value: number, rounding: Rounding = 'round'): number {
  const v = rounding === 'floor' ? Math.floor(value + 1e-9) : Math.round(value);
  return v === 0 ? 0 : v;
}

export function isFiniteNonNegative(n: unknown): n is number {
  return typeof n === 'number' && Number.isFinite(n) && n >= 0;
}

const won = new Intl.NumberFormat('ko-KR', { maximumFractionDigits: 0 });
const dec = new Intl.NumberFormat('ko-KR', { maximumFractionDigits: 2 });

export const fmtWon = (n: number) => `${won.format(n)}원`;
export const fmtNum = (n: number) => dec.format(n);
export const fmtPct = (ratio: number, digits = 2) => {
  // 1,500만 원을 1원 넘긴 경우처럼 100%에 아주 가까운 값이 "100%"로 보이지 않게 자릿수를 늘린다.
  let d = digits;
  const f = (n: number) => new Intl.NumberFormat('ko-KR', { maximumFractionDigits: n }).format(ratio * 100);
  while (ratio < 1 && f(d) === '100' && d < 8) d++;
  return `${f(d)}%`;
};

/** 입력칸 문자열("1,234.5")을 숫자로. 빈칸이면 null. */
export function parseNumber(raw: string): number | null {
  const cleaned = raw.replace(/[,\s원km]/g, '');
  if (cleaned === '' || cleaned === '.') return null;
  const n = Number(cleaned);
  return Number.isFinite(n) ? n : null;
}
