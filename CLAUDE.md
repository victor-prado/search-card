# CLAUDE.md

Mana Bem (projeto `mtg-card-search`) — busca e consulta de cartas de Magic, em beta com usuários reais. Uma carta = um resultado.

## Documentação de referência

- **Visão do produto:** @docs/produto/visao.md — princípios, o que está fora e por quê. Features novas entram como propostas em `docs/produto/propostas/` (índice em `docs/produto/README.md`).
- **Arquitetura:** @arquitetura.md

Consulte esses dois documentos antes de implementar qualquer funcionalidade. A visão é a fonte da verdade para o produto; a arquitetura descreve como o sistema é. O PRD v4 (`docs/produto/historico/prd-v4.md`) é só histórico: as citações "PRD §x" apontam para ele.

## Pontos que não podem ser esquecidos

- **Escopo:** o que está dentro e fora é da [visão](docs/produto/visao.md). Hoje: busca, detalhe de carta e o feedback anônimo. Contas/login, coleção, decks e monetização são "ainda não" — só entram por uma proposta aprovada; impressões/comparação por edição, buscas salvas e Spring Security são "não". Sem proposta aprovada, não adicione tabelas de usuário nem autenticação.
- **Uma carta = um resultado:** a ingestão usa o bulk **Oracle Cards** do Scryfall, não o Default Cards. Não há filtro por set. Cartas em português (PRD §3.5): só a tradução oficial, uma por carta, tirada do bulk **All Cards** num sync separado e no máximo semanal; nada de tradução automática.
- **Stack:** Kotlin + Spring Boot 4.x (Spring Web, Spring Data JPA), PostgreSQL 16+ com `pg_trgm`, Flyway, Quasar (Vue 3 + TS) no frontend.
- **Layout:** o backend fica na raiz do repo, pacote `com.victor.mtgcardsearch` (sem `_`; nome do projeto: `mtg-card-search`), organizado por feature (`card`, `price`, `sync`, `common`). O frontend vai em `frontend/`.
- **Migrações:** SQL versionado em `src/main/resources/db/migration/`. Nunca edite uma migração já aplicada; `git pull` antes de criar uma nova.
- **Frontend:** siga o mockup `docs/mockup/mockup.html` (as telas de busca, detalhe, sem resultado, carregando e Sobre, no desktop e no celular, e o diálogo "Opine"; interface em português) e a identidade visual Joinha em `docs/marca/` (gota verde com um sinal de certo e as cinco cores em bolinhas, paleta Mata e sol, Baloo 2; sem mascote). SVGs e PNGs da marca são gerados por `docs/marca/gerar-marca.py` e `gerar-png.mjs` — não edite à mão. Identidades antigas ficam em `docs/marca/historico/` e `docs/mockup/historico/`, só como registro. Decisões de tela em `arquitetura.md` §5.
- **Scryfall:** a busca do usuário nunca chama o Scryfall — só o job de sync. Toda requisição leva `User-Agent` e `Accept`. A UI precisa de atribuição ao Scryfall, crédito do artista e imagens sem alteração; preço é sempre estimativa.

## Fluxo de git

- O Render publica a `main` em produção (PRD §7) e a `staging` em homologação: nunca trabalhe direto nelas. Cada tarefa vai numa branch `feat/...`.
- Um commit por tarefa do Taskmaster. Commit, merge e push só quando o usuário pedir.
- O CI (`.github/workflows/ci.yml`) roda os testes do backend e do frontend a cada push, e o Render só publica a `main` com ele verde (`autoDeployTrigger: checksPass`, `docs/deploy-render.md`). Antes de integrar, confira o CI verde no último commit da branch.
- Ao integrar, em dois passos, sempre *fast-forward* (`git merge --ff-only`), depois de `git fetch`:
  1. **Homologação:** a branch de feature na `staging`, `git push origin staging`. O Render publica o staging quando o CI fica verde; o usuário confere no site de homologação (`docs/deploy-render.md`, "Staging").
  2. **Produção:** só quando o usuário aprovar, a `main` na `staging`, `git push origin main`. Assim a `main` é sempre algo que já rodou no staging.
  Mudança só em documentação (`docs/`, `*.md`, `.taskmaster/`) pode ir para as duas de uma vez: nem o staging nem a produção são reconstruídos por ela.
  Depois de cada push, confira que backend e site publicaram: o Render decide pelos arquivos do **último** commit do push, e um serviço cujos arquivos só mudaram em commits anteriores não é reconstruído — avise o usuário para fazer *Manual Deploy* dele (`docs/deploy-render.md`).
