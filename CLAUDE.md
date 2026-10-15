# CLAUDE.md

MTG Card Search — busca e consulta de cartas de Magic (PRD v4: *Search Only, One Card = One Result*).

## Documentação de referência

- **Requisitos de produto:** @PRD.md
- **Arquitetura:** @arquitetura.md

Consulte esses dois documentos antes de implementar qualquer funcionalidade. O PRD é a fonte da verdade para requisitos; a arquitetura detalha módulos, camadas e infraestrutura derivados dele e marca como **proposta** o que o PRD não define.

## Pontos que não podem ser esquecidos

- **Escopo:** só busca + detalhe de carta. Nada de printings/comparação por edição, coleção, decks, alocação, contas/login, buscas salvas ou monetização. Não adicione Spring Security nem tabelas de usuário.
- **Uma carta = um resultado:** a ingestão usa o bulk **Oracle Cards** do Scryfall, não o Default Cards. Não há filtro por set. Cartas em português (PRD §3.5): só a tradução oficial, uma por carta, tirada do bulk **All Cards** num sync separado e no máximo semanal; nada de tradução automática.
- **Stack:** Kotlin + Spring Boot 4.x (Spring Web, Spring Data JPA), PostgreSQL 16+ com `pg_trgm`, Flyway, Quasar (Vue 3 + TS) no frontend.
- **Layout:** o backend fica na raiz do repo, pacote `com.victor.mtgcardsearch` (sem `_`; nome do projeto: `mtg-card-search`), organizado por feature (`card`, `price`, `sync`, `common`). O frontend vai em `frontend/`.
- **Migrações:** SQL versionado em `src/main/resources/db/migration/`. Nunca edite uma migração já aplicada; `git pull` antes de criar uma nova.
- **Frontend:** siga o mockup `docs/mockup/mockup.html` (11 telas: busca, detalhe, sem resultado e sobre no desktop; autocompletar, resultados, gaveta de filtros, detalhe, carregando, sem resultado e sobre no mobile; mais o diálogo de feedback; interface em português) e a identidade visual Mana Bem em `docs/marca/`. Detalhes e lacunas do backend em `arquitetura.md` §5.1.
- **Scryfall:** a busca do usuário nunca chama o Scryfall — só o job de sync. Toda requisição leva `User-Agent` e `Accept`. A UI precisa de atribuição ao Scryfall, crédito do artista e imagens sem alteração; preço é sempre estimativa.

## Fluxo de git

- O Render faz deploy automático da `main` (PRD §7): nunca trabalhe direto nela. Cada tarefa vai numa branch `feat/...`.
- Um commit por tarefa do Taskmaster. Commit, merge e push só quando o usuário pedir.
- Ao integrar: `git fetch`, merge *fast-forward* na `main` (`git merge --ff-only`), `git push origin main`.
- Depois do merge e do push, apague a branch de feature local e remotamente (`git branch -d <branch>` + `git push origin --delete <branch>`), sem precisar perguntar.

## Documentação de bibliotecas (Context7)

Use o MCP do Context7 para buscar documentação atual sempre que o assunto for uma biblioteca, framework, SDK, API, CLI ou serviço de nuvem — inclusive os conhecidos (Spring Boot, Kotlin, Flyway, Quasar, Vue, Postgres, Render, Taskmaster…). Vale para sintaxe de API, configuração, migração de versão, debug específico de biblioteca, setup e uso de CLI. Use mesmo quando achar que sabe a resposta: o treinamento pode não refletir mudanças recentes (ex.: Spring Boot 4). Prefira o Context7 a busca na web para docs.

Não use para: refatoração, scripts escritos do zero, debug de lógica de negócio, code review ou conceitos gerais de programação.

1. Comece com `resolve-library-id` (nome da biblioteca + o que procurar), a menos que o ID já esteja no formato `/org/projeto`.
2. Escolha o melhor resultado por: nome exato, relevância da descrição, quantidade de snippets, reputação da fonte (High/Medium) e benchmark score. Se não parecer certo, tente nomes alternativos (ex.: "next.js" em vez de "nextjs"). Use IDs com versão quando a versão for mencionada.
3. `query-docs` com o ID escolhido e uma pergunta sobre **um** conceito. Se a dúvida cobrir vários conceitos distintos, faça uma chamada por conceito — consultas combinadas trazem resultados rasos — a menos que a pergunta seja sobre como eles interagem.
4. Responda com base na documentação obtida.

