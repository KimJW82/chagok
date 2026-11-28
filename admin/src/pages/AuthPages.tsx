import { useState, type FormEvent } from "react";
import { Link, useLocation } from "react-router";
import { IconLoader2 } from "@tabler/icons-react";
import { APP_NAME } from "@/config";
import { useAuth } from "@/app/auth";
import { api, ApiError } from "@/lib/api";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Field } from "@/components/form";

function AuthFrame({ title, children, footer }: { title: string; children: React.ReactNode; footer: React.ReactNode }) {
  return (
    <div className="grid min-h-dvh lg:grid-cols-[minmax(360px,5fr)_7fr]">
      <section className="relative hidden flex-col justify-between gap-12 overflow-hidden bg-sign p-12 text-white lg:flex">
        <div className="flex items-center gap-2.5">
          <svg viewBox="0 0 32 32" className="size-8" aria-hidden>
            <rect width="32" height="32" rx="8" fill="#fff" />
            <rect x="7" y="19" width="18" height="4" rx="1" fill="#F5B700" />
            <rect x="7" y="13" width="12" height="4" rx="1" fill="#0B6B4F" />
            <rect x="7" y="7" width="7" height="4" rx="1" fill="#0B6B4F" />
          </svg>
          <span className="text-2xl font-bold tracking-tight">{APP_NAME}</span>
        </div>
        <div className="max-w-[28rem]">
          <p className="text-3xl font-bold leading-snug">운행기록은 휴대폰이 쌓고, 운행기록부는 여기서 만듭니다.</p>
          <p className="mt-4 text-base text-white/85">
            빠진 기록과 이상한 계기판 값을 먼저 찾아 드립니다. 월말에는 처리할 것만 보면 됩니다.
          </p>
        </div>
      </section>
      <section className="flex flex-col items-center justify-center px-5 py-12">
        <div className="w-full max-w-[400px]">
          <div className="mb-8 flex items-center gap-2 lg:hidden">
            <svg viewBox="0 0 32 32" className="size-8" aria-hidden>
              <rect width="32" height="32" rx="8" fill="#0B6B4F" />
              <rect x="7" y="19" width="18" height="4" rx="1" fill="#F5B700" />
              <rect x="7" y="13" width="12" height="4" rx="1" fill="#fff" />
              <rect x="7" y="7" width="7" height="4" rx="1" fill="#fff" />
            </svg>
            <span className="text-xl font-bold text-sign">{APP_NAME}</span>
          </div>
          <h1 className="text-2xl font-bold">{title}</h1>
          <div className="mt-6">{children}</div>
          <div className="mt-6 text-sm text-road">{footer}</div>
        </div>
      </section>
    </div>
  );
}

export function LoginPage() {
  const { signIn } = useAuth();
  const loc = useLocation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!email.trim() || !password) {
      setError("이메일과 비밀번호를 입력하세요.");
      return;
    }
    setBusy(true);
    try {
      const s = await api.login(email.trim(), password);
      if (s.user.role !== "admin") {
        setError("운전자 계정입니다. 운전자는 휴대폰 앱에서 로그인하세요.");
        return;
      }
      signIn(s, (loc.state as { from?: string } | null)?.from ?? "/");
    } catch (err) {
      setError(err instanceof ApiError ? err.message : "로그인하지 못했습니다.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthFrame
      title="관리자 로그인"
      footer={
        <>
          처음이신가요?{" "}
          <Link to="/signup" className="font-semibold text-sign underline">
            회사 계정 만들기
          </Link>
        </>
      }
    >
      <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
        <Field id="email" label="이메일">
          <Input
            id="email"
            type="email"
            autoComplete="username"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            className="h-11"
          />
        </Field>
        <Field id="password" label="비밀번호">
          <Input
            id="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            className="h-11"
          />
        </Field>
        {error && (
          <p role="alert" className="rounded-md bg-[#FBE9E7] px-3 py-2 text-sm text-[#A3271F]">
            {error}
          </p>
        )}
        <Button type="submit" className="h-11 text-base" disabled={busy}>
          {busy && <IconLoader2 className="animate-spin" stroke={1.75} aria-hidden />}
          로그인
        </Button>
        <p className="text-xs text-road">비밀번호를 5번 틀리면 10분 동안 로그인할 수 없습니다.</p>
      </form>
    </AuthFrame>
  );
}

