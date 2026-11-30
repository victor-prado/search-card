-- V13 — impressões de cada carta (proposta 015, arquitetura §4.5.4), tiradas do bulk "default_cards" do
-- Scryfall: uma linha por impressão, em inglês (ou na única língua em que saiu). Só o detalhe as lê; a busca
-- continua em cached_cards. O sync troca a tabela inteira. Reconstruível pelo sync.
CREATE TABLE card_printings (
    id VARCHAR(64) PRIMARY KEY,               -- Scryfall ID da impressão
    oracle_id VARCHAR(64) NOT NULL REFERENCES cached_cards (oracle_id) ON DELETE CASCADE ON UPDATE CASCADE,
    set_code VARCHAR(10) NOT NULL,
    set_name VARCHAR(255) NOT NULL,
    collector_number VARCHAR(20) NOT NULL,    -- texto: '51', '51s', '★12'
    lang VARCHAR(5) NOT NULL,                 -- 'en', ou a língua de uma impressão que só saiu nela
    released_at DATE NOT NULL,
    rarity VARCHAR(20),
    image_url TEXT,                           -- versão normal; nas DFC, a da frente
    faces JSONB,                              -- [{faceIndex, imageUrl, artist}] só quando as faces têm imagem própria (DFC)
    artist VARCHAR(255),
    price_usd NUMERIC(10,2)                   -- não foil; null quando o Scryfall não tem
);
CREATE INDEX idx_card_printings_card ON card_printings (oracle_id, released_at DESC);
