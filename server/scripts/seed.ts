// 로컬 D1·R2에 가짜 데모 데이터를 넣습니다. (실제 개인정보·회사 데이터 아님)
// 실행: npm run seed  (마이그레이션 적용 후 이 스크립트가 실제 API를 그대로 호출합니다)
import { getPlatformProxy } from "wrangler";
import { app } from "../src/app";
import type { Env } from "../src/env";
import { encodePolyline } from "../src/lib/polyline";

const KST = 9 * 3600_000;
const PASSWORD = "chagok1234";

type Place = { name: string; addr: string; lat: number; lng: number };
const P: Record<string, Place> = {
  office: { name: "본사", addr: "서울특별시 중구 세종대로 110", lat: 37.5663, lng: 126.9779 },
  pangyo: { name: "판교 거래처", addr: "경기도 성남시 분당구 판교역로 166", lat: 37.3947, lng: 127.1112 },
  gangnam: { name: "강남 거래처", addr: "서울특별시 강남구 테헤란로 152", lat: 37.5003, lng: 127.0365 },
  gimpo: { name: "김포 창고", addr: "경기도 김포시 고촌읍 아라육로 80", lat: 37.6007, lng: 126.7703 },
  incheon: { name: "인천 공장", addr: "인천광역시 남동구 남동대로 215", lat: 37.4475, lng: 126.7316 },
  suwon: { name: "수원 거래처", addr: "경기도 수원시 팔달구 효원로 241", lat: 37.2636, lng: 127.0286 },
  homeA: { name: "집", addr: "경기도 고양시 일산동구 중앙로 1275", lat: 37.6584, lng: 126.77 },
  homeB: { name: "집", addr: "서울특별시 마포구 월드컵로 240", lat: 37.5683, lng: 126.8973 },
  mart: { name: "마트", addr: "서울특별시 용산구 한강대로 23", lat: 37.5296, lng: 126.9646 },
};

function rand(seed: number) {
  let s = seed;
  return () => {
    s = (s * 1103515245 + 12345) & 0x7fffffff;
    return s / 0x7fffffff;
  };
}
const rnd = rand(20261128);

