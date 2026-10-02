# Arquitetura — MTG Card Search

> Documento derivado do [PRD v4](PRD.md) (*Search Only, One Card = One Result*). Descreve como o projeto está (e vai ficar) organizado: módulos, camadas, fluxo de dados e infraestrutura. Onde o PRD não define algo (nomes de pacotes, endpoints, estrutura de pastas do frontend), este documento registra uma **proposta** — marcada como tal. Em caso de conflito, o PRD vence.

---

## 1. Visão geral

Ferramenta de busca e consulta de cartas de Magic: The Gathering, sem anúncios e sem conta de usuário. Para cada carta mostra oracle text, **uma** imagem e **um** preço representativos (a impressão canônica escolhida pelo Scryfall), tabela de legalidade em todos os formatos e a tendência de preço.

**Uma carta = um resultado.** Não há navegador de impressões, comparação por edição, coleção, decks, login nem monetização (PRD §3.3).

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
2. **O banco inteiro é um cache reconstruível.** Não existe dado de usuário; perder o banco significa rodar o sync de novo (PRD §7). O único dado não reconstruível é o histórico de `price_history`.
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
| Ingestão | Job `@Scheduled` diário, bulk **Oracle Cards** do Scryfall, parse JSON em streaming (Jackson), upserts em lote |
| Hospedagem | Render (web service + Postgres gerenciado no mesmo projeto) |
| Dev local | Docker Compose com Postgres de versão fixada |
| Tarefas | GitHub Issues (PRD §7) + Taskmaster (`.taskmaster/`) |

---

## 3. Estrutura do repositório

**Estado atual:**

```text
search-card/
├── src/main/kotlin/com/victor/mtgcardsearch/
│   └── MtgCardSearchApplication.kt     # só o bootstrap do Spring
├── src/main/resources/
│   ├── application.properties          # só spring.application.name
│   └── db/migration/                   # vazio
├── src/test/kotlin/…/MtgCardSearchApplicationTests.kt
├── settings.gradle.kts                 # rootProject.name = "mtg-card-search"
├── gradle/wrapper/                     # jar + properties
├── docs/mockup/                        # mockup "Cairn" (feito para o escopo v2 — ver §5.1)
├── .taskmaster/
├── .env.example
├── PRD.md · arquitetura.md · CLAUDE.md · README.md
```

Lacunas conhecidas no estado atual:

