import { useAuth } from "@/app/auth";
import { Button } from "@/components/ui/button";

export function NotAdminPage() {
  const { signOut } = useAuth();
  return (
    <div className="grid min-h-dvh place-items-center p-6">
      <div className="max-w-sm text-center">
        <h1 className="text-xl font-bold">관리자 계정이 아닙니다</h1>
        <p className="mt-2 text-road">운전자는 휴대폰 앱에서 운행을 기록하고 확인합니다.</p>
        <Button className="mt-6" variant="outline" onClick={signOut}>
          다른 계정으로 로그인
        </Button>
      </div>
    </div>
  );
}
