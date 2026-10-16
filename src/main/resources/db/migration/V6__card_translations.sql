-- V6 — cartas em português (PRD §3.5, arquitetura §4.5.1): uma tradução oficial por carta, tirada das
-- impressões em português do bulk All Cards. É um atributo da carta, não uma tabela de impressões.

-- Busca pelo nome em português sem diferenciar acentos (~40% dos nomes têm acento). unaccent() não é
-- IMMUTABLE (depende do dicionário configurado), então não pode entrar num índice: o wrapper fixa o
-- dicionário e o schema, que é o padrão recomendado.
CREATE EXTENSION IF NOT EXISTS unaccent;

CREATE FUNCTION f_unaccent(text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE STRICT
    AS $$ SELECT public.unaccent('public.unaccent'::regdictionary, $1) $$;

CREATE TABLE card_translations (
    oracle_id VARCHAR(64) NOT NULL REFERENCES cached_cards (oracle_id) ON DELETE CASCADE ON UPDATE CASCADE,
    lang VARCHAR(5) NOT NULL,                 -- 'pt'
    printed_name VARCHAR(255),                -- faces unidas por ' // ', como cached_cards.name
    printed_type_line VARCHAR(255),
    printed_text TEXT,                        -- faces unidas por '\n//\n', como cached_cards.oracle_text
    faces JSONB,                              -- [{faceIndex, printedName, printedTypeLine, printedText, imageUrl}]; null sem faces
    image_url TEXT,                           -- null quando o Scryfall só tem placeholder
    set_code VARCHAR(10),                     -- impressão em português escolhida
    released_at DATE,
    PRIMARY KEY (oracle_id, lang)
);
CREATE INDEX idx_card_translations_name_trgm ON card_translations USING gin (f_unaccent(lower(printed_name)) gin_trgm_ops);

-- sync_runs passa a registrar dois jobs: o catálogo (Oracle Cards) e as traduções (All Cards)
ALTER TABLE sync_runs ADD COLUMN kind VARCHAR(20) NOT NULL DEFAULT 'oracle_cards';
