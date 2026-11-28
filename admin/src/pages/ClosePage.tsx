import { useMemo, useState } from "react";
import { Link } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { Bar, BarChart, Cell, LabelList, ResponsiveContainer, XAxis, YAxis } from "recharts";
import {
  IconCircleCheck,
  IconChevronRight,
  IconFileSpreadsheet,
  IconHelpCircle,
  IconRoute,
  IconUserPlus,
} from "@tabler/icons-react";
import { useMonth } from "@/app/month";
import { api } from "@/lib/api";
import { useLookups, useTrips } from "@/lib/queries";
import { PURPOSE_COLOR, PURPOSE_LABEL, PURPOSE_ORDER, issueFlags, monthLabel, monthRange, mToKm, int } from "@/lib/format";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { EmptyState, ErrorState, RowsSkeleton } from "@/components/states";
import { LaneWarnIcon } from "@/components/icons";
import { OdometerStrip, StripLegend } from "@/components/OdometerStrip";
import { TripTable } from "@/components/trips/TripTable";
import { TripSheet } from "@/components/trips/TripSheet";
import { MonthSwitcher } from "@/components/layout/AppShell";

function QueueRow({
  icon,
  title,
  body,
  count,
  to,
  action,
}: {
  icon: React.ReactNode;
  title: string;
  body: string;
  count: number;
  to: string;
  action: string;
}) {
  return (
    <li>
      <Link
        to={to}
        className="group grid grid-cols-[auto_1fr_auto] items-center gap-x-4 gap-y-1 px-5 py-4 transition-colors hover:bg-accent focus-visible:bg-accent"
      >
        <span className="grid size-10 place-items-center">{icon}</span>
        <span className="min-w-0">
          <span className="flex items-baseline gap-2">
            <span className="font-semibold">{title}</span>
            <span className="tnum text-2xl font-bold leading-none">{count}</span>
            <span className="text-sm text-road">건</span>
          </span>
          <span className="mt-1 block text-sm text-road">{body}</span>
        </span>
        <span className="flex items-center gap-1 text-sm font-semibold text-sign max-sm:sr-only">
          {action}
          <IconChevronRight className="size-4 transition-transform group-hover:translate-x-0.5" stroke={1.75} aria-hidden />
        </span>
      </Link>
    </li>
  );
}

