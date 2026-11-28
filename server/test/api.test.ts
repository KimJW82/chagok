import { beforeEach, describe, expect, it } from "vitest";
import { client, makeEnv, setupCompany, uuid, type Call } from "./helpers";
import type { D1Shim, R2Shim } from "./helpers";

let call: Call;
let DB: D1Shim;
let ROUTES: R2Shim;

beforeEach(() => {
  const m = makeEnv();
  call = client(m.env);
  DB = m.DB;
  ROUTES = m.ROUTES;
});

const trip = (vehicleId: string, o: Record<string, unknown> = {}) => ({
  id: uuid(),
  vehicleId,
  startedAt: "2026-11-02T00:00:00.000Z",
  endedAt: "2026-11-02T00:40:00.000Z",
  distanceM: 21_300,
  odoStartKm: 1000,
  odoEndKm: 1021.5,
  purpose: "business",
  memo: "",
  startAddr: "출발지",
  endAddr: "도착지",
  startLat: 37.5,
  startLng: 127.0,
  endLat: 37.6,
  endLng: 127.1,
  pausedMs: 0,
  source: "manual",
  ...o,
});

describe("인증", () => {
  it("가입·로그인·/me", async () => {
    const s = await setupCompany(call, "A");
    const me = await call("GET", "/api/me", undefined, s.adminToken);
    expect(me.status).toBe(200);
    expect(me.body.user.role).toBe("admin");
    expect(me.body.vehicles).toHaveLength(1);
    const login = await call("POST", "/api/auth/login", { email: "adminA@test.local", password: "password123" });
    expect(login.status).toBe(200);
    expect(login.body.token).toBeTruthy();
    const stored = DB.db.prepare("SELECT password_hash FROM users WHERE email = ?").get("adminA@test.local") as {
      password_hash: string;
    };
    expect(stored.password_hash.startsWith("pbkdf2$100000$")).toBe(true);
  });

  it("5회 실패하면 10분 잠금, 잠긴 동안은 맞는 비밀번호도 거절", async () => {
    await setupCompany(call, "A");
    for (let i = 0; i < 4; i++) {
      const r = await call("POST", "/api/auth/login", { email: "adminA@test.local", password: "wrong-pass" });
      expect(r.status).toBe(401);
      expect(r.body.error.code).toBe("INVALID_CREDENTIALS");
    }
    const fifth = await call("POST", "/api/auth/login", { email: "adminA@test.local", password: "wrong-pass" });
    expect(fifth.status).toBe(423);
    expect(fifth.body.error.code).toBe("ACCOUNT_LOCKED");
    const ok = await call("POST", "/api/auth/login", { email: "adminA@test.local", password: "password123" });
    expect(ok.status).toBe(423);
    // 잠금 시간이 지나면 다시 로그인 가능
    DB.db.prepare("UPDATE users SET locked_until = ? WHERE email = ?").run("2000-01-01T00:00:00.000Z", "adminA@test.local");
    const after = await call("POST", "/api/auth/login", { email: "adminA@test.local", password: "password123" });
    expect(after.status).toBe(200);
  });

  it("다른 기기로 로그인하면 이전 기기 토큰이 무효", async () => {
    const s = await setupCompany(call, "A");
    expect((await call("GET", "/api/me", undefined, s.driverToken)).status).toBe(200);
    const re = await call("POST", "/api/auth/device-login", {
      email: "driverA@test.local",
      password: "password123",
      deviceId: "new-device",
    });
    expect(re.status).toBe(200);
    const old = await call("GET", "/api/me", undefined, s.driverToken);
    expect(old.status).toBe(401);
    expect(old.body.error.code).toBe("TOKEN_REVOKED");
    expect((await call("GET", "/api/me", undefined, re.body.token)).status).toBe(200);
  });

  it("관리자 요청은 접속기록에 남는다", async () => {
    const s = await setupCompany(call, "A");
    await call("GET", "/api/users", undefined, s.adminToken);
    const n = DB.db.prepare("SELECT COUNT(*) AS n FROM admin_access_log WHERE path LIKE 'GET /api/users%'").get() as {
      n: number;
    };
    expect(n.n).toBe(1);
  });
});

