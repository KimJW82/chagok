import { Hono } from "hono";
import { z } from "zod";
import type { AppEnv } from "../env";
import { requireRole } from "../auth";
import { ApiError, badRequest, forbidden, notFound } from "../lib/errors";
import { newId } from "../lib/crypto";
import { isDateStr, kstDayEndIso, kstDayStartIso, kstMonthDayLabel, nowIso } from "../lib/time";
import { isoString, parseBody } from "../lib/validate";
import { chunk, getTrip, recomputeVehicleFlags, toTrip, type Row } from "../db";

export const tripRoutes = new Hono<AppEnv>();

const PURPOSES = ["business", "commute", "personal", "unset"] as const;
const iso = z
  .string()
  .refine(isoString)
  .transform((s) => new Date(s).toISOString());
const km = z
  .number()
  .min(0)
  .max(9_999_999)
  .transform((n) => Math.round(n * 10) / 10);
const coord = z.number().min(-180).max(180).nullable().optional();

const tripInput = z.object({
  id: z.string().regex(/^[0-9a-fA-F-]{32,36}$/),
  vehicleId: z.string().min(1),
  driverId: z.string().optional(),
  startedAt: iso,
  endedAt: iso.nullable().optional(),
  distanceM: z
    .number()
    .min(0)
    .max(5_000_000)
    .transform((n) => Math.round(n)),
  odoStartKm: km.nullable().optional(),
  odoEndKm: km.nullable().optional(),
  purpose: z.enum(PURPOSES).default("unset"),
  memo: z.string().max(500).default(""),
  startAddr: z.string().max(200).default(""),
  endAddr: z.string().max(200).default(""),
  startLat: coord,
  startLng: coord,
  endLat: coord,
  endLng: coord,
  pausedMs: z.number().int().min(0).default(0),
  source: z.enum(["manual", "auto"]).default("manual"),
  route: z.string().max(2_000_000).optional(),
});
type TripInput = z.infer<typeof tripInput>;
const syncSchema = z.object({ trips: z.array(tripInput).max(500) });

/** 기기에서 보낸 값으로 덮어쓰는 칸. 관리자가 고친 칸(locked_fields)은 건너뜁니다. */
const DEVICE_COLUMNS: Array<[keyof TripInput, string]> = [
  ["vehicleId", "vehicle_id"],
  ["startedAt", "started_at"],
  ["endedAt", "ended_at"],
  ["distanceM", "distance_m"],
  ["odoStartKm", "odo_start_km"],
  ["odoEndKm", "odo_end_km"],
  ["purpose", "purpose"],
  ["memo", "memo"],
  ["startAddr", "start_addr"],
  ["endAddr", "end_addr"],
  ["startLat", "start_lat"],
  ["startLng", "start_lng"],
  ["endLat", "end_lat"],
  ["endLng", "end_lng"],
  ["pausedMs", "paused_ms"],
  ["source", "source"],
];

async function hasActiveConsent(db: D1Database, companyId: string, userId: string) {
  const r = await db
    .prepare("SELECT 1 FROM consents WHERE company_id = ? AND user_id = ? AND kind = 'location' AND withdrawn_at IS NULL LIMIT 1")
    .bind(companyId, userId)
    .first();
  return !!r;
}

