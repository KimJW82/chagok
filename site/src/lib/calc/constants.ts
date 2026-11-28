// 계산에 쓰는 법정 숫자. 바꿀 때는 src/data/laws.ts 의 근거 조항 원문을 먼저 확인한다.

/** 운행기록 미작성 시 기준 금액 — 법인세법 시행령 제50조의2 제7항, 소득세법 시행령 제78조의3 제7항 */
export const NO_LOG_LIMIT = 15_000_000;
/** 감가상각비(상당액) 연 한도 — 법인세법 제27조의2 제3항, 소득세법 제33조의2 제2항 */
export const DEPRECIATION_LIMIT = 8_000_000;
/** 특정 법인(시행령 제42조 제2항 요건을 모두 갖춘 법인) — 법인세법 시행령 제50조의2 제15항 */
export const SPECIAL_CORP_NO_LOG_LIMIT = 5_000_000;
export const SPECIAL_CORP_DEPRECIATION_LIMIT = 4_000_000;
/** 렌트(시설대여업자 외 자동차대여사업자) 차량의 감가상각비 상당액 비율 — 법인세법 시행규칙 제27조의2 제6항 제2호 */
export const RENT_DEPRECIATION_RATE = 0.7;
/** 자가운전보조금 비과세 월 한도 — 소득세법 시행령 제12조 제3호 */
export const SELF_DRIVING_MONTHLY_LIMIT = 200_000;
