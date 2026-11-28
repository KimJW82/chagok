import { useEffect, useRef, useState } from "react";
import { useSearchParams } from "react-router";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { IconCopy, IconLoader2, IconPencil, IconTicket, IconUserPlus, IconUsers } from "@tabler/icons-react";
import { api } from "@/lib/api";
import type { Invite, User } from "@/lib/types";
import { fmtYmdDot, relTime } from "@/lib/format";
import { useUsers } from "@/lib/queries";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { PageHeader } from "@/components/PageHeader";
import { EmptyState, ErrorState, RowsSkeleton } from "@/components/states";
import { Field } from "@/components/form";
import { APP_NAME } from "@/config";
import { cn } from "@/lib/utils";

async function copy(text: string, what: string) {
  try {
    await navigator.clipboard.writeText(text);
    toast.success(`${what}을(를) 복사했습니다.`);
  } catch {
    toast.error("복사하지 못했습니다. 직접 선택해서 복사하세요.");
  }
}

function InvitePanel({ invite }: { invite: Invite }) {
  const message = `[${APP_NAME}] 업무용 차량 운행기록 앱 초대입니다. 앱을 설치하고 초대 코드 ${invite.code}를 입력하세요. ${invite.url}`;
  return (
    <div className="rounded-xl border border-sign/30 bg-tint p-5">
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <div>
          <p className="text-sm text-secondary-foreground">초대 코드</p>
          <p className="tnum text-3xl font-bold tracking-[0.18em] text-sign">{invite.code}</p>
        </div>
        <div className="min-w-0 flex-1">
          <p className="text-sm text-secondary-foreground">초대 링크</p>
          <p className="truncate font-semibold">{invite.url}</p>
          <p className="tnum text-xs text-secondary-foreground">
            {fmtYmdDot(invite.expiresAt)}까지 쓸 수 있습니다. 여러 명이 같이 써도 됩니다.
          </p>
        </div>
      </div>
      <div className="mt-4 flex flex-wrap gap-2">
        <Button variant="outline" className="bg-surface" onClick={() => copy(invite.code, "초대 코드")}>
          <IconCopy stroke={1.75} />
          코드 복사
        </Button>
        <Button variant="outline" className="bg-surface" onClick={() => copy(message, "보낼 문자")}>
          <IconCopy stroke={1.75} />
          보낼 문자 복사
        </Button>
      </div>
    </div>
  );
}

