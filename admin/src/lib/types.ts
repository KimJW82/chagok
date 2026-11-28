export type Purpose = "business" | "commute" | "personal" | "unset";
export type Flag = "zero_distance" | "odo_backwards" | "odo_jump" | "odo_gap" | "overlap" | "speed" | "unset_purpose";

export interface Company {
  id: string;
  name: string;
  bizNo: string;
  fiscalStartMonth: number;
  plan: string;
  createdAt: string;
}
export interface User {
  id: string;
  name: string;
  email: string;
  role: "admin" | "driver";
  department: string;
  title: string;
  active: boolean;
  createdAt: string;
  lastSyncAt: string | null;
}
export interface Vehicle {
  id: string;
  plate: string;
  model: string;
  ownership: "corporate" | "personal";
  odometerKm: number;
  active: boolean;
  createdAt: string;
}
export interface Trip {
  id: string;
  vehicleId: string;
  driverId: string;
  startedAt: string;
  endedAt: string | null;
  distanceM: number;
  odoStartKm: number | null;
  odoEndKm: number | null;
  purpose: Purpose;
  memo: string;
  startAddr: string;
  endAddr: string;
  startLat: number | null;
  startLng: number | null;
  endLat: number | null;
  endLng: number | null;
  pausedMs: number;
  flags: Flag[];
  source: "manual" | "auto";
  hasRoute?: boolean;
  updatedAt: string;
}
export interface Invite {
  code: string;
  url: string;
  expiresAt: string;
  uses?: number;
  createdAt?: string;
}
export interface Summary {
  unset: number;
  flagged: number;
  gaps: number;
  trips: number;
  distanceM: number;
  byPurpose: Record<Purpose, number>;
  vehicles: Array<{
    vehicleId: string;
    plate: string;
    segments: Array<{ tripId: string; odoStartKm: number; odoEndKm: number; purpose: Purpose; flags: Flag[] }>;
    gaps: Array<{ fromKm: number; toKm: number }>;
  }>;
}
export interface Session {
  token: string;
  user: User;
  company: Company;
}
