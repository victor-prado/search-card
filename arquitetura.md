# Arquitetura — MTG Card Search

> Descreve como o projeto está organizado: módulos, camadas, fluxo de dados e infraestrutura. O que o produto deve ser está na [visão](docs/produto/visao.md) e nas [propostas](docs/produto/README.md); em caso de conflito, a visão vence. As citações "PRD §x" apontam para o [PRD v4](docs/produto/historico/prd-v4.md), a referência de produto até 2026-10-20, hoje só histórico.

---

## 1. Visão geral

Ferramenta de busca e consulta de cartas de Magic: The Gathering, sem anúncios e sem conta de usuário. Para cada carta mostra oracle text, **uma** imagem e **um** preço representativos (a impressão canônica escolhida pelo Scryfall), tabela de legalidade em todos os formatos e o preço estimado de hoje.

**Uma carta = um resultado.** A busca devolve cartas, não impressões; no detalhe, um combobox deixa ver as outras impressões de papel da carta, com a imagem e o preço de cada uma (proposta 015, §5.1). O detalhe mostra também em quantos decks de torneio do Magic Online (Pauper e Modern) e do TopDeck.gg (Commander competitivo, o cEDH) a carta aparece, e cada deck tem uma página só de leitura (propostas 016 e 017, §4.5.5 e §4.5.6). Não há filtro por edição, comparação lado a lado, coleção, decks próprios, login nem monetização (PRD §3.3). Quando a carta foi impressa em português, ela guarda **uma** tradução oficial (nome, tipo e texto impressos), como atributo da carta e não como impressão (PRD §3.5, tarefas 34–41).

```text
┌──────────────────────┐    HTTPS/JSON     ┌───────────────────────────────┐   JDBC   ┌──────────────────┐
│  Frontend (PWA)      │ ────────────────▶ │  Backend                      │ ───────▶ │  PostgreSQL 16+  │
│  Quasar · Vue 3 · TS │ ◀──────────────── │  Kotlin · Spring Boot 4.x     │ ◀─────── │  pg_trgm         │
└──────────────────────┘   (sem auth)      └──────────────┬────────────────┘          └──────────────────┘
                                                          │ job diário
                                ┌─────────────────────────┼─────────────────────────┐
                                ▼                         ▼                         ▼
                       ┌──────────────────┐      ┌──────────────────┐      ┌──────────────────┐
                       │  Scryfall API    │      │  www.mtgo.com    │      │  TopDeck.gg API  │
                       │  Oracle Cards    │      │  listas de decks │      │  decks de cEDH   │
                       │  Default Cards   │      │  (HTML + JSON)   │      │  (JSON, chave)   │
                       └──────────────────┘      └──────────────────┘      └──────────────────┘
```

Princípios centrais:

