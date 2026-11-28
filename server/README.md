# 차곡 서버 (Cloudflare Worker + D1 + R2)

API 계약은 `../docs/API.md`를 그대로 따릅니다. Hono + TypeScript.

## 처음 한 번
```bash
cd server
npm install
cp .dev.vars.example .dev.vars   # JWT_SECRET 값을 긴 무작위 문자열로 바꾸기 (.dev.vars는 커밋 안 함)
```

## 실행
```bash
npm run seed    # 로컬 D1 마이그레이션 + 가짜 데모 데이터(운행 30건, 경로는 로컬 R2)
npm run dev     # wrangler dev --ip 0.0.0.0 --port 8787
```
- 데모 관리자: `demo@chagok.local` / `chagok1234`
- 데모 운전자: `haneul@chagok.local`, `doyun@chagok.local` / `chagok1234`
- `npm run seed`는 실행할 때마다 로컬 데이터를 지우고 다시 넣습니다. 이름·주소·사업자번호는 모두 가짜입니다.
- 시드는 `wrangler`의 `getPlatformProxy`로 로컬 D1·R2에 붙어서 **실제 API 코드(app.request)** 를 그대로 호출합니다. 그래서 flags도 서버 로직이 계산합니다.

## 확인
```bash
npm test        # vitest: 검증 flags, 회사 분리, sync 멱등성, 로그인 잠금, 기기 토큰, 위치 열람 통보
npx tsc --noEmit
```
테스트는 Node 내장 `node:sqlite`로 D1을 흉내 내고(`test/helpers.ts`), 마이그레이션 SQL을 그대로 적용합니다.

## 구조
- `migrations/0001_init.sql` — 테이블. 모든 업무 테이블에 `company_id`
- `src/app.ts` — 라우터, CORS(`CORS_ORIGINS`), 오류 형식 `{error:{code,message}}`
- `src/auth.ts` — JWT(HS256). 관리 웹 토큰 30일, 운전자 기기 토큰은 만료 없음 + `device_id`·`token_version`에 묶임. 관리자 요청은 `admin_access_log`에 기록
- `src/routes/auth.ts` — 가입·로그인·초대 가입·기기 로그인, 5회 실패 시 10분 잠금(423 `ACCOUNT_LOCKED`)
- `src/routes/trips.ts` — sync(upsert, 경로는 R2 `routes/{companyId}/{tripId}.txt`), 목록, 수정 이력, 일괄 목적, 경로 열람(로그 + 운전자 알림)
- `src/lib/flags.ts` — 서버 검증 flags(순수 함수)
- `src/lib/crypto.ts` — PBKDF2-SHA256 10만 회

## API.md에 없는 추가 엔드포인트 (관리 웹용)
- `PATCH /api/company` (admin) `{name?, bizNo?, fiscalStartMonth?}` → Company
- `GET /api/invites` (admin) → 기간이 남은 초대 코드 목록 `[{code,url,expiresAt,uses,createdAt}]`
- `DELETE /api/invites/:code` (admin) → 초대 코드 그만 쓰기
- `GET /api/trips?flag=any` → 목적 미선택을 뺀 검증 flag가 하나라도 있는 운행
- sync 응답에 `rejected: [{id, code, message}]` (다른 회사·다른 운전자·없는 차량)
- Trip에 `hasRoute`(경로 파일 유무), Company에 `fiscalStartMonth`(사업연도 시작 월)

## 동작 메모
- 관리자가 고친 칸(목적·메모·계기판)은 `locked_fields`에 남아, 기기가 같은 운행을 다시 보내도 덮어쓰지 않습니다.
- flags는 sync·PATCH·일괄 변경 때 그 차량의 운행 전체를 다시 계산합니다(차량당 운행이 수천 건이 되면 범위 계산으로 바꿔야 함).
- 차량 `odometerKm`은 sync된 운행의 계기판 종료값 중 큰 값으로 올라갑니다(오타가 들어오면 같이 올라감 — 관리자가 차량 화면에서 고칠 수 있음).
- 배포(`wrangler deploy`)는 하지 않았습니다. `wrangler.toml`의 `database_id`는 로컬용 자리표시자입니다.
