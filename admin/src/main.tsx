import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { Toaster } from "sonner";
import { TooltipProvider } from "@/components/ui/tooltip";
import { APP_NAME } from "@/config";
import { AuthProvider } from "@/app/auth";
import { MonthProvider } from "@/app/month";
import { AppRoutes } from "@/app/routes";
import { ApiError } from "@/lib/api";
import "./index.css";

document.title = `${APP_NAME} 관리`;

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      retry: (count, err) => !(err instanceof ApiError && err.status >= 400 && err.status < 500) && count < 2,
    },
  },
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <TooltipProvider delayDuration={200}>
          <AuthProvider>
            <MonthProvider>
              <AppRoutes />
            </MonthProvider>
          </AuthProvider>
        </TooltipProvider>
      </BrowserRouter>
      <Toaster
        position="bottom-center"
        toastOptions={{
          classNames: {
            toast: "!rounded-xl !border-line !bg-surface !text-asphalt !font-sans !shadow-lg",
            description: "!text-road",
          },
        }}
      />
    </QueryClientProvider>
  </StrictMode>,
);
