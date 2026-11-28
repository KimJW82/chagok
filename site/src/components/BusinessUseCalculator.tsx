import { useMemo, useState } from 'react';
import { calcBusinessUse, rentDepreciationEquivalent, type Acquisition, type Entity, type Scenario } from '../lib/calc/businessUse';
import { fmtPct, fmtWon } from '../lib/calc/format';
import { Check, Field, NumberField, Odometer, Segmented, toNumber } from './ui';
import { Notice, ResultPanel, Row, lawLink } from './ResultPanel';

interface Links {
  citNoLog: string;
  iitNoLog: string;
  citDep: string;
  citInsurance: string;
  iitInsurance: string;
  citSpecial: string;
  citRule: string;
}

const ENTITIES = [
  { value: 'corp', label: '법인' },
  { value: 'individual', label: '개인사업자', sub: '복식부기의무자' },
] as const;

const ACQ = [
  { value: 'purchase', label: '구입' },
  { value: 'lease', label: '리스' },
  { value: 'rent', label: '렌트' },
] as const;

function ScenarioBlock({ title, s, primary }: { title: string; s: Scenario; primary?: boolean }) {
  return (
    <div className={primary ? '' : 'mt-6 border-t border-asphalt-line pt-5'}>
      <h3 className="text-sm font-semibold text-night-text">{title}</h3>
      <p className="mt-1 text-xs text-night-sub">비용으로 인정되는 금액 (업무사용금액)</p>
      <Odometer value={s.businessAmount} className={`mt-2 text-white ${primary ? 'text-[clamp(1.75rem,8vw,2.5rem)]' : 'text-[clamp(1.5rem,6.5vw,2rem)]'}`} />
      <dl className="mt-3 divide-y divide-asphalt-line border-y border-asphalt-line">
        <Row label="업무사용비율" value={fmtPct(s.ratio)} />
        <Row label="인정되지 않는 금액" value={fmtWon(s.nonBusinessAmount)} />
        <Row label="업무사용금액 중 감가상각비" value={fmtWon(s.depreciationBusiness)} />
        <Row label="한도 초과로 다음 해로 넘기는 금액" value={fmtWon(s.carryOver)} />
        <Row label="올해 비용으로 넣는 금액" value={fmtWon(s.deductibleThisYear)} strong />
      </dl>
    </div>
  );
}

