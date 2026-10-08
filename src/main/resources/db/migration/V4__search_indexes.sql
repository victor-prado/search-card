-- V4 — índices da Fase 4 (tuning com o catálogo completo, ~35 mil cartas; medições em docs/performance.md).

-- Busca sem filtro (a tela inicial) e qualquer busca ordenada por nome: com este índice o Postgres lê só
-- as primeiras linhas em ordem em vez de ordenar o catálogo todo (16 ms → 0,05 ms; página profunda 48 → 4 ms).
-- Inclui id porque a ordenação é "name, id" (paginação estável).
CREATE INDEX idx_cards_name_sort ON cached_cards (name, id);

-- Filtro de legalidade (legalities @> '{"standard":"legal"}'): o GIN padrão (jsonb_ops) indexa chaves e
-- valores separadamente, e "legal" aparece em quase toda carta, então ele devolvia ~33 mil candidatos para
-- recheck. jsonb_path_ops indexa o par formato → status: devolve só as cartas certas, é menor e atende o
-- único operador usado (@>). Standard: 19 ms → 5 ms.
DROP INDEX idx_cards_legalities;
CREATE INDEX idx_cards_legalities ON cached_cards USING gin (legalities jsonb_path_ops);
