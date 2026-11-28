import { describe, expect, it } from 'vitest';
import { calcFuelCost, calcFuelSettlement } from './fuel';
import { calcBusinessUse, noLogRatio, proratedLimit, rentDepreciationEquivalent } from './businessUse';
import { calcSelfDrivingAllowance, type RequirementChecks } from './allowance';
import { fmtPct, parseNumber, toWon } from './format';
import { josa } from '../site';

describe('유류비 정산', () => {
  it('거리 × km당 단가', () => {
    const r = calcFuelCost(123.4, { method: 'perKm', pricePerKm: 250 });
    expect(r.ok && r.totalAmount).toBe(30850);
  });
  it('거리 ÷ 연비 × 유가 (반올림)', () => {
    // 350km ÷ 12.5km/L = 28L × 1,689원 = 47,292원
    const r = calcFuelCost(350, { method: 'efficiency', efficiency: 12.5, unitPrice: 1689 });
    expect(r.ok).toBe(true);
    if (r.ok) {
      expect(r.rows[0].fuelUsed).toBeCloseTo(28);
      expect(r.totalAmount).toBe(47292);
    }
  });
  it('원 미만 버림 선택', () => {
    // 100km ÷ 13km/L × 1,700원 = 13,076.92… → 버림 13,076 / 반올림 13,077
    const p = { method: 'efficiency' as const, efficiency: 13, unitPrice: 1700 };
    const a = calcFuelCost(100, { ...p, rounding: 'floor' });
    const b = calcFuelCost(100, p);
    expect(a.ok && a.totalAmount).toBe(13076);
    expect(b.ok && b.totalAmount).toBe(13077);
  });
  it('0km는 0원', () => {
    const r = calcFuelCost(0, { method: 'perKm', pricePerKm: 300 });
    expect(r.ok && r.totalAmount).toBe(0);
    const s = calcFuelCost(0, { method: 'efficiency', efficiency: 10, unitPrice: 1700 });
    expect(s.ok && s.totalAmount).toBe(0);
  });
  it('연비 0 또는 음수 거리는 오류', () => {
    expect(calcFuelCost(10, { method: 'efficiency', efficiency: 0, unitPrice: 1700 })).toEqual({ ok: false, error: 'efficiency' });
    expect(calcFuelCost(-1, { method: 'perKm', pricePerKm: 300 })).toEqual({ ok: false, error: 'distance', rowIndex: 0 });
    expect(calcFuelCost(null, { method: 'perKm', pricePerKm: 300 })).toMatchObject({ ok: false, error: 'distance' });
    expect(calcFuelCost(10, { method: 'perKm', pricePerKm: null })).toEqual({ ok: false, error: 'pricePerKm' });
  });
  it('여러 명 정산: 사람별로 원 단위를 맞춘 뒤 합계', () => {
    const r = calcFuelSettlement(
      [
        { name: '김', distanceKm: 10.3 },
        { name: '이', distanceKm: 10.3 },
      ],
      { method: 'perKm', pricePerKm: 215 },
    );
    // 10.3 × 215 = 2,214.5 → 2,215 (반올림) × 2 = 4,430
    expect(r.ok && r.rows.map((x) => x.amount)).toEqual([2215, 2215]);
    expect(r.ok && r.totalAmount).toBe(4430);
    expect(r.ok && r.totalKm).toBeCloseTo(20.6);
  });
});