1. **A busca do usuário nunca vai ao Scryfall.** O Scryfall, o site do Magic Online e o TopDeck.gg só são acessados pelo job de sincronização; todo o resto lê do Postgres local.
2. **O catálogo é um cache reconstruível.** Não existe conta de usuário; perder o catálogo significa rodar o sync de novo (PRD §7). O dado não reconstruível é o feedback dos usuários (`feedback`, tarefa 29, com cópia em issues do GitHub — tarefa 30) — por isso o Postgres está num plano pago, sem expiração. O feedback é um formulário anônimo (sem conta, login, e-mail nem IP), não uma tabela de usuário, então não fere o escopo (PRD §3.4).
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
| Ingestão | Job `@Scheduled` diário, bulks **Oracle Cards** (o catálogo) e **Default Cards** (as impressões) do Scryfall (JSON Lines com gzip) e, por último, as listas de decks do Magic Online (páginas HTML com o evento em JSON, §4.5.5) e do TopDeck.gg (API em JSON, §4.5.6), parse linha a linha em streaming (Jackson), escrita em lote |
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
│   └── db/migration/                   # V1__catalog.sql · V2__sync.sql · V3__card_stats.sql · V4__search_indexes.sql · V5__feedback.sql · V6__card_translations.sql · V7__card_translations_artist.sql · V8__card_translations_text_index.sql · V9__usage.sql · V10__exchange_rates.sql · V11__card_rulings.sql · V12__drop_price_history.sql · V13__card_printings.sql · V14__card_translations_printings.sql · V15__tournament_decks.sql · V16__deck_commanders.sql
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
├── docs/mockup/mockup.html             # mockup do frontend: 25 telas + diálogo de feedback (desktop e mobile), identidade Joinha — ver §5.1
├── docs/mockup/historico/              # mockups anteriores: mockup-arcana.html (Gota Arcana, tarefas 42–51) e mockup-ze.html (Zé Maninha, tarefas 18–41)
├── docs/marca/                         # identidade Joinha; a Gota Arcana e a do Zé em docs/marca/historico/
├── docs/banco-local.md · docs/performance.md   # banco local · medições e relevância da busca (Fase 4)
├── docs/feedback.md                    # moderação do feedback: conectar no banco do Render e aprovar nomes
├── docs/uso.md                         # métricas de uso: o que é contado, onde ver e as consultas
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
├── price/     # cotação do dólar (exchange_rates)
├── sync/      # job Scryfall: manifesto bulk, download, parse em streaming, upsert
├── feedback/  # "Opine": recebe e guarda o que o usuário escreveu, com limite por IP
├── usage/     # métricas de uso e comportamento: só totais, e o resumo semanal
├── deck/      # decks de torneio (propostas 016 e 017): a seção do detalhe e a página do deck
└── common/    # erros, paginação, configuração (CORS, Scryfall client), utilitários
```

Não existem pacotes `auth`, `user`, `collection`, `deck`, `allocation` nem `importexport` — tudo isso foi cortado no PRD v4.

### 4.2 Responsabilidades dos módulos

| Módulo | Responsabilidade principal | Tabelas |
|---|---|---|
| `sync` | Baixa o bulk **Oracle Cards** (uma linha por carta única, já colapsada na impressão representativa — **não** o Default Cards). Upsert em lote de cartas e faces (o preço de hoje fica em `cached_cards.price_usd`; sem histórico desde a proposta 010). Envia `User-Agent` e `Accept` em toda chamada ao Scryfall. Num segundo job, quando o arquivo muda, lê o bulk **Rulings** para guardar as notas de regras da Wizards (§4.5.3); num terceiro, também quando muda, o bulk **Default Cards**, para as impressões de cada carta (§4.5.4); num quarto, no máximo semanal, o bulk **All Cards**, só para a tradução oficial em português de cada carta (§4.5.1, tarefa 35); e, por último, as listas de decks do Magic Online (§4.5.5) e do TopDeck.gg (§4.5.6). | `cached_cards`, `card_faces`, `card_rulings`, `card_printings`, `card_translations`, `tournaments`, `decks`, `deck_cards` |
| `card` | Autocomplete < 200 ms (`pg_trgm` sobre `name`), busca por oracle text, filtros estruturados, ordenação, detalhe com todas as faces, a tabela de legalidade crua do Scryfall, a tradução e as notas de regras; as impressões de papel da carta (proposta 015). | `cached_cards`, `card_faces`, `card_translations`, `card_rulings`, `card_printings` |
| `price` | Leitura da cotação do dólar para os preços em reais (§4.5.2). O histórico de preço não é mais lido por ninguém (proposta 010). | `exchange_rates` |
| `feedback` | Recebe o diálogo "Opine" (`POST /api/feedback`): valida, limita envios por IP (em memória) e grava; depois do commit, em outra thread, copia cada um para uma issue num repositório privado do GitHub (tarefa 30, `feedback/github/`). Lista os nomes aprovados à mão para os agradecimentos (`GET /api/thanks`, tarefa 32). | `feedback` |
| `usage` | Métricas de uso e de comportamento (propostas 003 e 008), só totais: conta no servidor buscas, sugestões e detalhes (no `CardController`) e recebe do navegador a visita diária e eventos de uma lista fechada (`POST /api/usage`, `UsageEvents.kt`); soma em memória e grava a cada minuto; toda segunda, o resumo da semana como issue no repositório do feedback (`UsageReportJob`). Ver [`docs/uso.md`](docs/uso.md). | `usage_daily`, `usage_events`, `usage_card_views`, `usage_zero_results` |
| `deck` | Os decks de torneio (propostas 016 e 017): em quantos decks das últimas 4 semanas uma carta aparece, por formato (no Commander, também como comandante e com que comandantes), e os mais recentes com ela (`GET /api/cards/{id}/tournaments`); a página de um deck com as cartas e o preço (`GET /api/decks/{id}`). Só lê. | `tournaments`, `decks`, `deck_cards` |
| `common` | Tratamento de erros, paginação, CORS para a origem do frontend, `/health` (Actuator). | — |

### 4.3 API (proposta)

Sem autenticação. Prefixo `/api`. Só leitura, menos o envio de feedback.

| Método e rota | Descrição |
|---|---|
| `GET /api/cards/autocomplete?q=&limit=` | `[{id, name, typeLine, manaCost}]` (tipo e custo aparecem na sugestão, como no mockup): primeiro os nomes que começam com `q`, depois os parecidos (trigram); `limit` padrão 10, máx. 25. Alvo < 200 ms; o frontend faz debounce. Casa também com o nome em português, sem acento (tarefa 36): cada item traz `printedName` (`null` sem tradução) e `matchedLang` (`en` \| `pt`, qual dos nomes casou), sem repetir a carta quando os dois casam; os prefixos dos dois idiomas vêm juntos, em ordem alfabética do nome que casou. |
| `GET /api/cards/search` | Busca paginada. Parâmetros: `q` (nome, fuzzy), `text` (oracle text; todos os termos, `"frase entre aspas"`), `colors` + `colorMatch`, `identity` + `identityMatch`, `type` (todos os termos), `cmcMin`, `cmcMax`, `rarity` (uma ou mais), `format` (+ `legality`, padrão `legal`), `sort` (`relevance` — padrão com `q` \| `name` — padrão sem `q` \| `cmc` \| `price` \| `released`), `dir`, `page`, `size` (1–100, padrão 20). `q` casa com o nome em inglês ou em português (tarefa 36; a relevância é a melhor das duas) e cada item traz `printedName` (`null` sem tradução); `sort=name` continua pelo nome em inglês. Cada item traz também `priceBrl` (proposta 009): `priceUsd` × a cotação mais recente, em centavos, ou `null` sem preço ou sem cotação; `sort=price` segue pelo dólar, que dá a mesma ordem. `text` procura também no texto impresso em português, sem acento (tarefa 41): todos os termos no Oracle em inglês **ou** todos no texto em português — "damage dano" não acha nada. |
| `GET /api/cards/{id}` | Detalhe: campos da carta (incl. poder/resistência, lealdade, defesa), faces ordenadas por `face_index`, `legalities` na ordem de popularidade no Brasil (Commander, Pauper, Standard, Modern, Pioneer, Legacy…; formatos novos no fim, em ordem alfabética — `FORMAT_ORDER` em `CardDetailService`, tarefa 61; vêm todos, e a tela escolhe quais mostrar, §5.1), imagem, artista, preço (`priceUsd`, `priceBrl` e a cotação usada em `exchangeRate` = `{date, usdBrl}`, ou `null` sem cotação — proposta 009), `setCode`. Aceita também o `oracle_id`. 404 se não existir. `translations` (tarefa 37) = `{pt: {printedName, printedTypeLine, printedText, faces[{index, printedName, printedTypeLine, printedText, imageUrl}], imageUrl, artist, setCode, releasedAt}}`, ou `{}` sem tradução — o formato aceita outro idioma depois sem mudar a API. As faces têm o mesmo `index` de `faces`; `imageUrl` nulo = só placeholder no Scryfall, fica a imagem em inglês. Qualquer campo pode faltar numa impressão (a de Fire // Ice em português só tem os nomes). `rulings` (proposta 007) = `[{publishedAt, comment}]`, as notas de regras da Wizards em inglês, da mais antiga à mais nova e, no mesmo dia, na ordem do Scryfall; `[]` sem nenhuma. A busca e o autocomplete não trazem as notas. `printingsCount` (proposta 015) = quantas impressões de papel a carta tem (0 nas só online) e `setName` = o nome da edição da impressão representativa (`null` quando ela é só digital); a lista vem de `/printings`, só quando o combobox abre. |
| `GET /api/cards/{id}/printings` | As impressões de papel da carta (proposta 015), da mais nova à mais antiga (no mesmo dia, por set e número): `[{id, setCode, setName, collectorNumber, lang, releasedAt, rarity, imageUrl, faces[{index, imageUrl, artist}], artist, priceUsd, priceBrl, inPortuguese, representative}]`. `faces` só quando as faces têm imagem própria (DFC); `priceUsd` não foil; `priceBrl` pela cotação mais recente, como a busca; `inPortuguese` pelas chaves de `card_translations.printings` (§4.5.1); `representative` marca a de `cached_cards.id`, que pode não estar na lista quando é só digital. Aceita o `oracle_id`; 404 se a carta não existir; `[]` nas cartas só online e antes do primeiro sync das impressões. Não conta como detalhe aberto nas métricas. As 880 de Forest saem em ~4 ms. |
| `GET /api/cards/{id}/tournaments` | Os decks de torneio da carta (propostas 016 e 017): `{since, formats[{format, deckCount, decksWithCard, share, avgCopies, mainboardShare, commanders, commanding}], decks[{id, event, eventType, format, playedOn, players, placement, record, copies, commanders}]}`. O período são as últimas 4 semanas contando hoje (`since`); `share` = decks com a carta / decks do formato (0 a 1), `avgCopies` = cópias por deck que a tem (principal e sideboard), `mainboardShare` = a parte delas no principal; formatos do mais jogado ao menos. Só no `commander`: `commanders` = os 3 comandantes (ou pares, `cards[{id, name}]`) dos decks que têm a carta nas 99, com quantos decks, e `commanding` = `{decks, share, best}`, em quantos decks ela é a comandante e o melhor deles (colocação, depois mais jogadores, depois o mais novo), ou `null`; nos outros, `[]` e `null`. Até 5 decks, alternando entre os formatos (do mais jogado ao menos), do evento mais novo ao mais velho e, no mesmo evento, da melhor colocação; `commanders` de cada deck é o comandante dele (`[]` fora do Commander). Listas vazias para carta que ninguém jogou; 404 se a carta não existir. Aceita o `oracle_id`. Não conta como detalhe aberto. ~35 ms para a Island e ~115 ms para Sol Ring, que está em quase todo deck de cEDH. |
| `GET /api/decks/{id}` | Um deck de torneio: `{id, event{name, eventType, format, playedOn, players, source, url}, placement, record, incomplete, cards[{id, name, printedName, typeLine, manaCost, cmc, imageUrl, quantity, sideboard, commander, priceUsd, priceBrl}], totalUsd, totalBrl, cardsWithoutPrice, exchangeRate}`. Nada de quem jogou. `placement` nos Challenges e nos torneios do TopDeck.gg, `record` (`5-0`; no TopDeck.gg, vitórias-derrotas-empates, `4-2-1`) quando a fonte dá; `source` = `mtgo` ou `topdeck`; `incomplete` quando uma carta da lista não casou com o catálogo. Comandantes primeiro (`commander`), depois o principal e o sideboard, por valor de mana e nome; `imageUrl` é a `normal` da impressão representativa (a prévia); o total soma quantidade × preço das cartas que têm preço. 404 se não existir (ou já saiu pela retenção). ~6 ms. |
| `POST /api/feedback` | Corpo JSON `{usage, message, name, website}`, todos opcionais: pelo menos `usage` ou `message` com texto (até 2000 caracteres cada), `name` até 60. Espaços nas pontas são cortados e campo em branco vira `null`. `201` sem corpo; `400` com o que corrigir; `429` com `Retry-After` depois de 5 envios do mesmo IP em 1 hora (`FEEDBACK_RATE_LIMIT_MAX` / `_WINDOW`). `website` é uma armadilha para robôs (escondida no formulário): preenchida, a resposta é `201` e nada é gravado. |
| `POST /api/usage` | Corpo JSON (aceito também como `text/plain`, o que o `navigator.sendBeacon` manda sem preflight) `{visit: {firstThisWeek, visitedLastWeek, firstEver}, events: [{name, props}]}`, as duas partes opcionais: a visita diária que o navegador calcula das datas das próprias visitas e até 50 eventos da lista fechada (`usage/UsageEvents.kt`); o que não estiver nela é descartado. `204`; `400` com corpo malformado ou eventos demais; `429` depois de 30 envios do mesmo IP em 10 min. Nada que identifique a pessoa é guardado — ver [`docs/uso.md`](docs/uso.md). |
| `GET /api/thanks` | `["Ana", "Bruno"]`: os nomes aprovados à mão (`thanks_approved`) para os agradecimentos da página Sobre, uma vez cada (sem diferenciar maiúsculas), na ordem do primeiro feedback aprovado de cada pessoa. `Cache-Control: public, max-age=300`. Moderação em [`docs/feedback.md`](docs/feedback.md). |
| `GET /actuator/health` | Health check do Render. |

Notas:

- **Erros** no formato RFC 9457 (`application/problem+json`: `type`, `title`, `status`, `detail`, `instance`): 400 para filtro, paginação ou parâmetro inválido (o `detail` diz o que corrigir), 404 para carta ou rota inexistente, 500 genérico (detalhes só no log). Ver `common/api/ApiExceptionHandler.kt`.
- **CORS** só em `/api/**`, para as origens de `CORS_ALLOWED_ORIGINS` (separadas por vírgula), métodos `GET`/`HEAD`/`OPTIONS`, sem credenciais; em `/api/feedback` e `/api/usage`, `POST`/`OPTIONS` com o header `Content-Type`.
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
  └─ log de resultado (cartas processadas, duração, erro)
```

Decisões (implementadas na tarefa 6 — `sync/service/ScryfallSyncService.kt`, migração `V2__sync.sql`):

- **Controle de execução:** tabela `sync_runs` (início, fim, status, `source_updated_at`, contagens, erro). O sync é pulado quando o `updated_at` do bulk não é mais novo que o do último sync com `SUCCESS` — isso sobrevive a reinícios. Execuções concorrentes são barradas por `pg_try_advisory_xact_lock`.
- **Transação única:** o sync inteiro (download, upserts, registro em `sync_runs`) roda numa transação; uma falha deixa o catálogo anterior intacto e grava uma linha `FAILED`. Com o volume real (~35 mil cartas) leva ~11 s.
- **Mudança de impressão representativa:** upsert por `oracle_id` (`ON CONFLICT (oracle_id)`), que atualiza `id`; as FKs de `card_faces` (e das outras tabelas que apontam para a carta) têm `ON UPDATE CASCADE` (V2), então tudo acompanha a nova impressão.
- **Extras fora do catálogo:** objetos que não são cartas de jogo — layouts `art_series`, `token`, `double_faced_token`, `emblem`, `planar`, `scheme`, `vanguard`, `front_card` (~4 mil no bulk) — são ignorados, como a busca padrão do Scryfall faz. Nenhum é legal em formato algum.
- **Campos de cartas com faces:** quando faltam no nível da carta (transform / modal DFC), `mana_cost`, `oracle_text` (faces unidas por `\n//\n`), `colors` (união das faces), imagem e artista vêm das faces.
- **Faces:** substituídas a cada lote (delete + insert).
- **`cmc` = `NUMERIC(10,2)`** (V2): Gleemax tem mana value 1.000.000.
- **Sem histórico de preço** (proposta 010): o preço é só o de hoje, em `cached_cards.price_usd`; não há snapshot diário (a tabela `price_history` foi apagada na V12).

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

- **Separado do sync do catálogo:** uma falha aqui não toca no catálogo, e o catálogo não espera o download de 401 MB. O `SyncScheduler` roda o catálogo, as notas de regras (§4.5.3) e depois as traduções, cada um no seu `try` — se o catálogo falhar, as traduções ainda rodam sobre o catálogo que já está no banco. Com o catálogo vazio, não baixa nada (`EmptyCatalog`): as traduções se ligam às cartas por `oracle_id` (FK com `ON UPDATE CASCADE`).
- **Download fora da transação:** o arquivo é lido e as melhores impressões ficam em memória (uma por carta); só a troca da tabela (delete + insert em lote) roda numa transação curta, com um advisory lock próprio (`mtg-card-search:translations`) — não o do catálogo, que fica preso durante todo o sync dele.
- **`sync_runs.kind`** (V6): `oracle_cards`, `rulings` (§4.5.3), `printings` (§4.5.4), `translations_pt` ou `exchange_rates` (§4.5.2). O catálogo continua pulando pelo `updated_at` do Oracle Cards; as traduções pulam pelo `finished_at` do último sucesso. `cards_upserted` = cartas com tradução, `cards_skipped` = impressões em português não usadas (de cartas fora do catálogo, sem nada traduzido ou trocadas por uma melhor).
- **Por que no máximo semanal:** o sync do catálogo roda todo dia e a cada deploy (§7) — e, no plano gratuito, a cada vez que o backend acordava, várias vezes por dia —, e não pode baixar o All Cards a cada vez. O Scryfall não tem impressão em português depois de *Modern Horizons 3* (junho de 2024), então as traduções quase não mudam.
- **Nome traduzido:** algumas impressões em português vêm com o nome em inglês (a de Delver of Secrets em MID; a de ISD traz "Investigador de Segredos"), daí a preferência pela que tem o nome diferente do inglês. Nome de carta com faces = os `printed_name` das faces unidos por ` // `.
- **Imagem:** das impressões escolhidas, ~73% têm imagem `lowres` e ~27% só `placeholder`; nesse caso `image_url` fica nulo e o detalhe usa a imagem em inglês.
- **Artista** (V7, tarefa 39): o da impressão em português, para o crédito acompanhar a imagem dela (PRD §8); em ~10% das traduções não é o da impressão representativa (Lightning Bolt: Milivoj Ćeran na representativa, Irina Nordsol na CLB em português). A V7 apaga o registro do último sync das traduções, para o próximo sync preencher a coluna.
- **Cobertura:** 25,3 mil das 34,7 mil cartas do catálogo (73%) têm impressão em português; 25,1 mil com nome e 21,7 mil com texto traduzido. Por formato: Standard 30%, Pioneer 76%, Modern 83%, Commander 79%, Legacy 79%, Pauper 85%.
- **Em que impressões saiu em português** (V14, proposta 015): `card_translations.printings` guarda a chave `set:número` (`PrintingKey`) de toda impressão em português da carta, também as que não foram escolhidas, para o selo "em português" das impressões (§4.5.4). A impressão em português tem o set e o número da em inglês: 38.890 das 38.896 em 2026-11-30 (as outras seis são terras de um set promocional); 38.568 impressões de `card_printings` ficam marcadas. A V14 apagou o registro do último sync das traduções, para o próximo preencher a coluna; o sync, com ela, chega a 431 MB de memória, como antes.
- **Só tradução oficial** (PRD §3.5): não há tradução automática do Oracle.
- **Medido em 2026-10-16** (jar local num só núcleo, com as opções de JVM do `Dockerfile` e heap de 358 MB): 25.049 cartas com tradução, de 39.543 impressões em português lidas; 49 s e 47 s de CPU — no Render, ~2 min com 0,5 CPU (`0.5c-512mb`; no gratuito, com 0,1 CPU, passava de 8 min), uma vez por semana. Memória do processo até 433 MB (o sync do catálogo, logo antes, chegou a 357 MB): o heap fica no teto de sempre, e o que cresce é o lixo das 546 mil linhas lidas, que o SerialGC recolhe. `card_translations` ocupa 17 MB (9,7 MB de dados e 7,4 MB de índices) depois do primeiro sync — 25 MB em produção depois de dois, porque a troca (delete + insert) deixa o espaço das linhas antigas para o autovacuum reaproveitar; estabiliza em ~2× os dados. O banco local inteiro, 103 MB. A busca sem acento (`f_unaccent(lower(printed_name)) % …`) usa o índice e responde em ~3 ms.

### 4.5.2 Cotação do dólar (proposta 009)

Os preços vêm em dólar do Scryfall e são mostrados em reais pela PTAX de venda do Banco Central (serviço Olinda, dados abertos, `CotacaoDolarPeriodo`), uma por dia útil, guardada em `exchange_rates` (V10).

- **Quando:** no `SyncScheduler`, depois das traduções, num `try` próprio (`sync/service/ExchangeRateSyncService.kt`, `sync/client/PtaxClient.kt`). Pede do dia seguinte à última cotação guardada até hoje (no fuso de Brasília); com a tabela vazia, a última semana (`exchange-rate-sync.look-back`): basta a mais recente, e a semana cobre feriados. Já com a de hoje, nem chama a API.
- **Leitura** (`price/repository/ExchangeRateRepository.kt`): a busca converte no próprio SQL, com a cotação mais recente numa subconsulta que o Postgres roda uma vez por consulta (`PRICE_BRL_SQL`); o detalhe lê a mais recente. Sem cache em memória: a consulta da cotação mais recente usa a chave primária.
- **Dia sem cotação** (fim de semana, feriado, hoje antes do boletim de fechamento, ~13h): não tem linha; a conversão usa a última anterior. Como o sync roda às 6h UTC, a cotação mais nova é quase sempre a do dia útil anterior.
- **Falha:** só o log e uma linha `FAILED` em `sync_runs` (`kind = exchange_rates`, `cards_upserted` = cotações gravadas); os preços seguem com a última cotação guardada. Timeout de 20 s, para um Banco Central lento não prender o job.
- **User-Agent** do projeto, o mesmo do Scryfall.

### 4.5.3 Notas de regras (proposta 007)

As notas de regras (rulings) da Wizards de cada carta vêm do bulk **Rulings** do Scryfall: medido em 2026-10-21, 5,4 MB compactado, 79,7 mil rulings de 20,1 mil cartas (99,9% da Wizards, 69 do próprio Scryfall), 16 MB de texto. Cada linha traz `oracle_id`, `source`, `published_at` e `comment`. Ficam em `card_rulings` (V11), chave `(oracle_id, position)`, que também serve para ler as notas de uma carta.

- **Quando:** no `SyncScheduler`, logo depois do catálogo, num `try` próprio (`sync/service/RulingsSyncService.kt`, `RulingsWriter.kt`): uma falha não toca no catálogo nem nos outros jobs. Pula, como o catálogo, quando o `updated_at` do bulk não é mais novo que o do último sucesso (`sync_runs.kind = rulings`); com o catálogo vazio, não baixa nada.
- **Só da Wizards** (`source = wotc`, decisão da proposta 007) e só de cartas do catálogo; o resto é descartado. `cards_upserted` = cartas com nota, `cards_skipped` = notas descartadas.
- **Ordem:** `position` numera as notas de cada carta na ordem em que o arquivo as traz (0 = primeira); o texto vai como veio, em inglês, sem os espaços das pontas.
- **Troca da tabela:** o arquivo é lido fora da transação e as notas ficam em memória; só a troca (delete + insert em lote) roda numa transação curta, com advisory lock próprio (`mtg-card-search:rulings`), como as traduções. A FK por `oracle_id` (`ON UPDATE CASCADE`) segue a carta quando a impressão representativa muda.
- **Medido no staging em 2026-10-29** (backend gratuito, 0,1 CPU): 78.903 notas de 19.855 cartas, 803 descartadas (do Scryfall ou de cartas fora do catálogo), em 43 s com o download; a carta com mais notas tem 32. `card_rulings` ocupa 27 MB depois do primeiro sync. A memória não foi medida.

### 4.5.4 Impressões (proposta 015)

Todas as impressões de cada carta do catálogo vêm do bulk **Default Cards** do Scryfall (uma linha por impressão, em inglês ou na única língua em que saiu): medido em 2026-11-30, 81 MB compactado, 657 MB aberto, 120 mil linhas. Ficam em `card_printings` (V13): set, nome da edição, número, língua, data, raridade, imagem (`normal`; nas DFC, também por face, em `faces` JSONB), artista e preço em dólar (não foil). Só o detalhe as lê (`card/repository/CardPrintingRepository.kt`, §4.3); a busca continua em `cached_cards`.

- **Quando:** no `SyncScheduler`, depois das notas de regras, num `try` próprio (`sync/service/PrintingsSyncService.kt`, `PrintingRecord.kt`, `PrintingsWriter.kt`). Pula quando o `updated_at` do bulk não é mais novo que o do último sucesso (`sync_runs.kind = printings`); com o catálogo vazio, não baixa nada. `PRINTINGS_SYNC_ENABLED` desliga.
- **O que fica de fora:** os layouts que o catálogo ignora (§4.5), as impressões só digitais (`digital`: MTGO, Arena) e as de cartas fora do catálogo. `cards_upserted` = impressões gravadas, `cards_skipped` = linhas descartadas.
- **Troca da tabela em streaming:** ao contrário das notas de regras e das traduções, as linhas não ficam em memória (seriam ~100 mil): a tabela é esvaziada e preenchida em lotes de 1.000 enquanto o arquivo chega, numa transação só, como o catálogo, com advisory lock próprio (`mtg-card-search:printings`). Quem lê vê as impressões anteriores até o commit, e uma falha no meio as mantém (`PrintingsSyncFailureTests`). A FK por `oracle_id` (`ON UPDATE CASCADE`) segue a carta quando a impressão representativa muda.
- **Cartas sem impressão de papel:** 809 cartas do catálogo só existem online (Alchemy e afins) e ficam sem nenhuma linha; em ~1,9 mil a impressão representativa é digital (MTGO, Arena) e não está na tabela, embora a carta tenha outras.
- **Medido em 2026-11-30** (jar local num só núcleo, com as opções de JVM do `Dockerfile` e heap de 358 MB): 103.973 impressões de 34.320 cartas, de 120.277 linhas, em 14 s e ~13 s de CPU — no Render, ~30 s com 0,5 CPU, por isso todo dia, quando o arquivo muda; no staging (0,1 CPU), ~2 min. Memória do processo até 418 MB, rodando só esse sync (o processo começa em ~310 MB). As terras básicas têm mais de 850 impressões cada; a mediana é 2. `card_printings` ocupa 40 MB (28 MB de dados e 13 MB de índice) depois do primeiro sync e 76 MB depois do segundo, porque a troca deixa as linhas antigas para o autovacuum, como nas traduções; sem preço não foil, 17 mil.

### 4.5.5 Decks de torneio (proposta 016)

As listas de decks que o Magic Online publica em `www.mtgo.com` (operado pela Daybreak Games), de Pauper e Modern: não há API; o índice de cada mês (`/decklists/AAAA/MM`) liga a uma página por evento, e cada página traz o evento em JSON num script (`window.MTGO.decklists.data`). Ficam em `tournaments`, `decks` e `deck_cards` (V15). A escolha da fonte e os termos estão na proposta 016, "Decisões".

- **Quando:** no `SyncScheduler`, por último, num `try` próprio (`sync/service/MtgoDecklistSyncService.kt`, `sync/client/MtgoClient.kt`); com o catálogo vazio, não faz nada. Cada rodada olha os eventos das últimas 4 semanas dos formatos acompanhados (`mtgo-decklists.formats`) e lê só as páginas que ainda não estão no banco, uma por vez, com 1 s de pausa e o `User-Agent` do projeto. Ao contrário dos syncs do Scryfall, nada é trocado: os eventos novos são acrescentados e os de mais de 180 dias (`MTGO_DECKLISTS_RETENTION`) apagados; por isso o id de um deck não muda e serve à URL.
- **O que se lê** (`MtgoEventRecord.kt`): nos Challenges, o formato, a data, o número de jogadores e a colocação final de cada deck (`final_rank`) e a campanha (`winloss`); nas Leagues, uma amostra de decks 5-0 por dia, sem colocação e com o formato só no nome. As linhas repetidas de uma carta (uma por impressão no MTGO) somam. **Nada de quem jogou é guardado** (princípio 4): o login só junta a colocação ao deck.
- **Nome → carta** (`MtgoCardNames.kt`): pelo nome inteiro, pela frente das cartas de duas faces (o MTGO escreve só `Delver of Secrets`) e pelas split escritas com `/` (`Wear/Tear`); o resto — os nomes "Universes Within" do MTGO, como `Darval, Whose Web Protects` para Spider-Man, Web-Slinger — pergunta ao Scryfall (`GET /cards/named?fuzzy=`) uma vez por nome por rodada, aceitando só nome ou `printed_name` iguais e cartas do catálogo. Uma carta sem par fica de fora e marca o deck como incompleto; na primeira carga real, nenhuma ficou.
- **Site lento:** o MTGO leva de meio segundo a mais de 30 s por página e às vezes manda para o índice uma página que existe. Por isso cada evento é gravado na hora, numa transação curta (uma carga longa interrompida por um deploy guarda o que leu, e a próxima lê só o que falta); índice e página têm uma segunda tentativa depois de 10 s (menos a página que o site manda para o índice, `MtgoEventMissingException`); timeout de 60 s; uma página que falha é lida de novo nas rodadas seguintes, enquanto está no período; e três ou mais páginas falhando todas contam como queda (`FAILED`), uma ou duas só são puladas. Duas rodadas não se sobrepõem no processo (trava em memória), e a chave única `(source, source_id)` impede um evento repetido.
- **`sync_runs.kind = mtgo_decklists`:** `cards_upserted` = decks gravados, `cards_skipped` = linhas de carta sem par.
- **Medido em 2026-12-01** (local, `bootRun`, rede com proxy): a primeira carga leu 139 eventos de Pauper e Modern das últimas 4 semanas, 3.783 decks, em 18 min — o tempo é do site, não da CPU; uma página falhou. Memória do processo até 346 MB. `deck_cards` com 111 mil linhas ocupa 16 MB; em 6 meses de retenção, perto de 700 mil linhas e ~100 MB, a maior tabela do banco depois do catálogo — o limite é 1 GB (§6). As rodadas diárias leem só os eventos do dia (umas dez páginas).

### 4.5.6 Decks de cEDH (proposta 017)

Os decks de Commander competitivo (cEDH) vêm da API do TopDeck.gg, a plataforma de torneios usada no cEDH: `POST https://topdeck.gg/api/v2/tournaments` com o jogo, o formato `EDH`, um intervalo de datas, o mínimo de jogadores e as colunas `decklist`, `wins`, `draws` e `losses`; devolve os eventos terminados, cada um com a classificação final e a lista de cada jogador. A chave (grátis) vai crua no header `Authorization` (`TOPDECK_API_KEY`; vazia, o sync fica desligado), e os termos pedem o crédito visível "Dados fornecidos por TopDeck.gg" onde os dados aparecem e proíbem raspar o site. Ficam nas mesmas tabelas do Magic Online (`source = topdeck`), com o comandante marcado em `deck_cards.commander` (V16). A escolha da fonte e os termos estão na proposta 017, "Decisões".

- **Quando:** no `SyncScheduler`, depois do Magic Online, num `try` próprio (`sync/service/TopDeckSyncService.kt`, `sync/client/TopDeckClient.kt`); com o catálogo vazio, não faz nada. As listas só aparecem quando o evento termina, por isso cada rodada olha a última semana; sem nenhum sucesso dentro do período (a primeira, ou depois de uma queda), as 4 semanas inteiras. Pede de 2 em 2 dias, com 13 s entre os pedidos (o limite é de 5 por minuto), e grava só os eventos que ainda não estão no banco, cada um numa transação curta. Como no Magic Online, nada é trocado: os eventos com mais de 4 semanas (`TOPDECK_DECKLISTS_RETENTION`, `28d`) são apagados, e o id de um deck não muda.
- **O que se lê** (`TopDeckEventRecord.kt`): só os torneios com 16 ou mais jogadores (`TOPDECK_MIN_PLAYERS`); ligas, eventos de equipe e eventos sem nenhuma lista ficam de fora. A colocação é a ordem da classificação final, e a campanha, vitórias-derrotas-empates. De cada lista, os `Commanders` (marcados como comandante) e o `Mainboard`; adesivos e atrações não. **Nada de quem jogou é guardado** (princípio 4): o nome do jogador e o id dele no TopDeck.gg são descartados na leitura. O link do evento é `https://topdeck.gg/event/<id>`.
- **Carta:** cada carta da lista já vem com o `oracle_id` do Scryfall, então não há casamento por nome; uma carta fora do catálogo fica de fora e marca o deck como incompleto (na primeira carga real, nenhuma).
- **Falha:** a resposta é lida em streaming (Jackson), com timeout de 120 s; um pedido que falha tem uma segunda tentativa depois de 30 s, e falhando de novo a rodada fica `FAILED`, com os eventos já gravados mantidos.
- **`sync_runs.kind = topdeck_decklists`:** `cards_upserted` = decks gravados, `cards_skipped` = cartas fora do catálogo.
- **Medido em 2026-12-09** (local, `bootRun`): a primeira carga leu 314 eventos e 7.051 decks das últimas 4 semanas em 3 min 50 s, quase tudo na pausa entre os pedidos; memória do processo até 457 MB (sem as opções de JVM do `Dockerfile`). `deck_cards` com 687 mil linhas de cEDH ocupa 122 MB; com a retenção de 4 semanas, fica nisso.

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
| `RULINGS_SYNC_ENABLED` | Liga o sync das notas de regras da Wizards (padrão `true`) — §4.5.3 |
| `PRINTINGS_SYNC_ENABLED` | Liga o sync das impressões de cada carta (padrão `true`) — §4.5.4 |
| `MTGO_DECKLISTS_ENABLED` / `MTGO_DECKLISTS_FORMATS` / `MTGO_DECKLISTS_RETENTION` | Liga o sync dos decks de torneio do Magic Online (padrão `true`), os formatos acompanhados (padrão `pauper,modern`) e por quanto tempo os eventos ficam (padrão `180d`) — §4.5.5 |
| `TOPDECK_DECKLISTS_ENABLED` / `TOPDECK_API_KEY` / `TOPDECK_MIN_PLAYERS` / `TOPDECK_DECKLISTS_RETENTION` | Liga o sync dos decks de cEDH do TopDeck.gg (padrão `true`; sem a chave, fica desligado), a chave da API (secreta, `sync: false` no `render.yaml`), o mínimo de jogadores de um torneio (padrão `16`) e por quanto tempo os eventos ficam (padrão `28d`) — §4.5.6 |
| `EXCHANGE_RATE_SYNC_ENABLED` | Liga a busca da cotação do dólar no Banco Central (padrão `true`) — §4.5.2 |
| `USAGE_ENABLED`, `USAGE_RATE_LIMIT_MAX` / `_WINDOW`, `USAGE_REPORT_ENABLED`, `USAGE_REPORT_CRON`, `USAGE_REPORT_ON_STARTUP` | Métricas de uso e o resumo semanal (padrões: ligadas; 30 envios por IP em 10 min; resumo às segundas, 8h51 em São Paulo; desligado no staging) — [`docs/uso.md`](docs/uso.md) |

HikariCP com ~10 conexões (PRD §7).

---

## 5. Frontend

### 5.1 Telas

O PRD define **duas telas**:

| Rota (proposta) | Tela | Conteúdo |
|---|---|---|
| `/` | Busca | Campo com autocomplete debounced, filtros (cor, identidade de cor, tipo, faixa de CMC, raridade, formato/legalidade), ordenação, lista de resultados |
| `/cards/:id` | Detalhe | Imagem representativa (ou a da impressão escolhida, proposta 015), mana cost, type line, oracle text de todas as faces (flip para DFC), tabela de legalidade e preço atual |
| `/decks/:id` | Deck de torneio | O evento e a colocação, o deck principal por tipo e o sideboard, o preço do deck e de onde vem a lista; no desktop com espaço, a prévia da carta (proposta 016); num deck de cEDH, os comandantes antes do principal (proposta 017). `?carta=` diz de que carta veio |

**O frontend segue o mockup `docs/mockup/mockup.html`** — um HTML autocontido (abra no navegador; links entre as telas) com vinte e cinco telas e o diálogo de feedback, com a interface em português e a identidade visual **Joinha** do Mana Bem (a gota de mana com um sinal de certo e as cinco cores embaixo em bolinhas, paleta Mata e sol, Baloo 2 nos títulos — ver [`docs/marca/`](docs/marca/README.md)). Os mockups das identidades anteriores ficam em `docs/mockup/historico/`.

| Tela do mockup | Elementos principais |
|---|---|
| Início — desktop e mobile | A rota `/` sem nada buscado, como a página de um buscador (tarefa 84): no cabeçalho só "Sobre" e "Opine" (no celular, só "Opine"); no centro o símbolo grande, "Mana Bem" com o selo Beta, "Pra você mandar bem no Magic", o que o app faz, o seletor Nome da carta / Texto da carta e o campo; "Filtros avançados" abre os filtros (no desktop, um painel em três colunas com "Limpar" e "Ver cartas"; no celular, a gaveta de filtros) |
| Busca de cartas — desktop | Cabeçalho (logo, "Sobre" e o botão "Opine", em sol claro, que abre o diálogo de feedback; por enquanto sem "Apoie o projeto"); um campo de busca com alternância **Nome da carta** / **Texto da carta** (no celular, **Nome** / **Texto**; → `q` / `text`); painel de filtros (cor — o símbolo de mana de cada uma —, *Relação com as cores*, linha de tipo, CMC mín./máx., raridade, legal no formato); chips dos filtros ativos; ordenação (nome, valor de mana, preço, lançamento) com botão de direção crescente/decrescente; resultados em tabela (miniatura + carta + tipo + selo DFC, custo com símbolos de mana oficiais, raridade, preço em reais); aviso de preço estimado; rodapé com atribuição |
| Detalhe da carta — desktop | No cabeçalho, "Buscar outra carta" e o botão "Busca avançada" (proposta 012); "Voltar aos resultados"; imagem sem cortes com botão de virar a face; crédito do artista; o combobox "Impressão" com a impressão mostrada (proposta 015); layout (ex.: Transform · DFC), CMC, identidade e raridade; cada face (Frente / Verso) com custo, tipo, texto, **poder/resistência** e indicador de cor; abaixo das faces, um embaixo do outro e com a largura toda, os formatos (a legalidade), as notas de regras da Wizards, em inglês (proposta 007), e o preço estimado em reais, com o dólar e a cotação ao lado ("não é preço de venda"), sem histórico (proposta 010); "Dica:" nas cartas de duas faces; atribuição ao Scryfall e aviso de projeto não oficial |
| Sem resultado — desktop e mobile | A gota apagada, "Nenhuma carta encontrada", explicação e atalhos ("Buscar no texto da carta", limpar filtros) |
| Busca com autocompletar — mobile | Sugestões com tipo e custo; "Ver todos os resultados para …"; barra fixa com Filtros, ordenação e direção |
| Resultados — mobile | Lista em cartões com miniatura, custo, raridade e preço |
| Gaveta de filtros — mobile | Os filtros do desktop em uma coluna; só valem em "Ver N resultados" |
| Busca avançada no detalhe — desktop | O painel de filtros da página inicial aberto logo abaixo do cabeçalho do detalhe, sobre a página, com a linha "Começa com os filtros da busca de onde você veio: …", "Limpar" e "Ver cartas" (proposta 012) |
| Impressões — desktop | O combobox "Impressão" aberto: a lista sob ele, com "Filtrar por edição ou ano…", "Mais novas" / "Mais baratas" / "Em português" e uma opção por impressão (miniatura, edição, código, ano, raridade, selos "em português" e "representativa", preço; ✓ na mostrada) (proposta 015) |
| Detalhe da carta — mobile | O detalhe do desktop em uma coluna (carta de uma face só): o combobox "Impressão" sob a imagem, texto, formatos, notas de regras e preço; no cabeçalho, o símbolo, o campo "Buscar outra carta…" e o botão de busca avançada, e "Voltar aos resultados" no topo da página (proposta 012) |
| Impressões — mobile | A lista de impressões numa gaveta de baixo ("Impressão · N"), com "Mais novas" / "Mais baratas", o filtro e "Só as que saíram em português" (proposta 015) |
| Em torneios — desktop e mobile | No detalhe, abaixo dos formatos: por formato, a barra e "23% dos decks · 3,6 cópias em média", e os cinco decks mais recentes com a carta (evento, data, colocação, cópias), cada um abrindo a página do deck; "Listas publicadas no site do Magic Online, sem o nome de quem jogou" (proposta 016) |
| Em torneios com Commander — desktop e mobile | A seção com a linha do Commander (proposta 017): "9% dos decks de cEDH"; para uma carta que é comandante, "Comandante em 8% dos decks · melhor resultado: 1º de 72 jogadores"; "Mais com Magda · Ral · Etali" (ou "Nas 99 de outros, mais com …"), cada nome um link para a carta; nos decks recentes de cEDH, "comandante" ou "com X" no lugar das cópias; a nota diz as duas fontes e dá o crédito ao TopDeck.gg |
| Deck de torneio — desktop e mobile | O título com o evento e a colocação, os selos, o deck principal num cartão separado por tipo (duas colunas no desktop), o sideboard em outro, a carta de origem em destaque; à direita, numa coluna que acompanha a rolagem, a prévia da carta sob o mouse, o preço do deck e de onde vem a lista; no celular, sem prévia e com o preço logo depois do título (proposta 016) |
| Deck de cEDH — desktop e mobile | A página do deck com o cartão "Comandantes · 2" (as imagens, os nomes, o custo e o preço) antes do "Deck principal · 98", sem sideboard; selos "Commander (cEDH)" e "100 cartas"; "De onde vem esta lista" com "Dados fornecidos por TopDeck.gg" e "Ver o torneio no TopDeck.gg ↗" (proposta 017) |
| Busca avançada no detalhe — mobile | A gaveta de filtros aberta pelo botão do cabeçalho do detalhe, com o título "Busca avançada" (proposta 012) |
| Carregando — mobile | A gota com o certo e o arco de sol girando em volta, "Procurando…" e a lista em esqueleto |
| Sobre — desktop e mobile | Página estática (rota `/sobre`, `AboutPage`, tarefa 28), aberta pelo "Sobre" do cabeçalho no desktop e pelo "Sobre o projeto" do rodapé no mobile): o que o app faz, "Por que uma gota com um certo?" (o símbolo e as cinco bolinhas), aviso de beta com o botão "Opine", origem dos dados (Scryfall, preço estimado), autoria (foto e nome) e agradecimentos a quem deu feedback e quis aparecer, e o aviso da Política de Conteúdo de Fãs da Wizards. Os nomes vêm de `GET /api/thanks` (tarefa 32); sem nenhum aprovado, ou se a API falhar, a seção diz que quem deixar o nome junto com o feedback aparece ali, e o resto da página não depende disso |
| Opine — diálogo | Abre pelo "Opine" do cabeçalho e da tela Sobre (no celular, em tela cheia), com o título "Conta pra gente": "Para que você usaria o Mana Bem?", "Diga o que quiser" e "Seu nome (opcional)" — quem deixa o nome pode aparecer nos agradecimentos da tela Sobre, depois de aprovado à mão. "Enviar" só com texto em uma das perguntas; depois, o agradecimento (pelo nome, se houver), com o símbolo e faíscas. Vai para `POST /api/feedback` (tarefas 29 e 31) |

O botão de feedback é **"Opine"** (o diálogo se chama "Conta pra gente") e o modo de busca pelo texto é **"Texto da carta"** ("Texto" no seletor do celular). O cabeçalho termina numa linha de 1 px (`--border`).

Símbolos de custo de mana: os oficiais, pelo pacote `mana-font` (tarefa 21) — `css/mana-symbols.scss` importa só as partes de custo e de indicador de cor, com a fonte em woff2 (187 KB, offline no PWA); `utils/mana.ts` traduz cada símbolo do Scryfall para a classe do mana-font (um teste confere todas contra o CSS do pacote) e o que a fonte não tiver vira um círculo com texto. O texto de cada face (em inglês e em português) e as notas de regras desenham cada `{…}` do Scryfall com o mesmo símbolo, em linha com o texto (`CardText`, `parseCardText` em `utils/mana.ts`, proposta 011): só a notação do Scryfall vira símbolo, a energia e o caos ficam sem o círculo, como na carta, o que a fonte não tiver vira o círculo com texto (`.mana-pip`), e o leitor de tela ouve o nome em português ("virar", "mana branca ou azul", `manaSymbolName`); o dado da API não muda. O indicador de cor das faces usa o círculo oficial (`ms-ci`). O filtro de cor e o chip da cor ativa também usam o símbolo oficial (`ColorSymbol`, tarefa 83); as bolinhas das cores (`ManaDot`) ficam só para a marca, na página Sobre; a raridade usa o diamante na cor da raridade (preto, prata, dourado, laranja), sempre com o nome ao lado (`RarityBadge`) — ver `docs/marca/README.md`.

Campos que o mockup pede além do schema do PRD — adicionados na migração `V3__card_stats.sql` (tarefa 8) e preenchidos pelo sync:

- **Poder/resistência, lealdade e defesa** (battles) em `cached_cards` e `card_faces`, como texto (o Scryfall usa `*`, `1+*`, `X`…).
- **Cores e indicador de cor por face** (`card_faces.colors`, `card_faces.color_indicator`) e `cached_cards.color_indicator` (ex.: Dryad Arbor).

Se algo do mockup contrariar o PRD, o PRD vence.

**Cartas em português** (PRD §3.5; o mockup ganhou essas telas antes — busca na tarefa 38, detalhe na 39):

- **Busca** (tarefa 38): no modo nome, a dica à direita do campo diz "em inglês ou português, tolera erros" e o exemplo vira "Ex.: Lightning Bolt ou Raio". Cada sugestão mostra em cima o nome que casou com o que foi digitado (`matchedLang`), com o trecho digitado em negrito sem diferenciar acentos (`findIgnoringAccents` em `utils/format.ts`), e embaixo o outro nome e o tipo ("Lightning Bolt · Instant" para quem digitou "rai"; "Raio · Instant" para quem digitou "lightning b"). Na tabela e nos cartões do celular, o nome em português vai numa linha própria entre o nome e o tipo, em tom secundário, cortado com reticências se não couber. Não aparece quando a impressão em português manteve o nome em inglês (`translatedName`). No modo texto (tarefa 41), a dica diz "no texto em inglês ou português" e o exemplo, "Ex.: draw a card ou compre um card".
- **Detalhe** (tarefa 39): com tradução, um segmentado **Inglês / Português** ("Idioma do texto") logo abaixo do título e dos selos. Começa em inglês — o Oracle é a referência —, com a nota "Texto Oracle, com as erratas atuais". A escolha fica no navegador (`localStorage`, `composables/card-language.ts`) e vai para a URL como `?lang=pt` (com `router.replace`, então "voltar" continua indo para a busca); um link com `?lang=pt` abre em português.
  - **Em português** (`inLanguage` em `utils/card-faces.ts`): título, tipo e texto de cada face como impressos, campo a campo — o que a tradução não tiver fica em inglês. Nota: "Texto impresso em português: pode não ter as erratas atuais. As regras valem pelo texto Oracle, em inglês."; se a impressão só traz os nomes (Fire // Ice → "Fogo // Gelo"), "A impressão em português só traz o nome; o texto aparece em inglês, como no Oracle.".
  - **Imagem:** a da impressão em português só quando é real (não placeholder) e tem o artista (V7), sem alteração; o crédito vira o artista dela e o combobox "Impressão" diz "Impressão em português · CLB · 2022" (proposta 015); numa carta sem impressões de papel, quem diz é o crédito, "Impressão em português: CLB · 2022" (no celular numa linha própria, sem o "·", porque não cabe ao lado do artista e a quebra começava a linha com o ponto). Uma impressão escolhida no combobox traz a imagem dela, também com o Português. Sem isso, a imagem e o crédito em inglês ficam.
  - Custo, P/R, identidade, legalidade e preço não mudam. O título da aba continua o nome em inglês.
- **Sem tradução** (~27% do catálogo, e toda carta depois de MH3): sem o seletor, e um aviso discreto no lugar dele: "Esta carta não foi impressa em português. O texto aparece em inglês, como no Oracle."

**Identidade Joinha:** tema claro com os tokens de `css/app.scss` — verde `--brand` `#1B7A5A` e `--accent`/`--primary` `#14654A`, Mata fechada `--ink` `#0F2A24` no texto e no rodapé, sol `--sun` `#F2B33D` (filete do rodapé, arco do carregando) e sol claro `--sun-soft` `#FFD77A` (botão "Opine" e Restrita, sempre com texto `--ink`), `--green-light` `#8FD9B6` nos links do rodapé, `--text-muted` `#536B65` (≥ 4,5:1), as cinco cores em `--mana-*`; o fundo `--bg` `#F6F7EF` e os cartões, o cabeçalho e os campos `--surface` `#FFFDF7`, em tom de papel (Cordel sutil, [proposta 013](docs/produto/propostas/013-cordel-sutil.md); o fundo fica nesse tom para o `--legal-outline` seguir em 3:1); o sol escuro `#D89B1C` e o verde claro `#4FB389` nunca levam texto. Baloo 2 700/800 nos títulos (`.font-display`, peso 800) e Nunito Sans no texto, auto-hospedadas (`@fontsource`, só os pesos usados). A marca — `AppLogo` (símbolo a partir de 38 px, abaixo só a gota; "Mana Bem" com o "Bem" em `--brand`), favicon, ícones do PWA e os SVGs de `assets/marca/` (`gota`, `gota-gravada`, `simbolo`, `simbolo-apagado`, `simbolo-faiscas`) — é gerada por `docs/marca/gerar-marca.py` e `gerar-png.mjs`; as cores do mockup vêm do `PALETA` de `docs/marca/exploracao/gerar-mockup-joinha.py`. A gota é a gravada (a face da sombra em hachura de xilogravura, proposta 013) a partir de 32 px: o símbolo, os estados, o Opine, o Sobre, a dica do detalhe, o carregando, a contagem de resultados e o `AppLogo` de 32 a 37 px; a lisa fica no favicon, nos ícones do PWA, no filtro de cores e no fim de folheto do detalhe, onde a hachura vira borrão. Os ícones dos componentes do Quasar vêm do conjunto `svg-material-icons`, sem fonte de ícones. Diferenças conhecidas do mockup: na dica das cores o mockup mostra a bolinha clara e o app a gota com o certo, como nas outras dicas; no topo do Sobre, no desktop, o mockup empilha o símbolo acima do título e o app o põe ao lado. As identidades anteriores (Zé Maninha e Gota Arcana) e as migrações estão em [`docs/historico/identidades-visuais.md`](docs/historico/identidades-visuais.md).

**Acessibilidade (tarefa 27):** `e2e/a11y.spec.ts` roda o axe-core (WCAG 2.1 A/AA) em todas as telas do mockup, desktop e mobile, e falha em violação séria ou crítica — hoje não há nenhuma, de nenhum nível. O detalhe também roda no alto contraste do Windows (`forcedColors: 'active'`), sem a regra de contraste, que nesse modo é do sistema. Foco visível em todos os controles (contorno `--accent`, verde, ou a sombra `--focus-ring`). Alvos de toque de pelo menos 44 px; onde o mockup desenha 40 px (seletor Nome/Oracle, limpar busca, período do preço, logo), um `::after` invisível aumenta a área sem mudar o visual. Ilustrações decorativas com `aria-hidden` (o símbolo nos estados é decorativo: o título diz tudo; no Sobre, tem texto alternativo). Animações (o arco do carregando, o esqueleto) param com `prefers-reduced-motion`.

**PWA e peso:** o service worker pré-carrega ~1 MB (JS, CSS, a fonte mana-font de 187 KB e só os subconjuntos latinos das fontes em woff2); os demais subconjuntos (cirílico, vietnamita…) e os `.woff` antigos ficam em cache só quando usados (`extendPWAGenerateSWOptions` em `quasar.config.ts`). Sem screenshots de referência nos E2E (`toHaveScreenshot`): a renderização de fontes muda entre máquinas e o CI, e os testes ficariam instáveis; o visual foi conferido contra o mockup por prints de 1440 px e 390 px.

**Métricas de uso (propostas 003 e 008):** na abertura, `App.vue` avisa a visita do dia (`usage.reportVisit`, com o evento `client`) e, quando a aba fica oculta, fecha a busca em andamento e manda o que está na fila num beacon. A busca conta como começou (`SearchBox` emite se foi Enter ou pausa; a sugestão, com a posição), o tempo, os filtros usados e, pelo `searchTracker` (`utils/behavior.ts`), como terminou — clique e posição (`CardResults` emite o índice), busca refeita em até 60 s ou abandono. O detalhe conta a troca para Português, o clique em "Ver na LigaMagic", a abertura de "Ver mais N notas" nas notas de regras (`rulings_more`) e, no combobox "Impressão", a abertura (`printings_open`) e a escolha de outra impressão (`printing_select`, com a posição, a ordem e o filtro de português; proposta 015); a página inicial, a abertura de "Filtros avançados", e o detalhe, a de "Busca avançada" (`advanced_filters_open` com `from` = `home` ou `card`, proposta 012). A seção "Em torneios" conta que apareceu (`tournament_section_view`, com o formato mais jogado, `commander` incluído) e a página do deck, que abriu (`deck_open`, `from` = `card` ou `direct`; proposta 016). O Sobre diz o que é contado, em "De onde vêm os dados". Os envios nunca mostram erro nem atrasam a tela.

**Preço em reais (proposta 009):** a API manda o preço em dólar e em reais (§4.3); a tela mostra reais e, numa lista, uma moeda só — reais quando todo item com preço tem o valor em reais, senão tudo em dólar, o que só acontece antes do primeiro sync da cotação (`priceCurrency` em `utils/format.ts`). No detalhe, "≈ R$ 4,38" em destaque e, abaixo, "US$ 0,87 · dólar a R$ 5,04 em 22 de out." (a cotação usada). Os avisos dizem de onde vem o número: preço nos EUA (TCGplayer, via Scryfall) convertido pelo dólar do Banco Central, que pode ser diferente nas lojas brasileiras; o Sobre diz o mesmo em "De onde vêm os dados". No fim do bloco de preço, "Ver na LigaMagic ↗" abre a página da carta lá numa aba nova (`ligaMagicUrl` em `utils/format.ts`: `?view=cards/card&card=` com o nome em inglês como a LigaMagic escreve — duas faces pela frente, `Delver of Secrets`; as outras com o nome inteiro, `Fire // Ice`, `Bonecrusher Giant // Stomp`) — só um link, sem dado deles nem comissão — e conta o evento `price_link`.

**Versão beta:** enquanto o app estiver em beta, o cabeçalho mostra o selo "Beta" ao lado do nome e o rodapé diz "Versão beta" — deixa claro para os primeiros usuários que dados e recursos ainda podem mudar. Sai quando o app for lançado.

Requisitos transversais de UI (PRD §8): atribuição ao Scryfall visível (rodapé ou detalhe), imagem sem corte/recolor/marca d'água, crédito do artista visível, preço sempre apresentado como estimativa.

### 5.2 Estrutura proposta

```text
frontend/src/
├── boot/          # fonts (Baloo 2, Nunito Sans, mana-font) · axios ($api)
├── router/        # duas rotas + 404, sem guarda de autenticação
├── layouts/       # MainLayout (cabeçalho com selo Beta e Sobre, e no detalhe o campo e a "Busca avançada"; rodapé com atribuição Scryfall e, no celular, "Sobre o projeto")
├── pages/         # CardSearchPage, CardDetailPage, DeckPage, AboutPage, ErrorNotFound
├── components/    # feedback: FeedbackDialog, FeedbackIcon
│                  # busca: SearchHome, SearchBox, FilterPanel, AdvancedSearchPanel (filtros em três colunas + "Ver cartas"), FilterSheet (a gaveta do celular), ColorSymbol, SortControl, CardResults, SearchLoading
│                  # detalhe: CardFaces, CardText, CardRulings, CardPrice, LegalityTable, CardVignette (o fim de folheto), PrintingSelect · PrintingList (as impressões), CardTournaments (os decks de torneio)
│                  # deck: DeckPrice
│                  # comuns: AppLogo, BrandMessage, ManaDot (só no Sobre), ManaCost, RarityBadge, CardName, CardThumb, EnvironmentBanner (só no staging)
├── composables/   # back-to-search (voltar aos resultados), feedback-dialog (abre o diálogo único)
├── utils/         # search-state (busca ↔ query string ↔ API), feedback, mana, format, card-faces, printings (impressões), decks (decks de torneio), debounce, environment (staging), usage · usage-events · behavior (métricas)
├── services/api/  # http.ts (axios, ApiError; conta os erros) · cards.ts (cardApi) · decks.ts (deckApi) · feedback.ts (feedbackApi) · usage.ts (visita e eventos, em lote)
├── types/         # api.ts: DTOs espelhando a API
├── assets/marca/  # gota (lisa e gravada), simbolo (normal, apagado, com faíscas) — gerados por docs/marca/gerar-marca.py
└── css/           # app.scss (tokens Joinha) · mana-symbols.scss · quasar.variables.scss
```

Cliente da API (tarefa 13): arrays vão como parâmetros repetidos (`colors=U&colors=R`), que é o que o Spring aceita; filtros vazios são omitidos; erros RFC 9457 viram `ApiError`; cada chamada aceita um `AbortSignal`. Testes unitários com Vitest (`npm test`); testes E2E das duas telas com Playwright (`npm run test:e2e`, API simulada com respostas capturadas da API real — ver `frontend/README.md`).

Busca e filtros vivem na **query string** da rota (sem Pinia), para que uma busca seja compartilhável por link e o botão "voltar" funcione — substitui a necessidade de "saved searches" sem conta.

Tela de busca (tarefa 14) — decisões onde o mockup não é explícito:

- **Query string:** `q` (nome) ou `text` (Oracle; `mode=oracle` com o campo vazio), `colors=UR`, `ident=at_most|exact`, `type`, `cmcMin`, `cmcMax`, `rarity=rare,mythic`, `format`, `sort`, `page` (começa em 1). Valores inválidos voltam ao padrão. Conversões em `utils/search-state.ts`, com testes.
- **Cor × identidade:** há um só seletor de cores; o select "Relação com as cores" diz o que ele filtra — *Tem essas cores* = cores da carta (`colors`, `at_least`, o `c:` do Scryfall); *Cabe num deck dessas cores (Commander)* / *É exatamente dessas cores* = identidade (`identity` com `at_most` / `exact`). Uma dica abaixo explica a opção escolhida.
- **Filtros:** cada cor é o seu símbolo de mana oficial (`ColorSymbol`, 24 px no painel e 30 px na gaveta do celular, com os nomes simples: Branco, Azul, Preto, Vermelho, Verde; marcada, o botão ganha a borda `--accent` e o anel `--focus-ring`), Incolor é o símbolo C; abaixo do select "Relação com as cores", uma dica com a gota (`colorScopeHint` em `utils/search-state.ts`) diz o que as cores marcadas vão achar. Campo com valor fica com a borda verde. Na gaveta do mobile, "Limpar" e fechar ficam no topo.
- **Raridade:** as quatro caixas marcadas (padrão) = sem filtro; a última marcada não desmarca. *special*/*bonus* só aparecem sem filtro.
- **Ordenação:** "Relevância" só com busca por nome (é o padrão nesse caso; senão, nome). Direção: ao trocar o critério, vale a mais natural (preço e lançamento do maior/mais novo, nome e CMC crescentes); ao lado, o par crescente/decrescente (`dir` na query string só quando foge da natural; `SortControl`). Relevância não tem direção (os botões ficam desabilitados).
- **Resultados:** "N cartas encontradas" ("1 carta encontrada", "Nenhuma carta encontrada") com a gota com o certo; chips dos filtros ativos (`activeFilterChips`) com × no desktop para tirar só aquele filtro (`removeChip`), e numa linha rolável no celular; tabela Carta · Custo · Raridade · Preço (R$) com o verso em tom secundário e o selo DFC; no celular, cartões com custo e raridade à esquerda e "R$" à direita. Aviso de preço completo no desktop, curto no celular.
- **Carregando, vazio e erro:** uma busca nova (primeira ou com outras palavras/modo) mostra a gota com o certo e o arco de sol girando em volta, "Procurando…" com o resumo (`searchSummary`) e a lista em esqueleto (`SearchLoading`); paginar, filtrar ou ordenar mantém os resultados antigos esmaecidos. Sem resultado: a gota apagada e "Nenhuma carta encontrada" (`BrandMessage`) com o texto do modo (`emptyResult`), "Buscar no texto da carta" / "Buscar pelo nome" (leva o termo para o outro modo) e "Limpar filtros" (só com filtros). Erro da API, carta inexistente no detalhe e rota desconhecida (`ErrorNotFound`) usam o mesmo padrão ("Não foi possível falar com o servidor", "Carta não encontrada", "Essa página não existe"), com "Tentar de novo" ou "Buscar cartas". A gota é decorativa (o título diz tudo). O arco e o esqueleto param com `prefers-reduced-motion`.
- **Quando busca:** texto e campos digitados aplicam após uma pausa (500 ms na busca — na página inicial, só com Enter —, 400 ms nos filtros); botões, caixas e selects, na hora. Sugestões no modo nome a partir de 2 letras (200 ms de debounce, requisição anterior cancelada); escolher uma abre o detalhe.
- **Mobile (< 1024 px):** lista em cartões, barra fixa com Filtros (com o número de filtros ativos), ordenação e um botão que inverte a direção; os filtros abrem numa gaveta e só valem em "Ver N resultados" (contagem ao vivo) — a gaveta também tem "Ordenar por" com direção, que vale junto.
- **Página inicial** (tarefa 84, `SearchHome`): é a busca sem palavras, filtros nem ordenação (`isHome` em `utils/search-state.ts`; o modo pode mudar sem sair dela). Não busca nada — a lista do catálogo inteiro só aparece por "Ver cartas" sem nada marcado, que leva a `?sort=name`. Digitar não sai dela numa pausa (`SearchBox` com `autoCommit` desligado): só Enter, "Ver todos os resultados" ou uma sugestão. Sair dela cria uma entrada no histórico (o resto da busca troca a atual), então "voltar" e o logo do cabeçalho voltam a ela, e tirar o último filtro de uma busca sem palavras também. No cabeçalho, sem o logo (ele está grande no centro), com a mesma altura de antes, para o `QLayout` não remedir. Abrir "Filtros avançados" conta o evento `advanced_filters_open`.
- **Topo dos resultados:** o seletor Nome/Texto e o campo, sem cartão de boas-vindas; o título "Buscar cartas" fica só para leitor de tela, e no celular o seletor e o campo continuam o cabeçalho branco. O rótulo do campo é só para leitor de tela; a dica à direita diz o que o modo faz.
- **Miniaturas:** versão `small` da mesma imagem do Scryfall (12 KB contra 88 KB), sem corte.

