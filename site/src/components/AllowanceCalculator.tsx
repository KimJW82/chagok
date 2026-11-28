import { useMemo, useState } from 'react';
import { ALLOWANCE_REQUIREMENTS, calcSelfDrivingAllowance, type RequirementChecks } from '../lib/calc/allowance';
import { SELF_DRIVING_MONTHLY_LIMIT } from '../lib/calc/constants';
import { fmtWon } from '../lib/calc/format';
import { Check, Field, NumberField, Odometer, toNumber } from './ui';
import { Notice, ResultPanel, Row, lawLink } from './ResultPanel';

const EMPTY: RequirementChecks = { ownCar: false, selfDrive: false, forBusiness: false, insteadOfExpense: false, companyRule: false };

export default function AllowanceCalculator({ decreeUrl }: { decreeUrl: string }) {
  const [checks, setChecks] = useState<RequirementChecks>(EMPTY);
  const [amount, setAmount] = useState('');
  const [months, setMonths] = useState(12);

  const r = useMemo(() => calcSelfDrivingAllowance(toNumber(amount), checks, months), [amount, checks, months]);
  const ready = r.ok && amount !== '';
  const checkedCount = Object.values(checks).filter(Boolean).length;
  const share = ready && r.ok && r.monthly > 0 ? r.nonTaxable / r.monthly : 0;

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_420px] lg:items-start">
      <form className="flex flex-col gap-6 rounded-[16px] border border-line bg-surface p-5 md:p-6" onSubmit={(e) => e.preventDefault()} aria-label="자가운전보조금 계산 입력">
        <fieldset className="flex flex-col gap-1">
          <legend className="mb-1 text-[0.9375rem] font-semibold">
            요건 확인 <span className="tnum font-normal text-road">({checkedCount}/5)</span>
          </legend>
          <p className="mb-2 text-sm leading-relaxed text-road">소득세법 시행령 제12조 제3호에 적힌 조건을 문장 단위로 나눴습니다. 해당하는 것만 체크하세요.</p>
          {ALLOWANCE_REQUIREMENTS.map((req) => (
            <Check key={req.key} checked={checks[req.key]} onChange={(v) => setChecks((c) => ({ ...c, [req.key]: v }))}>
              {req.label}
            </Check>
          ))}
        </fieldset>

        <div className="grid gap-5 sm:grid-cols-[minmax(0,1fr)_12rem]">
          <NumberField label="매달 받는 자가운전보조금" unit="원" value={amount} onChange={setAmount} placeholder="금액 입력" />
          <Field label="받는 개월 수" hint="1년 합계 계산용">
            {({ inputId, describedBy }) => (
              <select id={inputId} aria-describedby={describedBy} className="field tnum" value={months} onChange={(e) => setMonths(Number(e.target.value))}>
                {Array.from({ length: 12 }, (_, i) => 12 - i).map((m) => (
                  <option key={m} value={m}>
                    {m}개월
                  </option>
                ))}
              </select>
            )}
          </Field>
        </div>
      </form>

      <div className="lg:sticky lg:top-6">
        <ResultPanel
          title="매달 비과세 금액"
          basis={
            <>
              요건을 모두 갖추면 월 {fmtWon(SELF_DRIVING_MONTHLY_LIMIT)} 이내는 실비변상적 급여로 근로소득에서 비과세입니다({lawLink(decreeUrl, '소득세법 시행령 제12조 제3호')}).
            </>
          }
        >
          <Odometer value={ready && r.ok ? r.nonTaxable : null} className="text-[clamp(2rem,9vw,3rem)] text-white" />

          {!ready && <p className="mt-4 text-sm text-night-sub">요건을 체크하고 매달 받는 금액을 넣으세요.</p>}

          {ready && r.ok && (
            <>
              <div className="mt-5" aria-hidden="true">
                <div className="flex h-3 overflow-hidden rounded-full bg-slate/50">
                  <div className="h-full bg-night-green transition-[width] duration-300 ease-out" style={{ width: `${share * 100}%` }} />
                </div>
                <div className="mt-2 flex justify-between text-xs text-night-sub">
                  <span>비과세</span>
                  <span>과세</span>
                </div>
              </div>
              <dl className="mt-3 divide-y divide-asphalt-line border-y border-asphalt-line">
                <Row label="매달 받는 금액" value={fmtWon(r.monthly)} />
                <Row label="그중 비과세" value={fmtWon(r.nonTaxable)} />
                <Row label="그중 과세 (근로소득)" value={fmtWon(r.taxable)} strong />
                <Row label={`${months}개월 비과세 합계`} value={fmtWon(r.annualNonTaxable)} />
                <Row label={`${months}개월 과세 합계`} value={fmtWon(r.annualTaxable)} />
              </dl>
              {!r.eligible && (
                <div className="mt-4">
                  <Notice>
                    체크하지 않은 요건이 {r.missing.length}개 있습니다. 요건을 모두 갖추지 않으면 이 조항의 비과세를 적용할 수 없어서, 이 계산기는 전액을 과세로 표시합니다. 실제 지급 방식이 요건에 맞는지는 담당 세무사와 확인하세요.
                  </Notice>
                </div>
              )}
            </>
          )}
        </ResultPanel>
      </div>
    </div>
  );
}
