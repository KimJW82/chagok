import { useMemo } from "react";
import { useQuery } from "@tanstack/react-query";
import { api, type TripQuery } from "./api";
import type { User, Vehicle } from "./types";

export const useVehicles = () => useQuery({ queryKey: ["vehicles"], queryFn: api.vehicles });
export const useUsers = () => useQuery({ queryKey: ["users"], queryFn: api.users });
export const useTrips = (q: TripQuery) => useQuery({ queryKey: ["trips", q], queryFn: () => api.trips(q) });

export function useLookups() {
  const v = useVehicles();
  const u = useUsers();
  return useMemo(() => {
    const vehicles = new Map<string, Vehicle>((v.data ?? []).map((x) => [x.id, x]));
    const users = new Map<string, User>((u.data ?? []).map((x) => [x.id, x]));
    return { vehicles, users, vehicleList: v.data ?? [], userList: u.data ?? [], loading: v.isLoading || u.isLoading };
  }, [v.data, u.data, v.isLoading, u.isLoading]);
}
