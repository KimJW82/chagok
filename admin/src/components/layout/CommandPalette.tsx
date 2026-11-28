import { useNavigate } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { IconCar, IconFileSpreadsheet, IconLogout, IconPlus, IconUser, IconUserPlus } from "@tabler/icons-react";
import {
  CommandDialog,
  CommandEmpty,
  CommandGroup,
  CommandInput,
  CommandItem,
  CommandList,
  CommandSeparator,
} from "@/components/ui/command";
import { api } from "@/lib/api";
import { useAuth } from "@/app/auth";
import { NAV } from "./nav";

export function CommandPalette({ open, onOpenChange }: { open: boolean; onOpenChange: (o: boolean) => void }) {
  const navigate = useNavigate();
  const { signOut } = useAuth();
  const vehicles = useQuery({ queryKey: ["vehicles"], queryFn: api.vehicles, enabled: open });
  const users = useQuery({ queryKey: ["users"], queryFn: api.users, enabled: open });

  const go = (to: string) => {
    onOpenChange(false);
    navigate(to);
  };

  return (
    <CommandDialog open={open} onOpenChange={onOpenChange} title="찾기·바로 가기" description="화면, 차량, 운전자를 찾습니다">
      <CommandInput placeholder="화면, 차량 번호, 운전자 이름" />
      <CommandList>
        <CommandEmpty>찾는 항목이 없습니다.</CommandEmpty>
        <CommandGroup heading="화면">
          {NAV.map(({ to, label, icon: Icon }) => (
            <CommandItem key={to} value={`화면 ${label}`} onSelect={() => go(to)}>
              <Icon stroke={1.75} aria-hidden />
              {label}
            </CommandItem>
          ))}
        </CommandGroup>
        <CommandSeparator />
        <CommandGroup heading="바로 하기">
          <CommandItem value="운전자 초대 코드 만들기" onSelect={() => go("/drivers?invite=1")}>
            <IconUserPlus stroke={1.75} aria-hidden />
            운전자 초대 코드 만들기
          </CommandItem>
          <CommandItem value="차량 등록" onSelect={() => go("/vehicles?new=1")}>
            <IconPlus stroke={1.75} aria-hidden />
            차량 등록
          </CommandItem>
          <CommandItem value="국세청 운행기록부 엑셀 받기" onSelect={() => go("/export")}>
            <IconFileSpreadsheet stroke={1.75} aria-hidden />
            국세청 운행기록부 엑셀 받기
          </CommandItem>
          <CommandItem
            value="로그아웃"
            onSelect={() => {
              onOpenChange(false);
              signOut();
            }}
          >
            <IconLogout stroke={1.75} aria-hidden />
            로그아웃
          </CommandItem>
        </CommandGroup>
        {!!vehicles.data?.length && (
          <CommandGroup heading="차량 운행 보기">
            {vehicles.data.map((v) => (
              <CommandItem key={v.id} value={`차량 ${v.plate} ${v.model}`} onSelect={() => go(`/trips?vehicleId=${v.id}`)}>
                <IconCar stroke={1.75} aria-hidden />
                <span className="tnum font-semibold">{v.plate}</span>
                <span className="text-road">{v.model}</span>
              </CommandItem>
            ))}
          </CommandGroup>
        )}
        {!!users.data?.length && (
          <CommandGroup heading="운전자 운행 보기">
            {users.data
              .filter((u) => u.role === "driver")
              .map((u) => (
                <CommandItem key={u.id} value={`운전자 ${u.name} ${u.department}`} onSelect={() => go(`/trips?driverId=${u.id}`)}>
                  <IconUser stroke={1.75} aria-hidden />
                  {u.name}
                  <span className="text-road">{u.department}</span>
                </CommandItem>
              ))}
          </CommandGroup>
        )}
      </CommandList>
    </CommandDialog>
  );
}