tripRoutes.post("/sync", requireRole("driver"), async (c) => {
  const a = c.get("auth");
  const db = c.env.DB;
  const { trips } = await parseBody(c, syncSchema);
  if (!(await hasActiveConsent(db, a.companyId, a.id))) {
    throw new ApiError(403, "CONSENT_REQUIRED", "위치정보 이용에 동의해야 운행을 보낼 수 있습니다.");
  }
  const { results: vrows } = await db.prepare("SELECT id FROM vehicles WHERE company_id = ?").bind(a.companyId).all<Row>();
  const vehicleIds = new Set(vrows.map((r) => r.id as string));

  const existing = new Map<string, Row>();
  for (const ids of chunk(
    trips.map((t) => t.id),
    90,
  )) {
    const { results } = await db
      .prepare(
        `SELECT id, company_id, driver_id, vehicle_id, locked_fields FROM trips WHERE id IN (${ids.map(() => "?").join(",")})`,
      )
      .bind(...ids)
      .all<Row>();
    for (const r of results) existing.set(r.id as string, r);
  }

  const now = nowIso();
  const stmts: D1PreparedStatement[] = [];
  const affected = new Set<string>();
  const accepted: string[] = [];
  const rejected: Array<{ id: string; code: string; message: string }> = [];
  const odoMax = new Map<string, number>();

  for (const t of trips) {
    if (t.driverId && t.driverId !== a.id) {
      rejected.push({ id: t.id, code: "FORBIDDEN", message: "다른 운전자의 운행입니다." });
      continue;
    }
    if (!vehicleIds.has(t.vehicleId)) {
      rejected.push({ id: t.id, code: "VEHICLE_NOT_FOUND", message: "등록되지 않은 차량입니다." });
      continue;
    }
    if (t.endedAt && t.endedAt < t.startedAt) {
      rejected.push({ id: t.id, code: "VALIDATION", message: "종료 시각이 시작 시각보다 빠릅니다." });
      continue;
    }
    const ex = existing.get(t.id);
    if (ex && (ex.company_id !== a.companyId || ex.driver_id !== a.id)) {
      rejected.push({ id: t.id, code: "FORBIDDEN", message: "이 운행을 바꿀 권한이 없습니다." });
      continue;
    }
    if (t.route) {
      await c.env.ROUTES.put(`routes/${a.companyId}/${t.id}.txt`, t.route);
    }
    const value = (k: keyof TripInput) => {
      const v = t[k];
      return v === undefined ? null : v;
    };
    if (!ex) {
      const cols = DEVICE_COLUMNS.map(([, col]) => col);
      stmts.push(
        db
          .prepare(
            `INSERT INTO trips (id, company_id, driver_id, ${cols.join(", ")}, has_route, created_at, updated_at)
             VALUES (?, ?, ?, ${cols.map(() => "?").join(", ")}, ?, ?, ?)`,
          )
          .bind(t.id, a.companyId, a.id, ...DEVICE_COLUMNS.map(([k]) => value(k)), t.route ? 1 : 0, now, now),
      );
    } else {
      const locked = new Set<string>(JSON.parse((ex.locked_fields as string) || "[]"));
      const cols = DEVICE_COLUMNS.filter(([k]) => !locked.has(k));
      stmts.push(
        db
          .prepare(
            `UPDATE trips SET ${cols.map(([, col]) => `${col} = ?`).join(", ")}, has_route = MAX(has_route, ?), updated_at = ?
             WHERE id = ? AND company_id = ?`,
          )
          .bind(...cols.map(([k]) => value(k)), t.route ? 1 : 0, now, t.id, a.companyId),
      );
      affected.add(ex.vehicle_id as string);
    }
    affected.add(t.vehicleId);
    accepted.push(t.id);
    if (t.odoEndKm != null) odoMax.set(t.vehicleId, Math.max(odoMax.get(t.vehicleId) ?? 0, t.odoEndKm));
  }

  for (const part of chunk(stmts, 50)) await db.batch(part);
  for (const [vid, kmv] of odoMax) {
    await db
      .prepare("UPDATE vehicles SET odometer_km = MAX(odometer_km, ?) WHERE company_id = ? AND id = ?")
      .bind(kmv, a.companyId, vid)
      .run();
  }
  const flags = new Map<string, string[]>();
  for (const vid of affected) {
    for (const [id, f] of await recomputeVehicleFlags(db, a.companyId, vid)) flags.set(id, f);
  }
  await db.prepare("UPDATE users SET last_sync_at = ? WHERE id = ?").bind(now, a.id).run();
  return c.json({ saved: accepted.map((id) => ({ id, flags: flags.get(id) ?? [] })), rejected, serverTime: now });
});

