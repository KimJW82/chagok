import { useSearchParams } from "react-router";
import { APP_NAME } from "@/config";

// 운전자가 초대 링크를 열었을 때 보는 안내 화면
export function JoinPage() {
  const [sp] = useSearchParams();
  const code = (sp.get("code") ?? "").toUpperCase();
  return (
    <div className="grid min-h-dvh place-items-center bg-paper px-5 py-12">
      <div className="w-full max-w-[420px] rounded-xl border border-line bg-surface p-8">
        <p className="text-xl font-bold text-sign">{APP_NAME}</p>
        <h1 className="mt-4 text-2xl font-bold">운전자 초대</h1>
        <p className="mt-2 text-road">휴대폰에 {APP_NAME} 운전자 앱을 설치하고 아래 초대 코드를 입력하세요.</p>
        {code ? (
          <p className="tnum mt-6 rounded-md bg-tint py-4 text-center text-3xl font-bold tracking-[0.2em] text-sign">{code}</p>
        ) : (
          <p className="mt-6 rounded-md bg-lane-tint p-4 text-sm text-on-lane">
            초대 코드가 없습니다. 관리자에게 받은 링크를 다시 열어 주세요.
          </p>
        )}
        <ul className="mt-6 space-y-2 text-sm text-road">
          <li>앱은 운행 시작 버튼을 누른 동안에만 위치를 기록합니다.</li>
          <li>관리자가 내 운행 경로를 열면 앱 알림함에 알려 드립니다.</li>
        </ul>
      </div>
    </div>
  );
}
