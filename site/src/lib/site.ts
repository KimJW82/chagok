import config from '../../site.config.json';
import pages from '../data/pages.json';

/** 서비스 이름과 사이트 설정은 site.config.json 한 곳에서만 바꾼다. */
export const SITE = config;

export type PagePath = keyof typeof pages;

const fill = (s: string) => s.replaceAll('{name}', SITE.name);

/** 한국어 조사: 마지막 글자 받침에 따라 '은/는', '이/가', '을/를', '과/와'를 고른다. */
export function josa(word: string, pair: '은/는' | '이/가' | '을/를' | '과/와'): string {
  const last = word.charCodeAt(word.length - 1);
  const hasFinal = last >= 0xac00 && last <= 0xd7a3 ? (last - 0xac00) % 28 !== 0 : false;
  const [withFinal, without] = pair.split('/');
  return word + (hasFinal ? withFinal : without);
}

/** "차곡은", "차곡이" 처럼 서비스 이름 + 조사 */
export const nameWith = (pair: Parameters<typeof josa>[1]) => josa(SITE.name, pair);

export function pageMeta(path: PagePath) {
  const p = pages[path];
  return {
    title: fill(p.title),
    description: fill(p.description),
    ogTitle: fill(p.ogTitle),
    ogSub: fill(p.ogSub),
    ogImage: `/og/${ogSlug(path)}.png`,
  };
}

export function ogSlug(path: string) {
  return path === '/' ? 'home' : path.replace(/^\//, '');
}

export const NAV = [
  { href: '/fuel-cost', label: '유류비 정산' },
  { href: '/business-use-ratio', label: '업무사용비율' },
  { href: '/self-driving-allowance', label: '자가운전보조금' },
  { href: '/logbook-template', label: '운행기록부 양식' },
] as const;

export const DOWNLOADS = {
  corp: {
    href: '/downloads/logbook-corporate.xlsx',
    filename: '업무용승용차_운행기록부_법인용.xlsx',
    label: '법인용 엑셀 받기',
    basis: '국세청고시 제2025-8호 서식 항목',
  },
  individual: {
    href: '/downloads/logbook-individual.xlsx',
    filename: '업무용승용차_운행기록부_개인사업자용.xlsx',
    label: '개인사업자용 엑셀 받기',
    basis: '국세청고시 제2025-5호 서식 항목',
  },
} as const;