Tela de detalhe (tarefa 15) — decisões onde o mockup não é explícito:

- **Preço sem histórico** (proposta 010, `CardPrice`): só o preço de hoje da impressão representativa (ou da escolhida no combobox, e o aviso diz "impressão de Innistrad (ISD)"), sem seletor de período nem gráfico; não há endpoint de histórico. O aviso começa por "Preço de hoje nos EUA…".
- **Impressões** (proposta 015, `PrintingSelect` e `PrintingList`, funções em `utils/printings.ts`): sob a imagem e o crédito, "Impressão · N no total" (`printingsCount` do detalhe) e o combobox fechado com a miniatura, a edição (`setName`) e "código · ano · preço". A lista só é pedida (`GET …/printings`) quando ele abre, ou quando o link já traz `?impressao=`. No desktop (≥ 1024 px) abre num `QMenu` sob ele, com o foco no campo de filtro, que é o `role="combobox"` da lista (`aria-activedescendant`; setas, Home/End, Enter escolhe, Esc fecha e o foco volta); no celular e no tablet, num `QDialog` de baixo, sem abrir o teclado. Filtro por todas as palavras em edição, código, ano e número, sem acento; "Mais baratas" põe as sem preço no fim; uma moeda só para a lista. Escolher uma impressão troca a imagem (a de cada face nas DFC), o artista, a edição e o preço (`withPrinting`); texto, faces, formatos, notas e o selo de raridade continuam os da carta. A escolha vai para a URL como `?impressao=<set>-<número>` com `router.replace` ("voltar" continua indo à busca), e a representativa tira o parâmetro. Com o Português, o texto segue traduzido e a imagem é a da impressão escolhida; sem escolha e com a imagem da tradução, o combobox fechado diz "Impressão em português · CLB · 2022". Quando a representativa é só digital, nenhuma opção fica marcada. Sem impressões de papel (cartas só online), o combobox não aparece e o crédito diz "Impressão representativa: SET". Conta `printings_open` e `printing_select`.
- **Faces:** um painel por face (Frente / Verso, Carta / Aventura, Normal / Invertida, Face N) com custo, tipo, texto e P/R, lealdade ou defesa; sem custo, mostra o indicador de cor. Carta de uma face só = um painel sem título, com o custo ao lado do nome. Imagem por face só nas DFC (o botão vira a imagem e destaca o painel); split e aventura usam a imagem única da carta.
- **Legalidade:** só os formatos mais jogados, no papel e no MTG Arena, numa lista só para a tabela e o filtro "Legal no formato" (`FORMATS` em `utils/format.ts`, nessa ordem): Commander, Pauper, Standard, Modern, Pioneer, Legacy, Vintage e os do Arena — Historic, Timeless, Alchemy e Brawl (tarefa 85). Os outros que o Scryfall informa (Oathbreaker, Penny Dreadful, Old School, PreDH…) ficam de fora, para a lista ficar curta (`shownLegalities`); a API continua mandando todos, e um link antigo com `format=` de um deles ainda filtra. Nota abaixo: "Os formatos mais jogados, no papel e no MTG Arena, como informados pelo Scryfall."
- **Visual do mockup:** coluna da imagem com sombra, botão "Ver verso"/"Ver frente" com borda verde, créditos (no celular numa linha só) e a dica nas cartas de duas faces ("Dica:" com a gota com o certo); título 44 px (32 px no celular) com o verso em tom secundário; selos de layout e CMC, a identidade com os símbolos oficiais e a raridade (`RarityBadge`, que saiu do crédito da imagem); carta de uma face mostra a linha de tipo sob o título, e o painel só aparece se houver texto ou P/R. Faces em cartões (a face mostrada com borda verde) e P/R em selo. O cordel fica em segredo no detalhe ([proposta 014](docs/produto/propostas/014-cordel-em-segredo.md)): as faces, os formatos, as notas de regras, o preço e a dica têm cantoneiras, só os quatro cantos de um filete duplo 6 px para dentro da borda (`.cantoneiras` em `app.scss`: um `::before` com máscara de quatro quadrados de 16 px; na dica, `--cantoneira` é o amarelo `--filete-tip`); a face mostrada, e só ela, tem também o filete fino inteiro por dentro (`.filete`), que acompanha a face ao virar a carta; "Formatos", "Notas de regras" e "Preço estimado" têm uma marca curta embaixo (`.marca`, um filete duplo de 28 px); e no pé da página, antes do rodapé, o fim de folheto (`CardVignette`: dois filetes duplos com a gota lisa de 20 px, `aria-hidden`, só com a carta carregada). No alto contraste do Windows as cantoneiras somem (viraria uma linha forte na cor do sistema) e o filete fino também, porque é `box-shadow`; a marca e o fim de folheto, que são bordas, ficam. A legalidade tem o título "Formatos", num cartão branco, com uma pílula por formato na ordem de `FORMATS` (`LegalityTable`): legal, cheia em verde com ✓; não legal, só contorno (`--legal-outline`, 3,2:1 no cartão) com ✕; banida, contorno tracejado vermelho (`--legal-banned`) com ⊘ e "· banida"; restrita, em sol claro com "· restrita a 1 cópia" (`legalityPill` em `utils/format.ts`). O status nunca depende só da cor: forma, ícone e texto (legal e não legal por escrito só para leitor de tela, com a legenda "✓ legal ✕ não legal" ao lado do título). A banida não é preenchida de vermelho porque, no daltonismo vermelho-verde, ficaria parecida com a legal; no alto contraste do Windows (`forced-colors`), a legal ganha borda grossa. Ocupa 2 linhas no desktop e 5 no celular.
- **Notas de regras** (proposta 007, `CardRulings`): "Notas de regras · N", "Da Wizards of the Coast, em inglês" (no celular, onde ficam entre os formatos e o preço, "Só existem em inglês."), cada nota com a data ("24 de set. de 2011", `formatFullDate`) numa coluna à esquerda do texto (no celular, acima), em `lang="en"`, da mais antiga à mais nova. Até três abertas (`RULINGS_SHOWN`); com mais, "Ver mais N notas" / "Ver menos" (`aria-expanded`), e só abrir conta o evento. Sem notas, a seção não aparece. Com o Português escolhido, a seção não muda. O Sobre diz, em "De onde vêm os dados", que as notas são da Wizards, em inglês.
- **Voltar:** se a página veio da busca, "Voltar aos resultados" faz `router.back()` e a busca volta como estava; aberta por link direto, vira "Buscar cartas" e vai para `/`. Fica no topo da página também no celular, onde o cabeçalho tem o campo de busca (proposta 012; `composables/back-to-search.ts`).
- **Em torneios** (proposta 016, `CardTournaments`): abaixo dos formatos, pedida (`GET …/tournaments`) depois que o detalhe carrega — o detalhe não espera, e uma falha só esconde a seção; sem nenhum deck no período, ela não aparece. Por formato, a barra (decorativa) e "27% dos decks · 3,5 cópias em média", com "principalmente no sideboard" quando menos da metade das cópias está no principal; até cinco decks com evento, data, "4º de 44 jogadores" ou "5-0" e as cópias, cada um um link para `/decks/:id?carta=<carta>`, alternando entre os formatos para o cEDH, que tem mais eventos, não tomar a lista. No Commander (proposta 017), "23% dos decks de cEDH" sem as cópias (é sempre uma), e embaixo, quando é comandante, "Comandante em 8% dos decks · melhor resultado: 1º de 72 jogadores" (link para o deck) e, dos decks em que está nas 99, "Nas 99 de outros, mais com" (ou só "Mais com") até três comandantes ou pares, pelo nome curto (`commanderShortName`: a frente, até a vírgula — "Kinnan", "Rograkh e Thrasios"), cada um um link para a carta; nos decks recentes de cEDH, "comandante" ou "com Kinnan" no lugar das cópias. A nota diz as fontes dos formatos mostrados (`tournamentSources`) e, com o Commander, "Dados de cEDH fornecidos por TopDeck.gg" com o link. Com o Português, a seção não muda.