tripRoutes.get("/", async (c) => {
  const a = c.get("auth");
  const q = c.req.query();
  const where = ["company_id = ?"];
  const vals: unknown[] = [a.companyId];
  if (q.from) {
    if (!isDateStr(q.from)) throw badRequest("시작 날짜 형식은 YYYY-MM-DD입니다.");
    where.push("started_at >= ?");
    vals.push(kstDayStartIso(q.from));
  }
  if (q.to) {
    if (!isDateStr(q.to)) throw badRequest("끝 날짜 형식은 YYYY-MM-DD입니다.");
    where.push("started_at < ?");
    vals.push(kstDayEndIso(q.to));
  }
  if (q.vehicleId) (where.push("vehicle_id = ?"), vals.push(q.vehicleId));
  if (a.role === "driver") (where.push("driver_id = ?"), vals.push(a.id));
  else if (q.driverId) (where.push("driver_id = ?"), vals.push(q.driverId));
  if (q.purpose) {
    if (!(PURPOSES as readonly string[]).includes(q.purpose)) throw badRequest("운행 목적 값을 확인하세요.");
    where.push("purpose = ?");
    vals.push(q.purpose);
  }
  if (q.flag === "any") {
    // 확인 필요: 목적 미선택을 뺀 검증 결과가 하나라도 있음
    where.push("EXISTS (SELECT 1 FROM json_each(trips.flags) WHERE value <> 'unset_purpose')");
  } else if (q.flag) {
    where.push("EXISTS (SELECT 1 FROM json_each(trips.flags) WHERE value = ?)");
    vals.push(q.flag);
  }
  const { results } = await c.env.DB.prepare(
    `SELECT * FROM trips WHERE ${where.join(" AND ")} ORDER BY started_at DESC LIMIT 5000`,
  )
    .bind(...vals)
    .all<Row>();
  return c.json(results.map(toTrip));
});

const patchSchema = z.object({
  purpose: z.enum(PURPOSES).optional(),
  memo: z.string().max(500).optional(),
  odoStartKm: km.nullable().optional(),
  odoEndKm: km.nullable().optional(),
});

const FIELD_COL: Record<string, string> = {
  purpose: "purpose",
  memo: "memo",
  odoStartKm: "odo_start_km",
  odoEndKm: "odo_end_km",
};

