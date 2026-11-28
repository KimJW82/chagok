// node:sqlite로 D1을 흉내 내는 테스트용 어댑터 + 메모리 R2.
import { DatabaseSync } from "node:sqlite";
import { readFileSync, readdirSync } from "node:fs";
import { join } from "node:path";
import { app } from "../src/app";
import type { Env } from "../src/env";

type Param = string | number | null | bigint | Uint8Array;

class Stmt {
  constructor(
    private db: DatabaseSync,
    private sql: string,
    private params: Param[] = [],
  ) {}
  bind(...params: unknown[]) {
    return new Stmt(
      this.db,
      this.sql,
      params.map((p) => {
        if (p === undefined) throw new Error("D1_TYPE_ERROR: undefined 값은 바인딩할 수 없습니다");
        if (typeof p === "boolean") return p ? 1 : 0;
        return p as Param;
      }),
    );
  }
  async first<T>(col?: string): Promise<T | null> {
    const r = this.db.prepare(this.sql).get(...this.params) as Record<string, unknown> | undefined;
    if (!r) return null;
    return (col ? r[col] : { ...r }) as T;
  }
  async all<T>() {
    const rows = this.db.prepare(this.sql).all(...this.params) as T[];
    return { results: rows.map((r) => ({ ...(r as object) })) as T[], success: true, meta: {} };
  }
  async run() {
    const r = this.db.prepare(this.sql).run(...this.params);
    return { success: true, meta: { changes: Number(r.changes) } };
  }
  runSync() {
    return this.db.prepare(this.sql).run(...this.params);
  }
}

export class D1Shim {
  db: DatabaseSync;
  constructor() {
    this.db = new DatabaseSync(":memory:");
    const dir = join(import.meta.dirname, "..", "migrations");
    for (const f of readdirSync(dir).sort()) this.db.exec(readFileSync(join(dir, f), "utf8"));
  }
  prepare(sql: string) {
    return new Stmt(this.db, sql);
  }
  async batch(stmts: Stmt[]) {
    this.db.exec("BEGIN");
    try {
      const out = [];
      for (const s of stmts) out.push(s.runSync());
      this.db.exec("COMMIT");
      return out.map((r) => ({ success: true, meta: { changes: Number(r.changes) } }));
    } catch (e) {
      this.db.exec("ROLLBACK");
      throw e;
    }
  }
  async exec(sql: string) {
    this.db.exec(sql);
  }
}

export class R2Shim {
  store = new Map<string, string>();
  async put(key: string, value: string) {
    this.store.set(key, value);
  }
  async get(key: string) {
    const v = this.store.get(key);
    return v === undefined ? null : { text: async () => v };
  }
  async delete(key: string) {
    this.store.delete(key);
  }
}

export function makeEnv() {
  const DB = new D1Shim();
  const ROUTES = new R2Shim();
  const env = {
    DB,
    ROUTES,
    JWT_SECRET: "test-secret-test-secret-test-secret",
    APP_NAME: "차곡",
    INVITE_URL_BASE: "http://localhost:5173/join",
    CORS_ORIGINS: "http://localhost:5173",
  } as unknown as Env;
  return { env, DB, ROUTES };
}

export function client(env: Env) {
  return async (method: string, path: string, body?: unknown, token?: string) => {
    const headers: Record<string, string> = { "Content-Type": "application/json" };
    if (token) headers.Authorization = `Bearer ${token}`;
    const res = await app.request(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) }, env);
    const text = await res.text();
    return { status: res.status, body: text ? JSON.parse(text) : null };
  };
}

export type Call = ReturnType<typeof client>;

/** 회사 1곳 + 관리자 + 차량 + 운전자(동의 완료)까지 만들어 줍니다. */
export async function setupCompany(call: Call, tag: string) {
  const signup = await call("POST", "/api/auth/signup", {
    companyName: `회사${tag}`,
    name: `관리자${tag}`,
    email: `admin${tag}@test.local`,
    password: "password123",
  });
  const adminToken = signup.body.token as string;
  const v = await call(
    "POST",
    "/api/vehicles",
    { plate: `12가${tag}000`, model: "테스트카", ownership: "corporate", odometerKm: 1000 },
    adminToken,
  );
  const inv = await call("POST", "/api/invites", {}, adminToken);
  const join = await call("POST", "/api/auth/join", {
    inviteCode: inv.body.code,
    name: `운전자${tag}`,
    email: `driver${tag}@test.local`,
    password: "password123",
    deviceId: `device-${tag}`,
  });
  const driverToken = join.body.token as string;
  await call("POST", "/api/consents", { termsVersion: "2026-12-v1", kind: "location" }, driverToken);
  return {
    adminToken,
    driverToken,
    vehicleId: v.body.id as string,
    driverId: join.body.user.id as string,
    companyId: signup.body.company.id as string,
  };
}

export function uuid() {
  return crypto.randomUUID();
}
