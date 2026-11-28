import { useEffect, useState, type FormEvent } from "react";
import { useSearchParams } from "react-router";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { IconCar, IconLoader2, IconPencil, IconPlus } from "@tabler/icons-react";
import { api, ApiError } from "@/lib/api";
import type { Vehicle } from "@/lib/types";
import { km1 } from "@/lib/format";
import { useVehicles } from "@/lib/queries";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { PageHeader } from "@/components/PageHeader";
import { EmptyState, ErrorState, RowsSkeleton } from "@/components/states";
import { PlateChip } from "@/components/chips";
import { Field } from "@/components/form";
import { cn } from "@/lib/utils";

const OWNERSHIP = { corporate: "법인 차량", personal: "개인 차량(업무 사용)" } as const;

function VehicleDialog({
  open,
  onOpenChange,
  vehicle,
}: {
  open: boolean;
  onOpenChange: (o: boolean) => void;
  vehicle: Vehicle | null;
}) {
  const qc = useQueryClient();
  const [plate, setPlate] = useState("");
  const [model, setModel] = useState("");
  const [ownership, setOwnership] = useState<Vehicle["ownership"]>("corporate");
  const [odo, setOdo] = useState("");
  const [errors, setErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) return;
    setPlate(vehicle?.plate ?? "");
    setModel(vehicle?.model ?? "");
    setOwnership(vehicle?.ownership ?? "corporate");
    setOdo(vehicle ? String(vehicle.odometerKm) : "");
    setErrors({});
  }, [open, vehicle]);

  const save = useMutation({
    mutationFn: () => {
      const body = { plate: plate.trim(), model: model.trim(), ownership, odometerKm: Number(odo) };
      return vehicle ? api.updateVehicle(vehicle.id, body) : api.createVehicle(body);
    },
    onSuccess: (v) => {
      toast.success(vehicle ? `${v.plate} 정보를 저장했습니다.` : `${v.plate}을(를) 등록했습니다.`);
      void qc.invalidateQueries({ queryKey: ["vehicles"] });
      void qc.invalidateQueries({ queryKey: ["me"] });
      onOpenChange(false);
    },
    onError: (e) => {
      if (e instanceof ApiError && e.code === "PLATE_EXISTS") setErrors({ plate: e.message });
      else toast.error(e instanceof Error ? e.message : "저장하지 못했습니다.");
    },
  });

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const errs: Record<string, string> = {};
    if (plate.trim().length < 2) errs.plate = "차량 번호를 입력하세요. 예: 12가 3456";
    if (!model.trim()) errs.model = "차종을 입력하세요.";
    if (odo.trim() === "" || Number.isNaN(Number(odo)) || Number(odo) < 0)
      errs.odo = "지금 계기판에 보이는 누적 거리를 숫자로 입력하세요.";
    setErrors(errs);
    if (!Object.keys(errs).length) save.mutate();
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="rounded-xl sm:max-w-[440px]">
        <DialogHeader>
          <DialogTitle>{vehicle ? "차량 정보 고치기" : "차량 등록"}</DialogTitle>
          <DialogDescription>운행기록부의 ①차종과 ②자동차등록번호로 들어갑니다.</DialogDescription>
        </DialogHeader>
        <form id="vehicle-form" onSubmit={submit} className="flex flex-col gap-4" noValidate>
          <Field id="v-plate" label="차량 번호" error={errors.plate}>
            <Input
              id="v-plate"
              value={plate}
              placeholder="12가 3456"
              onChange={(e) => setPlate(e.target.value)}
              className="tnum"
              aria-invalid={!!errors.plate}
            />
          </Field>
          <Field id="v-model" label="차종" error={errors.model}>
            <Input
              id="v-model"
              value={model}
              placeholder="쏘나타"
              onChange={(e) => setModel(e.target.value)}
              aria-invalid={!!errors.model}
            />
          </Field>
          <Field id="v-own" label="구분">
            <Select value={ownership} onValueChange={(v) => setOwnership(v as Vehicle["ownership"])}>
              <SelectTrigger id="v-own" className="w-full">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="corporate">{OWNERSHIP.corporate}</SelectItem>
                <SelectItem value="personal">{OWNERSHIP.personal}</SelectItem>
              </SelectContent>
            </Select>
          </Field>
          <Field
            id="v-odo"
            label="현재 계기판 누적 거리 (km)"
            error={errors.odo}
            hint="운전자 앱의 첫 운행 계기판 값으로 이어집니다."
          >
            <Input
              id="v-odo"
              inputMode="decimal"
              value={odo}
              placeholder="18240.3"
              onChange={(e) => setOdo(e.target.value)}
              className="tnum"
              aria-invalid={!!errors.odo}
            />
          </Field>
        </form>
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            취소
          </Button>
          <Button type="submit" form="vehicle-form" disabled={save.isPending}>
            {save.isPending && <IconLoader2 className="animate-spin" stroke={1.75} />}
            {vehicle ? "저장" : "등록"}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