function EditUserDialog({ user, onOpenChange }: { user: User | null; onOpenChange: (o: boolean) => void }) {
  const qc = useQueryClient();
  const [department, setDepartment] = useState("");
  const [title, setTitle] = useState("");
  useEffect(() => {
    setDepartment(user?.department ?? "");
    setTitle(user?.title ?? "");
  }, [user]);
  const save = useMutation({
    mutationFn: () => api.updateUser(user!.id, { department: department.trim(), title: title.trim() }),
    onSuccess: () => {
      toast.success("저장했습니다.");
      void qc.invalidateQueries({ queryKey: ["users"] });
      onOpenChange(false);
    },
    onError: (e) => toast.error(e instanceof Error ? e.message : "저장하지 못했습니다."),
  });
  return (
    <Dialog open={!!user} onOpenChange={onOpenChange}>
      <DialogContent className="rounded-xl sm:max-w-[420px]">
        <DialogHeader>
          <DialogTitle>{user?.name} 정보</DialogTitle>
          <DialogDescription>부서와 성명은 운행기록부 ④사용자 칸에 들어갑니다.</DialogDescription>
        </DialogHeader>
        <form
          id="user-form"
          className="flex flex-col gap-4"
          onSubmit={(e) => {
            e.preventDefault();
            save.mutate();
          }}
        >
          <Field id="u-dept" label="부서">
            <Input id="u-dept" value={department} maxLength={50} onChange={(e) => setDepartment(e.target.value)} />
          </Field>
          <Field id="u-title" label="직책">
            <Input id="u-title" value={title} maxLength={50} onChange={(e) => setTitle(e.target.value)} />
          </Field>
        </form>
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>
            취소
          </Button>
          <Button type="submit" form="user-form" disabled={save.isPending}>
            {save.isPending && <IconLoader2 className="animate-spin" stroke={1.75} />}
            저장
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

export function DriversPage() {
  const users = useUsers();
  const invites = useQuery({ queryKey: ["invites"], queryFn: api.invites });
  const qc = useQueryClient();
  const [sp, setSp] = useSearchParams();
  const [fresh, setFresh] = useState<Invite | null>(null);
  const [editing, setEditing] = useState<User | null>(null);

  const create = useMutation({
    mutationFn: () => api.createInvite(14),
    onSuccess: (inv) => {
      setFresh(inv);
      toast.success("초대 코드를 만들었습니다.");
      void qc.invalidateQueries({ queryKey: ["invites"] });
    },
    onError: (e) => toast.error(e instanceof Error ? e.message : "만들지 못했습니다."),
  });
  const revoke = useMutation({
    mutationFn: (code: string) => api.revokeInvite(code),
    onSuccess: (_r, code) => {
      toast.success(`${code} 코드를 더 쓸 수 없게 했습니다.`);
      if (fresh?.code === code) setFresh(null);
      void qc.invalidateQueries({ queryKey: ["invites"] });
    },
  });
  const toggle = useMutation({
    mutationFn: (u: User) => api.updateUser(u.id, { active: !u.active }),
    onSuccess: (u) => {
      toast.success(u.active ? `${u.name} 님을 다시 쓸 수 있게 했습니다.` : `${u.name} 님의 앱 사용을 중지했습니다.`);
      void qc.invalidateQueries({ queryKey: ["users"] });
    },
    onError: (e) => toast.error(e instanceof Error ? e.message : "바꾸지 못했습니다."),
  });

  const autoInvited = useRef(false);
  useEffect(() => {
    if (sp.get("invite") && !autoInvited.current) {
      autoInvited.current = true;
      setSp({}, { replace: true });
      create.mutate();
    }
  }, [sp, setSp, create]);

  const drivers = (users.data ?? []).filter((u) => u.role === "driver");
  const admins = (users.data ?? []).filter((u) => u.role === "admin");
  const otherInvites = (invites.data ?? []).filter((i) => i.code !== fresh?.code);

  return (
    <div className="flex flex-col gap-10">
      <div>
        <PageHeader
          title="운전자"
          sub={users.data ? `운전자 ${drivers.filter((d) => d.active).length}명` : "\u00a0"}
          actions={
            <Button onClick={() => create.mutate()} disabled={create.isPending}>
              {create.isPending ? <IconLoader2 className="animate-spin" stroke={1.75} /> : <IconUserPlus stroke={1.75} />}
              초대 코드 만들기
            </Button>
          }
        />
        {fresh && <InvitePanel invite={fresh} />}
      </div>

      <section aria-labelledby="drivers-h">
        <h2 id="drivers-h" className="mb-3 text-lg font-bold">
          운전자 목록
        </h2>
        <div className="overflow-hidden rounded-xl border border-line bg-surface">
          {users.isLoading ? (
            <RowsSkeleton rows={3} />
          ) : users.isError ? (
            <div className="p-5">
              <ErrorState error={users.error} onRetry={() => users.refetch()} />
            </div>
          ) : drivers.length === 0 ? (
            <EmptyState
              icon={<IconUsers className="size-6" stroke={1.75} />}
              title="아직 운전자가 없습니다"
              body="초대 코드를 만들어 문자나 메신저로 보내세요. 운전자가 앱에서 코드를 넣으면 여기에 나타납니다."
              action={
                <Button onClick={() => create.mutate()} disabled={create.isPending}>
                  <IconUserPlus stroke={1.75} />
                  초대 코드 만들기
                </Button>
              }
            />
          ) : (
            <ul className="divide-y divide-line">
              <li className="hidden h-11 grid-cols-[1.2fr_1.6fr_1fr_1fr_140px_56px] items-center gap-4 px-5 text-sm font-semibold text-road md:grid">
                <span>이름</span>
                <span>이메일</span>
                <span>부서·직책</span>
                <span>마지막 동기화</span>
                <span>앱 사용</span>
                <span className="sr-only">고치기</span>
              </li>
              {drivers.map((u) => (
                <li
                  key={u.id}
                  className={cn(
                    "grid grid-cols-[1fr_auto] items-center gap-x-4 gap-y-0.5 px-5 py-3 md:h-14 md:grid-cols-[1.2fr_1.6fr_1fr_1fr_140px_56px] md:py-0",
                    !u.active && "bg-paper text-road",
                  )}
                >
                  <span className="font-semibold">{u.name}</span>
                  <span className="col-start-1 truncate text-sm text-road md:col-start-auto md:text-base">{u.email}</span>
                  <span className="col-start-1 text-sm md:col-start-auto md:text-base">
                    {[u.department, u.title].filter(Boolean).join(" ") || <span className="text-road">미입력</span>}
                  </span>
                  <span className="col-start-1 text-sm text-road md:col-start-auto">
                    <span className="md:hidden">동기화 </span>
                    {relTime(u.lastSyncAt)}
                  </span>
                  <span className="col-start-2 row-span-2 row-start-1 flex items-center gap-2 md:col-start-auto md:row-span-1 md:row-start-auto">
                    <Switch
                      id={`u-${u.id}`}
                      checked={u.active}
                      disabled={toggle.isPending}
                      onCheckedChange={() => toggle.mutate(u)}
                      aria-label={`${u.name} 앱 사용`}
                    />
                    <label htmlFor={`u-${u.id}`} className="text-sm text-road max-md:sr-only">
                      {u.active ? "사용 중" : "중지"}
                    </label>
                  </span>
                  <span className="col-start-2 row-start-3 md:col-start-auto md:row-start-auto">
                    <Button variant="ghost" size="icon-sm" aria-label={`${u.name} 정보 고치기`} onClick={() => setEditing(u)}>
                      <IconPencil stroke={1.75} />
                    </Button>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
        {admins.length > 0 && (
          <p className="mt-2 text-sm text-road">관리자: {admins.map((a) => `${a.name} (${a.email})`).join(", ")}</p>
        )}
      </section>

      <section aria-labelledby="invites-h">
        <h2 id="invites-h" className="mb-3 text-lg font-bold">
          쓸 수 있는 초대 코드
        </h2>
        <div className="overflow-hidden rounded-xl border border-line bg-surface">
          {invites.isLoading ? (
            <RowsSkeleton rows={2} />
          ) : invites.isError ? (
            <div className="p-5">
              <ErrorState error={invites.error} onRetry={() => invites.refetch()} />
            </div>
          ) : !invites.data?.length ? (
            <p className="flex items-center justify-center gap-2 py-8 text-sm text-road">
              <IconTicket className="size-5" stroke={1.75} aria-hidden />
              기간이 남은 초대 코드가 없습니다.
            </p>
          ) : (
            <ul className="divide-y divide-line">
              {[...(fresh ? invites.data.filter((i) => i.code === fresh.code) : []), ...otherInvites].map((i) => (
                <li key={i.code} className="flex flex-wrap items-center gap-x-4 gap-y-1 px-5 py-3">
                  <span className="tnum text-lg font-bold tracking-[0.12em]">{i.code}</span>
                  <span className="tnum text-sm text-road">
                    {fmtYmdDot(i.expiresAt)}까지, {i.uses ?? 0}명 가입
                  </span>
                  <span className="ml-auto flex gap-1">
                    <Button variant="ghost" size="sm" onClick={() => copy(i.url, "초대 링크")}>
                      링크 복사
                    </Button>
                    <Button
                      variant="ghost"
                      size="sm"
                      className="text-stop hover:text-stop"
                      disabled={revoke.isPending}
                      onClick={() => revoke.mutate(i.code)}
                    >
                      그만 쓰기
                    </Button>
                  </span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </section>

      <EditUserDialog user={editing} onOpenChange={(o) => !o && setEditing(null)} />
    </div>
  );
}
