import type { Context } from "hono";
import type { z } from "zod";
import { ApiError } from "./errors";

const FIELD_NAMES: Record<string, string> = {
  email: "이메일",
  password: "비밀번호",
  name: "이름",
  companyName: "회사 이름",
  bizNo: "사업자등록번호",
  inviteCode: "초대 코드",
  deviceId: "기기 ID",
  plate: "차량 번호",
  model: "차종",
  ownership: "소유 구분",
  odometerKm: "계기판 거리",
  purpose: "운행 목적",
  ids: "운행 목록",
  trips: "운행 목록",
};

export async function parseBody<S extends z.ZodTypeAny>(c: Context, schema: S): Promise<z.infer<S>> {
  let raw: unknown;
  try {
    raw = await c.req.json();
  } catch {
    throw new ApiError(400, "INVALID_JSON", "요청 내용을 읽을 수 없습니다.");
  }
  const parsed = schema.safeParse(raw);
  if (!parsed.success) {
    const issue = parsed.error.issues[0];
    const key = String(issue?.path?.[issue.path.length - 1] ?? issue?.path?.[0] ?? "");
    const label = FIELD_NAMES[String(issue?.path?.[0] ?? "")] ?? FIELD_NAMES[key] ?? key;
    throw new ApiError(400, "VALIDATION", label ? `${label} 값을 확인하세요.` : "입력값을 확인하세요.");
  }
  return parsed.data;
}

export const isoString = (v: string) => !Number.isNaN(Date.parse(v));
