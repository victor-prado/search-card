// Gera os PNGs da marca a partir dos SVGs de docs/marca/svg (rode antes docs/marca/gerar-marca.py).
//   node docs/marca/gerar-png.mjs      # na raiz do repo, com o npm install do frontend feito
// Usa o Chromium do Playwright do frontend (PLAYWRIGHT_CHROMIUM = outro executável, se preciso)
// e o ImageMagick (`convert`) para o favicon.ico.
import { execFileSync } from 'node:child_process';
import { readFileSync, mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const raiz = join(dirname(fileURLToPath(import.meta.url)), '../..');
const { chromium } = createRequire(join(raiz, 'frontend/package.json'))('@playwright/test');

const svg = (nome) => readFileSync(join(raiz, 'docs/marca/svg', nome), 'utf8');
const docs = (nome) => join(raiz, 'docs/marca/png', nome);
const pub = (nome) => join(raiz, 'frontend/public', nome);

// [svg, largura, altura, destinos]
const SAIDAS = [
  ['favicon.svg', 16, 16, [docs('favicon-16.png'), pub('icons/favicon-16x16.png')]],
  ['favicon.svg', 32, 32, [docs('favicon-32.png'), pub('icons/favicon-32x32.png')]],
  ['gota.svg', 200, 208, [docs('gota.png')]],
  ['gota-gravada.svg', 200, 208, [docs('gota-gravada.png')]],
  ['simbolo.svg', 480, 480, [docs('simbolo.png')]],
  ['logo-mana-bem.svg', 792, 248, [docs('logo-mana-bem.png')]],
  ['logo-mana-bem-fundo-escuro.svg', 824, 272, [docs('logo-mana-bem-fundo-escuro.png')]],
  ['icone-app.svg', 512, 512, [docs('icone-app-512.png'), pub('icons/icon-512x512.png')]],
  ['icone-app.svg', 192, 192, [docs('icone-app-192.png'), pub('icons/icon-192x192.png')]],
  // O iOS arredonda os cantos sozinho e pinta de preto o que for transparente: fundo cheio
  [
    'icone-app-maskable.svg',
    180,
    180,
    [docs('icone-app-180.png'), pub('icons/apple-touch-icon-180x180.png')],
  ],
  [
    'icone-app-maskable.svg',
    512,
    512,
    [docs('icone-app-maskable-512.png'), pub('icons/icon-maskable-512x512.png')],
  ],
];

mkdirSync(join(raiz, 'docs/marca/png'), { recursive: true });
const browser = await chromium.launch(
  process.env.PLAYWRIGHT_CHROMIUM ? { executablePath: process.env.PLAYWRIGHT_CHROMIUM } : {},
);
const page = await browser.newPage();
for (const [nome, w, h, destinos] of SAIDAS) {
  await page.setViewportSize({ width: w, height: h });
  const src = `data:image/svg+xml;base64,${Buffer.from(svg(nome)).toString('base64')}`;
  await page.setContent(
    `<style>html,body{margin:0;background:transparent}img{display:block}</style><img src="${src}" width="${w}" height="${h}">`,
  );
  await page.locator('img').evaluate((img) => img.decode());
  for (const destino of destinos) await page.screenshot({ path: destino, omitBackground: true });
}
await browser.close();

execFileSync('convert', [docs('favicon-16.png'), docs('favicon-32.png'), docs('favicon.ico')]);
execFileSync('cp', [docs('favicon.ico'), pub('favicon.ico')]);
console.log(`ok: ${SAIDAS.length} PNGs e o favicon.ico`);
