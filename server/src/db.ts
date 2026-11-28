// DB 접근 코드는 이 파일과 routes/*에만 있습니다. 모든 조회에 company_id 조건을 겁니다.
import { computeVehicleFlags, type FlagTrip } from "./lib/flags";

export type Row = Record<string, unknown>;

export interface Company {
  id: string;
  name: string;
  bizNo: string;
  fiscalStartMonth: number;
  plan: string;
  createdAt: string;
}
export interface User {
  id: string;
  name: string;
  email: string;
  role: "admin" | "driver";
  department: string;
  title: string;
  active: boolean;
  createdAt: string;
  lastSyncAt: string | null;
}
export interface Vehicle {
  id: string;
  plate: string;
  model: string;
  ownership: "corporate" | "personal";
  odometerKm: number;
  active: boolean;
  createdAt: string;
}
export interface Trip {
  id: string;
  vehicleId: string;
  driverId: string;
  startedAt: string;
  endedAt: string | null;
  distanceM: number;
  odoStartKm: number | null;
  odoEndKm: number | null;
  purpose: "business" | "commute" | "personal" | "unset";
  memo: string;
  startAddr: string;
  endAddr: string;
  startLat: number | null;
  startLng: number | null;
  endLat: number | null;
  endLng: number | null;
  pausedMs: number;
  flags: string[];
  source: "manual" | "auto";
  hasRoute: boolean;
  updatedAt: string;
}

const num = (v: unknown) => (v == null ? null : Number(v));

export const toCompany = (r: Row): Company => ({
  id: r.id as string,
  name: r.name as string,
  bizNo: (r.biz_no as string) ?? "",
  fiscalStartMonth: Number(r.fiscal_start_month ?? 1),
  plan: (r.plan as string) ?? "free",
  createdAt: r.created_at as string,
});

export const toUser = (r: Row): User => ({
  id: r.id as string,
  name: r.name as string,
  email: r.email as string,
  role: r.role as User["role"],
  department: (r.department as string) ?? "",
  title: (r.title as string) ?? "",
  active: Number(r.active) === 1,
  createdAt: r.created_at as string,
  lastSyncAt: (r.last_sync_at as string) ?? null,
});

export const toVehicle = (r: Row): Vehicle => ({
  id: r.id as string,
  plate: r.plate as string,
  model: r.model as string,
  ownership: r.ownership as Vehicle["ownership"],
  odometerKm: Number(r.odometer_km),
  active: Number(r.active) === 1,
  createdAt: r.created_at as string,
});

export const toTrip = (r: Row): Trip => ({
  id: r.id as string,
  vehicleId: r.vehicle_id as string,
  driverId: r.driver_id as string,
  startedAt: r.started_at as string,
  endedAt: (r.ended_at as string) ?? null,
  distanceM: Number(r.distance_m),
  odoStartKm: num(r.odo_start_km),
  odoEndKm: num(r.odo_end_km),
  purpose: r.purpose as Trip["purpose"],
  memo: (r.memo as string) ?? "",
  startAddr: (r.start_addr as string) ?? "",
  endAddr: (r.end_addr as string) ?? "",
  startLat: num(r.start_lat),
  startLng: num(r.start_lng),
  endLat: num(r.end_lat),
  endLng: num(r.end_lng),
  pausedMs: Number(r.paused_ms ?? 0),
  flags: JSON.parse((r.flags as string) || "[]"),
  source: r.source as Trip["source"],
  hasRoute: Number(r.has_route) === 1,
  updatedAt: r.updated_at as string,
});

export async function getCompany(db: D1Database, companyId: string): Promise<Company | null> {
  const r = await db.prepare("SELECT * FROM companies WHERE id = ?").bind(companyId).first<Row>();
  return r ? toCompany(r) : null;
}

export async function getTrip(db: D1Database, companyId: string, id: string): Promise<Trip | null> {
  const r = await db.prepare("SELECT * FROM trips WHERE company_id = ? AND id = ?").bind(companyId, id).first<Row>();
  return r ? toTrip(r) : null;
}

/** 한 차량의 flags를 다시 계산해 바뀐 행만 저장합니다. 반환: tripId → flags */
export async function recomputeVehicleFlags(
  db: D1Database,
  companyId: string,
  vehicleId: string,
): Promise<Map<string, string[]>> {
  const { results } = await db
    .prepare(
      `SELECT id, started_at, ended_at, distance_m, odo_start_km, odo_end_km, paused_ms, purpose, flags
       FROM trips WHERE company_id = ? AND vehicle_id = ? ORDER BY started_at`,
    )
    .bind(companyId, vehicleId)
    .all<Row>();
  const trips: FlagTrip[] = results.map((r) => ({
    id: r.id as string,
    startedAt: r.started_at as string,
    endedAt: (r.ended_at as string) ?? null,
    distanceM: Number(r.distance_m),
    odoStartKm: num(r.odo_start_km),
    odoEndKm: num(r.odo_end_km),
    pausedMs: Number(r.paused_ms ?? 0),
    purpose: r.purpose as string,
  }));
  const computed = computeVehicleFlags(trips);
  const old = new Map(results.map((r) => [r.id as string, r.flags as string]));
  const updates: D1PreparedStatement[] = [];
  for (const [id, flags] of computed) {
    const json = JSON.stringify(flags);
    if (old.get(id) !== json) {
      updates.push(db.prepare("UPDATE trips SET flags = ? WHERE company_id = ? AND id = ?").bind(json, companyId, id));
    }
  }
  for (let i = 0; i < updates.length; i += 50) await db.batch(updates.slice(i, i + 50));
  return computed as Map<string, string[]>;
}

export function chunk<T>(arr: T[], size: number): T[][] {
  const out: T[][] = [];
  for (let i = 0; i < arr.length; i += size) out.push(arr.slice(i, i + size));
  return out;
}
