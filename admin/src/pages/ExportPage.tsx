import { useMemo, useState } from "react";
import { Link } from "react-router";
import { toast } from "sonner";
import { IconDownload, IconFileSpreadsheet } from "@tabler/icons-react";
import { useAuth } from "@/app/auth";
import { useLookups, useTrips } from "@/lib/queries";
import { buildLedger, buildWorkbook, downloadWorkbook, fiscalYear } from "@/lib/ledger";
import { km1, todayKst } from "@/lib/format";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { PageHeader } from "@/components/PageHeader";
import { EmptyState, ErrorState, RowsSkeleton } from "@/components/states";
import { LaneWarnIcon } from "@/components/icons";
import { PlateChip } from "@/components/chips";

const ALL = "__all";

export function ExportPage() {
  const { company } = useAuth();
  const today = todayKst();
  const [fyStart, fyEnd] = fiscalYear(today, company?.fiscalStartMonth ?? 1);
  const [from, setFrom] = useState(fyStart);
  const [to, setTo] = useState(fyEnd < today ? fyEnd : today);
  const [vehicleSel, setVehicleSel] = useState(ALL);
  const [previewId, setPreviewId] = useState<string | null>(null);

  const { users, vehicleList, loading } = useLookups();
  const trips = useTrips({ from, to });

  const ledgers = useMemo(() => {
    if (!trips.data) return [];
    const targets = vehicleSel === ALL ? vehicleList : vehicleList.filter((v) => v.id === vehicleSel);
    return targets.map((v) => buildLedger(v, trips.data!, users)).filter((l) => vehicleSel !== ALL || l.rows.length > 0);
  }, [trips.data, vehicleSel, vehicleList, users]);

  const preview = ledgers.find((l) => l.vehicle.id === previewId) ?? ledgers[0];
  const unset = ledgers.reduce((s, l) => s + l.unset, 0);
  const flagged = ledgers.reduce((s, l) => s + l.flagged, 0);
  const validRange = from && to && from <= to;
  const [fyS, fyE] = fiscalYear(from || today, company?.fiscalStartMonth ?? 1);

  const download = () => {
    if (!company || !ledgers.length) return;
    const wb = buildWorkbook(ledgers, company, { from, to });
    const plate = vehicleSel === ALL ? "전체차량" : ledgers[0].vehicle.plate.replace(/\s/g, "");
    downloadWorkbook(wb, `운행기록부_${plate}_${from}_${to}.xlsx`);
    toast.success("운행기록부 엑셀을 내려받았습니다.");
  };

  return (
    <div>
      <PageHeader
        title="국세청 운행기록부"
        sub="업무용승용차 운행기록부 서식(①~⑬)으로 엑셀을 만듭니다. 차량마다 시트 하나씩 들어갑니다."
      />

      <div className="mb-6 grid gap-3 rounded-xl border border-line bg-surface p-4 sm:grid-cols-2 lg:grid-cols-[minmax(0,1.4fr)_repeat(2,minmax(0,1fr))_auto] lg:items-end">
        <div className="flex min-w-0 flex-col gap-1">
          <Label htmlFor="x-vehicle" className="text-xs text-road">
            차량
          </Label>
          <Select
            value={vehicleSel}
            onValueChange={(v) => {
              setVehicleSel(v);
              setPreviewId(null);
            }}
          >
            <SelectTrigger id="x-vehicle" className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value={ALL}>운행이 있는 모든 차량</SelectItem>
              {vehicleList.map((v) => (
                <SelectItem key={v.id} value={v.id}>
                  {v.plate} {v.model}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
        <div className="flex min-w-0 flex-col gap-1">
          <Label htmlFor="x-from" className="text-xs text-road">
            시작일
          </Label>
          <Input id="x-from" type="date" className="tnum" value={from} max={to} onChange={(e) => setFrom(e.target.value)} />
        </div>
        <div className="flex min-w-0 flex-col gap-1">
          <Label htmlFor="x-to" className="text-xs text-road">
            종료일
          </Label>
          <Input id="x-to" type="date" className="tnum" value={to} min={from} onChange={(e) => setTo(e.target.value)} />
        </div>
        <Button
          onClick={download}
          disabled={!validRange || !ledgers.length || trips.isLoading}
          className="h-10 sm:col-span-2 lg:col-span-1"
        >
          <IconDownload stroke={1.75} />
          엑셀 받기
        </Button>
      </div>

      {(unset > 0 || flagged > 0) && (
        <div role="status" className="mb-6 flex gap-3 rounded-xl border border-lane bg-lane-tint p-4 text-sm text-on-lane">
          <LaneWarnIcon className="mt-0.5 size-5 shrink-0" />
          <div>
            <p className="font-semibold">받기 전에 확인하세요</p>
            <p className="mt-0.5">
              {unset > 0 && <>목적 미선택 {unset}건은 업무용 사용거리에 들어가지 않습니다. </>}
              {flagged > 0 && <>확인 필요 {flagged}건은 비고에 표시됩니다. </>}
              <Link
                className="font-semibold underline"
                to={`/trips?from=${from}&to=${to}&${unset > 0 ? "purpose=unset" : "flag=any"}`}
              >
                운행에서 고치기
              </Link>
            </p>
          </div>
        </div>
      )}

      {!validRange ? (
        <p className="rounded-xl border border-line bg-surface p-6 text-sm text-stop" role="alert">
          시작일이 종료일보다 늦습니다. 기간을 다시 고르세요.
        </p>
      ) : trips.isLoading || loading ? (
        <div className="overflow-hidden rounded-xl border border-line bg-surface">
          <RowsSkeleton rows={6} />
        </div>
      ) : trips.isError ? (
        <ErrorState error={trips.error} onRetry={() => trips.refetch()} />
      ) : !preview ? (
        <div className="rounded-xl border border-line bg-surface">
          <EmptyState
            icon={<IconFileSpreadsheet className="size-6" stroke={1.75} />}
            title="이 기간에는 운행이 없습니다"
            body="기간이나 차량을 바꿔 보세요."
          />
        </div>
      ) : (
        <section aria-labelledby="preview-h">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
            <h2 id="preview-h" className="text-lg font-bold">
              미리 보기
            </h2>
            {ledgers.length > 1 && (
              <Tabs value={preview.vehicle.id} onValueChange={setPreviewId}>
                <TabsList>
                  {ledgers.map((l) => (
                    <TabsTrigger key={l.vehicle.id} value={l.vehicle.id} className="tnum">
                      {l.vehicle.plate}
                    </TabsTrigger>
                  ))}
                </TabsList>
              </Tabs>
            )}
          </div>

          <div className="overflow-hidden rounded-xl border border-line bg-surface">
            <dl className="grid grid-cols-2 gap-x-6 gap-y-3 border-b border-line p-5 text-sm md:grid-cols-4">
              <div>
                <dt className="text-road">사업연도</dt>
                <dd className="tnum font-semibold">
                  {fyS.replaceAll("-", ".")} ~ {fyE.replaceAll("-", ".")}
                </dd>
              </div>
              <div>
                <dt className="text-road">법인명(상호)</dt>
                <dd className="font-semibold">{company?.name}</dd>
              </div>
              <div>
                <dt className="text-road">사업자등록번호</dt>
                <dd className="tnum font-semibold">
                  {company?.bizNo || (
                    <Link to="/settings" className="text-stop underline">
                      입력하기
                    </Link>
                  )}
                </dd>
              </div>
              <div>
                <dt className="text-road">①차종 · ②자동차등록번호</dt>
                <dd className="flex items-center gap-2 font-semibold">
                  {preview.vehicle.model} <PlateChip plate={preview.vehicle.plate} className="h-6 text-xs" />
                </dd>
              </div>
            </dl>

            <div className="overflow-x-auto">
              <table className="tnum w-full min-w-[880px] border-collapse text-sm">
                <thead className="text-road">
                  <tr className="border-b border-line">
                    <th rowSpan={2} className="px-3 py-2 text-left font-semibold">
                      ③사용일자(요일)
                    </th>
                    <th colSpan={2} className="px-3 py-2 text-left font-semibold">
                      ④사용자
                    </th>
                    <th rowSpan={2} className="px-3 py-2 text-right font-semibold">
                      ⑤주행 전 계기판(㎞)
                    </th>
                    <th rowSpan={2} className="px-3 py-2 text-right font-semibold">
                      ⑥주행 후 계기판(㎞)
                    </th>
                    <th rowSpan={2} className="px-3 py-2 text-right font-semibold">
                      ⑦주행거리(㎞)
                    </th>
                    <th colSpan={2} className="px-3 py-2 text-center font-semibold">
                      업무용 사용거리(㎞)
                    </th>
                    <th rowSpan={2} className="px-3 py-2 text-left font-semibold">
                      ⑩비고
                    </th>
                  </tr>
                  <tr className="border-b border-line">
                    <th className="px-3 pb-2 text-left font-semibold">부서</th>
                    <th className="px-3 pb-2 text-left font-semibold">성명</th>
                    <th className="px-3 pb-2 text-right font-semibold">⑧출·퇴근용</th>
                    <th className="px-3 pb-2 text-right font-semibold">⑨일반 업무용</th>
                  </tr>
                </thead>
                <tbody>
                  {preview.rows.map((r) => (
                    <tr key={r.tripId} className="h-11 border-b border-line">
                      <td className="px-3 whitespace-nowrap">{r.date}</td>
                      <td className="px-3 whitespace-nowrap">{r.dept}</td>
                      <td className="px-3 whitespace-nowrap">{r.name}</td>
                      <td className="px-3 text-right">{km1(r.odoStart)}</td>
                      <td className="px-3 text-right">{km1(r.odoEnd)}</td>
                      <td className="px-3 text-right font-semibold">{km1(r.km)}</td>
                      <td className="px-3 text-right">{r.commuteKm ? km1(r.commuteKm) : ""}</td>
                      <td className="px-3 text-right">{r.businessKm ? km1(r.businessKm) : ""}</td>
                      <td className="max-w-[260px] px-3 text-road">{r.note}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <dl className="grid gap-px bg-line sm:grid-cols-3">
              <div className="bg-surface p-5">
                <dt className="text-sm text-road">⑪사업연도 총주행 거리</dt>
                <dd className="tnum text-2xl font-bold">{km1(preview.totalKm)} km</dd>
              </div>
              <div className="bg-surface p-5">
                <dt className="text-sm text-road">⑫업무용 사용거리 (⑧+⑨)</dt>
                <dd className="tnum text-2xl font-bold">{km1(preview.businessUseKm)} km</dd>
              </div>
              <div className="bg-tint p-5">
                <dt className="text-sm text-secondary-foreground">⑬업무사용비율 (⑫÷⑪)</dt>
                <dd className="tnum text-2xl font-bold text-sign">{(preview.ratio * 100).toFixed(1)}%</dd>
              </div>
            </dl>
          </div>
          <p className="mt-2 text-xs text-road">
            {preview.rows.length}건. 합계는 고른 기간({from.replaceAll("-", ".")} ~ {to.replaceAll("-", ".")}) 기준입니다. 계산
            결과는 기록을 정리한 것이며 세무 판단은 세무 전문가에게 확인하세요.
          </p>
        </section>
      )}
    </div>
  );
}
