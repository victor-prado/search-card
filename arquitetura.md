# Arquitetura — MTG Card Search

> Descreve como o projeto está organizado: módulos, camadas, fluxo de dados e infraestrutura. O que o produto deve ser está na [visão](docs/produto/visao.md) e nas [propostas](docs/produto/README.md); em caso de conflito, a visão vence. As citações "PRD §x" apontam para o [PRD v4](docs/produto/historico/prd-v4.md), a referência de produto até 2026-10-20, hoje só histórico.

---

## 1. Visão geral

Ferramenta de busca e consulta de cartas de Magic: The Gathering, sem anúncios e sem conta de usuário. Para cada carta mostra oracle text, **uma** imagem e **um** preço representativos (a impressão canônica escolhida pelo Scryfall), tabela de legalidade em todos os formatos e a tendência de preço.

**Uma carta = um resultado.** Não há navegador de impressões, comparação por edição, coleção, decks, login nem monetização (PRD §3.3). Quando a carta foi impressa em português, ela guarda **uma** tradução oficial (nome, tipo e texto impressos), como atributo da carta e não como impressão (PRD §3.5, tarefas 34–41).

```text
┌──────────────────────┐    HTTPS/JSON     ┌───────────────────────────────┐   JDBC   ┌──────────────────┐
│  Frontend (PWA)      │ ────────────────▶ │  Backend                      │ ───────▶ │  PostgreSQL 16+  │
│  Quasar · Vue 3 · TS │ ◀──────────────── │  Kotlin · Spring Boot 4.x     │ ◀─────── │  pg_trgm         │
└──────────────────────┘   (sem auth)      └──────────────┬────────────────┘          └──────────────────┘
                                                          │ job diário (bulk)
                                                          ▼
                                                 ┌──────────────────┐
                                                 │  Scryfall API    │
                                                 │  Oracle Cards    │
                                                 └──────────────────┘
```

Princípios centrais:

1. **A busca do usuário nunca vai ao Scryfall.** O Scryfall só é acessado pelo job de sincronização; todo o resto lê do Postgres local.
2. **O catálogo é um cache reconstruível.** Não existe conta de usuário; perder o catálogo significa rodar o sync de novo (PRD §7). Os dados não reconstruíveis são o histórico de `price_history` e o feedback dos usuários (`feedback`, tarefa 29, com cópia em issues do GitHub — tarefa 30) — por isso o Postgres está num plano pago, sem expiração. O feedback é um formulário anônimo (sem conta, login, e-mail nem IP), não uma tabela de usuário, então não fere o escopo (PRD §3.4).
3. **A base precisa permitir as features futuras sem reescrever a busca** (contas, coleção, decks — PRD §6 "Future"), mas nada delas é construído agora.

---

## 2. Stack

| Camada | Tecnologia |
|---|---|
| Frontend | Quasar Framework (Vue 3 + TypeScript), PWA / mobile web |
| Backend | Kotlin, Spring Boot 4.x (linha 4.1.x) — Spring Web, Spring Data JPA. **Sem Spring Security** |
| Build | Gradle (wrapper 9.7.1) |
| Banco | PostgreSQL 16+, extensão `pg_trgm` (nome e oracle text) |
| Migrações | Flyway (SQL versionado em `src/main/resources/db/migration/`, aplicado no deploy) |
| Ingestão | Job `@Scheduled` diário, bulk **Oracle Cards** do Scryfall (JSON Lines com gzip), parse linha a linha em streaming (Jackson), upserts em lote |
| Hospedagem | Render (web service + Postgres gerenciado no mesmo projeto) |
| Dev local | Docker Compose com Postgres de versão fixada |
| Tarefas | GitHub Issues (PRD §7) + Taskmaster (`.taskmaster/`) |

---

## 3. Estrutura do repositório

**Estado atual:**

```text
search-card/
├── src/main/kotlin/com/victor/mtgcardsearch/   # card · price · sync · common (ver §4)
├── src/main/resources/
│   ├── application.properties
│   └── db/migration/                   # V1__catalog.sql · V2__sync.sql · V3__card_stats.sql · V4__search_indexes.sql · V5__feedback.sql · V6__card_translations.sql · V7__card_translations_artist.sql · V8__card_translations_text_index.sql
├── src/test/kotlin/…                   # testes (banco searchcard_test), incl. ponta a ponta e relevância
├── perf/search-load.js                 # teste de carga (k6) — ver docs/performance.md
├── frontend/                           # Quasar (ver §5): telas de busca e de detalhe
│   ├── src/ · src-pwa/ · public/icons/
│   ├── quasar.config.ts                # modo PWA (GenerateSW), router history, porta 9000
│   ├── e2e/ · playwright.config.ts     # testes E2E (Playwright, API simulada), desktop e mobile
│   └── .env.example                    # QCLI_API_BASE_URL
├── docker-compose.yml                  # Postgres 17 (lê POSTGRES_* do .env)
├── Dockerfile · .dockerignore · render.yaml   # imagem do backend (CDS) e Blueprint do Render — ver §7
├── .github/workflows/ci.yml            # CI (testes do backend e do frontend a cada push) — ver §7
├── build.gradle.kts · settings.gradle.kts · gradlew
├── docs/mockup/mockup.html             # mockup do frontend: 11 telas + diálogo de feedback (desktop e mobile), identidade Joinha — ver §5.1
├── docs/mockup/historico/              # mockups anteriores: mockup-arcana.html (Gota Arcana, tarefas 42–51) e mockup-ze.html (Zé Maninha, tarefas 18–41)
├── docs/marca/                         # identidade Joinha; a Gota Arcana e a do Zé em docs/marca/historico/
├── docs/banco-local.md · docs/performance.md   # banco local · medições e relevância da busca (Fase 4)
├── docs/feedback.md                    # moderação do feedback: conectar no banco do Render e aprovar nomes
├── .taskmaster/
├── .env.example
├── docs/produto/                       # visão do produto, propostas por feature e o PRD v4 (histórico)
├── arquitetura.md · CLAUDE.md · README.md
```

Convenção de nomes: o repositório se chama `search-card`, mas o nome canônico do projeto é **`mtg-card-search`** — usado em `rootProject.name`, `spring.application.name` e no serviço do Render. O package Kotlin é `com.victor.mtgcardsearch` (só minúsculas, sem `_`, conforme a convenção do Kotlin).

**Estrutura alvo** (proposta) — o backend fica na raiz, como já está; o frontend entra em uma subpasta:

```text
search-card/
├── src/main/kotlin/com/victor/mtgcardsearch/     # backend (ver §4)
├── src/main/resources/db/migration/              # V1__catalog.sql, V2__…
├── frontend/                                     # Quasar (ver §5)
├── docker-compose.yml                            # Postgres local (versão fixada)
├── build.gradle.kts · settings.gradle.kts · gradlew
├── .env.example                                  # placeholders; .env real é gitignored
└── docs/ · .taskmaster/ · arquitetura.md · CLAUDE.md
```

---

## 4. Backend

### 4.1 Organização por funcionalidade (proposta)

Pacotes por feature, cada um com suas camadas `api` (controllers/DTOs) → `service` → `repository`/`domain`:

```text
com.victor.mtgcardsearch
├── card/      # cached_cards + card_faces: busca, autocomplete, detalhe
├── price/     # price_history: endpoint de tendência
├── sync/      # job Scryfall: manifesto bulk, download, parse em streaming, upsert, snapshot de preço
├── feedback/  # "Opine": recebe e guarda o que o usuário escreveu, com limite por IP
└── common/    # erros, paginação, configuração (CORS, Scryfall client), utilitários
```

Não existem pacotes `auth`, `user`, `collection`, `deck`, `allocation` nem `importexport` — tudo isso foi cortado no PRD v4.

### 4.2 Responsabilidades dos módulos

| Módulo | Responsabilidade principal | Tabelas |
|---|---|---|
| `sync` | Baixa o bulk **Oracle Cards** (uma linha por carta única, já colapsada na impressão representativa — **não** o Default Cards). Upsert em lote de cartas e faces, grava o snapshot diário de preço. Envia `User-Agent` e `Accept` em toda chamada ao Scryfall. Num segundo job, no máximo semanal, lê o bulk **All Cards** só para guardar a tradução oficial em português de cada carta (§4.5.1, tarefa 35). | `cached_cards`, `card_faces`, `price_history`, `card_translations` |
| `card` | Autocomplete < 200 ms (`pg_trgm` sobre `name`), busca por oracle text, filtros estruturados, ordenação, detalhe com todas as faces e a tabela de legalidade crua do Scryfall. | `cached_cards`, `card_faces` |
| `price` | Série histórica de preço da impressão representativa para o gráfico de tendência. | `price_history` |
| `feedback` | Recebe o diálogo "Opine" (`POST /api/feedback`): valida, limita envios por IP (em memória) e grava; depois do commit, em outra thread, copia cada um para uma issue num repositório privado do GitHub (tarefa 30, `feedback/github/`). Lista os nomes aprovados à mão para os agradecimentos (`GET /api/thanks`, tarefa 32). | `feedback` |
| `common` | Tratamento de erros, paginação, CORS para a origem do frontend, `/health` (Actuator). | — |