function haversine(a: [number, number], b: [number, number]) {
  const R = 6371000;
  const toRad = (d: number) => (d * Math.PI) / 180;
  const dLat = toRad(b[0] - a[0]);
  const dLng = toRad(b[1] - a[1]);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(toRad(a[0])) * Math.cos(toRad(b[0])) * Math.sin(dLng / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
}

/** 출발→도착을 살짝 휜 길로 만들고 GPS처럼 흔들어 줍니다. */
function makeRoute(from: Place, to: Place): Array<[number, number]> {
  const n = 48;
  const bend = (rnd() - 0.5) * 0.25;
  const mid: [number, number] = [
    (from.lat + to.lat) / 2 + (to.lng - from.lng) * bend,
    (from.lng + to.lng) / 2 - (to.lat - from.lat) * bend,
  ];
  const pts: Array<[number, number]> = [];
  for (let i = 0; i <= n; i++) {
    const t = i / n;
    const lat = (1 - t) ** 2 * from.lat + 2 * (1 - t) * t * mid[0] + t * t * to.lat;
    const lng = (1 - t) ** 2 * from.lng + 2 * (1 - t) * t * mid[1] + t * t * to.lng;
    const j = i === 0 || i === n ? 0 : 0.0012;
    pts.push([lat + (rnd() - 0.5) * j, lng + (rnd() - 0.5) * j]);
  }
  return pts;
}

const routeLength = (pts: Array<[number, number]>) => pts.slice(1).reduce((sum, p, i) => sum + haversine(pts[i], p), 0);

type Plan = {
  day: number; // 11월 n일
  hm: string; // KST 출발 시각
  v: "A" | "B";
  d: "haneul" | "doyun";
  from: keyof typeof P;
  to: keyof typeof P;
  purpose: "business" | "commute" | "personal" | "unset";
  memo?: string;
  special?: "gap" | "zero" | "typo";
};

// 11월 운행 30건 (평일 위주)
const PLANS: Plan[] = [
  { day: 2, hm: "08:12", v: "A", d: "haneul", from: "homeA", to: "office", purpose: "commute" },
  { day: 2, hm: "10:05", v: "A", d: "haneul", from: "office", to: "pangyo", purpose: "business", memo: "견적 협의" },
  { day: 2, hm: "15:40", v: "A", d: "haneul", from: "pangyo", to: "office", purpose: "business" },
  { day: 3, hm: "09:30", v: "B", d: "doyun", from: "office", to: "gimpo", purpose: "business", memo: "재고 확인" },
  { day: 3, hm: "14:10", v: "B", d: "doyun", from: "gimpo", to: "office", purpose: "business" },
  { day: 4, hm: "11:00", v: "A", d: "haneul", from: "office", to: "gangnam", purpose: "unset" },
  { day: 4, hm: "13:20", v: "A", d: "haneul", from: "gangnam", to: "office", purpose: "business" },
  { day: 5, hm: "09:00", v: "B", d: "doyun", from: "office", to: "incheon", purpose: "business", memo: "설비 점검" },
  { day: 5, hm: "16:30", v: "B", d: "doyun", from: "incheon", to: "office", purpose: "business" },
  { day: 6, hm: "10:20", v: "A", d: "haneul", from: "office", to: "suwon", purpose: "business", memo: "계약서 전달" },
  { day: 6, hm: "15:00", v: "A", d: "haneul", from: "suwon", to: "office", purpose: "unset" },
  { day: 9, hm: "09:15", v: "B", d: "doyun", from: "office", to: "pangyo", purpose: "business" },
  { day: 9, hm: "13:45", v: "B", d: "doyun", from: "pangyo", to: "office", purpose: "business" },
  // 계기판 공백(누락 의심): 이 운행 전에 기록 없이 약 43km를 달림
  { day: 10, hm: "10:40", v: "A", d: "haneul", from: "office", to: "gimpo", purpose: "business", special: "gap" },
  { day: 10, hm: "15:10", v: "A", d: "haneul", from: "gimpo", to: "office", purpose: "business" },
  { day: 11, hm: "12:10", v: "B", d: "haneul", from: "office", to: "mart", purpose: "personal", memo: "점심" },
  { day: 11, hm: "13:05", v: "B", d: "haneul", from: "mart", to: "office", purpose: "personal" },
  // 거리 0 운행: 시동만 걸고 서 있음
  { day: 12, hm: "09:00", v: "B", d: "doyun", from: "office", to: "office", purpose: "unset", special: "zero" },
  { day: 13, hm: "10:30", v: "A", d: "doyun", from: "office", to: "incheon", purpose: "business" },
  { day: 13, hm: "15:20", v: "A", d: "doyun", from: "incheon", to: "office", purpose: "business" },
  // 계기판 오타: 종료값을 90km 크게 입력 → 다음 운행은 역주행으로 보임
  { day: 16, hm: "09:40", v: "B", d: "doyun", from: "office", to: "gangnam", purpose: "business", special: "typo" },
  { day: 16, hm: "14:00", v: "B", d: "doyun", from: "gangnam", to: "office", purpose: "business" },
  { day: 17, hm: "18:20", v: "A", d: "haneul", from: "office", to: "homeA", purpose: "commute" },
  { day: 18, hm: "08:05", v: "A", d: "haneul", from: "homeA", to: "office", purpose: "commute" },
  { day: 19, hm: "10:00", v: "B", d: "doyun", from: "office", to: "suwon", purpose: "unset" },
  { day: 19, hm: "15:30", v: "B", d: "doyun", from: "suwon", to: "office", purpose: "business" },
  { day: 23, hm: "09:50", v: "A", d: "haneul", from: "office", to: "pangyo", purpose: "business", memo: "시연" },
  { day: 23, hm: "16:15", v: "A", d: "haneul", from: "pangyo", to: "office", purpose: "unset" },
  { day: 25, hm: "18:40", v: "B", d: "doyun", from: "office", to: "homeB", purpose: "commute" },
  { day: 26, hm: "11:10", v: "A", d: "haneul", from: "office", to: "gangnam", purpose: "unset" },
];

async function main() {
  const { env, dispose } = await getPlatformProxy<Env>({ configPath: "wrangler.toml", persist: true });
  const call = async (method: string, path: string, body?: unknown, token?: string) => {
    const headers: Record<string, string> = { "Content-Type": "application/json" };
    if (token) headers.Authorization = `Bearer ${token}`;
    const res = await app.request(
      `http://localhost${path}`,
      { method, headers, body: body ? JSON.stringify(body) : undefined },
      env,
    );
    const json = (await res.json()) as any;
    if (res.status >= 400) throw new Error(`${method} ${path} → ${res.status} ${JSON.stringify(json)}`);
    return json;
  };

  try {
    // 1) 비우기
    const tables = [
      "trip_edits",
      "trips",
      "consents",
      "notifications",
      "location_access_log",
      "admin_access_log",
      "invites",
      "vehicles",
      "users",
      "companies",
    ];
    for (const t of tables) await env.DB.prepare(`DELETE FROM ${t}`).run();
    const listed = await env.ROUTES.list({ prefix: "routes/" });
    for (const o of listed.objects) await env.ROUTES.delete(o.key);

    // 2) 회사·관리자
    const signup = await call("POST", "/api/auth/signup", {
      companyName: "차곡 데모",
      bizNo: "123-45-67890",
      name: "데모 관리자",
      email: "demo@chagok.local",
      password: PASSWORD,
    });
    const admin = signup.token as string;

    // 3) 차량
    const vA = await call(
      "POST",
      "/api/vehicles",
      { plate: "12가 3456", model: "쏘나타", ownership: "corporate", odometerKm: 18240.3 },
      admin,
    );
    const vB = await call(
      "POST",
      "/api/vehicles",
      { plate: "34나 7890", model: "아반떼", ownership: "corporate", odometerKm: 9120.8 },
      admin,
    );
    const vehicles = { A: vA, B: vB };

    // 4) 운전자 2명 (초대 코드로 가입 → 위치정보 동의)
    const invite = await call("POST", "/api/invites", { expiresInDays: 14 }, admin);
    const drivers: Record<string, { token: string; id: string }> = {};
    for (const [key, name, email, dept, title] of [
      ["haneul", "김하늘", "haneul@chagok.local", "영업팀", "대리"],
      ["doyun", "이도윤", "doyun@chagok.local", "총무팀", "과장"],
    ] as const) {
      const j = await call("POST", "/api/auth/join", {
        inviteCode: invite.code,
        name,
        email,
        password: PASSWORD,
        deviceId: `seed-${key}`,
      });
      await call("POST", "/api/consents", { termsVersion: "2026-12-v1", kind: "location" }, j.token);
      await call("PATCH", `/api/users/${j.user.id}`, { department: dept, title }, admin);
      drivers[key] = { token: j.token, id: j.user.id };
    }

    // 5) 운행 30건
    const odo: Record<"A" | "B", number> = { A: vA.odometerKm, B: vB.odometerKm };
    const byDriver: Record<string, any[]> = { haneul: [], doyun: [] };
    for (const p of PLANS) {
      const from = P[p.from];
      const to = P[p.to];
      const pts =
        p.special === "zero"
          ? ([
              [from.lat, from.lng],
              [from.lat + 0.0002, from.lng + 0.0001],
            ] as Array<[number, number]>)
          : makeRoute(from, to);
      const distanceM = Math.round(p.special === "zero" ? 40 : routeLength(pts));
      const [hh, mm] = p.hm.split(":").map(Number);
      const startMs = Date.UTC(2026, 10, p.day, hh, mm) - KST;
      const minutes = p.special === "zero" ? 12 : Math.max(12, Math.round((distanceM / 1000 / (28 + rnd() * 14)) * 60));
      const endMs = startMs + minutes * 60_000;

      if (p.special === "gap") odo[p.v] += 42.7;
      const drift = Math.round(rnd() * 3) / 10; // 0~0.3km 주차·이동 차이
      const odoStart = Math.round((odo[p.v] + drift) * 10) / 10;
      const driven = Math.round((distanceM / 1000) * (1.01 + rnd() * 0.03) * 10) / 10;
      let odoEnd = Math.round((odoStart + (p.special === "zero" ? 0 : driven)) * 10) / 10;
      odo[p.v] = odoEnd;
      if (p.special === "typo") odoEnd = Math.round((odoEnd + 90) * 10) / 10;

      byDriver[p.d].push({
        id: crypto.randomUUID(),
        vehicleId: vehicles[p.v].id,
        startedAt: new Date(startMs).toISOString(),
        endedAt: new Date(endMs).toISOString(),
        distanceM,
        odoStartKm: odoStart,
        odoEndKm: odoEnd,
        purpose: p.purpose,
        memo: p.memo ?? "",
        startAddr: from.addr,
        endAddr: to.addr,
        startLat: from.lat,
        startLng: from.lng,
        endLat: to.lat,
        endLng: to.lng,
        pausedMs: 0,
        source: "manual",
        route: encodePolyline(pts),
      });
    }
    let saved = 0;
    for (const key of Object.keys(byDriver)) {
      const r = await call("POST", "/api/trips/sync", { trips: byDriver[key] }, drivers[key].token);
      saved += r.saved.length;
    }

    const summary = await call("GET", "/api/summary?month=2026-11", undefined, admin);
    console.log(`운행 ${saved}건 저장`);
    console.log(
      `요약: 미선택 ${summary.unset}건, 확인 필요 ${summary.flagged}건, 계기판 공백 ${summary.gaps}건, 총 ${(summary.distanceM / 1000).toFixed(1)}km`,
    );
    console.log("관리자 로그인: demo@chagok.local / chagok1234");
    console.log("운전자: haneul@chagok.local, doyun@chagok.local / chagok1234");
  } finally {
    await dispose();
  }
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
