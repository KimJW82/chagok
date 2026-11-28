import type { ReactNode } from 'react';

/** 계기판 패널: 결과는 아스팔트 바탕 위 큰 숫자, 아래에 계산 근거 한 줄 */
export function ResultPanel({ title, children, basis }: { title: string; children: ReactNode; basis?: ReactNode }) {
  return (
    <section aria-live="polite" aria-label={title} className="on-dark rounded-[16px] bg-asphalt p-5 text-night-text md:p-6">
      <h2 className="text-sm font-semibold text-night-sub">{title}</h2>
      <div className="mt-3">{children}</div>
      {basis && <div className="mt-5 border-t border-asphalt-line pt-4 text-sm leading-relaxed text-night-sub">{basis}</div>}
    </section>
  );
}

export function Row({ label, value, strong = false }: { label: ReactNode; value: ReactNode; strong?: boolean }) {
  return (
    <div className="flex items-baseline justify-between gap-4 py-1.5">
      <dt className="text-sm text-night-sub">{label}</dt>
      <dd className={`tnum text-right ${strong ? 'text-base font-semibold text-white' : 'text-[0.9375rem] text-night-text'}`}>{value}</dd>
    </div>
  );
}

export function Notice({ tone = 'check', children }: { tone?: 'check' | 'info'; children: ReactNode }) {
  if (tone === 'check')
    return (
      <div className="flex items-start gap-2.5 rounded-[10px] bg-lane px-3.5 py-3 text-sm leading-relaxed text-on-lane">
        <svg className="mt-0.5 h-5 w-5 shrink-0" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M12 9v4" />
          <path d="M10.363 3.591l-8.106 13.534a1.914 1.914 0 0 0 1.636 2.871h16.214a1.914 1.914 0 0 0 1.636 -2.87l-8.106 -13.536a1.914 1.914 0 0 0 -3.274 0z" />
          <path d="M12 16h.01" />
        </svg>
        <div>{children}</div>
      </div>
    );
  return <div className="rounded-[10px] bg-asphalt-2 px-3.5 py-3 text-sm leading-relaxed text-night-text">{children}</div>;
}

export const lawLink = (href: string, text: string) => (
  <a href={href} target="_blank" rel="noopener" className="font-semibold text-night-green underline">
    {text}
  </a>
);
