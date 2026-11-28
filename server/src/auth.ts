import { sign, verify } from "hono/jwt";
import type { MiddlewareHandler } from "hono";
import type { AppEnv, Role } from "./env";
import { ApiError } from "./lib/errors";
import { newId } from "./lib/crypto";
import { nowIso } from "./lib/time";
import type { Row } from "./db";

interface TokenPayload {
  sub: string;
  cid: string;
  role: Role;
  did?: string;
  tv?: number;
  iat: number;
  exp?: number;
  [k: string]: unknown;
}

const ADMIN_TTL_S = 30 * 24 * 3600;

/** 관리 웹 토큰(30일) */
export function signSessionToken(secret: string, u: { id: string; companyId: string; role: Role }) {
  const iat = Math.floor(Date.now() / 1000);
  return sign({ sub: u.id, cid: u.companyId, role: u.role, iat, exp: iat + ADMIN_TTL_S }, secret, "HS256");
}

/** 운전자 기기 토큰: 만료 없음, 기기(deviceId)와 token_version에 묶임 */
export function signDeviceToken(secret: string, u: { id: string; companyId: string; deviceId: string; tokenVersion: number }) {
  const iat = Math.floor(Date.now() / 1000);
  return sign({ sub: u.id, cid: u.companyId, role: "driver", did: u.deviceId, tv: u.tokenVersion, iat }, secret, "HS256");
}

export const requireAuth: MiddlewareHandler<AppEnv> = async (c, next) => {
  const header = c.req.header("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!token) throw new ApiError(401, "UNAUTHORIZED", "로그인이 필요합니다.");
  let p: TokenPayload;
  try {
    p = (await verify(token, c.env.JWT_SECRET, "HS256")) as TokenPayload;
  } catch {
    throw new ApiError(401, "UNAUTHORIZED", "로그인이 만료되었습니다. 다시 로그인하세요.");
  }
  const u = await c.env.DB.prepare("SELECT id, company_id, role, active, device_id, token_version FROM users WHERE id = ?")
    .bind(p.sub)
    .first<Row>();
  if (!u || u.company_id !== p.cid || Number(u.active) !== 1) {
    throw new ApiError(401, "UNAUTHORIZED", "사용할 수 없는 계정입니다.");
  }
  if (p.did !== undefined && (u.device_id !== p.did || Number(u.token_version) !== p.tv)) {
    throw new ApiError(401, "TOKEN_REVOKED", "다른 기기에서 로그인해서 이 기기는 로그아웃되었습니다.");
  }
  c.set("auth", { id: p.sub, companyId: p.cid, role: u.role as Role });

  if (u.role === "admin") {
    // 관리자 접속기록(1년 이상 보관)
    const ip = c.req.header("CF-Connecting-IP") ?? c.req.header("X-Forwarded-For") ?? "";
    const url = new URL(c.req.url);
    await c.env.DB.prepare("INSERT INTO admin_access_log (id, company_id, user_id, path, ip, at) VALUES (?, ?, ?, ?, ?, ?)")
      .bind(newId(), p.cid, p.sub, `${c.req.method} ${url.pathname}${url.search}`, ip, nowIso())
      .run();
  }
  await next();
};

export const requireRole =
  (role: Role): MiddlewareHandler<AppEnv> =>
  async (c, next) => {
    if (c.get("auth").role !== role) {
      throw new ApiError(403, "FORBIDDEN", role === "admin" ? "관리자만 할 수 있습니다." : "운전자만 할 수 있습니다.");
    }
    await next();
  };
