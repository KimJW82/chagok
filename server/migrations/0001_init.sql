-- 차곡 R1 스키마. 모든 업무 테이블은 company_id로 회사별 데이터를 나눕니다.
-- 시각은 ISO 8601 UTC 문자열, 거리는 미터 정수, 계기판은 km 실수(소수 1자리).

CREATE TABLE companies (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  biz_no TEXT NOT NULL DEFAULT '',
  fiscal_start_month INTEGER NOT NULL DEFAULT 1 CHECK (fiscal_start_month BETWEEN 1 AND 12),
  plan TEXT NOT NULL DEFAULT 'free',
  created_at TEXT NOT NULL
);

CREATE TABLE users (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL REFERENCES companies(id),
  role TEXT NOT NULL CHECK (role IN ('admin', 'driver')),
  name TEXT NOT NULL,
  email TEXT NOT NULL COLLATE NOCASE UNIQUE,
  password_hash TEXT NOT NULL,
  department TEXT NOT NULL DEFAULT '',
  title TEXT NOT NULL DEFAULT '',
  active INTEGER NOT NULL DEFAULT 1,
  device_id TEXT,
  token_version INTEGER NOT NULL DEFAULT 0,
  failed_logins INTEGER NOT NULL DEFAULT 0,
  locked_until TEXT,
  last_sync_at TEXT,
  created_at TEXT NOT NULL
);
CREATE INDEX idx_users_company ON users(company_id);

CREATE TABLE vehicles (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL REFERENCES companies(id),
  plate TEXT NOT NULL,
  model TEXT NOT NULL DEFAULT '',
  ownership TEXT NOT NULL CHECK (ownership IN ('corporate', 'personal')),
  odometer_km REAL NOT NULL DEFAULT 0,
  active INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL,
  UNIQUE (company_id, plate)
);

CREATE TABLE invites (
  code TEXT PRIMARY KEY,
  company_id TEXT NOT NULL REFERENCES companies(id),
  created_by TEXT NOT NULL,
  expires_at TEXT NOT NULL,
  uses INTEGER NOT NULL DEFAULT 0,
  revoked_at TEXT,
  created_at TEXT NOT NULL
);
CREATE INDEX idx_invites_company ON invites(company_id);

CREATE TABLE trips (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL REFERENCES companies(id),
  vehicle_id TEXT NOT NULL,
  driver_id TEXT NOT NULL,
  started_at TEXT NOT NULL,
  ended_at TEXT,
  distance_m INTEGER NOT NULL DEFAULT 0,
  odo_start_km REAL,
  odo_end_km REAL,
  purpose TEXT NOT NULL DEFAULT 'unset' CHECK (purpose IN ('business', 'commute', 'personal', 'unset')),
  memo TEXT NOT NULL DEFAULT '',
  start_addr TEXT NOT NULL DEFAULT '',
  end_addr TEXT NOT NULL DEFAULT '',
  start_lat REAL, start_lng REAL, end_lat REAL, end_lng REAL,
  paused_ms INTEGER NOT NULL DEFAULT 0,
  flags TEXT NOT NULL DEFAULT '[]',
  source TEXT NOT NULL DEFAULT 'manual' CHECK (source IN ('manual', 'auto')),
  has_route INTEGER NOT NULL DEFAULT 0,
  -- 관리자가 고친 칸(JSON 배열). 기기에서 다시 보내도 이 칸은 덮어쓰지 않습니다.
  locked_fields TEXT NOT NULL DEFAULT '[]',
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
CREATE INDEX idx_trips_company_started ON trips(company_id, started_at);
CREATE INDEX idx_trips_vehicle_started ON trips(company_id, vehicle_id, started_at);
CREATE INDEX idx_trips_driver_started ON trips(company_id, driver_id, started_at);

CREATE TABLE trip_edits (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL,
  trip_id TEXT NOT NULL,
  user_id TEXT NOT NULL,
  field TEXT NOT NULL,
  old_value TEXT,
  new_value TEXT,
  at TEXT NOT NULL
);
CREATE INDEX idx_trip_edits_trip ON trip_edits(company_id, trip_id);

CREATE TABLE consents (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL,
  user_id TEXT NOT NULL,
  kind TEXT NOT NULL,
  terms_version TEXT NOT NULL,
  agreed_at TEXT NOT NULL,
  withdrawn_at TEXT
);
CREATE INDEX idx_consents_user ON consents(company_id, user_id, kind);

CREATE TABLE notifications (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL,
  user_id TEXT NOT NULL,
  type TEXT NOT NULL,
  message TEXT NOT NULL,
  created_at TEXT NOT NULL,
  read_at TEXT
);
CREATE INDEX idx_notifications_user ON notifications(company_id, user_id, created_at);

-- 위치정보 확인자료: 6개월 이상 보관, 삭제 API 없음.
CREATE TABLE location_access_log (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL,
  actor_id TEXT NOT NULL,
  subject_driver_id TEXT NOT NULL,
  trip_id TEXT NOT NULL,
  action TEXT NOT NULL,
  at TEXT NOT NULL
);
CREATE INDEX idx_location_log_company ON location_access_log(company_id, at);

-- 관리자 접속기록: 1년 이상 보관, 삭제 API 없음.
CREATE TABLE admin_access_log (
  id TEXT PRIMARY KEY,
  company_id TEXT NOT NULL,
  user_id TEXT NOT NULL,
  path TEXT NOT NULL,
  ip TEXT NOT NULL DEFAULT '',
  at TEXT NOT NULL
);
CREATE INDEX idx_admin_log_company ON admin_access_log(company_id, at);