export function VehiclesPage() {
  const vehicles = useVehicles();
  const qc = useQueryClient();
  const [sp, setSp] = useSearchParams();
  const [dialog, setDialog] = useState<{ open: boolean; vehicle: Vehicle | null }>({ open: false, vehicle: null });

  useEffect(() => {
    if (sp.get("new")) {
      setDialog({ open: true, vehicle: null });
      setSp({}, { replace: true });
    }
  }, [sp, setSp]);

  const toggle = useMutation({
    mutationFn: (v: Vehicle) => api.updateVehicle(v.id, { active: !v.active }),
    onSuccess: (v) => {
      toast.success(
        v.active ? `${v.plate}을(를) 다시 씁니다.` : `${v.plate}을(를) 중지했습니다. 운전자 앱에서 고를 수 없습니다.`,
      );
      void qc.invalidateQueries({ queryKey: ["vehicles"] });
    },
    onError: (e) => toast.error(e instanceof Error ? e.message : "바꾸지 못했습니다."),
  });

  const list = vehicles.data ?? [];

  return (
    <div>
      <PageHeader
        title="차량"
        sub={vehicles.data ? `${list.filter((v) => v.active).length}대 사용 중` : "\u00a0"}
        actions={
          <Button onClick={() => setDialog({ open: true, vehicle: null })}>
            <IconPlus stroke={1.75} />
            차량 등록
          </Button>
        }
      />
      <div className="overflow-hidden rounded-xl border border-line bg-surface">
        {vehicles.isLoading ? (
          <RowsSkeleton rows={3} />
        ) : vehicles.isError ? (
          <div className="p-5">
            <ErrorState error={vehicles.error} onRetry={() => vehicles.refetch()} />
          </div>
        ) : list.length === 0 ? (
          <EmptyState
            icon={<IconCar className="size-6" stroke={1.75} />}
            title="등록한 차량이 없습니다"
            body="업무에 쓰는 차량을 등록하면 운전자가 앱에서 고를 수 있습니다."
            action={
              <Button onClick={() => setDialog({ open: true, vehicle: null })}>
                <IconPlus stroke={1.75} />
                차량 등록
              </Button>
            }
          />
        ) : (
          <ul className="divide-y divide-line">
            <li className="hidden h-11 grid-cols-[180px_1fr_200px_160px_140px_56px] items-center gap-4 px-5 text-sm font-semibold text-road md:grid">
              <span>차량 번호</span>
              <span>차종</span>
              <span>구분</span>
              <span className="text-right">계기판(km)</span>
              <span>사용</span>
              <span className="sr-only">고치기</span>
            </li>
            {list.map((v) => (
              <li
                key={v.id}
                className={cn(
                  "grid grid-cols-[1fr_auto] items-center gap-x-4 gap-y-1 px-5 py-3 md:h-14 md:grid-cols-[180px_1fr_200px_160px_140px_56px] md:py-0",
                  !v.active && "bg-paper",
                )}
              >
                <span>
                  <PlateChip plate={v.plate} className={cn(!v.active && "opacity-60")} />
                </span>
                <span className="col-start-1 text-sm md:col-start-auto md:text-base">
                  {v.model}
                  <span className="text-road md:hidden"> · {OWNERSHIP[v.ownership]}</span>
                </span>
                <span className="hidden text-road md:block">{OWNERSHIP[v.ownership]}</span>
                <span className="tnum col-start-1 text-sm text-road md:col-start-auto md:text-right md:text-base md:text-asphalt">
                  <span className="md:hidden">계기판 </span>
                  {km1(v.odometerKm)}
                  <span className="md:hidden"> km</span>
                </span>
                <span className="col-start-2 row-span-2 row-start-1 flex items-center gap-2 md:col-start-auto md:row-span-1 md:row-start-auto">
                  <Switch
                    id={`active-${v.id}`}
                    checked={v.active}
                    disabled={toggle.isPending}
                    onCheckedChange={() => toggle.mutate(v)}
                    aria-label={`${v.plate} 사용`}
                  />
                  <label htmlFor={`active-${v.id}`} className="text-sm text-road max-md:sr-only">
                    {v.active ? "사용 중" : "중지"}
                  </label>
                </span>
                <span className="col-start-2 row-start-3 md:col-start-auto md:row-start-auto">
                  <Button
                    variant="ghost"
                    size="icon-sm"
                    aria-label={`${v.plate} 고치기`}
                    onClick={() => setDialog({ open: true, vehicle: v })}
                  >
                    <IconPencil stroke={1.75} />
                  </Button>
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>
      <VehicleDialog open={dialog.open} vehicle={dialog.vehicle} onOpenChange={(o) => setDialog((d) => ({ ...d, open: o }))} />
    </div>
  );
}
