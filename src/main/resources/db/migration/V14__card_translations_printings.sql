-- V14 — em que impressões cada carta saiu em português (proposta 015, arquitetura §4.5.1): o selo
-- "em português" das impressões no detalhe. Chaves "set:número" (ex.: 'isd:51'), as mesmas de
-- card_printings (set_code || ':' || collector_number): a impressão em português tem o set e o número da
-- impressão em inglês.
ALTER TABLE card_translations ADD COLUMN printings TEXT[] NOT NULL DEFAULT '{}';

-- O próximo sync das traduções preenche a coluna (como a V7 fez com o artista)
DELETE FROM sync_runs WHERE kind = 'translations_pt';