Página do deck (propostas 016 e 017, `DeckPage` e `DeckPrice`, funções em `utils/decks.ts`) — decisões onde o mockup não é explícito:

- **Título:** o evento e a colocação ("Pauper Challenge 32 · 4º lugar") ou a campanha ("Pauper League · 5-0"); no celular, a colocação numa linha própria, sem o ponto. Sem arquétipo nem quem jogou. Selos: formato ("Commander (cEDH)" nos do TopDeck.gg), data, jogadores (nos Challenges e no cEDH) e "60 cartas · 15 no sideboard" (sem sideboard, só "100 cartas").
- **Comandantes** (proposta 017): num cartão próprio antes do deck principal, "Comandante" ou "Comandantes · 2", cada um com a imagem `normal`, o nome (link para o detalhe), o custo e o preço; a carta de origem em destaque, como na lista. Saem dos grupos do principal (`commanders`, `mainDeckGroups`), que conta só as 99.
- **Tipos:** pela frente da linha de tipo (`cardGroup`): criatura antes de tudo (artefato-criatura e terreno-criatura são criaturas), terreno-artefato é terreno, depois planeswalker, batalha, instantânea, feitiço, artefato, encantamento, terreno. Duas colunas de altura parecida no cartão do deck principal quando ele tem 700 px (`twoColumns`: cada tipo vai para a mais curta).
- **Linhas:** quantidade, nome (link para o detalhe; o nome em português embaixo, como na busca), custo (em branco nos terrenos) e o preço de uma cópia, numa moeda só para a lista (`priceCurrency`). A carta de `?carta=` em destaque, com "(a carta de onde você veio)" para leitor de tela; um deck incompleto avisa que alguma carta ficou de fora.
- **Prévia:** como no MTGGoldfish e no mtgdecks.net, a imagem `normal` do Scryfall num painel no topo da coluna da direita, acima do preço e de "De onde vem esta lista"; começa na carta de origem (ou na primeira do principal) e troca com o mouse sobre um nome ou o foco no link; decorativa para leitor de tela. A coluna inteira acompanha a rolagem (`position: sticky`), e a imagem tem 260 px para ela caber na tela. Só existe quando as colunas têm 944 px (600 da lista + 24 + 320), medido pelo `q-resize-observer`, não por um tamanho de tela fixo; sem isso (celular, tablet, janela estreita), a coluna desce sem a prévia, nenhuma imagem é pedida, e o preço vem logo depois do título.
- **Preço:** "≈ R$ 92,91" do deck inteiro, com o sideboard e os comandantes, e o dólar e a cotação embaixo; o aviso diz que é a soma das impressões representativas, quantas cartas sem preço ficaram de fora e que não é preço de venda.
- **Origem:** "De onde vem esta lista" diz o Magic Online, com "Ver no Magic Online ↗", ou o TopDeck.gg, com "Dados fornecidos por TopDeck.gg" e "Ver o torneio no TopDeck.gg ↗" (`event.source`).
- **Voltar:** "Voltar para Lightning Bolt" (o nome da frente da carta de `?carta=`) volta pelo histórico quando dá, senão abre a carta; aberto por link sem `?carta=`, "Buscar cartas". O título da aba vira "Pauper League · 5-0 · Mana Bem". Deck inexistente: "Deck não encontrado", com o padrão das outras mensagens.