describe('업무사용비율 — 운행기록이 없을 때 (1,500만 원 규칙)', () => {
  const base = { entity: 'corp' as const, months: 12, depreciation: 0, totalKm: null, businessKm: null, insured: true };
  it('관련비용 1,500만 원 이하이면 100%', () => {
    const r = calcBusinessUse({ ...base, totalCost: 15_000_000 });
    expect(r.ok && r.withoutLog.ratio).toBe(1);
    expect(r.ok && r.withoutLog.businessAmount).toBe(15_000_000);
    expect(r.ok && r.withoutLog.nonBusinessAmount).toBe(0);
  });
  it('1,500만 원을 1원만 넘어도 1,500만 원 ÷ 관련비용', () => {
    const r = calcBusinessUse({ ...base, totalCost: 15_000_001 });
    expect(r.ok && r.withoutLog.ratio).toBeCloseTo(15_000_000 / 15_000_001, 12);
    expect(r.ok && r.withoutLog.businessAmount).toBe(15_000_000);
    expect(r.ok && r.withoutLog.nonBusinessAmount).toBe(1);
  });
  it('관련비용 2,000만 원이면 75%, 인정 1,500만 원', () => {
    const r = calcBusinessUse({ ...base, totalCost: 20_000_000 });
    expect(r.ok && r.withoutLog.ratio).toBe(0.75);
    expect(r.ok && r.withoutLog.businessAmount).toBe(15_000_000);
    expect(r.ok && r.withoutLog.nonBusinessAmount).toBe(5_000_000);
  });
  it('보유 6개월이면 기준이 750만 원', () => {
    expect(proratedLimit(15_000_000, 6)).toBe(7_500_000);
    const r = calcBusinessUse({ ...base, months: 6, totalCost: 10_000_000 });
    expect(r.ok && r.noLogLimit).toBe(7_500_000);
    expect(r.ok && r.withoutLog.businessAmount).toBe(7_500_000);
  });
  it('특정 법인은 500만 원 / 400만 원', () => {
    const r = calcBusinessUse({ ...base, specialCorp: true, totalCost: 10_000_000, depreciation: 6_000_000 });
    expect(r.ok && r.noLogLimit).toBe(5_000_000);
    expect(r.ok && r.depreciationLimit).toBe(4_000_000);
    expect(r.ok && r.withoutLog.ratio).toBe(0.5);
  });
  it('개인사업자에게는 특정 법인 축소가 적용되지 않음', () => {
    const r = calcBusinessUse({ ...base, entity: 'individual', specialCorp: true, totalCost: 10_000_000 });
    expect(r.ok && r.noLogLimit).toBe(15_000_000);
  });
  it('관련비용 0원', () => {
    expect(noLogRatio(0, 15_000_000)).toBe(1);
    const r = calcBusinessUse({ ...base, totalCost: 0 });
    expect(r.ok && r.withoutLog.businessAmount).toBe(0);
  });
});

describe('업무사용비율 — 운행기록이 있을 때', () => {
  const base = { entity: 'corp' as const, months: 12, insured: true };
  it('업무거리 ÷ 총거리 × 관련비용', () => {
    const r = calcBusinessUse({ ...base, totalCost: 30_000_000, depreciation: 12_000_000, totalKm: 20_000, businessKm: 18_000 });
    expect(r.ok).toBe(true);
    if (!r.ok || !r.withLog) throw new Error('withLog');
    expect(r.withLog.ratio).toBe(0.9);
    expect(r.withLog.businessAmount).toBe(27_000_000);
    expect(r.withLog.nonBusinessAmount).toBe(3_000_000);
    // 감가상각비 1,200만 × 90% = 1,080만 → 800만 초과분 280만 이월
    expect(r.withLog.depreciationBusiness).toBe(10_800_000);
    expect(r.withLog.carryOver).toBe(2_800_000);
    expect(r.withLog.deductibleThisYear).toBe(24_200_000);
    // 같은 차를 기록 없이: 1,500만/3,000만 = 50%
    expect(r.withoutLog.ratio).toBe(0.5);
    expect(r.withoutLog.businessAmount).toBe(15_000_000);
    expect(r.withoutLog.depreciationBusiness).toBe(6_000_000);
    expect(r.withoutLog.carryOver).toBe(0);
  });
  it('감가상각비가 한도와 같으면 이월 0', () => {
    const r = calcBusinessUse({ ...base, totalCost: 10_000_000, depreciation: 8_000_000, totalKm: 100, businessKm: 100 });
    expect(r.ok && r.withLog?.carryOver).toBe(0);
  });
  it('감가상각비 한도 월할: 5개월이면 800만 × 5/12', () => {
    const r = calcBusinessUse({ ...base, months: 5, totalCost: 6_000_000, depreciation: 5_000_000, totalKm: 100, businessKm: 100 });
    expect(r.ok && r.depreciationLimit).toBeCloseTo(3_333_333.33, 1);
    expect(r.ok && r.withLog?.carryOver).toBe(1_666_667);
  });
  it('총주행거리 0km는 비율을 계산하지 않음', () => {
    const r = calcBusinessUse({ ...base, totalCost: 1_000_000, depreciation: 0, totalKm: 0, businessKm: 0 });
    expect(r.ok && r.withLog).toBeNull();
    expect(r.ok && r.withLogIssue).toBe('zeroTotal');
  });
  it('업무거리가 총거리보다 크면 계산하지 않음', () => {
    const r = calcBusinessUse({ ...base, totalCost: 1_000_000, depreciation: 0, totalKm: 100, businessKm: 120 });
    expect(r.ok && r.withLogIssue).toBe('businessOverTotal');
  });
  it('법인이 업무전용자동차보험 미가입이면 0원', () => {
    const r = calcBusinessUse({ ...base, insured: false, totalCost: 10_000_000, depreciation: 0, totalKm: 100, businessKm: 100 });
    expect(r.ok && r.zeroedByInsurance).toBe(true);
    expect(r.ok && r.withLog?.businessAmount).toBe(0);
    expect(r.ok && r.withoutLog.businessAmount).toBe(0);
    expect(r.ok && r.withoutLog.nonBusinessAmount).toBe(10_000_000);
  });
  it('입력 오류', () => {
    expect(calcBusinessUse({ ...base, months: 0, totalCost: 1, depreciation: 0, totalKm: 1, businessKm: 1 })).toEqual({ ok: false, error: 'months' });
    expect(calcBusinessUse({ ...base, months: 13, totalCost: 1, depreciation: 0, totalKm: 1, businessKm: 1 })).toEqual({ ok: false, error: 'months' });
    expect(calcBusinessUse({ ...base, totalCost: null, depreciation: 0, totalKm: 1, businessKm: 1 })).toEqual({ ok: false, error: 'totalCost' });
    expect(calcBusinessUse({ ...base, totalCost: 100, depreciation: 200, totalKm: 1, businessKm: 1 })).toEqual({ ok: false, error: 'depreciationOverCost' });
  });
  it('렌트 감가상각비 상당액은 임차료의 70%', () => {
    expect(rentDepreciationEquivalent(12_000_000)).toBe(8_400_000);
  });
});