### 4.3 API (proposta)

Sem autenticação. Prefixo `/api`. Só leitura, menos o envio de feedback.

| Método e rota | Descrição |
|---|---|
| `GET /api/cards/autocomplete?q=&limit=` | `[{id, name, typeLine, manaCost}]` (tipo e custo aparecem na sugestão, como no mockup): primeiro os nomes que começam com `q`, depois os parecidos (trigram); `limit` padrão 10, máx. 25. Alvo < 200 ms; o frontend faz debounce. Casa também com o nome em português, sem acento (tarefa 36): cada item traz `printedName` (`null` sem tradução) e `matchedLang` (`en` \| `pt`, qual dos nomes casou), sem repetir a carta quando os dois casam; os prefixos dos dois idiomas vêm juntos, em ordem alfabética do nome que casou. |
| `GET /api/cards/search` | Busca paginada. Parâmetros: `q` (nome, fuzzy), `text` (oracle text; todos os termos, `"frase entre aspas"`), `colors` + `colorMatch`, `identity` + `identityMatch`, `type` (todos os termos), `cmcMin`, `cmcMax`, `rarity` (uma ou mais), `format` (+ `legality`, padrão `legal`), `sort` (`relevance` — padrão com `q` \| `name` — padrão sem `q` \| `cmc` \| `price` \| `released`), `dir`, `page`, `size` (1–100, padrão 20). `q` casa com o nome em inglês ou em português (tarefa 36; a relevância é a melhor das duas) e cada item traz `printedName` (`null` sem tradução); `sort=name` continua pelo nome em inglês. `text` procura também no texto impresso em português, sem acento (tarefa 41): todos os termos no Oracle em inglês **ou** todos no texto em português — "damage dano" não acha nada. |
| `GET /api/cards/{id}` | Detalhe: campos da carta (incl. poder/resistência, lealdade, defesa), faces ordenadas por `face_index`, `legalities` na ordem de popularidade no Brasil (Commander, Pauper, Standard, Modern, Pioneer, Legacy…; formatos novos no fim, em ordem alfabética — `FORMAT_ORDER` em `CardDetailService`, tarefa 61), imagem, artista, preço, `setCode`. Aceita também o `oracle_id`. 404 se não existir. `translations` (tarefa 37) = `{pt: {printedName, printedTypeLine, printedText, faces[{index, printedName, printedTypeLine, printedText, imageUrl}], imageUrl, artist, setCode, releasedAt}}`, ou `{}` sem tradução — o formato aceita outro idioma depois sem mudar a API. As faces têm o mesmo `index` de `faces`; `imageUrl` nulo = só placeholder no Scryfall, fica a imagem em inglês. Qualquer campo pode faltar numa impressão (a de Fire // Ice em português só tem os nomes). |
| `GET /api/cards/{id}/prices?days=` | `[{date, priceUsd}]` dos últimos `days` dias (padrão 90, máx. 3650), hoje incluído (UTC), do mais antigo ao mais novo. Aceita também o `oracle_id`. 404 se a carta não existir; `[]` se não houver histórico. |
| `POST /api/feedback` | Corpo JSON `{usage, message, name, website}`, todos opcionais: pelo menos `usage` ou `message` com texto (até 2000 caracteres cada), `name` até 60. Espaços nas pontas são cortados e campo em branco vira `null`. `201` sem corpo; `400` com o que corrigir; `429` com `Retry-After` depois de 5 envios do mesmo IP em 1 hora (`FEEDBACK_RATE_LIMIT_MAX` / `_WINDOW`). `website` é uma armadilha para robôs (escondida no formulário): preenchida, a resposta é `201` e nada é gravado. |
| `GET /api/thanks` | `["Ana", "Bruno"]`: os nomes aprovados à mão (`thanks_approved`) para os agradecimentos da página Sobre, uma vez cada (sem diferenciar maiúsculas), na ordem do primeiro feedback aprovado de cada pessoa. `Cache-Control: public, max-age=300`. Moderação em [`docs/feedback.md`](docs/feedback.md). |
| `GET /actuator/health` | Health check do Render. |

Notas:

- **Erros** no formato RFC 9457 (`application/problem+json`: `type`, `title`, `status`, `detail`, `instance`): 400 para filtro, paginação ou parâmetro inválido (o `detail` diz o que corrigir), 404 para carta ou rota inexistente, 500 genérico (detalhes só no log). Ver `common/api/ApiExceptionHandler.kt`.
- **CORS** só em `/api/**`, para as origens de `CORS_ALLOWED_ORIGINS` (separadas por vírgula), métodos `GET`/`HEAD`/`OPTIONS`, sem credenciais; em `/api/feedback`, `POST`/`OPTIONS` com o header `Content-Type`.
- **IP do cliente** (limite do feedback): no Render, todo pedido passa pelo Cloudflare e pelo balanceador do Render, então o endereço da conexão — e o último IP público do `X-Forwarded-For` — é um servidor do Cloudflare que muda a cada pedido (em produção, 7 envios seguidos passaram). O IP vem do header `CF-Connecting-IP`, que o Cloudflare preenche e sobrescreve se o cliente mandar um (`feedback/api/ClientIpResolver.kt`, `FEEDBACK_CLIENT_IP_HEADER`); sem ele (local, testes), o endereço da conexão, com o `RemoteIpValve` do Tomcat (`server.forward-headers-strategy=native`) pulando só proxies de rede privada (`FeedbackClientIpTests`). O IP fica só na memória do limitador: nunca vai para o banco nem para o log.
- **Resposta paginada** da busca: `{content, page, size, totalElements, totalPages}` (`page` começa em 0); cada item traz o `layout` (para o selo DFC da lista). Datas em ISO (`2026-10-07`), preços como número.
- **Sem filtro por edição** (PRD §3.1): com uma impressão por carta, filtrar por set não significaria o que o jogador espera.
- Filtro de legalidade usa o índice GIN em `legalities`, ex.: `legalities @> '{"commander":"legal"}'`.
- Filtros de cor/identidade operam sobre os arrays JSONB (`colors`, `color_identity`), com três modos (`colorMatch` / `identityMatch`): `exact`, `at_least` (`@>`) e `at_most` (`<@`). Padrões como no Scryfall: cores = `at_least` (`c:`), identidade = `at_most` (`id:` — o que cabe num deck de Commander). `C` = incolor.
- **Ordenar por data de lançamento** exige a data da impressão representativa, que não está no schema do PRD. Proposta: coluna `released_at DATE` em `cached_cards` (vem no próprio objeto do Oracle Cards).

### 4.4 Busca

- **Nome:** `pg_trgm` (similaridade de palavra `<%`, ou `ILIKE` para prefixo) sobre `idx_cards_name_trgm`. Tolerante a erro de digitação. A ordenação por relevância trata cada face (partes do nome separadas por ` // `) como um nome: "stomp" traz Bonecrusher Giant // Stomp primeiro (`NameMatch` em `common/Sql.kt`; casos em `docs/performance.md`).
- **Nome em português** (tarefa 36, `BilingualNameMatch` em `common/Sql.kt`): o mesmo casamento sobre `card_translations.printed_name`, sem diferenciar acentos (~40% dos nomes em português têm acento): extensão `unaccent` com uma função imutável (`f_unaccent`) para poder entrar no índice GIN trigram. As cartas candidatas vêm de um `UNION` dos dois índices (um `OR` entre as tabelas impediria os dois de serem usados); cada critério da ordenação por relevância pega o melhor dos dois nomes. Casos: "raio" → Lightning Bolt, "contramagica" → Counterspell, "anel solar" → Sol Ring, "pisar" → Bonecrusher Giant // Stomp (`SearchRelevanceTests`). Custa 3–4× a busca só em inglês nas consultas amplas, ainda na casa dos 20 ms (`docs/performance.md`).
- **Texto em português** (tarefa 41, V8, `BilingualNameMatch.textWhere`): o modo texto procura os termos no Oracle em inglês ou, sem acento, em `card_translations.printed_text` (índice `idx_card_translations_text_trgm`, 6,7 MB), com o mesmo `UNION` de ids do nome. Os idiomas não se misturam numa busca. Custa ~2× a busca só em inglês (13 → 22 ms em "draw a card"; "compre um card", 26 ms; "dano", 44 ms, localmente). Umas poucas traduções trazem o texto em inglês no lugar do português (dado do Scryfall, ex.: Runaway Boulder) e aparecem nas duas buscas.
- **Ordenação e legalidade** (V4, Fase 4): `idx_cards_name_sort (name, id)` serve a busca sem filtro e qualquer busca por nome; `idx_cards_legalities` usa `jsonb_path_ops`. Medições em [`docs/performance.md`](docs/performance.md).
- **Oracle text:** o schema do PRD indexa `oracle_text` com trigram (`idx_cards_oracle_text_trgm`), o que atende buscas por trecho (`ILIKE '%draw a card%'`). Se a relevância de frases em linguagem natural ("cartas que compram ao entrar") se mostrar insuficiente (na Fase 4 o trigram respondeu em ~12 ms e as frases funcionaram), adicionar em nova migração uma coluna `tsvector` gerada + índice GIN — sem mudar a API.
- **Faces:** cartas DFC/split/adventure podem ter `oracle_text` nulo no nível da carta (o texto fica nas faces). O sync deve preencher `cached_cards.oracle_text` com a concatenação dos textos das faces para que a busca as encontre; o detalhe continua lendo `card_faces`.

### 4.5 Fluxo de sincronização

```text
@Scheduled (diário)
  ├─ GET https://api.scryfall.com/bulk-data  (User-Agent + Accept)
  │    └─ pega a entrada type = "oracle_cards"
  ├─ se updated_at não mudou desde o último sync → encerra
  ├─ stream do jsonl_download_uri (.jsonl.gz, ~25 MB compactado; uma carta por linha — nunca carregar inteiro em memória)
  │    └─ para cada carta:
  │         mapear campos → cached_cards; card_faces[] → card_faces
  │         acumular lote → upsert a cada ~1.000 (ON CONFLICT (id) DO UPDATE)
  ├─ upsert em price_history (card_id, CURRENT_DATE, price_usd)  — UNIQUE(card_id, captured_at) torna idempotente
  └─ log de resultado (cartas processadas, duração, erro)
```

Decisões (implementadas na tarefa 6 — `sync/service/ScryfallSyncService.kt`, migração `V2__sync.sql`):

- **Controle de execução:** tabela `sync_runs` (início, fim, status, `source_updated_at`, contagens, erro). O sync é pulado quando o `updated_at` do bulk não é mais novo que o do último sync com `SUCCESS` — isso sobrevive a reinícios. Execuções concorrentes são barradas por `pg_try_advisory_xact_lock`.
- **Transação única:** o sync inteiro (download, upserts, snapshot de preço, registro em `sync_runs`) roda numa transação; uma falha deixa o catálogo anterior intacto e grava uma linha `FAILED`. Com o volume real (~35 mil cartas) leva ~11 s.
- **Mudança de impressão representativa:** upsert por `oracle_id` (`ON CONFLICT (oracle_id)`), que atualiza `id`; as FKs de `card_faces` e `price_history` têm `ON UPDATE CASCADE` (V2), então o histórico de preço acompanha a nova impressão.
- **Extras fora do catálogo:** objetos que não são cartas de jogo — layouts `art_series`, `token`, `double_faced_token`, `emblem`, `planar`, `scheme`, `vanguard`, `front_card` (~4 mil no bulk) — são ignorados, como a busca padrão do Scryfall faz. Nenhum é legal em formato algum.
- **Campos de cartas com faces:** quando faltam no nível da carta (transform / modal DFC), `mana_cost`, `oracle_text` (faces unidas por `\n//\n`), `colors` (união das faces), imagem e artista vêm das faces.
- **Faces:** substituídas a cada lote (delete + insert).
- **`cmc` = `NUMERIC(10,2)`** (V2): Gleemax tem mana value 1.000.000.
- **Snapshot de preço:** data = `updated_at` do bulk (UTC); só cartas com `price_usd`; idempotente no mesmo dia.

Em aberto:

- **Cartas que somem do bulk** (raro): o upsert não remove nada. Definir se ficam como estão ou se são apagadas ao fim do sync.

### 4.5.1 Traduções em português (tarefa 35)

Só o bulk **All Cards** tem as impressões em outros idiomas (o Oracle Cards e o Default Cards não têm). Medido em 2026-10-15: 401 MB compactado, 3 GB aberto, 546 mil linhas, das quais 39,6 mil em português (`lang = "pt"`). Cada impressão traz `printed_name`, `printed_type_line` e `printed_text`, também por face (`card_faces[]`), e o `oracle_id` liga a tradução à carta do catálogo.

```text
depois de um sync do catálogo, se o último sync de traduções com sucesso tem mais de TRANSLATION_SYNC_MAX_AGE (7 dias)
  ├─ GET /bulk-data → entrada type = "all_cards"
  ├─ stream do .jsonl.gz; linha sem "lang":"pt" é descartada antes do parse (pouca CPU no Render)
  │    └─ oracle_id fora do catálogo ou layout ignorado (§4.5) → descarta
  ├─ por carta, a melhor impressão em português:
  │    nome traduzido (printed_name ≠ nome inglês) > com texto > com imagem real > mais recente
  └─ numa transação própria: substitui card_translations inteira (delete + insert em lote)
```

Decisões (implementadas na tarefa 35 — `sync/service/TranslationSyncService.kt`, `TranslationRecord.kt`, migração `V6__card_translations.sql`):

- **Separado do sync do catálogo:** uma falha aqui não toca no catálogo, e o catálogo não espera o download de 401 MB. O `SyncScheduler` roda o catálogo e depois as traduções, cada um no seu `try` — se o catálogo falhar, as traduções ainda rodam sobre o catálogo que já está no banco. Com o catálogo vazio, não baixa nada (`EmptyCatalog`): as traduções se ligam às cartas por `oracle_id` (FK com `ON UPDATE CASCADE`).
- **Download fora da transação:** o arquivo é lido e as melhores impressões ficam em memória (uma por carta); só a troca da tabela (delete + insert em lote) roda numa transação curta, com um advisory lock próprio (`mtg-card-search:translations`) — não o do catálogo, que fica preso durante todo o sync dele.
- **`sync_runs.kind`** (V6): `oracle_cards` ou `translations_pt`. O catálogo continua pulando pelo `updated_at` do Oracle Cards; as traduções pulam pelo `finished_at` do último sucesso. `cards_upserted` = cartas com tradução, `cards_skipped` = impressões em português não usadas (de cartas fora do catálogo, sem nada traduzido ou trocadas por uma melhor).
- **Por que no máximo semanal:** o sync do catálogo roda todo dia e a cada deploy (§7) — e, no plano gratuito, a cada vez que o backend acordava, várias vezes por dia —, e não pode baixar o All Cards a cada vez. O Scryfall não tem impressão em português depois de *Modern Horizons 3* (junho de 2024), então as traduções quase não mudam.
- **Nome traduzido:** algumas impressões em português vêm com o nome em inglês (a de Delver of Secrets em MID; a de ISD traz "Investigador de Segredos"), daí a preferência pela que tem o nome diferente do inglês. Nome de carta com faces = os `printed_name` das faces unidos por ` // `.
- **Imagem:** das impressões escolhidas, ~73% têm imagem `lowres` e ~27% só `placeholder`; nesse caso `image_url` fica nulo e o detalhe usa a imagem em inglês.
- **Artista** (V7, tarefa 39): o da impressão em português, para o crédito acompanhar a imagem dela (PRD §8); em ~10% das traduções não é o da impressão representativa (Lightning Bolt: Milivoj Ćeran na representativa, Irina Nordsol na CLB em português). A V7 apaga o registro do último sync das traduções, para o próximo sync preencher a coluna.
- **Cobertura:** 25,3 mil das 34,7 mil cartas do catálogo (73%) têm impressão em português; 25,1 mil com nome e 21,7 mil com texto traduzido. Por formato: Standard 30%, Pioneer 76%, Modern 83%, Commander 79%, Legacy 79%, Pauper 85%.
- **Só tradução oficial** (PRD §3.5): não há tradução automática do Oracle.
- **Medido em 2026-10-16** (jar local num só núcleo, com as opções de JVM do `Dockerfile` e heap de 358 MB): 25.049 cartas com tradução, de 39.543 impressões em português lidas; 49 s e 47 s de CPU — no Render, ~2 min com 0,5 CPU (`0.5c-512mb`; no gratuito, com 0,1 CPU, passava de 8 min), uma vez por semana. Memória do processo até 433 MB (o sync do catálogo, logo antes, chegou a 357 MB): o heap fica no teto de sempre, e o que cresce é o lixo das 546 mil linhas lidas, que o SerialGC recolhe. `card_translations` ocupa 17 MB (9,7 MB de dados e 7,4 MB de índices) depois do primeiro sync — 25 MB em produção depois de dois, porque a troca (delete + insert) deixa o espaço das linhas antigas para o autovacuum reaproveitar; estabiliza em ~2× os dados. O banco local inteiro, 103 MB. A busca sem acento (`f_unaccent(lower(printed_name)) % …`) usa o índice e responde em ~3 ms.

### 4.6 Configuração

Variáveis de ambiente (todas no `.env.example`; o `application.properties` lê o `.env` local via `spring.config.import`):

| Variável | Uso |
|---|---|
| `DATABASE_URL` | Conexão com o Postgres no Render (`postgresql://user:senha@host:porta/banco`), convertida para JDBC por `common/DatabaseUrlEnvironmentPostProcessor`. Localmente, `POSTGRES_*` |
| `PORT` | Porta HTTP (o Render define; local 8080) |
| `SCRYFALL_USER_AGENT` | Identificação exigida pelo Scryfall, ex.: `mtg-card-search/0.1 (+contato)` |
| `SYNC_CRON` | Horário do job (padrão: uma vez por dia) |
| `SYNC_RUN_ON_STARTUP` | `true` roda o sync também ao subir a aplicação (padrão `false`) |
| `CORS_ALLOWED_ORIGINS` | Origem do frontend |
| `FEEDBACK_RATE_LIMIT_MAX` / `FEEDBACK_RATE_LIMIT_WINDOW` | Limite de feedbacks por IP (padrão 5 em `1h`) |
| `FEEDBACK_CLIENT_IP_HEADER` | Header com o IP real do cliente para esse limite (padrão `CF-Connecting-IP`, o do Cloudflare na frente do Render; vazio = endereço da conexão) |
| `FEEDBACK_GITHUB_TOKEN` / `FEEDBACK_GITHUB_REPO` | Cópia de cada feedback como issue (token fine-grained só com Issues no repositório `dono/nome`); vazias, a cópia fica desligada — ver [`docs/feedback.md`](docs/feedback.md) |
| `TRANSLATION_SYNC_ENABLED` / `TRANSLATION_SYNC_MAX_AGE` | Liga o sync das traduções em português (padrão `true`) e diz de quanto em quanto tempo, no mínimo, ele baixa o All Cards (padrão `7d`) — §4.5.1 |

HikariCP com ~10 conexões (PRD §7).

---

## 5. Frontend

### 5.1 Telas

O PRD define **duas telas**:

| Rota (proposta) | Tela | Conteúdo |
|---|---|---|
| `/` | Busca | Campo com autocomplete debounced, filtros (cor, identidade de cor, tipo, faixa de CMC, raridade, formato/legalidade), ordenação, lista de resultados |
| `/cards/:id` | Detalhe | Imagem representativa, mana cost, type line, oracle text de todas as faces (flip para DFC), tabela de legalidade, preço atual e gráfico de tendência |

**O frontend segue o mockup `docs/mockup/mockup.html`** — um HTML autocontido (abra no navegador; links entre as telas) com onze telas e o diálogo de feedback, já no escopo do PRD v4, com a interface em português e a identidade visual **Joinha** do Mana Bem (a gota de mana com um sinal de certo e as cinco cores embaixo, paleta Mata e sol, Baloo 2 nos títulos — ver [`docs/marca/`](docs/marca/README.md)). Desde 2026-10-19 é este o mockup, e o app segue ele desde a migração (tarefas 53–60, ver "Migração para a Joinha" abaixo); o anterior, da Gota Arcana, ficou em `docs/mockup/historico/mockup-arcana.html`. A tabela abaixo descreve as telas, que são as mesmas nas duas identidades; onde ela cita a gota de cristal, o ouro ou as pedras, na Joinha valem a gota com o certo, o sol e as bolinhas — e o mesmo vale para as cores citadas nas decisões das tarefas 14–33 mais abaixo (roxo/ametista = verde, amarelo/ouro = sol):

| Tela do mockup | Elementos principais |
|---|---|
| Busca de cartas — desktop | Cabeçalho ("Sobre" e o botão dourado "Opine", que abre o diálogo de feedback; por enquanto sem "Apoie o projeto"); destaque com três cartas de moldura dourada e o emblema; um campo de busca com alternância **Nome da carta** / **Texto da carta** (no celular, **Nome** / **Texto**; → `q` / `text`); painel de filtros (cor — as pedras, uma por cor —, *Relação com as cores*, linha de tipo, CMC mín./máx., raridade, legal no formato); chips dos filtros ativos; ordenação (nome, valor de mana, preço, lançamento) com botão de direção crescente/decrescente; resultados em tabela (miniatura + carta + tipo + selo DFC, custo com símbolos de mana oficiais, raridade, preço USD); aviso de preço estimado; rodapé com atribuição |
| Detalhe da carta — desktop | "Voltar aos resultados"; imagem sem cortes com botão de virar a face; crédito do artista; impressão representativa (set · raridade); layout (ex.: Transform · DFC), CMC e identidade; cada face (Frente / Verso) com custo, tipo, texto, **poder/resistência** e indicador de cor; preço estimado com seletor de período e gráfico de tendência ("não é preço de venda"); tabela de legalidade por formato; dica do Zé; atribuição ao Scryfall e aviso de projeto não oficial |
| Sem resultado — desktop e mobile | O emblema apagado, "Nenhuma carta encontrada", explicação e atalhos ("Buscar no texto da carta", limpar filtros) |
| Busca com autocompletar — mobile | Sugestões com tipo e custo; "Ver todos os resultados para …"; barra fixa com Filtros, ordenação e direção |
| Resultados — mobile | Lista em cartões com miniatura, custo, raridade e preço |
| Gaveta de filtros — mobile | Os filtros do desktop em uma coluna; só valem em "Ver N resultados" |
| Detalhe da carta — mobile | O detalhe do desktop em uma coluna (carta de uma face só), com seletor de período |
| Carregando — mobile | O emblema com o arco de ouro girando, "Procurando…" e a lista em esqueleto |
| Sobre — desktop e mobile | Página estática (rota `/sobre`, `AboutPage`, tarefa 28), aberta pelo "Sobre" do cabeçalho no desktop e pelo "Sobre o projeto" do rodapé no mobile): o que o app faz, "Por que uma gota de cristal?" (o símbolo e as cinco pedras), aviso de beta com o botão "Opine", origem dos dados (Scryfall, preço estimado), autoria (foto e nome) e agradecimentos a quem deu feedback e quis aparecer, e o aviso da Política de Conteúdo de Fãs da Wizards. Os nomes vêm de `GET /api/thanks` (tarefa 32); sem nenhum aprovado, ou se a API falhar, a seção diz que quem deixar o nome junto com o feedback aparece ali, e o resto da página não depende disso |
| Opine — diálogo | Abre pelo "Opine" do cabeçalho e da tela Sobre (no celular, em tela cheia), com o título "Conta pra gente": "Para que você usaria o Mana Bem?", "Diga o que quiser" e "Seu nome (opcional)" — quem deixa o nome pode aparecer nos agradecimentos da tela Sobre, depois de aprovado à mão. "Enviar" só com texto em uma das perguntas; depois, o agradecimento (pelo nome, se houver), com o emblema e faíscas. Vai para `POST /api/feedback` (tarefas 29 e 31) |