Diálogo "Opine" (tarefa 31) — decisões onde o mockup não é explícito:

- **Um diálogo só** (`FeedbackDialog`, no `MainLayout`), aberto pelo botão do cabeçalho e pelo da página Sobre (`composables/feedback-dialog.ts`). Tela cheia abaixo de 600 px, como no mockup, com Cancelar/Enviar lado a lado no rodapé.
- **Rascunho:** fechar sem enviar guarda o que foi escrito; só um envio bem-sucedido limpa o formulário.
- **Enviando:** campos travados (`readonly`) e "Enviando…" no botão. Decidido quando o backend era gratuito e hibernava (~1 min para acordar): o envio espera até 90 s (`FEEDBACK_TIMEOUT_MS`) e, depois de 4 s, avisa que está acordando o servidor ("Acordando o servidor…"). No `0.5c-512mb` (desde 2026-10-19) ele não hiberna, e o aviso só aparece num envio lento, como durante um deploy.
- **Erro** (não está no mockup): a gota apagada acima dos botões, com a mensagem do caso (`feedbackError`: sem conexão, 429 "muitos recados seguidos", 400, outro), o texto continua no formulário e o botão vira "Tentar de novo".
- **Limites** iguais aos do backend (`maxlength` 2000/2000/60; contador só perto do fim) e a armadilha `website` fora da tela e fora da ordem de tabulação.
- **Texto do nome:** "pode agradecer" / "pode aparecer" em vez de "vai", porque o nome só entra nos agradecimentos depois de aprovado à mão (tarefa 32). O mockup foi atualizado junto (tarefa 33).
- **Privacidade (tarefa 33):** abaixo do nome, "Guardamos só o que você escrever aqui, sem e-mail nem login. Mudou de ideia? Mande outro recado pedindo para apagar."; nos agradecimentos, "Quer tirar seu nome daqui? Mande um feedback pedindo." Como apagar está em [`docs/feedback.md`](docs/feedback.md).

