import { isFiniteNonNegative, toWon, type Rounding } from './format';

export type FuelMethod = 'perKm' | 'efficiency';

export interface FuelParams {
  method: FuelMethod;
  /** 방식 1: km당 단가(원) */
  pricePerKm?: number | null;
  /** 방식 2: 연비 (km/L 또는 km/kWh) */
  efficiency?: number | null;
  /** 방식 2: 연료 단가 (원/L 또는 원/kWh) — 사용자가 입력 */
  unitPrice?: number | null;
  rounding?: Rounding;
}

export interface FuelRow {
  name: string;
  distanceKm: number | null;
}

export type FuelError = 'distance' | 'pricePerKm' | 'efficiency' | 'unitPrice';

export interface FuelRowResult {
  name: string;
  distanceKm: number;
  /** 방식 2에서 쓴 연료량 (L 또는 kWh) */
  fuelUsed: number | null;
  exact: number;
  amount: number;
}

export type FuelResult =
  | { ok: true; rows: FuelRowResult[]; totalKm: number; totalAmount: number; perKmEffective: number }
  | { ok: false; error: FuelError; rowIndex?: number };

/** km당 실제 단가. 방식 2는 유가 ÷ 연비. */
export function effectivePerKm(p: FuelParams): number | FuelError {
  if (p.method === 'perKm') {
    if (!isFiniteNonNegative(p.pricePerKm)) return 'pricePerKm';
    return p.pricePerKm;
  }
  if (!(typeof p.efficiency === 'number' && Number.isFinite(p.efficiency) && p.efficiency > 0)) return 'efficiency';
  if (!isFiniteNonNegative(p.unitPrice)) return 'unitPrice';
  return p.unitPrice / p.efficiency;
}

/** 한 건: 거리 × km당 단가, 또는 거리 ÷ 연비 × 유가 */
export function calcFuelCost(distanceKm: number | null, p: FuelParams): FuelResult {
  return calcFuelSettlement([{ name: '', distanceKm }], p);
}

/** 여러 사람(또는 여러 운행)을 한 번에 정산. 사람별로 원 단위를 맞춘 뒤 합한다(정산서와 같은 방식). */
export function calcFuelSettlement(rows: FuelRow[], p: FuelParams): FuelResult {
  const per = effectivePerKm(p);
  if (typeof per === 'string') return { ok: false, error: per };
  const rounding = p.rounding ?? 'round';
  const out: FuelRowResult[] = [];
  for (let i = 0; i < rows.length; i++) {
    const r = rows[i];
    if (!isFiniteNonNegative(r.distanceKm)) return { ok: false, error: 'distance', rowIndex: i };
    const d = r.distanceKm;
    let exact: number;
    let fuelUsed: number | null = null;
    if (p.method === 'efficiency') {
      fuelUsed = d / (p.efficiency as number);
      exact = fuelUsed * (p.unitPrice as number);
    } else {
      exact = d * (p.pricePerKm as number);
    }
    out.push({ name: r.name, distanceKm: d, fuelUsed, exact, amount: toWon(exact, rounding) });
  }
  return {
    ok: true,
    rows: out,
    totalKm: out.reduce((s, r) => s + r.distanceKm, 0),
    totalAmount: out.reduce((s, r) => s + r.amount, 0),
    perKmEffective: per,
  };
}
