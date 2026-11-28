import { defineConfig } from 'astro/config';
import react from '@astrojs/react';
import sitemap from '@astrojs/sitemap';
import tailwindcss from '@tailwindcss/vite';
import site from './site.config.json' with { type: 'json' };

// 도메인이 정해지면 site.config.json 의 siteUrl 만 바꾼다.
export default defineConfig({
  site: site.siteUrl,
  output: 'static',
  trailingSlash: 'never',
  build: { format: 'file' },
  server: { port: 4321 },
  preview: { port: 4321 },
  integrations: [react(), sitemap({ filter: (page) => !page.includes('/404') })],
  vite: { plugins: [tailwindcss()], server: { fs: { allow: ['..'] } } }, // ../design/tokens.css
});