Cabeçalho e rodapé (tarefa 20):

- **Cabeçalho:** logo + selo Beta (na página inicial, sem o logo); na busca e na página Sobre, o link "Sobre" (desktop; destacado na própria página). O botão "Opine" (sol claro) abre o diálogo de feedback (tarefa 31), também na busca e na página Sobre, e no celular; o "Apoie o projeto" e `QCLI_SUPPORT_URL` saíram (tarefa 28). No detalhe, um campo "Buscar outra carta" (o `SearchBox` em modo `compact`, só por nome e sem o seletor: sugere cartas como a busca e a sugestão abre a carta, Enter abre a busca por nome; o campo fica vazio a cada navegação) e o botão **"Busca avançada"** (proposta 012); no celular, o logo vira só o símbolo (40 px, leva ao início), o botão só o ícone (44 px) e as sugestões ocupam a largura do cabeçalho. "Busca avançada" começa dos filtros e da ordenação da busca de onde a carta veio (`previousSearch` em `back-to-search.ts`, `advancedSearchStart` em `utils/search-state.ts`), senão vazia: no desktop (≥ 1024 px) abre logo abaixo do cabeçalho, sobre a página, o painel em três colunas da página inicial (`AdvancedSearchPanel`), com uma linha dizendo de que busca os filtros vieram, e fecha com Esc, clique fora ou navegação; no celular e no tablet, a gaveta da busca (`FilterSheet`) com o título "Busca avançada". "Ver cartas" / "Ver N resultados" abre a busca com os filtros e o nome que estiver digitado no campo, numa entrada nova do histórico (`advancedSearch`: sem nada, a lista inteira por nome, `?sort=name`), e conta `advanced_filters_open` com `from=card`. No celular as variações têm a mesma altura: se o cabeçalho muda de altura entre telas, o `QLayout` remede num laço de `ResizeObserver`.
- **Sobre (tarefa 28):** a página `/sobre` do mockup (`AboutPage`), no lugar do diálogo da tarefa 20. Abre pelo "Sobre" do cabeçalho (desktop) ou pelo "Sobre o projeto" do rodapé (celular, menos na própria página). "Voltar para a busca" volta aos mesmos resultados quando veio de uma busca e abre uma busca nova nos outros casos (`composables/back-to-search.ts`); o título da aba vira "Sobre · Mana Bem". A foto do autor está em `assets/autor.jpg` (288 px, 17 KB).
- **Rodapé:** fundo Mata fechada (`--ink`) com o filete de sol, atribuição ao Scryfall e "Versão beta · Mana Bem é um projeto de fã…".
- **Imagem:** a versão `normal` do Scryfall, só com os cantos arredondados como o próprio Scryfall exibe; crédito do artista e o combobox "Impressão" logo abaixo; a raridade fica nos selos, ao lado da identidade. O título da aba passa a ser o nome da carta.