export function SignupPage() {
  const { signIn } = useAuth();
  const [f, setF] = useState({ companyName: "", bizNo: "", name: "", email: "", password: "" });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement>) => setF({ ...f, [k]: e.target.value });

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const errs: Record<string, string> = {};
    if (!f.companyName.trim()) errs.companyName = "회사 이름을 입력하세요.";
    if (f.bizNo && !/^\d{3}-?\d{2}-?\d{5}$/.test(f.bizNo.trim())) errs.bizNo = "숫자 10자리로 입력하세요. 예: 123-45-67890";
    if (!f.name.trim()) errs.name = "이름을 입력하세요.";
    if (!/^\S+@\S+\.\S+$/.test(f.email.trim())) errs.email = "이메일 형식을 확인하세요.";
    if (f.password.length < 8) errs.password = "8자 이상으로 정하세요.";
    setErrors(errs);
    setFormError(null);
    if (Object.keys(errs).length) return;
    setBusy(true);
    try {
      const s = await api.signup({
        companyName: f.companyName.trim(),
        bizNo: f.bizNo.trim() || undefined,
        name: f.name.trim(),
        email: f.email.trim(),
        password: f.password,
      });
      signIn(s, "/vehicles?new=1");
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : "가입하지 못했습니다.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthFrame
      title="회사 계정 만들기"
      footer={
        <>
          이미 계정이 있나요?{" "}
          <Link to="/login" className="font-semibold text-sign underline">
            로그인
          </Link>
        </>
      }
    >
      <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
        <Field
          id="companyName"
          label="회사 이름"
          error={errors.companyName}
          hint="운행기록부 머리에 법인명(상호)으로 들어갑니다."
        >
          <Input
            id="companyName"
            value={f.companyName}
            onChange={set("companyName")}
            className="h-11"
            aria-invalid={!!errors.companyName}
          />
        </Field>
        <Field id="bizNo" label="사업자등록번호 (나중에 입력해도 됩니다)" error={errors.bizNo}>
          <Input
            id="bizNo"
            inputMode="numeric"
            placeholder="123-45-67890"
            value={f.bizNo}
            onChange={set("bizNo")}
            className="tnum h-11"
            aria-invalid={!!errors.bizNo}
          />
        </Field>
        <Field id="name" label="내 이름" error={errors.name}>
          <Input
            id="name"
            autoComplete="name"
            value={f.name}
            onChange={set("name")}
            className="h-11"
            aria-invalid={!!errors.name}
          />
        </Field>
        <Field id="email" label="이메일" error={errors.email}>
          <Input
            id="email"
            type="email"
            autoComplete="username"
            value={f.email}
            onChange={set("email")}
            className="h-11"
            aria-invalid={!!errors.email}
          />
        </Field>
        <Field id="password" label="비밀번호" error={errors.password} hint="8자 이상">
          <Input
            id="password"
            type="password"
            autoComplete="new-password"
            value={f.password}
            onChange={set("password")}
            className="h-11"
            aria-invalid={!!errors.password}
          />
        </Field>
        {formError && (
          <p role="alert" className="rounded-md bg-[#FBE9E7] px-3 py-2 text-sm text-[#A3271F]">
            {formError}
          </p>
        )}
        <Button type="submit" className="h-11 text-base" disabled={busy}>
          {busy && <IconLoader2 className="animate-spin" stroke={1.75} aria-hidden />}
          계정 만들기
        </Button>
      </form>
    </AuthFrame>
  );
}