Se o MCP do Context7 não estiver disponível (ele está no `.mcp.json`, mas depende da variável `CONTEXT7_API_KEY` e, na nuvem, de `mcp.context7.com` liberado na rede — ver README), siga sem ele e avise quando a resposta depender de detalhes de versão.

## Estado atual

Fases 1 (data pipeline) e 2 (API de busca) prontas: sync do Scryfall, busca, detalhe, preços, erros RFC 9457 e CORS. Com o Postgres do compose no ar, `./gradlew test` passa — os testes usam o banco `searchcard_test`, separado do catálogo de desenvolvimento (`searchcard`). Para carregar o catálogo local: `SYNC_RUN_ON_STARTUP=true ./gradlew bootRun`.

Fase 3 (frontend) pronta: o projeto Quasar em `frontend/` está montado (tarefa 12) — PWA, tema e fontes do mockup, layout com cabeçalho e rodapé de atribuição, rotas `/` e `/cards/:id`, o cliente tipado da API (tarefa 13) — `cardApi` em `services/api/` (`QCLI_API_BASE_URL`), DTOs em `types/api.ts`, erros como `ApiError` — e a tela de busca (tarefa 14): estado na query string (`utils/search-state.ts`), autocomplete, filtros, tabela no desktop e gaveta no mobile — e a tela de detalhe (tarefa 15): faces, imagem com botão de virar, gráfico de preço em SVG (`utils/price-chart.ts`) e tabela de legalidade. Verificação: `npm run lint:check`, `npm run typecheck`, `npm test`, `npm run test:e2e` e `npm run build:pwa` dentro de `frontend/`.

Migração visual para o mockup Mana Bem (tarefas 18–27) pronta: tarefa 18 pronta — tema claro (tokens em `frontend/src/css/app.scss`: Lavanda, Tinta, Roxo Mana/Profundo, Amarelo Zé, as Manas), fontes Fredoka 700 e Nunito Sans (`@fontsource`), `dark: false`, campos com borda de 2px; Restrita amarela e Banida vermelha na legalidade. Tarefa 19 pronta — `AppLogo` (Zé com a coroa das Manas + "Mana Bem"; abaixo de 38 px só a gotinha), `ZeManinha` com as 5 expressões (SVGs em `frontend/src/assets/marca/`), favicon, ícones e manifest do PWA da marca, título "Mana Bem". Tarefa 20 pronta — cabeçalho com selo Beta, Sobre (diálogo) e Apoie; no detalhe, "Buscar outra carta" (desktop) ou "Busca" no cabeçalho (celular); rodapé escuro com a atribuição e o aviso de versão beta. Tarefa 21 pronta — símbolos de mana oficiais (`mana-font`, só woff2) em `ManaCost` e no indicador de cor; `RarityBadge` com o diamante da raridade. Tarefa 22 pronta — topo da busca: cartão de boas-vindas com o Zé (`SearchHero`), seletor Nome/Oracle segmentado e lista de sugestões no visual do mockup. Tarefa 23 pronta — filtros com as Manas (`ManaDrop`), "Relação com as cores" com a dica do Zé e gaveta do mobile no visual do mockup. Tarefa 24 pronta — resultados: "O Zé achou N cartas", ordenação com direção (`dir`, `SortControl`, também na gaveta e na barra do mobile), chips removíveis, tabela e cartões do mobile no visual do mockup. Tarefa 25 pronta — estados com o Zé: carregando (`SearchLoading`, esqueleto), sem resultado e erro (`ZeMessage`), também no detalhe e no 404. Tarefa 26 pronta — detalhe no visual do mockup: dica do Zé nas DFC, identidade com símbolos oficiais, faces em cartões, preço com período segmentado, legalidade em grade. Tarefa 27 pronta — revisão final: auditoria de acessibilidade com axe em todas as telas (`e2e/a11y.spec.ts`, sem violações), alvos de toque de 44 px, ícones do Quasar em SVG (sem a fonte Material Icons), precache do PWA só com as fontes latinas em woff2 (~1 MB), tokens órfãos removidos e `register-service-worker` no `package.json`. Ver `arquitetura.md` §5.1 e `frontend/README.md`.