describe("회사별 데이터 분리", () => {
  it("다른 회사의 운행·차량·사용자를 볼 수도 고칠 수도 없다", async () => {
    const a = await setupCompany(call, "A");
    const b = await setupCompany(call, "B");
    const t = trip(a.vehicleId, { route: "_p~iF~ps|U_ulLnnqC" });
    expect((await call("POST", "/api/trips/sync", { trips: [t] }, a.driverToken)).status).toBe(200);

    const listB = await call("GET", "/api/trips", undefined, b.adminToken);
    expect(listB.body).toHaveLength(0);
    expect((await call("GET", "/api/vehicles", undefined, b.adminToken)).body).toHaveLength(1);
    expect((await call("GET", "/api/users", undefined, b.adminToken)).body.map((u: { email: string }) => u.email)).not.toContain(
      "driverA@test.local",
    );
    expect((await call("PATCH", `/api/trips/${t.id}`, { purpose: "personal" }, b.adminToken)).status).toBe(404);
    expect((await call("GET", `/api/trips/${t.id}/route`, undefined, b.adminToken)).status).toBe(404);
    expect((await call("PATCH", `/api/vehicles/${a.vehicleId}`, { model: "x" }, b.adminToken)).status).toBe(404);
    expect((await call("PATCH", `/api/users/${a.driverId}`, { active: false }, b.adminToken)).status).toBe(404);
    const bulk = await call("POST", "/api/trips/bulk-purpose", { ids: [t.id], purpose: "personal" }, b.adminToken);
    expect(bulk.body.updated).toBe(0);

    // B 회사 운전자가 A 회사 차량으로, 또는 같은 id로 덮어쓰기 시도
    const steal = await call("POST", "/api/trips/sync", { trips: [{ ...t, vehicleId: b.vehicleId }] }, b.driverToken);
    expect(steal.body.saved).toHaveLength(0);
    expect(steal.body.rejected[0].code).toBe("FORBIDDEN");
    const wrongVehicle = await call("POST", "/api/trips/sync", { trips: [trip(a.vehicleId)] }, b.driverToken);
    expect(wrongVehicle.body.rejected[0].code).toBe("VEHICLE_NOT_FOUND");
  });

  it("운전자는 자기 운행만 보고, 관리자 API는 못 쓴다", async () => {
    const a = await setupCompany(call, "A");
    expect((await call("GET", "/api/users", undefined, a.driverToken)).status).toBe(403);
    expect((await call("GET", "/api/summary?month=2026-11", undefined, a.driverToken)).status).toBe(403);
  });
});