- **Faltam `build.gradle.kts` e os scripts `gradlew`/`gradlew.bat`** — o projeto ainda não compila. Precisam ser (re)gerados (ex.: Spring Initializr com Kotlin + Gradle Kotlin DSL, Spring Web, Spring Data JPA, Flyway, PostgreSQL Driver, Actuator).
- **`docker-compose.yml` não existe**, embora o `.env.example` já tenha as variáveis `POSTGRES_*` dele.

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
└── docs/ · .taskmaster/ · PRD.md · arquitetura.md · CLAUDE.md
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
└── common/    # erros, paginação, configuração (CORS, Scryfall client), utilitários
```

Não existem pacotes `auth`, `user`, `collection`, `deck`, `allocation` nem `importexport` — tudo isso foi cortado no PRD v4.

### 4.2 Responsabilidades dos módulos

| Módulo | Responsabilidade principal | Tabelas |
|---|---|---|
| `sync` | Baixa o bulk **Oracle Cards** (uma linha por carta única, já colapsada na impressão representativa — **não** o Default Cards). Upsert em lote de cartas e faces, grava o snapshot diário de preço. Envia `User-Agent` e `Accept` em toda chamada ao Scryfall. | `cached_cards`, `card_faces`, `price_history` |
| `card` | Autocomplete < 200 ms (`pg_trgm` sobre `name`), busca por oracle text, filtros estruturados, ordenação, detalhe com todas as faces e a tabela de legalidade crua do Scryfall. | `cached_cards`, `card_faces` |
| `price` | Série histórica de preço da impressão representativa para o gráfico de tendência. | `price_history` |
| `common` | Tratamento de erros, paginação, CORS para a origem do frontend, `/health` (Actuator). | — |

### 4.3 API (proposta)

Somente leitura, sem autenticação. Prefixo `/api`.

| Método e rota | Descrição |
|---|---|
| `GET /api/cards/autocomplete?q=` | Até ~10 nomes por similaridade trigram. Alvo < 200 ms; o frontend faz debounce. |
| `GET /api/cards/search` | Busca paginada. Parâmetros: `q` (nome, fuzzy), `text` (oracle text), `colors`, `identity`, `type`, `cmcMin`, `cmcMax`, `rarity`, `format` (+ `legality`, padrão `legal`), `sort` (`name` \| `cmc` \| `price` \| `released`), `dir`, `page`, `size`. |
| `GET /api/cards/{id}` | Detalhe: campos da carta, faces ordenadas por `face_index`, `legalities`, imagem, preço, `set_code`. |
| `GET /api/cards/{id}/prices?days=` | Pontos `(captured_at, price_usd)` de `price_history`. |
| `GET /actuator/health` | Health check do Render. |

Notas:

- **Sem filtro por edição** (PRD §3.1): com uma impressão por carta, filtrar por set não significaria o que o jogador espera.
- Filtro de legalidade usa o índice GIN em `legalities`, ex.: `legalities @> '{"commander":"legal"}'`.
- Filtros de cor/identidade operam sobre os arrays JSONB (`colors`, `color_identity`) — contém/está contido, conforme a semântica escolhida na UI.
- **Ordenar por data de lançamento** exige a data da impressão representativa, que não está no schema do PRD. Proposta: coluna `released_at DATE` em `cached_cards` (vem no próprio objeto do Oracle Cards).

### 4.4 Busca

- **Nome:** `pg_trgm` (`similarity` / operador `%`, ou `ILIKE` para prefixo) sobre `idx_cards_name_trgm`. Tolerante a erro de digitação.
- **Oracle text:** o schema do PRD indexa `oracle_text` com trigram (`idx_cards_oracle_text_trgm`), o que atende buscas por trecho (`ILIKE '%draw a card%'`). Se a relevância de frases em linguagem natural ("cartas que compram ao entrar") se mostrar insuficiente na Fase 4, adicionar em nova migração uma coluna `tsvector` gerada + índice GIN — sem mudar a API.
- **Faces:** cartas DFC/split/adventure podem ter `oracle_text` nulo no nível da carta (o texto fica nas faces). O sync deve preencher `cached_cards.oracle_text` com a concatenação dos textos das faces para que a busca as encontre; o detalhe continua lendo `card_faces`.

### 4.5 Fluxo de sincronização

```text
@Scheduled (diário)
  ├─ GET https://api.scryfall.com/bulk-data  (User-Agent + Accept)
  │    └─ pega a entrada type = "oracle_cards"
  ├─ se updated_at não mudou desde o último sync → encerra
  ├─ stream do download_uri (centenas de MB — nunca carregar inteiro em memória)
  │    └─ para cada carta:
  │         mapear campos → cached_cards; card_faces[] → card_faces
  │         acumular lote → upsert a cada ~1.000 (ON CONFLICT (id) DO UPDATE)
  ├─ upsert em price_history (card_id, CURRENT_DATE, price_usd)  — UNIQUE(card_id, captured_at) torna idempotente
  └─ log de resultado (cartas processadas, duração, erro)
