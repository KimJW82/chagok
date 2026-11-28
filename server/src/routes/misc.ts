// 마감 요약, 동의, 알림
import { Hono } from "hono";
import { z } from "zod";
import type { AppEnv } from "../env";
import { requireRole } from "../auth";
import { badRequest } from "../lib/errors";
import { newId } from "../lib/crypto";
import { kstMonthRange, nowIso } from "../lib/time";
import { parseBody } from "../lib/validate";
import { odoGaps } from "../lib/flags";
import { toTrip, type Row } from "../db";

export const miscRoutes = new Hono<AppEnv>();

miscRoutes.get("/summary", requireRole("admin"), async (c) => {
  const a = c.get("auth");
  const month = c.req.query("month") ?? "";
  if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(month)) throw badRequest("month 형식은 YYYY-MM입니다.");
  const [from, to] = kstMonthRange(month);
  const db = c.env.DB;
  const { results } = await db
    .prepare("SELECT * FROM trips WHERE company_id = ? AND started_at >= ? AND started_at < ? ORDER BY started_at")
    .bind(a.companyId, from, to)
    .all<Row>();
  const trips = results.map(toTrip);
  const { results: vrows } = await db
    .prepare("SELECT id, plate FROM vehicles WHERE company_id = ? ORDER BY plate")
    .bind(a.companyId)
    .all<Row>();

  const byPurpose = { business: 0, commute: 0, personal: 0, unset: 0 };
  let distanceM = 0;
  let unset = 0;
  let flagged = 0;
  for (const t of trips) {
    distanceM += t.distanceM;
    byPurpose[t.purpose] += t.distanceM;
    if (t.purpose === "unset") unset++;
    if (t.flags.some((f) => f !== "unset_purpose")) flagged++;
  }

  let gapCount = 0;
  const vehicles = [];
  for (const v of vrows) {
    const vt = trips.filter((t) => t.vehicleId === v.id);
    // 이 달 첫 운행 직전의 운행까지 넣어야 월초 공백도 잡힙니다.
    const prev = await db
      .prepare(
        "SELECT started_at, odo_start_km, odo_end_km FROM trips WHERE company_id = ? AND vehicle_id = ? AND started_at < ? AND odo_end_km IS NOT NULL ORDER BY started_at DESC LIMIT 1",
      )
      .bind(a.companyId, v.id, from)
      .first<Row>();
    if (!vt.length && !prev) continue;
    const series = [
      ...(prev
        ? [
            {
              startedAt: prev.started_at as string,
              odoStartKm: prev.odo_start_km as number | null,
              odoEndKm: prev.odo_end_km as number,
            },
          ]
        : []),
      ...vt.map((t) => ({ startedAt: t.startedAt, odoStartKm: t.odoStartKm, odoEndKm: t.odoEndKm })),
    ];
    const gaps = odoGaps(series);
    gapCount += gaps.length;
    if (!vt.length && !gaps.length) continue;
    vehicles.push({
      vehicleId: v.id as string,
      plate: v.plate as string,
      segments: vt
        .filter((t) => t.odoStartKm != null && t.odoEndKm != null)
        .map((t) => ({ tripId: t.id, odoStartKm: t.odoStartKm, odoEndKm: t.odoEndKm, purpose: t.purpose, flags: t.flags })),
      gaps,
    });
  }

  return c.json({ unset, flagged, gaps: gapCount, trips: trips.length, distanceM, byPurpose, vehicles });
});

const consentSchema = z.object({ termsVersion: z.string().min(1).max(40), kind: z.literal("location") });

miscRoutes.post("/consents", requireRole("driver"), async (c) => {
  const a = c.get("auth");
  const b = await parseBody(c, consentSchema);
  const id = newId();
  const agreedAt = nowIso();
  await c.env.DB.prepare(
    "INSERT INTO consents (id, company_id, user_id, kind, terms_version, agreed_at) VALUES (?, ?, ?, ?, ?, ?)",
  )
    .bind(id, a.companyId, a.id, b.kind, b.termsVersion, agreedAt)
    .run();
  return c.json({ id, agreedAt }, 201);
});

miscRoutes.delete("/consents/location", requireRole("driver"), async (c) => {
  const a = c.get("auth");
  const withdrawnAt = nowIso();
  const r = await c.env.DB.prepare(
    "UPDATE consents SET withdrawn_at = ? WHERE company_id = ? AND user_id = ? AND kind = 'location' AND withdrawn_at IS NULL",
  )
    .bind(withdrawnAt, a.companyId, a.id)
    .run();
  return c.json({ withdrawn: r.meta.changes ?? 0, withdrawnAt });
});

miscRoutes.get("/notifications", async (c) => {
  const a = c.get("auth");
  const { results } = await c.env.DB.prepare(
    "SELECT id, type, message, created_at, read_at FROM notifications WHERE company_id = ? AND user_id = ? ORDER BY created_at DESC LIMIT 200",
  )
    .bind(a.companyId, a.id)
    .all<Row>();
  return c.json(
    results.map((r) => ({
      id: r.id,
      type: r.type,
      message: r.message,
      createdAt: r.created_at,
      readAt: r.read_at ?? null,
    })),
  );
});

miscRoutes.post("/notifications/read", async (c) => {
  const a = c.get("auth");
  const { ids } = await parseBody(c, z.object({ ids: z.array(z.string()).max(500) }));
  if (ids.length) {
    await c.env.DB.prepare(
      `UPDATE notifications SET read_at = ? WHERE company_id = ? AND user_id = ? AND read_at IS NULL AND id IN (${ids
        .map(() => "?")
        .join(",")})`,
    )
      .bind(nowIso(), a.companyId, a.id, ...ids)
      .run();
  }
  return c.json({ ok: true });
});
