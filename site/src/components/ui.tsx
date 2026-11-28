import { useId, useState, type ReactNode } from 'react';

const intFmt = new Intl.NumberFormat('ko-KR', { maximumFractionDigits: 0 });

/** "1234567.5" → "1,234,567.5". 소수점 입력 중("12.")도 유지한다. */
export function formatTyping(raw: string, allowDecimal: boolean): string {
  let s = raw.replace(/[^\d.]/g, '');
  if (!allowDecimal) s = s.replace(/\./g, '');
  const firstDot = s.indexOf('.');
  if (firstDot !== -1) s = s.slice(0, firstDot + 1) + s.slice(firstDot + 1).replace(/\./g, '');
  if (s === '') return '';
  const [intPart, decPart] = s.split('.');
  const intShown = intPart === '' ? '0' : intFmt.format(Number(intPart));
  return decPart !== undefined ? `${intShown}.${decPart.slice(0, 2)}` : intShown;
}

export function toNumber(shown: string): number | null {
  const s = shown.replace(/,/g, '');
  if (s === '' || s === '.') return null;
  const n = Number(s);
  return Number.isFinite(n) ? n : null;
}

interface FieldProps {
  label: string;
  hint?: ReactNode;
  error?: string | null;
  children: (ids: { inputId: string; describedBy: string | undefined }) => ReactNode;
}

export function Field({ label, hint, error, children }: FieldProps) {
  const id = useId();
  const inputId = `${id}-input`;
  const hintId = hint ? `${id}-hint` : undefined;
  const errId = error ? `${id}-err` : undefined;
  const describedBy = [hintId, errId].filter(Boolean).join(' ') || undefined;
  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={inputId} className="text-[0.9375rem] font-semibold">
        {label}
      </label>
      {children({ inputId, describedBy })}
      {hint && (
        <p id={hintId} className="text-sm leading-relaxed text-road">
          {hint}
        </p>
      )}
      {error && (
        <p id={errId} className="text-sm font-semibold text-stop" role="alert">
          {error}
        </p>
      )}
    </div>
  );
}

interface NumberFieldProps {
  label: string;
  value: string;
  onChange: (shown: string) => void;
  unit: string;
  placeholder?: string;
  hint?: ReactNode;
  error?: string | null;
  decimal?: boolean;
}

export function NumberField({ label, value, onChange, unit, placeholder, hint, error, decimal = false }: NumberFieldProps) {
  return (
    <Field label={label} hint={hint} error={error}>
      {({ inputId, describedBy }) => (
        <div className="relative">
          <input
            id={inputId}
            className="field tnum pr-14 text-right text-[1.0625rem]"
            inputMode={decimal ? 'decimal' : 'numeric'}
            autoComplete="off"
            placeholder={placeholder}
            value={value}
            aria-describedby={describedBy}
            aria-invalid={error ? true : undefined}
            onChange={(e) => onChange(formatTyping(e.target.value, decimal))}
          />
          <span className="pointer-events-none absolute inset-y-0 right-3.5 flex items-center text-sm font-semibold text-road">
            {unit}
          </span>
        </div>
      )}
    </Field>
  );
}

interface SegmentedProps<T extends string> {
  legend: string;
  value: T;
  options: readonly { value: T; label: string; sub?: string }[];
  onChange: (v: T) => void;
}

export function Segmented<T extends string>({ legend, value, options, onChange }: SegmentedProps<T>) {
  const name = useId();
  return (
    <fieldset className="flex flex-col gap-1.5">
      <legend className="mb-1.5 text-[0.9375rem] font-semibold">{legend}</legend>
      <div className="grid gap-1 rounded-[12px] bg-[#ECEFEC] p-1" style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}>
        {options.map((o) => {
          const checked = o.value === value;
          return (
            <label
              key={o.value}
              className={`relative flex min-h-11 cursor-pointer flex-col items-center justify-center rounded-[9px] px-2 py-1.5 text-center text-sm font-semibold transition-colors duration-150 has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-offset-2 has-[:focus-visible]:outline-sign ${
                checked ? 'bg-surface text-sign-deep shadow-[0_1px_2px_rgba(30,35,40,0.12)] ring-1 ring-sign/40' : 'text-road hover:text-asphalt'
              }`}
            >
              <input type="radio" className="sr-only" name={name} value={o.value} checked={checked} onChange={() => onChange(o.value)} />
              <span>{o.label}</span>
              {o.sub && <span className="text-xs font-normal">{o.sub}</span>}
            </label>
          );
        })}
      </div>
    </fieldset>
  );
}

/** 주행거리계처럼 자리마다 숫자가 굴러가는 표시. 화면 낭독기에는 완성된 문자열만 읽힌다. */
export function Odometer({ value, unit = '원', className = '' }: { value: number | null; unit?: string; className?: string }) {
  if (value === null || !Number.isFinite(value)) {
    return (
      <span className={`odo ${className}`} aria-label="아직 계산할 값이 없습니다">
        <span className="odo-blank" aria-hidden="true">
          —
        </span>
        <span className="odo-unit" aria-hidden="true">
          {unit}
        </span>
      </span>
    );
  }
  const text = intFmt.format(Math.round(value));
  const chars = [...text];
  // 자릿수가 많으면(10억 원 이상) 패널 밖으로 넘치지 않게 글자를 줄인다.
  const scale = chars.length > 11 ? 11 / chars.length : 1;
  return (
    <span className={`inline-block ${className}`} role="img" aria-label={`${text}${unit}`}>
     <span className="odo" style={scale < 1 ? { fontSize: `${scale.toFixed(3)}em` } : undefined}>
      {chars.map((ch, i) => {
        const key = chars.length - i; // 오른쪽 자리부터 같은 key → 자릿수가 늘어도 굴러감
        if (!/\d/.test(ch))
          return (
            <span key={`s${key}`} className="odo-sep" aria-hidden="true">
              {ch}
            </span>
          );
        const d = Number(ch);
        return (
          <span key={`d${key}`} className="odo-cell" aria-hidden="true">
            <span className="odo-strip" style={{ transform: `translateY(${-d * 10}%)` }}>
              {Array.from({ length: 10 }, (_, n) => (
                <span key={n}>{n}</span>
              ))}
            </span>
          </span>
        );
      })}
      <span className="odo-unit" aria-hidden="true">
        {unit}
      </span>
     </span>
    </span>
  );
}

export function useNumberInput(initial = '') {
  return useState(initial);
}

export function Check({ checked, onChange, children }: { checked: boolean; onChange: (v: boolean) => void; children: ReactNode }) {
  return (
    <label className="flex min-h-11 cursor-pointer items-start gap-3 rounded-[10px] px-1 py-2 hover:bg-tint/60">
      <input type="checkbox" className="mt-[3px] h-5 w-5 shrink-0" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      <span className="text-[0.9375rem] leading-relaxed">{children}</span>
    </label>
  );
}
