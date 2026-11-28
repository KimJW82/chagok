// 회사·내 정보·초대·차량·사용자
import { Hono } from "hono";
import { z } from "zod";
import type { AppEnv } from "../env";
import { requireRole } from "../auth";
import { ApiError, notFound } from "../lib/errors";
import { inviteCode, newId } from "../lib/crypto";
import { nowIso } from "../lib/time";
import { parseBody } from "../lib/validate";
import { getCompany, toUser, toVehicle, type Row } from "../db";

export const orgRoutes = new Hono<AppEnv>();
const admin = requireRole("admin");

orgRoutes.get("/me", async (c) => {
  const a = c.get("auth");
  const db = c.env.DB;
  const u = await db.prepare("SELECT * FROM users WHERE company_id = ? AND id = ?").bind(a.companyId, a.id).first<Row>();
  const { results } = await db
    .prepare("SELECT * FROM vehicles WHERE company_id = ? AND active = 1 ORDER BY plate")
    .bind(a.companyId)
    .all<Row>();
  return c.json({ user: toUser(u!), company: await getCompany(db, a.companyId), vehicles: results.map(toVehicle) });
});

const companyPatch = z.object({
  name: z.string().trim().min(1).max(100).optional(),
  bizNo: z.string().trim().max(20).optional(),
  fiscalStartMonth: z.number().int().min(1).max(12).optional(),
});

// 관리 웹 설정 화면용 (API.md 추가 항목)
orgRoutes.patch("/company", admin, async (c) => {
  const a = c.get("auth");
  const b = await parseBody(c, companyPatch);
  const sets: string[] = [];
  const vals: unknown[] = [];
  if (b.name !== undefined) (sets.push("name = ?"), vals.push(b.name));
  if (b.bizNo !== undefined) (sets.push("biz_no = ?"), vals.push(b.bizNo));
  if (b.fiscalStartMonth !== undefined) (sets.push("fiscal_start_month = ?"), vals.push(b.fiscalStartMonth));
  if (sets.length) {
    await c.env.DB.prepare(`UPDATE companies SET ${sets.join(", ")} WHERE id = ?`)
      .bind(...vals, a.companyId)
      .run();
  }
  return c.json(await getCompany(c.env.DB, a.companyId));
});

// ── 초대 ──
const inviteSchema = z.object({ expiresInDays: z.number().int().min(1).max(90).optional() }).optional();

const toInvite = (r: Row, base: string) => ({
  code: r.code as string,
  url: `${base}?code=${r.code}`,
  expiresAt: r.expires_at as string,
  uses: Number(r.uses),
  createdAt: r.created_at as string,
});

orgRoutes.post("/invites", admin, async (c) => {
  const a = c.get("auth");
  let days = 14;
  const text = await c.req.text();
  if (text.trim()) {
    const parsed = inviteSchema.safeParse(JSON.parse(text));
    if (!parsed.success) throw new ApiError(400, "VALIDATION", "기간 값을 확인하세요.");
    days = parsed.data?.expiresInDays ?? 14;
  }
  const db = c.env.DB;
  let code = inviteCode();
  for (let i = 0; i < 5; i++) {
    const exists = await db.prepare("SELECT 1 FROM invites WHERE code = ?").bind(code).first();
    if (!exists) break;
    code = inviteCode();
  }
  const now = nowIso();
  const expiresAt = new Date(Date.now() + days * 86_400_000).toISOString();
  await db
    .prepare("INSERT INTO invites (code, company_id, created_by, expires_at, created_at) VALUES (?, ?, ?, ?, ?)")
    .bind(code, a.companyId, a.id, expiresAt, now)
    .run();
  return c.json({ code, url: `${c.env.INVITE_URL_BASE}?code=${code}`, expiresAt }, 201);
});

// 관리 웹 운전자 화면용 (API.md 추가 항목)
orgRoutes.get("/invites", admin, async (c) => {
  const a = c.get("auth");
  const { results } = await c.env.DB.prepare(
    "SELECT * FROM invites WHERE company_id = ? AND revoked_at IS NULL AND expires_at > ? ORDER BY created_at DESC",
  )
    .bind(a.companyId, nowIso())
    .all<Row>();
  return c.json(results.map((r) => toInvite(r, c.env.INVITE_URL_BASE)));
});

orgRoutes.delete("/invites/:code", admin, async (c) => {
  const a = c.get("auth");
  const r = await c.env.DB.prepare("UPDATE invites SET revoked_at = ? WHERE company_id = ? AND code = ? AND revoked_at IS NULL")
    .bind(nowIso(), a.companyId, c.req.param("code"))
    .run();
  if (!r.meta.changes) throw notFound("초대 코드를 찾을 수 없습니다.");
  return c.json({ ok: true });
});

// ── 차량 ──
const plate = z.string().trim().min(2).max(20);
const vehicleCreate = z.object({
  plate,
  model: z.string().trim().min(1).max(50),
  ownership: z.enum(["corporate", "personal"]),
  odometerKm: z.number().min(0).max(9_999_999),
});
const vehiclePatch = vehicleCreate.partial().extend({ active: z.boolean().optional() });

