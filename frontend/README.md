# MTG Card Search — frontend

PWA em Quasar (Vue 3 + TypeScript) com as duas telas do PRD: busca (`/`) e detalhe da carta (`/cards/:id`). Segue o mockup [`docs/mockup/mockup.html`](../docs/mockup/mockup.html); visão geral em [`arquitetura.md`](../arquitetura.md) §5.

## Rodando

Com o backend no ar em `http://localhost:8080` (ver o [README da raiz](../README.md)):

```bash
npm install
cp .env.example .env     # opcional: URL da API e link "Apoie o projeto"
npm run dev              # http://localhost:9000
```

A porta 9000 é a origem que o backend libera por padrão no CORS (`CORS_ALLOWED_ORIGINS`).

## Scripts

| Comando                       | O que faz                                                                                      |
| ----------------------------- | ---------------------------------------------------------------------------------------------- |
| `npm run dev`                 | Servidor de desenvolvimento com recarga automática                                             |
| `npm run build:pwa`           | Build de produção da PWA em `dist/pwa` (`npm run build` gera a versão SPA, sem service worker) |
| `npm run typecheck`           | Checagem de tipos (`vue-tsc`)                                                                  |
| `npm test`                    | Testes unitários (Vitest), sem navegador nem backend                                           |
| `npm run test:e2e`            | Testes E2E (Playwright) das duas telas, desktop e mobile, com a API simulada (ver abaixo)      |
| `npm run lint` / `lint:check` | Prettier + ESLint, corrigindo / só conferindo                                                  |

O router usa o modo `history` (URLs como `/cards/<id>`), então o servidor de produção precisa devolver o `index.html` para qualquer rota: `npx quasar serve dist/pwa --history` para testar localmente.

## Testes E2E

`npm run test:e2e` sobe o `quasar dev` na porta 9100 e roda os testes de `e2e/` no Chromium, em dois projetos: `desktop` (1280×900) e `mobile` (Pixel 7). A API é simulada no próprio navegador (`e2e/mock-api.ts`) com respostas capturadas da API real, em `e2e/fixtures/`. Não precisa de backend nem de banco, e nenhuma imagem vem do Scryfall. Cobrem autocomplete, filtros e ordenação na URL, paginação, voltar aos resultados, a gaveta de filtros do mobile e o detalhe de cada layout (uma face, transform, flip, aventura, split de 2 e de 5 partes, carta inexistente).

Na primeira vez, se o Chromium não estiver instalado: `npx playwright install chromium`. Em caso de falha, o trace fica em `test-results/` (`npx playwright show-trace <arquivo>`).

## Cliente da API

Use `cardApi` de `@/services/api` (não o axios direto): métodos tipados para autocomplete, busca, detalhe e tendência de preço, com os DTOs em `@/types/api` espelhando o backend (campos ausentes chegam como `null`). Erros viram `ApiError` (`status`, `detail` do corpo RFC 9457; `status` `null` quando o backend não responde). Para descartar requisições antigas — ex.: no autocomplete — passe `{ signal }` de um `AbortController` e ignore os erros em que `isCanceled(e)`.

## Variáveis (`.env`)

Só as variáveis `QCLI_*` chegam ao código do navegador; nunca coloque segredos aqui.

| Variável            | Uso                                                                    |
| ------------------- | ---------------------------------------------------------------------- |
| `QCLI_API_BASE_URL` | URL base da API (padrão `http://localhost:8080/api`)                   |
| `QCLI_SUPPORT_URL`  | Link "Apoie o projeto" (Ko-fi / Buy Me a Coffee); vazio esconde o link |
