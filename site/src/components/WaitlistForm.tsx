import { useId, useState, type FormEvent } from 'react';
import { IconCheck, IconLoader2 } from '@tabler/icons-react';

type Status = { kind: 'idle' } | { kind: 'sending' } | { kind: 'done'; email: string } | { kind: 'error'; message: string };

interface Props {
  endpoint: string;
  serviceName: string;
  source: string;
  policyVersion: string;
}

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

export default function WaitlistForm({ endpoint, serviceName, source, policyVersion }: Props) {
  const id = useId();
  const [email, setEmail] = useState('');
  const [privacy, setPrivacy] = useState(false);
  const [marketing, setMarketing] = useState(false);
  const [touched, setTouched] = useState(false);
  const [status, setStatus] = useState<Status>({ kind: 'idle' });

  const emailOk = EMAIL_RE.test(email.trim());
  const emailErr = touched && !emailOk ? '이메일 주소를 확인하세요. 예: name@company.com' : null;
  const consentErr = touched && (!privacy || !marketing) ? '두 가지 동의가 모두 필요합니다. 동의하지 않으면 알림을 보낼 수 없습니다.' : null;

  async function submit(e: FormEvent) {
    e.preventDefault();
    setTouched(true);
    if (!emailOk || !privacy || !marketing) return;
    setStatus({ kind: 'sending' });
    try {
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          email: email.trim(),
          consents: { privacy: true, marketing: true },
          consentedAt: new Date().toISOString(),
          policyVersion,
          source,
        }),
      });
      if (res.ok) {
        setStatus({ kind: 'done', email: email.trim() });
        return;
      }
      if (res.status === 409) {
        setStatus({ kind: 'done', email: email.trim() });
        return;
      }
      if (res.status === 400 || res.status === 422) {
        setStatus({ kind: 'error', message: '입력한 이메일을 서버가 받지 못했습니다. 주소를 다시 확인해 주세요.' });
        return;
      }
      throw new Error(String(res.status));
    } catch {
      setStatus({
        kind: 'error',
        message: '지금은 신청을 받을 수 없습니다. 신청 서버를 준비하고 있습니다. 입력한 내용은 저장되지 않았으니 나중에 다시 신청해 주세요.',
      });
    }
  }

  if (status.kind === 'done') {
    return (
      <div className="flex items-start gap-3 rounded-[12px] border border-sign/30 bg-tint px-4 py-4" role="status">
        <IconCheck className="mt-0.5 shrink-0 text-sign" size={22} stroke={1.75} aria-hidden="true" />
        <p className="leading-relaxed">
          신청했습니다. <strong className="font-semibold">{status.email}</strong>(으)로 {serviceName} 출시 소식을 보냅니다. 메일마다 수신거부 링크가 들어 있습니다.
        </p>
      </div>
    );
  }

  return (
    <form method="post" action={endpoint} onSubmit={submit} noValidate className="flex flex-col gap-4" aria-labelledby={`${id}-t`}>
      <h3 id={`${id}-t`} className="sr-only">
        출시 알림 신청
      </h3>
      <div className="flex flex-col gap-1.5">
        <label htmlFor={`${id}-email`} className="text-[0.9375rem] font-semibold">
          이메일
        </label>
        <div className="flex flex-col gap-2 sm:flex-row">
          <input
            id={`${id}-email`}
            name="email"
            type="email"
            autoComplete="email"
            inputMode="email"
            className="field sm:flex-1"
            placeholder="name@company.com"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            aria-invalid={emailErr ? true : undefined}
            aria-describedby={emailErr ? `${id}-email-err` : undefined}
          />
          <button type="submit" className="btn-primary sm:w-auto" disabled={status.kind === 'sending'}>
            {status.kind === 'sending' && <IconLoader2 className="animate-spin" size={18} stroke={1.75} aria-hidden="true" />}
            {status.kind === 'sending' ? '보내는 중' : '출시 알림 받기'}
          </button>
        </div>
        {emailErr && (
          <p id={`${id}-email-err`} className="text-sm font-semibold text-stop">
            {emailErr}
          </p>
        )}
      </div>

      <fieldset className="flex flex-col gap-2">
        <legend className="sr-only">동의</legend>
        <label className="flex cursor-pointer items-start gap-3">
          <input type="checkbox" className="mt-[3px] h-5 w-5 shrink-0" name="consentPrivacy" value="yes" checked={privacy} onChange={(e) => setPrivacy(e.target.checked)} required />
          <span className="text-[0.9375rem] leading-relaxed">
            <strong className="font-semibold">[필수] 개인정보 수집·이용에 동의합니다.</strong>
            <span className="mt-1 block text-sm text-road">
              수집 항목은 이메일 주소와 동의 일시이고, {serviceName} 출시 알림과 서비스 소식 메일을 보내는 데만 씁니다. 동의를 철회하면 바로 지우고, 철회하지 않아도 출시 알림을 보낸 날부터 1년이 지나면 지웁니다. 동의하지 않을 수 있으며, 그러면 알림을 받을 수 없습니다.{' '}
              <a href="/privacy" className="font-semibold text-sign underline">
                처리방침 보기
              </a>
            </span>
          </span>
        </label>
        <label className="flex cursor-pointer items-start gap-3">
          <input type="checkbox" className="mt-[3px] h-5 w-5 shrink-0" name="consentMarketing" value="yes" checked={marketing} onChange={(e) => setMarketing(e.target.checked)} required />
          <span className="text-[0.9375rem] leading-relaxed">
            <strong className="font-semibold">[필수] 출시 알림 등 광고성 정보를 이메일로 받는 데 동의합니다.</strong>
            <span className="mt-1 block text-sm text-road">언제든 메일의 수신거부 링크로 철회할 수 있습니다.</span>
          </span>
        </label>
        {consentErr && <p className="text-sm font-semibold text-stop">{consentErr}</p>}
      </fieldset>

      {status.kind === 'error' && (
        <p role="alert" className="rounded-[10px] border border-stop/40 bg-[#fbeceb] px-4 py-3 text-sm leading-relaxed text-[#8f241c]">
          {status.message}
        </p>
      )}
    </form>
  );
}
