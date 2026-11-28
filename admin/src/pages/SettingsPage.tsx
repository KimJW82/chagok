import { useEffect, useState, type FormEvent } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { IconLoader2, IconLogout } from "@tabler/icons-react";
import { useAuth } from "@/app/auth";
import { api } from "@/lib/api";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { PageHeader } from "@/components/PageHeader";
import { Field } from "@/components/form";

export function SettingsPage() {
  const { company, user, signOut } = useAuth();
  const qc = useQueryClient();
  const [name, setName] = useState("");
  const [bizNo, setBizNo] = useState("");
  const [fsm, setFsm] = useState("1");
  const [errors, setErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!company) return;
    setName(company.name);
    setBizNo(company.bizNo);
    setFsm(String(company.fiscalStartMonth));
  }, [company]);

  const save = useMutation({
    mutationFn: () => api.updateCompany({ name: name.trim(), bizNo: bizNo.trim(), fiscalStartMonth: Number(fsm) }),
    onSuccess: () => {
      toast.success("회사 정보를 저장했습니다.");
      void qc.invalidateQueries({ queryKey: ["me"] });
    },
    onError: (e) => toast.error(e instanceof Error ? e.message : "저장하지 못했습니다."),
  });

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const errs: Record<string, string> = {};
    if (!name.trim()) errs.name = "회사 이름을 입력하세요.";
    if (bizNo.trim() && !/^\d{3}-?\d{2}-?\d{5}$/.test(bizNo.trim())) errs.bizNo = "숫자 10자리로 입력하세요. 예: 123-45-67890";
    setErrors(errs);
    if (!Object.keys(errs).length) save.mutate();
  };

  const dirty = !!company && (name !== company.name || bizNo !== company.bizNo || fsm !== String(company.fiscalStartMonth));

  return (
    <div className="flex max-w-[640px] flex-col gap-10">
      <PageHeader title="설정" className="-mb-2" />

      <section aria-labelledby="company-h">
        <h2 id="company-h" className="mb-1 text-lg font-bold">
          회사 정보
        </h2>
        <p className="mb-4 text-sm text-road">국세청 운행기록부 머리(사업연도, 법인명, 사업자등록번호)에 들어갑니다.</p>
        <form onSubmit={submit} className="flex flex-col gap-4 rounded-xl border border-line bg-surface p-5" noValidate>
          <Field id="c-name" label="법인명(상호)" error={errors.name}>
            <Input id="c-name" value={name} onChange={(e) => setName(e.target.value)} aria-invalid={!!errors.name} />
          </Field>
          <Field id="c-biz" label="사업자등록번호" error={errors.bizNo}>
            <Input
              id="c-biz"
              className="tnum"
              inputMode="numeric"
              placeholder="123-45-67890"
              value={bizNo}
              onChange={(e) => setBizNo(e.target.value)}
              aria-invalid={!!errors.bizNo}
            />
          </Field>
          <Field id="c-fsm" label="사업연도 시작 월" hint="대부분 1월입니다. 정관에서 사업연도를 다르게 정했다면 바꾸세요.">
            <Select value={fsm} onValueChange={setFsm}>
              <SelectTrigger id="c-fsm" className="w-40">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {Array.from({ length: 12 }, (_, i) => (
                  <SelectItem key={i + 1} value={String(i + 1)}>
                    {i + 1}월
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </Field>
          <div>
            <Button type="submit" disabled={!dirty || save.isPending}>
              {save.isPending && <IconLoader2 className="animate-spin" stroke={1.75} />}
              저장
            </Button>
          </div>
        </form>
      </section>

      <section aria-labelledby="privacy-h">
        <h2 id="privacy-h" className="mb-3 text-lg font-bold">
          운전자 위치정보 보호
        </h2>
        <ul className="flex flex-col gap-2 rounded-xl border border-line bg-surface p-5 text-sm">
          <li>운행 경로를 열 때마다 그 운전자에게 앱 알림이 가고, 열람 기록이 6개월 이상 남습니다.</li>
          <li>관리 웹 접속 기록은 1년 이상 남습니다. 이 기록은 지울 수 없습니다.</li>
          <li>운전자는 앱에서 위치정보 동의를 철회할 수 있고, 철회하면 운행이 더 올라오지 않습니다.</li>
        </ul>
      </section>

      <section aria-labelledby="account-h">
        <h2 id="account-h" className="mb-3 text-lg font-bold">
          내 계정
        </h2>
        <div className="flex flex-wrap items-center gap-4 rounded-xl border border-line bg-surface p-5">
          <div className="min-w-0 flex-1">
            <p className="font-semibold">{user?.name}</p>
            <p className="truncate text-sm text-road">{user?.email}</p>
          </div>
          <Button variant="outline" onClick={signOut}>
            <IconLogout stroke={1.75} />
            로그아웃
          </Button>
        </div>
      </section>
    </div>
  );
}
