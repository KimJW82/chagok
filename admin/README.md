# 차곡 관리 웹

React + Vite + TypeScript + Tailwind v4 + shadcn/ui(Radix), Recharts, Sonner, cmdk, Tabler Icons, Leaflet(OSM), SheetJS, Pretendard Variable(self-host, npm `pretendard`).
디자인 기준은 `../DESIGN.md`(표지판 초록 레일, 차선 노랑은 "확인 필요·공백"에만, 계기판 연속선 시그니처).

## 실행
```bash
# 1) 서버 먼저 (다른 터미널)
cd server && npm run seed && npm run dev      # http://localhost:8787

# 2) 관리 웹
cd admin
npm install
npm run dev                                    # http://localhost:5173
```
로그인: `demo@chagok.local` / `chagok1234`

## 설정
- 서비스 이름: `admin/.env`의 `VITE_APP_NAME` 한 곳 (코드에서는 `src/config.ts`의 `APP_NAME`)
- 서버 주소: `admin/.env`의 `VITE_API_BASE` (기본 `http://localhost:8787`)

## 확인
```bash
npx tsc -b
npm run build
```

## 화면
- `/login`, `/signup` — 가입하면 곧바로 차량 등록 창이 열림
- `/` 이번 달 마감 — 처리할 것(목적 미선택·확인 필요·계기판 공백) + 차량별 계기판 연속선(공백은 노랑 빗금) + 목적별 거리 + 최근 운행
- `/trips` — 필터(기간·차량·운전자·목적·검증), 정렬, 여러 건 선택 후 목적 일괄 변경, 상세 시트(목적·메모·계기판 수정, 경로 열기 — 운전자에게 통보된다는 안내 후 OSM 지도)
- `/vehicles` — 등록·수정·사용 중지
- `/drivers` — 초대 코드·링크 만들기/복사/그만 쓰기, 운전자 목록(부서·직책, 사용 중지)
- `/export` — 국세청 업무용승용차 운행기록부 엑셀(차량별 시트, ①~⑬, 사업연도·법인명·사업자등록번호 머리, ⑪⑫⑬ 합계)
- `/settings` — 회사 정보(법인명, 사업자등록번호, 사업연도 시작 월)
- `/join?code=` — 운전자가 초대 링크를 열면 보는 안내
- ⌘K / Ctrl+K — 화면 이동, 초대 코드 만들기, 차량 등록, 차량·운전자별 운행 보기

## 엑셀 계산 규칙 (`src/lib/ledger.ts`)
- ⑦주행거리 = 계기판(⑥−⑤). 계기판 값이 없으면 GPS 거리로 적고 ⑩비고에 표시
- ⑧ = 출·퇴근 운행의 ⑦, ⑨ = 일반업무 운행의 ⑦. 비업무·미선택은 업무용 거리에 넣지 않음
- ⑪ = ⑦ 합계, ⑫ = ⑧+⑨ 합계, ⑬ = ⑫÷⑪ (셀 서식 0.0%)
- 합계는 화면에서 고른 기간 기준. 머리의 사업연도는 회사의 사업연도 시작 월로 계산

스크린샷: `../docs/screens/admin/`
