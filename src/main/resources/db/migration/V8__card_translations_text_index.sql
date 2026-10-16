-- V8 — busca no texto impresso em português (tarefa 41, PRD §3.5): o modo "Texto da carta" procura também
-- em card_translations.printed_text, sem diferenciar acentos, como o nome (V6). Medido em 2026-10-16:
-- 6,7 MB; "compre um card" (1.602 cartas) em 18 ms com o índice, 77 ms sem ele num núcleo local.
CREATE INDEX idx_card_translations_text_trgm ON card_translations USING gin (f_unaccent(lower(printed_text)) gin_trgm_ops);
