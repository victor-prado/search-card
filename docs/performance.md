# Performance e relevância da busca

Medições da Fase 4 (tarefa 16) com o catálogo completo do Scryfall: **34.665 cartas**, bulk Oracle Cards de 2026-10-07, Postgres 17 do `docker-compose.yml`, numa máquina de desenvolvimento. Os números de produção (Render) vão ser outros; o que importa aqui é a ordem de grandeza e onde estão os gargalos.

## Metas (PRD §3.1)

| Item | Meta | Medido |
|---|---|---|
| Autocomplete | < 200 ms | 0,6–2,7 ms no banco; p95 de **61 ms** sob carga |
| Busca | p95 < 500 ms sob carga | p95 de **136 ms** com 100 usuários simultâneos |

## Consultas no banco (`EXPLAIN ANALYZE`, cache quente)

| Consulta | Antes da V4 | Depois da V4 | Plano |
|---|---|---|---|
| Autocomplete, prefixo (`light%`) | 0,6 ms | — | GIN trigram (`idx_cards_name_trgm`) |
| Autocomplete, fuzzy (`dragon`, 312 candidatas) | 2,6 ms | — | GIN trigram + ordenação das candidatas |
| Oracle text `"draw a card"` (3.270 cartas) | 12 ms | — | GIN trigram (`idx_cards_oracle_text_trgm`) |
| **Sem filtro, por nome (tela inicial)** | 16 ms | **0,05 ms** | seq scan + sort → `idx_cards_name_sort` |
| **Sem filtro, página 1.500** | 48 ms (sort em disco) | **3,5 ms** | → `idx_cards_name_sort` |
| Sem filtro, por preço | 18 ms | — | seq scan + top-N |
| **Legal em Standard, por lançamento** | 19 ms | **5 ms** | GIN `jsonb_ops` rechecava ~33 mil linhas → `jsonb_path_ops` |
| **Criatura + vermelho + Commander, por nome** | 29 ms | **0,3 ms** | percorre `idx_cards_name_sort` até achar 20 |
| Identidade no máximo UG (13.640 cartas) | 17 ms | — | seq scan (filtro pouco seletivo) |
| Detalhe, faces e preços | < 3 ms | — | índices únicos |

O que mudou na migração `V4__search_indexes.sql`:

- **`idx_cards_name_sort (name, id)`** — B-tree na ordem padrão da busca (`name, id`). A tela inicial e qualquer busca ordenada por nome leem só as primeiras linhas, sem ordenar o catálogo.
- **`idx_cards_legalities` com `jsonb_path_ops`** — o GIN padrão indexa chaves e valores separados, e `"legal"` está em quase toda carta. O `jsonb_path_ops` indexa o par formato → status e atende o `@>`, que é o único operador usado.

O que ficou de fora, de propósito:

- **Índices em `colors` / `color_identity` / `cmc` / `type_line`:** os filtros de cor e tipo raramente são seletivos ("creature" pega metade do catálogo). O seq scan sobre 35 mil linhas leva ~17 ms, e um índice não mudaria isso.
- **Índices para ordenar por preço, CMC ou lançamento:** 18 ms sem índice. Cada índice a mais pesa no upsert diário do sync.
- **`tsvector` para o oracle text:** o trigram responde em ~12 ms e a busca por frase funciona (arquitetura §4.4).

Para repetir as medições, rode `EXPLAIN (ANALYZE, BUFFERS)` no banco `searchcard` (`docker compose exec postgres psql -U searchcard`) com as consultas de `card/repository/CardSearchRepository.kt` e `CachedCardRepository.kt`.

## Nomes em português (tarefa 36)

Medido em 2026-10-16 no mesmo tipo de máquina, Postgres 16, com 34.705 cartas e 25.049 traduções (`EXPLAIN ANALYZE`, cache quente). A busca por nome passou a juntar as candidatas dos dois índices trigram (`idx_cards_name_trgm` e `idx_card_translations_name_trgm`) e a ordenar comparando os dois nomes.

| Consulta | Só inglês (antes) | Inglês + português |
|---|---|---|
| Busca `dragon` (~400 candidatas) | 6 ms | 17–21 ms |
| Busca `light` | 4,5 ms | 17–20 ms |
| Busca `raio` (muitos "Raio …" em português) | 2 ms | 17 ms |
| Busca `lightning bolt`, `contramagica`, `pisar`, `anel solar` | 1,6–2 ms | 1,5–4,5 ms |
| Autocomplete, prefixo de 3+ letras (`rai`, `light`, `contram`) | — | 0,7–4 ms |
| Autocomplete, prefixo de 2 letras (`ra`, `dr`) | — | 12–18 ms |
| Autocomplete, fuzzy (`dragon` / `contramagika`) | 2,6 ms | 19 ms / 1,1 ms |