"Dar feedback" virou **"Opine"** (título do diálogo "Conta pra gente"), "Texto Oracle" virou **"Texto da carta"** ("Texto" no seletor do celular) — no mockup e no app. O cabeçalho chegou a ganhar uma barra de 2 px com as cinco Manas, mas voltou à linha lilás de 1 px (`--border`).

Símbolos de custo de mana: os oficiais, pelo pacote `mana-font` (tarefa 21) — `css/mana-symbols.scss` importa só as partes de custo e de indicador de cor, com a fonte em woff2 (187 KB, offline no PWA); `utils/mana.ts` traduz cada símbolo do Scryfall para a classe do mana-font (um teste confere todas contra o CSS do pacote) e o que a fonte não tiver vira um círculo com texto. O indicador de cor das faces usa o círculo oficial (`ms-ci`). As pedras das cores (antes, as Manas) ficam para a interface (filtros de cor); a raridade usa o diamante na cor da raridade (preto, prata, dourado, laranja), sempre com o nome ao lado (`RarityBadge`) — ver `docs/marca/README.md`.

Campos que o mockup pede além do schema do PRD — adicionados na migração `V3__card_stats.sql` (tarefa 8) e preenchidos pelo sync:

- **Poder/resistência, lealdade e defesa** (battles) em `cached_cards` e `card_faces`, como texto (o Scryfall usa `*`, `1+*`, `X`…).
- **Cores e indicador de cor por face** (`card_faces.colors`, `card_faces.color_indicator`) e `cached_cards.color_indicator` (ex.: Dryad Arbor).

