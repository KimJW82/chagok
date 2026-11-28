import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api, setUnauthorizedHandler, tokenStore } from "@/lib/api";
import type { Company, Session, User } from "@/lib/types";

interface AuthState {
  status: "loading" | "signedOut" | "signedIn" | "error";
  user: User | null;
  company: Company | null;
  error: Error | null;
  /** 로그인 직후 이동할 곳 */
  redirectTo: string;
  signIn: (s: Session, redirectTo?: string) => void;
  signOut: () => void;
  retry: () => void;
}

const Ctx = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const [token, setToken] = useState(() => tokenStore.get());
  const [redirectTo, setRedirectTo] = useState("/");

  const signOut = useCallback(() => {
    tokenStore.clear();
    setToken(null);
    qc.clear();
  }, [qc]);

  useEffect(() => setUnauthorizedHandler(signOut), [signOut]);

  const me = useQuery({ queryKey: ["me"], queryFn: api.me, enabled: !!token, retry: 1 });

  const signIn = useCallback(
    (s: Session, to = "/") => {
      tokenStore.set(s.token);
      setRedirectTo(to);
      qc.setQueryData(["me"], { user: s.user, company: s.company, vehicles: [] });
      setToken(s.token);
      void qc.invalidateQueries({ queryKey: ["me"] });
    },
    [qc],
  );

  const value = useMemo<AuthState>(() => {
    const base = { signIn, signOut, redirectTo, retry: () => void me.refetch(), error: (me.error as Error) ?? null };
    if (!token) return { ...base, status: "signedOut", user: null, company: null };
    if (me.data) return { ...base, status: "signedIn", user: me.data.user, company: me.data.company };
    if (me.isError) return { ...base, status: "error", user: null, company: null };
    return { ...base, status: "loading", user: null, company: null };
  }, [token, me.data, me.isError, me.error, signIn, signOut, me, redirectTo]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useAuth() {
  const v = useContext(Ctx);
  if (!v) throw new Error("AuthProvider가 없습니다");
  return v;
}