export default function BusinessUseCalculator({ links }: { links: Links }) {
  const [entity, setEntity] = useState<Entity>('corp');
  const [months, setMonths] = useState(12);
  const [acq, setAcq] = useState<Acquisition>('purchase');
  const [totalCost, setTotalCost] = useState('');
  const [dep, setDep] = useState('');
  const [rent, setRent] = useState('');
  const [totalKm, setTotalKm] = useState('');
  const [businessKm, setBusinessKm] = useState('');
  const [insured, setInsured] = useState(true);
  const [special, setSpecial] = useState(false);

  const depreciation = acq === 'rent' ? (toNumber(rent) === null ? null : rentDepreciationEquivalent(toNumber(rent) as number)) : toNumber(dep);

  const r = useMemo(
    () =>
      calcBusinessUse({
        entity,
        months,
        totalCost: toNumber(totalCost),
        depreciation: depreciation ?? 0,
        totalKm: toNumber(totalKm),
        businessKm: toNumber(businessKm),
        insured,
        specialCorp: special,
      }),
    [entity, months, totalCost, depreciation, totalKm, businessKm, insured, special],
  );

  const hasCost = totalCost !== '';
  const ready = r.ok && hasCost;
  const costErr = hasCost && !r.ok && r.error === 'totalCost' ? '금액을 확인하세요.' : null;
  const depErr = !r.ok && r.error === 'depreciationOverCost' ? '관련비용 합계보다 클 수 없습니다.' : null;
  const kmIssue = r.ok ? r.withLogIssue : null;
  const kmErr = kmIssue === 'businessOverTotal' ? '업무용 사용거리가 총주행거리보다 큽니다.' : kmIssue === 'zeroTotal' && totalKm !== '' ? '총주행거리가 0km이면 비율을 계산할 수 없습니다.' : null;

  const depLabel = acq === 'purchase' ? '그중 감가상각비' : acq === 'lease' ? '그중 감가상각비 상당액' : '그중 렌트 임차료';
  const depHint =
    acq === 'purchase' ? (
      <>정액법, 내용연수 5년으로 계산한 올해 감가상각비입니다.</>
    ) : acq === 'lease' ? (
      <>리스료에서 보험료·자동차세·수선유지비를 뺀 금액입니다. 수선유지비를 나누기 어려우면 (리스료 − 보험료 − 자동차세)의 7%를 수선유지비로 볼 수 있습니다.</>
    ) : (
      <>
        렌트 차량은 임차료의 70%를 감가상각비 상당액으로 봅니다.
        {depreciation !== null && <> 이 입력값으로는 <strong className="tnum font-semibold text-asphalt">{fmtWon(depreciation)}</strong>입니다.</>}
      </>
    );

  const diff = r.ok && r.withLog ? r.withLog.businessAmount - r.withoutLog.businessAmount : null;
  const noLogLink = entity === 'corp' ? links.citNoLog : links.iitNoLog;

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_440px] lg:items-start">
      <form className="flex flex-col gap-6 rounded-[16px] border border-line bg-surface p-5 md:p-6" onSubmit={(e) => e.preventDefault()} aria-label="업무사용비율 계산 입력">
        <div className="grid gap-5 sm:grid-cols-2">
          <Segmented legend="사업자 구분" value={entity} options={ENTITIES} onChange={setEntity} />
          <Field label="올해 보유·임차한 개월 수" hint="1개월이 안 되는 날은 1개월로 셉니다.">
            {({ inputId, describedBy }) => (
              <select id={inputId} aria-describedby={describedBy} className="field tnum" value={months} onChange={(e) => setMonths(Number(e.target.value))}>
                {Array.from({ length: 12 }, (_, i) => 12 - i).map((m) => (
                  <option key={m} value={m}>
                    {m}개월{m === 12 ? ' (1년 내내)' : ''}
                  </option>
                ))}
              </select>
            )}
          </Field>
        </div>

        <Segmented legend="차량을 어떻게 마련했나요" value={acq} options={ACQ} onChange={setAcq} />

        <NumberField
          label="올해 업무용승용차 관련비용 합계"
          unit="원"
          value={totalCost}
          onChange={setTotalCost}
          placeholder="금액 입력"
          error={costErr}
          hint="감가상각비(또는 리스·렌트료), 유류비, 보험료, 수선비, 자동차세, 통행료, 금융리스 이자 등을 모두 더한 금액입니다."
        />
        <NumberField
          label={depLabel}
          unit="원"
          value={acq === 'rent' ? rent : dep}
          onChange={acq === 'rent' ? setRent : setDep}
          placeholder="금액 입력"
          hint={depHint}
          error={depErr}
        />

        <div role="group" aria-labelledby="km-group" className="flex flex-col gap-4 border-t border-line pt-5">
          <p id="km-group" className="text-[0.9375rem] font-semibold">운행기록부의 거리 (있을 때)</p>
          <div className="grid gap-5 sm:grid-cols-2">
            <NumberField label="총주행거리 ⑪" unit="km" decimal value={totalKm} onChange={setTotalKm} placeholder="거리 입력" />
            <NumberField label="업무용 사용거리 ⑫" unit="km" decimal value={businessKm} onChange={setBusinessKm} placeholder="거리 입력" error={kmErr} />
          </div>
          <p className="text-sm leading-relaxed text-road">업무용 사용거리에는 거래처 방문, 회의, 판촉뿐 아니라 출·퇴근 거리도 들어갑니다. 비워 두면 운행기록이 없을 때만 계산합니다.</p>
        </div>

        {entity === 'corp' ? (
          <fieldset className="flex flex-col gap-1">
            <legend className="mb-1 text-[0.9375rem] font-semibold">법인 요건</legend>
            <Check checked={insured} onChange={setInsured}>
              사업연도 전체 기간 업무전용자동차보험(임직원 등이 운전할 때만 보상)에 가입했습니다.
            </Check>
            <Check checked={special} onChange={setSpecial}>
              다음 세 가지를 모두 갖춘 법인입니다: 지배주주 등 지분 50% 초과, 부동산임대업이 주업이거나 임대·이자·배당 수입이 매출의 50% 이상, 상시근로자 5명 미만.
            </Check>
          </fieldset>
        ) : (
          <p className="rounded-[10px] bg-paper px-4 py-3 text-sm leading-relaxed text-road">
            개인사업자는 업무전용자동차보험에 가입하지 않아도 <strong className="font-semibold text-asphalt">1대</strong>는 업무사용비율 금액을 그대로 인정받고, 2대째부터는 0%입니다(2024~2025년 발생 비용은 일부 사업자에 50% 경과 규정). 이 계산기는 차량 1대 기준입니다.
          </p>
        )}
      </form>

      <div className="lg:sticky lg:top-6">
        <ResultPanel
          title="차량 1대, 올해 기준"
          basis={
            <>
              운행기록이 없으면 관련비용이 {r.ok ? fmtWon(Math.round(r.noLogLimit)) : '1,500만 원'} 이하일 때 100%, 넘으면 그 금액 ÷ 관련비용만 인정합니다({lawLink(noLogLink, entity === 'corp' ? '법인세법 시행령 제50조의2 제7항' : '소득세법 시행령 제78조의3 제7항')}). 감가상각비 한도는 연{' '}
              {r.ok ? fmtWon(Math.round(r.depreciationLimit)) : '800만 원'}입니다({lawLink(links.citDep, entity === 'corp' ? '법인세법 제27조의2 제3항' : '소득세법 제33조의2 제2항')}).
            </>
          }
        >
          {!ready && <p className="text-sm text-night-sub">관련비용 합계를 넣으면 운행기록이 있을 때와 없을 때를 나란히 계산합니다.</p>}

          {ready && r.ok && (
            <>
              {r.zeroedByInsurance && (
                <div className="mb-4">
                  <Notice>
                    업무전용자동차보험에 가입하지 않은 법인은 업무사용금액이 0원입니다({lawLink(links.citInsurance, '법인세법 시행령 제50조의2 제4항')}). 일부 기간만 가입했으면 가입 일수 비율로 계산합니다.
                  </Notice>
                </div>
              )}
              {r.withLog ? (
                <ScenarioBlock title="운행기록이 있을 때" s={r.withLog} primary />
              ) : (
                <div>
                  <h3 className="text-sm font-semibold text-night-text">운행기록이 있을 때</h3>
                  <p className="mt-2 text-sm text-night-sub">
                    {kmIssue === 'businessOverTotal'
                      ? '업무용 사용거리가 총주행거리보다 커서 계산하지 않았습니다.'
                      : kmIssue === 'zeroTotal' && totalKm !== ''
                        ? '총주행거리가 0km라 비율을 계산할 수 없습니다.'
                        : '운행기록부의 총주행거리와 업무용 사용거리를 넣으면 계산합니다.'}
                  </p>
                </div>
              )}
              <ScenarioBlock title="운행기록이 없을 때" s={r.withoutLog} />
              {diff !== null && diff !== 0 && !r.zeroedByInsurance && (
                <p className="mt-5 rounded-[10px] bg-asphalt-2 px-3.5 py-3 text-sm leading-relaxed text-night-text">
                  이 입력값에서는 운행기록이 있을 때 비용으로 인정되는 금액이{' '}
                  <strong className="tnum font-semibold text-white">{fmtWon(Math.abs(diff))}</strong> {diff > 0 ? '많습니다' : '적습니다'}.
                </p>
              )}
            </>
          )}
        </ResultPanel>
      </div>
    </div>
  );
}