```

Pontos em aberto / propostas:

- **Controle de execução:** o PRD não tem tabela `sync_runs`. Proposta: adicioná-la (início, fim, status, `source_updated_at`, contagem) para impedir execuções concorrentes e saber quando foi o último sync bem-sucedido. Alternativa mínima: um advisory lock do Postgres + logs.
- **Mudança de impressão representativa:** a PK de `cached_cards` é o Scryfall ID da impressão, e o Scryfall pode trocar a impressão canônica de uma carta. Como `oracle_id` é `UNIQUE`, o upsert deve resolver por `oracle_id` e atualizar o `id` (com cuidado com as FKs de `card_faces` e `price_history`, que hoje apontam para `id`). Alternativa mais simples, a decidir na Fase 1: usar `oracle_id` como chave de referência de `card_faces`/`price_history`.
- **Cartas que somem do bulk** (raro): o upsert não remove nada. Definir se ficam como estão ou se são apagadas ao fim do sync.
- **Faces:** substituir as faces da carta a cada sync (delete + insert dentro do lote) é mais simples do que diff.

### 4.6 Configuração

Variáveis de ambiente previstas (ainda não estão no `.env.example`, que hoje só tem chaves do Taskmaster e `POSTGRES_*`):

| Variável | Uso |
|---|---|
| `DATABASE_URL` / `SPRING_DATASOURCE_*` | Conexão com o Postgres (Render fornece a URL) |
| `SCRYFALL_USER_AGENT` | Identificação exigida pelo Scryfall, ex.: `mtg-card-search/0.1 (+contato)` |
| `SYNC_CRON` | Horário do job (padrão: uma vez por dia) |
| `CORS_ALLOWED_ORIGINS` | Origem do frontend |

HikariCP com ~10 conexões (PRD §7).

---

## 5. Frontend

### 5.1 Telas

O PRD define **duas telas**:

| Rota (proposta) | Tela | Conteúdo |
|---|---|---|
| `/` | Busca | Campo com autocomplete debounced, filtros (cor, identidade de cor, tipo, faixa de CMC, raridade, formato/legalidade), ordenação, lista de resultados |
| `/cards/:id` | Detalhe | Imagem representativa, mana cost, type line, oracle text de todas as faces (flip para DFC), tabela de legalidade, preço atual e gráfico de tendência |

O mockup em `docs/mockup/` ("Cairn") foi desenhado para o escopo v2. **Só as telas `Cards.dc.html` / `CardsMobile.dc.html` continuam relevantes**, e mesmo nelas é preciso ignorar indicadores de posse e o botão "Add to Collection". Decks, Collection e Wishlist estão fora do escopo; a identidade visual (cores, fontes, raios) pode ser reaproveitada.

Requisitos transversais de UI (PRD §8): atribuição ao Scryfall visível (rodapé ou detalhe), imagem sem corte/recolor/marca d'água, crédito do artista visível, preço sempre apresentado como estimativa.

### 5.2 Estrutura proposta

```text
frontend/src/
├── boot/          # axios com baseURL da API
├── router/        # duas rotas, sem guarda de autenticação
├── layouts/       # MainLayout (cabeçalho com busca + rodapé com atribuição Scryfall)
├── pages/         # CardSearchPage, CardDetailPage
├── components/    # SearchAutocomplete, FilterPanel, CardResultRow, ManaCost, CardFaces, LegalityTable, PriceTrendChart
├── stores/        # Pinia: estado da busca/filtros (opcional — pode viver na query string)
├── services/api/  # cliente tipado de cards/prices
├── types/         # DTOs espelhando a API
└── css/           # tokens do design
```

Recomendação: refletir busca e filtros na **query string** da rota, para que uma busca seja compartilhável por link e o botão "voltar" funcione — substitui a necessidade de "saved searches" sem conta.

---

## 6. Banco de dados

Schema de referência no PRD §4. Tabelas:

| Tabela | Conteúdo | Dono |
|---|---|---|
| `cached_cards` | Uma linha por carta única (Oracle Cards), com a impressão representativa | `sync` escreve, `card` lê |
| `card_faces` | Faces secundárias de DFC / split / adventure (`face_index` 0 = frente) | `sync` escreve, `card` lê |
| `price_history` | Snapshot diário de `price_usd` da impressão representativa | `sync` escreve, `price` lê |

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
| Desenvolvimento/staging | Render, Postgres gratuito | Dados descartáveis — o banco é reconstruído pelo sync |
| Produção | Render, Starter web service + Postgres Basic 1 GB (~US$ 26–30/mês) | Backups desejáveis, mas não bloqueiam o lançamento (sem dado de usuário) |

- Deploy a partir do GitHub (build Gradle ou Dockerfile); auto-deploy fixado em um único branch estável (`main`); trabalho diário em feature branches.
- Observabilidade: logs e métricas do Render + logs do job de sync.
- O primeiro sync em um banco vazio deve poder ser disparado manualmente (ex.: na inicialização se `cached_cards` estiver vazia, ou por um endpoint/flag de administração protegido por config) — proposta.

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
