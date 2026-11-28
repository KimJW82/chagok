import { IconArrowNarrowRight, IconChevronDown, IconChevronUp, IconSelector } from "@tabler/icons-react";
import type { Trip, User, Vehicle } from "@/lib/types";
import { fmtDate, fmtTime, issueFlags, km1, mToKm } from "@/lib/format";
import { cn } from "@/lib/utils";
import { Checkbox } from "@/components/ui/checkbox";
import { PlateChip, PurposeChip } from "@/components/chips";
import { LaneWarnIcon } from "@/components/icons";
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip";
import { FLAG_LABEL } from "@/lib/format";

export type SortKey = "date" | "driver" | "vehicle" | "distance";
export type Sort = { key: SortKey; dir: "asc" | "desc" };

export function sortTrips(trips: Trip[], sort: Sort, users: Map<string, User>, vehicles: Map<string, Vehicle>) {
  const m = sort.dir === "asc" ? 1 : -1;
  const val = (t: Trip): string | number => {
    switch (sort.key) {
      case "date":
        return t.startedAt;
      case "driver":
        return users.get(t.driverId)?.name ?? "";
      case "vehicle":
        return vehicles.get(t.vehicleId)?.plate ?? "";
      case "distance":
        return t.distanceM;
    }
  };
  return [...trips].sort((a, b) => {
    const x = val(a);
    const y = val(b);
    const c = typeof x === "number" ? x - (y as number) : String(x).localeCompare(String(y), "ko");
    return c * m || b.startedAt.localeCompare(a.startedAt);
  });
}

function WarnCell({ trip }: { trip: Trip }) {
  const issues = issueFlags(trip.flags);
  if (!issues.length) return <span className="block size-5" aria-hidden />;
  return (
    <Tooltip>
      <TooltipTrigger asChild>
        <span className="block size-5" tabIndex={-1}>
          <LaneWarnIcon title={`확인 필요: ${issues.map((f) => FLAG_LABEL[f]).join(", ")}`} />
        </span>
      </TooltipTrigger>
      <TooltipContent side="right">{issues.map((f) => FLAG_LABEL[f]).join(", ")}</TooltipContent>
    </Tooltip>
  );
}

function SortHeader({
  label,
  k,
  sort,
  onSort,
  className,
}: {
  label: string;
  k: SortKey;
  sort?: Sort;
  onSort?: (s: Sort) => void;
  className?: string;
}) {
  if (!onSort || !sort) return <th className={cn("px-3 text-left font-semibold", className)}>{label}</th>;
  const active = sort.key === k;
  const Icon = !active ? IconSelector : sort.dir === "asc" ? IconChevronUp : IconChevronDown;
  return (
    <th
      className={cn("px-3 font-semibold", className)}
      aria-sort={active ? (sort.dir === "asc" ? "ascending" : "descending") : "none"}
    >
      <button
        type="button"
        className={cn(
          "inline-flex items-center gap-1 rounded hover:text-asphalt",
          className?.includes("text-right") && "flex-row-reverse",
          active ? "text-asphalt" : "text-road",
        )}
        onClick={() => onSort({ key: k, dir: active && sort.dir === "desc" ? "asc" : "desc" })}
      >
        {label}
        <Icon className="size-4" stroke={1.75} aria-hidden />
      </button>
    </th>
  );
}

