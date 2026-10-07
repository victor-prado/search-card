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
- **Scryfall:** a busca do usuário nunca chama o Scryfall — só o job de sync. Toda requisição leva `User-Agent` e `Accept`. A UI precisa de atribuição ao Scryfall, crédito do artista e imagens sem alteração; preço é sempre estimativa.

## Documentação de bibliotecas (Context7)

Use o MCP do Context7 para buscar documentação atual sempre que o assunto for uma biblioteca, framework, SDK, API, CLI ou serviço de nuvem — inclusive os conhecidos (Spring Boot, Kotlin, Flyway, Quasar, Vue, Postgres, Render, Taskmaster…). Vale para sintaxe de API, configuração, migração de versão, debug específico de biblioteca, setup e uso de CLI. Use mesmo quando achar que sabe a resposta: o treinamento pode não refletir mudanças recentes (ex.: Spring Boot 4). Prefira o Context7 a busca na web para docs.

Não use para: refatoração, scripts escritos do zero, debug de lógica de negócio, code review ou conceitos gerais de programação.

1. Comece com `resolve-library-id` (nome da biblioteca + o que procurar), a menos que o ID já esteja no formato `/org/projeto`.
2. Escolha o melhor resultado por: nome exato, relevância da descrição, quantidade de snippets, reputação da fonte (High/Medium) e benchmark score. Se não parecer certo, tente nomes alternativos (ex.: "next.js" em vez de "nextjs"). Use IDs com versão quando a versão for mencionada.
3. `query-docs` com o ID escolhido e uma pergunta sobre **um** conceito. Se a dúvida cobrir vários conceitos distintos, faça uma chamada por conceito — consultas combinadas trazem resultados rasos — a menos que a pergunta seja sobre como eles interagem.
4. Responda com base na documentação obtida.

Se o MCP do Context7 não estiver disponível (ele é configurado por usuário — ver README), siga sem ele e avise quando a resposta depender de detalhes de versão.

## Estado atual

Bootstrap do Spring + `build.gradle.kts` (Spring Boot 4.1.1, Kotlin 2.3, Java 21) e `gradlew` — o projeto compila (`./gradlew build`). Há `docker-compose.yml` (Postgres local) e a migração `V1__catalog.sql`. O datasource está configurado (tarefa 2): com o Postgres no ar, `./gradlew test` passa e o Flyway aplica a V1. Ver `arquitetura.md` §3.
