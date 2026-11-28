// 시그니처: 차량별 계기판 연속선. 운행은 구간, 기록 없는 계기판 공백은 노랑 빗금.
import type { Summary, Trip, User } from "@/lib/types";
import { PURPOSE_COLOR, PURPOSE_LABEL, fmtDate, issueFlags, km1 } from "@/lib/format";
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip";
import { PlateChip } from "@/components/chips";
import { LaneWarnIcon } from "@/components/icons";

type VehicleSummary = Summary["vehicles"][number];

function niceStep(range: number) {
  const raw = range / 4;
  const pow = 10 ** Math.floor(Math.log10(raw || 1));
  const n = raw / pow;
  return (n < 1.5 ? 1 : n < 3.5 ? 2 : n < 7.5 ? 5 : 10) * pow;
}

export function OdometerStrip({
  v,
  model,
  trips,
  users,
  onOpenTrip,
}: {
  v: VehicleSummary;
  model?: string;
  trips: Map<string, Trip>;
  users: Map<string, User>;
  onOpenTrip: (id: string) => void;
}) {
  const values = [...v.segments.flatMap((s) => [s.odoStartKm, s.odoEndKm]), ...v.gaps.flatMap((g) => [g.fromKm, g.toKm])];
  const min = Math.min(...values);
  const max = Math.max(...values);
  const range = Math.max(max - min, 1);
  const pct = (km: number) => ((km - min) / range) * 100;
  const step = niceStep(range);
  const ticks: number[] = [];
  for (let t = Math.ceil(min / step) * step; t < max; t += step) {
    if (pct(t) > 10 && pct(t) < 84) ticks.push(t);
  }
  const recordedKm = v.segments.reduce((s, x) => s + Math.max(0, x.odoEndKm - x.odoStartKm), 0);
  const gapKm = v.gaps.reduce((s, g) => s + (g.toKm - g.fromKm), 0);

  return (
    <div className="grid gap-x-6 gap-y-3 py-5 md:grid-cols-[200px_1fr]">
      <div className="flex flex-wrap items-center gap-x-2 gap-y-1 md:flex-col md:items-start">
        <PlateChip plate={v.plate} />
        <span className="text-sm text-road">{model}</span>
        <span className="tnum text-sm md:mt-1">
          기록 <b>{km1(recordedKm)}</b> km
          {gapKm > 0 && (
            <>
              <span className="text-road">, </span>
              <span className="font-semibold text-on-lane">빈 구간 {km1(gapKm)} km</span>
            </>
          )}
        </span>
      </div>

      <div className="min-w-0">
        {/* 공백 라벨 줄 */}
        <div className="relative h-8">
          {v.gaps.map((g) => (
            <span
              key={`l${g.fromKm}`}
              className="tnum absolute top-0 -translate-x-1/2 whitespace-nowrap rounded-full bg-lane px-2 text-xs font-semibold leading-5 text-on-lane"
              style={{ left: `${Math.min(88, Math.max(12, pct((g.fromKm + g.toKm) / 2)))}%` }}
            >
              기록 없음 {km1(g.toKm - g.fromKm)}km
            </span>
          ))}
        </div>

        {/* 연속선 */}
        <div className="relative h-9 rounded-md bg-muted" role="list" aria-label={`${v.plate} 계기판 연속선`}>
          {v.gaps.map((g) => (
            <div
              key={`g${g.fromKm}`}
              role="listitem"
              aria-label={`기록 없는 구간 ${km1(g.fromKm)}km부터 ${km1(g.toKm)}km까지`}
              className="hatch-lane absolute inset-y-0 rounded-sm"
              style={{ left: `${pct(g.fromKm)}%`, width: `${Math.max(0.6, pct(g.toKm) - pct(g.fromKm))}%` }}
            />
          ))}
          {v.segments.map((s) => {
            const t = trips.get(s.tripId);
            const bad = issueFlags(s.flags).length > 0;
            const label = `${t ? fmtDate(t.startedAt) : ""} ${PURPOSE_LABEL[s.purpose]} ${km1(s.odoStartKm)}km에서 ${km1(s.odoEndKm)}km`;
            return (
              <Tooltip key={s.tripId}>
                <TooltipTrigger asChild>
                  <button
                    type="button"
                    role="listitem"
                    aria-label={`${label}${bad ? ", 확인 필요" : ""}`}
                    onClick={() => onOpenTrip(s.tripId)}
                    className="absolute inset-y-1 rounded-[3px] transition-[filter] hover:brightness-110 focus-visible:z-10"
                    style={{
                      left: `${pct(Math.min(s.odoStartKm, s.odoEndKm))}%`,
                      width: `max(3px, ${Math.abs(pct(s.odoEndKm) - pct(s.odoStartKm))}%)`,
                      background: s.purpose === "unset" ? "#FFFFFF" : PURPOSE_COLOR[s.purpose],
                      boxShadow:
                        s.purpose === "unset"
                          ? "inset 0 0 0 2px #F5B700"
                          : bad
                            ? "inset 0 0 0 2px #3A2E00"
                            : "inset 0 0 0 1px rgba(255,255,255,.55)",
                      opacity: bad ? 0.7 : 1,
                    }}
                  />
                </TooltipTrigger>
                <TooltipContent>
                  <p className="font-semibold">{t ? fmtDate(t.startedAt) : "운행"}</p>
                  <p className="tnum">
                    {PURPOSE_LABEL[s.purpose]} · {km1(s.odoStartKm)} → {km1(s.odoEndKm)} km
                  </p>
                  {t && <p>{users.get(t.driverId)?.name}</p>}
                  {bad && <p className="font-semibold">확인 필요</p>}
                </TooltipContent>
              </Tooltip>
            );
          })}
          {v.segments
            .filter((s) => issueFlags(s.flags).length > 0)
            .map((s) => (
              <span
                key={`w${s.tripId}`}
                className="pointer-events-none absolute -top-2.5 -translate-x-1/2"
                style={{ left: `${pct((s.odoStartKm + s.odoEndKm) / 2)}%` }}
                aria-hidden
              >
                <LaneWarnIcon className="size-4" />
              </span>
            ))}
        </div>

        {/* 눈금 */}
        <div className="tnum relative mt-1.5 h-5 text-xs text-road">
          <span className="absolute left-0">{km1(min)}</span>
          {ticks.map((t) => (
            <span key={t} className="absolute -translate-x-1/2 max-sm:hidden" style={{ left: `${pct(t)}%` }}>
              {km1(t)}
            </span>
          ))}
          <span className="absolute right-0">{km1(max)} km</span>
        </div>
      </div>
    </div>
  );
}

export function StripLegend() {
  const items: Array<{ label: string; swatch: React.ReactNode }> = [
    { label: "일반업무", swatch: <span className="size-3 rounded-[3px] bg-sign" /> },
    { label: "출·퇴근", swatch: <span className="size-3 rounded-[3px] bg-commute" /> },
    { label: "비업무", swatch: <span className="size-3 rounded-[3px] bg-slate" /> },
    { label: "미선택", swatch: <span className="size-3 rounded-[3px] border-2 border-lane bg-surface" /> },
    { label: "기록 없는 구간", swatch: <span className="hatch-lane size-3 rounded-[3px]" /> },
  ];
  return (
    <ul className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-road" aria-label="범례">
      {items.map((i) => (
        <li key={i.label} className="flex items-center gap-1.5">
          {i.swatch}
          {i.label}
        </li>
      ))}
    </ul>
  );
}
