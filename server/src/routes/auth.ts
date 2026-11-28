import { Hono } from "hono";
import { z } from "zod";
import type { AppEnv } from "../env";
import { ApiError } from "../lib/errors";
import { hashPassword, newId, verifyPassword } from "../lib/crypto";
import { nowIso, kstHourMinute } from "../lib/time";
import { parseBody } from "../lib/validate";
import { signDeviceToken, signSessionToken } from "../auth";
import { getCompany, toUser, type Row } from "../db";

const MAX_FAILS = 5;
const LOCK_MS = 10 * 60 * 1000;

const email = z.string().trim().toLowerCase().email().max(200);
const password = z.string().min(8).max(200);

const signupSchema = z.object({
  companyName: z.string().trim().min(1).max(100),
  bizNo: z.string().trim().max(20).optional(),
  name: z.string().trim().min(1).max(50),
  email,
  password,
});
const loginSchema = z.object({ email, password: z.string().min(1).max(200) });
const joinSchema = z.object({
  inviteCode: z.string().trim().toUpperCase().length(6),
  name: z.string().trim().min(1).max(50),
  email,
  password,
  deviceId: z.string().trim().min(4).max(200),
});
const deviceLoginSchema = loginSchema.extend({ deviceId: z.string().trim().min(4).max(200) });

export const authRoutes = new Hono<AppEnv>();

async function ensureEmailFree(db: D1Database, e: string) {
  const exists = await db.prepare("SELECT 1 FROM users WHERE email = ?").bind(e).first();
  if (exists) throw new ApiError(409, "EMAIL_EXISTS", "이미 가입된 이메일입니다.");
}

/** 비밀번호 확인 + 5회 실패 시 10분 잠금 */
async function checkCredentials(db: D1Database, e: string, pw: string): Promise<Row> {
  const u = await db.prepare("SELECT * FROM users WHERE email = ?").bind(e).first<Row>();
  const invalid = new ApiError(401, "INVALID_CREDENTIALS", "이메일 또는 비밀번호가 맞지 않습니다.");
  if (!u) throw invalid;
  const now = Date.now();
  if (u.locked_until && Date.parse(u.locked_until as string) > now) {
    throw new ApiError(
      423,
      "ACCOUNT_LOCKED",
      `비밀번호를 ${MAX_FAILS}번 틀려서 잠겼습니다. ${kstHourMinute(u.locked_until as string)} 이후에 다시 시도하세요.`,
    );
  }
  const ok = await verifyPassword(pw, u.password_hash as string);
  if (!ok) {
    const fails = Number(u.failed_logins) + 1;
    if (fails >= MAX_FAILS) {
      const until = new Date(now + LOCK_MS).toISOString();
      await db.prepare("UPDATE users SET failed_logins = 0, locked_until = ? WHERE id = ?").bind(until, u.id).run();
      throw new ApiError(
        423,
        "ACCOUNT_LOCKED",
        `비밀번호를 ${MAX_FAILS}번 틀려서 10분 동안 잠겼습니다. ${kstHourMinute(until)} 이후에 다시 시도하세요.`,
      );
    }
    await db.prepare("UPDATE users SET failed_logins = ? WHERE id = ?").bind(fails, u.id).run();
    throw invalid;
  }
  if (Number(u.active) !== 1) throw new ApiError(403, "USER_INACTIVE", "사용이 중지된 계정입니다. 관리자에게 문의하세요.");
  if (Number(u.failed_logins) > 0 || u.locked_until) {
    await db.prepare("UPDATE users SET failed_logins = 0, locked_until = NULL WHERE id = ?").bind(u.id).run();
  }
  return u;
}

