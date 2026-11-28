import type { ReactNode } from "react";

export function PageHeader({
  title,
  sub,
  actions,
  className = "mb-6",
}: {
  title: string;
  sub?: ReactNode;
  actions?: ReactNode;
  className?: string;
}) {
  return (
    <div className={`${className} flex flex-wrap items-end justify-between gap-3`}>
      <div className="min-w-0">
        <h1 className="text-2xl font-bold tracking-tight">{title}</h1>
        {sub && <p className="mt-1 text-sm text-road">{sub}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}
