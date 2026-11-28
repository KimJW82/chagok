import { useEffect, useState } from "react";
import { NavLink, Outlet, useLocation } from "react-router";
import { IconChevronLeft, IconChevronRight, IconLogout, IconMenu2, IconSearch, IconUserCircle } from "@tabler/icons-react";
import { APP_NAME } from "@/config";
import { useAuth } from "@/app/auth";
import { useMonth } from "@/app/month";
import { monthLabel, shiftMonth, thisMonthKst } from "@/lib/format";
import { cn } from "@/lib/utils";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetDescription, SheetTitle } from "@/components/ui/sheet";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { CommandPalette } from "./CommandPalette";
import { NAV } from "./nav";

function RailNav({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <nav aria-label="주 메뉴" className="flex flex-col gap-1 px-3">
      {NAV.map(({ to, label, icon: Icon }) => (
        <NavLink
          key={to}
          to={to}
          end={to === "/"}
          onClick={onNavigate}
          className={({ isActive }) =>
            cn(
              "flex h-11 items-center gap-3 rounded-md px-3 text-[15px] font-semibold transition-colors",
              "focus-visible:outline-white",
              isActive ? "bg-tint text-sign" : "text-white/90 hover:bg-white/10 hover:text-white",
            )
          }
        >
          <Icon className="size-5 shrink-0" stroke={1.75} aria-hidden />
          {label}
        </NavLink>
      ))}
    </nav>
  );
}

function Wordmark({ className }: { className?: string }) {
  return (
    <div className={cn("flex items-center gap-2.5", className)}>
      <svg viewBox="0 0 32 32" className="size-7" aria-hidden>
        <rect width="32" height="32" rx="8" fill="#fff" />
        <rect x="7" y="19" width="18" height="4" rx="1" fill="#F5B700" />
        <rect x="7" y="13" width="12" height="4" rx="1" fill="#0B6B4F" />
        <rect x="7" y="7" width="7" height="4" rx="1" fill="#0B6B4F" />
      </svg>
      <span className="text-xl font-bold tracking-tight text-white">{APP_NAME}</span>
    </div>
  );
}

export function MonthSwitcher({ className }: { className?: string }) {
  const { month, setMonth } = useMonth();
  const isCurrent = month >= thisMonthKst();
  return (
    <div className={cn("flex items-center rounded-md border border-line bg-surface p-0.5", className)}>
      <Button variant="ghost" size="icon-sm" aria-label="이전 달" onClick={() => setMonth(shiftMonth(month, -1))}>
        <IconChevronLeft stroke={1.75} />
      </Button>
      <span className="tnum min-w-[7.5rem] text-center text-sm font-semibold" aria-live="polite">
        {monthLabel(month)}
      </span>
      <Button
        variant="ghost"
        size="icon-sm"
        aria-label="다음 달"
        disabled={isCurrent}
        onClick={() => setMonth(shiftMonth(month, 1))}
      >
        <IconChevronRight stroke={1.75} />
      </Button>
    </div>
  );
}

