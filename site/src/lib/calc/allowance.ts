import { SELF_DRIVING_MONTHLY_LIMIT } from './constants';
import { isFiniteNonNegative } from './format';

/** 소득세법 시행령 제12조 제3호 괄호 안의 요건을 문장 단위로 나눈 것 */
export const ALLOWANCE_REQUIREMENTS = [
  { key: 'ownCar', label: '차량이 종업원 본인 소유이거나, 본인 명의로 임차한 차량이다' },
  { key: 'selfDrive', label: '종업원이 직접 운전한다' },
  { key: 'forBusiness', label: '회사(사용자)의 업무수행에 이용한다' },
  { key: 'insteadOfExpense', label: '시내출장 등에 든 실제 여비를 받는 대신 받는 금액이다' },
  { key: 'companyRule', label: '회사 규칙 등으로 정한 지급기준에 따라 받는다' },
] as const;

export type RequirementKey = (typeof ALLOWANCE_REQUIREMENTS)[number]['key'];
export type RequirementChecks = Record<RequirementKey, boolean>;

export interface AllowanceResult {
  ok: true;
  eligible: boolean;
  missing: RequirementKey[];
  monthly: number;
  nonTaxable: number;
  taxable: number;
  annualNonTaxable: number;
  annualTaxable: number;
}

export function calcSelfDrivingAllowance(
  monthlyAmount: number | null,
  checks: RequirementChecks,
  months = 12,
): AllowanceResult | { ok: false; error: 'amount' | 'months' } {
  if (!isFiniteNonNegative(monthlyAmount)) return { ok: false, error: 'amount' };
  if (!Number.isInteger(months) || months < 1 || months > 12) return { ok: false, error: 'months' };
  const missing = ALLOWANCE_REQUIREMENTS.filter((r) => !checks[r.key]).map((r) => r.key);
  const eligible = missing.length === 0;
  const amount = Math.round(monthlyAmount);
  const nonTaxable = eligible ? Math.min(amount, SELF_DRIVING_MONTHLY_LIMIT) : 0;
  const taxable = amount - nonTaxable;
  return {
    ok: true,
    eligible,
    missing,
    monthly: amount,
    nonTaxable,
    taxable,
    annualNonTaxable: nonTaxable * months,
    annualTaxable: taxable * months,
  };
}