authRoutes.post("/signup", async (c) => {
  const b = await parseBody(c, signupSchema);
  const db = c.env.DB;
  await ensureEmailFree(db, b.email);
  const now = nowIso();
  const companyId = newId();
  const userId = newId();
  const hash = await hashPassword(b.password);
  await db.batch([
    db
      .prepare("INSERT INTO companies (id, name, biz_no, created_at) VALUES (?, ?, ?, ?)")
      .bind(companyId, b.companyName, b.bizNo ?? "", now),
    db
      .prepare(
        "INSERT INTO users (id, company_id, role, name, email, password_hash, created_at) VALUES (?, ?, 'admin', ?, ?, ?, ?)",
      )
      .bind(userId, companyId, b.name, b.email, hash, now),
  ]);
  const user = await db.prepare("SELECT * FROM users WHERE id = ?").bind(userId).first<Row>();
  const token = await signSessionToken(c.env.JWT_SECRET, { id: userId, companyId, role: "admin" });
  return c.json({ token, user: toUser(user!), company: await getCompany(db, companyId) }, 201);
});

authRoutes.post("/login", async (c) => {
  const b = await parseBody(c, loginSchema);
  const u = await checkCredentials(c.env.DB, b.email, b.password);
  const token = await signSessionToken(c.env.JWT_SECRET, {
    id: u.id as string,
    companyId: u.company_id as string,
    role: u.role as "admin" | "driver",
  });
  if (u.role === "admin") {
    const ip = c.req.header("CF-Connecting-IP") ?? c.req.header("X-Forwarded-For") ?? "";
    await c.env.DB.prepare("INSERT INTO admin_access_log (id, company_id, user_id, path, ip, at) VALUES (?, ?, ?, ?, ?, ?)")
      .bind(newId(), u.company_id, u.id, "POST /api/auth/login", ip, nowIso())
      .run();
  }
  return c.json({ token, user: toUser(u), company: await getCompany(c.env.DB, u.company_id as string) });
});

authRoutes.post("/join", async (c) => {
  const b = await parseBody(c, joinSchema);
  const db = c.env.DB;
  const inv = await db.prepare("SELECT * FROM invites WHERE code = ?").bind(b.inviteCode).first<Row>();
  if (!inv || inv.revoked_at || Date.parse(inv.expires_at as string) < Date.now()) {
    throw new ApiError(400, "INVALID_INVITE", "초대 코드가 맞지 않거나 기간이 지났습니다. 관리자에게 새 코드를 받으세요.");
  }
  await ensureEmailFree(db, b.email);
  const now = nowIso();
  const userId = newId();
  const hash = await hashPassword(b.password);
  await db.batch([
    db
      .prepare(
        "INSERT INTO users (id, company_id, role, name, email, password_hash, device_id, created_at) VALUES (?, ?, 'driver', ?, ?, ?, ?, ?)",
      )
      .bind(userId, inv.company_id, b.name, b.email, hash, b.deviceId, now),
    db.prepare("UPDATE invites SET uses = uses + 1 WHERE code = ?").bind(b.inviteCode),
  ]);
  const user = await db.prepare("SELECT * FROM users WHERE id = ?").bind(userId).first<Row>();
  const token = await signDeviceToken(c.env.JWT_SECRET, {
    id: userId,
    companyId: inv.company_id as string,
    deviceId: b.deviceId,
    tokenVersion: 0,
  });
  return c.json({ token, user: toUser(user!), company: await getCompany(db, inv.company_id as string) }, 201);
});

authRoutes.post("/device-login", async (c) => {
  const b = await parseBody(c, deviceLoginSchema);
  const db = c.env.DB;
  const u = await checkCredentials(db, b.email, b.password);
  if (u.role !== "driver") {
    throw new ApiError(403, "DRIVER_ONLY", "관리자 계정은 관리 웹에서 로그인하세요.");
  }
  let tv = Number(u.token_version);
  if (u.device_id !== b.deviceId) {
    // 다른 기기 → 이전 기기 토큰 무효화
    tv += 1;
    await db.prepare("UPDATE users SET device_id = ?, token_version = ? WHERE id = ?").bind(b.deviceId, tv, u.id).run();
  }
  const token = await signDeviceToken(c.env.JWT_SECRET, {
    id: u.id as string,
    companyId: u.company_id as string,
    deviceId: b.deviceId,
    tokenVersion: tv,
  });
  return c.json({ token, user: toUser(u), company: await getCompany(db, u.company_id as string) });
});
