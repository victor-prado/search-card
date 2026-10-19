# MTG Card Search — frontend

PWA em Quasar (Vue 3 + TypeScript) com as duas telas do PRD — busca (`/`) e detalhe da carta (`/cards/:id`) —, a página Sobre (`/sobre`, com os agradecimentos) e o diálogo "Opine". Segue o mockup da Gota Arcana, hoje em [`docs/mockup/historico/mockup-arcana.html`](../docs/mockup/historico/mockup-arcana.html): o mockup oficial, [`docs/mockup/mockup.html`](../docs/mockup/mockup.html), passou à marca Joinha em 2026-10-19 e o app ainda não migrou (o do Zé está em [`historico/mockup-ze.html`](../docs/mockup/historico/mockup-ze.html)); visão geral em [`arquitetura.md`](../arquitetura.md) §5.

## Rodando

Com o backend no ar em `http://localhost:8080` (ver o [README da raiz](../README.md)):

```bash
npm install
cp .env.example .env     # opcional: URL da API
npm run dev              # http://localhost:9000
```

A porta 9000 é a origem que o backend libera por padrão no CORS (`CORS_ALLOWED_ORIGINS`).

## Scripts

| Comando                       | O que faz                                                                                          |
| ----------------------------- | -------------------------------------------------------------------------------------------------- |
| `npm run dev`                 | Servidor de desenvolvimento com recarga automática                                                 |
| `npm run build:pwa`           | Build de produção da PWA em `dist/pwa` (`npm run build` gera a versão SPA, sem service worker)     |
| `npm run typecheck`           | Checagem de tipos (`vue-tsc`)                                                                      |
| `npm test`                    | Testes unitários (Vitest), sem navegador nem backend                                               |
| `npm run test:e2e`            | Testes E2E (Playwright) das telas e do feedback, desktop e mobile, com a API simulada (ver abaixo) |
| `npm run lint` / `lint:check` | Prettier + ESLint, corrigindo / só conferindo                                                      |

O router usa o modo `history` (URLs como `/cards/<id>`), então o servidor de produção precisa devolver o `index.html` para qualquer rota: `npx quasar serve dist/pwa --history` para testar localmente.

## Identidade visual

O app está migrando da marca **Gota Arcana** ([`docs/marca/historico/gota-arcana.md`](../docs/marca/historico/gota-arcana.md)) para a **Joinha** ([`docs/marca/`](../docs/marca/README.md); tarefas 53–60 — a paleta, a letra, os SVGs e o logo já são da Joinha, as cores em bolinhas também; o arco do carregando ainda da Gota Arcana; a do Zé em [`docs/marca/historico/`](../docs/marca/historico/README.md)): tokens de cor, raio e sombra em `src/css/app.scss` (use as variáveis CSS, não cores soltas; `--sun-dark` só em contorno, nunca em texto), Baloo 2 nos títulos e Nunito Sans no texto (`src/boot/fonts.ts`), o logo em `AppLogo` (símbolo; abaixo de 38 px, só a gota), os SVGs da marca em `src/assets/marca/` (gerados por `docs/marca/gerar-marca.py`, não edite à mão) e as cinco cores como bolinhas em `ManaDot`. Custo de mana e indicador de cor usam sempre os símbolos oficiais (`ManaCost`, mana-font); estados de carregando, vazio e erro usam `SearchLoading` (símbolo com o arco girando) e `BrandMessage` (símbolo apagado).

Acessibilidade: foco visível em todo controle, alvos de toque de 44 px, ilustrações decorativas com `aria-hidden` e animações que respeitam `prefers-reduced-motion`. O `e2e/a11y.spec.ts` audita todas as telas com o axe.

## Testes E2E

`npm run test:e2e` sobe o `quasar dev` na porta 9100 e roda os testes de `e2e/` no Chromium, em dois projetos: `desktop` (1280×900) e `mobile` (Pixel 7). A API é simulada no próprio navegador (`e2e/mock-api.ts`) com respostas capturadas da API real, em `e2e/fixtures/`. Não precisa de backend nem de banco, e nenhuma imagem vem do Scryfall. Cobrem autocomplete (também pelo nome em português), o nome em português nos resultados, filtros, ordenação e direção na URL, chips removíveis, paginação, voltar aos resultados, a gaveta de filtros do mobile, os estados de carregando, sem resultado e erro (a API simulada pode atrasar, falhar com 500 e trata "xyzzy" como busca sem resultado), o detalhe de cada layout (uma face, transform, flip, aventura, split de 2 e de 5 partes, carta sem preço, carta inexistente), o detalhe em português (seletor Inglês / Português, `?lang=pt`, escolha lembrada, imagem e artista da impressão em português, impressão só com os nomes, carta nunca impressa em português) e a acessibilidade de cada tela com o axe (`e2e/a11y.spec.ts`).

Na primeira vez, se o Chromium não estiver instalado: `npx playwright install chromium`. Em ambientes com um Chromium já instalado em outro caminho (ex.: o ambiente na nuvem do Claude Code), aponte o Playwright para ele com `launchOptions.executablePath` numa config local que estenda `playwright.config.ts`. Em caso de falha, o trace fica em `test-results/` (`npx playwright show-trace <arquivo>`).

## Cliente da API

Use `cardApi` de `@/services/api` (não o axios direto): métodos tipados para autocomplete, busca, detalhe e tendência de preço, com os DTOs em `@/types/api` espelhando o backend (campos ausentes chegam como `null`). Erros viram `ApiError` (`status`, `detail` do corpo RFC 9457; `status` `null` quando o backend não responde). Para descartar requisições antigas — ex.: no autocomplete — passe `{ signal }` de um `AbortController` e ignore os erros em que `isCanceled(e)`.

## Variáveis (`.env`)

Só as variáveis `QCLI_*` chegam ao código do navegador; nunca coloque segredos aqui.

| Variável            | Uso                                                  |
| ------------------- | ---------------------------------------------------- |
| `QCLI_API_BASE_URL` | URL base da API (padrão `http://localhost:8080/api`) |