Feedback e agradecimentos (tarefas 28–33) prontos: tarefa 28 pronta — página `/sobre` (`AboutPage`) no lugar do diálogo Sobre, link no cabeçalho (desktop) e "Sobre o projeto" no rodapé (celular), sem o "Apoie o projeto" e o `QCLI_SUPPORT_URL`; a seção Agradecimentos espera os nomes da tarefa 32 e o botão "Dar feedback" chega com a tarefa 31. Tarefa 29 pronta — `POST /api/feedback` (pacote `feedback`, migração `V5__feedback.sql`): validação, armadilha `website` para robôs, limite por IP em memória (429 com `Retry-After`; IP real pelo header `CF-Connecting-IP` do Cloudflare, `ClientIpResolver` — o `X-Forwarded-For` no Render traz um servidor do Cloudflare diferente a cada pedido) e CORS com `POST` só nessa rota. Tarefa 31 pronta — diálogo `FeedbackDialog` (cabeçalho e página Sobre; tela cheia no celular), `feedbackApi` (90 s de espera, para o backend que acorda), erro com o Zé "ops" e "Tentar de novo" sem perder o texto. Tarefa 32 pronta — `GET /api/thanks` (nomes aprovados à mão, uma vez cada, cache de 5 min) na seção Agradecimentos da página Sobre; moderação por SQL em `docs/feedback.md`. Tarefa 30 pronta — cópia de cada feedback numa issue de um repositório privado do GitHub (`feedback/github/`: evento depois do commit, `@Async`, texto do usuário em blocos de código; falha só vai para o log), ligada por `FEEDBACK_GITHUB_TOKEN` e `FEEDBACK_GITHUB_REPO`. Tarefa 33 pronta — decisão registrada no PRD (§3.4 e §7: o feedback é anônimo, não é conta; o catálogo é que é reconstruível), mockup com nomes de exemplo e a promessa "pode aparecer", nota de privacidade no diálogo e nos agradecimentos. Moderação e ligação do GitHub em `docs/feedback.md`. Nos testes o pool do Hikari é 3 (`src/test/resources/config/application.properties`): cada contexto em cache abre o seu, e com 10 os contextos passavam das 100 conexões do Postgres. Depois, o botão e o diálogo viraram "Opine" (título "Conta pra gente"), "Texto Oracle" virou "Texto da carta" ("Texto" no seletor do celular); a barra das cinco Manas no cabeçalho foi testada e saiu (voltou a linha lilás de 1 px).

Cartas em português (tarefas 34–41): tarefa 34 pronta — decisão no PRD §3.5 e na `arquitetura.md` (§4.5.1 com as medições do All Cards; propostas das tarefas 35–39 em §4.3, §4.4, §4.6, §5.1 e §6).

Fase 4, testes e tuning (tarefa 16) prontos: migração V4 (índices de ordenação por nome e `jsonb_path_ops` na legalidade), relevância por face na busca por nome, testes de ponta a ponta (`CatalogEndToEndTests`) e de relevância (`SearchRelevanceTests`), E2E do frontend com Playwright (`frontend/e2e/`) e teste de carga k6 (`perf/search-load.js`). Medições e limites conhecidos em `docs/performance.md`.

Deploy (tarefa 17): Blueprint `render.yaml` (Postgres pago `0.1c-256mb` + backend Docker e static site no plano gratuito, Virginia), `Dockerfile` com CDS para subir rápido com 0,1 CPU, `DATABASE_URL` do Render convertida para JDBC (`common/DatabaseUrlEnvironmentPostProcessor`), `server.port=${PORT:8080}`. No ar: site em `https://mtg-card-search-web.onrender.com`, API em `https://mtg-card-search-lt1p.onrender.com/api` (o Render pôs sufixo no backend; o nome puro é de outro serviço). Passo a passo e limites dos serviços gratuitos em `docs/deploy-render.md`. Ver `arquitetura.md` §3 e §5.
