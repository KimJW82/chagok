# 차곡 운전자 앱 (Android, R1)

업무용 차량 운행을 버튼으로 기록하는 운전자용 앱입니다. Kotlin + Jetpack Compose + Material 3, minSdk 26 / targetSdk 36.
서버 계약은 `../docs/API.md`, 디자인은 `../DESIGN.md`를 따릅니다. 서비스 이름은 `app/src/main/res/values/strings.xml`의 `app_name` 한 곳에서만 바꿉니다.

## 빌드

Windows(git-bash) 기준. Android SDK `C:\Android\Sdk`, JDK 21 `C:\Android\jdk-21`.

```bash
cd android
export JAVA_HOME=C:/Android/jdk-21 ANDROID_HOME=C:/Android/Sdk
./gradlew.bat assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
./gradlew.bat testDebugUnitTest      # 거리·필터·polyline·단순화·계기판 제안·주소 줄이기 단위 테스트(25개)
cp app/build/outputs/apk/debug/app-debug.apk out/chagok-debug.apk
```

- `local.properties`에 `sdk.dir=C:/Android/Sdk` (깃에 올리지 않음).
- 프로젝트 경로에 한글(`운행일지앱`)이 있어 `gradle.properties`에 두 가지를 넣었습니다.
  - `android.overridePathCheck=true` (AGP 경로 검사)
  - `org.gradle.jvmargs=... -Dfile.encoding=MS949` — 이게 없으면 단위 테스트 워커가 한글 경로의 클래스를 못 찾아 `ClassNotFoundException`으로 전부 실패합니다. 영문 경로에서 빌드하면 빼도 됩니다.

## 설치

```bash
adb install -r out/chagok-debug.apk
adb shell am start -n kr.jwstudio.chagok/.MainActivity
```

## 쓰는 법 (개발)

- 시작 화면에서 **초대 코드로 가입**, **로그인**(기존 운전자 계정), **서버 없이 혼자 쓰기**(로컬 모드, 차량 직접 등록) 중 고릅니다.
- 서버 주소 기본값은 `http://10.0.2.2:8787`(에뮬레이터에서 본 PC의 `wrangler dev`). 시작 화면 아래 '바꾸기' 또는 설정 > 서버 주소에서 바꿉니다. 실제 폰은 PC의 LAN 주소나 `cloudflared tunnel` 주소를 넣으세요. 디버그 빌드만 http(평문)를 허용합니다.
- 초대 코드 만들기(관리자 토큰 필요): `POST /api/invites`. 시드 데이터: `server/`에서 `npm run seed` → 운전자 `haneul@chagok.local / chagok1234`.

## 구조

```
app/src/main/java/kr/jwstudio/chagok/
  MainActivity.kt          Application(osmdroid 설정) + Activity
  geo/Geo.kt               haversine, DistanceAccumulator(정확도>50m·비현실 속도>70m/s·시간 역행 제외, 정지 흔들림 무시, 미터 정수),
                           Google polyline 인코딩/디코딩(precision 5), Douglas–Peucker 단순화
  tracking/TrackingService 포그라운드 서비스(type=location) + FusedLocation. 이동 중 1초, 1분 넘게 정지하면 10초 간격.
                           점은 Room에 즉시 저장, START_STICKY + 앱 열 때 이어서 기록, 알림 '기록 중 n km' + 일시정지/운행 종료.
                           종료 시 5m 단순화 → polyline, 출발·도착 주소(기본 Geocoder), 계기판 종료값 제안
  data/Db.kt               Room: vehicles, trips, points, consents
  data/Api.kt              HttpURLConnection + org.json (docs/API.md)
  data/SyncWorker.kt       WorkManager: 네트워크 연결 시 POST /api/trips/sync, 지수 백오프 재시도, 서버 거부 운행 표시
  data/Repository.kt       가입·로그인·혼자 쓰기, 동의/철회, 운행 시작·종료, 서버 운행 받아 합치기(GET /api/trips), 경로 받기
  ui/                      Compose 화면 (운행·기록·설정 탭, 시작·동의·권한, 상세 지도 osmdroid)
```

권한: `ACCESS_FINE/COARSE_LOCATION`, `FOREGROUND_SERVICE(_LOCATION)`, `POST_NOTIFICATIONS`, 인터넷. **`ACCESS_BACKGROUND_LOCATION`은 없습니다**(매니페스트에서 `tools:node="remove"`로 막음). 권한 요청 전에 앱 안 공개 화면과 위치정보 동의를 먼저 보여 줍니다. 광고·분석 SDK 없음. 지도는 OpenStreetMap 타일(osmdroid), 주소는 안드로이드 기본 Geocoder.

글꼴: Pretendard Variable(OFL 1.1, 공식 배포본 v1.3.9) — `res/font/pretendard_variable.ttf`, 라이선스 `assets/licenses/Pretendard-OFL.txt`.

## 확인한 것 (2026-11-28, 에뮬레이터 Pixel 7 / Android 16(API 36) google_apis x86_64)

- 가입(초대 코드) → 위치 동의 → 권한 → 운행 시작 → `adb emu geo fix`로 이동 → 거리 누적 → 일시정지 중 이동은 안 쌓임 → 프로세스 강제 종료(kill -9) 후 서비스가 다시 살아나 거리 이어서 기록 → 종료 → 바텀시트 저장 → 서버(로컬 wrangler)에 sync, 관리자 경로 열람 → 앱 '관리자 열람 알림'에 표시.
- 알림의 '운행 종료'(앱 백그라운드) → 다시 열면 확인 시트.
- 동의 철회/재동의, 로그인(device-login) 후 서버 운행 17건 받아 오기·경로 지도, 혼자 쓰기 모드(차량 추가·운행).
- 라이트/다크, 글꼴 130% 화면 캡처: `../docs/screens/android/`.

## 남은 것

- 실제 폰(갤럭시)·실제 운전 시험은 아직. 삼성 배터리 정책에서 화면 꺼짐 장시간 기록 확인 필요.
- 로그인이 다른 폰으로 넘어가 토큰이 무효(401 `TOKEN_REVOKED`)가 되면 전송만 멈추고 화면 안내는 아직 없음.
- OSM 공식 타일 서버는 상용 대량 사용 금지 — 출시 전 타일 제공처 결정 필요.
- 약관의 사업자 주소·연락처, 개인정보처리방침 URL은 출시 전에 채워야 함.
- 릴리스 서명 설정 없음(디버그 APK만).
