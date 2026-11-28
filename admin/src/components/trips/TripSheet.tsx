import { lazy, Suspense, useEffect, useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { IconArrowDown, IconEye, IconLoader2, IconMapPin, IconShieldLock } from "@tabler/icons-react";
import { api, ApiError } from "@/lib/api";
import type { Purpose, Trip } from "@/lib/types";
import {
  FLAG_HELP,
  FLAG_LABEL,
  PURPOSE_LABEL,
  PURPOSE_ORDER,
  fmtDate,
  fmtTime,
  issueFlags,
  km1,
  mToKm,
  tripKm,
} from "@/lib/format";
import { useLookups } from "@/lib/queries";
import { cn } from "@/lib/utils";
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from "@/components/ui/sheet";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { PlateChip } from "@/components/chips";
import { LaneWarnIcon } from "@/components/icons";
// 지도(Leaflet)는 경로를 열 때만 불러옵니다.
const RouteMap = lazy(() => import("./RouteMap").then((m) => ({ default: m.RouteMap })));

export function PurposePicker({
  value,
  onChange,
  disabled,
  name,
}: {
  value: Purpose;
  onChange: (p: Purpose) => void;
  disabled?: boolean;
  name: string;
}) {
  return (
    <div role="radiogroup" aria-label={name} className="grid grid-cols-4 gap-1 rounded-lg bg-muted p-1">
      {PURPOSE_ORDER.map((p) => (
        <button
          key={p}
          type="button"
          role="radio"
          aria-checked={value === p}
          disabled={disabled}
          onClick={() => onChange(p)}
          className={cn(
            "h-9 rounded-md text-sm font-semibold transition-colors disabled:opacity-60",
            value === p
              ? p === "unset"
                ? "bg-lane text-on-lane"
                : "bg-surface text-sign shadow-[0_1px_2px_rgba(30,35,40,.12)]"
              : "text-road hover:text-asphalt",
          )}
        >
          {PURPOSE_LABEL[p]}
        </button>
      ))}
    </div>
  );
}

function RouteSection({ trip, driverName }: { trip: Trip; driverName: string }) {
  const [polyline, setPolyline] = useState<string | null>(null);
  const [state, setState] = useState<"idle" | "loading" | "error" | "none">("idle");
  const [err, setErr] = useState("");
  useEffect(() => {
    setPolyline(null);
    setState("idle");
  }, [trip.id]);

  const open = async () => {
    setState("loading");
    try {
      const r = await api.route(trip.id);
      setPolyline(r.polyline);
      setState("idle");
    } catch (e) {
      if (e instanceof ApiError && e.code === "ROUTE_NOT_FOUND") setState("none");
      else {
        setErr(e instanceof Error ? e.message : "경로를 불러오지 못했습니다.");
        setState("error");
      }
    }
  };

  if (polyline)
    return (
      <Suspense fallback={<div className="h-72 w-full animate-pulse rounded-lg bg-muted" />}>
        <RouteMap polyline={polyline} label={`${fmtDate(trip.startedAt)} 운행 경로 지도`} />
      </Suspense>
    );
  return (
    <div className="rounded-lg border border-line bg-paper p-4">
      <div className="flex gap-3">
        <IconShieldLock className="mt-0.5 size-5 shrink-0 text-sign" stroke={1.75} aria-hidden />
        <div className="text-sm">
          <p className="font-semibold">경로를 열면 {driverName} 님에게 알림이 갑니다</p>
          <p className="mt-1 text-road">
            &ldquo;관리자가 {fmtDate(trip.startedAt).replace(/ \(.+\)$/, "")} 운행 경로를 열람했습니다&rdquo;라고 운전자 앱에
            표시되고, 열람 기록이 6개월 이상 보관됩니다. 필요할 때만 여세요.
          </p>
        </div>
      </div>
      {state === "none" && <p className="mt-3 text-sm text-road">이 운행에는 저장된 경로가 없습니다.</p>}
      {state === "error" && (
        <p className="mt-3 text-sm text-stop" role="alert">
          {err}
        </p>
      )}
      <Button variant="outline" className="mt-3" onClick={open} disabled={state === "loading" || state === "none"}>
        {state === "loading" ? <IconLoader2 className="animate-spin" stroke={1.75} /> : <IconEye stroke={1.75} />}
        경로 열기
      </Button>
    </div>
  );
}

export function TripSheet({ trip, onOpenChange }: { trip: Trip | null; onOpenChange: (open: boolean) => void }) {
  const qc = useQueryClient();
  const { vehicles, users } = useLookups();
  const [memo, setMemo] = useState("");
  const [odoStart, setOdoStart] = useState("");
  const [odoEnd, setOdoEnd] = useState("");

  useEffect(() => {
    if (!trip) return;
    setMemo(trip.memo);
    setOdoStart(trip.odoStartKm?.toString() ?? "");
    setOdoEnd(trip.odoEndKm?.toString() ?? "");
  }, [trip]);

  const mutation = useMutation({
    mutationFn: (b: Parameters<typeof api.updateTrip>[1]) => api.updateTrip(trip!.id, b),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ["trips"] });
      void qc.invalidateQueries({ queryKey: ["summary"] });
    },
    onError: (e) => toast.error(e instanceof Error ? e.message : "저장하지 못했습니다."),
  });

  const v = trip ? vehicles.get(trip.vehicleId) : undefined;
  const d = trip ? users.get(trip.driverId) : undefined;
  const issues = trip ? issueFlags(trip.flags) : [];
  const dist = trip ? tripKm(trip) : null;

  const saveOdo = () => {
    const s = odoStart.trim() === "" ? null : Number(odoStart);
    const e = odoEnd.trim() === "" ? null : Number(odoEnd);
    if ((s != null && Number.isNaN(s)) || (e != null && Number.isNaN(e))) {
      toast.error("계기판 값은 숫자로 입력하세요.");
      return;
    }
    mutation.mutate({ odoStartKm: s, odoEndKm: e }, { onSuccess: () => toast.success("계기판 값을 저장했습니다.") });
  };

  return (
    <Sheet open={!!trip} onOpenChange={onOpenChange}>
      <SheetContent className="w-full gap-0 overflow-y-auto p-0 sm:max-w-[520px]" onOpenAutoFocus={(e) => e.preventDefault()}>
        {trip && (
          <>
            <SheetHeader className="border-b border-line p-5 pr-12">
              <SheetTitle className="text-xl font-bold">
                {fmtDate(trip.startedAt)}{" "}
                <span className="tnum">
                  {fmtTime(trip.startedAt)}–{trip.endedAt ? fmtTime(trip.endedAt) : "기록 중"}
                </span>
              </SheetTitle>
              <SheetDescription asChild>
                <div className="flex flex-wrap items-center gap-2 text-sm text-road">
                  {v && <PlateChip plate={v.plate} />}
                  <span>{v?.model}</span>
                  <span aria-hidden>·</span>
                  <span>
                    {d?.name ?? "알 수 없는 운전자"}
                    {d?.department ? ` (${d.department})` : ""}
                  </span>
                </div>
              </SheetDescription>
            </SheetHeader>

            <div className="flex flex-col gap-6 p-5">
              {issues.length > 0 && (
                <section aria-label="확인 필요" className="rounded-lg border border-lane bg-lane-tint p-4">
                  <ul className="space-y-2">
                    {issues.map((f) => (
                      <li key={f} className="flex gap-2.5 text-sm text-on-lane">
                        <LaneWarnIcon className="mt-0.5 size-5 shrink-0" />
                        <span>
                          <b>{FLAG_LABEL[f]}</b> {FLAG_HELP[f]}
                        </span>
                      </li>
                    ))}
                  </ul>
                </section>
              )}

              <section className="flex flex-col gap-2">
                <Label className="text-sm font-semibold">운행 목적</Label>
                <PurposePicker
                  name="운행 목적"
                  value={trip.purpose}
                  disabled={mutation.isPending}
                  onChange={(p) =>
                    mutation.mutate(
                      { purpose: p },
                      { onSuccess: () => toast.success(`목적을 ${PURPOSE_LABEL[p]}(으)로 바꿨습니다.`) },
                    )
                  }
                />
              </section>

              <section className="grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
                <IconMapPin className="mt-0.5 size-5 text-sign" stroke={1.75} aria-hidden />
                <div>
                  <p className="text-xs text-road">출발 {fmtTime(trip.startedAt)}</p>
                  <p>{trip.startAddr || "주소 없음"}</p>
                </div>
                <IconArrowDown className="size-5 text-road" stroke={1.75} aria-hidden />
                <span />
                <IconMapPin className="mt-0.5 size-5 text-asphalt" stroke={1.75} aria-hidden />
                <div>
                  <p className="text-xs text-road">도착 {trip.endedAt ? fmtTime(trip.endedAt) : "기록 중"}</p>
                  <p>{trip.endAddr || "주소 없음"}</p>
                </div>
              </section>

              <section className="grid grid-cols-3 divide-x divide-line rounded-lg border border-line bg-surface">
                <div className="p-3">
                  <p className="text-xs text-road">GPS 거리</p>
                  <p className="tnum text-lg font-bold">{mToKm(trip.distanceM)} km</p>
                </div>
                <div className="p-3">
                  <p className="text-xs text-road">계기판 거리</p>
                  <p className="tnum text-lg font-bold">
                    {trip.odoStartKm != null && trip.odoEndKm != null ? `${km1(trip.odoEndKm - trip.odoStartKm)} km` : "—"}
                  </p>
                </div>
                <div className="p-3">
                  <p className="text-xs text-road">운행기록부 거리</p>
                  <p className="tnum text-lg font-bold">{km1(dist!.km)} km</p>
                </div>
              </section>

              <section className="flex flex-col gap-2">
                <p className="text-sm font-semibold">계기판 (km)</p>
                <div className="flex flex-wrap items-end gap-2">
                  <div className="flex min-w-0 flex-1 flex-col gap-1">
                    <Label htmlFor="odo-start" className="text-xs text-road">
                      주행 전
                    </Label>
                    <Input
                      id="odo-start"
                      inputMode="decimal"
                      className="tnum"
                      value={odoStart}
                      onChange={(e) => setOdoStart(e.target.value)}
                    />
                  </div>
                  <div className="flex min-w-0 flex-1 flex-col gap-1">
                    <Label htmlFor="odo-end" className="text-xs text-road">
                      주행 후
                    </Label>
                    <Input
                      id="odo-end"
                      inputMode="decimal"
                      className="tnum"
                      value={odoEnd}
                      onChange={(e) => setOdoEnd(e.target.value)}
                    />
                  </div>
                  <Button
                    variant="outline"
                    onClick={saveOdo}
                    disabled={
                      mutation.isPending ||
                      (odoStart === (trip.odoStartKm?.toString() ?? "") && odoEnd === (trip.odoEndKm?.toString() ?? ""))
                    }
                  >
                    저장
                  </Button>
                </div>
              </section>

              <section className="flex flex-col gap-2">
                <Label htmlFor="memo" className="text-sm font-semibold">
                  메모 (방문처)
                </Label>
                <div className="flex gap-2">
                  <Input id="memo" value={memo} maxLength={500} onChange={(e) => setMemo(e.target.value)} />
                  <Button
                    variant="outline"
                    disabled={mutation.isPending || memo === trip.memo}
                    onClick={() => mutation.mutate({ memo }, { onSuccess: () => toast.success("메모를 저장했습니다.") })}
                  >
                    저장
                  </Button>
                </div>
              </section>

              <section className="flex flex-col gap-2">
                <p className="text-sm font-semibold">경로</p>
                <RouteSection trip={trip} driverName={d?.name ?? "운전자"} />
              </section>

              <p className="text-xs text-road">관리자가 고친 값은 운전자 기기가 다시 보내도 바뀌지 않고, 고친 이력이 남습니다.</p>
            </div>
          </>
        )}
      </SheetContent>
    </Sheet>
  );
}
