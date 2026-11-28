import {
  DEPRECIATION_LIMIT,
  NO_LOG_LIMIT,
  RENT_DEPRECIATION_RATE,
  SPECIAL_CORP_DEPRECIATION_LIMIT,
  SPECIAL_CORP_NO_LOG_LIMIT,
} from './constants';
import { isFiniteNonNegative, toWon } from './format';

export type Entity = 'corp' | 'individual';
export type Acquisition = 'purchase' | 'lease' | 'rent';

export interface BusinessUseInput {
  entity: Entity;
  /** 사업연도(과세기간) 중 보유·임차한 월수. 1~12. 1개월 미만 일수는 1개월로 센다(법인세법 시행령 제50조의2 제16항). */
  months: number;
  /** 해당 연도 업무용승용차 관련비용 합계 (감가상각비·임차료·유류비·보험료·수선비·자동차세·통행료 등) */
  totalCost: number | null;
  /** 관련비용 중 감가상각비, 또는 리스·렌트의 감가상각비 상당액 */
  depreciation: number | null;
  /** 운행기록상 총주행거리 */
  totalKm: number | null;
  /** 운행기록상 업무용 사용거리 (출·퇴근 + 일반 업무) */
  businessKm: number | null;
  /** 법인: 시행령 제42조 제2항 요건을 모두 갖춘 법인 */
  specialCorp?: boolean;
  /** 법인: 업무전용자동차보험 가입 (사업연도 전체 기간) */
  insured?: boolean;
}

export interface Scenario {
  /** 업무사용비율 (0~1) */
  ratio: number;
  /** 업무사용금액 = 관련비용 × 비율 (원) */
  businessAmount: number;
  /** 업무사용금액이 아닌 금액 — 그해 비용으로 인정되지 않음 */
  nonBusinessAmount: number;
  /** 업무사용금액 중 감가상각비 */
  depreciationBusiness: number;
  /** 감가상각비 한도초과액 — 다음 해로 이월 */
  carryOver: number;
  /** 그해 비용으로 넣는 금액 = 업무사용금액 − 이월액 */
  deductibleThisYear: number;
}

export type BusinessUseError = 'months' | 'totalCost' | 'depreciation' | 'depreciationOverCost';

export interface BusinessUseResult {
  ok: true;
  noLogLimit: number;
  depreciationLimit: number;
  /** 운행기록이 있을 때. 거리를 입력하지 않았거나 잘못되면 null */
  withLog: Scenario | null;
  withLogIssue: 'noDistance' | 'zeroTotal' | 'businessOverTotal' | null;
  withoutLog: Scenario;
  /** 법인이 업무전용자동차보험에 가입하지 않아 0원 처리했는지 */
  zeroedByInsurance: boolean;
}

/** 월할 한도: 기준금액 × 보유(임차) 월수 ÷ 12 */
export function proratedLimit(base: number, months: number): number {
  return (base * months) / 12;
}

/** 렌트 차량 감가상각비 상당액 = 임차료 × 70% (시행규칙 제27조의2 제6항 제2호) */
export function rentDepreciationEquivalent(annualRent: number): number {
  return toWon(annualRent * RENT_DEPRECIATION_RATE);
}

/** 운행기록이 없을 때의 업무사용비율 (시행령 제50조의2 제7항 / 소득세법 시행령 제78조의3 제7항) */
export function noLogRatio(totalCost: number, limit: number): number {
  if (totalCost <= limit) return 1;
  return limit / totalCost;
}

function scenario(totalCost: number, depreciation: number, ratio: number, depLimit: number, zero: boolean): Scenario {
  if (zero) {
    return {
      ratio,
      businessAmount: 0,
      nonBusinessAmount: toWon(totalCost),
      depreciationBusiness: 0,
      carryOver: 0,
      deductibleThisYear: 0,
    };
  }
  const businessAmount = toWon(totalCost * ratio);
  const depreciationBusiness = toWon(depreciation * ratio);
  const carryOver = Math.max(0, toWon(depreciationBusiness - depLimit));
  return {
    ratio,
    businessAmount,
    nonBusinessAmount: toWon(totalCost) - businessAmount,
    depreciationBusiness,
    carryOver,
    deductibleThisYear: businessAmount - carryOver,
  };
}

export function calcBusinessUse(input: BusinessUseInput): BusinessUseResult | { ok: false; error: BusinessUseError } {
  const { entity, months } = input;
  if (!Number.isInteger(months) || months < 1 || months > 12) return { ok: false, error: 'months' };
  if (!isFiniteNonNegative(input.totalCost)) return { ok: false, error: 'totalCost' };
  const depreciation = input.depreciation ?? 0;
  if (!isFiniteNonNegative(depreciation)) return { ok: false, error: 'depreciation' };
  if (depreciation > input.totalCost) return { ok: false, error: 'depreciationOverCost' };

  const special = entity === 'corp' && !!input.specialCorp;
  const noLogLimit = proratedLimit(special ? SPECIAL_CORP_NO_LOG_LIMIT : NO_LOG_LIMIT, months);
  const depreciationLimit = proratedLimit(special ? SPECIAL_CORP_DEPRECIATION_LIMIT : DEPRECIATION_LIMIT, months);
  // 법인: 업무전용자동차보험 미가입이면 업무사용금액 0원 (시행령 제50조의2 제4항 제2호).
  // 개인사업자는 1대까지 그대로 인정되므로 여기서는 0으로 만들지 않는다 (소득세법 시행령 제78조의3 제4항).
  const zero = entity === 'corp' && input.insured === false;

  const totalCost = input.totalCost;
  const withoutLog = scenario(totalCost, depreciation, noLogRatio(totalCost, noLogLimit), depreciationLimit, zero);

  let withLog: Scenario | null = null;
  let withLogIssue: BusinessUseResult['withLogIssue'] = null;
  const { totalKm, businessKm } = input;
  if (!isFiniteNonNegative(totalKm) || !isFiniteNonNegative(businessKm)) withLogIssue = 'noDistance';
  else if (totalKm === 0) withLogIssue = 'zeroTotal';
  else if (businessKm > totalKm) withLogIssue = 'businessOverTotal';
  else withLog = scenario(totalCost, depreciation, businessKm / totalKm, depreciationLimit, zero);

  return { ok: true, noLogLimit, depreciationLimit, withLog, withLogIssue, withoutLog, zeroedByInsurance: zero };
}
