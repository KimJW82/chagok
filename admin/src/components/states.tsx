import type { ReactNode } from "react";
import { IconAlertTriangle, IconLoader2 } from "@tabler/icons-react";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { APP_NAME } from "@/config";

export function FullPageLoading() {
  return (
    <div className="grid min-h-dvh place-items-center" role="status" aria-live="polite">
      <div className="flex items-center gap-2 text-road">
        <IconLoader2 className="size-5 animate-spin" stroke={1.75} aria-hidden />
        <span>{APP_NAME}을 여는 중입니다</span>
      </div>
    </div>
  );
}

export function ErrorState({
  error,
  onRetry,
  title = "불러오지 못했습니다",
}: {
  error: unknown;
  onRetry?: () => void;
  title?: string;
}) {
  const message = error instanceof Error ? error.message : "알 수 없는 문제가 생겼습니다.";
  return (
    <div role="alert" className="flex flex-col items-start gap-3 rounded-xl border border-stop/30 bg-surface p-5">
      <div className="flex items-center gap-2 font-semibold text-stop">
        <IconAlertTriangle className="size-5" stroke={1.75} aria-hidden />
        {title}
      </div>
      <p className="text-sm text-road">{message}</p>
      {onRetry && (
        <Button variant="outline" size="sm" onClick={onRetry}>
          다시 불러오기
        </Button>
      )}
    </div>
  );
}

export function EmptyState({ icon, title, body, action }: { icon: ReactNode; title: string; body?: string; action?: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-3 px-6 py-14 text-center">
      <div className="grid size-12 place-items-center rounded-full bg-tint text-sign">{icon}</div>
      <p className="text-base font-semibold">{title}</p>
      {body && <p className="max-w-[44ch] text-sm text-road">{body}</p>}
      {action && <div className="mt-1">{action}</div>}
    </div>
  );
}

export function RowsSkeleton({ rows = 6 }: { rows?: number }) {
  return (
    <div className="divide-y divide-line" role="status" aria-label="불러오는 중">
      {Array.from({ length: rows }, (_, i) => (
        <div key={i} className="flex h-11 items-center gap-4 px-4">
          <Skeleton className="h-4 w-24" />
          <Skeleton className="h-4 w-16" />
          <Skeleton className="h-4 flex-1" />
          <Skeleton className="h-4 w-14" />
        </div>
      ))}
    </div>
  );
}
