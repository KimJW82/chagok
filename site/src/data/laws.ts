// 사이트에서 인용하는 법령 근거. 모든 항목은 기준일에 국가법령정보센터 원문(또는 docs/research/raw/marketing 사본)으로 확인했다.
// 숫자를 바꾸기 전에 원문을 다시 확인하고 verified 날짜를 고친다.

export interface LawRef {
  id: string;
  /** 법령명 + 조항 (화면에 그대로 표시) */
  cite: string;
  /** 시행일·공포번호 */
  version: string;
  /** 원문 링크 (국가법령정보센터) */
  url: string;
  /** 원문 내용을 쉬운 말로 줄인 것 (원문이 우선) */
  summary: string;
  verified: string;
}

const L = (path: string) => `https://www.law.go.kr/${encodeURI(path)}`;

const V = {
  citAct: '시행 2026. 7. 1. 법률 제21217호',
  citDecree: '시행 2026. 10. 1. 대통령령 제36738호',
  citRule: '시행 2026. 7. 1. 재정경제부령 제37호',
  iitAct: '시행 2026. 7. 1. 법률 제21221호',
  iitDecree: '시행 2026. 10. 1. 대통령령 제36737호',
  ict: '시행 2026. 10. 2. 법률 제21988호',
  pipa: '시행 2026. 9. 11. 법률 제21445호',
  taxAgent: '시행 2026. 6. 24. 법률 제21220호',
};

const VERIFIED = '2026-11-28';

