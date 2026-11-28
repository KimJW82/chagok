# 차곡 API 계약 v1 (R1)

서버: Cloudflare Worker (Hono). 기본 경로 `/api`. JSON, UTF-8. 시각은 모두 ISO 8601 UTC 문자열(`2026-12-01T00:12:00.000Z`), 거리는 **미터 정수**, 계기판은 **km 소수 1자리(number)**.
인증: `Authorization: Bearer <token>` (HS256 JWT, payload `{sub:userId, cid:companyId, role}`; 운전자 토큰은 만료 없음·기기에 묶임, 관리자 토큰 30일). 비밀번호는 PBKDF2-SHA256(WebCrypto, 10만 회) 해시.
오류: `{ "error": { "code": "STRING_CODE", "message": "한국어 설명" } }` + 적절한 HTTP 상태.
모든 조회는 토큰의 companyId로 범위를 제한합니다(회사 간 데이터 분리).

## 인증·회사
| 메서드 | 경로 | 권한 | 요청 → 응답 |
|---|---|---|---|
| POST | /api/auth/signup | 없음 | `{companyName, bizNo?, name, email, password}` → `{token, user, company}` (관리자 생성) |
| POST | /api/auth/login | 없음 | `{email, password}` → `{token, user, company}` · 5회 실패 시 10분 잠금 |
| POST | /api/auth/join | 없음 | `{inviteCode, name, email, password, deviceId}` → `{token, user, company}` (운전자 생성) |
| POST | /api/auth/device-login | 없음 | `{email, password, deviceId}` → 운전자 재로그인. 다른 deviceId면 이전 기기 토큰 무효화 |
| GET | /api/me | 로그인 | → `{user, company, vehicles: Vehicle[] (운전 가능 차량)}` |
| POST | /api/invites | admin | `{expiresInDays?: 14}` → `{code (6자리 영숫자 대문자), url, expiresAt}` |

## 차량·사용자
| GET | /api/vehicles | 로그인 | → `Vehicle[]` |
| POST | /api/vehicles | admin | `{plate, model, ownership: "corporate"|"personal", odometerKm}` → `Vehicle` |
| PATCH | /api/vehicles/:id | admin | 일부 필드 → `Vehicle` |
| GET | /api/users | admin | → `User[]` |
| PATCH | /api/users/:id | admin | `{department?, title?, active?}` → `User` |

`Vehicle = {id, plate, model, ownership, odometerKm, active, createdAt}`
`User = {id, name, email, role: "admin"|"driver", department, title, active, createdAt, lastSyncAt}`

## 운행 (Trip)
```
Trip = {
  id: string (기기에서 만든 UUID v4 — 재전송해도 중복 안 됨),
  vehicleId, driverId,
  startedAt, endedAt,             // endedAt null이면 기록 중
  distanceM: number,              // GPS 거리(미터)
  odoStartKm: number|null, odoEndKm: number|null,   // 계기판
  purpose: "business"|"commute"|"personal"|"unset",
  memo: string,
  startAddr: string, endAddr: string,
  startLat, startLng, endLat, endLng: number|null,
  pausedMs: number,               // 일시정지 누적
  flags: string[],                // 서버 검증 결과, 아래 목록
  source: "manual"|"auto",
  updatedAt
}
```
| POST | /api/trips/sync | driver | `{trips: TripInput[]}` (Trip에서 flags·updatedAt 제외 + `route?: string` 인코딩된 폴리라인(Google polyline, precision 5)) → `{saved: [{id, flags}], serverTime}`. upsert. route는 R2 `routes/{companyId}/{tripId}.txt` 저장 |
| GET | /api/trips | 로그인 | 쿼리 `from,to(YYYY-MM-DD, KST 기준), vehicleId?, driverId?, purpose?, flag?` → `Trip[]` (driver는 자기 것만) |
| PATCH | /api/trips/:id | 로그인 | `{purpose?, memo?, odoStartKm?, odoEndKm?}` → `Trip`. 변경은 trip_edits에 이력 |
| POST | /api/trips/bulk-purpose | admin | `{ids: string[], purpose}` → `{updated: n}` |
| GET | /api/trips/:id/route | 로그인 | → `{polyline}`. **관리자가 다른 사람 경로를 열면** location_access_log 기록 + 운전자 notifications에 "관리자가 ○월 ○일 운행 경로를 열람했습니다" 추가 |