describe('자가운전보조금', () => {
  const all: RequirementChecks = { ownCar: true, selfDrive: true, forBusiness: true, insteadOfExpense: true, companyRule: true };
  it('월 20만 원은 전액 비과세', () => {
    const r = calcSelfDrivingAllowance(200_000, all);
    expect(r.ok && [r.nonTaxable, r.taxable]).toEqual([200_000, 0]);
  });
  it('월 20만 1원이면 1원 과세', () => {
    const r = calcSelfDrivingAllowance(200_001, all);
    expect(r.ok && [r.nonTaxable, r.taxable]).toEqual([200_000, 1]);
  });
  it('월 30만 원: 비과세 20만, 과세 10만, 1년 120만 과세', () => {
    const r = calcSelfDrivingAllowance(300_000, all);
    expect(r.ok && [r.nonTaxable, r.taxable, r.annualTaxable, r.annualNonTaxable]).toEqual([200_000, 100_000, 1_200_000, 2_400_000]);
  });
  it('요건 하나라도 빠지면 이 조항의 비과세 0원', () => {
    const r = calcSelfDrivingAllowance(150_000, { ...all, ownCar: false });
    expect(r.ok && r.eligible).toBe(false);
    expect(r.ok && r.missing).toEqual(['ownCar']);
    expect(r.ok && [r.nonTaxable, r.taxable]).toEqual([0, 150_000]);
  });
  it('0원과 잘못된 입력', () => {
    const r = calcSelfDrivingAllowance(0, all);
    expect(r.ok && [r.nonTaxable, r.taxable]).toEqual([0, 0]);
    expect(calcSelfDrivingAllowance(-1, all)).toEqual({ ok: false, error: 'amount' });
    expect(calcSelfDrivingAllowance(null, all)).toEqual({ ok: false, error: 'amount' });
  });
});

describe('입력 처리', () => {
  it('100%에 아주 가까운 비율은 100%로 보이지 않음', () => {
    expect(fmtPct(0.9)).toBe('90%');
    expect(fmtPct(1)).toBe('100%');
    expect(fmtPct(15_000_000 / 15_000_001)).toBe('99.99999%');
  });
  it('서비스 이름 조사', () => {
    expect(josa('차곡', '은/는')).toBe('차곡은');
    expect(josa('차곡', '이/가')).toBe('차곡이');
    expect(josa('카로', '이/가')).toBe('카로가');
  });
  it('쉼표·단위가 섞인 입력', () => {
    expect(parseNumber('1,234.5')).toBe(1234.5);
    expect(parseNumber('15,000,000원')).toBe(15_000_000);
    expect(parseNumber('')).toBeNull();
    expect(parseNumber('abc')).toBeNull();
  });
  it('원 단위 맞춤', () => {
    expect(toWon(2214.5)).toBe(2215);
    expect(toWon(2214.9, 'floor')).toBe(2214);
    expect(Object.is(toWon(-0.2), 0)).toBe(true);
  });
});