export const LAWS = {
  citDecree50_2_4: {
    id: 'citDecree50_2_4',
    cite: '법인세법 시행령 제50조의2 제4항',
    version: V.citDecree,
    url: L('법령/법인세법시행령/제50조의2'),
    summary:
      '업무전용자동차보험에 가입해야 관련비용 × 업무사용비율을 업무사용금액으로 봅니다. 가입하지 않으면 0원입니다. 전용번호판 부착 대상인데 달지 않았으면 0원입니다.',
    verified: VERIFIED,
  },
  citDecree50_2_5: {
    id: 'citDecree50_2_5',
    cite: '법인세법 시행령 제50조의2 제5항·제6항',
    version: V.citDecree,
    url: L('법령/법인세법시행령/제50조의2'),
    summary:
      '업무사용비율은 운행기록 등으로 확인되는 총 주행거리 중 업무용 사용거리의 비율입니다. 차량별로 운행기록을 작성·비치하고, 세무서장이 요구하면 즉시 제출해야 합니다.',
    verified: VERIFIED,
  },
  citDecree50_2_7: {
    id: 'citDecree50_2_7',
    cite: '법인세법 시행령 제50조의2 제7항',
    version: V.citDecree,
    url: L('법령/법인세법시행령/제50조의2'),
    summary:
      '운행기록을 작성·비치하지 않으면 업무사용비율은 관련비용이 1천5백만 원 이하일 때 100%, 넘으면 1천5백만 원 ÷ 관련비용입니다. 사업연도가 1년 미만이거나 일부 기간만 보유·임차했으면 월수로 나눕니다.',
    verified: VERIFIED,
  },
  citAct27_2_3: {
    id: 'citAct27_2_3',
    cite: '법인세법 제27조의2 제3항',
    version: V.citAct,
    url: L('법령/법인세법/제27조의2'),
    summary:
      '업무사용금액 중 감가상각비(리스·렌트는 감가상각비 상당액)가 차량별로 연 800만 원을 넘으면 넘는 금액은 그해 손금에 넣지 않고 다음 사업연도로 이월합니다.',
    verified: VERIFIED,
  },
  citDecree50_2_10: {
    id: 'citDecree50_2_10',
    cite: '법인세법 시행령 제50조의2 제3항·제10항·제11항',
    version: V.citDecree,
    url: L('법령/법인세법시행령/제50조의2'),
    summary:
      '감가상각비는 정액법·내용연수 5년으로 계산합니다. 한도초과액은 감가상각비 × 업무사용비율에서 800만 원(월할)을 뺀 금액이고, 다음 해부터 감가상각비가 800만 원에 못 미치는 만큼 손금으로 추인합니다.',
    verified: VERIFIED,
  },
  citDecree50_2_15: {
    id: 'citDecree50_2_15',
    cite: '법인세법 시행령 제50조의2 제15항, 제42조 제2항',
    version: V.citDecree,
    url: L('법령/법인세법시행령/제50조의2'),
    summary:
      '지배주주 등 지분 50% 초과, 부동산임대업 주업(또는 임대·이자·배당 수입이 매출의 50% 이상), 상시근로자 5명 미만을 모두 갖춘 법인은 1천5백만 원이 500만 원, 800만 원이 400만 원이 됩니다.',
    verified: VERIFIED,
  },
  citRule27_2: {
    id: 'citRule27_2',
    cite: '법인세법 시행규칙 제27조의2 제4항·제6항·제7항',
    version: V.citRule,
    url: L('법령/법인세법시행규칙/제27조의2'),
    summary:
      '운행기록 방법은 국세청장이 고시합니다. 렌트 차량의 감가상각비 상당액은 임차료의 70%입니다. 업무용 사용거리에는 사업장·거래처 방문, 회의, 판촉, 출·퇴근 등 직무 관련 주행이 들어갑니다.',
    verified: VERIFIED,
  },
  iitAct33_2: {
    id: 'iitAct33_2',
    cite: '소득세법 제33조의2 제1항·제2항',
    version: V.iitAct,
    url: L('법령/소득세법/제33조의2'),
    summary:
      '개인사업자 중 복식부기의무자에게 적용됩니다. 감가상각비(리스·렌트는 감가상각비 상당액) 연 800만 원 초과분은 이월해 필요경비에 넣습니다.',
    verified: VERIFIED,
  },
  iitDecree78_3_4: {
    id: 'iitDecree78_3_4',
    cite: '소득세법 시행령 제78조의3 제4항',
    version: V.iitDecree,
    url: L('법령/소득세법시행령/제78조의3'),
    summary:
      '개인사업자가 업무전용자동차보험에 가입하지 않았으면 1대는 업무사용비율금액을 그대로 인정하고, 1대 초과분은 0%입니다(2024~2025년 발생 비용은 일부 사업자에게 50% 경과 규정).',
    verified: VERIFIED,
  },
  iitDecree78_3_7: {
    id: 'iitDecree78_3_7',
    cite: '소득세법 시행령 제78조의3 제7항',
    version: V.iitDecree,
    url: L('법령/소득세법시행령/제78조의3'),
    summary:
      '운행기록을 작성·비치하지 않으면 업무사용비율은 관련비용 1천5백만 원 이하일 때 100%, 넘으면 1천5백만 원 ÷ 관련비용입니다(1년 미만·일부 기간 보유는 월할).',
    verified: VERIFIED,
  },
  iitRule42: {
    id: 'iitRule42',
    cite: '소득세법 시행규칙 제42조 제2항·제3항·제6항',
    version: '시행 2026. 7. 1. 재정경제부령 제33호',
    url: L('법령/소득세법시행규칙/제42조'),
    summary:
      '개인사업자도 운행기록 방법은 국세청장 고시를 따르고, 업무용 사용거리에 출·퇴근이 들어가며, 렌트 차량의 감가상각비 상당액은 임차료의 70%입니다.',
    verified: VERIFIED,
  },
  iitAct12: {
    id: 'iitAct12',
    cite: '소득세법 제12조 제3호 자목',
    version: V.iitAct,
    url: L('법령/소득세법/제12조'),
    summary: '대통령령으로 정하는 실비변상적 성질의 급여는 근로소득 비과세입니다.',
    verified: VERIFIED,
  },
  iitDecree12_3: {
    id: 'iitDecree12_3',
    cite: '소득세법 시행령 제12조 제3호',
    version: V.iitDecree,
    url: L('법령/소득세법시행령/제12조'),
    summary:
      '종업원이 소유하거나 본인 명의로 임차한 차량을 직접 운전해 회사 업무에 쓰고, 시내출장 등의 실제 여비 대신 회사 규칙 등의 지급기준에 따라 받는 금액 중 월 20만 원 이내는 실비변상적 급여로 봅니다.',
    verified: VERIFIED,
  },
  ntsCorp: {
    id: 'ntsCorp',
    cite: '국세청고시 제2025-8호 「업무용승용차 운행기록 방법에 관한 고시」(법인)',
    version: '2025. 4. 1. 고시·시행',
    url: 'https://www.law.go.kr/LSW/admRulLsInfoP.do?admRulSeq=2100000282834',
    summary:
      '별지 서식 「업무용승용차 운행기록부」를 작성합니다. 차종, 자동차등록번호, 사용일자, 사용자, 운행내역이 들어 있으면 별도 서식으로 작성해도 됩니다.',
    verified: VERIFIED,
  },
  ntsIndividual: {
    id: 'ntsIndividual',
    cite: '국세청고시 제2025-5호 「업무용승용차 운행기록 방법에 관한 고시」(개인사업자)',
    version: '2025. 4. 1. 고시·시행',
    url: 'https://www.law.go.kr/LSW/admRulLsInfoP.do?admRulSeq=2100000257314',
    summary:
      '개인사업자용 같은 서식입니다. 머리의 「사업연도·법인명」 대신 「과세기간·상호명」을 씁니다. 과세관청이 요청하면 관리 규정, 출장명령서 등으로 업무목적을 소명해야 합니다.',
    verified: VERIFIED,
  },
  ict50: {
    id: 'ict50',
    cite: '정보통신망 이용촉진 및 정보보호 등에 관한 법률 제50조',
    version: V.ict,
    url: L('법령/정보통신망이용촉진및정보보호등에관한법률/제50조'),
    summary:
      '전자우편 등으로 영리목적의 광고성 정보를 보내려면 수신자의 명시적인 사전 동의를 받아야 하고, 전송자의 명칭·연락처와 수신거부 방법을 밝혀야 합니다.',
    verified: VERIFIED,
  },
  pipa15: {
    id: 'pipa15',
    cite: '개인정보 보호법 제15조 제2항',
    version: V.pipa,
    url: L('법령/개인정보보호법/제15조'),
    summary:
      '동의를 받을 때 수집·이용 목적, 수집 항목, 보유·이용 기간, 동의를 거부할 권리와 불이익을 알려야 합니다.',
    verified: VERIFIED,
  },
  pipa30: {
    id: 'pipa30',
    cite: '개인정보 보호법 제30조',
    version: V.pipa,
    url: L('법령/개인정보보호법/제30조'),
    summary: '개인정보 처리방침에 넣어야 할 사항과 공개 의무를 정합니다.',
    verified: VERIFIED,
  },
  taxAgent20: {
    id: 'taxAgent20',
    cite: '세무사법 제20조 제3항',
    version: V.taxAgent,
    url: L('법령/세무사법/제20조'),
    summary:
      '세무대리를 할 수 없는 자는 세무대리 업무를 취급한다는 뜻이나, 그렇게 오인될 우려가 있는 표시·광고를 해서는 안 됩니다.',
    verified: VERIFIED,
  },
} satisfies Record<string, LawRef>;

export type LawId = keyof typeof LAWS;
export const lawsOf = (...ids: LawId[]): LawRef[] => ids.map((id) => LAWS[id]);