tripRoutes.patch("/:id", async (c) => {
  const a = c.get("auth");
  const db = c.env.DB;
  const id = c.req.param("id");
  const b = await parseBody(c, patchSchema);
  const trip = await getTrip(db, a.companyId, id);
  if (!trip) throw notFound("운행을 찾을 수 없습니다.");
  if (a.role === "driver" && trip.driverId !== a.id) throw forbidden("내 운행만 고칠 수 있습니다.");

  const row = await db.prepare("SELECT locked_fields FROM trips WHERE id = ?").bind(id).first<Row>();
  const locked = new Set<string>(JSON.parse((row?.locked_fields as string) || "[]"));
  const now = nowIso();
  const stmts: D1PreparedStatement[] = [];
  const sets: string[] = [];
  const vals: unknown[] = [];
  for (const [field, col] of Object.entries(FIELD_COL)) {
    const nv = (b as Record<string, unknown>)[field];
    if (nv === undefined) continue;
    const ov = (trip as unknown as Record<string, unknown>)[field];
    if (nv === ov) continue;
    sets.push(`${col} = ?`);
    vals.push(nv);
    stmts.push(
      db
        .prepare(
          "INSERT INTO trip_edits (id, company_id, trip_id, user_id, field, old_value, new_value, at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        )
        .bind(newId(), a.companyId, id, a.id, field, ov == null ? null : String(ov), nv == null ? null : String(nv), now),
    );
    if (a.id !== trip.driverId) locked.add(field);
  }
  if (sets.length) {
    stmts.unshift(
      db
        .prepare(`UPDATE trips SET ${sets.join(", ")}, locked_fields = ?, updated_at = ? WHERE company_id = ? AND id = ?`)
        .bind(...vals, JSON.stringify([...locked]), now, a.companyId, id),
    );
    await db.batch(stmts);
    await recomputeVehicleFlags(db, a.companyId, trip.vehicleId);
  }
  return c.json(await getTrip(db, a.companyId, id));
});

const bulkSchema = z.object({ ids: z.array(z.string()).min(1).max(1000), purpose: z.enum(PURPOSES) });

tripRoutes.post("/bulk-purpose", requireRole("admin"), async (c) => {
  const a = c.get("auth");
  const db = c.env.DB;
  const { ids, purpose } = await parseBody(c, bulkSchema);
  const now = nowIso();
  let updated = 0;
  const vehicles = new Set<string>();
  for (const part of chunk([...new Set(ids)], 90)) {
    const { results } = await db
      .prepare(
        `SELECT id, vehicle_id, purpose, locked_fields FROM trips WHERE company_id = ? AND id IN (${part.map(() => "?").join(",")})`,
      )
      .bind(a.companyId, ...part)
      .all<Row>();
    const stmts: D1PreparedStatement[] = [];
    for (const r of results) {
      if (r.purpose === purpose) continue;
      const locked = new Set<string>(JSON.parse((r.locked_fields as string) || "[]"));
      locked.add("purpose");
      stmts.push(
        db
          .prepare("UPDATE trips SET purpose = ?, locked_fields = ?, updated_at = ? WHERE company_id = ? AND id = ?")
          .bind(purpose, JSON.stringify([...locked]), now, a.companyId, r.id),
        db
          .prepare(
            "INSERT INTO trip_edits (id, company_id, trip_id, user_id, field, old_value, new_value, at) VALUES (?, ?, ?, ?, 'purpose', ?, ?, ?)",
          )
          .bind(newId(), a.companyId, r.id, a.id, r.purpose, purpose, now),
      );
      vehicles.add(r.vehicle_id as string);
      updated++;
    }
    for (const s of chunk(stmts, 50)) await db.batch(s);
  }
  for (const vid of vehicles) await recomputeVehicleFlags(db, a.companyId, vid);
  return c.json({ updated });
});

tripRoutes.get("/:id/route", async (c) => {
  const a = c.get("auth");
  const db = c.env.DB;
  const id = c.req.param("id");
  const trip = await getTrip(db, a.companyId, id);
  if (!trip) throw notFound("운행을 찾을 수 없습니다.");
  if (a.role === "driver" && trip.driverId !== a.id) throw forbidden("내 운행 경로만 볼 수 있습니다.");
  const obj = await c.env.ROUTES.get(`routes/${a.companyId}/${id}.txt`);
  if (!obj) throw new ApiError(404, "ROUTE_NOT_FOUND", "이 운행에는 저장된 경로가 없습니다.");
  const polyline = await obj.text();
  if (a.id !== trip.driverId) {
    // 위치정보 확인자료 기록 + 운전자 통보 (위치정보법)
    const now = nowIso();
    await db.batch([
      db
        .prepare(
          "INSERT INTO location_access_log (id, company_id, actor_id, subject_driver_id, trip_id, action, at) VALUES (?, ?, ?, ?, ?, 'view_route', ?)",
        )
        .bind(newId(), a.companyId, a.id, trip.driverId, id, now),
      db
        .prepare(
          "INSERT INTO notifications (id, company_id, user_id, type, message, created_at) VALUES (?, ?, ?, 'route_viewed', ?, ?)",
        )
        .bind(newId(), a.companyId, trip.driverId, `관리자가 ${kstMonthDayLabel(trip.startedAt)} 운행 경로를 열람했습니다`, now),
    ]);
  }
  return c.json({ polyline });
});
