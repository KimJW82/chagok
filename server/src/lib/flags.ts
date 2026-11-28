// 서버 검증 flags. 순수 함수라서 테스트하기 쉽습니다.
export type Flag = "zero_distance" | "odo_backwards" | "odo_jump" | "odo_gap" | "overlap" | "speed" | "unset_purpose";

export const FLAG_ORDER: Flag[] = ["odo_gap", "odo_backwards", "odo_jump", "overlap", "speed", "zero_distance", "unset_purpose"];

export interface FlagTrip {
  id: string;
  startedAt: string;
  endedAt: string | null;
  distanceM: number;
  odoStartKm: number | null;
  odoEndKm: number | null;
  pausedMs: number;
  purpose: string;
}

const FIVE_MIN = 5 * 60 * 1000;
export const ODO_GAP_KM = 1;
const MAX_SPEED_KMH = 180;
const MAX_TRIP_KM = 1500;

const round1 = (n: number) => Math.round(n * 10) / 10;

/**
 * 한 차량의 운행 전체를 받아 운행별 flags를 계산합니다.
 * 직전 운행 = 시작 시각이 더 이른 운행 중 계기판 종료값이 있는 가장 가까운 운행.
 */
export function computeVehicleFlags(trips: FlagTrip[], nowMs = Date.now()): Map<string, Flag[]> {
  const sorted = [...trips].sort((a, b) => a.startedAt.localeCompare(b.startedAt) || a.id.localeCompare(b.id));
  const result = new Map<string, Flag[]>();
  const startMs = sorted.map((t) => Date.parse(t.startedAt));
  const endMs = sorted.map((t) => (t.endedAt ? Date.parse(t.endedAt) : nowMs));
  const overlapping = new Set<string>();

  for (let i = 0; i < sorted.length; i++) {
    for (let j = i + 1; j < sorted.length && startMs[j] < endMs[i]; j++) {
      if (endMs[j] > startMs[i]) {
        overlapping.add(sorted[i].id);
        overlapping.add(sorted[j].id);
      }
    }
  }

  let prevOdoEnd: number | null = null;
  for (let i = 0; i < sorted.length; i++) {
    const t = sorted[i];
    const flags = new Set<Flag>();
    const durationMs = endMs[i] - startMs[i];

    if (t.endedAt && t.distanceM < 100 && durationMs >= FIVE_MIN) flags.add("zero_distance");

    if (t.odoStartKm != null && prevOdoEnd != null) {
      const diff = round1(t.odoStartKm - prevOdoEnd);
      if (diff < 0) flags.add("odo_backwards");
      else if (diff > ODO_GAP_KM) flags.add("odo_gap");
    }

    if (t.odoStartKm != null && t.odoEndKm != null) {
      const driven = round1(t.odoEndKm - t.odoStartKm);
      const gpsKm = t.distanceM / 1000;
      if (driven < 0) flags.add("odo_backwards");
      else if (driven > MAX_TRIP_KM || driven > gpsKm * 1.5 + 5) flags.add("odo_jump");
    }

    if (overlapping.has(t.id)) flags.add("overlap");

    const movingMs = durationMs - (t.pausedMs || 0);
    if (t.endedAt && movingMs > 0) {
      const kmh = t.distanceM / 1000 / (movingMs / 3_600_000);
      if (kmh > MAX_SPEED_KMH) flags.add("speed");
    }

    if (t.purpose === "unset") flags.add("unset_purpose");

    result.set(
      t.id,
      FLAG_ORDER.filter((f) => flags.has(f)),
    );
    if (t.odoEndKm != null) prevOdoEnd = t.odoEndKm;
    else if (t.odoStartKm != null) prevOdoEnd = t.odoStartKm;
  }
  return result;
}

/** 차량 계기판 공백 구간(누락 의심) */
export function odoGaps(
  trips: Array<Pick<FlagTrip, "startedAt" | "odoStartKm" | "odoEndKm">>,
): Array<{ fromKm: number; toKm: number }> {
  const sorted = [...trips].sort((a, b) => a.startedAt.localeCompare(b.startedAt));
  const gaps: Array<{ fromKm: number; toKm: number }> = [];
  let prevEnd: number | null = null;
  for (const t of sorted) {
    if (t.odoStartKm != null && prevEnd != null && round1(t.odoStartKm - prevEnd) > ODO_GAP_KM) {
      gaps.push({ fromKm: prevEnd, toKm: t.odoStartKm });
    }
    if (t.odoEndKm != null) prevEnd = t.odoEndKm;
  }
  return gaps;
}