---

## 6. Banco de dados

Schema de referência no PRD §4. Tabelas:

| Tabela | Conteúdo | Dono |
|---|---|---|
| `cached_cards` | Uma linha por carta única (Oracle Cards), com a impressão representativa | `sync` escreve, `card` lê |
| `card_faces` | Faces secundárias de DFC / split / adventure (`face_index` 0 = frente) | `sync` escreve, `card` lê |
| `feedback` | O que o usuário escreveu no diálogo "Opine" (as duas respostas, o nome opcional e `thanks_approved`), sem IP nem contato. Não se reconstrói | `feedback` escreve e lê os nomes aprovados; a aprovação é à mão, por SQL ([`docs/feedback.md`](docs/feedback.md)) |
| `card_translations` | A tradução oficial em português de cada carta que tem uma (nome, tipo e texto impressos, faces em JSONB, imagem, artista, set e data da impressão escolhida, e as chaves `set:número` de todas as suas impressões em português), chave `(oracle_id, lang)`. Reconstruível pelo sync. ~25 mil linhas, 17 MB com índices depois do primeiro sync e ~2× isso depois dos seguintes (25 MB em produção, 2026-10-16) | `sync` escreve, `card` lê |
| `card_rulings` | As notas de regras da Wizards de cada carta (V11): data e texto em inglês, na ordem do Scryfall, chave `(oracle_id, position)`. Reconstruível pelo sync. ~80 mil linhas de ~20 mil cartas | `sync` escreve, `card` lê |
| `card_printings` | Cada impressão de papel de cada carta (V13): edição, número, data, raridade, imagem, artista e preço em dólar, do bulk Default Cards (§4.5.4). Reconstruível pelo sync. ~104 mil linhas, 40 MB depois do primeiro sync e ~2× isso depois dos seguintes | `sync` escreve, `card` lê |
| `tournaments` · `decks` · `deck_cards` | Os decks de torneio do Magic Online (V15, proposta 016) e do TopDeck.gg (proposta 017): o evento (fonte, id na fonte, nome, tipo, formato, data, jogadores, URL), cada deck (colocação, campanha, incompleto) e as cartas de cada um (quantidade, principal ou sideboard, comandante — V16 —, pelo `oracle_id`). Nada de quem jogou. Só acrescentadas e apagadas pela retenção (180 dias no Magic Online, 4 semanas no cEDH), então reconstruíveis só enquanto a fonte publica. Magic Online: ~3,8 mil decks e 111 mil cartas por 4 semanas (16 MB), ~100 MB em 6 meses; cEDH: ~7 mil decks e 690 mil cartas (122 MB), estável | `sync` escreve, `deck` lê |
| `exchange_rates` | A PTAX de venda do dólar por dia útil (V10), para os preços em reais (§4.5.2). ~250 linhas por ano. Reconstruível pelo Banco Central | `sync` escreve, `card` lê (pelo repositório de `price`) |
| `usage_daily` · `usage_events` · `usage_card_views` · `usage_zero_results` | Métricas de uso (V9): totais por dia (métricas e eventos do navegador) e por semana (cartas abertas; termos das buscas sem resultado, apagados depois de 8 semanas). Nenhuma coluna de IP, ID ou navegador. Não se reconstrói, mas perder é só perder histórico | `usage` escreve e lê |

