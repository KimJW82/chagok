// OG 이미지(1200×630)를 SVG로 그리고 PNG로 바꾼다. 글꼴은 Pretendard(OFL)를 그대로 쓴다.
import { Resvg } from '@resvg/resvg-js';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const require = createRequire(import.meta.url);
const site = JSON.parse(readFileSync(join(root, 'site.config.json'), 'utf8'));
const pages = JSON.parse(readFileSync(join(root, 'src', 'data', 'pages.json'), 'utf8'));
const fontDir = join(dirname(require.resolve('pretendard/package.json')), 'dist', 'public', 'static');
const fontFiles = ['Pretendard-ExtraBold.otf', 'Pretendard-SemiBold.otf', 'Pretendard-Regular.otf'].map((f) => join(fontDir, f));
const outDir = join(root, 'public', 'og');
mkdirSync(outDir, { recursive: true });

const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const fill = (s) => s.replaceAll('{name}', site.name);
const slug = (p) => (p === '/' ? 'home' : p.replace(/^\//, ''));

function svg(title, sub) {
  // 제목이 길면 두 줄로
  const words = title.split(' ');
  let lines = [title];
  if (title.length > 13) {
    const mid = Math.ceil(words.length / 2);
    lines = [words.slice(0, mid).join(' '), words.slice(mid).join(' ')];
  }
  const size = lines.length > 1 ? 76 : 84;
  const startY = lines.length > 1 ? 300 : 340;
  const titleSvg = lines
    .map((l, i) => `<text x="120" y="${startY + i * (size + 14)}" font-family="Pretendard" font-weight="800" font-size="${size}" fill="#ffffff" letter-spacing="-1.5">${esc(l)}</text>`)
    .join('');
  const subY = startY + (lines.length - 1) * (size + 14) + 78;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="630" viewBox="0 0 1200 630">
  <rect width="1200" height="630" fill="#F6F7F5"/>
  <rect x="40" y="40" width="1120" height="550" rx="36" fill="#0B6B4F"/>
  <rect x="62" y="62" width="1076" height="506" rx="22" fill="none" stroke="#ffffff" stroke-width="5"/>
  <g transform="translate(120 118)">
    <rect x="2" y="2" width="60" height="60" rx="14" fill="none" stroke="#ffffff" stroke-width="4.5"/>
    <rect x="16" y="40" width="32" height="8" rx="3" fill="#ffffff"/>
    <rect x="16" y="28" width="24" height="8" rx="3" fill="#ffffff"/>
    <rect x="16" y="16" width="16" height="8" rx="3" fill="#F5B700"/>
    <text x="84" y="46" font-family="Pretendard" font-weight="800" font-size="40" fill="#ffffff">${esc(site.name)}</text>
  </g>
  ${titleSvg}
  <text x="120" y="${subY}" font-family="Pretendard" font-weight="600" font-size="36" fill="#CFE6DC">${esc(sub)}</text>
  <g transform="translate(990 140)" fill="#ffffff">
    <path d="M40 0 70 34h-19v56h-22V34H10z"/>
  </g>
  <rect x="62" y="520" width="1076" height="0" />
</svg>`;
}

for (const [path, p] of Object.entries(pages)) {
  const resvg = new Resvg(svg(fill(p.ogTitle), fill(p.ogSub)), {
    font: { fontFiles, loadSystemFonts: false, defaultFontFamily: 'Pretendard' },
    fitTo: { mode: 'width', value: 1200 },
  });
  const png = resvg.render().asPng();
  writeFileSync(join(outDir, `${slug(path)}.png`), png);
  console.log('wrote og', slug(path));
}