function AccountMenu() {
  const { user, company, signOut } = useAuth();
  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button variant="ghost" className="h-9 gap-2 px-2" aria-label="내 계정">
          <IconUserCircle className="size-5" stroke={1.75} aria-hidden />
          <span className="hidden max-w-[8rem] truncate text-sm lg:inline">{user?.name}</span>
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-60">
        <DropdownMenuLabel className="font-normal">
          <p className="font-semibold">{user?.name}</p>
          <p className="truncate text-xs text-road">{user?.email}</p>
          <p className="truncate text-xs text-road">{company?.name}</p>
        </DropdownMenuLabel>
        <DropdownMenuSeparator />
        <DropdownMenuItem onSelect={signOut}>
          <IconLogout stroke={1.75} aria-hidden />
          로그아웃
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

export function AppShell() {
  const { company } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const [paletteOpen, setPaletteOpen] = useState(false);
  const loc = useLocation();
  const showMonth = loc.pathname === "/";

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === "k") {
        e.preventDefault();
        setPaletteOpen((o) => !o);
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, []);

  const isMac = typeof navigator !== "undefined" && /Mac|iPhone|iPad/.test(navigator.platform);

  return (
    <div className="min-h-dvh md:grid md:grid-cols-[232px_1fr]">
      <a
        href="#main"
        className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50 focus:rounded-md focus:bg-surface focus:px-3 focus:py-2"
      >
        본문으로 건너뛰기
      </a>

      {/* 데스크톱: 표지판 초록 사이드 레일 */}
      <aside className="sticky top-0 hidden h-dvh flex-col bg-sign py-5 md:flex">
        <Wordmark className="mb-8 px-6" />
        <RailNav />
        <div className="mt-auto px-6 text-xs leading-relaxed text-white/80">
          <p className="truncate font-semibold text-white">{company?.name}</p>
          {company?.bizNo && <p className="tnum">{company.bizNo}</p>}
        </div>
      </aside>

      {/* 모바일: 상단바 + 시트 메뉴 */}
      <header className="sticky top-0 z-30 flex h-14 items-center gap-2 bg-sign px-2 md:hidden">
        <Button
          variant="ghost"
          size="icon"
          className="text-white hover:bg-white/10 hover:text-white"
          aria-label="메뉴 열기"
          onClick={() => setMenuOpen(true)}
        >
          <IconMenu2 stroke={1.75} />
        </Button>
        <Wordmark />
        <Button
          variant="ghost"
          size="icon"
          className="ml-auto text-white hover:bg-white/10 hover:text-white"
          aria-label="검색"
          onClick={() => setPaletteOpen(true)}
        >
          <IconSearch stroke={1.75} />
        </Button>
      </header>
      <Sheet open={menuOpen} onOpenChange={setMenuOpen}>
        <SheetContent
          side="left"
          className="w-[280px] border-none bg-sign p-0 pt-5 text-white [&>button:last-child]:text-white [&>button:last-child]:opacity-90"
          onOpenAutoFocus={(e) => e.preventDefault()}
        >
          <SheetTitle className="sr-only">메뉴</SheetTitle>
          <SheetDescription className="sr-only">이동할 화면을 고르세요</SheetDescription>
          <Wordmark className="mb-6 px-6" />
          <RailNav onNavigate={() => setMenuOpen(false)} />
          <div className="mt-auto px-6 pb-6 text-xs text-white/80">
            <p className="truncate font-semibold text-white">{company?.name}</p>
          </div>
        </SheetContent>
      </Sheet>

      <div className="flex min-w-0 flex-col">
        {/* 데스크톱 상단: 회사명 · 기간 · ⌘K · 내 계정 */}
        <div className="sticky top-0 z-20 hidden h-16 items-center gap-4 border-b border-line bg-paper/95 px-8 py-3 backdrop-blur-sm md:flex">
          <p className="truncate font-semibold">{company?.name}</p>
          {showMonth && <MonthSwitcher />}
          <button
            type="button"
            onClick={() => setPaletteOpen(true)}
            className="ml-auto flex h-9 w-64 items-center gap-2 rounded-md border border-line bg-surface px-3 text-sm text-road transition-colors hover:border-input"
          >
            <IconSearch className="size-4" stroke={1.75} aria-hidden />
            <span>찾기·바로 가기</span>
            <kbd className="ml-auto rounded border border-line bg-paper px-1.5 text-xs text-road">{isMac ? "⌘" : "Ctrl"} K</kbd>
          </button>
          <AccountMenu />
        </div>

        <main id="main" className="mx-auto w-full max-w-[1200px] flex-1 px-4 pb-24 pt-6 md:px-8 md:pt-8">
          <Outlet />
        </main>
      </div>

      <CommandPalette open={paletteOpen} onOpenChange={setPaletteOpen} />
    </div>
  );
}