Convenções:

- A migração V1 precisa de `CREATE EXTENSION IF NOT EXISTS pg_trgm;` antes dos índices trigram. (`gen_random_uuid()` é nativo a partir do Postgres 13.)
- `colors`, `color_identity` e `legalities` são JSONB armazenados exatamente como vêm do Scryfall.
- Toda mudança de schema é uma migração Flyway nova; nunca editar uma migração já aplicada. Sempre `git pull` antes de criar uma, para não colidir números de versão entre máquinas (PRD §7).

**Volume e o limite de 1 GB do Postgres:** sem o `price_history` (apagado na V12, proposta 010), que crescia ~30 mil linhas por dia e levaria o banco ao limite em cerca de um ano, as maiores tabelas são reconstruíveis pelo sync (`cached_cards`, `card_printings`, `card_rulings`, `card_translations`) e não crescem com o tempo; as de uso crescem poucas linhas por dia. Os decks de torneio crescem até a retenção e param: ~100 MB os do Magic Online (§4.5.5) e ~120 MB os de cEDH (§4.5.6).

---

## 7. Infraestrutura e ambientes

| Ambiente | Onde | Observações |
|---|---|---|
| Local | Docker Compose (Postgres) + backend e frontend locais | `.env` a partir do `.env.example` |
| Render (atual) | `render.yaml`: Postgres (`0.1c-256mb`) e backend (Docker, `0.5c-512mb` desde 2026-10-19) pagos, frontend (static site) no plano gratuito, região Virginia | O backend não hiberna, então o sync diário roda no horário — ver [`docs/deploy-render.md`](docs/deploy-render.md) |
| Staging (homologação, tarefa 66) | `render.yaml`, no fim: Postgres gratuito (expira em 30 dias), backend gratuito (hiberna) e static site, publicados da branch `staging` | Igual à produção, menos as traduções (desligadas) e a cópia do feedback no GitHub; faixa "Homologação" no site (`QCLI_ENVIRONMENT=staging`, tarefa 67). Fluxo: branch de trabalho → `staging` → `main` — ver [`docs/deploy-render.md`](docs/deploy-render.md) |
| Produção (lançamento) | Render, planos pagos (os atuais, `0.5c-512mb` web + `0.1c-256mb` Postgres, ou maiores) | Backups recomendados: o banco guarda o feedback, que o sync não reconstrói |

- Deploy a partir do GitHub por Blueprint ([`render.yaml`](render.yaml)); auto-deploy da `main` só depois que o CI passa (`autoDeployTrigger: checksPass`, tarefa 65); trabalho diário em feature branches. `buildFilter` separa backend e frontend.
- CI no GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml), tarefa 64), a cada push em qualquer branch: `./gradlew test` com Postgres 17 e, no frontend, lint, typecheck, Vitest, build do PWA e E2E do Playwright. Só verifica; quem publica é o Render.
- Imagem do backend ([`Dockerfile`](Dockerfile)): JRE 21 com CDS (treino no build) e JIT só C1. No plano gratuito (0,1 CPU e 512 MB), subia em ~45 s em vez de ~3 min; no `0.5c-512mb` (0,5 CPU, os mesmos 512 MB) sobe mais rápido. O primeiro sync completo usa ~380 MB.
- Frontend: `QCLI_API_BASE_URL` entra no build; rewrite de `/*` para `/index.html` (router em modo history); `sw.js` e `index.html` sem cache, para um deploy novo chegar aos usuários.
- Observabilidade: logs e métricas do Render + logs do job de sync.
- Primeiro sync em um banco vazio: `SYNC_RUN_ON_STARTUP=true` dispara o sync logo após a inicialização, fora da thread principal (a aplicação já responde ao health check enquanto baixa). Se o bulk não mudou desde o último sync, não faz nada. No Render ele fica ligado: o backend pago não hiberna e o sync diário (`SYNC_CRON`, 6h) roda no horário, mas conferir o Scryfall a cada deploy ou restart enche um banco novo sem esperar o dia seguinte. (No plano gratuito, onde o backend ficou até 2026-10-19, era o único sync: hibernado, o diário não rodava.)

---

## 8. Restrições transversais

- **Scryfall:** bulk atualizado a cada 12–24 h; preços são só estimativa e tendência, nunca transação; atribuição visível; imagens sem alteração e com crédito do artista; `User-Agent`/`Accept` em toda requisição; dados e busca gratuitos.
- **TopDeck.gg** (proposta 017): só pela API, com a chave, nunca raspando o site; no máximo 5 pedidos por minuto; o crédito "Dados fornecidos por TopDeck.gg", com o link, onde os dados de cEDH aparecem (a seção "Em torneios" e a página do deck); nada de quem jogou.
- **Escopo:** nada de filtro por edição, coleção, decks próprios, contas, buscas salvas ou monetização; as impressões só aparecem no detalhe (proposta 015); os decks de torneio são públicos e só de leitura (propostas 016 e 017). Um link opcional "support this project" (Ko-fi / Buy Me a Coffee) é o máximo permitido (PRD §5).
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