O custo extra está na ordenação: cada candidata calcula as similaridades contra os dois nomes. Calcular o nome sem acento uma vez por linha (LATERAL) não mudou o tempo, então ele não vem do `unaccent`. Continua bem abaixo da meta de 200 ms do autocomplete; com 0,1 CPU no Render, as consultas amplas devem ficar perto de 100–200 ms, então é o primeiro lugar a olhar se a busca ficar lenta lá (por exemplo, ordenar só as N melhores por `word_similarity` antes dos outros critérios).

Em produção (Render, 0,1 CPU, 2026-10-16), descontando ~190 ms de rede medidos no `/actuator/health`: autocomplete e buscas específicas respondem em poucos ms; as buscas amplas levam ~200 ms (`light`, `raio`) a ~350 ms (`dragon`). O autocomplete continua dentro da meta; a busca ampla é o primeiro candidato a otimizar se ficar lenta com mais uso.

## Texto em português (tarefa 41)

Localmente, mesmo catálogo, com o índice `idx_card_translations_text_trgm` (V8, 6,7 MB) — a consulta junta as cartas dos dois índices trigram de texto:

| Consulta | Só inglês (antes) | Inglês + português |
|---|---|---|
| `text="draw a card"` (3.272 cartas) | 13 ms | 22 ms |
| `text="compre um card"` (1.602) | — | 26 ms |
| `text=dano` (termo curto, muitas cartas) | — | 44 ms |

Sem o índice, só o lado em português de "compre um card" levava 77 ms (seq scan com `unaccent` em cada linha). No Render, com 0,1 CPU, as buscas amplas por texto devem ficar na mesma faixa das buscas amplas por nome (200–450 ms).

## Carga (k6)

[`perf/search-load.js`](../perf/search-load.js): de 0 a 100 usuários virtuais em 20 s, 60 s em 100 e depois descida. Cada usuário digita um nome (um autocomplete por letra, a partir da 2ª), faz uma busca com filtros variados (incluindo a página 50 ordenada por preço), abre o detalhe de um resultado e a tendência de preço.

```bash
./gradlew bootRun     # com o catálogo carregado
docker run --rm -i --network host -e API=http://localhost:8080 grafana/k6:1.3.0 run - < perf/search-load.js
```

Resultado (2026-10-08, pool HikariCP de 10 conexões):

| Endpoint | média | mediana | p95 | máx. |
|---|---|---|---|---|
| autocomplete | 17 ms | 10 ms | 61 ms | 299 ms |
| search | 52 ms | 42 ms | 136 ms | 344 ms |
| detail | 7 ms | 3 ms | 23 ms | 148 ms |
| prices | 7 ms | 3 ms | 20 ms | 136 ms |

O endpoint `prices` (o histórico de preço) saiu da API e do teste de carga em 2026-11 ([proposta 010](produto/propostas/010-sem-historico-de-preco.md)); a linha fica como registro da medição.

21.232 requisições, ~225 req/s e **0 erros**. Todos os thresholds passaram. Isoladas, a busca mais lenta (tipo `legendary creature` + identidade + Commander) leva 55 ms e as outras ficam entre 3 e 34 ms. Sob carga, a diferença vem da fila pelas 10 conexões do pool. O pool não precisa crescer: com 100 usuários a fila é curta, e o Postgres Basic do Render limita as conexões de qualquer forma.

## Relevância da busca por nome

A ordenação (`NameMatch.ORDER_BY` em `common/Sql.kt`) foi ajustada sondando o catálogo real. Ficou assim:

1. nome exato;
2. **nome exato de uma das faces** ("stomp" → Bonecrusher Giant // Stomp);
3. nome ou face que começa com o termo;
4. maior similaridade entre as faces;
5. similaridade com o nome inteiro (desempate: "Swords to Plowshares" antes de "Emeritus of Truce // Swords to Plowshares");
6. similaridade de palavra;
7. nome.

As faces são as partes do nome separadas por ` // `. Antes desse ajuste, "stomp" nem trazia Bonecrusher Giant no top 5, e "insectile" punha Delver of Secrets // Insectile Aberration atrás de "Deadly Insect". Os casos ficam fixados em `SearchRelevanceTests` e `CatalogEndToEndTests`.

Limites conhecidos do trigram (também testados, para que uma melhoria apareça como mudança):

- **Letras trocadas** ("brainstrom") trazem Brainstone antes de Brainstorm: a transposição quebra trigramas demais.
- **Erro de digitação numa palavra pela metade** ("blak lot") fica abaixo do limiar de 0,6 do `<%` e o autocomplete não sugere nada. Com a palavra completa ("blak lotus") funciona.
- **Popularidade não conta:** "lightning" lista os prefixos em ordem alfabética (Lightning Axe antes de Lightning Bolt). O bulk do Scryfall traz `edhrec_rank`, que poderia desempatar. Isso exige uma coluna nova e uma decisão de produto.