export function ClosePage() {
  const { month } = useMonth();
  const [from, to] = monthRange(month);
  const summary = useQuery({ queryKey: ["summary", month], queryFn: () => api.summary(month) });
  const trips = useTrips({ from, to });
  const { users, vehicles, userList } = useLookups();
  const [openId, setOpenId] = useState<string | null>(null);

  const tripMap = useMemo(() => new Map((trips.data ?? []).map((t) => [t.id, t])), [trips.data]);
  const openTrip = openId ? (tripMap.get(openId) ?? null) : null;
  const s = summary.data;
  // 처리할 운행 수(중복 없이): 목적 미선택이거나 확인 필요인 운행
  const todo = trips.data
    ? trips.data.filter((t) => t.purpose === "unset" || issueFlags(t.flags).length > 0).length
    : s
      ? s.unset + s.flagged
      : 0;
  const hasDrivers = userList.some((u) => u.role === "driver");
  const empty = !!s && s.trips === 0;

  const chartData = s
    ? PURPOSE_ORDER.map((p) => ({ key: p, name: PURPOSE_LABEL[p], km: Math.round(s.byPurpose[p] / 100) / 10 }))
    : [];

  return (
    <div className="flex flex-col gap-10">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">{monthLabel(month)} 마감</h1>
          <p className="tnum mt-1 text-sm text-road">{s ? `운행 ${int(s.trips)}건, 총 ${mToKm(s.distanceM)} km` : "\u00a0"}</p>
        </div>
        <MonthSwitcher className="md:hidden" />
      </div>

      {summary.isError ? (
        <ErrorState error={summary.error} onRetry={() => summary.refetch()} />
      ) : (
        <>
          <section aria-labelledby="todo-h" className={`grid gap-6 ${empty ? "" : "lg:grid-cols-[1fr_340px]"}`}>
            <div>
              <h2 id="todo-h" className="mb-3 text-lg font-bold">
                처리할 것 {s && todo > 0 && <span className="tnum">{todo}건</span>}
              </h2>
              <div className="overflow-hidden rounded-xl border border-line bg-surface">
                {!s ? (
                  <div className="space-y-px p-5">
                    <Skeleton className="h-12 w-full" />
                    <Skeleton className="mt-3 h-12 w-full" />
                    <Skeleton className="mt-3 h-12 w-full" />
                  </div>
                ) : s.trips === 0 ? (
                  <EmptyState
                    icon={<IconRoute className="size-6" stroke={1.75} />}
                    title="아직 운행이 없습니다"
                    body={hasDrivers ? "운전자가 앱에서 운행을 기록하면 여기에 쌓입니다." : "운전자를 초대하면 여기에 쌓입니다."}
                    action={
                      <Button asChild>
                        <Link to="/drivers?invite=1">
                          <IconUserPlus stroke={1.75} />
                          운전자 초대
                        </Link>
                      </Button>
                    }
                  />
                ) : s.unset + s.flagged + s.gaps === 0 ? (
                  <div className="flex flex-wrap items-center gap-4 p-5">
                    <IconCircleCheck className="size-10 text-sign" stroke={1.75} aria-hidden />
                    <div className="flex-1">
                      <p className="font-semibold">처리할 것이 없습니다</p>
                      <p className="text-sm text-road">이번 달 운행기록부를 받아도 됩니다.</p>
                    </div>
                    <Button asChild>
                      <Link to="/export">
                        <IconFileSpreadsheet stroke={1.75} />
                        엑셀 받기
                      </Link>
                    </Button>
                  </div>
                ) : (
                  <ul className="divide-y divide-line">
                    {s.unset > 0 && (
                      <QueueRow
                        icon={<IconHelpCircle className="size-7 text-asphalt" stroke={1.75} aria-hidden />}
                        title="목적 미선택"
                        count={s.unset}
                        body="운전자가 목적을 고르지 않았습니다. 고르지 않으면 업무 거리에 들어가지 않습니다."
                        to={`/trips?purpose=unset&from=${from}&to=${to}`}
                        action="목적 고르기"
                      />
                    )}
                    {s.flagged > 0 && (
                      <QueueRow
                        icon={<LaneWarnIcon className="size-7" />}
                        title="확인 필요"
                        count={s.flagged}
                        body="거리, 계기판, 시간 값이 이상한 운행입니다."
                        to={`/trips?flag=any&from=${from}&to=${to}`}
                        action="확인하기"
                      />
                    )}
                    {s.gaps > 0 && (
                      <QueueRow
                        icon={<span className="hatch-lane block size-7 rounded-md" aria-hidden />}
                        title="계기판 공백"
                        count={s.gaps}
                        body="계기판은 늘었는데 기록이 없는 구간입니다. 빠진 운행이 있는지 운전자에게 물어보세요."
                        to={`/trips?flag=odo_gap&from=${from}&to=${to}`}
                        action="구간 보기"
                      />
                    )}
                  </ul>
                )}
              </div>
            </div>

            {!empty && (
              <div>
                <h2 className="mb-3 text-lg font-bold">목적별 거리</h2>
                <div className="rounded-xl border border-line bg-surface p-4">
                  {!s ? (
                    <Skeleton className="h-[176px] w-full" />
                  ) : (
                    <div className="h-[176px]" role="img" aria-label={chartData.map((d) => `${d.name} ${d.km}km`).join(", ")}>
                      <ResponsiveContainer width="100%" height="100%">
                        <BarChart
                          data={chartData}
                          layout="vertical"
                          margin={{ top: 4, right: 84, bottom: 4, left: 0 }}
                          barCategoryGap={8}
                        >
                          <XAxis type="number" hide />
                          <YAxis
                            type="category"
                            dataKey="name"
                            width={64}
                            tickLine={false}
                            axisLine={false}
                            tick={{ fill: "#5F6873", fontSize: 13 }}
                          />
                          <Bar dataKey="km" radius={[0, 4, 4, 0]} isAnimationActive={false}>
                            {chartData.map((d) => (
                              <Cell
                                key={d.key}
                                fill={d.key === "unset" ? "#FFFFFF" : PURPOSE_COLOR[d.key]}
                                stroke={d.key === "unset" ? "#F5B700" : undefined}
                                strokeWidth={d.key === "unset" ? 2 : 0}
                              />
                            ))}
                            <LabelList
                              dataKey="km"
                              position="right"
                              formatter={(v: unknown) => `${Number(v).toLocaleString("ko-KR", { minimumFractionDigits: 1 })} km`}
                              style={{ fill: "#1E2328", fontSize: 13, fontWeight: 600, fontVariantNumeric: "tabular-nums" }}
                            />
                          </Bar>
                        </BarChart>
                      </ResponsiveContainer>
                    </div>
                  )}
                </div>
              </div>
            )}
          </section>

          {!empty && (
            <>
              <section aria-labelledby="strip-h">
                <div className="mb-3 flex flex-wrap items-baseline justify-between gap-2">
                  <h2 id="strip-h" className="text-lg font-bold">
                    차량별 계기판
                  </h2>
                  <StripLegend />
                </div>
                <div className="rounded-xl border border-line bg-surface px-5 py-1">
                  {!s ? (
                    <div className="py-6">
                      <Skeleton className="h-16 w-full" />
                    </div>
                  ) : s.vehicles.length === 0 ? (
                    <p className="py-8 text-center text-sm text-road">이 달에 계기판 값이 있는 운행이 없습니다.</p>
                  ) : (
                    <div className="divide-y divide-line">
                      {s.vehicles.map((v) => (
                        <OdometerStrip
                          key={v.vehicleId}
                          v={v}
                          model={vehicles.get(v.vehicleId)?.model}
                          trips={tripMap}
                          users={users}
                          onOpenTrip={setOpenId}
                        />
                      ))}
                    </div>
                  )}
                </div>
                <p className="mt-2 text-xs text-road">
                  구간을 누르면 운행 내용을 볼 수 있습니다. 직전 운행이 끝난 계기판 값과 다음 운행 시작 값이 1km 넘게 차이 나면
                  빗금으로 표시합니다.
                </p>
              </section>

              <section aria-labelledby="recent-h">
                <div className="mb-3 flex items-baseline justify-between">
                  <h2 id="recent-h" className="text-lg font-bold">
                    최근 운행
                  </h2>
                  <Link to={`/trips?from=${from}&to=${to}`} className="text-sm font-semibold text-sign hover:underline">
                    운행 전체 보기
                  </Link>
                </div>
                <div className="overflow-hidden rounded-xl border border-line bg-surface">
                  {trips.isLoading ? (
                    <RowsSkeleton rows={5} />
                  ) : trips.isError ? (
                    <div className="p-5">
                      <ErrorState error={trips.error} onRetry={() => trips.refetch()} />
                    </div>
                  ) : !trips.data?.length ? (
                    <p className="py-8 text-center text-sm text-road">이 달에는 운행이 없습니다.</p>
                  ) : (
                    <TripTable trips={trips.data.slice(0, 8)} users={users} vehicles={vehicles} onOpen={(t) => setOpenId(t.id)} />
                  )}
                </div>
              </section>
            </>
          )}
        </>
      )}

      <TripSheet trip={openTrip} onOpenChange={(o) => !o && setOpenId(null)} />
    </div>
  );
}
