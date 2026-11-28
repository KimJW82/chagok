import { describe, expect, it } from "vitest";
import { computeVehicleFlags, odoGaps, type FlagTrip } from "../src/lib/flags";

const base = (o: Partial<FlagTrip> & { id: string; startedAt: string }): FlagTrip => ({
  endedAt: new Date(Date.parse(o.startedAt) + 30 * 60_000).toISOString(),
  distanceM: 20_000,
  odoStartKm: null,
  odoEndKm: null,
  pausedMs: 0,
  purpose: "business",
  ...o,
});

describe("서버 검증 flags", () => {
  it("정상 운행에는 flag가 없다", () => {
    const f = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", odoStartKm: 1000, odoEndKm: 1020 }),
      base({ id: "b", startedAt: "2026-11-02T03:00:00.000Z", odoStartKm: 1020.4, odoEndKm: 1040.5 }),
    ]);
    expect(f.get("a")).toEqual([]);
    expect(f.get("b")).toEqual([]);
  });

  it("zero_distance: 100m 미만인데 5분 이상", () => {
    const f = computeVehicleFlags([base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", distanceM: 50 })]);
    expect(f.get("a")).toContain("zero_distance");
    const g = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", distanceM: 50, endedAt: "2026-11-02T00:04:00.000Z" }),
    ]);
    expect(g.get("a")).not.toContain("zero_distance");
  });

  it("odo_gap: 직전 운행 종료와 1km 넘게 차이 (누락 의심)", () => {
    const f = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", odoStartKm: 1000, odoEndKm: 1020 }),
      base({ id: "b", startedAt: "2026-11-03T00:00:00.000Z", odoStartKm: 1062, odoEndKm: 1082 }),
    ]);
    expect(f.get("b")).toEqual(["odo_gap"]);
    expect(
      odoGaps([
        { startedAt: "2026-11-02T00:00:00.000Z", odoStartKm: 1000, odoEndKm: 1020 },
        { startedAt: "2026-11-03T00:00:00.000Z", odoStartKm: 1062, odoEndKm: 1082 },
      ]),
    ).toEqual([{ fromKm: 1020, toKm: 1062 }]);
  });

  it("1km 이하 차이는 odo_gap이 아니다", () => {
    const f = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", odoStartKm: 1000, odoEndKm: 1020 }),
      base({ id: "b", startedAt: "2026-11-03T00:00:00.000Z", odoStartKm: 1021, odoEndKm: 1041 }),
    ]);
    expect(f.get("b")).toEqual([]);
  });

  it("odo_backwards: 직전 종료보다 작은 시작값", () => {
    const f = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", odoStartKm: 1000, odoEndKm: 1020 }),
      base({ id: "b", startedAt: "2026-11-03T00:00:00.000Z", odoStartKm: 990, odoEndKm: 1010 }),
    ]);
    expect(f.get("b")).toContain("odo_backwards");
  });

  it("odo_jump: GPS 거리의 1.5배 + 5km 초과 또는 1,500km 초과", () => {
    const f = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", distanceM: 20_000, odoStartKm: 1000, odoEndKm: 1036 }),
      base({ id: "b", startedAt: "2026-11-03T00:00:00.000Z", distanceM: 20_000, odoStartKm: 1036, odoEndKm: 1070 }),
      base({
        id: "c",
        startedAt: "2026-11-04T00:00:00.000Z",
        endedAt: "2026-11-05T00:00:00.000Z",
        distanceM: 2_000_000,
        odoStartKm: 1070,
        odoEndKm: 3000,
      }),
    ]);
    expect(f.get("a")).toContain("odo_jump"); // 36 > 20*1.5+5 = 35
    expect(f.get("b")).not.toContain("odo_jump"); // 34 ≤ 35
    expect(f.get("c")).toContain("odo_jump"); // 1,930km
  });

  it("overlap: 같은 차량 운행 시간이 겹침", () => {
    const f = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", endedAt: "2026-11-02T01:00:00.000Z" }),
      base({ id: "b", startedAt: "2026-11-02T00:30:00.000Z", endedAt: "2026-11-02T01:30:00.000Z" }),
      base({ id: "c", startedAt: "2026-11-02T01:30:00.000Z", endedAt: "2026-11-02T02:00:00.000Z" }),
    ]);
    expect(f.get("a")).toContain("overlap");
    expect(f.get("b")).toContain("overlap");
    expect(f.get("c")).not.toContain("overlap"); // 끝과 시작이 맞닿기만 함
  });

  it("speed: 평균 180km/h 초과 (일시정지 시간 제외)", () => {
    const f = computeVehicleFlags([
      base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", endedAt: "2026-11-02T01:00:00.000Z", distanceM: 190_000 }),
      base({ id: "b", startedAt: "2026-11-03T00:00:00.000Z", endedAt: "2026-11-03T02:00:00.000Z", distanceM: 190_000 }),
      base({
        id: "c",
        startedAt: "2026-11-04T00:00:00.000Z",
        endedAt: "2026-11-04T02:00:00.000Z",
        distanceM: 190_000,
        pausedMs: 75 * 60_000,
      }),
    ]);
    expect(f.get("a")).toContain("speed");
    expect(f.get("b")).not.toContain("speed");
    expect(f.get("c")).toContain("speed");
  });

  it("unset_purpose: 목적 미선택", () => {
    const f = computeVehicleFlags([base({ id: "a", startedAt: "2026-11-02T00:00:00.000Z", purpose: "unset" })]);
    expect(f.get("a")).toEqual(["unset_purpose"]);
  });
});