orgRoutes.get("/vehicles", async (c) => {
  const a = c.get("auth");
  const onlyActive = a.role === "driver" ? " AND active = 1" : "";
  const { results } = await c.env.DB.prepare(
    `SELECT * FROM vehicles WHERE company_id = ?${onlyActive} ORDER BY active DESC, plate`,
  )
    .bind(a.companyId)
    .all<Row>();
  return c.json(results.map(toVehicle));
});

async function ensurePlateFree(db: D1Database, companyId: string, p: string, exceptId?: string) {
  const r = await db
    .prepare("SELECT id FROM vehicles WHERE company_id = ? AND REPLACE(plate, ' ', '') = REPLACE(?, ' ', '')")
    .bind(companyId, p)
    .first<Row>();
  if (r && r.id !== exceptId) throw new ApiError(409, "PLATE_EXISTS", "이미 등록된 차량 번호입니다.");
}

orgRoutes.post("/vehicles", admin, async (c) => {
  const a = c.get("auth");
  const b = await parseBody(c, vehicleCreate);
  await ensurePlateFree(c.env.DB, a.companyId, b.plate);
  const id = newId();
  await c.env.DB.prepare(
    "INSERT INTO vehicles (id, company_id, plate, model, ownership, odometer_km, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
  )
    .bind(id, a.companyId, b.plate, b.model, b.ownership, Math.round(b.odometerKm * 10) / 10, nowIso())
    .run();
  const r = await c.env.DB.prepare("SELECT * FROM vehicles WHERE id = ?").bind(id).first<Row>();
  return c.json(toVehicle(r!), 201);
});

orgRoutes.patch("/vehicles/:id", admin, async (c) => {
  const a = c.get("auth");
  const id = c.req.param("id");
  const b = await parseBody(c, vehiclePatch);
  const db = c.env.DB;
  const cur = await db.prepare("SELECT * FROM vehicles WHERE company_id = ? AND id = ?").bind(a.companyId, id).first<Row>();
  if (!cur) throw notFound("차량을 찾을 수 없습니다.");
  if (b.plate) await ensurePlateFree(db, a.companyId, b.plate, id);
  const sets: string[] = [];
  const vals: unknown[] = [];
  if (b.plate !== undefined) (sets.push("plate = ?"), vals.push(b.plate));
  if (b.model !== undefined) (sets.push("model = ?"), vals.push(b.model));
  if (b.ownership !== undefined) (sets.push("ownership = ?"), vals.push(b.ownership));
  if (b.odometerKm !== undefined) (sets.push("odometer_km = ?"), vals.push(Math.round(b.odometerKm * 10) / 10));
  if (b.active !== undefined) (sets.push("active = ?"), vals.push(b.active ? 1 : 0));
  if (sets.length) {
    await db
      .prepare(`UPDATE vehicles SET ${sets.join(", ")} WHERE company_id = ? AND id = ?`)
      .bind(...vals, a.companyId, id)
      .run();
  }
  const r = await db.prepare("SELECT * FROM vehicles WHERE id = ?").bind(id).first<Row>();
  return c.json(toVehicle(r!));
});

// ── 사용자 ──
const userPatch = z.object({
  department: z.string().trim().max(50).optional(),
  title: z.string().trim().max(50).optional(),
  active: z.boolean().optional(),
});

orgRoutes.get("/users", admin, async (c) => {
  const a = c.get("auth");
  const { results } = await c.env.DB.prepare("SELECT * FROM users WHERE company_id = ? ORDER BY role, name")
    .bind(a.companyId)
    .all<Row>();
  return c.json(results.map(toUser));
});

orgRoutes.patch("/users/:id", admin, async (c) => {
  const a = c.get("auth");
  const id = c.req.param("id");
  const b = await parseBody(c, userPatch);
  const db = c.env.DB;
  const cur = await db.prepare("SELECT * FROM users WHERE company_id = ? AND id = ?").bind(a.companyId, id).first<Row>();
  if (!cur) throw notFound("사용자를 찾을 수 없습니다.");
  if (b.active === false && id === a.id) throw new ApiError(400, "SELF_DEACTIVATE", "내 계정은 중지할 수 없습니다.");
  const sets: string[] = [];
  const vals: unknown[] = [];
  if (b.department !== undefined) (sets.push("department = ?"), vals.push(b.department));
  if (b.title !== undefined) (sets.push("title = ?"), vals.push(b.title));
  if (b.active !== undefined) (sets.push("active = ?"), vals.push(b.active ? 1 : 0));
  if (sets.length) {
    await db
      .prepare(`UPDATE users SET ${sets.join(", ")} WHERE company_id = ? AND id = ?`)
      .bind(...vals, a.companyId, id)
      .run();
  }
  const r = await db.prepare("SELECT * FROM users WHERE id = ?").bind(id).first<Row>();
  return c.json(toUser(r!));
});
