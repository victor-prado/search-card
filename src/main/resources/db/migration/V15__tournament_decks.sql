-- V15 — decks de torneio (proposta 016): as listas publicadas pelo Magic Online, lidas por um job próprio
-- (tarefa 123). Ao contrário das outras tabelas do sync, não são trocadas inteiras: cada sync acrescenta os
-- eventos novos e apaga os de mais de 6 meses, então o id de um deck não muda e serve à URL /decks/:id.
-- Reconstruível pelo sync só até onde a fonte ainda publica (o arquivo do MTGO vai até 2015).
-- Sem nada de quem jogou (princípio 4 da visão): nem nome, nem id do jogador.
CREATE TABLE tournaments (
    id BIGSERIAL PRIMARY KEY,
    source VARCHAR(20) NOT NULL,              -- 'mtgo'
    source_id VARCHAR(64) NOT NULL,           -- o id do evento na fonte: '12859891' (Challenge), '11345_2026-12-01' (League)
    name VARCHAR(255) NOT NULL,               -- como a fonte escreve: 'Pauper Challenge 32', 'Modern League'
    event_type VARCHAR(20) NOT NULL,          -- 'challenge', 'league', 'showcase', 'qualifier', 'other'
    format VARCHAR(30) NOT NULL,              -- a chave do formato nas legalidades do Scryfall: 'pauper', 'modern'
    played_on DATE NOT NULL,                  -- o dia do evento (nas Leagues, o da publicação)
    players INT,                              -- quantos jogaram; null nas Leagues, que não dizem
    url TEXT NOT NULL,                        -- a página do evento na fonte, para o crédito e o link
    CONSTRAINT tournaments_source_id UNIQUE (source, source_id)
);
-- A seção "Em torneios" do detalhe lê as últimas semanas de um formato; a retenção apaga pela data.
CREATE INDEX idx_tournaments_format_date ON tournaments (format, played_on DESC);

CREATE TABLE decks (
    id BIGSERIAL PRIMARY KEY,
    tournament_id BIGINT NOT NULL REFERENCES tournaments (id) ON DELETE CASCADE,
    placement INT,                            -- a colocação final nos Challenges; null nas Leagues
    record VARCHAR(10),                       -- vitórias e derrotas, quando a fonte dá: '5-0'
    archetype VARCHAR(100),                   -- o nome do arquétipo; null por enquanto (fora da menor versão)
    incomplete BOOLEAN NOT NULL DEFAULT false -- alguma carta da lista não casou com o catálogo e ficou de fora
);
CREATE INDEX idx_decks_tournament ON decks (tournament_id);

CREATE TABLE deck_cards (
    deck_id BIGINT NOT NULL REFERENCES decks (id) ON DELETE CASCADE,
    oracle_id VARCHAR(64) NOT NULL REFERENCES cached_cards (oracle_id) ON DELETE CASCADE ON UPDATE CASCADE,
    sideboard BOOLEAN NOT NULL,
    quantity SMALLINT NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (deck_id, sideboard, oracle_id) -- também serve à leitura da lista de um deck
);
-- Em que decks uma carta aparece (a seção "Em torneios" do detalhe).
CREATE INDEX idx_deck_cards_card ON deck_cards (oracle_id);
