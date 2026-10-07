-- V2 — ajustes para o job de sync (arquitetura §4.5), a partir dos dados reais do bulk Oracle Cards.

-- Gleemax tem cmc 1.000.000; NUMERIC(5,2) só vai até 999,99.
ALTER TABLE cached_cards ALTER COLUMN cmc TYPE NUMERIC(10,2);

-- O Scryfall pode trocar a impressão representativa de uma carta: o sync faz upsert por oracle_id
-- e atualiza cached_cards.id. ON UPDATE CASCADE leva o novo id para as faces e o histórico de preço.
ALTER TABLE card_faces
    DROP CONSTRAINT card_faces_card_id_fkey,
    ADD CONSTRAINT card_faces_card_id_fkey
        FOREIGN KEY (card_id) REFERENCES cached_cards (id) ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE price_history
    DROP CONSTRAINT price_history_card_id_fkey,
    ADD CONSTRAINT price_history_card_id_fkey
        FOREIGN KEY (card_id) REFERENCES cached_cards (id) ON DELETE CASCADE ON UPDATE CASCADE;

-- Uma linha por execução do sync. Permite pular o download quando o bulk não mudou desde o último
-- sync bem-sucedido (sobrevive a reinícios) e saber quando o catálogo foi atualizado.
CREATE TABLE sync_runs (
    id BIGSERIAL PRIMARY KEY,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    finished_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL,                   -- SUCCESS, FAILED
    source_updated_at TIMESTAMP WITH TIME ZONE,    -- updated_at do bulk no manifesto do Scryfall
    cards_upserted INT,
    cards_skipped INT,                             -- extras (tokens, art series…) e objetos inválidos
    error TEXT
);
CREATE INDEX idx_sync_runs_status_source ON sync_runs (status, source_updated_at DESC);
