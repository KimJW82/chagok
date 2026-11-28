import { IconAlertTriangleFilled } from "@tabler/icons-react";
import { cn } from "@/lib/utils";
import { FLAG_HELP, FLAG_LABEL, PURPOSE_LABEL, issueFlags } from "@/lib/format";
import type { Flag, Purpose } from "@/lib/types";
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip";

const PURPOSE_STYLE: Record<Purpose, string> = {
  business: "bg-tint text-[#08543e] border-transparent",
  commute: "bg-[#E4F0F6] text-[#245E7A] border-transparent",
  personal: "bg-[#ECEFF2] text-[#4A5561] border-transparent",
  unset: "bg-surface text-asphalt border-lane border-[1.5px]",
};

export function PurposeChip({ purpose, className }: { purpose: Purpose; className?: string }) {
  return (
    <span
      className={cn(
        "inline-flex h-6 items-center whitespace-nowrap rounded-full border px-2.5 text-xs font-semibold",
        PURPOSE_STYLE[purpose],
        className,
      )}
    >
      {PURPOSE_LABEL[purpose]}
    </span>
  );
}

/** 번호판 모양: 흰 바탕, 굵은 숫자 */
export function PlateChip({ plate, className }: { plate: string; className?: string }) {
  return (
    <span
      className={cn(
        "tnum inline-flex h-7 items-center whitespace-nowrap rounded-md border-[1.5px] border-asphalt bg-surface px-2 text-sm font-bold tracking-tight text-asphalt",
        className,
      )}
    >
      {plate}
    </span>
  );
}

/** 확인 필요 표시: 노랑 경고 아이콘 */
export function FlagMark({ flags }: { flags: Flag[] }) {
  const issues = issueFlags(flags);
  if (!issues.length) return <span className="inline-block size-5" aria-hidden />;
  return (
    <Tooltip>
      <TooltipTrigger asChild>
        <span
          className="inline-grid size-5 place-items-center text-lane"
          aria-label={`확인 필요: ${issues.map((f) => FLAG_LABEL[f]).join(", ")}`}
          tabIndex={0}
        >
          <IconAlertTriangleFilled className="size-5 drop-shadow-[0_0_0.5px_#3A2E00]" aria-hidden />
        </span>
      </TooltipTrigger>
      <TooltipContent side="right" className="max-w-72">
        {issues.map((f) => (
          <p key={f}>
            <b>{FLAG_LABEL[f]}</b> {FLAG_HELP[f]}
          </p>
        ))}
      </TooltipContent>
    </Tooltip>
  );
}

export function FlagPill({ flag }: { flag: Flag }) {
  return (
    <span className="inline-flex h-6 items-center gap-1 whitespace-nowrap rounded-full bg-lane px-2.5 text-xs font-semibold text-on-lane">
      {FLAG_LABEL[flag]}
    </span>
  );
}
