import { createContext, useContext, useState, type ReactNode } from "react";
import { thisMonthKst } from "@/lib/format";

const KEY = "chagok.admin.month";
const Ctx = createContext<{ month: string; setMonth: (m: string) => void } | null>(null);

export function MonthProvider({ children }: { children: ReactNode }) {
  const [month, setMonthState] = useState(() => sessionStorage.getItem(KEY) || thisMonthKst());
  const setMonth = (m: string) => {
    sessionStorage.setItem(KEY, m);
    setMonthState(m);
  };
  return <Ctx.Provider value={{ month, setMonth }}>{children}</Ctx.Provider>;
}

export function useMonth() {
  const v = useContext(Ctx);
  if (!v) throw new Error("MonthProvider가 없습니다");
  return v;
}