### 서버 검증 flags (sync와 PATCH 때 계산)
- `zero_distance` — distanceM < 100 이고 5분 이상
- `odo_backwards` — 이 차량의 직전 운행 odoEndKm보다 odoStartKm이 작음
- `odo_jump` — odoEnd − odoStart가 GPS 거리의 1.5배 + 5km 초과, 또는 운행 1건 1,500km 초과
- `odo_gap` — 직전 운행 odoEndKm과 이번 odoStartKm 차이가 1km 초과 (**누락 의심**)
- `overlap` — 같은 차량의 다른 운행과 시간이 겹침
- `speed` — 평균 속도 180km/h 초과
- `unset_purpose` — 목적 미선택 (마감 큐용)

## 마감 요약
| GET | /api/summary | admin | 쿼리 `month=YYYY-MM` → `{unset:n, flagged:n, gaps:n, trips:n, distanceM, byPurpose:{business,commute,personal,unset}, vehicles:[{vehicleId, plate, segments:[{tripId, odoStartKm, odoEndKm, purpose, flags}], gaps:[{fromKm,toKm}]}]}` |

## 동의·통보
| POST | /api/consents | driver | `{termsVersion:"2026-12-v1", kind:"location"}` → `{id, agreedAt}` |
| DELETE | /api/consents/location | driver | 동의 철회 → 이후 sync 거부(403 CONSENT_REQUIRED) |
| GET | /api/notifications | 로그인 | → `[{id, type, message, createdAt, readAt}]` |
| POST | /api/notifications/read | 로그인 | `{ids}` |

## 보존·로그 (서버 내부)
- `location_access_log(id, companyId, actorId, subjectDriverId, tripId, action, at)` — 6개월 이상 보관
- `admin_access_log(id, companyId, userId, path, ip, at)` — 1년 이상 보관
- 로그는 삭제 API 없음.

## 개발 환경
- 로컬: `npx wrangler dev --ip 0.0.0.0 --port 8787` (D1·R2 로컬). 폰 시험은 `cloudflared tunnel --url http://localhost:8787` 임시 주소 사용.
- CORS: 관리 웹 개발 서버(http://localhost:5173)와 배포 도메인 허용.
- 시드: `npm run seed` → 회사 "차곡 데모", 관리자 demo@chagok.local / chagok1234, 차량 2대, 운전자 2명, 11월 운행 30건(일부 flags 포함). **실제 개인정보·회사 데이터 사용 금지.**

## 구현 중 추가된 것 (R1, 기존 항목과 호환)
- `PATCH /api/company` (admin) `{name?, bizNo?, fiscalStartMonth?: 1~12}` → Company. Company에 `fiscalStartMonth`(사업연도 시작 월, 기본 1) 추가
- `GET /api/invites` (admin) → `[{code, url, expiresAt, uses, createdAt}]` (기간이 남은 것만) · `DELETE /api/invites/:code` (admin) → 그만 쓰기
- `GET /api/trips?flag=any` → 목적 미선택을 뺀 검증 flag가 있는 운행
- `POST /api/trips/sync` 응답에 `rejected: [{id, code, message}]` 추가(code: `FORBIDDEN` 다른 회사·다른 운전자 운행, `VEHICLE_NOT_FOUND`, `VALIDATION`). `saved`에 없는 id는 다시 보내도 저장되지 않음
- Trip에 `hasRoute: boolean` 추가
- 관리자가 PATCH·일괄 변경으로 고친 칸은 이후 sync에서 덮어쓰지 않음(관리자 수정 우선)
- 로그인 잠금 응답: HTTP 423 `ACCOUNT_LOCKED` · 기기 토큰 무효: 401 `TOKEN_REVOKED`
