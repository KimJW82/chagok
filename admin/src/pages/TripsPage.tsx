import { useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { IconFilterOff, IconRoute, IconX } from "@tabler/icons-react";
import { useMonth } from "@/app/month";
import { api } from "@/lib/api";
import type { Purpose } from "@/lib/types";
import { PURPOSE_LABEL, PURPOSE_ORDER, int, monthRange, mToKm } from "@/lib/format";
import { useLookups, useTrips } from "@/lib/queries";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { PageHeader } from "@/components/PageHeader";
import { EmptyState, ErrorState, RowsSkeleton } from "@/components/states";
import { TripTable, sortTrips, type Sort } from "@/components/trips/TripTable";
import { TripSheet } from "@/components/trips/TripSheet";

const ALL = "__all";

function FilterSelect({
  id,
  label,
  value,
  onChange,
  options,
  allLabel,
}: {
  id: string;
  label: string;
  value: string;
  onChange: (v: string) => void;
  options: Array<{ value: string; label: string }>;
  allLabel: string;
}) {
  return (
    <div className="flex min-w-0 flex-col gap-1">
      <Label htmlFor={id} className="text-xs text-road">
        {label}
      </Label>
      <Select value={value || ALL} onValueChange={(v) => onChange(v === ALL ? "" : v)}>
        <SelectTrigger id={id} className="w-full bg-surface">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          <SelectItem value={ALL}>{allLabel}</SelectItem>
          {options.map((o) => (
            <SelectItem key={o.value} value={o.value}>
              {o.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}

export function TripsPage() {
  const { month } = useMonth();
  const [sp, setSp] = useSearchParams();
  const [defFrom, defTo] = monthRange(month);
  const q = {
    from: sp.get("from") ?? defFrom,
    to: sp.get("to") ?? defTo,
    vehicleId: sp.get("vehicleId") ?? "",
    driverId: sp.get("driverId") ?? "",
    purpose: (sp.get("purpose") ?? "") as Purpose | "",
    flag: sp.get("flag") ?? "",
  };
  const setQ = (patch: Partial<typeof q>) => {
    const next = new URLSearchParams(sp);
    for (const [k, v] of Object.entries(patch)) {
      if (v) next.set(k, v);
      else next.delete(k);
    }
    setSp(next, { replace: true });
  };

  const trips = useTrips(q);
  const { users, vehicles, vehicleList, userList } = useLookups();
  const [sort, setSort] = useState<Sort>({ key: "date", dir: "desc" });
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [openId, setOpenId] = useState<string | null>(null);
  const qc = useQueryClient();

  useEffect(() => setSelected(new Set()), [q.from, q.to, q.vehicleId, q.driverId, q.purpose, q.flag]);

  const rows = useMemo(() => sortTrips(trips.data ?? [], sort, users, vehicles), [trips.data, sort, users, vehicles]);
  const totalM = rows.reduce((s, t) => s + t.distanceM, 0);
  const openTrip = openId ? (trips.data?.find((t) => t.id === openId) ?? null) : null;
  const filtered = !!(q.vehicleId || q.driverId || q.purpose || q.flag);

  const bulk = useMutation({
    mutationFn: (p: Purpose) => api.bulkPurpose([...selected], p),
    onSuccess: (r, p) => {
      toast.success(`${r.updated}건의 목적을 ${PURPOSE_LABEL[p]}(으)로 바꿨습니다.`);
      setSelected(new Set());
      void qc.invalidateQueries({ queryKey: ["trips"] });
      void qc.invalidateQueries({ queryKey: ["summary"] });
    },
    onError: (e) => toast.error(e instanceof Error ? e.message : "바꾸지 못했습니다."),
  });

  return (
    <div>
      <PageHeader
        title="운행"
        sub={trips.data ? <span className="tnum">{`${int(rows.length)}건, 총 ${mToKm(totalM)} km`}</span> : "\u00a0"}
      />

      <div className="mb-4 grid grid-cols-2 gap-3 rounded-xl border border-line bg-surface p-4 md:grid-cols-3 xl:grid-cols-[repeat(2,minmax(0,176px))_repeat(4,minmax(0,1fr))]">
        <div className="flex min-w-0 flex-col gap-1">
          <Label htmlFor="f-from" className="text-xs text-road">
            시작일
          </Label>
          <Input
            id="f-from"
            type="date"
            className="tnum bg-surface max-md:px-2 max-md:text-sm"
            value={q.from}
            max={q.to}
            onChange={(e) => setQ({ from: e.target.value })}
          />
        </div>
        <div className="flex min-w-0 flex-col gap-1">
          <Label htmlFor="f-to" className="text-xs text-road">
            종료일
          </Label>
          <Input
            id="f-to"
            type="date"
            className="tnum bg-surface max-md:px-2 max-md:text-sm"
            value={q.to}
            min={q.from}
            onChange={(e) => setQ({ to: e.target.value })}
          />
        </div>
        <FilterSelect
          id="f-vehicle"
          label="차량"
          value={q.vehicleId}
          onChange={(v) => setQ({ vehicleId: v })}
          allLabel="모든 차량"
          options={vehicleList.map((v) => ({ value: v.id, label: `${v.plate} ${v.model}` }))}
        />
        <FilterSelect
          id="f-driver"
          label="운전자"
          value={q.driverId}
          onChange={(v) => setQ({ driverId: v })}
          allLabel="모든 운전자"
          options={userList.filter((u) => u.role === "driver").map((u) => ({ value: u.id, label: u.name }))}
        />
        <FilterSelect
          id="f-purpose"
          label="목적"
          value={q.purpose}
          onChange={(v) => setQ({ purpose: v as Purpose })}
          allLabel="모든 목적"
          options={PURPOSE_ORDER.map((p) => ({ value: p, label: PURPOSE_LABEL[p] }))}
        />
        <FilterSelect
          id="f-flag"
          label="검증"
          value={q.flag}
          onChange={(v) => setQ({ flag: v })}
          allLabel="전체"
          options={[
            { value: "any", label: "확인 필요만" },
            { value: "odo_gap", label: "계기판 공백만" },
          ]}
        />
      </div>

      <div className="overflow-hidden rounded-xl border border-line bg-surface">
        {trips.isLoading ? (
          <RowsSkeleton rows={8} />
        ) : trips.isError ? (
          <div className="p-5">
            <ErrorState error={trips.error} onRetry={() => trips.refetch()} />
          </div>
        ) : rows.length === 0 ? (
          filtered ? (
            <EmptyState
              icon={<IconFilterOff className="size-6" stroke={1.75} />}
              title="조건에 맞는 운행이 없습니다"
              body="필터를 풀거나 기간을 넓혀 보세요."
              action={
                <Button variant="outline" onClick={() => setQ({ vehicleId: "", driverId: "", purpose: "", flag: "" })}>
                  필터 모두 풀기
                </Button>
              }
            />
          ) : (
            <EmptyState
              icon={<IconRoute className="size-6" stroke={1.75} />}
              title="이 기간에는 운행이 없습니다"
              body="운전자가 앱에서 운행을 기록하면 여기에 쌓입니다."
            />
          )
        ) : (
          <TripTable
            trips={rows}
            users={users}
            vehicles={vehicles}
            onOpen={(t) => setOpenId(t.id)}
            selected={selected}
            onSelectedChange={setSelected}
            sort={sort}
            onSort={setSort}
          />
        )}
      </div>

      {selected.size > 0 && (
        <div
          role="region"
          aria-label="선택한 운행 목적 바꾸기"
          className="fixed inset-x-3 bottom-3 z-30 mx-auto flex max-w-[760px] flex-wrap items-center gap-3 rounded-xl bg-asphalt p-3 pl-4 text-white shadow-lg md:left-[calc(232px+1.5rem)]"
        >
          <span className="tnum font-semibold">{selected.size}건 선택</span>
          <span className="text-sm text-white/80 max-sm:hidden">목적 바꾸기</span>
          <div className="flex flex-wrap gap-1.5">
            {PURPOSE_ORDER.map((p) => (
              <Button
                key={p}
                size="sm"
                variant="secondary"
                disabled={bulk.isPending}
                className="bg-white/12 text-white hover:bg-white/20"
                onClick={() => bulk.mutate(p)}
              >
                {PURPOSE_LABEL[p]}
              </Button>
            ))}
          </div>
          <Button
            size="icon-sm"
            variant="ghost"
            className="ml-auto text-white hover:bg-white/10 hover:text-white"
            aria-label="선택 해제"
            onClick={() => setSelected(new Set())}
          >
            <IconX stroke={1.75} />
          </Button>
        </div>
      )}

      <TripSheet trip={openTrip} onOpenChange={(o) => !o && setOpenId(null)} />
    </div>
  );
}