- Depois do merge e do push, apague a branch de feature local e remotamente (`git branch -d <branch>` + `git push origin --delete <branch>`), sem precisar perguntar.

## Documentação de bibliotecas (Context7)

Use o MCP do Context7 sempre que o assunto for uma biblioteca, framework, SDK, API, CLI ou serviço de nuvem — inclusive os conhecidos (Spring Boot, Kotlin, Flyway, Quasar, Vue, Postgres, Render, Taskmaster…): sintaxe, configuração, migração de versão, debug específico, setup e CLI. Use mesmo quando achar que sabe: o treinamento pode não refletir mudanças recentes (ex.: Spring Boot 4). Prefira-o à busca na web. Não use para refatoração, scripts do zero, lógica de negócio, code review ou conceitos gerais.

1. `resolve-library-id` (nome + o que procurar), a menos que o ID já venha como `/org/projeto`.
2. Escolha pelo nome exato, relevância, quantidade de snippets, reputação (High/Medium) e benchmark; tente nomes alternativos se não parecer certo; use o ID com versão quando a versão importar.
3. `query-docs` com **um** conceito por chamada (vários conceitos, várias chamadas — a não ser que a dúvida seja como eles interagem), e responda com base no que veio.

Sem o MCP (depende de `CONTEXT7_API_KEY` e, na nuvem, de `mcp.context7.com` liberado — ver README), siga sem ele e avise quando a resposta depender de detalhes de versão.

## Onde registrar o quê

Este arquivo é lido em toda sessão: guarde aqui só como trabalhar e o estado atual. O CI avisa se ele passar de 1.200 palavras.

- **`CLAUDE.md`:** regras, convenções, comandos e o "Estado atual" em poucas linhas. Uma mudança reescreve a linha que mudou; não acrescente parágrafo nem "tarefa N pronta".
- **`arquitetura.md`:** como o sistema **é**. Reescreva o trecho que mudou, sem "antes era X, agora é Y" e sem números de tarefa novos.
- **Por que algo foi decidido:** na proposta da feature (`docs/produto/propostas/`, seção "Decisões"); mudança de princípio ou de escopo, na visão.
- **O que foi feito em cada tarefa:** na mensagem do commit e nos detalhes da tarefa no Taskmaster.
- **Medições, operação e passo a passo:** em `docs/` (`performance.md`, `deploy-render.md`, `feedback.md`…).
- **O que deixou de valer:** em `docs/historico/` (ou no `historico/` da pasta), sem editar depois.

## Estado atual

Em beta, com usuários. Reescreva esta seção quando algo mudar; não acrescente histórico (ver "Onde registrar o quê").

- **No ar:** produção em `https://mtg-card-search-web.onrender.com` (API em `https://mtg-card-search-lt1p.onrender.com/api`) e homologação em `https://mtg-card-search-web-staging.onrender.com` (API em `https://mtg-card-search-staging.onrender.com/api`), no Render pelo `render.yaml`. Planos, staging e operação em `docs/deploy-render.md`.
- **Backend:** sync diário do Oracle Cards e, no máximo semanal, das traduções oficiais em português (All Cards), e a cotação do dólar do Banco Central; busca por nome e por texto em inglês ou português, sem acento; detalhe com faces, legalidade e tradução; histórico de preço; feedback anônimo com cópia em issues do GitHub e agradecimentos; métricas de uso e comportamento só em totais, com resumo semanal (`docs/uso.md`). Migrações V1–V10.
- **Frontend:** PWA Quasar na identidade Joinha, com as telas do mockup, preço em reais (o dólar convertido pela PTAX), seletor Inglês/Português no detalhe, página Sobre e diálogo "Opine"; aviso de visita e eventos de comportamento em lote; faixa "Homologação" só no staging (`QCLI_ENVIRONMENT=staging`).
- **Verificação:** com o Postgres do `docker compose` no ar, `./gradlew test` (banco `searchcard_test`). Em `frontend/`: `npm run lint:check`, `npm run typecheck`, `npm test`, `npm run test:e2e` e `npm run build:pwa`. O CI roda tudo a cada push. Catálogo local: `SYNC_RUN_ON_STARTUP=true ./gradlew bootRun`.
- **Em aberto:** crescimento do `price_history` perto do limite de 1 GB do banco (`arquitetura.md` §6), cartas que somem do bulk (§4.5).
