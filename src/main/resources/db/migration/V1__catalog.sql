-- V1 — catálogo de cartas (PRD §4): cached_cards, card_faces, price_history.
-- Uma linha por carta única, vinda do bulk Oracle Cards do Scryfall.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- Master card cache — one row per UNIQUE CARD (Scryfall's Oracle Cards bulk file)
CREATE TABLE cached_cards (
    id VARCHAR(64) PRIMARY KEY,            -- Scryfall ID of the representative printing
    oracle_id VARCHAR(64) NOT NULL UNIQUE, -- 1:1 with id in this file
    name VARCHAR(255) NOT NULL,
    layout VARCHAR(30) NOT NULL DEFAULT 'normal', -- normal, transform, modal_dfc, split, adventure, meld...
    mana_cost VARCHAR(50),
    cmc NUMERIC(5,2),
    type_line VARCHAR(255),
    oracle_text TEXT,                      -- for multi-face cards: faces' text concatenated by the sync (arquitetura §4.4)
    colors JSONB,
    color_identity JSONB NOT NULL,
    rarity VARCHAR(20),
    set_code VARCHAR(10),                  -- representative printing only
    released_at DATE,                      -- representative printing's release date; needed for "sort by release date" (PRD §3.1, arquitetura §4.3)
    image_url TEXT,
    artist VARCHAR(255),                   -- representative printing's artist; credit must stay visible in the UI (PRD §8)
    price_usd NUMERIC(10,2),               -- representative printing's price only
    legalities JSONB NOT NULL,             -- raw per-format legality object, straight from Scryfall
    updated_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_cards_name_trgm ON cached_cards USING gin (name gin_trgm_ops);
CREATE INDEX idx_cards_oracle_text_trgm ON cached_cards USING gin (oracle_text gin_trgm_ops);
CREATE INDEX idx_cards_legalities ON cached_cards USING gin (legalities);

-- Secondary faces for DFCs / split / adventure cards
CREATE TABLE card_faces (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    card_id VARCHAR(64) REFERENCES cached_cards(id) ON DELETE CASCADE,
    face_index INT NOT NULL,               -- 0 = front, 1 = back
    name VARCHAR(255) NOT NULL,
    mana_cost VARCHAR(50),
    type_line VARCHAR(255),
    oracle_text TEXT,
    image_url TEXT,
    UNIQUE (card_id, face_index)
);

-- Daily price snapshot for that card's representative printing (trend line on the detail view)
CREATE TABLE price_history (
    id BIGSERIAL PRIMARY KEY,
    card_id VARCHAR(64) REFERENCES cached_cards(id) ON DELETE CASCADE,
    price_usd NUMERIC(10,2),
    captured_at DATE NOT NULL,
    UNIQUE (card_id, captured_at)
);
