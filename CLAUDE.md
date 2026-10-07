# CLAUDE.md

MTG Card Search — busca e consulta de cartas de Magic (PRD v4: *Search Only, One Card = One Result*).

## Documentação de referência

- **Requisitos de produto:** @PRD.md
- **Arquitetura:** @arquitetura.md

Consulte esses dois documentos antes de implementar qualquer funcionalidade. O PRD é a fonte da verdade para requisitos; a arquitetura detalha módulos, camadas e infraestrutura derivados dele e marca como **proposta** o que o PRD não define.

## Pontos que não podem ser esquecidos

- **Escopo:** só busca + detalhe de carta. Nada de printings/comparação por edição, coleção, decks, alocação, contas/login, buscas salvas ou monetização. Não adicione Spring Security nem tabelas de usuário.
- **Uma carta = um resultado:** a ingestão usa o bulk **Oracle Cards** do Scryfall, não o Default Cards. Não há filtro por set.
- **Stack:** Kotlin + Spring Boot 4.x (Spring Web, Spring Data JPA), PostgreSQL 16+ com `pg_trgm`, Flyway, Quasar (Vue 3 + TS) no frontend.
- **Layout:** o backend fica na raiz do repo, pacote `com.victor.mtgcardsearch` (sem `_`; nome do projeto: `mtg-card-search`), organizado por feature (`card`, `price`, `sync`, `common`). O frontend vai em `frontend/`.
- **Migrações:** SQL versionado em `src/main/resources/db/migration/`. Nunca edite uma migração já aplicada; `git pull` antes de criar uma nova.
- **Frontend:** siga o mockup `docs/mockup/mockup.html` (4 telas: busca e detalhe, desktop e mobile; interface em português). Detalhes e lacunas do backend em `arquitetura.md` §5.1.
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

Se o MCP do Context7 não estiver disponível (ele é configurado por usuário — ver README), siga sem ele e avise quando a resposta depender de detalhes de versão.

## Estado atual

Fase 1 (data pipeline) pronta: entidades e repositórios (`card`, `price`), cliente do Scryfall e job de sync (`sync`), migrações V1 e V2. Com o Postgres do compose no ar, `./gradlew test` passa — os testes usam o banco `searchcard_test`, separado do catálogo de desenvolvimento (`searchcard`). Para carregar o catálogo local: `SYNC_RUN_ON_STARTUP=true ./gradlew bootRun`. Próximo: serviços e API de busca (tarefas 7–11). Ver `arquitetura.md` §3 e §4.5.
