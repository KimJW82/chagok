import { lazy, Suspense } from "react";
import { Navigate, Route, Routes, useLocation } from "react-router";
import { useAuth } from "@/app/auth";
import { AppShell } from "@/components/layout/AppShell";
import { FullPageLoading, ErrorState } from "@/components/states";
import { LoginPage, SignupPage } from "@/pages/AuthPages";
import { JoinPage } from "@/pages/JoinPage";
import { ClosePage } from "@/pages/ClosePage";
import { TripsPage } from "@/pages/TripsPage";
import { VehiclesPage } from "@/pages/VehiclesPage";
import { DriversPage } from "@/pages/DriversPage";
import { SettingsPage } from "@/pages/SettingsPage";
import { NotAdminPage } from "@/pages/NotAdminPage";
import { RowsSkeleton } from "@/components/states";

// 엑셀(SheetJS)은 무거워서 이 화면을 열 때만 불러옵니다.
const ExportPage = lazy(() => import("@/pages/ExportPage").then((m) => ({ default: m.ExportPage })));

function RequireAdmin({ children }: { children: React.ReactNode }) {
  const auth = useAuth();
  const loc = useLocation();
  if (auth.status === "signedOut") return <Navigate to="/login" replace state={{ from: loc.pathname + loc.search }} />;
  if (auth.status === "loading") return <FullPageLoading />;
  if (auth.status === "error")
    return (
      <div className="grid min-h-dvh place-items-center p-6">
        <ErrorState error={auth.error} onRetry={auth.retry} />
      </div>
    );
  if (auth.user?.role !== "admin") return <NotAdminPage />;
  return <>{children}</>;
}

function GuestOnly({ children }: { children: React.ReactNode }) {
  const auth = useAuth();
  if (auth.status === "signedIn") return <Navigate to={auth.redirectTo} replace />;
  return <>{children}</>;
}

export function AppRoutes() {
  return (
    <Routes>
      <Route
        path="/login"
        element={
          <GuestOnly>
            <LoginPage />
          </GuestOnly>
        }
      />
      <Route
        path="/signup"
        element={
          <GuestOnly>
            <SignupPage />
          </GuestOnly>
        }
      />
      <Route path="/join" element={<JoinPage />} />
      <Route
        element={
          <RequireAdmin>
            <AppShell />
          </RequireAdmin>
        }
      >
        <Route index element={<ClosePage />} />
        <Route path="trips" element={<TripsPage />} />
        <Route path="vehicles" element={<VehiclesPage />} />
        <Route path="drivers" element={<DriversPage />} />
        <Route
          path="export"
          element={
            <Suspense fallback={<RowsSkeleton rows={6} />}>
              <ExportPage />
            </Suspense>
          }
        />
        <Route path="settings" element={<SettingsPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