export function TripTable({
  trips,
  users,
  vehicles,
  onOpen,
  selected,
  onSelectedChange,
  sort,
  onSort,
}: {
  trips: Trip[];
  users: Map<string, User>;
  vehicles: Map<string, Vehicle>;
  onOpen: (t: Trip) => void;
  selected?: Set<string>;
  onSelectedChange?: (s: Set<string>) => void;
  sort?: Sort;
  onSort?: (s: Sort) => void;
}) {
  const selectable = !!selected && !!onSelectedChange;
  const allChecked = selectable && trips.length > 0 && trips.every((t) => selected!.has(t.id));
  const someChecked = selectable && trips.some((t) => selected!.has(t.id));
  const toggle = (id: string) => {
    const s = new Set(selected);
    if (s.has(id)) s.delete(id);
    else s.add(id);
    onSelectedChange!(s);
  };

  return (
    <>
      {/* 데스크톱 표 */}
      <div className="hidden overflow-x-auto md:block">
        <table className="w-full min-w-[900px] border-collapse text-sm">
          <thead>
            <tr className="h-11 border-b border-line text-road">
              {selectable && (
                <th className="w-10 pl-4">
                  <Checkbox
                    aria-label="이 목록 전체 선택"
                    checked={allChecked ? true : someChecked ? "indeterminate" : false}
                    onCheckedChange={(c) => onSelectedChange!(c ? new Set(trips.map((t) => t.id)) : new Set())}
                  />
                </th>
              )}
              <th className="w-9 pl-3" aria-label="확인 필요" />
              <SortHeader label="날짜" k="date" sort={sort} onSort={onSort} className="text-left" />
              <SortHeader label="운전자" k="driver" sort={sort} onSort={onSort} className="text-left" />
              <SortHeader label="차량" k="vehicle" sort={sort} onSort={onSort} className="text-left" />
              <th className="px-3 text-left font-semibold">목적</th>
              <th className="px-3 text-left font-semibold">출발 → 도착</th>
              <SortHeader label="거리(km)" k="distance" sort={sort} onSort={onSort} className="text-right" />
              <th className="px-3 pr-4 text-right font-semibold">계기판(km)</th>
            </tr>
          </thead>
          <tbody>
            {trips.map((t) => {
              const u = users.get(t.driverId);
              const v = vehicles.get(t.vehicleId);
              const checked = selected?.has(t.id);
              return (
                <tr
                  key={t.id}
                  className={cn(
                    "h-11 cursor-pointer border-b border-line transition-colors last:border-b-0 hover:bg-accent",
                    checked && "bg-tint hover:bg-tint",
                  )}
                  onClick={() => onOpen(t)}
                >
                  {selectable && (
                    <td className="pl-4" onClick={(e) => e.stopPropagation()}>
                      <Checkbox
                        aria-label={`${fmtDate(t.startedAt)} 운행 선택`}
                        checked={checked}
                        onCheckedChange={() => toggle(t.id)}
                      />
                    </td>
                  )}
                  <td className="pl-3">
                    <WarnCell trip={t} />
                  </td>
                  <td className="px-3 whitespace-nowrap">
                    <button
                      type="button"
                      className="text-left hover:underline"
                      onClick={(e) => {
                        e.stopPropagation();
                        onOpen(t);
                      }}
                    >
                      {fmtDate(t.startedAt)} <span className="tnum text-road">{fmtTime(t.startedAt)}</span>
                    </button>
                  </td>
                  <td className="px-3 whitespace-nowrap">{u?.name ?? "—"}</td>
                  <td className="px-3 whitespace-nowrap">
                    <span className="tnum font-semibold">{v?.plate ?? "—"}</span>
                  </td>
                  <td className="px-3">
                    <PurposeChip purpose={t.purpose} />
                  </td>
                  <td className="max-w-[320px] px-3">
                    <span className="flex items-center gap-1.5 truncate text-road">
                      <span className="truncate">{shortAddr(t.startAddr)}</span>
                      <IconArrowNarrowRight className="size-4 shrink-0" stroke={1.75} aria-label="에서" />
                      <span className="truncate text-asphalt">{shortAddr(t.endAddr)}</span>
                    </span>
                  </td>
                  <td className="tnum px-3 text-right font-semibold">{mToKm(t.distanceM)}</td>
                  <td className="tnum px-3 pr-4 text-right whitespace-nowrap text-road">
                    {t.odoStartKm != null ? km1(t.odoStartKm) : "—"} → {t.odoEndKm != null ? km1(t.odoEndKm) : "—"}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* 모바일 목록 */}
      <ul className="divide-y divide-line md:hidden">
        {trips.map((t) => {
          const u = users.get(t.driverId);
          const v = vehicles.get(t.vehicleId);
          const checked = selected?.has(t.id);
          return (
            <li key={t.id} className={cn("flex items-start gap-3 px-4 py-3", checked && "bg-tint")}>
              {selectable && (
                <Checkbox
                  className="mt-1"
                  aria-label={`${fmtDate(t.startedAt)} 운행 선택`}
                  checked={checked}
                  onCheckedChange={() => toggle(t.id)}
                />
              )}
              <button type="button" className="min-w-0 flex-1 text-left" onClick={() => onOpen(t)}>
                <div className="flex items-center gap-2">
                  {issueFlags(t.flags).length > 0 && <WarnCell trip={t} />}
                  <span className="font-semibold">{fmtDate(t.startedAt)}</span>
                  <span className="tnum text-sm text-road">{fmtTime(t.startedAt)}</span>
                  <span className="tnum ml-auto font-bold">{mToKm(t.distanceM)} km</span>
                </div>
                <p className="mt-1 truncate text-sm text-road">
                  {shortAddr(t.startAddr)} → {shortAddr(t.endAddr)}
                </p>
                <div className="mt-1.5 flex items-center gap-2 text-sm">
                  <PurposeChip purpose={t.purpose} />
                  <span>{u?.name}</span>
                  {v && <PlateChip plate={v.plate} className="h-6 text-xs" />}
                </div>
              </button>
            </li>
          );
        })}
      </ul>
    </>
  );
}

/** "경기도 성남시 분당구 판교역로 166" → "분당구 판교역로 166" */
export function shortAddr(addr: string) {
  if (!addr) return "주소 없음";
  const parts = addr.split(" ");
  return parts.length > 3 ? parts.slice(-3).join(" ") : addr;
}