Se algo do mockup contrariar o PRD, o PRD vence.

**Cartas em português** (PRD §3.5; o mockup ganhou essas telas antes — busca na tarefa 38, detalhe na 39):

- **Busca** (tarefa 38): no modo nome, a dica à direita do campo diz "em inglês ou português, tolera erros" e o exemplo vira "Ex.: Lightning Bolt ou Raio". Cada sugestão mostra em cima o nome que casou com o que foi digitado (`matchedLang`), com o trecho digitado em negrito sem diferenciar acentos (`findIgnoringAccents` em `utils/format.ts`), e embaixo o outro nome e o tipo ("Lightning Bolt · Instant" para quem digitou "rai"; "Raio · Instant" para quem digitou "lightning b"). Na tabela e nos cartões do celular, o nome em português vai numa linha própria entre o nome e o tipo, em tom secundário, cortado com reticências se não couber. Não aparece quando a impressão em português manteve o nome em inglês (`translatedName`). No modo texto (tarefa 41), a dica diz "no texto em inglês ou português" e o exemplo, "Ex.: draw a card ou compre um card".
- **Detalhe** (tarefa 39): com tradução, um segmentado **Inglês / Português** ("Idioma do texto") logo abaixo do título e dos selos. Começa em inglês — o Oracle é a referência —, com a nota "Texto Oracle, com as erratas atuais". A escolha fica no navegador (`localStorage`, `composables/card-language.ts`) e vai para a URL como `?lang=pt` (com `router.replace`, então "voltar" continua indo para a busca); um link com `?lang=pt` abre em português.
  - **Em português** (`inLanguage` em `utils/card-faces.ts`): título, tipo e texto de cada face como impressos, campo a campo — o que a tradução não tiver fica em inglês. Nota: "Texto impresso em português: pode não ter as erratas atuais. As regras valem pelo texto Oracle, em inglês."; se a impressão só traz os nomes (Fire // Ice → "Fogo // Gelo"), "A impressão em português só traz o nome; o texto aparece em inglês, como no Oracle.".
  - **Imagem:** a da impressão em português só quando é real (não placeholder) e tem o artista (V7), sem alteração; o crédito vira o artista dela e "Impressão em português: CLB · 2022" (também no celular, onde o rótulo da impressão representativa fica só para leitor de tela; lá, a impressão em português vai numa linha própria, sem o "·", porque não cabe ao lado do artista e a quebra começava a linha com o ponto). Sem isso, a imagem e o crédito em inglês ficam.
  - Custo, P/R, identidade, legalidade e preço não mudam. O título da aba continua o nome em inglês.
- **Sem tradução** (~27% do catálogo, e toda carta depois de MH3): sem o seletor, e um aviso discreto no lugar dele: "Esta carta não foi impressa em português. O texto aparece em inglês, como no Oracle."

**Identidade Mana Bem aplicada (tarefas 18–27; histórico, substituída pela Gota Arcana nas tarefas 42–51):** tema claro com os tokens de `css/app.scss` (Lavanda, Tinta, Roxo Mana/Profundo, Amarelo Zé, as Manas); Fredoka 700 nos títulos e Nunito Sans no texto, auto-hospedadas (`@fontsource`, só os pesos usados); o Zé Maninha nas telas de boas-vindas, carregando ("pensando"), sem resultado e erro ("ops") e nas dicas ("piscadinha"). As Manas são da interface (filtros de cor, chips); custos e indicadores de cor usam sempre os símbolos oficiais (mana-font). Os ícones dos componentes do Quasar (setas da paginação) vêm do conjunto `svg-material-icons`, sem fonte de ícones.

**Migração para a Gota Arcana (tarefas 42–51, pronta):** decidida na tarefa 42 — `docs/mockup/mockup.html` passou a ser o mockup da Gota Arcana (gerado do anterior por `docs/marca/exploracao/gerar-mockup-arcana.py`, que registra o mapeamento de cores, fontes e textos), e o do Zé e os arquivos da marca antiga foram para `historico/`. O que muda no app: paleta de joia (Noite `#1A1035` no lugar da Tinta, ametista `#5B34C9`/`#4A2AB0` no lugar dos roxos, ouro velho `#A8822F` em contornos e no filete do rodapé, botão "Opine" `#D8B25C`) e Cinzel no lugar da Fredoka (tarefa 43); logo, favicon e ícones da gota de cristal (44); filtros com as cinco cores como pedras — Pérola, Safira, Ônix, Rubi, Esmeralda (45); o Zé sai das telas e os textos perdem a voz dele — "6 cartas encontradas", "Nenhuma carta encontrada", "Procurando…", "Dica:", "Recebemos seu recado" —, com o símbolo nos estados de carregando, vazio e erro (46–49); limpeza e revisão (50–51). Até cada tarefa ficar pronta, as decisões das tarefas 14–33 descritas abaixo continuam valendo como estão, com o Zé. Tarefa 43 pronta: tokens `--ink`, `--brand`, `--accent`, `--gold`, `--gold-light`, `--gold-soft` (Opine e Restrita) e `--mana-*` (as pedras) em `css/app.scss`; títulos em Cinzel (`.font-display`, letter-spacing 0.01em) a 0,86 do tamanho antigo a partir de 26 px e 0,92 abaixo, como no mockup. Tarefa 44 pronta: `AppLogo` (emblema + "Mana Bem" em Cinzel caixa alta; abaixo de 38 px, só a gota), favicon e ícones do PWA (emblema em ouro claro sobre a Noite), SVGs em `assets/marca/` (`gota`, `emblema`, `emblema-apagado`, `emblema-faiscas`, `boas-vindas`) — todos gerados por `docs/marca/gerar-marca.py` e `gerar-png.mjs`. Tarefa 45 pronta: `ManaDrop` virou `ManaGem` (losango com as faces de luz e sombra, cor de `--mana-*`, contorno `--gold`) nos filtros, na gaveta, nos chips (sem contorno, 16 px) e na página Sobre; a dica das cores sem a voz do Zé e com a gota de cristal. Tarefa 46 pronta: contagem "N cartas encontradas" com a gota de cristal (`resultCountLabel`), topo com as três cartas e o emblema; campo, sugestões, ordenação, chips, tabela e cartões do celular conferidos contra o mockup em 1440 e 390 px, sem outra mudança. Tarefa 47 pronta: `ZeMessage` virou `BrandMessage` (emblema apagado, títulos sem "Ops" nem o Zé) e o `SearchLoading` mostra o emblema com um arco de ouro girando por cima (SVG no componente, para parar com `prefers-reduced-motion`) e "Procurando…". Tarefa 48 pronta: no detalhe, "Dica:" com a gota de cristal no lugar da "Dica do Zé"; o resto (título em Cinzel, faces, preço, legalidade) já vinha das tarefas 43–45 e foi conferido contra o mockup. Corrigido junto um vão de 240 px no celular entre o seletor Inglês/Português e as faces (a base flexível da nota virava altura na coluna). Tarefa 49 pronta: Sobre com o emblema, "Por que uma gota de cristal?" e as cinco pedras (Pérola, Safira, Ônix, Rubi, Esmeralda); Opine com o emblema no título, o emblema apagado no erro e com faíscas no agradecimento, e os textos sem o Zé ("a gente lê tudo", "Valeu! Recebemos seu recado", "Acordando o servidor…", "Não foi possível falar com o servidor"). Tarefa 50 pronta: saíram `ZeManinha.vue` e os SVGs do Zé de `assets/marca/` (a Fredoka já tinha saído na 43); nenhum código ou teste do frontend cita mais o Zé ou as Manas. Os arquivos da marca antiga ficam só em `docs/marca/historico/` e `docs/mockup/historico/`. Tarefa 51 pronta: o axe não acha violação de nenhum nível em nenhuma tela; alvos de toque como na tarefa 27; precache do PWA em ~1 MB (53 arquivos); cada tela conferida contra o mockup em 1440 e 390 px ao longo das tarefas 44–49. Diferença conhecida: no topo da página Sobre, o mockup empilha o emblema acima do título no desktop e o app o põe ao lado (vinha assim desde a tarefa 28).

**Migração para a Joinha (tarefas 52–60, pronta):** decidida em 2026-10-19 — `docs/mockup/mockup.html` passou a ser o mockup da Joinha, gerado do da Gota Arcana por `docs/marca/exploracao/gerar-mockup-joinha.py` (o dicionário `PALETA` registra cada troca de cor; os SVGs do símbolo, as pedras e os textos da marca também estão lá), e a Gota Arcana foi para `historico/` (`docs/mockup/historico/mockup-arcana.html`, `docs/marca/historico/gota-arcana.md`). O que muda no app: paleta Mata e sol nos tokens de `css/app.scss` (verde `#1B7A5A`/`#14654A`/`#0F5240` no lugar das ametistas, sol `#F2B33D` e sol escuro `#D89B1C` no lugar do ouro, Opine `#FFD77A`, Mata fechada `#0F2A24` no lugar da Noite, cinzas puxados para o verde) e Baloo 2 no lugar da Cinzel; `gerar-marca.py` desenhando a gota com o certo e as cinco bolinhas (logo, favicon, ícones do PWA, `assets/marca/`); `AppLogo` com o nome em caixa normal e o "Bem" em verde; `ManaGem` com bolinhas e os nomes simples das cores; `SearchLoading` com o arco de sol em volta da gota; `BrandMessage` com a gota apagada; Sobre com "Por que uma gota com um certo?". O layout e os textos das telas não mudam. Tarefa 53 pronta: tokens de `css/app.scss` com o `PALETA` — `--brand` `#1B7A5A`, `--accent`/`--primary` `#14654A`, `--ink` `#0F2A24`; o `--gold*` virou `--sun` (`#F2B33D`, filete do rodapé e o arco do carregando), `--sun-dark` (`#D89B1C`, só contorno) e `--sun-soft` (`#FFD77A`, Opine e Restrita), o `--lilac` virou `--green-light` (`#8FD9B6`, links do rodapé); `--text-muted` `#536B65` (o `PALETA` não tinha esse cinza; 5,3:1 no fundo, 4,8:1 na faixa); `quasar.variables.scss` e o manifest com as cores novas; Baloo 2 700/800 no lugar da Cinzel, títulos em 800 e sem espaçamento entre letras, com os tamanhos de antes (o mockup manteve os da Gota Arcana). O diamante da raridade rara seguiu o mockup (`#FFE3A0`/`#B07A0C`). Tarefa 54 pronta: `docs/marca/gerar-marca.py` desenha a Joinha (formas do `gerar-mockup-joinha.py`; nome em contorno da Baloo 2 800) e o `gerar-png.mjs` refaz os PNGs, o `favicon.ico` (só a gota) e os ícones do PWA (o símbolo sobre a Mata fechada; *maskable* com margem segura); em `assets/marca/`, `gota`, `simbolo`, `simbolo-apagado`, `simbolo-faiscas` (os antigos `emblema*`) e `boas-vindas` — os componentes que usam os arquivos (topo da busca, vazio e erro, Opine, Sobre) já mostram os desenhos novos. `AppLogo`: símbolo a partir de 38 px (abaixo, só a gota) e "Mana Bem" em caixa normal com o "Bem" em `--brand`. O `@fontsource/cinzel` saiu (era a fonte do `gerar-marca.py`). Tarefa 55 pronta: `ManaGem` virou `ManaDot` — a bolinha do símbolo (`--mana-*`: `#EFE3BE`, `#2A6FD0`, `#3B3447`, `#D2373F`, `#1E8C55`; contorno `--ink` a 20% e reflexo branco, também nos chips) nos filtros, na gaveta, nos chips de cor e no Sobre, com os nomes simples das cores; marcada, borda `--accent` e o anel `--focus-ring`; Incolor continua o círculo tracejado. Para não sobrar pedra no `src/`, o Sobre já ganhou "Por que uma gota com um certo?" com o texto do mockup (adiantado da tarefa 59). Tarefa 56 pronta: a busca já vinha na Joinha pelas tarefas 53–55 (topo com `boas-vindas.svg`, contagem com `gota.svg`); conferida contra o mockup em 1440 e 390 px, mudaram só comentários. Diferença conhecida: na dica das cores o mockup mostra a bolinha branca (o gerador trocou a pedra Pérola pela bolinha) e o app mantém a gota com o certo, como em todas as dicas. Tarefa 57 pronta: o `SearchLoading` mostra a gota com o certo no meio de um anel `--surface-active` com o arco `--sun` girando em volta (SVG no componente, `viewBox` 120, raio 52, como no mockup; para com `prefers-reduced-motion`, o que o `e2e/states.spec.ts` confere); o `BrandMessage` mostra a gota apagada (cinza, um traço no lugar do certo, bolinhas cinza), decorativa, no vazio, no erro da busca, na carta inexistente e no `ErrorNotFound`; textos iguais. Tarefa 58 pronta: o detalhe já vinha na Joinha pelos tokens da 53 e a `gota.svg` da 54 (dica das DFC, pílula Legal em `--primary` `#14654A`, Restrita em `--sun-soft` com `--ink`, 11:1, Banida em `--danger`, seletor de idioma, faces, preço e gráfico em `--brand`); conferido contra o mockup em 1440 e 390 px, sem mudança de código. Tarefa 59 pronta: Sobre com `simbolo.svg` no topo (150 px; 124 no celular), o lema "Pra você mandar bem no Magic." em 700 (o mockup pede 600, que vira 700 com só 700/800 carregados) e a seção do símbolo da tarefa 55; Opine com `simbolo.svg` no título (46 px), `simbolo-apagado.svg` no erro e `simbolo-faiscas.svg` no agradecimento; o botão do cabeçalho em `--sun-soft` com `--ink` e o do Sobre em `--accent` com texto branco, como no mockup. Diferença conhecida, a mesma da Gota Arcana: no topo do Sobre, no desktop, o mockup empilha o símbolo acima do título e o app o põe ao lado. Tarefa 60 pronta: revisão final — nada da Gota Arcana sobra em `frontend/src` (Cinzel, hex da joia, pedras, cristal); o `--sun-dark` saiu por não ter mais uso (o sol escuro, `#D89B1C`, e o verde claro `#4FB389` nunca levam texto: 2,4:1 e 2,6:1 no branco); axe sem violações em todas as telas, desktop e mobile; foco no verde; precache do PWA em ~1 MB (54 arquivos, só fontes latinas em woff2); todas as telas conferidas contra o mockup em 1440 e 390 px.

**Acessibilidade (tarefa 27):** `e2e/a11y.spec.ts` roda o axe-core (WCAG 2.1 A/AA) em todas as telas do mockup, desktop e mobile, e falha em violação séria ou crítica — hoje não há nenhuma, de nenhum nível. Foco visível em todos os controles (contorno `--accent`, verde, ou a sombra `--focus-ring`). Alvos de toque de pelo menos 44 px; onde o mockup desenha 40 px (seletor Nome/Oracle, limpar busca, período do preço, logo), um `::after` invisível aumenta a área sem mudar o visual. Ilustrações decorativas com `aria-hidden` (o símbolo nos estados é decorativo: o título diz tudo; no Sobre, tem texto alternativo). Animações (o arco do carregando, o esqueleto) param com `prefers-reduced-motion`.

**PWA e peso:** o service worker pré-carrega ~1 MB (JS, CSS, a fonte mana-font de 187 KB e só os subconjuntos latinos das fontes em woff2); os demais subconjuntos (cirílico, vietnamita…) e os `.woff` antigos ficam em cache só quando usados (`extendPWAGenerateSWOptions` em `quasar.config.ts`). Sem screenshots de referência nos E2E (`toHaveScreenshot`): a renderização de fontes muda entre máquinas e o CI, e os testes ficariam instáveis; o visual foi conferido contra o mockup por prints de 1440 px e 390 px.

**Versão beta:** enquanto o app estiver em beta, o cabeçalho mostra o selo "Beta" ao lado do nome e o rodapé diz "Versão beta" — deixa claro para os primeiros usuários que dados e recursos ainda podem mudar. Sai quando o app for lançado.

Requisitos transversais de UI (PRD §8): atribuição ao Scryfall visível (rodapé ou detalhe), imagem sem corte/recolor/marca d'água, crédito do artista visível, preço sempre apresentado como estimativa.

### 5.2 Estrutura proposta

```text
frontend/src/
├── boot/          # fonts (Baloo 2, Nunito Sans, mana-font) · axios ($api)
├── router/        # duas rotas + 404, sem guarda de autenticação
├── layouts/       # MainLayout (cabeçalho com selo Beta e Sobre; rodapé com atribuição Scryfall e, no celular, "Sobre o projeto")
├── pages/         # CardSearchPage, CardDetailPage, AboutPage, ErrorNotFound
├── components/    # feedback: FeedbackDialog, FeedbackIcon
│                  # busca: SearchHero, SearchBox, FilterPanel, ManaDot, SortControl, CardResults, SearchLoading
│                  # detalhe: CardFaces, PriceTrendChart, LegalityTable
│                  # comuns: AppLogo, BrandMessage, ManaCost, RarityBadge, CardName, CardThumb, EnvironmentBanner (só no staging)
├── composables/   # back-to-search (voltar aos resultados), feedback-dialog (abre o diálogo único)
├── utils/         # search-state (busca ↔ query string ↔ API), feedback, mana, format, card-faces, price-chart, debounce, environment (staging)
├── services/api/  # http.ts (axios, ApiError) · cards.ts (cardApi) · feedback.ts (feedbackApi)
├── types/         # api.ts: DTOs espelhando a API
├── assets/marca/  # gota, simbolo (normal, apagado, com faíscas), boas-vindas — gerados por docs/marca/gerar-marca.py
└── css/           # app.scss (tokens Joinha) · mana-symbols.scss · quasar.variables.scss
```

Cliente da API (tarefa 13): arrays vão como parâmetros repetidos (`colors=U&colors=R`), que é o que o Spring aceita; filtros vazios são omitidos; erros RFC 9457 viram `ApiError`; cada chamada aceita um `AbortSignal`. Testes unitários com Vitest (`npm test`); testes E2E das duas telas com Playwright (`npm run test:e2e`, API simulada com respostas capturadas da API real — ver `frontend/README.md`).

Busca e filtros vivem na **query string** da rota (sem Pinia), para que uma busca seja compartilhável por link e o botão "voltar" funcione — substitui a necessidade de "saved searches" sem conta.

Tela de busca (tarefa 14) — decisões onde o mockup não é explícito:

- **Query string:** `q` (nome) ou `text` (Oracle; `mode=oracle` com o campo vazio), `colors=UR`, `ident=at_most|exact`, `type`, `cmcMin`, `cmcMax`, `rarity=rare,mythic`, `format`, `sort`, `page` (começa em 1). Valores inválidos voltam ao padrão. Conversões em `utils/search-state.ts`, com testes.
- **Cor × identidade:** há um só seletor de cores; o select "Relação com as cores" diz o que ele filtra — *Tem essas cores* = cores da carta (`colors`, `at_least`, o `c:` do Scryfall); *Cabe num deck dessas cores (Commander)* / *É exatamente dessas cores* = identidade (`identity` com `at_most` / `exact`). Uma dica abaixo explica a opção escolhida.
- **Filtros (tarefa 23; pedras na 45):** cada cor é a sua pedra (`ManaGem`, com contorno de ouro; marcada, o botão ganha a borda ametista e o anel — antes, a Mana sorria), Incolor é o círculo tracejado; abaixo do select "Relação com as cores", a dica do Zé (`colorScopeHint` em `utils/search-state.ts`) diz o que as cores marcadas vão achar. Campo com valor fica com a borda roxa. Na gaveta do mobile, "Limpar" e fechar ficam no topo.
- **Raridade:** as quatro caixas marcadas (padrão) = sem filtro; a última marcada não desmarca. *special*/*bonus* só aparecem sem filtro.
- **Ordenação:** "Relevância" só com busca por nome (é o padrão nesse caso; senão, nome). Direção: ao trocar o critério, vale a mais natural (preço e lançamento do maior/mais novo, nome e CMC crescentes); ao lado, o par crescente/decrescente (`dir` na query string só quando foge da natural; `SortControl`). Relevância não tem direção (os botões ficam desabilitados).
- **Resultados (tarefa 24; texto da 46):** "N cartas encontradas" ("1 carta encontrada", "Nenhuma carta encontrada"; antes, "O Zé achou N cartas") com a gota de cristal; chips dos filtros ativos (`activeFilterChips`) com × no desktop para tirar só aquele filtro (`removeChip`), e numa linha rolável no celular; tabela Carta · Custo · Raridade · Preço (USD) com o verso em tom secundário e o selo DFC; no celular, cartões com custo e raridade à esquerda e "US$" à direita. Aviso de preço completo no desktop, curto no celular.
- **Carregando, vazio e erro (tarefa 25; símbolo na 47):** uma busca nova (primeira ou com outras palavras/modo) mostra o emblema com o arco de ouro girando, "Procurando…" com o resumo (`searchSummary`) e a lista em esqueleto (`SearchLoading`); paginar, filtrar ou ordenar mantém os resultados antigos esmaecidos. Sem resultado: o emblema apagado e "Nenhuma carta encontrada" (`BrandMessage`, antes `ZeMessage` com o Zé "ops") com o texto do modo (`emptyResult`), "Buscar no texto da carta" / "Buscar pelo nome" (leva o termo para o outro modo) e "Limpar filtros" (só com filtros). Erro da API, carta inexistente no detalhe e rota desconhecida (`ErrorNotFound`) usam o mesmo padrão ("Não foi possível falar com o servidor", "Carta não encontrada", "Essa página não existe" — sem o "Ops" e sem o Zé), com "Tentar de novo" ou "Buscar cartas". O emblema é decorativo (o título diz tudo). O arco e o esqueleto param com `prefers-reduced-motion`.
- **Quando busca:** texto e campos digitados aplicam após uma pausa (500 ms na busca, 400 ms nos filtros); botões, caixas e selects, na hora. Sugestões no modo nome a partir de 2 letras (200 ms de debounce, requisição anterior cancelada); escolher uma abre o detalhe.
- **Mobile (< 1024 px):** lista em cartões, barra fixa com Filtros (com o número de filtros ativos), ordenação e um botão que inverte a direção; os filtros abrem numa gaveta e só valem em "Ver N resultados" (contagem ao vivo) — a gaveta também tem "Ordenar por" com direção, que vale junto.
- **Topo (tarefa 22):** cartão de boas-vindas (`SearchHero`: "Pra você mandar bem no Magic" + três cartas genéricas de moldura dourada com o emblema; até a tarefa 46, o Zé) no desktop e tablet; no celular ele some da tela mas o título fica para leitor de tela, e o seletor Nome/Oracle e o campo continuam o cabeçalho branco. O rótulo do campo é só para leitor de tela; a dica à direita diz o que o modo faz.
- **Miniaturas:** versão `small` da mesma imagem do Scryfall (12 KB contra 88 KB), sem corte.

Tela de detalhe (tarefa 15) — decisões onde o mockup não é explícito:

- **Gráfico sem biblioteca:** SVG desenhado à mão (`utils/price-chart.ts` calcula a geometria, com testes; `PriceTrendChart.vue` desenha). Uma série só, então sem legenda; eixo de tempo cobrindo o período inteiro (um histórico curto começa no meio, não é esticado); dia sem preço quebra a linha; ticks redondos no eixo y. Crosshair com tooltip ao passar o mouse, e setas/Home/End com o gráfico em foco.
- **Período:** 30d / 90d / 1a (`days` = 30 / 90 / 365), padrão 90d, também no mobile. Ao trocar, o gráfico anterior fica esmaecido até chegar o novo.
- **Faces:** um painel por face (Frente / Verso, Carta / Aventura, Normal / Invertida, Face N) com custo, tipo, texto e P/R, lealdade ou defesa; sem custo, mostra o indicador de cor. Carta de uma face só = um painel sem título, com o custo ao lado do nome. Imagem por face só nas DFC (o botão vira a imagem e destaca o painel); split e aventura usam a imagem única da carta.
- **Legalidade:** todos os formatos que o Scryfall informa, na ordem em que a API manda — a de popularidade no Brasil, com Commander, Pauper, Standard e Modern na primeira linha do desktop (tarefas 61 e 63; o filtro "Legal no formato" segue a mesma ordem, tarefa 62) — e `formatName` dá os nomes; Legal verde escuro, Restrita sol claro com texto Mata fechada, Banida vermelho, Não legal contorno (antes, Legal azul e Restrita dourado).
- **Visual do mockup (tarefa 26):** coluna da imagem com sombra, botão "Ver verso"/"Ver frente" com borda roxa, créditos (no celular numa linha só) e a dica nas cartas de duas faces ("Dica do Zé" até a tarefa 48, hoje "Dica:" com a gota de cristal); título 44 px (32 px no celular) com o verso em lilás; selos de layout e CMC e a identidade com os símbolos oficiais; carta de uma face mostra a linha de tipo sob o título, e o painel só aparece se houver texto ou P/R. Faces em cartões brancos (a face mostrada com borda roxa) e P/R em selo. Preço com o período em segmentado (largura toda no celular, com a nota no fim) e grade tracejada no gráfico. Legalidade em grade `auto-fill` de 180 px; no celular o título é só "Legalidade".
- **Voltar:** se a página veio da busca, "Voltar aos resultados" faz `router.back()` e a busca volta como estava; aberta por link direto, vira "Buscar cartas" e vai para `/`. No celular o link fica no cabeçalho, como "Busca" (`composables/back-to-search.ts`).

Diálogo "Opine" (tarefa 31) — decisões onde o mockup não é explícito:

- **Um diálogo só** (`FeedbackDialog`, no `MainLayout`), aberto pelo botão do cabeçalho e pelo da página Sobre (`composables/feedback-dialog.ts`). Tela cheia abaixo de 600 px, como no mockup, com Cancelar/Enviar lado a lado no rodapé.
- **Rascunho:** fechar sem enviar guarda o que foi escrito; só um envio bem-sucedido limpa o formulário.
- **Enviando:** campos travados (`readonly`) e "Enviando…" no botão. Decidido quando o backend era gratuito e hibernava (~1 min para acordar): o envio espera até 90 s (`FEEDBACK_TIMEOUT_MS`) e, depois de 4 s, avisa que está acordando o servidor ("Acordando o servidor…"). No `0.5c-512mb` (desde 2026-10-19) ele não hiberna, e o aviso só aparece num envio lento, como durante um deploy.
- **Erro** (não está no mockup): o emblema apagado acima dos botões (até a tarefa 49, o Zé "ops"), com a mensagem do caso (`feedbackError`: sem conexão, 429 "muitos recados seguidos", 400, outro), o texto continua no formulário e o botão vira "Tentar de novo".
- **Limites** iguais aos do backend (`maxlength` 2000/2000/60; contador só perto do fim) e a armadilha `website` fora da tela e fora da ordem de tabulação.
- **Texto do nome:** "pode agradecer" / "pode aparecer" em vez de "vai", porque o nome só entra nos agradecimentos depois de aprovado à mão (tarefa 32). O mockup foi atualizado junto (tarefa 33).
- **Privacidade (tarefa 33):** abaixo do nome, "Guardamos só o que você escrever aqui, sem e-mail nem login. Mudou de ideia? Mande outro recado pedindo para apagar."; nos agradecimentos, "Quer tirar seu nome daqui? Mande um feedback pedindo." Como apagar está em [`docs/feedback.md`](docs/feedback.md).

Cabeçalho e rodapé (tarefa 20):

- **Cabeçalho:** logo + selo Beta; na busca e na página Sobre, o link "Sobre" (desktop; destacado na própria página). O botão amarelo "Opine" abre o diálogo de feedback (tarefa 31), também na busca e na página Sobre, e no celular; o "Apoie o projeto" e `QCLI_SUPPORT_URL` saíram (tarefa 28). No detalhe, um campo "Buscar outra carta" (desktop; Enter abre a busca por nome) ou "Busca" à esquerda do logo (celular). No celular as variações têm a mesma altura: se o cabeçalho muda de altura entre telas, o `QLayout` remede num laço de `ResizeObserver`.
- **Sobre (tarefa 28):** a página `/sobre` do mockup (`AboutPage`), no lugar do diálogo da tarefa 20. Abre pelo "Sobre" do cabeçalho (desktop) ou pelo "Sobre o projeto" do rodapé (celular, menos na própria página). "Voltar para a busca" volta aos mesmos resultados quando veio de uma busca e abre uma busca nova nos outros casos (`composables/back-to-search.ts`); o título da aba vira "Sobre · Mana Bem". A foto do autor está em `assets/autor.jpg` (288 px, 17 KB).
- **Rodapé:** fundo Tinta, atribuição ao Scryfall e "Versão beta · Mana Bem é um projeto de fã…".
- **Imagem:** a versão `normal` do Scryfall, só com os cantos arredondados como o próprio Scryfall exibe; crédito do artista e impressão representativa (set · raridade) logo abaixo. O título da aba passa a ser o nome da carta.

---

## 6. Banco de dados

Schema de referência no PRD §4. Tabelas:

| Tabela | Conteúdo | Dono |
|---|---|---|
| `cached_cards` | Uma linha por carta única (Oracle Cards), com a impressão representativa | `sync` escreve, `card` lê |
| `card_faces` | Faces secundárias de DFC / split / adventure (`face_index` 0 = frente) | `sync` escreve, `card` lê |
| `price_history` | Snapshot diário de `price_usd` da impressão representativa | `sync` escreve, `price` lê |
| `feedback` | O que o usuário escreveu no diálogo "Opine" (as duas respostas, o nome opcional e `thanks_approved`), sem IP nem contato. Não se reconstrói | `feedback` escreve e lê os nomes aprovados; a aprovação é à mão, por SQL ([`docs/feedback.md`](docs/feedback.md)) |
| `card_translations` | A tradução oficial em português de cada carta que tem uma (nome, tipo e texto impressos, faces em JSONB, imagem, artista, set e data da impressão escolhida), chave `(oracle_id, lang)`. Reconstruível pelo sync. ~25 mil linhas, 17 MB com índices depois do primeiro sync e ~2× isso depois dos seguintes (25 MB em produção, 2026-10-16) | `sync` escreve, `card` lê |

Convenções:

- A migração V1 precisa de `CREATE EXTENSION IF NOT EXISTS pg_trgm;` antes dos índices trigram. (`gen_random_uuid()` é nativo a partir do Postgres 13.)
- `colors`, `color_identity` e `legalities` são JSONB armazenados exatamente como vêm do Scryfall.
- Toda mudança de schema é uma migração Flyway nova; nunca editar uma migração já aplicada. Sempre `git pull` antes de criar uma, para não colidir números de versão entre máquinas (PRD §7).

**Volume e o limite de 1 GB do Postgres Basic:** o Oracle Cards tem na ordem de 30 mil cartas, então `price_history` cresce ~30 mil linhas/dia (~11 milhões/ano, com índice da `UNIQUE`). Isso tende a ser a maior tabela do banco e pode se aproximar do limite de 1 GB em cerca de um ano. Opções a decidir antes do lançamento: retenção (ex.: 365 dias), gravar só quando o preço muda, ou agregação semanal para pontos antigos.

---

## 7. Infraestrutura e ambientes

| Ambiente | Onde | Observações |
|---|---|---|
| Local | Docker Compose (Postgres) + backend e frontend locais | `.env` a partir do `.env.example` |
| Render (atual) | `render.yaml`: Postgres (`0.1c-256mb`) e backend (Docker, `0.5c-512mb` desde 2026-10-19) pagos, frontend (static site) no plano gratuito, região Virginia | O backend não hiberna, então o sync diário roda no horário — ver [`docs/deploy-render.md`](docs/deploy-render.md) |
| Staging (homologação, tarefa 66) | `render.yaml`, no fim: Postgres gratuito (expira em 30 dias), backend gratuito (hiberna) e static site, publicados da branch `staging` | Igual à produção, menos as traduções (desligadas) e a cópia do feedback no GitHub; faixa "Homologação" no site (`QCLI_ENVIRONMENT=staging`, tarefa 67). Fluxo: branch de trabalho → `staging` → `main` — ver [`docs/deploy-render.md`](docs/deploy-render.md) |
| Produção (lançamento) | Render, planos pagos (os atuais, `0.5c-512mb` web + `0.1c-256mb` Postgres, ou maiores) | Backups recomendados: o banco guarda o feedback e o histórico de preço, que o sync não reconstrói |

- Deploy a partir do GitHub por Blueprint ([`render.yaml`](render.yaml)); auto-deploy da `main` só depois que o CI passa (`autoDeployTrigger: checksPass`, tarefa 65); trabalho diário em feature branches. `buildFilter` separa backend e frontend.
- CI no GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml), tarefa 64), a cada push em qualquer branch: `./gradlew test` com Postgres 17 e, no frontend, lint, typecheck, Vitest, build do PWA e E2E do Playwright. Só verifica; quem publica é o Render.
- Imagem do backend ([`Dockerfile`](Dockerfile)): JRE 21 com CDS (treino no build) e JIT só C1. No plano gratuito (0,1 CPU e 512 MB), subia em ~45 s em vez de ~3 min; no `0.5c-512mb` (0,5 CPU, os mesmos 512 MB) sobe mais rápido. O primeiro sync completo usa ~380 MB.
- Frontend: `QCLI_API_BASE_URL` entra no build; rewrite de `/*` para `/index.html` (router em modo history); `sw.js` e `index.html` sem cache, para um deploy novo chegar aos usuários.
- Observabilidade: logs e métricas do Render + logs do job de sync.
- Primeiro sync em um banco vazio: `SYNC_RUN_ON_STARTUP=true` dispara o sync logo após a inicialização, fora da thread principal (a aplicação já responde ao health check enquanto baixa). Se o bulk não mudou desde o último sync, não faz nada. No Render ele fica ligado: o backend pago não hiberna e o sync diário (`SYNC_CRON`, 6h) roda no horário, mas conferir o Scryfall a cada deploy ou restart enche um banco novo sem esperar o dia seguinte. (No plano gratuito, onde o backend ficou até 2026-10-19, era o único sync: hibernado, o diário não rodava.)

---

## 8. Restrições transversais

- **Scryfall:** bulk atualizado a cada 12–24 h; preços são só estimativa e tendência, nunca transação; atribuição visível; imagens sem alteração e com crédito do artista; `User-Agent`/`Accept` em toda requisição; dados e busca gratuitos.
- **Escopo:** nada de printings, coleção, decks, contas, buscas salvas ou monetização. Um link opcional "support this project" (Ko-fi / Buy Me a Coffee) é o máximo permitido (PRD §5).
- **Extensibilidade:** features futuras (contas, coleção, decks) devem entrar como novos pacotes e novas tabelas sobre `cached_cards`/`card_faces`, sem mudar a camada de busca.

---

## 9. Ordem de construção

Segue o roadmap do PRD §6.

| Fase | Semanas | Entrega |
|---|---|---|
| 0 (pré-requisito) | — | `build.gradle.kts` + `gradlew`, `docker-compose.yml`, `.env.example` com variáveis da aplicação, Actuator `/health` |
| 1 — Data pipeline | 1–2 | Migração V1 (`cached_cards`, `card_faces`, `price_history`, `pg_trgm` + índices), job de sync do Oracle Cards, snapshot de preço |
| 2 — Search API | 3–4 | Endpoints de busca/filtros/ordenação, autocomplete, detalhe com faces e legalidade, tendência de preço |
| 3 — Frontend | 5–7 | Página de busca com filtros e autocomplete, página de detalhe (faces, legalidade, gráfico), PWA responsiva em Quasar |
| 4 — Polish, QA e lançamento | 8–9 | Testes de relevância da busca e de renderização de DFC/split/adventure, tuning de performance com o volume real do Scryfall, deploy em produção no Render |
