import { useMemo, useState } from 'react';
import { IconDownload, IconPlus, IconTrash } from '@tabler/icons-react';
import { calcFuelSettlement, type FuelMethod } from '../lib/calc/fuel';
import { fmtNum, fmtWon, type Rounding } from '../lib/calc/format';
import { NumberField, Odometer, Segmented, toNumber } from './ui';
import { ResultPanel, Row } from './ResultPanel';

type Fuel = 'L' | 'kWh';
interface RowState {
  id: number;
  name: string;
  km: string;
}

const METHODS = [
  { value: 'perKm', label: 'km당 단가', sub: '거리 × 단가' },
  { value: 'efficiency', label: '연비와 유가', sub: '거리 ÷ 연비 × 유가' },
] as const;

const FUELS = [
  { value: 'L', label: '휘발유·경유·LPG', sub: 'L 기준' },
  { value: 'kWh', label: '전기', sub: 'kWh 기준' },
] as const;

const ROUNDING = [
  { value: 'round', label: '원 미만 반올림' },
  { value: 'floor', label: '원 미만 버림' },
] as const;

export default function FuelCalculator({ opinetUrl }: { opinetUrl: string }) {
  const [method, setMethod] = useState<FuelMethod>('perKm');
  const [fuel, setFuel] = useState<Fuel>('L');
  const [pricePerKm, setPricePerKm] = useState('');
  const [efficiency, setEfficiency] = useState('');
  const [unitPrice, setUnitPrice] = useState('');
  const [rounding, setRounding] = useState<Rounding>('round');
  const [rows, setRows] = useState<RowState[]>([{ id: 1, name: '', km: '' }]);
  const [nextId, setNextId] = useState(2);

  const params = {
    method,
    pricePerKm: toNumber(pricePerKm),
    efficiency: toNumber(efficiency),
    unitPrice: toNumber(unitPrice),
    rounding,
  };
  const anyDistance = rows.some((r) => r.km !== '');
  const result = useMemo(
    () =>
      calcFuelSettlement(
        rows.filter((r) => r.km !== '' || rows.length === 1).map((r) => ({ name: r.name, distanceKm: toNumber(r.km) })),
        params,
      ),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [rows, method, pricePerKm, efficiency, unitPrice, rounding],
  );

  const ready = result.ok && anyDistance;
  const showErr = (k: string) => anyDistance && !result.ok && result.error === k;
  const unit = fuel;

  const updateRow = (id: number, patch: Partial<RowState>) => setRows((rs) => rs.map((r) => (r.id === id ? { ...r, ...patch } : r)));
  const addRow = () => {
    setRows((rs) => [...rs, { id: nextId, name: '', km: '' }]);
    setNextId((n) => n + 1);
  };
  const removeRow = (id: number) => setRows((rs) => (rs.length > 1 ? rs.filter((r) => r.id !== id) : rs));

  const downloadCsv = () => {
    if (!result.ok) return;
    const head =
      method === 'perKm'
        ? ['이름', '주행거리(km)', 'km당 단가(원)', '금액(원)']
        : ['이름', '주행거리(km)', `연비(km/${unit})`, `단가(원/${unit})`, `사용량(${unit})`, '금액(원)'];
    const lines = result.rows.map((r) =>
      method === 'perKm'
        ? [r.name, r.distanceKm, params.pricePerKm, r.amount]
        : [r.name, r.distanceKm, params.efficiency, params.unitPrice, r.fuelUsed?.toFixed(2), r.amount],
    );
    const total = method === 'perKm' ? ['합계', result.totalKm, '', result.totalAmount] : ['합계', result.totalKm, '', '', '', result.totalAmount];
    const csv = [head, ...lines, total]
      .map((cols) => cols.map((c) => `"${String(c ?? '').replace(/"/g, '""')}"`).join(','))
      .join('\r\n');
    const blob = new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = '유류비_정산표.csv';
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  };

  const single = result.ok && result.rows.length === 1 ? result.rows[0] : null;

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_420px] lg:items-start">
      <form className="flex flex-col gap-6 rounded-[16px] border border-line bg-surface p-5 md:p-6" onSubmit={(e) => e.preventDefault()} aria-label="유류비 계산 입력">
        <Segmented legend="계산 방식" value={method} options={METHODS} onChange={setMethod} />

        {method === 'perKm' ? (
          <NumberField
            label="km당 단가"
            unit="원/km"
            value={pricePerKm}
            onChange={setPricePerKm}
            placeholder="회사 규정 단가"
            hint="회사 여비 규정에 정한 1km당 금액을 넣으세요."
            error={showErr('pricePerKm') ? 'km당 단가를 입력하세요.' : null}
          />
        ) : (
          <>
            <Segmented legend="연료" value={fuel} options={FUELS} onChange={setFuel} />
            <div className="grid gap-5 sm:grid-cols-2">
              <NumberField
                label="연비"
                unit={`km/${unit}`}
                decimal
                value={efficiency}
                onChange={setEfficiency}
                placeholder="예: 12.5"
                error={showErr('efficiency') ? '0보다 큰 연비를 입력하세요.' : null}
              />
              <NumberField
                label={fuel === 'L' ? '유가' : '충전 단가'}
                unit={`원/${unit}`}
                value={unitPrice}
                onChange={setUnitPrice}
                placeholder={fuel === 'L' ? '예: 1,700' : '예: 350'}
                error={showErr('unitPrice') ? '단가를 입력하세요.' : null}
              />
            </div>
            <p className="-mt-2 text-sm leading-relaxed text-road">
              {fuel === 'L' ? '오늘 지역별 평균 유가는 ' : '충전 단가는 이용한 충전소 요금이나 회사 규정을 따르세요. 유가는 '}
              <a href={opinetUrl} target="_blank" rel="noopener" className="font-semibold text-sign underline">
                오피넷(한국석유공사)
              </a>
              에서 확인해 직접 입력하세요. 이 계산기는 유가를 자동으로 가져오지 않습니다.
            </p>
          </>
        )}

        <fieldset className="flex flex-col gap-2">
          <legend className="mb-1 text-[0.9375rem] font-semibold">정산 대상과 주행거리</legend>
          <div className="hidden grid-cols-[minmax(0,1fr)_10rem_2.75rem] gap-2 px-0.5 text-xs font-semibold text-road sm:grid">
            <span>이름(선택)</span>
            <span className="text-right">주행거리</span>
            <span />
          </div>
          <ul className="flex flex-col gap-2">
            {rows.map((r, i) => {
              const bad = !result.ok && result.error === 'distance' && anyDistance && r.km !== '' && toNumber(r.km) === null;
              return (
                <li key={r.id} className="grid grid-cols-[minmax(0,1fr)_8.5rem_2.75rem] gap-2 sm:grid-cols-[minmax(0,1fr)_10rem_2.75rem]">
                  <input
                    className="field"
                    aria-label={`${i + 1}번째 정산 대상 이름`}
                    placeholder={`예: 직원 ${i + 1}`}
                    value={r.name}
                    onChange={(e) => updateRow(r.id, { name: e.target.value })}
                  />
                  <div className="relative">
                    <input
                      className="field tnum pr-10 text-right"
                      aria-label={`${i + 1}번째 주행거리 (km)`}
                      inputMode="decimal"
                      placeholder="거리"
                      value={r.km}
                      aria-invalid={bad || undefined}
                      onChange={(e) => updateRow(r.id, { km: e.target.value.replace(/[^\d.,]/g, '') })}
                    />
                    <span className="pointer-events-none absolute inset-y-0 right-3 flex items-center text-sm font-semibold text-road">km</span>
                  </div>
                  <button
                    type="button"
                    className="inline-flex h-12 w-11 items-center justify-center rounded-[10px] text-road hover:bg-paper hover:text-stop disabled:opacity-30"
                    onClick={() => removeRow(r.id)}
                    disabled={rows.length === 1}
                    aria-label={`${i + 1}번째 정산 대상 지우기`}
                  >
                    <IconTrash size={20} stroke={1.75} aria-hidden="true" />
                  </button>
                </li>
              );
            })}
          </ul>
          <div className="flex flex-wrap gap-2 pt-1">
            <button type="button" className="btn-quiet" onClick={addRow}>
              <IconPlus size={18} stroke={1.75} aria-hidden="true" />
              정산 대상 추가
            </button>
          </div>
        </fieldset>

        <Segmented legend="원 단위 처리" value={rounding} options={ROUNDING} onChange={setRounding} />
      </form>

      <div className="lg:sticky lg:top-6">
        <ResultPanel
          title={result.ok && result.rows.length > 1 ? `유류비 합계 (${result.rows.length}명)` : '유류비'}
          basis={
            <>
              계산식:{' '}
              {method === 'perKm' ? (
                <span className="text-night-text">주행거리 × km당 단가</span>
              ) : (
                <span className="text-night-text">주행거리 ÷ 연비 × {fuel === 'L' ? '유가' : '충전 단가'}</span>
              )}
              . 단가와 연비 기준은 법으로 정해져 있지 않으니 회사 규정을 따르세요.
            </>
          }
        >
          <Odometer value={ready && result.ok ? result.totalAmount : null} className="text-[clamp(2rem,9vw,3rem)] text-white" />

          {ready && result.ok && (
            <dl className="mt-5 divide-y divide-asphalt-line border-y border-asphalt-line">
              <Row label="총 주행거리" value={`${fmtNum(result.totalKm)} km`} />
              {method === 'efficiency' && (
                <>
                  <Row label="km당 연료비" value={`${fmtNum(result.perKmEffective)}원`} />
                  <Row label={`사용 연료`} value={`${fmtNum(result.rows.reduce((s, r) => s + (r.fuelUsed ?? 0), 0))} ${unit}`} />
                </>
              )}
              {single && (
                <Row
                  label="계산"
                  value={
                    method === 'perKm'
                      ? `${fmtNum(single.distanceKm)} × ${fmtNum(params.pricePerKm ?? 0)}`
                      : `${fmtNum(single.distanceKm)} ÷ ${fmtNum(params.efficiency ?? 0)} × ${fmtNum(params.unitPrice ?? 0)}`
                  }
                />
              )}
            </dl>
          )}

          {ready && result.ok && result.rows.length > 1 && (
            <table className="mt-4 w-full text-sm">
              <caption className="sr-only">사람별 유류비</caption>
              <thead>
                <tr className="text-left text-night-sub">
                  <th scope="col" className="py-1.5 font-semibold">이름</th>
                  <th scope="col" className="py-1.5 text-right font-semibold">거리</th>
                  <th scope="col" className="py-1.5 text-right font-semibold">금액</th>
                </tr>
              </thead>
              <tbody className="tnum">
                {result.rows.map((r, i) => (
                  <tr key={i} className="border-t border-asphalt-line">
                    <td className="py-1.5">{r.name || `${i + 1}번`}</td>
                    <td className="py-1.5 text-right">{fmtNum(r.distanceKm)} km</td>
                    <td className="py-1.5 text-right text-white">{fmtWon(r.amount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          {!ready && <p className="mt-4 text-sm text-night-sub">단가와 주행거리를 넣으면 바로 계산합니다.</p>}

          {ready && (
            <button
              type="button"
              onClick={downloadCsv}
              className="mt-5 inline-flex min-h-11 items-center gap-2 rounded-[10px] border border-asphalt-line px-3.5 text-sm font-semibold text-white hover:bg-asphalt-2"
            >
              <IconDownload size={18} stroke={1.75} aria-hidden="true" />
              정산표 CSV 받기 (엑셀에서 열림)
            </button>
          )}
        </ResultPanel>
      </div>
    </div>
  );
}