describe("운행 동기화", () => {
  it("같은 운행을 여러 번 보내도 1건만 저장된다 (멱등)", async () => {
    const a = await setupCompany(call, "A");
    const t = trip(a.vehicleId, { purpose: "unset" });
    const r1 = await call("POST", "/api/trips/sync", { trips: [t] }, a.driverToken);
    const r2 = await call("POST", "/api/trips/sync", { trips: [t, t] }, a.driverToken);
    expect(r1.status).toBe(200);
    expect(r2.status).toBe(200);
    expect(r1.body.saved[0]).toEqual({ id: t.id, flags: ["unset_purpose"] });
    expect(r2.body.saved[0].flags).toEqual(["unset_purpose"]);
    const n = DB.db.prepare("SELECT COUNT(*) AS n FROM trips").get() as { n: number };
    expect(n.n).toBe(1);
    const list = await call("GET", "/api/trips", undefined, a.adminToken);
    expect(list.body).toHaveLength(1);
    expect(list.body[0].distanceM).toBe(21300);
  });

  it("관리자가 고친 목적은 기기 재전송으로 되돌아가지 않는다", async () => {
    const a = await setupCompany(call, "A");
    const t = trip(a.vehicleId, { purpose: "unset" });
    await call("POST", "/api/trips/sync", { trips: [t] }, a.driverToken);
    await call("POST", "/api/trips/bulk-purpose", { ids: [t.id], purpose: "business" }, a.adminToken);
    await call("POST", "/api/trips/sync", { trips: [t] }, a.driverToken);
    const list = await call("GET", "/api/trips", undefined, a.adminToken);
    expect(list.body[0].purpose).toBe("business");
    expect(list.body[0].flags).toEqual([]);
    const edits = DB.db.prepare("SELECT COUNT(*) AS n FROM trip_edits").get() as { n: number };
    expect(edits.n).toBe(1);
  });

  it("뒤 운행이 들어오면 공백 flag가 계산되고 요약에 나온다", async () => {
    const a = await setupCompany(call, "A");
    const t1 = trip(a.vehicleId);
    const t2 = trip(a.vehicleId, {
      startedAt: "2026-11-03T00:00:00.000Z",
      endedAt: "2026-11-03T00:40:00.000Z",
      odoStartKm: 1063.5,
      odoEndKm: 1085,
    });
    const r = await call("POST", "/api/trips/sync", { trips: [t2, t1] }, a.driverToken);
    const byId = Object.fromEntries(r.body.saved.map((s: { id: string; flags: string[] }) => [s.id, s.flags]));
    expect(byId[t2.id]).toEqual(["odo_gap"]);
    const s = await call("GET", "/api/summary?month=2026-11", undefined, a.adminToken);
    expect(s.body.gaps).toBe(1);
    expect(s.body.flagged).toBe(1);
    expect(s.body.trips).toBe(2);
    expect(s.body.vehicles[0].gaps).toEqual([{ fromKm: 1021.5, toKm: 1063.5 }]);
    const flagged = await call("GET", "/api/trips?flag=odo_gap", undefined, a.adminToken);
    expect(flagged.body.map((t: { id: string }) => t.id)).toEqual([t2.id]);
  });

  it("동의를 철회하면 sync가 거부된다", async () => {
    const a = await setupCompany(call, "A");
    await call("DELETE", "/api/consents/location", undefined, a.driverToken);
    const r = await call("POST", "/api/trips/sync", { trips: [trip(a.vehicleId)] }, a.driverToken);
    expect(r.status).toBe(403);
    expect(r.body.error.code).toBe("CONSENT_REQUIRED");
  });

  it("KST 날짜 필터: 11/3 00:30 KST 운행은 11/3에 들어간다", async () => {
    const a = await setupCompany(call, "A");
    const t = trip(a.vehicleId, { startedAt: "2026-11-02T15:30:00.000Z", endedAt: "2026-11-02T16:00:00.000Z" });
    await call("POST", "/api/trips/sync", { trips: [t] }, a.driverToken);
    expect((await call("GET", "/api/trips?from=2026-11-03&to=2026-11-03", undefined, a.adminToken)).body).toHaveLength(1);
    expect((await call("GET", "/api/trips?from=2026-11-02&to=2026-11-02", undefined, a.adminToken)).body).toHaveLength(0);
  });
});

describe("위치 열람 통보", () => {
  it("관리자가 경로를 열면 로그가 남고 운전자에게 통보된다", async () => {
    const a = await setupCompany(call, "A");
    const t = trip(a.vehicleId, { route: "_p~iF~ps|U_ulLnnqC" });
    await call("POST", "/api/trips/sync", { trips: [t] }, a.driverToken);
    expect(ROUTES.store.size).toBe(1);
    const r = await call("GET", `/api/trips/${t.id}/route`, undefined, a.adminToken);
    expect(r.body.polyline).toBe("_p~iF~ps|U_ulLnnqC");
    const log = DB.db.prepare("SELECT * FROM location_access_log").all();
    expect(log).toHaveLength(1);
    const notes = await call("GET", "/api/notifications", undefined, a.driverToken);
    expect(notes.body).toHaveLength(1);
    expect(notes.body[0].message).toBe("관리자가 11월 2일 운행 경로를 열람했습니다");
    await call("POST", "/api/notifications/read", { ids: [notes.body[0].id] }, a.driverToken);
    expect((await call("GET", "/api/notifications", undefined, a.driverToken)).body[0].readAt).toBeTruthy();
    // 운전자가 자기 경로를 보는 것은 통보 대상이 아님
    await call("GET", `/api/trips/${t.id}/route`, undefined, a.driverToken);
    expect((await call("GET", "/api/notifications", undefined, a.driverToken)).body).toHaveLength(1);
  });
});
