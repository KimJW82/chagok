import { API_BASE } from "@/config";
import type { Company, Invite, Purpose, Session, Summary, Trip, User, Vehicle } from "./types";

const TOKEN_KEY = "chagok.admin.token";

export class ApiError extends Error {
  constructor(
    public status: number,
    public code: string,
    message: string,
  ) {
    super(message);
  }
}

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (t: string) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY),
};

let onUnauthorized: (() => void) | null = null;
export const setUnauthorizedHandler = (fn: () => void) => {
  onUnauthorized = fn;
};

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  let res: Response;
  try {
    res = await fetch(`${API_BASE}${path}`, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError(0, "NETWORK", "서버에 연결할 수 없습니다. 인터넷 연결이나 서버 상태를 확인하세요.");
  }
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) {
    const err = data?.error ?? { code: "HTTP_" + res.status, message: "요청을 처리하지 못했습니다." };
    if (res.status === 401 && token && onUnauthorized) onUnauthorized();
    throw new ApiError(res.status, err.code, err.message);
  }
  return data as T;
}

export interface TripQuery {
  from?: string;
  to?: string;
  vehicleId?: string;
  driverId?: string;
  purpose?: Purpose | "";
  flag?: string;
}

const qs = (q: object) => {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(q)) if (v) p.set(k, String(v));
  const s = p.toString();
  return s ? `?${s}` : "";
};

export const api = {
  login: (email: string, password: string) => request<Session>("POST", "/api/auth/login", { email, password }),
  signup: (b: { companyName: string; bizNo?: string; name: string; email: string; password: string }) =>
    request<Session>("POST", "/api/auth/signup", b),
  me: () => request<{ user: User; company: Company; vehicles: Vehicle[] }>("GET", "/api/me"),
  updateCompany: (b: Partial<Pick<Company, "name" | "bizNo" | "fiscalStartMonth">>) =>
    request<Company>("PATCH", "/api/company", b),

  vehicles: () => request<Vehicle[]>("GET", "/api/vehicles"),
  createVehicle: (b: Pick<Vehicle, "plate" | "model" | "ownership" | "odometerKm">) =>
    request<Vehicle>("POST", "/api/vehicles", b),
  updateVehicle: (id: string, b: Partial<Vehicle>) => request<Vehicle>("PATCH", `/api/vehicles/${id}`, b),

  users: () => request<User[]>("GET", "/api/users"),
  updateUser: (id: string, b: Partial<Pick<User, "department" | "title" | "active">>) =>
    request<User>("PATCH", `/api/users/${id}`, b),

  invites: () => request<Invite[]>("GET", "/api/invites"),
  createInvite: (expiresInDays = 14) => request<Invite>("POST", "/api/invites", { expiresInDays }),
  revokeInvite: (code: string) => request<{ ok: true }>("DELETE", `/api/invites/${code}`),

  trips: (q: TripQuery) => request<Trip[]>("GET", `/api/trips${qs(q)}`),
  updateTrip: (id: string, b: Partial<Pick<Trip, "purpose" | "memo" | "odoStartKm" | "odoEndKm">>) =>
    request<Trip>("PATCH", `/api/trips/${id}`, b),
  bulkPurpose: (ids: string[], purpose: Purpose) =>
    request<{ updated: number }>("POST", "/api/trips/bulk-purpose", { ids, purpose }),
  route: (id: string) => request<{ polyline: string }>("GET", `/api/trips/${id}/route`),

  summary: (month: string) => request<Summary>("GET", `/api/summary?month=${month}`),
};
